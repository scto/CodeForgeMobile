// Modul: :feature:welcome
package com.codeforge.feature.welcome

import java.io.File

/**
 * Verwaltung eines Workspace (Projektordner im Projektstamm): Name prüfen, umbenennen und duplizieren.
 * Reine Dateisystem-Logik ohne Android-Abhängigkeit; wirkt nur innerhalb des Projektstamms.
 */
internal object ProjectOperations {
    /** Ordner, die beim Duplizieren nicht mitkopiert werden (Build-Ausgaben, Caches). */
    val SKIPPED_ON_COPY = setOf("build", ".gradle", ".cxx", ".externalNativeBuild", "node_modules", ".kotlin")

    private const val MAX_NAME = 80
    private val FORBIDDEN = charArrayOf('/', '\\', ':', '*', '?', '"', '<', '>', '|')

    /** Ob [name] als Ordnername eines Projekts taugt (nicht leer, kein Pfad, nicht versteckt, höchstens 80 Zeichen). */
    fun isValidName(name: String): Boolean {
        val n = name.trim()
        return n.isNotEmpty() && n.length <= MAX_NAME && !n.startsWith(".") && n.none { it in FORBIDDEN || it.isISOControl() }
    }

    /** Freier Name für eine Kopie: `<name>-kopie`, sonst `<name>-kopie-2`, `-3` usw. */
    fun copyName(root: File, name: String, suffix: String = "kopie"): String {
        val base = "$name-$suffix"
        if (!File(root, base).exists()) return base
        return generateSequence(2) { it + 1 }.map { "$base-$it" }.first { !File(root, it).exists() }
    }

    /** Benennt [project] in [newName] um. Liefert den neuen Ordner oder `null` (ungültig, belegt, außerhalb). */
    fun rename(root: File, project: File, newName: String): File? {
        val target = File(root, newName.trim())
        return target.takeIf { canCreate(root, project, newName, it) && project.renameTo(it) }
    }

    /**
     * Kopiert [project] nach [newName] ohne Build-Ausgaben ([SKIPPED_ON_COPY]); `.git` und `.codeforge` werden
     * mitkopiert. Bei einem Fehler wird die halbe Kopie entfernt. Liefert den neuen Ordner oder `null`.
     */
    fun duplicate(root: File, project: File, newName: String): File? {
        val target = File(root, newName.trim())
        if (!canCreate(root, project, newName, target)) return null
        val copied = runCatching { copyTree(project, target) }.isSuccess
        if (!copied) target.deleteRecursively()
        return target.takeIf { copied }
    }

    // Gültiger Name, Quelle im Projektstamm und Ziel noch frei.
    private fun canCreate(root: File, project: File, newName: String, target: File): Boolean {
        val sourceOk = ProjectDiscovery.isInsideRoot(root, project) && project.isDirectory
        return isValidName(newName) && sourceOk && !target.exists()
    }

    private fun copyTree(from: File, to: File) {
        to.mkdirs()
        from.listFiles().orEmpty().forEach { child ->
            val dest = File(to, child.name)
            when {
                child.isDirectory && child.name in SKIPPED_ON_COPY -> Unit
                child.isDirectory -> copyTree(child, dest)
                else -> child.copyTo(dest, overwrite = false).also { dest.setExecutable(child.canExecute()) }
            }
        }
    }
}
