/**
 * Modul: :core:domain
 * @author Thomas Schmid
 */
package com.codeforge.core.domain.model

import java.util.Locale

/**
 * Eine APT-Paketquelle (eine `deb`-Zeile). [id] ist der Dateiname ohne `.list` unter `$PREFIX/etc/apt/sources.list.d/`,
 * beim Haupt-Repo [AptSources.MAIN_ID] (`$PREFIX/etc/apt/sources.list`).
 *
 * Zwei Formen: klassisch (`deb <url> stable main`, [suite] + [components]) und flach (`deb <url> ./`, [suite] `./`,
 * keine Komponenten) – so liegen die Zusatz-Repos von CodeForge als Release-Assets.
 */
data class AptSource(
    val id: String,
    val name: String,
    val url: String,
    val suite: String = AptSources.FLAT_SUITE,
    val components: List<String> = emptyList(),
    val enabled: Boolean = true,
    /** Optionen in eckigen Klammern ohne Klammern, z. B. `trusted=yes` oder `signed-by=/pfad/key.gpg`. */
    val options: String = "",
) {
    /** Haupt-Repo: nicht löschbar. */
    val isMain: Boolean get() = id == AptSources.MAIN_ID

    /** Flaches Repo (`./`). */
    val isFlat: Boolean get() = suite.endsWith("/")
}

/** Fehler bei der Prüfung einer Quelle (für die Anzeige im Formular). */
enum class AptSourceError { NAME_EMPTY, URL_INVALID, SUITE_EMPTY, COMPONENTS_REQUIRED, OPTIONS_INVALID, ID_TAKEN }

/**
 * Reine Logik rund um Paketquellen: Vorlagen der CodeForge-Repos, Lesen und Schreiben von `.list`-Dateien, Prüfung.
 * Ohne Android – getestet in `AptSourcesTest`.
 */
object AptSources {
    /** [AptSource.id] des Haupt-Repos (`sources.list`). */
    const val MAIN_ID = "main"

    /** Suite eines flachen Repos. */
    const val FLAT_SUITE = "./"

    /** Haupt-Repo auf GitHub Pages. */
    const val MAIN_URL = "https://scto.github.io/terminal-packages-codeforge"

    /** Basis der Zusatz-Repos: Release `apt-<name>` des Paket-Repos. */
    const val RELEASE_BASE = "https://github.com/scto/terminal-packages-codeforge/releases/download/apt-"

    private const val MAX_ID_BASE = 32
    private const val GROUP_COMMENT = 1
    private const val GROUP_OPTIONS = 2
    private const val GROUP_URL = 3
    private const val GROUP_SUITE = 4
    private const val GROUP_REST = 5
    private const val NAME_TAG = "# CodeForge-Name:"
    private const val HEADER = "# Von CodeForge Mobile verwaltet (Einstellungen → Paketmanager → Paketquellen)."
    private val ID_RE = Regex("^[a-z0-9][a-z0-9._-]{0,40}$")
    private val URL_RE = Regex("^(https?|file)://\\S+$")
    private val OPTIONS_RE = Regex("^[A-Za-z0-9._:/=,+ -]*$")
    private val DEB_RE = Regex("""^\s*(#\s*)?deb\s+(?:\[([^]]*)]\s+)?(\S+)\s+(\S+)((?:\s+\S+)*)\s*$""")

    /** Haupt-Repo (wie im Bootstrap). */
    val main: AptSource = AptSource(MAIN_ID, "Main", MAIN_URL, "stable", listOf("main"))

    /** Vorlagen der CodeForge-Zusatz-Repos. */
    val presets: List<AptSource> = listOf(
        AptSource("codeforge-extras", "Extras", RELEASE_BASE + "extras"),
        AptSource("codeforge-extras2", "Extras2", RELEASE_BASE + "extras2"),
    )

    /** Liest eine `.list`-Datei: die erste `deb`-Zeile (auskommentiert = ausgeschaltet); `null`, wenn keine da ist. */
    fun parse(id: String, text: String): AptSource? {
        val lines = text.lines()
        val name = lines.firstOrNull { it.startsWith(NAME_TAG) }?.removePrefix(NAME_TAG)?.trim()
        val deb = lines.firstNotNullOfOrNull { DEB_RE.matchEntire(it) } ?: return null
        val g = deb.groupValues
        return AptSource(
            id = id,
            name = name?.ifBlank { null } ?: defaultName(id),
            url = g[GROUP_URL].trimEnd('/'),
            suite = g[GROUP_SUITE],
            components = g[GROUP_REST].trim().split(Regex("\\s+")).filter { it.isNotBlank() },
            enabled = g[GROUP_COMMENT].isEmpty(),
            options = g[GROUP_OPTIONS].trim(),
        )
    }

    /** `deb`-Zeile einer Quelle (ohne Kommentarzeichen). */
    fun debLine(source: AptSource): String = buildString {
        append("deb ")
        if (source.options.isNotBlank()) append("[").append(source.options.trim()).append("] ")
        append(source.url.trimEnd('/')).append(' ').append(source.suite)
        if (!source.isFlat) source.components.forEach { append(' ').append(it) }
    }

    /** Dateiinhalt für eine Quelle (ausgeschaltet = auskommentierte `deb`-Zeile). */
    fun render(source: AptSource): String = buildString {
        appendLine(HEADER)
        append(NAME_TAG).append(' ').appendLine(source.name.trim())
        if (!source.enabled) append("# ")
        appendLine(debLine(source))
    }

    /** Prüft eine Quelle; [takenIds] sind die Kennungen der übrigen Quellen. */
    fun validate(source: AptSource, takenIds: Set<String> = emptySet()): AptSourceError? = when {
        source.name.isBlank() -> AptSourceError.NAME_EMPTY
        !URL_RE.matches(source.url.trim()) -> AptSourceError.URL_INVALID
        source.suite.isBlank() || source.suite.any { it.isWhitespace() } -> AptSourceError.SUITE_EMPTY
        !source.isFlat && source.components.isEmpty() -> AptSourceError.COMPONENTS_REQUIRED
        !OPTIONS_RE.matches(source.options) || ']' in source.options -> AptSourceError.OPTIONS_INVALID
        source.id in takenIds -> AptSourceError.ID_TAKEN
        else -> null
    }

    /** Dateiname (ohne `.list`) aus einem Anzeigenamen, z. B. „Meine Tools“ → `meine-tools`. */
    fun idFor(name: String, taken: Set<String> = emptySet()): String {
        val base = name.lowercase(Locale.ROOT)
            .replace(Regex("[^a-z0-9]+"), "-")
            .trim('-')
            .take(MAX_ID_BASE)
            .ifEmpty { "repo" }
            .let { if (it == MAIN_ID) "main-2" else it }
        if (base !in taken) return base
        return generateSequence(2) { it + 1 }.map { "$base-$it" }.first { it !in taken }
    }

    /** Ob [id] als Dateiname taugt. */
    fun isValidId(id: String): Boolean = ID_RE.matches(id)

    /** Komponenten aus einer Eingabe wie „main, extras“. */
    fun splitComponents(text: String): List<String> = text.split(Regex("[\\s,]+")).filter { it.isNotBlank() }

    private fun defaultName(id: String): String =
        if (id == MAIN_ID) main.name else id.removePrefix("codeforge-").replaceFirstChar { it.titlecase(Locale.ROOT) }
}
