package com.codeforge.libs.terminal_engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class PreviewGlibcTest {
    @Test
    fun `hosts lists resolved names`() {
        val content = PreviewGlibc.hostsFileContent(listOf("repo1.maven.org", "dl.google.com")) { host ->
            if (host == "repo1.maven.org") listOf("1.2.3.4", "") else error("offline")
        }
        val expected = listOf("127.0.0.1 localhost", "::1 localhost", "1.2.3.4 repo1.maven.org").joinToString("\n", postfix = "\n")
        assertEquals(expected, content)
    }

    @Test
    fun `hosts null when offline`() {
        assertNull(PreviewGlibc.hostsFileContent(listOf("a.example")) { emptyList() })
    }

    @Test
    fun `properties use app paths`() {
        val props = PreviewGlibc.systemProperties("/data/user/0/app/files/home", File("/tmp/x"), File("/tmp/x/hosts"))
        assertEquals("/data/user/0/app/files/home", props["user.home"])
        assertEquals("/tmp/x", props["java.io.tmpdir"])
        assertEquals("/tmp/x/hosts", props["jdk.net.hosts.file"])
        assertTrue("jdk.net.hosts.file" !in PreviewGlibc.systemProperties("/h", File("/t"), null))
    }
}
