// Compose Preview (compose-ai-tools, Yuri Schimke) – Init-Skript aus compose-preview-vscode (src/initScript.ts),
// Apache License 2.0, unverändert erzeugt mit Plugin-Version 2.104.0. Von CodeForge Mobile beim Rendern nach
// .gradle/codeforge/ geschrieben und mit --init-script übergeben.
// Compose Preview auto-inject init script.
//
// Materialised by the Compose Preview VS Code extension and passed via
// --init-script on every Gradle invocation the extension makes. Applies
// ee.schimke.composeai.preview (version pinned to 2.104.0) to every
// project that already applies com.android.application,
// com.android.library, or org.jetbrains.compose — so consumers don't have
// to edit their build files.
//
// Application uses pluginManager.withPlugin(...) (not afterEvaluate) so
// AGP finalizeDsl / onVariants callbacks register before the DSL lock.
//
// Pre-applied detection is *per project*: for each subproject whose build
// file declares the plugin with a version — either literal
// `id("...") version "..."` or via `alias(libs.plugins.<x>)` where the
// version catalog maps <x> to this plugin id — we skip the buildscript
// classpath injection for that project. Gradle's plugins {} DSL rejects
// `id(...) version "..."` when the same plugin is also on the buildscript
// classpath ("the plugin is already on the classpath with an unknown
// version, so compatibility cannot be checked"), and the user's own
// declaration provides resolution via plugin marker repos. Projects that
// don't declare the plugin themselves still get the buildscript classpath
// injection so the withPlugin / pluginManager.apply path can find the
// plugin class — this is what mixed-shape multi-module projects need
// (e.g. an `:app` module that applies the plugin via catalog alias, plus
// a sibling `:rc-components` android-library module that doesn't; the
// init script's withPlugin("com.android.library") hook fires in
// rc-components too and the plugin must be resolvable from its buildscript
// classpath). The withPlugin hooks in projects that already apply the
// plugin no-op via the plugins.hasPlugin(...) guard.
//
// `mavenLocal()` is added to the buildscript / settings repos automatically
// when `pluginVersion` ends in `-SNAPSHOT` — mirrors the CLI's AutoInject.kt
// behavior. The only place an unpublished SNAPSHOT plugin can live is
// `~/.m2` (`./gradlew publishToMavenLocal` against this repo), so a SNAPSHOT
// build that doesn't seed it is unusable. Released versions leave `~/.m2`
// alone: the plugin is on Plugin Portal / Maven Central, and widening the
// search surface to local snapshots would only invite version skew.
// `COMPOSE_PREVIEW_INIT_USE_MAVEN_LOCAL=1` still forces the seed on for
// non-SNAPSHOT runs.

// Gradle 9.3+ rejects adding to `buildscript.repositories` once
// `exclusiveContent { ... }` is declared in `settings.pluginManagement
// .repositories` (directly, or shared via `listOf(repositories,
// dependencyResolutionManagement.repositories).forEach` — the Confetti shape;
// issue #1482). So in that shape a module without its own `buildscript {
// repositories { ... } }` has no repository to resolve our classpath
// coordinate from. Rather than drop auto-inject there (which silently left
// e.g. Confetti's `:androidApp` plugin-less), we resolve the plugin's
// classpath through the project's own (settings-managed) repositories via a
// detached configuration and inject the resolved JARs with `classpath(files(
// ...))` — that lands the plugin on the module's OWN buildscript classloader,
// alongside AGP (unlike an initscript/settings/parent classloader, which
// can't see AGP types — the reason the `initscript { classpath }` route was
// reverted in #1483), and never touches `buildscript.repositories`.

import org.gradle.api.configuration.BuildFeatures
import org.gradle.kotlin.dsl.support.serviceOf

val pluginVersion = "2.104.0"
val useMavenLocal = pluginVersion.endsWith("-SNAPSHOT") ||
    System.getenv("COMPOSE_PREVIEW_INIT_USE_MAVEN_LOCAL") == "1"

var composeAiPreviewPreAppliedDirs: Set<java.io.File> = emptySet()
var composeAiPreviewSettingsHasExclusiveContent: Boolean = false
var composeAiPreviewProjectsWithOwnBuildscriptRepos: Set<java.io.File> = emptySet()

