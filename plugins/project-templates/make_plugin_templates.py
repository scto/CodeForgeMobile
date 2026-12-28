#!/usr/bin/env python3
"""Erzeugt die Projektvorlagen für Plugin-Autoren: je Plugin-Art eine Vorlage `plugin-<art>.template`.

Aus den Autoren-Vorlagen unter `templates/<art>/` entsteht ein eigenständiges Gradle-Projekt:
* deklarativ: `plugin/` (Plugin-Dateien), `./gradlew packagePlugin` prüft und packt nach `build/plugin/<id>-<version>.zip`
* Code: Kotlin-Modul mit `libs/codeforge-plugin-sdk.jar` (compileOnly), d8 und Packen über `gradle/code-plugin.gradle.kts`

Plugin-ID = Package des neuen Projekts, Name = Projektname. Platzhalter der Autoren-Vorlage `project-template`
bleiben erhalten (`{{{…}}}`, siehe PluginTemplateGenerator).

Vorher für das SDK (Code-Vorlagen):  siehe scripts/build_plugin_sdk.py
Aufruf:  python3 plugins/project-templates/make_plugin_templates.py   (Pillow für die Vorschaubilder)
"""
import json
import re
import shutil
import subprocess
import sys
from pathlib import Path

from PIL import Image, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parent
REPO = ROOT.parents[1]
SRC = ROOT / "src"
TEMPLATES = REPO / "plugins" / "templates"
DOCS = "https://github.com/scto/CodeForgeMobile/blob/main/docs/plugins/manifest-referenz.md"
SUBMIT = "https://github.com/scto/codeforge-store/issues/new?template=submit.yml"
# Dateien, die die Store-Prüfung als Code ablehnt, liegen mit `.tpl` in der Vorlage; der Assistent entfernt die Endung.
CODE_SUFFIXES = (".dex", ".jar", ".so", ".apk", ".class", ".aar", ".sh")
PLACEHOLDERS = ("projectName", "packageName", "packagePath", "packageJni", "minSdk")
VERSION = "1.6.0"  # 1.6.0: Vorlage „Code mit Oberfläche“ (UI3, UI-SDK), Google-Maven zuerst; 1.5.0: Werkbank-Vorlage (API 9); 1.4.0: tasks.register statt veralteter Delegaten (Gradle 9.6); 1.3.0: AGP-9-Klassenpfad für d8; 1.2.0: Plugin-SDK API 5, Sandbox-Vorlage mit Befehl, Menüs, Tastenkürzel, Statusleiste

