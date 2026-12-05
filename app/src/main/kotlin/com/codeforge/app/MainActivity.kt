// Modul: :app
package com.codeforge.app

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

            CodeForgeTheme(themeState = settings.theme, extensionTheme = extensionTheme, extensionThemes = extensionThemes, iconTheme = iconTheme, grammars = activeContributions.grammars) {
                // Editor-Vorschau für die Einstellungen (Umsetzung aus :feature:editor, Module bleiben getrennt).
                androidx.compose.runtime.CompositionLocalProvider(com.codeforge.core.designsystem.LocalEditorPreview provides EditorPreviewImpl) {
                    androidx.compose.foundation.layout.Box {
                        CodeForgeNavHost(
                            startOnboarding = !settings.onboardingCompleted,
                            useCompactTerminal = settings.terminal.useCompactTerminal
                        )
                        // Ausgabefenster: Installationen, Updates, Deinstallationen, Gradle – auf jedem Bildschirm.
                        OutputWindowHost(settings.outputWindow, androidx.compose.ui.Modifier.matchParentSize())
                        // Rückfragen von Plugins (Bestätigung/Auswahl).
                        PluginPromptHost()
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

// Ausgabefenster mit globalen Einstellungen (an/aus, Position, Verlauf); Länge gilt auch für die Build-Ausgabe.
@androidx.compose.runtime.Composable
private fun OutputWindowHost(config: com.codeforge.core.datastore.proto.OutputWindowConfig, modifier: androidx.compose.ui.Modifier) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val entryPoint = androidx.compose.runtime.remember {
        dagger.hilt.android.EntryPointAccessors.fromApplication(context.applicationContext, OutputWindowEntryPoint::class.java)
    }
    LaunchedEffect(config.historyLines) {
        com.codeforge.core.domain.runtime.IdeOutputLog.setCapacity(
            config.historyLines.takeIf { it > 0 } ?: com.codeforge.core.domain.runtime.IdeOutputLog.DEFAULT_LINES
        )
    }
    OutputWindow(
        enabled = !config.disabled,
        position = OutputWindowPosition.entries.getOrElse(config.position) { OutputWindowPosition.TOP },
        onOpenLink = { entryPoint.open(it) },
        modifier = modifier,
    )
}
