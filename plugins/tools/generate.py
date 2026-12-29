#!/usr/bin/env python3
"""Erzeugt Tool-Plugins: Formatierer (`contributes.formatters`), Language Server (`contributes.lspServers`) und
Werkzeuge für das PT-Menü des Dateibaums (`contributes.tools`, nur Sideload, Berechtigung `shell`; Skripte in scripts/).

ID:        com.codeforge.plugin.<name>.<art>   (art = formatter | lsp)     Publisher: codeforge
Benötigte Programme stehen in `contributes.requires`; die App installiert sie nach Bestätigung (Plugins-Bildschirm bzw. PT-Menü).

Aufruf: python3 plugins/tools/generate.py [ausgabeordner]   (Standard: plugins/tools/build)
Schreibt Quellen nach plugins/tools/src/<id>/ und ZIPs nach <ausgabeordner>/<id>.zip sowie je Art ein Sammelpaket (Bundle).
"""
import sys
from pathlib import Path
import os as _os
sys.path.insert(0, _os.path.join(_os.path.dirname(_os.path.abspath(__file__)), "..", "..", "scripts"))
import pluginkit  # noqa: E402

# ${home} = Termux-Home; das JDK liegt unter $PREFIX/lib/jvm (PREFIX = Home/../usr).
JDK21_HOME = "${home}/../usr/lib/jvm/java-21-openjdk"

ROOT = Path(__file__).resolve().parent
F = "${file}"

# (name, label, extensions, fileNames, command, install)
FORMATTERS = [
    ("prettier", "Prettier", ["js", "jsx", "mjs", "cjs", "ts", "tsx", "json", "css", "scss", "less", "html", "md", "yaml", "yml", "vue"], [],
     ["prettier", "--stdin-filepath", F], "npm install -g prettier"),
    ("shfmt", "shfmt", ["sh", "bash", "zsh"], [], ["shfmt", "-filename", F], "pkg install shfmt"),
    ("ruff-format", "Ruff Format", ["py", "pyi"], [], ["ruff", "format", "--stdin-filename", F, "-"], "pkg install ruff"),
    ("gofmt", "gofmt", ["go"], [], ["gofmt"], "pkg install golang"),
    ("rustfmt", "rustfmt", ["rs"], [], ["rustfmt", "--edition", "2021"], "codeforge-env install rust;1.99.1"),
    ("taplo-format", "Taplo Format", ["toml"], [], ["taplo", "format", "-"], "pkg install taplo"),
]

ZIG_VERSION, ZLS_VERSION = "0.17.1", "0.17.0"
# Server, die neue Host-Funktionen brauchen (zls: tar.xz-Downloads, ziglang.org, PATH-Voranstellung).
LSP_MIN_HOST = {"zls": "3.6.4", "graphql-lsp": "3.15.0"}
LIGHT_JSON_COMMIT = "5b6eb9a3f082c467eb080f9e47ea2ba0df80518a"

# (name, label, languages, command, install) – `languages` = Sprach-IDs des Editors; mehrere Server je Plugin möglich
LSP = [
    ("clangd", "clangd (C/C++)", [("clangd", ["c", "cpp"], ["clangd", "--background-index"])], "pkg install clang"),
    ("rust-analyzer", "rust-analyzer (Rust)", [("rust-analyzer", ["rust"], ["rust-analyzer"])], "codeforge-env install rust;1.99.1"),
    ("taplo", "Taplo (TOML)", [("taplo", ["toml"], ["taplo", "lsp", "stdio"])], "pkg install taplo"),
    ("gopls", "gopls (Go)", [("gopls", ["go"], ["gopls"])], "pkg install gopls"),
    ("ruff", "Ruff (Python-Linting)", [("ruff", ["python"], ["ruff", "server"])], "pkg install ruff"),
    ("neocmakelsp", "neocmakelsp (CMake)", [("neocmakelsp", ["cmake"], ["neocmakelsp", "stdio"])], "pkg install neocmakelsp"),
    ("dart", "Dart Analysis Server", [("dart", ["dart"], ["dart", "language-server"])], "pkg install dart"),
    ("bash-language-server", "Bash Language Server", [("bash-language-server", ["shellscript"], ["bash-language-server", "start"])],
     "npm install -g bash-language-server (optional: pkg install shellcheck shfmt)"),
    ("typescript-language-server", "TypeScript/JavaScript Language Server",
     [("typescript-language-server", ["typescript", "javascript"], ["typescript-language-server", "--stdio"])],
     "npm install -g typescript typescript-language-server"),
    ("pyright", "Pyright (Python)", [("pyright", ["python"], ["pyright-langserver", "--stdio"])], "npm install -g pyright"),
    ("web-langservers", "HTML/CSS/JSON Language Servers", [
        ("vscode-html-language-server", ["html"], ["vscode-html-language-server", "--stdio"]),
        ("vscode-css-language-server", ["css"], ["vscode-css-language-server", "--stdio"]),
        ("vscode-json-language-server", ["json"], ["vscode-json-language-server", "--stdio"])],
     "npm install -g vscode-langservers-extracted"),
    ("yaml-language-server", "YAML Language Server", [("yaml-language-server", ["yaml"], ["yaml-language-server", "--stdio"])],
     "npm install -g yaml-language-server"),
    ("graphql-lsp", "GraphQL Language Server", [("graphql-lsp", ["graphql"], ["graphql-lsp", "server", "-m", "stream"])],
     "npm install -g graphql-language-service-cli graphql"),
    # Zusatzserver für Web-Projekte („Zusätzlich starten“ neben HTML/CSS/TS bzw. den Framework-Suiten).
    ("tailwindcss", "Tailwind CSS IntelliSense",
     [("tailwindcss-language-server",
       ["html", "css", "scss", "less", "javascript", "typescript", "typescriptreact", "vue", "svelte", "astro", "markdown"],
       ["tailwindcss-language-server", "--stdio"])],
     "npm install -g @tailwindcss/language-server"),
    # Angular Language Service: Vorlagen (.html) und Komponenten (.ts); sucht TypeScript und @angular/language-service
    # in den globalen npm-Paketen ($PREFIX/lib/node_modules, PREFIX = Home/../usr).
    ("angular", "Angular Language Service",
     [("angular-language-server", ["html", "typescript"],
       ["ngserver", "--stdio", "--tsProbeLocations", "${home}/../usr/lib/node_modules",
        "--ngProbeLocations", "${home}/../usr/lib/node_modules"])],
     "npm install -g typescript @angular/language-server"),
    ("marksman", "marksman (Markdown)", [("marksman", ["markdown"], ["marksman", "server"])], "pkg install marksman"),
    # JVM-Server: Dateien kommen als Download-Voraussetzung (SHA-256 geprüft) nach ${deps}/<name>.
    # ${jvmArg} wird je JVM-Option des Nutzers wiederholt, ${jvmArgs} steht für alle (Einstellungen → Sprachserver).
    # JAVA_HOME fest auf JDK 21: JDT LS braucht mindestens Java 21, neuere Kotlin-LS-Fassungen ebenfalls –
    # unabhängig davon, welches JDK der Nutzer für Gradle gewählt hat (codeforge-env setup --jdk).
    ("kotlin-language-server", "Kotlin Language Server",
     [("kotlin-language-server", ["kotlin"], ["${deps}/kotlin-language-server/server/bin/kotlin-language-server"],
       {"KOTLIN_LANGUAGE_SERVER_OPTS": "${jvmArgs}", "JAVA_HOME": JDK21_HOME})],
     "Download server.zip 1.3.15 (Android Code Studio) von GitHub, JDK 21"),
    ("jdtls", "Eclipse JDT LS (Java)",
     [("jdtls", ["java"], ["python3", "${deps}/jdtls/bin/jdtls", "--jvm-arg=${jvmArg}"], {"JAVA_HOME": JDK21_HOME})],
     "Download jdt-language-server 1.45.0 von eclipse.org, JDK 21, Python"),
    # java-language-server (georgewfraser, MIT): schlanker Java-Server auf Basis von javac, Alternative zu JDT LS.
    # Gebaut für Java 17 in scto/codeforge-tools (upstream/java-language-server, scripts/build-java-language-server.sh).
    ("java-language-server", "java-language-server (Java)",
     [("java-language-server", ["java"], ["java", "${jvmArg}"] + [
         a for m in ("api", "code", "comp", "main", "tree", "model", "util")
         for a in ("--add-exports", f"jdk.compiler/com.sun.tools.javac.{m}=ALL-UNNAMED")] + [
         "--add-opens", "jdk.compiler/com.sun.tools.javac.api=ALL-UNNAMED",
         "-cp", "${deps}/java-language-server/classpath/*", "org.javacs.Main"])],
     "Download java-language-server 0.2.49 aus scto/codeforge-tools, JDK 21"),
    ("lemminx", "LemMinX (XML)",
     [("lemminx", ["xml"], ["java", "${jvmArg}", "-jar", "${deps}/lemminx/org.eclipse.lemminx-uber.jar"])],
     "Download lemminx-uber.jar 0.31.2 von eclipse.org, JDK 21"),
    # Rust-Server (tree-sitter, ohne JVM/Gradle-Import); Alternative zu Kotlin LS/JDT LS – beide schaltet man in
    # Einstellungen → Sprachserver getrennt ab. Termux-Binary je Architektur aus dem Release termux-8 von scto/kmp-lsp.
    ("kmp-lsp", "kmp-lsp (Kotlin/Java/Swift)",
     # kmp-lsp startet für Bibliotheks-Symbole `java -jar kmp-jar-indexer.jar` (ohne eigene Optionen); der
     # java-Launcher liest JDK_JAVA_OPTIONS – darüber kommen die JVM-Optionen aus den Einstellungen an.
     [("kmp-lsp", ["kotlin", "java", "swift"], ["${deps}/kmp-lsp/kmp-lsp"], {"JDK_JAVA_OPTIONS": "${jvmArgs}"})],
     "Download kmp-lsp termux-8 von GitHub (aarch64/x86_64)"),
    # light-json-lsp (Rust, tree-sitter, MIT) aus Xed-Editor/JSON-LSP: schneller JSON/JSONC-Server mit Schemas,
    # Formatierung und Schlüssel-Sortierung – Alternative zu vscode-json-language-server ohne Node.js.
    ("light-json-lsp", "light-json-lsp (JSON)",
     [("light-json-lsp", ["json"], ["${deps}/light-json-lsp/light-json-lsp"])],
     "Download light-json-lsp von GitHub (aarch64/arm/x86_64)"),
    # ZLS braucht `zig` im PATH; beide sind statische Binaries (Zig-Release von ziglang.org, ZLS von GitHub).
    # PATH aus `env` wird dem PATH der Umgebung vorangestellt (LspServerResolverImpl).
    ("zls", "ZLS (Zig)",
     [("zls", ["zig"], ["${deps}/zls/zls"], {"PATH": "${deps}/zig"})],
     f"Download Zig {ZIG_VERSION} von ziglang.org und ZLS {ZLS_VERSION} von GitHub (aarch64/arm/x86_64)"),
]


