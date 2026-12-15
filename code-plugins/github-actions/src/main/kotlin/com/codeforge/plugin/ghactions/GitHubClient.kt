// Plugin: GitHub Actions
package com.codeforge.plugin.ghactions

import java.net.HttpURLConnection
import java.net.URL

/** Fehler der GitHub-API. */
class GitHubException(val code: Int, message: String) : Exception(message)

/**
 * Kleiner REST-Client für die Actions-API (blockierend, auf Dispatchers.IO aufrufen). Logs leitet GitHub auf einen
 * Speicher-Link um; dem folgt der Client selbst – ohne das Token weiterzugeben.
 */
class GitHubClient(private val apiUrl: String, private val token: String) {

    /** Läufe des Repositorys. */
    fun runs(repo: RepoRef, perPage: Int): List<WorkflowRun> =
        GitHubActions.parseRuns(get("/repos/$repo/actions/runs?per_page=$perPage"))

    /** Jobs eines Laufs. */
    fun jobs(repo: RepoRef, runId: Long): List<WorkflowJob> =
        GitHubActions.parseJobs(get("/repos/$repo/actions/runs/$runId/jobs?per_page=100"))

    /** Log eines Jobs (Text). */
    fun jobLog(repo: RepoRef, jobId: Long): String {
        val first = open("/repos/$repo/actions/jobs/$jobId/logs", "GET", auth = true, follow = false)
        return when (val code = first.responseCode) {
            in REDIRECTS -> {
                val target = first.getHeaderField("Location") ?: throw GitHubException(code, "Umleitung ohne Ziel")
                first.disconnect()
                read(openUrl(URL(target), "GET", auth = false, follow = true))
            }
            else -> read(first)
        }
    }

    /** Lauf neu starten; [failedOnly] = nur fehlgeschlagene Jobs. */
    fun rerun(repo: RepoRef, runId: Long, failedOnly: Boolean) =
        post("/repos/$repo/actions/runs/$runId/" + if (failedOnly) "rerun-failed-jobs" else "rerun")

    /** Lauf abbrechen. */
    fun cancel(repo: RepoRef, runId: Long) = post("/repos/$repo/actions/runs/$runId/cancel")

    private fun get(path: String): String = read(open(path, "GET", auth = true, follow = true))

    private fun post(path: String) {
        read(open(path, "POST", auth = true, follow = true))
    }

    private fun open(path: String, method: String, auth: Boolean, follow: Boolean) =
        openUrl(URL(apiUrl.trimEnd('/') + path), method, auth, follow)

    private fun openUrl(url: URL, method: String, auth: Boolean, follow: Boolean): HttpURLConnection =
        (url.openConnection() as HttpURLConnection).apply {
            requestMethod = method
            instanceFollowRedirects = follow
            connectTimeout = TIMEOUT_MS
            readTimeout = TIMEOUT_MS
            setRequestProperty("Accept", "application/vnd.github+json")
            setRequestProperty("X-GitHub-Api-Version", API_VERSION)
            setRequestProperty("User-Agent", "CodeForgeMobile")
            if (auth && token.isNotBlank()) setRequestProperty("Authorization", "Bearer $token")
            if (method == "POST") {
                doOutput = true
                outputStream.use { it.write(ByteArray(0)) }
            }
        }

    private fun read(c: HttpURLConnection): String = try {
        val code = c.responseCode
        val stream = if (code in OK) c.inputStream else c.errorStream
        val body = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
        if (code !in OK) throw GitHubException(code, "HTTP $code: ${GitHubActions.apiMessage(body)}")
        body
    } finally {
        c.disconnect()
    }

    private companion object {
        const val TIMEOUT_MS = 20_000
        const val API_VERSION = "2022-11-28"
        val OK = 200..299
        val REDIRECTS = setOf(301, 302, 303, 307, 308)
    }
}
