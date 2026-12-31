# Entwickler-Leitfaden: Plugins für CodeForge Mobile

Dieser Leitfaden führt vom leeren Projekt bis zum veröffentlichten Plugin. Den Aufbau des Systems beschreibt
[Plugin-System](plugin-system.md), alle Manifest-Felder stehen in der [Manifest-Referenz](manifest-referenz.md),
die Code-Schnittstellen in der [API-Referenz](api-referenz.md).

## 1. Welche Art brauche ich?

```mermaid
flowchart TD
    A[Was soll das Plugin tun?] --> B{Nur Farben, Symbole,<br/>Texte, Grammatik, Snippets?}
    B -- ja --> D[Deklarativ<br/>kein Code]
    B -- nein --> C{Externes Programm<br/>anbinden?}
    C -- "Sprachserver / Formatierer / Werkzeug" --> D
    C -- nein --> E{Nur Text im Editor<br/>verändern oder ergänzen?}
    E -- ja --> F[Sandbox-Code<br/>Store-fähig]
    E -- nein --> G[Code im App-Prozess<br/>Oberflächen, Dateien, Git, Build<br/>nur Sideload]
```

| Ziel | Art | Vorlage |
|---|---|---|
| Farbschema für App und Editor | deklarativ | Plugin · Farbschema |
| Datei-Symbole | deklarativ | Plugin · Icon-Paket |
| Terminal-Farben | deklarativ | Plugin · Terminal-Farbschema |
| Übersetzung der Oberfläche | deklarativ | Plugin · Sprachpaket |
| Hervorhebung für neue Dateitypen | deklarativ | Plugin · Grammatik |
| Code-Schnipsel | deklarativ | Plugin · Snippets |
| Sprachserver | deklarativ (+ `requires`) | Plugin · Sprachserver |
| Formatierer | deklarativ | Plugin · Formatierer |
| Werkzeug im Dateibaum (Skript) | deklarativ, nur Sideload | Plugin · Werkzeug |
| Projektvorlage | deklarativ | Plugin · Projektvorlage |
| Paket aus mehreren Plugins | deklarativ | Plugin · Bundle |
| Werkzeuge für den KI-Agenten | deklarativ, nur Sideload | Plugin · Agent-Werkzeug |
| Editor-Aktionen, Vervollständigung, Hover | Sandbox-Code | Plugin · Code (Sandbox) |
| Eigene Oberflächen, Dateien, Git, Build | Code im App-Prozess | Plugin · Code |

## 2. Projekt anlegen

**Auf dem Telefon:** Projekt-Assistent → Vorlage „Plugin · …“. Die Vorlage enthält `plugin.json`, Beispielinhalt,
ein Build-Skript und – bei Code-Plugins – das Plugin-SDK als `libs/codeforge-plugin-sdk.jar`.

**Im Repo:** Ordner aus `plugins/templates/` kopieren (deklarativ) oder ein Modul unter `plugins/code/` nach dem Muster
der vorhandenen anlegen (Code mit Oberfläche).

Aufbau eines Archivs:

```text
mein-plugin.zip
├── plugin.json          Pflicht
├── themes/…  grammars/… snippets/… l10n/…   Inhalte deklarativer Beiträge
├── classes.dex          nur Code-Plugins
├── signature.json       optional (Signatur)
└── build-info.json      optional (Herkunft)
```

## 3. Das Manifest

```json
{
  "id": "com.example.nord",
  "name": "Nord",
  "version": "1.0.0",
  "apiVersion": 5,
  "publisher": "example",
  "description": "Kühles Farbschema",
  "categories": ["themes/dark"],
  "tags": ["dark", "blue"],
  "contributes": {
    "colorThemes": [{ "id": "nord", "label": "Nord", "uiTheme": "dark", "path": "themes/nord.json" }]
  }
}
```

Regeln:

* `id` eindeutig, eigener Namensraum (`com.<du>.…`); `com.codeforge.*` ist für mitgelieferte Plugins reserviert.
* `version` als SemVer; jedes Update braucht eine höhere Version.
* Pfade relativ zum Plugin, ohne `..` und ohne führenden `/`.
* Code-Plugins: `entryPointClass` und genau die nötigen `permissions`.
* `activationEvents` sparsam: lieber `onLanguage:kotlin` als `onStartup`.

## 4. Deklarative Plugins

1. Inhalt anlegen (Theme-JSON, `.tmLanguage.json`, Snippet-JSON …) – Formate siehe Manifest-Referenz.
2. Bauen: `python3 plugins/templates/build.py <ordner>` → ZIP mit SHA-256 (auf dem Telefon: Build-Knopf der Vorlage).
3. Installieren: Plugins → „+“ → ZIP wählen.
4. Prüfen: Einstellungen → Darstellung (Farbschema), Dateibaum (Symbole), Editor (Grammatik, Snippets).