def _dl(name, url, sha256, archive, check):
    return {"manager": "download", "name": name, "url": url, "sha256": sha256, "archive": archive, "check": check}


def _r(manager, name, check=None):
    d = {"manager": manager, "name": name}
    if check:
        d["check"] = check
    return d


NODE = _r("pkg", "nodejs", "node")
# JDK 21 für alle JVM-Werkzeuge (JDT LS verlangt mindestens 21; JDK 17 bleibt nur für alte Gradle-Projekte).
JDK = _r("pkg", "openjdk-21", "java")
# Voraussetzungen je Plugin-Name (Formatierer und Language Server)
REQUIRES = {
    "prettier": [NODE, _r("npm", "prettier")],
    "shfmt": [_r("pkg", "shfmt")],
    "ruff-format": [_r("pkg", "ruff")],
    "gofmt": [_r("pkg", "golang", "gofmt")],
    "rustfmt": [_r("pkg", "rust", "rustfmt")],
    "taplo-format": [_r("pkg", "taplo")],
    "clangd": [_r("pkg", "clang", "clangd")],
    "rust-analyzer": [_r("pkg", "rust", "rust-analyzer")],
    "taplo": [_r("pkg", "taplo")],
    "gopls": [_r("pkg", "gopls")],
    "ruff": [_r("pkg", "ruff")],
    "neocmakelsp": [_r("pkg", "neocmakelsp")],
    "dart": [_r("pkg", "dart")],
    "bash-language-server": [NODE, _r("npm", "bash-language-server")],
    "typescript-language-server": [NODE, _r("npm", "typescript", "tsc"), _r("npm", "typescript-language-server")],
    "pyright": [_r("pkg", "python", "python3"), NODE, _r("npm", "pyright", "pyright-langserver")],
    "web-langservers": [NODE, _r("npm", "vscode-langservers-extracted", "vscode-html-language-server")],
    "yaml-language-server": [NODE, _r("npm", "yaml-language-server")],
    "graphql-lsp": [NODE, _r("npm", "graphql-language-service-cli", "graphql-lsp"), _r("npm", "graphql")],
    "tailwindcss": [NODE, _r("npm", "@tailwindcss/language-server", "tailwindcss-language-server")],
    "angular": [NODE, _r("npm", "typescript", "tsc"), _r("npm", "@angular/language-server", "ngserver")],
    "marksman": [_r("pkg", "marksman")],
    # Build 1.3.15 aus dem Android-Code-Studio-Umfeld (fwcd-Basis, MIT, Java-17-Bytecode; ohne SQLite/H2-Symbolcache,
    # dessen glibc-Native-Libs unter Android nicht laden). Upstream fwcd hat zuletzt 1.3.13 veröffentlicht.
    "kotlin-language-server": [JDK, _dl(
        "kotlin-language-server", "https://github.com/AndroidCSOfficial/acs-language-servers/releases/download/v1.3.15/server.zip",
        "a8b2e5f4a97939bc7a0c8c79d02aec74ceef1235b405b0df07058025dfd3e462", "zip", "server/bin/kotlin-language-server")],
    "jdtls": [JDK, _r("pkg", "python", "python3"), _dl(
        "jdtls", "https://download.eclipse.org/jdtls/milestones/1.45.0/jdt-language-server-1.45.0-202502271238.tar.gz",
        "c09e79e958beb5ce41fb3b5097aec0455298bc88a14c8e41462b57edb2812797", "tar.gz", "bin/jdtls")],
    "kmp-lsp": [
        {**_dl("kmp-lsp", "https://github.com/scto/kmp-lsp/releases/download/termux-8/kmp-lsp-termux-aarch64.tar.gz",
               "6addee287ac55d72e90ec264fc77cec86a43d1561249223821bfaede16b09344", "tar.gz", "kmp-lsp"),
         "arch": "aarch64", "stripTopDir": True},
        {**_dl("kmp-lsp", "https://github.com/scto/kmp-lsp/releases/download/termux-8/kmp-lsp-termux-x86_64.tar.gz",
               "5adc17a84667bfc099e99dc53d176841280e5de00cd73f238f0b87879811e827", "tar.gz", "kmp-lsp"),
         "arch": "x86_64", "stripTopDir": True}],
    "light-json-lsp": [
        {**_dl("light-json-lsp", f"https://github.com/Xed-Editor/JSON-LSP/raw/{LIGHT_JSON_COMMIT}/bin/{abi}/light-json-lsp",
               sha, "file", "light-json-lsp"), "arch": arch}
        for arch, abi, sha in (
            ("aarch64", "arm64-v8a", "64b2ec7d5dd412716bdd846ababc87f6fa6aeaf300a19af7e1e4e77a876d6f92"),
            ("arm", "armeabi-v7a", "c991031f0a5731871e45db09ac6f0f90e1dc0b4b5a6709719d36ecb53abfe3f0"),
            ("x86_64", "x86_64", "e2715e29ad59af3168dc5c5ba3d596dd033099c57b986d7f5b5e1e5dd4504047"))],
    "zls": [
        *({**_dl("zig", f"https://ziglang.org/download/{ZIG_VERSION}/zig-{arch}-linux-{ZIG_VERSION}.tar.xz",
                 sha, "tar.xz", "zig"), "arch": arch, "stripTopDir": True}
          for arch, sha in (
              ("aarch64", "a1546d5646eb184437918d6635ca6b762a0e889eac09cef720ee7a1ed3fe7795"),
              ("arm", "45b5262ef4d4d1e70d21683b2ef4c1b765b067f34a13e2aa57d5f92bb02382a9"),
              ("x86_64", "3581863e3cbcfd0fce0efc682ce7e9e93da96668a977791d356a26d2a7e9b17a"))),
        *({**_dl("zls", f"https://github.com/zigtools/zls/releases/download/{ZLS_VERSION}/zls-{arch}-linux.tar.xz",
                 sha, "tar.xz", "zls"), "arch": arch}
          for arch, sha in (
              ("aarch64", "0d314f3cab30da770328e1b8c84ab89bb308e56dbc26a85ac82429ff02b44873"),
              ("arm", "51542693ec0a19cf870f95e6f06971af84779cbe294d8899fa6484131ced43e7"),
              ("x86_64", "dfa4514e1868803fdf2ae56832c88b9d400094d70ea6bb136b57bcc91af10258")))],
    "java-language-server": [JDK, _dl(
        "java-language-server",
        "https://github.com/scto/codeforge-tools/raw/main/dist/java-language-server-0.2.49-r1.tar.gz",
        "8be7cc93fa1952f04fdd35b66352da2fd4c8dd45b6e4209a23e377a164d1c416", "tar.gz", "classpath/java-language-server.jar")],
    "lemminx": [JDK, _dl(
        "lemminx", "https://download.eclipse.org/lemminx/releases/0.31.2/org.eclipse.lemminx-uber.jar",
        "f4fde164e785c635e5f86361dbf4b993bfe2c5f83fdb52891d058b7dfc9bcfc8", "file", "org.eclipse.lemminx-uber.jar")],
}

