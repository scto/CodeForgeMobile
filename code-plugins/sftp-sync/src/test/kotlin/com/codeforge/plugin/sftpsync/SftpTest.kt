package com.codeforge.plugin.sftpsync

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SftpTest {
    private val c = SftpConfig(host = "srv", user = "me", port = 2222, remotePath = "/var/www/app", exclude = listOf(".git", "build"))

    @Test
    fun `quotes single quotes`() {
        assertEquals("'it'\\''s'", SftpCommands.q("it's"))
    }

    @Test
    fun `upload dir uses rsync with excludes and scp fallback`() {
        val cmd = SftpCommands.uploadDir(c, "/p", "/var/www/app")
        assertTrue(cmd.startsWith("ssh -p 2222 'me@srv' 'mkdir -p '\\''/var/www/app'\\'''"))
        assertTrue("--exclude='.git' --exclude='build'" in cmd)
        assertTrue("'/p/' 'me@srv:/var/www/app/'" in cmd)
        assertTrue("scp -r -P 2222 '/p'/. 'me@srv:/var/www/app/'" in cmd)
    }

    @Test
    fun `remote path for relative`() {
        assertEquals("/var/www/app/src/a.kt", SftpCommands.remote(c, "src/a.kt"))
        assertEquals("/var/www/app", SftpCommands.remote(c, ""))
    }

    @Test
    fun `project file overrides settings`() {
        val base = SftpConfigs.fromSettings(mapOf("host" to "a", "port" to "x", "remotePath" to "/r/", "exclude" to "build, .git").withDefault { "" }::getValue)
        assertEquals(22, base.port)
        assertEquals(listOf("build", ".git"), base.exclude)
        val merged = SftpConfigs.merge(base, """{"host":"b","exclude":["out"],"deleteRemote":true}""")
        assertEquals(SftpConfig(host = "b", remotePath = "/r", exclude = listOf("out"), deleteRemote = true), merged)
        assertEquals(listOf("Server", "Zielordner"), SftpConfig().missing())
    }
}