# slug, Quelle (templates/<ordner>), Art, Label DE/EN, Beschreibung DE/EN, Farbe, Kürzel, Store-fähig, Hinweise DE
SPECS = [
    ("color-theme", "color-theme", "declarative", "Plugin · Farbschema", "Plugin · Color scheme",
     "App-Farbschema (Material-3-Rollen) mit TextMate-Editor-Theme", "App color scheme (Material 3 roles) with TextMate editor theme",
     (99, 102, 241), "Aa", True,
     "`plugin/themes/midnight.json` enthält die Farbrollen und verweist auf `themes/syntax/midnight-tm.json` (Editor). "
     "Für Hell und Dunkel zwei Einträge in `colorThemes` anlegen (`uiTheme`: `light`/`dark`); die App wählt passend zum Modus."),
    ("icon-theme", "icon-theme", "declarative", "Plugin · Icon-Theme", "Plugin · Icon theme",
     "Datei- und Ordner-Icons nach Endung, Name und Ordner", "File and folder icons by extension, name and folder",
     (245, 158, 11), "◆", True,
     "`plugin/icons/icon-theme.json` bildet Endungen, Dateinamen und Ordner auf PNG-Dateien ab (empfohlen 48×48 px). "
     "Fehlende Bilder fallen auf das Standard-Icon zurück."),
    ("terminal-theme", "terminal-theme", "declarative", "Plugin · Terminal-Farbschema", "Plugin · Terminal color scheme",
     "Farben des Terminals (Termux colors.properties)", "Terminal colors (Termux colors.properties)",
     (15, 23, 42), "$_", True,
     "`plugin/colors.properties`: `foreground`, `background`, `cursor`, `color0`…`color15` als `#RRGGBB`. "
     "`uiTheme` (`dark`/`light`) ordnet das Schema in der Auswahl ein (Einstellungen → Terminal → Farbschema)."),
    ("language-pack", "language-pack", "declarative", "Plugin · Sprachpaket", "Plugin · Language pack",
     "Übersetzung der App-Oberfläche", "Translation of the app UI",
     (16, 185, 129), "文", True,
     "`plugin/l10n/fr.json` überschreibt Texte nach Schlüssel (Namen aus `core/resources/.../strings.xml`). "
     "Nicht übersetzte Schlüssel bleiben in der App-Sprache."),
    ("grammar", "grammar", "declarative", "Plugin · Grammatik", "Plugin · Grammar",
     "TextMate-Grammatik: Syntaxfarben für einen eigenen Dateityp", "TextMate grammar: syntax colors for your own file type",
     (236, 72, 153), "{ }", True,
     "`plugin/grammars/mylang.tmLanguage.json` (TextMate-Format, `scopeName` eindeutig wählen). "
     "Gilt für die in `fileExtensions` genannten Endungen ohne eingebaute Grammatik."),
    ("snippets", "snippets", "declarative", "Plugin · Snippets", "Plugin · Snippets",
     "Code-Bausteine mit Kürzel und Platzhaltern", "Code snippets with prefix and placeholders",
     (14, 165, 233), "✂", True,
     "`plugin/snippets/kotlin.json` im VS-Code-Format (`prefix`, `body`, `$1`/`${1:wert}`)."),
    ("lsp-server", "lsp-server", "declarative", "Plugin · Sprachserver", "Plugin · Language server",
     "Anbindung eines Language Servers (LSP) inklusive Installation", "Language server (LSP) integration including installation",
     (139, 92, 246), "LSP", True,
     "Befehl, Dateiendungen und `requires` (Pakete, die bei Bedarf installiert werden) in `plugin/plugin.json`."),
    ("formatter", "formatter", "declarative", "Plugin · Formatierer", "Plugin · Formatter",
     "Externer Code-Formatierer (stdin → stdout)", "External code formatter (stdin → stdout)",
     (20, 184, 166), "≡", True,
     "Der Befehl bekommt den Text auf stdin und liefert den formatierten Text auf stdout; `${file}` ist der Dateipfad."),
    ("tool", "tool", "declarative", "Plugin · Werkzeug", "Plugin · Tool",
     "Befehl im PT-Menü des Dateibaums (Skript, Eingabe, Zeitlimit)", "Command in the file tree's PT menu (script, input, timeout)",
     (234, 88, 12), ">_", True,
     "Skript `plugin/tool.py` (Python 3, über `requires` installiert); Platzhalter `${pluginDir}`, `${projectDir}`, `${input}`. Braucht `shell`."),
    ("extension-pack", "extension-pack", "declarative", "Plugin · Bundle", "Plugin · Bundle",
     "Paket, das mehrere Plugins gemeinsam installiert", "Pack that installs several plugins together",
     (100, 116, 139), "▦", True,
     "`extensionPack` listet Plugin-IDs aus dem Store; sie werden mit dem Bundle installiert."),
    ("project-template", "project-template", "declarative", "Plugin · Projektvorlage", "Plugin · Project template",
     "Eigene Vorlage für den Projekt-Assistenten", "Your own template for the project wizard",
     (37, 99, 235), "⊞", True,
     "Ebenen unter `plugin/template/` (`common/`, `kotlin/`, `kts/` …); Platzhalter `{{projectName}}`, `{{packageName}}`, "
     "`{{packagePath}}`, `{{minSdk}}` werden beim Erzeugen ersetzt."),
    ("agent-tool", "agent-tool", "declarative", "Plugin · Agent-Werkzeug", "Plugin · Agent tool",
     "Werkzeuge für den KI-Agenten (nur Sideload)", "Tools for the AI agent (sideload only)",
     (217, 70, 239), "AI", False,
     "Skripte unter `plugin/`; `kind` `read` oder `write`. Der Store nimmt Agent-Werkzeuge nicht an – nur Sideload."),
    ("code-sandbox", None, "sandbox", "Plugin · Code (Sandbox)", "Plugin · Code (sandbox)",
     "Kotlin-Plugin (API 5) mit Editor-Aktion, Befehl, Menüs, Tastenkürzel und Statusleiste, läuft isoliert – Store-fähig",
     "Kotlin plugin (API 5) with editor action, command, menus, keybinding and status bar, runs isolated – store-ready",
     (124, 58, 237), "K", True,
     "Läuft mit `\"sandbox\": true` im isolierten Prozess: sieht nur den Text, den die App schickt, und liefert Änderungen "
     "zurück. Kein Datei-, Netz- oder Prozesszugriff. Befehle hängen über `contributes.menus` (Editor, Dateibaum, Palette) "
     "und `contributes.keybindings` mit `when`-Bedingungen in der IDE; `context.ide()` bietet Befehle, Ereignisse und Statusleiste."),
    ("code-plugin", None, "code", "Plugin · Code (voll)", "Plugin · Code (full)",
     "Kotlin-Plugin mit Befehl, Menü und Ereignissen (nur Sideload)", "Kotlin plugin with command, menu and events (sideload only)",
     (71, 85, 105), "K+", False,
     "Läuft im App-Prozess und darf nach Berechtigung Dateien lesen, Befehle und Menüs anlegen. Der Store nimmt nur "
     "Sandbox-Plugins an – dieses nur per Sideload."),
    ("code-ui", None, "ui", "Plugin · Code mit Oberfläche (UI3)", "Plugin · Code with UI (UI3)",
     "Kotlin-Plugin mit Compose-Oberfläche im UI3-Stil: Seitenleisten-Ansicht „TODOs“ mit Kopf, Suche, Zeilen, Badges und "
     "Leerzustand, Befehl zum Öffnen (nur Sideload)",
     "Kotlin plugin with a Compose UI in UI3 style: sidebar view \"TODOs\" with header, search, rows, badges and empty "
     "state, command to open it (sideload only)",
     (99, 102, 241), "UI", False,
     "Android-Bibliothek mit Compose. `libs/codeforge-plugin-ui-sdk.jar` bringt `:libs:plugin-ui-api` und die "
     "UI3-Bausteine (`CfPanelHeader`, `CfSearchField`, `CfListRow`, `CfBadge`, `CfEmptyState`, `CfColors`, `CfSpace` …), "
     "Compose selbst kommt per `compileOnly` aus Google Maven – zur Laufzeit stellt die App alles bereit. Farben nur aus "
     "`CfColors`, Abstände aus `CfSpace`, Arbeit (Dateien lesen) in `LaunchedEffect` auf `Dispatchers.IO`. Die Suche "
     "steckt in `TodoScanner` (ohne Android testbar, siehe `src/test`). Leitfaden: docs/plugins/oberflaechen-ui3.md."),
    ("code-workbench", None, "code", "Plugin · Werkbank (API 9)", "Plugin · Workbench (API 9)",
     "Kotlin-Plugin mit Werkbank-Beiträgen: Befehl mit Bedingung, Kontextmenü, Farbschema mit Schrift und Formen, "
     "Layout-Vorlage, Ereignisse (nur Sideload)",
     "Kotlin plugin with workbench contributions: conditional command, context menu, color scheme with typography "
     "and shapes, layout template, events (sideload only)",
     (37, 99, 235), "W", False,
     "Registriert Beiträge an den Andockstellen aus `WorkbenchPoints` (API 9): `COMMAND` mit `isAvailable` (Palette "
     "blendet aus), `ACTION` im Editor-Kontextmenü, `THEME` mit `typography`/`shapes`, `LAYOUT` (aktiv über "
     "`\"workbench\": { \"layout\": \"fokus\" }` in settings.json) und `EVENTS`. Die Logik liegt in `JsonKeys` "
     "und ist ohne App testbar (`./gradlew test`). Läuft im App-Prozess – der Store nimmt nur Sandbox-Plugins an."),
]


