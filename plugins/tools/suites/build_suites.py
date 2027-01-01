import re
#!/usr/bin/env python3
"""Baut die Sprach-Suiten (Plugin-API 6): je Sprache ein Plugin mit Sprachserver, Tree-sitter-Bibliothek und Queries,
TextMate-Grammatik, Snippets, Formatierer, Befehlen für die Befehlspalette und eingeordneter Einstellungsseite.

Sprachen: Kotlin (kmp-lsp, ktfmt), Java (JDT LS, google-java-format), XML (LemMinX, xmllint), Dart (Dart Analysis
Server, dart format), JSON (light-json-lsp, jq), Bash (bash-language-server, shfmt), Python (Pyright, Ruff Format),
C/C++ (clangd, clang-format), Lua (emmylua_ls und luafmt, im Plugin mitgeliefert), Zig (ZLS, zig fmt) sowie
AIDL, Properties, Log und Smali mit eigenen Sprachservern aus plugins/lsp/ (Rust, im Plugin mitgeliefert, nur TextMate),
Groovy (groovy-language-server aus codeforge-tools), die VS-Code-Sprachserver aus vscode-langservers-extracted für HTML,
CSS/SCSS/Less, Markdown und JSON (zur Wahl neben light-json-lsp) sowie Go (gopls, gofmt), PHP (Intelephense),
SQL (sql-language-server, sql-formatter) und Dockerfile (dockerfile-language-server-nodejs); Web-Frameworks Vue (Vue
Language Tools 2), Svelte und Astro sowie Gradle-Build-Skripte (Gradle Language Server aus vscode-gradle, codeforge-tools).

ID: com.codeforge.plugin.<sprache>-suite   Publisher: codeforge   apiVersion 6, Berechtigungen `native` (+ `shell` für Dart)

Quellen der Bausteine
* Sprachserver, Formatierer (Kotlin, Java) und ihre Voraussetzungen: plugins/tools/generate.py (dieselben Downloads
  und SHA-256 wie die Einzel-Plugins).
* Tree-sitter Kotlin/Java/JSON/XML/C/C++: native Bibliotheken aus android-tree-sitter 4.3.2 (Maven Central, LGPL-2.1,
  die Grammatiken selbst MIT) – dieselben Versionen wie im Editor, passend zu den Queries aus
  feature/editor/src/main/assets/treesitter/.
* Tree-sitter Dart/Bash/Python/Groovy/HTML/CSS/SCSS/Markdown/Go/PHP/SQL/Dockerfile/Vue/Svelte/Astro: build_treesitter.sh (Grammatik und Queries aus dem gepinnten Commit, für ABI-Version 14
  neu erzeugt, mit dem NDK gebaut).
* TextMate: Grammatiken der App (feature/editor/src/main/assets/textmate/) mit eigenem Scope `<scope>.suite`, damit sie
  neben der eingebauten Registrierung bestehen (Plugin-Grammatiken haben im Editor Vorrang).
* Snippets: plugins/tools/suites/snippets/.

Die Pakete enthalten `.so`-Dateien und sind deshalb nur per Sideload installierbar (der Store nimmt keine nativen
Bibliotheken an).

Aufruf: python3 plugins/tools/suites/build_suites.py [ausgabeordner]   (Standard: plugins/tools/suites/build)
"""
import kotlin_lsp
import hashlib
import importlib.util
import json
import os
import shutil
import subprocess
import sys
import urllib.request
import zipfile
from pathlib import Path

HERE = Path(__file__).resolve().parent
REPO = HERE.parents[2]
sys.path.insert(0, str(REPO / "scripts"))
import pluginkit  # noqa: E402

_spec = importlib.util.spec_from_file_location("tool_plugins_generate", HERE.parent / "generate.py")
gen = importlib.util.module_from_spec(_spec)
_spec.loader.exec_module(gen)

ABIS = ["arm64-v8a", "armeabi-v7a", "x86_64", "x86"]
ASSETS = REPO / "feature" / "editor" / "src" / "main" / "assets"
CACHE = HERE / ".cache"
TS_VERSION = "4.3.2"
TS_GROUP = "com/itsaky/androidide/treesitter"
MAVEN_MIRRORS = ["https://repo1.maven.org/maven2", "https://maven-central.storage-download.googleapis.com/maven2"]
TS_AAR_SHA = {
    "kotlin": "e9f81947e86b07d6443fd592b27c704aca071233ee9e078d8a53dd6d01db2832",
    "java": "2c426857b45205afee0da992283cf8734829896257fa8b8f4aad186d584fe2d2",
    "json": "aec3ccf940b3a430f0bb7c7522cd0a24eb1084c8967e04bf1972a59bf7a7a85e",
    "xml": "af57faabbfdc76ca85c60354727d591f0f0b89aef2bd4029a8d74270c49ba898",
    "c": "57e55d9860c0d478bd2f1667b0b5c4b8da9dd80ad34d946d1fb3e322350ba37a",
    "cpp": "993ca2c19665bc7e5eb986bb0cf946d0aefc2f801eb7853f051a5f24d063bbcf",
}
# Aus Quellen gebaute Grammatiken: (Git-URL, Commit). Queries stammen aus demselben Commit.
TS_SOURCES = {
    "dart": ("https://github.com/UserNobody14/tree-sitter-dart.git", "0038280b774b65c1b89ba7fec50624d8baed9fe1"),
    "bash": ("https://github.com/tree-sitter/tree-sitter-bash.git", "487734f87fd87118028a65a4599352fa99c9cde8"),  # v0.23.3
    "python": ("https://github.com/tree-sitter/tree-sitter-python.git", "bffb65a8cfe4e46290331dfef0dbf0ef3679de11"),  # v0.23.6
    "lua": ("https://github.com/tree-sitter-grammars/tree-sitter-lua.git", "816840c592ab973500ae9750763c707b447e7fef"),  # v0.4.1
    "zig": ("https://github.com/tree-sitter-grammars/tree-sitter-zig.git", "b670c8df85a1568f498aa5c8cae42f51a90473c0"),  # v1.1.2
    "yaml": ("https://github.com/tree-sitter-grammars/tree-sitter-yaml.git", "b733d3f5f5005890f324333dd57e1f0badec5c87"),  # v0.7.0
    "toml": ("https://github.com/tree-sitter-grammars/tree-sitter-toml.git", "64b56832c2cffe41758f28e05c756a3a98d16f41"),  # v0.7.0
    "rust": ("https://github.com/tree-sitter/tree-sitter-rust.git", "3d087c3df25286140393ddecc339208fae107149"),  # v0.23.3
    # tree-sitter-typescript (v0.23.2) enthält zwei Grammatiken in Unterordnern.
    "typescript": ("https://github.com/tree-sitter/tree-sitter-typescript.git", "f975a621f4e7f532fe322e13c4f79495e0a7b2e7",
                   "typescript"),
    "tsx": ("https://github.com/tree-sitter/tree-sitter-typescript.git", "f975a621f4e7f532fe322e13c4f79495e0a7b2e7", "tsx"),
    # Sprachen der eigenen Sprachserver (MIT)
    "properties": ("https://github.com/tree-sitter-grammars/tree-sitter-properties.git",
                   "6310671b24d4e04b803577b1c675d765cbd5773b"),
    "smali": ("https://github.com/tree-sitter-grammars/tree-sitter-smali.git", "cdf4fd71a6e24cc1da5b1061420f2489fc9e8ff3"),
    "aidl": ("https://github.com/amaanq/tree-sitter-aidl.git", "cd47fab6e1240d5b93e64e91953b9a5985e50b85"),
    "proto": ("https://github.com/coder3101/tree-sitter-proto.git", "68a898a1715f1b0fce0d21ae6d1f4e24c60fcb2c"),
    # Groovy und die Sprachen der VS-Code-Sprachserver (MIT)
    "groovy": ("https://github.com/murtaza64/tree-sitter-groovy.git", "2a6ddd558b6aa39c5b77d8db9fe9baf817486b2c"),
    "html": ("https://github.com/tree-sitter/tree-sitter-html.git", "73a3947324f6efddf9e17c0ea58d454843590cc0"),
    "css": ("https://github.com/tree-sitter/tree-sitter-css.git", "dda5cfc5722c429eaba1c910ca32c2c0c5bb1a3f"),
    "scss": ("https://github.com/serenadeai/tree-sitter-scss.git", "c478c6868648eff49eb04a4df90d703dc45b312a"),
    "markdown": ("https://github.com/tree-sitter-grammars/tree-sitter-markdown.git", "41ff24a6c775492c543b09228aeb98d1cd2b3a0f",
                 "tree-sitter-markdown"),
    "go": ("https://github.com/tree-sitter/tree-sitter-go.git", "2346a3ab1bb3857b48b29d779a1ef9799a248cd7"),
    "php": ("https://github.com/tree-sitter/tree-sitter-php.git", "c1e13490bd656b8869cd47e6f74997ed46750a08", "php"),
    "sql": ("https://github.com/DerekStride/tree-sitter-sql.git", "4cd7224bfcf1fee23227c4d626760341c9b26772"),
    "dockerfile": ("https://github.com/camdencheek/tree-sitter-dockerfile.git", "971acdd908568b4531b0ba28a445bf0bb720aba5"),
    # Web-Frameworks (MIT)
    "vue": ("https://github.com/tree-sitter-grammars/tree-sitter-vue.git", "ce8011a414fdf8091f4e4071752efc376f4afb08"),
    "svelte": ("https://github.com/tree-sitter-grammars/tree-sitter-svelte.git", "ae5199db47757f785e43a14b332118a5474de1a2"),
    "astro": ("https://github.com/virchau13/tree-sitter-astro.git", "213f6e6973d9b456c6e50e86f19f66877e7ef0ee"),
    # Eigene Grammatik (plugins/tools/suites/treesitter/log); Cache-Schlüssel = Hash von grammar.js
    "log": (str(Path(__file__).resolve().parent / "treesitter" / "log"),
            hashlib.sha1((Path(__file__).resolve().parent / "treesitter" / "log" / "grammar.js").read_bytes()).hexdigest()),
}
# TypeScript erbt die Hervorhebung von JavaScript (wie in tree-sitter.json der Grammatik): erst JS, dann TS.
JS_QUERIES = ("https://github.com/tree-sitter/tree-sitter-javascript.git", "3a837b6f3658ca3618f2022f8707e29739c91364")  # v0.23.1
QUERY_PREFIX = {
    "typescript": ["queries/highlights.scm"],
    "tsx": ["queries/highlights.scm", "queries/highlights-jsx.scm"],
}
# Queries aus mehreren Dateien („; inherits: …“ der Grammatik aufgelöst): (Repo, Commit, Pfad) je Teil, in Reihenfolge.
_HTML_TS = ("https://github.com/tree-sitter/tree-sitter-html.git", "73a3947324f6efddf9e17c0ea58d454843590cc0")
_VUE_TS = ("https://github.com/tree-sitter-grammars/tree-sitter-vue.git", "ce8011a414fdf8091f4e4071752efc376f4afb08")
QUERY_PARTS = {
    "vue": {"highlights": [(*_VUE_TS, "queries/html_tags/highlights.scm"), (*_VUE_TS, "queries/vue/highlights.scm")]},
    "svelte": {"highlights": [(*_HTML_TS, "queries/highlights.scm"),
                              ("https://github.com/tree-sitter-grammars/tree-sitter-svelte.git",
                               "ae5199db47757f785e43a14b332118a5474de1a2", "queries/highlights.scm")]},
}
# Mitgelieferte Programme (Lua): emmylua_ls und luafmt, für Android gebaut von build_emmylua.sh.
EMMYLUA_VERSION = "0.25.1"
LUA_VERSION = "5.4.7"
BUNDLED_ABIS = ["arm64-v8a", "armeabi-v7a", "x86_64"]
# Startet ein mitgeliefertes Programm passend zur ABI des Geräts (Dateien aus dem ZIP sind nicht ausführbar markiert).
RUN_SH = """#!/system/bin/sh
d=$(dirname "$0")
case "$(getprop ro.product.cpu.abi)" in
  arm64*) a=arm64-v8a ;;
  armeabi*) a=armeabi-v7a ;;
  x86_64) a=x86_64 ;;
  *) echo "Keine passende Binärdatei für $(getprop ro.product.cpu.abi)" >&2; exit 1 ;;
esac
b="$d/$a/$1"
shift
[ -x "$b" ] || chmod 755 "$b"
exec "$b" "$@"
"""
VERSION = "1.7.0"
NATIVE, SHELL = "native", "shell"
# Fähigkeiten je Suite (je ein Schalter in den Suite-Einstellungen). Jede Suite meldet alle Fähigkeiten: Die App schickt
# eine Anfrage ohnehin nur, wenn der laufende Sprachserver die Fähigkeit in `initialize` meldet. So nutzt jeder Server
# alles, was er kann – auch Fähigkeiten, die erst eine neuere Server-Version mitbringt.
# Hervorhebung, verknüpftes Bearbeiten, Code-Lens und Dokument-Links gibt es ab App 3.15.12.
HL, LINKED, LENS, LINKS = "highlights", "linkedEditing", "codeLens", "documentLinks"
EXTRA_FEATURES_MIN_HOST = "3.15.12"
# Semantische Tokens versteht der Manifest-Parser erst ab App 3.15.30.
SEMANTIC = "semanticTokens"
SEMANTIC_MIN_HOST = "3.15.30"
ALL_FEATURES = ["completion", "diagnostics", "hover", "signatureHelp", "codeActions", "formatting", "inlayHints",
                "navigation", "rename", HL, LINKED, LENS, LINKS, SEMANTIC]
FEATURES = {lang: ALL_FEATURES for lang in (
    "kotlin",
    "java",
    "xml",
    "dart",
    "json",
    "bash",
    "python",
    "cpp",
    "lua",
    "zig",
    "flutter",
    "yaml",
    "toml",
    "typescript",
    "rust",
    "aidl",
    "properties",
    "log",
    "smali",
    "groovy",
    "html",
    "css",
    "markdown",
    "go",
    "php",
    "sql",
    "dockerfile",
    "vue",
    "svelte",
    "astro",
    "gradle",
    "protobuf",
)}
# Einstellungen des Sprachservers; alle übrigen gehören zum Formatierer.
LSP_SETTINGS = {"groovy": ["logLevel"], "json": ["lspServer"], "html": [], "css": [], "markdown": ["lspServer"], "go": [], "php": ["heapMb"],
                "sql": [], "dockerfile": ["heapMb"], "aidl": ["logLevel"], "properties": ["logLevel"], "log": ["logLevel"], "smali": ["heapMb"], "xml": ["heapMb"], "cpp": ["backgroundIndex", "clangTidy", "headerInsertion"], "lua": [], "zig": [],
                "kotlin": ["lspServer"], "java": ["lspServer"], "vue": [], "svelte": ["heapMb"], "astro": ["heapMb"], "gradle": ["heapMb"], "protobuf": []}


def _jvm_formatter(name):
    entry = next(f for f in gen.JVM_FORMATTERS if f[0] == name)
    _, label, exts, command, settings, req, _desc = entry
    return label, exts, command, settings, req


def _lsp(name, languages=None):
    entry = next(e for e in gen.LSP if e[0] == name)
    _, label, servers, _install = entry
    sid, langs, cmd, *env = servers[0]
    item = {"id": sid, "label": label, "languages": languages or langs, "command": cmd}
    if env:
        item["env"] = env[0]
    return item, gen.REQUIRES[name]


def _cmd(cid, title, target, args=None, keywords=(), file=False):
    c = {"id": cid, "title": title, "category": title.split(":")[0], "keywords": list(keywords),
         "run": {"command": target, "args": args or {}}}
    if file:
        c["requiresActiveFile"] = True
    return c


def _num(key, title, desc, default, lo, hi, step):
    return {"key": key, "type": "number", "title": title, "description": desc, "default": str(default),
            "min": lo, "max": hi, "step": step}


def _choice(key, title, desc, default, options):
    return {"key": key, "type": "choice", "title": title, "description": desc, "default": default,
            "options": [{"value": v, "label": label} for v, label in options]}


def _language(lang_id, ts_name, ts, scope, grammar, extensions, queries=("highlights",), snippets=True):
    """Eine Sprache der Suite: Editor-Sprach-ID, Tree-sitter-Name (Symbol tree_sitter_<name>), Quelle ("aar"/"src")."""
    return {"id": lang_id, "ts_name": ts_name, "ts": ts, "scope": scope, "grammar": grammar,
            "extensions": list(extensions), "queries": list(queries), "snippets": snippets}


def _with_condition(reqs, condition):
    return [{**r, "whenSetting": condition} for r in reqs]


def _lsp_choice(key, title, description, options, default):
    """Sprachserver zur Wahl: options = [(server_id, Beschriftung, lsp, requires)]. Gemeinsame Voraussetzungen gelten
    immer, die übrigen nur für den gewählten Server (whenSetting); gefragt wird nach der Installation."""
    common = [r for r in options[0][3] if all(r in o[3] for o in options[1:])]
    servers, requires = [], list(common)
    for sid, _label, lsp, reqs in options:
        servers.append({**lsp, "whenSetting": f"{key}={sid}"})
        requires += _with_condition([r for r in reqs if r not in common], f"{key}={sid}")
    setting = {"key": key, "type": "choice", "title": title, "description": description, "default": default,
               "askOnInstall": True, "options": [{"value": sid, "label": label} for sid, label, _l, _r in options]}
    return servers, requires, setting


def _dedupe(reqs):
    seen, out = set(), []
    for r in reqs:
        k = json.dumps(r, sort_keys=True)
        if k not in seen:
            seen.add(k)
            out.append(r)
    return out