fun composeAiPreviewCatalogAccessors(rootDir: java.io.File): List<Regex> {
    val catalog = java.io.File(rootDir, "gradle/libs.versions.toml")
    if (!catalog.isFile) return emptyList()
    val text = runCatching { catalog.readText() }.getOrNull() ?: return emptyList()
    val pluginsHeader = Regex("(?m)^\\[plugins\\]\\s*$").find(text) ?: return emptyList()
    val sectionStart = pluginsHeader.range.last + 1
    val nextSection = Regex("(?m)^\\[").find(text, sectionStart)
    val section = text.substring(sectionStart, nextSection?.range?.first ?: text.length)
    val entryRe = Regex(
        "(?m)^[ \\t]*([A-Za-z0-9_.\\-]+)\\s*=\\s*(?:" +
            "\\{[^}]*\\bid\\s*=\\s*\"ee\\.schimke\\.composeai\\.preview\"[^}]*\\}|" +
            "\"ee\\.schimke\\.composeai\\.preview(?::[^\"]*)?\"" +
            ")"
    )
    return entryRe.findAll(section).map { match ->
        val accessor = match.groupValues[1].replace(Regex("[-_]"), ".")
        Regex("\\blibs\\s*\\.\\s*plugins\\s*\\.\\s*" + Regex.escape(accessor) + "\\b")
    }.toList()
}

// Strips // line comments and /* */ block comments before the regex match so a
// commented-out example like `// id("ee.schimke.composeai.preview") version "..."`
// (or `// alias(libs.plugins.compose.preview)`) doesn't get treated as a real
// declaration and disable classpath injection for projects that actually need
// auto-inject. String-literal tracking is intentionally out of scope — Gradle
// scripts rarely embed a comment-prefix in a string in a way that matters here.
fun composeAiPreviewStripComments(source: String): String {
    val sb = StringBuilder(source.length)
    var i = 0
    while (i < source.length) {
        val c = source[i]
        val next = source.getOrNull(i + 1)
        if (c == '/' && next == '/') {
            val newline = source.indexOf('\n', i)
            if (newline < 0) break
            i = newline
        } else if (c == '/' && next == '*') {
            val end = source.indexOf("*/", i + 2)
            i = if (end < 0) source.length else end + 2
        } else {
            sb.append(c)
            i++
        }
    }
    return sb.toString()
}

fun scanForComposeAiPreviewDeclaration(
    rootDir: java.io.File,
    projectDirs: List<java.io.File>,
): Set<java.io.File> {
    val catalogAccessors = composeAiPreviewCatalogAccessors(rootDir)
    val literalVersionedRe = Regex(
        "\\bid\\s*[(\\s]\\s*[\"']ee\\.schimke\\.composeai\\.preview[\"']\\s*\\)?\\s*(?:\\.\\s*)?version\\b"
    )
    val declared = LinkedHashSet<java.io.File>()
    for (dir in projectDirs) {
        for (name in listOf("build.gradle.kts", "build.gradle")) {
            val buildFile = java.io.File(dir, name)
            if (!buildFile.isFile) continue
            val raw = runCatching { buildFile.readText() }.getOrNull() ?: continue
            val text = composeAiPreviewStripComments(raw)
            if (literalVersionedRe.containsMatchIn(text)) {
                declared.add(dir)
                break
            }
            if (catalogAccessors.any { it.containsMatchIn(text) }) {
                declared.add(dir)
                break
            }
        }
    }
    return declared
}

// Text-based detector for `exclusiveContent` inside a `pluginManagement { repositories { ... } }`
// block (directly or via the Confetti-style `listOf(repositories, dependencyResolutionManagement
// .repositories).forEach` pattern). Used to skip the buildscript injection altogether when
// Gradle 9.3+'s exclusiveContent-vs-buildscript-repos validation would otherwise fire.
fun composeAiPreviewSettingsDeclaresExclusiveContent(settingsDir: java.io.File): Boolean {
    val candidates = listOf(
        java.io.File(settingsDir, "settings.gradle.kts"),
        java.io.File(settingsDir, "settings.gradle"),
    )
    for (file in candidates) {
        if (!file.isFile) continue
        val raw = runCatching { file.readText() }.getOrNull() ?: continue
        val text = composeAiPreviewStripComments(raw)
        if (!Regex("\\bexclusiveContent\\b").containsMatchIn(text)) continue
        var i = 0
        while (i < text.length) {
            val match = Regex("\\bpluginManagement\\b").find(text, i) ?: break
            var j = match.range.last + 1
            while (j < text.length && text[j].isWhitespace()) j++
            if (j >= text.length || text[j] != '{') {
                i = match.range.last + 1
                continue
            }
            var depth = 1
            var k = j + 1
            while (k < text.length && depth > 0) {
                when (text[k]) {
                    '{' -> depth++
                    '}' -> depth--
                }
                k++
            }
            val blockEnd = if (depth == 0) k - 1 else text.length
            val block = text.substring(j + 1, blockEnd)
            if (Regex("\\bexclusiveContent\\b").containsMatchIn(block)) return true
            i = blockEnd + 1
        }
    }
    return false
}

