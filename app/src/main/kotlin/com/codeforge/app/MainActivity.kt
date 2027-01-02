// Modul: :app
package com.codeforge.app

import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.activity.compose.setContent
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.isSystemInDarkTheme
import android.graphics.Color
import com.codeforge.core.designsystem.resolveIsDark
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.codeforge.core.datastore.SettingsRepository
import com.codeforge.core.designsystem.CodeForgeTheme
import com.codeforge.core.designsystem.LegacyThemeMigration
import com.codeforge.core.designsystem.findExtensionTheme
import com.codeforge.core.designsystem.findIconTheme
import com.codeforge.core.resources.LanguageOverrides
import com.codeforge.core.domain.extension.ContributionRepository
import com.codeforge.core.domain.extension.ExtensionThemeRepository
import androidx.lifecycle.lifecycleScope
import com.codeforge.core.domain.runtime.IdeActivityRegistry
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Einzige Activity der App; hostet die Compose-Oberfläche. */
@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject lateinit var settingsRepository: SettingsRepository
    @Inject lateinit var extensionThemeRepository: ExtensionThemeRepository
    @Inject lateinit var contributionRepository: ContributionRepository
    // Hilt-Feldinjektion in der Activity braucht lateinit (wie die Felder darüber).
    @Suppress("LateinitUsage")
    @Inject lateinit var outputViewSettings: com.codeforge.core.domain.repository.OutputViewSettingsRepository
    @Suppress("LateinitUsage") // Feldinjektion: Activities haben keinen Konstruktor für Hilt.
    @Inject lateinit var suiteRequirements: com.codeforge.feature.plugins.SuiteRequirementAutoInstaller

    override fun attachBaseContext(newBase: android.content.Context) {
        // App-Sprache unter Android 13 (ab 13 übernimmt das System).
        super.attachBaseContext(com.codeforge.core.resources.AppLocale.wrap(newBase))
    }

    override fun onStart() {
        super.onStart()
        // Fehlgeschlagene Installationen der Sprach-Suiten (nach einer Pause) erneut versuchen.
        suiteRequirements.retryFailed()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        // Vor setContent: verhindert Flackern der Systemleisten beim Start.
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        // „Beenden“ aus der Benachrichtigung: Activity schließen (Dienst, Wakelock, Build, Terminal räumt der Dienst ab).
        lifecycleScope.launch {
            IdeActivityRegistry.exitRequests.collect { finishAffinity() }
        }
        setContent {
            val settings by settingsRepository.appSettings.collectAsStateWithLifecycle(
                initialValue = com.codeforge.core.datastore.proto.AppSettings.getDefaultInstance()
            )

            // Edge-to-Edge: Systemleisten transparent; Icon-Farbe folgt dem App-Theme (nicht nur dem System).
            val systemDark = isSystemInDarkTheme()
            val extensionThemes by extensionThemeRepository.themes.collectAsStateWithLifecycle()
            val extensionTheme = settings.theme.findExtensionTheme(extensionThemes, systemDark)
            val iconThemes by extensionThemeRepository.iconThemes.collectAsStateWithLifecycle()
            val iconTheme = settings.theme.findIconTheme(iconThemes)
            val activeContributions by contributionRepository.contributions.collectAsStateWithLifecycle()
            val languagePacks by extensionThemeRepository.languagePacks.collectAsStateWithLifecycle()
            val languagePackKey = settings.theme.languagePackId
            // Sprachpaket aus einem Plugin als Überschreibungsschicht über den App-Texten.
            LaunchedEffect(languagePackKey, languagePacks) {
                val pack = languagePacks.firstOrNull { it.key == languagePackKey }
                LanguageOverrides.set(pack?.strings.orEmpty())
            }
            val isDark = settings.theme.resolveIsDark(systemDark, extensionTheme)
            // Auswahl aus Versionen bis 3.2 (eingebaute Presets, eigene Palette) auf Store-Pakete umstellen.
            LaunchedEffect(settings.theme.colorSchemeId, extensionThemes) {
                val current = settings.theme.colorSchemeId
                if (LegacyThemeMigration.isLegacy(current)) {
                    LegacyThemeMigration.migrate(current, extensionThemes, settings.theme.resolveIsDark(systemDark))
                        ?.let { key -> settingsRepository.updateTheme { it.toBuilder().setColorSchemeId(key).build() } }
                }
            }
            LaunchedEffect(isDark) {
                enableEdgeToEdge(
                    statusBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { isDark },
                    navigationBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { isDark },
                )
            }

            CodeForgeTheme(themeState = settings.theme, extensionTheme = extensionTheme, extensionThemes = extensionThemes, iconTheme = iconTheme, grammars = activeContributions.grammars, treeSitterGrammars = activeContributions.treeSitterGrammars) {
                // Aktives Schema an das Terminal (XML-Views) weitergeben – auch Nutzer-, Dynamic- und Extension-Themes.
                PublishTerminalColors()
                // Editor-Vorschau für die Einstellungen (Umsetzung aus :feature:editor, Module bleiben getrennt).
                val outputView by outputViewSettings.settings.collectAsStateWithLifecycle()
                androidx.compose.runtime.CompositionLocalProvider(
                    com.codeforge.core.designsystem.LocalEditorPreview provides EditorPreviewImpl,
                    com.codeforge.core.ui.LocalOutputViewSettings provides outputView,
                ) {
                    // Meldungsleiste: Installationen, Updates, Plugins, Sprachserver – im Projekt fest unter der
                    // Symbolleiste, auf anderen Bildschirmen unten.
                    AppMessageHost(settings.outputWindow) {
                        CodeForgeNavHost(
                            startOnboarding = !settings.onboardingCompleted,
                            useCompactTerminal = settings.terminal.useCompactTerminal
                        )
                        // Rückfragen von Plugins (Bestätigung/Auswahl).
                        PluginPromptHost()
                        // Auswahl nach der Installation einer Suite (z. B. Kotlin: kmp-lsp oder Kotlin Language Server).
                        com.codeforge.feature.plugins.SuiteChoiceDialogHost()
                        // Neue App-Version (update.json, Intervall in Einstellungen → Updates und Kataloge).
                        com.codeforge.feature.settings.update.AppUpdatePrompt()
                    }
                }
            }
        }
    }
}

