/**
 * Modul: :core:domain
 * @author Thomas Schmid
 */
package com.codeforge.core.domain.extension

/**
 * Versionen des Manifest-/SDK-Vertrags. v1 = nur id/name/version/entryPointClass, v2 = + contributes/permissions,
 * v3 = Editor/UI/Run, v4 = Projekt-/Build-Dienst, Plugin-Dienste, Vorschauen, Aktivierungsereignisse, Katalogangaben,
 * v5 = IDE-Zugriff (`PluginContext.ide()`: Befehle, Ereignisbus, App-Einstellungen, Editor, Dateien, Git, Navigation,
 * Statusleiste) und Compose-Oberflächen (`:libs:plugin-ui-api`: Werkzeugfenster, Bildschirme, Einstellungsseiten),
 * v6 = UI3-Bausteine, v7 = Zeilenhinweise, v8 = Textfärbung (TextDecorationProvider) und Projekt öffnen,
 * v9 = Git-Zugangsdaten der App (`IdeGitApi.accessToken`, Berechtigung `git.credentials`),
 * v10 = Orte und `when` für Seitenleisten-Ansichten (`contributes.views`, siehe [ViewPlacement]),
 * v11 = KI der App (`IdeApi.ai`: Text erzeugen mit dem eingestellten Anbieter, Berechtigung `ai`).
 */
object PluginApiVersion {
    /** Aktuelle Version des Plugin-API-Vertrags. */
    const val CURRENT: Int = 11

    /**
     * Kleinste API-Version für Code-Plugins. API 1 (`shell` und `lsp` ohne Berechtigung im Manifest) wurde in 3.3
     * abgekündigt und ist seit [API1_REMOVED_IN] entfernt: Installation wird abgelehnt, installierte werden nicht geladen.
     * Deklarative Plugins betrifft das nicht (für sie macht die Version keinen Unterschied).
     */
    const val MIN_CODE_API: Int = 2

    /** App-Version, seit der Code-Plugins mit API 1 nicht mehr geladen werden. */
    const val API1_REMOVED_IN: String = "3.4.0"

    /** Ob ein Code-Plugin eine nicht mehr unterstützte API-Version (1) hat. */
    fun isUnsupported(apiVersion: Int, entryPointClass: String?): Boolean =
        !entryPointClass.isNullOrBlank() && apiVersion < MIN_CODE_API
}

/** Berechtigungen, die ein Code-Plugin im Manifest anfordern muss (rein deklarative Plugins brauchen keine). */
object PluginPermissions {
    /** Befehle registrieren. */
    const val COMMANDS = "commands"
    /** Menüeinträge beisteuern. */
    const val MENUS = "menus"
    /** Dateiereignisse empfangen. */
    const val FILE_EVENTS = "file-events"
    /** Git-Ereignisse empfangen. */
    const val GIT_EVENTS = "git-events"
    /** Shell-Befehle ausführen. */
    const val SHELL = "shell"
    /** Auf Language-Server zugreifen. */
    const val LSP = "lsp"
    /** Werkzeuge und MCP-Server für den KI-Agenten beisteuern (zusätzlich zu [SHELL], da sie Programme starten). */
    const val AGENT = "agent"
    /** Seit API 3: Inhalt der aktiven Datei lesen und ändern (Editor-Aktionen, Schnellkorrekturen). */
    const val EDITOR = "editor"
    /** Seit API 3: Build-Ereignisse (gestartet, beendet). */
    const val BUILD_EVENTS = "build-events"
    /** Seit API 3: Projekt-Ereignisse (geöffnet, geschlossen). */
    const val PROJECT_EVENTS = "project-events"
    /** Seit API 3: eigene Oberflächen (Compose) – läuft mit allen Rechten der App, nur von vertrauenswürdigen Quellen. */
    const val UI = "ui"
    /** Seit API 3: Ausführen- und Test-Einträge beisteuern. */
    const val RUN = "run"
    /** Seit API 3: Systembenachrichtigungen zeigen. */
    const val NOTIFICATIONS = "notifications"
    /** Seit API 4: Projektmodell lesen (Module, Build-Ergebnisse eines Moduls). */
    const val PROJECT = "project"
    /** Seit API 4: Gradle-Aufgaben ausführen. */
    const val BUILD = "build"
    /**
     * Seit API 4: Netzwerkzugriff. Nur eine Angabe für den Nutzer (Code-Plugins laufen im App-Prozess und können
     * technisch ohnehin ins Netz); der Store und die Plugin-Ansicht zeigen sie an.
     */
    const val NETWORK = "network"
    /** Seit API 6: native Bibliotheken im App-Prozess laden (Tree-sitter-Grammatiken); nur Sideload. */
    const val NATIVE = "native"
    /** Seit API 5: Befehle der IDE und anderer Plugins auflisten und ausführen. */
    const val COMMANDS_EXECUTE = "commands.execute"
    /** Seit API 5: Ereignisbus abonnieren und eigene Ereignisse veröffentlichen. */
    const val EVENTS = "events"
    /** Seit API 5: App-Einstellungen lesen. */
    const val SETTINGS_READ = "settings.read"
    /** Seit API 5: App-Einstellungen ändern. */
    const val SETTINGS_WRITE = "settings.write"
    /** Seit API 5: Projektdateien lesen. */
    const val FILES_READ = "files.read"
    /** Seit API 5: Projektdateien anlegen, ändern, umbenennen, löschen. */
    const val FILES_WRITE = "files.write"
    /** Seit API 5: Git-Status, Diff und Branches lesen. */
    const val GIT_READ = "git.read"
    /** Seit API 5: stagen, committen, Branch wechseln. */
    const val GIT_WRITE = "git.write"
    /** Seit API 9: Zugangs-Token der App für Git-Hosts (z. B. github.com) lesen – nur für Plugins, die die API des Hosts nutzen. */
    const val GIT_CREDENTIALS = "git.credentials"
    /** Seit API 11: Text mit dem in der App eingestellten KI-Anbieter erzeugen (zählt aufs Tageslimit). */
    const val AI = "ai"

