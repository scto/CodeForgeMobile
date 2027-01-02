/**
 * Modul: :app
 * @author Thomas Schmid
 */
package com.codeforge.app

import android.content.Intent
import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.codeforge.core.resources.R
import com.codeforge.core.resources.Res
import com.codeforge.feature.build.analyzer.ApkAnalyzerRoute
import com.codeforge.feature.dependencies.DependenciesRoute
import com.codeforge.feature.git.GitCloneRoute
import com.codeforge.feature.git.GitRoute
import com.codeforge.feature.hardcodedstrings.HardcodedStringsRoute
import com.codeforge.feature.assetstudio.ui.AssetStudioRoute
import com.codeforge.feature.layoutdesigner.LayoutDesignerRoute
import com.codeforge.feature.onboarding.OnboardingRoute
import com.codeforge.feature.projectsettings.ProjectSettingsEffect
import com.codeforge.feature.projectsettings.ProjectSettingsIntent
import com.codeforge.feature.projectsettings.ProjectSettingsScreen
import com.codeforge.feature.projectsettings.ProjectSettingsViewModel
import com.codeforge.feature.projectwizard.ProjectWizardRoute
import com.codeforge.feature.sdkmanager.SdkManagerRoute
import com.codeforge.feature.settings.AboutBastiRoute
import com.codeforge.feature.settings.AboutSettingsRoute
import com.codeforge.feature.settings.AiSettingsRoute
import com.codeforge.feature.settings.DebugSettingsRoute
import com.codeforge.feature.settings.EditorSettingsRoute
import com.codeforge.feature.settings.lsp.LspServersRoute
import com.codeforge.feature.settings.appearance.AppearanceRoute
import com.codeforge.feature.settings.store.StoreRoute
import com.codeforge.feature.settings.GitSettingsRoute
import com.codeforge.feature.settings.HelpRoute
import com.codeforge.feature.settings.SettingsHubRoute
import com.codeforge.feature.settings.TerminalSettingsRoute
import com.codeforge.feature.settings.snippets.SnippetSettingsRoute
import com.codeforge.feature.signing.SigningRoute
import com.codeforge.feature.terminal.TerminalRoute
import com.codeforge.feature.themebuilder.ThemeBuilderRoute
import com.codeforge.feature.welcome.WelcomeRoute

/** Routen der Navigation und ihre Hilfsfunktionen für Argumente. */
internal object Routes {
    const val ONBOARDING = "onboarding"
    const val WELCOME = "welcome"
    const val PROJECT_WIZARD = "project_wizard"
    const val IMPORT_PROJECT = "import_project"
    const val CLONE_PROJECT = "clone_project"
    const val SETTINGS = "settings"
    const val SETTINGS_THEME = "settings_theme"
    const val SETTINGS_EDITOR = "settings_editor"
    const val SETTINGS_SNIPPETS = "settings_snippets"
    const val SETTINGS_SIGNING = "settings_signing"
    const val SETTINGS_TERMINAL = "settings_terminal"
    const val SETTINGS_SDK_MANAGER = "settings_sdk_manager"
    const val SETTINGS_LSP = "settings_lsp"
    const val SETTINGS_FORMATTERS = "settings_formatters"
    const val SETTINGS_GIT = "settings_git"
    const val GITHUB = "github"
    const val SETTINGS_COMPOSE_PREVIEW = "settings_compose_preview"
    const val SETTINGS_DEBUG = "settings_debug"
    const val SETTINGS_SYSTEM_INFO = "settings_system_info"
    const val SETTINGS_CONFIG = "settings_config"
    const val SETTINGS_AI = "settings_ai"
    const val SETTINGS_PLUGIN_SECURITY = "settings_plugin_security"
    const val SETTINGS_HELP = "settings_help"
    const val SETTINGS_STORE = "settings_store"
    const val SETTINGS_PACKAGES = "settings_packages"
    const val SETTINGS_PACKAGE_SOURCES = "settings_package_sources"
    const val SETTINGS_PROJECTS_ROOT = "settings_projects_root"
    const val SETTINGS_BUILD_RUN = "settings_build_run"
    const val SETTINGS_OUTPUT_LOG = "settings_output_log"
    const val SETTINGS_ABOUT = "settings_about"
    const val SETTINGS_BASTI = "settings_basti"
    const val SETTINGS_COLOR_SCHEME = "settings_color_scheme"
    const val SETTINGS_CODE_STYLE = "settings_code_style"
    const val SETTINGS_KEYMAP = "settings_keymap"
    const val SETTINGS_SYMBOLS = "settings_symbols"
    const val SETTINGS_USE_WITH_CLAUDE = "settings_use_with_claude"
    const val SETTINGS_STORAGE = "settings_storage"
    const val SETTINGS_DATA_PRIVACY = "settings_data_privacy"
    const val SETTINGS_UPDATES = "settings_updates"
    const val DECLARED_PLUGIN_SETTINGS_PATTERN = "declared_plugin_settings/{pluginId}"
    const val SUITE_SETTINGS_PATTERN = "suite_settings/{pluginId}"

