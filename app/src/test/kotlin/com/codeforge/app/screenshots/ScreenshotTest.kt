/**
 * Modul: :app
 * @author Thomas Schmid
 */
package com.codeforge.app.screenshots

import androidx.compose.runtime.Composable
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import com.codeforge.core.datastore.proto.ThemeConfig
import com.codeforge.core.datastore.proto.ThemeMode
import com.codeforge.core.designsystem.CodeForgeTheme
import com.codeforge.core.domain.model.RecentProject
import com.codeforge.feature.settings.AboutBastiScreen
import com.codeforge.feature.settings.AboutInfo
import com.codeforge.feature.settings.AboutSettingsScreen
import com.codeforge.feature.settings.appearance.AppearanceContent
import com.codeforge.feature.settings.appearance.AppearanceUiState
import com.codeforge.feature.settings.appearance.SchemeOption
import com.codeforge.feature.themebuilder.ThemeBuilderContent
import com.codeforge.feature.themebuilder.ThemeBuilderUiState
import com.codeforge.feature.welcome.WelcomeContent
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.remember
import com.codeforge.feature.welcome.WelcomeUiState
import com.github.takahirom.roborazzi.RobolectricDeviceQualifiers
import androidx.compose.foundation.layout.fillMaxSize
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import androidx.test.core.app.ApplicationProvider
import com.codeforge.core.resources.Res
import org.robolectric.annotation.GraphicsMode

private const val FRAME_MS = 500L

