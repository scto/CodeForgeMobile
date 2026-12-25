// Modul: :feature:settings
package com.codeforge.feature.settings.lsp

import com.codeforge.core.domain.build.LocalGradle
import com.codeforge.core.domain.extension.mergeInto
import com.codeforge.core.domain.config.IdeConfig
import com.codeforge.core.domain.config.WorkspaceFolders
import com.codeforge.core.domain.config.IdeConfigRepository
import com.codeforge.core.domain.config.lspFor
import com.codeforge.core.domain.extension.ContributionRepository
import com.codeforge.core.domain.config.mergeJsonObjects
import com.codeforge.core.domain.extension.LspServerContribution
import com.codeforge.core.domain.extension.expandInitializationOptions
import com.codeforge.core.domain.extension.withSettings
import com.codeforge.core.domain.extension.RequirementPolicy
import com.codeforge.core.domain.extension.expand
import com.codeforge.core.domain.model.LspServerDefaults
import com.codeforge.core.domain.model.LspServerLaunch
import com.codeforge.core.domain.repository.LspServerResolver
import com.codeforge.core.domain.repository.LspSettingsRepository
import com.codeforge.libs.terminal_engine.TermuxEnvironment
import com.codeforge.core.domain.extension.ToolchainRules
import com.codeforge.core.domain.extension.resolveToolchains
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Ermittelt den Startbefehl eines Language-Servers aus den aktivierten Plugins (`contributes.lspServers`).
 * Die Einstellungen je Server (an/aus, JVM-Optionen) gelten über [LspServerDefaults.keyFor].
 */
