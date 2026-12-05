/**
 * Modul: :feature:modulemaker
 * @author Thomas Schmid
 *
 * „Submodule Maker“: Gradle-Notation (`:lib:core:libcoredu`) eingeben → Ordnerstruktur,
 * build.gradle(.kts), Dummy-Kotlin-Datei und `include(...)` in settings.gradle(.kts).
 */
package com.codeforge.feature.modulemaker

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.codeforge.core.resources.R
import com.codeforge.core.resources.Res
import com.codeforge.core.resources.stringRes
import com.codeforge.libs.code_tools.module.ModuleResult
import com.codeforge.libs.code_tools.module.ModuleType
import com.codeforge.ui3.CfBadge
import com.codeforge.ui3.CfCard
import com.codeforge.ui3.CfColors
import com.codeforge.ui3.CfField
import com.codeforge.ui3.CfGroup
import com.codeforge.ui3.CfSegmentedControl
import com.codeforge.ui3.CfSize
import com.codeforge.ui3.CfSpace

/** Route des Modul-Assistenten. */
@Composable
fun ModuleMakerRoute(
    rootPath: String,
    modifier: Modifier = Modifier,
    onFileOpened: () -> Unit = {},
    onMessage: (String) -> Unit = {},
    viewModel: ModuleMakerViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsState()
    LaunchedEffect(rootPath) { viewModel.onEvent(ModuleMakerUiEvent.Initialize(rootPath)) }
    LaunchedEffect(Unit) {
        viewModel.effects.collect {
            when (it) {
                ModuleMakerUiEffect.FileOpened -> onFileOpened()
                is ModuleMakerUiEffect.ShowSnackbar -> onMessage(it.message)
            }
        }
    }
    ModuleMakerScreen(modifier = modifier, state = state, onEvent = viewModel::onEvent)
}

/** Bildschirm des Modul-Assistenten (UI3): Typ, Angaben, Vorschau, Ergebnis; „Modul erstellen“ unten fixiert. */
@Composable
fun ModuleMakerScreen(
    modifier: Modifier = Modifier,
    state: ModuleMakerUiState,
    onEvent: (ModuleMakerUiEvent) -> Unit,
) {
    Column(modifier.fillMaxSize()) {
        Column(
            modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(bottom = CfSpace.L),
            verticalArrangement = Arrangement.spacedBy(CfSpace.Xs),
        ) {
            if (!state.hasSettingsFile) Banner(Res.string(R.string.modulemaker_keine_settings_gradle_kts_im), isError = true)
            TypeGroup(state, onEvent)
            InputGroup(state, onEvent)
            state.preview?.let { PreviewGroup(it) }
            if (state.existingModules.isNotEmpty()) ExistingModulesGroup(state.existingModules)
            state.error?.let { Banner(it, isError = true) }
            state.result?.let { ResultCard(it, state.rootPath, onEvent) }
        }
        HorizontalDivider(thickness = CfSize.Hairline, color = CfColors.border)
        Button(
            onClick = { onEvent(ModuleMakerUiEvent.Create) },
            enabled = state.canCreate,
            shape = MaterialTheme.shapes.small,
            modifier = Modifier.fillMaxWidth().background(CfColors.panel).padding(CfSpace.M).heightIn(min = 40.dp),
        ) {
            if (state.isCreating) {
                CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
            } else {
                Icon(Icons.Filled.CreateNewFolder, contentDescription = null, modifier = Modifier.size(18.dp))
            }
            Text(stringRes(R.string.modulemaker_modul_erstellen), style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(start = 8.dp))
        }
    }
}

// Vorhandene Module (aus dem Projektindex) – hilft beim Benennen und vermeidet Doppelte.
@Composable
private fun ExistingModulesGroup(modules: List<String>) {
    CfGroup(title = stringRes(R.string.modulemaker_vorhandene_module, modules.size)) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(CfSpace.ChipGap),
            verticalArrangement = Arrangement.spacedBy(CfSpace.ChipGap),
            modifier = Modifier.fillMaxWidth().padding(CfSpace.M),
        ) {
            modules.forEach { CfBadge(it, CfColors.textSecondary) }
        }
    }
}

@Composable
private fun TypeGroup(state: ModuleMakerUiState, onEvent: (ModuleMakerUiEvent) -> Unit) {
    val types = listOf(ModuleType.ANDROID_LIBRARY, ModuleType.KOTLIN_JVM_LIBRARY)
    CfGroup(title = stringRes(R.string.modulemaker_typ)) {
        CfSegmentedControl(
            options = listOf(stringRes(R.string.modulemaker_android_library), stringRes(R.string.modulemaker_kotlin_jvm)),
            selected = types.indexOf(state.type).coerceAtLeast(0),
            onSelect = { onEvent(ModuleMakerUiEvent.TypeChanged(types[it])) },
            fillWidth = true,
            modifier = Modifier.fillMaxWidth().padding(CfSpace.M),
        )
    }
}