MAVEN = "https://repo1.maven.org/maven2"
GJF_VERSION, KTFMT_VERSION = "1.37.0", "0.65"


def _bool(key, title, desc, default=True):
    return {"key": key, "type": "boolean", "title": title, "description": desc, "default": str(default).lower()}


def _heap(default):
    return {"key": "heapMb", "type": "number", "title": "JVM-Heap (MB)", "description": "Obergrenze für -Xmx.",
            "default": str(default), "min": 128, "max": 2048}


# JVM-Formatierer mit Einstellungsseite: Schalter über bedingte Platzhalter `${setting:key=WERT?--flag}` (Element entfällt,
# wenn die Bedingung nicht zutrifft). JARs kommen als geprüfter Download aus Maven Central nach ${deps}/<name>.
JVM_FAST = ["-Xmx${setting:heapMb}m", "-XX:+UseSerialGC", "-XX:TieredStopAtLevel=1"]
# ktlint gibt es nicht im APT-Repo: JAR von Maven Central (Prüfsumme aus ktlint-cli-…-all.jar.sha256).
KTLINT_VERSION = "1.8.0"
KTLINT_SHA256 = "369ad2b789f95a011f807e1fcb690ccef80bd7cd014fd139e73ae82dcc0baeab"
KTLINT_CMD = ["java", "-XX:+UseSerialGC", "-XX:TieredStopAtLevel=1", "-jar", f"${{deps}}/ktlint/ktlint-cli-{KTLINT_VERSION}-all.jar"]
GJF_EXPORTS = [f"--add-exports=jdk.compiler/com.sun.tools.javac.{p}=ALL-UNNAMED" for p in ("api", "code", "file", "parser", "tree", "util")]
# (name, label, extensions, command, settings, requires, beschreibung)
JVM_FORMATTERS = [
    ("google-java-format", "google-java-format", ["java"],
     ["java", *JVM_FAST, *GJF_EXPORTS, "-jar", "${deps}/google-java-format/google-java-format.jar",
      "--style=${setting:style}", "--max-line-length=${setting:maxLineLength}", "${setting:sortImports=false?--skip-sorting-imports}",
      "${setting:removeUnused=false?--skip-removing-unused-imports}", "${setting:reflowStrings=false?--skip-reflowing-long-strings}",
      "${setting:formatJavadoc=false?--skip-javadoc-formatting}", "${setting:reorderModifiers=false?--skip-reordering-modifiers}",
      "${setting:importsOnly?--fix-imports-only}", "--assume-filename", "${fileName}", "-"],
     [{"key": "style", "type": "choice", "title": "Stil", "default": "google",
       "description": "Google Java Style (2 Leerzeichen) oder AOSP (4 Leerzeichen, Android).",
       "options": [{"value": "google", "label": "Google Java Style"}, {"value": "aosp", "label": "AOSP (Android)"}]},
      {"key": "maxLineLength", "type": "number", "title": "Maximale Zeilenlänge", "description": "--max-line-length (Standard 100).",
       "default": "100", "min": 40, "max": 400},
      _bool("sortImports", "Importe sortieren", "Aus: --skip-sorting-imports"),
      _bool("removeUnused", "Unbenutzte Importe entfernen", "Aus: --skip-removing-unused-imports"),
      _bool("reflowStrings", "Lange Strings umbrechen", "Aus: --skip-reflowing-long-strings"),
      _bool("formatJavadoc", "Javadoc formatieren", "Aus: --skip-javadoc-formatting"),
      _bool("reorderModifiers", "Modifier ordnen", "JLS-Reihenfolge; aus: --skip-reordering-modifiers"),
      _bool("importsOnly", "Nur Importe korrigieren", "--fix-imports-only: sonst nichts umformatieren", False),
      _heap(256)],
     [JDK, _dl("google-java-format", f"{MAVEN}/com/google/googlejavaformat/google-java-format/{GJF_VERSION}/google-java-format-{GJF_VERSION}-all-deps.jar",
               "834b2a0c38cb774953322a84b5ca3f2f40dd3156650b3cd44d3b744345962f7a", "file", "google-java-format.jar")],
     f"Formatiert Java mit google-java-format {GJF_VERSION} (Google- oder AOSP-Stil). Einstellungsseite für alle Optionen der Kommandozeile."),
    ("ktfmt", "ktfmt", ["kt", "kts"],
     ["java", *JVM_FAST, "-jar", "${deps}/ktfmt/ktfmt.jar",
      "${setting:style=kotlinlang?--kotlinlang-style}", "${setting:style=google?--google-style}", "${setting:style=meta?--meta-style}",
      "${setting:removeUnused=false?--do-not-remove-unused-imports}", "${setting:editorconfig?--enable-editorconfig}",
      "--quiet", "--stdin-name=${file}", "-"],
     [{"key": "style", "type": "choice", "title": "Stil", "default": "kotlinlang",
       "description": "Kotlinlang: 4 Leerzeichen (offizielle Konventionen). Google/Meta: 2 Leerzeichen. Zeilenbreite jeweils 100.",
       "options": [{"value": "kotlinlang", "label": "Kotlinlang (4 Leerzeichen)"}, {"value": "google", "label": "Google (2 Leerzeichen)"},
                   {"value": "meta", "label": "Meta (2 Leerzeichen)"}]},
      _bool("removeUnused", "Unbenutzte Importe entfernen", "Aus: --do-not-remove-unused-imports"),
      _bool("editorconfig", ".editorconfig beachten",
            "Zeilenbreite und Einzüge aus der .editorconfig des Projekts: max_line_length, ij_kotlin_indent_size, "
            "ij_kotlin_continuation_indent_size (ktfmt hat dafür keine eigenen Schalter)."),
      _heap(512)],
     [JDK, _dl("ktfmt", f"https://github.com/Kotlin/ktfmt/releases/download/v{KTFMT_VERSION}/ktfmt-{KTFMT_VERSION}-with-dependencies.jar",
               "aba9753b6ab387926179ab7318ba8e0c33dad483ebc72f633e79522265b15214", "file", "ktfmt.jar")],
     f"Formatiert Kotlin mit ktfmt {KTFMT_VERSION} (Kotlinlang-, Google- oder Meta-Stil). Einstellungsseite für Stil, Importe, .editorconfig (Breite/Einzüge) und Speicher."),
]
JVM_FORMATTER_HOST = "3.6.3"  # repo1.maven.org, ${deps} und bedingte Platzhalter in Formatierern

