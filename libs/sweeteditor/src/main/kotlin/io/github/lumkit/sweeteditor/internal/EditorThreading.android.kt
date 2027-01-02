package io.github.lumkit.sweeteditor.internal

import android.os.Handler
import android.os.Looper

private val mainHandler = Handler(Looper.getMainLooper())

internal fun runOnEditorThread(block: () -> Unit) {
    if (Looper.myLooper() == Looper.getMainLooper()) {
        block()
    } else {
        mainHandler.post(block)
    }
}

internal fun editorNowMs(): Long = System.currentTimeMillis()
