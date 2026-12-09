// Modul: :core:data
package com.codeforge.core.data.repository

import com.codeforge.core.domain.extension.RequirementContribution
import com.codeforge.core.domain.extension.RequirementManager
import java.io.File

/**
 * Vermerkt, welche Voraussetzungen die App für welches Plugin installiert hat (Zeilen `plugin<TAB>manager<TAB>name`).
 * Beim Deinstallieren werden nur diese Einträge entfernt – Programme, die vorher schon da waren, bleiben.
 */
internal class InstalledByLedger(private val file: File) {

    /** Ein Vermerk. */
    data class Entry(val owner: String, val manager: RequirementManager, val name: String) {
        /** Schlüssel für Vergleiche über Plugins hinweg. */
        val key: String get() = "${manager.id}:$name"
    }

    @Synchronized
    fun add(owner: String, requirement: RequirementContribution) {
        val entries = read()
        val entry = Entry(owner, requirement.manager, requirement.name)
        if (entry in entries) return
        write(entries + entry)
    }

    /** Entfernt die Vermerke von [owner]; liefert die, die danach kein anderes Plugin mehr vermerkt hat. */
    @Synchronized
    fun release(owner: String): List<Entry> {
        val entries = read()
        val (mine, others) = entries.partition { it.owner == owner }
        if (mine.isEmpty()) return emptyList()
        write(others)
        val stillRecorded = others.map { it.key }.toSet()
        return mine.filter { it.key !in stillRecorded }.distinctBy { it.key }
    }

    /** Alle Vermerke. */
    @Synchronized
    fun entries(): List<Entry> = read()

    private fun read(): List<Entry> = if (!file.isFile) {
        emptyList()
    } else {
        file.readLines().mapNotNull { line ->
            val parts = line.split(TAB)
            val manager = parts.getOrNull(1)?.let(RequirementManager::of)
            if (parts.size == FIELDS && manager != null) Entry(parts[0], manager, parts[2]) else null
        }
    }

    private fun write(entries: List<Entry>) {
        file.parentFile?.mkdirs()
        val tmp = File(file.path + ".tmp")
        tmp.writeText(entries.joinToString("") { listOf(it.owner, it.manager.id, it.name).joinToString(TAB) + "\n" })
        if (!tmp.renameTo(file)) {
            file.writeText(tmp.readText())
            tmp.delete()
        }
    }

    /** Hilfen. */
    companion object {
        /** Dateiname im Ordner der Download-Voraussetzungen. */
        const val FILE_NAME = ".installed-by"
        private const val FIELDS = 3
        private const val TAB = "\t"

        /** Schlüssel einer Voraussetzung. */
        fun key(r: RequirementContribution): String = "${r.manager.id}:${r.name}"
    }
}