    /** Menge aller bekannten Berechtigungen. */
    val ALL: Set<String> = setOf(
        COMMANDS, MENUS, FILE_EVENTS, GIT_EVENTS, SHELL, LSP, AGENT, EDITOR, BUILD_EVENTS, PROJECT_EVENTS, UI, RUN,
        NOTIFICATIONS, PROJECT, BUILD, NETWORK, COMMANDS_EXECUTE, EVENTS, SETTINGS_READ, SETTINGS_WRITE, FILES_READ,
        FILES_WRITE, GIT_READ, GIT_WRITE, GIT_CREDENTIALS, NATIVE, AI
    )

    /** API-Stufe, ab der eine Berechtigung existiert (nicht genannte: seit API 2). */
    val SINCE_API: Map<String, Int> = mapOf(
        EDITOR to 3, BUILD_EVENTS to 3, PROJECT_EVENTS to 3, UI to 3, RUN to 3, NOTIFICATIONS to 3,
        PROJECT to 4, BUILD to 4, NETWORK to 4,
        COMMANDS_EXECUTE to 5, EVENTS to 5, SETTINGS_READ to 5, SETTINGS_WRITE to 5, FILES_READ to 5,
        FILES_WRITE to 5, GIT_READ to 5, GIT_WRITE to 5,
        NATIVE to 6,
        GIT_CREDENTIALS to 9,
        AI to 11,
    )

    /**
     * Ab dieser Stufe lehnt der Parser Berechtigungen ab, die neuer sind als die `apiVersion` des Plugins. Ältere
     * Plugins mit zu niedriger Angabe laufen weiter wie bisher (Kompatibilität); eigene Plugins prüft ein Test streng.
     */
    const val STRICT_FROM_API: Int = 9

    /** Berechtigungen aus [permissions], die eine höhere API-Stufe als [apiVersion] brauchen. */
    fun newerThan(permissions: Set<String>, apiVersion: Int): Set<String> =
        permissions.filterTo(sortedSetOf()) { (SINCE_API[it] ?: 2) > apiVersion }
}

/**
 * Manifest eines Plugins (`plugin.json`): Identität, Version, API-Version, optionaler Einstiegspunkt, Berechtigungen und Contributions.
 */
