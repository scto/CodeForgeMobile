#!/usr/bin/env python3
"""Baut die Sprach-Suiten (Plugin-API 6): je Sprache ein Plugin mit Sprachserver, Tree-sitter-Bibliothek und Queries,
TextMate-Grammatik, Snippets, Formatierer, Befehlen für die Befehlspalette und eingeordneter Einstellungsseite.

Sprachen: Kotlin (kmp-lsp, ktfmt), Java (JDT LS, google-java-format), XML (LemMinX, xmllint), Dart (Dart Analysis
Server, dart format), JSON (light-json-lsp, jq), Bash (bash-language-server, shfmt), Python (Pyright, Ruff Format),
C/C++ (clangd, clang-format), Lua (emmylua_ls und luafmt, im Plugin mitgeliefert), Zig (ZLS, zig fmt).

ID: com.codeforge.plugin.<sprache>-suite   Publisher: codeforge   apiVersion 6, Berechtigungen `native` (+ `shell` für Dart)

Quellen der Bausteine
* Sprachserver, Formatierer (Kotlin, Java) und ihre Voraussetzungen: tool-plugins/generate.py (dieselben Downloads
  und SHA-256 wie die Einzel-Plugins).
* Tree-sitter Kotlin/Java/JSON/XML/C/C++: native Bibliotheken aus android-tree-sitter 4.3.2 (Maven Central, LGPL-2.1,
  die Grammatiken selbst MIT) – dieselben Versionen wie im Editor, passend zu den Queries aus
  feature/editor/src/main/assets/treesitter/.
* Tree-sitter Dart/Bash/Python: build_treesitter.sh (Grammatik und Queries aus dem gepinnten Commit, für ABI-Version 14
  neu erzeugt, mit dem NDK gebaut).
* TextMate: Grammatiken der App (feature/editor/src/main/assets/textmate/) mit eigenem Scope `<scope>.suite`, damit sie
  neben der eingebauten Registrierung bestehen (Plugin-Grammatiken haben im Editor Vorrang).
* Snippets: tool-plugins/suites/snippets/.

Die Pakete enthalten `.so`-Dateien und sind deshalb nur per Sideload installierbar (der Store nimmt keine nativen
Bibliotheken an).

Aufruf: python3 tool-plugins/suites/build_suites.py [ausgabeordner]   (Standard: tool-plugins/suites/build)
"""
import hashlib
import importlib.util
import json
import shutil
import subprocess
import sys
import urllib.request
import zipfile
from pathlib import Path

HERE = Path(__file__).resolve().parent
REPO = HERE.parent.parent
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
}
# Mitgelieferte Programme (Lua): emmylua_ls und luafmt, für Android gebaut von build_emmylua.sh.
EMMYLUA_VERSION = "0.25.1"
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
VERSION = "1.3.0"
NATIVE, SHELL = "native", "shell"
# Fähigkeiten, die der jeweilige Sprachserver bietet (je ein Schalter in den Suite-Einstellungen).
ALL_FEATURES = ["completion", "diagnostics", "hover", "signatureHelp", "codeActions", "formatting", "inlayHints",
                "navigation", "rename"]
FEATURES = {
    "kotlin": ALL_FEATURES,
    "java": ALL_FEATURES,
    "xml": ["completion", "diagnostics", "hover", "codeActions", "formatting", "navigation", "rename"],
    "dart": ALL_FEATURES,
    "json": ["completion", "diagnostics", "hover", "formatting", "navigation"],
    "bash": ["completion", "diagnostics", "hover", "codeActions", "navigation", "rename"],
    "python": ["completion", "diagnostics", "hover", "signatureHelp", "codeActions", "inlayHints", "navigation", "rename"],
    "cpp": ALL_FEATURES,
    "lua": ["completion", "diagnostics", "hover", "signatureHelp", "codeActions", "formatting", "inlayHints",
            "navigation", "rename"],
    "zig": ALL_FEATURES,
}
# Einstellungen des Sprachservers; alle übrigen gehören zum Formatierer.
LSP_SETTINGS = {"xml": ["heapMb"], "cpp": ["backgroundIndex", "clangTidy", "headerInsertion"], "lua": [], "zig": []}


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