PY = _r("pkg", "python", "python3")
SCRIPT = ["python3", "${pluginDir}/tool.py", "${projectDir}", "${input}"]
MODE_PROMPT = {"label": "Modus", "default": "check", "options": [
    {"value": "check", "label": "Prüfen – nur Bericht, nichts ändern"},
    {"value": "apply", "label": "Anwenden – Änderungen durchführen"}]}
FIX_PROMPT = {"label": "Modus", "default": "check", "options": [
    {"value": "check", "label": "Prüfen – nur Bericht, nichts ändern"},
    {"value": "fix", "label": "Korrigieren – Dateien formatieren"}]}
README_PROMPT = {"label": "Sprache", "default": "de", "options": [
    {"value": "de", "label": "Deutsch"},
    {"value": "en", "label": "English"}]}
LICENSE_PROMPT = {"label": "Lizenz", "default": "mit", "options": [
    {"value": "mit", "label": "MIT"},
    {"value": "bsd2", "label": "BSD 2-Clause"},
    {"value": "bsd3", "label": "BSD 3-Clause"},
    {"value": "isc", "label": "ISC"},
    {"value": "gpl", "label": "GPL-2.0 (GNU General Public License v2)"},
    {"value": "gplv3", "label": "GPL-3.0 (GNU General Public License v3)"},
    {"value": "unlicense", "label": "Unlicense (Public Domain)"}],
    "textLabel": "Name des Urhebers", "textHint": "Max Mustermann"}

# (name, label, beschreibung, tool-id, tool-label, tool-beschreibung, skript, prompt, confirm, requires, timeout)
TOOLS = [
    ("vscode-import", "VS Code Import", "Konvertiert VS-Code-Extensions (.vsix, Ordner, Theme-JSON oder direkt von Open VSX) in ein CodeForge-Plugin: Farbschemata, Icon-Themes, Grammatiken, Snippets und Extension-Packs; mit Bericht über nicht Übertragbares (ZIP in cf-plugin-out/).",
     "import", "VS-Code-Extension importieren", "Aus .vsix, Extension-Ordner, Theme-JSON oder openvsx:<publisher>.<name> ein Plugin erzeugen", "vscode_import.py",
     {"label": "Pfad oder openvsx:<publisher>.<name>", "hint": "z. B. downloads/theme.vsix oder openvsx:dracula-theme.theme-dracula"}, None, [PY, _r("pkg", "librsvg", "rsvg-convert")], 600),
    ("androidx-migrate", "AndroidX-Migration", "Ersetzt android.support.* / android.arch.* durch AndroidX (Imports, Layout-XML, Gradle) und setzt useAndroidX/Jetifier.",
     "migrate", "Nach AndroidX migrieren", "Bericht oder Umstellung der Quellen und Gradle-Dateien", "androidx_migrate.py",
     MODE_PROMPT, "Vor dem Umstellen (apply) bitte committen. Mit check gibt es nur einen Bericht.", [PY], 300),
    ("catalog-migrate", "Version-Catalog-Migration", "Verschiebt hartcodierte Abhängigkeiten aus build.gradle(.kts) in gradle/libs.versions.toml.",
     "migrate", "Nach Version Catalog migrieren", "Bericht oder Umstellung der Abhängigkeiten", "catalog_migrate.py",
     MODE_PROMPT, "Vor dem Umstellen (apply) bitte committen. Mit check gibt es nur einen Bericht.", [PY], 120),
    ("unused-resources", "Unbenutzte Ressourcen", "Findet nicht referenzierte Drawables, Layouts, Strings, Farben und mehr; löscht auf Wunsch Dateien.",
     "scan", "Unbenutzte Ressourcen finden", "Bericht oder Löschen unbenutzter Ressourcen-Dateien", "unused_resources.py",
     MODE_PROMPT, "Dynamische Zugriffe (getIdentifier) werden nicht erkannt. Vor apply bitte committen.", [PY], 300),
    ("format-all", "Alles formatieren", "Formatiert oder prüft das ganze Projekt mit den installierten Formatierern (ktlint, shfmt, ruff, gofmt, rustfmt, taplo, prettier).",
     "run", "Projekt formatieren/prüfen", "Prüfen (Standard) oder Korrigieren", "format_all.py",
     FIX_PROMPT, None, [PY], 600),
    ("gitignore", ".gitignore-Generator", "Ergänzt .gitignore um fehlende Einträge für Android, Kotlin, Node, Python, Rust oder Go.",
     "generate", ".gitignore ergänzen", "Typ(en): android kotlin node python rust go", "gitignore.py",
     {"label": "Typ(en)", "hint": "android node", "default": "android"}, None, [PY], 30),
    ("license", "LICENSE-Generator", "Schreibt eine LICENSE-Datei (MIT, BSD-2, BSD-3, ISC, GPL-2.0, GPL-3.0, Unlicense) – Auswahl per Dropdown. Der GPL-Volltext wird von gnu.org geladen (Internet nötig). Apache-2.0 ist nicht enthalten.",
     "generate", "LICENSE schreiben", "Lizenz im Dropdown wählen und Namen des Urhebers eintragen", "license.py",
     LICENSE_PROMPT, "Eine vorhandene LICENSE-Datei wird überschrieben.", [PY], 30),
    ("readme", "README-Generator", "Erzeugt eine README.md aus dem Projekt (Name, Module, Technik, SDK-Werte, Build-Befehle, Lizenz) auf Deutsch oder Englisch. Eine vorhandene README.md bleibt unangetastet (dann entsteht README.generated.md).",
     "generate", "README.md erstellen", "Sprache wählen; Inhalt aus den Gradle-Dateien abgeleitet", "readme.py",
     README_PROMPT, None, [PY], 30),
    ("agp9-migrate", "AGP-9-Migration", "Stellt ein Android-Projekt auf Android Gradle Plugin 9.0 um: AGP-, Gradle- (9.1) und Kotlin-Version (2.2.10), eingebautes Kotlin (Plugin kotlin-android entfernen, kotlinOptions -> kotlin.compilerOptions), KSP (2.3.6) und Hilt (2.59.2), kapt -> KSP für KSP-fähige Prozessoren (sonst legacy-kapt), buildFeatures.buildConfig, entfernte bzw. Übergangs-Schalter in gradle.properties und DSL (dexOptions, CommonExtension<…>); meldet alte Variant-API, buildConfigField, Paparazzi und andere Handarbeit. Schritte nach Googles Skill agp-9-upgrade.",
     "migrate", "Auf AGP 9 migrieren", "Prüfen (Bericht) oder Anwenden; optional Zielversion, z. B. 9.0.1", "agp9_migrate.py",
     dict(MODE_PROMPT, textLabel="AGP-Version (leer = 9.0.1)", textHint="9.0.1"),
     "Vor dem Umstellen (apply) bitte committen. Mit check gibt es nur einen Bericht.", [PY], 120),
    ("cmp-migrate", "Compose-Multiplatform-Migration", "Migriert ein Jetpack-Compose-Projekt nach Compose Multiplatform: ordnet die Kotlin-Dateien eines Android-Moduls ein (portabel oder Android-gebunden, mit Grund und Ersatz-Hinweis wie Hilt -> Koin, Retrofit -> Ktor, java.time -> kotlinx-datetime), legt ein KMP-Modul mit com.android.kotlin.multiplatform.library und Compose Multiplatform an (Ziele android, jvm, ios, wasm), verschiebt die portablen Dateien nach commonMain, stellt R.string/R.drawable auf Compose-Ressourcen (Res.*) um und kopiert strings.xml und Drawables nach composeResources; Version Catalog, Wurzel-Plugins, settings und die App-Abhängigkeit werden ergänzt. Bericht in cmp-migration-report.md.",
     "migrate", "Nach Compose Multiplatform migrieren", "Prüfen (Bericht) oder Anwenden; optional Modul, Name des neuen Moduls und Ziele", "cmp_migrate.py",
     dict(MODE_PROMPT, textLabel="Modul, neues Modul, Ziele (leer = App-Modul, shared, android,jvm)", textHint="app shared android,jvm,ios"),
     "Vor dem Umstellen (apply) bitte committen. Mit check gibt es nur einen Bericht. AGP ab 8.12 nötig (empfohlen: zuerst AGP-9-Migration).", [PY], 180),
    ("project-clean", "Projekt bereinigen", "Löscht Build-Artefakte (build/, .gradle/, .kotlin/, .cxx/, captures/, *.iml) und zeigt die freigegebene Größe.",
     "clean", "Build-Artefakte löschen", "Bericht oder Löschen (Prüfen/Anwenden)", "project_clean.py",
     MODE_PROMPT, None, [PY], 120),
]


