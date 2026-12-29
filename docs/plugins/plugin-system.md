# Plugin-System

Stand: Dezember 2026 · App 3.6.x · Plugin-API **5** (`PluginApiVersion.CURRENT`)

CodeForge Mobile wird über Plugins erweitert. Ein Plugin ist ein ZIP-Archiv mit einer `plugin.json`. Es kann
reine Dateien mitbringen (Farbschemata, Grammatiken, Snippets …), externe Programme anmelden (Sprachserver,
Formatierer, Werkzeuge) oder eigenen Kotlin-Code laufen lassen. Diese Seite beschreibt den Aufbau. Wie man ein Plugin
baut, steht im [Entwickler-Leitfaden](entwickler-leitfaden.md).

## Überblick

```mermaid
flowchart LR
    subgraph Quelle
        S[Store<br/>store.json] --> I
        Z[ZIP per Sideload „+“] --> I
    end
    I[Installieren<br/>Prüfung: Manifest, Zip-Slip,<br/>SHA-256, Signatur] --> R[(Plugin-Verzeichnis<br/>files/plugins/&lt;id&gt;)]
    R --> C[ContributionRepository<br/>deklarative Beiträge]
    R --> L{Code?}
    L -- nein --> C
    L -- "sandbox: true" --> SB[Sandbox-Prozess<br/>:plugin_sandbox]
    L -- Sideload --> AP[App-Prozess<br/>PluginContext + ide()]
    C --> APP[Editor · Terminal · Build · Store · Agent]
    SB --> APP
    AP --> APP
```

## Module

| Modul | Aufgabe |
|---|---|
| `:libs:plugin-api` | Öffentliche API für Code-Plugins (`CodeForgePlugin`, `PluginContext`, `IdeApi`, Editor-/Projekt-SPIs). Binär eingefroren in `libs/plugin-api/api/plugin-api.api`. |
| `:libs:plugin-impl` | Installation, Laden, Registry, Berechtigungsprüfung, eingebaute IDE-Befehle (`IdeBuiltinCommands`), Einstellungen (`PluginSettingsStore`, `IdeConfigStore`). |
| `:libs:plugin-sandbox` | Isolierter Prozess für Store-fähigen Code (`InMemoryDexClassLoader`, Messenger-IPC). |
| `:libs:plugin-ui-api` | Compose-Oberflächen für Plugins (Werkzeugfenster, Bildschirme, Seitenleiste, Einstellungen); bringt `:libs:ui3-kit` mit. |
| `:core:domain` (`extension`) | Manifest-Modell, `PluginApiVersion`, `PluginPermissions`, Beitragstypen. |
| `:feature:plugins` | Plugin-Verwaltung (Liste, Problem-Marker, Dialoge, Einstellungsseiten aus dem Manifest). |
| `:feature:settings/store` | Store in der App (Vollansicht und Seitenleiste „Plugins“), Installer inkl. Voraussetzungen. |
| `plugins/code/*` | Mitgelieferte Code-Plugins (IDE-Werkzeugkasten, String-Editor, REST-Client, SQLite-, Daten-Viewer, Markdown-Vorschau, Gradle-Tasks, Text-Tools …). |
| `plugins/templates/*`, `plugins/project-templates` | Vorlagen je Plugin-Art; in der App als „Plugin · …“-Projektvorlagen. |
| `store-site/` | Web-Store und Katalog (`store.json`), Repo `scto/codeforge-store`. |

## Drei Vertrauensstufen

| Stufe | Installation | Läuft in | Kann |
|---|---|---|---|
| **Deklarativ** | Store oder Sideload | – (nur Dateien) | Farbschemata, Icon-/Terminal-Themes, Sprachpakete, Grammatiken, Snippets, Sprachserver, Formatierer, Werkzeuge, Projektvorlagen, Bundles |
| **Sandbox-Code** (`"sandbox": true`) | Store oder Sideload | eigener Prozess ohne Rechte, ohne Netz | Editor-Beiträge (Aktionen, Schnellkorrekturen, Vervollständigung, Hover, Definition, Verwendungen, Umbenennen), aus API 5 Befehle, Ereignisse, Statusleiste |
| **Code im App-Prozess** | nur Sideload, mit Bestätigung | App-Prozess | volle API 1–5 je nach Berechtigung, inkl. Compose-Oberflächen |

Die Plugin-Ansicht zeigt bei Code-Plugins Signatur (`signer`), Herkunft (`build-info.json`) und alle Berechtigungen.

### Sicherheits-Scan beim Sideload

Vor jeder Installation aus dem Speicher liest die App das Archiv statisch (`PluginSecurityScanner`, `:core:domain`) –
ohne etwas auszuführen:

| Quelle | Geprüft | Beispiele |
|---|---|---|
| DEX-Code (`*.dex`) | aufgerufene APIs je Methode des Plugins | Netzwerk (OkHttp, Ktor, HttpURLConnection, Sockets), Prozesse (`Runtime.exec`, `ProcessBuilder`), nachgeladener Code (`DexClassLoader`), native Bibliotheken, Reflection, `sun.misc.Unsafe`, App-Installation/Geräteverwaltung, Zwischenablage, Standort/Telefon/Konten, Content-Provider, Löschen von Dateien |
| Skripte (`.py`, `.sh`, `.js` …) | Zeilen | Prozesse, Netzwerk, `curl … \| sh`, `rm -rf` außerhalb des Projekts, `eval`/`exec`, Zugriff auf `/data/data`, `.ssh`, Schlüssel |

Gewichte: **Hinweis** (üblich, z. B. ein Sprachserver lädt Updates), **Warnung** (genauer ansehen: Prozesse, Reflection,
native Bibliotheken), **Gefahr** (selten legitim: nachgeladener Code, `curl | sh`, App-Installation). Gibt es Funde,
zeigt ein Dialog sie mit Fundstelle (`Klasse#Methode` bzw. `datei:zeile`); installiert wird erst nach „Installieren“.
Aufrufe aus mitgelieferten Bibliotheken (Kotlin, kotlinx, AndroidX, R8-Desugaring, OkHttp …) werden nur gezählt – sie
sagen nichts über das Plugin selbst. Der Scan ergänzt VirusTotal (falls eingeschaltet) und ersetzt keine Code-Prüfung.

## Beitragsarten (`contributes`)

| Schlüssel | Wirkung | Store-Kategorie |
|---|---|---|
| `colorThemes` | Farbschema der App und des Editors | `theme` |
| `terminalThemes` | Farbschema des Terminals | `theme` |
| `iconThemes` | Datei-Symbole (Dateibaum, Tabs, Suche, Git) | `icons` |
| `languagePacks` | Übersetzung der Oberfläche | `language` |
| `grammars` | TextMate-Grammatik für Dateien ohne eingebaute Hervorhebung | `grammar` |
| `snippets` | Code-Schnipsel je Sprache | `snippets` |
| `lspServers` | Sprachserver (Programm + Sprachen); Einstellungen über `settings` | `lsp` |
| `formatters` | Formatierer (stdin → stdout) | `formatter` |
| `tools` | Werkzeuge im PT-Menü des Dateibaums (braucht `shell`) | `tool` |
| `projectTemplates` | Vorlagen im Projekt-Assistenten | `template` |
| `extensionPack` | Bundle aus mehreren Plugins | `bundle` |
| `requires` | Voraussetzungen (Pakete), werden nach Bestätigung installiert | – |
| `settings` | Deklarative Einstellungsseite (Pflichtfelder lösen roten Marker aus) | – |
| `features` | Schaltet App-Funktionen frei (z. B. `debugger`) | – |
| `agentTools`, `mcpServers` | Werkzeuge und MCP-Server für den KI-Agenten (Sideload) | – |
| `commands`, `menus`, `keybindings` | Befehle, Menüeinträge, Tastenkürzel (Code-Plugins); ab API 6 mit Suchbegriffen und Bedingungen | `plugin` |
| `toolchains` | Benannte Toolchain (Ordner + Umgebung, z. B. JDK), nutzbar von Sprachservern, Werkzeugen, Formatierern aller Plugins (API 6) | – |
| `treeSitterGrammars` | Tree-sitter-Parser (`.so` je ABI) + Queries; Berechtigung `native`, nur Sideload (API 6) | – |

Feldreferenz: [Manifest-Referenz](manifest-referenz.md).

## API-Versionen

| API | Neu |
|---|---|
| 1 | nur `id`, `name`, `version`, `entryPointClass` – für Code-Plugins seit 3.4.0 entfernt |
| 2 | `contributes`, `permissions`, Befehle, Menüs, Datei-/Git-Ereignisse |
| 3 | Editor-Aktionen, Schnellkorrekturen, Vervollständigung, Hover, Ausführen/Tests, Oberflächen, Benachrichtigungen |
| 4 | Projekt-/Build-Dienst, Plugin-Dienste, Vorschauen, `activationEvents`, Katalogangaben (`categories`, `tags`), Signaturen |
| 5 | `PluginContext.ide()`: Befehle, Ereignisbus, App-Einstellungen, Editor, Dateien, Git, Navigation, Statusleiste; Compose-Oberflächen über `:libs:plugin-ui-api` |
| 6 | `toolchains`, `treeSitterGrammars` (Berechtigung `native`); Einstellungen mit `group`/`icon`/`order`, `pattern`, `step`; Befehle mit `keywords`, `requiresActiveFile`, `requiresSelection`. Die Code-API (`:libs:plugin-api`) ist unverändert. |
| 7 | Zeilenhinweise im Editor (App 3.14) |
| 8 | Textfärbungen und „Projekt öffnen“ (App 3.15) |
| 9 | Werkbank aus Beiträgen: Editor-Anbieter, Editor-Ansichten, Status-/Auswahlleiste, eigene Werkzeugleiste (Entwurf) |
| 10 | Orte für Plugin-Ansichten in Seitenleiste und Panels |
| 11 | KI der App für Plugins (`ide.ai`, Berechtigung `ai`; App 3.15.34) |

