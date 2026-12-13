/**
 * Modul: :libs:agent
 *
 * Installiert Skills für den KI-Agenten in einen Ordner des Nutzers (je Skill ein Unterordner mit `SKILL.md`).
 * Quellen: ZIP-Archiv (Skill-Ordner oder `.skill`-Paket, `SKILL.md` im Wurzelordner oder in genau einem Unterordner)
 * oder ein einzelner `SKILL.md`-Text. Archive werden gegen Zip-Slip, zu viele Dateien und zu große Inhalte geprüft;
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

    /** Installiert Text oder ZIP je nach Inhalt (ZIP erkennt man an der Signatur `PK`). */
    fun installBytes(bytes: ByteArray): SkillInstallResult =
        if (bytes.size >= 2 && bytes[0] == 'P'.code.toByte() && bytes[1] == 'K'.code.toByte()) {
            installZip(bytes.inputStream())
        } else {
            installMarkdown(bytes.toString(Charsets.UTF_8))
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
        private const val KB = 1024
        private const val BUFFER = 16 * 1024

        private fun isJunk(e: ZipEntry): Boolean =
            e.name.startsWith("__MACOSX/") || e.name.substringAfterLast('/').startsWith("._")

        private fun fail(reason: String): Nothing = throw SkillInstallException(reason)
    }
}
