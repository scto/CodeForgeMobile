// Modul: :feature:onboarding
package com.codeforge.feature.onboarding

import android.Manifest
import com.codeforge.ui3.CfColors
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.codeforge.app.TermuxInstaller
import com.codeforge.core.resources.R
import com.codeforge.core.resources.Res
import kotlinx.coroutines.flow.collectLatest

/** Route der Einrichtung. */
@Composable
fun OnboardingRoute(
    modifier: Modifier = Modifier,
    onFinished: () -> Unit,
    viewModel: OnboardingViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    fun refreshPermissions() {
        viewModel.onEvent(
            OnboardingUiEvent.PermissionsRefreshed(
                storageGranted = context.isStoragePermissionGranted(),
                installPackagesGranted = context.packageManager.canRequestPackageInstalls(),
                notificationGranted = context.isNotificationPermissionGranted()
            )
        )
    }

    DisposableEffect(lifecycleOwner, context) {
        refreshPermissions()
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                refreshPermissions()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val legacyStoragePermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { refreshPermissions() }

    val settingsStorageLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {
        refreshPermissions()
    }

    val installPackagesLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {
        refreshPermissions()
    }

    fun requestStoragePermission() {
        if (context.isStoragePermissionGranted()) {
            refreshPermissions()
            return
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val intent = Intent(
                Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                context.packageUri()
            )
            runCatching { settingsStorageLauncher.launch(intent) }.onFailure {
                runCatching {
                    settingsStorageLauncher.launch(Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION))
                }
            }
        } else {
            legacyStoragePermissionLauncher.launch(
                arrayOf(
                    Manifest.permission.READ_EXTERNAL_STORAGE,
                    Manifest.permission.WRITE_EXTERNAL_STORAGE
                )
            )
        }
    }

    fun requestInstallPackagesPermission() {
        if (context.packageManager.canRequestPackageInstalls()) {
            refreshPermissions()
            return
        }
        val intent = Intent(
            Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
            context.packageUri()
        )
        runCatching { installPackagesLauncher.launch(intent) }
    }

    // targetSdk 28: Android 13+ zeigt für solche Apps keinen POST_NOTIFICATIONS-Dialog (die Anfrage kehrt sofort
    // zurück). Deshalb direkt die Benachrichtigungs-Einstellungen der App öffnen; Rückkehr liest den Status neu.
    fun requestNotificationPermission() {
        if (context.isNotificationPermissionGranted()) {
            refreshPermissions()
            return
        }
        val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
            .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
        runCatching { settingsStorageLauncher.launch(intent) }.onFailure {
            runCatching {
                settingsStorageLauncher.launch(
                    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, context.packageUri()),
                )
            }
        }
    }

    LaunchedEffect(Unit) {
        viewModel.effect.collectLatest { effect ->
            when (effect) {
                OnboardingUiEffect.RequestStoragePermission -> requestStoragePermission()
                OnboardingUiEffect.RequestInstallPackagesPermission -> requestInstallPackagesPermission()
                OnboardingUiEffect.RequestNotificationPermission -> requestNotificationPermission()

                OnboardingUiEffect.RunTermuxBootstrapSetup -> {
                    val activity = context.findActivity()
                    if (activity == null) {
                        viewModel.onEvent(OnboardingUiEvent.TermuxBootstrapSetupCompleted(false, Res.string(R.string.onboarding_keine_activity_verfuegbar)))
                    } else {
                        runCatching {
                            TermuxInstaller.setupBootstrapIfNeeded(activity) {
                                viewModel.onEvent(OnboardingUiEvent.TermuxBootstrapSetupCompleted(true))
                            }
                        }.onFailure {
                            viewModel.onEvent(OnboardingUiEvent.TermuxBootstrapSetupCompleted(false, it.message))
                        }
                    }
                }

                OnboardingUiEffect.Finished -> onFinished()
            }
        }
    }

    OnboardingScreen(
        state = uiState,
        onEvent = viewModel::onEvent,
        onRequestStorage = ::requestStoragePermission,
        onRequestNotification = ::requestNotificationPermission,
        onRequestInstall = ::requestInstallPackagesPermission,
        modifier = modifier,
    )
}

/** Zustandslose Einrichtung (für Vorschau und Screenshots). */
@Composable
fun OnboardingScreen(
    state: OnboardingUiState,
    onEvent: (OnboardingUiEvent) -> Unit,
    modifier: Modifier = Modifier,
    onRequestStorage: () -> Unit = {},
    onRequestNotification: () -> Unit = {},
    onRequestInstall: () -> Unit = {},
) {
    BackHandler(enabled = state.step in BACKABLE) { onEvent(OnboardingUiEvent.BackClicked) }
    Surface(modifier = modifier.fillMaxSize(), color = CfColors.canvas, contentColor = CfColors.text) {
        // Edge-to-Edge: Abstand zu System-/Navigationsleiste, Cutout und IME.
        Box(modifier = Modifier.fillMaxSize().safeDrawingPadding()) {
            when (state.step) {
                OnboardingStep.WELCOME -> WelcomeScreen(state, onEvent)
                OnboardingStep.PERMISSIONS ->
                    PermissionsStep(state, onEvent, onRequestStorage, onRequestNotification, onRequestInstall)
                OnboardingStep.BOOTSTRAP -> BootstrapStep(state, onEvent)
                OnboardingStep.PROFILES -> ProfilesStep(state, onEvent)
                OnboardingStep.STORAGE -> StorageStep(state, onEvent)
                OnboardingStep.VERSIONS -> VersionsStep(state, onEvent)
                OnboardingStep.INSTALL -> InstallStep(state, onEvent)
                OnboardingStep.DONE -> DoneStep(state, onEvent)
            }
        }
    }
}

private val BACKABLE = setOf(OnboardingStep.PERMISSIONS, OnboardingStep.STORAGE, OnboardingStep.VERSIONS)

private fun Context.isStoragePermissionGranted(): Boolean =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        Environment.isExternalStorageManager()
    } else {
        ContextCompat.checkSelfPermission(this, Manifest.permission.READ_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.WRITE_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED
    }

// Bei targetSdk 28 meldet checkSelfPermission(POST_NOTIFICATIONS) immer „erteilt“; maßgeblich ist, ob der Nutzer
// Benachrichtigungen für die App eingeschaltet hat.
private fun Context.isNotificationPermissionGranted(): Boolean =
    androidx.core.app.NotificationManagerCompat.from(this).areNotificationsEnabled()

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

private fun Context.packageUri(): Uri = Uri.fromParts("package", packageName, null)
