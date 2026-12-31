// Modul: :libs:plugin-impl
package com.codeforge.libs.plugin_impl

import java.io.File

/**
 * Code-Quellen eines Code-Plugins für den `DexClassLoader`:
 *
 * 1. eigene Klassen: `classes.dex` (sonst die erste `.dex`/`.jar` im Plugin-Ordner – ältere Plugins),
 * 2. mitgelieferte Bibliotheken: alle `libs/<name>.jar` (Zip mit `classes*.dex` **und** Ressourcen wie
 *    `META-INF/services/…`), alphabetisch. Über Jar-Einträge findet der Classloader auch die Ressourcen der Bibliothek.
 */
object PluginDexPath {

    /** Ordner mit mitgelieferten Bibliotheken. */
    const val LIBS_DIR = "libs"

    /** Alle Code-Quellen in Ladereihenfolge; leer, wenn das Plugin keinen Code mitbringt. */
    fun sources(pluginDir: File): List<File> {
        val own = File(pluginDir, "classes.dex").takeIf { it.isFile }
            ?: pluginDir.listFiles { f -> f.isFile && (f.extension == "jar" || f.extension == "dex") }?.minByOrNull { it.name }
        val libs = File(pluginDir, LIBS_DIR).listFiles { f -> f.isFile && f.extension == "jar" }.orEmpty().sortedBy { it.name }
        return listOfNotNull(own) + libs
    }

    /** Pfadliste für `DexClassLoader` (Trenner `:`). */
    fun join(sources: List<File>): String = sources.joinToString(File.pathSeparator) { it.absolutePath }
}