dump = pluginkit.dump_json

FEATURE_PLUGINS = [
    ("com.codeforge.plugin.debugger.feature", "Debugger",
     "Schaltet den eingebauten Debugger frei: Haltepunkte in der Randspalte (mit Bedingung und Log-Meldung), "
     "Haltepunkt-Übersicht, Debug-Leiste mit JVM-, Android- (ADB/JDWP) und DAP-Sitzungen, Variablen, Aufrufstapel und "
     "Ausdrucksauswertung. Ohne dieses Plugin sind alle Debugger-Elemente ausgeblendet; deaktivieren blendet sie wieder aus.",
     ["debugger"]),
]


# Plugins mit geänderter Fassung (Store erkennt Updates an der Version); alle anderen 1.0.0.
VERSIONS = {"com.codeforge.plugin.kotlin-language-server.lsp": "1.2.0", "com.codeforge.plugin.jdtls.lsp": "1.1.0", "com.codeforge.plugin.java-language-server.lsp": "1.0.1", "com.codeforge.plugin.lemminx.lsp": "1.0.1", "com.codeforge.plugin.pyright.lsp": "1.0.1", "com.codeforge.plugin.rust-analyzer.lsp": "1.0.1", "com.codeforge.plugin.rustfmt.formatter": "1.0.1", "com.codeforge.plugin.jvm-pack.bundle": "1.2.0", "com.codeforge.plugin.all-lsp-servers.bundle": "1.3.0", "com.codeforge.plugin.rust-pack.bundle": "1.1.0", "com.codeforge.plugin.all-formatters.bundle": "1.1.0", "com.codeforge.plugin.ktfmt.formatter": "1.0.2", "com.codeforge.plugin.google-java-format.formatter": "1.0.2", "com.codeforge.plugin.kmp-lsp.lsp": "1.2.0", "com.codeforge.plugin.vscode-import.tool": "1.1.0", "com.codeforge.plugin.shell-pack.bundle": "1.1.0", "com.codeforge.plugin.ktlint.tool": "1.1.0"}  # JVM-Plugins 1.1.0/1.0.1/1.0.2: JDK 21 statt 17 (JDT LS ≥ 21), Kotlin LS 1.3.13, JAVA_HOME fest; Kotlin LS 1.2.0: Build 1.3.15 (ACS); 1.0.1: JVM-Optionen für kmp-jar-indexer; 1.0.2: termux-2 (keine falschen Argument-Warnungen bei Bibliotheks-Klassen); kmp-lsp 1.1.0: termux-6 (Parameter-Hints, Call/Type Hierarchy, Code-Lens, Links, Typdefinition, Implement members); 1.2.0: termux-8 (@Suppress-Quick-Fixes, }-Einrückung)


def manifest(pid, name, desc, contributes):
    return pluginkit.manifest(pid, name, desc, contributes, version=VERSIONS.get(pid, "1.0.0"))


def pack(out, pid, folder):
    pluginkit.pack(folder, out / f"{pid}.zip", "plugins/tools/generate.py")


