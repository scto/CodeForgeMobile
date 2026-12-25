// Modul: :feature:onboarding
package com.codeforge.feature.onboarding

import android.os.Build
import android.os.Environment
import android.os.StatFs
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.codeforge.core.datastore.SettingsRepository
import com.codeforge.core.datastore.proto.ThemeConfig
import com.codeforge.core.datastore.proto.ThemeMode
import com.codeforge.core.domain.model.SdkInstallEvent
import com.codeforge.core.domain.model.ToolItem
import com.codeforge.core.domain.repository.LinuxDistro
import com.codeforge.core.domain.runtime.IdeActivityRegistry
import com.codeforge.core.domain.repository.SdkRepository
import com.codeforge.core.domain.repository.TermuxEnvironmentRepository
import com.codeforge.core.resources.R
import com.codeforge.core.resources.Res
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

/**
 * Einrichtung in acht Schritten (Vorbild PhoneIDE, CodeForge-Design):
 * Begrüßung (Datenschutz, Einführung, Linux-Wahl) → Berechtigungen → Termux-Umgebung entpacken (+ `codeforge-env`)
 * → Profile → Speicherprüfung → Versionen → Installations-Warteschlange (je Komponente `codeforge-env install <id>`
 * über [SdkRepository]) → Fertig. Ubuntu (PRoot) ist als zweite Umgebung vorgesehen und noch gesperrt.
 */
