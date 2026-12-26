// Modul: :feature:editor
package com.codeforge.feature.editor.plugin

import com.codeforge.core.domain.extension.ide.IdeStatusItem

/** Aufteilung der Statuseinträge (rein, testbar): der wichtigste steht sichtbar, der Rest im Chip. */
object StatusItems {
    /** Nach Priorität (höher zuerst), dann Plugin und ID; erste [visible] sichtbar, Rest im Chip. */
    fun collapse(items: List<IdeStatusItem>, visible: Int = 1): Pair<List<IdeStatusItem>, List<IdeStatusItem>> {
        val sorted = items.sortedWith(compareByDescending<IdeStatusItem> { it.priority }.thenBy { it.pluginId }.thenBy { it.id })
        return sorted.take(visible) to sorted.drop(visible)
    }
}
