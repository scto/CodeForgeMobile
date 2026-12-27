---
hide:
  - navigation
  - toc
---

<div class="cf-hero" markdown>

<div class="cf-hero-row" markdown>
<img class="cf-basti-hero" src="assets/basti.gif" alt="Basti, ein Golden Retriever im Pixel-Stil, wedelt mit der Rute" width="128" height="128">
<div markdown>

# CodeForge Mobile

*Gewidmet [Basti](basti.md), meinem Golden Retriever.*

</div>
</div>

Vollständige Android-IDE fürs Smartphone: zwei Editoren (Sora und xedit), Termux-Shell und Ubuntu per PRoot, Git,
Sprachserver, Debugger, Compose-Vorschau, Layout-Designer, Asset Studio, Theme-Builder, KI-Agent und ein
Plugin-System mit eigenem Store – gebaut mit Kotlin und Jetpack Compose im UI3-Design.

[APK herunterladen](https://github.com/scto/CodeForgeMobile/releases){ .md-button .md-button--primary }
[Anwenderhandbuch](user/Anwenderhandbuch.md){ .md-button }
[Quellcode](https://github.com/scto/CodeForgeMobile){ .md-button }

</div>

<div class="cf-grid" markdown>

<div class="cf-card" markdown>
### Store
<span class="cf-meta">Plugins · Themes · Werkzeuge</span>

Über 330 Pakete: Farbschemata, Icon-Pakete, Sprach-Suiten, Sprachserver, Formatierer, Werkzeuge, Projektvorlagen und
Code-Plugins wie SVG-Studio und Design-Studio. Die App nutzt denselben Katalog unter Einstellungen → Store.

[Zum Store](store.md){ .md-button .md-button--primary }
</div>

<div class="cf-card" markdown>
### APT-Repo
<span class="cf-meta">Pakete für die Termux-Shell</span>

Eigenes, signiertes APT-Repository für das Präfix `com.codeforge.app`: JDK, Build-Werkzeuge, Git und mehr.
Durchsuchbar, mit Quellzeile zum Einbinden.

[Zum APT-Repo](apt.md){ .md-button .md-button--primary }
</div>

<div class="cf-card" markdown>
### Plugins entwickeln
<span class="cf-meta">Plugin-System · Leitfaden · API 11</span>

Vom Farbschema bis zum Code-Plugin mit eigener Oberfläche und Zugriff auf die KI der App: Aufbau des Systems,
Schritt-für-Schritt-Leitfaden, Manifest- und API-Referenz.

[Zum Leitfaden](plugins/entwickler-leitfaden.md){ .md-button .md-button--primary }
[Plugin-System](plugins/plugin-system.md){ .md-button }
</div>

<div class="cf-card" markdown>
### Dokumentation
<span class="cf-meta">Handbücher · Entwickler · API</span>

Anwenderhandbuch (DE), User Guide (EN), Entwicklerhandbuch mit Repository-Aufbau und Modulgraph, aktueller Stand,
UI3-Designsystem und die KDoc-API-Referenz.

[Entwicklerhandbuch](dev/DeveloperGuide.md){ .md-button .md-button--primary }
[API-Referenz](api/index.html){ .md-button }
</div>

</div>

## Bildschirmfotos

| Startseite | Editor | Unteres Panel |
|:---:|:---:|:---:|
| ![Startseite (hell)](screenshots/welcome-light.png#only-light){ width=200 }![Startseite (dunkel)](screenshots/welcome-dark.png#only-dark){ width=200 } | ![Editor (hell)](screenshots/editor-tabs-light.png#only-light){ width=200 }![Editor (dunkel)](screenshots/editor-tabs-dark.png#only-dark){ width=200 } | ![Probleme (hell)](screenshots/build-problems-light.png#only-light){ width=200 }![Probleme (dunkel)](screenshots/build-problems-dark.png#only-dark){ width=200 } |
| **Asset Studio** | **Theme-Builder** | **KI-Agent** |
| ![Asset Studio (hell)](screenshots/asset-studio-light.png#only-light){ width=200 }![Asset Studio (dunkel)](screenshots/asset-studio-dark.png#only-dark){ width=200 } | ![Theme-Builder (hell)](screenshots/theme-builder-light.png#only-light){ width=200 }![Theme-Builder (dunkel)](screenshots/theme-builder-dark.png#only-dark){ width=200 } | ![KI-Agent (hell)](screenshots/agent-light.png#only-light){ width=200 }![KI-Agent (dunkel)](screenshots/agent-dark.png#only-dark){ width=200 } |
| **Einrichtung** | **Debugger** | **Darstellung** |
| ![Einrichtung (hell)](screenshots/toolchain-light.png#only-light){ width=200 }![Einrichtung (dunkel)](screenshots/toolchain-dark.png#only-dark){ width=200 } | ![Debugger (hell)](screenshots/debug-light.png#only-light){ width=200 }![Debugger (dunkel)](screenshots/debug-dark.png#only-dark){ width=200 } | ![Darstellung (hell)](screenshots/appearance-light.png#only-light){ width=200 }![Darstellung (dunkel)](screenshots/appearance-dark.png#only-dark){ width=200 } |

Die Bilder entstehen aus Compose-Screenshot-Tests mit Beispieldaten; Schriften und Systemleisten weichen auf einem
Gerät leicht ab.

!!! info "Entwicklungsstand"
    Aktuelle Version: [Release Notes 3.15.34](release-notes/3.15.34.md) · Überblick: [Stand](dev/status.md) ·
    alle Versionen: [Release Notes](release-notes/index.md). Releases erscheinen als Vorabversionen; die
    Gerätetests laufen noch ([Checkliste](dev/geraetetest-checkliste.md)).
