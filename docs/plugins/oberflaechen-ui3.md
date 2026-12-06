# Plugin-Oberflächen im CodeForge-UI3-Design – Leitfaden für Entwicklerinnen und Entwickler

Gilt für Code-Plugins mit eigener Oberfläche (`PluginPanel`, Werkzeugfenster) und für deklarative Plugins mit
Einstellungsseiten. Die UI3-Bausteine (`com.codeforge.ui3`) stehen Plugins zur Verfügung, die im CodeForge-Repo
gebaut werden (siehe 2.).

## 1. Was du automatisch bekommst

- Farben, Schrift, Formen und Dichte der App: Dein Compose-Inhalt läuft innerhalb von `CodeForgeTheme`.
  `MaterialTheme.colorScheme`, `typography` und `shapes` sind die der App – auch bei Nutzer-Themes.
- Deklarative Einstellungen (`contributes.settings`) erscheinen auf einer UI3-Einstellungsseite der App.
  Dafür musst du nichts tun.

## 2. Einrichtung

**Heute:** Plugins mit eigener Oberfläche werden im CodeForge-Repo gebaut (`code-plugins/*`) und binden die UI-API
als `compileOnly`:

```kotlin
// code-plugins/<name>/build.gradle.kts
dependencies {
    compileOnly(project(":libs:plugin-api"))
    compileOnly(project(":libs:plugin-ui-api"))   // bringt :libs:ui3-kit (com.codeforge.ui3) per api mit
}
```

Das eigenständige `codeforge-plugin-sdk.jar` (Vorlage „Code-Plugin“) enthält bisher nur `plugin-api` (+ benötigte
Klassen aus `core:domain`/`terminal-engine`), **noch keine UI-Klassen**. Die Aufnahme von `plugin-ui-api` und
`ui3-kit` ins SDK ist zurückgestellt (Entscheidung 2026-12): Die SDK-Vorlagen sind reine Kotlin/JVM-Projekte und
bauen im Terminal schnell; für Oberflächen bräuchten sie Android-Bibliothek + Compose. Kommt mit einer eigenen Vorlage
„Plugin · Code mit Oberfläche“ und `"minApi": 6`, sobald externe UI-Plugins für den Store anstehen.
Zur Laufzeit liefert die App Compose und die Bausteine – **nicht** ins Plugin packen.

## 3. Aufbau eines Panels

```
CfPanelHeader (Titel + max. 3 Aktionen)
[optional] CfSearchField / CfChip-Reihe / CfTabs
Inhalt: LazyColumn mit CfListRow, CfGroup, CfCard
Leer/Fehler: CfEmptyState
```

Beispiel (vollständig in `beispiel-ui3-panel/`):

```kotlin
override fun Content(host: PanelHost, modifier: Modifier) {
    Column(modifier.fillMaxSize().background(CfColors.canvas)) {
        CfPanelHeader("TODOs") {
            CfIconButton(Icons.Filled.Refresh, "Neu laden", onClick = { /* … */ })
        }
        CfSearchField(query, { query = it }, "TODOs filtern …", Icons.Filled.Search, Modifier.padding(CfSpace.M))
        LazyColumn { items(todos, key = { it.id }) { todo ->
            CfListRow(title = todo.text, subtitle = "${todo.file}:${todo.line}",
                leading = { CfIconTile(Icons.Filled.CheckBoxOutlineBlank) },
                onClick = { host.openFile(todo.path) })
        } }
    }
}
```

## 4. Regeln (Store-Prüfung)

| Muss | Darf nicht |
|---|---|
| Kopf mit `CfPanelHeader` (oder `SettingsScaffold` bei Vollbild) | eigene `TopAppBar`/`LargeTopAppBar` |
| Farben aus `CfColors`/`MaterialTheme.colorScheme` | `Color(0x…)` für Flächen/Text (Ausnahme: Inhalte wie Diagramme, Farbwähler) |
| Abstände/Radien aus `CfSpace`/`CfRadius` | eigene Schatten/Elevation |
| Text ≥ 11 sp, Touch-Ziele ≥ 48 dp | feste Zeilenhöhen (Dichte!) |
| Leer-, Lade-, Fehlerzustand | Arbeit in der Komposition (Netzwerk, Dateien) – nur in `LaunchedEffect`/Coroutines |
| funktioniert hell/dunkel, Dichte Kompakt/Standard, Schrift 130 % | Abstürze in `Content` (keine Fehlergrenzen in Compose!) |
| Strings in Englisch + Deutsch | Inhalte außerhalb des zugewiesenen `modifier` zeichnen |

## 5. Bausteine (Kurzreferenz)

`CfPanelHeader`, `CfToolbar`, `CfTabs`/`CfTab`, `CfSectionHeader`, `CfGroup`/`CfGroupDivider`, `CfListRow`,
`CfSwitchRow`, `CfCard`, `CfIconTile`, `CfBadge`, `CfSearchField`, `CfChip`, `CfSegmentedControl`, `CfField`,
`CfPrimaryButton`, `CfSecondaryButton`, `CfIconButton`, `CfEmptyState`, `CfDialog`, `CfBottomPanelHeader`;
Tokens `CfColors`, `CfSpace`, `CfRadius`, `CfSize`, `LocalCfDensity`, `LocalCfStatusColors`.
Vollständig: `docs/design/UI3-DESIGNSYSTEM.md`.

## 6. Ältere Plugins (API ≤ 5)

Laufen unverändert und übernehmen Schrift/Formen. Empfohlen (Repo-Plugins): Kopf/Zeilen/Karten durch Bausteine
ersetzen (Tabelle in `.claude/skills/codeforge-ui3-migration/SKILL.md`).

## 7. Prüfliste vor dem Einreichen

1. Screenshot hell + dunkel, 360 dp breit. 2. Dichte Standard. 3. Systemschrift 130 %. 4. Leerer Zustand.
5. Keine Hex-Farben (Suche nach `Color(0x`). 6. `minApi` korrekt. 7. Keine Compose-Klassen im Plugin-Archiv.
