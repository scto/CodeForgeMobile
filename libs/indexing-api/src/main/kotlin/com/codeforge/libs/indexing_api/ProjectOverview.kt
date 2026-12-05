/**
 * Modul: :libs:indexing-api
 * @author Thomas Schmid
 */
package com.codeforge.libs.indexing_api

import java.io.File

/** Kompakte Projektübersicht aus dem Index (z. B. als Kontext für den Agenten), ohne Dateizugriff. */
object ProjectOverview {

    private const val MAX_MODULES = 60
    private const val MAX_REPOS = 8

    /** Mehrzeiliger Text: Projektname, Module mit Dateizahl, Versionskataloge, Repositories, Dateiarten. */
    fun describe(index: ProjectIndex): String = buildString {
        val root = File(index.rootPath)
        append("Project: ").append(index.rootProjectName).append('\n')
        append("Files: ").append(index.files.size)
        val kinds = index.countByKind().filterKeys { it != IndexedFileKind.OTHER }.entries.sortedByDescending { it.value }
        if (kinds.isNotEmpty()) append(" (").append(kinds.joinToString(", ") { "${it.key.label()} ${it.value}" }).append(')')
        append('\n')
        val perModule = index.files.groupingBy { index.moduleFor(it.path)?.gradlePath }.eachCount()
        val modules = index.modules.filter { !it.isRoot }
        if (modules.isNotEmpty()) {
            append("Gradle modules (").append(modules.size).append("):\n")
            modules.take(MAX_MODULES).forEach { m ->
                append("- ").append(m.gradlePath).append(" → ").append(relative(root, m.directory))
                append(" (").append(perModule[m.gradlePath] ?: 0).append(" files")
                if (m.buildFile == null) append(", no build file")
                append(")\n")
            }
            if (modules.size > MAX_MODULES) append("- … ").append(modules.size - MAX_MODULES).append(" more\n")
        }
        if (index.versionCatalogs.isNotEmpty()) {
            append("Version catalogs: ").append(index.versionCatalogs.joinToString(", ") { relative(root, it) }).append('\n')
        }
        val repos = index.repositories.map { it.repository.name }.distinct()
        if (repos.isNotEmpty()) append("Repositories: ").append(repos.take(MAX_REPOS).joinToString(", ")).append('\n')
    }.trimEnd()

    private fun relative(root: File, path: String): String =
        File(path).relativeTo(root).path.replace(File.separatorChar, '/').ifEmpty { "." }

    private fun IndexedFileKind.label(): String = when (this) {
        IndexedFileKind.KOTLIN_SOURCE -> "Kotlin"
        IndexedFileKind.JAVA_SOURCE -> "Java"
        IndexedFileKind.ANDROID_RESOURCE_XML -> "resource XML"
        IndexedFileKind.GRADLE_BUILD -> "build scripts"
        IndexedFileKind.GRADLE_SETTINGS -> "settings"
        IndexedFileKind.GRADLE_SCRIPT -> "Gradle scripts"
        IndexedFileKind.VERSION_CATALOG -> "catalogs"
        IndexedFileKind.GRADLE_PROPERTIES -> "properties"
        IndexedFileKind.OTHER -> "other"
    }
}
