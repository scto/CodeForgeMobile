// Modul: :feature:projectwizard
@file:OptIn(ExperimentalMaterial3Api::class)

package com.codeforge.feature.projectwizard

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.codeforge.core.domain.model.ProjectInputValidator.Error
import com.codeforge.core.domain.model.ProjectInputValidator.Field
import com.codeforge.core.domain.model.ProjectLanguage
import com.codeforge.core.domain.model.ProjectRequest
import com.codeforge.core.domain.model.ProjectTemplateDescriptor
import com.codeforge.core.domain.model.TemplateGroups
import com.codeforge.core.domain.model.labelFor
import com.codeforge.core.resources.R as CoreR
import com.codeforge.core.resources.Res
import com.codeforge.core.resources.stringRes
import com.codeforge.core.ui.SettingsScaffold
import com.codeforge.ui3.CfBadge
import com.codeforge.ui3.CfCard
import com.codeforge.ui3.CfColors
import com.codeforge.ui3.CfDialog
import com.codeforge.ui3.CfEmptyState
import com.codeforge.ui3.CfField
import com.codeforge.ui3.CfGroup
import com.codeforge.ui3.CfIconButton
import com.codeforge.ui3.CfPrimaryButton
import com.codeforge.ui3.CfRadius
import com.codeforge.ui3.CfSpace
import com.codeforge.ui3.CfSwitchRow

/** Bildschirm des Projektassistenten (UI3: Vorlagen als Karten-Raster, Formular in Gruppen). */
@Composable
fun ProjectWizardScreen(
    state: ProjectWizardUiState,
    onEvent: (ProjectWizardUiEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    SettingsScaffold(
        title = stringRes(CoreR.string.pw_title),
        onBack = { if (!state.isGenerating) onEvent(ProjectWizardUiEvent.BackClicked) },
        modifier = modifier,
    ) { padding ->
        val content = Modifier.fillMaxSize().padding(padding)
        when (state.step) {
            WizardStep.SELECT_TEMPLATE -> if (state.templatesLoaded && state.templates.isEmpty()) {
                CfEmptyState(title = stringRes(CoreR.string.pw_no_templates), modifier = content)
            } else {
                TemplateGrid(
                    templates = state.templates,
                    openGroups = state.openGroups,
                    onToggle = { onEvent(ProjectWizardUiEvent.GroupToggled(it)) },
                    onSelect = { onEvent(ProjectWizardUiEvent.TemplateSelected(it)) },
                    modifier = content,
                )
            }
            WizardStep.CONFIGURE -> ConfigForm(state = state, onEvent = onEvent, modifier = content)
        }
    }

    state.generationError?.let { message ->
        CfDialog(
            title = stringRes(CoreR.string.pw_error_title),
            confirmLabel = stringRes(CoreR.string.pw_ok),
            onConfirm = { onEvent(ProjectWizardUiEvent.ErrorDismissed) },
            onDismiss = { onEvent(ProjectWizardUiEvent.ErrorDismissed) },
        ) { Text(message, style = MaterialTheme.typography.bodyMedium) }
    }
}

// Vorlagen in aufklappbaren Gruppen (Android – Compose, Android – Views, …, Flutter, …), darin nach Titel sortiert.
@Composable
private fun TemplateGrid(
    templates: List<ProjectTemplateDescriptor>,
    openGroups: Set<String>,
    onToggle: (String) -> Unit,
    onSelect: (ProjectTemplateDescriptor) -> Unit,
    modifier: Modifier = Modifier,
) {
    val language = androidx.compose.ui.platform.LocalConfiguration.current.locales[0].language
    val groups = remember(templates, language) {
        TemplateGroups.group(templates) { it.plugin.labelFor(language) }
    }
    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = TEMPLATE_MIN_WIDTH.dp),
        modifier = modifier,
        contentPadding = PaddingValues(CfSpace.L),
        horizontalArrangement = Arrangement.spacedBy(CfSpace.M),
        verticalArrangement = Arrangement.spacedBy(CfSpace.M),
    ) {
        groups.forEach { (group, list) ->
            val open = group in openGroups
            item(key = "group:$group", span = { GridItemSpan(maxLineSpan) }) {
                GroupHeader(group = group, count = list.size, open = open, onToggle = { onToggle(group) })
            }
            if (open) {
                items(list, key = { it.id }) { template -> TemplateCard(template, onSelect) }
            }
        }
    }
}

