#!/usr/bin/env python3
"""Migration eines Jetpack-Compose-Projekts (Android) nach Compose Multiplatform.

Eingabe: '<modus> [app-modul] [shared-modul] [ziele]'
  modus         check (Standard, nur Bericht) oder apply (Dateien ändern)
  app-modul     Gradle-Pfad des Android-App-Moduls, Standard: das Modul mit com.android.application und Compose
  shared-modul  Name des neuen KMP-Moduls, Standard: shared
  ziele         Komma-Liste aus android, jvm, ios, wasm (Standard: android,jvm)

Vorgehen (Struktur nach AGP 9: KMP und com.android.application dürfen nicht im selben Modul stehen, daher bleibt die
App ein Android-Modul und der geteilte Code wandert in ein neues Modul mit com.android.kotlin.multiplatform.library):
  1. Kotlin-Dateien des App-Moduls einordnen: portabel, wenn alle Importe in commonMain verfügbar sind (Compose
     runtime/foundation/ui/material3/animation, Lifecycle-ViewModel, Navigation-Compose, Kotlin/kotlinx, Coil 3,
     Ktor, Koin …), kein Android-API (android.*, Context, LocalContext, AndroidView, Hilt, Room, Retrofit, java.* …)
     genutzt wird und R nur in stringResource/painterResource/pluralStringResource/stringArrayResource vorkommt.
  2. Abhängigkeiten im Projekt auflösen: Eine Datei bleibt in der App, wenn sie Symbole einer nicht portablen Datei
     benutzt (Fixpunkt über Paket, Importe und Bezeichner).
  3. apply: Modul <shared> anlegen (build.gradle.kts, Version Catalog, Wurzel-Plugins, settings), portable Dateien nach
     <shared>/src/commonMain/kotlin verschieben (Paket bleibt), R.* -> Res.* mit org.jetbrains.compose.resources.*,
     strings.xml/plurals/string-arrays und Drawables (Vektor-XML, PNG, JPG, WebP) nach composeResources kopieren,
     `internal` an Deklarationen entfernen, die die App weiter benutzt, App-Modul bekommt implementation(project(…)).
Nur gemeldet: Dateien, die in der App bleiben (mit Grund), Hilt/Room/Retrofit/Gson-Ersatz (Koin, Room-KMP, Ktor,
kotlinx.serialization), java.time/java.io, BuildConfig, @Preview, Strings mit Android-Escapes.
Quellen: developer.android.com/kotlin/multiplatform/plugin, kotlinlang.org/docs/multiplatform (AGP-9-Migration,
Compose-Multiplatform-Ressourcen).
"""
import os
import re
import shutil
import sys

from common import args, walk, read, write, rel

CMP_VERSION = "1.13.0"
CMP_MATERIAL3 = "1.13.0"
CMP_LIFECYCLE = "2.11.0"
CMP_NAVIGATION = "2.10.0"
CMP_ICONS = "1.7.3"
MIN_AGP = (8, 12, 0)          # ab hier heißt der Block kotlin { android { } }
MIN_KOTLIN = (2, 2, 20)
TARGETS = ("android", "jvm", "ios", "wasm")

# Importe, die es in commonMain gibt (Präfix). Reihenfolge egal; ANDROID_ONLY hat Vorrang.
COMMON_PREFIXES = (
    "kotlin.", "kotlinx.coroutines.", "kotlinx.serialization.", "kotlinx.datetime.", "kotlinx.collections.immutable.",
    "kotlinx.atomicfu.", "kotlinx.io.",
    "androidx.compose.runtime.", "androidx.compose.foundation.", "androidx.compose.ui.", "androidx.compose.animation.",
    "androidx.compose.material3.", "androidx.compose.material.", "androidx.lifecycle.", "androidx.navigation.",
    "androidx.collection.", "androidx.annotation.", "androidx.savedstate.",
    "org.jetbrains.compose.", "coil3.", "io.ktor.", "org.koin.", "co.touchlab.kermit.", "app.cash.sqldelight.",
)
# Davon nicht in commonMain (Präfix oder genauer Name).
ANDROID_ONLY = (
    "androidx.compose.ui.platform.LocalContext", "androidx.compose.ui.platform.LocalView",
    "androidx.compose.ui.platform.LocalConfiguration", "androidx.compose.ui.platform.LocalLifecycleOwner",
    "androidx.compose.ui.platform.ComposeView", "androidx.compose.ui.viewinterop.", "androidx.compose.ui.tooling.",
    "androidx.compose.ui.graphics.asAndroid", "androidx.compose.ui.graphics.asImageBitmap",
    "androidx.compose.ui.graphics.nativeCanvas", "androidx.compose.ui.text.font.FontFamily.Resolver",
    "androidx.compose.material3.dynamicDarkColorScheme", "androidx.compose.material3.dynamicLightColorScheme",
    "androidx.lifecycle.AndroidViewModel", "androidx.lifecycle.LiveData", "androidx.lifecycle.MutableLiveData",
    "androidx.lifecycle.compose.LocalLifecycleOwner", "androidx.lifecycle.livedata", "androidx.lifecycle.ProcessLifecycleOwner",
    "androidx.lifecycle.SavedStateViewModelFactory", "androidx.navigation.fragment", "androidx.navigation.ui",
    "androidx.hilt.", "kotlinx.coroutines.android.", "kotlinx.coroutines.Dispatchers.Main.immediate",
)
# Vorschau-Annotation: in commonMain über ui-tooling-preview verfügbar (Compose Multiplatform ab 1.10).
PREVIEW_IMPORTS = ("androidx.compose.ui.tooling.preview.Preview", "androidx.compose.ui.tooling.preview.PreviewParameter",
                   "androidx.compose.ui.tooling.preview.PreviewParameterProvider")
