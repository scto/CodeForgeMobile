/**
 * Modul: :app
 * @author Thomas Schmid
 */
package com.codeforge.app

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.codeforge.core.datastore.SettingsRepository
import com.codeforge.core.domain.extension.registry.Contribution
import com.codeforge.core.domain.extension.registry.ExtensionRegistry
import com.codeforge.core.navigation.OpenFileRequestBridge
import com.codeforge.core.resources.R
import com.codeforge.core.resources.stringRes
import com.codeforge.feature.editor.EditorEngines
import com.codeforge.libs.plugin_api.EditorProvider
import com.codeforge.libs.plugin_api.EditorSession
import com.codeforge.libs.plugin_api.WorkbenchPoints
import com.codeforge.libs.plugin_ui_api.PluginEditorScope
import com.codeforge.libs.plugin_ui_api.PluginEditorView
import com.codeforge.libs.plugin_ui_api.PluginUiPoints
import com.codeforge.ui3.CfColors
import com.codeforge.ui3.CfListRow
import dagger.hilt.android.lifecycle.HiltViewModel
import java.io.File
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * Plugin-Basis-Plan, Phase 3: „Öffnen mit …“. Listet alle [EditorProvider] (eingebaute Sora/xedit und Plugins) und
 * öffnet Plugin-Editoren mit ihrer [PluginEditorView] ([EditorProvider.contentId]).
 */
@HiltViewModel
class OpenWithViewModel @Inject constructor(
    registry: ExtensionRegistry,
    private val openFiles: OpenFileRequestBridge,
    private val settings: SettingsRepository,
) : ViewModel() {
    /** Alle angemeldeten Editoren. */
    val providers: StateFlow<List<Contribution<EditorProvider>>> =
        registry.observe(WorkbenchPoints.EDITOR).stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    /** Editor-Ansichten der Plugins. */
    val views: StateFlow<List<Contribution<PluginEditorView>>> =
        registry.observe(PluginUiPoints.EDITOR_VIEW).stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    /** Eingebauter Editor: Editor-Widget umstellen und Datei im Editor öffnen. */
    fun openBuiltin(provider: EditorProvider, path: String) {
        viewModelScope.launch {
            val engine = when (provider.id) {
                BuiltinEditors.XEDIT -> EditorEngines.XEDIT
                BuiltinEditors.SWEET -> EditorEngines.SWEET
                else -> EditorEngines.SORA
            }
            settings.updateEditor { it.toBuilder().setEngine(engine).build() }
            openFiles.requestOpen(path)
        }
    }

    /** Editor-Ansicht zu [provider], falls es ein Plugin-Editor ist. */
    fun viewFor(provider: Contribution<EditorProvider>): Contribution<PluginEditorView>? {
        val contentId = provider.value.contentId ?: return null
        return views.value.firstOrNull { it.pluginId == provider.pluginId && it.value.id == contentId }
    }

    /** Plugin-Editor, der [path] ab Vorrang 2 automatisch übernimmt, sonst `null`. */
    fun preferredPluginEditor(path: String): Contribution<EditorProvider>? =
        candidates(path).firstOrNull { it.value.contentId != null && it.value.priority(path) >= AUTO_PRIORITY }

    /** Zuständige Editoren für [path], höchster Vorrang zuerst. */
    fun candidates(path: String): List<Contribution<EditorProvider>> =
        providers.value.filter { runCatching { it.value.priority(path) > 0 }.getOrDefault(false) }
            .sortedByDescending { runCatching { it.value.priority(path) }.getOrDefault(0) }

    private companion object {
        const val AUTO_PRIORITY = 2
    }
}

/** Ein geöffneter Plugin-Editor. */
private data class OpenPluginEditor(val provider: Contribution<EditorProvider>, val view: Contribution<PluginEditorView>)

/**
 * Hält Auswahl und Plugin-Editor für den Arbeitsbereich. [openWithPath] öffnet die Auswahl, [openedPath] prüft nach
 * dem normalen Öffnen, ob ein Plugin-Editor die Datei mit Vorrang ≥ 2 übernimmt.
 */
@Composable
fun OpenWithHost(
    openWithPath: String?,
    openedPath: String?,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
    onOpenedHandled: () -> Unit = {},
    viewModel: OpenWithViewModel = hiltViewModel(),
) {
    val providers by viewModel.providers.collectAsState()
    val views by viewModel.views.collectAsState()
    var editor by remember { mutableStateOf<Pair<OpenPluginEditor, String>?>(null) }

    LaunchedEffect(openedPath, providers, views) {
        val path = openedPath ?: return@LaunchedEffect
        viewModel.preferredPluginEditor(path)?.let { p -> viewModel.viewFor(p)?.let { editor = OpenPluginEditor(p, it) to path } }
        onOpenedHandled()
    }

    openWithPath?.let { path ->
        OpenWithDialog(
            path = path,
            candidates = remember(path, providers) { viewModel.candidates(path) },
            hasView = { viewModel.viewFor(it) != null },
            onPick = { picked ->
                val view = viewModel.viewFor(picked)
                if (view == null) viewModel.openBuiltin(picked.value, path) else editor = OpenPluginEditor(picked, view) to path
                onDone()
            },
            onDismiss = onDone,
        )
    }

    editor?.let { (open, path) -> PluginEditorDialog(open, path, onClose = { editor = null }, modifier = modifier) }
}

@Composable
private fun OpenWithDialog(
    path: String,
    candidates: List<Contribution<EditorProvider>>,
    hasView: (Contribution<EditorProvider>) -> Boolean,
    onPick: (Contribution<EditorProvider>) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CfColors.panel,
        title = { Text(stringRes(R.string.open_with_title, File(path).name)) },
        text = {
            Column {
                candidates.forEach { c ->
                    val subtitle = if (hasView(c)) {
                        stringRes(R.string.open_with_plugin_hint, c.pluginId)
                    } else {
                        stringRes(R.string.open_with_builtin_hint, c.value.displayName)
                    }
                    CfListRow(title = c.value.displayName, subtitle = subtitle, onClick = { onPick(c) })
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringRes(R.string.common_abbrechen)) } },
    )
}

// Vollbild mit Kopfzeile; die Sitzung kommt aus EditorProvider.open, gezeichnet wird die Editor-Ansicht des Plugins.
@Composable
private fun PluginEditorDialog(open: OpenPluginEditor, path: String, onClose: () -> Unit, modifier: Modifier = Modifier) {
    var session by remember(open, path) { mutableStateOf<EditorSession?>(null) }
    var error by remember(open, path) { mutableStateOf<String?>(null) }
    LaunchedEffect(open, path) {
        runCatching { open.provider.value.open(path) }
            .onSuccess { session = it }
            .onFailure { error = it.message ?: it.javaClass.simpleName }
    }
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        PluginFullScreen(title = File(path).name, pluginId = open.view.pluginId, onBack = onClose, modifier = modifier) { _, inner ->
            Box(inner, contentAlignment = Alignment.Center) {
                val current = session
                when {
                    error != null -> Text(
                        stringRes(R.string.open_with_failed, error.orEmpty()),
                        color = CfColors.error,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(16.dp),
                    )
                    current == null -> CircularProgressIndicator()
                    else -> open.view.value.Content(EditorScope(open.view.pluginId, path, current, onClose), Modifier.fillMaxSize())
                }
            }
        }
    }
}

private class EditorScope(
    override val pluginId: String,
    override val path: String,
    override val session: EditorSession,
    private val onClose: () -> Unit,
) : PluginEditorScope {
    override fun close() = onClose()
}