# ---- Sprachen ---------------------------------------------------------------------------------------------------

def _store(*names):
    """IDs der Store-Plugins, deren Inhalt eine Suite enthält (der Store zeigt sie dann als installiert)."""
    return [f"com.codeforge.plugin.{n}" for n in names]


# kmp-lsp aus den Plugin-Downloads (auch im Ubuntu-Terminal gültig, dort fehlt $PREFIX).
KMP_LSP = '"${PREFIX:-/data/data/com.codeforge.app/files/usr}/opt/plugin-deps/bin/kmp-lsp"'


def kotlin():
    kmp, kmp_req = _lsp("kmp-lsp", ["kotlin"])
    kmp["label"] = "kmp-lsp (Kotlin)"
    # kmp-lsp formatiert über ktfmt (KMP_LSP_KTFMT_JAR oder `ktfmt` im PATH); die Suite lädt ktfmt ohnehin.
    kmp["env"] = {**kmp.get("env", {}), "KMP_LSP_KTFMT_JAR": "${deps}/ktfmt/ktfmt.jar"}
    kls, kls_req = _lsp("kotlin-language-server")
    servers, server_req, choice = _lsp_choice(
        "lspServer", "Kotlin-Sprachserver",
        "kmp-lsp: schnell, in Rust, wenig Speicher. Kotlin Language Server: JVM-basiert, versteht Gradle-Abhängigkeiten "
        "genauer, braucht mehr Speicher (JDK 21). Kotlin LSP (JetBrains): offizieller Server auf IntelliJ-Basis mit "
        "den genauesten Analysen, nur arm64, lädt etwa 375 MB (entpackt 1,2 GB) und braucht viel Speicher (ab 3 GB RAM).",
        [("kmp-lsp", "kmp-lsp (empfohlen, schnell)", kmp, kmp_req),
         ("kotlin-language-server", "Kotlin Language Server (JVM)", kls, kls_req),
         ("kotlin-lsp", "Kotlin LSP von JetBrains (IntelliJ, groß)", kotlin_lsp.lsp_server(), kotlin_lsp.requires())],
        "kmp-lsp")
    label, exts, command, settings, fmt_req = _jvm_formatter("ktfmt")
    return {
        "lang": "kotlin", "name": "Kotlin Suite",
        "languages": [_language("kotlin", "kotlin", "aar", "source.kotlin", "grammars/kotlin.tmLanguage.json",
                                ["kt", "kts"], ["highlights", "locals"])],
        "lsps": servers, "lspDefault": "kmp-lsp",
        "formatter": {"id": "ktfmt", "label": label, "extensions": exts, "command": command, "timeoutSeconds": 60},
        "settings": [choice] + settings, "requires": server_req + fmt_req, "permissions": [NATIVE, SHELL],
        "provides": _store("kmp-lsp.lsp", "kotlin-language-server.lsp", "ktfmt.formatter", "kotlin.snippets", "kotlin.grammar"),
        # 3.15.30: `${projectRoot}` in Terminal-Befehlen (kmp-lsp sources).
        "version": "1.7.7", "minHost": "3.15.30", "files": {kotlin_lsp.SCRIPT: kotlin_lsp.build_launcher()},
        "commands": [
            _cmd("kotlin.suite.format", "Kotlin: Datei formatieren (ktfmt)", "cfm.editor.format",
                 keywords=["ktfmt", "format", "formatieren"], file=True),
            _cmd("kotlin.suite.assemble", "Kotlin: App bauen (assembleDebug)", "cfm.build.run", {"task": "assembleDebug"},
                 ["gradle", "build", "apk", "bauen"]),
            _cmd("kotlin.suite.test", "Kotlin: Unit-Tests ausführen", "cfm.build.run", {"task": "testDebugUnitTest"},
                 ["test", "junit", "gradle"]),
            _cmd("kotlin.suite.lint", "Kotlin: Lint prüfen", "cfm.build.run", {"task": "lintDebug"}, ["lint", "prüfen"]),
            _cmd("kotlin.suite.clean", "Kotlin: Build-Ordner löschen (clean)", "cfm.build.run", {"task": "clean"},
                 ["clean", "aufräumen"]),
            _cmd("kotlin.suite.deps", "Kotlin: Abhängigkeiten anzeigen", "cfm.terminal.run",
                 {"command": "./gradlew :app:dependencies --configuration debugRuntimeClasspath"}, ["dependencies", "abhängigkeiten"]),
            _cmd("kotlin.suite.script", "Kotlin: Skript ausführen (kotlinc -script)", "cfm.terminal.run",
                 {"command": "kotlinc -script \"${file}\""}, ["kts", "skript", "run"], file=True),
            _cmd("kotlin.suite.kmpSources", "Kotlin: Quellwurzeln prüfen (kmp-lsp sources)", "cfm.terminal.run",
                 {"command": KMP_LSP + " sources --root \"${projectRoot}\""},
                 ["kmp-lsp", "sources", "quellen", "workspace.json"]),
            _cmd("kotlin.suite.kmpExtract", "Kotlin: Bibliotheksquellen entpacken (kmp-lsp extract-sources)", "cfm.terminal.run",
                 {"command": KMP_LSP + " extract-sources --gradle-home \"${GRADLE_USER_HOME:-$HOME/.gradle}\""},
                 ["kmp-lsp", "extract-sources", "sources-jar", "gradle"]),
            _cmd("kotlin.suite.kmpExtractDry", "Kotlin: Bibliotheksquellen – Probelauf (extract-sources --dry-run)",
                 "cfm.terminal.run",
                 {"command": KMP_LSP + " extract-sources --dry-run --gradle-home \"${GRADLE_USER_HOME:-$HOME/.gradle}\""},
                 ["kmp-lsp", "extract-sources", "dry-run"]),
            _cmd("kotlin.suite.lsp", "Kotlin: Sprachserver konfigurieren (lsp.json)", "cfm.config.openLsp",
                 keywords=["kmp-lsp", "kotlin-language-server", "kotlin-lsp", "jetbrains", "lsp", "sprachserver"]),
        ],
        "description": "Kotlin komplett: Sprachserver nach Wahl (kmp-lsp, Kotlin Language Server oder Kotlin LSP von "
                       "JetBrains – die App fragt nach der Installation), Tree-sitter-Parser und Queries, TextMate-Grammatik, Snippets (Compose, MVI, "
                       "Tests), ktfmt als Formatierer, Befehle für Build, Tests, Lint und Skripte sowie Einstellungen "
                       "unter „Sprachen“.",
        "tags": ["kotlin", "kmp", "lsp", "ktfmt", "tree-sitter", "compose"], "categories": ["languages/jvm/kotlin", "bundles"],
    }


def java():
    jdtls, jdtls_req = _lsp("jdtls")
    jls, jls_req = _lsp("java-language-server")
    servers, server_req, choice = _lsp_choice(
        "lspServer", "Java-Sprachserver",
        "Eclipse JDT LS: vollständig (Refactorings, Gradle/Maven), braucht mehr Speicher. java-language-server: schlank, "
        "auf Basis von javac, startet schneller.",
        [("jdtls", "Eclipse JDT LS (empfohlen)", jdtls, jdtls_req),
         ("java-language-server", "java-language-server (schlank)", jls, jls_req)], "jdtls")
    label, exts, command, settings, fmt_req = _jvm_formatter("google-java-format")
    return {
        "lang": "java", "name": "Java Suite",
        "languages": [_language("java", "java", "aar", "source.java", "grammars/java.tmLanguage.json", ["java"])],
        "lsps": servers, "lspDefault": "jdtls",
        "formatter": {"id": "google-java-format", "label": label, "extensions": exts, "command": command,
                      "timeoutSeconds": 60},
        "settings": [choice] + settings, "requires": server_req + fmt_req, "permissions": [NATIVE, SHELL],
        "provides": _store("jdtls.lsp", "java-language-server.lsp", "google-java-format.formatter", "java.snippets",
                           "java.grammar"),
        "commands": [
            _cmd("java.suite.format", "Java: Datei formatieren (google-java-format)", "cfm.editor.format",
                 keywords=["google-java-format", "format", "formatieren"], file=True),
            _cmd("java.suite.assemble", "Java: App bauen (assembleDebug)", "cfm.build.run", {"task": "assembleDebug"},
                 ["gradle", "build", "apk", "bauen"]),
            _cmd("java.suite.test", "Java: Unit-Tests ausführen", "cfm.build.run", {"task": "testDebugUnitTest"},
                 ["test", "junit", "gradle"]),
            _cmd("java.suite.clean", "Java: Build-Ordner löschen (clean)", "cfm.build.run", {"task": "clean"},
                 ["clean", "aufräumen"]),
            _cmd("java.suite.run", "Java: Datei ausführen (java)", "cfm.terminal.run", {"command": "java \"${file}\""},
                 ["run", "ausführen", "main"], file=True),
            _cmd("java.suite.lsp", "Java: Sprachserver konfigurieren (lsp.json)", "cfm.config.openLsp",
                 keywords=["jdtls", "java-language-server", "lsp", "sprachserver"]),
        ],
        "description": "Java komplett: Sprachserver nach Wahl (Eclipse JDT LS oder java-language-server – die App fragt "
                       "nach der Installation), Tree-sitter-Parser und Queries, TextMate-Grammatik, Snippets (Android, "
                       "JUnit), google-java-format, Befehle für Build, Tests und Einzeldateien sowie Einstellungen unter "
                       "„Sprachen“.",
        "tags": ["java", "jdtls", "lsp", "google-java-format", "tree-sitter", "android"], "categories": ["languages/jvm/java", "bundles"],
    }


def xml():
    lsp, lsp_req = _lsp("lemminx")
    lsp["command"] = ["java", "-Xmx${setting:heapMb}m", *lsp["command"][1:]]
    return {
        "lang": "xml", "name": "XML Suite",
        "languages": [_language("xml", "xml", "aar", "text.xml", "grammars/xml.tmLanguage.json",
                                ["xml", "xsd", "xsl", "svg"])],
        "lsp": lsp,
        "formatter": {"id": "xmllint", "label": "xmllint", "extensions": ["xml", "xsd", "xsl", "svg"],
                      "command": ["xmllint", "--format", "${setting:noBlanks?--noblanks}", "-"], "timeoutSeconds": 30},
        "settings": [
            gen._bool("noBlanks", "Leerraum entfernen", "xmllint --noblanks: überflüssige Leerzeilen zwischen Elementen entfernen."),
            _num("heapMb", "LemMinX-Heap (MB)", "Obergrenze für den Speicher des Sprachservers (-Xmx).", 256, 128, 1024, 64),
        ],
        "requires": lsp_req + [gen._r("pkg", "libxml2-utils", "xmllint")], "permissions": [NATIVE],
        "provides": _store("lemminx.lsp", "xml.snippets", "xml.grammar"),
        "commands": [
            _cmd("xml.suite.format", "XML: Datei formatieren (xmllint)", "cfm.editor.format",
                 keywords=["xmllint", "format", "einrücken"], file=True),
            _cmd("xml.suite.resources", "XML: Ressourcen prüfen (lintDebug)", "cfm.build.run", {"task": "lintDebug"},
                 ["lint", "layout", "ressourcen"]),
            _cmd("xml.suite.lsp", "XML: Sprachserver konfigurieren (lsp.json)", "cfm.config.openLsp",
                 keywords=["lemminx", "lsp", "schema"]),
        ],
        "description": "XML komplett: LemMinX (Sprachserver mit Schemas), Tree-sitter-Parser und Queries, "
                       "TextMate-Grammatik, Android-Snippets (Layouts, Ressourcen, Manifest), xmllint als Formatierer, "
                       "Befehle und Einstellungen unter „Sprachen“.",
        "tags": ["xml", "lemminx", "android", "layout", "tree-sitter"], "categories": ["languages/markup/xml", "bundles"],
    }


def dart():
    lsp, lsp_req = _lsp("dart")
    return {
        "lang": "dart", "name": "Dart Suite",
        "languages": [_language("dart", "dart", "src", "source.dart", "dart/Dart.tmLanguage.json", ["dart"])],
        "lsp": lsp,
        "formatter": {"id": "dart-format", "label": "dart format", "extensions": ["dart"],
                      "command": ["dart", "format", "--line-length=${setting:lineLength}", "--stdin-name=${file}"],
                      "timeoutSeconds": 60},
        "settings": [
            _num("lineLength", "Zeilenlänge", "dart format --line-length (Standard 80).", 80, 40, 200, 10),
        ],
        "requires": lsp_req, "permissions": [NATIVE, SHELL],
        "provides": _store("dart.lsp", "dart.grammar", "dart.snippets"),
        "commands": [
            _cmd("dart.suite.format", "Dart: Datei formatieren (dart format)", "cfm.editor.format",
                 keywords=["dart format", "format", "formatieren"], file=True),
            _cmd("dart.suite.pubGet", "Dart: Pakete holen (dart pub get)", "cfm.terminal.run", {"command": "dart pub get"},
                 ["pub", "pakete", "dependencies"]),
            _cmd("dart.suite.flutterPubGet", "Flutter: Pakete holen (flutter pub get)", "cfm.terminal.run",
                 {"command": "flutter pub get"}, ["flutter", "pub", "pakete"]),
            _cmd("dart.suite.flutterApk", "Flutter: APK bauen", "cfm.terminal.run", {"command": "flutter build apk"},
                 ["flutter", "apk", "build", "bauen"]),
            _cmd("dart.suite.test", "Dart: Tests ausführen (dart test)", "cfm.terminal.run", {"command": "dart test"},
                 ["test"]),
            _cmd("dart.suite.analyze", "Dart: Projekt analysieren (dart analyze)", "cfm.terminal.run",
                 {"command": "dart analyze"}, ["analyze", "lint", "prüfen"]),
        ],
        "description": "Dart und Flutter komplett: Dart Analysis Server, Tree-sitter-Parser und Queries, "
                       "TextMate-Grammatik, Flutter-Snippets, dart format, Befehle für pub get, Tests, Analyse und "
                       "Flutter-Build im Terminal sowie Einstellungen unter „Sprachen“.",
        "tags": ["dart", "flutter", "lsp", "dart format", "tree-sitter"], "categories": ["languages/dart", "bundles"],
    }


def json_suite():
    light, light_req = _lsp("light-json-lsp")
    vsc = _vscode_lsp("json", "VS Code JSON Language Server", ["json"])
    servers, server_req, choice = _lsp_choice(
        "lspServer", "JSON-Sprachserver",
        "light-json-lsp: klein, ohne Node.js. VS Code JSON Language Server: Schemas aus dem Schema Store, wie in VS Code "
        "(braucht Node.js).",
        [("light-json-lsp", "light-json-lsp (klein)", light, light_req),
         ("vscode-json-language-server", "VS Code JSON Language Server", vsc, VSCODE_LS_REQ)], "light-json-lsp")
    return {
        "lang": "json", "version": "1.7.0", "name": "JSON Suite",
        "languages": [_language("json", "json", "aar", "source.json", "grammars/json.tmLanguage.json",
                                ["json", "jsonc", "json5"])],
        "lsps": servers, "lspDefault": "light-json-lsp",
        "formatter": {"id": "jq", "label": "jq", "extensions": ["json"],
                      "command": ["jq", "--indent", "${setting:indent}", "${setting:sortKeys?-S}", "."], "timeoutSeconds": 30},
        "settings": [
            choice,
            _num("indent", "Einrückung", "Leerzeichen je Ebene (jq --indent, 0–7).", 2, 0, 7, 1),
            gen._bool("sortKeys", "Schlüssel sortieren", "jq -S: Schlüssel beim Formatieren alphabetisch ordnen.", False),
        ],
        "requires": server_req + [gen._r("pkg", "jq")], "permissions": [NATIVE],
        "provides": _store("light-json-lsp.lsp", "web-langservers.lsp", "json.grammar", "json.snippets"),
        "commands": [
            _cmd("json.suite.format", "JSON: Datei formatieren (jq)", "cfm.editor.format",
                 keywords=["jq", "format", "einrücken", "pretty"], file=True),
            _cmd("json.suite.settings", "JSON: settings.json öffnen", "cfm.config.openSettings",
                 keywords=["konfiguration", "settings"]),
            _cmd("json.suite.workspace", "JSON: workspace.json öffnen", "cfm.config.openWorkspace",
                 keywords=["projekt", "konfiguration", "workspace"]),
        ],
        "description": "JSON komplett: light-json-lsp (Schemas, Formatierung), Tree-sitter-Parser und Queries, "
                       "TextMate-Grammatik, Snippets (package.json, JSON-Schema, tsconfig), jq als Formatierer, Befehle "
                       "und Einstellungen unter „Sprachen“.",
        "tags": ["json", "jq", "schema", "lsp", "tree-sitter"], "categories": ["languages/data/json", "bundles"],
    }