// Stabile Referenz: ein neues Lambda je Neuzusammensetzung würde den ganzen Baum neu aufbauen.
private val EditorPreviewImpl: @androidx.compose.runtime.Composable (
    com.codeforge.core.designsystem.EditorPreviewSpec,
    androidx.compose.ui.Modifier,
) -> Unit = { spec, modifier -> com.codeforge.feature.editor.EditorPreview(spec, modifier) }

// Meldungsleiste mit globalen Einstellungen (an/aus, Verlauf); die Länge gilt auch für die Build-Ausgabe.
@androidx.compose.runtime.Composable
private fun AppMessageHost(
    config: com.codeforge.core.datastore.proto.OutputWindowConfig,
    content: @androidx.compose.runtime.Composable androidx.compose.foundation.layout.BoxScope.() -> Unit,
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val entryPoint = androidx.compose.runtime.remember {
        dagger.hilt.android.EntryPointAccessors.fromApplication(context.applicationContext, AppMessageEntryPoint::class.java)
    }
    LaunchedEffect(config.historyLines) {
        com.codeforge.core.domain.runtime.IdeOutputLog.setCapacity(
            config.historyLines.takeIf { it > 0 } ?: com.codeforge.core.domain.runtime.IdeOutputLog.DEFAULT_LINES
        )
    }
    val openLink: suspend (com.codeforge.core.domain.runtime.OutputLink) -> Boolean =
        androidx.compose.runtime.remember(entryPoint) { { entryPoint.open(it) } }
    AppMessageBarHost(enabled = !config.disabled, onOpenLink = openLink, content = content)
}

// Veröffentlicht die Farben des aktiven Compose-Schemas für die XML-Views des Terminals (UiColorsBridge).
@androidx.compose.runtime.Composable
private fun PublishTerminalColors() {
    val scheme = androidx.compose.material3.MaterialTheme.colorScheme
    val isDark = scheme.surface.luminance() < 0.5f
    androidx.compose.runtime.SideEffect {
        com.codeforge.shared.theme.UiColorsBridge.publish(
            com.codeforge.shared.theme.UiColorsBridge.Colors(
                scheme.surfaceContainerLow.toArgb(),
                scheme.surfaceContainerHigh.toArgb(),
                scheme.onSurface.toArgb(),
                scheme.onSurfaceVariant.toArgb(),
                scheme.primary.toArgb(),
                scheme.outlineVariant.toArgb(),
                scheme.error.toArgb(),
                isDark,
            )
        )
    }
}
