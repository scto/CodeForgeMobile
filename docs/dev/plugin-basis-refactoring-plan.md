# Refactoring-Plan: CodeForgeMobile auf eine Plugin-Basis

Stand: 2026-12-19. Ziel: Wie bei VS Code soll die App aus einem schlanken Kern und Erweiterungen bestehen. Editor,
Befehle, Ereignisse, Aktionen, Themes, Layout und Funktionen laufen über dieselben Schnittstellen wie
Drittanbieter-Plugins. Ein Editor lässt sich dadurch austauschen, und ein Editor kann als Community-Plugin erscheinen.

Dieser Plan baut auf dem Ist-Zustand auf. Er ersetzt nichts, was bereits funktioniert.

## 1. Ist-Zustand

Bereits vorhanden:

- Plugin-API in Stufen (API 5: Einstellungsseiten, API 6: Gruppen und Symbole). Manifest mit `categories`, `tags`,
  `requires`, `contributes` (`lspServers`, `formatters`, `grammars`, `commands`, `settings`).
- Befehlssystem `cfm.*` mit Verfügbarkeit (`CommandAvailability`, `CommandScene`), Befehlspalette.
- Sprach-Suiten als Plugins, Sprachserver-Auflösung über mehrere Ebenen.
- Plugin-UI über Compose (`PluginPanel`, `codeforge-plugin-ui`) mit UI3-Bausteinen.

Noch fest verdrahtet:

- Der Editor ist direkt an `:feature:editor` (Sora-Fork) gebunden. Er ist nicht über eine Schnittstelle austauschbar.
- Die Arbeitsbereichs-Shell (Rail, Panels, Editor-Tabs, unteres Panel) liegt in `:app`
  (`ProjectWorkspaceRoute`) und kennt seine Bereiche direkt.
- Befehle und Aktionen werden in `IdeBuiltinCommands` zentral registriert, nicht durch Beiträge.
- Themes sind an das App-Theme gekoppelt, nicht als eigene Beiträge.

## 2. Zielbild

Ein Kern (`:core`, `:libs:plugin-api`) stellt Schnittstellen bereit. Alles Sichtbare ist ein Beitrag:

| Beitragsart | Schnittstelle (Vorschlag) | Heute |
|---|---|---|
| Editor | `EditorProvider` (Text, Cursor, Auswahl, Ereignisse) | fest: `:feature:editor` |
| Befehl | `CommandContribution` mit Verfügbarkeit | `IdeBuiltinCommands` + `cfm.*` |
| Aktion / Menü | `ActionContribution` (Ort, Symbol, Bedingung) | verstreut in Screens |
| Ansicht (Panel) | `ViewContribution` (Rail-Eintrag, Inhalt) | `DrawerSection` fest |
| Theme | `ThemeContribution` (Farben, Typografie, Formen) | `ThemeEngine` |
| Layout | `LayoutContribution` (Anordnung der Bereiche) | fest |
| Sprache / Sprachserver | `LanguageContribution` | Suiten, `lsp.json` |
| Ereignis | `EventBus` (Datei geöffnet, Workspace gewechselt, Build fertig) | teils über `IdeProgressRegistry` |

Der Kern kennt keinen konkreten Editor, kein konkretes Theme und keine konkrete Ansicht.

## 3. Entscheidungen (aus der Rückfrage)

Die Fragen zu Gruppierung und Beschreibungen sind nach dem Vorbild des VS-Code-Marktplatzes beantwortet:

1. **Mehrfach einordnen.** Ein Plugin kann in mehreren Kategorien stehen, wie in VS Code (`categories` ist eine Liste).
   Die Kategorie wird nicht auf ein einziges Tag reduziert.
2. **Kategorien aus fester Liste, Tags frei.** VS Code nutzt eine feste Liste von 17 Kategorien und freie `keywords`
   (bis 30), die der Marktplatz als Tags anzeigt. CodeForge übernimmt das: Kategorien aus der Store-Taxonomie
   (`store-site/taxonomy.py`), Tags frei aus dem Manifest.