// Abschnittskopf einer Vorlagengruppe: Großbuchstaben, Zähler, ▾/▴.
@Composable
private fun GroupHeader(group: String, count: Int, open: Boolean, onToggle: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier.fillMaxWidth().clickable(onClick = onToggle).padding(vertical = CfSpace.S),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(CfSpace.S),
    ) {
        Text(groupTitle(group).uppercase(), style = MaterialTheme.typography.labelSmall, color = CfColors.textSecondary)
        CfBadge(count.toString(), CfColors.textSecondary)
        androidx.compose.foundation.layout.Spacer(Modifier.weight(1f))
        Icon(
            if (open) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown,
            contentDescription = null,
            tint = CfColors.textSecondary,
        )
    }
}

@Composable
private fun groupTitle(group: String): String = when (group) {
    TemplateGroups.ANDROID_COMPOSE -> stringRes(CoreR.string.pw_gruppe_compose)
    TemplateGroups.ANDROID_VIEWS -> stringRes(CoreR.string.pw_gruppe_views)
    TemplateGroups.ANDROID_NATIVE -> stringRes(CoreR.string.pw_gruppe_native)
    TemplateGroups.FLUTTER -> stringRes(CoreR.string.pw_gruppe_flutter)
    TemplateGroups.KOTLIN_JVM -> stringRes(CoreR.string.pw_gruppe_jvm)
    TemplateGroups.PLUGINS -> stringRes(CoreR.string.pw_gruppe_plugins)
    TemplateGroups.OTHER -> stringRes(CoreR.string.pw_gruppe_weitere)
    else -> group.replace('-', ' ').replaceFirstChar { it.uppercase() }
}

// Vorlagenkarte: Vorschau auf canvas, Name 13 sp, Beschreibung zwei Zeilen, Plugin-Badge.
@Composable
private fun TemplateCard(template: ProjectTemplateDescriptor, onSelect: (ProjectTemplateDescriptor) -> Unit, modifier: Modifier = Modifier) {
    CfCard(onClick = { onSelect(template) }, modifier = modifier, contentPadding = PaddingValues(CfSpace.M)) {
        TemplateImage(
            template,
            Modifier
                .fillMaxWidth()
                .height(PREVIEW_HEIGHT.dp)
                .background(CfColors.canvas, RoundedCornerShape(CfRadius.Control))
                .padding(CfSpace.S),
        )
        Text(template.title(), style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = CfSpace.S), maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(
            template.description(),
            style = MaterialTheme.typography.labelSmall,
            color = CfColors.textSecondary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        if (!template.plugin.builtin) {
            CfBadge(stringRes(CoreR.string.pw_tpl_plugin), CfColors.brand, Modifier.padding(top = CfSpace.Xs))
        }
    }
}

@Composable
private fun ConfigForm(
    state: ProjectWizardUiState,
    onEvent: (ProjectWizardUiEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    val template = state.selected ?: return
    val enabled = !state.isGenerating
    Column(
        modifier = modifier.verticalScroll(rememberScrollState()).padding(bottom = CfSpace.L),
        verticalArrangement = Arrangement.spacedBy(CfSpace.S),
    ) {
        Text(
            template.title(),
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.padding(start = CfSpace.L, end = CfSpace.L, top = CfSpace.L),
        )
        GeneralGroup(state, onEvent, enabled)
        CfGroup(title = stringRes(CoreR.string.pw_group_build)) {
            BuildOptions(state, template, onEvent, enabled)
        }
        CfGroup(title = stringRes(CoreR.string.pw_group_git)) {
            CfSwitchRow(
                title = stringRes(CoreR.string.pw_field_git),
                checked = state.initGit,
                onCheckedChange = { onEvent(ProjectWizardUiEvent.InitGitChanged(it)) },
                subtitle = if (state.initGit && state.gitIdentityMissing) stringRes(CoreR.string.pw_git_identity_missing) else null,
                enabled = enabled,
            )
        }
        CreateButton(state, onEvent)
    }
}

// Allgemein: Name, Paket, Speicherort (Pfad Mono, Ordnerwahl).
@Composable
private fun GeneralGroup(state: ProjectWizardUiState, onEvent: (ProjectWizardUiEvent) -> Unit, enabled: Boolean) {
    fun error(field: Field): Error? = if (state.showErrors) state.errors[field] else null
    var showDirPicker by remember { mutableStateOf(false) }
    CfGroup(title = stringRes(CoreR.string.pw_group_general)) {
        FormField(state.projectName, { onEvent(ProjectWizardUiEvent.ProjectNameChanged(it)) }, CoreR.string.pw_field_name, error(Field.PROJECT_NAME), enabled)
        FormField(
            state.packageName,
            { onEvent(ProjectWizardUiEvent.PackageNameChanged(it)) },
            CoreR.string.pw_field_package,
            error(Field.PACKAGE_NAME),
            enabled,
            keyboardType = KeyboardType.Uri,
        )
        FormField(
            state.targetDir,
            { onEvent(ProjectWizardUiEvent.TargetDirChanged(it)) },
            CoreR.string.pw_field_location,
            error(Field.TARGET_DIR),
            enabled,
            keyboardType = KeyboardType.Uri,
            monospace = true,
            trailingIcon = {
                CfIconButton(Icons.Filled.Folder, stringRes(CoreR.string.pw_choose_directory), { showDirPicker = true }, enabled = enabled)
            },
        )
        if (state.targetOnSharedStorage) {
            Text(
                stringRes(CoreR.string.pw_location_shared_storage),
                style = MaterialTheme.typography.labelSmall,
                color = CfColors.rating,
                modifier = Modifier.padding(horizontal = CfSpace.L, vertical = CfSpace.Xs),
            )
        }
    }
    if (showDirPicker) {
        ProjectDirectoryPickerDialog(
            initialDir = state.targetDir,
            onDismiss = { showDirPicker = false },
            onSelectDir = { selectedPath ->
                onEvent(ProjectWizardUiEvent.TargetDirChanged(selectedPath))
                showDirPicker = false
            },
        )
    }
}

@Composable
private fun CreateButton(state: ProjectWizardUiState, onEvent: (ProjectWizardUiEvent) -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(CfSpace.S),
        modifier = Modifier.fillMaxWidth().padding(horizontal = CfSpace.L, vertical = CfSpace.S),
    ) {
        if (state.isGenerating) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = CfColors.brand)
        CfPrimaryButton(
            stringRes(if (state.isGenerating) CoreR.string.pw_creating else CoreR.string.pw_create),
            { onEvent(ProjectWizardUiEvent.CreateClicked) },
            Modifier.weight(1f).height(CREATE_HEIGHT.dp),
            enabled = state.canCreate,
        )
    }
}