// Returns project directories that declare their own `buildscript { repositories { ... } }`
// block. Used in the exclusiveContent branch to decide where our classpath dep can possibly
// resolve — modules without their own buildscript repos can't resolve it and would crash
// the whole Tooling API query at configuration time.
fun scanForProjectsWithBuildscriptRepos(
    projectDirs: List<java.io.File>,
): Set<java.io.File> {
    val declared = LinkedHashSet<java.io.File>()
    for (dir in projectDirs) {
        for (name in listOf("build.gradle.kts", "build.gradle")) {
            val buildFile = java.io.File(dir, name)
            if (!buildFile.isFile) continue
            val raw = runCatching { buildFile.readText() }.getOrNull() ?: continue
            val text = composeAiPreviewStripComments(raw)
            var i = 0
            var found = false
            while (i < text.length && !found) {
                val match = Regex("\\bbuildscript\\b").find(text, i) ?: break
                var j = match.range.last + 1
                while (j < text.length && text[j].isWhitespace()) j++
                if (j >= text.length || text[j] != '{') {
                    i = match.range.last + 1
                    continue
                }
                var depth = 1
                var k = j + 1
                while (k < text.length && depth > 0) {
                    when (text[k]) {
                        '{' -> depth++
                        '}' -> depth--
                    }
                    k++
                }
                val blockEnd = if (depth == 0) k - 1 else text.length
                val block = text.substring(j + 1, blockEnd)
                if (Regex("\\brepositories\\b").containsMatchIn(block)) {
                    declared.add(dir)
                    found = true
                }
                i = blockEnd + 1
            }
            if (found) break
        }
    }
    return declared
}

// Skip composite-included builds entirely — both the settings scan and the `allprojects`
// injection. The init script is evaluated once per build in a composite (root + each
// `includeBuild(...)`), so without this guard `allprojects { buildscript { repositories { ... } } }`
// fires for the included build's projects too. That breaks any included build whose
// `pluginManagement.repositories` declares `exclusiveContent { ... }`: Gradle 9.3+ rejects
// adding to `buildscript.repositories` once exclusiveContent is in
// `settings.pluginManagement.repositories` (e.g. Confetti's `:build-logic`). Included builds in
// this pattern are conventionally plugin builds (`build-logic`, `gradle-conventions`) that don't
// host `@Preview` composables, so injecting the plugin classpath there is unnecessary — and the
// existing pre-applied scan only walks the *root* build's project hierarchy anyway, so
// included-build projects were never tracked. An included build's `Gradle` instance has a
// non-null `parent`; the root build's is `null`.
val composeAiPreviewIsIncludedBuild = gradle.parent != null

