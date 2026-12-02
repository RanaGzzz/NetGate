package com.aistudio.netgate

import com.aistudio.netgate.data.network.MagicPacket
import com.aistudio.netgate.data.network.WakeOnLanSender
import com.aistudio.netgate.data.network.WolConfig
import com.aistudio.netgate.data.network.WolDevice
import com.aistudio.netgate.data.network.WolDeviceCodec
import com.aistudio.netgate.data.network.WolField
import com.aistudio.netgate.data.network.WolTransport
import com.aistudio.netgate.data.network.WolValidation
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WakeOnLanTest {

    @Test
    fun `MAC addresses normalize across common formats`() {
        assertEquals("aa:bb:cc:dd:ee:ff", WolConfig.normalizeMac("AA:BB:CC:DD:EE:FF"))
        assertEquals("aa:bb:cc:dd:ee:ff", WolConfig.normalizeMac("aa-bb-cc-dd-ee-ff"))
        assertEquals("aa:bb:cc:dd:ee:ff", WolConfig.normalizeMac("aabb.ccdd.eeff"))
        assertEquals("aa:bb:cc:dd:ee:ff", WolConfig.normalizeMac("aabbccddeeff"))
        assertEquals("aa:bb:cc:dd:ee:ff", WolConfig.normalizeMac("  AA BB CC DD EE FF  "))
        assertNull(WolConfig.normalizeMac("aa:bb:cc:dd:ee"))
        assertNull(WolConfig.normalizeMac("gg:bb:cc:dd:ee:ff"))
        assertNull(WolConfig.normalizeMac(""))
    }

    @Test
    fun `magic packet is six FF bytes followed by sixteen MAC repeats`() {
        val packet = MagicPacket.build("AA:BB:CC:DD:EE:FF")!!
        assertEquals(102, packet.size)
        val mac = byteArrayOf(
            0xAA.toByte(), 0xBB.toByte(), 0xCC.toByte(),
            0xDD.toByte(), 0xEE.toByte(), 0xFF.toByte()
        )
        assertArrayEquals(ByteArray(6) { 0xFF.toByte() }, packet.copyOfRange(0, 6))
        for (repeat in 0 until 16) {
            assertArrayEquals(
                mac,
                packet.copyOfRange(6 + repeat * 6, 12 + repeat * 6)
            )
        }
        assertNull(MagicPacket.build("not-a-mac"))
    }

    @Test
    fun `valid configuration fills defaults and normalizes the MAC`() {
        val validation = WolConfig.validate(
            id = null,
            name = "  Living   room PC ",
            mac = "aa-bb-cc-dd-ee-ff",
            broadcast = "",
            port = "9"
        )
        val device = (validation as WolValidation.Valid).device
        assertEquals("Living room PC", device.name)
        assertEquals("aa:bb:cc:dd:ee:ff", device.mac)
        assertNull(device.broadcastAddress)
        assertEquals(9, device.port)
        assertEquals("255.255.255.255:9", device.endpointLabel)
        assertTrue(device.id.isNotBlank())
    }

    @Test
    fun `configuration validation names the offending field`() {
        fun field(name: String, mac: String, broadcast: String, port: String): WolField =
            (WolConfig.validate(null, name, mac, broadcast, port) as WolValidation.Invalid).field

        assertEquals(WolField.NAME, field("", "aa:bb:cc:dd:ee:ff", "", "9"))
        assertEquals(WolField.NAME, field("x".repeat(41), "aa:bb:cc:dd:ee:ff", "", "9"))
        assertEquals(WolField.MAC, field("PC", "aa:bb", "", "9"))
        assertEquals(WolField.BROADCAST, field("PC", "aa:bb:cc:dd:ee:ff", "http://x", "9"))
        assertEquals(WolField.BROADCAST, field("PC", "aa:bb:cc:dd:ee:ff", "192.168.1.999", "9"))
        assertEquals(WolField.PORT, field("PC", "aa:bb:cc:dd:ee:ff", "", "0"))
        assertEquals(WolField.PORT, field("PC", "aa:bb:cc:dd:ee:ff", "", "70000"))
        assertEquals(WolField.PORT, field("PC", "aa:bb:cc:dd:ee:ff", "", ""))
    }

    @Test
    fun `duplicate MAC is rejected unless editing the same device`() {
        val existing = WolDevice(id = "one", name = "Office", mac = "aa:bb:cc:dd:ee:ff")

        val duplicate = WolConfig.validate(
            id = null,
            name = "Other",
            mac = "AA:BB:CC:DD:EE:FF",
            broadcast = "",
            port = "9",
            existing = listOf(existing)
        )
        assertTrue(duplicate is WolValidation.Invalid)
        assertEquals(WolField.MAC, (duplicate as WolValidation.Invalid).field)

        val edit = WolConfig.validate(
            id = "one",
            name = "Office renamed",
            mac = "AA:BB:CC:DD:EE:FF",
            broadcast = "",
            port = "9",
            existing = listOf(existing)
        )
        assertTrue(edit is WolValidation.Valid)
    }

    @Test
    fun `broadcasts accept IPv4 and hostnames only`() {
        assertTrue(WolConfig.isPlausibleBroadcast("192.168.1.255"))
        assertTrue(WolConfig.isPlausibleBroadcast("broadcast.lan"))
        assertFalse(WolConfig.isPlausibleBroadcast(""))
        assertFalse(WolConfig.isPlausibleBroadcast("192.168.1.999"))
        assertFalse(WolConfig.isPlausibleBroadcast("has space.lan"))
        assertFalse(WolConfig.isPlausibleBroadcast("http://host"))
        assertFalse(WolConfig.isPlausibleBroadcast("-bad.lan"))
    }

    @Test
    fun `device list codec round trips awkward names`() {
        val devices = listOf(
            WolDevice(
                id = "id-1",
                name = "PC | upstairs \\ new\nline",
                mac = "aa:bb:cc:dd:ee:ff",
                broadcastAddress = "192.168.1.255",
                port = 7
            ),
            WolDevice(id = "id-2", name = "NAS", mac = "11:22:33:44:55:66")
        )

        val decoded = WolDeviceCodec.decode(WolDeviceCodec.encode(devices))

        assertEquals(devices, decoded)
    }

    @Test
    fun `codec skips malformed rows instead of dropping the list`() {
        val raw = listOf(
            "id|PC|aa:bb:cc:dd:ee:ff|192.168.1.255|9",
            "broken row without fields",
            "id2|Bad MAC|zz:zz:zz:zz:zz:zz||not-a-port"
        ).joinToString("\n")

        val decoded = WolDeviceCodec.decode(raw)

        assertEquals(1, decoded.size)
        assertEquals("PC", decoded[0].name)
        assertEquals(9, decoded[0].port)
        assertEquals(emptyList<WolDevice>(), WolDeviceCodec.decode(null))
        assertEquals(emptyList<WolDevice>(), WolDeviceCodec.decode("  "))
    }

    @Test
    fun `sender reports the packet and endpoint it used`() = runTest {
        var captured: Triple<ByteArray, String, Int>? = null
        val sender = WakeOnLanSender(
            transport = WolTransport { packet, address, port ->
                captured = Triple(packet, address, port)
            },
            nowMs = { 0L }
        )

        val result = sender.send(WolDevice(id = "1", name = "Desktop", mac = "aa:bb:cc:dd:ee:ff", port = 7))

        assertTrue(result.success)
        assertEquals(102, captured!!.first.size)
        assertEquals("255.255.255.255", captured!!.second)
        assertEquals(7, captured!!.third)
        assertTrue(result.message.contains("Sent 102-byte magic packet"))
        assertEquals(102, result.bytesSent)
    }

    @Test
    fun `sender uses the saved broadcast address`() = runTest {
        var address: String? = null
        val sender = WakeOnLanSender(
            transport = WolTransport { _, target, _ -> address = target },
            nowMs = { 0L }
        )

        val result = sender.send(
            WolDevice(
                id = "1",
                name = "NAS",
                mac = "11:22:33:44:55:66",
                broadcastAddress = "192.168.0.255",
                port = 9
            )
        )

        assertTrue(result.success)
        assertEquals("192.168.0.255", address)
        assertEquals("192.168.0.255", result.address)
    }

    @Test
    fun `transport failure is reported without throwing`() = runTest {
        val sender = WakeOnLanSender(
            transport = WolTransport { _, _, _ -> error("network is unreachable") },
            nowMs = { 0L }
        )

        val result = sender.send(WolDevice(id = "1", name = "Desktop", mac = "aa:bb:cc:dd:ee:ff"))

        assertFalse(result.success)
        assertEquals(0, result.bytesSent)
        assertTrue(result.message.contains("network is unreachable"))
    }

    @Test
    fun `invalid stored MAC sends nothing`() = runTest {
        var sent = false
        val sender = WakeOnLanSender(
            transport = WolTransport { _, _, _ -> sent = true },
            nowMs = { 0L }
        )

        val result = sender.send(WolDevice(id = "1", name = "Broken", mac = "not-a-mac"))

        assertFalse(result.success)
        assertFalse(sent)
        assertTrue(result.message.contains("not valid"))
    }
}
