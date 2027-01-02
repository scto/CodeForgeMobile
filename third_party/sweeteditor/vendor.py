#!/usr/bin/env python3
"""Übernimmt SweetEditorCompose (lumkit/SweetEditorCompose, AGPL-3.0) als Android-Modul :libs:sweeteditor.

Aufruf: python3 third_party/sweeteditor/vendor.py <sweet-checkout> <aar-ordner>

- Kotlin-Quellen aus commonMain + jniMain + androidMain von `editor` und `highlight` werden zu einem Android-Quellbaum
  zusammengeführt: `expect`-Deklarationen fallen weg, `actual` wird entfernt (kein KMP, Kotlin 2.2 der App).
- Native Bibliotheken (arm64-v8a, x86_64) kommen aus den Maven-AARs `sweeteditor-compose-android-jni` und
  `sweetline-compose-android-jni` (0.1.7), die Syntaxen aus `highlight/src/commonMain/composeResources`.
- Danach wird `patches/*.patch` angewendet (Anpassungen für Kotlin 2.2 und Android-Assets statt Compose-Resources).
"""
import re, shutil, subprocess, sys, zipfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
MODULE = ROOT / "libs" / "sweeteditor"
DECL = r"(?:fun|object|class|val|var|interface|typealias|enum class|annotation class|data class|sealed class|abstract class|open class|value class)"
EXPECT_START = re.compile(r"^\s*(?:@[\w.]+(?:\([^)]*\))?\s*)*(?:(?:public|internal|private|protected|inline|suspend|operator|infix|@Composable)\s+)*expect\s+(?:(?:suspend|inline|operator|infix)\s+)*" + DECL + r"\b")
ACTUAL = re.compile(r"\bactual\s+(?=(?:" + r"fun|val|var|object|class|typealias|constructor|interface|enum|data|value|inline|internal|private|public|protected|operator|override|suspend|companion|sealed|abstract|open|external|const|annotation|infix|lateinit|@" + r"))")


def strip_expect(text: str) -> str:
    lines = text.split("\n")
    out, i = [], 0
    while i < len(lines):
        line = lines[i]
        if EXPECT_START.match(line):
            # Deklaration samt Klammern überspringen (Signatur über mehrere Zeilen, Rumpf bei object/class).
            depth_p = depth_b = 0
            while True:
                l = lines[i]
                depth_p += l.count("(") - l.count(")")
                depth_b += l.count("{") - l.count("}")
                i += 1
                nxt = lines[i].strip() if i < len(lines) else ""
                if depth_p <= 0 and depth_b <= 0 and not l.rstrip().endswith((",", "(", ":", "=")) and not nxt.startswith((")", ":", "where")):
                    break
                if i >= len(lines):
                    break
            # vorangestellte Annotationen/KDoc der expect-Deklaration entfernen
            while out and (out[-1].strip().startswith("@") or out[-1].strip() in ("*/",) or out[-1].strip().startswith("*") or out[-1].strip().startswith("/**")):
                if out[-1].strip().startswith("/**"):
                    out.pop()
                    break
                out.pop()
            continue
        out.append(line)
        i += 1
    return "\n".join(out)


def copy_sources(src: Path, module: str, dest: Path) -> int:
    n = 0
    for sset in ("commonMain", "jniMain", "androidMain"):
        base = src / module / "src" / sset / "kotlin"
        if not base.is_dir():
            continue
        for f in base.rglob("*.kt"):
            rel = f.relative_to(base)
            text = f.read_text(encoding="utf-8")
            text = strip_expect(text) if sset == "commonMain" else ACTUAL.sub("", text)
            if sset != "commonMain":
                text = strip_expect(text)
            target = dest / rel
            if target.exists():
                target = target.with_name(target.stem + "." + sset + ".kt")
            target.parent.mkdir(parents=True, exist_ok=True)
            target.write_text(text, encoding="utf-8")
            n += 1
    return n


def main():
    src, aars = Path(sys.argv[1]), Path(sys.argv[2])
    kotlin = MODULE / "src/main/kotlin"
    if kotlin.exists():
        shutil.rmtree(kotlin)
    n = copy_sources(src, "editor", kotlin) + copy_sources(src, "highlight", kotlin)
    jni = MODULE / "src/main/jniLibs"
    if jni.exists():
        shutil.rmtree(jni)
    for aar in ("sweeteditor-compose-android-jni-0.1.7.aar", "sweetline-compose-android-jni-0.1.7.aar"):
        with zipfile.ZipFile(aars / aar) as z:
            for name in z.namelist():
                if name.startswith("jni/") and name.endswith(".so"):
                    out = jni / name.removeprefix("jni/")
                    out.parent.mkdir(parents=True, exist_ok=True)
                    out.write_bytes(z.read(name))
    syn = src / "highlight/src/commonMain/composeResources/files/syntaxes"
    assets = MODULE / "src/main/assets/sweeteditor/syntaxes"
    if assets.exists():
        shutil.rmtree(assets)
    shutil.copytree(syn, assets)
    for p in sorted((Path(__file__).parent / "patches").glob("*.patch")):
        subprocess.run(["git", "apply", "--directory=libs/sweeteditor", str(p)], cwd=ROOT, check=True)
    commit = subprocess.run(["git", "rev-parse", "HEAD"], cwd=src, capture_output=True, text=True).stdout.strip()
    (Path(__file__).parent / "UPSTREAM_COMMIT").write_text(commit + "\n")
    print(f"{n} Kotlin-Dateien, Commit {commit[:8]}")


if __name__ == "__main__":
    main()
