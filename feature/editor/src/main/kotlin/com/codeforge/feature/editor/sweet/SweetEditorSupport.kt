/**
 * Modul: :feature:editor
 * @author Thomas Schmid
 */
package com.codeforge.feature.editor.sweet

import android.os.Build

/** Ob SweetEditor auf diesem Gerät läuft (native Kerne nur für arm64-v8a und x86_64). */
object SweetEditorSupport {
    private val supportedAbis = setOf("arm64-v8a", "x86_64")

    /** Einmal geprüft: passende ABI und ladbare Bibliotheken. */
    val available: Boolean by lazy {
        Build.SUPPORTED_ABIS.any { it in supportedAbis } && runCatching {
            System.loadLibrary("sweeteditor")
            System.loadLibrary("sweeteditor_compose")
            System.loadLibrary("sweetline")
            System.loadLibrary("sweetline_compose")
        }.isSuccess
    }
}