def bash():
    lsp, lsp_req = _lsp("bash-language-server")
    lsp["env"] = {"SHELLCHECK_ARGUMENTS": "${setting:shellcheckArgs}"}
    return {
        "lang": "bash", "name": "Bash Suite",
        "languages": [_language("shellscript", "bash", "src", "source.shell",
                                "shellscript/syntaxes/shell-unix-bash.tmLanguage.json", ["sh", "bash", "zsh"])],
        "lsp": lsp,
        "formatter": {"id": "shfmt", "label": "shfmt", "extensions": ["sh", "bash", "zsh"],
                      "command": ["shfmt", "-i", "${setting:indent}", "${setting:binaryNextLine?-bn}",
                                  "${setting:caseIndent?-ci}", "${setting:spaceRedirects?-sr}", "-filename", "${file}"],
                      "timeoutSeconds": 30},
        "settings": [
            {"key": "shellcheckArgs", "type": "text", "title": "ShellCheck-Argumente",
             "description": "Zusätzliche Argumente für ShellCheck, z. B. --exclude=SC2034 oder --severity=warning.",
             "default": ""},
            _num("indent", "Einrückung", "shfmt -i: Leerzeichen je Ebene (0 = Tabulator).", 2, 0, 8, 1),
            gen._bool("binaryNextLine", "Operatoren am Zeilenanfang", "shfmt -bn: && und | beginnen die neue Zeile.", False),
            gen._bool("caseIndent", "case-Zweige einrücken", "shfmt -ci: Zweige in case-Anweisungen einrücken.", True),
            gen._bool("spaceRedirects", "Leerzeichen nach Umleitungen", "shfmt -sr: z. B. > datei statt >datei.", False),
        ],
        "requires": lsp_req + [gen._r("pkg", "shellcheck"), gen._r("pkg", "shfmt")], "permissions": [NATIVE, SHELL],
        "provides": _store("bash-language-server.lsp", "shfmt.formatter", "shellscript.grammar", "shellscript.snippets"),
        "commands": [
            _cmd("bash.suite.format", "Bash: Datei formatieren (shfmt)", "cfm.editor.format",
                 keywords=["shfmt", "format", "formatieren"], file=True),
            _cmd("bash.suite.run", "Bash: Skript ausführen", "cfm.terminal.run", {"command": "bash \"${file}\""},
                 ["ausführen", "run", "start"], file=True),
            _cmd("bash.suite.check", "Bash: Skript prüfen (ShellCheck)", "cfm.terminal.run",
                 {"command": "shellcheck \"${file}\""}, ["shellcheck", "lint", "prüfen"], file=True),
            _cmd("bash.suite.chmod", "Bash: Ausführbar machen (chmod +x)", "cfm.terminal.run",
                 {"command": "chmod +x \"${file}\""}, ["chmod", "rechte", "ausführbar"], file=True),
            _cmd("bash.suite.lsp", "Bash: Sprachserver konfigurieren (lsp.json)", "cfm.config.openLsp",
                 keywords=["bash-language-server", "lsp", "sprachserver"]),
        ],
        "description": "Bash komplett: bash-language-server mit ShellCheck, Tree-sitter-Parser und Queries, "
                       "TextMate-Grammatik, Snippets (Skriptkopf, Schleifen, getopts, Funktionen), shfmt als "
                       "Formatierer, Befehle zum Ausführen und Prüfen sowie Einstellungen unter „Sprachen“.",
        "tags": ["bash", "shell", "lsp", "shfmt", "shellcheck", "tree-sitter"], "categories": ["languages/shell", "bundles"],
    }


def python():
    lsp, lsp_req = _lsp("pyright")
    return {
        "lang": "python", "name": "Python Suite",
        "languages": [_language("python", "python", "src", "source.python", "python/syntaxes/python.tmLanguage.json",
                                ["py", "pyw", "pyi"])],
        "lsp": lsp,
        "formatter": {"id": "ruff-format", "label": "Ruff Format", "extensions": ["py", "pyi"],
                      "command": ["ruff", "format", "--line-length", "${setting:lineLength}",
                                  "--config", "format.quote-style='${setting:quoteStyle}'", "--stdin-filename",
                                  "${file}", "-"],
                      "timeoutSeconds": 30},
        "settings": [
            _num("lineLength", "Zeilenlänge", "ruff format --line-length (Standard 88).", 88, 40, 200, 4),
            _choice("quoteStyle", "Anführungszeichen", "Bevorzugte Anführungszeichen beim Formatieren.", "double",
                    [("double", "Doppelt (\")"), ("single", "Einfach (')"), ("preserve", "Beibehalten")]),
        ],
        "requires": lsp_req + [gen._r("pkg", "ruff")], "permissions": [NATIVE, SHELL],
        "provides": _store("pyright.lsp", "ruff-format.formatter", "python.grammar", "python.snippets"),
        "commands": [
            _cmd("python.suite.format", "Python: Datei formatieren (Ruff)", "cfm.editor.format",
                 keywords=["ruff", "black", "format", "formatieren"], file=True),
            _cmd("python.suite.run", "Python: Datei ausführen", "cfm.terminal.run", {"command": "python \"${file}\""},
                 ["ausführen", "run", "start"], file=True),
            _cmd("python.suite.lint", "Python: Projekt prüfen (ruff check)", "cfm.terminal.run",
                 {"command": "ruff check ."}, ["ruff", "lint", "prüfen"]),
            _cmd("python.suite.test", "Python: Tests ausführen (pytest)", "cfm.terminal.run",
                 {"command": "python -m pytest"}, ["pytest", "test"]),
            _cmd("python.suite.venv", "Python: Virtuelle Umgebung anlegen (.venv)", "cfm.terminal.run",
                 {"command": "python -m venv .venv && . .venv/bin/activate"}, ["venv", "umgebung", "pip"]),
            _cmd("python.suite.pip", "Python: Abhängigkeiten installieren (requirements.txt)", "cfm.terminal.run",
                 {"command": "pip install -r requirements.txt"}, ["pip", "requirements", "pakete"]),
            _cmd("python.suite.lsp", "Python: Sprachserver konfigurieren (lsp.json)", "cfm.config.openLsp",
                 keywords=["pyright", "lsp", "sprachserver"]),
        ],
        "description": "Python komplett: Pyright (Sprachserver mit Typprüfung), Tree-sitter-Parser und Queries, "
                       "TextMate-Grammatik, Snippets (main, Klassen, dataclass, pytest), Ruff als Formatierer, "
                       "Befehle für Ausführen, Lint, Tests, venv und pip sowie Einstellungen unter „Sprachen“.",
        "tags": ["python", "pyright", "ruff", "lsp", "tree-sitter"], "categories": ["languages/python", "bundles"],
    }


def cpp():
    lsp, lsp_req = _lsp("clangd")
    lsp["label"] = "clangd (C/C++)"
    lsp["command"] = ["clangd", "${setting:backgroundIndex?--background-index}", "${setting:clangTidy?--clang-tidy}",
                      "--header-insertion=${setting:headerInsertion}"]
    exts_c, exts_cpp = ["c", "h"], ["cpp", "cc", "cxx", "hpp", "hh", "hxx"]
    return {
        "lang": "cpp", "name": "C/C++ Suite",
        "languages": [
            _language("c", "c", "aar", "source.c", "cpp/syntaxes/c.tmLanguage.json", exts_c),
            _language("cpp", "cpp", "aar", "source.cpp", "cpp/syntaxes/cpp.tmLanguage.json", exts_cpp),
        ],
        "lsp": lsp,
        "formatter": {"id": "clang-format", "label": "clang-format", "extensions": exts_c + exts_cpp,
                      "command": ["clang-format", "--style=${setting:style}", "--assume-filename=${file}"],
                      "timeoutSeconds": 30},
        "settings": [
            gen._bool("backgroundIndex", "Hintergrund-Index", "clangd --background-index: Projekt im Hintergrund "
                      "indizieren (schnellere Suche, mehr Speicher).", True),
            gen._bool("clangTidy", "clang-tidy-Prüfungen", "clangd --clang-tidy: Hinweise aus .clang-tidy anzeigen.", False),
            _choice("headerInsertion", "Header automatisch einfügen", "clangd --header-insertion.", "iwyu",
                    [("iwyu", "Einfügen (include-what-you-use)"), ("never", "Nie")]),
            _choice("style", "Formatierungsstil", "clang-format --style; „file“ nutzt .clang-format im Projekt.", "file",
                    [("file", "Datei .clang-format"), ("LLVM", "LLVM"), ("Google", "Google"),
                     ("Chromium", "Chromium"), ("Mozilla", "Mozilla"), ("WebKit", "WebKit"),
                     ("Microsoft", "Microsoft"), ("GNU", "GNU")]),
        ],
        "requires": lsp_req, "permissions": [NATIVE, SHELL],
        "provides": _store("clangd.lsp", "cpp.grammar", "cpp.snippets", "c.grammar", "c.snippets"),
        "commands": [
            _cmd("cpp.suite.format", "C/C++: Datei formatieren (clang-format)", "cfm.editor.format",
                 keywords=["clang-format", "format", "formatieren"], file=True),
            _cmd("cpp.suite.compileDb", "C/C++: compile_commands.json erzeugen (CMake)", "cfm.terminal.run",
                 {"command": "cmake -S . -B build -DCMAKE_EXPORT_COMPILE_COMMANDS=ON && ln -sf build/compile_commands.json ."},
                 ["cmake", "compile_commands", "clangd"]),
            _cmd("cpp.suite.build", "C/C++: Bauen (cmake --build)", "cfm.terminal.run",
                 {"command": "cmake --build build"}, ["cmake", "build", "bauen"]),
            _cmd("cpp.suite.runC", "C: Datei kompilieren und ausführen", "cfm.terminal.run",
                 {"command": "clang -Wall -o /tmp/a.out \"${file}\" && /tmp/a.out"}, ["clang", "run", "ausführen"], file=True),
            _cmd("cpp.suite.runCpp", "C++: Datei kompilieren und ausführen", "cfm.terminal.run",
                 {"command": "clang++ -std=c++20 -Wall -o /tmp/a.out \"${file}\" && /tmp/a.out"},
                 ["clang++", "run", "ausführen"], file=True),
            _cmd("cpp.suite.lsp", "C/C++: Sprachserver konfigurieren (lsp.json)", "cfm.config.openLsp",
                 keywords=["clangd", "lsp", "sprachserver"]),
        ],
        "description": "C und C++ komplett: clangd (Sprachserver), Tree-sitter-Parser und Queries für beide Sprachen, "
                       "TextMate-Grammatiken, Snippets, clang-format als Formatierer, Befehle für CMake, "
                       "compile_commands.json und Einzeldateien sowie Einstellungen unter „Sprachen“.",
        "tags": ["c", "cpp", "c++", "clangd", "clang-format", "cmake", "tree-sitter"],
        "categories": ["languages/native/c-cpp", "bundles"],
    }


def lua():
    run = ["/system/bin/sh", "${pluginDir}/bin/run.sh"]
    return {
        "lang": "lua", "name": "Lua Suite",
        "languages": [_language("lua", "lua", "src", "source.lua", "lua/syntaxes/lua.tmLanguage.json", ["lua"],
                                ["highlights", "locals"])],
        "lsp": {"id": "emmylua_ls", "label": f"EmmyLua Analyzer {EMMYLUA_VERSION} (Lua)", "languages": ["lua"],
                "command": run + ["emmylua_ls"]},
        "formatter": {"id": "luafmt", "label": "luafmt (EmmyLua)", "extensions": ["lua"],
                      "command": run + ["luafmt", "--stdin", "--stdin-filename", "${file}", "--spaces",
                                        "${setting:indent}", "--max-line-width", "${setting:lineWidth}"],
                      "timeoutSeconds": 30},
        "settings": [
            _num("indent", "Einrückung", "luafmt --spaces: Leerzeichen je Ebene.", 4, 1, 8, 1),
            _num("lineWidth", "Zeilenlänge", "luafmt --max-line-width.", 120, 60, 200, 10),
        ],
        # Sprachserver, Formatierer und Lua 5.4 selbst liegen im Plugin (das APT-Repo hat kein Paket lua54).
        "requires": [], "permissions": [NATIVE, SHELL],
        "provides": _store("lua.grammar", "lua.snippets"),
        "bundle": "emmylua",
        "commands": [
            _cmd("lua.suite.format", "Lua: Datei formatieren (luafmt)", "cfm.editor.format",
                 keywords=["luafmt", "stylua", "format", "formatieren"], file=True),
            _cmd("lua.suite.run", "Lua: Datei ausführen", "cfm.terminal.run", {"command": 'sh "$PREFIX/../plugins/com.codeforge.plugin.lua-suite/bin/run.sh" lua "${file}"'},
                 ["ausführen", "run", "start"], file=True),
            _cmd("lua.suite.config", "Lua: .emmyrc.json anlegen", "cfm.terminal.run",
                 {"command": "[ -f .emmyrc.json ] || printf '%s\\n' "
                             "'{\"runtime\":{\"version\":\"Lua5.4\"},\"workspace\":{\"library\":[]}}' > .emmyrc.json; "
                             "cat .emmyrc.json"},
                 ["emmyrc", "konfiguration", "workspace"]),
            _cmd("lua.suite.lsp", "Lua: Sprachserver konfigurieren (lsp.json)", "cfm.config.openLsp",
                 keywords=["emmylua", "lsp", "sprachserver"]),
        ],
        "description": "Lua komplett: EmmyLua Analyzer (emmylua_ls, schneller Sprachserver in Rust) und luafmt – beide "
                       "für Android gebaut und im Plugin enthalten, also ohne Installation –, dazu der Interpreter Lua 5.4, "
                       "Tree-sitter-Parser und "
                       "Queries, TextMate-Grammatik, Snippets (Module, Klassen mit Metatabellen, LuaCATS-Annotationen) "
                       "sowie Einstellungen unter „Sprachen“. Programme für arm64-v8a, armeabi-v7a und x86_64.",
        "tags": ["lua", "emmylua", "lsp", "luafmt", "tree-sitter", "neovim", "love2d"],
        "categories": ["languages/scripting/lua", "bundles"],
    }


def zig():
    lsp, lsp_req = _lsp("zls")
    # Im Terminal liegt zig nicht im PATH: die Download-Voraussetzung landet unter $PREFIX/opt/plugin-deps/zig.
    z = '"$PREFIX/opt/plugin-deps/zig/zig"'
    return {
        "lang": "zig", "name": "Zig Suite",
        "languages": [_language("zig", "zig", "src", "source.zig", "zig/Zig.tmLanguage.json", ["zig", "zon"])],
        "lsp": lsp,
        "formatter": {"id": "zig-fmt", "label": "zig fmt", "extensions": ["zig", "zon"],
                      "command": ["${deps}/zig/zig", "fmt", "--stdin", "${setting:astCheck?--ast-check}"],
                      "timeoutSeconds": 30},
        "settings": [
            gen._bool("astCheck", "AST-Prüfung beim Formatieren", "zig fmt --ast-check: meldet Fehler, die der "
                      "Parser findet, statt nur einzurücken.", False),
        ],
        "requires": lsp_req, "permissions": [NATIVE, SHELL],
        "provides": _store("zls.lsp", "zig.grammar", "zig.snippets"), "minHost": gen.LSP_MIN_HOST["zls"],
        "commands": [
            _cmd("zig.suite.format", "Zig: Datei formatieren (zig fmt)", "cfm.editor.format",
                 keywords=["zig fmt", "format", "formatieren"], file=True),
            _cmd("zig.suite.build", "Zig: Bauen (zig build)", "cfm.terminal.run", {"command": f"{z} build"},
                 ["build", "bauen"]),
            _cmd("zig.suite.buildRun", "Zig: Bauen und ausführen (zig build run)", "cfm.terminal.run",
                 {"command": f"{z} build run"}, ["run", "ausführen", "start"]),
            _cmd("zig.suite.buildTest", "Zig: Tests (zig build test)", "cfm.terminal.run",
                 {"command": f"{z} build test"}, ["test"]),
            _cmd("zig.suite.runFile", "Zig: Datei ausführen (zig run)", "cfm.terminal.run",
                 {"command": f'{z} run "${{file}}"'}, ["run", "datei", "ausführen"], file=True),
            _cmd("zig.suite.testFile", "Zig: Tests der Datei (zig test)", "cfm.terminal.run",
                 {"command": f'{z} test "${{file}}"'}, ["test", "datei"], file=True),
            _cmd("zig.suite.init", "Zig: Projekt anlegen (zig init)", "cfm.terminal.run", {"command": f"{z} init"},
                 ["init", "projekt", "neu"]),
            _cmd("zig.suite.lsp", "Zig: Sprachserver konfigurieren (lsp.json)", "cfm.config.openLsp",
                 keywords=["zls", "lsp", "sprachserver"]),
        ],
        "description": f"Zig komplett: ZLS {gen.ZLS_VERSION} und Zig {gen.ZIG_VERSION} (werden geladen), Tree-sitter-Parser "
                       "und Queries, TextMate-Grammatik, Snippets, zig fmt als Formatierer, Befehle für build, run, test "
                       "und init sowie Einstellungen unter „Sprachen“.",
        "tags": ["zig", "zls", "lsp", "zig fmt", "tree-sitter"], "categories": ["languages/native/zig", "bundles"],
    }