def main(out):
    out.mkdir(parents=True, exist_ok=True)
    fmt_ids, lsp_ids = [], []
    for name, label, exts, names, cmd, install in FORMATTERS:
        pid = f"com.codeforge.plugin.{name}.formatter"
        fmt_ids.append(pid)
        folder = ROOT / "src" / pid
        item = {"id": name, "label": label, "extensions": exts, "command": cmd, "timeoutSeconds": 20}
        if names:
            item["fileNames"] = names
        dump(folder / "plugin.json", manifest(pid, f"{label} (Formatierer)",
             f"Formatiert {', '.join(exts[:6])}{' …' if len(exts) > 6 else ''} mit {label}. Fehlende Programme installiert die App nach Bestätigung (sonst: {install}).",
             {"formatters": [item], "requires": REQUIRES[name]}))
        pack(out, pid, folder)
    for name, label, exts, command, settings, req, desc in JVM_FORMATTERS:
        pid = f"com.codeforge.plugin.{name}.formatter"
        fmt_ids.append(pid)
        folder = ROOT / "src" / pid
        item = {"id": name, "label": label, "extensions": exts, "command": command, "timeoutSeconds": 60}
        m = manifest(pid, f"{label} (Formatierer)", desc,
                     {"formatters": [item], "requires": req, "settings": {"title": label, "items": settings}})
        m["minHostVersion"] = JVM_FORMATTER_HOST
        dump(folder / "plugin.json", m)
        pack(out, pid, folder)
    for name, label, servers, install in LSP:
        pid = f"com.codeforge.plugin.{name}.lsp"
        lsp_ids.append(pid)
        folder = ROOT / "src" / pid
        items = []
        for sid, langs, cmd, *env in servers:
            item = {"id": sid, "label": label, "languages": langs, "command": cmd}
            if env:
                item["env"] = env[0]
            items.append(item)
        m = manifest(pid, f"{label} (Language Server)",
                     f"Bindet {label} ein. Fehlende Programme installiert die App nach Bestätigung (sonst: {install}).",
                     {"lspServers": items, "requires": REQUIRES[name]})
        if name in LSP_MIN_HOST:
            m["minHostVersion"] = LSP_MIN_HOST[name]
        dump(folder / "plugin.json", m)
        pack(out, pid, folder)
    tool_ids = []
    for name, label, desc, tid, tlabel, tdesc, script, prompt, confirm, req, timeout in TOOLS:
        pid = f"com.codeforge.plugin.{name}.tool"
        tool_ids.append(pid)
        folder = ROOT / "src" / pid
        tool = {"id": tid, "label": tlabel, "description": tdesc, "command": SCRIPT, "timeoutSeconds": timeout}
        if prompt:
            tool["prompt"] = prompt
        if confirm:
            tool["confirm"] = confirm
        m = manifest(pid, f"{label} (Tool)", desc + " Erscheint im PT-Menü des Dateibaums. Führt Skripte aus (Berechtigung shell).",
                     {"tools": [tool], "requires": req})
        m["permissions"] = ["shell"]
        dump(folder / "plugin.json", m)
        (folder / "tool.py").write_text((ROOT / "scripts" / script).read_text(encoding="utf-8"), encoding="utf-8")
        (folder / "common.py").write_text((ROOT / "scripts" / "common.py").read_text(encoding="utf-8"), encoding="utf-8")
        pack(out, pid, folder)
    toolchain_ids = []
    for name, label, desc, req, tools in TOOLCHAIN_PLUGINS:
        pid = f"com.codeforge.plugin.{name}.tool"
        toolchain_ids.append(pid)
        folder = ROOT / "src" / pid
        m = manifest(pid, label, desc + " Befehle im PT-Menü des Dateibaums (Berechtigung shell).",
                     {"tools": tools, "requires": req})
        m["permissions"] = ["shell"]
        m["minHostVersion"] = JVM_FORMATTER_HOST
        dump(folder / "plugin.json", m)
        pack(out, pid, folder)
    for name, title, desc, members in FULL_PACKS:
        pid = f"com.codeforge.plugin.{name}.bundle"
        folder = ROOT / "src" / pid
        m = manifest(pid, f"{title} (Bundle)", desc, {"extensionPack": members})
        m["minHostVersion"] = JVM_FORMATTER_HOST
        dump(folder / "plugin.json", m)
        pack(out, pid, folder)
    # App-Funktionen, die erst ein Plugin freischaltet (contributes.features) – Code liegt in der App.
    for pid, name, desc, features in FEATURE_PLUGINS:
        folder = ROOT / "src" / pid
        dump(folder / "plugin.json", manifest(pid, name, desc, {"features": features}))
        pack(out, pid, folder)
    pluginkit.write_zip(out / "codeforge-tool-plugins-alle.zip",
                        [(f"{pid}.zip", (out / f"{pid}.zip").read_bytes(), 0o644) for pid in tool_ids])
    for kind, ids, title in (("formatters", fmt_ids, "Alle Formatierer"), ("plugins/lsp", lsp_ids, "Alle Language Server")):
        pid = f"com.codeforge.plugin.all-{kind}.bundle"
        folder = ROOT / "src" / pid
        dump(folder / "plugin.json", manifest(pid, f"{title} (Bundle)", f"{title} von CodeForge als Bundle. Die Programme selbst müssen installiert werden.",
                                               {"extensionPack": ids}))
        pack(out, pid, folder)
    # Sprachpakete wie die „Extension Packs“ von VS Code: Server + Formatierer einer Sprache in einem Schritt.
    for name, title, desc, members, *rest in LANGUAGE_PACKS:
        pid = f"com.codeforge.plugin.{name}.bundle"
        folder = ROOT / "src" / pid
        choices = rest[0] if rest else []
        known = fmt_ids + lsp_ids + toolchain_ids
        missing = [m for m in members + [o for c in choices for o in c["options"]] if m not in known]
        assert not missing, f"{pid}: unbekannte Mitglieder {missing}"
        contributes = {"extensionPack": members}
        if choices:
            # Auswahl im Store-Dialog (ab 3.6.3); der Host liest „label“, die Store-Seite zusätzlich „l10n“.
            contributes["extensionPackChoices"] = [{**c, "label": c["label"]["de"], "l10n": {"en": c["label"]["en"]}} for c in choices]
        m = manifest(pid, f"{title} (Bundle)", desc, contributes)
        if choices or any(x in toolchain_ids for x in members):
            m["minHostVersion"] = JVM_FORMATTER_HOST
        dump(folder / "plugin.json", m)
        pack(out, pid, folder)


# Toolchain-Plugins: installieren Flutter bzw. Rust über `codeforge-env pkg flutter|rust` (Toolchains aus
# scto/codeforge-tools, siehe codeforge-env) und bieten die wichtigsten Befehle im PT-Menü des Dateibaums.
def _t(tid, label, desc, cmd, timeout=600, prompt=None, confirm=None):
    t = {"id": tid, "label": label, "description": desc, "command": cmd, "timeoutSeconds": min(timeout, 900)}  # Host: max. 900 s
    if prompt:
        t["prompt"] = prompt
    if confirm:
        t["confirm"] = confirm
    return t


RUST_HELLO = ("set -e; d=\"${TMPDIR:-/tmp}/cf-rust-check\"; rm -rf \"$d\"; cargo new --vcs none \"$d\" >/dev/null 2>&1; "
              "cd \"$d\"; rustc --version; cargo --version; cargo run 2>&1; rm -rf \"$d\"")
SHELLCHECK_ALL = ("find . \\( -name node_modules -o -name build -o -name .git -o -name .gradle \\) -prune -o -type f "
                  "\\( -name '*.sh' -o -name '*.bash' -o -name '*.ksh' -o -name gradlew \\) -print0 "
                  "| xargs -0 -r shellcheck -f gcc && echo 'ShellCheck: keine Befunde.'")
YAMLLINT_ALL = ("find . \\( -name node_modules -o -name build -o -name .git -o -name .gradle \\) -prune -o -type f "
                "\\( -name '*.yml' -o -name '*.yaml' \\) -print0 | xargs -0 -r yamllint -f parsable "
                "&& echo 'yamllint: keine Befunde.'")
