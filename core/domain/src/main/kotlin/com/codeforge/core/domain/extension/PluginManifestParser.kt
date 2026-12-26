/**
 * Modul: :core:domain
 * @author Thomas Schmid
 */
package com.codeforge.core.domain.extension

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull

/** Parst und validiert `plugin.json` (v1 abwärtskompatibel, v2 mit `contributes`). Reines Kotlin, ohne Android-Abhängigkeit. */
object PluginManifestParser {

    private const val VALUE = "value"
    private const val TITLE = "title"

    private val LANGUAGE_CODE = Regex("[a-z]{2,3}(-[A-Z]{2})?")

    private val ID_REGEX = Regex("[A-Za-z0-9][A-Za-z0-9._-]*")
    private val ENV_KEY = Regex("[A-Z_][A-Z0-9_]{0,63}")
    private val CHOICE_ID = Regex("[a-z0-9][a-z0-9-]{0,31}")
    private const val OPTIONS = "options"
    private const val DEFAULT = "default"
    private const val LANGUAGE_ID = "languageId"
    private const val EXTENSIONS = "extensions"
    private const val TOOLCHAINS = "toolchains"
    private const val ENV = "env"
    private const val CHECK = "check"
    private const val REQUIRES = "requires"
    private const val LSP_SERVERS = "lspServers"
    private val SHA256 = Regex("[0-9a-f]{64}")
    private val TEMPLATE_LANGUAGES = setOf(
        ProjectTemplateContribution.LANGUAGE_KOTLIN, ProjectTemplateContribution.LANGUAGE_JAVA, ProjectTemplateContribution.LANGUAGE_DART
    )
    private val TEMPLATE_DSL = setOf(ProjectTemplateContribution.DSL_KTS, ProjectTemplateContribution.DSL_GROOVY)
    private val MIN_SDK_RANGE = 21..36
    private val CATEGORY_REGEX = Regex("[a-z0-9][a-z0-9-]*(/[a-z0-9][a-z0-9-]*){0,3}")
    private const val MAX_TAGS = 20
    private const val MAX_LICENSE = 64

