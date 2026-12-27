#!/usr/bin/env python3
"""Baut Werkzeug-Plugins mit eingebautem Programm (Go, für Android gebaut), nach VS-Code-Extensions von Open VSX:

* com.codeforge.plugin.actionlint.tool – actionlint (rhysd/actionlint, MIT): prüft GitHub-Actions-Workflows
  (.github/workflows/*.yml) auf Syntax, Ausdrücke `${{ }}`, Eingaben/Ausgaben von Actions, Matrix, Cron, Rechte und
  – falls installiert – Shell-Skripte in `run:` mit ShellCheck.

Die Programme entstehen mit `go build` aus dem Go-Modul (Proxy proxy.golang.org) für arm64-v8a (android/arm64), armeabi-v7a
und x86_64 (android/arm, android/amd64 über den Clang des Android-NDK) und liegen im Plugin unter bin/<abi>/
(Cache: plugins/tools/suites/.cache/go-<name>-<version>). Store-Installation erlaubt FirstPartySuitePolicy (App ≥ 3.14.1).

Aufruf: python3 plugins/tools/suites/build_bintools.py [ausgabeordner]   (Standard: plugins/tools/suites/build/zips)
Braucht: Go ≥ 1.24 (lädt bei Bedarf die passende Toolchain), Android-NDK, Netz.
"""
import json
import os
import shutil
import subprocess
import sys
import tempfile
from pathlib import Path

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE.parents[2] / "scripts"))
import pluginkit  # noqa: E402

CACHE = HERE / ".cache"
NDK_API = 24
# (ABI, GOARCH, Clang-Präfix des NDK oder None = ohne cgo)
TARGETS = [("arm64-v8a", "arm64", None), ("armeabi-v7a", "arm", "armv7a-linux-androideabi"),
           ("x86_64", "amd64", "x86_64-linux-android")]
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


def _tool(tid, label, desc, args, timeout=300):
    cmd = ["/system/bin/sh", "${pluginDir}/bin/run.sh", *args]
    return {"id": tid, "label": label, "description": desc, "command": cmd, "timeoutSeconds": timeout}


PLUGINS = [
    {
        "id": "com.codeforge.plugin.actionlint.tool", "name": "actionlint (GitHub-Actions-Workflows prüfen)",
        "version": "1.0.0", "minHost": "3.14.1",
        "module": ("github.com/rhysd/actionlint", "1.7.12", "./cmd/actionlint", "actionlint",
                   "-X github.com/rhysd/actionlint.version=1.7.12"),
        "license": ("rhysd/actionlint", "https://github.com/rhysd/actionlint", "MIT-Lizenz", "LICENSE.txt"),
        "tools": [
            _tool("check", "actionlint: Workflows prüfen",
                  "Alle Workflows unter .github/workflows prüfen (mit ShellCheck, falls installiert)",
                  ["actionlint", "-no-color"]),
            _tool("check-no-shell", "actionlint: ohne ShellCheck",
                  "Workflows prüfen, Shell-Skripte in run: nicht mit ShellCheck untersuchen",
                  ["actionlint", "-no-color", "-shellcheck="]),
            _tool("version", "actionlint: Version", "Version und Build-Angaben zeigen", ["actionlint", "-version"], 30),
        ],
        "description": "Nach der VS-Code-Extension actionlint (arahata.linter-actionlint, MIT): prüft die GitHub-Actions-"
                       "Workflows des Projekts – Syntax, Ausdrücke ${{ }}, Kontexte und Typen, Eingaben und Ausgaben "
                       "bekannter Actions, needs, Matrix, Cron-Zeilen, permissions und Runner-Labels; Shell-Skripte in "
                       "run: zusätzlich mit ShellCheck, wenn das Paket installiert ist. Meldungen als Datei:Zeile:Spalte "
                       "im Build-Panel. Programm (Go) für arm64-v8a, armeabi-v7a und x86_64 im Plugin, ohne Netz. "
                       "Passt zum Plugin GitHub Actions.",
        "tags": ["github-actions", "workflow", "ci", "yaml", "lint", "actionlint"],
        "categories": ["tools/quality", "tools/ci"],
    },
]


