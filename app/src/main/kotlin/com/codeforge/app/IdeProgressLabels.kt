// Modul: :app
package com.codeforge.app

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.Search
import androidx.compose.ui.graphics.vector.ImageVector
import com.codeforge.core.domain.runtime.IdeProgressKind
import com.codeforge.core.resources.R

/** Symbol je Vorgangsart (Meldungsleiste). */
internal fun kindIcon(kind: IdeProgressKind): ImageVector = when (kind) {
    IdeProgressKind.INDEXING -> Icons.Filled.Search
    IdeProgressKind.GRADLE -> Icons.Filled.Build
    IdeProgressKind.INSTALL -> Icons.Filled.Download
    IdeProgressKind.PLUGIN -> Icons.Filled.Extension
    IdeProgressKind.LSP -> Icons.Filled.Code
}

/** Beschriftung je Vorgangsart („Gradle: %1$s“ …). */
internal fun kindLabel(kind: IdeProgressKind): Int = when (kind) {
    IdeProgressKind.INDEXING -> R.string.flashbar_indexing
    IdeProgressKind.GRADLE -> R.string.flashbar_gradle
    IdeProgressKind.INSTALL -> R.string.flashbar_install
    IdeProgressKind.PLUGIN -> R.string.flashbar_plugin
    IdeProgressKind.LSP -> R.string.flashbar_lsp
}

/** „0:42“ bzw. „1:02:05“. */
internal fun formatElapsed(ms: Long): String {
    val total = (ms / MS_PER_SECOND).coerceAtLeast(0)
    val h = total / SECONDS_PER_HOUR
    val m = total % SECONDS_PER_HOUR / SECONDS_PER_MINUTE
    val s = total % SECONDS_PER_MINUTE
    return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%d:%02d".format(m, s)
}

private const val MS_PER_SECOND = 1_000L
private const val SECONDS_PER_MINUTE = 60L
private const val SECONDS_PER_HOUR = 3_600L