KTLINT_GLOBS = ["**/*.kt", "**/*.kts", "!**/build/**", "!**/.gradle/**"]
# cspell mit deutschem Wörterbuch: Konfiguration zur Laufzeit (Wörterbücher liegen im globalen npm-Ordner),
# eine vorhandene Projekt-Konfiguration wird mit importiert. Ausgabe datei:zeile:spalte → Sprünge im Build-Panel.
CSPELL_RUN = (
    'R=$(npm root -g); C="${TMPDIR:-/tmp}/codeforge-cspell-$$.json"; I="\\"$R/@cspell/dict-%(dict)s/cspell-ext.json\\""; '
    'for f in cspell.json .cspell.json cspell.config.json .cspellrc.json; do [ -f "$f" ] && I="$I,\\"$PWD/$f\\""; done; '
    'printf \'{"version":"0.2","language":"en,%(lang)s","import":[%%s],"ignorePaths":["**/build/**","**/node_modules/**",'
    '"**/.git/**","**/.gradle/**","**/*.min.*","**/*.lock","**/package-lock.json"]}\' "$I" > "$C"; '
    'cspell lint --no-progress --relative --config "$C" %(globs)s; r=$?; rm -f "$C"; '
    '[ $r -eq 0 ] && echo "cspell: keine unbekannten Wörter."; exit $r'
)
CSPELL_CODE = "'**/*.{md,txt,kt,kts,java,xml,json,yml,yaml,py,js,ts,tsx,dart,go,rs,html,css,gradle,properties}'"
CSPELL_DOCS = "'**/*.{md,txt,rst,adoc}'"
TOOLCHAIN_PLUGINS = [
    ("flutter-sdk", "Flutter SDK",
     "Installiert Flutter 3.47.8 mit Dart für Android-arm64 (nullij/flutter-sdk-android-arm64, gespiegelt in "
     "scto/codeforge-tools, rund 340 MB) samt git und trägt das Android-SDK ein. Der grüne Start-Knopf baut "
     "Flutter-Projekte dann mit `flutter build apk`.",
     [_r("pkg", "flutter", "flutter"), _r("pkg", "git", "git")],
     [_t("doctor", "flutter doctor", "Installation prüfen", ["flutter", "doctor", "-v"], 300),
      _t("pub-get", "flutter pub get", "Abhängigkeiten laden", ["flutter", "pub", "get"]),
      _t("pub-upgrade", "flutter pub upgrade", "Abhängigkeiten aktualisieren", ["flutter", "pub", "upgrade"]),
      _t("analyze", "flutter analyze", "Statische Analyse", ["flutter", "analyze"]),
      _t("test", "flutter test", "Tests ausführen", ["flutter", "test"], 1200),
      _t("create-android", "Android-Ordner anlegen", "flutter create --platforms=android . (fehlende Dateien ergänzen)",
         ["flutter", "create", "--platforms=android", "."]),
      _t("build-apk", "flutter build apk", "Release-APK bauen", ["flutter", "build", "apk", "--release"], 3600),
      _t("clean", "flutter clean", "Build-Ordner löschen", ["flutter", "clean"])]),
    ("rust-toolchain", "Rust-Toolchain",
     "Installiert Rust 1.99.1 nativ für Android (nullij/android-rust-toolchain, gespiegelt in scto/codeforge-tools): "
     "rustc, cargo, rustdoc, rustfmt, rust-analyzer und rust-src, dazu clang als Linker; setzt RUST_ROOT und PATH für "
     "Terminals. Ersetzt das fehlende Paket `rust`.",
     [_r("pkg", "rust", "cargo"), _r("pkg", "clang", "clang")],
     [_t("check", "Toolchain testen", "Versionen zeigen und ein Hallo-Welt-Projekt mit cargo run bauen",
         ["bash", "-c", RUST_HELLO], 900),
      _t("build", "cargo build", "Projekt bauen", ["cargo", "build"], 3600),
      _t("run", "cargo run", "Bauen und ausführen", ["cargo", "run"], 3600),
      _t("test", "cargo test", "Tests ausführen", ["cargo", "test"], 3600),
      _t("check-code", "cargo check", "Schnell prüfen ohne zu bauen", ["cargo", "check"], 1800),
      _t("fmt", "cargo fmt", "Code formatieren", ["cargo", "fmt"], 300),
      _t("new", "cargo new", "Neues Cargo-Projekt im Projektordner anlegen",
         ["cargo", "new", "${input}"], 300, {"label": "Name", "hint": "hallo"}),
      _t("clean", "cargo clean", "target/ löschen", ["cargo", "clean"], 300)]),
    # Nach VS-Code-Extensions (Open VSX): timonwong.shellcheck, DavidAnson.vscode-markdownlint (beide MIT).
    # Ausgabe im Format datei:zeile:spalte – das Build-Panel macht daraus Sprünge in den Editor.
    ("shellcheck", "ShellCheck",
     "Prüft alle Shell-Skripte des Projekts (*.sh, *.bash, *.ksh, gradlew) mit ShellCheck und meldet Fehler und "
     "Warnungen mit Zeile und Code (SC1234). Der Bash Language Server nutzt ShellCheck automatisch für Diagnosen im "
     "Editor, sobald es installiert ist.",
     [_r("pkg", "shellcheck", "shellcheck")],
     [_t("check", "ShellCheck: Projekt prüfen", "Alle Shell-Skripte prüfen (Stil, Warnungen, Fehler)",
         ["bash", "-c", SHELLCHECK_ALL], 300),
      _t("check-errors", "ShellCheck: nur Fehler", "Nur Fehler melden (-S error)",
         ["bash", "-c", SHELLCHECK_ALL.replace("shellcheck -f gcc", "shellcheck -S error -f gcc")], 300)]),
    ("markdownlint", "markdownlint",
     "Prüft alle Markdown-Dateien des Projekts mit markdownlint-cli2 (Regeln MD001–MD059, Konfiguration aus "
     ".markdownlint.json/.markdownlint-cli2.yaml) und korrigiert auf Wunsch automatisch behebbare Verstöße.",
     [_r("npm", "markdownlint-cli2", "markdownlint-cli2")],
     [_t("check", "markdownlint: Projekt prüfen", "Alle .md-Dateien prüfen",
         ["markdownlint-cli2", "**/*.md", "#node_modules", "#**/build", "#.git"], 300),
      _t("fix", "markdownlint: automatisch korrigieren", "Behebbare Verstöße in allen .md-Dateien korrigieren",
         ["markdownlint-cli2", "--fix", "**/*.md", "#node_modules", "#**/build", "#.git"], 300,
         confirm="Ändert Markdown-Dateien im Projekt. Vorher committen.")]),
    # Nach redhat.vscode-yaml-Begleitern (yamllint, GPL-3.0 – nur als externes Programm über pip) und
    # ktlint (pinterest/ktlint, MIT; VS-Code: esafirm.kotlin-formatter).
    # Nach streetsidesoftware.code-spell-checker (cspell, MIT) mit den Wörterbüchern @cspell/dict-de-de und -de-ch.
    ("cspell-de", "Rechtschreibung Deutsch (cspell)",
     "Prüft Rechtschreibung in Code, Kommentaren und Texten mit cspell – Englisch plus Deutsch (Deutschland oder "
     "Schweiz, ohne ß). Erkennt camelCase und snake_case, übergeht Build-Ordner; eigene Wörter und Ausnahmen aus "
     "cspell.json im Projekt werden übernommen. Meldungen als Datei:Zeile:Spalte im Build-Panel.",
     [_r("npm", "cspell", "cspell"), _r("npm", "@cspell/dict-de-de", "cspell"), _r("npm", "@cspell/dict-de-ch", "cspell")],
     [_t("check", "Rechtschreibung prüfen (Deutsch DE + Englisch)", "Code und Texte des Projekts prüfen",
         ["bash", "-c", CSPELL_RUN % {"dict": "de-de", "lang": "de-DE", "globs": CSPELL_CODE}], 600),
      _t("check-ch", "Rechtschreibung prüfen (Deutsch CH + Englisch)", "Wie oben, Schweizer Rechtschreibung (ss statt ß)",
         ["bash", "-c", CSPELL_RUN % {"dict": "de-ch", "lang": "de-CH", "globs": CSPELL_CODE}], 600),
      _t("check-docs", "Rechtschreibung nur in Texten (DE + EN)", "Nur Markdown, Text, reStructuredText, AsciiDoc",
         ["bash", "-c", CSPELL_RUN % {"dict": "de-de", "lang": "de-DE", "globs": CSPELL_DOCS}], 600)]),
    ("yamllint", "yamllint",
     "Prüft alle YAML-Dateien des Projekts (*.yml, *.yaml – Workflows, docker-compose, Konfigurationen) mit yamllint: "
     "Syntax, doppelte Schlüssel, Einrückung, Zeilenlänge, Wahrheitswerte. Konfiguration aus .yamllint im Projekt.",
     [_r("pkg", "python", "python3"), _r("pip", "yamllint", "yamllint")],
     [_t("check", "yamllint: Projekt prüfen", "Alle YAML-Dateien prüfen", ["bash", "-c", YAMLLINT_ALL], 300),
      _t("check-strict", "yamllint: streng", "Warnungen wie Fehler behandeln (--strict)",
         ["bash", "-c", YAMLLINT_ALL.replace("yamllint -f parsable", "yamllint --strict -f parsable")], 300)]),
    ("ktlint", "ktlint",
     "Prüft Kotlin-Quellen und Gradle-Skripte (*.kt, *.kts) des Projekts mit ktlint (offizieller Kotlin-Stil, "
     "Einstellungen aus .editorconfig) und formatiert auf Wunsch automatisch. ktlint kommt als JAR von Maven Central "
     "(SHA-256 geprüft) und läuft mit OpenJDK 21.",
     [JDK, _dl("ktlint", f"{MAVEN}/com/pinterest/ktlint/ktlint-cli/{KTLINT_VERSION}/ktlint-cli-{KTLINT_VERSION}-all.jar",
               KTLINT_SHA256, "file", f"ktlint-cli-{KTLINT_VERSION}-all.jar")],
     [_t("check", "ktlint: Projekt prüfen", "Alle .kt- und .kts-Dateien prüfen", [*KTLINT_CMD, "--relative", *KTLINT_GLOBS], 600),
      _t("format", "ktlint: formatieren", "Automatisch behebbare Verstöße korrigieren (-F)",
         [*KTLINT_CMD, "--relative", "-F", *KTLINT_GLOBS], 600, confirm="Ändert Kotlin-Dateien im Projekt. Vorher committen.")]),
]
FLUTTER_TEMPLATES = [f"com.codeforge.plugin.flutter-{n}.template" for n in
                     ("counter", "auth-flow", "banking-wallet", "food-delivery", "retail-pos", "team-chat", "widget-catalog")]