    /** Parst und validiert ein Plugin-Manifest (JSON); Fehler werden als Failure geliefert. */
    fun parse(text: String): Result<PluginManifest> = runCatching {
        val root = Json.parseToJsonElement(text) as? JsonObject
            ?: throw IllegalArgumentException("plugin.json muss ein JSON-Objekt sein")

        val id = root.string("id") ?: throw IllegalArgumentException("plugin.json: 'id' fehlt")
        require(ID_REGEX.matches(id) && !id.contains("..")) { "Ungültige Plugin-ID: $id" }
        val name = root.string("name")?.takeIf { it.isNotBlank() }
            ?: throw IllegalArgumentException("plugin.json: 'name' fehlt")
        val version = root.string("version")?.takeIf { it.isNotBlank() }
            ?: throw IllegalArgumentException("plugin.json: 'version' fehlt")

        val apiVersion = (root["apiVersion"] as? JsonPrimitive)?.intOrNull ?: 1
        require(apiVersion in 1..PluginApiVersion.CURRENT) {
            "Plugin benötigt API-Version $apiVersion, diese App unterstützt bis ${PluginApiVersion.CURRENT}"
        }

        val permissions = root.stringList("permissions").toSet()
        val unknown = permissions - PluginPermissions.ALL
        require(unknown.isEmpty()) { "Unbekannte Berechtigungen: ${unknown.joinToString()}" }
        val tooNew = PluginPermissions.newerThan(permissions, apiVersion)
            .filter { (PluginPermissions.SINCE_API[it] ?: 2) >= PluginPermissions.STRICT_FROM_API }
        require(tooNew.isEmpty()) {
            "Berechtigung ${tooNew.joinToString()} braucht apiVersion ${PluginPermissions.STRICT_FROM_API} (Plugin: $apiVersion)"
        }

        val minHostVersion = root.string("minHostVersion").orEmpty()
        require(minHostVersion.isEmpty() || Regex("\\d+(\\.\\d+)*([-+][A-Za-z0-9.]+)?").matches(minHostVersion)) {
            "Ungültige minHostVersion: $minHostVersion"
        }
        val dependsOn = root.stringList("dependsOn")
        require(dependsOn.all { ID_REGEX.matches(it) && !it.contains("..") }) { "dependsOn enthält eine ungültige Plugin-ID" }
        require(id !in dependsOn) { "Ein Plugin kann nicht von sich selbst abhängen" }

        val activationEvents = root.stringList("activationEvents")
        activationEvents.forEach { e -> require(ActivationEvents.isValid(e)) { "Ungültiges Aktivierungsereignis: $e" } }
        val categories = root.stringList("categories").map { it.trim().trim('/') }.filter { it.isNotEmpty() }
        require(categories.all { CATEGORY_REGEX.matches(it) }) { "Ungültige Kategorie (erlaubt: a-z, 0-9, -, / als Trenner)" }
        val tags = root.stringList("tags").map { it.trim().lowercase() }.filter { it.isNotEmpty() }.distinct()
        require(tags.size <= MAX_TAGS && tags.all { it.length <= 30 }) { "Höchstens $MAX_TAGS Tags mit je bis zu 30 Zeichen" }

        val sandbox = (root["sandbox"] as? JsonPrimitive)?.booleanOrNull == true
        if (sandbox) {
            require(apiVersion >= 4) { "sandbox braucht apiVersion 4" }
            require(!root.string("entryPointClass").isNullOrBlank()) { "sandbox braucht entryPointClass" }
            require(permissions.all { it in SandboxPolicy.PERMISSIONS }) {
                "In der Sandbox sind nur diese Berechtigungen möglich: ${SandboxPolicy.PERMISSIONS.joinToString()}"
            }
            require(activationEvents.isEmpty() || activationEvents.all { !it.startsWith("onProject:") }) {
                "Sandbox-Plugins kennen kein Projekt (onProject nicht möglich)"
            }
        }

        val parsedContributes = parseContributes(root["contributes"] as? JsonObject)
        checkApi6(parsedContributes, apiVersion, permissions)
        require(parsedContributes.tools.isEmpty() || PluginPermissions.SHELL in permissions) {
            "contributes.tools benötigt die Berechtigung '${PluginPermissions.SHELL}'"
        }
        require((parsedContributes.agentTools.isEmpty() && parsedContributes.mcpServers.isEmpty()) ||
            (PluginPermissions.AGENT in permissions && PluginPermissions.SHELL in permissions)) {
            "contributes.agentTools/mcpServers benötigen die Berechtigungen '${PluginPermissions.AGENT}' und '${PluginPermissions.SHELL}'"
        }
        val hasSettings = (root["hasSettings"] as? JsonObject)?.let { SettingsLayoutParser.parse(it, parsedContributes) }
        require(hasSettings == null || apiVersion >= ToolchainRules.MIN_API) { "hasSettings braucht apiVersion ${ToolchainRules.MIN_API}" }
        PluginManifest(
            id = id,
            name = name,
            version = version,
            description = root.string("description").orEmpty(),
            publisher = root.string("publisher").orEmpty(),
            apiVersion = apiVersion,
            entryPointClass = root.string("entryPointClass")?.takeIf { it.isNotBlank() },
            permissions = permissions,
            minHostVersion = minHostVersion,
            dependsOn = dependsOn,
            activationEvents = activationEvents,
            categories = categories,
            tags = tags,
            sandbox = sandbox,
            contributes = parsedContributes,
            hasSettings = hasSettings,
            repository = root.string("repository").orEmpty().takeIf(PluginPackageFiles::isWebUrl).orEmpty(),
            homepage = root.string("homepage").orEmpty().takeIf(PluginPackageFiles::isWebUrl).orEmpty(),
            license = root.string("license").orEmpty().trim().take(MAX_LICENSE),
            icon = root.string("icon").orEmpty().takeIf(PluginPackageFiles::isIconPath).orEmpty(),
        )
    }

