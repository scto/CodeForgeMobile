// Modul: :feature:composepreview
package com.codeforge.feature.composepreview.gradle

import com.codeforge.libs.terminal_engine.PreviewGlibc
import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.codeforge.core.resources.R
import com.codeforge.core.resources.stringRes
import com.codeforge.feature.composepreview.GradlePreviewState
import com.codeforge.feature.composepreview.PreviewProblem
import com.codeforge.feature.composepreview.gradle.daemon.DaemonState
import com.codeforge.ui3.CfCard
import com.codeforge.ui3.CfColors
import com.codeforge.ui3.CfEmptyState
import com.codeforge.ui3.CfListRow
import com.codeforge.ui3.CfPrimaryButton
import com.codeforge.ui3.CfSecondaryButton
import com.codeforge.ui3.CfSpace
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.text.DateFormat
import java.util.Date

/**
 * Genaue Vorschau über Gradle: Rendern anstoßen und die Bilder aus `previews.json` zeigen, bevorzugt die der
 * gewählten Funktion. Mit warmem Renderer (Vorschau-Daemon) kompiliert und rendert die App ohne Gradle-Lauf.
 */
@Composable
fun GradlePreviewPane(
    state: GradlePreviewState,
    selectedFunction: String?,
    onRender: (full: Boolean) -> Unit,
    onOpenImage: (String) -> Unit,
    modifier: Modifier = Modifier,
    onPrepareDaemon: () -> Unit = {},
    onStopDaemon: () -> Unit = {},
    onOpenProblem: (PreviewProblem) -> Unit = {},
    onInstallGlibc: () -> Unit = {},
    onRemoveGlibc: () -> Unit = {}
) {
    val shown = remember(state.previews, selectedFunction) {
        state.previews.filter { it.functionName == selectedFunction }.ifEmpty { state.previews }
    }
    Column(modifier = modifier.fillMaxSize()) {
        if (state.module == null) {
            CfEmptyState(title = stringRes(R.string.composepreview_gradle_no_project))
            return@Column
        }
        if (state.multiplatform) {
            CfEmptyState(title = stringRes(R.string.composepreview_gradle_multiplatform, state.module))
            return@Column
        }
        RenderControls(state, onRender, onPrepareDaemon, onStopDaemon)
        GlibcCard(state, onInstallGlibc, onRemoveGlibc)
        if (state.compileErrors.isNotEmpty()) {
            Problems(state.compileErrors, onOpenProblem, Modifier.weight(1f, fill = false))
        }
        when {
            !state.hasManifest -> Unit
            shown.isEmpty() -> CfEmptyState(title = stringRes(R.string.composepreview_gradle_none_in_file))
            else -> LazyColumn(
                verticalArrangement = Arrangement.spacedBy(CfSpace.M),
                modifier = Modifier.fillMaxSize().padding(horizontal = CfSpace.M)
            ) {
                items(shown, key = { it.id }) { preview ->
                    PreviewCard(
                        preview = preview,
                        stamp = state.updatedAt,
                        rendering = preview.id in state.renderingIds,
                        error = state.renderErrors[preview.id],
                        onOpenImage = onOpenImage
                    )
                }
            }
        }
    }
}

@Composable
private fun RenderControls(
    state: GradlePreviewState,
    onRender: (full: Boolean) -> Unit,
    onPrepareDaemon: () -> Unit,
    onStopDaemon: () -> Unit
) {
    val busy = state.waiting || state.compiling
    Row(
        horizontalArrangement = Arrangement.spacedBy(CfSpace.S),
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().padding(horizontal = CfSpace.M, vertical = CfSpace.S)
    ) {
        CfPrimaryButton(stringRes(R.string.composepreview_gradle_render), onClick = { onRender(false) }, enabled = !busy)
        CfSecondaryButton(stringRes(R.string.composepreview_gradle_render_full), onClick = { onRender(true) }, enabled = !busy)
    }
    DaemonRow(state.daemon, state.lastRenderMs, onPrepareDaemon, onStopDaemon)
    state.runError?.let { RunErrorText(it) }
    if (busy || state.renderingIds.isNotEmpty()) LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
    if (state.compiling) StatusText(stringRes(R.string.composepreview_compiling))
    StatusText(
        if (state.hasManifest) {
            stringRes(
                R.string.composepreview_gradle_status,
                state.module.orEmpty(),
                DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(state.updatedAt))
            )
        } else {
            stringRes(R.string.composepreview_gradle_first_run, state.module.orEmpty())
        }
    )
}

