/**
 * Modul: :feature:editor
 *
 * Aufrufhierarchie (LSP `callHierarchy/incomingCalls`, `outgoingCalls`): Zustand, Aktionen, Baum-Zeilen (rein, testbar) und die Steuerung, die die
 * Anfragen an den Sprachserver stellt. Kinder eines Knotens werden erst beim Aufklappen geladen.
 */
package com.codeforge.feature.editor.callhierarchy

import androidx.compose.runtime.Immutable
import com.codeforge.core.domain.model.LspCallHierarchyCall
import com.codeforge.core.domain.model.LspCallHierarchyItem
import com.codeforge.core.domain.model.LspPosition
import com.codeforge.core.domain.model.LspRange
import com.codeforge.core.domain.repository.LspClientRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/** Kinder eines Knotens: wird geladen bzw. geladene Aufrufe. */
@Immutable
data class CallHierarchyChildren(val loading: Boolean = true, val calls: List<LspCallHierarchyCall> = emptyList())

/** Zustand des Sheets: Wurzel, Richtung (Aufrufer/Aufgerufene), geladene und aufgeklappte Knoten. */
@Immutable
data class CallHierarchyState(
    val root: LspCallHierarchyItem,
    val incoming: Boolean = true,
    val children: Map<String, CallHierarchyChildren> = emptyMap(),
    val expanded: Set<String> = setOf(CallHierarchyTree.ROOT),
)

/** Aktionen im Sheet. */
sealed interface CallHierarchyAction {
    /** Hierarchie für die Stelle öffnen. */
    data class Show(val path: String, val line: Int, val col: Int) : CallHierarchyAction

    /** Richtung wechseln: Aufrufer ([incoming]) oder Aufgerufene. */
    data class SetDirection(val incoming: Boolean) : CallHierarchyAction

    /** Knoten auf-/zuklappen. */
    data class Toggle(val key: String, val item: LspCallHierarchyItem) : CallHierarchyAction

    /** Sheet schließen. */
    data object Dismiss : CallHierarchyAction
}

/** Eine sichtbare Zeile des Baums. */
data class CallHierarchyRow(
    val key: String,
    val depth: Int,
    val item: LspCallHierarchyItem,
    val callSites: List<LspRange>,
    val expanded: Boolean,
    val loading: Boolean,
    val empty: Boolean,
)

/** Baum → Zeilen. */
object CallHierarchyTree {
    /** Schlüssel der Wurzel. */
    const val ROOT = "root"

    /** Höchste Tiefe (Schutz vor Rekursion a → b → a …). */
    const val MAX_DEPTH = 12

    /** Schlüssel des Kindes [item] unter [parent] (eindeutig je Pfad im Baum). */
    fun childKey(parent: String, item: LspCallHierarchyItem): String =
        "$parent/${item.path}:${item.selectionRange.start.line}:${item.selectionRange.start.character}"

    /** Sichtbare Zeilen: Wurzel und rekursiv die Kinder aufgeklappter Knoten. */
    fun rows(state: CallHierarchyState): List<CallHierarchyRow> = buildList {
        add(row(state, ROOT, 0, state.root, emptyList()))
        appendChildren(state, ROOT, 1)
    }

    private fun MutableList<CallHierarchyRow>.appendChildren(state: CallHierarchyState, key: String, depth: Int) {
        if (key !in state.expanded || depth > MAX_DEPTH) return
        state.children[key]?.calls.orEmpty().forEach { call ->
            val child = childKey(key, call.item)
            add(row(state, child, depth, call.item, call.fromRanges))
            appendChildren(state, child, depth + 1)
        }
    }

    private fun row(
        state: CallHierarchyState,
        key: String,
        depth: Int,
        item: LspCallHierarchyItem,
        sites: List<LspRange>,
    ): CallHierarchyRow {
        val children = state.children[key]
        return CallHierarchyRow(
            key = key,
            depth = depth,
            item = item,
            callSites = sites,
            expanded = key in state.expanded,
            loading = children?.loading == true,
            empty = children != null && !children.loading && children.calls.isEmpty(),
        )
    }
}

/**
 * Stellt die Anfragen und hält den Zustand über [read]/[write] (im Zustand des Editors). [onMissing] meldet, dass an der
 * Stelle keine Hierarchie verfügbar ist.
 */
class CallHierarchyController(
    private val scope: CoroutineScope,
    private val lsp: LspClientRepository,
    private val read: () -> CallHierarchyState?,
    private val write: ((CallHierarchyState?) -> CallHierarchyState?) -> Unit,
    private val onMissing: suspend () -> Unit,
) {
    /** Aktion ausführen. */
    fun onAction(action: CallHierarchyAction) {
        when (action) {
            is CallHierarchyAction.Show -> show(action)
            is CallHierarchyAction.SetDirection -> setDirection(action.incoming)
            is CallHierarchyAction.Toggle -> toggle(action.key, action.item)
            CallHierarchyAction.Dismiss -> write { null }
        }
    }

    private fun show(action: CallHierarchyAction.Show) = scope.launch {
        val items = lsp.prepareCallHierarchy(action.path, LspPosition(action.line, action.col)).getOrNull().orEmpty()
        val root = items.firstOrNull()
        if (root == null) {
            onMissing()
            return@launch
        }
        write { CallHierarchyState(root) }
        load(CallHierarchyTree.ROOT, root)
    }

    private fun setDirection(incoming: Boolean) {
        val current = read() ?: return
        if (current.incoming == incoming) return
        write { it?.copy(incoming = incoming, children = emptyMap(), expanded = setOf(CallHierarchyTree.ROOT)) }
        load(CallHierarchyTree.ROOT, current.root)
    }

    private fun toggle(key: String, item: LspCallHierarchyItem) {
        val current = read() ?: return
        if (key in current.expanded) {
            write { it?.copy(expanded = it.expanded - key) }
            return
        }
        write { it?.copy(expanded = it.expanded + key) }
        if (key !in current.children) load(key, item)
    }

    private fun load(key: String, item: LspCallHierarchyItem) {
        val incoming = read()?.incoming ?: return
        write { it?.copy(children = it.children + (key to CallHierarchyChildren())) }
        scope.launch {
            val calls = (if (incoming) lsp.incomingCalls(item) else lsp.outgoingCalls(item)).getOrNull().orEmpty()
            write { state ->
                // Antwort verwerfen, wenn inzwischen die Richtung gewechselt oder das Sheet geschlossen wurde.
                state?.takeIf { it.incoming == incoming }
                    ?.let { it.copy(children = it.children + (key to CallHierarchyChildren(loading = false, calls = calls))) }
                    ?: state
            }
        }
    }
}