def flutter():
    lsp, _ = _lsp("dart")
    d = dart()
    # Flutter bringt Dart mit: Voraussetzung ist das Flutter-SDK (Toolchain aus scto/codeforge-tools) samt git.
    req = [gen._r("pkg", "flutter", "flutter"), gen._r("pkg", "git", "git")]
    f = lambda cid, title, cmd, kw, file=False: _cmd(cid, title, "cfm.terminal.run", {"command": cmd}, kw, file)
    return {
        "lang": "flutter", "name": "Flutter Suite",
        "languages": [_language("dart", "dart", "src", "source.dart", "dart/Dart.tmLanguage.json", ["dart"])],
        "lsp": lsp,
        "formatter": d["formatter"], "settings": d["settings"], "requires": req, "permissions": [NATIVE, SHELL],
        "minHost": "3.6.3",
        "templates": gen.FLUTTER_TEMPLATES,
        "provides": _store("flutter-sdk.tool", "dart.lsp", "dart.grammar", "dart.snippets", "flutter-full.bundle") +
        gen.FLUTTER_TEMPLATES,
        "commands": [
            _cmd("flutter.suite.format", "Dart: Datei formatieren (dart format)", "cfm.editor.format",
                 keywords=["dart format", "format", "formatieren"], file=True),
            f("flutter.suite.doctor", "Flutter: Installation prüfen (flutter doctor)", "flutter doctor -v", ["doctor", "prüfen"]),
            f("flutter.suite.pubGet", "Flutter: Pakete holen (pub get)", "flutter pub get", ["pub", "get", "pakete"]),
            f("flutter.suite.pubUpgrade", "Flutter: Pakete aktualisieren (pub upgrade)", "flutter pub upgrade",
              ["pub", "upgrade", "aktualisieren"]),
            f("flutter.suite.pubOutdated", "Flutter: Veraltete Pakete anzeigen", "flutter pub outdated", ["outdated", "veraltet"]),
            f("flutter.suite.analyze", "Flutter: Projekt analysieren (flutter analyze)", "flutter analyze", ["analyze", "lint"]),
            f("flutter.suite.test", "Flutter: Tests ausführen (flutter test)", "flutter test", ["test"]),
            f("flutter.suite.buildApk", "Flutter: Release-APK bauen", "flutter build apk --release", ["apk", "build", "release"]),
            f("flutter.suite.buildDebug", "Flutter: Debug-APK bauen", "flutter build apk --debug", ["apk", "debug"]),
            f("flutter.suite.appbundle", "Flutter: App Bundle bauen (aab)", "flutter build appbundle", ["aab", "bundle"]),
            f("flutter.suite.android", "Flutter: Android-Ordner anlegen", "flutter create --platforms=android .",
              ["create", "android", "ordner"]),
            f("flutter.suite.clean", "Flutter: Build-Ordner löschen (clean)", "flutter clean", ["clean", "aufräumen"]),
            f("flutter.suite.gen", "Flutter: Code erzeugen (build_runner)",
              "dart run build_runner build --delete-conflicting-outputs", ["build_runner", "freezed", "json_serializable"]),
            f("flutter.suite.fix", "Dart: Fixes anwenden (dart fix)", "dart fix --apply", ["fix", "migrieren"]),
            _cmd("flutter.suite.lsp", "Dart: Sprachserver konfigurieren (lsp.json)", "cfm.config.openLsp",
                 keywords=["dart", "analysis server", "lsp", "sprachserver"]),
        ],
        "description": "Alles für Flutter in einem Schritt: Flutter SDK (Flutter 3.47.8 + Dart), Dart Analysis Server, "
                       "Tree-sitter-Bibliothek und Queries, TextMate-Grammatik, Dart- und Flutter-Snippets, dart format "
                       "sowie 7 Flutter-Projektvorlagen (Zähler, Login, Banking, Essenslieferung, Kasse, Team-Chat, "
                       "Widget-Katalog mit rund 250 Screens) und Befehle für pub, Analyse, Tests und Builds.",
        "tags": ["flutter", "dart", "lsp", "templates", "tree-sitter", "android"], "categories": ["languages/dart", "bundles"],
    }


def _prettier(exts, parser_note):
    return ({"id": "prettier", "label": "Prettier", "extensions": exts,
             "command": ["prettier", "--stdin-filepath", "${file}", "--tab-width", "${setting:tabWidth}",
                         "--print-width", "${setting:printWidth}", "${setting:singleQuote?--single-quote}"],
             "timeoutSeconds": 60},
            [_num("tabWidth", "Einrückung", "Prettier --tab-width.", 2, 1, 8, 1),
             _num("printWidth", "Zeilenlänge", f"Prettier --print-width ({parser_note}).", 80, 40, 200, 10),
             gen._bool("singleQuote", "Einfache Anführungszeichen", "Prettier --single-quote.", False)],
            [gen._r("pkg", "nodejs", "node"), gen._r("npm", "prettier")])


def yaml():
    lsp, lsp_req = _lsp("yaml-language-server")
    fmt, settings, fmt_req = _prettier(["yaml", "yml"], "YAML")
    return {
        "lang": "yaml", "name": "YAML Suite",
        "languages": [_language("yaml", "yaml", "src", "source.yaml", "yaml/syntaxes/yaml.tmLanguage.json", ["yaml", "yml"])],
        "lsp": lsp, "formatter": fmt, "settings": settings, "requires": lsp_req + fmt_req, "permissions": [NATIVE, SHELL],
        "provides": _store("yaml-language-server.lsp", "yaml.grammar", "yaml.snippets", "prettier.formatter"),
        "commands": [
            _cmd("yaml.suite.format", "YAML: Datei formatieren (Prettier)", "cfm.editor.format",
                 keywords=["prettier", "format", "formatieren"], file=True),
            _cmd("yaml.suite.check", "YAML: Formatierung prüfen", "cfm.terminal.run",
                 {"command": 'prettier --check "${file}"'}, ["check", "prüfen"], file=True),
            _cmd("yaml.suite.json", "YAML: Als JSON anzeigen (js-yaml)", "cfm.terminal.run",
                 {"command": 'npx --yes js-yaml "${file}"'}, ["json", "konvertieren"], file=True),
            _cmd("yaml.suite.lsp", "YAML: Sprachserver konfigurieren (lsp.json)", "cfm.config.openLsp",
                 keywords=["yaml-language-server", "schema", "lsp", "sprachserver"]),
        ],
        "description": "YAML komplett: yaml-language-server (Schemas für GitHub Actions, Docker Compose, Kubernetes u. a. "
                       "über `# yaml-language-server: $schema=…`), Tree-sitter-Parser und Queries, TextMate-Grammatik, "
                       "Snippets, Prettier als Formatierer sowie Befehle und Einstellungen unter „Sprachen“.",
        "tags": ["yaml", "yml", "lsp", "prettier", "tree-sitter", "github-actions"], "categories": ["languages/data/yaml", "bundles"],
    }


def toml():
    lsp, lsp_req = _lsp("taplo")
    return {
        "lang": "toml", "name": "TOML Suite",
        "languages": [_language("toml", "toml", "src", "source.toml", "toml/toml.tmLanguage.json", ["toml"])],
        "lsp": lsp,
        "formatter": {"id": "taplo-format", "label": "Taplo Format", "extensions": ["toml"],
                      "command": ["taplo", "format", "--option", "column_width=${setting:columnWidth}",
                                  "--option", "align_entries=${setting:alignEntries}",
                                  "--option", "reorder_keys=${setting:reorderKeys}", "-"],
                      "timeoutSeconds": 30},
        "settings": [
            _num("columnWidth", "Zeilenlänge", "Taplo column_width.", 80, 40, 200, 10),
            gen._bool("alignEntries", "Gleichheitszeichen ausrichten", "Taplo align_entries.", False),
            gen._bool("reorderKeys", "Schlüssel sortieren", "Taplo reorder_keys.", False),
        ],
        "requires": lsp_req, "permissions": [NATIVE, SHELL],
        "provides": _store("taplo.lsp", "taplo-format.formatter", "toml.grammar", "toml.snippets"),
        "commands": [
            _cmd("toml.suite.format", "TOML: Datei formatieren (Taplo)", "cfm.editor.format",
                 keywords=["taplo", "format", "formatieren"], file=True),
            _cmd("toml.suite.check", "TOML: Datei prüfen (taplo check)", "cfm.terminal.run",
                 {"command": 'taplo check "${file}"'}, ["check", "prüfen", "validieren"], file=True),
            _cmd("toml.suite.lint", "TOML: Alle Dateien prüfen (taplo lint)", "cfm.terminal.run", {"command": "taplo lint"},
                 ["lint", "alle"]),
            _cmd("toml.suite.json", "TOML: Als JSON anzeigen", "cfm.terminal.run",
                 {"command": 'taplo get -f "${file}" -o json'}, ["json", "konvertieren"], file=True),
            _cmd("toml.suite.lsp", "TOML: Sprachserver konfigurieren (lsp.json)", "cfm.config.openLsp",
                 keywords=["taplo", "lsp", "sprachserver"]),
        ],
        "description": "TOML komplett: Taplo als Sprachserver (Schemas z. B. für Cargo.toml und pyproject.toml) und "
                       "Formatierer, Tree-sitter-Parser und Queries, TextMate-Grammatik, Snippets sowie Befehle und "
                       "Einstellungen unter „Sprachen“.",
        "tags": ["toml", "taplo", "lsp", "cargo", "tree-sitter"], "categories": ["languages/data/toml", "bundles"],
    }


def typescript():
    lsp, lsp_req = _lsp("typescript-language-server")
    exts = ["ts", "mts", "cts", "tsx", "js", "mjs", "cjs", "jsx"]
    fmt, settings, fmt_req = _prettier(exts, "TypeScript/JavaScript")
    fmt["id"] = "prettier-ts"
    return {
        "lang": "typescript", "name": "TypeScript Suite",
        "languages": [
            _language("typescript", "typescript", "src", "source.ts", "typescript/syntaxes/typescript.tmLanguage.json",
                      ["ts", "mts", "cts"], ["highlights", "locals"]),
            _language("typescriptreact", "tsx", "src", "source.tsx", "typescript/syntaxes/TypeScriptReact.tmLanguage.json",
                      ["tsx"], ["highlights", "locals"], snippets=False),
            _language("javascript", "tsx", "src", "source.js", "javascript/syntaxes/JavaScript.tmLanguage.json",
                      ["js", "mjs", "cjs", "jsx"], ["highlights", "locals"]),
        ],
        "lsp": lsp, "formatter": fmt, "settings": settings,
        "requires": lsp_req + fmt_req, "permissions": [NATIVE, SHELL],
        "provides": _store("typescript-language-server.lsp", "typescript.grammar", "typescript.snippets",
                           "javascript.grammar", "javascript.snippets", "prettier.formatter"),
        "commands": [
            _cmd("typescript.suite.format", "TypeScript: Datei formatieren (Prettier)", "cfm.editor.format",
                 keywords=["prettier", "format", "formatieren"], file=True),
            _cmd("typescript.suite.check", "TypeScript: Typen prüfen (tsc --noEmit)", "cfm.terminal.run",
                 {"command": "npx tsc --noEmit"}, ["tsc", "typen", "prüfen"]),
            _cmd("typescript.suite.install", "npm: Abhängigkeiten installieren", "cfm.terminal.run",
                 {"command": "npm install"}, ["npm", "install", "pakete"]),
            _cmd("typescript.suite.build", "npm: Bauen (npm run build)", "cfm.terminal.run", {"command": "npm run build"},
                 ["build", "bauen"]),
            _cmd("typescript.suite.test", "npm: Tests (npm test)", "cfm.terminal.run", {"command": "npm test"}, ["test"]),
            _cmd("typescript.suite.dev", "npm: Entwicklungsserver (npm run dev)", "cfm.terminal.run",
                 {"command": "npm run dev"}, ["dev", "server", "start"]),
            _cmd("typescript.suite.runJs", "Node: Datei ausführen", "cfm.terminal.run", {"command": 'node "${file}"'},
                 ["node", "run", "ausführen"], file=True),
            _cmd("typescript.suite.init", "TypeScript: tsconfig.json anlegen", "cfm.terminal.run",
                 {"command": "npx tsc --init"}, ["tsconfig", "init"]),
            _cmd("typescript.suite.lsp", "TypeScript: Sprachserver konfigurieren (lsp.json)", "cfm.config.openLsp",
                 keywords=["typescript-language-server", "lsp", "sprachserver"]),
        ],
        "description": "TypeScript und JavaScript komplett: typescript-language-server, Tree-sitter für TypeScript und "
                       "TSX/JSX, TextMate-Grammatiken, Snippets, Prettier als Formatierer, Befehle für tsc, npm und Node "
                       "sowie Einstellungen unter „Sprachen“.",
        "tags": ["typescript", "javascript", "tsx", "jsx", "node", "npm", "lsp", "prettier", "tree-sitter"],
        "categories": ["languages/web/typescript", "bundles"],
    }


def rust():
    lsp, _ = _lsp("rust-analyzer")
    cargo = lambda cid, title, cmd, kw, file=False: _cmd(cid, title, "cfm.terminal.run", {"command": cmd}, kw, file)
    return {
        "lang": "rust", "name": "Rust Suite", "version": "1.7.1",
        "languages": [_language("rust", "rust", "src", "source.rust", "rust/syntaxes/rust.tmLanguage.json", ["rs"],
                                ["highlights"])],
        "lsp": lsp,
        "formatter": {"id": "rustfmt", "label": "rustfmt", "extensions": ["rs"],
                      "command": ["rustfmt", "--edition", "${setting:edition}", "--emit", "stdout"], "timeoutSeconds": 60},
        "settings": [
            _choice("edition", "Edition", "rustfmt --edition (sollte zu Cargo.toml passen).", "2021",
                    [("2018", "2018"), ("2021", "2021"), ("2024", "2024")]),
        ],
        # Rust-Toolchain 1.99.1 (rustc, cargo, rustfmt, rust-analyzer) und clang als Linker.
        "requires": [gen._r("pkg", "rust", "cargo"), gen._r("pkg", "rust-analyzer", "rust-analyzer"), gen._r("pkg", "clang", "clang")], "permissions": [NATIVE, SHELL],
        "provides": _store("rust-analyzer.lsp", "rustfmt.formatter", "rust-toolchain.tool", "rust.grammar",
                           "rust.snippets", "rust-pack.bundle"),
        "commands": [
            _cmd("rust.suite.format", "Rust: Datei formatieren (rustfmt)", "cfm.editor.format",
                 keywords=["rustfmt", "format", "formatieren"], file=True),
            cargo("rust.suite.build", "Cargo: Bauen (cargo build)", "cargo build", ["build", "bauen"]),
            cargo("rust.suite.run", "Cargo: Ausführen (cargo run)", "cargo run", ["run", "ausführen"]),
            cargo("rust.suite.test", "Cargo: Tests (cargo test)", "cargo test", ["test"]),
            cargo("rust.suite.check", "Cargo: Prüfen (cargo check)", "cargo check", ["check", "prüfen"]),
            cargo("rust.suite.clippy", "Cargo: Clippy", "cargo clippy", ["clippy", "lint"]),
            cargo("rust.suite.fmt", "Cargo: Projekt formatieren (cargo fmt)", "cargo fmt", ["fmt", "format"]),
            cargo("rust.suite.release", "Cargo: Release bauen", "cargo build --release", ["release"]),
            cargo("rust.suite.doc", "Cargo: Dokumentation (cargo doc)", "cargo doc --no-deps", ["doc", "doku"]),
            cargo("rust.suite.update", "Cargo: Abhängigkeiten aktualisieren", "cargo update", ["update", "abhängigkeiten"]),
            cargo("rust.suite.init", "Cargo: Projekt im Ordner anlegen (cargo init)", "cargo init", ["init", "neu"]),
            _cmd("rust.suite.lsp", "Rust: Sprachserver konfigurieren (lsp.json)", "cfm.config.openLsp",
                 keywords=["rust-analyzer", "lsp", "sprachserver"]),
        ],
        "description": "Rust komplett: Rust-Toolchain 1.99.1 (rustc, cargo, rustfmt, rust-analyzer, clang als Linker), "
                       "rust-analyzer, Tree-sitter-Parser und Queries, TextMate-Grammatik, Snippets, rustfmt sowie "
                       "Befehle für cargo und Einstellungen unter „Sprachen“.",
        "tags": ["rust", "cargo", "rust-analyzer", "rustfmt", "lsp", "tree-sitter"], "categories": ["languages/native/rust", "bundles"],
    }


def _own_lsp(lang, label, languages):
    """Eigener Sprachserver aus plugins/lsp/ – liegt im Plugin, startet über bin/run.sh."""
    return {"id": f"{lang}-lsp", "label": label, "languages": languages,
            "command": ["/system/bin/env", "RUST_LOG=${setting:logLevel}", "/system/bin/sh", "${pluginDir}/bin/run.sh",
                        f"{lang}-lsp"]}


# Einzige Einstellung der eigenen Server: Ausführlichkeit des Protokolls auf stderr (RUST_LOG, tracing).
OWN_LSP_SETTINGS = [_choice("logLevel", "Protokoll des Sprachservers",
                            "Wie viel der Sprachserver auf stderr meldet (sichtbar in den App-Meldungen).", "warn",
                            [("error", "Nur Fehler"), ("warn", "Warnungen"), ("info", "Info"), ("debug", "Debug")])]


def _own_lsp_cmd(lang, title):
    return _cmd(f"{lang}.suite.lsp", f"{title}: Sprachserver konfigurieren (lsp.json)", "cfm.config.openLsp",
                keywords=[f"{lang}-lsp", "lsp", "sprachserver"])


