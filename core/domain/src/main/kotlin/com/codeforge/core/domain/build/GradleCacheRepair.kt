package com.codeforge.core.domain.build

/**
 * Erkennt in der Build-Ausgabe einen beschädigten Gradle-Cache und liefert, was zu löschen ist.
 *
 * Typisch auf dem Telefon: Android beendet Build oder Daemon mitten im Schreiben, danach scheitert jede
 * Konfiguration an halb geschriebenen Dateien unter `~/.gradle/caches/<version>/transforms`, z. B.
 * „Could not deserialize analysis from a file: …/instrumentation-hierarchy.bin“. Abhilfe: Daemons beenden, die
 * betroffenen Cache-Ordner löschen, Build wiederholen (Gradle erzeugt sie neu; geladene Abhängigkeiten bleiben).
 */
object GradleCacheRepair {

    /** Gefundener Schaden: [dirs] sind die zu löschenden Ordner, [reason] die auslösende Ausgabezeile. */
    data class Diagnosis(val dirs: List<String>, val reason: String)

    private val SYMPTOMS = listOf(
        "Could not deserialize analysis from a file",
        "MergeInstrumentationAnalysisTransform",
        "Could not read workspace metadata from",
        "Corrupted DataBlock",
        "Corrupted IndexBlock",
        "Could not read entry",
        "java.io.EOFException",
        "is not a valid zip file",
        "zip END header not found",
        "Unexpected lock protocol found in lock file",
    )

    // Ordner eines Gradle-Caches: …/.gradle/caches/<version>/<bereich> (transforms, groovy-dsl, kotlin-dsl, …)
    private val CACHE_DIR = Regex("""(/[^\s:'"]*/\.gradle/caches/[0-9][^/\s]*/(transforms|groovy-dsl|kotlin-dsl|jars-\d+|generated-gradle-jars))(/|\s|$)""")

    /**
     * Diagnose für [lines] (Ausgabe eines fehlgeschlagenen Builds) oder `null`. Gelöscht werden nur Ordner unter
     * [gradleUserHome]`/caches`, die in einer Zeile mit Symptom bzw. im Fehlerblock genannt sind.
     */
    fun diagnose(lines: List<String>, gradleUserHome: String): Diagnosis? {
        val reason = lines.firstOrNull { line -> SYMPTOMS.any { line.contains(it) } } ?: return null
        val cachesRoot = gradleUserHome.trimEnd('/') + "/caches/"
        val dirs = lines.asSequence()
            .flatMap { CACHE_DIR.findAll(it).map { m -> m.groupValues[1] } }
            .filter { it.startsWith(cachesRoot) && !it.contains("..") }
            .distinct()
            .toList()
        if (dirs.isEmpty()) return null
        return Diagnosis(dirs, reason.trim())
    }
}
