// Modul: :core:designsystem
package com.codeforge.core.designsystem

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.ui.graphics.vector.ImageVector
import com.codeforge.core.domain.ai.AiProviderType

/** Symbol je KI-Anbieter (Agenten-Panel und KI-Einstellungen). */
fun aiProviderIcon(provider: AiProviderType): ImageVector = when (provider) {
    AiProviderType.GEMINI -> Icons.Filled.AutoAwesome
    AiProviderType.ANTHROPIC -> Icons.Filled.Lock
    AiProviderType.GROK -> Icons.Filled.SmartToy
    AiProviderType.OPENROUTER -> Icons.Filled.Hub
    AiProviderType.OPENCODE -> Icons.Filled.Code
    AiProviderType.OPENAI -> Icons.Filled.Key
}

/** Seite, auf der man einen Schlüssel des Anbieters erhält (ohne Schema). */
fun aiProviderKeyPage(provider: AiProviderType): String = when (provider) {
    AiProviderType.GEMINI -> "aistudio.google.com/apikey"
    AiProviderType.ANTHROPIC -> "console.anthropic.com"
    AiProviderType.GROK -> "console.x.ai"
    AiProviderType.OPENROUTER -> "openrouter.ai/keys"
    AiProviderType.OPENCODE -> "opencode.ai/auth"
    AiProviderType.OPENAI -> "platform.openai.com/api-keys"
}

/** Platzhalter des Schlüsselfelds (typischer Anfang des Schlüssels). */
fun aiProviderKeyPlaceholder(provider: AiProviderType): String = when (provider) {
    AiProviderType.GEMINI -> "AIza…"
    AiProviderType.ANTHROPIC -> "sk-ant-…"
    AiProviderType.GROK -> "xai-…"
    AiProviderType.OPENROUTER -> "sk-or-…"
    AiProviderType.OPENCODE, AiProviderType.OPENAI -> "sk-…"
}
