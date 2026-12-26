/**
 * Modul: :libs:agent
 *
 * Woher Skills kommen können: Git-Repositorys (GitHub, GitLab, Codeberg/Gitea, Bitbucket – als Archiv geladen, kein
 * Git nötig), Marketplace-/Plugin-Manifeste im Format von Claude Code (`.claude-plugin/marketplace.json`,
 * `plugin.json`, Listen mit `plugins`) und ZIP-Archive. Hier steht nur die Auswertung (ohne Netz); geladen wird in der App.
 */
package com.codeforge.libs.agent

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import java.net.URI

/**
 * Ein zu ladendes Archiv: [urls] sind Alternativen (z. B. Zweig `main`, dann `master`), [subPaths] begrenzen auf
 * Ordner darin (leer = alle Skills), [label] nennt die Quelle in Meldungen.
 */
data class SkillDownload(val urls: List<String>, val subPaths: List<String> = emptyList(), val label: String)

/** Auswertung eines Manifests: zu ladende Archive und nicht installierbare Einträge (mit Grund). */
data class SkillManifestPlan(val downloads: List<SkillDownload>, val skipped: List<String>)

/** Bezug eines Manifests: Repository-Archiv [repo] und der Ordner [dir] (relativ zur Repository-Wurzel). */
data class SkillManifestBase(val repo: SkillDownload, val dir: String)

