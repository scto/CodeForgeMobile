/**
 * Modul: :libs:agent
 *
 * Installiert Skills für den KI-Agenten in einen Ordner des Nutzers (je Skill ein Unterordner mit `SKILL.md`).
 * Quellen: ZIP-Archiv (Skill-Ordner, `.skill`-Paket, Repository- oder Plugin-Archiv mit beliebig vielen Skills in
 * Unterordnern, z. B. `skills/<name>/SKILL.md` oder `plugins/<p>/skills/<name>/SKILL.md`) oder ein einzelner
 * `SKILL.md`-Text. Archive werden gegen Zip-Slip, zu viele Dateien und zu große Inhalte geprüft;
 * ausführbare Rechte werden nicht gesetzt – Skills sind Anleitungen, keine Programme.
 */
package com.codeforge.libs.agent

import java.io.File
import java.io.InputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream

/** Ergebnis einer Installation. */
sealed interface SkillInstallResult {
    /** Installiert (oder ersetzt, wenn [replaced]). */
    data class Installed(val skill: AgentSkill, val replaced: Boolean) : SkillInstallResult

    /** Abgelehnt mit Begründung (deutsch, für die Oberfläche). */
    data class Failed(val reason: String) : SkillInstallResult

    /** Mehrere Skills aus einem Archiv, Repository oder Marketplace: [installed], dazu [failed] mit Begründung. */
    data class Batch(val installed: List<Installed>, val failed: List<String>) : SkillInstallResult
}

/** Fasst Einzelergebnisse zusammen: eines → dieses, keines installiert → Fehler, sonst [SkillInstallResult.Batch]. */
fun List<SkillInstallResult>.combined(): SkillInstallResult {
    val installed = flatMap { r ->
        when (r) {
            is SkillInstallResult.Installed -> listOf(r)
            is SkillInstallResult.Batch -> r.installed
            is SkillInstallResult.Failed -> emptyList()
        }
    }
    val failed = flatMap { r ->
        when (r) {
            is SkillInstallResult.Failed -> listOf(r.reason)
            is SkillInstallResult.Batch -> r.failed
            is SkillInstallResult.Installed -> emptyList()
        }
    }
    return when {
        installed.isEmpty() -> SkillInstallResult.Failed(failed.distinct().joinToString("\n").ifBlank { "Keine Skills gefunden." })
        installed.size == 1 && failed.isEmpty() -> installed.single()
        else -> SkillInstallResult.Batch(installed, failed)
    }
}

/** Abbruch mit einer Begründung für die Oberfläche. */
private class SkillInstallException(message: String) : Exception(message)

/** Installiert, listet und entfernt Skills unterhalb von [root]. */
class SkillInstaller(private val root: File) {

    /** Installierte Skills, nach Name sortiert. */
    fun installed(): List<AgentSkill> = ProjectContext.loadSkills(root)

    /** Entfernt den installierten Skill [name]; `false`, wenn es ihn nicht gibt. */
    fun remove(name: String): Boolean {
        val dir = installed().firstOrNull { it.name == name }?.dir
        return dir != null && dir.parentFile?.canonicalFile == root.canonicalFile && dir.deleteRecursively()
    }

    /** Installiert einen Skill aus einem einzelnen `SKILL.md`-Text. */
    fun installMarkdown(text: String): SkillInstallResult = withStaging { staging ->
        if (text.length > MAX_FILE) fail("SKILL.md ist zu groß (max. ${MAX_FILE / KB} KB).")
        File(staging, SKILL_FILE).writeText(text)
        commit(staging)
    }

    /** Installiert einen Skill aus einem ZIP-Archiv. */
    fun installZip(input: InputStream): SkillInstallResult = withStaging { staging ->
        unpack(input, staging)
        commit(locateSkillDir(staging) ?: fail("Im Archiv wurde keine SKILL.md gefunden."))
    }