@Composable
private fun daemonText(daemon: DaemonState, lastRenderMs: Long): String = when (daemon) {
    DaemonState.Stopped -> stringRes(R.string.composepreview_daemon_stopped)
    DaemonState.NeedsBootstrap -> stringRes(R.string.composepreview_daemon_needs_bootstrap)
    is DaemonState.Starting -> if (daemon.totalSlots > 0) {
        stringRes(R.string.composepreview_daemon_starting_slots, daemon.readySlots, daemon.totalSlots)
    } else {
        stringRes(R.string.composepreview_daemon_starting, daemon.phase)
    }
    is DaemonState.Ready -> if (lastRenderMs > 0) {
        stringRes(R.string.composepreview_daemon_ready_time, lastRenderMs.toInt())
    } else {
        stringRes(R.string.composepreview_daemon_ready)
    }
    is DaemonState.Failed -> if (GradleRunError.isNativeRuntimeUnavailable(daemon.message)) {
        stringRes(R.string.composepreview_native_runtime_unavailable)
    } else {
        stringRes(R.string.composepreview_daemon_failed, daemon.message)
    }
}

// Linux-Laufzeit (Prototyp): angeboten, sobald der glibc-Fehler auftritt; zeigt Fortschritt und Stand.
@Composable
private fun GlibcCard(state: GradlePreviewState, onInstall: () -> Unit, onRemove: () -> Unit) {
    val g = state.glibc
    val nativeError = state.runError == GradleRunError.NativeRuntimeUnavailable ||
        (state.daemon as? DaemonState.Failed)?.message?.let(GradleRunError::isNativeRuntimeUnavailable) == true
    val active = g.installed || g.progress != null || g.error != null
    if (!g.supported || !(nativeError || active)) return
    CfCard(modifier = Modifier.fillMaxWidth().padding(horizontal = CfSpace.M, vertical = CfSpace.Xs)) {
        Text(stringRes(R.string.composepreview_glibc_title), style = MaterialTheme.typography.titleSmall)
        val text = when {
            g.progress != null -> stringRes(R.string.composepreview_glibc_installing, g.progress, g.message.orEmpty())
            g.error != null -> stringRes(R.string.composepreview_glibc_failed, g.error)
            g.installed && nativeError -> stringRes(R.string.composepreview_glibc_installed_still_failing)
            g.installed -> stringRes(R.string.composepreview_glibc_installed)
            else -> stringRes(R.string.composepreview_glibc_offer, PreviewGlibc.DOWNLOAD_MB)
        }
        Text(text, style = MaterialTheme.typography.bodySmall, color = CfColors.textSecondary)
        when {
            g.progress != null -> LinearProgressIndicator(progress = { g.progress / PERCENT }, modifier = Modifier.fillMaxWidth().padding(top = CfSpace.S))
            g.installed -> CfSecondaryButton(stringRes(R.string.composepreview_glibc_remove), onClick = onRemove)
            else -> CfPrimaryButton(stringRes(R.string.composepreview_glibc_install), onClick = onInstall)
        }
    }
}

private const val PERCENT = 100f

@Composable
private fun RunErrorText(error: GradleRunError) {
    val text = when (error) {
        GradleRunError.Busy -> stringRes(R.string.composepreview_run_busy)
        GradleRunError.NativeRuntimeUnavailable -> stringRes(R.string.composepreview_native_runtime_unavailable)
        GradleRunError.NoDescriptor -> stringRes(R.string.composepreview_run_no_descriptor)
        is GradleRunError.AndroidAllDownload -> stringRes(R.string.composepreview_android_all_download, error.host ?: "Maven Central")
        is GradleRunError.Message -> stringRes(R.string.composepreview_run_failed, error.text)
    }
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        color = CfColors.error,
        modifier = Modifier.fillMaxWidth().padding(horizontal = CfSpace.M, vertical = CfSpace.Xs)
    )
}