    private fun parseContributes(obj: JsonObject?): Contributes {
        if (obj == null) return Contributes()
        return Contributes(
            colorThemes = obj.objects("colorThemes").map {
                ColorThemeContribution(
                    id = it.req("id"),
                    label = it.req("label"),
                    isDark = when (it.string("uiTheme")?.lowercase()) {
                        "dark" -> true
                        "light" -> false
                        null -> (it["dark"] as? JsonPrimitive)?.booleanOrNull
                            ?: throw IllegalArgumentException("colorThemes: 'uiTheme' (dark|light) fehlt")
                        else -> throw IllegalArgumentException("colorThemes: 'uiTheme' muss dark oder light sein")
                    },
                    path = it.relPath("path")
                )
            },
            iconThemes = obj.objects("iconThemes").map {
                IconThemeContribution(it.req("id"), it.req("label"), it.relPath("path"))
            },
            terminalThemes = obj.objects("terminalThemes").map {
                TerminalThemeContribution(
                    id = it.req("id"),
                    label = it.req("label"),
                    isDark = it.string("uiTheme") != "light",
                    path = it.relPath("path")
                )
            },
            languagePacks = obj.objects("languagePacks").map {
                LanguagePackContribution(it.req("locale"), it.req("label"), it.relPath("path"))
            },
            grammars = obj.objects("grammars").map {
                GrammarContribution(it.req(LANGUAGE_ID), it.req("scopeName"), it.relPath("path"), it.stringList(EXTENSIONS))
            },
            snippets = obj.objects("snippets").map {
                SnippetContribution(it.req(LANGUAGE_ID), it.relPath("path"))
            },
            lspServers = obj.objects(LSP_SERVERS).map {
                val command = it.stringList("command")
                require(command.isNotEmpty()) { "lspServers: 'command' darf nicht leer sein" }
                val languages = it.stringList("languages")
                require(languages.isNotEmpty()) { "lspServers: 'languages' darf nicht leer sein" }
                LspServerContribution(
                    id = it.req("id"),
                    label = it.string("label") ?: it.req("id"),
                    languages = languages,
                    command = command,
                    installScript = it.string("installScript"),
                    env = it.stringMap(ENV).also { env ->
                        require(env.keys.all { k -> ENV_KEY.matches(k) }) { "lspServers: ungültiger Name in 'env'" }
                    },
                    rootMarkers = it.stringList("rootMarkers").also { markers ->
                        require(markers.all { m -> m.isNotBlank() && '/' !in m && ".." !in m }) {
                            "lspServers: 'rootMarkers' sind Dateinamen ohne Pfad"
                        }
                    },
                    toolchains = it.toolchainRefs(LSP_SERVERS),
                    whenSetting = it.settingCondition(LSP_SERVERS),
                    initializationOptions = it["initializationOptions"]?.let { o ->
                        require(o is JsonObject) { "lspServers: 'initializationOptions' muss ein Objekt sein" }
                        o.toString()
                    }
                )
            },
            extensionPack = obj.stringList("extensionPack"),
            provides = obj.stringList("provides").also { ids ->
                require(ids.all { id -> ID_REGEX.matches(id) }) { "provides: ungültige Plugin-ID" }
            }.distinct(),
            extensionPackChoices = obj.objects("extensionPackChoices").map(::parsePackChoice),
            features = obj.stringList("features").filter { it in AppFeature.ALL }.distinct(),
            commands = obj.objects("commands").map { parseCommand(it) },
            treeSitterGrammars = obj.objects("treeSitterGrammars").map { parseTreeSitterGrammar(it) },
            workbenchStyles = obj.objects("workbenchStyles").map(WorkbenchStyles::parse),
            views = obj.objects("views").map { parseViewPlacement(it) },
            toolchains = obj.objects(TOOLCHAINS).map { parseToolchain(it) }.also { list ->
                require(list.map { t -> t.id }.toSet().size == list.size) { "toolchains: doppelte ID" }
            },
            menus = parseMenus(obj["menus"] as? JsonObject),
            keybindings = obj.objects("keybindings").map {
                val key = it.req("key")
                require(!key.trim().endsWith("+") && com.codeforge.core.domain.editor.KeyChord.parse(key) != null) {
                    "keybindings: ungültige Taste '$key'"
                }
                com.codeforge.core.domain.extension.ide.KeybindingContribution(it.req("command"), key, it.whenClause())
            },
            formatters = obj.objects("formatters").map {
                val command = it.stringList("command")
                require(command.isNotEmpty()) { "formatters: 'command' darf nicht leer sein" }
                val extensions = it.stringList(EXTENSIONS).map { e -> e.removePrefix(".") }.filter { e -> e.isNotBlank() }
                val fileNames = it.stringList("fileNames").filter { n -> n.isNotBlank() }
                require(extensions.isNotEmpty() || fileNames.isNotEmpty()) { "formatters: 'extensions' oder 'fileNames' fehlt" }
                val timeout = (it["timeoutSeconds"] as? JsonPrimitive)?.intOrNull ?: 15
                require(timeout in 1..120) { "formatters: 'timeoutSeconds' muss 1..120 sein" }
                FormatterContribution(
                    id = it.req("id"),
                    label = it.string("label") ?: it.req("id"),
                    extensions = extensions,
                    fileNames = fileNames,
                    command = command,
                    timeoutSeconds = timeout,
                    toolchains = it.toolchainRefs("formatters")
                )
            },
            tools = obj.objects("tools").map {
                val command = it.stringList("command")
                require(command.isNotEmpty() && command.first().isNotBlank()) { "tools: 'command' darf nicht leer sein" }
                val timeout = (it["timeoutSeconds"] as? JsonPrimitive)?.intOrNull ?: 120
                require(timeout in 1..900) { "tools: 'timeoutSeconds' muss 1..900 sein" }
                val prompt = (it["prompt"] as? JsonObject)?.let { p ->
                    val options = (p[OPTIONS] as? JsonArray).orEmpty().map { o ->
                        val obj = o as? JsonObject ?: throw IllegalArgumentException("tools: 'options' erwartet Objekte {value,label}")
                        val value = obj.req("value")
                        require(value.isNotBlank() && value.none { c -> c.isWhitespace() }) { "tools: Option '$value' darf keine Leerzeichen enthalten" }
                        ToolOption(value, obj.string("label") ?: value)
                    }
                    require(options.map { o -> o.value }.toSet().size == options.size) { "tools: doppelte Option-Werte" }
                    ToolPrompt(
                        label = p.req("label"),
                        hint = p.string("hint").orEmpty(),
                        default = p.string(DEFAULT).orEmpty(),
                        options = options,
                        textLabel = p.string("textLabel").orEmpty(),
                        textHint = p.string("textHint").orEmpty()
                    )
                }
                ToolContribution(
                    id = it.req("id").also { id -> require(ID_REGEX.matches(id)) { "tools: ungültige ID '$id'" } },
                    label = it.string("label") ?: it.req("id"),
                    description = it.string("description").orEmpty(),
                    command = command,
                    prompt = prompt,
                    confirm = it.string("confirm")?.takeIf { c -> c.isNotBlank() },
                    timeoutSeconds = timeout,
                    toolchains = it.toolchainRefs("tools")
                )
            },
            agentTools = obj.objects("agentTools").map {
                val command = it.stringList("command")
                require(command.isNotEmpty() && command.first().isNotBlank()) { "agentTools: 'command' darf nicht leer sein" }
                val timeout = (it["timeoutSeconds"] as? JsonPrimitive)?.intOrNull ?: 60
                require(timeout in 1..600) { "agentTools: 'timeoutSeconds' muss 1..600 sein" }
                val id = it.req("id")
                require(Regex("[a-z0-9_]{1,40}").matches(id)) { "agentTools: ID '$id' muss aus a-z, 0-9, _ bestehen (max. 40)" }
                AgentToolContribution(
                    id = id,
                    description = it.req("description"),
                    command = command,
                    kind = when (it.string("kind")?.lowercase()) {
                        null, "execute" -> AgentToolKind.EXECUTE
                        "read" -> AgentToolKind.READ
                        else -> throw IllegalArgumentException("agentTools: 'kind' muss read oder execute sein")
                    },
                    inputDescription = it.string("inputDescription").orEmpty(),
                    timeoutSeconds = timeout
                )
            }.also { list -> require(list.map { t -> t.id }.toSet().size == list.size) { "agentTools: doppelte IDs" } },
            mcpServers = obj.objects("mcpServers").map {
                val url = it.string("url")?.takeIf { u -> u.isNotBlank() }
                val cmd = it.string("command")?.takeIf { c -> c.isNotBlank() }
                require((url == null) != (cmd == null)) { "mcpServers: genau eines von 'url' oder 'command' angeben" }
                val name = it.req("name")
                require(Regex("[A-Za-z0-9_-]{1,32}").matches(name)) { "mcpServers: ungültiger Name '$name'" }
                require(url == null || url.startsWith("https://") || url.startsWith("http://")) { "mcpServers: 'url' muss http(s) sein" }
                McpServerContribution(name = name, url = url, command = cmd, args = it.stringList("args"))
            }.also { list -> require(list.map { s -> s.name }.toSet().size == list.size) { "mcpServers: doppelte Namen" } },
            requires = obj.objects(REQUIRES).map { parseRequirement(it) },
            projectTemplates = obj.objects("projectTemplates").map { parseProjectTemplate(it) }
                .also { list -> require(list.map { t -> t.id }.toSet().size == list.size) { "projectTemplates: doppelte IDs" } },
            settings = (obj["settings"] as? JsonObject)?.let { parseSettings(it) }
        )
    }