Sprachserver und Formatierer melden ein Programm an. Was installiert sein muss, gehört nach `requires`:

```json
"requires": [{ "manager": "pkg", "name": "zls", "check": "zls" }],
"lspServers": [{ "id": "zls", "label": "ZLS", "languages": ["zig"], "command": ["zls"] }]
```

## 5. Code-Plugins

### 5.1 Einstieg

```kotlin
class HelloPlugin : CodeForgePlugin {
    override fun onLoad(context: PluginContext) {
        val ide = context.ide()
        ide.commands.register("hello", "Hallo sagen", IdeCommandHandler { args ->
            ide.statusBar.set("greeting", "Hallo ${args["name"] ?: "Welt"}")
            null
        })
    }
    override fun onUnload() = Unit   // Befehle, Abos, Statuseinträge räumt der Host ab
}
```

```json
{ "id": "com.example.hello", "name": "Hello", "version": "1.0.0", "apiVersion": 5,
  "entryPointClass": "com.example.hello.HelloPlugin",
  "permissions": ["commands", "ui"], "activationEvents": ["onStartup"] }
```

### 5.2 Sandbox oder App-Prozess?

| | Sandbox (`"sandbox": true`) | App-Prozess |
|---|---|---|
| Installation | Store und Sideload | nur Sideload, mit Bestätigung |
| Berechtigungen | `editor`; API 5: `commands`, `events`, `ui` (Statusleiste) | alle |
| Größe | DEX ≤ 900 KB | – |
| Antworten | asynchron, Zeitlimit 30 s | direkt |
| Beispiel | `plugins/code/text-tools`, `plugins/code/session-stats` | `plugins/code/ide-showcase` |

### 5.3 Beiträge

Befehle, Menüs (`contributes.menus`), Tastenkürzel (`keybindings`), Bedingungen (`when`), Editor-Aktionen,
Schnellkorrekturen, Vervollständigung, Hover, Definition/Verwendungen/Umbenennen, Ausführen/Tests, Statusleiste,
Werkzeugfenster und Bildschirme. Ausgearbeitete Beispiele mit vollständigem Code: [Beispiele](beispiele.md).

### 5.4 Oberflächen

Werkzeugfenster und Bildschirme sind Compose (`:libs:plugin-ui-api`, Berechtigung `ui`; `PluginPanel`, Werkzeugfenster, Bildschirme, Seitenleiste). Sie erben das App-Theme. Für
Plugins im Repo gilt das UI3-Design:

```kotlin
@Composable
override fun Content(host: PanelHost, modifier: Modifier) {
    Column(modifier) {
        CfPanelHeader("TODOs") { CfIconButton(Icons.Filled.Refresh, "Neu laden", onClick = { reload() }) }
        if (items.isEmpty()) CfEmptyState(title = "Keine TODOs") else
            LazyColumn { items(items) { CfListRow(title = it.text, subtitle = it.file) } }
    }
}
```

Regeln: keine Hex-Farben, Kopf mit `CfPanelHeader`, Touch-Ziele ≥ 48 dp, Text ≥ 11 sp, Leer- und Fehlerzustand,
keine Arbeit in der Komposition. Details: [Plugin-Oberflächen](oberflaechen-ui3.md).

### 5.5 Bauen

```bash
./gradlew :plugins:code:<modul>:packagePlugin      # im Repo → plugins/code/out/<modul>/<id>.zip
./gradlew :plugins:code:<modul>:testDebugUnitTest
```

Auf dem Telefon baut die Vorlage über Gradle im Terminal (`./gradlew packagePlugin`).

**Eigene Bibliotheken mitliefern (ab App 3.15.36):** Was die App nicht selbst enthält, kommt in die Konfiguration
`pluginLib`. Das Skript dext die Jars (inkl. transitiver Abhängigkeiten) und legt sie samt Ressourcen als
`libs/runtime.jar` ins ZIP; die App lädt sie hinter `classes.dex`. `apply(from = …code-plugin.gradle.kts)` muss dann
**vor** `dependencies` stehen, und `minHostVersion` mindestens `3.15.36` sein. Beispiel: `plugins/code/decompiler`.

```kotlin
apply(from = rootProject.file("gradle/code-plugin.gradle.kts"))

dependencies {
    compileOnly(project(":libs:plugin-api"))
    "pluginLib"("org.benf:cfr:0.152")
}
```

