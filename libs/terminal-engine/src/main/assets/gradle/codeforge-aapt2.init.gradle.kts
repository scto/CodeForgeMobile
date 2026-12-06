// Angelegt von CodeForge (com.codeforge.app) – wird beim App-Start und vor jedem Build überschrieben.
//
// aapt2 für alle Gradle-Builds auf dem Gerät: Das Android-Gradle-Plugin lädt sonst ein x86-aapt2 von Google Maven
// (läuft auf ARM nicht) oder sucht build-tools/<Standardversion>/aapt2, das hier nicht installiert ist.
//
// AGP 7+ liest `android.aapt2FromMavenOverride` nur als Gradle-Property (providers.gradleProperty) – Init-Skripte
// laufen erst, nachdem diese geladen sind. Deshalb setzt CodeForge den Wert selbst:
//   - Builds aus der App: `-Pandroid.aapt2FromMavenOverride=…` passend zum Projekt (Kotlin: Aapt2Resolver),
//   - alle übrigen Builds (Terminal, Flutter): gepflegte Zeile in ~/.gradle/gradle.properties (höchste build-tools).
// Dieses Skript ergänzt: Ausführungsrechte der build-tools, ein Hinweis im Build-Log, welches aapt2 gilt und
// welches zum Projekt passt, und `extra[...]` für alte AGP-Versionen, die Projekt-Properties lesen.
// Eine eigene Angabe des Nutzers (-P, gradle.properties) bleibt unangetastet.
//
// Auswahl: buildToolsVersion bzw. compileSdk des Projekts (build.gradle[.kts], gradle/libs.versions.toml,
// build-logic/) → 1. gleiche Version, 2. gleiche Hauptversion (höchste), 3. höchste installierte Version.

import java.io.File
import java.util.Properties

val cfKey = "android.aapt2FromMavenOverride"
val cfFallbackSdk = "@CODEFORGE_SDK_ROOT@"
val cfFallbackAapt2 = "@TERMUX_PREFIX@/bin/aapt2"
val cfBuildTools = listOf("aapt2", "aapt", "aidl", "zipalign", "apksigner", "d8", "dexdump", "split-select")

fun cfVersionParts(v: String): List<Int> = Regex("""\d+""").findAll(v).map { it.value.toIntOrNull() ?: 0 }.toList()

fun cfCompare(a: String, b: String): Int {
    val pa = cfVersionParts(a)
    val pb = cfVersionParts(b)
    for (i in 0 until maxOf(pa.size, pb.size)) {
        val c = pa.getOrElse(i) { 0 }.compareTo(pb.getOrElse(i) { 0 })
        if (c != 0) return c
    }
    return 0
}

fun cfMajor(v: String): Int? = cfVersionParts(v).firstOrNull()

fun cfReadProps(file: File): Properties = Properties().also { p ->
    if (file.isFile) runCatching { file.inputStream().use { p.load(it) } }
}

// Wurzel des Builds wie Gradle: erstes Verzeichnis nach oben mit settings.gradle[.kts], sonst das Startverzeichnis.
fun cfRootDir(): File {
    val start = (gradle.startParameter.projectDir ?: gradle.startParameter.currentDir).absoluteFile
    var dir: File? = start
    while (dir != null) {
        if (File(dir, "settings.gradle.kts").isFile || File(dir, "settings.gradle").isFile) return dir
        dir = dir.parentFile
    }
    return start
}

fun cfSdkDir(root: File): File {
    val fromLocal = cfReadProps(File(root, "local.properties")).getProperty("sdk.dir")
    return listOfNotNull(fromLocal, System.getenv("ANDROID_HOME"), System.getenv("ANDROID_SDK_ROOT"), cfFallbackSdk)
        .map { File(it) }
        .firstOrNull { File(it, "build-tools").isDirectory } ?: File(cfFallbackSdk)
}

// Installierte build-tools mit ausführbarem aapt2, höchste Version zuerst. Fehlende Ausführungsrechte (z. B. nach
// dem Entpacken) werden ergänzt.
fun cfInstalled(sdk: File): List<Pair<String, File>> =
    (File(sdk, "build-tools").listFiles() ?: emptyArray())
        .filter { it.isDirectory }
        .onEach { dir -> cfBuildTools.map { File(dir, it) }.filter { it.isFile && !it.canExecute() }.forEach { it.setExecutable(true, false) } }
        .map { it.name to File(it, "aapt2") }
        .filter { (_, aapt2) -> aapt2.exists() && aapt2.canExecute() }
        .sortedWith { a, b -> cfCompare(b.first, a.first) }