# Ersatz-Hinweise für typische Android-Abhängigkeiten.
REPLACEMENTS = {
    "dagger.hilt.": "Hilt gibt es nicht für KMP – Koin (io.insert-koin:koin-compose) oder manuelle DI",
    "javax.inject.": "javax.inject ist JVM-only – Koin oder Konstruktor-Übergabe",
    "retrofit2.": "Retrofit ist Android/JVM – Ktor Client (io.ktor:ktor-client-core)",
    "okhttp3.": "OkHttp ist Android/JVM – Ktor Client (Engine OkHttp nur in androidMain)",
    "com.google.gson.": "Gson ist JVM – kotlinx.serialization",
    "com.squareup.moshi.": "Moshi ist JVM – kotlinx.serialization",
    "androidx.room.": "Room ist KMP-fähig (ab 2.7), braucht aber eigene Einrichtung (KSP je Ziel, BundledSQLiteDriver)",
    "androidx.datastore.": "DataStore ist KMP-fähig (datastore-preferences-core), Pfad je Plattform angeben",
    "coil.": "Coil 2 ist Android-only – Coil 3 (io.coil-kt.coil3:coil-compose, Paket coil3)",
    "java.time.": "java.time ist JVM-only – kotlinx-datetime",
    "java.io.": "java.io ist JVM-only – kotlinx-io oder okio",
    "java.util.": "java.util ist JVM-only – Kotlin-Standardbibliothek (UUID: kotlin.uuid, Locale: androidx.compose.ui.text.intl)",
    "android.": "Android-API – hinter expect/actual oder einem Interface in androidMain kapseln",
    "androidx.activity.": "Activity bleibt in der App (Einstieg setContent { App() })",
    "androidx.core.": "androidx.core ist Android-only",
    "com.google.android.": "Google-Play-/Material-Components-API ist Android-only",
}
RES_FUNCS = {"stringResource": "string", "painterResource": "drawable", "pluralStringResource": "plurals",
             "stringArrayResource": "array", "vectorResource": "drawable", "imageResource": "drawable"}
DECL = re.compile(r"^(?:@[\w.]+(?:\([^)]*\))?\s+)*(?:(?:public|internal|private|protected|open|abstract|sealed|data|"
                  r"enum|annotation|inline|value|inner|expect|actual|const|lateinit|override|suspend|tailrec|operator|"
                  r"infix|external|fun interface)\s+)*(class|interface|object|fun|val|var|typealias)\s+"
                  r"(?:<[^>]*>\s*)?(?:[\w.<>?, ]+\.)?(`?[A-Za-z_]\w*`?)", re.M)
IDENT = re.compile(r"\b[A-Za-z_]\w*\b")


def vtuple(v):
    nums = re.findall(r"\d+", v or "")
    return tuple(int(x) for x in nums[:3]) + (0,) * (3 - len(nums[:3]))


class KtFile:
    """Eine Kotlin-Datei mit Paket, Importen, Deklarationen und benutzten Bezeichnern."""

    def __init__(self, path, text):
        self.path, self.text = path, text
        m = re.search(r"^\s*package\s+([\w.]+)", text, re.M)
        self.package = m.group(1) if m else ""
        self.imports = re.findall(r"^\s*import\s+([\w.]+(?:\.\*)?)(?:\s+as\s+\w+)?\s*$", text, re.M)
        body = strip_comments_and_strings(text)
        self.body = body
        self.decls = {n.strip("`") for _, n in DECL.findall(body)}
        self.top_decls = top_level_decls(body)
        self.idents = set(IDENT.findall(re.sub(r"^\s*(package|import)\s.*$", "", body, flags=re.M)))
        self.reasons = []

    @property
    def portable(self):
        return not self.reasons


def strip_comments_and_strings(text):
    """Kommentare und String-Inhalte entfernen (Templates ${…} bleiben grob erhalten), damit Bezeichner stimmen."""
    text = re.sub(r"/\*.*?\*/", " ", text, flags=re.S)
    text = re.sub(r"//[^\n]*", " ", text)
    text = re.sub(r'"""(?:.|\n)*?"""', '""', text)
    return re.sub(r'"(?:\\.|[^"\\\n])*"', '""', text)


def top_level_decls(body):
    """Namen der Deklarationen auf oberster Ebene (Klammertiefe 0) mit Sichtbarkeit."""
    result, depth = {}, 0
    for line in body.splitlines():
        if depth == 0:
            m = DECL.match(line.strip())
            if m:
                result[m.group(2).strip("`")] = "internal" if re.search(r"\binternal\b", line.split(m.group(1))[0]) else ""
        depth += line.count("{") - line.count("}")
        depth = max(depth, 0)
    return result


def import_problem(imp):
    """Grund, warum ein Import nicht in commonMain geht, sonst None."""
    if imp in PREVIEW_IMPORTS:
        return None
    for p in ANDROID_ONLY:
        if imp == p or imp.startswith(p if p.endswith(".") else p + ".") or imp == p.rstrip("."):
            return f"`{imp}` ist Android-only"
    if imp.startswith(COMMON_PREFIXES):
        return None
    for p, hint in REPLACEMENTS.items():
        if imp.startswith(p):
            return f"`{imp}`: {hint}"
    return None  # unbekannt: wird gegen Projekt-Symbole bzw. als Fremdbibliothek geprüft


