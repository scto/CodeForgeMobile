/**
 * Modul: :feature:composepreview
 * @author Thomas Schmid
 */
package com.codeforge.feature.composepreview

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class KotlincWarmupTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private val sep = File.pathSeparator

    @Test
    fun `profile round trip`() {
        val profile = WarmupProfile("/a.jar$sep/b.jar", "/plugin.jar", "/bt/lib/d8.jar")
        assertEquals(profile, KotlincWarmup.decode(KotlincWarmup.encode(profile)))
        val noD8 = profile.copy(d8Jar = null)
        assertEquals(noD8, KotlincWarmup.decode(KotlincWarmup.encode(noD8)))
    }

    @Test
    fun `decode rejects incomplete`() {
        assertNull(KotlincWarmup.decode(""))
        assertNull(KotlincWarmup.decode("classpath=/a.jar\n"))
        assertNull(KotlincWarmup.decode("plugin=/p.jar\nclasspath=\n"))
    }

    @Test
    fun `usable only if files exist`() {
        val profile = WarmupProfile("/a.jar$sep/b.jar", "/plugin.jar")
        assertTrue(KotlincWarmup.isUsable(profile) { true })
        assertFalse(KotlincWarmup.isUsable(profile) { it != "/b.jar" })
        assertFalse(KotlincWarmup.isUsable(profile) { it != "/plugin.jar" })
    }

    @Test
    fun `compile keeps d8 jar`() {
        val old = WarmupProfile("/old.jar", "/p.jar", "/d8.jar")
        assertEquals(WarmupProfile("/new.jar", "/p2.jar", "/d8.jar"), KotlincWarmup.withCompile(old, "/new.jar", "/p2.jar"))
        assertEquals(WarmupProfile("/new.jar", "/p.jar"), KotlincWarmup.withCompile(null, "/new.jar", "/p.jar"))
        assertNull(KotlincWarmup.withD8(null, "/d8.jar"))
        assertEquals("/d8b.jar", KotlincWarmup.withD8(old, "/d8b.jar")?.d8Jar)
    }

    @Test
    fun `java major from release`() {
        assertEquals(21, KotlincWarmup.javaMajor(listOf("IMPLEMENTOR=x", "JAVA_VERSION=21.0.5").joinToString("\n")))
        assertEquals(17, KotlincWarmup.javaMajor("JAVA_VERSION=\"17\""))
        assertEquals(8, KotlincWarmup.javaMajor("JAVA_VERSION=\"1.8.0_402\""))
        assertEquals(25, KotlincWarmup.javaMajor("JAVA_VERSION=\"25-ea\""))
        assertNull(KotlincWarmup.javaMajor("OS_NAME=\"Linux\""))
    }

    @Test
    fun `cds needs jdk 19 and space`() {
        val archive = File("/c/kotlinc-daemon.jsa")
        val plenty = KotlincWarmup.CDS_MIN_FREE_BYTES
        assertEquals(
            listOf("-XX:+AutoCreateSharedArchive", "-XX:SharedArchiveFile=${archive.absolutePath}"),
            KotlincWarmup.cdsFlags(21, archive, plenty),
        )
        assertTrue(KotlincWarmup.cdsFlags(17, archive, plenty).isEmpty())
        assertTrue(KotlincWarmup.cdsFlags(null, archive, plenty).isEmpty())
        assertTrue(KotlincWarmup.cdsFlags(21, archive, plenty - 1).isEmpty())
    }

    @Test
    fun `store remembers profile`() {
        val dir = tempFolder.newFolder("warm")
        val store = KotlincWarmupStore(dir)
        assertNull(store.load())
        store.rememberD8(File("/d8.jar"))
        assertNull(store.load())
        store.rememberCompile("/a.jar", "/p.jar")
        store.rememberD8(File("/bt/d8.jar"))
        assertEquals(WarmupProfile("/a.jar", "/p.jar", File("/bt/d8.jar").absolutePath), store.load())
        val file = File(dir, KotlincWarmup.PROFILE_FILE)
        val stamp = file.lastModified() - 10_000
        file.setLastModified(stamp)
        store.rememberCompile("/a.jar", "/p.jar")
        assertEquals(stamp, file.lastModified())
    }

    @Test
    fun `stub is composable`() {
        assertTrue(KotlincWarmup.STUB_SOURCE.startsWith("package cfwarmup"))
        assertTrue(KotlincWarmup.STUB_SOURCE.contains("@Composable"))
        assertTrue(KotlincWarmup.STUB_SOURCE.contains("\$label \$it"))
    }
}