// Build-Dateien des Projekts: Wurzel, Module (eine Ebene), Versionskatalog, build-logic.
fun cfBuildFiles(root: File): List<File> {
    val modules = (root.listFiles() ?: emptyArray()).filter { it.isDirectory && !it.name.startsWith(".") && it.name != "build" }
    val buildLogic = File(root, "build-logic").takeIf { it.isDirectory }
        ?.walkTopDown()?.maxDepth(6)?.filter { it.isFile && (it.name.endsWith(".gradle.kts") || it.name.endsWith(".gradle") || it.name.endsWith(".kt")) }
        ?.toList().orEmpty()
    return (listOf(root) + modules).flatMap { listOf(File(it, "build.gradle.kts"), File(it, "build.gradle")) }
        .filter { it.isFile } + listOf(File(root, "gradle/libs.versions.toml")).filter { it.isFile } + buildLogic
}

// Gewünschte Version: buildToolsVersion (genau), sonst compileSdk (Hauptversion).
fun cfRequested(root: File): Pair<String, Boolean>? {
    val comments = listOf(Regex("""/\*.*?\*/""", RegexOption.DOT_MATCHES_ALL), Regex("""(?m)//.*$|^\s*#.*$"""))
    val texts = cfBuildFiles(root).mapNotNull { f ->
        runCatching { comments.fold(f.readText()) { t, r -> t.replace(r, "") } }.getOrNull()
    }
    val buildTools = listOf(
        Regex("""buildToolsVersion\s*(?:=\s*)?\(?\s*["']([0-9][0-9.]*)["']"""),
        Regex("""(?m)^\s*[\w-]*build-?[Tt]ools[\w-]*\s*=\s*["']([0-9][0-9.]*)["']"""),
    )
    val compileSdk = listOf(
        Regex("""compileSdk(?:Version)?\s*(?:=\s*)?\(?\s*["']?(?:android-)?(\d+)"""),
        Regex("""(?m)^\s*[\w-]*compile-?[Ss]dk[\w-]*\s*=\s*["']?(\d+)"""),
    )
    texts.firstNotNullOfOrNull { t -> buildTools.firstNotNullOfOrNull { it.find(t)?.groupValues?.get(1) } }?.let { return it to true }
    texts.firstNotNullOfOrNull { t -> compileSdk.firstNotNullOfOrNull { it.find(t)?.groupValues?.get(1) } }?.let { return it to false }
    return null
}

fun cfChoose(installed: List<Pair<String, File>>, requested: Pair<String, Boolean>?): Pair<Pair<String, File>, String>? {
    if (installed.isEmpty()) return null
    if (requested != null) {
        val (version, exact) = requested
        if (exact) installed.firstOrNull { cfCompare(it.first, version) == 0 }?.let { return it to "gleiche Version $version" }
        val major = cfMajor(version)
        installed.firstOrNull { cfMajor(it.first) == major }?.let { return it to "gleiche Hauptversion $major (angefragt $version)" }
        return installed.first() to "höchste installierte Version (angefragt $version nicht installiert)"
    }
    return installed.first() to "höchste installierte Version"
}

val cfRoot = cfRootDir()
val cfSdk = cfSdkDir(cfRoot)
val cfRequest = cfRequested(cfRoot)
val cfChoice = cfChoose(cfInstalled(cfSdk), cfRequest)
val cfSuggested = cfChoice?.first?.second?.absolutePath
    ?: File(cfFallbackAapt2).takeIf { it.isFile && it.canExecute() }?.absolutePath

gradle.rootProject {
    val effective = providers.gradleProperty(cfKey).orNull
    when {
        effective == null && cfSuggested == null ->
            logger.warn("CodeForge aapt2: keine build-tools mit aapt2 unter ${cfSdk.absolutePath}/build-tools – im SDK-Manager installieren")
        effective == null ->
            logger.warn("CodeForge aapt2: $cfKey fehlt – passend wäre $cfSuggested (Build aus der App setzt es automatisch)")
        !File(effective).let { it.isFile && it.canExecute() } ->
            logger.warn("CodeForge aapt2: $effective fehlt oder ist nicht ausführbar – passend wäre ${cfSuggested ?: "keins (build-tools installieren)"}")
        else -> {
            val why = cfChoice?.second?.let { " – passend zum Projekt: ${cfChoice.first.second.absolutePath} ($it)" }.orEmpty()
            logger.lifecycle("CodeForge aapt2: $effective$why")
        }
    }
}

