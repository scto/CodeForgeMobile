/**
 * Modul: :app
 * @author Thomas Schmid
 */
package com.codeforge.app

import com.codeforge.libs.plugin_api.EditorProvider
import com.codeforge.libs.plugin_api.EditorSession
import com.codeforge.core.domain.extension.registry.ExtensionRegistry
import com.codeforge.libs.plugin_api.TextEdit
import com.codeforge.libs.plugin_api.WorkbenchPoints
import java.io.File
import java.util.concurrent.atomic.AtomicBoolean
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Die eingebauten Editoren als [EditorProvider] (Plugin-Basis-Plan, Phase 3c): Sora (Standard), xedit und SweetEditor. Welcher
 * zeichnet, entscheidet die Einstellung `editor.engine`; Plugins sehen beide unter [WorkbenchPoints.EDITOR] und
 * können Dateien über [EditorSession] lesen und ändern, ohne zu wissen, welcher gerade zeichnet.
 */
@Singleton
class BuiltinEditors @Inject constructor(private val registry: ExtensionRegistry) {
    private val done = AtomicBoolean(false)

    /** Idempotent; beim ersten Aufbau des Arbeitsbereichs. */
    fun ensureRegistered() {
        if (!done.compareAndSet(false, true)) return
        registry.register(WorkbenchPoints.EDITOR, BuiltinEditor(SORA, "Sora"))
        registry.register(WorkbenchPoints.EDITOR, BuiltinEditor(XEDIT, "xedit"))
        registry.register(WorkbenchPoints.EDITOR, BuiltinEditor(SWEET, "SweetEditor"))
    }

    /** IDs der eingebauten Editoren. */
    companion object {
        /** Sora-Editor. */
        const val SORA = "cfm.editor.sora"

        /** xedit-Editor. */
        const val XEDIT = "cfm.editor.xedit"

        /** SweetEditor (Vorschau). */
        const val SWEET = "cfm.editor.sweet"
    }
}

// Eingebauter Editor: zuständig für alle Textdateien (Vorrang 1); Sitzung arbeitet auf der Datei.
private class BuiltinEditor(override val id: String, override val displayName: String) : EditorProvider {
    override fun priority(path: String): Int = 1

    override suspend fun open(path: String): EditorSession = FileEditorSession(path)
}

// Sitzung auf einer Datei: Änderungen gehen sofort auf den Datenträger; der offene Editor lädt sie neu.
private class FileEditorSession(override val path: String) : EditorSession {
    private var content: String = runCatching { File(path).readText() }.getOrDefault("")
    private var cursor: IntRange = IntRange(0, -1)

    override fun text(): String = content

    override fun selection(): IntRange = cursor

    override fun apply(edit: TextEdit) {
        val start = edit.start.coerceIn(0, content.length)
        val end = edit.end.coerceIn(start, content.length)
        content = content.substring(0, start) + edit.newText + content.substring(end)
        cursor = IntRange(start + edit.newText.length, start + edit.newText.length - 1)
    }

    override suspend fun save(): Boolean = withContext(Dispatchers.IO) {
        runCatching { File(path).writeText(content) }.isSuccess
    }
}