Ein Manifest mit einer höheren `apiVersion`, als die App kennt, wird abgelehnt. Details: [API-Referenz](api-referenz.md).

## Berechtigungen

Code-Plugins müssen jede Schnittstelle im Manifest anfordern; unbekannte Werte lehnen die Installation ab.
`commands`, `menus`, `file-events`, `git-events`, `shell`, `lsp`, `agent`, `editor`, `build-events`,
`project-events`, `ui`, `run`, `notifications`, ab API 4 `project`, `build`, `network`, ab API 5
`commands.execute`, `events`, `settings.read`/`settings.write`, `files.read`/`files.write`, `git.read`/`git.write`,
ab API 6 `native` (Tree-sitter-Bibliotheken).
Sandbox-Plugins erhalten `editor` sowie aus API 5 `commands`, `events` und `ui` (Statusleiste, Befehle mit Menüs) –
siehe [API-Referenz, Abschnitt 6.1](api-referenz.md).

## Lebenszyklus

1. **Installieren:** ZIP prüfen (Manifest, IDs, Pfade ohne `..`, Zip-Slip), bei Store-Einträgen SHA-256, optional
   Signatur. Code wird schreibgeschützt abgelegt (Android 14+).
2. **Voraussetzungen:** `requires` und Programme von Sprachservern werden nach der Installation nachinstalliert.
3. **Aktivieren:** deklarative Beiträge wirken sofort (`ContributionRepository`); Code-Plugins laden nach
   `activationEvents` (`onStartup`, `onLanguage:<id>`, `onFileOpen:<muster>`, `onProject:<datei>`).
4. **Laufzeit:** Befehle, Abos, Statuseinträge und Oberflächen räumt der Host beim Entladen selbst ab.
5. **Probleme** erscheinen als roter Marker: fehlendes Programm, leere Pflicht-Einstellung, Inkompatibilität,
   fehlende Bundle-Mitglieder, nicht geladener Code.

## Einstellungen

Seiten erscheinen in der Einstellungsübersicht, ab API 6 eingeordnet nach `group` (Darstellung, Sprachen, Build,
Werkzeuge, System), sonst unter „Plugin-Einstellungen“. Reihenfolge der Werte (spätere gewinnt): Standard des Plugins < Plugin-Seite in der App < `~/.codeforge/settings.json`
(`plugins.<id>`) < `<projekt>/.codeforge/workspace.json`. Siehe [Konfigurationsdateien](../dev/konfigurationsdateien.md).

## Oberflächen (UI3)

Code-Plugins mit `ui` zeichnen über `PluginPanel.Content(host: PanelHost, modifier)` bzw. die Fenster-Schnittstellen in
`PluginWindows.kt` in Compose und erben das App-Theme. Die
Bausteine aus `com.codeforge.ui3` (`CfPanelHeader`, `CfListRow`, `CfCard`, `CfTabs`, `CfChip`, `CfSearchField`,
`CfEmptyState` …) stehen Plugins im Repo zur Verfügung. Regeln und Prüfliste: [Plugin-Oberflächen](oberflaechen-ui3.md).
Das externe SDK enthält die Bausteine noch nicht (zurückgestellt, siehe `docs/design/UI3-MIGRATIONSPLAN.md`).

## Store

* **In der App:** Einstellungen → Store (Vollansicht) oder Seitenleiste „Plugins“. Direktinstallation braucht eine
  HTTPS-`downloadUrl` und `sha256`. Code-Plugins ohne Sandbox gibt es nur als Download für den Sideload.
* **Web:** <https://scto.github.io/CodeForgeMobile/store/> – derselbe Katalog.
* **Veröffentlichen:** Einreichung über das Repo `scto/codeforge-store`; siehe Leitfaden, Abschnitt „Verteilen“.

## Sicherheit

* Zip-Slip-Prüfung, kanonische Pfade, schreibgeschützter Code.
* Store: nur deklarative und Sandbox-Plugins; Archive mit `.dex/.jar/.so/.apk/.sh` außerhalb der Sandbox-Regeln werden
  abgelehnt.
* Code im App-Prozess hat die Rechte der App – nur aus vertrauenswürdiger Quelle installieren.
* Signaturen: [Plugin-Signaturen](signaturen.md).

## Weiter

* [Entwickler-Leitfaden](entwickler-leitfaden.md) – Schritt für Schritt zum eigenen Plugin
* [Beispiele](beispiele.md) – sechs ausgearbeitete Plugins von Farbschema bis LSP-Hybrid
* [Plugin-Liste](katalog.md) – alle Plugins im Katalog
