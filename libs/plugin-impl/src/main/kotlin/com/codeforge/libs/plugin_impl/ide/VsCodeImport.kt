// Modul: :libs:plugin-impl
package com.codeforge.libs.plugin_impl.ide

import com.codeforge.core.domain.config.ConfigMigration
import com.codeforge.core.domain.config.VsCodeMigration
import java.io.File

/** Übernahme einer VS-Code-`settings.json` in `~/.codeforge/settings.json` (Sprachserver unter `lsp`, Sicherung `.bak`). */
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
    fun run(source: File, settings: File): String {
        val result = VsCodeMigration.migrate(source.readText(), settings.takeIf { it.isFile }?.readText().orEmpty(), "")
        // Sprachserver gehören wie in VS Code in dieselbe settings.json (Abschnitt `lsp`).
        val merged = ConfigMigration.mergeLsp(result.settingsJson, result.lspJson) ?: result.settingsJson
        settings.parentFile?.mkdirs()
        if (settings.isFile) settings.copyTo(File(settings.path + ".bak"), overwrite = true)
        settings.writeText(merged)
        val unmapped = result.unmapped.take(MAX_LISTED).joinToString().let {
            if (result.unmapped.size > MAX_LISTED) "$it, …" else it
        }
        return buildString {
            append("VS Code übernommen aus ${source.path}: ${result.mapped.size} Einstellungen.")
            if (result.unmapped.isNotEmpty()) append(" Nicht zugeordnet (unter \"vscode\" abgelegt): $unmapped")
        }
    }
}
