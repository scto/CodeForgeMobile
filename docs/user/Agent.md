# KI-Agent

Der Agent arbeitet im geöffneten Projekt mit Werkzeugen. Lesende Werkzeuge laufen sofort; Änderungen und
Ausführungen (Build, Netzwerk) gibt man im Modus „Einzeln fragen“ einzeln frei. Jede Änderung eines Zuges lässt sich
über „Rückgängig“ zurücknehmen. Mehrere Werkzeuge und das Takten der Anfragen folgen dem Vorbild von
[CodeAssist](https://github.com/tyron12233/CodeAssist) (GPL-3.0).

## Werkzeuge

| Gruppe | Werkzeuge | Freigabe |
|---|---|---|
| Dateien | `read_file`, `list_dir`, `search_text`, `create_file`, `edit_file`, `delete_path`, `move_path`, `rename_path` | Ändern: ja |
| Finden | `list_files` (Dateibaum bis Tiefe 8), `search_files` (unscharf nach Name), `glob` (`**/*.kt`, `{a,b}`, neueste zuerst), `grep` (Regex, `include`-Glob) | nein |
| Git & Editor | `git_status`, `git_diff` (Arbeitskopie oder `staged`), `open_in_editor` (Datei öffnen, optional Zeile) | nein |
| Sprachserver | `find_symbol`, `go_to_definition`, `find_references`, `rename_symbol`, `list_quick_fixes`, `apply_quick_fix`, `organize_imports`, `format_file` | Ändern: ja |
| Projekt | `project_overview`, `project_diagnostics`, `get_diagnostics`, `list_tasks`, `run_gradle` | Build: ja |
| Abhängigkeiten | `search_dependency` (Maven Central, Google Maven), `add_dependency` (Version Catalog oder Build-Datei) | ja |
| Netz | `web_fetch`, `http_request` | ja |
| Rückfragen | `ask_user` (Antwortknöpfe oder eigene Antwort) | nein |
| Gedächtnis | `read_memory`, `write_memory` – Notizen je Projekt im App-Speicher, gehen in den System-Prompt | nein |
| Bilder | `view_image` (PNG/JPEG/GIF/WebP), `screenshot_preview` (rendert eine Compose-`@Preview`) | Vorschau: ja |
| Sonst | `todo_write`, Werkzeuge aus Plugins und MCP-Servern | je nach Werkzeug |

* `find_symbol` sucht Deklarationen ohne Sprachserver. Die übrigen Sprachserver-Werkzeuge brauchen einen laufenden
  Server für die Sprache; eine nicht im Editor geöffnete Datei meldet der Agent kurz beim Server an und wieder ab.
* Die Such- und Listenwerkzeuge blenden Build-Ordner (`build`, `.gradle`, `.git`, `.idea` …) aus.
* `move_path`/`rename_path` verschieben nur Textdateien; Paket- und Import-Zeilen passt der Agent danach selbst an.
* Bilder gehen nur mit der jeweils nächsten Anfrage an das Modell und werden nicht im Verlauf gespeichert.

## Regeln je Werkzeug

Über **Werkzeuge** (Regler-Symbol im Kopf des Agenten) lässt sich jedes Werkzeug einzeln festlegen:

| Regel | Wirkung |
|---|---|
| Standard | Der Modus oben entscheidet (Fragen / Automatisch / Plan). Lesende Werkzeuge laufen ohne Rückfrage. |
| Erlauben | Läuft ohne Rückfrage – im Plan-Modus bleiben ändernde Werkzeuge trotzdem gesperrt. |
| Fragen | Fragt immer nach, auch bei lesenden Werkzeugen und im Modus „Automatisch“. |
| Sperren | Wird nie ausgeführt; der Agent erhält einen Hinweis und arbeitet ohne das Werkzeug weiter. |

Bei einer Rückfrage setzt **Dieses Werkzeug immer erlauben** die Regel „Erlauben“. Die Regeln gelten für alle Projekte
und liegen in `tool-rules.json` im Agent-Ordner der App.

## Erwähnungen

In der Nachricht hängen Erwähnungen Inhalte direkt an, sodass der Agent sie nicht erst suchen muss:

| Erwähnung | Angehängt wird |
|---|---|
| `@file:pfad` | der Inhalt der Datei (bis 20 000 Zeichen) |
| `@folder:pfad` | die Dateiliste des Ordners (bis 300 Dateien) |
| `@problems` | die aktuellen Fehler und Warnungen der Sprachserver und des Builds |
| `@git` | der nicht committete Diff |
| `@selection` | der markierte Text im Editor (mit Datei und Zeilen) |
| `@terminal` | das Ende der Ausgabe der zuletzt geöffneten Terminalsitzung (bis 8 000 Zeichen) |

Beim Tippen von `@` erscheinen Vorschläge; nach `@file:` bzw. `@folder:` werden passende Pfade unscharf gesucht.

## Einstieg

Ein leerer Chat zeigt Projekt und aktives Modell („Anbieter · Modell“) und vier Vorschläge: Projektstruktur
erklären, geöffnete Datei überprüfen (hängt die aktive Datei per `@file:` an), fehlgeschlagenen Build erklären
(hängt `@problems` an) und „Wo wird etwas behandelt?“ (füllt nur die Eingabe vor). Unter der Eingabe stehen Projekt
und Modell; **Einstellungen** öffnet Werkzeuge & Berechtigungen.

Der Dialog **Werkzeuge** zeigt oben, ob die Projektregeln bestätigt sind, und den Ordner, auf den der Agent beschränkt
ist. Jedes Werkzeug trägt ein Abzeichen mit seiner Wirkung im aktuellen Modus: *Erlaubt*, *Fragt* oder *Gesperrt*.

`get_app_settings` liest die Einstellungen der IDE selbst (Theme, Farbschema, Dichte, Editor-Schrift und -Größe,
Tabweite, Umbruch …) – nur lesend.

## Reiter

| Reiter | Inhalt |
|---|---|
| Chat | Verlauf und Eingabe |
| Aktivität | alle Werkzeugaufrufe mit Status; Tipp zeigt das Ergebnis |
| Plan | Aufgabenliste des Agenten mit Fortschritt; Knopf für den Plan-Modus |
| Änderungen | Dateiänderungen aller Züge, neueste zuerst, mit Diff, „Im Editor öffnen“ und „Rückgängig“ |
| Kontext | was automatisch mitgeschickt wird, mit Vorschau |

Freigabe-Karten und Rückfragen erscheinen in jedem Reiter.

## Automatischer Kontext

Im Reiter **Kontext** legst du fest, was jeder Nachricht ohne Erwähnung mitgegeben wird (gespeichert in
`context.json`):

| Schalter | Standard | Mitgeschickt wird |
|---|---|---|
| Aktuelle Datei | an | Inhalt des aktiven Editor-Tabs, auch ungespeichert (bis 12 000 Zeichen) |
| Offene Tabs | an | Pfade aller offenen Tabs |
| Verwandte Dateien | aus | Dateien mit gleichem Namensstamm (`LoginScreen` → `LoginViewModel`, `LoginViewModelTest`) und im selben Ordner |
| Projektdateien | aus | Liste von bis zu 300 Dateien |
| Probleme | aus | bis zu 30 Fehler und Warnungen |
| Git-Status | aus | Branch und geänderte Dateien |

Die Vorschau zeigt jeden Abschnitt mit geschätzter Token-Zahl; nach dem Senden zeigt sie, was tatsächlich
mitgeschickt wurde. Eine per `@file:` erwähnte Datei wird nicht zusätzlich als aktuelle Datei angehängt. Nur Dateien
im Projekt zählen. Im Chat steht weiterhin nur deine Nachricht.

## Mehrere Schlüssel und Anfragelimit

Einstellungen → KI → „Agent: Ersatzschlüssel und Limit“ (für den aktiven Anbieter):

* **Ersatzschlüssel** (einer pro Zeile): Meldet der Anbieter für den Hauptschlüssel ein Minutenlimit (HTTP 429),
  ein erschöpftes Kontingent oder einen ungültigen Schlüssel, bevor etwas gestreamt wurde, geht dieselbe Anfrage mit
  dem nächsten Schlüssel raus. Ein Schlüssel nach 429 pausiert 60 s (oder so lange, wie der Anbieter nennt), nach
  Kontingent-Ende eine Stunde, ein abgelehnter bis zur nächsten Änderung der Schlüssel.
* **Anfragen pro Minute**: Der Agent wartet vor einer Anfrage, statt ins Limit zu laufen (Anzeige „Warte … s“).
  Leer lassen: Nach einem 429 lernt der Agent selbst ein Limit (eine Anfrage weniger als in der letzten Minute).

## OpenRouter

„Mit OpenRouter anmelden“ öffnet den Browser (OAuth mit PKCE); OpenRouter gibt einen Schlüssel des eigenen Kontos
zurück, die App trägt ihn ein. „Verbrauch abfragen“ zeigt Gratis-Anfragen heute, Budget und Ausgaben
(`GET /api/v1/key`).

## MCP

* **Anmeldung bei MCP-Servern:** Antwortet ein HTTP-Server mit 401, zeigt die Verbindungsliste „Anmeldung nötig“.
  „Anmelden“ führt die OAuth-Anmeldung nach der MCP-Spezifikation durch (Metadaten, dynamische Registrierung, PKCE)
  und speichert die Tokens im privaten App-Speicher; abgelaufene werden automatisch erneuert. Server ohne
  dynamische Registrierung: Token weiter als Header eintragen.
* **CodeForge als MCP-Server:** Verbindungen → „CodeForge als MCP-Server“. Die App bietet die Werkzeuge des Agenten
  (ohne die MCP-Werkzeuge selbst) unter `http://127.0.0.1:8765/mcp` an, nur auf dem Gerät erreichbar und nur mit dem
  Token (`Authorization: Bearer …`). „Konfiguration kopieren“ liefert eine `.mcp.json` für Claude Code, Cursor u. a.
  Dieselben Freigaben wie im Agenten gelten – Änderungen bestätigt man im Agenten-Panel; im Plan-Modus werden sie
  abgelehnt. Ressourcen: `codeforge://project/overview`, `codeforge://project/memory`.

## Geprüft / offen

* Werkzeuge, Schlüsselwechsel, Takt, MCP-Server (HTTP-Rundlauf mit Token) und das Parsen der Anmeldung sind mit
  Unit-Tests geprüft.
* **Nicht auf einem Gerät** ausprobiert: Sprachserver-Werkzeuge, Compose-Vorschau als Bild, OpenRouter- und
  MCP-Anmeldung im Browser, externe Agenten am eigenen MCP-Server.
