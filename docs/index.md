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

Native Android-IDE fürs Smartphone mit Sora Editor, Termux-Shell, Git, Language Server, Debugger, Compose-Live-Preview, visuellem Layout-Designer und Plugin-Store – gebaut mit Kotlin und Jetpack Compose im UI3-Design.

[APK herunterladen](https://github.com/scto/CodeForgeMobile/releases){ .md-button .md-button--primary }
[Anwenderhandbuch](user/Anwenderhandbuch.md){ .md-button }
[Quellcode](https://github.com/scto/CodeForgeMobile){ .md-button }

</div>

<div class="cf-grid" markdown>

<div class="cf-card" markdown>
### Store
<span class="cf-meta">Plugins · Themes · Werkzeuge</span>

Farbschemata, Icon-Pakete, Sprachpakete, LSP-Server, Formatierer und Werkzeug-Plugins. Der Katalog wird live geladen; die App nutzt denselben Katalog unter Einstellungen → Store.

[Zum Store](store.md){ .md-button .md-button--primary }
</div>

<div class="cf-card" markdown>
### APT-Repo
<span class="cf-meta">Pakete für die Termux-Shell</span>

Eigenes, signiertes APT-Repository für das Präfix `com.codeforge.app`: JDK, Build-Werkzeuge, Git und mehr. Durchsuchbar, mit Quellzeile zum Einbinden.

[Zum APT-Repo](apt.md){ .md-button .md-button--primary }
</div>

<div class="cf-card" markdown>
### Plugins entwickeln
<span class="cf-meta">Plugin-System · Leitfaden · API 5</span>

Vom Farbschema bis zum Code-Plugin mit eigener Oberfläche: Aufbau des Systems, Schritt-für-Schritt-Leitfaden, Manifest- und API-Referenz.

[Zum Leitfaden](plugins/entwickler-leitfaden.md){ .md-button .md-button--primary }
[Plugin-System](plugins/plugin-system.md){ .md-button }
</div>

<div class="cf-card" markdown>
### Dokumentation
<span class="cf-meta">Handbücher · Entwickler · API</span>

Anwenderhandbuch (DE), User Guide (EN), Entwicklerhandbuch mit Modulgraph, UI3-Designsystem und die KDoc-API-Referenz.

[Zur Dokumentation](user/Anwenderhandbuch.md){ .md-button .md-button--primary }
[API-Referenz](api/index.html){ .md-button }
</div>

</div>

## Screenshots

| Startseite | Editor-Tabs | Unteres Panel |
|:---:|:---:|:---:|
| ![Startseite (Hell)](screenshots/welcome-light.png#only-light){ width=200 }![Startseite (Dunkel)](screenshots/welcome-dark.png#only-dark){ width=200 } | ![Editor-Tabs (Hell)](screenshots/editor-tabs-light.png#only-light){ width=200 }![Editor-Tabs (Dunkel)](screenshots/editor-tabs-dark.png#only-dark){ width=200 } | ![Probleme (Hell)](screenshots/build-problems-light.png#only-light){ width=200 }![Probleme (Dunkel)](screenshots/build-problems-dark.png#only-dark){ width=200 } |
| **Einrichtung** | **Theme-Builder** | **Erscheinungsbild** |
| ![Einrichtung (Hell)](screenshots/toolchain-light.png#only-light){ width=200 }![Einrichtung (Dunkel)](screenshots/toolchain-dark.png#only-dark){ width=200 } | ![Theme-Builder (Hell)](screenshots/theme-builder-light.png#only-light){ width=200 }![Theme-Builder (Dunkel)](screenshots/theme-builder-dark.png#only-dark){ width=200 } | ![Erscheinungsbild (Hell)](screenshots/appearance-light.png#only-light){ width=200 }![Erscheinungsbild (Dunkel)](screenshots/appearance-dark.png#only-dark){ width=200 } |

Die Bilder entstehen aus Compose-Screenshot-Tests mit Beispieldaten; Schriften und Systemleisten können auf einem Gerät abweichen.

!!! warning "Entwicklungsstand"
    Die Release-Pipeline läuft, die Release-APK ist aber noch nicht auf Geräten geprüft. Stand und offene Punkte: [Release Notes](release-notes/index.md).