@HiltViewModel
class OnboardingViewModel @Inject constructor(
    private val settingsRepository: SettingsRepository,
    private val termuxEnvironment: TermuxEnvironmentRepository,
    private val sdkRepository: SdkRepository,
    private val installer: SetupInstaller,
    private val storePlugins: com.codeforge.core.domain.extension.StorePluginSetup,
    // Überlebt den Prozesstod: Android beendet die App, wenn „Zugriff auf alle Dateien“ erteilt wird.
    private val savedState: SavedStateHandle,
) : ViewModel() {

    private val _uiState = MutableStateFlow(restore())
    private val _effect = Channel<OnboardingUiEffect>(Channel.BUFFERED)
    private var catalog = emptyList<ToolItem>()
    private var installedPlugins = emptySet<String>()
    private var tools = com.codeforge.core.domain.model.ToolCatalog.EMPTY
    private var ubuntuJob: Job? = null

    /** UI-Zustand. */
    val uiState: StateFlow<OnboardingUiState> = _uiState.asStateFlow()

    /** Einmalige Effekte. */
    val effect = _effect.receiveAsFlow()

    init {
        settingsRepository.appSettings.map { themeChoiceOf(it.theme) }.distinctUntilChanged()
            .onEach { theme -> _uiState.update { it.copy(theme = theme) } }
            .launchIn(viewModelScope)
        _uiState.update { it.copy(architecture = Build.SUPPORTED_ABIS.firstOrNull().orEmpty(), sdkRoot = termuxEnvironment.sdkRootPath()) }
        refreshStorage()
        observeInstaller()
        val run = installer.run.value
        // Läuft die Installation noch (Bildschirm verlassen, App im Hintergrund) → dort weitermachen.
        when {
            run.running -> goTo(OnboardingStep.INSTALL)
            run.finished -> goTo(OnboardingStep.DONE)
            // Nach Prozesstod mitten in der Einrichtung: Umgebung erneut prüfen bzw. Versionen laden.
            _uiState.value.step == OnboardingStep.BOOTSTRAP -> startBootstrap()
            _uiState.value.step in RESUME_CATALOG -> {
                if (_uiState.value.step in RESUME_STORAGE) goTo(OnboardingStep.STORAGE)
                loadCatalog(refresh = false)
            }
        }
    }

    /** Verarbeitet eine Aktion des Nutzers. */
    fun onEvent(event: OnboardingUiEvent) {
        when (event) {
            is OnboardingUiEvent.PageChanged -> update(KEY_PAGE, event.page.name) { it.copy(page = event.page) }
            is OnboardingUiEvent.PrivacyAccepted -> update(KEY_PRIVACY, event.accepted) { it.copy(privacyAccepted = event.accepted) }
            is OnboardingUiEvent.ThemeSelected -> applyTheme(event.theme)
            is OnboardingUiEvent.LinuxSelected -> update(KEY_LINUX, event.linux.name) { it.copy(linux = event.linux) }
            OnboardingUiEvent.WelcomeFinished -> if (_uiState.value.privacyAccepted) goTo(OnboardingStep.PERMISSIONS)
            is OnboardingUiEvent.PermissionsRefreshed -> _uiState.update {
                it.copy(
                    storagePermissionGranted = event.storageGranted,
                    installPackagesGranted = event.installPackagesGranted,
                    notificationPermissionGranted = event.notificationGranted,
                )
            }
            OnboardingUiEvent.PermissionsContinueClicked -> if (_uiState.value.requiredPermissionsGranted) {
                goTo(OnboardingStep.BOOTSTRAP)
                startBootstrap()
            }
            is OnboardingUiEvent.TermuxBootstrapSetupCompleted -> onBootstrapDone(event)
            OnboardingUiEvent.RetryBootstrap -> startBootstrap()
            else -> onSetupEvent(event)
        }
    }

    private fun onSetupEvent(event: OnboardingUiEvent) {
        when (event) {
            is OnboardingUiEvent.ProfileToggled -> toggleProfile(event.profile)
            OnboardingUiEvent.ProfilesConfirmed -> if (_uiState.value.profiles.isNotEmpty()) {
                refreshStorage()
                goTo(OnboardingStep.STORAGE)
            }
            OnboardingUiEvent.SetupLater -> finish()
            OnboardingUiEvent.CustomizeClicked -> goTo(OnboardingStep.VERSIONS)
            OnboardingUiEvent.InstallClicked -> startInstall()
            OnboardingUiEvent.BackClicked -> back()
            is OnboardingUiEvent.ComponentExpanded ->
                _uiState.update { it.copy(expanded = event.key.takeIf { k -> k != it.expanded }) }
            is OnboardingUiEvent.VersionSelected -> updateComponent(event.key) { it.copy(selectedId = event.id) }
            is OnboardingUiEvent.ComponentToggled ->
                updateComponent(event.key) { if (it.key.required) it else it.copy(enabled = !it.enabled) }
            OnboardingUiEvent.ReloadCatalog -> loadCatalog(refresh = true)
            OnboardingUiEvent.ToggleLog -> _uiState.update { it.copy(showLog = !it.showLog) }
            OnboardingUiEvent.CancelInstall -> cancelInstall()
            OnboardingUiEvent.RetryFailed -> retryFailed()
            OnboardingUiEvent.FinishClicked -> finish()
            else -> Unit
        }
    }

    // ---------- Umgebung ----------

    // Installiert genau die gewählte Umgebung: Termux-Bootstrap oder Ubuntu (PRoot).
    private fun startBootstrap() {
        if (_uiState.value.linux == LinuxEnvironment.UBUNTU) {
            startUbuntu()
            return
        }
        termuxEnvironment.setActiveDistro(LinuxDistro.TERMUX)
        if (termuxEnvironment.isBootstrapInstalled()) {
            onBootstrapDone(OnboardingUiEvent.TermuxBootstrapSetupCompleted(true))
            return
        }
        _uiState.update { it.copy(bootstrapPhase = BootstrapPhase.EXTRACTING, bootstrapError = null) }
        send(OnboardingUiEffect.RunTermuxBootstrapSetup)
    }

    private fun startUbuntu() {
        if (termuxEnvironment.isUbuntuInstalled()) {
            termuxEnvironment.setActiveDistro(LinuxDistro.UBUNTU)
            onBootstrapDone(OnboardingUiEvent.TermuxBootstrapSetupCompleted(true))
            return
        }
        if (ubuntuJob?.isActive == true) return
        _uiState.update {
            it.copy(bootstrapPhase = BootstrapPhase.DOWNLOADING, bootstrapError = null, bootstrapPercent = 0, bootstrapMessage = "")
        }
        ubuntuJob = viewModelScope.launch {
            with(IdeActivityRegistry) {
                termuxEnvironment.installUbuntu().trackedAs("Ubuntu").collect { ev -> onUbuntuEvent(ev) }
            }
        }
    }

    private fun onUbuntuEvent(ev: SdkInstallEvent) {
        when (ev) {
            is SdkInstallEvent.Progress -> _uiState.update {
                it.copy(
                    bootstrapPhase = ubuntuPhase(ev.percent),
                    bootstrapPercent = ev.percent,
                    bootstrapMessage = ev.message,
                    bootstrapDownload = ev.download,
                )
            }
            is SdkInstallEvent.Success -> {
                termuxEnvironment.setActiveDistro(LinuxDistro.UBUNTU)
                _uiState.update { it.copy(bootstrapDownload = null) }
                onBootstrapDone(OnboardingUiEvent.TermuxBootstrapSetupCompleted(true))
            }
            is SdkInstallEvent.Error -> failBootstrap(ev.exception.message ?: Res.string(R.string.ob_install_failed))
        }
    }

    private fun onBootstrapDone(event: OnboardingUiEvent.TermuxBootstrapSetupCompleted) {
        if (!event.success || !termuxEnvironment.isBootstrapInstalled()) {
            failBootstrap(event.errorMessage ?: Res.string(R.string.onboarding_termux_bootstrap_konnte_nicht_eingeric))
            return
        }
        _uiState.update { it.copy(bootstrapPhase = BootstrapPhase.SCRIPT, bootstrapError = null) }
        viewModelScope.launch {
            termuxEnvironment.installSdkScript()
                .onSuccess {
                    _uiState.update { it.copy(bootstrapPhase = BootstrapPhase.CATALOG) }
                    loadCatalog(refresh = false).join()
                    _uiState.update { it.copy(bootstrapPhase = BootstrapPhase.DONE) }
                    if (_uiState.value.step == OnboardingStep.BOOTSTRAP) goTo(OnboardingStep.PROFILES)
                }
                .onFailure { failBootstrap(it.message ?: Res.string(R.string.onboarding_setup_skript_konnte_nicht_bereitgestel)) }
        }
    }

    private fun failBootstrap(message: String) =
        _uiState.update { it.copy(bootstrapPhase = BootstrapPhase.FAILED, bootstrapError = message) }

    // ---------- Profile, Versionen ----------

    private fun toggleProfile(profile: SetupProfile) {
        val profiles = _uiState.value.profiles.let { if (profile in it) it - profile else it + profile }
        savedState[KEY_PROFILES] = profiles.joinToString(",") { it.name }
        _uiState.update { it.copy(profiles = profiles, components = plan(profiles, catalog, it.components)) }
    }


    private fun loadCatalog(refresh: Boolean): Job = viewModelScope.launch {
        _uiState.update { it.copy(catalogLoading = true, catalogError = null) }
        installedPlugins = runCatching { storePlugins.installedPluginIds() }.getOrDefault(emptySet())
        // Werkzeugkatalog zuerst (sofort aus Speicher/Assets): Empfehlungen, Größen, Hinweise, Umgebung.
        tools = runCatching { sdkRepository.toolCatalog(refresh) }.getOrDefault(tools)
        val cached = if (refresh) null else sdkRepository.cachedPackages()
        cached?.let(::applyCatalog)
        sdkRepository.listAvailablePackages(refresh)
            .onSuccess(::applyCatalog)
            .onFailure { e -> if (cached == null) _uiState.update { it.copy(catalogError = e.message ?: "") } }
        _uiState.update { it.copy(catalogLoading = false) }
    }

    private fun applyCatalog(items: List<ToolItem>) {
        catalog = items
        _uiState.update { it.copy(components = plan(it.profiles, items, it.components), catalogError = null) }
    }

    private fun plan(profiles: Set<SetupProfile>, items: List<ToolItem>, previous: List<SetupComponent>): List<SetupComponent> {
        val distro = if (_uiState.value.linux == LinuxEnvironment.UBUNTU) SetupPlan.DISTRO_UBUNTU else SetupPlan.DISTRO_TERMUX
        return SetupPlan.components(profiles, items, previous, installedPlugins, tools, distro)
    }

    private fun updateComponent(key: ComponentKey, change: (SetupComponent) -> SetupComponent) =
        _uiState.update { s -> s.copy(components = s.components.map { if (it.key == key) change(it) else it }) }

    private fun refreshStorage() {
        viewModelScope.launch {
            val info = withContext(Dispatchers.IO) {
                runCatching {
                    val stat = StatFs(Environment.getDataDirectory().path)
                    StorageInfo(totalMb = stat.totalBytes / MB, freeMb = stat.availableBytes / MB)
                }.getOrDefault(StorageInfo())
            }
            _uiState.update { it.copy(storage = info) }
        }
    }

    // ---------- Installation (läuft in [SetupInstaller], unabhängig vom Bildschirm) ----------

    private fun observeInstaller() {
        installer.run.onEach { run ->
            _uiState.update { it.copy(queue = run.queue, log = run.log, installing = run.running) }
            if (run.finished && _uiState.value.step == OnboardingStep.INSTALL) goTo(OnboardingStep.DONE)
        }.launchIn(viewModelScope)
    }

    private fun startInstall() {
        val s = _uiState.value
        if (s.components.isEmpty()) return
        installer.start(SetupPlan.queue(s.components))
        goTo(OnboardingStep.INSTALL)
    }

    private fun retryFailed() {
        installer.retryFailed()
        goTo(OnboardingStep.INSTALL)
    }

    private fun cancelInstall() {
        installer.cancel()
        goTo(OnboardingStep.STORAGE)
    }

    // ---------- Allgemein ----------

    private fun back() {
        val target = when (_uiState.value.step) {
            OnboardingStep.PERMISSIONS -> OnboardingStep.WELCOME
            OnboardingStep.STORAGE -> OnboardingStep.PROFILES
            OnboardingStep.VERSIONS -> OnboardingStep.STORAGE
            else -> return
        }
        goTo(target)
    }

    private fun finish() {
        installer.clear()
        viewModelScope.launch {
            settingsRepository.setOnboardingCompleted(true)
            _effect.send(OnboardingUiEffect.Finished)
        }
    }

    private fun applyTheme(choice: ThemeChoice) {
        _uiState.update { it.copy(theme = choice) }
        viewModelScope.launch {
            settingsRepository.updateTheme { t ->
                val b = t.toBuilder().setUseDynamicColor(choice == ThemeChoice.DYNAMIC)
                when (choice) {
                    ThemeChoice.DARK -> b.setMode(ThemeMode.DARK)
                    ThemeChoice.LIGHT -> b.setMode(ThemeMode.LIGHT)
                    ThemeChoice.SYSTEM -> b.setMode(ThemeMode.SYSTEM)
                    ThemeChoice.DYNAMIC -> b
                }.build()
            }
        }
    }

    private fun goTo(step: OnboardingStep) {
        savedState[KEY_STEP] = step.name
        _uiState.update { it.copy(step = step) }
    }

    private inline fun update(key: String, value: Any, change: (OnboardingUiState) -> OnboardingUiState) {
        savedState[key] = value
        _uiState.update(change)
    }

    private fun send(effect: OnboardingUiEffect) {
        viewModelScope.launch { _effect.send(effect) }
    }

    private fun restore(): OnboardingUiState {
        val step = savedState.get<String>(KEY_STEP)?.let { n -> OnboardingStep.entries.firstOrNull { it.name == n } }
        val page = savedState.get<String>(KEY_PAGE)?.let { n -> WelcomePage.entries.firstOrNull { it.name == n } }
        val profiles = savedState.get<String>(KEY_PROFILES)?.split(',')
            ?.mapNotNull { n -> SetupProfile.entries.firstOrNull { it.name == n } }
            ?.toSet()
        return OnboardingUiState(
            step = step ?: OnboardingStep.WELCOME,
            page = page ?: WelcomePage.PRIVACY,
            privacyAccepted = savedState.get<Boolean>(KEY_PRIVACY) ?: false,
            profiles = profiles ?: setOf(SetupProfile.KOTLIN_JAVA),
            linux = savedState.get<String>(KEY_LINUX)?.let { n -> LinuxEnvironment.entries.firstOrNull { it.name == n } }
                ?: LinuxEnvironment.TERMUX,
        )
    }

    private companion object {
        val RESUME_CATALOG = setOf(
            OnboardingStep.PROFILES, OnboardingStep.STORAGE, OnboardingStep.VERSIONS, OnboardingStep.INSTALL, OnboardingStep.DONE,
        )
        val RESUME_STORAGE = setOf(OnboardingStep.INSTALL, OnboardingStep.DONE)
        const val KEY_STEP = "step"
        const val KEY_PAGE = "page"
        const val KEY_PRIVACY = "privacy"
        const val KEY_PROFILES = "profiles"
        const val KEY_LINUX = "linux"
        const val MB = 1_048_576L
    }
}

// Farbwahl aus den gespeicherten Theme-Einstellungen.
private fun themeChoiceOf(t: ThemeConfig): ThemeChoice = when {
    t.useDynamicColor -> ThemeChoice.DYNAMIC
    t.mode == ThemeMode.DARK -> ThemeChoice.DARK
    t.mode == ThemeMode.LIGHT -> ThemeChoice.LIGHT
    else -> ThemeChoice.SYSTEM
}

// Abschnitt der Ubuntu-Einrichtung aus dem Fortschritt (Download bis 55 %, Entpacken bis 85 %, dann Einrichten).
private fun ubuntuPhase(percent: Int): BootstrapPhase = when {
    percent < 55 -> BootstrapPhase.DOWNLOADING
    percent < 85 -> BootstrapPhase.EXTRACTING
    else -> BootstrapPhase.SCRIPT
}