def aidl():
    return {
        "lang": "aidl", "name": "AIDL Suite",
        "languages": [_language("aidl", "aidl", "src", "source.aidl", "suite:aidl.tmLanguage.json", ["aidl"])],
        "lsp": _own_lsp("aidl", "aidl-lsp (AIDL)", ["aidl"]),
        "settings": OWN_LSP_SETTINGS, "requires": [], "permissions": [NATIVE, SHELL], "provides": [], "bundle": "rust-lsp",
        "commands": [
            _cmd("aidl.suite.compile", "AIDL: Datei mit aidl prüfen", "cfm.terminal.run",
                 {"command": 'a=$(ls -d "$ANDROID_HOME"/build-tools/*/aidl 2>/dev/null | sort -V | tail -n1); '
                             '[ -x "$a" ] || { echo "aidl nicht gefunden (Build-Tools im SDK-Manager installieren)"; exit 1; }; '
                             '"$a" --lang=java -o "$TMPDIR/aidl-out" "${file}" && echo OK'},
                 ["aidl", "kompilieren", "prüfen", "build-tools"], file=True),
            _cmd("aidl.suite.list", "AIDL: Interfaces im Projekt auflisten", "cfm.terminal.run",
                 {"command": "grep -rn --include=*.aidl -E '^\\s*(oneway\\s+)?interface ' ."},
                 ["interface", "liste", "suchen"]),
            _own_lsp_cmd("aidl", "AIDL"),
        ],
        "description": "AIDL komplett: eigener Sprachserver aidl-lsp (Rust, im Plugin für arm64-v8a, armeabi-v7a und "
                       "x86_64 enthalten) mit Fehlerprüfung (Richtungsangaben in/out/inout, oneway-Regeln, doppelte "
                       "Methoden, fehlende Imports), Schnellkorrekturen und Sprung zur Definition über Dateigrenzen; "
                       "TextMate-Grammatik, Snippets (Interface, Callback, Parcelable, Enum, Union) und Befehle.",
        "tags": ["aidl", "android", "binder", "lsp", "ipc"], "categories": ["languages/android/aidl", "bundles"],
    }


def properties():
    return {
        "lang": "properties", "name": "Properties Suite",
        "languages": [_language("properties", "properties", "src", "source.java-properties",
                                "prop/properties.tmLanguage.json", ["properties"])],
        "lsp": _own_lsp("properties", "properties-lsp (Properties)", ["properties"]),
        "settings": OWN_LSP_SETTINGS, "requires": [], "permissions": [NATIVE, SHELL],
        "provides": _store("properties.grammar"), "bundle": "rust-lsp",
        "commands": [
            _cmd("properties.suite.gradle", "Properties: Gradle-Eigenschaften anzeigen", "cfm.terminal.run",
                 {"command": "./gradlew -q properties | head -n 200"}, ["gradle", "properties", "eigenschaften"]),
            _cmd("properties.suite.local", "Properties: local.properties anlegen", "cfm.terminal.run",
                 {"command": '[ -f local.properties ] || printf "sdk.dir=%s\\n" "$ANDROID_HOME" > local.properties; '
                             "cat local.properties"},
                 ["local.properties", "sdk.dir", "anlegen"]),
            _own_lsp_cmd("properties", "Properties"),
        ],
        "description": "Java-/Android-Properties komplett: eigener Sprachserver properties-lsp (Rust, im Plugin "
                       "enthalten) mit Fehlerprüfung nach java.util.Properties (Escapes, \\uXXXX, Fortsetzungszeilen, "
                       "doppelte Schlüssel), Profilen für gradle.properties und local.properties mit Vervollständigung "
                       "(org.gradle.*, android.*, kotlin.*) und Schnellkorrekturen; TextMate-Grammatik, Snippets und Befehle.",
        "tags": ["properties", "gradle", "android", "lsp", "config"], "categories": ["languages/data/properties", "bundles"],
    }


def log():
    return {
        "lang": "log", "name": "Log Suite",
        "languages": [_language("log", "log", "src", "text.log", "suite:log.tmLanguage.json", ["log", "logcat"],
                                snippets=False)],
        "lsp": _own_lsp("log", "log-lsp (Logs)", ["log"]),
        "settings": OWN_LSP_SETTINGS, "requires": [], "permissions": [NATIVE, SHELL], "provides": [], "bundle": "rust-lsp",
        "commands": [
            _cmd("log.suite.crashes", "Log: Abstürze auflisten", "cfm.terminal.run",
                 {"command": "grep -n -E 'FATAL EXCEPTION|ANR in|Caused by:|signal [0-9]+ \\(SIG' \"${file}\" | head -n 200"},
                 ["absturz", "crash", "anr", "exception"], file=True),
            _cmd("log.suite.errors", "Log: Fehler und Warnungen zählen", "cfm.terminal.run",
                 {"command": "printf 'Fehler: %s\\nWarnungen: %s\\n' \"$(grep -c -E ' E[ /]|^e: |ERROR' \"${file}\")\" "
                             "\"$(grep -c -E ' W[ /]|^w: |WARN' \"${file}\")\""},
                 ["fehler", "warnungen", "zählen", "statistik"], file=True),
            _cmd("log.suite.save", "Log: Logcat der App speichern", "cfm.terminal.run",
                 {"command": "f=logcat-$(date +%Y%m%d-%H%M%S).log; logcat -d > \"$f\" && echo \"$f\""},
                 ["logcat", "speichern", "export"]),
            _own_lsp_cmd("log", "Log"),
        ],
        "description": "Logs komplett: eigener Sprachserver log-lsp (Rust, im Plugin enthalten, für große Dateien "
                       "gebaut) für Logcat, Stacktraces, Tombstones, ANR und Gradle-/Kotlin-Build-Logs – Abstürze als "
                       "Diagnosen, Gliederung, Faltung, Hover zu Signalen und Sprung von Stack-Frames in den Quelltext; "
                       "TextMate-Grammatik und Befehle.",
        "tags": ["log", "logcat", "stacktrace", "tombstone", "lsp"], "categories": ["languages/android/log", "bundles"],
    }


# smali-lsp (surendrajat/smali-lsp, GPL-3.0): offizieller Smali-Sprachserver (Kotlin/JVM, lsp4j, Java 17+), Release-JAR.
SMALI_LSP_VERSION = "2.2.0"
SMALI_LSP_JAR = "${deps}/smali-lsp/smali-lsp.jar"
SMALI_LSP_REQ = [gen.JDK, gen._dl(
    "smali-lsp", f"https://github.com/surendrajat/smali-lsp/releases/download/v{SMALI_LSP_VERSION}/smali-lsp-{SMALI_LSP_VERSION}.jar",
    "1a99e66016fe0213f6546fb6d1b5dca3682c9c5c129e5fe520844a9173de5ba2", "file", "smali-lsp.jar")]


def smali():
    # TieredStopAtLevel=1: schneller Start, wie im README von smali-lsp empfohlen.
    lsp = {"id": "smali-lsp", "label": f"smali-lsp {SMALI_LSP_VERSION} (Smali)", "languages": ["smali"],
           "command": ["java", "-XX:TieredStopAtLevel=1", "-Xmx${setting:heapMb}m", "-jar", SMALI_LSP_JAR, "lsp"],
           "rootMarkers": ["apktool.yml", "AndroidManifest.xml", ".git"]}
    return {
        "lang": "smali", "version": "1.8.0", "name": "Smali Suite",
        "languages": [_language("smali", "smali", "src", "source.smali", "smali/syntaxes/smali.tmLanguage.json",
                                ["smali"])],
        "lsp": lsp,
        "settings": [_num("heapMb", "Sprachserver-Heap (MB)", "Obergrenze für den Speicher von smali-lsp (-Xmx). Große "
                          "APKs (viele tausend Klassen) brauchen mehr.", 768, 256, 4096, 128)],
        "requires": SMALI_LSP_REQ, "permissions": [NATIVE, SHELL], "provides": [],
        "commands": [
            _cmd("smali.suite.methods", "Smali: Methoden auflisten", "cfm.terminal.run",
                 {"command": "grep -n '^\\.method' \"${file}\""}, ["methoden", "liste", "method"], file=True),
            _cmd("smali.suite.calls", "Smali: Aufrufe zählen", "cfm.terminal.run",
                 {"command": "grep -o -E 'invoke-[a-z/-]+' \"${file}\" | sort | uniq -c | sort -rn"},
                 ["invoke", "aufrufe", "statistik"], file=True),
            _cmd("smali.suite.lsp", "Smali: Sprachserver konfigurieren (lsp.json)", "cfm.config.openLsp",
                 keywords=["smali-lsp", "lsp", "sprachserver"]),
        ],
        "description": f"Smali komplett: der offizielle Sprachserver smali-lsp {SMALI_LSP_VERSION} (surendrajat/smali-lsp, "
                       "Java) mit Diagnosen und Quick-Fixes, Hover, Sprung zu Definition und Verwendungen, Aufruf- und "
                       "Typhierarchie, Code Lens, Inlay-Hinweisen, Semantic Tokens, Vervollständigung, Umbenennen, "
                       "Symbolen und Formatieren; TextMate-Grammatik, Snippets und Befehle.",
        "tags": ["smali", "dalvik", "baksmali", "apktool", "reverse-engineering", "lsp"],
        "categories": ["languages/android/smali", "bundles"],
    }



# ---- Groovy und VS-Code-Sprachserver ---------------------------------------------------------------------------

# groovy-language-server (GroovyLanguageServer/groovy-language-server, Apache-2.0), gebaut in scto/codeforge-tools
# (scripts/build-groovy-language-server.sh, Commit 347d098). Das Shadow-JAR enthält Groovy 4 – damit laufen auch Skripte.
GROOVY_LS_JAR = "${deps}/groovy-language-server/groovy-language-server.jar"
GROOVY_LS_REQ = [gen.JDK, gen._dl(
    "groovy-language-server", "https://github.com/scto/codeforge-tools/raw/main/dist/groovy-language-server-347d098-r1.jar",
    "4aca90a6ed1d924fd7d7ff95bf03dec1d53ad1923ec03fdfcd86aa1d78ed8701", "file", "groovy-language-server.jar")]
# vscode-langservers-extracted: die Sprachserver aus VS Code (HTML, CSS/SCSS/Less, JSON, Markdown, ESLint), MIT.
VSCODE_LS_REQ = [gen.NODE, gen._r("npm", "vscode-langservers-extracted", "vscode-html-language-server")]


def _vscode_lsp(server, label, languages):
    return {"id": f"vscode-{server}-language-server", "label": label, "languages": languages,
            "command": [f"vscode-{server}-language-server", "--stdio"]}


def _term(cid, title, command, keywords, file=False):
    return _cmd(cid, title, "cfm.terminal.run", {"command": command}, keywords, file)


def groovy():
    # Sprachserver: Rust-Port Nexus-SvK/groovy-language-server (im Plugin, bin/<abi>); liest die JDK-Klassen über
    # JAVA_HOME bzw. `java` im PATH. Das Groovy-JAR bleibt für Skripte (run/check/console).
    lsp = {"id": "groovy-language-server", "label": "Groovy Language Server (Rust)", "languages": ["groovy"],
           "command": ["/system/bin/env", "RUST_LOG=${setting:logLevel}", "/system/bin/sh", "${pluginDir}/bin/run.sh",
                       "groovy-language-server"],
           "rootMarkers": ["build.gradle", "build.gradle.kts", "settings.gradle", "pom.xml", ".git"]}
    gradle = lambda cid, title, task, kw: _cmd(cid, title, "cfm.build.run", {"task": task}, kw)
    return {
        "lang": "groovy", "version": "1.8.1", "name": "Groovy Suite",
        # .gradle gehört seit 1.5.1 zur Gradle-Suite (eigener Sprachserver für Build-Skripte).
        "languages": [_language("groovy", "groovy", "src", "source.groovy", "groovy/syntaxes/groovy.tmLanguage.json",
                                ["groovy", "gvy", "gy", "gsh", "jenkinsfile"], ["highlights", "locals"])],
        "lsp": lsp,
        "settings": OWN_LSP_SETTINGS,
        "requires": GROOVY_LS_REQ, "permissions": [NATIVE, SHELL],
        "provides": _store("groovy.grammar"), "bundle": "crate:groovy-language-server",
        "commands": [
            _term("groovy.suite.run", "Groovy: Skript ausführen", f'java -cp "{GROOVY_LS_JAR}" groovy.ui.GroovyMain "${{file}}"',
                  ["run", "ausführen", "skript", "script"], file=True),
            _term("groovy.suite.check", "Groovy: Syntax prüfen", f'java -cp "{GROOVY_LS_JAR}" org.codehaus.groovy.tools.FileSystemCompiler -d "$TMPDIR/groovyc" "${{file}}"',
                  ["groovyc", "compile", "prüfen"], file=True),
            _term("groovy.suite.console", "Groovy: Ausdruck auswerten (groovy -e)",
                  f'java -cp "{GROOVY_LS_JAR}" groovy.ui.GroovyMain -e "println GroovySystem.version"', ["eval", "version"]),
            gradle("groovy.suite.build", "Gradle: Bauen (build)", "build", ["gradle", "build", "bauen"]),
            gradle("groovy.suite.test", "Gradle: Tests (test)", "test", ["gradle", "test"]),
            gradle("groovy.suite.tasks", "Gradle: Aufgaben anzeigen (tasks)", "tasks", ["gradle", "tasks", "aufgaben"]),
            gradle("groovy.suite.clean", "Gradle: Aufräumen (clean)", "clean", ["gradle", "clean"]),
            _cmd("groovy.suite.lsp", "Groovy: Sprachserver konfigurieren (lsp.json)", "cfm.config.openLsp",
                 keywords=["groovy-language-server", "lsp", "sprachserver"]),
        ],
        "description": "Groovy komplett: Groovy Language Server als schneller Rust-Port (Nexus-SvK, im Plugin enthalten, "
                       "ohne JVM-Start: Diagnosen, Hover, Vervollständigung, Definition, Verwendungen, Umbenennen, "
                       "Symbole, Signaturhilfe), Groovy 4 für Skripte, "
                       "Tree-sitter-Parser und Queries, TextMate-Grammatik für .groovy und Jenkinsfile (.gradle: "
                       "Gradle-Suite), "
                       "Snippets, Befehle für Skripte und Gradle sowie Einstellungen unter „Sprachen“.",
        "tags": ["groovy", "gradle", "jenkins", "lsp", "tree-sitter", "vscode"], "categories": ["languages/jvm/groovy", "bundles"],
    }


def _prettier_suite(exts, note):
    fmt, settings, req = _prettier(exts, note)
    return fmt, settings, req


def html():
    fmt, settings, fmt_req = _prettier_suite(["html", "htm", "xhtml"], "HTML")
    fmt["id"] = "prettier-html"
    return {
        "lang": "html", "name": "HTML Suite",
        "languages": [_language("html", "html", "src", "text.html.basic", "html/syntaxes/html.tmLanguage.json",
                                ["html", "htm", "xhtml"], ["highlights"])],
        "lsp": _vscode_lsp("html", "VS Code HTML Language Server", ["html"]),
        "formatter": fmt, "settings": settings, "requires": VSCODE_LS_REQ + fmt_req, "permissions": [NATIVE, SHELL],
        "provides": _store("web-langservers.lsp", "html.grammar", "prettier.formatter"),
        "commands": [
            _cmd("html.suite.format", "HTML: Datei formatieren (Prettier)", "cfm.editor.format",
                 keywords=["prettier", "format", "formatieren"], file=True),
            _term("html.suite.serve", "HTML: Ordner im Browser bereitstellen (http-server)",
                  "npx --yes http-server -c-1 -p 8080 .", ["server", "browser", "vorschau", "live"]),
            _term("html.suite.validate", "HTML: Datei prüfen (html-validate)", 'npx --yes html-validate "${file}"',
                  ["validate", "prüfen", "lint"], file=True),
            _cmd("html.suite.lsp", "HTML: Sprachserver konfigurieren (lsp.json)", "cfm.config.openLsp",
                 keywords=["vscode-html-language-server", "lsp", "sprachserver"]),
        ],
        "description": "HTML komplett: der HTML-Sprachserver aus VS Code (vscode-langservers-extracted, mit CSS und "
                       "JavaScript in <style>/<script>), Tree-sitter-Parser und Queries, TextMate-Grammatik, Snippets, "
                       "Prettier als Formatierer, Befehle für einen lokalen Server und die Prüfung sowie Einstellungen.",
        "tags": ["html", "web", "lsp", "prettier", "tree-sitter", "vscode"], "categories": ["languages/web/html", "bundles"],
    }


def css():
    fmt, settings, fmt_req = _prettier_suite(["css", "scss", "less"], "CSS")
    fmt["id"] = "prettier-css"
    return {
        "lang": "css", "name": "CSS Suite",
        "languages": [
            _language("css", "css", "src", "source.css", "css/syntaxes/css.tmLanguage.json", ["css"], ["highlights"]),
            # SCSS/Less: CSS-Grammatik unter eigenem Scope (eingebettete Bezüge bleiben bei source.css)
            _language("scss", "scss", "src", "source.css.scss", "css/syntaxes/css.tmLanguage.json", ["scss", "sass"],
                      ["highlights"]),
            _language("less", "css", "src", "source.css.less", "css/syntaxes/css.tmLanguage.json", ["less"],
                      ["highlights"]),
        ],
        "lsp": _vscode_lsp("css", "VS Code CSS Language Server", ["css", "scss", "less"]),
        "formatter": fmt, "settings": settings, "requires": VSCODE_LS_REQ + fmt_req, "permissions": [NATIVE, SHELL],
        "provides": _store("web-langservers.lsp", "css.grammar", "prettier.formatter"),
        "commands": [
            _cmd("css.suite.format", "CSS: Datei formatieren (Prettier)", "cfm.editor.format",
                 keywords=["prettier", "format", "formatieren"], file=True),
            _term("css.suite.sass", "SCSS: In CSS übersetzen (sass)", 'npx --yes sass "${file}" "${file}.css"',
                  ["sass", "scss", "compile"], file=True),
            _term("css.suite.lint", "CSS: Datei prüfen (stylelint)",
                  'npx --yes -p stylelint -p stylelint-config-standard stylelint --config \'{"extends":"stylelint-config-standard"}\' "${file}"',
                  ["stylelint", "lint", "prüfen"], file=True),
            _cmd("css.suite.lsp", "CSS: Sprachserver konfigurieren (lsp.json)", "cfm.config.openLsp",
                 keywords=["vscode-css-language-server", "lsp", "sprachserver"]),
        ],
        "description": "CSS, SCSS und Less komplett: der CSS-Sprachserver aus VS Code (vscode-langservers-extracted), "
                       "Tree-sitter-Parser für CSS und SCSS, TextMate-Grammatik, Snippets, Prettier als Formatierer, "
                       "Befehle für Sass und Stylelint sowie Einstellungen unter „Sprachen“.",
        "tags": ["css", "scss", "sass", "less", "web", "lsp", "prettier", "tree-sitter", "vscode"],
        "categories": ["languages/web/css", "bundles"],
    }


