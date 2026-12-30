// Portiert aus ZeroStudio (github.com/scto/ZeroStudio, core/actions bzw. core/shortcuts), AGPL-3.0.
package com.codeforge.libs.actions.presentation

import com.codeforge.libs.actions.model.ActionDefinition
import com.codeforge.libs.actions.model.ActionSurface

/** Resolves the final renderer-neutral style for a registered action. */
object ActionPresentationResolver {
  fun resolve(
    definition: ActionDefinition,
    surface: ActionSurface,
    tokens: ActionPresentationTokens,
    reducedMotion: Boolean = false,
  ): ActionStyleTokens = tokens.resolve(
    surface = surface,
    kind = definition.presentationKind,
    actionOverride = definition.presentationOverride,
    reducedMotion = reducedMotion,
  )
}