data class PluginManifest(
    val id: String,
    val name: String,
    val version: String,
    val description: String = "",
    val publisher: String = "",
    val apiVersion: Int = 1,
    val entryPointClass: String? = null,
    val permissions: Set<String> = emptySet(),
    /** Mindestversion der App (`versionName`); leer = keine Einschränkung. */
    val minHostVersion: String = "",
    /** IDs von Plugins, die installiert und aktiviert sein müssen. */
    val dependsOn: List<String> = emptyList(),
    /** Seit API 4: wann der Code geladen wird (leer = beim Start); siehe [ActivationEvents]. */
    val activationEvents: List<String> = emptyList(),
    /** Seit API 4: Store-Kategorien als Pfade, z. B. `languages/jvm/kotlin` (siehe Store-Doku). */
    val categories: List<String> = emptyList(),
    /** Seit API 4: Schlagwörter für Suche und Filter im Store. */
    val tags: List<String> = emptyList(),
    /**
     * Seit API 4: Code läuft in der Sandbox (eigener, isolierter Prozess ohne Berechtigungen, Dateien und Netz).
     * Erlaubt nur reine Editor-Beiträge (Berechtigung `editor`); dafür auch aus dem Store installierbar.
     */
    val sandbox: Boolean = false,
    val contributes: Contributes = Contributes(),
    /** Seit API 6: Aufbau des Einstellungsbildschirms, den die App für das Plugin baut (`hasSettings`). */
    val hasSettings: SettingsLayout? = null,
    /** Quellcode-Repository (HTTPS, z. B. GitHub); leer = nicht angegeben. */
    val repository: String = "",
    /** Webseite des Erstellers (HTTPS); leer = nicht angegeben. */
    val homepage: String = "",
    /** Lizenz als SPDX-Kennung, z. B. `MIT`; der Volltext liegt als `LICENSE` im Paket. */
    val license: String = "",
    /** Pfad eines Icons im Paket (PNG, WebP oder JPEG, quadratisch); leer = Symbol nach Plugin-Art. */
    val icon: String = "",
) {
    /** true, wenn das Plugin keinen ausführbaren Code mitbringt (im Store erlaubt). */
    val isDeclarativeOnly: Boolean get() = entryPointClass == null
}

/**
 * Auswahlgruppe eines Bundles (`contributes.extensionPackChoices`), z. B. „Java-Sprachserver: JDT LS oder
 * java-language-server“. Der Store fragt vor der Installation; ohne Auswahl gilt [default].
 * Eine optionale Gruppe mit einer Option erscheint als Kontrollkästchen.
 */
data class ExtensionPackChoice(
    /** Schlüssel der Gruppe (a-z, 0-9, -). */
    val id: String,
    /** Überschrift der Gruppe. */
    val label: String,
    /** Plugin-IDs, aus denen gewählt wird. */
    val options: List<String>,
    /** Vorauswahl (eine der [options]) oder `null` = keine. */
    val default: String? = null,
    /** Ob die Gruppe abgewählt werden darf (keine Installation). */
    val optional: Boolean = false,
)

