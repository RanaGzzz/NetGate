package com.aistudio.netgate.data.network

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.atomic.AtomicInteger

/** One address that answered a probe, or an address the caller asked to keep anyway. */
data class LanDevice(
    val ip: String,
    val mac: String? = null,
    val hostname: String? = null,
    val reachable: Boolean = true,
    /** How the device answered: `ICMP`, `TCP 443`, `ARP`… Null when it never answered. */
    val method: String? = null,
    val isGateway: Boolean = false
)

/** The bounded set of addresses a scan will probe. */
data class LanScanTarget(
    val localIp: String,
    val prefixLength: Int,
    val subnetLabel: String,
    val gatewayIp: String?,
    val hosts: List<String>,
    val truncated: Boolean,
    val notes: List<String> = emptyList()
)

data class LanScanResult(
    val target: LanScanTarget,
    val devices: List<LanDevice>,
    val probedHosts: Int,
    val elapsedMs: Long,
    val notes: List<String>
) {
    val reachableCount: Int get() = devices.count { it.reachable }
}

/** Pure IPv4 range maths, kept separate so the bounds can be unit tested without a network. */
object LanSubnets {

    const val DEFAULT_MAX_HOSTS = 254

    fun ipv4ToLong(ip: String): Long? {
        val parts = ip.trim().split('.')
        if (parts.size != 4) return null
        var value = 0L
        for (part in parts) {
            if (part.isEmpty() || part.length > 3) return null
            val octet = part.toIntOrNull() ?: return null
            if (octet !in 0..255) return null
            value = (value shl 8) or octet.toLong()
        }
        return value
    }

    fun longToIpv4(value: Long): String {
        val clamped = value and 0xFFFFFFFFL
        return listOf(
            (clamped ushr 24) and 0xFF,
            (clamped ushr 16) and 0xFF,
            (clamped ushr 8) and 0xFF,
            clamped and 0xFF
        ).joinToString(".")
    }

    /**
     * Builds a bounded target list for [localIp].
     *
     * Networks wider than a /24 are clipped to the /24 this device sits in, because probing tens of
     * thousands of addresses is neither useful nor polite. [maxHosts] then caps the list again.
     * The device's own address is excluded: it is not a discovered peer.
     */
    fun targetFor(
        localIp: String,
        prefixLength: Int,
        gatewayIp: String? = null,
        maxHosts: Int = DEFAULT_MAX_HOSTS
    ): LanScanTarget? {
        val local = ipv4ToLong(localIp) ?: return null
        val prefix = prefixLength.coerceIn(0, 32)
        val scanPrefix = prefix.coerceIn(24, 30)
        val mask = if (scanPrefix == 0) 0L else (0xFFFFFFFFL shl (32 - scanPrefix)) and 0xFFFFFFFFL
        val network = local and mask
        val broadcast = network or (mask xor 0xFFFFFFFFL)
        val notes = mutableListOf<String>()

        if (prefix < scanPrefix) {
            notes += "This network is wider than a /24, so only ${longToIpv4(network)}/$scanPrefix " +
                "around this device was scanned."
        }

        val hosts = ArrayList<String>(minOf(broadcast - network - 1, maxHosts.toLong()).toInt())
        var truncated = false
        var address = network + 1
        while (address < broadcast) {
            if (hosts.size >= maxHosts) {
                truncated = true
                break
            }
            if (address != local) hosts += longToIpv4(address)
            address++
        }
        if (truncated) {
            notes += "Scan capped at $maxHosts addresses to keep it bounded."
        }

        return LanScanTarget(
            localIp = longToIpv4(local),
            prefixLength = scanPrefix,
            subnetLabel = "${longToIpv4(network)}/$scanPrefix",
            gatewayIp = gatewayIp,
            hosts = hosts,
            truncated = truncated,
            notes = notes
        )
    }
}

/**
 * One bounded, user-initiated pass over the local IPv4 subnet.
 *
 * Nothing here runs on its own: [scan] is called from the ViewModel behind an explicit tap, probes a
 * fixed list of addresses with a deadline, and keeps every result in memory only. MAC addresses are
 * read from the neighbour table the system exposes (empty on Android versions that block it) and are
 * never transmitted anywhere.
 */