    const val TERMINAL = "terminal"
    const val TERMINAL_PATTERN = "terminal?initialCommand={initialCommand}"
    const val PROJECT_WORKSPACE_PATTERN = "workspace/{rootPath}"
    const val GIT_PATTERN = "git/{repoPath}"
    const val LAYOUT_DESIGNER_PATTERN = "layout_designer/{filePath}"
    const val ASSET_STUDIO_PATTERN = "asset_studio?rootPath={rootPath}&action={action}"
    const val APK_ANALYZER_PATTERN = "apk_analyzer?apkPath={apkPath}&comparePath={comparePath}"
    const val HARDCODED_STRINGS_PATTERN = "hardcoded_strings?targetPath={targetPath}&projectRoot={projectRoot}"
    const val DEPENDENCIES_PATTERN = "dependencies?rootPath={rootPath}"
    const val PROJECT_SETTINGS_PATTERN = "project_settings/{projectPath}"
    const val PROJECT_INFO_PATTERN = "project_info?rootPath={rootPath}"
    const val THEME_BUILDER_PATTERN = "theme_builder?rootPath={rootPath}"

    /** Route der Projekteinstellungen. */
    fun projectSettings(projectPath: String) = "project_settings/${Uri.encode(projectPath)}"
    /** Route des Arbeitsbereichs. */
    fun projectWorkspace(rootPath: String) = "workspace/${Uri.encode(rootPath)}"
    /** Route des Terminals mit Startbefehl. */
    fun terminalWith(command: String) = Res.string(R.string.app_terminal_initialcommand, Uri.encode(command))
    /** Route der Git-Ansicht. */
    fun git(repoPath: String) = "git/${Uri.encode(repoPath)}"
    /** Route des Layout-Designers. */
    fun layoutDesigner(filePath: String) = "layout_designer/${Uri.encode(filePath)}"
    /** Route des Asset-Studios. */
    fun assetStudio(rootPath: String, action: String = "STUDIO") = "asset_studio?rootPath=${Uri.encode(rootPath)}&action=$action"
    /** Route des Theme-Builders (leerer Pfad = ohne Projekt). */
    fun themeBuilder(rootPath: String = "") = "theme_builder?rootPath=${Uri.encode(rootPath)}"
    /** Route der Abhängigkeitsansicht. */
    fun dependencies(rootPath: String) = "dependencies?rootPath=${Uri.encode(rootPath)}"
    fun projectInfo(rootPath: String) = "project_info?rootPath=${Uri.encode(rootPath)}"
    /** Route der APK-Analyse (optional mit Vergleichs-APK). */
    fun apkAnalyzer(apkPath: String, comparePath: String? = null): String {
        val base = "apk_analyzer?apkPath=${Uri.encode(apkPath)}"
        return if (comparePath != null) "$base&comparePath=${Uri.encode(comparePath)}" else base
    }
    /** Route des Prüfers für fest eingebaute Texte. */
    fun hardcodedStrings(targetPath: String, projectRoot: String = targetPath): String {
        return "hardcoded_strings?targetPath=${Uri.encode(targetPath)}&projectRoot=${Uri.encode(projectRoot)}"
    }
}