    private fun parseTreeSitterGrammar(obj: JsonObject): TreeSitterGrammarContribution {
        val languageId = obj.req(LANGUAGE_ID)
        val name = obj.req("name")
        require(TreeSitterRules.NAME.matches(name)) { "treeSitterGrammars: ungültiger Name '$name' (a-z, 0-9, _)" }
        val extensions = obj.stringList(EXTENSIONS).map { it.removePrefix(".") }.filter { it.isNotBlank() }
        require(extensions.isNotEmpty()) { "treeSitterGrammars: '$languageId' braucht 'extensions'" }
        val libraries = obj.stringMap("libraries")
        require(libraries.isNotEmpty() && libraries.keys.all { it in TreeSitterRules.ABIS }) {
            "treeSitterGrammars: 'libraries' braucht ABIs aus ${TreeSitterRules.ABIS.joinToString()}"
        }
        require(libraries.values.all { p -> p.endsWith(".so") && !p.startsWith("/") && p.split('/', '\\').none { it == ".." } }) {
            "treeSitterGrammars: Bibliotheken sind relative .so-Pfade im Plugin"
        }
        return TreeSitterGrammarContribution(
            languageId = languageId,
            name = name,
            extensions = extensions,
            libraries = libraries,
            highlights = obj.relPath("highlights"),
            blocks = obj.string("blocks")?.let { obj.relPath("blocks") },
            locals = obj.string("locals")?.let { obj.relPath("locals") }
        )
    }

