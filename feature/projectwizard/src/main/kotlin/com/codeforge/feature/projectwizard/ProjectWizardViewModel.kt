// Modul: :feature:projectwizard
package com.codeforge.feature.projectwizard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.codeforge.core.datastore.SettingsRepository
import com.codeforge.core.domain.model.ProjectInputValidator
import com.codeforge.core.domain.model.ProjectLanguage
import com.codeforge.core.domain.model.ProjectRequest
import com.codeforge.core.domain.model.ProjectTemplateDescriptor
import com.codeforge.core.domain.model.RecentProject
import com.codeforge.core.domain.repository.DebugKeyRepository
import com.codeforge.core.domain.repository.GitSettingsRepository
import com.codeforge.core.domain.repository.RecentProjectsRepository
import com.codeforge.core.domain.repository.SdkRepository
import com.codeforge.core.domain.model.TemplateGroups
import com.codeforge.core.domain.repository.TemplateEngineRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File
import javax.inject.Inject

/** ViewModel des Projektassistenten. */
@HiltViewModel
class ProjectWizardViewModel @Inject constructor(
    private val templateEngine: TemplateEngineRepository,
    private val recentProjects: RecentProjectsRepository,
    private val settings: SettingsRepository,
    private val gitSettings: GitSettingsRepository,
    private val sdk: SdkRepository,
    private val debugKey: DebugKeyRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(ProjectWizardUiState())
    /** UI-Zustand. */
    val uiState: StateFlow<ProjectWizardUiState> = _uiState.asStateFlow()

    private val _effects = Channel<ProjectWizardUiEffect>(Channel.BUFFERED)
    /** Einmalige Effekte. */
    val effects: Flow<ProjectWizardUiEffect> = _effects.receiveAsFlow()

    init {
        viewModelScope.launch {
            gitSettings.identity.collect { id -> _uiState.update { it.copy(gitIdentityMissing = !id.isComplete) } }
        }
        viewModelScope.launch {
            val wizard = settings.appSettings.first().wizard
            val templates = templateEngine.listTemplates()
            _uiState.update {
                it.copy(
                    templates = templates,
                    templatesLoaded = true,
                    targetDir = wizard.lastSaveLocation.ifBlank { templateEngine.defaultProjectsDirectory() },
                    language = runCatching { ProjectLanguage.valueOf(wizard.language) }.getOrDefault(ProjectLanguage.KOTLIN),
                    minSdk = wizard.minSdk.takeIf { v -> v in ProjectRequest.MIN_SDK_OPTIONS } ?: ProjectRequest.DEFAULT_MIN_SDK,
                    useKotlinDsl = !wizard.useGroovyDsl,
                    initGit = !wizard.skipGitInit,
                    targetSdk = highestInstalledPlatform(),
                    openGroups = wizard.openGroupsList.toSet().ifEmpty { setOf(TemplateGroups.ORDER.first()) },
                )
            }
        }
    }

    /** Verarbeitet eine Aktion des Nutzers. */
    fun onEvent(event: ProjectWizardUiEvent) {
        when (event) {
            is ProjectWizardUiEvent.TemplateSelected -> _uiState.update {
                it.copy(selected = event.template, step = WizardStep.CONFIGURE, generationError = null)
                    .fittedTo(event.template)
                    .withSuggestedPackage()
                    .validated()
            }
            is ProjectWizardUiEvent.ProjectNameChanged -> _uiState.update {
                it.copy(projectName = event.value).withSuggestedPackage().validated()
            }
            is ProjectWizardUiEvent.PackageNameChanged -> _uiState.update {
                it.copy(packageName = event.value, packageEdited = true).validated()
            }
            is ProjectWizardUiEvent.TargetDirChanged -> _uiState.update { it.copy(targetDir = event.value).validated() }
            is ProjectWizardUiEvent.LanguageChanged -> _uiState.update { it.copy(language = event.value).validated() }
            is ProjectWizardUiEvent.MinSdkChanged -> _uiState.update { it.copy(minSdk = event.value) }
            is ProjectWizardUiEvent.KotlinDslChanged -> _uiState.update { it.copy(useKotlinDsl = event.value) }
            is ProjectWizardUiEvent.InitGitChanged -> _uiState.update { it.copy(initGit = event.value) }
            is ProjectWizardUiEvent.TargetSdkChanged -> _uiState.update { it.copy(targetSdk = event.value).validated() }
            is ProjectWizardUiEvent.VersionCodeChanged -> _uiState.update { it.copy(versionCode = event.value.filter(Char::isDigit).take(10)).validated() }
            is ProjectWizardUiEvent.VersionNameChanged -> _uiState.update { it.copy(versionName = event.value.trim().take(40)).validated() }
            is ProjectWizardUiEvent.GroupToggled -> toggleGroup(event.group)
            ProjectWizardUiEvent.ErrorDismissed -> _uiState.update { it.copy(generationError = null) }
            ProjectWizardUiEvent.BackClicked -> {
                if (_uiState.value.step == WizardStep.CONFIGURE && !_uiState.value.isGenerating) {
                    _uiState.update { it.copy(step = WizardStep.SELECT_TEMPLATE, showErrors = false) }
                } else if (!_uiState.value.isGenerating) {
                    _effects.trySend(ProjectWizardUiEffect.Cancel)
                }
            }
            ProjectWizardUiEvent.CreateClicked -> create()
        }
    }

    private fun toggleGroup(group: String) {
        val open = _uiState.value.openGroups.let { if (group in it) it - group else it + group }
        _uiState.update { it.copy(openGroups = open) }
        viewModelScope.launch {
            runCatching { settings.updateWizard { it.toBuilder().clearOpenGroups().addAllOpenGroups(open).build() } }
        }
    }

    // Höchste installierte Android-Plattform (platforms;android-37.0 → 37), sonst der Standard.
    private suspend fun highestInstalledPlatform(): Int =
        runCatching { sdk.cachedPackages() }.getOrNull().orEmpty()
            .filter { it.isInstalled && it.id.startsWith("platforms;android-") }
            .mapNotNull { it.id.removePrefix("platforms;android-").substringBefore('.').substringBefore('-').toIntOrNull() }
            .maxOrNull()
            ?: ProjectRequest.DEFAULT_TARGET_SDK

    // Sprache, DSL und Mindest-SDK auf das beschränken, was die Vorlage kann (z. B. Compose nur Kotlin).
    // Vorlagen ohne Kotlin und Java (Flutter/Dart) behalten die Auswahl, sie wird dort nicht verwendet.
    private fun ProjectWizardUiState.fittedTo(template: ProjectTemplateDescriptor): ProjectWizardUiState {
        val lang = when {
            language == ProjectLanguage.KOTLIN && !template.supportsKotlin && template.supportsJava -> ProjectLanguage.JAVA
            language == ProjectLanguage.JAVA && !template.supportsJava && template.supportsKotlin -> ProjectLanguage.KOTLIN
            else -> language
        }
        val kts = when {
            !template.supportsKts -> false
            !template.supportsGroovy -> true
            else -> useKotlinDsl
        }
        val floor = template.plugin.minSdk ?: 0
        val sdk = if (minSdk >= floor) minSdk else ProjectRequest.MIN_SDK_OPTIONS.firstOrNull { it >= floor } ?: minSdk
        return copy(language = lang, useKotlinDsl = kts, minSdk = sdk)
    }

    private fun ProjectWizardUiState.withSuggestedPackage(): ProjectWizardUiState {
        val template = selected ?: return this
        if (packageEdited) return this
        return copy(packageName = ProjectInputValidator.suggestPackageName(template.id.substringAfterLast('/'), projectName))
    }

    private fun ProjectWizardUiState.toRequest(): ProjectRequest? {
        val template = selected ?: return null
        return ProjectRequest(
            template = template,
            projectName = projectName.trim(),
            packageName = packageName.trim(),
            targetDir = targetDir.trim(),
            minSdk = minSdk,
            language = language,
            useKotlinDsl = useKotlinDsl,
            initGit = initGit,
            targetSdk = if (template.plugin.android && !template.plugin.flutter) targetSdk else 0,
            versionCode = versionCode.toIntOrNull() ?: 0,
            versionName = versionName,
        )
    }

    private fun ProjectWizardUiState.validated(): ProjectWizardUiState {
        val request = toRequest() ?: return this
        val errors = ProjectInputValidator.validate(request) { name -> File(request.targetDir, name).exists() }
        return copy(errors = errors)
    }

    private fun create() {
        val state = _uiState.value
        val request = state.toRequest() ?: return
        if (state.isGenerating) return
        val validated = state.validated()
        if (validated.errors.isNotEmpty()) {
            _uiState.value = validated.copy(showErrors = true)
            return
        }
        _uiState.value = validated.copy(isGenerating = true, generationError = null, showErrors = true)
        viewModelScope.launch {
            try {
                templateEngine.generate(request)
                    .onSuccess { handle ->
                        // Debug-Key, key.properties und .gitignore-Einträge ins neue Projekt.
                        debugKey.installInProject(handle.rootPath)
                        runCatching {
                            settings.updateWizard {
                                it.toBuilder()
                                    .setLastSaveLocation(request.targetDir)
                                    .setLanguage(request.language.name)
                                    .setMinSdk(request.minSdk)
                                    .setUseGroovyDsl(!request.useKotlinDsl)
                                    .setSkipGitInit(!request.initGit)
                                    .build()
                            }
                        }
                        runCatching {
                            recentProjects.addOrUpdate(
                                RecentProject(
                                    id = handle.rootPath,
                                    name = handle.projectName,
                                    path = handle.rootPath,
                                    lastOpenedEpochMillis = System.currentTimeMillis(),
                                    moduleCount = handle.moduleCount,
                                )
                            )
                        }
                        _uiState.update { it.copy(isGenerating = false) }
                        _effects.send(ProjectWizardUiEffect.OpenProject(handle.rootPath))
                    }
                    .onFailure { t ->
                        _uiState.update { it.copy(isGenerating = false, generationError = t.message ?: t.javaClass.simpleName) }
                    }
            } catch (t: Throwable) {
                _uiState.update { it.copy(isGenerating = false, generationError = t.message ?: t.javaClass.simpleName) }
            }
        }
    }
}