/**
 * Erzeugt die Screenshots für die README (hell/dunkel) nach `docs/screenshots/`.
 *
 * Aufruf: `./gradlew :app:recordRoborazziDebug`. Die Bilder entstehen mit Beispieldaten und Robolectric
 * (keine Geräte-Darstellung: Schriften und Systemleisten weichen vom echten Gerät ab).
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = RobolectricDeviceQualifiers.Pixel7)
class ScreenshotTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val now = System.currentTimeMillis()
    private val projects = listOf(
        RecentProject("1", "CodeForgeMobile", "/storage/emulated/0/CodeForgeMobileProjects/CodeForgeMobile", now - 3_600_000, 5),
        RecentProject("2", "KtorBackendService", "/storage/emulated/0/CodeForgeMobileProjects/KtorBackendService", now - 86_400_000, 2),
        RecentProject("3", "ComposeSamples", "/storage/emulated/0/CodeForgeMobileProjects/ComposeSamples", now - 172_800_000, 9),
    )

    private fun theme(dark: Boolean) = ThemeConfig.newBuilder()
        .setMode(if (dark) ThemeMode.DARK else ThemeMode.LIGHT)
        .setUseDynamicColor(false)
        .build()

    private fun shot(name: String, dark: Boolean, content: @Composable () -> Unit) {
        Res.init(ApplicationProvider.getApplicationContext())
        // Endlos-Animationen (Basti) ließen Compose nie zur Ruhe kommen: Uhr anhalten, ein Bild weiter, dann aufnehmen.
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            CodeForgeTheme(themeState = theme(dark)) {
                // Wie in der App: Fläche mit Inhaltsfarbe, sonst erben Texte ohne eigene Farbe Schwarz.
                androidx.compose.material3.Surface(color = androidx.compose.material3.MaterialTheme.colorScheme.background) { content() }
            }
        }
        composeRule.mainClock.advanceTimeBy(FRAME_MS)
        composeRule.onRoot().captureRoboImage("../docs/screenshots/$name-${if (dark) "dark" else "light"}.png")
    }

    @Test fun welcomeLight() = shot("welcome", false) { Welcome(withProjects = true) }

    @Test fun welcomeDark() = shot("welcome", true) { Welcome(withProjects = true) }

    @Test fun welcomeEmptyLight() = shot("welcome-empty", false) { Welcome(withProjects = false) }

    @Test fun welcomeEmptyDark() = shot("welcome-empty", true) { Welcome(withProjects = false) }

    @Test fun aboutLight() = shot("about", false) { About() }

    @Test fun aboutDark() = shot("about", true) { About() }

    @Test fun themeBuilderLight() = shot("theme-builder", false) { ThemeBuilder(dark = false) }

    @Test fun themeBuilderDark() = shot("theme-builder", true) { ThemeBuilder(dark = true) }

    @Test fun appearanceLight() = shot("appearance", false) { Appearance() }

    @Test fun appearanceDark() = shot("appearance", true) { Appearance() }

    @Composable
    private fun ThemeBuilder(dark: Boolean) = ThemeBuilderContent(
        state = ThemeBuilderUiState(projectRoot = "/p/ComposeSamples", projectName = "ComposeSamples", previewMode = if (dark) com.codeforge.feature.themebuilder.PreviewMode.DARK else com.codeforge.feature.themebuilder.PreviewMode.LIGHT),
        snackbar = remember { SnackbarHostState() },
        onBack = {},
        onEvent = {},
    )

    @Composable
    private fun Appearance() = AppearanceContent(
        state = AppearanceUiState(
            loading = false,
            schemes = listOf(
                SchemeOption("", "", "CodeForge", "", listOf(0xFF4F5B92.toInt(), 0xFF00687A.toInt(), 0xFFEEEDF4.toInt()), true, true),
                SchemeOption("m", "m", "Monokai", "k", listOf(0xFF4C6700.toInt(), 0xFF00687A.toInt(), 0xFFEEEFE3.toInt()), true, true),
                SchemeOption("s", "s", "Solarized", "k2", listOf(0xFF39608F.toInt(), 0xFF6B5778.toInt(), 0xFFEDEDF4.toInt()), true, true),
            ),
        ),
        onEvent = {},
        onBack = {},
        onOpenStore = {},
        onOpenThemeBuilder = {},
    )

    @Test fun editorFoldingDark() = shot("editor-folding", true) {
        com.codeforge.feature.editor.EditorPreview(
            com.codeforge.core.designsystem.EditorPreviewSpec(theme = "dark_plus"),
            androidx.compose.ui.Modifier.fillMaxSize(),
        )
    }

    @Test fun aboutBastiLight() = shot("about-basti", false) { AboutBastiScreen() }

    @Test fun aboutBastiDark() = shot("about-basti", true) { AboutBastiScreen() }

    @Composable
    private fun Welcome(withProjects: Boolean) = WelcomeContent(
        uiState = WelcomeUiState(recentProjects = if (withProjects) projects else emptyList(), isLoading = false),
    )

    @Composable
    private fun About() = AboutSettingsScreen(info = AboutInfo(versionName = "3.0.0", versionCode = 30000L))

    // ---- UI3: Arbeitsbereich, unteres Panel, Debug, Einrichtung ----

    @Test fun buildProblemsLight() = shot("build-problems", false) { BuildProblems() }

    @Test fun buildProblemsDark() = shot("build-problems", true) { BuildProblems() }

    @Test fun editorTabsLight() = shot("editor-tabs", false) { EditorTabs() }

    @Test fun editorTabsDark() = shot("editor-tabs", true) { EditorTabs() }

    @Test fun debugLight() = shot("debug", false) { Debug() }

    @Test fun debugDark() = shot("debug", true) { Debug() }

    @Test fun toolchainLight() = shot("toolchain", false) { Toolchain() }

    @Test fun toolchainDark() = shot("toolchain", true) { Toolchain() }

    @Composable
    private fun BuildProblems() {
        fun problem(sev: com.codeforge.core.domain.model.ProblemSeverity, path: String, line: Int, msg: String) =
            com.codeforge.core.domain.model.BuildProblem(sev, com.codeforge.core.domain.model.ProblemSource.KOTLIN, path, line, 5, msg)
        com.codeforge.feature.build.BuildPanel(
            state = com.codeforge.feature.build.BuildUiState(
                activeTab = com.codeforge.feature.build.BuildTab.PROBLEMS,
                lastFinishedStatus = com.codeforge.core.domain.model.BuildStatus.FAILED,
                problems = listOf(
                    problem(com.codeforge.core.domain.model.ProblemSeverity.ERROR, "app/src/main/kotlin/MainActivity.kt", 42, "Unresolved reference: viewModel"),
                    problem(com.codeforge.core.domain.model.ProblemSeverity.ERROR, "app/src/main/kotlin/ui/HomeScreen.kt", 17, "Type mismatch: inferred type is String? but String was expected"),
                    problem(com.codeforge.core.domain.model.ProblemSeverity.WARNING, "core/data/src/main/kotlin/Repo.kt", 88, "Parameter 'scope' is never used"),
                ),
            ),
            onIntent = {},
        )
    }

    @Composable
    private fun EditorTabs() {
        androidx.compose.foundation.layout.Column(androidx.compose.ui.Modifier.fillMaxSize()) {
            com.codeforge.feature.editor.ui.EditorTabStrip(
                names = listOf("MainActivity.kt", "HomeScreen.kt", "build.gradle.kts", "strings.xml"),
                dirty = listOf(false, true, false, false),
                selected = 1,
                onSelect = {},
                onAction = { _, _ -> },
            )
            com.codeforge.feature.editor.EditorPreview(
                com.codeforge.core.designsystem.EditorPreviewSpec(theme = "dark_plus"),
                androidx.compose.ui.Modifier.fillMaxSize(),
            )
        }
    }

    @Composable
    private fun Debug() = com.codeforge.feature.debug.DebugScreen(
        state = com.codeforge.feature.debug.DebugUiState(),
        onIntent = {},
        onNavigateToSource = { _, _ -> },
    )

    @Composable
    private fun Toolchain() {
        val catalog = listOf("jdk;21", "jdk;17", "cmdline-tools;latest", "platforms;android-37.0", "build-tools;37.0.0",
            "platform-tools;37.0.0", "ndk;r29", "cmake;4.1.2").map { id ->
            com.codeforge.core.domain.model.ToolItem(id, id.substringAfter(';').removePrefix("android-"), false, null)
        }
        val profiles = setOf(com.codeforge.feature.onboarding.SetupProfile.KOTLIN_JAVA, com.codeforge.feature.onboarding.SetupProfile.NATIVE)
        com.codeforge.feature.onboarding.OnboardingScreen(
            state = com.codeforge.feature.onboarding.OnboardingUiState(
                step = com.codeforge.feature.onboarding.OnboardingStep.VERSIONS,
                privacyAccepted = true,
                profiles = profiles,
                components = com.codeforge.feature.onboarding.SetupPlan.components(profiles, catalog),
                expanded = com.codeforge.feature.onboarding.ComponentKey.JDK,
            ),
            onEvent = {},
        )
    }

    // ---- Projekt-Assistent, KI-Agent ----

    @Test fun projectWizardLight() = shot("project-wizard", false) { Wizard() }

    @Test fun projectWizardDark() = shot("project-wizard", true) { Wizard() }

    @Test fun agentLight() = shot("agent", false) { Agent() }

    @Test fun agentDark() = shot("agent", true) { Agent() }

    @Composable
    private fun Wizard() {
        fun template(id: String, label: String, description: String, flutter: Boolean = false) =
            com.codeforge.core.domain.model.ProjectTemplateDescriptor(
                id = id,
                plugin = com.codeforge.core.domain.model.PluginTemplateRef(
                    pluginId = "com.codeforge.plugin.$id.template", label = label, description = description,
                    templateDir = "/t/$id", builtin = true, flutter = flutter,
                ),
            )
        com.codeforge.feature.projectwizard.ProjectWizardScreen(
            state = com.codeforge.feature.projectwizard.ProjectWizardUiState(
                templatesLoaded = true,
                openGroups = setOf(com.codeforge.core.domain.model.TemplateGroups.ANDROID_COMPOSE, com.codeforge.core.domain.model.TemplateGroups.OTHER),
                templates = listOf(
                    template("compose-activity", "Empty Compose Activity", "Jetpack Compose mit Material 3"),
                    template("compose-multimodule", "Compose Multi-Module", "Clean Architecture mit :core und :feature"),
                    template("basic-activity", "Basic Activity", "Toolbar, FAB und Inhaltsbereich"),
                    template("kotlin-library", "Kotlin/JVM-Bibliothek", "Reines Kotlin ohne Android"),
                    template("flutter-app", "Flutter-App", "Dart mit Material 3", flutter = true),
                ),
            ),
            onEvent = {},
        )
    }

    @Composable
    private fun Agent() = com.codeforge.feature.agent.AgentScreen(
        state = com.codeforge.feature.agent.AgentUiState(
            rootPath = "/storage/emulated/0/CodeForgeMobileProjects/ComposeSamples",
            items = listOf(
                com.codeforge.feature.agent.AgentChatItem.User(1, "Füge dem HomeScreen eine Suchleiste hinzu, die die Liste filtert."),
                com.codeforge.feature.agent.AgentChatItem.ToolCall(2, "c1", "Datei gelesen: ui/HomeScreen.kt", com.codeforge.feature.agent.ToolCallStatus.OK),
                com.codeforge.feature.agent.AgentChatItem.ToolCall(3, "c2", "Datei geändert: ui/HomeScreen.kt (+18 −2)", com.codeforge.feature.agent.ToolCallStatus.OK),
                com.codeforge.feature.agent.AgentChatItem.Assistant(4, "Erledigt: `HomeScreen` hat jetzt ein `SearchBar` über der Liste. Der Suchtext liegt im `HomeViewModel` als `StateFlow`, gefiltert wird mit `derivedStateOf`."),
            ),
            todos = listOf(
                com.codeforge.feature.agent.AgentTodo("HomeScreen lesen", "done"),
                com.codeforge.feature.agent.AgentTodo("Suchleiste und Filter einbauen", "done"),
                com.codeforge.feature.agent.AgentTodo("Build prüfen", "in_progress"),
            ),
        ),
        onEvent = {},
    )

    @Test fun assetStudioLight() = shot("asset-studio", false) { AssetStudio() }

    @Test fun assetStudioDark() = shot("asset-studio", true) { AssetStudio() }

    @Composable
    private fun AssetStudio() = com.codeforge.feature.assetstudio.ui.AssetStudioScreen(
        state = com.codeforge.feature.assetstudio.AssetStudioUiState(name = "ic_launcher"),
        snackbar = androidx.compose.runtime.remember { androidx.compose.material3.SnackbarHostState() },
        onIntent = {},
        onBack = {},
        onPickImage = {},
        onPickXml = {},
    )
}
