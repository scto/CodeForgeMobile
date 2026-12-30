// Portiert aus ZeroStudio (github.com/scto/ZeroStudio, core/actions bzw. core/shortcuts), AGPL-3.0.
package com.codeforge.libs.actions.search

import com.codeforge.libs.actions.shortcut.ActionCommandPaletteShortcut
import com.codeforge.libs.shortcuts.Shortcut
import com.codeforge.libs.shortcuts.ShortcutKey
import com.codeforge.libs.shortcuts.ShortcutModifier
import com.codeforge.libs.shortcuts.ShortcutRegistrationResult
import com.codeforge.libs.shortcuts.ShortcutRegistry
import com.codeforge.libs.shortcuts.ShortcutScope
import com.codeforge.libs.shortcuts.ShortcutStroke
import com.codeforge.libs.shortcuts.ShortcutCommandId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ActionCommandPaletteShortcutTest {
  @Test
  fun defaultBindingRegistersCtrlShiftPAtGlobalScope() {
    val registry = ShortcutRegistry()
    val result = ActionCommandPaletteShortcut.register(registry)
    assertTrue(result is ShortcutRegistrationResult.Registered)
    val binding = registry.snapshot().resolve(
      listOf(ShortcutStroke(ShortcutKey.P, setOf(ShortcutModifier.CTRL, ShortcutModifier.SHIFT))),
      ShortcutScope.editor(ShortcutScope.project(ShortcutScope.application("test.app"), "project"), "editor"),
    )
    assertEquals(ActionCommandPaletteShortcut.ACTION_ID.value, binding?.commandId?.value)
  }

  @Test
  fun defaultBindingNeverOverwritesAnExistingShortcut() {
    val registry = ShortcutRegistry()
    registry.register(
      ShortcutCommandId("editor.open.project"),
      Shortcut(
        listOf(ShortcutStroke(ShortcutKey.P, setOf(ShortcutModifier.CTRL, ShortcutModifier.SHIFT))),
        ShortcutScope.application("test.app"),
      ),
    )
    val result = ActionCommandPaletteShortcut.register(registry)
    assertTrue(result is ShortcutRegistrationResult.Conflicted)
  }
}
