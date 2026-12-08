#!/usr/bin/env python3
"""Baut die Sprach-Suiten (Plugin-API 6): je Sprache ein Plugin mit Sprachserver, Tree-sitter-Bibliothek und Queries,
TextMate-Grammatik, Snippets, Formatierer, Befehlen für die Befehlspalette und eingeordneter Einstellungsseite.

Sprachen: Kotlin (kmp-lsp, ktfmt), Java (JDT LS, google-java-format), XML (LemMinX, xmllint), Dart (Dart Analysis
Server, dart format), JSON (light-json-lsp, jq).

ID: com.codeforge.plugin.<sprache>-suite   Publisher: codeforge   apiVersion 6, Berechtigungen `native` (+ `shell` für Dart)

Quellen der Bausteine
* Sprachserver, Formatierer (Kotlin, Java) und ihre Voraussetzungen: tool-plugins/generate.py (dieselben Downloads
  und SHA-256 wie die Einzel-Plugins).
* Tree-sitter Kotlin/Java/JSON/XML: native Bibliotheken aus android-tree-sitter 4.3.2 (Maven Central, LGPL-2.1, die
  Grammatiken selbst MIT) – dieselben Versionen wie im Editor, passend zu den Queries aus
  feature/editor/src/main/assets/treesitter/.
* Tree-sitter Dart: build_treesitter_dart.sh (tree-sitter-dart, MIT, für ABI-Version 14 neu erzeugt, mit dem NDK gebaut).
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
}
VERSION = "1.1.0"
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
}
# Einstellungen des Sprachservers; alle übrigen gehören zum Formatierer.
LSP_SETTINGS = {"xml": ["heapMb"]}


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
        "lang": "kotlin", "name": "Kotlin Suite", "scope": "source.kotlin", "grammar": "grammars/kotlin.tmLanguage.json",
        "extensions": ["kt", "kts"], "ts": "aar", "queries": ["highlights", "locals"],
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
        "lang": "java", "name": "Java Suite", "scope": "source.java", "grammar": "grammars/java.tmLanguage.json",
        "extensions": ["java"], "ts": "aar", "queries": ["highlights"],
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
        "lang": "xml", "name": "XML Suite", "scope": "text.xml", "grammar": "grammars/xml.tmLanguage.json",
        "extensions": ["xml", "xsd", "xsl", "svg"], "ts": "aar", "queries": ["highlights"],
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
        "lang": "dart", "name": "Dart Suite", "scope": "source.dart", "grammar": "dart/Dart.tmLanguage.json",
        "extensions": ["dart"], "ts": "build", "queries": ["highlights"],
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
        "lang": "json", "name": "JSON Suite", "scope": "source.json", "grammar": "grammars/json.tmLanguage.json",
        "extensions": ["json", "jsonc", "json5"], "ts": "aar", "queries": ["highlights"],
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


SUITES = [kotlin, java, xml, dart, json_suite]
ORDER = {"kotlin": 10, "java": 20, "xml": 30, "dart": 40, "json": 50}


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


def _treesitter_from_aar(lang, folder):
    aar = _download(f"{TS_GROUP}/tree-sitter-{lang}/{TS_VERSION}/tree-sitter-{lang}-{TS_VERSION}.aar", TS_AAR_SHA[lang])
    libs = {}
    with zipfile.ZipFile(aar) as z:
        for abi in ABIS:
            name = f"jni/{abi}/libtree-sitter-{lang}.so"
            dest = folder / "native" / abi / f"libtree-sitter-{lang}.so"
            dest.parent.mkdir(parents=True, exist_ok=True)
            dest.write_bytes(z.read(name))
            libs[abi] = dest.relative_to(folder).as_posix()
    return libs


def _treesitter_dart(folder):
    built = CACHE / "tree-sitter-dart"
    if not (built / "native" / "arm64-v8a" / "libtree-sitter-dart.so").is_file():
        subprocess.run(["bash", str(HERE / "build_treesitter_dart.sh"), str(built)], check=True)
    for abi in ABIS:
        dest = folder / "native" / abi / "libtree-sitter-dart.so"
        dest.parent.mkdir(parents=True, exist_ok=True)
        shutil.copy2(built / "native" / abi / "libtree-sitter-dart.so", dest)
    (folder / "queries").mkdir(parents=True, exist_ok=True)
    shutil.copy2(built / "queries" / "highlights.scm", folder / "queries" / "highlights.scm")
    shutil.copy2(built / "LICENSE", folder / "licenses" / "tree-sitter-dart.txt")
    return {abi: f"native/{abi}/libtree-sitter-dart.so" for abi in ABIS}


def _textmate(spec, folder):
    """Kopiert die App-Grammatik mit eigenem Scope `<scope>.suite` (Selbstbezüge werden mit umbenannt)."""
    src = json.loads((ASSETS / "textmate" / spec["grammar"]).read_text(encoding="utf-8"))
    scope, own = spec["scope"], spec["scope"] + ".suite"

    def rename(node):
        if isinstance(node, dict):
            return {k: (own if k == "include" and v == scope else rename(v)) for k, v in node.items()}
        if isinstance(node, list):
            return [rename(v) for v in node]
        return node

    grammar = rename(src)
    grammar["scopeName"] = own
    path = folder / "textmate" / f"{spec['lang']}.tmLanguage.json"
    pluginkit.dump_json(path, grammar)
    return own, path.relative_to(folder).as_posix()


NOTICE = """Drittsoftware in diesem Plugin

