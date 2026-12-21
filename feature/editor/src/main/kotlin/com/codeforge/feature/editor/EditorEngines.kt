/**
 * Modul: :feature:editor
 * @author Thomas Schmid
 */
package com.codeforge.feature.editor

/** Verfügbare Editor-Widgets (Plugin-Basis-Plan, Phase 3c). */
object EditorEngines {
    /** Sora-Editor (Standard, alle Sprachfunktionen). */
    const val SORA = "sora"

    /** xedit-Editor (Vorschau). */
    const val XEDIT = "xedit"

    /** Gespeicherten Wert auf einen bekannten Editor abbilden; Unbekanntes = [SORA]. */
    fun parse(value: String): String = if (value.trim().equals(XEDIT, ignoreCase = true)) XEDIT else SORA
}
