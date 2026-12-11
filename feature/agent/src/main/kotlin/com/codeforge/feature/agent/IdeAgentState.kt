/**
 * Modul: :feature:agent
 * @author Thomas Schmid
 */
package com.codeforge.feature.agent

import com.codeforge.core.domain.agent.TerminalTranscriptSource
import com.codeforge.core.domain.extension.ide.IdeEditorBridge
import com.codeforge.core.domain.extension.ide.IdeEditorSnapshot
import com.codeforge.libs.agent.AgentEditorState
import com.codeforge.libs.agent.AgentIdeState
import com.codeforge.libs.agent.AgentSelection
import java.io.File

/** Stand von Editor ([editor]) und Terminal ([terminal]) für den Agenten; Pfade relativ zu [root]. */
class IdeAgentState(
    private val editor: IdeEditorBridge?,
    private val terminal: TerminalTranscriptSource?,
    private val root: File,
) : AgentIdeState {

    override suspend fun editor(): AgentEditorState? = editor?.snapshot?.value?.let(::toState)

    override suspend fun terminal(maxChars: Int): String? = terminal?.lastOutput(maxChars)

    /** Wandelt [snap] um; Dateien außerhalb des Projekts fehlen. `null`, wenn keine Projektdatei offen ist. */
    internal fun toState(snap: IdeEditorSnapshot): AgentEditorState? {
        val active = snap.path?.let(::relative)
        val open = snap.openFiles.mapNotNull(::relative)
        if (active == null && open.isEmpty()) return null
        return AgentEditorState(
            activePath = active,
            activeText = snap.text.takeIf { active != null },
            openPaths = open,
            selection = active?.let { selection(it, snap) },
        )
    }

    private fun selection(path: String, snap: IdeEditorSnapshot): AgentSelection? {
        val text = snap.text
        val start = minOf(snap.selectionStart, snap.selectionEnd).coerceIn(0, text.length)
        val end = maxOf(snap.selectionStart, snap.selectionEnd).coerceIn(0, text.length)
        if (start == end) return null
        val selected = text.substring(start, end)
        val first = text.take(start).count { it == '\n' } + 1
        return AgentSelection(path, first, first + selected.trimEnd('\n').count { it == '\n' }, selected)
    }

    private fun relative(path: String): String? {
        val file = File(path)
        val rel = runCatching { file.canonicalFile.relativeTo(root.canonicalFile).path }.getOrNull()
        return rel?.takeIf { it.isNotEmpty() && !it.startsWith("..") }?.replace(File.separatorChar, '/')
    }
}
