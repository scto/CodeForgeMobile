// Modul: :feature:editor
package com.codeforge.feature.editor

import androidx.annotation.DrawableRes
import androidx.compose.runtime.Immutable
import io.github.rosemoe.sora.widget.CodeEditor
import io.github.rosemoe.sora.widget.component.EditorTextActionWindow
import io.github.rosemoe.sora.widget.component.TextActionMenuGroup
import io.github.rosemoe.sora.widget.schemes.EditorColorScheme

/**
 * Zusätzliche Schaltfläche im Kontextmenü des Editors (Long-Click / Auswahl), hinter Kopieren/Einfügen/Ausschneiden.
 *
 * @param id Kennung, die an den Aufrufer zurückgegeben wird.
 * @param label Beschriftung (Tooltip, Bedienungshilfe, Menüeintrag in einer Gruppe).
 * @param icon Vektorgrafik (20 dp, wird in der Textfarbe des Editor-Themes eingefärbt).
 * @param needsEditable nur bei bearbeitbarem Text zeigen (z. B. Formatieren, Umbenennen).
 * @param group Beschriftung einer Gruppe: solche Aktionen stehen gesammelt in einem Menü hinter einer
 *   Gruppen-Schaltfläche, damit die Leiste auf dem Telefon schmal bleibt; `null` = eigene Schaltfläche.
 */
@Immutable
data class EditorTextAction(
    val id: String,
    val label: String,
    @DrawableRes val icon: Int,
    val needsEditable: Boolean = false,
    val group: String? = null,
)

/**
 * Sora-Textaktionsfenster mit eigenen Schaltflächen und Gruppen (Erweiterungs-API des Forks). Die eingebauten
 * (Alles auswählen, Kopieren, Einfügen, Ausschneiden) bleiben; die Leiste scrollt, wenn sie breiter als das Fenster wird.
 *
 * @param codeEditor Editor, zu dem das Fenster gehört.
 * @param actions aktuelle Aktionen (bei jedem Anzeigen neu gelesen).
 * @param onAction wird mit der ID der gewählten Aktion aufgerufen, das Fenster schließt sich vorher.
 */
internal class CfTextActionWindow(
    private val codeEditor: CodeEditor,
    private val actions: () -> List<EditorTextAction>,
    private val onAction: (String) -> Unit,
) : EditorTextActionWindow(codeEditor) {

    private var shown: List<EditorTextAction> = emptyList()

    init {
        maxWidthDp = MAX_WIDTH_DP
    }

    // UI3: Radius 8 dp und Haarlinie statt Radius 5 ohne Rahmen.
    // Wird schon im Konstruktor der Basisklasse aufgerufen (eigene Felder noch nicht gesetzt, Inhalt noch leer).
    override fun applyColorScheme() {
        super.applyColorScheme()
        styleBackground()
    }

    private fun styleBackground() {
        val target = popup.contentView ?: return
        val ed = editor
        val scheme = ed.colorScheme
        target.background = android.graphics.drawable.GradientDrawable().apply {
            cornerRadius = RADIUS_DP * ed.dpUnit
            setColor(scheme.getColor(EditorColorScheme.TEXT_ACTION_WINDOW_BACKGROUND))
            setStroke(ed.dpUnit.toInt().coerceAtLeast(1), scheme.getColor(EditorColorScheme.COMPLETION_WND_CORNER))
        }
    }

    override fun displayWindow() {
        styleBackground()
        syncActions()
        super.displayWindow()
    }

    // Schaltflächen und Gruppen nur neu anlegen, wenn sich die Aktionen geändert haben; die Sichtbarkeit
    // (z. B. „nur bearbeitbar“) prüft der Fork bei jedem Anzeigen selbst.
    private fun syncActions() {
        val wanted = actions()
        if (wanted == shown) return
        clearExtraButtonProviders()
        clearMenuGroups()
        wanted.filter { it.group == null }.forEach { action -> addExtraButtonProvider(ActionButton(action)) }
        wanted.filter { it.group != null }.groupBy { it.group.orEmpty() }.entries.forEachIndexed { index, (label, items) ->
            addMenuGroup(ActionGroup(label, items, index))
        }
        shown = wanted
    }

    private inner class ActionButton(private val action: EditorTextAction) : ExtraButtonProvider {
        override fun getIconResource(): Int = action.icon

        override fun getContentDescription(): CharSequence = action.label

        override fun shouldShowButton(editor: CodeEditor): Boolean = !action.needsEditable || editor.isEditable

        override fun onButtonClick(editor: CodeEditor) = onAction(action.id)
    }

    private inner class ActionGroup(
        private val label: String,
        private val items: List<EditorTextAction>,
        private val order: Int,
    ) : TextActionMenuGroup {
        override fun getGroupLabel(): String = label

        override fun getPriority(): Int = order

        override fun getMenuItems(editor: CodeEditor): List<TextActionMenuGroup.MenuItem> = items.map { action ->
            TextActionMenuGroup.MenuItem(
                action.label,
                { onAction(action.id) },
                null,
                { ed -> !action.needsEditable || ed.isEditable },
            )
        }
    }

    private companion object {
        /** UI3-Radius der Leiste. */
        const val RADIUS_DP = 8f

        /** Breiter als die 230 dp des Forks: mehr Schaltflächen ohne Scrollen auf dem Telefon. */
        const val MAX_WIDTH_DP = 320f
    }
}