class LanScannerEngine(
    /** Returns how the host answered (`ICMP`, `TCP 443`…) or null when it did not. */
    private val probe: suspend (String) -> String?,
    /** MAC lookup by IP, usually the kernel neighbour table, read once after probing. */
    private val neighborTable: () -> Map<String, String> = { emptyMap() },
    /** Reverse-DNS lookup; slow lookups are dropped rather than allowed to stall the scan. */
    private val hostnameLookup: suspend (String) -> String? = { null },
    private val nowMs: () -> Long = System::currentTimeMillis,
    private val dispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val concurrency: Int = DEFAULT_CONCURRENCY,
    private val perHostTimeoutMs: Long = DEFAULT_PER_HOST_TIMEOUT_MS,
    private val hostnameBudget: Int = DEFAULT_HOSTNAME_BUDGET
) {

    suspend fun scan(
        target: LanScanTarget,
        includeUnreachable: Boolean = false,
        onProgress: (scanned: Int, total: Int) -> Unit = { _, _ -> }
    ): LanScanResult {
        val startedAt = nowMs()
        val total = target.hosts.size
        val completed = AtomicInteger(0)

        val probes: List<Pair<String, String?>> = coroutineScope {
            val permits = Semaphore(concurrency.coerceAtLeast(1))
            target.hosts.map { ip ->
                async(dispatcher) {
                    permits.withPermit {
                        currentCoroutineContext().ensureActive()
                        val method = withTimeoutOrNull(perHostTimeoutMs) {
                            runCatching { probe(ip) }.getOrNull()
                        }
                        onProgress(completed.incrementAndGet(), total)
                        ip to method
                    }
                }
            }.awaitAll()
        }

        val neighbors = runCatching { neighborTable() }.getOrDefault(emptyMap())
        val hostnames = resolveHostnames(probes)
        val gateway = target.gatewayIp

        val devices = probes
            .filter { includeUnreachable || it.second != null }
            .map { (ip, method) ->
                LanDevice(
                    ip = ip,
                    mac = neighbors[ip],
                    hostname = hostnames[ip],
                    reachable = method != null,
                    method = method,
                    isGateway = ip == gateway
                )
            }
            .sortedWith(
                compareByDescending<LanDevice> { it.reachable }
                    .thenBy { LanSubnets.ipv4ToLong(it.ip) ?: Long.MAX_VALUE }
            )

        val notes = buildList {
            addAll(target.notes)
            if (!includeUnreachable) {
                add("Only devices that answered a probe are listed; silent hosts stay hidden.")
            }
            if (neighbors.isEmpty()) {
                add("No MAC addresses were readable — Android 10+ restricts the ARP/neighbour table.")
            } else {
                add("MAC addresses come from the system neighbour table and may be missing per device.")
            }
            add("Hostnames come from reverse DNS; unnamed devices are shown as IP only.")
        }

        return LanScanResult(
            target = target,
            devices = devices,
            probedHosts = probes.size,
            elapsedMs = (nowMs() - startedAt).coerceAtLeast(0L),
            notes = notes
        )
    }

    private suspend fun resolveHostnames(probes: List<Pair<String, String?>>): Map<String, String> {
        val reachable = probes.filter { it.second != null }.map { it.first }.take(hostnameBudget)
        if (reachable.isEmpty()) return emptyMap()
        return coroutineScope {
            reachable.map { ip ->
                async(dispatcher) {
                    val name = withTimeoutOrNull(HOSTNAME_TIMEOUT_MS) {
                        runCatching { hostnameLookup(ip) }.getOrNull()
                    }?.trim()?.takeIf { it.isNotEmpty() && it != ip }
                    ip to name
                }
            }.awaitAll().mapNotNull { (ip, name) -> name?.let { ip to it } }.toMap()
        }
    }

    companion object {
        const val DEFAULT_CONCURRENCY = 32
        const val DEFAULT_PER_HOST_TIMEOUT_MS = 1_200L
        const val DEFAULT_HOSTNAME_BUDGET = 24
        private const val HOSTNAME_TIMEOUT_MS = 600L
    }
}
