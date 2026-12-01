// Modul: :libs:plugin-impl
package com.codeforge.libs.plugin_impl.ide

import com.codeforge.core.domain.config.VsCodeMigration
import java.io.File

/** Übernahme einer VS-Code-`settings.json` in `~/.codeforge/settings.json` und `lsp.json` (mit Sicherung `.bak`). */
internal object VsCodeImport {
    private const val NAME = "settings.json"
    private const val MAX_LISTED = 12

    /**
     * Quelle: [path] (z. B. die offene Datei), sonst `.vscode/settings.json` im Projekt, sonst `Download/settings.json`.
     * Die eigenen Dateien ([own]) zählen nicht als Quelle.
     */
    fun findSource(path: String?, projectRoot: String?, own: List<String>): File? = listOfNotNull(
        path?.takeIf { it.endsWith(NAME) }?.let(::File),
        projectRoot?.let { File(it, ".vscode/$NAME") },
        File("/storage/emulated/0/Download/$NAME"),
        File("/storage/emulated/0/Download/vscode-$NAME"),
    ).firstOrNull { f -> f.isFile && own.none { File(it).canonicalPath == f.canonicalPath } }

    /** Führt die Übernahme aus und liefert einen kurzen Bericht. */
    fun run(source: File, settings: File, lsp: File): String {
        val result = VsCodeMigration.migrate(
            source.readText(),
            settings.takeIf { it.isFile }?.readText().orEmpty(),
            lsp.takeIf { it.isFile }?.readText().orEmpty(),
        )
        listOf(settings to result.settingsJson, lsp to result.lspJson).forEach { (file, text) ->
            file.parentFile?.mkdirs()
            if (file.isFile) file.copyTo(File(file.path + ".bak"), overwrite = true)
            file.writeText(text)
        }
        val unmapped = result.unmapped.take(MAX_LISTED).joinToString().let {
            if (result.unmapped.size > MAX_LISTED) "$it, …" else it
        }
        return buildString {
            append("VS Code übernommen aus ${source.path}: ${result.mapped.size} Einstellungen.")
            if (result.unmapped.isNotEmpty()) append(" Nicht zugeordnet (unter \"vscode\" abgelegt): $unmapped")
        }
    }
}