    /** Installiert Text oder ZIP je nach Inhalt (ZIP erkennt man an der Signatur `PK`); ZIPs mit allen Skills darin. */
    fun installBytes(bytes: ByteArray): SkillInstallResult =
        if (isZip(bytes)) installArchive(bytes) else installMarkdown(bytes.toString(Charsets.UTF_8))

    /**
     * Installiert alle Skills eines Archivs (Repository, Plugin, Marketplace oder Sammlung): jeder Ordner mit
     * `SKILL.md` wird ein Skill (verschachtelte `SKILL.md` innerhalb eines Skills zählen nicht). Mit [subPaths]
     * (relativ zur Archivwurzel, ohne den gemeinsamen Oberordner von Repository-Archiven) nur Skills darunter.
     */
    fun installArchive(bytes: ByteArray, subPaths: List<String> = emptyList()): SkillInstallResult = try {
        val names = entryNames(bytes)
        val prefix = commonTopFolder(names)
        val wanted = subPaths.map { prefix + it.trim('/').removePrefix("./").let { p -> if (p.isEmpty()) "" else "$p/" } }
        val dirs = SkillArchive.skillDirs(names).filter { d -> wanted.isEmpty() || wanted.any { d.startsWith(it) || it == "" } }
        if (dirs.isEmpty()) fail(if (subPaths.isEmpty()) "Im Archiv wurde keine SKILL.md gefunden." else "Keine SKILL.md unter ${subPaths.joinToString()}.")
        if (dirs.size > MAX_SKILLS) fail("Zu viele Skills im Archiv (max. $MAX_SKILLS).")
        val seen = HashSet<String>()
        dirs.map { dir ->
            withStaging { staging ->
                unpackPrefix(bytes, dir, staging)
                val name = ProjectContext.parseSkill(staging)?.name
                if (name != null && !seen.add(name)) fail("„$name“ kommt mehrfach vor (${dir.trimEnd('/')}).")
                commit(staging)
            }
        }.combined()
    } catch (e: SkillInstallException) {
        SkillInstallResult.Failed(e.message.orEmpty())
    }

    // Einträge (ohne macOS-Reste), für die Auswahl der Skill-Ordner vor dem Entpacken.
    private fun entryNames(bytes: ByteArray): List<String> {
        val names = ArrayList<String>()
        ZipInputStream(bytes.inputStream()).use { zip ->
            generateSequence { zip.nextEntry }.filterNot(::isJunk).forEach { e ->
                val name = e.name.replace('\\', '/')
                if (name.startsWith("/") || name.split('/').contains("..")) fail("Ungültiger Pfad im Archiv: $name")
                if (!e.isDirectory) names += name
                if (names.size > MAX_ARCHIVE_ENTRIES) fail("Archiv hat zu viele Einträge (max. $MAX_ARCHIVE_ENTRIES).")
            }
        }
        if (names.isEmpty()) fail("Das Archiv ist leer oder kein ZIP.")
        return names
    }

    // Nur die Einträge unter [prefix] entpacken (ein Skill), mit den Grenzen je Skill.
    private fun unpackPrefix(bytes: ByteArray, prefix: String, dest: File) {
        val budget = Budget()
        ZipInputStream(bytes.inputStream()).use { zip ->
            generateSequence { zip.nextEntry }.filterNot(::isJunk).forEach { entry ->
                val name = entry.name.replace('\\', '/')
                if (name.startsWith(prefix) && name.length > prefix.length) {
                    extract(zip, ZipEntry(name.removePrefix(prefix)), dest, budget)
                }
            }
        }
    }

    private inline fun withStaging(block: (File) -> SkillInstallResult): SkillInstallResult {
        root.mkdirs()
        val staging = File(root, ".staging-${System.nanoTime()}").apply { mkdirs() }
        return try {
            block(staging)
        } catch (e: SkillInstallException) {
            SkillInstallResult.Failed(e.message.orEmpty())
        } finally {
            staging.deleteRecursively()
        }
    }

