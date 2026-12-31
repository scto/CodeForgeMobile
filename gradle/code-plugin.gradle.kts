/**
 * Gemeinsames Packen aller Code-Plugins (`plugins/code/`, Beispiele, Vorlage) per
 * `apply(from = rootProject.file("gradle/code-plugin.gradle.kts"))`.
 *
 * Unterstützt Android-Library-Module (Compose möglich) und reine Kotlin-Module. Gedext werden nur die eigenen Klassen:
 * SDK, Compose, Coroutines und Kotlin kommen zur Laufzeit aus der App (DexClassLoader mit App-Classloader als Parent).
 * Das ZIP enthält plugin.json, classes.dex, build-info.json (Herkunft) und – wenn `CF_PLUGIN_SIGNING_KEY` auf einen
 * EC-Schlüssel (PEM) zeigt – signature.json.
 *
 * Anpassbar über Eigenschaften, die vor dem `apply` gesetzt werden:
 * - `extra["pluginOutDir"]`: Ausgabeordner relativ zum Projekt (Standard `plugins/code/out/<modul>`).
 * - `extra["pluginArchiveName"]`: Dateiname des ZIP (Standard `<plugin-id>.zip`).
 * - `extra["pluginUnpackedCopy"] = true`: zusätzlich plugin.json und classes.dex entpackt neben das ZIP legen.
 *
 * Mitgelieferte Bibliotheken: Abhängigkeiten in der Konfiguration `pluginLib` (z. B. `pluginLib(libs.cfr)`) werden
 * gedext und mit ihren Ressourcen (`META-INF/services`, Datendateien) als `libs/runtime.jar` ins ZIP gelegt; die App
 * lädt sie ab 3.15.36 hinter `classes.dex` (`PluginDexPath`). Bibliotheken der App selbst gehören nicht hinein.
 *
 * Benötigt ANDROID_HOME (build-tools mit d8, eine Plattform) und für die Signatur `python3` + `openssl`.
 */
import org.gradle.api.attributes.Attribute

val manifest = groovy.json.JsonSlurper().parse(file("plugin.json")) as Map<*, *>
val pluginId: String = manifest["id"] as String
val pluginApiVersion: Int = (manifest["apiVersion"] as? Number)?.toInt() ?: 1
val isAndroidLibrary = plugins.hasPlugin("com.android.library")
val compileTaskName = if (isAndroidLibrary) "compileReleaseKotlin" else "compileKotlin"
// AGP 9 (eingebautes Kotlin) legt die Klassen unter intermediates/built_in_kotlinc ab, ältere AGP unter tmp/kotlin-classes.
val kotlinClasses = layout.buildDirectory.dir(
    when {
        !isAndroidLibrary -> "classes/kotlin/main"
        else -> "intermediates/built_in_kotlinc/release/compileReleaseKotlin/classes"
    }
)
val dexDir = layout.buildDirectory.dir("plugin-dex")
val stageDir = layout.buildDirectory.dir("plugin-stage")
val outDir = rootProject.layout.projectDirectory.dir(
    (findProperty("pluginOutDir") as? String) ?: "plugins/code/out/${project.name}",
)
val archiveName = (findProperty("pluginArchiveName") as? String) ?: "$pluginId.zip"
val unpackedCopy = findProperty("pluginUnpackedCopy") == true

val pluginLib = configurations.maybeCreate("pluginLib").apply {
    isCanBeConsumed = false
    isCanBeResolved = true
    isTransitive = true
    attributes { attribute(Usage.USAGE_ATTRIBUTE, objects.named(Usage::class.java, Usage.JAVA_RUNTIME)) }
}
// Bibliotheken sollen kompilierbar sein, ohne dass das Plugin sie doppelt deklarieren muss.
configurations.matching { it.name == "compileOnly" }.configureEach { extendsFrom(pluginLib) }
val libDexDir = layout.buildDirectory.dir("plugin-lib-dex")
val libJarDir = layout.buildDirectory.dir("plugin-lib")

val dexPluginLibs = tasks.register<Exec>("dexPluginLibs") {
    group = "codeforge plugin"
    description = "Dext die mitgelieferten Bibliotheken (Konfiguration pluginLib)."
    val jars = pluginLib.incoming.artifacts.artifactFiles
    inputs.files(jars)
    outputs.dir(libDexDir)
    onlyIf { !jars.isEmpty }
    val androidHome = System.getenv("ANDROID_HOME") ?: System.getenv("ANDROID_SDK_ROOT")
    doFirst {
        requireNotNull(androidHome) { "ANDROID_HOME oder ANDROID_SDK_ROOT muss gesetzt sein." }
        val out = libDexDir.get().asFile.apply { deleteRecursively(); mkdirs() }
        val buildTools = file("$androidHome/build-tools").listFiles()?.filter { File(it, "d8").isFile }?.maxByOrNull { it.name }
            ?: error("Keine Build-Tools mit d8 unter $androidHome/build-tools")
        val platformJar = file("$androidHome/platforms").listFiles()?.sortedBy { it.name }?.lastOrNull()?.let { File(it, "android.jar") }
        val args = mutableListOf(File(buildTools, "d8").absolutePath, "--release", "--min-api", "26", "--output", out.absolutePath)
        platformJar?.takeIf { it.isFile }?.let { args += listOf("--lib", it.absolutePath) }
        args += jars.files.map { it.absolutePath }
        commandLine(args)
    }
}

