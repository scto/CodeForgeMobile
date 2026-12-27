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
    ":templates:code-plugin",
    ":examples:guide-commit-notes",

    // Code-Plugins (API 4, sideload): code-plugins/<name>, Paket: ./gradlew :code-plugins:<name>:packagePlugin
    ":code-plugins:markdown-preview",
    ":code-plugins:web-preview",
    ":code-plugins:data-viewer",
    ":code-plugins:sqlite-viewer",
    ":code-plugins:script-tasks",
    ":code-plugins:rest-client",
    ":code-plugins:gradle-tasks",
    ":code-plugins:python-tests",
    ":code-plugins:text-tools",
    ":code-plugins:session-stats",
    ":code-plugins:ide-showcase",
    ":code-plugins:string-editor",
    ":code-plugins:hex-editor",
    ":code-plugins:error-lens",
    ":code-plugins:git-blame",
    ":code-plugins:gitlens",
    ":code-plugins:todo-tree",
    ":code-plugins:composable-map",
    ":code-plugins:editorconfig",
    ":code-plugins:local-history",
    ":code-plugins:bookmarks",
    ":code-plugins:path-intellisense",
    ":code-plugins:auto-rename-tag",
    ":code-plugins:image-gallery",
    ":code-plugins:adb-wireless",
    ":code-plugins:github-actions",
    ":code-plugins:mermaid-preview",
    ":code-plugins:git-graph",
    ":code-plugins:code-runner",
    ":code-plugins:conventional-commits",
    ":code-plugins:archive-viewer",
    ":code-plugins:pdf-viewer",
    ":code-plugins:office-viewer",
    ":code-plugins:media-viewer",
    ":code-plugins:svg-tools",
    ":code-plugins:design-studio",
    ":code-plugins:plantuml-preview",
    ":code-plugins:flutter-generators",
    ":code-plugins:arb-editor",
    ":code-plugins:pubspec-assist",
    ":code-plugins:better-comments",
    ":code-plugins:todo-highlight",
    ":code-plugins:rainbow-brackets",
    ":code-plugins:indent-rainbow",
    ":code-plugins:blockman",
    ":code-plugins:project-manager",
    ":code-plugins:drawio-editor",
    ":code-plugins:version-lens",
    ":code-plugins:lint-reports",
    ":code-plugins:coverage-gutters",
    ":code-plugins:json-to-code",
    ":code-plugins:git-file-history",
    ":code-plugins:log-helper",
    ":code-plugins:partial-diff",
    ":code-plugins:regex-tester",
    ":code-plugins:markdown-tools",
    ":code-plugins:project-colors",
    ":code-plugins:paste-image",
    ":code-plugins:sftp-sync",
    ":code-plugins:github-prs",
)

// Beispiel-Plugin aus dem Plugin-Leitfaden (docs/plugins/beispiele.md) liegt unter examples/guide/
project(":examples:guide-commit-notes").projectDir = file("examples/guide/commit-notes")
