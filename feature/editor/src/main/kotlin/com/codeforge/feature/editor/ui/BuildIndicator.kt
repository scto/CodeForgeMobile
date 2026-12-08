// Modul: :feature:editor
package com.codeforge.feature.editor.ui

import android.widget.Toast
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.codeforge.core.domain.runtime.IdeProgressKind
import com.codeforge.core.domain.runtime.IdeProgressRegistry
import com.codeforge.core.resources.R
import com.codeforge.core.resources.stringRes
import com.codeforge.core.ui.TooltipIconButton
import com.codeforge.ui3.CfColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.filter

/** Zustand des Build-Symbols in der Editorleiste. */
internal enum class BuildIndicator { IDLE, RUNNING, SUCCEEDED, FAILED }

/** Laufender Build hat Vorrang; sonst das letzte Ergebnis ([lastFailed], `null` = abgelaufen), sonst Ruhe. */
internal fun buildIndicator(running: Boolean, lastFailed: Boolean?): BuildIndicator = when {
    running -> BuildIndicator.RUNNING
    lastFailed == true -> BuildIndicator.FAILED
    lastFailed == false -> BuildIndicator.SUCCEEDED
    else -> BuildIndicator.IDLE
}

/**
 * Build-Symbol: während Gradle läuft, wackelt der Schraubenschlüssel; danach erscheint 5 s lang ein Haken oder ein
 * (kurz schüttelndes) Kreuz; ohne Build ist das Symbol abgeblendet. Tippen zeigt den Stand.
 */
@Composable
internal fun BuildStatusIndicator(modifier: Modifier = Modifier) {
    val items by IdeProgressRegistry.items.collectAsState()
    val running = items.lastOrNull { it.kind == IdeProgressKind.GRADLE }
    var lastFailed by remember { mutableStateOf<Boolean?>(null) }
    LaunchedEffect(Unit) {
        IdeProgressRegistry.finished.filter { it.kind == IdeProgressKind.GRADLE }.collectLatest { done ->
            lastFailed = done.failed ?: false
            delay(RESULT_VISIBLE_MS)
            lastFailed = null
        }
    }
    val state = buildIndicator(running != null, lastFailed)
    val label = when (state) {
        BuildIndicator.IDLE -> stringRes(R.string.build_indicator_idle)
        BuildIndicator.RUNNING -> stringRes(R.string.build_indicator_running, running?.title.orEmpty()) +
            running?.percent?.let { " ($it %)" }.orEmpty()
        BuildIndicator.SUCCEEDED -> stringRes(R.string.build_indicator_succeeded)
        BuildIndicator.FAILED -> stringRes(R.string.build_indicator_failed)
    }
    val context = LocalContext.current
    TooltipIconButton(onClick = { Toast.makeText(context, label, Toast.LENGTH_SHORT).show() }, label = label, modifier = modifier) {
        when (state) {
            BuildIndicator.RUNNING -> RockingWrench(label)
            BuildIndicator.SUCCEEDED -> Icon(Icons.Filled.CheckCircle, contentDescription = label, tint = CfColors.success)
            BuildIndicator.FAILED -> ShakingCross(label)
            BuildIndicator.IDLE -> Icon(
                Icons.Filled.Build, contentDescription = label, tint = CfColors.textSecondary,
                modifier = Modifier.alpha(IDLE_ALPHA),
            )
        }
    }
}

@Composable
private fun RockingWrench(label: String) {
    val angle by rememberInfiniteTransition(label = "build").animateFloat(
        initialValue = -ROCK_DEGREES, targetValue = ROCK_DEGREES,
        animationSpec = infiniteRepeatable(tween(ROCK_MS, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "rock",
    )
    Icon(Icons.Filled.Build, contentDescription = label, tint = CfColors.brand, modifier = Modifier.size(ICON.dp).rotate(angle))
}

@Composable
private fun ShakingCross(label: String) {
    val shake = remember { androidx.compose.animation.core.Animatable(0f) }
    LaunchedEffect(Unit) {
        shake.animateTo(
            0f,
            keyframes {
                durationMillis = SHAKE_MS
                SHAKE_PX at SHAKE_STEP
                -SHAKE_PX at SHAKE_STEP * 2
                SHAKE_PX / 2 at SHAKE_STEP * 3
                0f at SHAKE_MS
            },
        )
    }
    Icon(
        Icons.Filled.Cancel, contentDescription = label, tint = CfColors.error,
        modifier = Modifier.graphicsLayer { translationX = shake.value },
    )
}

private const val RESULT_VISIBLE_MS = 5_000L
private const val ROCK_DEGREES = 20f
private const val ROCK_MS = 450
private const val SHAKE_MS = 400
private const val SHAKE_STEP = 80
private const val SHAKE_PX = 10f
private const val IDLE_ALPHA = 0.5f
private const val ICON = 24