gradle.settingsEvaluated {
    if (composeAiPreviewIsIncludedBuild) return@settingsEvaluated

    // The `allprojects { buildscript { … } }` injection below is a cross-project configuration
    // that Isolated Projects forbids ("Project ':' cannot access 'Project.buildscript' … via
    // 'allprojects'"), so auto-inject can't run under IP. settingsEvaluated fires before that
    // violation, so this is the one place a warning is reliably delivered to the user.
    val composeAiPreviewIpActive =
        runCatching { gradle.serviceOf<BuildFeatures>().isolatedProjects.active.get() }
            .getOrDefault(false)
    if (composeAiPreviewIpActive) {
        logger.warn(
            "compose-preview: Isolated Projects is enabled " +
                "(org.gradle.unsafe.isolated-projects=true). Auto-inject configures projects via " +
                "`allprojects { }`, which Isolated Projects rejects, so discovery/render will fail. " +
                "Disable Isolated Projects for compose-preview runs " +
                "(e.g. -Dorg.gradle.unsafe.isolated-projects=false), or apply " +
                "id(\"ee.schimke.composeai.preview\") manually in each module's build script."
        )
    }

    val projectDirs = mutableListOf<java.io.File>()
    fun collect(descriptor: org.gradle.api.initialization.ProjectDescriptor) {
        projectDirs.add(descriptor.projectDir)
        descriptor.children.forEach { collect(it) }
    }
    collect(rootProject)
    composeAiPreviewPreAppliedDirs = scanForComposeAiPreviewDeclaration(rootDir, projectDirs)
    composeAiPreviewSettingsHasExclusiveContent =
        composeAiPreviewSettingsDeclaresExclusiveContent(settingsDir)
    if (composeAiPreviewSettingsHasExclusiveContent) {
        composeAiPreviewProjectsWithOwnBuildscriptRepos =
            scanForProjectsWithBuildscriptRepos(projectDirs)
    }

    // When opting into mavenLocal, also seed it at the settings level so the renderer-android AAR
    // and any other ee.schimke.composeai:* runtime artifacts resolve from ~/.m2 alongside the
    // plugin classpath. Consumers with `RepositoriesMode.FAIL_ON_PROJECT_REPOS` refuse per-project
    // repos, so settings-level seeding is the only path that survives. pluginManagement.repositories
    // .mavenLocal() covers the catalog-alias / literal-`id(...) version "..."` case where resolution
    // goes through the plugins DSL instead of our buildscript classpath injection.
    //
    // Gradle only auto-adds the default Plugin Portal when `pluginManagement.repositories` is empty
    // after settings evaluation — once we explicitly add `mavenLocal()` the list is non-empty and
    // the default is suppressed, so restore the defaults explicitly when the build didn't declare
    // any plugin repos of its own.
    if (useMavenLocal) {
        val seedPluginDefaults = pluginManagement.repositories.isEmpty()
        pluginManagement.repositories.mavenLocal()
        if (seedPluginDefaults) {
            pluginManagement.repositories.gradlePluginPortal()
            pluginManagement.repositories.mavenCentral()
            pluginManagement.repositories.google()
        }
        dependencyResolutionManagement.repositories.mavenLocal()
    }
}

// Resolves the compose-preview plugin's buildscript classpath — the plugin
// marker, its implementation JAR, and their transitive deps — through THIS
// project's own repositories (the settings-level dependencyResolutionManagement
// repos in the exclusiveContent shape, where `mavenLocal()` / the plugin repo
// were seeded above). Returned as raw files so the caller can inject them via
// `buildscript { dependencies { classpath(files(...)) } }` WITHOUT adding to
// `buildscript.repositories` — the add Gradle 9.3+ forbids under exclusiveContent
// (#1482). A detached configuration resolves against the project's repository
// handler, so it is unaffected by that validation. Empty set on any resolution
// failure (e.g. a released plugin whose coordinate isn't in the consumer's
// project repos) so the caller degrades to a no-op instead of crashing the
// Tooling API model query.
var composeAiPreviewCachedPluginClasspath: Set<java.io.File>? = null

fun org.gradle.api.Project.composeAiPreviewResolvePluginClasspath(): Set<java.io.File> {
    // The resolved classpath is identical across every module (same coordinate,
    // same settings-managed repos), so memoise the first successful resolution
    // and reuse it — a large multi-module build then resolves once, not once
    // per Android module. Only cache on success so a module that transiently
    // can't resolve doesn't poison the memo.
    composeAiPreviewCachedPluginClasspath?.let { return it }
    val composeAiPreviewMarker =
        dependencies.create(
            "ee.schimke.composeai.preview:ee.schimke.composeai.preview.gradle.plugin:$pluginVersion"
        )
    val composeAiPreviewResolved =
        runCatching {
            configurations.detachedConfiguration(composeAiPreviewMarker).files.toSet()
        }.getOrDefault(emptySet())
    if (composeAiPreviewResolved.isNotEmpty()) {
        composeAiPreviewCachedPluginClasspath = composeAiPreviewResolved
    }
    return composeAiPreviewResolved
}

