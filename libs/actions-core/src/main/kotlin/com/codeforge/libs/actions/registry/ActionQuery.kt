// Portiert aus ZeroStudio (github.com/scto/ZeroStudio, core/actions bzw. core/shortcuts), AGPL-3.0.
package com.codeforge.libs.actions.registry

import com.codeforge.libs.actions.model.ActionGroupId
import com.codeforge.libs.actions.model.ActionProviderId
import com.codeforge.libs.actions.model.ActionSurface
import java.util.Collections

class ActionQuery(
  providerIds: Set<ActionProviderId> = emptySet(),
  groupIds: Set<ActionGroupId> = emptySet(),
  val surface: ActionSurface? = null,
  val text: String? = null,
  val includeWithoutSurface: Boolean = false,
) {
  val providerIds: Set<ActionProviderId> = Collections.unmodifiableSet(providerIds.toSet())
  val groupIds: Set<ActionGroupId> = Collections.unmodifiableSet(groupIds.toSet())
  val normalizedText: String? = text?.trim()?.lowercase()?.takeIf(String::isNotEmpty)

  init { require(text == null || text.isNotBlank()) }

  companion object { val All = ActionQuery() }
}
