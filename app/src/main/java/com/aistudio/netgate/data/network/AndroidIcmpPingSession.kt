package com.aistudio.netgate.data.network

import android.system.ErrnoException
import android.system.Os
import android.system.OsConstants
import android.system.StructPollfd
import java.io.FileDescriptor
import java.net.Inet6Address
import java.net.InetAddress

class AndroidIcmpPingSessionFactory : PingSessionFactory {
    override fun open(address: InetAddress, timeoutMs: Int): PingSession {
        return AndroidIcmpPingSession.open(address, timeoutMs)
    }
}

internal class AndroidIcmpPingSession private constructor(
    private val fd: FileDescriptor,
    private val address: InetAddress,
    private val isIpv6: Boolean,
    private val nanoTime: () -> Long
) : PingSession {

    override fun probe(sequence: Int, timeoutMs: Int): PingProbeOutcome {
        val startedAtNanos = nanoTime()
        val request = IcmpEcho.buildRequest(isIpv6, sequence)
        val sent = runCatching { Os.sendto(fd, request, 0, request.size, 0, address, 0) }.getOrDefault(-1)
        if (sent < 0) return PingProbeOutcome.Timeout

        val deadlineNanos = startedAtNanos + timeoutMs * 1_000_000L
        val buffer = ByteArray(1_500)
        val pollFds = arrayOf(
            StructPollfd().apply {
                fd = this@AndroidIcmpPingSession.fd
                events = OsConstants.POLLIN.toShort()
            }
        )

        while (true) {
            val remainingMs = ((deadlineNanos - nanoTime()) / 1_000_000L).toInt()
            if (remainingMs <= 0) return PingProbeOutcome.Timeout

            val ready = runCatching { Os.poll(pollFds, remainingMs) }.getOrDefault(0)
            if (ready <= 0) return PingProbeOutcome.Timeout

            val read = runCatching { Os.recvfrom(fd, buffer, 0, buffer.size, 0, null) }.getOrNull() ?: 0
            if (read <= 0) continue

            val reply = buffer.copyOf(read)
            if (IcmpEcho.isEchoReply(reply, isIpv6) && IcmpEcho.sequenceOf(reply) == sequence) {
                val rtt = ((nanoTime() - startedAtNanos) / 1_000_000L).coerceAtLeast(1L)
                return PingProbeOutcome.Reply(rtt)
            }
        }
    }

    override fun close() {
        runCatching { Os.close(fd) }
    }

    companion object {
        fun open(address: InetAddress, timeoutMs: Int): PingSession {
            val isIpv6 = address is Inet6Address
            val fd = try {
                Os.socket(
                    if (isIpv6) OsConstants.AF_INET6 else OsConstants.AF_INET,
                    OsConstants.SOCK_DGRAM,
                    if (isIpv6) OsConstants.IPPROTO_ICMPV6 else OsConstants.IPPROTO_ICMP
                )
            } catch (error: ErrnoException) {
                throw PingUnsupportedException(describeSocketFailure(error.errno))
            }

            return AndroidIcmpPingSession(fd, address, isIpv6) { System.nanoTime() }
        }

        private fun describeSocketFailure(errno: Int): String = when (errno) {
            OsConstants.EACCES, OsConstants.EPERM ->
                "This device does not allow apps to open ICMP sockets, so ping is unavailable."
            OsConstants.EAFNOSUPPORT, OsConstants.EPROTONOSUPPORT ->
                "This device does not support ICMP sockets for apps, so ping is unavailable."
            else -> "ICMP sockets are unavailable on this device (error $errno), so ping cannot run."
        }
    }
}