def _ndk_bin():
    roots = [os.environ.get("ANDROID_NDK_HOME"), *sorted(Path(os.environ.get("ANDROID_HOME", "/opt/android-sdk"),
                                                               "ndk").glob("*"), reverse=True)]
    for root in filter(None, roots):
        b = Path(root) / "toolchains" / "llvm" / "prebuilt" / "linux-x86_64" / "bin"
        if b.is_dir():
            return b
    raise SystemExit("Android-NDK nicht gefunden (ANDROID_NDK_HOME setzen)")


def _module_dir(module, version):
    env = dict(os.environ, GOFLAGS="-mod=mod")
    out = subprocess.run(["go", "mod", "download", "-json", f"{module}@v{version}"], check=True, capture_output=True,
                         text=True, env=env, cwd=tempfile.gettempdir()).stdout
    return Path(json.loads(out)["Dir"])


def built_dir(module, version, pkg, exe, ldflags):
    out = CACHE / f"go-{exe}-{version}"
    if all((out / abi / exe).is_file() for abi, _, _ in TARGETS):
        return out
    src = Path(tempfile.mkdtemp(prefix=f"go-{exe}-"))
    shutil.copytree(_module_dir(module, version), src, dirs_exist_ok=True)
    ndk = _ndk_bin()
    for abi, goarch, cc in TARGETS:
        env = dict(os.environ, GOOS="android", GOARCH=goarch, GOARM="7", CGO_ENABLED="1" if cc else "0")
        if cc:
            env["CC"] = str(ndk / f"{cc}{NDK_API}-clang")
        (out / abi).mkdir(parents=True, exist_ok=True)
        subprocess.run(["go", "build", "-trimpath", "-ldflags", f"-s -w {ldflags}", "-o", str(out / abi / exe), pkg],
                       check=True, cwd=src, env=env)
    shutil.copy2(src / "LICENSE.txt" if (src / "LICENSE.txt").is_file() else src / "LICENSE", out / "LICENSE")
    shutil.rmtree(src, ignore_errors=True)
    return out


def build(spec, out):
    pid = spec["id"]
    folder = HERE / "build" / "src" / pid
    shutil.rmtree(folder, ignore_errors=True)
    module, version, pkg, exe, ldflags = spec["module"]
    built = built_dir(module, version, pkg, exe, ldflags)
    for abi, _, _ in TARGETS:
        (folder / "bin" / abi).mkdir(parents=True, exist_ok=True)
        shutil.copy2(built / abi / exe, folder / "bin" / abi / exe)
    (folder / "bin" / "run.sh").write_text(RUN_SH, encoding="utf-8")
    repo, url, lic, _ = spec["license"]
    (folder / "licenses").mkdir(parents=True)
    shutil.copy2(built / "LICENSE", folder / "licenses" / f"{exe}.txt")
    (folder / "licenses" / "NOTICE.md").write_text(
        f"Drittsoftware in diesem Plugin\n\n* {exe} {version}: {repo} ({url}) – {lic}; für Android (API {NDK_API}, "
        "arm64-v8a, armeabi-v7a, x86_64) gebaut mit plugins/tools/suites/build_bintools.py (go build).\n",
        encoding="utf-8")
    m = pluginkit.manifest(pid, spec["name"], spec["description"], {"tools": spec["tools"]},
                           version=spec["version"], api_version=6, permissions=["native", "shell"],
                           categories=spec["categories"], tags=spec["tags"])
    m["minHostVersion"] = spec["minHost"]
    pluginkit.dump_json(folder / "plugin.json", m)
    # Manifest ohne Binärdateien im Repo, damit Tests es gegen den Parser prüfen können.
    pluginkit.dump_json(HERE / "manifests-lsp" / f"{pid}.json", m)
    return pluginkit.pack(folder, out / f"{pid}.zip", "plugins/tools/suites/build_bintools.py", source=HERE)


def main():
    out = Path(sys.argv[1]) if len(sys.argv) > 1 else HERE / "build" / "zips"
    out.mkdir(parents=True, exist_ok=True)
    for spec in PLUGINS:
        print(spec["id"], build(spec, out), flush=True)


if __name__ == "__main__":
    main()
