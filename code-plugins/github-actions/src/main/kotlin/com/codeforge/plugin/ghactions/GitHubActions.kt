// Plugin: GitHub Actions
package com.codeforge.plugin.ghactions

import java.io.File
import org.json.JSONArray
import org.json.JSONObject

/** owner/name eines GitHub-Repositorys. */
data class RepoRef(val owner: String, val name: String) {
    override fun toString() = "$owner/$name"
}

/** Ein Workflow-Lauf. */
data class WorkflowRun(
    val id: Long,
    val name: String,
    val title: String,
    val branch: String,
    val event: String,
    val status: String,
    val conclusion: String?,
    val number: Int,
    val createdAt: String,
    val url: String
)

/** Schritt eines Jobs. */
data class JobStep(val number: Int, val name: String, val status: String, val conclusion: String?)

/** Job eines Laufs. */
data class WorkflowJob(val id: Long, val name: String, val status: String, val conclusion: String?, val steps: List<JobStep>)

/** Reine Logik: Remote lesen, Antworten der REST-API auswerten, Logs aufbereiten. */
object GitHubActions {

    private const val MAX_MESSAGE = 200

    private val REMOTE = Regex("""github\.com[:/]+([\w.-]+)/([\w.-]+?)(?:\.git)?/?$""")
    private val LOG_TIME = Regex("""^\d{4}-\d{2}-\d{2}T\d{2}:\d{2}:\d{2}(?:\.\d+)?Z\s""")
    private val ANSI = Regex("""\u001B\[[0-9;]*m""")

    /** owner/name aus einer Remote-URL (https, ssh, git@). */
    fun parseRemote(url: String): RepoRef? = REMOTE.find(url.trim())?.let { RepoRef(it.groupValues[1], it.groupValues[2]) }

    /** owner/name aus „owner/name“. */
    fun parseSlug(slug: String): RepoRef? = slug.trim().split('/').takeIf { it.size == 2 && it.all(String::isNotBlank) }
        ?.let { RepoRef(it[0], it[1]) }

    /** URL des Remotes „origin“ (sonst des ersten) aus `.git/config` im Projekt. */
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

    /** Läufe aus `GET /repos/{o}/{r}/actions/runs`. */
    fun parseRuns(json: String): List<WorkflowRun> {
        val runs = JSONObject(json).optJSONArray("workflow_runs") ?: return emptyList()
        return runs.objects().map { r ->
            WorkflowRun(
                id = r.getLong("id"),
                name = r.optString("name"),
                title = r.optString("display_title").ifBlank { r.optJSONObject("head_commit")?.optString("message").orEmpty() }
                    .lineSequence().first(),
                branch = r.optString("head_branch"),
                event = r.optString("event"),
                status = r.optString("status"),
                conclusion = r.optNullable("conclusion"),
                number = r.optInt("run_number"),
                createdAt = r.optString("created_at"),
                url = r.optString("html_url")
            )
        }
    }

    /** Jobs aus `GET …/runs/{id}/jobs`. */
    fun parseJobs(json: String): List<WorkflowJob> {
        val jobs = JSONObject(json).optJSONArray("jobs") ?: return emptyList()
        return jobs.objects().map { j ->
            WorkflowJob(
                id = j.getLong("id"),
                name = j.optString("name"),
                status = j.optString("status"),
                conclusion = j.optNullable("conclusion"),
                steps = (j.optJSONArray("steps") ?: JSONArray()).objects().map { s ->
                    JobStep(s.optInt("number"), s.optString("name"), s.optString("status"), s.optNullable("conclusion"))
                }
            )
        }
    }

    /** Anzeige von Status/Ergebnis. */
    fun label(status: String, conclusion: String?): String = when {
        status == "queued" || status == "waiting" || status == "pending" -> "wartet"
        status == "in_progress" -> "läuft"
        conclusion == "success" -> "erfolgreich"
        conclusion == "failure" -> "fehlgeschlagen"
        conclusion == "cancelled" -> "abgebrochen"
        conclusion == "skipped" -> "übersprungen"
        conclusion == "timed_out" -> "Zeitlimit"
        else -> conclusion ?: status
    }

    /** Fehlgeschlagen (Abschluss mit Fehler). */
    fun failed(conclusion: String?) = conclusion == "failure" || conclusion == "timed_out" || conclusion == "startup_failure"

    /** Läuft noch oder wartet. */
    fun active(status: String) = status != "completed"

    /** Log ohne Zeitstempel und Farbcodes, höchstens [maxLines] letzte Zeilen. */
    fun cleanLog(raw: String, maxLines: Int): List<String> = raw.lineSequence()
        .map { LOG_TIME.replace(it, "") }
        .map { ANSI.replace(it, "") }
        .toList()
        .takeLast(maxLines)

    /** Erste Zeile einer Fehlermeldung der API (`message`). */
    fun apiMessage(body: String): String = runCatching { JSONObject(body).optString("message") }.getOrNull()
        ?.takeIf { it.isNotBlank() } ?: body.take(MAX_MESSAGE)

    private fun JSONArray.objects(): List<JSONObject> = (0 until length()).mapNotNull { optJSONObject(it) }
    private fun JSONObject.optNullable(key: String): String? = if (isNull(key)) null else optString(key).ifBlank { null }
}
