// Plugin: GitHub Pull Requests und Issues
package com.codeforge.plugin.githubprs

import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/** Fehler der GitHub-API. */
class GitHubException(val code: Int, message: String) : Exception(message)

/** Kleiner REST-Client (blockierend, auf Dispatchers.IO aufrufen). */
class GhClient(private val apiUrl: String, private val token: String) {
    /** Pull Requests ([state] open/closed/all). */
    fun pulls(repo: RepoRef, state: String): List<Item> =
        GitHub.parseItems(get("/repos/$repo/pulls?state=$state&per_page=$PAGE&sort=updated&direction=desc"), pulls = true)

    /** Issues ohne Pull Requests. */
    fun issues(repo: RepoRef, state: String): List<Item> =
        GitHub.parseItems(get("/repos/$repo/issues?state=$state&per_page=$PAGE&sort=updated&direction=desc"), pulls = false)

    /** Ein Pull Request mit Head/Base. */
    fun pull(repo: RepoRef, number: Int): Item = GitHub.parseItem(get("/repos/$repo/pulls/$number"), pull = true)

    /** Kommentare eines Issues oder Pull Requests. */
    fun comments(repo: RepoRef, number: Int): List<Comment> = GitHub.parseComments(get("/repos/$repo/issues/$number/comments?per_page=$PAGE"))

    /** Geänderte Dateien eines Pull Requests. */
    fun files(repo: RepoRef, number: Int): List<PrFile> = GitHub.parseFiles(get("/repos/$repo/pulls/$number/files?per_page=$PAGE"))

    /** Prüfungen eines Commits. */
    fun checks(repo: RepoRef, sha: String): Checks =
        GitHub.parseChecks(get("/repos/$repo/commits/${URLEncoder.encode(sha, "UTF-8")}/check-runs?per_page=$PAGE"))

    /** Kommentar schreiben. */
    fun comment(repo: RepoRef, number: Int, body: String) {
        send("/repos/$repo/issues/$number/comments", "POST", JSONObject().put("body", body))
    }

    /** Issue anlegen; liefert die Nummer. */
    fun createIssue(repo: RepoRef, title: String, body: String): Int =
        JSONObject(send("/repos/$repo/issues", "POST", JSONObject().put("title", title).put("body", body))).optInt("number")

    /** Issue oder Pull Request schließen bzw. wieder öffnen. */
    fun setState(repo: RepoRef, number: Int, open: Boolean) {
        send("/repos/$repo/issues/$number", "PATCH", JSONObject().put("state", if (open) "open" else "closed"))
    }

    private fun get(path: String): String = read(open(path, "GET"))

    private fun send(path: String, method: String, body: JSONObject): String {
        val c = open(path, method)
        c.doOutput = true
        c.setRequestProperty("Content-Type", "application/json; charset=utf-8")
        c.outputStream.use { it.write(body.toString().toByteArray()) }
        return read(c)
    }

    private fun open(path: String, method: String): HttpURLConnection =
        (URL(apiUrl.trimEnd('/') + path).openConnection() as HttpURLConnection).apply {
            requestMethod = method
            connectTimeout = TIMEOUT_MS
            readTimeout = TIMEOUT_MS
            setRequestProperty("Accept", "application/vnd.github+json")
            setRequestProperty("X-GitHub-Api-Version", API_VERSION)
            setRequestProperty("User-Agent", "CodeForgeMobile")
            if (token.isNotBlank()) setRequestProperty("Authorization", "Bearer $token")
        }

    private fun read(c: HttpURLConnection): String = try {
        val code = c.responseCode
        val stream = if (code in OK) c.inputStream else c.errorStream
        val body = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
        if (code !in OK) throw GitHubException(code, "HTTP $code: ${GitHub.apiMessage(body)}")
        body
    } finally {
        c.disconnect()
    }

    private companion object {
        const val TIMEOUT_MS = 20_000
        const val PAGE = 50
        const val API_VERSION = "2022-11-28"
        val OK = 200..299
    }
}
