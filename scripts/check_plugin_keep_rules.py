#!/usr/bin/env python3
"""Prüft, dass jedes Paket, das mitgelieferte Code-Plugins aus der App importieren, von den Consumer-R8-Regeln
erhalten wird. Sonst laden die Plugins nur im Release-Build nicht (NoClassDefFoundError, z. B. ui3-kit in 3.15.0).

Aufruf: python3 scripts/check_plugin_keep_rules.py   (Exit 1 bei fehlender Regel)
"""
import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
RULES = [ROOT / "libs/plugin-api/consumer-rules.pro", ROOT / "libs/plugin-ui-api/consumer-rules.pro"]
# Plattform (im Android-Framework) und eigene Pakete der Plugins brauchen keine Regel.
PLATFORM = ("android.", "java.", "javax.", "org.json.", "org.w3c.", "org.xml.", "dalvik.")
OWN = "com.codeforge.plugin."
IMPORT = re.compile(r"^import\s+([\w.]+)", re.M)
# Bibliotheken, die ein Plugin selbst mitbringt (Gradle-Konfiguration pluginLib → libs/runtime.jar), lädt der
# Plugin-Classloader – dafür braucht die App keine Regel. Paketpräfixe je Maven-Gruppe:
BUNDLED_PACKAGES = {
    "org.benf": ("org.benf.cfr.",),
    "io.github.skylot": ("jadx.",),
}
PLUGIN_LIB = re.compile(r'"pluginLib"\(\s*libs\.([\w.]+)\s*\)|"pluginLib"\(\s*"([^":]+):')


def bundled_prefixes(plugin_dir):
    """Paketpräfixe der pluginLib-Abhängigkeiten eines Plugins (über die Maven-Gruppe)."""
    build = plugin_dir / "build.gradle.kts"
    if not build.is_file():
        return ()
    catalog = (ROOT / "gradle/libs.versions.toml").read_text()
    out = []
    for alias, group in PLUGIN_LIB.findall(build.read_text()):
        if alias:
            key = alias.replace(".", "-")
            m = re.search(r"^" + re.escape(key) + r'\s*=\s*\{[^}]*group\s*=\s*"([^"]+)"', catalog, re.M)
            group = m.group(1) if m else ""
        out.extend(BUNDLED_PACKAGES.get(group, ()))
    return tuple(out)


def kept_prefixes():
    out = []
    for f in RULES:
        for m in re.finditer(r"^-keep\s+(?:class|interface|enum)\s+([\w.*]+)", f.read_text(), re.M):
            pat = m.group(1)
            if pat.endswith(".**"):
                out.append(pat[:-2])          # Paket samt Unterpaketen
            elif pat.endswith("**"):
                out.append(pat[:-2])          # z. B. ...Icons** (Klassenpräfix)
            else:
                out.append(pat)
    return out


def main():
    kept = kept_prefixes()
    missing = {}
    for kt in sorted((ROOT / "plugins/code").glob("*/src/main/**/*.kt")):
        plugin_dir = kt.relative_to(ROOT / "plugins/code").parts[0]
        bundled = bundled_prefixes(ROOT / "plugins/code" / plugin_dir)
        for imp in IMPORT.findall(kt.read_text()):
            if imp.startswith(PLATFORM) or imp.startswith(OWN) or (bundled and imp.startswith(bundled)):
                continue
            if not any(imp.startswith(k) for k in kept):
                missing.setdefault(imp, kt.relative_to(ROOT))
    if missing:
        print("Ohne Consumer-R8-Regel (lädt im Release-Build nicht):")
        for imp, where in sorted(missing.items()):
            print(f"  {imp}  ({where})")
        return 1
    print("Keep-Regeln decken alle Plugin-Importe ab.")
    return 0


if __name__ == "__main__":
    sys.exit(main())