/** Beiträge eines Plugins zur IDE (Themes, Sprachpakete, Grammatiken, Snippets, LSP-Server, Formatter, Werkzeuge, Voraussetzungen). */
data class Contributes(
    val colorThemes: List<ColorThemeContribution> = emptyList(),
    val iconThemes: List<IconThemeContribution> = emptyList(),
    /** Farbschemata des Terminals (Termux-`colors.properties`). */
    val terminalThemes: List<TerminalThemeContribution> = emptyList(),
    val languagePacks: List<LanguagePackContribution> = emptyList(),
    val grammars: List<GrammarContribution> = emptyList(),
    val snippets: List<SnippetContribution> = emptyList(),
    val lspServers: List<LspServerContribution> = emptyList(),
    /** IDs weiterer Plugins, die zusammen mit diesem Bundle installiert werden sollen. */
    val extensionPack: List<String> = emptyList(),
    /** Auswahl im Bundle: je Gruppe ein Plugin (oder keins, wenn optional); installiert zusätzlich zu [extensionPack]. */
    val extensionPackChoices: List<ExtensionPackChoice> = emptyList(),
    /**
     * Seit API 6: IDs von Store-Plugins, deren Inhalt dieses Plugin enthält (z. B. die Kotlin-Suite enthält kmp-lsp und
     * ktfmt). Der Store zeigt sie als installiert, solange dieses Plugin installiert ist.
     */
    val provides: List<String> = emptyList(),
    val formatters: List<FormatterContribution> = emptyList(),
    /** Aufrufbare Werkzeuge im „PT"-Menü des Dateibaums (führen Programme aus → nur Sideload, Berechtigung `shell`). */
    val tools: List<ToolContribution> = emptyList(),
    /** Programme, die dieses Plugin benötigt und die die App nach Bestätigung installieren kann. */
    val requires: List<RequirementContribution> = emptyList(),
    /** Werkzeuge, die der KI-Agent aufrufen darf (Berechtigungen `agent` + `shell`, nur Sideload). */
    val agentTools: List<AgentToolContribution> = emptyList(),
    /** MCP-Server, die der Agent nach Freigabe durch den Nutzer verbindet (Berechtigungen `agent` + `shell`). */
    val mcpServers: List<McpServerContribution> = emptyList(),
    /** Projektvorlagen für den Projekt-Assistenten (Dateibäume mit Platzhaltern, kein Code wird ausgeführt). */
    val projectTemplates: List<ProjectTemplateContribution> = emptyList(),
    /** Einstellungsseite des Plugins (Plugins-Bildschirm → „Einstellungen“). */
    val settings: PluginSettingsContribution? = null,
    /** Eingebaute App-Funktionen, die dieses Plugin freischaltet (siehe [AppFeature], z. B. `debugger`). */
    val features: List<String> = emptyList(),
    /** Seit API 5: Titel/Kategorien von Befehlen (Menüs, Palette). */
    val commands: List<com.codeforge.core.domain.extension.ide.CommandContribution> = emptyList(),
    /** Seit API 5: Menüeinträge je Ort (siehe `MenuPlaces`) mit `when`. */
    val menus: List<com.codeforge.core.domain.extension.ide.MenuContribution> = emptyList(),
    /** Seit API 5: Tastenkürzel mit `when`. */
    val keybindings: List<com.codeforge.core.domain.extension.ide.KeybindingContribution> = emptyList(),
    /** Seit API 6: benannte Toolchains (siehe [ToolchainContribution]). */
    val toolchains: List<ToolchainContribution> = emptyList(),
    /** Seit API 6: Tree-sitter-Grammatiken mit nativer Bibliothek (Berechtigung `native`, nur Sideload). */
    val treeSitterGrammars: List<TreeSitterGrammarContribution> = emptyList(),
    /** Seit API 9: Werkbank-Stile (Farbschema, Editor, Rail im Paket). */
    val workbenchStyles: List<WorkbenchStyleContribution> = emptyList(),
    /** Seit API 10: Orte der Seitenleisten-Ansichten (Reiter in Dateien/Suche/Git, Rail, Werkzeuge) mit `when`. */
    val views: List<ViewPlacement> = emptyList(),
) {
    /** Ob das Plugin keinerlei Contributions enthält. */
    val isEmpty: Boolean
        get() = colorThemes.isEmpty() && iconThemes.isEmpty() && terminalThemes.isEmpty() && languagePacks.isEmpty() &&
            grammars.isEmpty() && snippets.isEmpty() && lspServers.isEmpty() && extensionPack.isEmpty() && extensionPackChoices.isEmpty() &&
            formatters.isEmpty() && tools.isEmpty() && requires.isEmpty() &&
            agentTools.isEmpty() && mcpServers.isEmpty() && projectTemplates.isEmpty() && features.isEmpty() &&
            commands.isEmpty() && menus.isEmpty() && keybindings.isEmpty() && toolchains.isEmpty() &&
            treeSitterGrammars.isEmpty() && workbenchStyles.isEmpty() && views.isEmpty()

    /** IDs aller Toolchains, die Sprachserver, Werkzeuge und Formatierer dieses Plugins nutzen (Feld oder Platzhalter). */
    val usedToolchains: Set<String>
        get() = (lspServers.flatMap { it.toolchains } + tools.flatMap { it.toolchains } + formatters.flatMap { it.toolchains })
            .toSet() + ToolchainRules.referencedIn(
                lspServers.flatMap { it.command + it.env.values } + tools.flatMap { it.command } + formatters.flatMap { it.command }
            )
}

/**
 * Eingebaute App-Funktionen, die erst mit einem Plugin (`contributes.features`) sichtbar werden.
 * Der Code liegt in der App; das Plugin schaltet die Oberfläche frei und kann jederzeit deaktiviert werden.
 */
object AppFeature {
    /** Debugger: Haltepunkte im Editor, Debug-Leiste (JVM/Android/DAP), Variablen, Aufrufstapel, Auswertung. */
    const val DEBUGGER = "debugger"

    /** Alle bekannten Kennungen; unbekannte Einträge in Manifesten werden ignoriert. */
    val ALL: Set<String> = setOf(DEBUGGER)
}

