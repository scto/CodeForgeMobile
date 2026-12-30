package com.codeforge.core.data.repository

import com.codeforge.core.testing.TestRes
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class GitSshTest {

    @get:Rule
    val tmp = TemporaryFolder()

    @Test
    fun detectsSshUrls() {
        assertTrue(GitSsh.isSshUrl("git@github.com:scto/CodeForgeMobile.git"))
        assertTrue(GitSsh.isSshUrl("ssh://git@gitlab.com:22/a/b.git"))
        assertFalse(GitSsh.isSshUrl("https://github.com/scto/x.git"))
        assertFalse(GitSsh.isSshUrl("/storage/emulated/0/repo"))
        assertFalse(GitSsh.isSshUrl(null))
    }

    @Test
    fun generatesEd25519Pair() {
        TestRes.install()
        val ssh = tmp.newFolder(".ssh")
        assertNull(GitSsh.publicKey(ssh))
        val key = GitSsh.generate(ssh, "t@example.org", overwrite = false)
        assertTrue(key.text, key.text.startsWith("ssh-ed25519 "))
        assertTrue(key.text.endsWith("t@example.org"))
        assertTrue(File(ssh, "id_ed25519").readText().contains("OPENSSH PRIVATE KEY"))
        assertEquals(key, GitSsh.publicKey(ssh))
        val again = runCatching { GitSsh.generate(ssh, "x", overwrite = false) }
        assertTrue(again.isFailure)
        assertTrue(GitSsh.generate(ssh, "neu", overwrite = true).text.endsWith("neu"))
    }

    @Test
    fun sessionFactoryBuilds() {
        val ssh = tmp.newFolder("home", ".ssh")
        val factory = GitSsh.sessionFactory(ssh)
        assertEquals(ssh, factory.sshDirectory)
    }
}