class Migration:
    def __init__(self, project, app=None, shared="shared", targets=("android", "jvm")):
        self.project, self.shared, self.targets = project, shared, tuple(targets)
        self.changes, self.notes = [], []
        self.app_dir = self.find_app(app)
        self.files = []
        self.res_used = {"string": set(), "drawable": set(), "plurals": set(), "array": set()}

    # ---------- Projekt erkennen ----------
    def build_file(self, d):
        for n in ("build.gradle.kts", "build.gradle"):
            if os.path.isfile(os.path.join(d, n)):
                return os.path.join(d, n)
        return None

    def find_app(self, app):
        if app:
            d = os.path.join(self.project, *app.strip(":").split(":"))
            return d if self.build_file(d) else None
        for f in sorted(walk(self.project, names={"build.gradle.kts", "build.gradle"})):
            d = os.path.dirname(f)
            if d == self.project or os.sep + "build-logic" in d or os.sep + "buildSrc" in d:
                continue
            t = "\n".join(l for l in read(f).splitlines() if "apply false" not in l)
            if re.search(r"com\.android\.application|androidApplication|android\.application", t) and \
                    re.search(r"compose", t, re.I):
                return d
        return None

    @property
    def app_path(self):
        return ":" + rel(self.app_dir, self.project).replace(os.sep, ":")

    @property
    def shared_dir(self):
        return os.path.join(self.project, self.shared)

    def catalog(self):
        p = os.path.join(self.project, "gradle", "libs.versions.toml")
        return p if os.path.isfile(p) else None

    def versions(self):
        """(agp, kotlin, agp-key, kotlin-key) aus Catalog bzw. Build-Dateien."""
        agp = kotlin = None
        agp_key = kotlin_key = None
        cat = self.catalog()
        texts = [read(cat)] if cat else []
        for f in walk(self.project, names={"build.gradle.kts", "build.gradle", "settings.gradle.kts", "settings.gradle"}):
            texts.append(read(f))
        if cat:
            t = read(cat)
            for line in section(t, "plugins").splitlines():
                m = re.search(r'id\s*=\s*"com\.android\.application".*version\.ref\s*=\s*"([^"]+)"', line)
                if m:
                    agp_key = m.group(1)
                m = re.search(r'id\s*=\s*"org\.jetbrains\.kotlin\.(?:android|plugin\.compose|jvm|multiplatform)".*version\.ref\s*=\s*"([^"]+)"', line)
                if m and not kotlin_key:
                    kotlin_key = m.group(1)
            vs = section(t, "versions")
            for key in filter(None, [agp_key, "agp", "androidGradlePlugin", "android-gradle-plugin", "androidGradle"]):
                m = re.search(rf'^\s*{re.escape(key)}\s*=\s*"([^"]+)"', vs, re.M)
                if m:
                    agp, agp_key = m.group(1), key
                    break
            for key in filter(None, [kotlin_key, "kotlin"]):
                m = re.search(rf'^\s*{re.escape(key)}\s*=\s*"([^"]+)"', vs, re.M)
                if m:
                    kotlin, kotlin_key = m.group(1), key
                    break
        joined = "\n".join(texts)
        if not agp:
            m = re.search(r'com\.android\.(?:application|library)["\')]*\s*version\s*["\']([\d.]+[^"\']*)', joined) or \
                re.search(r'com\.android\.tools\.build:gradle:([\d.]+[^"\']*)', joined)
            agp = m.group(1) if m else None
        if not kotlin:
            m = re.search(r'org\.jetbrains\.kotlin\.[\w.]+["\')]*\s*version\s*["\']([\d.]+[^"\']*)', joined) or \
                re.search(r'kotlin-gradle-plugin:([\d.]+[^"\']*)', joined)
            kotlin = m.group(1) if m else None
        return agp, kotlin, agp_key, kotlin_key

    def namespace(self):
        t = read(self.build_file(self.app_dir))
        m = re.search(r'namespace\s*=?\s*["\']([\w.]+)["\']', t) or re.search(r'applicationId\s*=?\s*["\']([\w.]+)["\']', t)
        if m:
            return m.group(1)
        man = os.path.join(self.app_dir, "src", "main", "AndroidManifest.xml")
        if os.path.isfile(man):
            m = re.search(r'package="([\w.]+)"', read(man))
            if m:
                return m.group(1)
        return "com.example.app"

    def sdk(self, key, default):
        t = read(self.build_file(self.app_dir))
        m = re.search(rf'{key}\s*=?\s*(\d+)', t)
        if m:
            return m.group(1)
        m = re.search(rf'{key}\s*=?\s*(libs\.versions\.[\w.]+\.get\(\)\.toInt\(\))', t)
        return m.group(1) if m else str(default)

    # ---------- Analyse ----------
    def analyse(self):
        roots = [os.path.join(self.app_dir, "src", "main", d) for d in ("kotlin", "java")]
        for r in roots:
            if os.path.isdir(r):
                for f in walk(r, exts={"kt"}):
                    self.files.append(KtFile(f, read(f)))
        app_pkg_r = {f"{self.namespace()}.R"}
        for kf in self.files:
            self.check_file(kf, app_pkg_r)
        self.resolve_dependencies()
        for kf in self.files:
            if kf.portable:
                for func, kind in RES_FUNCS.items():
                    for m in re.finditer(rf"\b{func}\s*\(\s*(?:id\s*=\s*)?R\.(\w+)\.(\w+)", kf.text):
                        if m.group(1) in self.res_used:
                            self.res_used[m.group(1)].add(m.group(2))

    def check_file(self, kf, r_imports):
        for imp in kf.imports:
            if imp in r_imports or imp.endswith(".R") or imp.endswith(".BuildConfig"):
                continue
            why = import_problem(imp)
            if why:
                kf.reasons.append(why)
        code = re.sub(r"^\s*(package|import)\s.*$", "", kf.body, flags=re.M)
        if re.search(r"(?<![\w.])android\.\w+\.\w+", code):
            kf.reasons.append("benutzt Android-Klassen voll qualifiziert (android.…)")
        if re.search(r"\bBuildConfig\b", kf.body):
            kf.reasons.append("benutzt BuildConfig – gibt es im KMP-Modul nicht (BuildKonfig oder expect/actual)")
        if re.search(r"@(AndroidEntryPoint|HiltViewModel|HiltAndroidApp)\b", kf.body):
            kf.reasons.append("Hilt-Annotation – Koin oder manuelle DI")
        if re.search(r"\b(ComponentActivity|AppCompatActivity|Activity|Application|Service|BroadcastReceiver|Context)\b",
                     kf.body):
            kf.reasons.append("Android-Einstieg/Context (Activity, Application, Context …) bleibt in der App")
        # R nur in Ressourcen-Funktionen
        for m in re.finditer(r"\bR\.(\w+)\.(\w+)", kf.body):
            before = kf.body[max(0, m.start() - 60):m.start()]
            ok = re.search(r"\b(" + "|".join(RES_FUNCS) + r")\s*\(\s*(?:id\s*=\s*)?$", before)
            if not ok or m.group(1) not in ("string", "drawable", "plurals", "array"):
                kf.reasons.append(f"`R.{m.group(1)}.{m.group(2)}` außerhalb von stringResource/painterResource")
                break
        if os.path.basename(kf.path) in ("MainActivity.kt",):
            kf.reasons.append("Einstiegspunkt der App")
        kf.reasons = list(dict.fromkeys(kf.reasons))

    def resolve_dependencies(self):
        """Fixpunkt: wer ein Symbol einer nicht portablen Projektdatei benutzt, bleibt auch in der App."""
        by_name = {}
        for kf in self.files:
            for n in kf.top_decls:
                by_name.setdefault(n, []).append(kf)
        changed = True
        while changed:
            changed = False
            for kf in self.files:
                if not kf.portable:
                    continue
                for dep in self.deps_of(kf, by_name):
                    if not dep.portable:
                        kf.reasons.append(f"benutzt `{self.dep_symbol(kf, dep, by_name)}` aus {rel(dep.path, self.project)} "
                                          "(bleibt in der App)")
                        changed = True
                        break

    def deps_of(self, kf, by_name):
        imported = {i.rsplit(".", 1)[-1]: i.rsplit(".", 1)[0] for i in kf.imports if not i.endswith("*")}
        stars = {i[:-2] for i in kf.imports if i.endswith(".*")}
        for name in kf.idents:
            for other in by_name.get(name, []):
                if other is kf:
                    continue
                if other.package == kf.package or imported.get(name) == other.package or other.package in stars:
                    yield other

    def dep_symbol(self, kf, dep, by_name):
        for name in sorted(kf.idents):
            if dep in by_name.get(name, []):
                return name
        return "?"

    def internal_used_from_app(self):
        """(Datei, Name) von internal-Deklarationen portabler Dateien, die App-Dateien benutzen."""
        result = []
        stay = [k for k in self.files if not k.portable]
        for kf in self.files:
            if not kf.portable:
                continue
            for name, vis in kf.top_decls.items():
                if vis == "internal" and any(name in s.idents and (s.package == kf.package or
                                                                    f"{kf.package}.{name}" in s.imports or
                                                                    f"{kf.package}.*" in s.imports) for s in stay):
                    result.append((kf, name))
        return result

    # ---------- Bericht / Anwenden ----------
    def plan(self):
        agp, kotlin, _, _ = self.versions()
        if agp and vtuple(agp) < MIN_AGP:
            self.notes.append(f"AGP {agp} ist zu alt: com.android.kotlin.multiplatform.library mit kotlin {{ android {{ }} }} "
                              f"braucht ≥ 8.12, empfohlen AGP 9 (zuerst das Tool „AGP-9-Migration“ laufen lassen).")
        if kotlin and vtuple(kotlin) < MIN_KOTLIN:
            self.notes.append(f"Kotlin {kotlin}: Compose Multiplatform {CMP_VERSION} braucht ein aktuelles Kotlin "
                              f"(mindestens 2.2.20, für iOS/Web 2.3.10) – Version im Catalog anheben.")
        if "ios" in self.targets:
            self.notes.append("iOS-Ziele: Kotlin/Native läuft nicht auf linux-aarch64 (Telefon) – dort nur Warnung, gebaut wird "
                              "iOS auf macOS bzw. in der CI.")
        if os.path.isdir(self.shared_dir) and self.build_file(self.shared_dir):
            self.notes.append(f"Modul `{self.shared}` existiert schon – Build-Datei bleibt unverändert, nur Quellen werden ergänzt.")
        portable = [k for k in self.files if k.portable]
        for k in portable:
            self.changes.append(f"verschieben: {rel(k.path, self.project)} → "
                                f"{self.shared}/src/commonMain/kotlin/{self.pkg_path(k)}")
        for kf, name in self.internal_used_from_app():
            self.changes.append(f"`internal` entfernen: {name} in {os.path.basename(kf.path)} (die App benutzt es)")
        n_res = sum(len(v) for v in self.res_used.values())
        if n_res:
            self.changes.append(f"Ressourcen nach {self.shared}/src/commonMain/composeResources: "
                                + ", ".join(f"{len(v)} {k}" for k, v in self.res_used.items() if v)
                                + " (R.* → Res.*, Importe org.jetbrains.compose.resources.*)")
        if portable:
            self.changes.append(f"Modul `{self.shared}` anlegen (Kotlin Multiplatform, com.android.kotlin.multiplatform.library, "
                                f"Compose Multiplatform {CMP_VERSION}; Ziele {', '.join(self.targets)}), in settings eintragen, "
                                f"{self.app_path} bekommt implementation(project(\":{self.shared}\"))")
        for k in self.files:
            if not k.portable:
                self.notes.append(f"bleibt in der App: {rel(k.path, self.project)} – " + "; ".join(k.reasons[:3]))
        if any("tooling.preview" in i for k in portable for i in k.imports):
            self.notes.append("@Preview: in commonMain über org.jetbrains.compose.ui:ui-tooling-preview; Vorschau-Rendering "
                              "in der IDE braucht weiterhin das Android-Ziel.")
        if any("\\'" in read(p) or "\\\"" in read(p) for p in self.res_files("values")):
            self.notes.append("strings.xml enthält Android-Escapes (\\' \\\"): in den Compose-Ressourcen prüfen.")

    def pkg_path(self, kf):
        return os.path.join(*kf.package.split("."), os.path.basename(kf.path)) if kf.package else os.path.basename(kf.path)

    def res_files(self, prefix):
        res = os.path.join(self.app_dir, "src", "main", "res")
        if not os.path.isdir(res):
            return []
        out = []
        for d in sorted(os.listdir(res)):
            if d == prefix or d.startswith(prefix + "-"):
                for f in sorted(os.listdir(os.path.join(res, d))):
                    out.append(os.path.join(res, d, f))
        return out

    def res_package(self):
        return f"{self.namespace()}.{re.sub(r'[^A-Za-z0-9_]', '_', self.shared)}.resources"

    def apply(self):
        portable = [k for k in self.files if k.portable]
        if not portable:
            return
        agp, kotlin, agp_key, kotlin_key = self.versions()
        cat = self.catalog()
        if cat:
            self.update_catalog(cat, agp_key, kotlin_key, agp, kotlin)
        self.update_root_plugins(bool(cat))
        self.update_settings()
        self.write_shared_build(bool(cat), agp, kotlin)
        self.add_app_dependency()
        internal = self.internal_used_from_app()
        for kf in portable:
            text = self.rewrite_resources(kf.text) if any(self.res_used.values()) else kf.text
            for f2, name in internal:
                if f2 is kf:
                    text = re.sub(rf"\binternal\s+((?:[\w]+\s+)*(?:class|interface|object|fun|val|var|typealias)\s+(?:<[^>]*>\s*)?(?:[\w.<>?, ]+\.)?{re.escape(name)}\b)",
                                  r"\1", text, count=1)
            dest = os.path.join(self.shared_dir, "src", "commonMain", "kotlin", self.pkg_path(kf))
            os.makedirs(os.path.dirname(dest), exist_ok=True)
            write(dest, text)
            os.remove(kf.path)
        self.copy_resources()
        write(os.path.join(self.project, "cmp-migration-report.md"), self.report_markdown())

    def rewrite_resources(self, text):
        pkg = self.res_package()
        for func in RES_FUNCS:
            text = re.sub(rf"\b{func}\s*\(\s*(?:id\s*=\s*)?R\.(string|drawable|plurals|array)\.", rf"{func}(Res.\1.", text)
            text = re.sub(rf"^import\s+androidx\.compose\.ui\.res\.{func}\s*$", f"import org.jetbrains.compose.resources.{func}",
                          text, flags=re.M)
        text = re.sub(r"^import[ \t]+[\w.]+\.R[ \t]*\n", "", text, flags=re.M)
        if "Res." in text and f"import {pkg}.*" not in text:
            imports = list(re.finditer(r"^import\s.*$", text, re.M))
            at = imports[-1].end() if imports else (re.search(r"^package\s.*$", text, re.M).end()
                                                   if re.search(r"^package\s", text, re.M) else 0)
            text = text[:at] + f"\nimport {pkg}.*" + text[at:]
        return text

    def copy_resources(self):
        dest_root = os.path.join(self.shared_dir, "src", "commonMain", "composeResources")
        names = {k: v for k, v in self.res_used.items() if v}
        if not names:
            return
        if names.get("string") or names.get("plurals") or names.get("array"):
            for p in self.res_files("values"):
                if not p.endswith(".xml"):
                    continue
                entries = extract_strings(read(p), names)
                if not entries:
                    continue
                d = os.path.join(dest_root, os.path.basename(os.path.dirname(p)))
                os.makedirs(d, exist_ok=True)
                target = os.path.join(d, "strings.xml")
                old = read(target) if os.path.isfile(target) else '<?xml version="1.0" encoding="utf-8"?>\n<resources>\n</resources>\n'
                missing = [e for n, e in entries if f'name="{n}"' not in old]
                if missing:
                    write(target, old.replace("</resources>", "".join(f"    {e}\n" for e in missing) + "</resources>"))
        for name in sorted(names.get("drawable", ())):
            for p in self.res_files("drawable") + self.res_files("mipmap"):
                base, ext = os.path.splitext(os.path.basename(p))
                if base == name and ext in (".xml", ".png", ".jpg", ".jpeg", ".webp", ".svg"):
                    qual = os.path.basename(os.path.dirname(p)).replace("mipmap", "drawable")
                    d = os.path.join(dest_root, qual)
                    os.makedirs(d, exist_ok=True)
                    shutil.copy2(p, os.path.join(d, os.path.basename(p)))

    # ---------- Gradle-Dateien ----------
    def update_catalog(self, cat, agp_key, kotlin_key, agp, kotlin):
        t = read(cat)
        kotlin_key = kotlin_key or "kotlin"
        agp_key = agp_key or "agp"
        add_v = {"composeMultiplatform": CMP_VERSION, "composeMultiplatformMaterial3": CMP_MATERIAL3,
                 "jetbrainsLifecycle": CMP_LIFECYCLE, "jetbrainsNavigation": CMP_NAVIGATION,
                 "composeMultiplatformIcons": CMP_ICONS}
        if not re.search(rf"^\s*{re.escape(kotlin_key)}\s*=", section(t, "versions"), re.M):
            add_v[kotlin_key] = kotlin or "2.3.10"
        if not re.search(rf"^\s*{re.escape(agp_key)}\s*=", section(t, "versions"), re.M):
            add_v[agp_key] = agp or "9.0.1"
        libs = {
            "cmp-runtime": ("org.jetbrains.compose.runtime:runtime", "composeMultiplatform"),
            "cmp-foundation": ("org.jetbrains.compose.foundation:foundation", "composeMultiplatform"),
            "cmp-ui": ("org.jetbrains.compose.ui:ui", "composeMultiplatform"),
            "cmp-material3": ("org.jetbrains.compose.material3:material3", "composeMultiplatformMaterial3"),
            "cmp-resources": ("org.jetbrains.compose.components:components-resources", "composeMultiplatform"),
            "cmp-ui-tooling-preview": ("org.jetbrains.compose.ui:ui-tooling-preview", "composeMultiplatform"),
            "cmp-material-icons-core": ("org.jetbrains.compose.material:material-icons-core", "composeMultiplatformIcons"),
            "cmp-lifecycle-viewmodel-compose": ("org.jetbrains.androidx.lifecycle:lifecycle-viewmodel-compose", "jetbrainsLifecycle"),
            "cmp-lifecycle-runtime-compose": ("org.jetbrains.androidx.lifecycle:lifecycle-runtime-compose", "jetbrainsLifecycle"),
            "cmp-navigation-compose": ("org.jetbrains.androidx.navigation:navigation-compose", "jetbrainsNavigation"),
            "cmp-ui-tooling": ("androidx.compose.ui:ui-tooling", None),
        }
        plugins = {
            "kotlinMultiplatform": ("org.jetbrains.kotlin.multiplatform", kotlin_key),
            "androidKotlinMultiplatformLibrary": ("com.android.kotlin.multiplatform.library", agp_key),
            "composeMultiplatform": ("org.jetbrains.compose", "composeMultiplatform"),
            "composeCompiler": ("org.jetbrains.kotlin.plugin.compose", kotlin_key),
        }
        t = add_entries(t, "versions", {k: f'"{v}"' for k, v in add_v.items()}, lambda k: k)
        lib_lines = {}
        for k, (coord, ref) in libs.items():
            g, n = coord.split(":")
            if coord in t:
                continue
            lib_lines[k] = (f'{{ module = "{g}:{n}", version.ref = "{ref}" }}' if ref
                            else f'{{ module = "{g}:{n}" }}')
        t = add_entries(t, "libraries", lib_lines, lambda k: k)
        pl = {k: f'{{ id = "{pid}", version.ref = "{ref}" }}' for k, (pid, ref) in plugins.items()
              if f'"{pid}"' not in t}
        t = add_entries(t, "plugins", pl, lambda k: k)
        if t != read(cat):
            write(cat, t)
            self.changes.append("gradle/libs.versions.toml: Compose-Multiplatform-Versionen, Bibliotheken und Plugins ergänzt")
        self.alias = {}
        for k, (pid, _) in plugins.items():
            m = re.search(rf'^\s*([\w-]+)\s*=\s*{{\s*id\s*=\s*"{re.escape(pid)}"', section(read(cat), "plugins"), re.M)
            self.alias[pid] = "libs.plugins." + norm(m.group(1) if m else k)
        self.lib_alias = {}
        for k, (coord, _) in libs.items():
            g, n = coord.split(":")
            m = re.search(rf'^\s*([\w-]+)\s*=\s*{{[^}}]*(?:module\s*=\s*"{re.escape(coord)}"|group\s*=\s*"{re.escape(g)}"\s*,\s*name\s*=\s*"{re.escape(n)}")',
                          section(read(cat), "libraries"), re.M)
            self.lib_alias[coord] = "libs." + norm(m.group(1) if m else k)

    def plugin_ref(self, pid, version, with_catalog):
        if with_catalog:
            return f"alias({self.alias[pid]})"
        return f'id("{pid}")' + (f' version "{version}"' if version else "")

    def update_root_plugins(self, with_catalog):
        root = self.build_file(self.project)
        if not root or not root.endswith(".kts"):
            self.notes.append("Wurzel-build.gradle(.kts) fehlt oder ist Groovy – Plugins dort von Hand mit `apply false` eintragen.")
            return
        agp, kotlin, _, _ = self.versions()
        t = read(root)
        wanted = [("org.jetbrains.kotlin.multiplatform", kotlin), ("com.android.kotlin.multiplatform.library", agp),
                  ("org.jetbrains.compose", CMP_VERSION), ("org.jetbrains.kotlin.plugin.compose", kotlin)]
        lines = []
        for pid, ver in wanted:
            ref = self.plugin_ref(pid, ver, with_catalog)
            if ref in t or f'"{pid}"' in t:
                continue
            lines.append(f"    {ref} apply false")
        if not lines:
            return
        m = re.search(r"^plugins\s*\{", t, re.M)
        if m:
            t = t[:m.end()] + "\n" + "\n".join(lines) + t[m.end():]
        else:
            t = "plugins {\n" + "\n".join(lines) + "\n}\n\n" + t
        write(root, t)
        self.changes.append(f"{os.path.basename(root)} (Wurzel): {len(lines)} Plugin(s) mit apply false")

    def update_settings(self):
        for n in ("settings.gradle.kts", "settings.gradle"):
            p = os.path.join(self.project, n)
            if os.path.isfile(p):
                t = read(p)
                if re.search(rf"""include\s*\(?[^\n]*["']:{re.escape(self.shared)}["']""", t):
                    return
                line = f'include(":{self.shared}")' if n.endswith(".kts") else f"include ':{self.shared}'"
                write(p, t.rstrip("\n") + "\n" + line + "\n")
                self.changes.append(f"{n}: {line}")
                return
        self.notes.append("settings.gradle(.kts) nicht gefunden – Modul von Hand eintragen.")

    def write_shared_build(self, with_catalog, agp, kotlin):
        os.makedirs(self.shared_dir, exist_ok=True)
        path = os.path.join(self.shared_dir, "build.gradle.kts")
        if os.path.isfile(path):
            return
        ns = f"{self.namespace()}.{re.sub(r'[^A-Za-z0-9_]', '_', self.shared)}"
        imports = {i for k in self.files if k.portable for i in k.imports}

        def lib(coord, version):
            return self.lib_alias[coord] if with_catalog else f'"{coord}:{version}"'

        deps = [lib("org.jetbrains.compose.runtime:runtime", CMP_VERSION),
                lib("org.jetbrains.compose.foundation:foundation", CMP_VERSION),
                lib("org.jetbrains.compose.ui:ui", CMP_VERSION),
                lib("org.jetbrains.compose.material3:material3", CMP_MATERIAL3),
                lib("org.jetbrains.compose.components:components-resources", CMP_VERSION),
                lib("org.jetbrains.compose.ui:ui-tooling-preview", CMP_VERSION)]
        if any(i.startswith("androidx.compose.material.icons") for i in imports):
            deps.append(lib("org.jetbrains.compose.material:material-icons-core", CMP_ICONS))
        if any(i.startswith("androidx.lifecycle.viewmodel") or i in ("androidx.lifecycle.ViewModel", "androidx.lifecycle.viewModelScope")
               for i in imports):
            deps.append(lib("org.jetbrains.androidx.lifecycle:lifecycle-viewmodel-compose", CMP_LIFECYCLE))
        if any(i.startswith("androidx.lifecycle.compose") for i in imports):
            deps.append(lib("org.jetbrains.androidx.lifecycle:lifecycle-runtime-compose", CMP_LIFECYCLE))
        if any(i.startswith("androidx.navigation") for i in imports):
            deps.append(lib("org.jetbrains.androidx.navigation:navigation-compose", CMP_NAVIGATION))
        if any(i.startswith("kotlinx.coroutines") for i in imports):
            deps.append('"org.jetbrains.kotlinx:kotlinx-coroutines-core:1.10.2"')
        targets = []
        if "android" in self.targets:
            targets.append(f"""    android {{
        namespace = "{ns}"
        compileSdk = {self.sdk('compileSdk', 36)}
        minSdk = {self.sdk('minSdk', 24)}
        androidResources {{
            enable = true
        }}
        compilerOptions {{
            jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_11)
        }}
    }}""")
        if "jvm" in self.targets:
            targets.append("    jvm()")
        if "ios" in self.targets:
            targets.append("    iosArm64()\n    iosSimulatorArm64()")
        if "wasm" in self.targets:
            targets.append("    @OptIn(org.jetbrains.kotlin.gradle.ExperimentalWasmDsl::class)\n    wasmJs {\n        browser()\n    }")
        plugins = "\n".join(f"    {self.plugin_ref(pid, None, with_catalog)}" for pid in (
            "org.jetbrains.kotlin.multiplatform", "com.android.kotlin.multiplatform.library",
            "org.jetbrains.compose", "org.jetbrains.kotlin.plugin.compose") if pid != "com.android.kotlin.multiplatform.library"
            or "android" in self.targets)
        tooling = (f'\ndependencies {{\n    "androidRuntimeClasspath"({lib("androidx.compose.ui:ui-tooling", "1.10.0") if with_catalog else chr(34) + "androidx.compose.ui:ui-tooling:1.10.0" + chr(34)})\n}}\n'
                   if "android" in self.targets else "")
        dep_lines = "\n".join(f"            implementation({d})" for d in deps)
        text = f"""// Geteilter Compose-Multiplatform-Code (erzeugt von cmp-migrate). Android-Einstieg bleibt in {self.app_path}.
plugins {{
{plugins}
}}

kotlin {{
{chr(10).join(targets)}

    sourceSets {{
        commonMain.dependencies {{
{dep_lines}
        }}
    }}
}}

compose.resources {{
    publicResClass = true
    packageOfResClass = "{self.res_package()}"
}}
{tooling}"""
        write(path, text)
        self.changes.append(f"{self.shared}/build.gradle.kts erzeugt (Namespace {ns})")

    def add_app_dependency(self):
        bf = self.build_file(self.app_dir)
        t = read(bf)
        kts = bf.endswith(".kts")
        dep = f'implementation(project(":{self.shared}"))' if kts else f"implementation project(':{self.shared}')"
        if re.search(rf"""project\(\s*["']:{re.escape(self.shared)}["']\s*\)|projects\.{re.escape(self.shared)}\b""", t):
            return
        m = re.search(r"^dependencies\s*\{", t, re.M)
        if m:
            t = t[:m.end()] + f"\n    {dep}" + t[m.end():]
        else:
            t = t.rstrip("\n") + f"\n\ndependencies {{\n    {dep}\n}}\n"
        write(bf, t)
        self.changes.append(f"{rel(bf, self.project)}: {dep}")

    def report_markdown(self):
        lines = [f"# Compose-Multiplatform-Migration ({self.app_path} → :{self.shared})", "", "## Umgestellt", ""]
        lines += [f"- {c}" for c in self.changes] or ["- nichts"]
        lines += ["", "## Von Hand prüfen", ""] + ([f"- {n}" for n in self.notes] or ["- nichts"])
        lines += ["", "## Nächste Schritte", "",
                  "1. Gradle-Sync, dann `./gradlew :%s:compileKotlinJvm :%s:assembleDebug`." % (self.shared, self.app_path.strip(":")),
                  "2. In der App die Einstiegs-Composable aus dem geteilten Modul aufrufen (`setContent { App() }`).",
                  "3. Verbliebene Android-Abhängigkeiten hinter expect/actual oder Interfaces in androidMain kapseln "
                  "und die Dateien danach mit diesem Tool erneut prüfen.", ""]
        return "\n".join(lines)


