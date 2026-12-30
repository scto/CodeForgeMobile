// Portiert aus ZeroStudio (github.com/scto/ZeroStudio, core/actions bzw. core/shortcuts), AGPL-3.0.
package com.codeforge.libs.actions.provider

import com.codeforge.libs.actions.handler.ActionHandler
import com.codeforge.libs.actions.model.ActionProviderId

/**
 * Feature-owned source of immutable action handlers.
 *
 * A provider must return a stable, complete registration set. It must not retain an Android
 * Activity, Fragment, View, Menu, Drawable, or Compose object in its handlers.
 */
interface ActionProvider {
  val id: ActionProviderId
  fun actions(): Collection<ActionHandler>
}