def escape(text):
    """Platzhalter der Autoren-Vorlage für den Projekt-Assistenten erhalten: {{x}} → {{{x}}}."""
    return re.sub(r"\{\{(" + "|".join(PLACEHOLDERS) + r")\}\}", r"{{{\1}}}", text)


def tpl(name):
    return name + ".tpl" if name.lower().endswith(CODE_SUFFIXES) else name


def write(path, text):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(text, encoding="utf-8")


def copy_tree(src, dst):
    for f in sorted(src.rglob("*")):
        if not f.is_file() or "build" in f.relative_to(src).parts or f.name == "README.md":
            continue
        target = dst / tpl(escape(str(f.relative_to(src))))
        target.parent.mkdir(parents=True, exist_ok=True)
        try:
            write(target, escape(f.read_text(encoding="utf-8")))
        except UnicodeDecodeError:
            shutil.copyfile(f, target)
        if f.stat().st_mode & 0o111:
            target.chmod(0o755)


def own_manifest(manifest, entry=None):
    m = dict(manifest)
    m["id"] = "{{packageName}}"
    m["name"] = "{{projectName}}"
    m["version"] = "1.0.0"
    m["publisher"] = "me"
    if entry:
        m["entryPointClass"] = entry
    return json.dumps(m, ensure_ascii=False, indent=2) + "\n"


def readme(spec, layout):
    slug, _, kind, de, _, desc, _, _, _, store, hints = spec
    hints = escape(hints)
    build = {
        "declarative": "`plugin/` enthält das Plugin (`plugin.json` und Dateien). `./gradlew packagePlugin` prüft JSON und "
                       "Verweise und schreibt `build/plugin/<id>-<version>.zip`.",
        "sandbox": "`src/main/kotlin/…` enthält den Code, `plugin.json` das Manifest. `./gradlew packagePlugin` kompiliert, "
                   "dext (d8 aus den Android-Build-Tools) und schreibt `build/plugin/<id>.zip`. Im Terminal von CodeForge ist "
                   "`ANDROID_HOME` bereits gesetzt; fehlen die Build-Tools, im SDK-Manager installieren. "
                   "`libs/codeforge-plugin-sdk.jar` ist die Plugin-API (nur zum Kompilieren).",
    }
    build["code"] = build["sandbox"]
    build["ui"] = ("`src/main/kotlin/…` enthält den Code, `plugin.json` das Manifest. `./gradlew packagePlugin` kompiliert "
                   "(Android-Bibliothek mit Compose), dext (d8) und schreibt `build/plugin/<id>.zip`. Nötig: Android-SDK-"
                   "Plattform 37 und Build-Tools (Einrichtung bzw. SDK-Manager), beim ersten Bau Internet für Gradle-Plugins "
                   "und Compose aus Google Maven. `libs/codeforge-plugin-sdk.jar` (Plugin-API) und "
                   "`libs/codeforge-plugin-ui-sdk.jar` (Oberflächen-API und UI3-Bausteine) sind nur zum Kompilieren.")
    publish = (f"Veröffentlichen: Issue **„Plugin einreichen“** im Store-Repo öffnen ({SUBMIT}), ZIP anhängen, kurz "
               "beschreiben. Nach der Prüfung erscheint das Plugin im Store; Updates mit höherer `version` genauso einreichen."
               if store else
               "Veröffentlichen: Diese Plugin-Art nimmt der Store nicht an. Weitergeben als ZIP (Sideload).")
    return f"""# {{{{projectName}}}}

{de.replace("Plugin · ", "Plugin: ")} – {desc}.

## Anpassen

* `{layout}`: `id` ist das Package des Projekts (`{{{{packageName}}}}`, weltweit eindeutig halten), `name` der
  Anzeigename, `publisher` dein Name, `description` die Store-Beschreibung. Optional `categories` und `tags` (API 4).
* {hints}
* Referenz aller Felder: {DOCS}

## Bauen und testen

* {build[kind]}
* Im Terminal von CodeForge: `./gradlew packagePlugin`
* Installieren: Einstellungen → Store → Installiert → „+“ → ZIP aus `build/plugin/` wählen. Nach Änderungen
  `version` erhöhen und erneut installieren.

## Veröffentlichen

{publish}
"""


DECL_BUILD = r'''// Packt das Plugin aus plugin/ als installierbares ZIP: ./gradlew packagePlugin → build/plugin/<id>-<version>.zip
import groovy.json.JsonSlurper

val pluginDir = layout.projectDirectory.dir("plugin")
val manifest = JsonSlurper().parse(pluginDir.file("plugin.json").asFile) as Map<*, *>
val pluginId = manifest["id"] as String
val pluginVersion = manifest["version"] as String

val validatePlugin = tasks.register("validatePlugin") {
    group = "codeforge plugin"
    description = "Prüft JSON-Dateien und alle in plugin.json genannten Dateien."
    inputs.dir(pluginDir)
    doLast {
        val root = pluginDir.asFile
        root.walkTopDown().filter { it.isFile && it.extension == "json" }.forEach { f ->
            runCatching { JsonSlurper().parse(f) }
                .onFailure { throw GradleException("Ungültiges JSON: ${f.relativeTo(root)}: ${it.message}") }
        }
        val contributes = manifest["contributes"] as? Map<*, *> ?: emptyMap<Any, Any>()
        fun items(key: String) = (contributes[key] as? List<*>).orEmpty().filterIsInstance<Map<*, *>>()
        val files = listOf("colorThemes", "iconThemes", "terminalThemes", "languagePacks", "grammars", "snippets")
            .flatMap { k -> items(k).mapNotNull { it["path"] as? String } } +
            items("projectTemplates").mapNotNull { it["icon"] as? String } +
            listOf("tools", "agentTools", "formatters").flatMap { k -> items(k) }
                .flatMap { (it["command"] as? List<*>).orEmpty().filterIsInstance<String>() }
                .filter { it.startsWith("\${pluginDir}/") }.map { it.removePrefix("\${pluginDir}/") }
        val dirs = items("projectTemplates").mapNotNull { it["path"] as? String }
        (files.map { it to false } + dirs.map { it to true }).forEach { (rel, dir) ->
            val f = File(root, rel).canonicalFile
            val ok = f.path.startsWith(root.canonicalPath + File.separator) && (if (dir) f.isDirectory else f.isFile)
            if (!ok) throw GradleException("plugin.json verweist auf fehlende Datei: $rel")
        }
        logger.lifecycle("Plugin $pluginId $pluginVersion: in Ordnung")
    }
}

val packagePlugin = tasks.register<Zip>("packagePlugin") {
    group = "codeforge plugin"
    description = "Baut das installierbare Plugin-ZIP."
    dependsOn(validatePlugin)
    from(pluginDir)
    archiveFileName.set("$pluginId-$pluginVersion.zip")
    destinationDirectory.set(layout.buildDirectory.dir("plugin"))
    isPreserveFileTimestamps = false
    isReproducibleFileOrder = true
}
'''

