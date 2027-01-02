# CodeForge Mobile – Anwenderhandbuch

> English version: [UserGuide.md](UserGuide.md) · Entwicklerdoku: [../dev/DeveloperGuide.md](../dev/DeveloperGuide.md) · APK: [../apk/APK-Dokumentation.md](../apk/APK-Dokumentation.md)

CodeForge Mobile ist eine Entwicklungsumgebung für Android auf dem Smartphone oder Tablet: zwei Code-Editoren, Terminal mit Java/Android-SDK (Termux oder Ubuntu), Git, Gradle-Build, Sprachserver (LSP), Debugger, Compose-Vorschau, Layout-Designer, Asset Studio, Theme-Builder, KI-Agent und Plugins aus dem Store in einer App.

## 1. Installation und erster Start

1. APK installieren (siehe [APK-Dokumentation](../apk/APK-Dokumentation.md)); „Installation aus unbekannten Quellen“ für die installierende App erlauben.
2. Beim ersten Start führt das **Onboarding** durch: Einführung → Berechtigungen (Speicher, Benachrichtigungen) → Linux-Umgebung (Termux oder Ubuntu 24.04 per PRoot) → Terminal-Bootstrap → Einrichtung.
3. Die Einrichtung (`codeforge-env`) installiert die gewählten Versionen von JDK (17/21/25), Android-SDK (`$PREFIX/opt/android-sdk`), Build-Tools, platform-tools, CMake und NDK. Das dauert je nach Verbindung mehrere Minuten; Internet ist nötig. Die Umgebung lässt sich später unter Einstellungen → Terminal → Linux-Umgebung wechseln.

```mermaid
flowchart LR
    A[App starten] --> B[Einführung]
    B --> C[Berechtigungen]
    C --> D[Bootstrap entpacken]
    D --> E["codeforge-env: JDK, SDK, NDK"]
    E --> F[Willkommensbildschirm]
```

## 2. Projekte

- **Neues Projekt:** Projekt-Assistent mit Vorlagengruppen (Compose, Views, Multi-Modul, Kotlin/JVM, Flutter, Plugin-Projekte); weitere Vorlagen kommen als Plugins aus dem Store. Beim Anlegen wird `git init` ausgeführt.
- **Workspaces:** mehrere Ordner in einer `.cfm-workspace`-Datei (Start → Neuer Workspace / Workspace öffnen); Einstellungen, Aufgaben und Start-Konfigurationen gelten für alle Ordner, `.codeforge/settings.json` je Ordner.
- **Importieren:** per Dateiauswahl (SAF); das Projekt wird einmalig in einen lokalen Ordner kopiert.
- **Git-Clone:** Repository per URL klonen.
- Standardordner: `/storage/emulated/0/CodeForgeMobileProjects/`. IDE-Daten (Logs, Absturzberichte, Arbeitsbereich) liegen in `.cfm/` im Projekt.

## 3. Editor

- Zwei Editoren stehen zur Wahl (Einstellungen → Editor): **Sora** (Standard: Syntaxfärbung, Faltung, Lupe, Sticky Scroll) und **xedit** (Vorschau; zusätzlich Minimap, Regenbogen-Klammern, Farbmuster bei Farbwerten, einstellbarer Zeilenabstand). Beide färben mit TextMate, Tree-sitter und den Semantic Tokens des Sprachservers. Mehrere Dateien öffnen sich in Tabs: der aktive Tab hat ein ✕ zum Schließen, ungespeicherte Dateien einen Punkt vor dem Namen, langes Drücken öffnet „Schließen / Andere schließen / Alle schließen“. Beim Schließen mit ungespeicherten Änderungen erscheint ein Speichern/Verwerfen-Dialog.
- Die **Symbolleiste** über der Tastatur zeigt Zeichen und Aktionen als Kacheln; Inhalt und Reihenfolge stellst du unter Einstellungen → Symbolleiste ein.
- **Suchen & Ersetzen** in Datei und Projekt (Regex, Groß-/Kleinschreibung, ganzes Wort).
- **Formatieren:** ein Befehl für Kotlin, Java, XML und JSON (LSP → `ktlint`/`google-java-format` → eingebauter Formatierer); optional beim Speichern.
- **Snippets/Live-Templates:** Kürzel wie `fun`, `fori` in der Autovervollständigung, Tab-Stopps mit `Tab`/`Shift+Tab`; eigene Snippets in den Einstellungen.
- **Hinweise im TOML-Versionskatalog:** neuere Versionen werden angezeigt (`4.0.1 → 4.0.3`) und lassen sich einzeln oder gesammelt aktualisieren; Farbwerte zeigen ein Farbfeld.

