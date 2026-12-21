/**
 * Modul: :core:domain
 * @author Thomas Schmid
 */
package com.codeforge.core.domain.extension

import kotlinx.coroutines.flow.Flow

/** Regeln für `contributes.requires`: gültige Namen und die Freigabeliste für den Store. */
object RequirementPolicy {
    /** Ordner der Download-Voraussetzungen relativ zum Termux-Präfix (Platzhalter `${deps}`). */
    const val DEPS_SUBDIR = "opt/plugin-deps"

    /** Unterordner von [DEPS_SUBDIR] mit Verweisen auf die Programme der Downloads (steht im PATH des Terminals). */
    const val BIN_SUBDIR = "bin"



    /** Datei im Zielordner eines Downloads mit der SHA-256 der installierten Version. */
    const val SHA_MARKER = ".codeforge-sha256"

    private val NAME = Regex("[A-Za-z0-9@][A-Za-z0-9@._/+-]*")

    // Pakete, die Store-Plugins anfordern dürfen (nur Programme, die CodeForge selbst als Tool-Plugins verwendet).
    private val STORE_ALLOWED: Map<RequirementManager, Set<String>> = mapOf(
        RequirementManager.PKG to setOf(
            "clang", "cmake", "nodejs", "python", "golang", "rust", "rust-analyzer", "flutter", "ruff", "shfmt", "shellcheck",
            "taplo", "gopls", "dart", "neocmakelsp", "ktlint", "git", "jq", "ripgrep", "librsvg", "libxml2-utils", "openjdk-17", "openjdk-21", "openjdk-25",
            "php", "sqlite", "marksman", "android-tools"
        ),
        RequirementManager.NPM to setOf(
            "prettier", "typescript", "typescript-language-server", "pyright", "bash-language-server",
            "vscode-langservers-extracted", "yaml-language-server", "intelephense", "sql-language-server", "sql-formatter",
            "dockerfile-language-server-nodejs", "@vue/language-server@2", "svelte-language-server", "@astrojs/language-server",
            "@tailwindcss/language-server", "@angular/language-server", "markdownlint-cli2",
            "cspell", "@cspell/dict-de-de", "@cspell/dict-de-ch", "graphql-language-service-cli", "graphql"
        ),
        RequirementManager.PIP to setOf("yamllint")
    )

    private const val AARCH64 = "aarch64"
    private const val X86_64 = "x86_64"
    private const val ARM = "arm"
    private const val I686 = "i686"

    /** Architekturen, die `requires[].arch` annimmt (Termux-Namen). */
    val ARCHES: Set<String> = setOf(AARCH64, X86_64, ARM, I686)

    // Hosts, von denen Store-Plugins Dateien laden dürfen (immer mit SHA-256-Prüfung).
    private val NOT_PROGRAMS = listOf(".jar", ".so", ".zip", ".json", ".txt", ".gz")

    private val STORE_DOWNLOAD_HOSTS = setOf(
        "github.com", "download.eclipse.org", "registry.npmjs.org", "repo1.maven.org",
        "ziglang.org", "download.jetbrains.com",
    )

    /** Verhindert Optionen (`-g`, `--foo`) und Pfadtricks (`..`) als Paketnamen. */
    fun isValidName(name: String): Boolean = NAME.matches(name) && !name.contains("..")

    /** Ob Store-Plugins das angeforderte Paket installieren lassen dürfen (Allowlist je Manager bzw. Download-Host). */
    fun isStoreAllowed(r: RequirementContribution): Boolean =
        if (r.manager == RequirementManager.DOWNLOAD) {
            hostOf(r.url) in STORE_DOWNLOAD_HOSTS
        } else {
            r.name in STORE_ALLOWED[r.manager].orEmpty()
        }

    /** CPU-Architektur des Geräts in Termux-Schreibweise (aus `os.arch`). */
    fun currentArch(osArch: String = System.getProperty("os.arch").orEmpty()): String = when (val a = osArch.lowercase()) {
        AARCH64, "arm64" -> AARCH64
        X86_64, "amd64" -> X86_64
        "i386", I686, "x86" -> I686
        else -> if (a.startsWith(ARM)) ARM else a
    }

    private fun hostOf(url: String?): String? =
        url?.removePrefix("https://")?.substringBefore('/')?.substringBefore(':')?.lowercase()

    /** Ob eine Datei als Programm in den PATH gehört: ausführbar gedacht, kein Archiv/JAR/Bibliothek. */
    fun linksToPath(check: String): Boolean {
        val name = check.substringAfterLast('/')
        return name.isNotEmpty() && NOT_PROGRAMS.none { name.endsWith(it, ignoreCase = true) }
    }
}

/** Platzhalter-Ersetzung für Werkzeug-Kommandos; jedes Listenelement bleibt ein einzelnes Argument (keine Shell). */
fun ToolContribution.expandCommand(projectDir: String, pluginDir: String, home: String, input: String): List<String> =
    command.map {
        it.replace("${'$'}{projectDir}", projectDir)
            .replace("${'$'}{pluginDir}", pluginDir)
            .replace("${'$'}{home}", home)
            .replace("${'$'}{input}", input)
    }

/** Ereignisse eines Werkzeug- bzw. Installationslaufs. */
sealed interface ToolRunEvent {
    /** Eine Ausgabezeile. */
    data class Line(val text: String) : ToolRunEvent
    /** Ende des Laufs mit Exit-Code; [timedOut] bei Zeitüberschreitung. */
    data class Finished(val exitCode: Int, val timedOut: Boolean = false) : ToolRunEvent
}

/** Führt Plugin-Werkzeuge aus und installiert deren Voraussetzungen (nach Bestätigung durch den Nutzer). */
interface PluginToolRunner {
    /** Noch nicht vorhandene Voraussetzungen des Plugins [pluginId] (aktivierte Plugins). */
    suspend fun missingRequirements(pluginId: String): List<RequirementContribution>

    /**
     * Installiert [requirements] nacheinander; bricht beim ersten Fehler ab. Abbruch des Flows beendet den Prozess.
     * Mit [ownerId] merkt sich die App, für welches Plugin sie die Programme installiert hat (siehe [releaseRequirements]).
     */
    fun install(requirements: List<RequirementContribution>, ownerId: String? = null): Flow<ToolRunEvent>

    /**
     * Löscht die Downloads (`requires` mit Manager `download`) des Plugins [pluginId], die kein anderes aktives Plugin
     * braucht. Vor dem Deinstallieren aufrufen (danach sind die Contributions des Plugins nicht mehr bekannt).
     */
    suspend fun releaseDownloads(pluginId: String) {}

    /**
     * Vor dem Deinstallieren von [pluginId]: entfernt, was die App für dieses Plugin installiert hat (Downloads,
     * Pakete aus pkg/npm/pip) und kein anderes Plugin braucht. Vorher schon vorhandene Programme bleiben.
     */
    fun releaseRequirements(pluginId: String): Flow<ToolRunEvent> = kotlinx.coroutines.flow.flow {
        releaseDownloads(pluginId)
        emit(ToolRunEvent.Finished(0))
    }

    /** Startet das Werkzeug im Projektverzeichnis [projectDir]; [input] ersetzt `${input}`. */
    fun run(pluginId: String, toolId: String, projectDir: String, input: String): Flow<ToolRunEvent>
}
