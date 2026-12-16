package com.codeforge.feature.assetstudio.logic

import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

/**
 * Icon-Sammlung aus einem GitHub-Repository: SVG- (oder Vector-XML-)Dateien unter [path], optional nur Dateien,
 * deren Pfad auf [suffix] endet (z. B. `_24_regular.svg`). [ref] ist Branch, Tag oder `HEAD` (Standard-Branch).
 */
data class IconRepo(
    val owner: String,
    val repo: String,
    val path: String = "",
    val ref: String = "HEAD",
    val suffix: String = "",
    val label: String = "$owner/$repo",
    val license: String = "",
) {
    /** Eindeutiger Schlüssel (Ordnername im Cache). */
    val id: String
        get() = listOf(owner, repo, ref, path, suffix)
            .joinToString("_")
            .lowercase(Locale.ROOT)
            .replace(Regex("[^a-z0-9._-]+"), "-")
            .trim('-')

    /** GitHub-API: rekursiver Dateibaum (eine Anfrage je Aktualisierung). */
    val treeUrl: String get() = "https://api.github.com/repos/$owner/$repo/git/trees/$ref?recursive=1"
}

/** Ein Icon einer Sammlung: Pfad im Repository und Anzeigename. */
data class RepoIcon(val path: String, val name: String)

/** Icon-Sammlungen aus GitHub: Vorlagen, Eingabe lesen, Dateibaum auswerten, Namen, Suche und Speicherformat. */
object IconRepos {
    private const val HEAD = "HEAD"
    private const val MIT = "MIT"
    private const val TABLER = "tabler-icons"
    private const val HEROICONS = "heroicons"
    private const val ICONS = "icons"
    private const val MAX_ICONS = 30_000
    private val OWNER_REPO = Regex("^[A-Za-z0-9_.-]+$")
    private val EXTENSIONS = listOf(".svg", ".xml")

    /** Bekannte, frei lizenzierte Sammlungen (Pfade geprüft). */
    val PRESETS: List<IconRepo> = listOf(
        IconRepo("lucide-icons", "lucide", ICONS, label = "Lucide", license = "ISC"),
        IconRepo("tabler", TABLER, "icons/outline", label = "Tabler (Outline)", license = MIT),
        IconRepo("tabler", TABLER, "icons/filled", label = "Tabler (Filled)", license = MIT),
        IconRepo("phosphor-icons", "core", "raw/regular", label = "Phosphor", license = MIT),
        IconRepo("tailwindlabs", HEROICONS, "optimized/24/outline", label = "Heroicons (Outline)", license = MIT),
        IconRepo("tailwindlabs", HEROICONS, "optimized/24/solid", label = "Heroicons (Solid)", license = MIT),
        IconRepo("feathericons", "feather", ICONS, label = "Feather", license = MIT),
        IconRepo("twbs", ICONS, ICONS, label = "Bootstrap Icons", license = MIT),
        IconRepo("ionic-team", "ionicons", "src/svg", label = "Ionicons", license = MIT),
        IconRepo(
            "microsoft", "fluentui-system-icons", "assets", suffix = "_24_regular.svg",
            label = "Fluent UI (Regular)", license = MIT,
        ),
        IconRepo("simple-icons", "simple-icons", ICONS, label = "Simple Icons (Marken)", license = "CC0 – Markenrechte beachten"),
    )

    /** Rohdatei [file] von [repo]. */
    fun rawUrl(repo: IconRepo, file: String): String = "https://raw.githubusercontent.com/${repo.owner}/${repo.repo}/${repo.ref}/$file"

    /** Ersatz über jsDelivr, wenn raw.githubusercontent.com nicht antwortet. */
    fun cdnUrl(repo: IconRepo, file: String): String =
        "https://cdn.jsdelivr.net/gh/${repo.owner}/${repo.repo}${if (repo.ref == HEAD) "" else "@${repo.ref}"}/$file"

