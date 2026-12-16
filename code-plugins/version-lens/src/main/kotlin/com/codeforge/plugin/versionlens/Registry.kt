package com.codeforge.plugin.versionlens

import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/** Fragt die neueste Version einer Abhängigkeit bei ihrer Paketquelle ab (Maven-Metadaten, pub.dev, crates.io, npm). */
object Registry {
    private val MAVEN_REPOS = listOf(
        "https://dl.google.com/android/maven2",
        "https://repo1.maven.org/maven2",
        "https://maven-central.storage-download.googleapis.com/maven2",
        "https://plugins.gradle.org/m2",
    )
    private val VERSION_TAG = Regex("""<version>([^<]+)</version>""")
    private val JSON_STRING = { key: String -> Regex(""""$key"\s*:\s*"([^"]+)"""") }

    /** Alle bekannten Versionen bzw. die neueste (Liste mit einem Eintrag); leer, wenn nichts gefunden. */
    fun versions(dep: Dependency): List<String> = when (dep.ecosystem) {
        Ecosystem.MAVEN -> maven(dep.coordinate)
        Ecosystem.PUB -> listOfNotNull(get("https://pub.dev/api/packages/${enc(dep.coordinate)}")?.let { latestOf(it, "version") })
        Ecosystem.CRATES -> listOfNotNull(get("https://crates.io/api/v1/crates/${enc(dep.coordinate)}")?.let { body ->
            JSON_STRING("max_stable_version").find(body)?.groupValues?.get(1) ?: JSON_STRING("max_version").find(body)?.groupValues?.get(1)
        })
        Ecosystem.NPM -> listOfNotNull(get("https://registry.npmjs.org/${dep.coordinate.replace("/", "%2F")}/latest")?.let {
            JSON_STRING("version").find(it)?.groupValues?.get(1)
        })
    }

    /** Versionen aus `maven-metadata.xml` (erstes Repository mit Treffer). */
    fun maven(coordinate: String): List<String> {
        val (group, artifact) = coordinate.split(':').let { if (it.size < 2) return emptyList() else it[0] to it[1] }
        val path = group.replace('.', '/') + "/" + artifact + "/maven-metadata.xml"
        for (repo in MAVEN_REPOS) {
            val xml = get("$repo/$path") ?: continue
            val versions = parseMavenMetadata(xml)
            if (versions.isNotEmpty()) return versions
        }
        return emptyList()
    }

    fun parseMavenMetadata(xml: String): List<String> = VERSION_TAG.findAll(xml).map { it.groupValues[1].trim() }.toList()

    // pub.dev: {"latest":{"version":"1.2.3",…}}
    private fun latestOf(body: String, key: String): String? {
        val latest = body.indexOf("\"latest\"").takeIf { it >= 0 } ?: return null
        return JSON_STRING(key).find(body, latest)?.groupValues?.get(1)
    }

    private fun enc(s: String) = URLEncoder.encode(s, "UTF-8")

    private fun get(url: String): String? = runCatching {
        val c = URL(url).openConnection() as HttpURLConnection
        c.connectTimeout = TIMEOUT_MS
        c.readTimeout = TIMEOUT_MS
        c.setRequestProperty("User-Agent", "CodeForgeMobile-VersionLens (https://github.com/scto/CodeForgeMobile)")
        c.setRequestProperty("Accept", "application/json, application/xml, */*")
        try {
            if (c.responseCode != HttpURLConnection.HTTP_OK) null else c.inputStream.bufferedReader().use { it.readText() }
        } finally {
            c.disconnect()
        }
    }.getOrNull()

    private const val TIMEOUT_MS = 8_000
}