/**
 * Projektvorlage: [path] ist ein Ordner im Plugin mit den Ebenen `common/` (immer), `kotlin/` bzw. `java/`
 * (gewählte Sprache), `kts/` bzw. `groovy/` (Gradle-DSL) und der Kombination (z. B. `kotlin-kts/`); spätere Ebenen
 * überschreiben gleichnamige Dateien.
 * In Pfaden und Textdateien werden `{{projectName}}`, `{{packageName}}`, `{{packagePath}}`, `{{packageJni}}` (JNI-Symbolname) und `{{minSdk}}` ersetzt.
 * Fehlen Gradle-Wrapper oder `gradle/libs.versions.toml`, ergänzt die App ihre eigenen.
 *
 * Flutter-Vorlagen (`languages: ["dart"]`, nur diese Sprache): Ebenen `common/` und `dart/`, zusätzlich `{{dartName}}`
 * (Paketname für `pubspec.yaml`) und `{{org}}`; kein Gradle. Den Ordner `android/` legt der erste Build per
 * `flutter create --platforms=android .` an (passend zur installierten Flutter-Version).
 */
data class ProjectTemplateContribution(
    val id: String,
    val label: String,
    val description: String = "",
    val path: String,
    /** Wählbare Sprachen: `kotlin`, `java` – oder allein `dart` (Flutter). */
    val languages: List<String> = listOf(LANGUAGE_KOTLIN),
    /** Wählbare Gradle-DSL: `kts`, `groovy`. */
    val gradleDsl: List<String> = listOf(DSL_KTS),
    /** `false` für Nicht-Android-Projekte (kein Mindest-SDK). */
    val android: Boolean = true,
    /** Kleinstes erlaubtes Mindest-SDK. */
    val minSdk: Int? = null,
    /** Vorschaubild (PNG/WebP) relativ zum Plugin. */
    val icon: String? = null,
    /** Übersetzungen (`l10n`): Sprachcode (z. B. `en`) → Anzeigename/Beschreibung. */
    val l10n: Map<String, TemplateText> = emptyMap(),
    /** Gruppe im Projektassistenten (z. B. `android-compose`, `flutter`); leer = aus der Plugin-ID abgeleitet. */
    val group: String? = null
) {
    /** Flutter-Projekt (Sprache `dart`). */
    val isFlutter: Boolean get() = LANGUAGE_DART in languages

    /** Übersetzter Text einer Vorlage; leere Felder fallen auf `label`/`description` zurück. */
    data class TemplateText(val label: String = "", val description: String = "")

    /** Erlaubte Werte. */
    companion object {
        const val LANGUAGE_KOTLIN = "kotlin"
        const val LANGUAGE_JAVA = "java"
        const val LANGUAGE_DART = "dart"
        const val DSL_KTS = "kts"
        const val DSL_GROOVY = "groovy"
    }
}

/** Farbschema: [path] zeigt auf eine JSON-Datei (siehe docs/plugins/manifest-referenz.md) relativ zum Plugin-Verzeichnis. */
data class ColorThemeContribution(
    val id: String,
    val label: String,
    val isDark: Boolean,
    val path: String
)

/**
 * Terminal-Farbschema: [path] zeigt auf eine Datei im Format von Termux `colors.properties`
 * (`foreground`, `background`, `cursor`, `color0`…`color15` als `#RRGGBB`), siehe [TerminalColorsFile].
 */
data class TerminalThemeContribution(
    val id: String,
    val label: String,
    val isDark: Boolean,
    val path: String
)

/** Icon-Theme: [path] zeigt auf eine JSON-Datei, die Dateiendungen/Dateinamen/Ordner auf Icon-Dateien abbildet. */
data class IconThemeContribution(
    val id: String,
    val label: String,
    val path: String
)

/** Sprachpaket: [path] zeigt auf eine JSON-Datei mit Schlüssel → übersetzter Text. [locale] als BCP-47-Tag (z. B. "fr", "pt-BR"). */
data class LanguagePackContribution(
    val locale: String,
    val label: String,
    val path: String
)

/** Beitrag einer TextMate-Grammatik für eine Sprache. */
data class GrammarContribution(
    val languageId: String,
    val scopeName: String,
    val path: String,
    val extensions: List<String> = emptyList()
)

/** Beitrag einer Snippet-Datei. */
data class SnippetContribution(
    val languageId: String,
    val path: String
)