    private fun parseToolchain(obj: JsonObject): ToolchainContribution {
        val id = obj.req("id")
        require(ToolchainRules.ID.matches(id)) { "toolchains: ungültige ID '$id' (a-z, 0-9, . _ -)" }
        val path = obj.req("path")
        require(ToolchainRules.PATH_ROOTS.any { path.startsWith(it) } && ".." !in path) {
            "toolchains: 'path' von '$id' muss mit \${deps}/ oder \${pluginDir}/ beginnen und darf kein '..' enthalten"
        }
        val check = obj.string(CHECK)?.takeIf { it.isNotBlank() }
        require(check == null || (!check.startsWith("/") && ".." !in check)) { "toolchains: 'check' von '$id' muss relativ sein" }
        val env = obj.stringMap(ENV)
        require(env.keys.all { k -> ENV_KEY.matches(k) }) { "toolchains: ungültiger Name in 'env' von '$id'" }
        return ToolchainContribution(id = id, label = obj.string("label") ?: id, path = path, check = check, env = env)
    }

    // `"toolchains": ["jdk-21"]` in Sprachservern, Werkzeugen und Formatierern.
    private fun JsonObject.toolchainRefs(kind: String): List<String> = stringList(TOOLCHAINS).distinct().also { ids ->
        require(ids.all { ToolchainRules.ID.matches(it) }) { "$kind: ungültige ID in 'toolchains'" }
    }

    // API-6-Beiträge: Version und Berechtigungen (ältere Apps lehnen apiVersion 6 ab, statt halb zu laden).
    private fun checkApi6(parsedContributes: Contributes, apiVersion: Int, permissions: Set<String>) {
        val api6 = apiVersion >= ToolchainRules.MIN_API
        val runs = parsedContributes.commands.mapNotNull { it.run }
        require(runs.isEmpty() || api6) { "commands mit 'run' brauchen apiVersion ${ToolchainRules.MIN_API}" }
        val terminal = com.codeforge.core.domain.extension.ide.CommandRun.TERMINAL
        require(runs.none { it.command == terminal } || PluginPermissions.SHELL in permissions) {
            "commands: 'run' mit $terminal braucht die Berechtigung '${PluginPermissions.SHELL}'"
        }
        val nativeOk = api6 && PluginPermissions.NATIVE in permissions
        require(parsedContributes.treeSitterGrammars.isEmpty() || nativeOk) {
            "contributes.treeSitterGrammars braucht apiVersion ${TreeSitterRules.MIN_API} und die Berechtigung '${PluginPermissions.NATIVE}'"
        }
        val usesToolchains = parsedContributes.toolchains.isNotEmpty() || parsedContributes.usedToolchains.isNotEmpty()
        require(api6 || !usesToolchains) {
            "contributes.toolchains und \"toolchains\"-Verweise brauchen apiVersion ${ToolchainRules.MIN_API}"
        }
    }