### Sprachserver (LSP)

Für Vervollständigung, Hover, Signaturhilfe, Diagnose, Quick-Fixes, Umbenennen (mehrere Dateien, mit Vorschau und Undo), Gliederung, Definition, Referenzen, Aufrufhierarchie, Inlay-Hinweise und Faltung werden Sprachserver als **Plugins** aus dem Store eingebunden – am einfachsten über eine Sprach-Suite (z. B. Kotlin, Java, XML, Python, Dart). Die nötigen Programme (z. B. `clang`, `taplo`, npm-/pip-Pakete) installiert die App selbst. Welcher Server welche Funktion übernimmt, stellst du je Sprache unter Einstellungen → Sprachserver ein; der Abschnitt `lsp` in `~/.codeforge/settings.json` (Benutzer) bzw. `<projekt>/.codeforge/settings.json` (Workspace) überschreibt das – wie in VS Code eine settings.json je Ebene ([Konfigurationsdateien](../dev/konfigurationsdateien.md)).

Läuft ein Server nicht, hilft das Logcat mit dem Tag `CF-LSP` (Start, stderr, Exit-Code).

## 4. Terminal

Ein echtes Termux-Terminal: `pkg install …`, `git`, `gradle`, `codeforge-env`. `codeforge-env pkg <name>` installiert große Pakete (z. B. `clang`) samt Abhängigkeiten.

**Paketquellen:** Neben dem Haupt-Repo (Main) gibt es die CodeForge-Repos **Extras** (Terminal- und Git-Werkzeuge wie lazygit, gitui, tig, delta, fzf, bat, eza, zoxide, starship) und **Extras2** (Ruby, Lua, Zig, Erlang/Elixir, Scala, Groovy, texlab). Einstellungen → Paketmanager → Symbol „Paketquellen“: Vorlage hinzufügen, danach „Paketlisten aktualisieren“. Eigene Repos lassen sich dort anlegen, bearbeiten, ein- und ausschalten und löschen ([APT-Repo](../apt.md)).

- **Sitzungen:** Die Leiste oben zeigt jede Sitzung als Tab. Tippen wechselt, langes Drücken benennt um, ✕ am aktiven Tab beendet die Sitzung, „+“ öffnet eine neue. Die Liste im seitlichen Menü bleibt für viele Sitzungen.
- **Extra-Tasten:** ESC, TAB, CTRL, ALT, Pfeile usw. als Kacheln über der Tastatur; nach oben wischen zeigt die Zweitbelegung. Aktives CTRL/ALT erscheint in der Akzentfarbe.
- Das Terminal übernimmt das Farbschema der App (auch eigene Themes); die Farben des Terminal-Textes stellst du unter Einstellungen → Terminal ein.

## 5. Build, Probleme und Logcat