@Composable
private fun InputGroup(state: ModuleMakerUiState, onEvent: (ModuleMakerUiEvent) -> Unit) {
    CfGroup(title = stringRes(R.string.modulemaker_submodul_erstellen)) {
        CfField(
            label = stringRes(R.string.modulemaker_gradle_pfad) + " *",
            supporting = stringRes(R.string.modulemaker_notation_wie_in_settings_gradle),
            error = state.inputError,
            modifier = Modifier.padding(horizontal = 0.dp),
        ) {
            OutlinedTextField(
                value = state.input,
                onValueChange = { onEvent(ModuleMakerUiEvent.InputChanged(it)) },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                shape = MaterialTheme.shapes.small,
                textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
                placeholder = { Text(":lib:core:libcoredu", fontFamily = FontFamily.Monospace) },
                isError = state.inputError != null,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.None, imeAction = ImeAction.Done),
            )
        }
        CfField(
            label = stringRes(R.string.modulemaker_basis_package_optional),
            supporting = stringRes(R.string.common_erkannt, state.detectedBasePackage ?: "–"),
        ) {
            OutlinedTextField(
                value = state.basePackageOverride,
                onValueChange = { onEvent(ModuleMakerUiEvent.BasePackageChanged(it)) },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                shape = MaterialTheme.shapes.small,
                textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
            )
        }
    }
}

@Composable
private fun PreviewGroup(p: ModulePreview) {
    CfGroup(title = stringRes(R.string.common_vorschau)) {
        Column(Modifier.background(CfColors.canvas).padding(CfSpace.M), verticalArrangement = Arrangement.spacedBy(CfSpace.Xs)) {
            PreviewLine(Res.string(R.string.common_ordner), p.relativeDir + "/")
            PreviewLine(Res.string(R.string.modulemaker_build), "${p.relativeDir}/${p.buildFileName}")
            PreviewLine(Res.string(R.string.modulemaker_package), p.packageName)
            PreviewLine(Res.string(R.string.common_datei), "${p.className}.kt")
            PreviewLine("settings", "include(\"${p.gradlePath}\")", CfColors.brand)
        }
    }
}

@Composable
private fun ResultCard(r: ModuleResult, rootPath: String, onEvent: (ModuleMakerUiEvent) -> Unit) {
    CfCard(Modifier.padding(horizontal = CfSpace.L, vertical = CfSpace.S)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = CfColors.success, modifier = Modifier.size(20.dp))
            Text(stringRes(R.string.modulemaker_angelegt, r.gradlePath), style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(start = CfSpace.S))
        }
        Text(
            buildString {
                append(if (r.settingsChanged) Res.string(R.string.modulemaker_in_settings_eingetragen) else Res.string(R.string.modulemaker_bereits_in_settings_vorhanden))
                if (r.rootBuildChanged) append(Res.string(R.string.modulemaker_root_build_ergaenzt))
            },
            style = MaterialTheme.typography.bodySmall,
            color = CfColors.textSecondary,
            modifier = Modifier.padding(vertical = CfSpace.Xs),
        )
        r.createdFiles.forEach { rel ->
            val abs = rootPath.trimEnd('/') + "/" + rel
            Text(
                "+ $rel",
                modifier = Modifier.fillMaxWidth().clickable { onEvent(ModuleMakerUiEvent.OpenFile(abs)) }.padding(vertical = 3.dp),
                style = MaterialTheme.typography.bodySmall,
                fontFamily = FontFamily.Monospace,
                color = CfColors.success,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        r.warnings.forEach { Banner(it, isError = false) }
        Text(
            stringRes(R.string.modulemaker_hinweis_gradle_sync_ist_noetig),
            style = MaterialTheme.typography.labelSmall,
            color = CfColors.textSecondary,
            modifier = Modifier.padding(top = CfSpace.Xs),
        )
        TextButton(onClick = { onEvent(ModuleMakerUiEvent.DismissResult) }) { Text(stringRes(R.string.common_schliessen)) }
    }
}

@Composable
private fun PreviewLine(label: String, value: String, color: Color = CfColors.text) {
    Row {
        Text(label, style = MaterialTheme.typography.labelSmall, color = CfColors.textSecondary, modifier = Modifier.padding(end = 8.dp).weight(0.28f))
        Text(value, style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace, color = color, modifier = Modifier.weight(0.72f))
    }
}

@Composable
private fun Banner(text: String, isError: Boolean) {
    CfCard(Modifier.padding(horizontal = CfSpace.L, vertical = CfSpace.Xs), contentPadding = PaddingValues(CfSpace.M)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.Warning, contentDescription = null, tint = if (isError) CfColors.error else CfColors.rating, modifier = Modifier.size(18.dp))
            Text(text, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(start = CfSpace.S))
        }
    }
}
