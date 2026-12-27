# Vorlage: Icon-Paket

Datei-/Ordner-Icons für Dateibaum, Tabs, Suche und Git (PNG/WebP/JPEG, kein SVG).

* **Dateien:** `icons/theme.json` ordnet Namen/Endungen den Bildern zu
* **Verwendung:** Einstellungen → Erscheinungsbild → „Icon-Pakete“
* **Bauen:** `python3 plugins/templates/build.py icon-theme` → `templates/build/icon-theme.zip`
* **Installieren:** Einstellungen → Store → Installiert → „+“ (Sideload) oder als Store-Eintrag (Kategorie siehe `docs/plugins/entwickler-leitfaden.md`).
* **Anpassen:** `id` in `plugin.json` ändern (eindeutig, z. B. `com.deinname.mein-plugin`), Texte und Dateien ersetzen.