CODE_BUILD = r'''import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.dsl.KotlinVersion

plugins {
    alias(libs.plugins.kotlin.jvm)
}

// Plugin-API nur zum Kompilieren: zur Laufzeit stellt die App SDK, Kotlin und Coroutines bereit.
dependencies {
    compileOnly(files("libs/codeforge-plugin-sdk.jar"))
    compileOnly(libs.kotlinx.coroutines.core)
    testImplementation(files("libs/codeforge-plugin-sdk.jar"))
    testImplementation(libs.kotlinx.coroutines.core)
    testImplementation(libs.junit)
}

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
        // Nur Kotlin-APIs nutzen, die die Kotlin-Laufzeit der App kennt.
        apiVersion.set(KotlinVersion.KOTLIN_2_1)
        languageVersion.set(KotlinVersion.KOTLIN_2_1)
    }
}

// d8, build-info.json, optionale Signatur (CF_PLUGIN_SIGNING_KEY) → build/plugin/<id>.zip
extra["pluginOutDir"] = "build/plugin"
apply(from = file("gradle/code-plugin.gradle.kts"))
'''

CODE_SETTINGS = '''pluginManagement {
    repositories {
        google()
        mavenCentral()
    }
}

dependencyResolutionManagement {
    repositories {
        google()
        mavenCentral()
    }
}

rootProject.name = "{{projectName}}"
'''

CODE_CATALOG = '''[versions]
kotlin = "2.3.21"
coroutines = "1.10.2"
junit = "4.13.2"

[libraries]
kotlinx-coroutines-core = { module = "org.jetbrains.kotlinx:kotlinx-coroutines-core", version.ref = "coroutines" }
junit = { module = "junit:junit", version.ref = "junit" }

[plugins]
kotlin-jvm = { id = "org.jetbrains.kotlin.jvm", version.ref = "kotlin" }
'''

SANDBOX_CONTRIBUTES = {
    "commands": [{"id": "hello", "title": "Hallo aus der Sandbox", "category": "Mein Plugin"}],
    "menus": {
        "editor/context": [{"command": "hello", "when": "editorLangId == kotlin"}],
        "fileTree/context": [{"command": "hello", "when": "resourceExtname == .md"}],
        "commandPalette": [{"command": "hello", "when": "projectOpen"}],
    },
    "keybindings": [{"command": "hello", "key": "ctrl+alt+h"}],
}

SANDBOX_PLUGIN = '''package {{packageName}}

import com.codeforge.core.domain.extension.ide.IdeCommandHandler
import com.codeforge.libs.plugin_api.CodeForgePlugin
import com.codeforge.libs.plugin_api.EditorAction
import com.codeforge.libs.plugin_api.EditorContext
import com.codeforge.libs.plugin_api.EditorEffect
import com.codeforge.libs.plugin_api.PluginContext
import com.codeforge.libs.plugin_api.PluginExtensionPoints
import com.codeforge.libs.plugin_api.TextEdit

/**
 * Sandbox-Plugin (API 5). Läuft im isolierten Prozess.
 * - Editor-Aktionen (Editor → Erweiterungs-Schaltfläche): bekommen den Text und liefern Änderungen zurück.
 * - Befehl `hello`: über `contributes.menus` im Editor-Menü, Dateibaum und in der Palette, Tastenkürzel Strg+Alt+H.
 * - Ereignisse und Statusleiste: zählt Speichervorgänge.
 */
class MyPlugin : CodeForgePlugin {
    private var saves = 0

    override fun onLoad(context: PluginContext) {
        context.register(PluginExtensionPoints.EDITOR_ACTION, Reverse)
        context.register(PluginExtensionPoints.EDITOR_ACTION, CountWords)

        val ide = context.ide()
        // Rückgabe erscheint als Hinweis; `path` kommt aus Editor bzw. Dateibaum.
        ide.commands.register("hello", "Hallo aus der Sandbox", IdeCommandHandler { args ->
            "Hallo! Datei: ${args["path"]?.substringAfterLast('/') ?: "–"}, $saves× gespeichert"
        })
        ide.statusBar.set("saves", "💾 0", "Speichervorgänge seit dem Start", "${context.pluginId}.hello")
        ide.events.subscribe("file.saved") {
            saves++
            ide.statusBar.set("saves", "💾 $saves", "Speichervorgänge seit dem Start", "${context.pluginId}.hello")
        }
    }

    override fun onUnload() = Unit

    /** Kehrt die Auswahl um (ohne Auswahl: Hinweis). */
    private object Reverse : EditorAction {
        override val id = "reverse"
        override val title = "Auswahl umkehren"

        override suspend fun perform(context: EditorContext): List<EditorEffect> {
            if (!context.hasSelection) return listOf(EditorEffect.ShowMessage("Bitte Text markieren"))
            val start = context.selectionStart
            val end = context.selectionEnd
            val reversed = Text.reverse(context.text.substring(start, end))
            return listOf(EditorEffect.ApplyEdits(listOf(TextEdit(start, end, reversed))), EditorEffect.Select(start, end))
        }
    }

    /** Zählt Wörter in der Auswahl bzw. der ganzen Datei. */
    private object CountWords : EditorAction {
        override val id = "count-words"
        override val title = "Wörter zählen"
        override val kind = EditorAction.KIND_SOURCE

        override suspend fun perform(context: EditorContext): List<EditorEffect> {
            val text = if (context.hasSelection) context.selectedText else context.text
            return listOf(EditorEffect.ShowMessage("${Text.words(text)} Wörter"))
        }
    }
}

/** Reine Textfunktionen – ohne SDK testbar (siehe src/test). */
object Text {
    fun reverse(s: String): String = s.reversed()

    fun words(s: String): Int = s.split(Regex("\\\\s+")).count { it.isNotBlank() }
}
'''

