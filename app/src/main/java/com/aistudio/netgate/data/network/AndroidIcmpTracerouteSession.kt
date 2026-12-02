package com.aistudio.netgate.data.network

import android.os.Build
import android.system.ErrnoException
import android.system.Os
import android.system.OsConstants
import android.system.StructCmsghdr
import android.system.StructMsghdr
import android.system.StructPollfd
import android.system.StructTimeval
import androidx.annotation.RequiresApi
import java.io.FileDescriptor
import java.net.Inet6Address
import java.net.InetAddress
import android.util.Log
import java.nio.ByteBuffer

/** Linux option numbers Android's `OsConstants` omits. */
private const val IP_RECVERR = 11

/** Logcat tag for per-hop debug output; ephemeral (not persisted), used to confirm a device path. */
private const val TRACEROUTE_TAG = "NetGate/Traceroute"
private const val IPV6_RECVERR = 25
private const val MSG_ERRQUEUE = 0x2000

/**
 * Opens the unprivileged ICMP ping socket the trace runs on.
 *
 * Fails with a user-facing [TracerouteUnsupportedException] rather than guessing when the platform
 * cannot support real hop discovery: below Android 12 the error queue is unreachable from Java, a
 * framework without `StructMsghdr`/`StructCmsghdr` cannot read it either, and a kernel that refuses
 * `IP_RECVERR` or the socket itself means this device will not let an app trace.
 */
class AndroidIcmpTracerouteSessionFactory : TracerouteSessionFactory {

    override fun open(address: InetAddress, timeoutMs: Int): TracerouteSession {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
            throw TracerouteUnsupportedException(
                "Hop-by-hop tracing needs Android 12 or newer. On this device NetGate can still " +
                    "check the destination with the DNS lookup and port tools."
            )
        }
        if (!errorQueueApiPresent) {
            throw TracerouteUnsupportedException(
                "This device's framework is missing the socket error-queue API, so router hops " +
                    "cannot be read here."
            )
        }
        return AndroidIcmpTracerouteSession.open(address, timeoutMs)
    }

    private companion object {
        /**
         * The classes are documented as API 31 but have been missing from some vendor frameworks;
         * probing avoids a `NoClassDefFoundError`, which is an Error and would skip ordinary catch
         * blocks.
         */
        val errorQueueApiPresent: Boolean by lazy {
            runCatching {
                Class.forName("android.system.StructMsghdr")
                Class.forName("android.system.StructCmsghdr")
                true
            }.getOrDefault(false)
        }
    }
}

