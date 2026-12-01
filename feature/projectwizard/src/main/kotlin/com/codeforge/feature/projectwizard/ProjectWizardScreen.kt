// Modul: :feature:projectwizard
@file:OptIn(ExperimentalMaterial3Api::class)

package com.codeforge.feature.projectwizard

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import com.codeforge.core.resources.stringRes
import androidx.compose.ui.text.input.KeyboardType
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

/** Bildschirm des Projektassistenten. */
@Composable
fun ProjectWizardScreen(
    state: ProjectWizardUiState,
    onEvent: (ProjectWizardUiEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = { Text(stringRes(CoreR.string.pw_title)) },
                navigationIcon = {
                    IconButton(onClick = { onEvent(ProjectWizardUiEvent.BackClicked) }, enabled = !state.isGenerating) {
                        Icon(painterResource(R.drawable.pw_ic_back), contentDescription = stringRes(CoreR.string.pw_back))
                    }
                },
            )
        },
    ) { padding ->
        val content = Modifier.fillMaxSize().padding(padding)
        when (state.step) {
            WizardStep.SELECT_TEMPLATE -> if (state.templatesLoaded && state.templates.isEmpty()) {
                Text(
                    stringRes(CoreR.string.pw_no_templates),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = content.padding(24.dp),
                )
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
        AlertDialog(
            onDismissRequest = { onEvent(ProjectWizardUiEvent.ErrorDismissed) },
            title = { Text(stringRes(CoreR.string.pw_error_title)) },
            text = { Text(message) },
            confirmButton = {
                TextButton(onClick = { onEvent(ProjectWizardUiEvent.ErrorDismissed) }) {
                    Text(stringRes(CoreR.string.pw_ok))
                }
            },
        )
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
        columns = GridCells.Adaptive(minSize = 160.dp),
        modifier = modifier,
        contentPadding = PaddingValues(16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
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

@Composable
private fun GroupHeader(group: String, count: Int, open: Boolean, onToggle: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier.fillMaxWidth().clickable(onClick = onToggle).padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            stringRes(CoreR.string.pw_gruppe_anzahl, groupTitle(group), count),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.weight(1f),
        )
        Icon(
            if (open) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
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

@Composable
private fun TemplateCard(template: ProjectTemplateDescriptor, onSelect: (ProjectTemplateDescriptor) -> Unit, modifier: Modifier = Modifier) {
    Card(onClick = { onSelect(template) }, modifier = modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            TemplateImage(template, Modifier.fillMaxWidth().height(120.dp))
            Text(template.title(), style = MaterialTheme.typography.titleMedium)
            Text(
                template.description(),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (!template.plugin.builtin) {
                Text(
                    stringRes(CoreR.string.pw_tpl_plugin),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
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
    fun error(field: Field): Error? = if (state.showErrors || field != Field.TARGET_DIR) state.errors[field] else null

    Column(
        modifier = modifier.verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(template.title(), style = MaterialTheme.typography.titleLarge)

        FormField(
            value = state.projectName,
            onChange = { onEvent(ProjectWizardUiEvent.ProjectNameChanged(it)) },
            label = CoreR.string.pw_field_name,
            error = if (state.showErrors) error(Field.PROJECT_NAME) else null,
            enabled = enabled,
        )
        FormField(
            value = state.packageName,
            onChange = { onEvent(ProjectWizardUiEvent.PackageNameChanged(it)) },
            label = CoreR.string.pw_field_package,
            error = if (state.showErrors) error(Field.PACKAGE_NAME) else null,
            enabled = enabled,
            keyboardType = KeyboardType.Uri,
        )
        var showDirPicker by remember { mutableStateOf(false) }

        FormField(
            value = state.targetDir,
            onChange = { onEvent(ProjectWizardUiEvent.TargetDirChanged(it)) },
            label = CoreR.string.pw_field_location,
            error = if (state.showErrors) error(Field.TARGET_DIR) else null,
            enabled = enabled,
            keyboardType = KeyboardType.Uri,
            trailingIcon = {
                IconButton(onClick = { showDirPicker = true }, enabled = enabled) {
                    Icon(
                        imageVector = Icons.Default.Folder,
                        contentDescription = stringRes(CoreR.string.pw_choose_directory),
                    )
                }
            },
        )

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

        BuildOptions(state, template, onEvent, enabled)

        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Text(stringRes(CoreR.string.pw_field_git), modifier = Modifier.weight(1f))
            Switch(
                checked = state.initGit,
                onCheckedChange = { onEvent(ProjectWizardUiEvent.InitGitChanged(it)) },
                enabled = enabled,
            )
        }

        if (state.initGit && state.gitIdentityMissing) {
            Text(
                stringRes(CoreR.string.pw_git_identity_missing),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
            )
        }

        Button(
            onClick = { onEvent(ProjectWizardUiEvent.CreateClicked) },
            enabled = state.canCreate,
            modifier = Modifier.fillMaxWidth(),
        ) {
            if (state.isGenerating) {
                CircularProgressIndicator(Modifier.height(18.dp), strokeWidth = 2.dp)
                Text(stringRes(CoreR.string.pw_creating), modifier = Modifier.padding(start = 8.dp))
            } else {
                Text(stringRes(CoreR.string.pw_create))
            }
        }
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
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        VersionFields(state, onEvent, enabled)
        return
    }
    Dropdown(
        label = CoreR.string.pw_field_language,
        selectedText = if (state.language == ProjectLanguage.KOTLIN) Res.string(CoreR.string.projectwizard_kotlin) else Res.string(CoreR.string.projectwizard_java),
        options = ProjectLanguage.entries.filter {
            if (it == ProjectLanguage.KOTLIN) template.supportsKotlin else template.supportsJava
        },
        optionText = { if (it == ProjectLanguage.KOTLIN) Res.string(CoreR.string.projectwizard_kotlin) else Res.string(CoreR.string.projectwizard_java) },
        onSelect = { onEvent(ProjectWizardUiEvent.LanguageChanged(it)) },
        enabled = enabled,
    )
    if (template.plugin.android) {
        Dropdown(
            label = CoreR.string.pw_field_min_sdk,
            selectedText = "API ${state.minSdk}",
            options = ProjectRequest.MIN_SDK_OPTIONS.filter { it >= (template.plugin.minSdk ?: 0) },
            optionText = { "API $it" },
            onSelect = { onEvent(ProjectWizardUiEvent.MinSdkChanged(it)) },
            enabled = enabled,
        )
        Dropdown(
            label = CoreR.string.pw_field_target_sdk,
            selectedText = "API ${state.targetSdk}",
            options = ProjectRequest.TARGET_SDK_OPTIONS.filter { it >= state.minSdk },
            optionText = { "API $it" },
            onSelect = { onEvent(ProjectWizardUiEvent.TargetSdkChanged(it)) },
            enabled = enabled,
        )
        VersionFields(state, onEvent, enabled)
    }
    // Nur umschaltbar, wenn die Vorlage beide Gradle-DSL kennt.
    if (template.supportsKts && template.supportsGroovy) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Text(stringRes(CoreR.string.pw_field_kts), modifier = Modifier.weight(1f))
            Switch(
                checked = state.useKotlinDsl,
                onCheckedChange = { onEvent(ProjectWizardUiEvent.KotlinDslChanged(it)) },
                enabled = enabled,
            )
        }
    }
}

// versionCode und versionName (Android und Flutter).
@Composable
private fun VersionFields(state: ProjectWizardUiState, onEvent: (ProjectWizardUiEvent) -> Unit, enabled: Boolean) {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
        FormField(
            value = state.versionCode,
            onChange = { onEvent(ProjectWizardUiEvent.VersionCodeChanged(it)) },
            label = CoreR.string.pw_field_version_code,
            error = state.errors[Field.VERSION_CODE],
            enabled = enabled,
            keyboardType = KeyboardType.Number,
            modifier = Modifier.weight(1f),
        )
        FormField(
            value = state.versionName,
            onChange = { onEvent(ProjectWizardUiEvent.VersionNameChanged(it)) },
            label = CoreR.string.pw_field_version_name,
            error = state.errors[Field.VERSION_NAME],
            enabled = enabled,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun FormField(
    value: String,
    onChange: (String) -> Unit,
    label: Int,
    error: Error?,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    keyboardType: KeyboardType = KeyboardType.Text,
    trailingIcon: @Composable (() -> Unit)? = null,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(stringRes(label)) },
        isError = error != null,
        supportingText = error?.let { { Text(stringRes(it.message())) } },
        singleLine = true,
        enabled = enabled,
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
        trailingIcon = trailingIcon,
        modifier = modifier.fillMaxWidth(),
    )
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
    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { if (enabled) expanded = it },
        modifier = modifier.fillMaxWidth(),
    ) {
        OutlinedTextField(
            value = selectedText,
            onValueChange = {},
            readOnly = true,
            enabled = enabled,
            label = { Text(stringRes(label)) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded) },
            modifier = Modifier.menuAnchor().fillMaxWidth(),
        )
        ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            options.forEach { option ->
                DropdownMenuItem(
                    text = { Text(optionText(option)) },
                    onClick = { onSelect(option); expanded = false },
                )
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