SANDBOX_TEST = '''package {{packageName}}

import org.junit.Assert.assertEquals
import org.junit.Test

class TextTest {
    @Test
    fun reverses() = assertEquals("cba", Text.reverse("abc"))

    @Test
    fun countsWords() = assertEquals(3, Text.words("  eins zwei\\n drei "))
}
'''

WORKBENCH_PLUGIN = '''package {{packageName}}

import com.codeforge.libs.plugin_api.ActionContribution
import com.codeforge.libs.plugin_api.CodeForgePlugin
import com.codeforge.libs.plugin_api.CommandArgs
import com.codeforge.libs.plugin_api.CommandContribution
import com.codeforge.libs.plugin_api.LayoutContribution
import com.codeforge.libs.plugin_api.PluginContext
import com.codeforge.libs.plugin_api.ThemeContribution
import com.codeforge.libs.plugin_api.ThemeShapes
import com.codeforge.libs.plugin_api.ThemeTypography
import com.codeforge.libs.plugin_api.WorkbenchActionLocation
import com.codeforge.libs.plugin_api.WorkbenchContext
import com.codeforge.libs.plugin_api.WorkbenchEvent
import com.codeforge.libs.plugin_api.WorkbenchEventListener
import com.codeforge.libs.plugin_api.WorkbenchPoints
import java.io.File

/** Werkbank-Plugin (API 9): Beiträge an den Andockstellen aus [WorkbenchPoints]. */
class MyPlugin : CodeForgePlugin {
    override fun onLoad(context: PluginContext) {
        val log = context.logger("werkbank")
        val commandId = "{{packageName}}.countKeys"

        // Befehl: erscheint in der Befehlspalette nur, wenn eine JSON-Datei aktiv ist.
        context.register(WorkbenchPoints.COMMAND, object : CommandContribution {
            override val id = commandId
            override val title = "JSON: Schlüssel zählen"
            override val category = "JSON"
            override fun isAvailable(context: WorkbenchContext) = context.languageId == "json"
            override suspend fun run(args: CommandArgs) {
                val path = args.activeFilePath ?: return
                log.info("$path: ${JsonKeys.count(File(path).readText())} Schlüssel")
            }
        })

        // Derselbe Befehl im Kontextmenü des Editors.
        context.register(WorkbenchPoints.ACTION, ActionContribution(commandId, WorkbenchActionLocation.EDITOR_CONTEXT, group = "json"))

        // Farbschema mit Schrift und Formen: Einstellungen → Darstellung → „Aus Erweiterungen“.
        context.register(
            WorkbenchPoints.THEME,
            ThemeContribution(
                id = "fokus",
                label = "Fokus",
                isDark = true,
                colors = mapOf("brand" to 0xFF60A5FA.toInt(), "surface" to 0xFF0F172A.toInt(), "background" to 0xFF0B1120.toInt()),
                typography = ThemeTypography(fontScale = 0.95f, headingWeight = 600),
                shapes = ThemeShapes(extraSmall = 3, small = 4, medium = 6, large = 10, extraLarge = 10),
            ),
        )

        // Layout-Vorlage: aktiv mit "workbench": { "layout": "fokus" } in settings.json oder workspace.json.
        context.register(WorkbenchPoints.LAYOUT, LayoutContribution("fokus", "Fokus", rail = listOf("files", "search", "git")))

        // Ereignisse kommen auf einem Hintergrund-Thread.
        context.register(WorkbenchPoints.EVENTS, WorkbenchEventListener { event ->
            if (event is WorkbenchEvent.FileSaved) log.info("Gespeichert: ${event.path}")
        })
    }

    // Beiträge aus register(...) entfernt die App beim Entladen selbst.
    override fun onUnload() = Unit
}
'''

WORKBENCH_LOGIC = '''package {{packageName}}

/** Reine Logik ohne App-Abhängigkeit: zählt Schlüssel (`"name":`) in JSON-Text, Strings und Escapes beachtet. */
object JsonKeys {
    /** Anzahl der Schlüssel in [json]. */
    fun count(json: String): Int {
        var keys = 0
        var i = 0
        while (i < json.length) {
            if (json[i] == '"') {
                val end = closingQuote(json, i)
                if (end < 0) break
                var j = end + 1
                while (j < json.length && json[j].isWhitespace()) j++
                if (j < json.length && json[j] == ':') keys++
                i = end
            }
            i++
        }
        return keys
    }

    private fun closingQuote(text: String, start: Int): Int {
        var i = start + 1
        while (i < text.length) {
            when (text[i]) {
                '\\\\' -> i++
                '"' -> return i
            }
            i++
        }
        return -1
    }
}
'''

WORKBENCH_TEST = '''package {{packageName}}

import org.junit.Assert.assertEquals
import org.junit.Test

class JsonKeysTest {
    @Test
    fun countsKeysNotValues() = assertEquals(3, JsonKeys.count(\"\"\"{"a": "x:y", "b": {"c": 1}}\"\"\"))

    @Test
    fun handlesEscapes() = assertEquals(1, JsonKeys.count(\"\"\"{"a\\"b": "c"}\"\"\"))
}
'''


