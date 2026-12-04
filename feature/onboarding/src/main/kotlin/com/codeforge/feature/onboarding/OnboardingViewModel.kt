// Modul: :feature:onboarding
package com.codeforge.feature.onboarding

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.codeforge.core.datastore.SettingsRepository
import com.codeforge.core.domain.repository.TermuxEnvironmentRepository
import com.codeforge.core.resources.R
import com.codeforge.core.resources.Res
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Ablauf der Einrichtung (kein PRoot/Rootfs mehr):
 * 0. Nach den Berechtigungen: Auswahl der Entwicklungsumgebung ([ToolchainScreen]: Android 36/37, JDK, NDK, CMake).
 * 1. Termux-Bootstrap entpacken (Effekt [OnboardingUiEffect.RunTermuxBootstrapSetup], braucht eine Activity).
 *    Der Bootstrap enthält u. a. JDK 17 und das Paket `codeforge-env`.
 * 2. Setup-Skript sicherstellen (falls nicht als Paket enthalten).
 * 3. Onboarding als abgeschlossen markieren und das Terminal mit `codeforge-env setup …` öffnen —
 *    dort installiert das Skript JDK, cmdline-tools, platform-tools, NDK und CMake sichtbar.
 */
@HiltViewModel
class OnboardingViewModel @Inject constructor(
    private val settingsRepository: SettingsRepository,
    private val termuxEnvironment: TermuxEnvironmentRepository,
    // Überlebt den Prozesstod: Android beendet die App, wenn „Zugriff auf alle Dateien“ erteilt wird.
    private val savedState: SavedStateHandle
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        OnboardingUiState(
            step = savedState.get<String>(KEY_STEP)?.let { name -> OnboardingStep.entries.firstOrNull { it.name == name } }
                ?: OnboardingStep.INTRO,
            currentIntroPage = savedState.get<Int>(KEY_INTRO_PAGE) ?: 0,
            toolchain = savedState.get<String>(KEY_TOOLCHAIN)?.let(::decodeToolchain) ?: ToolchainChoice()
        )
    )
    /** UI-Zustand. */
    val uiState: StateFlow<OnboardingUiState> = _uiState.asStateFlow()

    private val _effect = Channel<OnboardingUiEffect>(Channel.BUFFERED)
    /** Einmalige Effekte. */
    val effect = _effect.receiveAsFlow()

    /** Verarbeitet eine Aktion des Nutzers. */
    fun onEvent(event: OnboardingUiEvent) {
        when (event) {
            is OnboardingUiEvent.IntroPageChanged -> {
                savedState[KEY_INTRO_PAGE] = event.page
                _uiState.update { it.copy(currentIntroPage = event.page) }
            }

            is OnboardingUiEvent.StoragePermissionResult ->
                _uiState.update { it.copy(storagePermissionGranted = event.granted) }

            is OnboardingUiEvent.InstallPackagesPermissionResult ->
                _uiState.update { it.copy(installPackagesGranted = event.granted) }

            is OnboardingUiEvent.NotificationPermissionResult ->
                _uiState.update { it.copy(notificationPermissionGranted = event.granted) }

            is OnboardingUiEvent.PermissionsRefreshed ->
                _uiState.update {
                    it.copy(
                        storagePermissionGranted = event.storageGranted,
                        installPackagesGranted = event.installPackagesGranted,
                        notificationPermissionGranted = event.notificationGranted
                    )
                }

            OnboardingUiEvent.PermissionsContinueClicked ->
                if (_uiState.value.requiredPermissionsGranted) goTo(OnboardingStep.TOOLCHAIN)

            is OnboardingUiEvent.ToolchainChanged -> {
                savedState[KEY_TOOLCHAIN] = encodeToolchain(event.choice)
                _uiState.update { it.copy(toolchain = event.choice) }
            }

            OnboardingUiEvent.ToolchainConfirmed -> {
                goTo(OnboardingStep.SETUP)
                startSetup()
            }

            OnboardingUiEvent.StartSetupClicked, OnboardingUiEvent.RetrySetupClicked -> startSetup()
            is OnboardingUiEvent.TermuxBootstrapSetupCompleted -> onBootstrapDone(event)
        }
    }

    private fun goTo(step: OnboardingStep) {
        savedState[KEY_STEP] = step.name
        _uiState.update { it.copy(step = step) }
    }

    private fun startSetup() {
        _uiState.update { it.copy(setupPhase = SetupPhase.INSTALLING_TERMUX, setupErrorMessage = null) }
        send(OnboardingUiEffect.RunTermuxBootstrapSetup)
    }

    private fun onBootstrapDone(event: OnboardingUiEvent.TermuxBootstrapSetupCompleted) {
        if (!event.success || !termuxEnvironment.isBootstrapInstalled()) {
            fail(event.errorMessage ?: Res.string(R.string.onboarding_termux_bootstrap_konnte_nicht_eingeric))
            return
        }
        _uiState.update { it.copy(setupPhase = SetupPhase.PREPARING_SCRIPT) }
        viewModelScope.launch {
            termuxEnvironment.installSdkScript()
                .onSuccess { completeOnboarding() }
                .onFailure { fail(it.message ?: Res.string(R.string.onboarding_setup_skript_konnte_nicht_bereitgestel)) }
        }
    }

    private suspend fun completeOnboarding() {
        _uiState.update { it.copy(setupPhase = SetupPhase.DONE) }
        settingsRepository.setOnboardingCompleted(true)
        _effect.send(OnboardingUiEffect.NavigateToSetupTerminal(_uiState.value.toolchain.toOptions().toCommand()))
    }

    private fun fail(message: String) =
        _uiState.update { it.copy(setupPhase = SetupPhase.FAILED, setupErrorMessage = message) }

    private fun send(effect: OnboardingUiEffect) {
        viewModelScope.launch { _effect.send(effect) }
    }

    private companion object {
        const val KEY_INTRO_PAGE = "intro_page"
        const val KEY_STEP = "step"
        const val KEY_TOOLCHAIN = "toolchain"
    }
}

// Auswahl für SavedStateHandle: "android|jdk|ndk|cmake"
private fun encodeToolchain(choice: ToolchainChoice): String = listOf(choice.android, choice.jdk, choice.ndk, choice.cmake).joinToString("|")

private fun decodeToolchain(text: String): ToolchainChoice? =
    text.split("|").takeIf { it.size == TOOLCHAIN_PARTS }?.let { p -> ToolchainChoice(p[0], p[1], p[2], p[3]) }

private const val TOOLCHAIN_PARTS = 4