val packPluginLibs = tasks.register<Zip>("packPluginLibs") {
    dependsOn(dexPluginLibs)
    val jars = pluginLib.incoming.artifacts.artifactFiles
    onlyIf { !jars.isEmpty }
    from(libDexDir) { include("classes*.dex") }
    from(jars.elements.map { files -> files.map { zipTree(it.asFile) } }) {
        exclude("**/*.class", "module-info.class", "META-INF/versions/**", "META-INF/MANIFEST.MF")
        exclude("META-INF/*.SF", "META-INF/*.RSA", "META-INF/*.DSA", "META-INF/*.EC")
    }
    duplicatesStrategy = DuplicatesStrategy.EXCLUDE
    archiveFileName.set("runtime.jar")
    destinationDirectory.set(libJarDir)
    isPreserveFileTimestamps = false
    isReproducibleFileOrder = true
}

val dexPluginClasses = tasks.register<Exec>("dexPluginClasses") {
    group = "codeforge plugin"
    description = "Dext die eigenen Klassen des Plugins (d8)."
    dependsOn(compileTaskName)
    inputs.dir(kotlinClasses)
    outputs.dir(dexDir)
    val androidHome = System.getenv("ANDROID_HOME") ?: System.getenv("ANDROID_SDK_ROOT")
    // Klassen des Compile-Classpaths (bei Android die entpackten AARs), damit d8 Lambdas und Schnittstellen auflöst.
    val classpath = if (isAndroidLibrary) {
        configurations.named("releaseCompileClasspath").map { cfg ->
            cfg.incoming.artifactView {
                attributes { attribute(Attribute.of("artifactType", String::class.java), "android-classes-jar") }
            }.files
        }
    } else {
        configurations.named("compileClasspath").map { it as FileCollection }
    }
    doFirst {
        requireNotNull(androidHome) { "ANDROID_HOME oder ANDROID_SDK_ROOT muss gesetzt sein." }
        val out = dexDir.get().asFile.apply { deleteRecursively(); mkdirs() }
        val buildTools = file("$androidHome/build-tools").listFiles()?.filter { File(it, "d8").isFile }?.maxByOrNull { it.name }
            ?: error("Keine Build-Tools mit d8 unter $androidHome/build-tools")
        val platformJar = file("$androidHome/platforms").listFiles()?.sortedBy { it.name }?.lastOrNull()?.let { File(it, "android.jar") }
        val classes = fileTree(kotlinClasses).matching { include("**/*.class") }.files
        check(classes.isNotEmpty()) { "Keine .class-Dateien unter ${kotlinClasses.get().asFile}" }
        val args = mutableListOf(File(buildTools, "d8").absolutePath, "--release", "--min-api", "26", "--output", out.absolutePath)
        platformJar?.takeIf { it.isFile }?.let { args += listOf("--lib", it.absolutePath) }
        classpath.get().files.filter { it.exists() }.forEach { args += listOf("--classpath", it.absolutePath) }
        args += classes.map { it.absolutePath }
        commandLine(args)
    }
}

val stagePlugin = tasks.register<Sync>("stagePlugin") {
    dependsOn(dexPluginClasses, packPluginLibs)
    from(projectDir) { include("plugin.json", "README.md") }
    from(dexDir) { include("classes.dex") }
    from(libJarDir) {
        include("runtime.jar")
        into("libs")
    }
    into(stageDir)
    doLast {
        val stage = stageDir.get().asFile
        // Herkunft (wie scripts/build_info.py): letzter Commit des Plugin-Ordners.
        fun git(vararg a: String) = runCatching {
            ProcessBuilder("git", *a).directory(projectDir).redirectErrorStream(true).start().inputStream.bufferedReader().readText().trim()
        }.getOrDefault("")
        val (commit, date) = git("log", "-1", "--format=%h|%cI", "--", projectDir.absolutePath).split("|")
            .let { it.getOrElse(0) { "" } to it.getOrElse(1) { "" } }
        val dirty = git("status", "--porcelain", "--", projectDir.absolutePath).isNotEmpty()
        File(stage, "build-info.json").writeText(
            """{"commit": "${commit.ifEmpty { "unknown" }}", "dirty": $dirty, "builtAt": "$date", "builder": "gradle", "apiVersion": $pluginApiVersion}""" + "\n",
        )
        System.getenv("CF_PLUGIN_SIGNING_KEY")?.takeIf { File(it).isFile }?.let { key ->
            val sign = rootProject.file("scripts/plugin-sign.py").absolutePath
            val p = ProcessBuilder("python3", sign, stage.absolutePath, key).inheritIO().start()
            check(p.waitFor() == 0) { "Signieren fehlgeschlagen" }
        }
    }
}

val packagePlugin = tasks.register<Zip>("packagePlugin") {
    group = "codeforge plugin"
    description = "Baut das installierbare Plugin-ZIP."
    dependsOn(stagePlugin)
    from(stageDir)
    archiveFileName.set(archiveName)
    destinationDirectory.set(outDir)
    isPreserveFileTimestamps = false
    isReproducibleFileOrder = true
    if (unpackedCopy) {
        doLast {
            copy {
                from(stageDir) { include("plugin.json", "classes.dex") }
                into(outDir)
            }
        }
    }
}
