package io.github.lumkit.sweeteditor.highlight.internal

internal class MappingLock constructor() {
    fun <T> withLock(block: () -> T): T = synchronized(this) { block() }
}
