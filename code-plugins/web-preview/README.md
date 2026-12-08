# Web-Vorschau

Vorschau für HTML- und Markdown-Dateien in einer WebView (Befehlspalette → „Web-Vorschau (HTML)“ bzw.
„Web-Vorschau (Markdown)“). Der Inhalt kommt live aus dem Editor, auch ungespeichert.

* **Markdown:** eigener Renderer (`MarkdownHtml`, ohne Abhängigkeiten) für CommonMark und GFM – Überschriften
  (ATX/Setext), verschachtelte und nummerierte Listen, Aufgaben, Zitate, Code (Zäune, Einrückung), Tabellen mit
  Ausrichtung, Bilder mit relativen Pfaden, Links und Referenzen, Autolinks, Fußnoten, eingebettetes HTML.
  Gestaltet in den Farben des App-Themes.
* **Sicherheit:** JavaScript und Netzwerk sind aus und lassen sich je Vorschau einschalten. Die WebView liest nur
  Dateien im Projektordner (bzw. im Ordner der Datei); `content://`, Zugriffe zwischen Dateien und alles außerhalb
  werden blockiert. Netzlinks öffnen den Browser, Links auf Projektdateien den Editor.

Bauen: `./gradlew :code-plugins:web-preview:packagePlugin` → `code-plugins/out/web-preview/`.
