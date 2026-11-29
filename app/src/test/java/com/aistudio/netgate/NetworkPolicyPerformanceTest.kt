package com.aistudio.netgate

import com.aistudio.netgate.data.model.WebsiteFilterMode
import com.aistudio.netgate.data.model.YouTubeRestrictedMode
import com.aistudio.netgate.service.AdBlockMatcherSnapshot
import com.aistudio.netgate.service.policy.NetworkPolicy
import com.aistudio.netgate.service.policy.NetworkPolicyEngine
import com.aistudio.netgate.service.policy.PolicyContext
import com.aistudio.netgate.service.policy.PolicyDecision
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.lang.management.ManagementFactory

/**
 * Cost of a policy decision per request.
 *
 * The interesting property is the work done for the common case: a domain that no rule matches
 * still has to be normalized and checked against every rule layer before it is allowed. The
 * benchmark reports CPU and allocation per decision so the layers can be compared before/after.
 */
class NetworkPolicyPerformanceTest {

    private val threads = ManagementFactory.getThreadMXBean() as com.sun.management.ThreadMXBean

    // ---------------------------------------------------------------- fixtures

    private fun rules(count: Int, prefix: String): Set<String> =
        (0 until count).mapTo(HashSet(count)) { "$prefix$it.example.com" }

    /** Rule-heavy policy: no rule matches [probe], so evaluation reaches the default allow. */
    private fun ruleHeavyPolicy(): NetworkPolicy = NetworkPolicy(
        websiteFilterMode = WebsiteFilterMode.BLOCKLIST,
        whitelistedDomains = rules(500, "allow"),
        blockedDomains = rules(500, "deny"),
        isAdBlockerEnabled = true,
        adMatcherSnapshot = AdBlockMatcherSnapshot(
            blockedDomains = rules(2_000, "ad"),
            exceptionDomains = rules(100, "ok")
        ),
        isSafeSearchEnabled = true,
        youtubeRestrictedMode = YouTubeRestrictedMode.MODERATE
    )

    private fun plainPolicy(): NetworkPolicy = NetworkPolicy(
        websiteFilterMode = WebsiteFilterMode.OFF,
        isAdBlockerEnabled = false
    )

    private val probe = "cdn.edge.video.example.org"
    private val firewallContext = PolicyContext.forFirewall(protocol = "DNS")

    // ---------------------------------------------------------------- helpers

    private class Stats(val nanosPerOp: Double, val bytesPerOp: Double)

    /** Keeps a result reachable so the JIT cannot delete the work being measured. */
    @Volatile
    private var sink: Any? = null

    private fun measure(iterations: Int, block: () -> Unit): Stats {
        repeat(iterations / 10) { block() }
        var bestNanos = Double.MAX_VALUE
        var bytesPerOp = 0.0
        repeat(3) {
            val beforeBytes = threads.currentThreadAllocatedBytes
            val start = System.nanoTime()
            repeat(iterations) { block() }
            val elapsed = System.nanoTime() - start
            val bytes = threads.currentThreadAllocatedBytes - beforeBytes
            bestNanos = minOf(bestNanos, elapsed.toDouble() / iterations)
            bytesPerOp = bytes.toDouble() / iterations
        }
        assertTrue("sink must stay live", sink != null || iterations == 0)
        return Stats(bestNanos, bytesPerOp)
    }

    /** Same as [measure] but hands the iteration index to the block, for rotating inputs. */
    private fun measureIndexed(iterations: Int, block: (Int) -> Unit): Stats {
        repeat(iterations / 10) { block(it) }
        var bestNanos = Double.MAX_VALUE
        var bytesPerOp = 0.0
        repeat(3) {
            val beforeBytes = threads.currentThreadAllocatedBytes
            val start = System.nanoTime()
            for (i in 0 until iterations) block(i)
            val elapsed = System.nanoTime() - start
            val bytes = threads.currentThreadAllocatedBytes - beforeBytes
            bestNanos = minOf(bestNanos, elapsed.toDouble() / iterations)
            bytesPerOp = bytes.toDouble() / iterations
        }
        return Stats(bestNanos, bytesPerOp)
    }

    private fun report(label: String, stats: Stats) {
        println("policy %-34s %8.2f us  %7.0f B".format(label, stats.nanosPerOp / 1_000.0, stats.bytesPerOp))
    }

    // ---------------------------------------------------------------- correctness retained

