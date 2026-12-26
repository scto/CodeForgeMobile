/**
 * Modul: :libs:agent
 */
package com.codeforge.libs.agent

/** Findet Skill-Ordner in einer Liste von Archiv-Einträgen. */
internal object SkillArchive {
    /**
     * Ordner (mit abschließendem `/`, leer = Archivwurzel), die direkt eine `SKILL.md` enthalten; liegt ein solcher
     * Ordner in einem anderen Skill-Ordner, gehört er zu diesem (Beispiele, Vorlagen) und zählt nicht.
     */
    fun skillDirs(names: List<String>): List<String> {
        val dirs = names.filter { it == SkillInstaller.SKILL_FILE || it.endsWith("/" + SkillInstaller.SKILL_FILE) }
            .map { it.removeSuffix(SkillInstaller.SKILL_FILE) }
            .distinct()
            .sortedBy { it.length }
        return dirs.filter { d -> dirs.all { other -> other == d || !d.startsWith(other) } }.sorted()
    }
}