Gleichnamige `META-INF/services`-Dateien mehrerer Bibliotheken werden nicht zusammengeführt (die erste gewinnt) –
Dienste dann im Code fest anmelden. Bibliotheken, die auch die App enthält, lädt der Classloader aus der App.

### 5.x Werkbank-Beiträge (API 9, Entwurf)

Befehle mit eigener Verfügbarkeit, Menüeinträge, Farbschemata, Layout-Vorlagen und Werkbank-Ereignisse meldet ein
Code-Plugin über `context.register(WorkbenchPoints.…, …)` an. Vollständiges Beispiel:
`docs/plugins/beispiel-werkbank/README.md`, Referenz: `docs/plugins/api-referenz.md`, Abschnitt 5c.

## 6. Testen

1. **Statisch:** Manifest gegen die Referenz prüfen; im Repo prüft `TemplatesValidTest` alle Vorlagen mit den echten
   Parsern.
2. **Gerät:** ZIP per „+“ installieren, Plugin-Ansicht auf roten Marker prüfen (fehlendes Programm, Pflicht-Einstellung,
   Inkompatibilität), Funktion hell und dunkel ausprobieren.
3. **Protokoll:** Fehler beim Laden stehen in der Meldungsleiste und im IDE-Protokoll (`.cfm/cfm-JJJJ-MM-TT.log` im Projektordner-Stamm).

Checkliste vor dem Verteilen:

- [ ] `id` eigener Namensraum, `version` erhöht
- [ ] nur nötige Berechtigungen, `activationEvents` gesetzt
- [ ] keine absoluten Pfade, keine Geheimnisse im Archiv
- [ ] Oberflächen: UI3-Regeln erfüllt
- [ ] optional signiert ([Plugin-Signaturen](signaturen.md))

## 7. Verteilen

| Weg | Für | Ablauf |
|---|---|---|
| Sideload | alle Arten | ZIP weitergeben; Installation über Plugins → „+“ |
| Store | deklarativ und Sandbox-Code | Issue-Formular „Plugin einreichen“ im Repo `scto/codeforge-store` mit ZIP; der Workflow prüft Archiv, Manifest und Store-Regeln und meldet das Ergebnis; nach Durchsicht wird das Plugin in den Katalog übernommen |
| Store als Download | Code im App-Prozess | erscheint im Store als „Sideload“ mit Download-Link |

Store-Regeln (automatisch geprüft): gültige Pfade und JSON, ID/Version passend zum Formular, keine `com.codeforge.`-ID,
kein Code außer Sandbox-`classes.dex`, keine `.sh`- oder Agent-Werkzeuge, höhere Version bei Updates.

## 8. Aktualisieren und Kompatibilität

* Version erhöhen, neues ZIP installieren oder einreichen – Einstellungen des Plugins bleiben erhalten.
* `apiVersion` nur so hoch wie nötig: Eine App, die die Version nicht kennt, lehnt das Plugin ab.
* Code-Plugins mit API 1 werden seit App 3.4.0 nicht mehr geladen.
* Die SDK-API ist binär eingefroren (`libs/plugin-api/api/plugin-api.api`); Änderungen sind nur additiv.

## 9. Fehlersuche

| Problem | Ursache / Lösung |
|---|---|
| Installation abgelehnt | unbekannte Berechtigung, ungültige `id`, Pfad mit `..`, `apiVersion` zu hoch |
| Roter Marker „Programm fehlt“ | `requires` ergänzen oder Paket im Terminal installieren |
| Plugin lädt nicht | `entryPointClass` falsch, Klasse nicht im DEX, Ausnahme in `onLoad` (Protokoll) |
| Sandbox: `PluginPermissionException` | Bereich steht in der Sandbox nicht zur Verfügung (Tabelle 5.2) |
| Oberfläche fehlt | Berechtigung `ui` fehlt oder Plugin läuft in der Sandbox |

## 10. Referenz

| Thema | Seite |
|---|---|
| Aufbau des Systems | [Plugin-System](plugin-system.md) |
| Alle Manifest-Felder | [Manifest-Referenz](manifest-referenz.md) |
| Code-Schnittstellen (API 2–5) | [API-Referenz](api-referenz.md) |
| Ausgearbeitete Beispiele | [Beispiele](beispiele.md) |
| UI3-Regeln für Oberflächen | [Plugin-Oberflächen](oberflaechen-ui3.md) |
| Signaturen | [Plugin-Signaturen](signaturen.md) |
| Alle Plugins im Katalog | [Plugin-Liste](katalog.md) |
| KDoc der API | [API-Referenz (Dokka)](../api/index.html) |
