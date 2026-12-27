#!/usr/bin/env python3
"""Baut die Rechtschreib-Sprachserver als Plugins mit eingebautem Programm (nach VS-Code-Extensions von Open VSX):

* com.codeforge.plugin.typos.lsp  – typos-lsp (tekumara/typos-lsp, MIT): bekannte Tippfehler in Code, Kommentaren und
  Bezeichnern, sprachunabhängig, mit Schnellkorrektur; Konfiguration über typos.toml/_typos.toml im Projekt.
* com.codeforge.plugin.harper.lsp – harper-ls (Automattic/harper, Apache-2.0): Grammatik und Rechtschreibung für
  englische Texte (Markdown, Klartext, Commit-Nachrichten), komplett offline.

Die Programme werden mit build_rust_crate.sh für Android (arm64-v8a, armeabi-v7a) gebaut und im Plugin unter
bin/<abi>/ abgelegt (Cache: plugins/tools/suites/.cache/crate-<crate>-<version>).

Aufruf: python3 plugins/tools/suites/build_spell.py [ausgabeordner]   (Standard: plugins/tools/suites/build/zips)
Braucht: Rust (rustup), Android-NDK, Netz (crates.io).
"""
import shutil
import subprocess
import sys
from pathlib import Path

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE.parents[2] / "scripts"))
import pluginkit  # noqa: E402

CACHE = HERE / ".cache"
# Nur Telefone (ARM): die Wörterbücher machen die Programme groß (harper-ls ~65 MB, typos-lsp ~18 MB je ABI).
ABIS = ["arm64-v8a", "armeabi-v7a"]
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

# Sprach-IDs des Editors, in denen typos-lsp mitläuft (neben dem eigentlichen Sprachserver).
CODE_LANGUAGES = ["kotlin", "java", "xml", "groovy", "gradle", "markdown", "plaintext", "python", "javascript",
                  "typescript", "go", "rust", "c", "cpp", "shellscript", "yaml", "toml", "json", "html", "css", "dart",
                  "lua", "php", "sql", "proto", "properties", "gitcommit"]

PLUGINS = [
    {
        "id": "com.codeforge.plugin.typos.lsp", "name": "typos (Rechtschreibung im Code)", "version": "1.0.1",
        "crate": ("typos-lsp", "0.1.59", "typos-lsp"),
        "server": {"id": "typos-lsp", "label": "typos-lsp", "languages": CODE_LANGUAGES,
                   "command": ["/system/bin/sh", "${pluginDir}/bin/run.sh", "typos-lsp"]},
        "license": ("tekumara/typos-lsp", "https://github.com/tekumara/typos-lsp", "MIT-Lizenz", ["LICENSE"]),
        "description": "Nach der VS-Code-Extension typos (tekumara.typos-vscode, MIT): findet bekannte Tippfehler in "
                       "Code, Kommentaren, Strings und Bezeichnern (getMesage, recieve, occured …) mit Schnellkorrektur – "
                       "sprachunabhängig und mit wenig Fehlalarmen, läuft neben dem Sprachserver der Datei. Ausnahmen "
                       "und Wörter über typos.toml im Projekt. Programm (Rust) im Plugin für ARM-Geräte (arm64-v8a, "
                       "armeabi-v7a) enthalten, ohne Netz.",
        "tags": ["spelling", "typos", "spellcheck", "lsp", "quality"], "categories": ["tools/quality", "languages/text"],
    },
    {
        "id": "com.codeforge.plugin.harper.lsp", "name": "Harper (Englisch: Grammatik und Rechtschreibung)",
        "version": "1.0.1",
        "crate": ("harper-ls", "3.2.0", "harper-ls"),
        "server": {"id": "harper-ls", "label": "Harper", "languages": ["markdown", "plaintext", "gitcommit"],
                   "command": ["/system/bin/sh", "${pluginDir}/bin/run.sh", "harper-ls", "--stdio"]},
        "license": ("Automattic/harper", "https://github.com/Automattic/harper", "Apache-2.0", ["LICENSE"]),
        "description": "Nach der VS-Code-Extension Harper (elijah-potter.harper, Apache-2.0): schnelle Grammatik- und "
                       "Rechtschreibprüfung für englische Texte in Markdown, Klartext und Commit-Nachrichten – mit "
                       "Korrekturvorschlägen, komplett offline (keine Daten verlassen das Gerät). Nur Englisch. "
                       "Programm (Rust) im Plugin für ARM-Geräte (arm64-v8a, armeabi-v7a) enthalten.",
        "tags": ["grammar", "spelling", "english", "markdown", "lsp", "harper"],
        "categories": ["tools/quality", "languages/text"],
    },
]


def built_dir(crate, version, exe):
    out = CACHE / f"crate-{crate}-{version}"
    if not all((out / abi / exe).is_file() for abi in ABIS):
        env = dict(__import__("os").environ, ABIS=" ".join(ABIS))
        subprocess.run(["bash", str(HERE / "build_rust_crate.sh"), crate, version, exe, str(out)], check=True, env=env)
    return out


def license_text(crate, version, names):
    """Lizenztext aus den crates.io-Quellen im Cargo-Register."""
    for src in sorted((Path.home() / ".cargo" / "registry" / "src").glob(f"*/{crate}-{version}")):
        for name in names + ["LICENSE-MIT", "LICENSE-APACHE", "LICENSE.md"]:
            if (src / name).is_file():
                return (src / name).read_text(encoding="utf-8", errors="replace")
    return None


def build(spec, out):
    pid = spec["id"]
    folder = HERE / "build" / "src" / pid
    shutil.rmtree(folder, ignore_errors=True)
    crate, version, exe = spec["crate"]
    built = built_dir(crate, version, exe)
    for abi in ABIS:
        (folder / "bin" / abi).mkdir(parents=True, exist_ok=True)
        shutil.copy2(built / abi / exe, folder / "bin" / abi / exe)
    (folder / "bin" / "run.sh").write_text(RUN_SH, encoding="utf-8")
    repo, url, lic, names = spec["license"]
    (folder / "licenses").mkdir(parents=True)
    text = license_text(crate, version, names)
    if text:
        (folder / "licenses" / f"{crate}.txt").write_text(text, encoding="utf-8")
    (folder / "licenses" / "NOTICE.md").write_text(
        f"Drittsoftware in diesem Plugin\n\n* {exe} {version}: {repo} ({url}) – {lic}; für Android (API 24, "
        "arm64-v8a, armeabi-v7a) gebaut mit plugins/tools/suites/build_rust_crate.sh (cargo install --locked).\n",
        encoding="utf-8")
    m = pluginkit.manifest(pid, spec["name"], spec["description"], {"lspServers": [spec["server"]]},
                           version=spec["version"], api_version=6, permissions=["native", "shell"],
                           categories=spec["categories"], tags=spec["tags"])
    # Store-Installation mit eingebautem Programm erlaubt erst FirstPartySuitePolicy der App 3.14.1.
    m["minHostVersion"] = "3.14.1"
    pluginkit.dump_json(folder / "plugin.json", m)
    # Manifest ohne Binärdateien im Repo, damit Tests es gegen den Parser prüfen können.
    pluginkit.dump_json(HERE / "manifests-lsp" / f"{pid}.json", m)
    return pluginkit.pack(folder, out / f"{pid}.zip", "plugins/tools/suites/build_spell.py", source=HERE)


def main(out):
    out.mkdir(parents=True, exist_ok=True)
    for spec in PLUGINS:
        build(spec, out)


if __name__ == "__main__":
    main(Path(sys.argv[1]).resolve() if len(sys.argv) > 1 else HERE / "build" / "zips")