    @Test
    fun `rule precedence and layers are unchanged`() {
        val policy = NetworkPolicy(
            websiteFilterMode = WebsiteFilterMode.BLOCKLIST,
            whitelistedDomains = setOf("music.youtube.com"),
            blockedDomains = setOf("youtube.com", "malware.example.com"),
            isAdBlockerEnabled = true,
            adMatcherSnapshot = AdBlockMatcherSnapshot(
                blockedDomains = setOf("doubleclick.net"),
                exceptionDomains = emptySet()
            )
        )
        val ctx = PolicyContext.forFirewall()
        assertTrue(NetworkPolicyEngine.evaluate("https://youtube.com/feed", ctx, policy) is PolicyDecision.Block)
        // A more specific allow overrides the broader block.
        assertTrue(NetworkPolicyEngine.evaluate("music.youtube.com", ctx, policy) is PolicyDecision.Allow)
        // A more specific block still wins over a broader allow.
        val nested = policy.copy(
            whitelistedDomains = setOf("example.com"),
            blockedDomains = setOf("ads.example.com")
        )
        assertTrue(NetworkPolicyEngine.evaluate("ads.example.com", ctx, nested) is PolicyDecision.Block)
        assertTrue(NetworkPolicyEngine.evaluate("shop.example.com", ctx, nested) is PolicyDecision.Allow)
        // Ad block, DoH canary and app firewall still fire.
        assertTrue(NetworkPolicyEngine.evaluate("cdn.doubleclick.net", ctx, policy) is PolicyDecision.Block)
        assertTrue(
            NetworkPolicyEngine.evaluate("use-application-dns.net", ctx, policy) is PolicyDecision.Block
        )
        val appBlocked = policy.copy(blockedUids = setOf(10123))
        assertTrue(
            NetworkPolicyEngine.evaluate(
                "example.org",
                PolicyContext.forFirewall(appUid = 10123),
                appBlocked
            ) is PolicyDecision.Block
        )
        // Uppercase, trailing dot, port and scheme all normalize to the same rule.
        assertTrue(NetworkPolicyEngine.evaluate("WWW.YouTube.COM.:443", ctx, policy) is PolicyDecision.Block)
        assertTrue(NetworkPolicyEngine.evaluate("https://youtube.com:443/watch?v=1", ctx, policy) is PolicyDecision.Block)

        // A same-domain ALLOW and BLOCK tie still resolves to ALLOW.
        val tie = policy.copy(whitelistedDomains = setOf("tie.example"), blockedDomains = setOf("tie.example"))
        assertEquals(
            NetworkPolicy.ResolvedRuleAction.ALLOW,
            tie.resolveWebsiteRuleAction("tie.example")
        )
        // Normalized and un-normalized entry points agree for every shape of host.
        for (host in listOf("cdn.edge.video.example.org", "YouTube.com", "a.b.c", "org", "x.y.z.:80")) {
            assertEquals(
                "rule walk must agree for $host",
                tie.resolveWebsiteRuleAction(host),
                tie.resolveNormalizedAction(
                    com.aistudio.netgate.service.policy.DomainNormalizer.normalizeHost(host)
                )
            )
        }
        // Subdomains match a parent rule; a look-alike suffix does not.
        assertEquals(
            NetworkPolicy.ResolvedRuleAction.BLOCK,
            policy.resolveWebsiteRuleAction("deep.sub.youtube.com")
        )
        assertNull(policy.resolveWebsiteRuleAction("notyoutube.com"))

        // Canary and passthrough matching keep their parent-domain semantics, and do not match a
        // host that merely contains the pattern.
        assertTrue(com.aistudio.netgate.service.DnsPacketFilter.isInternalBypassCanary("use-application-dns.net"))
        assertTrue(com.aistudio.netgate.service.DnsPacketFilter.isInternalBypassCanary("A.use-application-dns.net."))
        assertTrue(!com.aistudio.netgate.service.DnsPacketFilter.isInternalBypassCanary("use-application-dns.net.evil.com"))
        assertTrue(!com.aistudio.netgate.service.DnsPacketFilter.isInternalBypassCanary("example.org"))
        assertTrue(policy.adMatcherSnapshot.isEssentialPassthrough("mtalk.google.com"))
        assertTrue(policy.adMatcherSnapshot.isEssentialPassthrough("Mtalk.Google.com."))
        assertTrue(!policy.adMatcherSnapshot.isEssentialPassthrough("mtalk.google.com.evil.net"))
        assertTrue(!policy.adMatcherSnapshot.isEssentialPassthrough("ads7.example.com"))
    }

