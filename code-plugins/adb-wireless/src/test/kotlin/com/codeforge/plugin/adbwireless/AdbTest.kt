package com.codeforge.plugin.adbwireless

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class AdbTest {

    @get:Rule
    val tmp = TemporaryFolder()

    @Test
    fun parsesDevices() {
        val out = """
            * daemon not running; starting now at tcp:5037
            * daemon started successfully
            List of devices attached
            127.0.0.1:41235        device product:husky model:Pixel_8_Pro device:husky transport_id:1
            adb-1A2B-xyz._adb-tls-connect._tcp unauthorized transport_id:2
        """.trimIndent()
        val devices = Adb.parseDevices(out)
        assertEquals(2, devices.size)
        assertEquals("Pixel 8 Pro", devices[0].model)
        assertTrue(devices[0].online)
        assertFalse(devices[1].online)
    }

    @Test
    fun parsesMdns() {
        val out = """
            List of discovered mdns services
            adb-1A2B-xyz	_adb-tls-pairing._tcp	192.168.1.20:37123
            adb-1A2B-xyz	_adb-tls-connect._tcp	192.168.1.20:41235
        """.trimIndent()
        val services = Adb.parseMdns(out)
        assertEquals(listOf(37_123, 41_235), services.map { it.port })
        assertTrue(services[0].pairing)
        assertTrue(services[1].connect)
    }

    @Test
    fun validatesAndBuildsCommands() {
        assertNull(Adb.validatePair("37123", "123456"))
        assertEquals("Der Kopplungscode hat 6 Ziffern", Adb.validatePair("37123", "12345"))
        assertEquals("Port fehlt oder ist ungültig", Adb.validatePair("99999", "123456"))
        assertEquals("adb pair '127.0.0.1:37123' '123456'", Adb.pairCommand("127.0.0.1", 37_123, " 123456 "))
        assertEquals("adb -s 'x' install -r -t '/a b.apk'", Adb.installCommand("x", "/a b.apk", true))
        assertTrue(Adb.succeeded("Successfully paired to 127.0.0.1:37123 [guid=adb-1]"))
        assertTrue(Adb.succeeded("connected to 127.0.0.1:41235"))
        assertFalse(Adb.succeeded("failed to connect to '127.0.0.1:1': Connection refused"))
    }

    @Test
    fun findsApksAndApplicationId() {
        val root = tmp.newFolder("p")
        File(root, "app/build.gradle.kts").apply { parentFile.mkdirs(); writeText("android { defaultConfig { applicationId = \"com.example.demo\" } }") }
        val apk = File(root, "app/build/outputs/apk/debug/app-debug.apk").apply { parentFile.mkdirs(); writeText("x") }
        File(root, "app/build/intermediates/apk/x.apk").apply { parentFile.mkdirs(); writeText("x") }
        val apks = Adb.findApks(root)
        assertEquals(listOf("app/build/outputs/apk/debug/app-debug.apk"), apks.map { it.label })
        assertEquals("com.example.demo", Adb.applicationIdFor(apk))
    }
}
