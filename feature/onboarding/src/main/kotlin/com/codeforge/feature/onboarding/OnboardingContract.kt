// Modul: :feature:onboarding
package com.codeforge.feature.onboarding

import androidx.compose.runtime.Immutable

/** Schritte der Einrichtung. */
enum class OnboardingStep { WELCOME, PERMISSIONS, BOOTSTRAP, PROFILES, STORAGE, VERSIONS, INSTALL, DONE }

/** Seiten der Begrüßung (vor den Berechtigungen). */
enum class WelcomePage { PRIVACY, WELCOME, TERMINAL, AGENT, BUILD, LINUX, READY }

/** Linux-Umgebung für Builds und Terminal. */
enum class LinuxEnvironment { TERMUX, UBUNTU }

/** Einrichtung der Umgebung: Termux-Bootstrap entpacken → Setup-Skript → Versionsliste laden. */
enum class BootstrapPhase { IDLE, DOWNLOADING, EXTRACTING, SCRIPT, CATALOG, DONE, FAILED }

/** Farbwahl im Onboarding. */
enum class ThemeChoice { SYSTEM, DARK, LIGHT, DYNAMIC }

/** Speicher des Geräts in MB. */
@Immutable
data class StorageInfo(val totalMb: Long = 0, val freeMb: Long = 0) {
    /** Belegt. */
    val usedMb: Long get() = (totalMb - freeMb).coerceAtLeast(0)
}

/** Zustand der Einrichtung. */
@Immutable
data class OnboardingUiState(
    val step: OnboardingStep = OnboardingStep.WELCOME,
    val page: WelcomePage = WelcomePage.PRIVACY,
    val privacyAccepted: Boolean = false,
    val theme: ThemeChoice = ThemeChoice.SYSTEM,
    val linux: LinuxEnvironment = LinuxEnvironment.TERMUX,
    val storagePermissionGranted: Boolean = false,
    val installPackagesGranted: Boolean = false,
    val notificationPermissionGranted: Boolean = false,
    val bootstrapPhase: BootstrapPhase = BootstrapPhase.IDLE,
    val bootstrapError: String? = null,
    val bootstrapPercent: Int = 0,
    val bootstrapMessage: String = "",
    val bootstrapDownload: com.codeforge.core.domain.model.DownloadStats? = null,
    val architecture: String = "",
    val sdkRoot: String = "",
    val storage: StorageInfo = StorageInfo(),
    val profiles: Set<SetupProfile> = setOf(SetupProfile.KOTLIN_JAVA),
    val components: List<SetupComponent> = emptyList(),
    val catalogLoading: Boolean = false,
    val catalogError: String? = null,
    val expanded: ComponentKey? = null,
    val queue: List<QueueItem> = emptyList(),
    val log: List<String> = emptyList(),
    val showLog: Boolean = false,
    val installing: Boolean = false,
) {
    /** Speicher und Benachrichtigungen sind Pflicht, App-Installation empfohlen. */
    val requiredPermissionsGranted: Boolean get() = storagePermissionGranted && notificationPermissionGranted

    /** Platzbedarf der aktuellen Auswahl. */
    val estimate: SizeEstimate get() = SetupPlan.estimate(components)

    /** Freier Speicher reicht (mit 1 GB Reserve für Gradle-Caches). */
    val enoughStorage: Boolean get() = storage.freeMb == 0L || storage.freeMb >= estimate.installedMb + RESERVE_MB

    /** Gesamtfortschritt der Installation. */
    val overallPercent: Int get() = SetupPlan.overallPercent(queue)

    /** Laufender Eintrag der Warteschlange. */
    val current: QueueItem? get() = queue.firstOrNull { it.state == QueueState.RUNNING }

    private companion object {
        const val RESERVE_MB = 1_024L
    }
}

/** Aktionen der Einrichtung. */
sealed interface OnboardingUiEvent {
    /** Begrüßungsseite gewechselt. */
    data class PageChanged(val page: WelcomePage) : OnboardingUiEvent
    /** Datenschutz-Zustimmung geändert. */
    data class PrivacyAccepted(val accepted: Boolean) : OnboardingUiEvent
    /** Farbwahl geändert. */
    data class ThemeSelected(val theme: ThemeChoice) : OnboardingUiEvent
    /** Linux-Umgebung gewählt. */
    data class LinuxSelected(val linux: LinuxEnvironment) : OnboardingUiEvent
    /** „Weiter“ bzw. „Überspringen“ der Begrüßung → Berechtigungen. */
    data object WelcomeFinished : OnboardingUiEvent

    /** Berechtigungen neu gelesen. */
    data class PermissionsRefreshed(
        val storageGranted: Boolean,
        val installPackagesGranted: Boolean,
        val notificationGranted: Boolean,
    ) : OnboardingUiEvent
    /** „Weiter“ nach den Berechtigungen. */
    data object PermissionsContinueClicked : OnboardingUiEvent

    /** Von der UI gemeldet, nachdem `TermuxInstaller.setupBootstrapIfNeeded` fertig ist. */
    data class TermuxBootstrapSetupCompleted(val success: Boolean, val errorMessage: String? = null) : OnboardingUiEvent
    /** Einrichtung der Umgebung wiederholen. */
    data object RetryBootstrap : OnboardingUiEvent

    /** Profil an/aus. */
    data class ProfileToggled(val profile: SetupProfile) : OnboardingUiEvent
    /** Weiter zur Speicherprüfung. */
    data object ProfilesConfirmed : OnboardingUiEvent
    /** Ohne Installation abschließen (später im SDK-Manager einrichten). */
    data object SetupLater : OnboardingUiEvent

    /** Speicherprüfung: Versionen anpassen. */
    data object CustomizeClicked : OnboardingUiEvent
    /** Mit empfohlenen Versionen installieren. */
    data object InstallClicked : OnboardingUiEvent
    /** Zurück zum vorigen Schritt. */
    data object BackClicked : OnboardingUiEvent

    /** Komponente auf-/zuklappen. */
    data class ComponentExpanded(val key: ComponentKey) : OnboardingUiEvent
    /** Version einer Komponente gewählt. */
    data class VersionSelected(val key: ComponentKey, val id: String) : OnboardingUiEvent
    /** Optionale Komponente an/aus. */
    data class ComponentToggled(val key: ComponentKey) : OnboardingUiEvent
    /** Versionsliste neu laden. */
    data object ReloadCatalog : OnboardingUiEvent

    /** Live-Konsole ein/aus. */
    data object ToggleLog : OnboardingUiEvent
    /** Installation abbrechen. */
    data object CancelInstall : OnboardingUiEvent
    /** Fehlgeschlagene Einträge erneut installieren. */
    data object RetryFailed : OnboardingUiEvent
    /** Einrichtung abschließen. */
    data object FinishClicked : OnboardingUiEvent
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
    /** Onboarding fertig → Startseite. */
    data object Finished : OnboardingUiEffect
}