// Sprache, Mindest-SDK und Gradle-DSL – eingeschränkt auf das, was die Vorlage kann.
@Composable
private fun BuildOptions(
    state: ProjectWizardUiState,
    template: ProjectTemplateDescriptor,
    onEvent: (ProjectWizardUiEvent) -> Unit,
    enabled: Boolean,
) {
    if (template.plugin.flutter) {
        Text(
            text = stringRes(CoreR.string.pw_flutter_hinweis),
            style = MaterialTheme.typography.labelSmall,
            color = CfColors.textSecondary,
            modifier = Modifier.padding(horizontal = CfSpace.L, vertical = CfSpace.S),
        )
        VersionFields(state, onEvent, enabled)
        return
    }
    val languageText: (ProjectLanguage) -> String = {
        if (it == ProjectLanguage.KOTLIN) Res.string(CoreR.string.projectwizard_kotlin) else Res.string(CoreR.string.projectwizard_java)
    }
    Dropdown(
        label = CoreR.string.pw_field_language,
        selectedText = languageText(state.language),
        options = ProjectLanguage.entries.filter { if (it == ProjectLanguage.KOTLIN) template.supportsKotlin else template.supportsJava },
        optionText = languageText,
        onSelect = { onEvent(ProjectWizardUiEvent.LanguageChanged(it)) },
        enabled = enabled,
    )
    if (template.plugin.android) {
        Row(Modifier.fillMaxWidth()) {
            Dropdown(
                label = CoreR.string.pw_field_min_sdk,
                selectedText = "API ${state.minSdk}",
                options = ProjectRequest.MIN_SDK_OPTIONS.filter { it >= (template.plugin.minSdk ?: 0) },
                optionText = { "API $it" },
                onSelect = { onEvent(ProjectWizardUiEvent.MinSdkChanged(it)) },
                enabled = enabled,
                modifier = Modifier.weight(1f),
            )
            Dropdown(
                label = CoreR.string.pw_field_target_sdk,
                selectedText = "API ${state.targetSdk}",
                options = ProjectRequest.TARGET_SDK_OPTIONS.filter { it >= state.minSdk },
                optionText = { "API $it" },
                onSelect = { onEvent(ProjectWizardUiEvent.TargetSdkChanged(it)) },
                enabled = enabled,
                modifier = Modifier.weight(1f),
            )
        }
        VersionFields(state, onEvent, enabled)
    }
    // Nur umschaltbar, wenn die Vorlage beide Gradle-DSL kennt.
    if (template.supportsKts && template.supportsGroovy) {
        HorizontalDivider(color = CfColors.border)
        CfSwitchRow(
            title = stringRes(CoreR.string.pw_field_kts),
            checked = state.useKotlinDsl,
            onCheckedChange = { onEvent(ProjectWizardUiEvent.KotlinDslChanged(it)) },
            enabled = enabled,
        )
    }
}