UI_CATALOG = '''[versions]
# Wie die App: Compose und Kotlin dürfen nicht neuer sein als in CodeForge (Laufzeit kommt aus der App).
agp = "9.5.3"
kotlin = "2.2.21"
composeBom = "2026.08.00"
composeMaterialIconsExtended = "1.7.3"
coroutines = "1.9.0"
junit = "4.13.2"

[libraries]
androidx-compose-bom = { group = "androidx.compose", name = "compose-bom", version.ref = "composeBom" }
androidx-compose-ui = { group = "androidx.compose.ui", name = "ui" }
androidx-compose-foundation = { group = "androidx.compose.foundation", name = "foundation" }
androidx-compose-material3 = { group = "androidx.compose.material3", name = "material3" }
androidx-compose-material-icons-extended = { group = "androidx.compose.material", name = "material-icons-extended", version.ref = "composeMaterialIconsExtended" }
kotlinx-coroutines-core = { module = "org.jetbrains.kotlinx:kotlinx-coroutines-core", version.ref = "coroutines" }
junit = { module = "junit:junit", version.ref = "junit" }

[plugins]
android-library = { id = "com.android.library", version.ref = "agp" }
kotlin-compose = { id = "org.jetbrains.kotlin.plugin.compose", version.ref = "kotlin" }
'''

UI_BUILD = r'''import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.dsl.KotlinVersion

plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "{{packageName}}"
    compileSdk = 37
    defaultConfig { minSdk = 26 }
    buildFeatures { compose = true }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
        // Nur Kotlin-APIs nutzen, die die Kotlin-Laufzeit der App kennt.
        apiVersion.set(KotlinVersion.KOTLIN_2_1)
        languageVersion.set(KotlinVersion.KOTLIN_2_1)
    }
}

// Alles nur zum Kompilieren: Plugin-API, Oberflächen-API + UI3-Bausteine, Compose und Coroutines stellt die App bereit.
dependencies {
    compileOnly(files("libs/codeforge-plugin-sdk.jar"))
    compileOnly(files("libs/codeforge-plugin-ui-sdk.jar"))
    compileOnly(platform(libs.androidx.compose.bom))
    compileOnly(libs.androidx.compose.ui)
    compileOnly(libs.androidx.compose.foundation)
    compileOnly(libs.androidx.compose.material3)
    compileOnly(libs.androidx.compose.material.icons.extended)
    compileOnly(libs.kotlinx.coroutines.core)
    // Unit-Tests (reine Logik) sehen die Hauptklassen mit, daher dieselben Bibliotheken.
    testImplementation(files("libs/codeforge-plugin-sdk.jar"))
    testImplementation(files("libs/codeforge-plugin-ui-sdk.jar"))
    testImplementation(platform(libs.androidx.compose.bom))
    testImplementation(libs.androidx.compose.ui)
    testImplementation(libs.androidx.compose.foundation)
    testImplementation(libs.androidx.compose.material3)
    testImplementation(libs.androidx.compose.material.icons.extended)
    testImplementation(libs.kotlinx.coroutines.core)
    testImplementation(libs.junit)
}

// d8, build-info.json, optionale Signatur (CF_PLUGIN_SIGNING_KEY) → build/plugin/<id>.zip
extra["pluginOutDir"] = "build/plugin"
apply(from = file("gradle/code-plugin.gradle.kts"))
'''

UI_PLUGIN = '''package {{packageName}}

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.codeforge.core.domain.extension.ide.IdeCommandHandler
import com.codeforge.libs.plugin_api.CodeForgePlugin
import com.codeforge.libs.plugin_api.IdeApi
import com.codeforge.libs.plugin_api.PluginContext
import com.codeforge.libs.plugin_ui_api.PluginSidebarScope
import com.codeforge.libs.plugin_ui_api.PluginSidebarView
import com.codeforge.libs.plugin_ui_api.PluginUiPoints

/**
 * Code-Plugin mit Oberfläche (UI3). Registriert die Seitenleisten-Ansicht „TODOs“ (Symbol in der Seitenleiste des
 * Projekts) und den Befehl „TODOs zählen“. Die Oberfläche steht in [TodoView], die Suche in [TodoScanner].
 */
class MyPlugin : CodeForgePlugin {
    override fun onLoad(context: PluginContext) {
        val ide = context.ide()
        context.register(PluginUiPoints.SIDEBAR, TodoSidebar(ide))
        ide.commands.register("count", "TODOs zählen", IdeCommandHandler {
            val root = ide.files.projectRoot() ?: return@IdeCommandHandler "Kein Projekt geöffnet"
            "${TodoScanner.scan(java.io.File(root)).size} TODO/FIXME im Projekt"
        }, "Mein Plugin")
    }

    override fun onUnload() = Unit
}

/** Seitenleisten-Ansicht: Symbol, Titel und Inhalt. */
private class TodoSidebar(private val ide: IdeApi) : PluginSidebarView {
    override val id = "todos"
    override val title = "TODOs"
    override val icon: ImageVector = Icons.Filled.Checklist

    @Composable
    override fun Content(scope: PluginSidebarScope, modifier: Modifier) = TodoView(scope.projectRoot, ide, modifier)
}
'''

UI_VIEW = '''package {{packageName}}

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckBoxOutlineBlank
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.codeforge.libs.plugin_api.IdeApi
import com.codeforge.ui3.CfBadge
import com.codeforge.ui3.CfColors
import com.codeforge.ui3.CfEmptyState
import com.codeforge.ui3.CfIconButton
import com.codeforge.ui3.CfIconTile
import com.codeforge.ui3.CfListRow
import com.codeforge.ui3.CfPanelHeader
import com.codeforge.ui3.CfSearchField
import com.codeforge.ui3.CfSpace
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Oberfläche im UI3-Stil: Kopf mit Aktion, Suche, Zeilen mit Symbolkachel und Badge, Leerzustand.
 * Dateien liest [TodoScanner] auf [Dispatchers.IO]; die Komposition rechnet nur Filter.
 */
@Composable
fun TodoView(projectRoot: String, ide: IdeApi, modifier: Modifier = Modifier) {
    var query by remember { mutableStateOf("") }
    var todos by remember { mutableStateOf<List<Todo>?>(null) }
    var reload by remember { mutableIntStateOf(0) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(projectRoot, reload) {
        todos = null
        todos = withContext(Dispatchers.IO) { TodoScanner.scan(File(projectRoot)) }
    }
    val shown = remember(todos, query) { TodoScanner.filter(todos.orEmpty(), query) }
    Column(modifier.fillMaxSize().background(CfColors.canvas)) {
        CfPanelHeader("TODOs") {
            CfIconButton(Icons.Filled.Refresh, "Neu laden", onClick = { reload++ })
        }
        CfSearchField(query, { query = it }, "TODOs filtern …", Icons.Filled.Search, Modifier.padding(CfSpace.M))
        when {
            todos == null -> LinearProgressIndicator(Modifier.padding(horizontal = CfSpace.M))
            shown.isEmpty() -> CfEmptyState(title = "Keine TODOs", message = "Im Projekt wurde nichts gefunden.")
            else -> LazyColumn {
                items(shown, key = { it.path + ":" + it.line }) { todo ->
                    CfListRow(
                        title = todo.text,
                        subtitle = File(todo.path).name + ":" + todo.line,
                        leading = { CfIconTile(Icons.Filled.CheckBoxOutlineBlank) },
                        onClick = { scope.launch { ide.editor.open(todo.path, line = todo.line - 1) } },
                    ) {
                        if (todo.fixme) CfBadge("FIXME", CfColors.error)
                    }
                }
            }
        }
    }
}
'''