3. **Beschreibungen aus dem Paket.** VS Code nimmt die Kurzbeschreibung aus `description` im Manifest und die
   ausführliche Beschreibung aus der `README.md` im Paket. CodeForge übernimmt das: Kurztext aus dem Manifest,
   ausführlicher Text aus einer Markdown-Datei im Plugin-Paket (Vorschlag `docs/`-Datei, ersatzweise Strings).
   Kategorie-Texte kommen aus der Taxonomie (je Kategorie ein Kurz- und ein Langtext).

Offen und zu klären: ob die Kategorie-Texte in den Strings (de/en, Fallback) oder in der Taxonomie liegen. Empfehlung:
Taxonomie, weil sie auch der Web-Store nutzt.

## 4. Phasen

Jede Phase ist ein eigener Commit mit CHANGELOG-Eintrag. Jede Phase läuft grün durch Compile, Detekt und Tests.

**Phase 0: Schnittstellen festlegen (nur Dokument und Typen).**
Beitragsarten und Lebenszyklus in `:libs:plugin-api` als Typen definieren, ohne die App umzustellen. Ergebnis:
API-Stufe 9 als Entwurf (API 7 und 8 sind schon vergeben: Zeilenhinweise, Textfärbungen). Kein Verhaltenswechsel.

**Phase 1: Befehle und Aktionen als Beiträge.**
`IdeBuiltinCommands` registriert nur noch die Kernbefehle. Die übrigen laufen über `CommandContribution`. Die
Befehlspalette fragt nur Beiträge ab, deren Verfügbarkeit erfüllt ist. Ergebnis: die Palette zeigt nie Befehle eines
fehlenden Werkzeugs.

**Phase 2: Ansichten und Rail als Beiträge.**
`DrawerSection` wird durch `ViewContribution` ersetzt. Die Reihenfolge und Sichtbarkeit kommen aus dem Layout. Die
Shell bleibt in `:app`, kennt aber nur noch Beiträge.

**Phase 3: Editor anpassbar (neu gefasst, Dezember 2026).**
Ziel ist nicht in erster Linie ein austauschbarer Editor, sondern eine Werkbank, die ein Plugin komplett umstylen
kann (z. B. wie VS Code oder Android Studio), und ein Editor mit vollständigen Sprachfunktionen.

- **3a – Inlay-Hinweise und Hover wie Android Studio (Sora, erledigt):** vollständige LSP-Unterstützung
  (Beschriftungsteile mit Ziel/Tooltip, `textEdits`, `inlayHint/resolve`, `workspace/inlayHint/refresh`), Darstellung
  je Art (Typ, Parameter, Ressource), Ressourcenwerte aus `res/values*` für XML/Kotlin/Java, Hover mit allen
  Übersetzungen, Schalter je Art in `settings.json → editor`.
- **3b – Werkbank-Stile als Plugins (erledigt):** `contributes.workbenchStyles` bündelt Farbschema (alle Flächen +
  TextMate-Theme), Icon-Theme, Editor-Einstellungen (Schrift, Größe, Zeilenabstand, Cursor, Zeilennummern, Minimap …)
  und Rail-Anordnung. Anwenden unter Einstellungen → Erscheinungsbild → Werkbank-Stil; der aktive Stil steht in
  `settings.json → workbench.style`. Mitgeliefert (Store): „VS Code“ und „Android Studio“ (`plugins/styles/`).