// versionCode und versionName (Android und Flutter).
@Composable
private fun VersionFields(state: ProjectWizardUiState, onEvent: (ProjectWizardUiEvent) -> Unit, enabled: Boolean) {
    Row(modifier = Modifier.fillMaxWidth()) {
        FormField(
            state.versionCode,
            { onEvent(ProjectWizardUiEvent.VersionCodeChanged(it)) },
            CoreR.string.pw_field_version_code,
            state.errors[Field.VERSION_CODE],
            enabled,
            keyboardType = KeyboardType.Number,
            modifier = Modifier.weight(1f),
        )
        FormField(
            state.versionName,
            { onEvent(ProjectWizardUiEvent.VersionNameChanged(it)) },
            CoreR.string.pw_field_version_name,
            state.errors[Field.VERSION_NAME],
            enabled,
            modifier = Modifier.weight(1f),
        )
    }
}

// Formularfeld nach UI3: Beschriftung über dem Feld (CfField), Feld mit kleiner Form, Fehler darunter.
@Composable
private fun FormField(
    value: String,
    onChange: (String) -> Unit,
    label: Int,
    error: Error?,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    keyboardType: KeyboardType = KeyboardType.Text,
    monospace: Boolean = false,
    trailingIcon: @Composable (() -> Unit)? = null,
) {
    CfField(label = stringRes(label), modifier = modifier, error = error?.let { stringRes(it.message()) }) {
        OutlinedTextField(
            value = value,
            onValueChange = onChange,
            isError = error != null,
            singleLine = true,
            enabled = enabled,
            shape = MaterialTheme.shapes.small,
            textStyle = if (monospace) MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace) else MaterialTheme.typography.bodyMedium,
            keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
            trailingIcon = trailingIcon,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun <T> Dropdown(
    label: Int,
    selectedText: String,
    options: List<T>,
    optionText: (T) -> String,
    onSelect: (T) -> Unit,
    enabled: Boolean,
    modifier: Modifier = Modifier,
) {
    var expanded by remember { mutableStateOf(false) }
    CfField(label = stringRes(label), modifier = modifier) {
        ExposedDropdownMenuBox(
            expanded = expanded,
            onExpandedChange = { if (enabled) expanded = it },
            modifier = Modifier.fillMaxWidth(),
        ) {
            OutlinedTextField(
                value = selectedText,
                onValueChange = {},
                readOnly = true,
                enabled = enabled,
                shape = MaterialTheme.shapes.small,
                textStyle = MaterialTheme.typography.bodyMedium,
                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded) },
                modifier = Modifier.menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable).fillMaxWidth(),
            )
            ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }, containerColor = CfColors.panel) {
                options.forEach { option ->
                    DropdownMenuItem(
                        text = { Text(optionText(option), style = MaterialTheme.typography.bodyMedium) },
                        onClick = {
                            onSelect(option)
                            expanded = false
                        },
                    )
                }
            }
        }
    }
}

private fun Error.message(): Int = when (this) {
    Error.INVALID_NAME -> CoreR.string.pw_err_name
    Error.INVALID_PACKAGE -> CoreR.string.pw_err_package
    Error.RESERVED_PACKAGE_SEGMENT -> CoreR.string.pw_err_package_reserved
    Error.DIRECTORY_EXISTS -> CoreR.string.pw_err_dir_exists
    Error.TARGET_BLANK -> CoreR.string.pw_err_target_blank
    Error.COMPOSE_REQUIRES_KOTLIN -> CoreR.string.pw_err_compose_kotlin
    Error.INVALID_VERSION_CODE -> CoreR.string.pw_err_version_code
    Error.INVALID_VERSION_NAME -> CoreR.string.pw_err_version_name
    Error.TARGET_SDK_BELOW_MIN -> CoreR.string.pw_err_target_sdk
}

private const val TEMPLATE_MIN_WIDTH = 160
private const val PREVIEW_HEIGHT = 112
private const val CREATE_HEIGHT = 40