/**
 * Deklarativer Language Server. [command] und die Werte von [env] dürfen `${pluginDir}`, `${home}` und `${deps}`
 * (Ordner der Downloads aus `requires`, Manager `download`) enthalten. JVM-Server markieren die Stelle für die
 * JVM-Optionen des Nutzers: Ein Kommando-Element mit `${jvmArg}` wird je Option wiederholt (z. B. `--jvm-arg=${jvmArg}`),
 * `${jvmArgs}` in einem [env]-Wert steht für alle Optionen, durch Leerzeichen getrennt.
 * [installScript] ist reserviert und wird **noch nicht ausgeführt**; benötigte Programme kommen über `requires`.
 */
data class LspServerContribution(
    val id: String,
    val label: String,
    val languages: List<String>,
    val command: List<String>,
    val installScript: String? = null,
    val env: Map<String, String> = emptyMap(),
    /** Dateinamen, die den Arbeitsordner markieren (z. B. `settings.gradle.kts`, `pyproject.toml`); leer = Projektordner. */
    val rootMarkers: List<String> = emptyList(),
    /** Seit API 6: Toolchains, deren Umgebung der Server erhält (siehe [ToolchainContribution]). */
    val toolchains: List<String> = emptyList(),
    /** Seit API 6: nur aktiv, wenn die Einstellung passt (`"key=wert"`, siehe [SettingCondition]). */
    val whenSetting: String? = null,
    /**
     * `initializationOptions` für `initialize` (JSON-Objekt als Text). Werte dürfen dieselben Platzhalter wie [command]
     * enthalten sowie `${setting:key}`; Angaben aus lsp.json/workspace.json gewinnen.
     */
    val initializationOptions: String? = null
) {
    /** Ob der Server JVM-Optionen annimmt (Platzhalter `${jvmArg}`/`${jvmArgs}` in Kommando oder Umgebung). */
    val acceptsJvmOptions: Boolean
        get() = (command + env.values).any { it.contains(JVM_ARG) || it.contains(JVM_ARGS) }

    /** Platzhalter für Kommandos und Umgebung. */
    companion object {
        const val PLUGIN_DIR = "${'$'}{pluginDir}"
        const val HOME = "${'$'}{home}"
        const val DEPS = "${'$'}{deps}"
        const val JVM_ARG = "${'$'}{jvmArg}"
        const val JVM_ARGS = "${'$'}{jvmArgs}"
    }
}

/**
 * Setzt die Platzhalter eines [LspServerContribution] ein. Elemente mit `${jvmArg}` werden je JVM-Option wiederholt
 * (ohne Optionen entfallen sie); jedes Element bleibt ein einzelnes Argument (keine Shell).
 */
fun LspServerContribution.expand(
    pluginDir: String,
    home: String,
    deps: String,
    jvmArgs: List<String>
): Pair<List<String>, Map<String, String>> {
    fun paths(v: String) = v.replace(LspServerContribution.PLUGIN_DIR, pluginDir)
        .replace(LspServerContribution.HOME, home)
        .replace(LspServerContribution.DEPS, deps)
    val jvmArg = LspServerContribution.JVM_ARG
    val cmd = command.flatMap { arg ->
        if (arg.contains(jvmArg)) jvmArgs.map { paths(arg).replace(jvmArg, it) } else listOf(paths(arg))
    }
    val environment = env.mapValues { (_, v) -> paths(v).replace(LspServerContribution.JVM_ARGS, jvmArgs.joinToString(" ")).trim() }
    return cmd to environment
}

/** [LspServerContribution.initializationOptions] mit ersetzten Pfad-Platzhaltern (JSON-sicher maskiert). */
fun LspServerContribution.expandInitializationOptions(pluginDir: String, home: String, deps: String): String? {
    fun json(v: String) = v.replace("\\", "\\\\").replace("\"", "\\\"")
    return initializationOptions
        ?.replace(LspServerContribution.PLUGIN_DIR, json(pluginDir))
        ?.replace(LspServerContribution.HOME, json(home))
        ?.replace(LspServerContribution.DEPS, json(deps))
}

/**
 * Externer Code-Formatierer: Der Editor startet [command], schreibt den Dateiinhalt auf stdin und ersetzt ihn durch stdout.
 * Zuordnung über [extensions] (ohne Punkt, case-insensitiv) oder exakte [fileNames]. Platzhalter im Kommando:
 * `${file}` (absoluter Pfad der Datei), `${fileName}`, `${pluginDir}`, `${home}`, `${deps}` (Download-Voraussetzungen) sowie
 * `${setting:key}` und bedingt `${setting:key=WERT?--flag}` (Element entfällt, wenn die Bedingung nicht zutrifft).
 * Das Programm muss bereits installiert sein.
 */
