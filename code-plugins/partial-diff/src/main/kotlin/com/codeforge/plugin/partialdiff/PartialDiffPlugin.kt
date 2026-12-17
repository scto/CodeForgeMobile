/**
 * Plugin: Teilvergleich (API 5, App-Prozess)
 *
 * Nach dem Vorbild von Partial Diff (ryu1kn.partial-diff, MIT – eigene Umsetzung): vergleicht eine gemerkte Auswahl
 * mit der aktuellen Auswahl, eine Auswahl mit der Zwischenablage oder zwei eingefügte Texte zeilenweise.
 */
package com.codeforge.plugin.partialdiff

import com.codeforge.core.domain.extension.ide.IdeCommandHandler
import com.codeforge.core.domain.extension.ide.IdeNavTarget
import com.codeforge.libs.plugin_api.CodeForgePlugin
import com.codeforge.libs.plugin_api.EditorAction
import com.codeforge.libs.plugin_api.EditorContext
import com.codeforge.libs.plugin_api.EditorEffect
import com.codeforge.libs.plugin_api.IdeApi
import com.codeforge.libs.plugin_api.PluginContext
import com.codeforge.libs.plugin_api.PluginExtensionPoints
import com.codeforge.libs.plugin_ui_api.PluginUiPoints
import java.io.File

/** Gemeinsamer Stand zwischen Befehlen und Bildschirm. */
class DiffSlots {
    /** Gemerkte linke Seite und ihre Herkunft. */
    @Volatile var left: String = ""

    /** Herkunft der linken Seite (Datei, Zeilen). */
    @Volatile var leftLabel: String = ""

    /** Rechte Seite für den nächsten Aufruf des Bildschirms. */
    @Volatile var right: String = ""

    /** Herkunft der rechten Seite. */
    @Volatile var rightLabel: String = ""

    /** Rechte Seite beim Öffnen aus der Zwischenablage füllen. */
    @Volatile var rightFromClipboard: Boolean = false
}

class PartialDiffPlugin : CodeForgePlugin {
    override fun onLoad(context: PluginContext) {
        val ide = context.ide()
        val slots = DiffSlots()
        val open = { ide.navigation.navigate(IdeNavTarget.PluginScreen(context.pluginId, DiffScreen.ID)) }
        context.register(PluginUiPoints.SCREEN, DiffScreen(slots, ide))
        val category = "Teilvergleich"
        ide.commands.register("mark", "Auswahl für Vergleich merken", IdeCommandHandler {
            val (text, label) = selection(ide)
            slots.left = text
            slots.leftLabel = label
            "Gemerkt: $label"
        }, category)
        ide.commands.register("compareMarked", "Auswahl mit gemerkter Auswahl vergleichen", IdeCommandHandler {
            val (text, label) = selection(ide)
            slots.right = text
            slots.rightLabel = label
            slots.rightFromClipboard = false
            open()
            null
        }, category)
        ide.commands.register("compareClipboard", "Auswahl mit Zwischenablage vergleichen", IdeCommandHandler {
            val (text, label) = selection(ide)
            slots.left = text
            slots.leftLabel = label
            slots.right = ""
            slots.rightLabel = "Zwischenablage"
            slots.rightFromClipboard = true
            open()
            null
        }, category)
        ide.commands.register("open", "Teilvergleich öffnen", IdeCommandHandler { open(); null }, category)
        context.register(PluginExtensionPoints.EDITOR_ACTION, markAction(slots))
        context.register(PluginExtensionPoints.EDITOR_ACTION, compareAction(slots, open))
    }

    override fun onUnload() = Unit

    private fun markAction(slots: DiffSlots) = object : EditorAction {
        override val id = "markSelection"
        override val title = "Auswahl für Vergleich merken"
        override val kind = EditorAction.KIND_SOURCE

        override fun isAvailable(context: EditorContext) = context.hasSelection

        override suspend fun perform(context: EditorContext): List<EditorEffect> {
            slots.left = context.selectedText
            slots.leftLabel = label(context.filePath, context.text, context.selectionStart, context.selectionEnd)
            return listOf(EditorEffect.ShowMessage("Gemerkt: ${slots.leftLabel}"))
        }
    }

    private fun compareAction(slots: DiffSlots, open: () -> Unit) = object : EditorAction {
        override val id = "compareSelection"
        override val title = "Mit gemerkter Auswahl vergleichen"
        override val kind = EditorAction.KIND_SOURCE

        override fun isAvailable(context: EditorContext) = context.hasSelection && slots.left.isNotEmpty()

        override suspend fun perform(context: EditorContext): List<EditorEffect> {
            slots.right = context.selectedText
            slots.rightLabel = label(context.filePath, context.text, context.selectionStart, context.selectionEnd)
            slots.rightFromClipboard = false
            open()
            return emptyList()
        }
    }

    private companion object {
        fun selection(ide: IdeApi): Pair<String, String> {
            val s = ide.editor.snapshot()
            val start = minOf(s.selectionStart, s.selectionEnd).coerceIn(0, s.text.length)
            val end = maxOf(s.selectionStart, s.selectionEnd).coerceIn(0, s.text.length)
            return if (start == end) {
                s.text to (s.path?.let { File(it).name } ?: "Editor") + " (ganze Datei)"
            } else {
                s.text.substring(start, end) to label(s.path.orEmpty(), s.text, start, end)
            }
        }

        fun label(path: String, text: String, start: Int, end: Int): String {
            val from = text.take(start).count { it == '\n' } + 1
            val to = text.take(end).count { it == '\n' } + 1
            val name = File(path).name.ifEmpty { "Editor" }
            return if (from == to) "$name, Zeile $from" else "$name, Zeilen $from–$to"
        }
    }
}