def section(toml, name):
    m = re.search(rf"^\[{re.escape(name)}\]\s*$(.*?)(?=^\[|\Z)", toml, re.M | re.S)
    return m.group(1) if m else ""


def add_entries(toml, name, entries, key):
    if not entries:
        return toml
    lines = "".join(f"{key(k)} = {v}\n" for k, v in entries.items()
                    if not re.search(rf"^\s*{re.escape(k)}\s*=", section(toml, name), re.M))
    if not lines:
        return toml
    m = re.search(rf"^\[{re.escape(name)}\]\s*$(.*?)(?=^\[|\Z)", toml, re.M | re.S)
    if m:
        body = m.group(1).rstrip("\n") + "\n"
        return toml[:m.start(1)] + "\n" + body.lstrip("\n") + lines + ("\n" if m.end() < len(toml) else "") + toml[m.end():]
    return toml.rstrip("\n") + f"\n\n[{name}]\n" + lines


def norm(alias):
    return alias.replace("-", ".").replace("_", ".")


def extract_strings(xml, names):
    out = []
    for tag, kind in (("string", "string"), ("plurals", "plurals"), ("string-array", "array")):
        for m in re.finditer(rf'<{tag}\s+name="([^"]+)"[^>]*?(?:/>|>.*?</{tag}>)', xml, re.S):
            if m.group(1) in names.get(kind, ()):
                out.append((m.group(1), m.group(0)))
    return out


