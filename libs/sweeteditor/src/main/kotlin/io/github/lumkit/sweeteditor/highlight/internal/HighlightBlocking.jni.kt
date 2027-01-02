package io.github.lumkit.sweeteditor.highlight.internal

import kotlinx.coroutines.runBlocking

internal fun runHighlightBlocking(block: suspend () -> Unit) {
    runBlocking { block() }
}