- **Build-Symbol (Schraubenschlüssel)** in der Werkzeugleiste öffnet das untere Panel mit den Reitern *Ausgabe*, *Probleme*, *Logcat* und *Tests*; die Reiter zeigen Zähler (Probleme, Abstürze, fehlgeschlagene Tests). Eingeklappt bleibt ein Griff mit Status und Fehler-/Warnungs-Zählern.
- **Meldungsleiste:** Installationen, Updates, Plugins und Sprachserver melden sich in einer festen Leiste unter der Werkzeugleiste – je Werkzeug eine aufklappbare Gruppe mit Fortschritt, Teilen, Kopieren und Leeren.
- **Task-Liste:** Beim Öffnen eines Gradle-Projekts wird einmal `tasks --all` ausgeführt. Der Pfeil neben dem Task-Namen in der Build-Leiste öffnet die durchsuchbare Liste mit Symbolen, Beschreibung und Gruppe; „Ausführen“ startet den gewählten Task. Das Sync-Symbol lädt die Liste neu.
- **Probleme:** Fehler von Kotlin, javac, AAPT2 und Gradle sind anklickbar und springen an `Zeile:Spalte` im Editor.
- **APK installieren/starten:** nach erfolgreichem Build per Tipp installieren (PackageInstaller) und starten; „Build & Run“ erledigt beides.
- **Logcat:** filtert nach Level, Paket, Tag und Text; Abstürze werden gruppiert, Stacktrace-Zeilen führen in den Editor. Quellen: eigener Prozess, `READ_LOGS` (per `adb pm grant`) oder ADB-Loopback.

## 6. Git

Diff, Commit, Push/Pull, Graph, Stash, Tags, Rebase, Cherry-Pick, Revert, Reset, Amend, Blame, Hunk-weises Stagen und Konflikt-Editor. Name, E-Mail und Token (HTTPS) stehen unter Einstellungen → Git.

## 7. Weitere Werkzeuge

| Werkzeug | Zweck |
|---|---|
| Compose-Vorschau | `@Composable`-Funktionen live rendern (Kompilierung über `kotlinc` im Terminal) |
| Layout-Designer | Android-Layout-XML visuell bearbeiten (Palette, Vorschau, Baum, Eigenschaften, Undo/Redo) |
| Erscheinungsbild (Einstellungen) | Hell/Dunkel/System, dynamische Farben, CodeForge-Farbgebung, Farbschemata aus dem Store |
| Theme-Builder (Projekt-Seitenleiste → Theme) | Material-3-Theme für das geöffnete Projekt aus Grundfarbe oder Bild, Palettenstil, Kontrast, Spezifikation, AMOLED (reines Schwarz), eigene Paletten inkl. Neutral-Variante, Live-Vorschau; Export als Compose, XML, JSON oder MaterialKolor-Code und Übernahme in `ui/theme` bzw. `themes.xml` des Projekts (Sicherung in `.codeforge/backup/`), oder Installation als App-Farbschema |
| Asset Studio (Projekt-Seitenleiste) | Launcher-Icon aus Vordergrund, Hintergrund und Monochrom (Vektor-XML, SVG oder PNG; vorhandene `adaptive`-XML wird aufgelöst), Ebenen skalieren und verschieben, Vorschau aller Masken mit Sicherheitszone, Export ins Projekt, als ZIP oder Ordner; Drawables aus Material-Icons |
| SVG-Studio (Plugin) | SVG ansehen, grafisch bearbeiten (Formen, Text, Farben, Verläufe), per KI erzeugen, als Vector Drawable, ImageVector oder PNG exportieren |
| Design-Studio (Plugin) | Designs mit Frames wie in Figma, Bilder/SVG importieren, Vorschau, Quellcode, Export als SVG, PDF, HTML, PNG (`.cfdesign`) |
| Abhängigkeits-Updates | Versionsprüfung für TOML-Katalog und `build.gradle(.kts)` |
| Signierung, SDK-Manager, Modul-Maker, Java→Kotlin, Debugger | siehe jeweilige Bereiche im Seitenmenü |

## 8. KI-Assistent

Unter Einstellungen → KI hinterlegst du API-Schlüssel (z. B. Anthropic, OpenAI, Gemini), testest die Verbindung und lädst die verfügbaren Modelle. Der Agent liest und ändert Projektdateien mit deiner Freigabe ([KI-Agent](Agent.md)); Plugins wie SVG-Studio nutzen denselben Anbieter. Die Schlüssel werden mit AES-256-GCM verschlüsselt (Schlüssel im Android Keystore) auf dem Gerät gespeichert.

## 9. Einstellungen und Info

Die Einstellungen sind in Abschnitte gegliedert:

- **Darstellung & Editor:** Darstellung (hell/dunkel, dynamische Farben, Farbschema der App), Editor (Schrift, Anzeige, Eingabe, Gesten, Sprachserver), Farbschema (Editor-Theme mit Vorschau), Code-Stil (Formatieren beim Speichern je Sprache, Einrückung), **Tastenbelegung** und **Symbole & Makros**, Snippets.
- **Build & Ausführen:** Build & Run (Gradle-Optionen, Speicher, Caches), SDK-Manager, Keystore-Manager.
  Unter **Log-Ausgabe** stellst du Build-Ausgabe, Logcat, Probleme und Tests ein: Farben an/aus, Zeilennummern,
  Datum und Uhrzeit, Zeilenumbruch, farbige Logcat-Tags, Prozess-/Thread-ID, gedämpfte Gradle-Details und eigene
  Farben je Rolle (Fehler, Warnung, Erfolg, Task …) mit Vorschau.
- **Lesezeichen im Editor:** Textaktions-Menü → Code → „Lesezeichen setzen/entfernen“, Befehlspalette oder F11;
  Alt+F11 / Alt+Umschalt+F11 springen zum nächsten/vorherigen. Gespeichert in `.codeforge/bookmarks.json`.
- **Erweiterungen:** Plugins (Store), Pakete, Versionskontrolle, KI und **Mit Claude verwenden** (lokaler MCP-Server mit Token für Claude Code/Claude Desktop per `adb forward`).
- **Updates:** Intervalle für Store, SDK-Manager, Pakete und App; „Vorabversionen anbieten (Beta)“ bietet auch Vorabversionen als App-Update an.
- **System:** **Speicher** (Verbrauch nach Kategorien, Caches leeren, Projekte löschen), **Daten & Datenschutz** (keine Telemetrie; Absturzberichte, Protokolle, Systeminfo, Sicherung aller Projekte als ZIP), Projektordner, Terminal, Protokolle.
- **Info:** Hilfe, Info (Version, Build, Links), Basti.

**Editor-Extras:** Inlay-Hinweise zeigen Parameternamen und Typen vom Sprachserver direkt im Code. Mit Maus oder Touchpad (Mausmodus) öffnet ein Rechtsklick ein Menü mit Kopieren/Einfügen und den IDE-Aktionen. „Beim Einfügen einrücken“ passt mehrzeilig eingefügten Code an die Einrückung der Zielzeile an. Ein Lineal bei 80/100/120 Spalten erinnert ans Umbrechen.

**Tastenbelegung:** Ein Kürzel antippen und die neuen Tasten drücken; `Esc` bricht ab, `Backspace` entfernt die Belegung. Ohne Hardware-Tastatur lässt sich der Akkord über die Chips Ctrl/Alt/Shift/Meta und den Tastennamen (z. B. `P`, `F6`, `Enter`, `/`) zusammenstellen. Kombinationen, die nur Text tippen, werden abgelehnt. Optional öffnet zweimal `Umschalt` die Befehlspalette.

**Symbole & Makros:** Angeheftete Einträge erscheinen in dieser Reihenfolge in der Leiste über der Bildschirmtastatur. Makros fügen beliebigen Text ein; `$0` setzt den Cursor an diese Stelle. Sprachspezifische Symbole (z. B. `#` in Python) können automatisch angehängt werden.

Die App ist adaptiv (Smartphone, Tablet, Foldable) und nutzt die gesamte Bildschirmfläche.

## 10. Fehlerbehebung

| Problem | Lösung |
|---|---|
| App stürzt ab | Absturzbericht liegt in `.cfm/crash/`; bitte mit Version aus *Info* melden |
| Kein Autovervollständigen | Sprachserver-Plugin installiert und aktiv? Logcat-Tag `CF-LSP` prüfen |
| Build schlägt fehl | Reiter *Probleme*; JDK/SDK mit `codeforge-env` prüfen |
| Paket nicht gefunden | im Terminal `pkg update`; große Pakete mit `codeforge-env pkg <name>` |

> **Hinweis:** CodeForge Mobile befindet sich in Entwicklung; der Funktionsumfang entspricht [Stand](../dev/status.md).