@Singleton
class LspServerResolverImpl internal constructor(
    private val contributionRepository: ContributionRepository,
    private val lspSettings: LspSettingsRepository,
    private val home: String,
    private val depsDir: File,
    private val ideConfig: () -> IdeConfig = { IdeConfig() },
    private val localGradleHome: () -> File? = { null },
    // Ordner-Ebene (VS Code): Konfiguration für eine Datei; Projektwurzel für `folders` (Multi-Root).
    private val ideConfigFor: (String?) -> IdeConfig = { ideConfig() },
    private val projectRoot: () -> String? = { null },
    private val baseEnvironment: () -> Map<String, String>,
) : LspServerResolver {

    @Inject
    constructor(
        contributionRepository: ContributionRepository,
        lspSettings: LspSettingsRepository,
        configRepository: IdeConfigRepository,
    ) : this(
        contributionRepository,
        lspSettings,
        TermuxEnvironment.home,
        // Plugin-Downloads liegen für beide Umgebungen im Termux-Prefix (in Ubuntu unter demselben Pfad eingebunden).
        File(com.codeforge.shared.termux.TermuxConstants.TERMUX_PREFIX_DIR_PATH, RequirementPolicy.DEPS_SUBDIR),
        { configRepository.config.value },
        { LocalGradle.installedHome(File(TermuxEnvironment.prefix), File(TermuxEnvironment.gradleUserHome)) },
        ideConfigFor = { path -> configRepository.configFor(path) },
        projectRoot = { configRepository.workspaceFile()?.let { File(it).parentFile?.parent } },
        baseEnvironment = { TermuxEnvironment.environment(configRepository.config.value.extraPath) },
    )

    override suspend fun resolve(languageId: String): LspServerLaunch? {
        val wanted = languageId.lowercase()
        val candidates = contributionRepository.contributions.value.lspServers
            .filter { r -> r.item.languages.any { it.equals(wanted, ignoreCase = true) } }
        // Erster eingeschalteter Server, dessen Dateien vorhanden sind; abgeschaltete werden übersprungen.
        for (hit in candidates) {
            val key = LspServerDefaults.keyFor(hit.item.id)
            if (!isEnabled(key, hit.item.id, hit.pluginId)) continue
            launchOf(hit.item, hit.pluginDir, key, hit.pluginId)?.let { return it }
        }
        return null
    }

    /**
     * Hauptserver (erster eingeschalteter, startbarer Nicht-Zusatzserver, sonst der erste startbare) und alle
     * startbaren Server mit „Zusätzlich starten“.
     */
    override suspend fun resolveAll(languageId: String): List<LspServerLaunch> = resolveAll(languageId, null)

    override suspend fun resolveAll(languageId: String, filePath: String?): List<LspServerLaunch> {
        val cfg = ideConfigFor(filePath)
        val wanted = languageId.lowercase()
        val launches = contributionRepository.contributions.value.lspServers
            .filter { r -> r.item.languages.any { it.equals(wanted, ignoreCase = true) } }
            .mapNotNull { hit ->
                val key = LspServerDefaults.keyFor(hit.item.id)
                if (!isEnabled(key, hit.item.id, hit.pluginId, cfg)) null else launchOf(hit.item, hit.pluginDir, key, hit.pluginId, cfg)
            }
            .distinctBy { it.serverId }
        val primary = launches.firstOrNull { !it.alongside } ?: launches.firstOrNull() ?: return emptyList()
        return listOf(primary.copy(alongside = false)) + launches.filter { it.alongside && it !== primary }
    }

    // lsp.json/workspace.json ("enabled": false) schaltet ab; sonst die Einstellung der App.
    private suspend fun isEnabled(key: String, serverId: String, pluginId: String, cfg: IdeConfig = ideConfig()): Boolean =
        cfg.lspFor(serverId, pluginId)?.enabled ?: lspSettings.of(key).enabled

    // initializationOptions aus dem Manifest: Pfade und `${'$'}{setting:key}` ersetzt.
    private fun manifestInitOptions(server: LspServerContribution, pluginDir: String, pluginId: String): String? =
        server.expandInitializationOptions(pluginDir, home, depsDir.absolutePath)
            ?.let { contributionRepository.withSettings(pluginId, listOf(it)).single() }

    private suspend fun launchOf(
        server: LspServerContribution,
        pluginDir: String,
        key: String,
        pluginId: String,
        cfg: IdeConfig = ideConfig(),
    ): LspServerLaunch? {
        val jvmArgs = if (server.acceptsJvmOptions) lspSettings.jvmOptions(key)?.toArgs().orEmpty() else emptyList()
        val override = cfg.lspFor(server.id, pluginId)
        // lsp.json: Kommando ersetzen, Argumente anhängen, Umgebung ergänzen (Platzhalter wie im Manifest).
        val effective = server.copy(
            command = (override?.command ?: server.command) + override?.args.orEmpty(),
            env = server.env + override?.env.orEmpty(),
        )
        val (expandedCommand, expandedEnv) = effective.expand(pluginDir, home, depsDir.absolutePath, jvmArgs)
        // API 6: Toolchains (Feld `toolchains` und `${'$'}{toolchain:<id>}`); fehlt eine, ist der Server nicht startbar.
        val toolchains = contributionRepository.contributions.value.resolveToolchains(
            effective.toolchains + ToolchainRules.referencedIn(expandedCommand + expandedEnv.values),
            depsDir.absolutePath
        ) { File(it).exists() }
        val rawCommand = expandedCommand.map(toolchains::expand)
        val rawEnv = toolchains.mergeInto(expandedEnv.mapValues { (_, v) -> toolchains.expand(v) })
        // `${'$'}{setting:key}` aus der Einstellungsseite des Plugins bzw. settings.json → plugins.
        val command = contributionRepository.withSettings(pluginId, rawCommand)
            .let { c -> c.mapIndexed { i, arg -> if (i == 0) cfg.toolPaths[arg] ?: arg else arg } }
        val env = rawEnv.keys.zip(contributionRepository.withSettings(pluginId, rawEnv.values.toList())).toMap() + cfg.toolEnv
        // Absolute Pfade (Programm oder Downloads unter ${deps}) müssen existieren, sonst startet der Server nicht.
        val missing = command.withIndex().any { (i, arg) ->
            arg.startsWith("/") && (i == 0 || arg.startsWith(depsDir.absolutePath)) && !File(arg).exists()
        }
        if (command.isEmpty() || missing || !toolchains.isComplete) return null
        val base = baseEnvironment()
        // Optionen (…_OPTS/…_OPTIONS) werden an eigene Werte des Nutzers angehängt, PATH wird vorangestellt (z. B. zig
        // für zls); alles andere (z. B. JAVA_HOME des Plugins: JDT LS braucht JDK 21) ersetzt den Wert.
        val merged = base + env.filterValues { it.isNotBlank() }.mapValues { (k, v) ->
            when {
                k.endsWith("OPTS") || k.endsWith("OPTIONS") -> listOfNotNull(base[k], v).joinToString(" ")
                k == "PATH" -> listOfNotNull(v, base[k] ?: System.getenv("PATH")).joinToString(":")
                else -> v
            }
        }
        return LspServerLaunch(
            command = LspCommandPath.resolve(command, merged),
            env = merged,
            serverId = server.id,
            rootMarkers = server.rootMarkers,
            alongside = lspSettings.of(key).alongside,
            initializationOptions = mergeJsonObjects(manifestInitOptions(server, pluginDir, pluginId), override?.initializationOptions),
            settings = override?.settings,
            localGradleHome = localGradleHome()?.absolutePath,
            workspaceFolders = projectRoot()?.let { WorkspaceFolders.resolve(it, cfg.folders).map(File::getPath) }.orEmpty(),
        )
    }
}