UI_LOGIC = '''package {{packageName}}

import java.io.File

/** Ein gefundener Eintrag. */
data class Todo(val path: String, val line: Int, val text: String) {
    /** `FIXME` statt `TODO`. */
    val fixme: Boolean get() = text.startsWith("FIXME")
}

/** Sucht TODO/FIXME in Quelltexten – reine Logik ohne Android (siehe src/test). */
object TodoScanner {
    private val SKIP = setOf("build", ".git", ".gradle", ".idea")
    private val EXTENSIONS = setOf("kt", "kts", "java", "xml", "md")
    private val MARK = Regex("(TODO|FIXME)\\\\b.*")
    private const val MAX_RESULTS = 500

    /** Alle Treffer unter [root] (höchstens 500). */
    fun scan(root: File): List<Todo> = root.walkTopDown()
        .onEnter { it.name !in SKIP }
        .filter { it.isFile && it.extension in EXTENSIONS }
        .flatMap { file -> find(file.path, file.readLines()).asSequence() }
        .take(MAX_RESULTS)
        .toList()

    /** Treffer in den Zeilen [lines] einer Datei. */
    fun find(path: String, lines: List<String>): List<Todo> = lines.mapIndexedNotNull { i, line ->
        MARK.find(line)?.let { Todo(path, i + 1, it.value.trim()) }
    }

    /** Treffer, deren Text [query] enthält (leer = alle). */
    fun filter(todos: List<Todo>, query: String): List<Todo> =
        if (query.isBlank()) todos else todos.filter { it.text.contains(query.trim(), ignoreCase = true) }
}
'''

UI_TEST = '''package {{packageName}}

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TodoScannerTest {
    private val lines = listOf("fun a() = 1 // TODO aufräumen", "val b = 2", "// FIXME Absturz bei null")

    @Test
    fun findsTodosWithLineNumbers() {
        val found = TodoScanner.find("A.kt", lines)
        assertEquals(listOf(1, 3), found.map { it.line })
        assertEquals("TODO aufräumen", found[0].text)
        assertTrue(found[1].fixme)
    }

    @Test
    fun filtersIgnoringCase() {
        val found = TodoScanner.find("A.kt", lines)
        assertEquals(1, TodoScanner.filter(found, "absturz").size)
        assertEquals(2, TodoScanner.filter(found, " ").size)
    }
}
'''

UI_MANIFEST = {
    "description": "Seitenleisten-Ansicht „TODOs“ im UI3-Stil (Kopf, Suche, Zeilen, Badges, Leerzustand) und Befehl "
                   "„TODOs zählen“.",
    "apiVersion": 6,
    "minHostVersion": "3.15.0",
    "permissions": ["ui", "commands", "files.read", "editor"],
    "categories": ["tools/navigation"],
    "tags": ["todo", "ui3", "sidebar"],
    "contributes": {
        "commands": [{"id": "count", "title": "TODOs zählen", "category": "Mein Plugin"}],
        "menus": {"commandPalette": [{"command": "count", "when": "projectOpen"}]},
    },
}