data class FormatterContribution(
    val id: String,
    val label: String,
    val extensions: List<String>,
    val fileNames: List<String> = emptyList(),
    val command: List<String>,
    val timeoutSeconds: Int = 15,
    /** Seit API 6: Toolchains, deren Umgebung der Formatierer erhält. */
    val toolchains: List<String> = emptyList()
)

/** Eingabefeld, das ein Werkzeug vor dem Start anzeigt; der Wert steht im Kommando als `${input}`. */
/** Auswahlwert eines Werkzeug-Dialogs (Dropdown); [value] wird als erstes Wort der Eingabe übergeben. */
data class ToolOption(val value: String, val label: String)

/**
 * Eingabe eines Werkzeugs. Ohne [options] ein Textfeld. Mit [options] ein Dropdown; ist zusätzlich [textLabel]
 * gesetzt, folgt ein Textfeld. Das Werkzeug erhält `"<auswahl> <text>"` (bzw. nur `"<auswahl>"`).
 */
data class ToolPrompt(
    val label: String,
    val hint: String = "",
    val default: String = "",
    val options: List<ToolOption> = emptyList(),
    val textLabel: String = "",
    val textHint: String = ""
) {
    /** Ob das Werkzeug eine Auswahlliste anbietet. */
    val hasOptions: Boolean get() = options.isNotEmpty()
    /** Ob zusätzlich ein Textfeld angezeigt wird. */
    val hasText: Boolean get() = !hasOptions || textLabel.isNotBlank()

    /** Gewählter Wert; unbekannte oder leere Vorgaben fallen auf die erste Option zurück. */
    fun optionOf(input: String): String {
        val first = input.trim().substringBefore(' ')
        return options.firstOrNull { it.value == first }?.value ?: options.firstOrNull()?.value.orEmpty()
    }

    /** Text hinter dem Auswahlwert (bzw. die ganze Eingabe ohne Optionen). */
    fun textOf(input: String): String {
        if (!hasOptions) return input
        if (!hasText) return ""
        val trimmed = input.trimStart()
        val first = trimmed.substringBefore(' ')
        return if (options.any { it.value == first }) trimmed.substringAfter(' ', "").trim() else trimmed.trim()
    }

    /** Setzt Auswahl und Text zum Aufrufwert `"<auswahl> <text>"` zusammen. */
    fun compose(option: String, text: String): String = if (text.isBlank()) option else "$option ${text.trim()}"
}

/**
 * Werkzeug im „PT"-Menü. [command] wird ohne Shell gestartet (jedes Element ist ein Argument), Arbeitsverzeichnis ist das Projekt.
 * Platzhalter: `${projectDir}`, `${pluginDir}`, `${home}`, `${input}`. [confirm] zeigt vor dem Start einen Bestätigungstext.
 */
data class ToolContribution(
    val id: String,
    val label: String,
    val description: String = "",
    val command: List<String>,
    val prompt: ToolPrompt? = null,
    val confirm: String? = null,
    val timeoutSeconds: Int = 120,
    /** Seit API 6: Toolchains, deren Umgebung das Werkzeug erhält. */
    val toolchains: List<String> = emptyList()
)

/** Wirkungsart eines Agent-Werkzeugs aus einem Plugin; EXECUTE verlangt die Freigabe im Agenten. */
enum class AgentToolKind { READ, EXECUTE }

/**
 * Werkzeug für den KI-Agenten. Das Modell liefert genau einen Text-Parameter `input`, der `${input}` im [command] ersetzt
 * (jedes Listenelement bleibt ein Argument, keine Shell). Weitere Platzhalter: `${projectDir}`, `${pluginDir}`, `${home}`.
 * [inputDescription] erklärt dem Modell, was in `input` stehen soll.
 */
data class AgentToolContribution(
    val id: String,
    val description: String,
    val command: List<String>,
    val kind: AgentToolKind = AgentToolKind.EXECUTE,
    val inputDescription: String = "",
    val timeoutSeconds: Int = 60
) {
    /** Dasselbe Werkzeug als [ToolContribution], damit der gemeinsame Runner es starten kann. */
    fun asTool(): ToolContribution = ToolContribution(
        id = id, label = id, description = description, command = command, timeoutSeconds = timeoutSeconds
    )
}

