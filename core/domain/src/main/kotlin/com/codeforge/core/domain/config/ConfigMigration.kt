/**
 * Modul: :core:domain
 * @author Thomas Schmid
 */
package com.codeforge.core.domain.config

/**
 * Zusammenführung der früheren Dateien in das VS-Code-Modell mit einer `settings.json` je Ebene:
 * `~/.codeforge/lsp.json` wandert als Abschnitt `lsp` in `~/.codeforge/settings.json`, `<ordner>/.codeforge/workspace.json`
 * wird zu `<ordner>/.codeforge/settings.json`. Kommentare und Suite-Blöcke bleiben erhalten (Textebene).
 */
object ConfigMigration {
    private const val LSP = "lsp"
    private val ZED_ROOT_KEYS = setOf(LSP, "languages", "file_types", "\$schema")

    /** Leere Benutzer-/Ordner-Datei als Ausgangspunkt. */
    const val EMPTY = "{\n}\n"

    /**
     * Übernimmt alle Server aus [lsp] (Inhalt einer lsp.json, auch einer Zed-settings.json) nach `settings.lsp`; Einträge
     * gleichen Namens in [settings] werden ersetzt (lsp.json hatte Vorrang). `null`, wenn eine der Dateien kein JSONC ist.
     */
    fun mergeLsp(settings: String, lsp: String): String? = runCatching {
        val root = JsoncEdit.parse(lsp).valid()
        val zed = root.member(LSP)?.value?.takeIf { root.members.all { it.key in ZED_ROOT_KEYS } }
        val section = zed ?: root
        var out: String = settings.ifBlank { EMPTY }
        JsoncEdit.parse(out).valid()
        for (member in section.members) out = JsoncEdit.remove(out, listOf(LSP, member.key)).valid()
        JsoncEdit.insertRaw(out, listOf(LSP), lsp.substring(section.open + 1, section.close)).valid()
    }.getOrNull()

    /**
     * Führt eine frühere workspace.json [workspace] in die vorhandene settings.json [settings] desselben Ordners: Werte
     * der workspace.json gewinnen; Objekte (`plugins`, `lsp`, `editor`, `tools` …) werden je Eintrag zusammengeführt.
     */
    fun mergeWorkspace(settings: String, workspace: String): String? = runCatching {
        val ws = JsoncEdit.parse(workspace).valid()
        var out: String = settings.ifBlank { EMPTY }
        val target = JsoncEdit.parse(out).valid()
        for (member in ws.members) {
            val sub = member.value
            out = if (sub != null && target.member(member.key)?.value != null) {
                sub.members.fold(out) { acc, child ->
                    val removed = JsoncEdit.remove(acc, listOf(member.key, child.key)).valid()
                    JsoncEdit.insertRaw(removed, listOf(member.key), raw(workspace, child)).valid()
                }
            } else {
                val removed = JsoncEdit.remove(out, listOf(member.key)).valid()
                JsoncEdit.insertRaw(removed, emptyList(), raw(workspace, member)).valid()
            }
        }
        out
    }.getOrNull()

    private fun raw(text: String, member: JsoncEdit.Member): String = text.substring(member.start, member.valueEnd)

    private fun <T : Any> T?.valid(): T = this ?: throw IllegalArgumentException("kein gültiges JSONC")
}
