# Vorlage: Grammatik

Syntaxfarben für Dateien ohne eingebaute Grammatik (TextMate-JSON).

* **Dateien:** `grammars/mylang.tmLanguage.json`, Endung `.myl`
* **Verwendung:** Wirkt automatisch beim Öffnen einer `.myl`-Datei
* **Bauen:** `python3 plugins/templates/build.py grammar` → `templates/build/grammar.zip`
* **Installieren:** Einstellungen → Store → Installiert → „+“ (Sideload) oder als Store-Eintrag (Kategorie siehe `docs/plugins/entwickler-leitfaden.md`).
* **Anpassen:** `id` in `plugin.json` ändern (eindeutig, z. B. `com.deinname.mein-plugin`), Texte und Dateien ersetzen.