    private fun parseCommand(obj: JsonObject): com.codeforge.core.domain.extension.ide.CommandContribution {
        val limits = com.codeforge.core.domain.extension.ide.CommandContribution
        val keywords = obj.stringList("keywords").map { it.trim().lowercase() }.filter { it.isNotEmpty() }.distinct()
        require(keywords.size <= limits.MAX_KEYWORDS && keywords.all { it.length <= limits.MAX_KEYWORD_LENGTH }) {
            "commands: höchstens ${limits.MAX_KEYWORDS} 'keywords' mit je bis zu ${limits.MAX_KEYWORD_LENGTH} Zeichen"
        }
        return com.codeforge.core.domain.extension.ide.CommandContribution(
            id = obj.req("id"),
            title = obj.req(TITLE),
            category = obj.string("category"),
            keywords = keywords,
            requiresActiveFile = (obj["requiresActiveFile"] as? JsonPrimitive)?.booleanOrNull == true,
            requiresSelection = (obj["requiresSelection"] as? JsonPrimitive)?.booleanOrNull == true,
            run = (obj["run"] as? JsonObject)?.let { r ->
                val target = r.req("command")
                require(target.startsWith(com.codeforge.core.domain.extension.ide.CommandRun.TARGET_PREFIX)) {
                    "commands: 'run.command' muss ein eingebauter Befehl (cfm.*) sein"
                }
                com.codeforge.core.domain.extension.ide.CommandRun(target, r.stringMap("args"))
            }
        )
    }

    private fun parseSettings(obj: JsonObject): PluginSettingsContribution {
        val items = obj.objects("items").map { parseSettingItem(it) }
        require(items.isNotEmpty() && items.size <= PluginSettingsRules.MAX_ITEMS) {
            "settings: 1 bis ${PluginSettingsRules.MAX_ITEMS} Einträge in 'items'"
        }
        require(items.map { it.key }.toSet().size == items.size) { "settings: doppelte Schlüssel" }
        val group = obj.string("group")?.let { g ->
            PluginSettingsGroup.fromId(g) ?: throw IllegalArgumentException(
                "settings: unbekannte Gruppe '$g' (${PluginSettingsGroup.entries.joinToString { it.id }})"
            )
        }
        val icon = obj.string("icon")?.also { i ->
            require(i in PluginSettingsIcons.ALL) { "settings: unbekanntes Symbol '$i' (${PluginSettingsIcons.ALL.joinToString()})" }
        }
        return PluginSettingsContribution(
            title = obj.string(TITLE),
            items = items,
            group = group,
            icon = icon,
            order = obj.int("order") ?: 0
        )
    }

    private fun parseSettingItem(obj: JsonObject): PluginSettingItem {
        val key = obj.req("key")
        require(PluginSettingsRules.KEY.matches(key)) { "settings: ungültiger Schlüssel '$key'" }
        val type = when (val t = obj.req("type")) {
            "text" -> PluginSettingType.TEXT
            "boolean" -> PluginSettingType.BOOLEAN
            "choice" -> PluginSettingType.CHOICE
            "number" -> PluginSettingType.NUMBER
            else -> throw IllegalArgumentException("settings: unbekannter Typ '$t' (text, boolean, choice, number)")
        }
        val options = obj.objects("options").map { o -> o.req(VALUE).let { v -> PluginSettingOption(v, o.string("label") ?: v) } }
        require(type != PluginSettingType.CHOICE || options.isNotEmpty()) { "settings: '$key' (choice) braucht 'options'" }
        val default = (obj["default"] as? JsonPrimitive)?.content
            ?: when (type) {
                PluginSettingType.BOOLEAN -> "false"
                PluginSettingType.CHOICE -> options.first().value
                PluginSettingType.NUMBER -> (obj.int("min") ?: 0).toString()
                PluginSettingType.TEXT -> ""
            }
        val item = PluginSettingItem(
            key = key,
            type = type,
            title = obj.string(TITLE) ?: key,
            description = obj.string("description").orEmpty(),
            default = default,
            options = options,
            min = obj.int("min"),
            max = obj.int("max"),
            required = type == PluginSettingType.TEXT && (obj["required"] as? JsonPrimitive)?.booleanOrNull == true,
            pattern = obj.string("pattern")?.takeIf { type == PluginSettingType.TEXT && it.isNotEmpty() },
            step = obj.int("step")?.takeIf { type == PluginSettingType.NUMBER },
            askOnInstall = type == PluginSettingType.CHOICE && (obj["askOnInstall"] as? JsonPrimitive)?.booleanOrNull == true
        )
        item.pattern?.let { p ->
            require(p.length <= PluginSettingsRules.MAX_PATTERN) { "settings: 'pattern' von '$key' ist zu lang" }
            require(runCatching { Regex(p) }.isSuccess) { "settings: 'pattern' von '$key' ist kein gültiger regulärer Ausdruck" }
            require(item.matchesPattern(default)) { "settings: Vorgabe von '$key' passt nicht zu 'pattern'" }
        }
        item.step?.let { st ->
            require(st > 0) { "settings: 'step' von '$key' muss größer als 0 sein" }
            require(item.min != null && item.max != null && st <= item.max - item.min) {
                "settings: 'step' von '$key' braucht 'min' und 'max' und darf nicht größer als der Bereich sein"
            }
        }
        require(item.normalize(default) == default) { "settings: Vorgabe von '$key' ist ungültig" }
        return item
    }