// Alte AGP-Versionen lasen Projekt-Properties; ohne Gradle-Property des Nutzers hier nachreichen.
if (cfSuggested != null) {
    gradle.beforeProject {
        if (providers.gradleProperty(cfKey).orNull == null && !extensions.extraProperties.has(cfKey)) {
            extensions.extraProperties.set(cfKey, cfSuggested)
        }
    }
}

// NDK für das Kürzen nativer Bibliotheken (stripDebugSymbols): Flutter-Projekte verlangen `ndkVersion = flutter.ndkVersion`.
// Ist genau diese Version nicht installiert, packt AGP alle .so-Dateien ungekürzt ein („Unable to strip …“) – die APK
// wird dann hunderte MB groß. CodeForge nimmt in dem Fall die höchste installierte NDK-Version (vor dem Sperren der DSL).
fun cfInstalledNdks(sdk: File): List<String> =
    (File(sdk, "ndk").listFiles() ?: emptyArray())
        .filter { File(it, "source.properties").isFile }
        .map { it.name }
        .sortedWith { a, b -> cfCompare(b, a) }

// AGP sucht llvm-strip/clang unter toolchains/llvm/prebuilt/linux-x86_64 – auch auf ARM-Hosts. Die Geräte-NDKs
// (codeforge-tools, aarch64-linux-android) liefern nur prebuilt/linux-arm64; ohne Verknüpfung findet AGP kein
// llvm-strip und packt libapp.so samt DWARF-Daten ungekürzt ein.
fun cfLinkNdkHost(ndk: File): Boolean {
    val prebuilt = File(ndk, "toolchains/llvm/prebuilt")
    val wanted = File(prebuilt, "linux-x86_64")
    if (File(wanted, "bin/llvm-strip").exists()) return false
    val host = listOf("linux-arm64", "linux-aarch64").map { File(prebuilt, it) }
        .firstOrNull { File(it, "bin/llvm-strip").isFile } ?: return false
    return runCatching {
        if (java.nio.file.Files.isSymbolicLink(wanted.toPath()) || wanted.exists()) wanted.delete()
        java.nio.file.Files.createSymbolicLink(wanted.toPath(), java.nio.file.Paths.get(host.name))
        true
    }.getOrDefault(false)
}

val cfNdks = cfInstalledNdks(cfSdk)
cfNdks.filter { cfLinkNdkHost(File(cfSdk, "ndk/$it")) }
    .takeIf { it.isNotEmpty() }
    ?.let { logger.lifecycle("CodeForge NDK: Host-Verknüpfung linux-x86_64 → linux-arm64 angelegt für ${it.joinToString()}") }
val cfNdkLogged = java.util.concurrent.atomic.AtomicBoolean(false)

gradle.beforeProject {
    val project = this
    listOf("com.android.application", "com.android.library").forEach { id ->
        pluginManager.withPlugin(id) {
            val components = extensions.findByName("androidComponents") ?: return@withPlugin
            // Überladung mit `Action` (die andere nimmt eine Kotlin-Funktion); Fehler hier dürfen den Build nie stoppen.
            val finalize = components.javaClass.methods.firstOrNull {
                it.name == "finalizeDsl" && it.parameterCount == 1 && it.parameterTypes[0] == Action::class.java
            } ?: return@withPlugin
            runCatching { finalize.invoke(components, Action<Any> {
                val android = this
                val requested = runCatching { android.javaClass.getMethod("getNdkVersion").invoke(android) as String? }.getOrNull()
                if (requested != null && File(cfSdk, "ndk/$requested/source.properties").isFile) return@Action
                val pick = cfNdks.firstOrNull()
                if (pick == null) {
                    if (!cfNdkLogged.compareAndSet(false, true)) return@Action
                    project.logger.warn(
                        "CodeForge NDK: kein NDK installiert – native Bibliotheken werden nicht gekürzt " +
                            "(Flutter-APKs werden sehr groß). NDK im SDK-Manager installieren.",
                    )
                    return@Action
                }
                runCatching { android.javaClass.getMethod("setNdkVersion", String::class.java).invoke(android, pick) }
                    .onSuccess {
                        val msg = "CodeForge NDK: ${requested ?: "(keine Angabe)"} nicht installiert – nutze $pick"
                        if (cfNdkLogged.compareAndSet(false, true)) project.logger.lifecycle(msg) else project.logger.info(msg)
                    }
            }) }.onFailure { project.logger.info("CodeForge NDK: Anpassung nicht möglich: ${it.message}") }
        }
    }
}

