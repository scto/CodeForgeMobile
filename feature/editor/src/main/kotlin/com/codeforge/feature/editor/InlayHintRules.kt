// Modul: :feature:editor
package com.codeforge.feature.editor

import com.codeforge.core.domain.model.LspInlayHint
import com.codeforge.core.domain.model.LspInlayHintKind
import com.codeforge.feature.editor.overlay.HoverPopupState

/** Reine Logik der Inlay-Hinweise: Filter aus settings.json, resolve-Bedarf, Karte beim Antippen (testbar). */
object InlayHintRules {
    /** Schlüssel in settings.json → `editor`. */
    const val KEY_TYPES = "inlayHints.types"

    /** Schlüssel für Parameternamen. */
    const val KEY_PARAMETERS = "inlayHints.parameters"

    /** Schlüssel für Ressourcenwerte (`@string/…`, `R.string.…`). */
    const val KEY_RESOURCES = "inlayHints.resources"

    /** Trenner zwischen Ressourcenwert und Hover des Sprachservers (Markdown-Linie). */
    val HOVER_SEPARATOR: String = buildString {
        append('\n').append('\n').append("---").append('\n').append('\n')
    }

    private const val OFF = "false"
    private val LINE_ANCHOR = Regex("""#L(\d+)""")

    /** Welche Arten angezeigt werden (Standard: alle, wie Android Studio). */
    data class Filter(val types: Boolean = true, val parameters: Boolean = true, val resources: Boolean = true)

    /** Filter aus den `editor`-Einstellungen; nur `"false"` schaltet eine Art ab. */
    fun filterOf(editor: Map<String, String>): Filter = Filter(
        types = editor[KEY_TYPES] != OFF,
        parameters = editor[KEY_PARAMETERS] != OFF,
        resources = editor[KEY_RESOURCES] != OFF,
    )

    /** Hinweise ohne abgeschaltete Arten; Hinweise ohne Art bleiben, solange Typen oder Parameter an sind. */
    fun apply(hints: List<LspInlayHint>, filter: Filter): List<LspInlayHint> = hints.filter {
        when (it.kind) {
            LspInlayHintKind.TYPE -> filter.types
            LspInlayHintKind.PARAMETER -> filter.parameters
            LspInlayHintKind.RESOURCE -> filter.resources
            null -> filter.types || filter.parameters
        }
    }

    /** Ob Tooltip, Ziel oder Änderungen erst per `inlayHint/resolve` kommen müssen. */
    fun needsResolve(hint: LspInlayHint): Boolean =
        hint.raw != null && hint.kind != LspInlayHintKind.RESOURCE && hint.tooltip == null && hint.textEdits.isEmpty() &&
            hint.parts.all { it.tooltip == null && it.location == null }

    /** Karte zum angetippten Hinweis: Tooltip (sonst Beschriftung), Ziel als Verweis, Änderungen zum Einfügen. */
    fun popup(hint: LspInlayHint): HoverPopupState? {
        val tooltip = hint.tooltip ?: hint.parts.mapNotNull { it.tooltip }.joinToString("\n\n").takeIf { it.isNotBlank() }
        val location = hint.location
        val text = buildString {
            append(tooltip ?: "`${hint.label.trim()}`")
            location?.let { append("\n\n📍 ").append(it.uri.removePrefix("file://").substringAfterLast('/')).append(':').append(it.range.start.line + 1) }
        }.takeIf { it.isNotBlank() } ?: return null
        return HoverPopupState(
            line = hint.position.line,
            col = hint.position.character,
            text = text,
            linkTarget = location?.let { "${it.uri}#L${it.range.start.line + 1}" },
            insertEdits = hint.textEdits,
        )
    }

    /** Zeile (1-basiert) aus einem Verweis mit `#L<n>`; `null` ohne Anker. */
    fun lineOf(link: String): Int? = LINE_ANCHOR.find(link)?.groupValues?.get(1)?.toIntOrNull()

    /** Zeichenposition zu Zeile/Spalte in [content]; `null` außerhalb. */
    fun offsetOf(content: String, line: Int, col: Int): Int? {
        var offset = 0
        repeat(line) {
            val next = content.indexOf('\n', offset)
            if (next < 0) return null
            offset = next + 1
        }
        return (offset + col).takeIf { it <= content.length }
    }
}
