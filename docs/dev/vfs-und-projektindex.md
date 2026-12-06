# Virtuelles Dateisystem (VFS) und Projektindex

Stand: 2026-12-05 · Module `:libs:indexing-api`, `:libs:indexing-impl`

## Zweck

Eine gemeinsame, stets aktuelle Sicht auf das geöffnete Projekt für alle Module. Statt dass Suche, Agent,
Scanner und Projekt-Info jeweils selbst den Ordner durchlaufen und Dateien lesen, gibt es **einen** Scan und
danach nur noch inkrementelle Updates.

## Bausteine

| Baustein | Datei | Aufgabe |
|---|---|---|
| `ProjectIndexer` | `ProjectIndexerImpl` | Index aufbauen (einmal), cachen, beobachten, `changes()` melden |
| Beobachter | `InotifyProjectWatcher` | inotify je Ordner (max. 4000), neue Ordner automatisch, ignoriert build/.git/… |
| App-Meldungen | `FileSyncBridge` | Editor-Speichern, Git (Ordner), Agent, Plugins, Abhängigkeits-Updates |
| Inkrementell | `IncrementalIndexUpdate` | nur geänderte Pfade neu lesen; Module/Kataloge nur bei Build-Dateien neu |
| `ProjectVfs` | `ProjectVfsImpl` | Dateiliste + Inhalts-Cache (LRU, ~24 Mio. Zeichen) + ungespeicherte Puffer |
| `ProjectFiles` | API | Zugang für reine Kotlin-Scanner (mit VFS: Index, ohne: Platte) |
| `FileNameMatcher` | API | unscharfe Dateisuche („Datei schnell öffnen“) |
| `ProjectOverview` | API | kompakte Projektübersicht (Agent-Kontext) |

Meldungen werden 300 ms gesammelt und dann gemeinsam übernommen. Es werden höchstens zwei Projekte
gleichzeitig beobachtet (zuletzt benutzt); ein nicht mehr beobachtetes Projekt wird beim nächsten Zugriff neu
gescannt.

## Regeln

- **Lesen** über `ProjectVfs.readText` (Cache, Editor-Puffer gehen vor). **Schreiben** immer direkt auf die
  Platte und danach `FileSyncBridge.notifyExternalChange`/`notifyDirectoryChange` – der Beobachter nimmt es
  ohnehin auf, die Meldung macht es sofort.
- „Ersetzen“ liest bewusst frisch von der Platte (nach `requestFlush`), damit nie ein veralteter Stand
  geschrieben wird.
- `ProjectFiles.list(root, …)` nur mit der **Projektwurzel** aufrufen, sonst würde ein Unterordner als eigenes
  Projekt indexiert.
- Tests ohne Android: `ProjectIndexerImpl()` (ohne Beobachtung) und `ProjectVfsImpl(indexer, budget)`.

## Nutzer

Abhängigkeits-Updates · Suche (Dateiart-/Modulfilter, Live-Neusuche) · Agent (Dateiliste, Lesen, Grep,
Projektübersicht) · Editor („Datei schnell öffnen“, Puffer-Überlagerung, LSP `didChangeWatchedFiles`) ·
Gradle (Modulliste, Modul-Auswahl) · Module Maker · Dateibaum (automatisch aktualisieren) · Layout-Liste ·
Java→Kotlin- und XML→Compose-Scanner · Projekt-Info (Zeilenzahl-Cache).

## Nicht über das VFS

Git (JGit hat einen eigenen Index), Gradle-Build, Terminal, Sicherungen (Backup-Kopien) – diese brauchen den
echten Plattenstand.