def _language(lang_id, ts_name, ts, scope, grammar, extensions, queries=("highlights",)):
    """Eine Sprache der Suite: Editor-Sprach-ID, Tree-sitter-Name (Symbol tree_sitter_<name>), Quelle ("aar"/"src")."""
    return {"id": lang_id, "ts_name": ts_name, "ts": ts, "scope": scope, "grammar": grammar,
            "extensions": list(extensions), "queries": list(queries)}


def _dedupe(reqs):
    seen, out = set(), []
    for r in reqs:
        k = json.dumps(r, sort_keys=True)
        if k not in seen:
            seen.add(k)
            out.append(r)
    return out


# ---- Sprachen ---------------------------------------------------------------------------------------------------

def kotlin():
    lsp, lsp_req = _lsp("kmp-lsp", ["kotlin"])
    lsp["label"] = "kmp-lsp (Kotlin)"
    label, exts, command, settings, fmt_req = _jvm_formatter("ktfmt")
    return {
        "lang": "kotlin", "name": "Kotlin Suite",
        "languages": [_language("kotlin", "kotlin", "aar", "source.kotlin", "grammars/kotlin.tmLanguage.json",
                                ["kt", "kts"], ["highlights", "locals"])],
        "lsp": lsp, "formatter": {"id": "ktfmt", "label": label, "extensions": exts, "command": command, "timeoutSeconds": 60},
        "settings": settings, "requires": lsp_req + fmt_req, "permissions": [NATIVE],
        "commands": [
            _cmd("kotlin.suite.format", "Kotlin: Datei formatieren (ktfmt)", "cfm.editor.format",
                 keywords=["ktfmt", "format", "formatieren"], file=True),
            _cmd("kotlin.suite.assemble", "Kotlin: App bauen (assembleDebug)", "cfm.build.run", {"task": "assembleDebug"},
                 ["gradle", "build", "apk", "bauen"]),
            _cmd("kotlin.suite.test", "Kotlin: Unit-Tests ausführen", "cfm.build.run", {"task": "testDebugUnitTest"},
                 ["test", "junit", "gradle"]),
            _cmd("kotlin.suite.lint", "Kotlin: Lint prüfen", "cfm.build.run", {"task": "lintDebug"}, ["lint", "prüfen"]),
            _cmd("kotlin.suite.lsp", "Kotlin: Sprachserver konfigurieren (lsp.json)", "cfm.config.openLsp",
                 keywords=["kmp-lsp", "lsp", "sprachserver"]),
        ],
        "description": "Kotlin komplett: kmp-lsp (Sprachserver), Tree-sitter-Parser und Queries, TextMate-Grammatik, "
                       "Snippets (Compose, MVI, Tests), ktfmt als Formatierer, Befehle für Build, Tests und Lint sowie "
                       "Einstellungen unter „Sprachen“.",
        "tags": ["kotlin", "kmp", "lsp", "ktfmt", "tree-sitter", "compose"], "categories": ["languages/jvm/kotlin", "bundles"],
    }


