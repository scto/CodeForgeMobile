# Aufgeräumte Oberfläche – Vorschläge

Stand 2026-12. Ziel: Auf dem Telefon sieht man zuerst den Code, nicht die Werkzeuge. Zwei Stellen wachsen mit jedem
Plugin und jeder Funktion mit: die **Rail** (Seitenleiste links) und die **Leisten unter dem Editor**.

## Ausgangslage

| Bereich | Heute | Problem |
|---|---|---|
| Rail | 13 feste Einträge (`DrawerSection`: Dateien, Suche, Agent, Git, Module, Layouts, Asset Studio, Plugins, Theme, Projekt-Info, Abhängigkeiten, Terminal, Einstellungen) **plus je ein Symbol pro Plugin-Seitenleiste** (Todo Tree, Lesezeichen, Historie, GitLens, Git Graph, String-Editor, Composable Map …) | Auf 6"-Geräten scrollt die Rail; Plugin-Symbole sind kaum unterscheidbar; selten genutzte Werkzeuge stehen gleichrangig neben Dateien und Git. |
| Editor-Werkzeugleiste | bis zu 12 Symbole (Befehlspalette, KI, KI-Schnellaktionen, Haltepunkte, Gliederung, Glühbirne, Refactor, Umbenennen, Definition, Referenzen, Plugin-Befehle, LSP-Info) | Die meisten sind nur mit Sprachserver sinnvoll, einige nur bei Auswahl; die Leiste läuft über oder scrollt. |
| Symbol-Tasten | 20–30 Tasten je Sprache | Gute Idee, aber zu viele Tasten in einer Reihe; konkurriert mit der Werkzeugleiste um Platz über der Tastatur. |
| Statusleiste | Einträge jeder Erweiterung einzeln | Wächst mit jedem Plugin. |

## 1. Rail: Kern plus „Mehr“

1. **Fünf feste Einträge**: Dateien · Suche · Git · Agent · Erweiterungen. Unten nur Terminal und Einstellungen.
2. **„Werkzeuge“-Panel** statt eigener Symbole für Module, Layouts, Asset Studio, Theme, Projekt-Info und
   Abhängigkeiten: ein Raster mit 48-dp-Kacheln (Symbol + Name), zuletzt benutzte oben. Ein Tipp öffnet das Werkzeug
   wie heute.
3. **Plugin-Ansichten sammeln**: Seitenleisten von Plugins erscheinen standardmäßig *nicht* als Rail-Symbol, sondern
   im Panel „Erweiterungen“ (oben die Ansichten, darunter die heutige Plugin-Liste). Lange drücken → „An Leiste
   anheften“; angeheftete Ansichten stehen unter den Kern-Einträgen, höchstens drei, der Rest wandert in „Mehr“.
4. **Ansichten in Container einsortieren** (wie VS Code „View Container“): Plugins geben im Manifest an, wohin ihre
   Ansicht gehört, z. B. `"contributes": { "views": [{ "id": "graph", "container": "git" }] }`. Git Graph, GitLens
   und Datei-Historie werden dann Tabs im Git-Panel, Todo Tree und Lesezeichen Tabs unter „Suche“, Composable Map
   ein Tab unter „Dateien“. Ohne Angabe landet die Ansicht in „Erweiterungen“.
5. **Kontext statt Dauerpräsenz**: `when` je Ansicht (`projectHas:pubspec.yaml`, `language:kotlin`,
   `gitRepository`). Flutter-Werkzeuge erscheinen nur in Flutter-Projekten, Composable Map nur mit Kotlin-Dateien.
6. **Überlauf statt Scrollen**: Passt die Rail nicht in die Höhe, rutschen die untersten Einträge in ein „⋯“-Menü.

## 2. Unter dem Editor: eine Leiste, zwei Zustände

1. **Tastatur offen → Symbol-Tasten**, **Tastatur zu → Werkzeugleiste**. Beide teilen sich denselben 40-dp-Platz;
   nie beide gleichzeitig. Mit Hardware-Tastatur entfallen die Symbol-Tasten ganz.
