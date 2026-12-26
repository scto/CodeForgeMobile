# Composable Map

<!-- Generiert von scripts/generate_plugin_readmes.py – Änderungen in plugin.json oder README.extra.md -->

**Code-Plugin** · Version 1.0.1 · API 5 · ab CodeForgeMobile 3.6.1

`com.codeforge.plugin.composable-map.code`

Visuelle Übersicht aller @Composable-Funktionen eines Projekts: Seitenleiste mit Aufrufbaum (Wurzeln oben, aufklappbar), Suche, Filter nach Modul und Sprung an die Definition. Export als SVG und PNG – Spalten von den Einstiegs-Composables bis zu den kleinsten Bausteinen, farbig nach Modul, mit Kurven für jeden Aufruf. Vorschauen und private Composables ein- oder ausblendbar, helles oder dunkles Bild.

Kategorien: `tools/diagrams`, `tools/navigation`  
Schlagwörter: compose, composable, jetpack compose, graph, svg, png, overview, architecture

## Bedienung

* **Ansicht „Composables“** als Reiter im Panel „Dateien“ – nur bei `gradleProject`.

| Befehl | Wo | Tastenkürzel |
|---|---|---|
| Composables neu einlesen | Befehlspalette | – |
| Composable-Übersicht als SVG und PNG exportieren | Befehlspalette | – |

### So funktioniert es

1. Projekt öffnen und in der Seitenleiste **Composables** antippen. Das Plugin liest alle `.kt`-Dateien
   (ohne `build`, `.git` usw.) und findet jede Funktion mit `@Composable`.
2. Der Baum beginnt bei den **Wurzeln** – Composables, die kein anderes Composable aufruft (Screens, Routen,
   Dialoge). Pfeil antippen klappt die aufgerufenen Composables auf, die Zeile selbst öffnet die Definition.
3. Suche nach Name oder Datei liefert eine flache Trefferliste; die Chips filtern nach Modul (Ordner vor `/src/`).
4. Das Bild-Symbol im Kopf (oder Befehl „Composable-Übersicht als SVG und PNG exportieren“) schreibt
   `composables.svg` und `composables.png` in den Zielordner, mit Modulfilter `composables-<modul>.svg/png`.
   Beim Speichern einer `.kt`-Datei wird neu eingelesen.

Das Bild ordnet die Composables in Spalten: links die Wurzeln, rechts davon jeweils die aufgerufenen Bausteine,
jede Kurve ist ein Aufruf, die Farbe zeigt das Modul. Das PNG hat doppelte Auflösung und wird bei großen Projekten
auf höchstens 8192 px Seitenlänge verkleinert; das SVG bleibt verlustfrei und eignet sich für README und Wiki.

![Beispiel: feature/git von CodeForgeMobile](docs/beispiel-feature-git.svg)

**Grenzen:** Die Erkennung arbeitet auf dem Quelltext (ohne Compiler). Aufrufe über Variablen
(`content()`-Lambdas, Slot-Parameter) und Composables aus Bibliotheken erscheinen nicht als Kante; gleichnamige
Funktionen werden zuerst in derselben Datei, dann im selben Modul aufgelöst.

## Einstellungen

Einstellbar unter **Einstellungen → Plugins → Composable Map**, in `~/.codeforge/settings.json` (`plugins.<id>`) oder je Projekt in `.codeforge/workspace.json`.

| Schlüssel | Bedeutung | Typ | Standard |
|---|---|---|---|
| `outputDir` | Zielordner (relativ zum Projekt) | Text | docs/composables |
| `theme` | Bild | Auswahl: `light` (Hell), `dark` (Dunkel) | light |
| `includePreviews` | @Preview-Funktionen zeigen | Ja/Nein | false |
| `includePrivate` | Private Composables zeigen | Ja/Nein | true |
| `includeValueFunctions` | Composables mit kleinem Anfangsbuchstaben zeigen (liefern Werte, z. B. rememberX) | Ja/Nein | false |
| `includeTests` | Testordner durchsuchen | Ja/Nein | false |
| `exclude` | Ausgeschlossene Ordner | Text | build,.git,.gradle,node_modules,.idea,.kotlin,.cxx,out |

## Berechtigungen

* `ui` – eigene Oberflächen (Seitenleiste, Fenster, Bildschirme, Statusleiste)
* `editor` – geöffnete Dateien lesen und ändern, Markierungen und Hinweise im Editor
* `files.read` – Dateien des Projekts lesen
* `files.write` – Dateien des Projekts schreiben
* `commands` – Befehle in Befehlspalette und Menüs
* `file-events` – auf Öffnen, Speichern und Ändern von Dateien reagieren
* `project-events` – auf Öffnen und Schließen von Projekten reagieren

## Installation

* **Store:** in der App unter **Plugins → Store** nach „Composable Map“ suchen oder im [Web-Store](https://scto.github.io/codeforge-store/).
* Läuft im App-Prozess: im Store als Download, danach in der Plugin-Verwaltung mit „+“ installieren (Sideload).
* **Selbst bauen:** `./gradlew :code-plugins:composable-map:packagePlugin` → `code-plugins/out/composable-map/`.