/** Erkennt Repository-Adressen und wertet Manifeste aus. */
object SkillSources {
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }
    private val FILE_SUFFIXES = listOf(".zip", ".skill", ".md", ".json", ".txt")
    private val FALLBACK_REFS = listOf("main", "master")
    private const val HEAD = "HEAD"
    private const val GITHUB = "github.com"
    private const val GITLAB = "gitlab.com"
    private const val PLUGINS = "plugins"

    /** Archiv eines Git-Repositorys für [address] oder `null`, wenn es keine Repository-Adresse ist. */
    fun repoArchive(address: String): SkillDownload? {
        val uri = runCatching { URI(address.trim().removeSuffix("/")) }.getOrNull() ?: return null
        if (uri.scheme != "https" || uri.host == null) return null
        val parts = uri.path.orEmpty().trim('/').split('/').filter { it.isNotEmpty() }
        if (parts.size < 2 || FILE_SUFFIXES.any { uri.path.endsWith(it) && !uri.path.endsWith(".git") }) return null
        return when (val host = uri.host.lowercase()) {
            GITHUB, "www.github.com" -> github(parts)
            GITLAB -> gitlab(host, parts)
            "bitbucket.org" -> bitbucket(parts)
            "raw.githubusercontent.com", "codeload.github.com", "gist.github.com" -> null
            else -> gitea(host, parts)
        }
    }

    /** Ob [text] ein Marketplace- oder Plugin-Manifest ist (JSON mit `plugins` oder einem Plugin-Namen). */
    fun isManifest(text: String): Boolean {
        val root = parse(text) ?: return false
        return root is JsonArray || (root is JsonObject && (root[PLUGINS] is JsonArray || root.containsKey("name") || root.containsKey("skills")))
    }

    /**
     * Bezug eines Manifests, das unter [url] geladen wurde (Rohdatei auf GitHub/GitLab): Relative Quellen und
     * Skill-Pfade beziehen sich auf den Ordner über `.claude-plugin/` bzw. den Ordner der Datei.
     */
    fun manifestBase(url: String): SkillManifestBase? {
        val uri = runCatching { URI(url) }.getOrNull() ?: return null
        val parts = uri.path.orEmpty().trim('/').split('/')
        return when (uri.host?.lowercase()) {
            "raw.githubusercontent.com" -> parts.takeIf { it.size >= 4 }?.let { p ->
                val (owner, repo, ref) = p
                SkillManifestBase(githubArchive(owner, repo, ref, emptyList()), baseDir(p.drop(3)))
            }
            GITLAB -> parts.indexOf("-").takeIf { it >= 2 && parts.getOrNull(it + 1) == "raw" }?.let { i ->
                val repoPath = parts.take(i)
                val ref = parts.getOrNull(i + 2) ?: return null
                SkillManifestBase(gitlabArchive(GITLAB, repoPath, ref, emptyList()), baseDir(parts.drop(i + 3)))
            }
            else -> null
        }
    }

    /** Zu ladende Archive aus einem Manifest; relative Quellen brauchen [base] (Manifest aus einem Repository). */
    fun plan(text: String, base: SkillManifestBase?): SkillManifestPlan {
        val root = parse(text) ?: return SkillManifestPlan(emptyList(), listOf("Manifest ist kein gültiges JSON."))
        val entries = when {
            root is JsonArray -> root.toList()
            root is JsonObject && root[PLUGINS] is JsonArray -> (root[PLUGINS] as JsonArray).toList()
            root is JsonObject -> return pluginManifest(root, base)
            else -> emptyList()
        }
        val downloads = ArrayList<SkillDownload>()
        val skipped = ArrayList<String>()
        entries.forEach { e ->
            val o = e as? JsonObject
            val name = o?.str("name") ?: "?"
            when (val d = o?.let { sourceOf(it, base) }) {
                null -> skipped += "$name: Quelle nicht unterstützt" + if (base == null) " (relative Quellen nur über die Adresse des Repositorys)" else ""
                else -> downloads += d.copy(label = name)
            }
        }
        return SkillManifestPlan(merge(downloads), skipped)
    }

    // plugin.json: `skills` (Text oder Liste) relativ zur Plugin-Wurzel; ohne Angabe alle Skills des Plugins.
    private fun pluginManifest(o: JsonObject, base: SkillManifestBase?): SkillManifestPlan {
        val name = o.str("name") ?: "Plugin"
        if (base == null) return SkillManifestPlan(emptyList(), listOf("$name: plugin.json allein reicht nicht – Adresse des Repositorys angeben"))
        val skills = when (val s = o["skills"]) {
            is JsonPrimitive -> listOfNotNull(s.contentOrNull)
            is JsonArray -> s.mapNotNull { (it as? JsonPrimitive)?.contentOrNull }
            else -> emptyList()
        }
        val paths = skills.map { join(base.dir, it) }.ifEmpty { listOf(base.dir) }
        return SkillManifestPlan(listOf(base.repo.copy(subPaths = paths, label = name)), emptyList())
    }

    // Quelle eines Plugin-Eintrags (Claude-Code-Format).
    private fun sourceOf(o: JsonObject, base: SkillManifestBase?): SkillDownload? = when (val src = o["source"]) {
        is JsonPrimitive -> {
            src.contentOrNull?.let { s ->
                if (s.startsWith("https://")) repoArchive(s) else base?.let { it.repo.copy(subPaths = listOf(join(it.dir, s))) }
            }
        }
        is JsonObject -> {
            val path = src.str("path").orEmpty()
            objectSource(src)?.let { if (path.isNotEmpty()) it.copy(subPaths = listOf(path.trim('/'))) else it }
        }
        else -> {
            null
        }
    }

    // `{ "source": "github", "repo": "o/r", "ref": … }` bzw. `{ "source": "url"|"git", "url": … }`.
    private fun objectSource(src: JsonObject): SkillDownload? {
        val ref = src.str("ref") ?: src.str("branch")
        val repo = src.str("repo")
        val url = src.str("url")
        return when {
            repo != null && !repo.contains("://") ->
                repo.split('/').takeIf { it.size >= 2 }?.let { (ow, rp) -> githubArchive(ow, rp.removeSuffix(".git"), ref ?: HEAD, emptyList()) }
            url != null -> repoArchive(if (ref != null && url.contains(GITHUB)) url.removeSuffix(".git") + "/tree/$ref" else url)
            else -> null
        }
    }

    // Gleiche Archive einmal laden, Unterpfade zusammenführen.
    private fun merge(list: List<SkillDownload>): List<SkillDownload> = list.groupBy { it.urls }.map { (urls, group) ->
        val subPaths = if (group.any { it.subPaths.isEmpty() }) emptyList() else group.flatMap { it.subPaths }.distinct()
        SkillDownload(urls, subPaths, group.joinToString(", ") { it.label })
    }

    private fun github(parts: List<String>): SkillDownload {
        val (owner, repo) = parts
        val ref = if (parts.getOrNull(2) == "tree") parts.getOrNull(3) else null
        val sub = if (ref != null) parts.drop(4) else emptyList()
        return githubArchive(owner, repo.removeSuffix(".git"), ref ?: HEAD, listOfNotNull(sub.joinToString("/").takeIf { it.isNotEmpty() }))
    }

    private fun githubArchive(owner: String, repo: String, ref: String, sub: List<String>) =
        SkillDownload(listOf("https://github.com/$owner/$repo/archive/$ref.zip"), sub, "$owner/$repo")

    private fun gitlab(host: String, parts: List<String>): SkillDownload {
        val dash = parts.indexOf("-")
        val repoPath = if (dash > 0) parts.take(dash) else parts
        val ref = if (dash > 0 && parts.getOrNull(dash + 1) == "tree") parts.getOrNull(dash + 2) else null
        val sub = if (ref != null) parts.drop(dash + 3).joinToString("/") else ""
        return gitlabArchive(host, repoPath.map { it.removeSuffix(".git") }, ref ?: HEAD, listOfNotNull(sub.takeIf { it.isNotEmpty() }))
    }

    private fun gitlabArchive(host: String, repoPath: List<String>, ref: String, sub: List<String>): SkillDownload {
        val repo = repoPath.last()
        val refs = if (ref == HEAD) listOf(HEAD) + FALLBACK_REFS else listOf(ref)
        val base = "https://$host/${repoPath.joinToString("/")}/-/archive"
        return SkillDownload(refs.map { "$base/$it/$repo-$it.zip" }, sub, repoPath.joinToString("/"))
    }

    private fun bitbucket(parts: List<String>): SkillDownload {
        val (owner, repo) = parts
        val r = repo.removeSuffix(".git")
        val ref = if (parts.getOrNull(2) == "src") parts.getOrNull(3) else null
        val refs = ref?.let { listOf(it) } ?: FALLBACK_REFS
        return SkillDownload(refs.map { "https://bitbucket.org/$owner/$r/get/$it.zip" }, emptyList(), "$owner/$r")
    }

    // Gitea/Forgejo (Codeberg u. a.): /<o>/<r>/src/branch/<ref>/<pfad>, Archiv /archive/<ref>.zip.
    private fun gitea(host: String, parts: List<String>): SkillDownload {
        val (owner, repo) = parts
        val r = repo.removeSuffix(".git")
        val ref = if (parts.getOrNull(2) == "src" && parts.getOrNull(3) == "branch") parts.getOrNull(4) else null
        val sub = if (ref != null) parts.drop(5).joinToString("/") else ""
        val refs = ref?.let { listOf(it) } ?: FALLBACK_REFS
        return SkillDownload(refs.map { "https://$host/$owner/$r/archive/$it.zip" }, listOfNotNull(sub.takeIf { it.isNotEmpty() }), "$owner/$r")
    }

    // Ordner über `.claude-plugin/` bzw. Ordner der Datei (Pfadteile ab der Repository-Wurzel).
    private fun baseDir(pathInRepo: List<String>): String {
        val dir = pathInRepo.dropLast(1)
        return (if (dir.lastOrNull() == ".claude-plugin") dir.dropLast(1) else dir).joinToString("/")
    }

    private fun join(dir: String, path: String): String =
        listOf(dir, path.removePrefix("./").trim('/')).filter { it.isNotEmpty() && it != "." }.joinToString("/")

    private fun parse(text: String): JsonElement? = runCatching { json.parseToJsonElement(text.trim()) }.getOrNull()

    private fun JsonObject.str(key: String): String? = (this[key] as? JsonPrimitive)?.contentOrNull?.takeIf { it.isNotBlank() }
}
