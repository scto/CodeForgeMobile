// Portiert aus ZeroStudio (github.com/scto/ZeroStudio, core/actions bzw. core/shortcuts), AGPL-3.0.
package com.codeforge.libs.actions.model

@JvmInline
value class ActionTreeId(val value: String) {
  init { require(value.isNotBlank()) { "ActionTreeId cannot be blank" } }
}

@JvmInline
value class ActionNodeId(val value: String) {
  init { require(value.isNotBlank()) { "ActionNodeId cannot be blank" } }
}