@RequiresApi(Build.VERSION_CODES.S)
internal class AndroidIcmpTracerouteSession private constructor(
    private val fd: FileDescriptor,
    private val address: InetAddress,
    private val isIpv6: Boolean,
    private val nanoTime: () -> Long
) : TracerouteSession {

    override fun probe(ttl: Int, sequence: Int, timeoutMs: Int): TracerouteProbeOutcome {
        val startedAtNanos = nanoTime()
        // Discard any error-queue entries left by earlier probes before sending, so they cannot be
        // misattributed to this TTL.
        drainErrorQueue()

        if (!applyTtl(ttl)) {
            Log.d(TRACEROUTE_TAG, "ttl=$ttl applyTtl failed")
            return TracerouteProbeOutcome.Timeout
        }

        val request = IcmpEcho.buildRequest(isIpv6, sequence)
        val sent = runCatching {
            Os.sendto(fd, request, 0, request.size, 0, address, 0)
        }.getOrDefault(-1)
        if (sent < 0) {
            Log.d(TRACEROUTE_TAG, "ttl=$ttl sendto failed")
            return TracerouteProbeOutcome.Timeout
        }
        Log.d(TRACEROUTE_TAG, "ttl=$ttl sent seq=$sequence")

        val deadlineNanos = startedAtNanos + timeoutMs * 1_000_000L
        val pollFds = arrayOf(
            StructPollfd().apply {
                fd = this@AndroidIcmpTracerouteSession.fd
                events = (OsConstants.POLLIN or OsConstants.POLLERR).toShort()
            }
        )

        while (true) {
            val remainingMs = ((deadlineNanos - nanoTime()) / 1_000_000L).toInt()
            if (remainingMs <= 0) {
                Log.d(TRACEROUTE_TAG, "ttl=$ttl TIMEOUT (budget exhausted)")
                return TracerouteProbeOutcome.Timeout
            }

            val ready = runCatching { Os.poll(pollFds, remainingMs) }.getOrDefault(0)
            if (ready <= 0) {
                Log.d(TRACEROUTE_TAG, "ttl=$ttl TIMEOUT (poll returned $ready)")
                return TracerouteProbeOutcome.Timeout
            }
            val revents = pollFds[0].revents.toInt()

            if (revents and OsConstants.POLLERR != 0) {
                // Drain every queued error. Entries whose sequence does not match this probe are
                // stale leftovers from earlier hops and are discarded rather than reported.
                var matched: IcmpSocketError? = null
                while (true) {
                    val error = readQueuedError() ?: break
                    if (error.sequence != null && error.sequence != sequence) {
                        Log.d(
                            TRACEROUTE_TAG,
                            "ttl=$ttl discarded stale error seq=${error.sequence} (want $sequence) " +
                                "from ${error.offenderAddress}"
                        )
                        continue
                    }
                    if (error.isTimeExceeded || error.isUnreachable) {
                        matched = error
                        break
                    }
                    Log.d(
                        TRACEROUTE_TAG,
                        "ttl=$ttl ignored error type=${error.icmpType} code=${error.icmpCode} " +
                            "origin=${error.origin}"
                    )
                }
                if (matched != null) {
                    val rtt = elapsedMs(startedAtNanos)
                    Log.d(
                        TRACEROUTE_TAG,
                        "ttl=$ttl HOP ${matched.offenderAddress} rtt=${rtt}ms " +
                            "type=${matched.icmpType} code=${matched.icmpCode} seq=${matched.sequence}"
                    )
                    return TracerouteProbeOutcome.Hop(matched.offenderAddress, rtt)
                }
            }

            if (revents and OsConstants.POLLIN != 0) {
                val reply = receive()
                if (reply != null &&
                    IcmpEcho.isEchoReply(reply, isIpv6) &&
                    IcmpEcho.sequenceOf(reply) == sequence
                ) {
                    val rtt = elapsedMs(startedAtNanos)
                    Log.d(TRACEROUTE_TAG, "ttl=$ttl DESTINATION ${address.hostAddress} rtt=${rtt}ms")
                    return TracerouteProbeOutcome.Destination(address.hostAddress, rtt)
                }
                if (reply != null) {
                    Log.d(
                        TRACEROUTE_TAG,
                        "ttl=$ttl discarded stale reply seq=${IcmpEcho.sequenceOf(reply)} (want $sequence)"
                    )
                }
            }
            // A stale reply or an error for another probe: keep waiting inside this probe's budget.
        }
    }

    private fun applyTtl(ttl: Int): Boolean = runCatching {
        if (isIpv6) {
            Os.setsockoptInt(fd, OsConstants.IPPROTO_IPV6, OsConstants.IPV6_UNICAST_HOPS, ttl)
        } else {
            Os.setsockoptInt(fd, OsConstants.IPPROTO_IP, OsConstants.IP_TTL, ttl)
        }
        true
    }.getOrDefault(false)

    private fun receive(): ByteArray? {
        val buffer = ByteArray(MAX_ICMP_BYTES)
        val read = runCatching {
            Os.recvfrom(fd, buffer, 0, buffer.size, 0, null)
        }.getOrNull() ?: return null
        if (read <= 0) return null
        return buffer.copyOf(read)
    }

    /** Drains one queued ICMP error, if the socket has one. */
    private fun readQueuedError(): IcmpSocketError? {
        val payloadBuffer = ByteBuffer.allocate(MAX_ICMP_BYTES)
        val control = arrayOf(
            StructCmsghdr(
                if (isIpv6) OsConstants.IPPROTO_IPV6 else OsConstants.IPPROTO_IP,
                if (isIpv6) IPV6_RECVERR else IP_RECVERR,
                ByteArray(512)
            )
        )
        val message = StructMsghdr(null, arrayOf(payloadBuffer), control, 0)
        val read = runCatching { Os.recvmsg(fd, message, MSG_ERRQUEUE) }.getOrNull() ?: return null
        if (read < 0) return null

        val payloadBytes = if (read > 0) {
            val backing = payloadBuffer.array()
            backing.copyOf(read.coerceAtMost(backing.size))
        } else {
            ByteArray(0)
        }

        val headers = message.msg_control ?: return null
        for (header in headers) {
            val levelMatches = header.cmsg_level == OsConstants.IPPROTO_IP ||
                header.cmsg_level == OsConstants.IPPROTO_IPV6
            val typeMatches = header.cmsg_type == IP_RECVERR || header.cmsg_type == IPV6_RECVERR
            if (!levelMatches || !typeMatches) continue
            val data = header.cmsg_data ?: continue
            IcmpErrorQueue.parse(data, payloadBytes, isIpv6)?.let { return it }
        }
        return null
    }

    /** Reads and discards every queued error entry (used to clear stale state between probes). */
    private fun drainErrorQueue() {
        var drained = 0
        while (readQueuedError() != null) drained++
        if (drained > 0) {
            Log.d(TRACEROUTE_TAG, "drained $drained stale error-queue entr${if (drained == 1) "y" else "ies"}")
        }
    }

    private fun elapsedMs(startedAtNanos: Long): Long =
        ((nanoTime() - startedAtNanos) / 1_000_000L).coerceAtLeast(1L)

    override fun close() {
        runCatching { Os.close(fd) }
    }

    companion object {

        private const val MAX_ICMP_BYTES = 1_500

        @RequiresApi(Build.VERSION_CODES.S)
        fun open(address: InetAddress, timeoutMs: Int): TracerouteSession {
            val isIpv6 = address is Inet6Address
            val fd = try {
                Os.socket(
                    if (isIpv6) OsConstants.AF_INET6 else OsConstants.AF_INET,
                    OsConstants.SOCK_DGRAM,
                    if (isIpv6) OsConstants.IPPROTO_ICMPV6 else OsConstants.IPPROTO_ICMP
                )
            } catch (error: ErrnoException) {
                throw TracerouteUnsupportedException(describeSocketFailure(error.errno))
            }

            runCatching {
                Os.setsockoptTimeval(
                    fd,
                    OsConstants.SOL_SOCKET,
                    OsConstants.SO_RCVTIMEO,
                    StructTimeval.fromMillis(timeoutMs.toLong())
                )
            }

            val errorQueueEnabled = runCatching {
                if (isIpv6) {
                    Os.setsockoptInt(fd, OsConstants.IPPROTO_IPV6, IPV6_RECVERR, 1)
                } else {
                    Os.setsockoptInt(fd, OsConstants.IPPROTO_IP, IP_RECVERR, 1)
                }
                true
            }.getOrDefault(false)

            if (!errorQueueEnabled) {
                runCatching { Os.close(fd) }
                throw TracerouteUnsupportedException(
                    "This device's kernel refused the ICMP error queue, so router hops cannot be " +
                        "read here."
                )
            }

            return AndroidIcmpTracerouteSession(fd, address, isIpv6) { System.nanoTime() }
        }

        private fun describeSocketFailure(errno: Int): String = when (errno) {
            OsConstants.EACCES, OsConstants.EPERM ->
                "This device does not allow apps to open ICMP sockets, so hop-by-hop tracing is " +
                    "unavailable. DNS lookup and port checks still work."

            OsConstants.EAFNOSUPPORT, OsConstants.EPROTONOSUPPORT ->
                "This device does not support ICMP sockets for apps, so hop-by-hop tracing is " +
                    "unavailable."

            else -> "ICMP sockets are unavailable on this device (error $errno), so hop-by-hop " +
                "tracing cannot run."
        }
    }
}