    @Test
    fun `policy updates never reuse the previous snapshot's decisions`() {
        val ctx = PolicyContext.forFirewall()
        val allowed = NetworkPolicy(
            websiteFilterMode = WebsiteFilterMode.BLOCKLIST,
            blockedDomains = setOf("other.example")
        )
        assertTrue(NetworkPolicyEngine.evaluate("shop.example", ctx, allowed) is PolicyDecision.Allow)
        // Same rule sets, one host added: a new snapshot must not answer from the old memo.
        val blocked = allowed.copy(blockedDomains = setOf("other.example", "shop.example"))
        assertTrue(NetworkPolicyEngine.evaluate("shop.example", ctx, blocked) is PolicyDecision.Block)
        assertTrue(NetworkPolicyEngine.evaluate("shop.example", ctx, allowed) is PolicyDecision.Allow)

        // Swapping the published snapshot mid-traffic flips the answer immediately for both
        // directions, and a decision is always consistent with the snapshot the reader took.
        val ref = java.util.concurrent.atomic.AtomicReference(allowed)
        val stop = java.util.concurrent.atomic.AtomicBoolean(false)
        val writer = Thread {
            var flip = false
            while (!stop.get()) {
                ref.set(if (flip) blocked else allowed)
                flip = !flip
            }
        }
        val bad = java.util.concurrent.atomic.AtomicInteger(0)
        writer.start()
        val readers = (0 until 4).map {
            Thread {
                repeat(2_000) {
                    val snapshot = ref.get()
                    val decision = NetworkPolicyEngine.evaluate("shop.example", ctx, snapshot)
                    val expectedBlock = "shop.example" in snapshot.blockedDomains
                    if (expectedBlock != (decision is PolicyDecision.Block)) bad.incrementAndGet()
                    if (NetworkPolicyEngine.resolveTargetHost("shop.example", ctx, snapshot) != "shop.example") {
                        bad.incrementAndGet()
                    }
                }
            }
        }
        readers.forEach { it.start() }
        readers.forEach { it.join() }
        stop.set(true)
        writer.join()
        assertEquals(0, bad.get())
    }

    // ---------------------------------------------------------------- cost report

    @Test
    fun `report policy evaluation cost`() {
        val iterations = 50_000
        val plain = plainPolicy()
        val heavy = ruleHeavyPolicy()

        report("evaluate allow (no rules)", measure(iterations) {
            sink = NetworkPolicyEngine.evaluate(probe, firewallContext, plain)
        })
        report("evaluate allow (1000 rules)", measure(iterations) {
            sink = NetworkPolicyEngine.evaluate(probe, firewallContext, heavy)
        })
        report("evaluate block (ad list hit)", measure(iterations) {
            sink = NetworkPolicyEngine.evaluate("ads7.example.com", firewallContext, heavy)
        })
        report("resolveTargetHost (safe search on)", measure(iterations) {
            sink = NetworkPolicyEngine.resolveTargetHost(probe, firewallContext, heavy)
        })
        report("resolveTargetHost (safe search off)", measure(iterations) {
            sink = NetworkPolicyEngine.resolveTargetHost(probe, firewallContext, plain)
        })
        report("proxy connection (eval + target)", measure(iterations) {
            val decision = NetworkPolicyEngine.evaluate(probe, firewallContext, plain)
            sink = NetworkPolicyEngine.resolveTargetHost(probe, firewallContext, plain)
            sink = decision
        })
        report("proxy connection (1000 rules)", measure(iterations) {
            val decision = NetworkPolicyEngine.evaluate(probe, firewallContext, heavy)
            sink = NetworkPolicyEngine.resolveTargetHost(probe, firewallContext, heavy)
            sink = decision
        })
        report("dns query (eval + safesearch)", measure(iterations) {
            val decision = NetworkPolicyEngine.evaluate(probe, firewallContext, heavy)
            sink = NetworkPolicyEngine.resolveSafeSearchRewrite(probe, firewallContext, heavy)
            sink = decision
        })
        // Cold: every host is new to the policy, so each decision takes the full rule walk.
        val uniqueHosts = Array(iterations) { "h$it.edge.video.example.org" }
        report("evaluate allow (1000 rules, cold)", measureIndexed(iterations) { i ->
            sink = NetworkPolicyEngine.evaluate(uniqueHosts[i], firewallContext, heavy)
        })
        report("normalizeHost (already clean)", measure(iterations) {
            sink = com.aistudio.netgate.service.policy.DomainNormalizer.normalizeHost(probe)
        })
        report("normalizeHost (raw uppercase url)", measure(iterations) {
            sink = com.aistudio.netgate.service.policy.DomainNormalizer.normalizeHost(
                "  HTTPS://WWW.Example.ORG:8080/path?q=1  "
            )
        })
    }
}