- **3c – Editor als Beitrag:** `EditorProvider` (API 9) mit Sora als Standard. Der zweite Editor aus
  `scto/xedit-app` wird zuerst fest eingebaut und umschaltbar (eigene Module, UI3-Design), mit Hover und
  Inlay-Hinweisen wie in Sora; später lässt er sich in ein Plugin verschieben. Editor-Ereignisse (Öffnen, Ändern,
  Speichern, Cursor) gehen über den `EventBus`.
  - *Stand 3c, Teil 1 (erledigt):* `EditorSurface` als Schnittstelle zwischen `EditorController` und Widget
    (Sora: `SoraEditorSurface`, xedit: `XEditEditorSurface`); xedit-Module unter `libs/xedit-*` (Original-Stil, ohne
    Detekt); `XEditCodeEditor` mit TextMate-Färbung (`TextMateLineStyler`, tm4e wie Sora) und Theme-Farben;
    Umschalter `editor.engine`.
  - *Stand 3c, Teil 2 (erledigt):* Diagnosen (`SquiggleSpan`), Inlay-Hinweise mit echtem Platz in der Zeile
    (`InlayHints` in `TextMetrics`: Messung, Umbruch, Cursor, Auswahl, Antippen), Hover-Karte über
    `HoverPopupLayer(anchorOf, frameKey)`, Tipp auf Hinweise; gleiche Daten wie Sora (LSP + Android-Ressourcen).
  - *Stand 3c, Teil 3 (erledigt):* Vervollständigung im xedit-Editor (`XEditCompletion`, `SnippetText`) mit
    denselben Quellen wie Sora.
  - *Stand 3c, Teil 4 (erledigt):* UI3-Farben für die Fenster des xedit-Editors (`PopupPalette`), Suchtreffer.
  - *Stand 3c, Teil 5 (erledigt):* Haltepunkte, angehaltene Zeile und Git-Rand im xedit-Editor (`XEditGutter`).
  - *Stand 3c, Teil 6 (erledigt):* Haltepunkt bearbeiten per langem Druck im xedit-Rand; eingebaute Editoren als
    `EditorProvider` (`BuiltinEditors`: `cfm.editor.sora`, `cfm.editor.xedit`, Sitzung auf der Datei).
  - *Stand 3c, Teil 7 (erledigt):* Plugin-Editoren zeichnen selbst: `EditorProvider.contentId` → `PluginEditorView`
    (`PluginUiPoints.EDITOR_VIEW`, `PluginEditorScope` mit Pfad und Sitzung). „Öffnen mit …“ im Dateibaum listet alle
    Editoren (Sora, xedit, Plugins); Vorrang ≥ 2 öffnet direkt (`OpenWithHost`). Erstes Beispiel: Hex-Editor 1.1.0.
  - *Entscheidung:* xedit bleibt eingebaut. Er hängt an App-Interna (TextMate, LSP-Vervollständigung, Diagnosen,
    Haltepunkte), die die Plugin-API nicht anbietet; als Plugin müsste er diese doppelt mitbringen. Er ist als
    `EditorProvider` angemeldet und über „Öffnen mit …“ wählbar.

**Phase 4: Themes und Layout als Beiträge.**
`ThemeContribution` übernimmt Farben, Typografie und Formen aus `ThemeEngine` und `:core:designsystem`. Ein Layout ist
eine Datei oder ein Beitrag, der Bereiche anordnet. Das Theme-Modul bleibt die Standardimplementierung.

**Phase 5: Werkbank für Community-Plugins.**
Plugin-SDK, Vorlagen (`plugins/project-templates/`), Prüfung im Store und Leitfaden für externe Entwickler. Die Standard-Plugins
werden über dieselben Schnittstellen gebaut wie externe Plugins.

**Phase 6: Aufräumen.**
Direkte Abhängigkeiten von `:feature:*` auf Kernfunktionen entfernen, die über Beiträge laufen. Schnittstellen
stabilisieren, Kompatibilität der API-Stufen prüfen.

## 5. Risiken

- **Umfang.** Der Editor und die Shell sind die größten Stücke. Die Phasen 3 und 4 dürfen nur mit vollständigen Tests
  und Gerätetests umgestellt werden.
- **Kompatibilität.** Bestehende Plugins (API 5 und 6) müssen weiterlaufen. Neue Schnittstellen werden additiv
  eingeführt, nicht durch Ersetzen.
- **Pflegeaufwand.** Das Projekt wird von einer Person gepflegt. Jede Phase muss einzeln ausgeliefert und ohne große
  Rückbauten zurückgenommen werden können.
- **Geräte.** Auf dem Smartphone lassen sich Umbauten der Shell nur schwer prüfen. Dafür sind Screenshot-Tests und
  die Checkliste `docs/dev/geraetetest-checkliste.md` vorgesehen.

## 6. Umsetzungsstand