# Bundles über Generator-Grenzen hinweg (Grammatiken/Snippets aus plugins/content, Vorlagen aus plugins/project-templates).
FULL_PACKS = [
    ("flutter-full", "Flutter Full",
     "Alles für Flutter in einem Schritt: Flutter SDK (Flutter 3.47.8 + Dart), Dart Analysis Server, Dart-Grammatik "
     "und -Snippets sowie 7 Flutter-Projektvorlagen (Zähler, Login, Banking, Essenslieferung, Kasse, Team-Chat, "
     "Widget-Katalog mit rund 250 Screens).",
     ["com.codeforge.plugin.flutter-sdk.tool", "com.codeforge.plugin.dart.lsp", "com.codeforge.plugin.dart.grammar",
      "com.codeforge.plugin.dart.snippets", *FLUTTER_TEMPLATES]),
]


LANGUAGE_PACKS = [
    ("python-pack", "Python", "Python-Unterstützung: Pyright (Typen, Navigation), Ruff (Linting) und Ruff Format.",
     ["com.codeforge.plugin.pyright.lsp", "com.codeforge.plugin.ruff.lsp", "com.codeforge.plugin.ruff-format.formatter"]),
    ("rust-pack", "Rust Full", "Alles für Rust: Rust-Toolchain 1.99.1 (rustc, cargo, rustfmt, rust-analyzer, clang als "
     "Linker), rust-analyzer, rustfmt und Taplo für Cargo.toml.",
     ["com.codeforge.plugin.rust-toolchain.tool", "com.codeforge.plugin.rust-analyzer.lsp",
      "com.codeforge.plugin.rustfmt.formatter", "com.codeforge.plugin.taplo.lsp"]),
    ("go-pack", "Go", "Go-Unterstützung: gopls und gofmt.",
     ["com.codeforge.plugin.gopls.lsp", "com.codeforge.plugin.gofmt.formatter"]),
    ("web-pack", "Web (TypeScript, JavaScript, HTML, CSS)", "Web-Entwicklung: TypeScript/JavaScript-Server, HTML/CSS/JSON-Server und Prettier.",
     ["com.codeforge.plugin.typescript-language-server.lsp", "com.codeforge.plugin.web-langservers.lsp", "com.codeforge.plugin.prettier.formatter"]),
    ("cpp-pack", "C/C++", "C/C++-Unterstützung: clangd und neocmakelsp für CMake.",
     ["com.codeforge.plugin.clangd.lsp", "com.codeforge.plugin.neocmakelsp.lsp"]),
    ("shell-pack", "Shell", "Shell-Skripte: Bash Language Server, shfmt und ShellCheck.",
     ["com.codeforge.plugin.bash-language-server.lsp", "com.codeforge.plugin.shfmt.formatter",
      "com.codeforge.plugin.shellcheck.tool"]),
    ("config-pack", "Konfigurationsdateien (YAML, TOML, XML)", "YAML-, TOML- (Taplo) und XML-Server (LemMinX) samt Taplo-Formatierer.",
     ["com.codeforge.plugin.yaml-language-server.lsp", "com.codeforge.plugin.taplo.lsp", "com.codeforge.plugin.lemminx.lsp", "com.codeforge.plugin.taplo-format.formatter"]),
    ("jvm-pack", "Kotlin und Java", "Kotlin- und Java-Unterstützung mit ktfmt und google-java-format. Bei der Installation "
     "wählst du den Java-Sprachserver (Eclipse JDT LS oder java-language-server), den Kotlin-Sprachserver (Kotlin Language "
     "Server von fwcd oder kmp-lsp) und ob LemMinX für Android-XML dazukommt.",
     ["com.codeforge.plugin.ktfmt.formatter", "com.codeforge.plugin.google-java-format.formatter"],
     [{"id": "java", "label": {"de": "Java-Sprachserver", "en": "Java language server"},
       "options": ["com.codeforge.plugin.jdtls.lsp", "com.codeforge.plugin.java-language-server.lsp"],
       "default": "com.codeforge.plugin.jdtls.lsp", "optional": True},
      {"id": "kotlin", "label": {"de": "Kotlin-Sprachserver", "en": "Kotlin language server"},
       "options": ["com.codeforge.plugin.kotlin-language-server.lsp", "com.codeforge.plugin.kmp-lsp.lsp"],
       "default": "com.codeforge.plugin.kotlin-language-server.lsp", "optional": True},
      {"id": "xml", "label": {"de": "XML-Sprachserver (LemMinX) für Android-XML", "en": "XML language server (LemMinX) for Android XML"},
       "options": ["com.codeforge.plugin.lemminx.lsp"], "default": "com.codeforge.plugin.lemminx.lsp", "optional": True}]),
]


if __name__ == "__main__":
    main(Path(sys.argv[1]) if len(sys.argv) > 1 else ROOT / "build")
