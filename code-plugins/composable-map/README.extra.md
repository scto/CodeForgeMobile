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