    private fun parseProjectTemplate(obj: JsonObject): ProjectTemplateContribution {
        val id = obj.req("id")
        require(ID_REGEX.matches(id)) { "projectTemplates: ungültige ID '$id'" }
        val languages = obj.stringList("languages").ifEmpty { listOf(ProjectTemplateContribution.LANGUAGE_KOTLIN) }
        require(languages.all { it in TEMPLATE_LANGUAGES }) { "projectTemplates: 'languages' erlaubt nur kotlin, java, dart" }
        require(ProjectTemplateContribution.LANGUAGE_DART !in languages || languages.toSet().size == 1) {
            "projectTemplates: 'dart' (Flutter) lässt sich nicht mit kotlin/java kombinieren"
        }
        val dsl = obj.stringList("gradleDsl").ifEmpty { listOf(ProjectTemplateContribution.DSL_KTS) }
        require(dsl.all { it in TEMPLATE_DSL }) { "projectTemplates: 'gradleDsl' erlaubt nur kts, groovy" }
        val minSdk = (obj["minSdk"] as? JsonPrimitive)?.intOrNull
        require(minSdk == null || minSdk in MIN_SDK_RANGE) { "projectTemplates: 'minSdk' außerhalb 21..36" }
        return ProjectTemplateContribution(
            id = id,
            label = obj.req("label"),
            description = obj.string("description").orEmpty(),
            path = obj.relPath("path"),
            languages = languages.distinct(),
            gradleDsl = dsl.distinct(),
            android = (obj["android"] as? JsonPrimitive)?.booleanOrNull ?: true,
            minSdk = minSdk,
            icon = if (obj.string("icon").isNullOrBlank()) null else obj.relPath("icon"),
            l10n = parseTemplateL10n(obj["l10n"] as? JsonObject),
            group = obj.string("group")?.takeIf { CHOICE_ID.matches(it) }
        )
    }

    private fun parseTemplateL10n(obj: JsonObject?): Map<String, ProjectTemplateContribution.TemplateText> =
        obj?.entries.orEmpty().mapNotNull { (lang, value) ->
            val text = value as? JsonObject ?: return@mapNotNull null
            require(LANGUAGE_CODE.matches(lang)) { "projectTemplates: ungültiger Sprachcode '$lang' in 'l10n'" }
            lang to ProjectTemplateContribution.TemplateText(text.string("label").orEmpty(), text.string("description").orEmpty())
        }.toMap()

    private fun parseRequirement(obj: JsonObject): RequirementContribution {
        val manager = RequirementManager.of(obj.req("manager"))
            ?: throw IllegalArgumentException("requires: 'manager' muss pkg, npm, pip oder download sein")
        val name = obj.req("name")
        require(RequirementPolicy.isValidName(name)) { "requires: ungültiger Paketname '$name'" }
        if (manager != RequirementManager.DOWNLOAD) {
            val check = obj.string(CHECK)?.takeIf { c -> c.isNotBlank() } ?: name.substringAfterLast('/')
            require(RequirementPolicy.isValidName(check)) { "requires: ungültiger 'check'-Name '$check'" }
            return RequirementContribution(manager, name, check, whenSetting = obj.settingCondition(REQUIRES))
        }
        require(!name.contains('/')) { "requires: Download-Name '$name' darf keinen '/' enthalten" }
        val url = obj.req("url")
        require(url.startsWith("https://")) { "requires: 'url' muss https sein" }
        val sha = obj.req("sha256").lowercase()
        require(SHA256.matches(sha)) { "requires: 'sha256' muss 64 Hex-Zeichen haben" }
        val archive = DownloadArchive.fromId(obj.req("archive"))
            ?: throw IllegalArgumentException("requires: 'archive' muss zip, tar.gz, tar.xz oder file sein")
        val arch = obj.string("arch")?.takeIf { it.isNotBlank() }
        require(arch == null || arch in RequirementPolicy.ARCHES) { "requires: 'arch' muss aarch64, x86_64, arm oder i686 sein" }
        val strip = (obj["stripTopDir"] as? JsonPrimitive)?.booleanOrNull ?: false
        require(!strip || archive != DownloadArchive.FILE) { "requires: 'stripTopDir' nur bei zip, tar.gz oder tar.xz" }
        return RequirementContribution(manager, name, obj.relPath(CHECK), url, sha, archive, arch, strip, obj.settingCondition(REQUIRES))
    }

