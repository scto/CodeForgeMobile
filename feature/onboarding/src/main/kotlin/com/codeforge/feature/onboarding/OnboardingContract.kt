// Modul: :feature:onboarding
package com.codeforge.feature.onboarding

import androidx.compose.runtime.Immutable
import com.codeforge.core.domain.repository.SdkSetupOptions

/** Schritte der Einrichtung. */
enum class OnboardingStep { INTRO, TOOLCHAIN, SETUP }

/** Einrichtung: Termux-Bootstrap entpacken → Setup-Skript bereitstellen → Terminal öffnet und führt es aus. */
enum class SetupPhase { IDLE, INSTALLING_TERMUX, PREPARING_SCRIPT, DONE, FAILED }

/** Auswahl der Entwicklungsumgebung (vor dem Start des Terminals). */
@Immutable
data class ToolchainChoice(
    /** Android-Version für SDK, Plattform, Platform-Tools und Build-Tools. */
    val android: String = SdkSetupOptions.DEFAULT_ANDROID,
    /** JDK-Hauptversion. */
    val jdk: String = "21",
    /** NDK-Version (`r29`). */
    val ndk: String = "r29",
    /** CMake-Version. */
    val cmake: String = SdkSetupOptions.DEFAULT_CMAKE,
)

/** `codeforge-env`-Optionen zur Auswahl. */
fun ToolchainChoice.toOptions(): SdkSetupOptions = SdkSetupOptions.fromChoice(android, jdk, ndk, cmake)

/** Zustand der Einrichtung (Schritt, Berechtigungen, Fortschritt). */
@Immutable
data class OnboardingUiState(
    val step: OnboardingStep = OnboardingStep.INTRO,
    val introPageCount: Int = 4,
    val currentIntroPage: Int = 0,
    val storagePermissionGranted: Boolean = false,
    val installPackagesGranted: Boolean = false,
    val deletePackagesInfo: Boolean = true,
    val notificationPermissionGranted: Boolean = false,
    val setupPhase: SetupPhase = SetupPhase.IDLE,
    val setupErrorMessage: String? = null,
    val toolchain: ToolchainChoice = ToolchainChoice(),
) {
    /** `true`, wenn alle für den Start nötigen Berechtigungen (Speicher, Apps installieren) erteilt sind. */
    val requiredPermissionsGranted: Boolean get() = storagePermissionGranted && installPackagesGranted
}

/** Aktionen der Einrichtung. */
sealed interface OnboardingUiEvent {
    /** Einführungsseite gewechselt. */
    data class IntroPageChanged(val page: Int) : OnboardingUiEvent
    /** Ergebnis der Speicherberechtigung. */
    data class StoragePermissionResult(val granted: Boolean) : OnboardingUiEvent
    /** Ergebnis der Berechtigung zum Installieren von Paketen. */
    data class InstallPackagesPermissionResult(val granted: Boolean) : OnboardingUiEvent
    /** Ergebnis der Benachrichtigungsberechtigung. */
    data class NotificationPermissionResult(val granted: Boolean) : OnboardingUiEvent
    /** Berechtigungen neu gelesen. */
    data class PermissionsRefreshed(
        val storageGranted: Boolean,
        val installPackagesGranted: Boolean,
        val notificationGranted: Boolean
    ) : OnboardingUiEvent
    /** „Loslegen“ nach den Berechtigungen (nur mit allen erforderlichen Berechtigungen wirksam). */
    data object PermissionsContinueClicked : OnboardingUiEvent

    /** Von der UI-Schicht gemeldet, nachdem `TermuxInstaller.setupBootstrapIfNeeded` fertig ist. */
    data class TermuxBootstrapSetupCompleted(val success: Boolean, val errorMessage: String? = null) : OnboardingUiEvent
    /** Auswahl der Entwicklungsumgebung geändert. */
    data class ToolchainChanged(val choice: ToolchainChoice) : OnboardingUiEvent
    /** „Los geht's – installieren“: Auswahl übernehmen und Einrichtung starten. */
    data object ToolchainConfirmed : OnboardingUiEvent
    /** Einrichtung starten. */
    data object StartSetupClicked : OnboardingUiEvent
    /** Einrichtung wiederholen. */
    data object RetrySetupClicked : OnboardingUiEvent
}

/** Einmalige Effekte. */
sealed interface OnboardingUiEffect {
    /** Speicherberechtigung anfordern. */
    data object RequestStoragePermission : OnboardingUiEffect
    /** Berechtigung zum Installieren von Paketen anfordern. */
    data object RequestInstallPackagesPermission : OnboardingUiEffect
    /** Benachrichtigungsberechtigung anfordern. */
    data object RequestNotificationPermission : OnboardingUiEffect

    /** Activity-abhängig: UI ruft `TermuxInstaller.setupBootstrapIfNeeded(activity, …)` auf. */
    data object RunTermuxBootstrapSetup : OnboardingUiEffect

    /** Onboarding fertig: Terminal öffnen und [command] (`codeforge-env setup …`) ausführen. */
    data class NavigateToSetupTerminal(val command: String) : OnboardingUiEffect
}
