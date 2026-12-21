package com.codeforge.core.domain.build

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import java.io.File

/**
 * Gradle, das schon auf dem Gerät liegt – für Projekte ohne eigenen Wrapper (`gradlew`). Ohne diesen Ersatz lädt
 * der Gradle-Wrapper bzw. die Tooling-API die Distribution von `services.gradle.org`; ohne Netz scheitert das mit
 * `UnknownHostException`.
 */
object LocalGradle {
    private val DIST = Regex("""gradle-(\d+(?:\.\d+)*)(?:-[\w.]+)?-(?:bin|all)""")

    /** `gradlew` im Projekt [root] oder `null`. */
    fun wrapperOf(root: File): File? = File(root, "gradlew").takeIf { it.isFile }

    /**
     * Installiertes Gradle-Verzeichnis (mit `bin/gradle`): zuerst das Termux-Paket unter `[prefix]/opt/gradle`,
     * sonst die neueste vom Wrapper schon geladene Distribution in `[gradleUserHome]/wrapper/dists`.
     */
    fun installedHome(prefix: File, gradleUserHome: File): File? =
        File(prefix, "opt/gradle").takeIf(::isGradleHome) ?: newestWrapperDist(File(gradleUserHome, "wrapper/dists"))

    /** Startskript `bin/gradle` eines Gradle-Verzeichnisses. */
    fun launcherOf(home: File): File = File(home, "bin/gradle")

    /**
     * Passt die `initializationOptions` des Gradle Language Servers an ein Projekt ohne Wrapper an: Er bekäme sonst
     * `gradleWrapperEnabled = true`, fände keinen Wrapper und lüde die Standardversion aus dem Netz. Dann wird
     * stattdessen [gradleHome] gesetzt. Eigene Angaben (`gradleHome`, `gradleVersion`) bleiben unangetastet.
     */
    fun adaptLanguageServerOptions(options: String?, root: File, gradleHome: File?): String? {
        if (options == null || gradleHome == null || wrapperOf(root) != null) return options
        val parsed = runCatching { Json.parseToJsonElement(options) }.getOrNull() as? JsonObject ?: return options
        val settings = parsed["settings"] as? JsonObject ?: return options
        val wrapper = (settings["gradleWrapperEnabled"] as? JsonPrimitive)?.booleanOrNull ?: return options
        if (!wrapper || isSet(settings["gradleHome"]) || isSet(settings["gradleVersion"])) return options
        val adapted = JsonObject(
            settings + mapOf(
                "gradleWrapperEnabled" to JsonPrimitive(false),
                "gradleHome" to JsonPrimitive(gradleHome.absolutePath),
            )
        )
        return JsonObject(parsed + ("settings" to adapted)).toString()
    }

    private fun isSet(value: Any?): Boolean =
        value != null && value !is JsonNull && !(value as? JsonPrimitive)?.contentOrNull.isNullOrBlank()

    private fun isGradleHome(dir: File): Boolean = launcherOf(dir).isFile

    // dists/gradle-9.9.4-bin/<hash>/gradle-9.9.4/bin/gradle – höchste Version zuerst.
    private fun newestWrapperDist(dists: File): File? =
        dists.listFiles().orEmpty()
            .mapNotNull { dir -> DIST.matchEntire(dir.name)?.let { dir to version(it.groupValues[1]) } }
            .sortedWith { a, b -> compareVersions(b.second, a.second) }
            .firstNotNullOfOrNull { (dir, _) ->
                dir.listFiles().orEmpty().flatMap { hash -> hash.listFiles().orEmpty().toList() }
                    .firstOrNull(::isGradleHome)
            }

    private fun version(text: String): List<Int> = text.split('.').map { it.toIntOrNull() ?: 0 }

    private fun compareVersions(a: List<Int>, b: List<Int>): Int {
        for (i in 0 until maxOf(a.size, b.size)) {
            val diff = a.getOrElse(i) { 0 } - b.getOrElse(i) { 0 }
            if (diff != 0) return diff
        }
        return 0
    }
}

/** Nicht erreichbarer Host aus einer Netzwerk-Fehlermeldung (`UnknownHostException: <host>` u. ä.) oder `null`. */
object NetworkFailure {
    private val PATTERNS = listOf(
        Regex("""UnknownHostException:\s*([\w.-]+)"""),
        Regex("""Could not resolve host:?\s*'?([\w.-]+)"""),
        Regex("""Unable to resolve host "?([\w.-]+)"""),
    )

    /** Host aus [message], wenn sie einen Namensauflösungsfehler beschreibt. */
    fun unreachableHost(message: String): String? =
        PATTERNS.firstNotNullOfOrNull { it.find(message)?.groupValues?.get(1) }
}
