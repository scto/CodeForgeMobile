/**
 * Modul: :core:domain
 */
package com.codeforge.core.domain.extension

/**
 * Ausnahme der Store-Regel „nur deklarativ“ für die eigenen Sprach-Suiten von CodeForge (`com.codeforge.plugin.*-suite`,
 * Herausgeber `codeforge`) und für eigene Plugins mit eingebautem Programm (`*.lsp`, `*.tool` mit Berechtigung
 * `native`, z. B. Harper, typos, actionlint): Sie bringen Tree-sitter-Bibliotheken (`native/<abi>/lib*.so`) und eigene Sprachserver
 * (`bin/<abi>/<name>`, Starter `bin/run.sh`) mit. Genau diese Pfade sind erlaubt; Plugin-Code (`entryPointClass`,
 * `.dex`, `.jar`, `.apk` …) bleibt verboten, alle übrigen Regeln (Voraussetzungen auf der Freigabeliste, keine
 * Agent-Werkzeuge) gelten unverändert über [DeclarativeOnly]. Die Archive kommen aus dem eigenen Katalog und werden
 * vor der Installation per SHA-256 geprüft.
 */
object FirstPartySuitePolicy {
    private const val ID_PREFIX = "com.codeforge.plugin."
    private const val ID_SUFFIX = "-suite"
    private val BUNDLED_SUFFIXES = listOf(".lsp", ".tool")
    private const val PUBLISHER = "codeforge"
    private const val ABI = "(arm64-v8a|armeabi-v7a|x86|x86_64)"
    private val NATIVE_LIB = Regex("^native/$ABI/lib[A-Za-z0-9_.-]+\\.so$")
    private val SERVER_BINARY = Regex("^bin/$ABI/[A-Za-z0-9_-]+$")
    private const val LAUNCHER = "bin/run.sh"

    /** `true`, wenn das Manifest eine eigene Sprach-Suite oder ein eigenes Plugin mit eingebautem Programm beschreibt. */
    fun matches(manifest: PluginManifest): Boolean {
        val firstParty = manifest.id.startsWith(ID_PREFIX) && manifest.publisher == PUBLISHER &&
            manifest.entryPointClass == null && !manifest.sandbox
        val bundled = BUNDLED_SUFFIXES.any(manifest.id::endsWith) && PluginPermissions.NATIVE in manifest.permissions
        return firstParty && (manifest.id.endsWith(ID_SUFFIX) || bundled)
    }

    /** `true` für die erlaubten nativen Pfade einer Suite. */
    fun isAllowedNativeFile(path: String): Boolean = path == LAUNCHER || NATIVE_LIB.matches(path) || SERVER_BINARY.matches(path)

    /** Fehlertext oder `null`: die erlaubten nativen Dateien entfallen, der Rest wird wie gewohnt geprüft. */
    fun violation(fileNames: List<String>, manifest: PluginManifest, allowTools: Boolean): String? {
        fileNames.firstOrNull { (it.startsWith("bin/") || it.startsWith("native/")) && !isAllowedNativeFile(it) }
            ?.let { return "Unerlaubter Pfad in einer Sprach-Suite: $it" }
        return DeclarativeOnly.violation(fileNames.filterNot(::isAllowedNativeFile), manifest, allowTools)
    }
}