allprojects {
    if (composeAiPreviewIsIncludedBuild) return@allprojects

    // In the exclusiveContent shape, Gradle 9.3+ rejects *adding* to
    // buildscript.repositories (#1482), so a module without its own `buildscript {
    // repositories { ... } }` can't resolve our classpath coordinate. For those
    // modules resolve the plugin classpath ourselves (through the project's
    // settings-managed repos) and inject the files — see
    // composeAiPreviewResolvePluginClasspath above. Modules that DO declare their
    // own buildscript repos still take the plain coordinate path below (their
    // repos resolve it).
    val composeAiPreviewNeedsResolvedClasspathInject =
        composeAiPreviewSettingsHasExclusiveContent &&
            projectDir !in composeAiPreviewProjectsWithOwnBuildscriptRepos

    // Gradle inherits a project's buildscript classpath into its subprojects' `plugins { }`
    // resolution, so injecting the plugin onto an ANCESTOR of a module that applies it via the
    // versioned plugins DSL (`id("...") version "..."` / `alias(libs.plugins.<x>)`) makes that
    // subproject fail with "the plugin is already on the classpath with an unknown version" — which
    // sinks its configuration and makes the CLI/VS Code model query return zero modules (issue
    // #1855). Skip injection (and the apply hooks) for any project that has a pre-applied
    // descendant — the root especially — since that classpath is the one that leaks in.
    val composeAiPreviewHasPreAppliedDescendant =
        subprojects.any { it.projectDir in composeAiPreviewPreAppliedDirs }

    val composeAiPreviewIsPreApplied = projectDir in composeAiPreviewPreAppliedDirs

    if (!composeAiPreviewIsPreApplied && !composeAiPreviewHasPreAppliedDescendant) {
        if (composeAiPreviewNeedsResolvedClasspathInject) {
            // exclusiveContent + no own buildscript repos: resolve + inject files()
            // so the plugin lands on this module's buildscript classloader without
            // touching buildscript.repositories. Empty means we couldn't resolve it
            // (e.g. released plugin not in the consumer's repos) — degrade to a
            // no-op, exactly as this branch did before it learned to inject.
            val composeAiPreviewClasspath = composeAiPreviewResolvePluginClasspath()
            if (composeAiPreviewClasspath.isEmpty()) return@allprojects
            val composeAiPreviewClasspathFiles = files(composeAiPreviewClasspath)
            buildscript {
                dependencies {
                    add("classpath", composeAiPreviewClasspathFiles)
                }
            }
        } else {
            buildscript {
                // Only add repositories when the settings don't declare
                // exclusiveContent — Gradle 9.3+ rejects the add otherwise (#1482).
                // In the exclusiveContent-with-own-repos case the module's own
                // buildscript repositories resolve the coordinate.
                if (!composeAiPreviewSettingsHasExclusiveContent) {
                    repositories {
                        gradlePluginPortal()
                        mavenCentral()
                        google()
                        if (useMavenLocal) mavenLocal()
                    }
                }
                dependencies {
                    add(
                        "classpath",
                        "ee.schimke.composeai.preview:ee.schimke.composeai.preview.gradle.plugin:$pluginVersion",
                    )
                }
            }
        }
    }

    // Skip the apply hooks only for an ancestor of a pre-applied module (its
    // injection was skipped above, and applying here would leak into the
    // descendant's classpath). A pre-applied module keeps its hooks — they no-op
    // via the hasPlugin guard.
    if (composeAiPreviewHasPreAppliedDescendant && !composeAiPreviewIsPreApplied) {
        return@allprojects
    }

    fun applyComposeAiPreview() {
        if (plugins.hasPlugin("ee.schimke.composeai.preview")) return
        pluginManager.apply("ee.schimke.composeai.preview")
    }

    pluginManager.withPlugin("com.android.application") { applyComposeAiPreview() }
    pluginManager.withPlugin("com.android.library") { applyComposeAiPreview() }
    pluginManager.withPlugin("org.jetbrains.compose") { applyComposeAiPreview() }
}

// ---- CodeForge-Ergänzung: genaue Vorschau mit glibc-Java (Prototyp) --------------------------------------------
// Robolectrics native Laufzeit (libandroid_runtime.so) ist für glibc-Linux gebaut; das Java von Termux (bionic) lädt
// sie nicht („libdl.so.2 not found“). Ist die Linux-Laufzeit installiert (`codeforge-env install preview-glibc`),
// laufen die Render-Tasks mit deren Java. Abschalten: Umgebungsvariable CODEFORGE_PREVIEW_GLIBC=0.
val codeforgePreviewGlibcJava: java.io.File? = listOfNotNull(
    System.getenv("PREFIX")?.let { java.io.File(it) },
    gradle.gradleUserHomeDir.parentFile?.parentFile?.resolve("usr"),
).map { it.resolve("opt/preview-glibc/bin/java") }
    .firstOrNull { it.canExecute() }
    ?.takeIf { System.getenv("CODEFORGE_PREVIEW_GLIBC") != "0" }
