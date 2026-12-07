/**
 * Modul: :core:domain
 * @author Thomas Schmid
 *
 * Plugin-API 6: benannte Toolchains (`contributes.toolchains`). Ein Plugin beschreibt, wo eine installierte Toolchain
 * liegt (meist ein `requires`-Download unter `${deps}`) und welche Umgebungsvariablen sie setzt (`JAVA_HOME`, `PATH` …).
 * Sprachserver, Werkzeuge und Formatierer – auch aus anderen Plugins – binden sie über `"toolchains": ["<id>"]` ein und
 * können ihren Ordner mit `${toolchain:<id>}` ansprechen. So wird z. B. ein JDK einmal installiert und von mehreren
 * Sprach-Plugins geteilt.
 */
package com.codeforge.core.domain.extension

/**
 * Toolchain [id] mit dem Ordner [path] (beginnt mit `${deps}/` oder `${pluginDir}/`). [check] ist eine Datei relativ zu
 * [path], die vorhanden sein muss (z. B. `bin/java`). Die Werte von [env] dürfen `${toolchain}` (= [path]) enthalten;
 * `PATH` wird vor den bisherigen Suchpfad gestellt.
 */
data class ToolchainContribution(
    val id: String,
    val label: String,
    val path: String,
    val check: String? = null,
    val env: Map<String, String> = emptyMap()
)

/** Regeln und Platzhalter der Toolchains. */
object ToolchainRules {
    /** Erste API-Version mit Toolchains. */
    const val MIN_API = 6

    /** Gültige Toolchain-IDs. */
    val ID: Regex = Regex("[a-z0-9][a-z0-9._-]{0,63}")

    /** Ordner der Toolchain im eigenen [ToolchainContribution.env]. */
    const val SELF = "${'$'}{toolchain}"

    /** Ordner einer benannten Toolchain in Kommandos und Umgebung anderer Beiträge. */
    val PLACEHOLDER: Regex = Regex("""\$\{toolchain:([a-z0-9][a-z0-9._-]{0,63})\}""")

    /** Erlaubte Anfänge von [ToolchainContribution.path]. */
    val PATH_ROOTS: List<String> = listOf("${'$'}{deps}/", "${'$'}{pluginDir}/")

    /** IDs, die [texts] über `${toolchain:<id>}` ansprechen. */
    fun referencedIn(texts: Iterable<String>): Set<String> =
        texts.flatMapTo(LinkedHashSet()) { t -> PLACEHOLDER.findAll(t).map { it.groupValues[1] } }
}

/**
 * Ergebnis der Auflösung: [env] zum Hinzufügen (PATH als Präfix), [paths] je ID für `${toolchain:<id>}`, [missing] =
 * angefragte IDs, die kein aktives Plugin anbietet oder deren Ordner bzw. [ToolchainContribution.check] fehlt.
 */
data class ResolvedToolchains(
    val env: Map<String, String> = emptyMap(),
    val paths: Map<String, String> = emptyMap(),
    val missing: List<String> = emptyList()
) {
    /** Ob alle angefragten Toolchains bereitstehen. */
    val isComplete: Boolean get() = missing.isEmpty()
}

/** Setzt `${toolchain:<id>}` in [text] ein (unbekannte IDs bleiben stehen). */
fun ResolvedToolchains.expand(text: String): String =
    ToolchainRules.PLACEHOLDER.replace(text) { m -> paths[m.groupValues[1]] ?: m.value }

/**
 * Vereinigt `env` mit [base]: PATH der Toolchains wird vor `base["PATH"]` gestellt, sonst gewinnt [base]
 * (die eigene Angabe des Beitrags bzw. des Nutzers).
 */
fun ResolvedToolchains.mergeInto(base: Map<String, String>): Map<String, String> {
    val merged = env + base
    val path = listOfNotNull(env["PATH"], base["PATH"]).filter { it.isNotBlank() }.joinToString(":")
    return if (path.isEmpty()) merged else merged + ("PATH" to path)
}

/**
 * Löst die Toolchains [ids] gegen die aktiven Plugins auf. [deps] ersetzt `${deps}`, [exists] prüft Pfade (testbar ohne
 * Dateisystem). Bei mehreren Anbietern derselben ID gewinnt der erste (Ladereihenfolge).
 */
fun ActiveContributions.resolveToolchains(
    ids: Collection<String>,
    deps: String,
    exists: (String) -> Boolean
): ResolvedToolchains {
    if (ids.isEmpty()) return ResolvedToolchains()
    // Ordner je ID, `null` = fehlt (kein Anbieter, Ordner oder check-Datei nicht vorhanden).
    val found = ids.distinct().associateWith { id ->
        toolchains.firstOrNull { it.item.id == id }?.let { hit ->
            val dir = hit.item.path
                .replace(LspServerContribution.DEPS, deps)
                .replace(LspServerContribution.PLUGIN_DIR, hit.pluginDir)
                .trimEnd('/')
            val present = exists(dir) && hit.item.check?.let { exists("$dir/$it") } != false
            if (present) hit.item to dir else null
        }
    }
    val env = LinkedHashMap<String, String>()
    val pathParts = mutableListOf<String>()
    found.values.filterNotNull().forEach { (item, dir) ->
        item.env.forEach { (k, v) ->
            val value = v.replace(ToolchainRules.SELF, dir)
            if (k == "PATH") pathParts += value else env.putIfAbsent(k, value)
        }
    }
    if (pathParts.isNotEmpty()) env["PATH"] = pathParts.joinToString(":")
    return ResolvedToolchains(
        env = env,
        paths = found.mapNotNull { (id, v) -> v?.let { id to it.second } }.toMap(),
        missing = found.filterValues { it == null }.keys.toList()
    )
}