def java():
    lsp, lsp_req = _lsp("jdtls")
    label, exts, command, settings, fmt_req = _jvm_formatter("google-java-format")
    return {
        "lang": "java", "name": "Java Suite",
        "languages": [_language("java", "java", "aar", "source.java", "grammars/java.tmLanguage.json", ["java"])],
        "lsp": lsp, "formatter": {"id": "google-java-format", "label": label, "extensions": exts, "command": command,
                                  "timeoutSeconds": 60},
        "settings": settings, "requires": lsp_req + fmt_req, "permissions": [NATIVE],
        "commands": [
            _cmd("java.suite.format", "Java: Datei formatieren (google-java-format)", "cfm.editor.format",
                 keywords=["google-java-format", "format", "formatieren"], file=True),
            _cmd("java.suite.assemble", "Java: App bauen (assembleDebug)", "cfm.build.run", {"task": "assembleDebug"},
                 ["gradle", "build", "apk", "bauen"]),
            _cmd("java.suite.test", "Java: Unit-Tests ausführen", "cfm.build.run", {"task": "testDebugUnitTest"},
                 ["test", "junit", "gradle"]),
            _cmd("java.suite.lsp", "Java: Sprachserver konfigurieren (lsp.json)", "cfm.config.openLsp",
                 keywords=["jdtls", "lsp", "sprachserver"]),
        ],
        "description": "Java komplett: Eclipse JDT LS, Tree-sitter-Parser und Queries, TextMate-Grammatik, Snippets "
                       "(Android, JUnit), google-java-format, Befehle für Build und Tests sowie Einstellungen unter „Sprachen“.",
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
    lsp, lsp_req = _lsp("light-json-lsp")
    return {
        "lang": "json", "name": "JSON Suite",
        "languages": [_language("json", "json", "aar", "source.json", "grammars/json.tmLanguage.json",
                                ["json", "jsonc", "json5"])],
        "lsp": lsp,
        "formatter": {"id": "jq", "label": "jq", "extensions": ["json"],
                      "command": ["jq", "--indent", "${setting:indent}", "${setting:sortKeys?-S}", "."], "timeoutSeconds": 30},
        "settings": [
            _num("indent", "Einrückung", "Leerzeichen je Ebene (jq --indent, 0–7).", 2, 0, 7, 1),
            gen._bool("sortKeys", "Schlüssel sortieren", "jq -S: Schlüssel beim Formatieren alphabetisch ordnen.", False),
        ],
        "requires": lsp_req + [gen._r("pkg", "jq")], "permissions": [NATIVE],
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
        # Sprachserver und Formatierer liegen im Plugin; für die Befehle im Terminal wird Lua selbst gebraucht.
        "requires": [gen._r("pkg", "lua54", "lua5.4")], "permissions": [NATIVE, SHELL],
        "bundle": "emmylua",
        "commands": [
            _cmd("lua.suite.format", "Lua: Datei formatieren (luafmt)", "cfm.editor.format",
                 keywords=["luafmt", "stylua", "format", "formatieren"], file=True),
            _cmd("lua.suite.run", "Lua: Datei ausführen", "cfm.terminal.run", {"command": "lua5.4 \"${file}\""},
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
                       "für Android gebaut und im Plugin enthalten, also ohne Installation –, Tree-sitter-Parser und "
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
        "requires": lsp_req, "permissions": [NATIVE, SHELL], "minHost": gen.LSP_MIN_HOST["zls"],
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


SUITES = [kotlin, java, xml, dart, json_suite, bash, python, cpp, lua, zig]
ORDER = {"kotlin": 10, "java": 20, "xml": 30, "dart": 40, "json": 50, "bash": 60, "python": 70, "cpp": 80, "lua": 90,
         "zig": 100}


def _bundle_emmylua(folder):
    built = CACHE / f"emmylua-{EMMYLUA_VERSION}"
    if not all((built / abi / "emmylua_ls").is_file() for abi in BUNDLED_ABIS):
        subprocess.run(["bash", str(HERE / "build_emmylua.sh"), str(built)], check=True)
    bin_dir = folder / "bin"
    for abi in BUNDLED_ABIS:
        (bin_dir / abi).mkdir(parents=True, exist_ok=True)
        for exe in ("emmylua_ls", "luafmt"):
            shutil.copy2(built / abi / exe, bin_dir / abi / exe)
    (bin_dir / "run.sh").write_text(RUN_SH, encoding="utf-8")
    shutil.copy2(built / "LICENSE", folder / "licenses" / "emmylua-analyzer-rust.txt")
    return (f"* EmmyLua Analyzer {EMMYLUA_VERSION} (emmylua_ls, luafmt): https://github.com/EmmyLuaLs/emmylua-analyzer-rust"
            " – MIT-Lizenz; für Android (API 24, arm64-v8a, armeabi-v7a, x86_64) gebaut mit tool-plugins/suites/build_emmylua.sh.")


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


def _treesitter_from_source(name, folder, queries):
    """Baut die Grammatik aus dem gepinnten Commit (Cache unter .cache/tree-sitter-<name>-<commit>)."""
    url, commit = TS_SOURCES[name]
    built = CACHE / f"tree-sitter-{name}-{commit[:12]}"
    if not (built / "native" / "arm64-v8a" / f"libtree-sitter-{name}.so").is_file():
        subprocess.run(["bash", str(HERE / "build_treesitter.sh"), name, url, commit, str(built)], check=True)
    for abi in ABIS:
        dest = folder / "native" / abi / f"libtree-sitter-{name}.so"
        dest.parent.mkdir(parents=True, exist_ok=True)
        shutil.copy2(built / "native" / abi / f"libtree-sitter-{name}.so", dest)
    qdir = folder / "queries" / name
    qdir.mkdir(parents=True, exist_ok=True)
    for q in queries:
        shutil.copy2(built / "queries" / f"{q}.scm", qdir / f"{q}.scm")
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
    src = json.loads((ASSETS / "textmate" / language["grammar"]).read_text(encoding="utf-8"))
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
}


def _notice_line(language):
    name = language["ts_name"]
    head = f"* Tree-sitter-Grammatik ({name}): {GRAMMAR_SRC[name]} – MIT-Lizenz."
    if language["ts"] == "src":
        commit = TS_SOURCES[name][1]
        return (f"{head}\n  Native Bibliothek libtree-sitter-{name}.so und Queries: aus Commit {commit} gebaut "
                "(tool-plugins/suites/build_treesitter.sh, ABI-Version 14, Android-NDK).")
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
        ts = {"languageId": lid, "name": name, "extensions": language["extensions"],
              "libraries": _treesitter(language, folder), "highlights": f"queries/{name}/highlights.scm"}
        if "locals" in language["queries"]:
            ts["locals"] = f"queries/{name}/locals.scm"
        ts_items.append(ts)
        scope, grammar_path = _textmate(language, folder)
        grammars.append({"languageId": lid, "scopeName": scope, "path": grammar_path,
                         "extensions": language["extensions"]})
        shutil.copy2(HERE / "snippets" / f"{lid}.json", folder / "snippets" / f"{lid}.json")
        snippets.append({"languageId": lid, "path": f"snippets/{lid}.json"})
    notices = [_notice_line(lng) for lng in spec["languages"]]
    if spec.get("bundle") == "emmylua":
        notices.append(_bundle_emmylua(folder))
    tools_note = ("* Sprachserver und Formatierer sind im Plugin enthalten (siehe oben)." if spec.get("bundle") else
                  "* Sprachserver und Formatierer werden nicht mitgeliefert; die App lädt sie nach Bestätigung "
                  "(contributes.requires).")
    (folder / "licenses" / "NOTICE.md").write_text(
        NOTICE.format(grammars="\n".join(notices), tools_note=tools_note), encoding="utf-8")

    contributes = {
        "lspServers": [spec["lsp"]],
        "treeSitterGrammars": ts_items,
        "grammars": grammars,
        "snippets": snippets,
        "formatters": [spec["formatter"]],
        "commands": spec["commands"],
        "settings": {"title": spec["name"].replace(" Suite", ""), "group": "languages", "icon": "code",
                     "order": ORDER[lang],
                     "items": spec["settings"]},
        "requires": _dedupe(spec["requires"]),
    }
    m = pluginkit.manifest(pid, spec["name"], spec["description"], contributes, version=VERSION, api_version=6,
                           permissions=spec["permissions"], categories=spec["categories"], tags=spec["tags"])
    if spec.get("minHost"):
        m["minHostVersion"] = spec["minHost"]
    # Aufbau des Einstellungsbildschirms, den die App aus Compose-Bausteinen baut (Plugin-API 6).
    lsp_keys = LSP_SETTINGS.get(lang, [])
    m["hasSettings"] = {
        "type": "languageSuite",
        "lsp": {"server": spec["lsp"]["id"], "features": FEATURES[lang], "settings": lsp_keys},
        "formatter": {"id": spec["formatter"]["id"],
                      "settings": [s["key"] for s in spec["settings"] if s["key"] not in lsp_keys]},
        "languageFiles": True,
        "commands": True,
    }
    pluginkit.dump_json(folder / "plugin.json", m)
    # Manifest ohne Binärdateien im Repo, damit Tests (core/domain, SuitePluginsValidTest) es gegen den Parser prüfen.
    pluginkit.dump_json(HERE / "manifests" / f"{pid}.json", m)
    return pluginkit.pack(folder, out / f"{pid}.zip", "tool-plugins/suites/build_suites.py", source=HERE)


def main(out):
    out.mkdir(parents=True, exist_ok=True)
    for factory in SUITES:
        build(factory(), out)


if __name__ == "__main__":
    main(Path(sys.argv[1]).resolve() if len(sys.argv) > 1 else HERE / "build" / "zips")