@Composable
private fun DaemonRow(daemon: DaemonState, lastRenderMs: Long, onPrepare: () -> Unit, onStop: () -> Unit) {
    CfCard(modifier = Modifier.fillMaxWidth().padding(horizontal = CfSpace.M, vertical = CfSpace.Xs)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(CfSpace.S)) {
            if (daemon is DaemonState.Starting) CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
            Column(Modifier.weight(1f)) {
                Text(stringRes(R.string.composepreview_daemon_title), style = MaterialTheme.typography.titleSmall)
                Text(
                    text = daemonText(daemon, lastRenderMs),
                    style = MaterialTheme.typography.bodySmall,
                    color = if (daemon is DaemonState.Failed) CfColors.error else CfColors.textSecondary,
                    maxLines = 4,
                    overflow = TextOverflow.Ellipsis
                )
            }
            DaemonAction(daemon, onPrepare, onStop)
        }
    }
}

@Composable
private fun DaemonAction(daemon: DaemonState, onPrepare: () -> Unit, onStop: () -> Unit) {
    when (daemon) {
        is DaemonState.Ready -> CfSecondaryButton(stringRes(R.string.composepreview_daemon_stop), onClick = onStop)
        is DaemonState.Starting -> CfSecondaryButton(stringRes(R.string.composepreview_daemon_cancel), onClick = onStop)
        DaemonState.NeedsBootstrap -> CfPrimaryButton(stringRes(R.string.composepreview_daemon_prepare), onClick = onPrepare)
        else -> CfSecondaryButton(stringRes(R.string.composepreview_daemon_restart), onClick = onPrepare)
    }
}

@Composable
private fun Problems(problems: List<PreviewProblem>, onOpen: (PreviewProblem) -> Unit, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth().padding(vertical = CfSpace.Xs)) {
        Text(
            text = stringRes(R.string.composepreview_compile_errors, problems.size),
            style = MaterialTheme.typography.labelMedium,
            color = CfColors.error,
            modifier = Modifier.padding(horizontal = CfSpace.M, vertical = CfSpace.Xs)
        )
        problems.take(MAX_PROBLEMS).forEach { p ->
            CfListRow(
                title = p.message,
                subtitle = File(p.file).name + " · " + stringRes(R.string.composepreview_problem_line, p.line),
                leading = { Icon(Icons.Outlined.ErrorOutline, contentDescription = null, tint = CfColors.error) },
                problem = true,
                onClick = { onOpen(p) }
            )
        }
    }
}

@Composable
private fun PreviewCard(
    preview: GradlePreviewImage,
    stamp: Long,
    rendering: Boolean,
    error: String?,
    onOpenImage: (String) -> Unit
) {
    val bitmap by produceState<ImageBitmap?>(initialValue = null, preview.image, stamp) {
        value = preview.image?.let { path -> withContext(Dispatchers.IO) { decode(path) } }
    }
    CfCard(
        modifier = Modifier.fillMaxWidth(),
        onClick = preview.image?.let { path -> { onOpenImage(path) } }
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = listOfNotNull(preview.functionName, preview.variant).joinToString(" · "),
                style = MaterialTheme.typography.titleSmall,
                modifier = Modifier.weight(1f)
            )
            if (rendering) CircularProgressIndicator(Modifier.size(14.dp), strokeWidth = 2.dp)
        }
        if (error != null) {
            Text(
                text = error,
                style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                color = CfColors.error,
                maxLines = 8,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = CfSpace.Xs)
            )
        }
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.fillMaxWidth().heightIn(min = 80.dp, max = 560.dp).padding(top = CfSpace.S)
        ) {
            val image = bitmap
            if (image != null) {
                Image(image, contentDescription = preview.functionName, contentScale = ContentScale.Fit)
            } else {
                Text(
                    text = stringRes(if (rendering) R.string.composepreview_rendering else R.string.composepreview_gradle_not_rendered),
                    style = MaterialTheme.typography.bodySmall,
                    color = CfColors.textSecondary
                )
            }
        }
    }
}

@Composable
private fun StatusText(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        color = CfColors.textSecondary,
        modifier = Modifier.padding(horizontal = CfSpace.M, vertical = CfSpace.Xs)
    )
}

private const val MAX_PX = 1600
private const val MAX_PROBLEMS = 6

// Große Renderings verkleinert laden (Speicher), das Original öffnet der Bildbetrachter.
private fun decode(path: String): ImageBitmap? = runCatching {
    if (!File(path).isFile) return@runCatching null
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(path, bounds)
    var sample = 1
    while (bounds.outWidth / (sample * 2) >= MAX_PX || bounds.outHeight / (sample * 2) >= MAX_PX) sample *= 2
    BitmapFactory.decodeFile(path, BitmapFactory.Options().apply { inSampleSize = sample })?.asImageBitmap()
}.getOrNull()
