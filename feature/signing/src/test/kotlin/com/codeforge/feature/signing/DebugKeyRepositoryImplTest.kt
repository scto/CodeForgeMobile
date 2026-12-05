package com.codeforge.feature.signing

import com.codeforge.core.domain.security.SecretStorage
import java.io.File
import java.security.KeyStore
import java.security.cert.X509Certificate
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class DebugKeyRepositoryImplTest {

    @get:Rule
    val tmp = TemporaryFolder()

    private val secrets = object : SecretStorage {
        val map = mutableMapOf<String, String>()
        override suspend fun storeSecret(key: String, secret: String) { map[key] = secret }
        override suspend fun getSecret(key: String): String? = map[key]
        override suspend fun removeSecret(key: String) { map.remove(key) }
    }

    private fun repo() = DebugKeyRepositoryImpl(
        tmp.root.resolve("keystores"),
        tmp.root.resolve("home/.android"),
        tmp.root.resolve("home/.gradle/init.d"),
        secrets,
    )

    @Test
    fun generatesDebugKey() {
        val file = tmp.root.resolve("d.keystore")
        DebugKeystoreGenerator.generate(file)
        val store = KeyStore.getInstance("PKCS12")
        file.inputStream().use { store.load(it, "android".toCharArray()) }
        val cert = store.getCertificate("androiddebugkey") as X509Certificate
        cert.verify(cert.publicKey)
        assertTrue(cert.subjectX500Principal.name.contains("CN=Android Debug"))
        assertTrue(store.getKey("androiddebugkey", "android".toCharArray()) != null)
        assertTrue(DebugKeystoreGenerator.isReadable(file))
    }

    @Test
    fun ensureDefaultSetsUp() = runTest {
        assertEquals("debug.keystore", repo().ensureDefault().getOrThrow())
        assertTrue(tmp.root.resolve("keystores/debug.keystore").isFile)
        assertTrue(tmp.root.resolve("home/.android/debug.keystore").isFile)
        assertTrue(tmp.root.resolve("home/.gradle/init.d/codeforge-debug-signing.gradle").readText().contains("key.properties"))
        assertEquals("android", secrets.map["keystore_debug.keystore_storepass"])
    }

    @Test
    fun adoptsExistingKey() = runTest {
        val existing = tmp.root.resolve("home/.android/debug.keystore")
        DebugKeystoreGenerator.generate(existing)
        repo().ensureDefault().getOrThrow()
        assertTrue(existing.readBytes().contentEquals(tmp.root.resolve("keystores/debug.keystore").readBytes()))
    }

    @Test
    fun installsInProject() = runTest {
        val project = tmp.newFolder("app")
        File(project, ".gitignore").writeText("/build\n")
        repo().installInProject(project.path).getOrThrow()
        repo().installInProject(project.path).getOrThrow()
        assertTrue(File(project, "debug.keystore").isFile)
        assertTrue(File(project, "key.properties").readText().contains("keyAlias=androiddebugkey"))
        val ignore = File(project, ".gitignore").readText()
        assertTrue(ignore.startsWith("/build\n\n# CodeForge-Signatur"))
        assertTrue(ignore.contains("#debug.keystore\n#key.properties"))
        assertEquals(1, Regex("CodeForge-Signatur").findAll(ignore).count())
    }

    @Test
    fun secondDebugKeyGetsNewName() = runTest {
        val r = repo()
        r.ensureDefault().getOrThrow()
        assertEquals("debug-2.keystore", r.createDebugKeystore().getOrThrow())
        assertFalse(secrets.map["keystore_debug-2.keystore_storepass"].isNullOrEmpty())
    }
}
