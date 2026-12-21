/**
 * Modul: :feature:composepreview
 * @author Thomas Schmid
 */
package com.codeforge.feature.composepreview

import androidx.compose.runtime.Immutable
import java.io.File

/**
 * Was die Compose-Vorschau auf dem Gerät braucht: ein JDK für `kotlinc`/`d8` (fehlt keins, wird OpenJDK 17
 * installiert) und auf arm64 die Linux-Laufzeit `preview-glibc` für die genaue Vorschau.
 */
internal object PreviewRuntime {
    /** ID für `codeforge-env install`: OpenJDK 17. */
    const val JDK_ID = "jdk;17"

    /** Fehlende Bausteine in Installationsreihenfolge. */
    fun missing(jdkPresent: Boolean, glibcSupported: Boolean, glibcInstalled: Boolean): List<String> = buildList {
        if (!jdkPresent) add(JDK_ID)
        if (glibcSupported && !glibcInstalled) add(com.codeforge.libs.terminal_engine.PreviewGlibc.INSTALL_ID)
    }

    /** Ob unter `$PREFIX/lib/jvm` oder in [javaHome] ein ausführbares `java` liegt. */
    fun jdkPresent(prefix: String, javaHome: String?): Boolean {
        val home = javaHome?.let { File(it, "bin/java") }
        if (home?.canExecute() == true) return true
        return File(prefix, "lib/jvm").listFiles().orEmpty().any { File(it, "bin/java").canExecute() }
    }
}

/**
 * Automatische Installation der Vorschau-Laufzeit.
 *
 * @property installing gerade installierte ID ([PreviewRuntime.JDK_ID] oder `preview-glibc`); `null` = nichts.
 * @property progress Fortschritt 0–100.
 * @property message letzte Zeile der Installation.
 * @property error Fehlermeldung der letzten Installation.
 */
@Immutable
data class PreviewRuntimeState(
    val installing: String? = null,
    val progress: Int? = null,
    val message: String? = null,
    val error: String? = null,
)