/** MCP-Server eines Plugins: entweder [url] (HTTP) oder [command] + [args] (stdio). Läuft erst nach Freigabe. */
data class McpServerContribution(
    val name: String,
    val url: String? = null,
    val command: String? = null,
    val args: List<String> = emptyList()
)

/**
 * Paketmanager, über den ein Plugin Voraussetzungen anfordern kann. [DOWNLOAD] lädt eine Datei mit SHA-256-Prüfung
 * in den gemeinsamen Download-Ordner (`${deps}/<name>`) und entpackt sie dort.
 */
enum class RequirementManager(val id: String) {
    PKG("pkg"), NPM("npm"), PIP("pip"), DOWNLOAD("download");

    companion object {
        /** Liefert den Manager zur [id] oder `null`. */
        fun of(id: String): RequirementManager? = entries.firstOrNull { it.id == id }
    }
}

/** Format einer Download-Voraussetzung: [FILE] wird unverändert gespeichert (z. B. ein JAR). */
enum class DownloadArchive(val id: String) {
    ZIP("zip"), TAR_GZ("tar.gz"), TAR_XZ("tar.xz"), FILE("file");

    companion object {
        /** Liefert das Format zur [id] oder `null`. */
        fun fromId(id: String): DownloadArchive? = entries.firstOrNull { it.id == id }
    }
}

/**
 * Benötigtes Programm: [name] ist der Paketname beim [manager]; [check] der Programmname, dessen Vorhandensein geprüft wird
 * (Standard: [name]). Installation erst nach Bestätigung durch den Nutzer.
 *
 * Bei [RequirementManager.DOWNLOAD] ist [name] der Zielordner unter `${deps}`, [check] der relative Pfad der Datei,
 * die danach existieren muss (wird ausführbar gemacht), und [url]/[sha256]/[archive] sind Pflicht. Ändert sich [sha256]
 * (neue Version im Plugin-Update), gilt die Voraussetzung wieder als fehlend. [arch] beschränkt einen Eintrag auf eine
 * CPU-Architektur (`aarch64`, `x86_64`, `arm`, `i686`; mehrere Einträge gleichen Namens je Architektur möglich),
 * [stripTopDir] entfernt beim Entpacken den einzigen obersten Ordner des Archivs.
 */
data class RequirementContribution(
    val manager: RequirementManager,
    val name: String,
    val check: String = name,
    val url: String? = null,
    val sha256: String? = null,
    val archive: DownloadArchive? = null,
    val arch: String? = null,
    val stripTopDir: Boolean = false,
    /** Seit API 6: nur nötig, wenn die Einstellung passt (`"key=wert"`, siehe [SettingCondition]). */
    val whenSetting: String? = null
)

/** Ob der Eintrag für die Architektur [cpuArch] gilt (ohne [RequirementContribution.arch]: immer). */
fun RequirementContribution.appliesTo(cpuArch: String): Boolean = arch == null || arch == cpuArch

/** Namen der nicht leeren Contribution-Arten, wie sie in `contributes` heißen. */
fun Contributes.kinds(): List<String> = listOf(
    "colorThemes" to colorThemes.isNotEmpty(),
    "iconThemes" to iconThemes.isNotEmpty(),
    "terminalThemes" to terminalThemes.isNotEmpty(),
    "languagePacks" to languagePacks.isNotEmpty(),
    "grammars" to grammars.isNotEmpty(),
    "snippets" to snippets.isNotEmpty(),
    "lspServers" to lspServers.isNotEmpty(),
    "extensionPack" to (extensionPack.isNotEmpty() || extensionPackChoices.isNotEmpty()),
    "formatters" to formatters.isNotEmpty(),
    "tools" to tools.isNotEmpty(),
    "requires" to requires.isNotEmpty(),
    "agentTools" to agentTools.isNotEmpty(),
    "mcpServers" to mcpServers.isNotEmpty(),
    "projectTemplates" to projectTemplates.isNotEmpty(),
    "settings" to (settings != null),
    "features" to features.isNotEmpty(),
    "toolchains" to toolchains.isNotEmpty(),
    "treeSitterGrammars" to treeSitterGrammars.isNotEmpty(),
    "workbenchStyles" to workbenchStyles.isNotEmpty(),
    "views" to views.isNotEmpty(),
).filter { it.second }.map { it.first }