* Tree-sitter-Grammatik ({lang}): {grammar_src} – MIT-Lizenz.
{native_note}
* TextMate-Grammatik: aus CodeForge Mobile (feature/editor/src/main/assets/textmate), Lizenz der jeweiligen Grammatik.
* Sprachserver und Formatierer werden nicht mitgeliefert; die App lädt sie nach Bestätigung (contributes.requires).
"""
GRAMMAR_SRC = {
    "kotlin": "https://github.com/fwcd/tree-sitter-kotlin", "java": "https://github.com/tree-sitter/tree-sitter-java",
    "json": "https://github.com/tree-sitter/tree-sitter-json", "xml": "https://github.com/tree-sitter-grammars/tree-sitter-xml",
    "dart": "https://github.com/UserNobody14/tree-sitter-dart",
}


def build(spec, out):
    pid = f"com.codeforge.plugin.{spec['lang']}-suite"
    folder = HERE / "build" / "src" / pid
    shutil.rmtree(folder, ignore_errors=True)
    (folder / "licenses").mkdir(parents=True)
    lang = spec["lang"]

    if spec["ts"] == "aar":
        libs = _treesitter_from_aar(lang, folder)
        qdir = folder / "queries"
        qdir.mkdir(parents=True, exist_ok=True)
        for q in spec["queries"]:
            shutil.copy2(ASSETS / "treesitter" / lang / f"{q}.scm", qdir / f"{q}.scm")
        native_note = (f"* Native Bibliothek libtree-sitter-{lang}.so: android-tree-sitter {TS_VERSION} "
                       "(https://github.com/AndroidIDEOfficial/android-tree-sitter), LGPL-2.1; unverändert aus dem "
                       "Maven-Paket com.itsaky.androidide.treesitter:tree-sitter-" + lang + ".")
    else:
        libs = _treesitter_dart(folder)
        native_note = ("* Native Bibliothek libtree-sitter-dart.so: aus tree-sitter-dart gebaut "
                       "(tool-plugins/suites/build_treesitter_dart.sh, ABI-Version 14, Android-NDK).")
    (folder / "licenses" / "NOTICE.md").write_text(
        NOTICE.format(lang=lang, grammar_src=GRAMMAR_SRC[lang], native_note=native_note), encoding="utf-8")

    scope, grammar_path = _textmate(spec, folder)
    (folder / "snippets").mkdir()
    shutil.copy2(HERE / "snippets" / f"{lang}.json", folder / "snippets" / f"{lang}.json")

    ts = {"languageId": lang, "name": lang, "extensions": spec["extensions"], "libraries": libs,
          "highlights": "queries/highlights.scm"}
    if "locals" in spec["queries"]:
        ts["locals"] = "queries/locals.scm"
    contributes = {
        "lspServers": [spec["lsp"]],
        "treeSitterGrammars": [ts],
        "grammars": [{"languageId": lang, "scopeName": scope, "path": grammar_path, "extensions": spec["extensions"]}],
        "snippets": [{"languageId": lang, "path": f"snippets/{lang}.json"}],
        "formatters": [spec["formatter"]],
        "commands": spec["commands"],
        "settings": {"title": spec["name"].replace(" Suite", ""), "group": "languages", "icon": "code",
                     "order": ORDER[lang],
                     "items": spec["settings"]},
        "requires": _dedupe(spec["requires"]),
    }
    m = pluginkit.manifest(pid, spec["name"], spec["description"], contributes, version=VERSION, api_version=6,
                           permissions=spec["permissions"], categories=spec["categories"], tags=spec["tags"])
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