def markdown():
    fmt, settings, fmt_req = _prettier_suite(["md", "markdown", "mdx"], "Markdown")
    fmt["id"] = "prettier-md"
    # marksman (Termux-Paket) als Standard: Der VS-Code-Markdown-Server erwartet, dass der Client selbst Markdown parst
    # (Anfrage markdown/parse) – das können die wenigsten LSP-Clients; er bleibt wählbar.
    marksman = {"id": "marksman", "label": "marksman", "languages": ["markdown"], "command": ["marksman", "server"]}
    marksman_req = [gen._r("pkg", "marksman")]
    vsc = _vscode_lsp("markdown", "VS Code Markdown Language Server", ["markdown"])
    servers, server_req, choice = _lsp_choice(
        "lspServer", "Markdown-Sprachserver",
        "marksman: Links, Überschriften, Wiki-Links, Verweise prüfen und umbenennen (natives Termux-Paket). VS Code "
        "Markdown Language Server: wie in VS Code, braucht Node.js und liefert ohne markdown/parse-Unterstützung des "
        "Editors nur einen Teil der Funktionen.",
        [("marksman", "marksman (empfohlen)", marksman, marksman_req),
         ("vscode-markdown-language-server", "VS Code Markdown Language Server", vsc, VSCODE_LS_REQ)], "marksman")
    return {
        "lang": "markdown", "version": "1.7.0", "name": "Markdown Suite",
        "languages": [_language("markdown", "markdown", "src", "text.html.markdown", "markdown/syntaxes/markdown.tmLanguage.json",
                                ["md", "markdown", "mdx"], ["highlights"])],
        "lsps": servers, "lspDefault": "marksman",
        "formatter": fmt, "settings": [choice] + settings, "requires": _dedupe(server_req + fmt_req), "permissions": [NATIVE, SHELL],
        "provides": _store("markdown.grammar", "prettier.formatter"),
        "commands": [
            _cmd("markdown.suite.format", "Markdown: Datei formatieren (Prettier)", "cfm.editor.format",
                 keywords=["prettier", "format", "formatieren"], file=True),
            _term("markdown.suite.lint", "Markdown: Datei prüfen (markdownlint)", 'npx --yes markdownlint-cli2 "${file}"',
                  ["markdownlint", "lint", "prüfen"], file=True),
            _term("markdown.suite.toc", "Markdown: Inhaltsverzeichnis einfügen (markdown-toc)", 'npx --yes markdown-toc -i "${file}"',
                  ["toc", "inhaltsverzeichnis"], file=True),
            _cmd("markdown.suite.lsp", "Markdown: Sprachserver konfigurieren (lsp.json)", "cfm.config.openLsp",
                 keywords=["marksman", "markdown-language-server", "lsp", "sprachserver"]),
        ],
        "description": "Markdown komplett: marksman als Sprachserver (Links, Überschriften, Wiki-Links, Verweise prüfen "
                       "und umbenennen; wahlweise der Markdown-Server aus VS Code), Tree-sitter-Parser und Queries, "
                       "TextMate-Grammatik, Snippets, Prettier als Formatierer sowie Befehle für markdownlint und "
                       "Inhaltsverzeichnisse.",
        "tags": ["markdown", "md", "docs", "lsp", "marksman", "prettier", "tree-sitter", "vscode"],
        "categories": ["languages/markup/markdown", "bundles"],
    }


def go():
    lsp, lsp_req = _lsp("gopls")
    go_ = lambda cid, title, cmd, kw, file=False: _term(cid, title, cmd, kw, file)
    return {
        "lang": "go", "name": "Go Suite",
        "languages": [_language("go", "go", "src", "source.go", "go/syntaxes/go.tmLanguage.json", ["go"], ["highlights"])],
        "lsp": lsp,
        "formatter": {"id": "gofmt", "label": "gofmt", "extensions": ["go"], "command": ["gofmt", "${setting:simplify?-s}"],
                      "timeoutSeconds": 30},
        "settings": [gen._bool("simplify", "Vereinfachen", "gofmt -s: Ausdrücke vereinfachen.", False)],
        "requires": lsp_req + [gen._r("pkg", "golang", "go")], "permissions": [NATIVE, SHELL],
        "provides": _store("gopls.lsp", "gofmt.formatter", "go-pack.bundle", "go.grammar"),
        "commands": [
            _cmd("go.suite.format", "Go: Datei formatieren (gofmt)", "cfm.editor.format", keywords=["gofmt", "format"], file=True),
            go_("go.suite.run", "Go: Ausführen (go run .)", "go run .", ["run", "ausführen"]),
            go_("go.suite.runFile", "Go: Datei ausführen", 'go run "${file}"', ["run", "datei"], file=True),
            go_("go.suite.build", "Go: Bauen (go build ./...)", "go build ./...", ["build", "bauen"]),
            go_("go.suite.test", "Go: Tests (go test ./...)", "go test ./...", ["test"]),
            go_("go.suite.vet", "Go: Prüfen (go vet ./...)", "go vet ./...", ["vet", "prüfen", "lint"]),
            go_("go.suite.tidy", "Go: Module aufräumen (go mod tidy)", "go mod tidy", ["mod", "tidy", "abhängigkeiten"]),
            go_("go.suite.init", "Go: Modul anlegen (go mod init)", "go mod init example.com/app", ["mod", "init", "neu"]),
            _cmd("go.suite.lsp", "Go: Sprachserver konfigurieren (lsp.json)", "cfm.config.openLsp", keywords=["gopls", "lsp"]),
        ],
        "description": "Go komplett: gopls (wie in VS Code), Tree-sitter-Parser und Queries, TextMate-Grammatik, Snippets, "
                       "gofmt als Formatierer, Befehle für go run/build/test/vet/mod sowie Einstellungen unter „Sprachen“.",
        "tags": ["go", "golang", "gopls", "gofmt", "lsp", "tree-sitter"], "categories": ["languages/native/go", "bundles"],
    }


def php():
    return {
        "lang": "php", "name": "PHP Suite",
        "languages": [_language("php", "php", "src", "source.php", "php/syntaxes/php.tmLanguage.json", ["php", "phtml"],
                                ["highlights"])],
        # Formatieren übernimmt Intelephense (textDocument/formatting); kein eigener Formatierer
        "lsp": {"id": "intelephense", "label": "Intelephense (PHP)", "languages": ["php"], "command": ["intelephense", "--stdio"],
                "env": {"NODE_OPTIONS": "--max-old-space-size=${setting:heapMb}"}},
        "settings": [_num("heapMb", "Speicher für Intelephense (MB)", "Node-Heap des Sprachservers (NODE_OPTIONS).",
                          512, 256, 4096, 128)],
        "requires": [gen.NODE, gen._r("npm", "intelephense"), gen._r("pkg", "php")], "permissions": [NATIVE, SHELL],
        "provides": _store("php.grammar"),
        "commands": [
            _term("php.suite.run", "PHP: Datei ausführen", 'php "${file}"', ["run", "ausführen"], file=True),
            _term("php.suite.lint", "PHP: Syntax prüfen (php -l)", 'php -l "${file}"', ["lint", "prüfen", "syntax"], file=True),
            _term("php.suite.serve", "PHP: Entwicklungsserver (php -S)", "php -S 127.0.0.1:8080", ["server", "browser", "start"]),
            _term("php.suite.composer", "Composer: Abhängigkeiten installieren", "composer install", ["composer", "install"]),
            _cmd("php.suite.lsp", "PHP: Sprachserver konfigurieren (lsp.json)", "cfm.config.openLsp",
                 keywords=["intelephense", "lsp", "sprachserver"]),
        ],
        "description": "PHP komplett: Intelephense (der verbreitete PHP-Sprachserver aus VS Code), PHP aus den Paketen, "
                       "Tree-sitter-Parser und Queries, TextMate-Grammatik, Snippets sowie Befehle zum Ausführen, Prüfen, "
                       "für den eingebauten Server und Composer.",
        "tags": ["php", "intelephense", "composer", "web", "lsp", "tree-sitter", "vscode"], "categories": ["languages/web/php", "bundles"],
    }


def sql():
    return {
        "lang": "sql", "name": "SQL Suite",
        "languages": [_language("sql", "sql", "src", "source.sql", "sql/syntaxes/sql.tmLanguage.json", ["sql"], ["highlights"])],
        "lsp": {"id": "sql-language-server", "label": "SQL Language Server", "languages": ["sql"],
                "command": ["sql-language-server", "up", "--method", "stdio"]},
        "formatter": {"id": "sql-formatter", "label": "sql-formatter", "extensions": ["sql"],
                      "command": ["sql-formatter", "--language", "${setting:dialect}"], "timeoutSeconds": 30},
        "settings": [_choice("dialect", "SQL-Dialekt", "sql-formatter --language.", "sql",
                             [("sql", "Standard-SQL"), ("sqlite", "SQLite"), ("mysql", "MySQL"), ("mariadb", "MariaDB"),
                              ("postgresql", "PostgreSQL"), ("tsql", "SQL Server (T-SQL)"), ("plsql", "Oracle PL/SQL")])],
        "requires": [gen.NODE, gen._r("npm", "sql-language-server"), gen._r("npm", "sql-formatter"), gen._r("pkg", "sqlite", "sqlite3")],
        "permissions": [NATIVE, SHELL],
        "provides": _store("sql.grammar"),
        "commands": [
            _cmd("sql.suite.format", "SQL: Datei formatieren (sql-formatter)", "cfm.editor.format",
                 keywords=["sql-formatter", "format"], file=True),
            _term("sql.suite.sqlite", "SQLite: Datei in test.db ausführen", 'sqlite3 test.db < "${file}"',
                  ["sqlite", "ausführen", "run"], file=True),
            _term("sql.suite.shell", "SQLite: Konsole öffnen", "sqlite3 test.db", ["sqlite", "konsole", "shell"]),
            _cmd("sql.suite.lsp", "SQL: Sprachserver konfigurieren (lsp.json)", "cfm.config.openLsp",
                 keywords=["sql-language-server", "lsp", "sprachserver"]),
        ],
        "description": "SQL komplett: sql-language-server (Vervollständigung, SQLite/MySQL/PostgreSQL über "
                       ".sqllsrc.json), Tree-sitter-Parser und Queries, TextMate-Grammatik, Snippets, sql-formatter mit "
                       "Dialekt-Wahl sowie Befehle für SQLite.",
        "tags": ["sql", "sqlite", "mysql", "postgresql", "lsp", "tree-sitter"], "categories": ["languages/data/sql", "bundles"],
    }


def dockerfile():
    return {
        "lang": "dockerfile", "name": "Dockerfile Suite",
        "textmate_notice": "* TextMate-Grammatik (Dockerfile): microsoft/vscode, extensions/docker/syntaxes/docker.tmLanguage.json "
                           "(https://github.com/microsoft/vscode) – MIT-Lizenz.",
        "languages": [_language("dockerfile", "dockerfile", "src", "source.dockerfile", "suite:dockerfile.tmLanguage.json",
                                ["dockerfile", "containerfile"], ["highlights"])],
        "lsp": {"id": "dockerfile-language-server", "label": "Dockerfile Language Server", "languages": ["dockerfile"],
                "command": ["docker-langserver", "--stdio"],
                "env": {"NODE_OPTIONS": "--max-old-space-size=${setting:heapMb}"}},
        # Formatieren übernimmt der Sprachserver (textDocument/formatting); kein eigener Formatierer
        "settings": [_num("heapMb", "Speicher für den Sprachserver (MB)", "Node-Heap von docker-langserver (NODE_OPTIONS).",
                          256, 128, 1024, 64)],
        "requires": [gen.NODE, gen._r("npm", "dockerfile-language-server-nodejs", "docker-langserver")],
        "permissions": [NATIVE, SHELL],
        "provides": _store("dockerfile.grammar"),
        "commands": [
            _cmd("dockerfile.suite.format", "Dockerfile: Datei formatieren (Sprachserver)", "cfm.editor.format",
                 keywords=["format", "formatieren"], file=True),
            _term("dockerfile.suite.from", "Dockerfile: Basis-Images anzeigen (FROM)", 'grep -nEi "^[[:space:]]*FROM" "${file}"',
                  ["from", "image", "basis"], file=True),
            _term("dockerfile.suite.lint", "Dockerfile: Prüfen (dockerfilelint)", 'npx --yes dockerfilelint "${file}"',
                  ["lint", "prüfen"], file=True),
            _cmd("dockerfile.suite.lsp", "Dockerfile: Sprachserver konfigurieren (lsp.json)", "cfm.config.openLsp",
                 keywords=["docker-langserver", "lsp", "sprachserver"]),
        ],
        "description": "Dockerfile komplett: der Dockerfile-Sprachserver aus VS Code (dockerfile-language-server-nodejs: "
                       "Vervollständigung, Prüfung, Formatierung), Tree-sitter-Parser und Queries, TextMate-Grammatik und "
                       "Snippets. Docker selbst läuft auf Android nicht – die Suite dient zum Schreiben und Prüfen.",
        "tags": ["docker", "dockerfile", "container", "lsp", "tree-sitter", "vscode"], "categories": ["languages/config/docker", "bundles"],
    }


# ---- Web-Frameworks (Vue, Svelte, Astro): Node-Sprachserver aus den VS-Code-Erweiterungen der Projekte ----
# Globale npm-Pakete liegen in Termux unter $PREFIX/lib/node_modules (PREFIX = Home/../usr).
NPM_ROOT = "${home}/../usr/lib/node_modules"
TSDK = NPM_ROOT + "/typescript/lib"
TS_REQ = gen._r("npm", "typescript", "tsc")


def _node_heap(default, maximum):
    """Node-Heap des Sprachservers (NODE_OPTIONS) als Einstellung."""
    env = {"NODE_OPTIONS": "--max-old-space-size=${setting:heapMb}"}
    return env, [_num("heapMb", "Speicher für den Sprachserver (MB)", "Node-Heap des Sprachservers (NODE_OPTIONS).",
                      default, 256, maximum, 128)]


def _web_commands(lang, label, create, check, extra=(), formatter="Prettier"):
    t = lambda cid, title, cmd, kw, file=False: _term(f"{lang}.suite.{cid}", f"{label}: {title}", cmd, kw, file)
    return [
        _cmd(f"{lang}.suite.format", f"{label}: Datei formatieren ({formatter})", "cfm.editor.format",
             keywords=["prettier", "format", "formatieren"], file=True),
        t("create", "Neues Projekt anlegen", create, ["create", "neu", "projekt", "vorlage"]),
        t("install", "Abhängigkeiten installieren (npm install)", "npm install", ["npm", "install"]),
        t("dev", "Entwicklungsserver starten (npm run dev)", "npm run dev", ["dev", "server", "vorschau", "vite"]),
        t("build", "Bauen (npm run build)", "npm run build", ["build", "bauen"]),
        t("check", check[0], check[1], ["check", "typen", "prüfen", "lint"]),
        *extra,
        _cmd(f"{lang}.suite.lsp", f"{label}: Sprachserver konfigurieren (lsp.json)", "cfm.config.openLsp",
             keywords=["lsp", "sprachserver", "language-server"]),
    ]


def vue():
    fmt, settings, fmt_req = _prettier(["vue"], "Vue")
    fmt["id"] = "prettier-vue"
    # Vue Language Tools 2.x ohne Hybrid-Modus: liefert auch TypeScript-Funktionen in <script> selbst (3.x braucht einen
    # tsserver-Plugin-Kanal, den nur VS Code bereitstellt).
    lsp = {"id": "vue-language-server", "label": "Vue Language Server (Volar)", "languages": ["vue"],
           "command": ["vue-language-server", "--stdio"],
           "initializationOptions": {"typescript": {"tsdk": TSDK}, "vue": {"hybridMode": False}}}
    return {
        "lang": "vue", "name": "Vue Suite",
        "languages": [_language("vue", "vue", "src", "text.html.vue", "suite:vue.tmLanguage.json", ["vue"], ["highlights"])],
        "lsp": lsp, "formatter": fmt, "settings": settings,
        "requires": _dedupe([gen.NODE, TS_REQ, gen._r("npm", "@vue/language-server@2", "vue-language-server")] + fmt_req),
        "permissions": [NATIVE, SHELL],
        "provides": _store("vue.grammar", "prettier.formatter"),
        "textmate_notice": "* TextMate-Grammatik (Vue): vuejs/language-tools, extensions/vscode/syntaxes/vue.tmLanguage.json "
                           "(https://github.com/vuejs/language-tools) – MIT-Lizenz.",
        "commands": _web_commands("vue", "Vue", "npm create vue@latest", ("Typen prüfen (vue-tsc)", "npx --yes vue-tsc --noEmit")),
        "description": "Vue komplett: der Vue Language Server aus den Vue Language Tools (Volar; Vorlagen, Skript und Stil "
                       "in Single-File-Components, TypeScript inklusive), Tree-sitter-Parser und Queries, TextMate-Grammatik, "
                       "Snippets, Prettier als Formatierer und Befehle für create-vue, Vite und vue-tsc.",
        "tags": ["vue", "volar", "web", "vite", "lsp", "prettier", "tree-sitter", "vscode"],
        "categories": ["languages/web/vue", "bundles"],
    }


