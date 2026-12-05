// Modul: :feature:signing
package com.codeforge.feature.signing

import android.content.Context
import com.codeforge.core.domain.repository.DebugKeyRepository
import com.codeforge.core.domain.security.SecretStorage
import com.codeforge.libs.terminal_engine.TermuxEnvironment
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** Standard-Debug-Key: anlegen bzw. übernehmen, für Gradle einrichten und in Projekte kopieren. */
@Singleton
class DebugKeyRepositoryImpl internal constructor(
    private val keystoresDir: File,
    private val androidUserHome: File,
    private val gradleInitDir: File,
    private val secretStorage: SecretStorage,
) : DebugKeyRepository {

    private val lock = Mutex()

    @Inject
    constructor(
        @ApplicationContext context: Context,
        secretStorage: SecretStorage,
    ) : this(
        File(context.filesDir, "keystores"),
        File(TermuxEnvironment.androidUserHome),
        File(TermuxEnvironment.gradleInitDir),
        secretStorage,
    )

    override suspend fun ensureDefault(): Result<String> = withContext(Dispatchers.IO) {
        lock.withLock { runCatching { ensureDefaultLocked() } }
    }

    override suspend fun createDebugKeystore(): Result<String> = withContext(Dispatchers.IO) {
        lock.withLock {
            runCatching {
                if (!defaultFile().isFile) return@runCatching ensureDefaultLocked()
                val target = generateSequence(2) { it + 1 }
                    .map { File(keystoresDir, "debug-$it.keystore") }
                    .first { !it.exists() }
                DebugKeystoreGenerator.generate(target)
                rememberPasswords(target.name)
                target.name
            }
        }
    }

    override suspend fun installInProject(projectRoot: String): Result<Unit> = withContext(Dispatchers.IO) {
        lock.withLock {
            runCatching {
                val root = File(projectRoot)
                require(root.isDirectory) { "Projektordner fehlt: $projectRoot" }
                ensureDefaultLocked()
                val key = File(root, PROJECT_KEYSTORE)
                if (!key.exists()) defaultFile().copyTo(key)
                val properties = File(root, KEY_PROPERTIES)
                if (!properties.exists()) properties.writeText(KEY_PROPERTIES_CONTENT)
                val gitignore = File(root, ".gitignore")
                val current = gitignore.takeIf { it.isFile }?.readText()
                val updated = withSigningEntries(current)
                if (updated != current) gitignore.writeText(updated)
            }
        }
    }

    // Standard-Key anlegen (vorhandenes ~/.android/debug.keystore übernehmen, damit installierte Apps weiter
    // aktualisierbar bleiben), dann für Gradle hinterlegen.
    private suspend fun ensureDefaultLocked(): String {
        val target = defaultFile()
        val androidKey = File(androidUserHome, DEBUG_KEYSTORE_NAME)
        if (!target.isFile) {
            if (androidKey.isFile && DebugKeystoreGenerator.isReadable(androidKey)) {
                target.parentFile?.mkdirs()
                androidKey.copyTo(target, overwrite = true)
            } else {
                DebugKeystoreGenerator.generate(target)
            }
        }
        rememberPasswords(target.name)
        if (!androidKey.isFile) target.copyTo(androidKey)
        File(gradleInitDir, INIT_SCRIPT_NAME).apply {
            parentFile?.mkdirs()
            if (!isFile || readText() != INIT_SCRIPT_CONTENT) writeText(INIT_SCRIPT_CONTENT)
        }
        return target.name
    }

    // Passwörter wie bei importierten Keystores im SecretStorage, damit Manager, Signieren und Build sie finden.
    private suspend fun rememberPasswords(id: String) {
        if (secretStorage.getSecret("keystore_${id}_storepass") == null) {
            secretStorage.storeSecret("keystore_${id}_storepass", DebugKeystoreGenerator.PASSWORD)
        }
        val keyPass = "keystore_${id}_${DebugKeystoreGenerator.ALIAS}_keypass"
        if (secretStorage.getSecret(keyPass) == null) secretStorage.storeSecret(keyPass, DebugKeystoreGenerator.PASSWORD)
    }

    private fun defaultFile() = File(keystoresDir, DEFAULT_ID)

    companion object {
        /** ID (Dateiname) des Standard-Debug-Keys im Keystore-Manager. */
        const val DEFAULT_ID = "debug.keystore"

        /** Dateiname des Schlüssels im Projekt. */
        const val PROJECT_KEYSTORE = DEFAULT_ID

        /** Datei mit den Schlüsselangaben im Projekt. */
        const val KEY_PROPERTIES = "key.properties"

        /** Debug-Keystore in `ANDROID_USER_HOME`, den das Android-Gradle-Plugin ohne eigene Signatur verwendet. */
        const val DEBUG_KEYSTORE_NAME = DEFAULT_ID

        /** Gradle-Init-Skript in `init.d` (gilt für alle Builds dieses Nutzers, auch im Terminal). */
        const val INIT_SCRIPT_NAME = "codeforge-debug-signing.gradle"

        private const val GITIGNORE_MARKER = "# CodeForge-Signatur"

        private val KEY_PROPERTIES_CONTENT = """
            |# Signatur-Schlüssel, angelegt von CodeForge (Debug-Key, Android-Standardwerte).
            |# Debug-Builds signiert CodeForge automatisch damit (~/.gradle/init.d/$INIT_SCRIPT_NAME).
            |# Mit einem eigenen Release-Schlüssel: Passwörter nicht ins Git-Repository einchecken (siehe .gitignore).
            |storeFile=$PROJECT_KEYSTORE
            |storePassword=${DebugKeystoreGenerator.PASSWORD}
            |keyAlias=${DebugKeystoreGenerator.ALIAS}
            |keyPassword=${DebugKeystoreGenerator.PASSWORD}
            |
        """.trimMargin()

        // Debug-Builds jeder App mit dem Schlüssel aus key.properties signieren; eine eigene signingConfig im
        // Projekt (nach dem Plugin angewendet) hat Vorrang.
        internal val INIT_SCRIPT_CONTENT = """
            |// Angelegt von CodeForge: Debug-Builds signieren mit dem Schlüssel aus key.properties im Projektordner.
            |// Ohne key.properties gilt ~/.android/$DEBUG_KEYSTORE_NAME (Standard des Android-Gradle-Plugins).
            |allprojects { p ->
            |    p.plugins.withId('com.android.application') {
            |        def props = p.rootProject.file('$KEY_PROPERTIES')
            |        if (!props.isFile()) return
            |        def values = new Properties()
            |        props.withInputStream { values.load(it) }
            |        def store = values.getProperty('storeFile')
            |        if (!store) return
            |        def storeFile = p.rootProject.file(store)
            |        if (!storeFile.isFile()) return
            |        p.android.signingConfigs.getByName('debug') { c ->
            |            c.storeFile = storeFile
            |            c.storePassword = values.getProperty('storePassword', '${DebugKeystoreGenerator.PASSWORD}')
            |            c.keyAlias = values.getProperty('keyAlias', '${DebugKeystoreGenerator.ALIAS}')
            |            c.keyPassword = values.getProperty('keyPassword', '${DebugKeystoreGenerator.PASSWORD}')
            |        }
            |    }
            |}
            |
        """.trimMargin()

        /**
         * Ergänzt eine `.gitignore` ([current], `null` = fehlt) um auskommentierte Einträge für Schlüssel und
         * `key.properties` – zum Ausschließen aus Git das `#` entfernen. Bereits ergänzte Dateien bleiben gleich.
         */
        internal fun withSigningEntries(current: String?): String {
            if (current?.contains(GITIGNORE_MARKER) == true) return current
            val block = """
                |$GITIGNORE_MARKER (Debug-Key und key.properties). Zum Ausschließen aus Git das # entfernen –
                |# bei einem eigenen Release-Schlüssel unbedingt.
                |#$PROJECT_KEYSTORE
                |#$KEY_PROPERTIES
                |
            """.trimMargin()
            val base = current.orEmpty()
            val separator = if (base.isEmpty() || base.endsWith("\n\n")) "" else if (base.endsWith("\n")) "\n" else "\n\n"
            return base + separator + block
        }
    }
}
