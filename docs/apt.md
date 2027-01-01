---
hide:
  - navigation
  - toc
---

# APT-Repo

Signiertes Paket-Repository für die Termux-Shell von CodeForge Mobile (Präfix `com.codeforge.app`). Die App richtet es beim ersten Start ein; für eine manuelle Einbindung:

```bash
echo "deb https://scto.github.io/terminal-packages-codeforge stable main" > $PREFIX/etc/apt/sources.list
curl -fsSL https://scto.github.io/terminal-packages-codeforge/codeforge.asc -o $PREFIX/etc/apt/trusted.gpg.d/codeforge.asc
apt update
```

Schlüssel: [codeforge.asc](https://scto.github.io/terminal-packages-codeforge/codeforge.asc) · [Release](https://scto.github.io/terminal-packages-codeforge/dists/stable/Release) · [große Pakete](https://scto.github.io/terminal-packages-codeforge/large-packages.txt)

## Mehrere Repos: Main, Extras, Extras2

| Repo | Inhalt | Quelle (`deb`-Zeile) |
|---|---|---|
| **Main** | Bootstrap-Pakete, JDKs, Gradle, Git, Python, Node, LLVM, Sprachserver … | `deb https://scto.github.io/terminal-packages-codeforge stable main` |
| **Extras** | Terminal- und Git-Werkzeuge: lazygit, gitui, tig, delta, fzf, bat, eza, zoxide, starship, just, hyperfine, tokei, dust, duf, yq, glow, micro, ugrep, fastfetch … | `deb https://github.com/scto/terminal-packages-codeforge/releases/download/apt-extras ./` |
| **Extras2** | Weitere Sprachen und Sprachserver: Ruby, Lua 5.4, LuaJIT, lua-language-server, Zig + zls, Erlang/Elixir, Scala, Groovy, texlab | `deb https://github.com/scto/terminal-packages-codeforge/releases/download/apt-extras2 ./` |

Main liegt auf GitHub Pages (1-GB-Grenze, fast voll). Extras-Repos sind **flache** APT-Repos (Packages, Release und
`.deb` in einem Ordner) als Assets am Release `apt-<name>` – ohne Größengrenze, mit demselben Schlüssel signiert.
In der App: **Einstellungen → Paketmanager → Paketquellen** (Symbol oben rechts) → Vorlage „Extras“ / „Extras2“
hinzufügen → „Paketlisten aktualisieren“. Dort lassen sich auch eigene Repos anlegen, bearbeiten, ein- und ausschalten
und löschen. Von Hand:

```bash
echo "deb https://github.com/scto/terminal-packages-codeforge/releases/download/apt-extras ./" \
  > $PREFIX/etc/apt/sources.list.d/codeforge-extras.list
apt update && apt install lazygit
```

<div id="cf-apt" data-src="https://scto.github.io/terminal-packages-codeforge" data-archs="aarch64,arm"></div>

<noscript>Für die Paketliste wird JavaScript benötigt.</noscript>
