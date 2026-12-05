/**
 * Modul: :libs:terminal-engine
 * @author Thomas Schmid
 */
package com.codeforge.libs.terminal_engine

import android.content.Context
import java.io.File

/**
 * Projektübergreifende aapt2-Auflösung für alle Gradle-Builds ([Aapt2Resolver]):
 *
 * - **Init-Skript** `$GRADLE_USER_HOME/init.d/codeforge-aapt2.init.gradle.kts` ([install]): Ausführungsrechte der
 *   build-tools, Hinweis im Build-Log (wirksames und passendes aapt2), `extra[...]` für alte AGP-Versionen.
 * - **Globale Zeile** in `$GRADLE_USER_HOME/gradle.properties` ([refreshGlobal]): höchste installierte build-tools,
 *   für Builds außerhalb der App (Terminal, Flutter). Markiert mit [MARKER]; eine eigene Zeile des Nutzers ohne
 *   Markierung bleibt unangetastet.
 * - **Builds aus der App** ([prepareBuild]): `-Pandroid.aapt2FromMavenOverride=…` passend zum Projekt.
 *
 * AGP 7+ liest die Property nur als Gradle-Property; Init-Skripte laufen erst nach deren Laden und können sie nicht
 * mehr setzen – daher -P bzw. gradle.properties.
 */
object GradleAapt2Setup {
    /** Asset des Init-Skripts. */
    const val INIT_SCRIPT_ASSET = "gradle/codeforge-aapt2.init.gradle.kts"

    /** Dateiname in `init.d` (Gradle lädt `*.init.gradle.kts`). */
    const val INIT_SCRIPT_NAME = "codeforge-aapt2.init.gradle.kts"

    /** Kommentarzeile vor der von CodeForge gepflegten Property. */
    const val MARKER = "# codeforge-aapt2: automatisch gepflegt (höchste build-tools); eigene Zeile ohne diese Markierung hat Vorrang"

    private val propertyLine = Regex("""^\s*${Regex.escape(Aapt2Resolver.PROPERTY)}\s*[=:]\s*(.*)$""")

    /** Schreibt das Init-Skript (nur bei Änderung) und aktualisiert die globale Zeile. */
    fun install(context: Context): Result<Unit> = runCatching {
        val template = context.assets.open(INIT_SCRIPT_ASSET).bufferedReader().use { it.readText() }
        val script = File(TermuxEnvironment.gradleInitDir, INIT_SCRIPT_NAME)
        val content = renderInitScript(template, TermuxEnvironment.sdkRoot, TermuxEnvironment.prefix)
        if (!script.isFile || script.readText() != content) {
            script.parentFile?.mkdirs()
            script.writeText(content)
        }
        refreshGlobal()
    }

    /**
     * Vor einem Build aus der App: Rechte ergänzen, globale Zeile aktualisieren und das aapt2 für [projectRoot]
     * wählen. `null`, wenn der Nutzer die Property selbst gesetzt hat oder kein aapt2 installiert ist.
     */
    fun prepareBuild(projectRoot: File): Aapt2Choice? {
        refreshGlobal()
        if (Aapt2Resolver.userDefined(projectRoot, File(TermuxEnvironment.gradleUserHome))) return null
        return Aapt2Resolver.resolve(projectRoot, File(TermuxEnvironment.sdkRoot)) ?: termuxFallback()
    }

    /** Aktualisiert die gepflegte Zeile in `gradle.properties` (z. B. nach Installation/Entfernen von build-tools). */
    fun refreshGlobal() {
        val sdk = File(TermuxEnvironment.sdkRoot)
        val aapt2 = (Aapt2Resolver.choose(Aapt2Resolver.installed(sdk), null) ?: termuxFallback())?.aapt2?.absolutePath
        val file = File(TermuxEnvironment.gradleUserHome, "gradle.properties")
        val current = file.takeIf { it.isFile }?.readText()
        val updated = withManagedOverride(current, aapt2, legacyValues())
        if (updated != current && updated != null) {
            file.parentFile?.mkdirs()
            file.writeText(updated)
        }
    }

    /** Ersetzt die Platzhalter im Init-Skript. */
    internal fun renderInitScript(template: String, sdkRoot: String, prefix: String): String =
        template.replace("@CODEFORGE_SDK_ROOT@", sdkRoot).replace("@TERMUX_PREFIX@", prefix)

    /**
     * Neuer Inhalt von `gradle.properties` ([text], `null` = fehlt) mit gepflegter Zeile für [aapt2] (`null` = keine).
     * Gehört die Property dem Nutzer (Zeile ohne [MARKER], deren Wert nicht in [legacyValues] beginnt – frühere
     * Fassungen von codeforge-env schrieben sie ohne Markierung), bleibt [text] unverändert.
     */
    internal fun withManagedOverride(text: String?, aapt2: String?, legacyValues: List<String>): String? {
        val lines = text?.lines().orEmpty()
        val kept = lines.filterIndexed { i, line -> line != MARKER && !isManaged(lines, i, legacyValues) }
            .dropLastWhile { it.isBlank() }
        val unchanged = aapt2 == null && kept.size == lines.dropLastWhile { it.isBlank() }.size
        if (unchanged || userOwnsProperty(text, legacyValues)) return text
        val block = aapt2?.let { listOf(MARKER, "${Aapt2Resolver.PROPERTY}=$it") }.orEmpty()
        val result = (kept + block).joinToString("\n")
        return if (result.isEmpty()) "" else result + "\n"
    }

    /** Ob [text] (`gradle.properties`) eine eigene Angabe des Nutzers für die Property enthält. */
    fun userOwnsProperty(text: String?, legacyValues: List<String> = runCatching { legacyValues() }.getOrDefault(emptyList())): Boolean {
        val lines = text?.lines().orEmpty()
        return lines.indices.any { i -> propertyLine.matches(lines[i]) && !isManaged(lines, i, legacyValues) }
    }

    private fun isManaged(lines: List<String>, index: Int, legacyValues: List<String>): Boolean {
        val match = propertyLine.find(lines[index]) ?: return false
        val value = match.groupValues[1].trim()
        return lines.getOrNull(index - 1) == MARKER || legacyValues.any { value.startsWith(it) }
    }

    // Werte, die frühere Fassungen von codeforge-env ohne Markierung geschrieben haben.
    private fun legacyValues(): List<String> = listOf("${TermuxEnvironment.sdkRoot}/build-tools/", TermuxEnvironment.termuxAapt2)

    private fun termuxFallback(): Aapt2Choice? =
        File(TermuxEnvironment.termuxAapt2).takeIf { it.isFile && it.canExecute() }
            ?.let { Aapt2Choice(it, "termux", "Termux-Paket aapt2 (keine build-tools im SDK)") }
}
