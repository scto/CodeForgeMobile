# Rust-Toolchain

<!-- Generiert von scripts/generate_plugin_readmes.py – Änderungen in plugin.json oder README.extra.md -->

**Werkzeug-Plugin** · Version 1.0.0 · API 2 · ab CodeForgeMobile 3.6.3

`com.codeforge.plugin.rust-toolchain.tool`

Installiert Rust 1.99.1 nativ für Android (nullij/android-rust-toolchain, gespiegelt in scto/codeforge-tools): rustc, cargo, rustdoc, rustfmt, rust-analyzer und rust-src, dazu clang als Linker; setzt RUST_ROOT und PATH für Terminals. Ersetzt das fehlende Paket `rust`. Befehle im PT-Menü des Dateibaums (Berechtigung shell).

## Bedienung

Werkzeuge erscheinen im **PT-Menü** im Kopf des Dateibaums; die Ausgabe läuft live mit.

* **Toolchain testen** – Versionen zeigen und ein Hallo-Welt-Projekt mit cargo run bauen
* **cargo build** – Projekt bauen
* **cargo run** – Bauen und ausführen
* **cargo test** – Tests ausführen
* **cargo check** – Schnell prüfen ohne zu bauen
* **cargo fmt** – Code formatieren
* **cargo new** – Neues Cargo-Projekt im Projektordner anlegen
* **cargo clean** – target/ löschen

## Voraussetzungen

Fehlende Programme installiert die App nach dem Plugin automatisch (Termux-Paket bzw. passende Ubuntu-Quelle); ein roter Punkt in der Plugin-Verwaltung zeigt, was noch fehlt.

* `rust` über `pkg` (geprüft über `cargo`)
* `clang` über `pkg` (geprüft über `clang`)

## Berechtigungen

* `shell` – Programme im Terminal-Umfeld ausführen (Termux/Ubuntu)

## Installation

* **Store:** in der App unter **Plugins → Store** nach „Rust-Toolchain“ suchen oder im [Web-Store](https://scto.github.io/codeforge-store/).
* **Sideload:** Ordner `plugins/tools/src/com.codeforge.plugin.rust-toolchain.tool` als ZIP packen und in der Plugin-Verwaltung mit „+“ installieren.
