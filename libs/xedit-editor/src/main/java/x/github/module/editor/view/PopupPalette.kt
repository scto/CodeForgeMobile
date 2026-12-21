/*
 * CodeForgeMobile: colors of the editor's popups from the app (UI3), Plugin-Basis-Plan Phase 3c.
 * Licensed under the Apache License, Version 2.0.
 */
package x.github.module.editor.view

/**
 * Colors the app gives the editor's popups (completion list, info card, floating bar). Null: the theme's own
 * (Material attributes of the context). Set once from the app's design system; read when a popup is styled.
 */
object PopupPalette {
    @Volatile var surface: Int? = null
    @Volatile var outline: Int? = null
    @Volatile var text: Int? = null
    @Volatile var detail: Int? = null
    @Volatile var selected: Int? = null
    @Volatile var accent: Int? = null
}
