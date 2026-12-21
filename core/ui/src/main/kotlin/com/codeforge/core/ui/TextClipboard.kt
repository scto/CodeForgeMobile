package com.codeforge.core.ui

import android.content.ClipData
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.Clipboard
import androidx.compose.ui.platform.LocalClipboard
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * Text-Zwischenablage über [LocalClipboard] (Ersatz für das veraltete `LocalClipboardManager`). Kopieren läuft
 * im Scope der Komposition, Lesen ist `suspend`.
 */
@Stable
class TextClipboard internal constructor(private val clipboard: Clipboard, private val scope: CoroutineScope) {
    /** Legt [text] als reinen Text in die Zwischenablage. */
    fun copy(text: String) {
        scope.launch { clipboard.setClipEntry(ClipEntry(ClipData.newPlainText(LABEL, text))) }
    }

    /** Text des ersten Eintrags der Zwischenablage oder `null`, wenn sie leer ist oder keinen Text enthält. */
    suspend fun readText(): String? {
        val data = clipboard.getClipEntry()?.clipData ?: return null
        return data.takeIf { it.itemCount > 0 }?.getItemAt(0)?.text?.toString()
    }

    /** Liest den Text im Scope der Komposition und übergibt ihn an [onText], wenn er nicht leer ist. */
    fun paste(onText: (String) -> Unit) {
        scope.launch { readText()?.takeIf { it.isNotBlank() }?.let(onText) }
    }

    private companion object {
        const val LABEL = "CodeForge"
    }
}

/** [TextClipboard] für die aktuelle Komposition. */
@Composable
fun rememberTextClipboard(): TextClipboard {
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    return remember(clipboard, scope) { TextClipboard(clipboard, scope) }
}