def parse_input(text):
    parts = text.split()
    mode = parts[0] if parts else "check"
    app = shared = None
    targets = ("android", "jvm")
    for p in parts[1:]:
        if "," in p or p in TARGETS:
            targets = tuple(x for x in p.split(",") if x)
        elif app is None:
            app = p
        elif shared is None:
            shared = p
    return mode, app, shared or "shared", targets


def main():
    project, inp = args()
    mode, app, shared, targets = parse_input(inp)
    if mode not in ("check", "apply"):
        print(f"Unbekannter Modus '{mode}' – erlaubt: check, apply")
        return 2
    bad = [t for t in targets if t not in TARGETS]
    if bad:
        print(f"Unbekannte Ziele {bad} – erlaubt: {', '.join(TARGETS)}")
        return 2
    mig = Migration(project, app, shared, targets)
    if not mig.app_dir:
        print("Kein Android-App-Modul mit Compose gefunden (com.android.application + Compose). "
              "Modul ausdrücklich angeben, z. B. 'check app'.")
        return 1
    mig.analyse()
    mig.plan()
    if mode == "apply":
        if any("ist zu alt" in n for n in mig.notes):
            print("\n".join(mig.notes))
            print("\nAbgebrochen: zuerst AGP anheben.")
            return 1
        mig.apply()
    portable = sum(1 for k in mig.files if k.portable)
    print(f"Compose-Multiplatform-Migration – {project}")
    print(f"App-Modul {mig.app_path}: {len(mig.files)} Kotlin-Dateien, davon {portable} portabel → :{shared}\n")
    print(("Umgestellt" if mode == "apply" else "Geplant") + f": {len(mig.changes)}")
    for c in mig.changes:
        print(f"  • {c}")
    print(f"\nVon Hand prüfen: {len(mig.notes)}")
    for n in mig.notes:
        print(f"  • {n}")
    if mode == "check" and portable:
        print("\nMit 'apply' umstellen (vorher committen). Bericht danach in cmp-migration-report.md.")
    elif mode == "apply" and portable:
        print("\nBericht: cmp-migration-report.md. Danach Gradle-Sync und Build.")
    elif not portable:
        print("\nKeine Datei ist ohne Anpassung portabel – zuerst die gemeldeten Android-Abhängigkeiten kapseln "
              "oder ein anderes Modul angeben (z. B. 'check feature:home').")
    return 0


if __name__ == "__main__":
    sys.exit(main())