def svelte():
    # Formatieren übernimmt der Sprachserver (mitgeliefertes Prettier mit prettier-plugin-svelte).
    env, settings = _node_heap(768, 4096)
    lsp = {"id": "svelte-language-server", "label": "Svelte Language Server", "languages": ["svelte"],
           "command": ["svelteserver", "--stdio"], "env": env}
    return {
        "lang": "svelte", "name": "Svelte Suite",
        "languages": [_language("svelte", "svelte", "src", "source.svelte", "suite:svelte.tmLanguage.json", ["svelte"],
                                ["highlights"])],
        "lsp": lsp, "settings": settings,
        "requires": [gen.NODE, gen._r("npm", "svelte-language-server", "svelteserver")],
        "permissions": [NATIVE, SHELL],
        "provides": _store("svelte.grammar"),
        "textmate_notice": "* TextMate-Grammatik (Svelte): sveltejs/language-tools, packages/svelte-vscode/syntaxes/"
                           "svelte.tmLanguage.src.yaml, nach JSON gewandelt (https://github.com/sveltejs/language-tools) – MIT-Lizenz.",
        "commands": _web_commands("svelte", "Svelte", "npx --yes sv create", ("Prüfen (svelte-check)", "npx --yes svelte-check"),
                                  formatter="Sprachserver"),
        "description": "Svelte komplett: der Svelte Language Server aus den Svelte Language Tools (Markup, Skript und Stil, "
                       "TypeScript inklusive), Tree-sitter-Parser und Queries, TextMate-Grammatik, Snippets, Formatieren über den "
                       "Sprachserver (Prettier mit prettier-plugin-svelte) und Befehle für sv create, Vite und svelte-check.",
        "tags": ["svelte", "sveltekit", "web", "vite", "lsp", "prettier", "tree-sitter", "vscode"],
        "categories": ["languages/web/svelte", "bundles"],
    }


def astro():
    # Formatieren übernimmt der Sprachserver (Prettier und prettier-plugin-astro aus dem Projekt).
    env, settings = _node_heap(768, 4096)
    lsp = {"id": "astro-language-server", "label": "Astro Language Server", "languages": ["astro"],
           "command": ["astro-ls", "--stdio"], "env": env, "initializationOptions": {"typescript": {"tsdk": TSDK}}}
    return {
        "lang": "astro", "name": "Astro Suite",
        "languages": [_language("astro", "astro", "src", "source.astro", "suite:astro.tmLanguage.json", ["astro"],
                                ["highlights"])],
        "lsp": lsp, "settings": settings,
        "requires": [gen.NODE, TS_REQ, gen._r("npm", "@astrojs/language-server", "astro-ls")],
        "permissions": [NATIVE, SHELL],
        "provides": _store("astro.grammar"),
        "textmate_notice": "* TextMate-Grammatik (Astro): withastro/language-tools, packages/vscode/syntaxes/"
                           "astro.tmLanguage.json (https://github.com/withastro/language-tools) – MIT-Lizenz.",
        "commands": _web_commands("astro", "Astro", "npm create astro@latest", ("Prüfen (astro check)", "npx --yes astro check"),
                                  formatter="Sprachserver"),
        "description": "Astro komplett: der Astro Language Server aus den Astro Language Tools (Frontmatter, Komponenten, "
                       "TypeScript inklusive), Tree-sitter-Parser und Queries, TextMate-Grammatik, Snippets, Formatieren über den "
                       "Sprachserver (mit Prettier im Projekt) und Befehle für create-astro, Dev-Server und astro check.",
        "tags": ["astro", "web", "ssg", "lsp", "prettier", "tree-sitter", "vscode"],
        "categories": ["languages/web/astro", "bundles"],
    }


GRADLE_LS_JAR = "${deps}/gradle-language-server/gradle-language-server.jar"
GRADLE_LS_REQ = [gen.JDK, gen._dl(
    "gradle-language-server",
    "https://github.com/scto/codeforge-tools/raw/main/dist/gradle-language-server-c640bf5-r1.jar",
    "b34f032031219fb27f44c25f21427133f8e294ab3acf6407520d3201790669f1", "file", "gradle-language-server.jar")]


def gradle_suite():
    # Gradle Language Server aus microsoft/vscode-gradle (stdio-Patch, codeforge-tools). Mit Wrapper und Gradle-Home
    # lädt er die Gradle-API des Projekts für Vervollständigung und Hover.
    lsp = {"id": "gradle-language-server", "label": "Gradle Language Server", "languages": ["gradle"],
           "command": ["java", "-Xmx${setting:heapMb}m", "-jar", GRADLE_LS_JAR, "--stdio"],
           "rootMarkers": ["settings.gradle", "settings.gradle.kts", "gradlew"],
           "initializationOptions": {"settings": {"gradleWrapperEnabled": True, "gradleUserHome": "${home}/.gradle"}}}
    task = lambda cid, title, t, kw: _cmd(f"gradle.suite.{cid}", f"Gradle: {title}", "cfm.build.run", {"task": t}, kw)
    term = lambda cid, title, cmd, kw: _term(f"gradle.suite.{cid}", f"Gradle: {title}", cmd, kw)
    return {
        "lang": "gradle", "name": "Gradle Suite",
        # Groovy-DSL (.gradle): Tree-sitter und TextMate von Groovy unter eigenem Scope.
        "languages": [_language("gradle", "groovy", "src", "source.gradle", "groovy/syntaxes/groovy.tmLanguage.json",
                                ["gradle"], ["highlights", "locals"])],
        "lsp": lsp,
        "settings": [_num("heapMb", "Sprachserver-Heap (MB)", "Obergrenze für den Speicher des Gradle Language Servers (-Xmx).",
                          512, 256, 2048, 128)],
        "requires": GRADLE_LS_REQ, "permissions": [NATIVE, SHELL],
        "provides": _store("gradle.grammar"),
        "textmate_notice": "* Gradle Language Server: microsoft/vscode-gradle (https://github.com/microsoft/vscode-gradle), "
                           "MIT-Lizenz; Build mit stdio-Patch in scto/codeforge-tools.",
        "commands": [
            task("build", "Bauen (build)", "build", ["build", "bauen"]),
            task("assemble", "Debug-APK bauen (assembleDebug)", "assembleDebug", ["assemble", "apk", "debug"]),
            task("test", "Tests (test)", "test", ["test"]),
            task("clean", "Aufräumen (clean)", "clean", ["clean", "aufräumen"]),
            task("tasks", "Aufgaben anzeigen (tasks)", "tasks", ["tasks", "aufgaben"]),
            term("deps", "Abhängigkeiten anzeigen (dependencies)", "./gradlew -q dependencies", ["dependencies", "abhängigkeiten"]),
            term("wrapper", "Wrapper aktualisieren (wrapper)", "./gradlew wrapper --gradle-version latest",
                 ["wrapper", "update", "version"]),
            term("stop", "Daemons beenden (--stop)", "./gradlew --stop", ["daemon", "stop"]),
            _cmd("gradle.suite.lsp", "Gradle: Sprachserver konfigurieren (lsp.json)", "cfm.config.openLsp",
                 keywords=["gradle-language-server", "lsp", "sprachserver"]),
        ],
        "description": "Gradle-Build-Skripte (.gradle) komplett: der Gradle Language Server aus VS Code (Vervollständigung "
                       "von Plugins, Abhängigkeiten und DSL, Diagnosen, Gliederung, semantische Hervorhebung), "
                       "Tree-sitter-Parser und Queries, TextMate-Grammatik, Snippets und Befehle für die üblichen "
                       "Gradle-Aufgaben.",
        "tags": ["gradle", "build", "groovy", "android", "lsp", "tree-sitter", "vscode"],
        "categories": ["languages/jvm/gradle", "build", "bundles"],
    }



# Sprachserver von crates.io, für Android gebaut mit build_rust_crate.sh: Name → (Crate, Version, Programm, Herkunft).
CRATES = {
    "protols": ("protols", "0.14.1", "protols", "https://github.com/coder3101/protols – MIT-Lizenz"),
    "groovy-language-server": ("groovy-language-server", "0.1.0-58a84d4", "groovy-language-server",
                               "https://github.com/Nexus-SvK/groovy-language-server (Rust-Port, Commit 58a84d4) – "
                               "Apache-2.0-Lizenz"),
}
# Crates, die aus einem Git-Repo statt von crates.io gebaut werden: "<url>#<commit>".
CRATE_GIT = {"groovy-language-server":
             "https://github.com/Nexus-SvK/groovy-language-server#58a84d43a1c604f287d4a6977c778f2944d77004"}
# Angepasste Abhängigkeiten je Crate (patches/<ordner>, siehe PATCH.md dort).
CRATE_PATCHES = {"protols": "waitpid-any=patches/waitpid-any-0.3.0"}


def protobuf():
    # protols (Rust, im Plugin) für .proto: Vervollständigung, Diagnosen (über tree-sitter-proto), Hover, Sprung zur
    # Definition über Imports, Umbenennen; Formatieren übernimmt clang-format (Paket clang).
    lsp = {"id": "protols", "label": "protols (Protocol Buffers)", "languages": ["proto"],
           "command": ["/system/bin/sh", "${pluginDir}/bin/run.sh", "protols"],
           "rootMarkers": ["buf.yaml", "buf.work.yaml", ".git"]}
    fmt = {"id": "clang-format-proto", "label": "clang-format (Protobuf)", "extensions": ["proto"],
           "command": ["clang-format", "--style=${setting:formatStyle}", "--assume-filename=${fileName}"],
           "timeoutSeconds": 20}
    term = lambda cid, title, cmd, kw, file=False: _term(f"protobuf.suite.{cid}", f"Protobuf: {title}", cmd, kw, file)
    return {
        "lang": "protobuf", "name": "Protobuf Suite",
        "languages": [_language("proto", "proto", "src", "source.proto", "suite:proto.tmLanguage.json", ["proto"])],
        "lsp": lsp, "formatter": fmt,
        "settings": [_choice("formatStyle", "clang-format-Stil", "Stil für das Formatieren von .proto-Dateien; "
                             "„file“ nutzt eine .clang-format im Projekt.", "google",
                             [("google", "Google"), ("llvm", "LLVM"), ("chromium", "Chromium"), ("mozilla", "Mozilla"),
                              ("webkit", "WebKit"), ("file", "Datei .clang-format")])],
        "requires": [gen._r("pkg", "clang", "clang-format")],
        "permissions": [NATIVE, SHELL], "provides": _store("protobuf.grammar"), "bundle": "crate:protols",
        "textmate_notice": "* TextMate-Grammatik und Snippets: zxh0/vscode-proto3 (https://github.com/zxh0/vscode-proto3, "
                           "Commit 5563d58b), MIT-Lizenz.",
        "commands": [
            term("protoc", "Datei mit protoc prüfen", 'protoc -I. --descriptor_set_out=/dev/null "${file}" && echo OK',
                 ["protoc", "prüfen", "kompilieren"], file=True),
            term("list", "Nachrichten und Dienste auflisten", "grep -rn --include=*.proto -E '^\\s*(message|service|enum) ' .",
                 ["message", "service", "liste"]),
            _cmd("protobuf.suite.lsp", "Protobuf: Sprachserver konfigurieren (lsp.json)", "cfm.config.openLsp",
                 keywords=["protols", "lsp", "sprachserver"]),
        ],
        "description": "Protocol Buffers komplett: Sprachserver protols (Rust, im Plugin für arm64-v8a, armeabi-v7a und "
                       "x86_64 enthalten) mit Vervollständigung, Diagnosen, Hover, Sprung zur Definition über Imports und "
                       "Umbenennen; Formatieren mit clang-format, TextMate-Grammatik und 36 Snippets aus vscode-proto3 "
                       "sowie Befehle (protoc-Prüfung, Übersicht).",
        "tags": ["protobuf", "proto", "grpc", "lsp", "protols"], "categories": ["languages/data/protobuf", "bundles"],
    }


def _bundle_crate(name, folder):
    """Sprachserver von crates.io (CRATES), für Android gebaut mit build_rust_crate.sh (Cache .cache/crate-<crate>-<v>)."""
    crate, version, exe, origin = CRATES[name]
    built = CACHE / f"crate-{crate}-{version}"
    if not all((built / abi / exe).is_file() for abi in BUNDLED_ABIS):
        env = dict(os.environ, CRATE_PATCHES=" ".join(
            f"{p.split('=')[0]}={HERE / p.split('=', 1)[1]}" for p in CRATE_PATCHES.get(name, "").split() if p),
            CRATE_GIT=CRATE_GIT.get(name, ""))
        subprocess.run(["bash", str(HERE / "build_rust_crate.sh"), crate, version, exe, str(built)], check=True, env=env)
    bin_dir = folder / "bin"
    for abi in BUNDLED_ABIS:
        (bin_dir / abi).mkdir(parents=True, exist_ok=True)
        shutil.copy2(built / abi / exe, bin_dir / abi / exe)
    (bin_dir / "run.sh").write_text(RUN_SH, encoding="utf-8")
    cargo = Path.home() / ".cargo"
    sources = (sorted((cargo / "git" / "checkouts").glob(f"*/{CRATE_GIT[name].rsplit('#', 1)[1][:7]}"))
               if name in CRATE_GIT else sorted((cargo / "registry" / "src").glob(f"*/{crate}-{version}")))
    for src in sources:
        lic = next((src / n for n in ("LICENSE", "LICENSE-MIT", "LICENSE.md") if (src / n).is_file()), None)
        if lic:
            shutil.copy2(lic, folder / "licenses" / f"{crate}.txt")
            break
    return (f"* {exe} {version}: {origin}; für Android (API 24, arm64-v8a, armeabi-v7a, x86_64) gebaut mit "
            "plugins/tools/suites/build_rust_crate.sh (cargo install --locked"
            + (", aus Git" if name in CRATE_GIT else "") + ")."
            + ("".join(f"\n  Angepasste Abhängigkeit {p.split('=')[0]} (MIT OR Apache-2.0): plugins/tools/suites/"
                       f"{p.split('=', 1)[1]}, siehe PATCH.md." for p in CRATE_PATCHES.get(name, "").split())))

SUITES = [kotlin, java, xml, dart, json_suite, bash, python, cpp, lua, zig, flutter, yaml, toml, typescript, rust,
          aidl, properties, log, smali, groovy, html, css, markdown, go, php, sql, dockerfile, vue, svelte, astro, gradle_suite,
          protobuf]
ORDER = {"aidl": 32, "properties": 56, "log": 110, "smali": 112, "kotlin": 10, "java": 20, "xml": 30, "dart": 40, "flutter": 45, "json": 50, "yaml": 52, "toml": 54, "bash": 60,
         "python": 70, "typescript": 75, "cpp": 80, "rust": 85, "lua": 90, "zig": 100, "groovy": 25, "html": 72,
         "css": 73, "markdown": 58, "go": 82, "php": 74, "sql": 57, "dockerfile": 59, "vue": 76, "svelte": 77, "astro": 78, "gradle": 26, "protobuf": 62}


def _bundle_emmylua(folder):
    built = CACHE / f"emmylua-{EMMYLUA_VERSION}"
    if not all((built / abi / "emmylua_ls").is_file() for abi in BUNDLED_ABIS):
        subprocess.run(["bash", str(HERE / "build_emmylua.sh"), str(built)], check=True)
    bin_dir = folder / "bin"
    for abi in BUNDLED_ABIS:
        (bin_dir / abi).mkdir(parents=True, exist_ok=True)
        for exe in ("emmylua_ls", "luafmt"):
            shutil.copy2(built / abi / exe, bin_dir / abi / exe)
    lua = CACHE / f"lua-{LUA_VERSION}"
    if not all((lua / abi / "lua").is_file() for abi in BUNDLED_ABIS):
        subprocess.run(["bash", str(HERE / "build_lua.sh"), str(lua)], check=True)
    for abi in BUNDLED_ABIS:
        shutil.copy2(lua / abi / "lua", bin_dir / abi / "lua")
    shutil.copy2(lua / "LICENSE", folder / "licenses" / "lua.txt")
    (bin_dir / "run.sh").write_text(RUN_SH, encoding="utf-8")
    shutil.copy2(built / "LICENSE", folder / "licenses" / "emmylua-analyzer-rust.txt")
    return (f"* EmmyLua Analyzer {EMMYLUA_VERSION} (emmylua_ls, luafmt): https://github.com/EmmyLuaLs/emmylua-analyzer-rust"
            " – MIT-Lizenz; für Android (API 24, arm64-v8a, armeabi-v7a, x86_64) gebaut mit plugins/tools/suites/build_emmylua.sh.\n"
            f"* Lua {LUA_VERSION} (lua): https://www.lua.org – MIT-Lizenz (Lua.org, PUC-Rio); für Android gebaut mit "
            "plugins/tools/suites/build_lua.sh.")


def _bundle_rust_lsp(lang, folder):
    """Eigener Sprachserver plugins/lsp/<lang>-lsp, für Android gebaut mit build_rust_lsp.sh (Cache .cache/rust-lsp-<lang>)."""
    built = CACHE / f"rust-lsp-{lang}"
    exe = f"{lang}-lsp"
    if not all((built / abi / exe).is_file() for abi in BUNDLED_ABIS):
        subprocess.run(["bash", str(HERE / "build_rust_lsp.sh"), lang, str(built)], check=True)
    bin_dir = folder / "bin"
    for abi in BUNDLED_ABIS:
        (bin_dir / abi).mkdir(parents=True, exist_ok=True)
        shutil.copy2(built / abi / exe, bin_dir / abi / exe)
    (bin_dir / "run.sh").write_text(RUN_SH, encoding="utf-8")
    return (f"* {exe}: eigener Sprachserver aus CodeForge Mobile (plugins/lsp/{exe}, Rust: tower-lsp-server, tokio, "
            "ropey u. a., MIT/Apache-2.0); für Android (API 24, arm64-v8a, armeabi-v7a, x86_64) gebaut mit "
            "plugins/tools/suites/build_rust_lsp.sh.")