if (codeforgePreviewGlibcJava != null && !composeAiPreviewIsIncludedBuild) {
    gradle.projectsEvaluated {
        allprojects {
            // Eigener JavaLauncher statt `executable`: Mit Toolchain (z. B. jvmToolchain(17)) lehnt Gradle ein abweichendes
            // `executable` ab („Toolchain from executable property does not match …“). Das Linux-JRE ist Java 21 und
            // führt Klassen bis Version 21 aus.
            val home = layout.projectDirectory.dir(codeforgePreviewGlibcJava.parentFile.parentFile.absolutePath)
            val exe = layout.projectDirectory.file(codeforgePreviewGlibcJava.absolutePath)
            val meta = object : org.gradle.jvm.toolchain.JavaInstallationMetadata {
                override fun getLanguageVersion() = org.gradle.jvm.toolchain.JavaLanguageVersion.of(21)
                override fun getJavaRuntimeVersion() = "21"
                override fun getJvmVersion() = "21"
                override fun getVendor() = "Eclipse Adoptium (CodeForge glibc)"
                override fun getInstallationPath(): org.gradle.api.file.Directory = home
                override fun isCurrentJvm() = false
            }
            val launcher = object : org.gradle.jvm.toolchain.JavaLauncher {
                override fun getMetadata() = meta
                override fun getExecutablePath(): org.gradle.api.file.RegularFile = exe
            }
            tasks.withType(org.gradle.api.tasks.testing.Test::class.java)
                .matching { it.name.startsWith("composePreview") }
                .configureEach {
                    // Schon festgelegt (von einem anderen Plugin gelesen)? Dann nicht den ganzen Build abbrechen.
                    runCatching { javaLauncher.set(launcher) }
                        .onFailure { logger.warn("CodeForge: glibc-Java für $path nicht gesetzt: ${it.message}") }
                    // glibc von Termux hat feste Termux-Pfade: user.home wäre /data/data/com.termux/files/home (Robolectric
                    // legt dort ~/.m2 an → „Couldn't create repository directory“), DNS sucht resolv.conf im Termux-Präfix.
                    val cfHome = System.getenv("HOME") ?: gradle.gradleUserHomeDir.parentFile.absolutePath
                    systemProperty("user.home", cfHome)
                    environment("HOME", cfHome)
                    doFirst {
                        val tmp = temporaryDir.absolutePath
                        systemProperty("java.io.tmpdir", tmp)
                        environment("TMPDIR", tmp)
                        // Maven Central leitet große JARs (android-all) per 302 auf gcp.mirrors.maven.org um.
                        val repoHosts = listOf(
                            "repo1.maven.org", "repo.maven.apache.org", "gcp.mirrors.maven.org", "maven.google.com", "dl.google.com"
                        ) +
                            listOfNotNull(
                                (systemProperties["robolectric.dependency.repo.url"] as? String)
                                    ?.let { runCatching { java.net.URI(it).host }.getOrNull() }
                            )
                        val lines = repoHosts.distinct().flatMap { host ->
                            runCatching { java.net.InetAddress.getAllByName(host).map { "${it.hostAddress} $host" } }
                                .getOrDefault(emptyList())
                        }
                        if (lines.isNotEmpty()) {
                            val hosts = java.io.File(temporaryDir, "hosts")
                            hosts.writeText((listOf("127.0.0.1 localhost", "::1 localhost") + lines).joinToString("\n", postfix = "\n"))
                            systemProperty("jdk.net.hosts.file", hosts.absolutePath)
                        } else {
                            logger.warn("CodeForge: keine Namensauflösung – Robolectric findet android-all nur in ~/.m2")
                        }
                        logger.lifecycle("CodeForge: $path läuft mit glibc-Java (${codeforgePreviewGlibcJava.absolutePath}), Home $cfHome")
                    }
                }
        }
    }
}