    private fun unpack(input: InputStream, dest: File) {
        val budget = Budget()
        ZipInputStream(input).use { zip ->
            generateSequence { zip.nextEntry }.filterNot(::isJunk).forEach { entry -> extract(zip, entry, dest, budget) }
        }
        if (budget.files == 0) fail("Das Archiv ist leer oder kein ZIP.")
    }

    private fun extract(zip: ZipInputStream, entry: ZipEntry, dest: File, budget: Budget) {
        val name = entry.name.replace('\\', '/')
        val target = File(dest, name)
        if (!target.canonicalPath.startsWith(dest.canonicalPath + File.separator)) fail("Ungültiger Pfad im Archiv: $name")
        if (entry.isDirectory) {
            target.mkdirs()
            return
        }
        if (++budget.files > MAX_FILES) fail("Zu viele Dateien im Archiv (max. $MAX_FILES).")
        target.parentFile?.mkdirs()
        target.outputStream().use { out ->
            val buf = ByteArray(BUFFER)
            var n = zip.read(buf)
            while (n >= 0) {
                budget.bytes += n
                if (budget.bytes > MAX_TOTAL) fail("Archiv ist entpackt zu groß (max. ${MAX_TOTAL / (KB * KB)} MB).")
                out.write(buf, 0, n)
                n = zip.read(buf)
            }
        }
    }

    // SKILL.md im Wurzelordner oder im einzigen Unterordner (übliche Paketierung als `<name>/SKILL.md`).
    private fun locateSkillDir(dir: File): File? =
        if (File(dir, SKILL_FILE).isFile) {
            dir
        } else {
            dir.listFiles { f -> f.isDirectory }.orEmpty().singleOrNull()?.takeIf { File(it, SKILL_FILE).isFile }
        }

    private fun commit(skillDir: File): SkillInstallResult {
        val parsed = ProjectContext.parseSkill(skillDir)
            ?: fail("SKILL.md braucht einen Namen und eine Beschreibung (Frontmatter name/description).")
        val target = File(root, parsed.name)
        val replaced = target.exists()
        if (replaced) target.deleteRecursively()
        if (!skillDir.copyRecursively(target, overwrite = true)) fail("Skill konnte nicht gespeichert werden.")
        val installed = ProjectContext.parseSkill(target) ?: fail("Skill konnte nach dem Speichern nicht gelesen werden.")
        return SkillInstallResult.Installed(installed, replaced)
    }

    private class Budget(var files: Int = 0, var bytes: Long = 0)

    /** Grenzen und Dateinamen. */
    companion object {
        /** Name der Skill-Datei. */
        const val SKILL_FILE = "SKILL.md"

        /** Höchstzahl der Dateien in einem Archiv. */
        const val MAX_FILES = 200

        /** Höchstgröße eines entpackten Archivs. */
        const val MAX_TOTAL = 8L * 1024 * 1024

        /** Höchstgröße einer einzelnen `SKILL.md`. */
        const val MAX_FILE = 256 * 1024

        /** Höchstzahl der Skills in einem Archiv (Repository, Marketplace). */
        const val MAX_SKILLS = 100

        /** Höchstzahl der Einträge eines Archivs (Repository-Archive enthalten viel mehr als die Skills). */
        const val MAX_ARCHIVE_ENTRIES = 50_000
        private const val KB = 1024
        private const val BUFFER = 16 * 1024

        private fun isJunk(e: ZipEntry): Boolean =
            e.name.startsWith("__MACOSX/") || e.name.substringAfterLast('/').startsWith("._")

        private fun fail(reason: String): Nothing = throw SkillInstallException(reason)

        private fun isZip(bytes: ByteArray) = bytes.size >= 2 && bytes[0] == 'P'.code.toByte() && bytes[1] == 'K'.code.toByte()

        // Gemeinsamer Oberordner (Repository-Archive: `repo-main/…`), sonst leer.
        private fun commonTopFolder(names: List<String>): String {
            val first = names.first().substringBefore('/', "")
            return if (first.isNotEmpty() && names.all { it.startsWith("$first/") }) "$first/" else ""
        }
    }
}
