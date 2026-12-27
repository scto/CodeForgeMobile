#!/usr/bin/env python3
"""JetBrains Kotlin LSP (github.com/Kotlin/kotlin-lsp) als dritter Sprachserver der Kotlin Suite.

Das offizielle Archiv für Linux-arm64 bringt eine JetBrains Runtime 25 (glibc) und native Bibliotheken für glibc mit
(RocksDB, JNA, Dateibeobachter, pty4j). Der eigene Starter des Archivs (bin/intellij-server) ist ein glibc-Programm.
Auf Android startet die Suite deshalb `jbr/bin/java` direkt über den glibc-Lader der Linux-Laufzeit `preview-glibc`
(codeforge-env; glibc 2.44, libstdc++, zlib) – mit denselben JVM-Optionen, demselben Klassenpfad und derselben
Hauptklasse wie der Starter (aus product-info.json, gespeichert in kotlin-lsp/launch-aarch64.json).

Kindprozesse (Gradle-Import) startet die JVM mit `launchMechanism=FORK`: Der Standardweg über `jspawnhelper` der JBR ist
ein glibc-Programm und liefe auf Android nicht. Die mitgelieferte EULA-Prüfung entfällt: Das Standalone-Archiv enthält
keine EULA.txt (`--show-eula` meldet „EULA.txt is missing“), der Server startet ohne `--eula`.

Aufruf zum Testen: python3 kotlin_lsp.py [launch.json] > kotlin-lsp.sh
"""
import json
import sys
from pathlib import Path

HERE = Path(__file__).resolve().parent

VERSION = "271.3588.0"
URL = f"https://download.jetbrains.com/language-server/kotlin-server/{VERSION}/kotlin-server-{VERSION}-aarch64.tar.gz"
SHA256 = "a31835754904fb6286a974bb415edbde971a19fb81646fd431601f57cf33ff52"
DEPS_NAME = "kotlin-lsp-jb"
# Einziger erlaubter Starter in Sprach-Suiten (FirstPartySuitePolicy).
SCRIPT = "bin/run.sh"
# Erste App-Version, die download.jetbrains.com zulässt und preview-glibc mit zlib einrichtet.
MIN_HOST = "3.15.11"


def _sh_quote(arg):
    return "'" + arg.replace("'", "'\\''") + "'"


def _jvm_arg(arg):
    """Argument für die Shell: `$IDE_HOME` wird zum Server-Ordner `$H`, alles andere bleibt wörtlich."""
    parts = arg.split("$IDE_HOME")
    return '"$H"'.join(_sh_quote(p) if p else "" for p in parts) or "''"


def launcher(launch, vmoptions):
    """Start-Skript: Argument 1 = Ordner des entpackten Servers, weitere Argumente gehen an den Server."""
    cp = ":".join(f"$H/lib/{jar}" for jar in launch["bootClassPathJarNames"])
    opts = [o.strip() for o in vmoptions.splitlines() if o.strip() and not o.startswith("#")]
    args = " \\\n  ".join(_jvm_arg(a) for a in opts + launch["additionalJvmArguments"])
    stdio = launch.get("stdioRedirectArg") or "--stdio"
    return f"""#!/system/bin/sh
# CodeForge: JetBrains Kotlin LSP {launch["buildNumber"]} über den glibc-Lader (erzeugt von plugins/tools/suites/kotlin_lsp.py).
# Ausgaben auf stdout sind dem LSP-Protokoll vorbehalten; Meldungen gehen nach stderr.
H="$1"; shift
P="${{PREFIX:-/data/data/com.codeforge.app/files/usr}}"
G="$P/opt/preview-glibc/glibc/lib"
if [ ! -e "$G/libz.so.1" ] || [ ! -e "$G/ld-linux-aarch64.so.1" ]; then
  echo "kotlin-lsp: richte die Linux-Laufzeit ein (codeforge-env install preview-glibc, ca. 85 MB) …" >&2
  # Der Sprachserver startet ohne Terminal-PATH: codeforge-env über den vollen Pfad aufrufen.
  E="$P/bin/codeforge-env"; [ -x "$E" ] || E=codeforge-env
  PATH="$P/bin:$PATH" "$E" install preview-glibc 1>&2 </dev/null
  [ -e "$G/libz.so.1" ] || {{ echo "kotlin-lsp: Linux-Laufzeit fehlt – im Terminal: codeforge-env install preview-glibc" >&2; exit 1; }}
fi
[ -x "$H/jbr/bin/java" ] || {{ echo "kotlin-lsp: Server fehlt unter $H" >&2; exit 1; }}
unset LD_PRELOAD LD_LIBRARY_PATH
T="${{TMPDIR:-$HOME/.cache/tmp}}"; mkdir -p "$T" 2>/dev/null
exec "$G/ld-linux-aarch64.so.1" --library-path "$G:$H/jbr/lib:$H/jbr/lib/server" --argv0 "$H/jbr/bin/java" "$H/jbr/bin/java" \\
  {args} \\
  -Duser.home="$HOME" -Djava.io.tmpdir="$T" -Djdk.lang.Process.launchMechanism=FORK $KOTLIN_LSP_OPTS \\
  -cp "{cp}" \\
  {launch["mainClass"]} {stdio} "$@"
"""


def build_launcher(launch_file=HERE / "kotlin-lsp" / "launch-aarch64.json"):
    launch = json.loads(Path(launch_file).read_text(encoding="utf-8"))
    vmoptions = (HERE / "kotlin-lsp" / "vmoptions.txt").read_text(encoding="utf-8")
    return launcher(launch, vmoptions)


def lsp_server():
    """Eintrag für contributes.lspServers (ohne whenSetting)."""
    return {"id": "kotlin-lsp", "label": "Kotlin LSP (JetBrains)", "languages": ["kotlin"],
            "command": ["/system/bin/sh", "${pluginDir}/" + SCRIPT, "${deps}/" + DEPS_NAME],
            # JAVA_HOME: Gradle-Import startet Gradle mit dem JDK von Termux (wie App-Builds), nicht mit der glibc-JBR.
            "env": {"KOTLIN_LSP_OPTS": "${jvmArgs}", "JAVA_HOME": "${home}/../usr/lib/jvm/java-21-openjdk"}}


def requires():
    """Download des offiziellen Archivs (nur arm64; etwa 375 MB, entpackt etwa 1,2 GB)."""
    return [{"manager": "download", "name": DEPS_NAME, "url": URL, "sha256": SHA256, "archive": "tar.gz",
             "check": "jbr/bin/java", "arch": "aarch64", "stripTopDir": True}]


if __name__ == "__main__":
    sys.stdout.write(build_launcher(*sys.argv[1:2]))
