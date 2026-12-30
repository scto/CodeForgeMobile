// Portiert aus ZeroStudio (github.com/scto/ZeroStudio, core/actions bzw. core/shortcuts), AGPL-3.0.
package com.codeforge.libs.actions.shortcut

import com.codeforge.libs.actions.model.ActionId
import com.codeforge.libs.shortcuts.Shortcut
import com.codeforge.libs.shortcuts.ShortcutCommandId
import com.codeforge.libs.shortcuts.ShortcutKey
import com.codeforge.libs.shortcuts.ShortcutModifier
import com.codeforge.libs.shortcuts.ShortcutRegistrationResult
import com.codeforge.libs.shortcuts.ShortcutRegistry
import com.codeforge.libs.shortcuts.ShortcutScope
import com.codeforge.libs.shortcuts.ShortcutStroke

/** Action-specific bridge; shortcut ownership and registration live in the independent shortcuts module. */
object ActionCommandPaletteShortcut {
  val ACTION_ID = ActionId("actions.command-palette.open")
  val COMMAND_ID = ShortcutCommandId(ACTION_ID.value)

  fun register(
    registry: ShortcutRegistry,
    scope: ShortcutScope = ShortcutScope.GLOBAL,
  ): ShortcutRegistrationResult = registry.register(
    commandId = COMMAND_ID,
    shortcut = Shortcut(
      strokes = listOf(ShortcutStroke(
        key = ShortcutKey.P,
        modifiers = setOf(ShortcutModifier.CTRL, ShortcutModifier.SHIFT),
      )),
      scope = scope,
      priority = 100,
    ),
  )
}