    /**
     * Liest eine Eingabe: `owner/repo`, `owner/repo/pfad/zum/ordner` oder eine GitHub-URL
     * (`https://github.com/owner/repo/tree/<ref>/<pfad>`); `null`, wenn sie nicht passt.
     */
    fun parse(input: String): IconRepo? {
        val text = input.trim().removeSuffix("/").removeSuffix(".git")
        val parts = text.removePrefix("https://")
            .removePrefix("http://")
            .removePrefix("www.")
            .removePrefix("github.com/")
            .split('/')
            .filter { it.isNotEmpty() }
        if (parts.size < 2 || !OWNER_REPO.matches(parts[0]) || !OWNER_REPO.matches(parts[1])) return null
        val (owner, repo) = parts
        val rest = parts.drop(2)
        return if (rest.size >= 2 && (rest[0] == "tree" || rest[0] == "blob")) {
            IconRepo(owner, repo, rest.drop(2).joinToString("/"), ref = rest[1])
        } else {
            IconRepo(owner, repo, rest.joinToString("/"))
        }
    }

    /** Icons aus der Antwort der Tree-API (nach Pfad sortiert, höchstens 30 000). */
    fun parseTree(json: String, repo: IconRepo): List<RepoIcon> {
        val tree = JSONObject(json).optJSONArray("tree") ?: return emptyList()
        val paths = (0 until tree.length()).asSequence()
            .map { tree.getJSONObject(it) }
            .filter { it.optString("type") == "blob" }
            .map { it.optString("path") }
            .toList()
        return icons(paths, repo)
    }

    /** Icons aus einer Pfadliste (auch für den Cache, eine Zeile je Pfad). */
    fun icons(paths: List<String>, repo: IconRepo): List<RepoIcon> {
        val prefix = repo.path.trim('/').let { if (it.isEmpty()) "" else "$it/" }
        return paths.asSequence()
            .filter { it.startsWith(prefix) && EXTENSIONS.any { ext -> it.endsWith(ext, ignoreCase = true) } }
            .filter { repo.suffix.isEmpty() || it.endsWith(repo.suffix) }
            .filterNot { it.contains("/node_modules/") || it.contains("/.github/") }
            .sorted()
            .take(MAX_ICONS)
            .map { RepoIcon(it, displayName(it, repo.suffix)) }
            .toList()
    }

    /** Anzeigename: Dateiname ohne Endung und gemeinsames Suffix, `-`/`_` als Leerzeichen. */
    fun displayName(path: String, suffix: String = ""): String {
        val file = path.substringAfterLast('/')
        val base = if (suffix.isNotEmpty() && file.endsWith(suffix)) file.removeSuffix(suffix) else file.substringBeforeLast('.')
        return base.replace('_', ' ').replace('-', ' ').trim()
    }

    /** Ressourcenname-Vorschlag, z. B. `ic_arrow_left` für `arrow-left.svg`. */
    fun resourceName(icon: RepoIcon): String {
        val base = icon.name.lowercase(Locale.ROOT).replace(Regex("[^a-z0-9]+"), "_").trim('_')
        return "ic_" + base.ifEmpty { "icon" }.let { if (it.first().isDigit()) "n$it" else it }
    }

    /** Suche: alle Wörter der Eingabe müssen im Namen vorkommen. */
    fun search(icons: List<RepoIcon>, query: String): List<RepoIcon> {
        val words = query.lowercase(Locale.ROOT).split(' ', '-', '_').filter { it.isNotEmpty() }
        if (words.isEmpty()) return icons
        return icons.filter { icon -> val n = icon.name.lowercase(Locale.ROOT); words.all { it in n } }
    }

    /** Gespeicherte Sammlungen als JSON. */
    fun encode(repos: List<IconRepo>): String = JSONArray(
        repos.map { r ->
            JSONObject()
                .put("owner", r.owner)
                .put("repo", r.repo)
                .put("path", r.path)
                .put("ref", r.ref)
                .put("suffix", r.suffix)
                .put("label", r.label)
                .put("license", r.license)
        }
    ).toString(2)

    /** Gegenstück zu [encode]; fehlerhafte Einträge werden übersprungen. */
    fun decode(json: String): List<IconRepo> = runCatching {
        val arr = JSONArray(json)
        (0 until arr.length()).mapNotNull { i ->
            val o = arr.optJSONObject(i) ?: return@mapNotNull null
            val owner = o.optString("owner")
            val repo = o.optString("repo")
            if (!OWNER_REPO.matches(owner) || !OWNER_REPO.matches(repo)) return@mapNotNull null
            IconRepo(
                owner, repo, o.optString("path"), o.optString("ref", HEAD).ifEmpty { HEAD }, o.optString("suffix"),
                o.optString("label").ifEmpty { "$owner/$repo" }, o.optString("license"),
            )
        }
    }.getOrDefault(emptyList())
}