    // `"whenSetting": "key=wert"` (API 6): nur aktiv, wenn die Einstellung des Plugins den Wert hat.
    private fun JsonObject.settingCondition(where: String): String? = string("whenSetting")?.trim()?.takeIf { it.isNotEmpty() }?.also {
        require(SettingCondition.parse(it) != null) { "$where: 'whenSetting' muss die Form \"schlüssel=wert\" haben" }
    }

    private fun JsonObject.stringMap(key: String): Map<String, String> =
        (this[key] as? JsonObject).orEmpty()
            .mapNotNull { (k, v) -> (v as? JsonPrimitive)?.takeIf { it.isString }?.contentOrNull?.let { k to it } }
            .toMap()

    private fun JsonObject.int(key: String): Int? = (this[key] as? JsonPrimitive)?.takeIf { !it.isString }?.intOrNull

    // contributes.menus: { "<ort>": [ { "command", "title"?, "when"? } ] }
    private fun parseMenus(obj: JsonObject?): List<com.codeforge.core.domain.extension.ide.MenuContribution> {
        if (obj == null) return emptyList()
        return obj.keys.flatMap { place ->
            require(place in com.codeforge.core.domain.extension.ide.MenuPlaces.ALL) { "menus: unbekannter Ort '$place'" }
            obj.objects(place).map {
                com.codeforge.core.domain.extension.ide.MenuContribution(place, it.req("command"), it.string(TITLE), it.whenClause())
            }
        }
    }

    // contributes.views: { "id", "container", "when"? }
    private fun parseViewPlacement(obj: JsonObject): ViewPlacement {
        val container = obj.string("container") ?: ViewContainers.TOOLS
        require(container in ViewContainers.ALL) { "views: unbekannter Ort '$container'" }
        return ViewPlacement(obj.req("id"), container, obj.whenClause())
    }

    private fun JsonObject.whenClause(): String? = string("when")?.also {
        require(com.codeforge.core.domain.extension.ide.WhenClause.isValid(it)) { "Ungültige when-Bedingung: $it" }
    }

    private fun JsonObject.string(key: String): String? = (this[key] as? JsonPrimitive)?.takeIf { it.isString }?.contentOrNull

    private fun JsonObject.req(key: String): String =
        string(key)?.takeIf { it.isNotBlank() } ?: throw IllegalArgumentException("Pflichtfeld '$key' fehlt")

    /** Relativer Pfad innerhalb des Plugin-Verzeichnisses: kein führender '/', kein '..'. */
    private fun JsonObject.relPath(key: String): String {
        val p = req(key)
        require(!p.startsWith("/") && !p.startsWith("\\") && p.split('/', '\\').none { it == ".." }) {
            "Ungültiger Pfad '$p' (nur relative Pfade innerhalb des Plugins erlaubt)"
        }
        return p
    }

    private fun parsePackChoice(o: JsonObject): ExtensionPackChoice {
        val id = o.req("id").also { require(CHOICE_ID.matches(it)) { "extensionPackChoices: ungültige ID '$it'" } }
        val options = o.stringList(OPTIONS).distinct()
        require(options.isNotEmpty() && options.all { ID_REGEX.matches(it) && ".." !in it }) {
            "extensionPackChoices '$id': 'options' braucht gültige Plugin-IDs"
        }
        val default = o.string(DEFAULT)
        require(default == null || default in options) { "extensionPackChoices '$id': 'default' fehlt in 'options'" }
        return ExtensionPackChoice(id, o.string("label") ?: id, options, default, (o["optional"] as? JsonPrimitive)?.booleanOrNull ?: false)
    }

    private fun JsonObject.stringList(key: String): List<String> =
        (this[key] as? JsonArray).orEmpty().mapNotNull { (it as? JsonPrimitive)?.takeIf { p -> p.isString }?.contentOrNull }

    private fun JsonObject.objects(key: String): List<JsonObject> =
        (this[key] as? JsonArray).orEmpty().mapNotNull { it as? JsonObject }

    private fun JsonArray?.orEmpty(): List<JsonElement> = this ?: emptyList()
}
