# REST-Client (.http)

<!-- Generiert von scripts/generate_plugin_readmes.py – Änderungen in plugin.json oder README.extra.md -->

**Code-Plugin** · Version 1.1.0 · API 4

`com.codeforge.plugin.rest-client.code`

Sendet HTTP-Anfragen aus .http/.rest-Dateien (Format wie REST Client für VS Code: ### als Trenner, @variable = wert, {{variable}}) und zeigt Status, Zeit, Header und Antwort (JSON formatiert). Umgebungen aus http-client.env.json (JetBrains-Format, private Datei ergänzt) als Auswahl, Systemvariablen ({{$guid}}, {{$timestamp}}, {{$randomInt 1 10}}, {{$datetime iso8601}}) und Anfrage als cURL kopieren.

Kategorien: `tools/http`, `languages/web`  
Schlagwörter: http, rest, api, curl, json

## Bedienung


Aktiv bei: `onFileOpen:*.{http,rest}`.

## Berechtigungen

* `ui` – eigene Oberflächen (Seitenleiste, Fenster, Bildschirme, Statusleiste)
* `network` – Netzwerkzugriff

## Installation

* **Store:** in der App unter **Plugins → Store** nach „REST-Client (.http)“ suchen oder im [Web-Store](https://scto.github.io/codeforge-store/).
* Läuft im App-Prozess: im Store als Download, danach in der Plugin-Verwaltung mit „+“ installieren (Sideload).
* **Selbst bauen:** `./gradlew :code-plugins:rest-client:packagePlugin` → `code-plugins/out/rest-client/`.