| Phase | Stand |
|---|---|
| 0 | ✅ Entwurf `libs/plugin-api/.../WorkbenchSpi.kt`: `CommandContribution`, `ActionContribution`, `ViewContribution`, `EditorProvider`/`EditorSession`, `ThemeContribution`, `LayoutContribution`, `WorkbenchEvent`, Andockstellen `WorkbenchPoints`. Die App liest sie noch nicht. |
| 1 | ✅ `WorkbenchBridge` (plugin-impl): `WorkbenchPoints.COMMAND` → Befehlsverzeichnis mit `isAvailable` (Palette blendet aus), `WorkbenchPoints.ACTION` → Menüs (Editor- und Dateibaum-Kontextmenü), Ereignisbus → `WorkbenchPoints.EVENTS`. Symbolleisten, Statusleiste und Panel-Köpfe folgen mit Phase 2. Die eingebauten `cfm.*`-Befehle bleiben in `IdeBuiltinCommands`. |
| 2 | ✅ Eingebaute Panels sind Ansichtsbeiträge des Hosts (`BuiltinWorkbenchViews`, `contentId = builtin:<id>`); die Rail entsteht aus `WorkbenchPoints.VIEW` (RAIL) plus Seitenleisten der API 5 (`WorkbenchRail`), angeordnet nach dem Layout (`workbench` in settings.json/workspace.json, Vorlagen aus `WorkbenchPoints.LAYOUT`). Plugin-Ansichten mit `BOTTOM_PANEL` werden Reiter im unteren Panel (Inhalt: Werkzeugfenster mit `contentId`). Aktionen mit `EDITOR_TOOLBAR` landen im Plugin-Menü der Editor-Leiste. Panel-Köpfe und Statusleiste bleiben vorerst ohne Beiträge. |
| 3 | ✅ 3a Inlay/Hover, 3b Werkbank-Stile, 3c xedit eingebaut und umschaltbar, eingebaute `EditorProvider`, Plugin-Editoren mit eigener Ansicht und „Öffnen mit …“ (Hex-Editor). xedit bleibt eingebaut (Begründung oben). |
| 4 | ✅ Farbschemata aus `WorkbenchPoints.THEME` erscheinen in der Theme-Auswahl (`WorkbenchThemes` → `ExtensionThemeRepository`); Layout-Vorlagen aus `WorkbenchPoints.LAYOUT` (Phase 2). Typografie (`fontScale`, `fontFamily`, `headingWeight`) und Formen (Radien je Stufe) kommen aus Farbschema-Dateien (`typography`, `shapes`) und `ThemeContribution` (API 9); `CodeForgeTheme` legt sie über die Vorgaben der Dichte (`withExtension`). |
| 5 | ✅ SDK enthält die Werkbank-Typen; Beispiel `docs/plugins/beispiel-werkbank/`, Leitfaden-Abschnitt. Projektvorlage „Plugin · Werkbank (API 9)“ (`plugins/project-templates`, `code-workbench`: Befehl mit Bedingung, Kontextmenü, Farbschema mit Schrift und Formen, Layout, Ereignisse, getestete Logik). Store-Prüfung (`check_submission.py`): API 2–9, bekannte Berechtigungen, Hinweise zu sensiblen Berechtigungen, Werkbank-Stilen und Theme-Werten. Werkbank-Code-Plugins bleiben Sideload (Store nur Sandbox). |
| 6 | ✅ API-Absicherung: `apiCheck`/`apiDump` für `:libs:plugin-api` und `:libs:plugin-ui-api` wieder aktiv (AGP 9 hatte die Aufgaben stillgelegt; jetzt auf dem Release-JAR registriert), `.api`-Dateien auf Stand API 9 (nur additiv, `DefaultImpls` erhalten), Prüfung bei jedem Push. API-Stufen: `PluginPermissions.SINCE_API` je Berechtigung, Parser lehnt Berechtigungen ab API 9 bei zu niedriger `apiVersion` ab (ältere Plugins unverändert), eigene Plugins streng per Test. Kern-Tests (`core:domain`, `plugin-impl`, `lsp-client`) laufen bei jedem Push. Feature→Feature: nur `settings → plugins` (Store nutzt Plugin-Bausteine, erlaubt). Editor-Auswahl über `EditorProvider` („Öffnen mit …“, Vorrang). |

## 7. Nächster Schritt (ursprünglich)

Phase 0 als Entwurf der Schnittstellen. Danach entscheidet sich, ob Phase 1 folgt oder zuerst die Einstellungsseite
der Plugins nach Kategorien umgebaut wird.