# ---- Bausteine --------------------------------------------------------------------------------------------------

def _download(url_path, sha):
    CACHE.mkdir(exist_ok=True)
    target = CACHE / url_path.rsplit("/", 1)[-1]
    if target.is_file() and hashlib.sha256(target.read_bytes()).hexdigest() == sha:
        return target
    last = None
    for base in MAVEN_MIRRORS:
        try:
            with urllib.request.urlopen(f"{base}/{url_path}", timeout=60) as r:
                data = r.read()
            if hashlib.sha256(data).hexdigest() != sha:
                raise ValueError(f"SHA-256 passt nicht: {url_path}")
            target.write_bytes(data)
            return target
        except Exception as e:  # nächster Spiegel
            last = e
    raise SystemExit(f"Download fehlgeschlagen: {url_path} ({last})")


def _treesitter_from_aar(name, folder):
    aar = _download(f"{TS_GROUP}/tree-sitter-{name}/{TS_VERSION}/tree-sitter-{name}-{TS_VERSION}.aar", TS_AAR_SHA[name])
    libs = {}
    with zipfile.ZipFile(aar) as z:
        for abi in ABIS:
            dest = folder / "native" / abi / f"libtree-sitter-{name}.so"
            dest.parent.mkdir(parents=True, exist_ok=True)
            dest.write_bytes(z.read(f"jni/{abi}/libtree-sitter-{name}.so"))
            libs[abi] = dest.relative_to(folder).as_posix()
    return libs


def _git_file(url, commit, path):
    """Eine Datei aus einem gepinnten Commit (Cache unter .cache/git-<commit>/)."""
    target = CACHE / f"git-{commit[:12]}" / path
    if not target.is_file():
        work = CACHE / f"git-{commit[:12]}-src"
        if not (work / ".git").is_dir():
            subprocess.run(["git", "init", "-q", str(work)], check=True)
            subprocess.run(["git", "-C", str(work), "fetch", "-q", "--depth", "1", url, commit], check=True)
            subprocess.run(["git", "-C", str(work), "-c", "advice.detachedHead=false", "checkout", "-q", "FETCH_HEAD"], check=True)
        target.parent.mkdir(parents=True, exist_ok=True)
        shutil.copy2(work / path, target)
    return target.read_text(encoding="utf-8")


def _treesitter_from_source(name, folder, queries):
    """Baut die Grammatik aus dem gepinnten Commit (Cache unter .cache/tree-sitter-<name>-<commit>)."""
    url, commit, *sub = TS_SOURCES[name]
    built = CACHE / f"tree-sitter-{name}-{commit[:12]}"
    if not (built / "native" / "arm64-v8a" / f"libtree-sitter-{name}.so").is_file():
        subprocess.run(["bash", str(HERE / "build_treesitter.sh"), name, url, commit, str(built), *sub], check=True)
    for abi in ABIS:
        dest = folder / "native" / abi / f"libtree-sitter-{name}.so"
        dest.parent.mkdir(parents=True, exist_ok=True)
        shutil.copy2(built / "native" / abi / f"libtree-sitter-{name}.so", dest)
    qdir = folder / "queries" / name
    qdir.mkdir(parents=True, exist_ok=True)
    for q in queries:
        parts = QUERY_PARTS.get(name, {}).get(q)
        if parts:
            text = "\n".join(_git_file(url, commit, path) for url, commit, path in parts)
            text = "\n".join(line for line in text.splitlines() if not line.startswith("; inherits"))
            (qdir / f"{q}.scm").write_text(text + "\n", encoding="utf-8")
            continue
        text = (built / "queries" / f"{q}.scm").read_text(encoding="utf-8")
        if q == "highlights" and name in QUERY_PREFIX:
            text = "\n".join(_git_file(*JS_QUERIES, path) for path in QUERY_PREFIX[name]) + "\n" + text
        (qdir / f"{q}.scm").write_text(text, encoding="utf-8")
    shutil.copy2(built / "LICENSE", folder / "licenses" / f"tree-sitter-{name}.txt")
    return {abi: f"native/{abi}/libtree-sitter-{name}.so" for abi in ABIS}


def _treesitter(language, folder):
    name = language["ts_name"]
    if language["ts"] == "src":
        return _treesitter_from_source(name, folder, language["queries"])
    libs = _treesitter_from_aar(name, folder)
    qdir = folder / "queries" / name
    qdir.mkdir(parents=True, exist_ok=True)
    for q in language["queries"]:
        shutil.copy2(ASSETS / "treesitter" / name / f"{q}.scm", qdir / f"{q}.scm")
    return libs


def _textmate(language, folder):
    """Kopiert die App-Grammatik mit eigenem Scope `<scope>.suite` (Selbstbezüge werden mit umbenannt)."""
    grammar = language["grammar"]
    # "suite:<datei>" = eigene Grammatik aus plugins/tools/suites/grammars (keine in der App).
    path = HERE / "grammars" / grammar[6:] if grammar.startswith("suite:") else ASSETS / "textmate" / grammar
    src = json.loads(path.read_text(encoding="utf-8"))
    scope, own = language["scope"], language["scope"] + ".suite"

    def rename(node):
        if isinstance(node, dict):
            return {k: (own if k == "include" and v == scope else rename(v)) for k, v in node.items()}
        if isinstance(node, list):
            return [rename(v) for v in node]
        return node

    grammar = rename(src)
    grammar["scopeName"] = own
    path = folder / "textmate" / f"{language['id']}.tmLanguage.json"
    pluginkit.dump_json(path, grammar)
    return own, path.relative_to(folder).as_posix()


NOTICE = """Drittsoftware in diesem Plugin

{grammars}
* TextMate-Grammatiken: aus CodeForge Mobile (feature/editor/src/main/assets/textmate), Lizenz der jeweiligen Grammatik.
{tools_note}
"""
GRAMMAR_SRC = {
    "kotlin": "https://github.com/fwcd/tree-sitter-kotlin", "java": "https://github.com/tree-sitter/tree-sitter-java",
    "json": "https://github.com/tree-sitter/tree-sitter-json", "xml": "https://github.com/tree-sitter-grammars/tree-sitter-xml",
    "dart": "https://github.com/UserNobody14/tree-sitter-dart", "bash": "https://github.com/tree-sitter/tree-sitter-bash",
    "python": "https://github.com/tree-sitter/tree-sitter-python", "c": "https://github.com/tree-sitter/tree-sitter-c",
    "cpp": "https://github.com/tree-sitter/tree-sitter-cpp",
    "lua": "https://github.com/tree-sitter-grammars/tree-sitter-lua",
    "zig": "https://github.com/tree-sitter-grammars/tree-sitter-zig",
    "yaml": "https://github.com/tree-sitter-grammars/tree-sitter-yaml",
    "toml": "https://github.com/tree-sitter-grammars/tree-sitter-toml",
    "rust": "https://github.com/tree-sitter/tree-sitter-rust",
    "typescript": "https://github.com/tree-sitter/tree-sitter-typescript",
    "tsx": "https://github.com/tree-sitter/tree-sitter-typescript",
    "properties": "https://github.com/tree-sitter-grammars/tree-sitter-properties",
    "smali": "https://github.com/tree-sitter-grammars/tree-sitter-smali",
    "aidl": "https://github.com/amaanq/tree-sitter-aidl",
    "proto": "https://github.com/coder3101/tree-sitter-proto",
    "groovy": "https://github.com/murtaza64/tree-sitter-groovy",
    "html": "https://github.com/tree-sitter/tree-sitter-html",
    "css": "https://github.com/tree-sitter/tree-sitter-css",
    "scss": "https://github.com/serenadeai/tree-sitter-scss",
    "markdown": "https://github.com/tree-sitter-grammars/tree-sitter-markdown",
    "go": "https://github.com/tree-sitter/tree-sitter-go",
    "php": "https://github.com/tree-sitter/tree-sitter-php",
    "sql": "https://github.com/DerekStride/tree-sitter-sql",
    "dockerfile": "https://github.com/camdencheek/tree-sitter-dockerfile",
    "vue": "https://github.com/tree-sitter-grammars/tree-sitter-vue",
    "svelte": "https://github.com/tree-sitter-grammars/tree-sitter-svelte",
    "astro": "https://github.com/virchau13/tree-sitter-astro",
}


def _notice_line(language):
    name = language["ts_name"]
    if language["ts"] is None:
        return f"* {language['id']}: nur TextMate-Grammatik, kein Tree-sitter-Parser."
    if name == "log":
        return ("* Tree-sitter-Grammatik (log): eigene Grammatik aus CodeForge Mobile (plugins/tools/suites/treesitter/log), "
                "gebaut mit plugins/tools/suites/build_treesitter.sh (ABI-Version 14, Android-NDK).")
    head = f"* Tree-sitter-Grammatik ({name}): {GRAMMAR_SRC[name]} – MIT-Lizenz."
    if language["ts"] == "src":
        commit = TS_SOURCES[name][1]
        return (f"{head}\n  Native Bibliothek libtree-sitter-{name}.so und Queries: aus Commit {commit} gebaut "
                "(plugins/tools/suites/build_treesitter.sh, ABI-Version 14, Android-NDK).")
    return (f"{head}\n  Native Bibliothek libtree-sitter-{name}.so: android-tree-sitter {TS_VERSION} "
            "(https://github.com/AndroidIDEOfficial/android-tree-sitter), LGPL-2.1; unverändert aus dem Maven-Paket "
            f"com.itsaky.androidide.treesitter:tree-sitter-{name}.")


def build(spec, out):
    lang = spec["lang"]
    pid = f"com.codeforge.plugin.{lang}-suite"
    folder = HERE / "build" / "src" / pid
    shutil.rmtree(folder, ignore_errors=True)
    (folder / "licenses").mkdir(parents=True)
    (folder / "snippets").mkdir()

    ts_items, grammars, snippets = [], [], []
    for language in spec["languages"]:
        name, lid = language["ts_name"], language["id"]
        if language["ts"] is not None:
            ts = {"languageId": lid, "name": name, "extensions": language["extensions"],
                  "libraries": _treesitter(language, folder), "highlights": f"queries/{name}/highlights.scm"}
            if "locals" in language["queries"]:
                ts["locals"] = f"queries/{name}/locals.scm"
            ts_items.append(ts)
        scope, grammar_path = _textmate(language, folder)
        grammars.append({"languageId": lid, "scopeName": scope, "path": grammar_path,
                         "extensions": language["extensions"]})
        if language["snippets"]:
            shutil.copy2(HERE / "snippets" / f"{lid}.json", folder / "snippets" / f"{lid}.json")
            snippets.append({"languageId": lid, "path": f"snippets/{lid}.json"})
    notices = [_notice_line(lng) for lng in spec["languages"]]
    if spec.get("textmate_notice"):
        notices.append(spec["textmate_notice"])
    if spec.get("bundle") == "emmylua":
        notices.append(_bundle_emmylua(folder))
    elif spec.get("bundle") == "rust-lsp":
        notices.append(_bundle_rust_lsp(lang, folder))
    elif str(spec.get("bundle", "")).startswith("crate:"):
        notices.append(_bundle_crate(spec["bundle"][len("crate:"):], folder))
    for rel, text in spec.get("files", {}).items():
        (folder / rel).parent.mkdir(parents=True, exist_ok=True)
        (folder / rel).write_text(text, encoding="utf-8")
    tools_note = ("* Sprachserver und Formatierer sind im Plugin enthalten (siehe oben)." if spec.get("bundle") else
                  "* Sprachserver und Formatierer werden nicht mitgeliefert; die App lädt sie nach Bestätigung "
                  "(contributes.requires).")
    (folder / "licenses" / "NOTICE.md").write_text(
        NOTICE.format(grammars="\n".join(notices), tools_note=tools_note), encoding="utf-8")

    lsps = spec.get("lsps") or [spec["lsp"]]
    contributes = {
        "lspServers": lsps,
        "treeSitterGrammars": ts_items,
        "grammars": grammars,
        "snippets": snippets,
        "formatters": [spec["formatter"]] if spec.get("formatter") else [],
        "commands": spec["commands"],
        **({"settings": {"title": spec["name"].replace(" Suite", ""), "group": "languages", "icon": "code",
                         "order": ORDER[lang], "items": spec["settings"]}} if spec["settings"] else {}),
        "requires": _dedupe(spec["requires"]),
        "provides": sorted(set(spec.get("provides", []))),
    }
    if spec.get("templates"):
        contributes["projectTemplates"] = _copy_templates(spec["templates"], folder)
    m = pluginkit.manifest(pid, spec["name"], spec["description"], contributes, version=spec.get("version", VERSION), api_version=6,
                           permissions=spec["permissions"], categories=spec["categories"], tags=spec["tags"])
    min_host = spec.get("minHost")
    # Neue Fähigkeiten-Namen versteht erst App 3.15.12; ältere Apps lehnten das Manifest sonst ab.
    if any(f in FEATURES[lang] for f in (HL, LINKED, LENS, LINKS)):
        min_host = max([min_host, EXTRA_FEATURES_MIN_HOST], key=lambda v: tuple(int(x) for x in (v or "0").split(".")))
    if SEMANTIC in FEATURES[lang]:
        min_host = max([min_host, SEMANTIC_MIN_HOST], key=lambda v: tuple(int(x) for x in (v or "0").split(".")))
    if min_host:
        m["minHostVersion"] = min_host
    # Aufbau des Einstellungsbildschirms, den die App aus Compose-Bausteinen baut (Plugin-API 6).
    lsp_keys = LSP_SETTINGS.get(lang, [])
    m["hasSettings"] = {
        "type": "languageSuite",
        "lsp": {"server": spec.get("lspDefault") or lsps[0]["id"], "features": FEATURES[lang], "settings": lsp_keys},
    }
    if spec.get("formatter"):
        m["hasSettings"]["formatter"] = {"id": spec["formatter"]["id"],
                                         "settings": [s["key"] for s in spec["settings"] if s["key"] not in lsp_keys]}
    m["hasSettings"].update({"languageFiles": True, "commands": True})
    pluginkit.dump_json(folder / "plugin.json", m)
    _audit_requires(m)
    # Manifest ohne Binärdateien im Repo, damit Tests (core/domain, SuitePluginsValidTest) es gegen den Parser prüfen.
    pluginkit.dump_json(HERE / "manifests" / f"{pid}.json", m)
    return pluginkit.pack(folder, out / f"{pid}.zip", "plugins/tools/suites/build_suites.py", source=HERE)


def _copy_templates(ids, folder):
    """Projektvorlagen aus plugins/project-templates/src in die Suite übernehmen (Pfade unter templates/<id>/)."""
    result = []
    for tid in ids:
        src = REPO / "plugins/project-templates" / "src" / tid
        dest = folder / "templates" / tid
        shutil.copytree(src, dest, ignore=shutil.ignore_patterns("plugin.json"))
        for t in json.loads((src / "plugin.json").read_text(encoding="utf-8"))["contributes"]["projectTemplates"]:
            t = dict(t)
            t["path"] = f"templates/{tid}/{t['path']}"
            if t.get("icon"):
                t["icon"] = f"templates/{tid}/{t['icon']}"
            result.append(t)
    return result


def main(out):
    out.mkdir(parents=True, exist_ok=True)
    for factory in SUITES:
        build(factory(), out)



# Programme, die ein Paket bzw. die Toolchain mitbringt (Prüfname → weitere Programme).
_PROVIDED_BY = {
    "clangd": {"clang-format", "clang", "clangd"}, "clang": {"clang-format"}, "go": {"gofmt", "go"},
    "cargo": {"rustfmt", "rustc", "cargo"}, "flutter": {"dart", "flutter"},
    "vscode-html-language-server": {"vscode-css-language-server", "vscode-json-language-server",
                                    "vscode-markdown-language-server", "vscode-html-language-server"},
}


def _audit_requires(m):
    """Bricht ab, wenn ein Sprachserver oder Formatierer ein Programm braucht, das `requires` nicht installiert."""
    c = m["contributes"]
    req = c.get("requires", [])
    have = set()
    for r in req:
        check = r.get("check") or r["name"]
        have |= {check, r["name"]} | _PROVIDED_BY.get(check, set())
    deps = {r["name"] for r in req if r["manager"] == "download"}
    problems = []
    for kind in ("lspServers", "formatters"):
        for s in c.get(kind, []):
            exe = s["command"][0]
            for arg in s["command"] + list(s.get("env", {}).values()):
                for d in re.findall(r"\$\{deps\}/([\w.\-]+)", arg):
                    if d not in deps:
                        problems.append(f"{kind}:{s['id']} braucht ${{deps}}/{d}")
            if exe.startswith("$") or exe.startswith("/system/bin/"):
                continue
            if exe not in have:
                problems.append(f"{kind}:{s['id']} braucht '{exe}'")
    if problems:
        raise SystemExit(f"{m['id']}: fehlende Voraussetzungen: " + "; ".join(problems))


if __name__ == "__main__":
    main(Path(sys.argv[1]).resolve() if len(sys.argv) > 1 else HERE / "build" / "zips")