def code_files(spec, dst):
    slug = spec[0]
    common = dst / "template/common"
    write(common / "settings.gradle.kts", CODE_SETTINGS)
    write(common / "build.gradle.kts", UI_BUILD if slug == "code-ui" else CODE_BUILD)
    write(common / "gradle/libs.versions.toml", UI_CATALOG if slug == "code-ui" else CODE_CATALOG)
    write(common / ".gitignore", "build/\n.gradle/\n.kotlin/\n*.iml\nlocal.properties\n")
    script = (REPO / "gradle/code-plugin.gradle.kts").read_text(encoding="utf-8")
    script = script.replace('?: "plugins/code/out/${project.name}"', '?: "build/plugin"')
    script = script.replace('rootProject.file("scripts/plugin-sign.py")', 'rootProject.file("gradle/plugin-sign.py")')
    write(common / "gradle/code-plugin.gradle.kts", escape(script))
    shutil.copyfile(REPO / "scripts/plugin-sign.py", common / "gradle/plugin-sign.py")
    sdk = common / "libs/codeforge-plugin-sdk.jar.tpl"
    sdk.parent.mkdir(parents=True, exist_ok=True)
    subprocess.run([sys.executable, str(REPO / "scripts/build_plugin_sdk.py"), str(sdk)], check=True)
    if slug == "code-ui":
        subprocess.run([sys.executable, str(REPO / "scripts/build_plugin_sdk.py"), "--ui",
                        str(common / "libs/codeforge-plugin-ui-sdk.jar.tpl")], check=True)
    pkg = common / "src/main/kotlin/{{packagePath}}"
    if slug == "code-sandbox":
        base = json.loads((REPO / "plugins/code/text-tools/plugin.json").read_text(encoding="utf-8"))
        base.update(description="Editor-Aktionen (Auswahl umkehren, Wörter zählen), Befehl mit Menüs und Tastenkürzel, "
                                "Speicherzähler in der Statusleiste. Läuft in der Sandbox.",
                    apiVersion=5, permissions=["editor", "commands", "events", "ui"], categories=["tools/text"],
                    tags=["text", "sandbox"], minHostVersion="3.5.3", contributes=SANDBOX_CONTRIBUTES)
        write(common / "plugin.json", own_manifest(base, "{{packageName}}.MyPlugin"))
        write(pkg / "MyPlugin.kt", SANDBOX_PLUGIN)
        write(common / "src/test/kotlin/{{packagePath}}/TextTest.kt", SANDBOX_TEST)
    elif slug == "code-ui":
        base = json.loads((TEMPLATES / "code-plugin/plugin.json").read_text(encoding="utf-8"))
        base.update(UI_MANIFEST)
        write(common / "plugin.json", own_manifest(base, "{{packageName}}.MyPlugin"))
        write(pkg / "MyPlugin.kt", UI_PLUGIN)
        write(pkg / "TodoView.kt", UI_VIEW)
        write(pkg / "TodoScanner.kt", UI_LOGIC)
        write(common / "src/test/kotlin/{{packagePath}}/TodoScannerTest.kt", UI_TEST)
    elif slug == "code-workbench":
        base = json.loads((TEMPLATES / "code-plugin/plugin.json").read_text(encoding="utf-8"))
        base.update(description="Werkbank-Beiträge (API 9): Befehl nur für JSON, Editor-Kontextmenü, Farbschema mit "
                                "Schrift und Formen, Layout-Vorlage, Ereignisse.",
                    apiVersion=9, minHostVersion="3.15.19", permissions=["commands", "menus", "project-events"])
        write(common / "plugin.json", own_manifest(base, "{{packageName}}.MyPlugin"))
        write(pkg / "MyPlugin.kt", WORKBENCH_PLUGIN)
        write(pkg / "JsonKeys.kt", WORKBENCH_LOGIC)
        write(common / "src/test/kotlin/{{packagePath}}/JsonKeysTest.kt", WORKBENCH_TEST)
    else:
        base = json.loads((TEMPLATES / "code-plugin/plugin.json").read_text(encoding="utf-8"))
        base["description"] = "Befehl „Zeilen zählen“, Menüeintrag im Dateibaum und Ereignis beim Speichern."
        write(common / "plugin.json", own_manifest(base, "{{packageName}}.MyPlugin"))
        src = (TEMPLATES / "code-plugin/src/main/kotlin/com/example/codeforgeplugin/template/TemplatePlugin.kt").read_text(encoding="utf-8")
        src = src[src.index("package "):]
        src = src.replace("package com.example.codeforgeplugin.template", "package {{packageName}}")
        src = src.replace("class TemplatePlugin", "class MyPlugin")
        src = src.replace("/** Beispiel-Plugin, das als Vorlage für eigene Code-Plugins dient. */",
                          "/** Code-Plugin (API 4): Befehl, Dateibaum-Menüeintrag und Ereignis-Listener. */")
        write(pkg / "MyPlugin.kt", src)


def declarative_files(spec, dst):
    src = TEMPLATES / spec[1]
    common = dst / "template/common"
    copy_tree(src, common / "plugin")
    manifest = json.loads(escape((src / "plugin.json").read_text(encoding="utf-8")))
    write(common / "plugin/plugin.json", own_manifest(manifest))
    write(common / "settings.gradle.kts", 'rootProject.name = "{{projectName}}"\n')
    write(common / "build.gradle.kts", DECL_BUILD)
    write(common / ".gitignore", "build/\n.gradle/\n")


def icon(spec, dst):
    color, mark = spec[7], spec[8]
    W, H, SS = 320, 200, 3
    img = Image.new("RGBA", (W * SS, H * SS), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    light = tuple(int(c + (255 - c) * 0.82) for c in color) + (255,)
    d.rounded_rectangle([20 * SS, 16 * SS, 300 * SS, 184 * SS], radius=22 * SS, fill=light)
    d.rounded_rectangle([110 * SS, 46 * SS, 210 * SS, 146 * SS], radius=24 * SS, fill=color + (255,))
    for font_name in ("DejaVuSans-Bold.ttf", "NotoSansCJK-Bold.ttc"):
        try:
            font = ImageFont.truetype(font_name, (44 if len(mark) <= 2 else 34) * SS)
            break
        except OSError:
            font = ImageFont.load_default(size=40 * SS)
    d.text((160 * SS, 96 * SS), mark, fill=(255, 255, 255, 255), font=font, anchor="mm")
    d.rounded_rectangle([60 * SS, 158 * SS, 260 * SS, 166 * SS], radius=4 * SS, fill=color + (140,))
    img.resize((W, H), Image.LANCZOS).save(dst / "icon.png", optimize=True)


def main():
    for spec in SPECS:
        slug, _, kind, de, en, desc_de, desc_en, _, _, store, _ = spec
        dst = SRC / f"com.codeforge.plugin.plugin-{slug}.template"
        shutil.rmtree(dst, ignore_errors=True)
        dst.mkdir(parents=True)
        if kind == "declarative":
            declarative_files(spec, dst)
            layout = "plugin/plugin.json"
        else:
            code_files(spec, dst)
            layout = "plugin.json"
        write(dst / "template/common/README.md", readme(spec, layout))
        icon(spec, dst)
        manifest = {
            "id": f"com.codeforge.plugin.plugin-{slug}.template",
            "name": f"{de} (Projektvorlage)",
            "version": VERSION,
            "apiVersion": 2,
            "publisher": "codeforge",
            "description": f"Projektvorlage für Plugin-Autoren: {desc_de}. Anpassen, mit ./gradlew packagePlugin bauen, "
                           f"installieren und {'im Store einreichen' if store else 'als ZIP weitergeben'}.",
            "permissions": [],
            "contributes": {"projectTemplates": [{
                "id": f"plugin-{slug}",
                "label": de,
                "description": desc_de,
                "l10n": {"en": {"label": en, "description": desc_en}},
                "path": "template",
                "languages": ["kotlin"],
                "gradleDsl": ["kts"],
                "android": False,
                "icon": "icon.png",
            }]},
        }
        write(dst / "plugin.json", json.dumps(manifest, ensure_ascii=False, indent=2) + "\n")
        print(dst.name)


if __name__ == "__main__":
    main()