/** Navigationsgraph der App. */
@Composable
fun CodeForgeNavHost(
    startOnboarding: Boolean,
    useCompactTerminal: Boolean = false
) {
    val navController = rememberNavController()
    val context = LocalContext.current
    val startDestination = if (startOnboarding) Routes.ONBOARDING else Routes.WELCOME
    val ideNavigation: IdeNavigationViewModel = androidx.hilt.navigation.compose.hiltViewModel()
    val pluginUi: PluginUiHostViewModel = androidx.hilt.navigation.compose.hiltViewModel()

    fun launchTermuxActivity(initialCommand: String? = null) {
        val intent = Intent(context, TermuxActivity::class.java).apply {
            if (!initialCommand.isNullOrBlank()) {
                putExtra(TermuxActivity.EXTRA_INITIAL_COMMAND, initialCommand)
            }
        }
        context.startActivity(intent)
    }

    fun navigateBackOrStart() {
        if (!navController.popBackStack()) {
            navController.navigate(startDestination) {
                popUpTo(navController.graph.id) { inclusive = true }
            }
        }
    }

    // Plugin-API 5 und Befehle `cfm.*`: Navigationswünsche ausführen (das Build-Panel öffnet der Arbeitsbereich selbst).
    IdeNavigationEffect(ideNavigation, navController, useCompactTerminal, ::launchTermuxActivity)

    NavHost(navController = navController, startDestination = startDestination) {
        composable(Routes.ONBOARDING) {
            OnboardingRoute(
                onFinished = {
                    // Die Werkzeuge sind bereits in der Einrichtung installiert (Warteschlange) – direkt zur Startseite.
                    navController.navigate(Routes.WELCOME) {
                        popUpTo(Routes.ONBOARDING) { inclusive = true }
                    }
                }
            )
        }
        composable(Routes.WELCOME) {
            WelcomeRoute(
                onNavigateToProjectWizard = { navController.navigate(Routes.PROJECT_WIZARD) },
                onNavigateToImportPicker = { navController.navigate(Routes.IMPORT_PROJECT) },
                onNavigateToCloneDialog = { navController.navigate(Routes.CLONE_PROJECT) },
                onNavigateToTerminal = {
                    if (useCompactTerminal) {
                        navController.navigate(Routes.TERMINAL)
                    } else {
                        launchTermuxActivity()
                    }
                },
                onNavigateToSettings = { navController.navigate(Routes.SETTINGS) },
                onOpenProject = { projectPath -> navController.navigate(Routes.projectWorkspace(projectPath)) },
                onOpenProjectSettings = { projectPath -> navController.navigate(Routes.projectSettings(projectPath)) }
            )
        }
        composable(Routes.PROJECT_WIZARD) {
            ProjectWizardRoute(
                onNavigateToEditor = { projectPath ->
                    navController.navigate(Routes.projectWorkspace(projectPath)) {
                        popUpTo(Routes.PROJECT_WIZARD) { inclusive = true }
                    }
                },
                onCancel = { navController.popBackStack() }
            )
        }
        composable(Routes.IMPORT_PROJECT) {
            ProjectImportRoute(
                onImported = { rootPath ->
                    navController.navigate(Routes.projectWorkspace(rootPath)) {
                        popUpTo(Routes.IMPORT_PROJECT) { inclusive = true }
                    }
                },
                onCancel = { navController.popBackStack() }
            )
        }
        composable(Routes.CLONE_PROJECT) {
            GitCloneRoute(
                onCloned = { rootPath ->
                    navController.navigate(Routes.projectWorkspace(rootPath)) {
                        popUpTo(Routes.CLONE_PROJECT) { inclusive = true }
                    }
                }
            )
        }
        pluginUiRoutes(pluginUi, onBack = { navigateBackOrStart() })
        composable(Routes.SETTINGS) {
            val pluginSettings by pluginUi.settingsEntries.collectAsState()
            val storeCategories by pluginUi.storeCategories.collectAsState()
            SettingsHubRoute(
                pluginSettings = pluginSettings.map {
                    com.codeforge.feature.settings.PluginSettingsLink(
                        it.pluginId, it.title, it.summary, it.group, it.icon, it.order, it.categories, it.tags, it.typeTitle,
                        author = it.author, version = it.version, builtAt = it.builtAt, iconPath = it.iconPath,
                    )
                },
                storeCategories = storeCategories,
                onOpenPluginSettings = { pluginId -> navController.navigate(pluginSettingsTarget(pluginSettings, pluginId)) },
                onBack = { navigateBackOrStart() },
                onNavigateToTheme = { navController.navigate(Routes.SETTINGS_THEME) },
                onNavigateToEditor = { navController.navigate(Routes.SETTINGS_EDITOR) },
                onNavigateToTerminal = { navController.navigate(Routes.SETTINGS_TERMINAL) },
                onNavigateToSdkManager = { navController.navigate(Routes.SETTINGS_SDK_MANAGER) },
                onNavigateToGit = { navController.navigate(Routes.SETTINGS_GIT) },
                onNavigateToSigning = { navController.navigate(Routes.SETTINGS_SIGNING) },
                onNavigateToDebug = { navController.navigate(Routes.SETTINGS_DEBUG) },
                onNavigateToConfig = { navController.navigate(Routes.SETTINGS_CONFIG) },
                onNavigateToAi = { navController.navigate(Routes.SETTINGS_AI) },
                onNavigateToPluginSecurity = { navController.navigate(Routes.SETTINGS_PLUGIN_SECURITY) },
                onNavigateToHelp = { navController.navigate(Routes.SETTINGS_HELP) },
                onNavigateToAbout = { navController.navigate(Routes.SETTINGS_ABOUT) },
                onNavigateToBasti = { navController.navigate(Routes.SETTINGS_BASTI) },
                onNavigateToStore = { navController.navigate(Routes.SETTINGS_STORE) },
                onNavigateToPackages = { navController.navigate(Routes.SETTINGS_PACKAGES) },
                onNavigateToProjectsRoot = { navController.navigate(Routes.SETTINGS_PROJECTS_ROOT) },
                onNavigateToBuildRun = { navController.navigate(Routes.SETTINGS_BUILD_RUN) },
                onNavigateToComposePreview = { navController.navigate(Routes.SETTINGS_COMPOSE_PREVIEW) },
                onNavigateToCodeStyle = { navController.navigate(Routes.SETTINGS_CODE_STYLE) },
                onNavigateToKeymap = { navController.navigate(Routes.SETTINGS_KEYMAP) },
                onNavigateToSymbols = { navController.navigate(Routes.SETTINGS_SYMBOLS) },
                onNavigateToSnippets = { navController.navigate(Routes.SETTINGS_SNIPPETS) },
                onNavigateToUseWithClaude = { navController.navigate(Routes.SETTINGS_USE_WITH_CLAUDE) },
                onNavigateToStorage = { navController.navigate(Routes.SETTINGS_STORAGE) },
                onNavigateToDataPrivacy = { navController.navigate(Routes.SETTINGS_DATA_PRIVACY) },
                onNavigateToUpdates = { navController.navigate(Routes.SETTINGS_UPDATES) }
            )
        }
        composable(
            route = Routes.DECLARED_PLUGIN_SETTINGS_PATTERN,
            arguments = listOf(navArgument("pluginId") { type = NavType.StringType }),
        ) { entry ->
            com.codeforge.feature.plugins.DeclaredPluginSettingsRoute(
                pluginId = entry.arguments?.getString("pluginId").orEmpty(),
                onBack = { navigateBackOrStart() },
            )
        }
        composable(
            route = Routes.SUITE_SETTINGS_PATTERN,
            arguments = listOf(navArgument(com.codeforge.feature.settings.suite.SuiteSettingsViewModel.PLUGIN_ID_ARG) { type = NavType.StringType }),
        ) {
            com.codeforge.feature.settings.suite.SuiteSettingsRoute(onBack = { navigateBackOrStart() })
        }
        composable(Routes.SETTINGS_UPDATES) {
            com.codeforge.feature.settings.update.UpdatesSettingsRoute(onBack = { navigateBackOrStart() })
        }
        composable(Routes.SETTINGS_USE_WITH_CLAUDE) {
            com.codeforge.feature.agent.UseWithClaudeRoute(onBack = { navigateBackOrStart() })
        }
        composable(Routes.SETTINGS_STORAGE) {
            com.codeforge.feature.settings.storage.StorageRoute(onBack = { navigateBackOrStart() })
        }
        composable(Routes.SETTINGS_DATA_PRIVACY) {
            com.codeforge.feature.settings.storage.DataPrivacyRoute(
                onBack = { navigateBackOrStart() },
                onOpenLogs = { navController.navigate(Routes.SETTINGS_DEBUG) },
                onOpenSystemInfo = { navController.navigate(Routes.SETTINGS_SYSTEM_INFO) },
                onOpenStorage = { navController.navigate(Routes.SETTINGS_STORAGE) }
            )
        }
        composable(Routes.SETTINGS_COLOR_SCHEME) {
            com.codeforge.feature.settings.editor.ColorSchemeSettingsRoute(
                onBack = { navigateBackOrStart() },
                onOpenStore = { navController.navigate(Routes.SETTINGS_STORE) }
            )
        }
        composable(Routes.SETTINGS_CODE_STYLE) {
            com.codeforge.feature.settings.editor.CodeStyleSettingsRoute(
                onBack = { navigateBackOrStart() },
                onNavigateToFormatters = { navController.navigate(Routes.SETTINGS_FORMATTERS) }
            )
        }
        composable(Routes.SETTINGS_KEYMAP) {
            com.codeforge.feature.settings.editor.KeymapSettingsRoute(onBack = { navigateBackOrStart() })
        }
        composable(Routes.SETTINGS_SYMBOLS) {
            com.codeforge.feature.settings.editor.SymbolBarSettingsRoute(onBack = { navigateBackOrStart() })
        }
        composable(Routes.SETTINGS_THEME) {
            AppearanceRoute(
                onBack = { navigateBackOrStart() },
                onOpenStore = { navController.navigate(Routes.SETTINGS_STORE) },
                onOpenThemeBuilder = { navController.navigate(Routes.themeBuilder()) },
            )
        }
        composable(
            route = Routes.THEME_BUILDER_PATTERN,
            arguments = listOf(navArgument("rootPath") { type = NavType.StringType; defaultValue = "" }),
        ) {
            ThemeBuilderRoute(onBack = { navController.popBackStack() })
        }
        composable(Routes.SETTINGS_EDITOR) {
            val pluginSettings by pluginUi.settingsEntries.collectAsState()
            EditorSettingsRoute(
                onBack = { navigateBackOrStart() },
                onNavigateToLsp = { navController.navigate(Routes.SETTINGS_LSP) },
                onNavigateToColorScheme = { navController.navigate(Routes.SETTINGS_COLOR_SCHEME) },
                languageSettings = pluginSettings.filter { it.group == com.codeforge.feature.settings.LANGUAGES_GROUP }.map {
                    com.codeforge.feature.settings.PluginSettingsLink(it.pluginId, it.title, it.summary, it.group, it.icon, it.order)
                },
                onOpenPluginSettings = { pluginId -> navController.navigate(pluginSettingsTarget(pluginSettings, pluginId)) }
            )
        }
        composable(Routes.SETTINGS_SNIPPETS) {
            SnippetSettingsRoute(
                onBack = { navigateBackOrStart() }
            )
        }
        composable(Routes.SETTINGS_SIGNING) {
            SigningRoute(
                onNavigateBack = { navigateBackOrStart() }
            )
        }
        composable(Routes.SETTINGS_STORE) {
            StoreRoute(onBack = { navigateBackOrStart() })
        }
        composable(Routes.SETTINGS_BUILD_RUN) {
            com.codeforge.feature.settings.buildrun.BuildRunRoute(
                onBack = { navigateBackOrStart() },
                onOpenOutputLog = { navController.navigate(Routes.SETTINGS_OUTPUT_LOG) },
            )
        }
        composable(Routes.SETTINGS_OUTPUT_LOG) {
            com.codeforge.feature.settings.outputlog.OutputLogRoute(onBack = { navigateBackOrStart() })
        }
        composable(Routes.SETTINGS_PROJECTS_ROOT) {
            com.codeforge.feature.settings.projectsroot.ProjectsRootRoute(onBack = { navigateBackOrStart() })
        }
        composable(Routes.SETTINGS_PACKAGES) {
            com.codeforge.feature.settings.packages.PackageManagerRoute(
                onBack = { navigateBackOrStart() },
                onOpenSources = { navController.navigate(Routes.SETTINGS_PACKAGE_SOURCES) },
            )
        }
        composable(Routes.SETTINGS_PACKAGE_SOURCES) {
            com.codeforge.feature.settings.packages.AptSourcesRoute(onBack = { navigateBackOrStart() })
        }
        composable(Routes.SETTINGS_HELP) {
            HelpRoute(onBack = { navigateBackOrStart() })
        }
        composable(Routes.SETTINGS_ABOUT) {
            AboutSettingsRoute(
                onBack = { navigateBackOrStart() },
                onOpenBasti = { navController.navigate(Routes.SETTINGS_BASTI) }
            )
        }
        composable(Routes.SETTINGS_BASTI) {
            AboutBastiRoute(onBack = { navigateBackOrStart() })
        }
        composable(Routes.SETTINGS_PLUGIN_SECURITY) {
            com.codeforge.feature.settings.pluginsecurity.PluginSecurityRoute(onBack = { navigateBackOrStart() })
        }
        composable(Routes.SETTINGS_AI) {
            AiSettingsRoute(onBack = { navigateBackOrStart() })
        }
        composable(Routes.SETTINGS_DEBUG) {
            DebugSettingsRoute(
                onBack = { navigateBackOrStart() },
                onOpenSystemInfo = { navController.navigate(Routes.SETTINGS_SYSTEM_INFO) }
            )
        }
        composable(Routes.SETTINGS_CONFIG) {
            com.codeforge.feature.settings.config.ConfigEditorRoute(onBack = { navigateBackOrStart() })
        }
        composable(Routes.SETTINGS_SYSTEM_INFO) {
            com.codeforge.feature.settings.diagnostics.SystemInfoRoute(onBack = { navigateBackOrStart() })
        }
        composable(Routes.SETTINGS_TERMINAL) {
            TerminalSettingsRoute(
                onBack = { navigateBackOrStart() }
            )
        }
        composable(Routes.SETTINGS_SDK_MANAGER) {
            SdkManagerRoute(
                onBack = { navigateBackOrStart() }
            )
        }
        composable(Routes.SETTINGS_COMPOSE_PREVIEW) {
            com.codeforge.feature.settings.ComposePreviewSettingsRoute(onBack = { navigateBackOrStart() })
        }
        composable(Routes.SETTINGS_GIT) {
            GitSettingsRoute(
                onBack = { navigateBackOrStart() },
                onOpenGitHub = { navController.navigate(Routes.GITHUB) },
            )
        }
        composable(Routes.GITHUB) {
            com.codeforge.feature.git.github.GitHubManagerRoute(
                onBack = { navigateBackOrStart() },
                onOpenVersionControl = { navigateBackOrStart() },
            )
        }
        composable(Routes.SETTINGS_FORMATTERS) {
            com.codeforge.feature.settings.tools.FormattersRoute(onBack = { navigateBackOrStart() })
        }
        composable(Routes.SETTINGS_LSP) {
            // Liste der installierten Sprachserver (Editor → Sprachserver verwalten); Neues kommt aus dem Store.
            LspServersRoute(
                onBack = { navigateBackOrStart() },
                onOpenStore = { navController.navigate(Routes.SETTINGS_STORE) },
                onOpenSuite = { navController.navigate(suiteSettingsRoute(it)) }
            )
        }
        composable(
            route = Routes.TERMINAL_PATTERN,
            arguments = listOf(
                navArgument("initialCommand") {
                    type = NavType.StringType
                    nullable = true
                    defaultValue = null
                }
            )
        ) { backStackEntry ->
            val initialCommand = backStackEntry.arguments?.getString("initialCommand")
            if (useCompactTerminal) {
                TerminalRoute(
                    onOpenFullTermuxUi = { launchTermuxActivity(initialCommand) }
                )
            } else {
                LaunchedEffect(initialCommand) {
                    launchTermuxActivity(initialCommand)
                    navController.popBackStack()
                }
            }
        }
        composable(
            route = Routes.GIT_PATTERN,
            arguments = listOf(navArgument("repoPath") { type = NavType.StringType })
        ) { backStackEntry ->
            val repoPath = backStackEntry.arguments?.getString("repoPath").orEmpty()
            GitRoute(
                repoPath = repoPath,
                onBack = { navController.popBackStack() },
                onOpenSettings = { navController.navigate(Routes.SETTINGS_GIT) }
            )
        }
        composable(
            route = Routes.LAYOUT_DESIGNER_PATTERN,
            arguments = listOf(navArgument("filePath") { type = NavType.StringType })
        ) { backStackEntry ->
            val filePath = backStackEntry.arguments?.getString("filePath").orEmpty()
            LayoutDesignerRoute(
                filePath = filePath,
                onBack = { navController.popBackStack() }
            )
        }
        composable(
            route = Routes.ASSET_STUDIO_PATTERN,
            arguments = listOf(
                navArgument("rootPath") { type = NavType.StringType; defaultValue = "" },
                navArgument("action") { type = NavType.StringType; defaultValue = "STUDIO" }
            )
        ) {
            AssetStudioRoute(onBack = { navController.popBackStack() })
        }
        composable(
            route = Routes.PROJECT_WORKSPACE_PATTERN,
            arguments = listOf(navArgument("rootPath") { type = NavType.StringType })
        ) { backStackEntry ->
            val rootPath = backStackEntry.arguments?.getString("rootPath").orEmpty()
            ProjectWorkspaceRoute(
                rootPath = rootPath,
                onNavigate = { route ->
                    if (route == Routes.WELCOME) {
                        // Projekt schließen = zur vorhandenen Startseite zurückkehren, nicht eine zweite darüberlegen
                        // (sonst führt Zurück wieder ins Projekt).
                        if (!navController.popBackStack(Routes.WELCOME, inclusive = false)) {
                            navController.navigate(Routes.WELCOME) {
                                popUpTo(navController.graph.id) { inclusive = true }
                            }
                        }
                    } else {
                        navController.navigate(route)
                    }
                },
                onOpenGitSettings = { navController.navigate(Routes.SETTINGS_GIT) }
            )
        }
        composable(
            route = Routes.APK_ANALYZER_PATTERN,
            arguments = listOf(
                navArgument("apkPath") {
                    type = NavType.StringType
                    nullable = true
                    defaultValue = null
                },
                navArgument("comparePath") {
                    type = NavType.StringType
                    nullable = true
                    defaultValue = null
                }
            )
        ) { backStackEntry ->
            val apkPath = backStackEntry.arguments?.getString("apkPath")
            val comparePath = backStackEntry.arguments?.getString("comparePath")
            ApkAnalyzerRoute(
                initialApkPath = apkPath,
                compareApkPath = comparePath,
                onNavigateBack = { navController.popBackStack() }
            )
        }
        composable(
            route = Routes.HARDCODED_STRINGS_PATTERN,
            arguments = listOf(
                navArgument("targetPath") { type = NavType.StringType },
                navArgument("projectRoot") { type = NavType.StringType }
            )
        ) { backStackEntry ->
            val targetPath = backStackEntry.arguments?.getString("targetPath").orEmpty()
            val projectRoot = backStackEntry.arguments?.getString("projectRoot").orEmpty()
            HardcodedStringsRoute(
                targetPath = targetPath,
                projectRoot = projectRoot,
                onNavigateBack = { navController.popBackStack() },
                onOpenEditorAt = { _, _, _ ->
                    navController.popBackStack()
                }
            )
        }
        composable(
            route = Routes.DEPENDENCIES_PATTERN,
            arguments = listOf(
                navArgument("rootPath") { type = NavType.StringType }
            )
        ) { backStackEntry ->
            val rootPath = backStackEntry.arguments?.getString("rootPath").orEmpty()
            DependenciesRoute(
                projectRoot = rootPath,
                onNavigateBack = { navController.popBackStack() },
                onShowInCatalog = {
                    navController.popBackStack()
                }
            )
        }
        composable(
            route = Routes.PROJECT_INFO_PATTERN,
            arguments = listOf(navArgument("rootPath") { type = NavType.StringType; defaultValue = "" })
        ) {
            com.codeforge.feature.projectsettings.projectinfo.ProjectInfoRoute(onBack = { navController.popBackStack() })
        }
        composable(
            route = Routes.PROJECT_SETTINGS_PATTERN,
            arguments = listOf(
                navArgument("projectPath") { type = NavType.StringType }
            )
        ) { backStackEntry ->
            val projectPath = backStackEntry.arguments?.getString("projectPath").orEmpty()
            val vm: ProjectSettingsViewModel = hiltViewModel()
            LaunchedEffect(projectPath) {
                vm.handleIntent(ProjectSettingsIntent.Load(projectPath))
            }
            val uiState by vm.uiState.collectAsState()
            LaunchedEffect(vm) {
                vm.effects.collect { effect ->
                    when (effect) {
                        is ProjectSettingsEffect.NavigateToSigning -> {
                            navController.navigate(Routes.SETTINGS_SIGNING)
                        }
                        is ProjectSettingsEffect.ShowMessage -> {}
                    }
                }
            }
            ProjectSettingsScreen(
                state = uiState,
                onIntent = vm::handleIntent,
                onNavigateBack = { navigateBackOrStart() }
            )
        }
    }
}

/** Route der Einstellungen eines Plugins aus `contributes.settings`. */
internal fun declaredPluginSettingsRoute(pluginId: String) = "declared_plugin_settings/" + android.net.Uri.encode(pluginId)

// Ziel der Einstellungen eines Plugins: Suite-Seite, eigene Plugin-Seite oder deklarierte Seite.
private fun pluginSettingsTarget(entries: List<PluginSettingsEntry>, pluginId: String): String {
    val entry = entries.firstOrNull { it.pluginId == pluginId }
    return when {
        entry?.isSuite == true -> suiteSettingsRoute(pluginId)
        entry?.hasPage == true -> PluginRoutes.settings(pluginId)
        else -> declaredPluginSettingsRoute(pluginId)
    }
}

internal fun suiteSettingsRoute(pluginId: String) = "suite_settings/" + android.net.Uri.encode(pluginId)
