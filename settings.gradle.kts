pluginManagement {
    // Convention-Plugins (codeforge.*) — siehe build-logic/README.md
    includeBuild("build-logic")
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        // sora-editor aus dem Fork mit Code-Folding (third_party/sora-editor/README.md)
        maven {
            url = uri(rootDir.resolve("third_party/sora-editor/maven"))
            content { includeGroup("io.github.rosemoe") }
        }
        google()
        mavenCentral()
        maven { url = uri("https://repo.gradle.org/gradle/libs-releases") }
    }
}

rootProject.name = "CodeForgeMobile"

include(
    ":app",

    ":core:resources",
    ":core:designsystem",
    ":core:ui",
    ":core:common",
    ":core:data",
    ":core:domain",
    ":core:datastore",
    ":core:navigation",
    ":core:testing",

    ":feature:onboarding",
    ":feature:welcome",
    ":feature:projectwizard",
    ":feature:editor",
    ":feature:composepreview",
    ":feature:filetree",
    ":feature:terminal",
    ":feature:sdkmanager",
    ":feature:layoutdesigner",
    ":feature:agent",
    ":feature:assetstudio",
    ":feature:themebuilder",
    ":feature:git",
    ":feature:plugins",
    ":feature:settings",
    ":feature:dependencyupdates",
    ":feature:dependencies",
    ":feature:search",
    ":feature:modulemaker",
    ":feature:hardcodedstrings",
    ":feature:build",
    ":feature:signing",
    ":feature:debug",
    ":feature:j2k",
    ":feature:projectsettings",
    ":feature:x2c",

    ":libs:terminal-engine",
    ":libs:gradle-tooling-bridge",
    ":libs:lsp-client",
    ":libs:debug-client",
    ":libs:template-engine",
    ":libs:plugin-api",
    ":libs:plugin-ui-api",
    ":libs:plugin-impl",
    ":libs:plugin-sandbox",

    // Projekt-Indexierung + Dependency-Updater (siehe docs/dev/indexierung-und-updater.md)
    ":libs:indexing-api",
    ":libs:indexing-impl",
    ":libs:command-palette-api",
    ":libs:command-palette-impl",
    ":libs:dependency-updater-api",
    ":libs:dependency-updater-impl",
    ":libs:code-tools",
    ":libs:actions-core",
    ":libs:hardcoded-strings",
    ":libs:agent",
    ":libs:mcp",
    ":libs:ai-client",
    ":libs:j2k",
    ":libs:x2c",
    ":libs:color-utilities",
    ":libs:theme-kit",
    ":libs:xedit-piecetable",
    ":libs:xedit-editor",
    ":libs:sweeteditor",
    ":libs:ui3-kit",

    // Termux-Vendoring (siehe docs/sub/TERMUX-PORTING.md) — :libs:terminal-engine nutzt
    // diese jetzt statt PRoot für die interaktive :feature:terminal-Session
    ":libs:termux-emulator",
    ":libs:termux-view",
    ":libs:termux-shared",
    ":libs:termux-app",

    // Eigenständige Beispiel-Plugins — bewusst NICHT von :app abhängig (siehe jeweilige
    // README.md), werden als ZIP über :feature:plugins sideloaded, nicht in die App
    // einkompiliert.
    ":plugins:templates:code-plugin",
    ":plugins:examples:guide-commit-notes",

    // Code-Plugins (API 4, sideload): plugins/code/<name>, Paket: ./gradlew :plugins:code:<name>:packagePlugin
    ":plugins:code:markdown-preview",
    ":plugins:code:web-preview",
    ":plugins:code:data-viewer",
    ":plugins:code:sqlite-viewer",
    ":plugins:code:script-tasks",
    ":plugins:code:rest-client",
    ":plugins:code:gradle-tasks",
    ":plugins:code:python-tests",
    ":plugins:code:text-tools",
    ":plugins:code:session-stats",
    ":plugins:code:ide-showcase",
    ":plugins:code:string-editor",
    ":plugins:code:hex-editor",
    ":plugins:code:error-lens",
    ":plugins:code:git-blame",
    ":plugins:code:gitlens",
    ":plugins:code:todo-tree",
    ":plugins:code:composable-map",
    ":plugins:code:editorconfig",
    ":plugins:code:local-history",
    ":plugins:code:bookmarks",
    ":plugins:code:path-intellisense",
    ":plugins:code:auto-rename-tag",
    ":plugins:code:image-gallery",
    ":plugins:code:adb-wireless",
    ":plugins:code:github-actions",
    ":plugins:code:mermaid-preview",
    ":plugins:code:git-graph",
    ":plugins:code:code-runner",
    ":plugins:code:conventional-commits",
    ":plugins:code:archive-viewer",
    ":plugins:code:decompiler",
    ":plugins:code:recommendations",
    ":plugins:code:pdf-viewer",
    ":plugins:code:office-viewer",
    ":plugins:code:media-viewer",
    ":plugins:code:svg-tools",
    ":plugins:code:design-studio",
    ":plugins:code:plantuml-preview",
    ":plugins:code:flutter-generators",
    ":plugins:code:arb-editor",
    ":plugins:code:pubspec-assist",
    ":plugins:code:better-comments",
    ":plugins:code:todo-highlight",
    ":plugins:code:rainbow-brackets",
    ":plugins:code:indent-rainbow",
    ":plugins:code:blockman",
    ":plugins:code:project-manager",
    ":plugins:code:drawio-editor",
    ":plugins:code:version-lens",
    ":plugins:code:lint-reports",
    ":plugins:code:proguard-rules",
    ":plugins:code:coverage-gutters",
    ":plugins:code:json-to-code",
    ":plugins:code:git-file-history",
    ":plugins:code:log-helper",
    ":plugins:code:partial-diff",
    ":plugins:code:regex-tester",
    ":plugins:code:markdown-tools",
    ":plugins:code:project-colors",
    ":plugins:code:paste-image",
    ":plugins:code:sftp-sync",
    ":plugins:code:github-prs",
)

// Beispiel-Plugin aus dem Plugin-Leitfaden (docs/plugins/beispiele.md) liegt unter plugins/examples/guide/
project(":plugins:examples:guide-commit-notes").projectDir = file("plugins/examples/guide/commit-notes")
