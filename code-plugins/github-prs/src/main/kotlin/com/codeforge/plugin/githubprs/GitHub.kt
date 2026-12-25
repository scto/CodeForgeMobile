// Plugin: GitHub Pull Requests und Issues
package com.codeforge.plugin.githubprs

import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/** owner/name eines GitHub-Repositorys. */
data class RepoRef(val owner: String, val name: String) {
    override fun toString() = "$owner/$name"
}

/** Pull Request oder Issue in der Liste. */
data class Item(
    val number: Int,
    val title: String,
    val state: String,
    val author: String,
    val updatedAt: String,
    val labels: List<String>,
    val comments: Int,
    val isPr: Boolean,
    val draft: Boolean,
    val body: String,
    val url: String,
    val headRef: String? = null,
    val headSha: String? = null,
    val baseRef: String? = null
)

/** Kommentar. */
data class Comment(val author: String, val body: String, val createdAt: String)

/** Geänderte Datei eines Pull Requests. */
data class PrFile(val name: String, val status: String, val additions: Int, val deletions: Int, val patch: String?)

/** Zusammenfassung der Prüfungen (Check-Runs) eines Commits. */
data class Checks(val success: Int = 0, val failed: Int = 0, val pending: Int = 0) {
    /** Keine Prüfungen. */
    val empty: Boolean get() = success + failed + pending == 0
}

/** Reine Logik: Remote lesen, Antworten der REST-API auswerten. */
object GitHub {
    private const val MAX_MESSAGE = 200
    private val REMOTE = Regex("""github\.com[:/]+([\w.-]+)/([\w.-]+?)(?:\.git)?/?$""")

    /** owner/name aus einer Remote-URL (https, ssh, git@). */
    fun parseRemote(url: String): RepoRef? = REMOTE.find(url.trim())?.let { RepoRef(it.groupValues[1], it.groupValues[2]) }

    /** owner/name aus „owner/name“. */
    fun parseSlug(slug: String): RepoRef? = slug.trim().split('/').takeIf { it.size == 2 && it.all(String::isNotBlank) }
        ?.let { RepoRef(it[0], it[1]) }

    /** URL des Remotes „origin“ (sonst des ersten) aus `.git/config`. */
    fun originUrl(projectRoot: File): String? {
        val config = gitConfig(projectRoot)?.takeIf { it.isFile }?.readText() ?: return null
        var section = ""
        val urls = LinkedHashMap<String, String>()
        config.lineSequence().map { it.trim() }.forEach { line ->
            when {
                line.startsWith("[") -> section = line
                line.startsWith("url") && section.startsWith("[remote") ->
                    urls[section.substringAfter('"').substringBefore('"')] = line.substringAfter('=').trim()
            }
        }
        return urls["origin"] ?: urls.values.firstOrNull()
    }

    /**
     * `config` des Repositorys, zu dem [start] gehört: sucht `.git` auch in übergeordneten Ordnern (Projekt als
     * Unterordner) und folgt `.git`-Dateien (`gitdir: …` bei Worktrees und Submodulen).
     */
    fun gitConfig(start: File): File? {
        var dir: File? = start.absoluteFile
        while (dir != null) {
            val git = File(dir, ".git")
            when {
                git.isDirectory -> return File(git, "config")
                git.isFile -> {
                    val target = git.readText().lineSequence().firstOrNull { it.startsWith("gitdir:") }
                        ?.substringAfter("gitdir:")?.trim() ?: return null
                    val gitDir = File(target).let { if (it.isAbsolute) it else File(dir, target) }
                    // Worktrees: gemeinsame config liegt im Haupt-Repository (commondir).
                    val common = File(gitDir, "commondir").takeIf { it.isFile }?.readText()?.trim()
                        ?.let { File(it).let { c -> if (c.isAbsolute) c else File(gitDir, it) } }
                    return File(common ?: gitDir, "config")
                }
            }
            dir = dir.parentFile
        }
        return null
    }

    /** Liste aus `/pulls` oder `/issues` (Issues-Endpunkt: Pull Requests werden ausgefiltert). */
    fun parseItems(json: String, pulls: Boolean): List<Item> = JSONArray(json).objects()
        .filter { pulls || !it.has("pull_request") }
        .map { item(it, pulls) }

    /** Ein einzelner Pull Request oder ein Issue. */
    fun parseItem(json: String, pull: Boolean): Item = item(JSONObject(json), pull)

    /** Kommentare. */
    fun parseComments(json: String): List<Comment> = JSONArray(json).objects().map {
        Comment(it.optJSONObject("user")?.optString("login").orEmpty(), it.optString("body"), it.optString("created_at"))
    }

    /** Geänderte Dateien. */
    fun parseFiles(json: String): List<PrFile> = JSONArray(json).objects().map {
        PrFile(it.optString("filename"), it.optString("status"), it.optInt("additions"), it.optInt("deletions"),
            if (it.isNull("patch")) null else it.optString("patch"))
    }

    /** Check-Runs eines Commits zusammenfassen. */
    fun parseChecks(json: String): Checks {
        val runs = JSONObject(json).optJSONArray("check_runs")?.objects().orEmpty()
        return Checks(
            success = runs.count { it.optString("conclusion") in setOf("success", "neutral", "skipped") },
            failed = runs.count { it.optString("conclusion") in setOf("failure", "timed_out", "cancelled", "action_required") },
            pending = runs.count { it.optString("status") != "completed" },
        )
    }

    /** Fehlermeldung aus einer Antwort. */
    fun apiMessage(body: String): String = runCatching { JSONObject(body).optString("message") }.getOrNull()
        ?.ifBlank { null } ?: body.take(MAX_MESSAGE)

    /** Kurze Zeitangabe aus ISO-8601 („2026-12-17“ oder „vor 3 h“ relativ zu [nowMillis]). */
    fun ago(iso: String, nowMillis: Long): String {
        val t = runCatching { java.time.Instant.parse(iso).toEpochMilli() }.getOrNull() ?: return iso.take(DATE_LEN)
        val min = (nowMillis - t) / MINUTE
        return when {
            min < 1 -> "gerade eben"
            min < HOUR_MIN -> "vor $min min"
            min < DAY_MIN -> "vor ${min / HOUR_MIN} h"
            min < MONTH_MIN -> "vor ${min / DAY_MIN} d"
            else -> iso.take(DATE_LEN)
        }
    }

    private fun item(o: JSONObject, pull: Boolean) = Item(
        number = o.optInt("number"),
        title = o.optString("title"),
        state = if (pull && !o.isNull("merged_at") && o.optString("merged_at").isNotEmpty()) "merged" else o.optString("state"),
        author = o.optJSONObject("user")?.optString("login").orEmpty(),
        updatedAt = o.optString("updated_at"),
        labels = o.optJSONArray("labels")?.objects()?.map { it.optString("name") }.orEmpty(),
        comments = o.optInt("comments"),
        isPr = pull,
        draft = o.optBoolean("draft"),
        body = if (o.isNull("body")) "" else o.optString("body"),
        url = o.optString("html_url"),
        headRef = o.optJSONObject("head")?.optString("ref"),
        headSha = o.optJSONObject("head")?.optString("sha"),
        baseRef = o.optJSONObject("base")?.optString("ref"),
    )

    private fun JSONArray.objects(): List<JSONObject> = (0 until length()).mapNotNull { optJSONObject(it) }

    private const val DATE_LEN = 10
    private const val MINUTE = 60_000L
    private const val HOUR_MIN = 60
    private const val DAY_MIN = 1_440
    private const val MONTH_MIN = 43_200
}