2. **Werkzeugleiste mit vier Plätzen**: Befehlspalette · KI · Glühbirne (nur sichtbar, wenn Diagnosen oder
   Code-Aktionen an der Cursorposition existieren) · ⋮. Im ⋮-Menü, nach Gruppen: *Navigation* (Definition,
   Referenzen, Gliederung), *Ändern* (Umbenennen, Refactor, Formatieren), *Debug* (Haltepunkte), *Plugins*
   (Befehle der Erweiterungen), *Sprachserver* (Info, Neustart).
3. **Auswahl-Leiste**: Bei markiertem Text erscheint die schwebende Textauswahl-Leiste mit Kopieren · Ausschneiden ·
   Einfügen · Umbenennen · Definition · KI fragen. Navigation braucht dann keinen Dauerplatz mehr.
4. **Anpassbar**: im Blatt „Weitere Aktionen“ eine Kachel lange drücken holt sie fest in die Werkzeugleiste
   (höchstens vier, gilt für alle Projekte). Plugins tragen Befehle mit `"menus": { "editor/toolbar": [...] }` ein; angezeigt werden sie im
   ⋮-Menü, fest nur nach Wahl des Nutzers.
5. **Symbol-Tasten in Seiten**: erste Seite die zwölf häufigsten Zeichen der Sprache (aus der Nutzung gelernt, fester
   Start pro Sprache), Wischen zeigt die zweite Seite. Tab und Pfeiltasten bleiben links fest.

## 3. Statusleiste und Kopfzeile

* Einträge von Plugins zu **einem Chip** zusammenfassen (z. B. „⚙ 3“); Tippen zeigt die Liste. Nur Sprachserver-
  Zustand, Zeile:Spalte und Git-Branch stehen dauerhaft.
* Kopfzeile: ☰ · Projektname · Branch-Badge · ▶ · ⋮ – keine weiteren Symbole; Build-Varianten und Geräte ins ▶-Menü.
* Meldungsleiste: nach Erfolg nach 6 s ausblenden (wie heute), bei Fehlern als roter Punkt am ⋮ der Kopfzeile statt
  als dauerhafte Leiste. *Offen – Fehler bleiben vorerst sichtbar, damit fehlgeschlagene Installationen nicht übersehen
  werden.*

## 4. Umsetzung in Schritten

| Schritt | Inhalt | Aufwand |
|---|---|---|
| A | Editor: vier feste Plätze + gruppiertes ⋮-Menü, Glühbirne nur bei Bedarf | klein – **umgesetzt** (zusätzlich Rückgängig/Wiederholen fest, da beim Tippen ständig gebraucht) |
| B | Eine Leiste für Symbol-Tasten/Werkzeuge je nach Tastatur (`WindowInsets.ime`) | klein – **umgesetzt** (beim Tippen Symboltasten + Rückgängig + ⋮) |
| C | Rail: „Werkzeuge“-Panel, Plugin-Ansichten in „Erweiterungen“, Anheften (DataStore) | mittel – **umgesetzt**: Rail = Dateien, Suche, Agent, Git, Plugins + bis zu drei angeheftete + Werkzeuge + Terminal; das Panel „Werkzeuge“ hat die Abschnitte Werkzeuge und Erweiterungen (Plugin-Ansichten), lange drücken heftet an; in `workbench.rail` genannte Einträge bleiben in der Rail |
| D | Manifest `views[].container` und `when`, Tabs im Git-/Suche-/Dateien-Panel; Plugin-API +1 | mittel – **umgesetzt** (API 10, `contributes.views`; Git Graph, GitLens, Datei-Historie, GitHub Actions/PRs → Git; Todo Tree, Lesezeichen → Suche; Composable Map, Lokale Historie, Bildergalerie, String-Editor → Dateien) |
| E | Statusleisten-Chip, Auswahl-Leiste, anpassbare Werkzeugleiste | mittel – **umgesetzt**: Statuseinträge der Plugins als ein sichtbarer Eintrag + Chip „+n“; Auswahl-Leiste mit „KI fragen“, „Mehr“ öffnet das Aktionen-Blatt; Aktionen lassen sich im Blatt per langem Druck fest in die Werkzeugleiste holen (bis zu vier); Kopfzeile: Layout-Umwandlung und Debugger im ⋮-Menü |

Schritte A und B ändern keine Plugin-API und bringen sofort den größten Platzgewinn; C und D lösen das Wachstum durch
neue Plugins dauerhaft.
