# Modulgraph

Automatisch erzeugt mit `python3 scripts/gen-module-graph.py` — nicht von Hand ändern.

130 Module, 497 direkte Projektabhängigkeiten.

## Schichten (aggregiert)

```mermaid
flowchart TD
    app["App (1)"]
    feature["Feature-Module (26)"]
    core["Core (9)"]
    libs["Bibliotheken (libs) (31)"]
    plugins["Plugins (Code-Plugins, Beispiele, Vorlagen) (63)"]
    app -->|8| core
    app -->|26| feature
    app -->|16| libs
    core -->|8| libs
    feature -->|153| core
    feature -->|45| libs
    libs -->|34| core
    plugins -->|54| core
    plugins -->|110| libs
```

## Abhängigkeiten je Modul

### App

| Modul | hängt ab von |
|---|---|
| `:app` | `:core:common`, `:core:data`, `:core:datastore`, `:core:designsystem`, `:core:domain`, `:core:navigation`, `:core:resources`, `:core:ui`, `:feature:agent`, `:feature:assetstudio`, `:feature:build`, `:feature:composepreview`, `:feature:debug`, `:feature:dependencies`, `:feature:dependencyupdates`, `:feature:editor`, `:feature:filetree`, `:feature:git`, `:feature:hardcodedstrings`, `:feature:j2k`, `:feature:layoutdesigner`, `:feature:modulemaker`, `:feature:onboarding`, `:feature:plugins`, `:feature:projectsettings`, `:feature:projectwizard`, `:feature:sdkmanager`, `:feature:search`, `:feature:settings`, `:feature:signing`, `:feature:terminal`, `:feature:themebuilder`, `:feature:welcome`, `:feature:x2c`, `:libs:ai-client`, `:libs:command-palette-impl`, `:libs:dependency-updater-api`, `:libs:dependency-updater-impl`, `:libs:gradle-tooling-bridge`, `:libs:indexing-api`, `:libs:indexing-impl`, `:libs:lsp-client`, `:libs:plugin-api`, `:libs:plugin-impl`, `:libs:plugin-ui-api`, `:libs:template-engine`, `:libs:terminal-engine`, `:libs:termux-app`, `:libs:termux-shared`, `:libs:x2c` |

### Feature-Module

| Modul | hängt ab von |
|---|---|
| `:feature:onboarding` | `:core:datastore`, `:core:designsystem`, `:core:domain`, `:core:navigation`, `:core:resources`, `:core:ui`, `:libs:terminal-engine`, `:libs:termux-app` |
| `:feature:welcome` | `:core:common`, `:core:designsystem`, `:core:domain`, `:core:navigation`, `:core:resources`, `:core:ui` |
| `:feature:projectwizard` | `:core:datastore`, `:core:designsystem`, `:core:domain`, `:core:navigation`, `:core:resources`, `:core:testing`, `:core:ui`, `:libs:template-engine` |
| `:feature:editor` | `:core:datastore`, `:core:designsystem`, `:core:domain`, `:core:navigation`, `:core:resources`, `:core:testing`, `:core:ui`, `:libs:ai-client`, `:libs:code-tools`, `:libs:command-palette-api`, `:libs:debug-client`, `:libs:dependency-updater-api`, `:libs:indexing-api`, `:libs:lsp-client`, `:libs:plugin-api`, `:libs:plugin-ui-api`, `:libs:xedit-editor` |
| `:feature:composepreview` | `:core:common`, `:core:datastore`, `:core:designsystem`, `:core:domain`, `:core:navigation`, `:core:resources`, `:core:ui`, `:libs:terminal-engine` |
| `:feature:filetree` | `:core:common`, `:core:datastore`, `:core:designsystem`, `:core:domain`, `:core:navigation`, `:core:resources`, `:core:testing`, `:core:ui`, `:libs:indexing-api` |
| `:feature:terminal` | `:core:datastore`, `:core:designsystem`, `:core:domain`, `:core:navigation`, `:core:resources`, `:core:ui`, `:libs:terminal-engine` |
| `:feature:sdkmanager` | `:core:designsystem`, `:core:domain`, `:core:navigation`, `:core:resources`, `:core:ui` |
| `:feature:layoutdesigner` | `:core:designsystem`, `:core:domain`, `:core:navigation`, `:core:resources`, `:core:ui`, `:libs:indexing-api` |
| `:feature:agent` | `:core:designsystem`, `:core:domain`, `:core:navigation`, `:core:resources`, `:core:testing`, `:core:ui`, `:libs:agent`, `:libs:ai-client`, `:libs:indexing-api`, `:libs:mcp`, `:libs:terminal-engine` |
| `:feature:assetstudio` | `:core:designsystem`, `:core:domain`, `:core:resources`, `:core:ui` |
| `:feature:themebuilder` | `:core:common`, `:core:datastore`, `:core:designsystem`, `:core:domain`, `:core:navigation`, `:core:resources`, `:core:testing`, `:core:ui`, `:libs:theme-kit` |
| `:feature:git` | `:core:designsystem`, `:core:domain`, `:core:navigation`, `:core:resources`, `:core:testing`, `:core:ui` |
| `:feature:plugins` | `:core:designsystem`, `:core:domain`, `:core:navigation`, `:core:resources`, `:core:ui`, `:libs:plugin-api` |
| `:feature:settings` | `:core:common`, `:core:datastore`, `:core:designsystem`, `:core:domain`, `:core:navigation`, `:core:resources`, `:core:testing`, `:core:ui`, `:feature:plugins`, `:libs:ai-client`, `:libs:dependency-updater-api`, `:libs:terminal-engine`, `:libs:termux-shared` |
| `:feature:dependencyupdates` | `:core:navigation`, `:core:resources`, `:libs:dependency-updater-api`, `:libs:ui3-kit` |
| `:feature:dependencies` | `:core:common`, `:core:designsystem`, `:core:domain`, `:core:navigation`, `:core:resources`, `:core:testing`, `:core:ui`, `:libs:dependency-updater-api` |
| `:feature:search` | `:core:designsystem`, `:core:domain`, `:core:navigation`, `:core:resources`, `:core:ui`, `:libs:code-tools`, `:libs:indexing-api` |
| `:feature:modulemaker` | `:core:designsystem`, `:core:domain`, `:core:navigation`, `:core:resources`, `:core:ui`, `:libs:code-tools`, `:libs:indexing-api` |
| `:feature:hardcodedstrings` | `:core:designsystem`, `:core:domain`, `:core:navigation`, `:core:resources`, `:core:ui`, `:libs:hardcoded-strings` |
| `:feature:build` | `:core:designsystem`, `:core:domain`, `:core:navigation`, `:core:resources`, `:core:testing`, `:core:ui`, `:libs:indexing-api`, `:libs:terminal-engine` |
| `:feature:signing` | `:core:designsystem`, `:core:domain`, `:core:navigation`, `:core:resources`, `:core:testing`, `:core:ui`, `:libs:terminal-engine`, `:libs:termux-shared` |
| `:feature:debug` | `:core:designsystem`, `:core:domain`, `:core:navigation`, `:core:resources`, `:core:testing`, `:core:ui`, `:libs:debug-client` |
| `:feature:j2k` | `:core:designsystem`, `:core:domain`, `:core:navigation`, `:core:resources`, `:core:ui`, `:libs:indexing-api`, `:libs:j2k` |
| `:feature:projectsettings` | `:core:data`, `:core:designsystem`, `:core:domain`, `:core:navigation`, `:core:resources`, `:core:ui` |
| `:feature:x2c` | `:core:datastore`, `:core:designsystem`, `:core:domain`, `:core:navigation`, `:core:resources`, `:core:ui`, `:libs:indexing-api`, `:libs:x2c` |

### Core

| Modul | hängt ab von |
|---|---|
| `:core:resources` | – |
| `:core:designsystem` | `:core:datastore`, `:core:domain`, `:core:resources`, `:core:testing`, `:libs:theme-kit`, `:libs:ui3-kit` |
| `:core:ui` | `:core:resources`, `:libs:ui3-kit` |
| `:core:common` | – |
| `:core:data` | `:core:common`, `:core:domain`, `:core:resources`, `:core:testing`, `:libs:code-tools`, `:libs:dependency-updater-api`, `:libs:indexing-api` |
| `:core:domain` | `:core:common`, `:core:resources`, `:core:testing`, `:libs:j2k`, `:libs:x2c` |
| `:core:datastore` | `:core:common`, `:core:resources` |
| `:core:navigation` | – |
| `:core:testing` | `:core:resources` |

### Bibliotheken (libs)

| Modul | hängt ab von |
|---|---|
| `:libs:terminal-engine` | `:core:common`, `:core:datastore`, `:core:domain`, `:core:resources`, `:libs:termux-emulator`, `:libs:termux-shared` |
| `:libs:gradle-tooling-bridge` | `:core:domain`, `:core:resources`, `:core:testing`, `:libs:terminal-engine` |
| `:libs:lsp-client` | `:core:domain`, `:core:resources` |
| `:libs:debug-client` | `:core:common`, `:core:domain`, `:core:resources`, `:core:testing`, `:libs:indexing-api`, `:libs:terminal-engine` |
| `:libs:template-engine` | `:core:domain`, `:core:resources` |
| `:libs:plugin-api` | `:core:domain`, `:libs:terminal-engine` |
| `:libs:plugin-ui-api` | `:core:domain`, `:libs:plugin-api`, `:libs:ui3-kit` |
| `:libs:plugin-impl` | `:core:datastore`, `:core:domain`, `:core:navigation`, `:core:resources`, `:libs:plugin-api`, `:libs:plugin-sandbox`, `:libs:terminal-engine` |
| `:libs:plugin-sandbox` | `:core:domain`, `:libs:plugin-api` |
| `:libs:indexing-api` | – |
| `:libs:indexing-impl` | `:core:domain`, `:core:navigation`, `:core:resources`, `:libs:indexing-api` |
| `:libs:command-palette-api` | `:core:domain`, `:core:resources` |
| `:libs:command-palette-impl` | `:core:domain`, `:core:resources`, `:libs:command-palette-api` |
| `:libs:dependency-updater-api` | – |
| `:libs:dependency-updater-impl` | `:core:resources`, `:libs:dependency-updater-api`, `:libs:indexing-api`, `:libs:indexing-impl` |
| `:libs:code-tools` | – |
| `:libs:hardcoded-strings` | – |
| `:libs:agent` | – |
| `:libs:mcp` | `:libs:agent` |
| `:libs:ai-client` | `:core:common`, `:core:domain`, `:core:resources`, `:core:testing`, `:libs:agent` |
| `:libs:j2k` | `:libs:indexing-api` |
| `:libs:x2c` | `:libs:indexing-api` |
| `:libs:color-utilities` | – |
| `:libs:theme-kit` | `:libs:color-utilities` |
| `:libs:xedit-piecetable` | – |
| `:libs:xedit-editor` | `:libs:xedit-piecetable` |
| `:libs:ui3-kit` | – |
| `:libs:termux-emulator` | – |
| `:libs:termux-view` | `:libs:termux-emulator` |
| `:libs:termux-shared` | `:libs:termux-view` |
| `:libs:termux-app` | `:libs:termux-shared`, `:libs:termux-view` |

### Plugins (Code-Plugins, Beispiele, Vorlagen)

| Modul | hängt ab von |
|---|---|
| `:plugins:templates:code-plugin` | `:libs:plugin-api` |
| `:plugins:examples:guide-commit-notes` | – |
| `:plugins:code:markdown-preview` | `:libs:plugin-api`, `:libs:plugin-ui-api` |
| `:plugins:code:web-preview` | `:libs:plugin-api`, `:libs:plugin-ui-api` |
| `:plugins:code:data-viewer` | `:libs:plugin-api`, `:libs:plugin-ui-api` |
| `:plugins:code:sqlite-viewer` | `:libs:plugin-api`, `:libs:plugin-ui-api` |
| `:plugins:code:script-tasks` | `:core:domain`, `:libs:plugin-api`, `:libs:terminal-engine` |
| `:plugins:code:rest-client` | `:libs:plugin-api`, `:libs:plugin-ui-api` |
| `:plugins:code:gradle-tasks` | `:libs:plugin-api`, `:libs:plugin-ui-api` |
| `:plugins:code:python-tests` | `:core:domain`, `:libs:plugin-api`, `:libs:terminal-engine` |
| `:plugins:code:text-tools` | `:core:domain`, `:libs:plugin-api` |
| `:plugins:code:session-stats` | `:core:domain`, `:libs:plugin-api` |
| `:plugins:code:ide-showcase` | `:core:domain`, `:libs:plugin-api`, `:libs:plugin-ui-api` |
| `:plugins:code:string-editor` | `:core:domain`, `:libs:plugin-api`, `:libs:plugin-ui-api` |
| `:plugins:code:hex-editor` | `:core:domain`, `:libs:plugin-api`, `:libs:plugin-ui-api` |
| `:plugins:code:error-lens` | `:core:domain`, `:libs:plugin-api` |
| `:plugins:code:git-blame` | `:core:domain`, `:libs:plugin-api`, `:libs:terminal-engine` |
| `:plugins:code:gitlens` | `:core:domain`, `:libs:plugin-api`, `:libs:plugin-ui-api`, `:libs:terminal-engine` |
| `:plugins:code:todo-tree` | `:core:domain`, `:libs:plugin-api`, `:libs:plugin-ui-api` |
| `:plugins:code:composable-map` | `:core:domain`, `:libs:plugin-api`, `:libs:plugin-ui-api` |
| `:plugins:code:editorconfig` | `:core:domain`, `:libs:plugin-api` |
| `:plugins:code:local-history` | `:core:domain`, `:libs:plugin-api`, `:libs:plugin-ui-api` |
| `:plugins:code:bookmarks` | `:core:domain`, `:libs:plugin-api`, `:libs:plugin-ui-api` |
| `:plugins:code:path-intellisense` | `:core:domain`, `:libs:plugin-api` |
| `:plugins:code:auto-rename-tag` | `:core:domain`, `:libs:plugin-api` |
| `:plugins:code:image-gallery` | `:core:domain`, `:libs:plugin-api`, `:libs:plugin-ui-api` |
| `:plugins:code:adb-wireless` | `:core:domain`, `:libs:plugin-api`, `:libs:plugin-ui-api`, `:libs:terminal-engine` |
| `:plugins:code:github-actions` | `:core:domain`, `:libs:plugin-api`, `:libs:plugin-ui-api` |
| `:plugins:code:mermaid-preview` | `:core:domain`, `:libs:plugin-api`, `:libs:plugin-ui-api` |
| `:plugins:code:git-graph` | `:core:domain`, `:libs:plugin-api`, `:libs:plugin-ui-api`, `:libs:terminal-engine` |
| `:plugins:code:code-runner` | `:core:domain`, `:libs:plugin-api` |
| `:plugins:code:conventional-commits` | `:core:domain`, `:libs:plugin-api`, `:libs:plugin-ui-api`, `:libs:terminal-engine` |
| `:plugins:code:archive-viewer` | `:core:domain`, `:libs:plugin-api`, `:libs:plugin-ui-api` |
| `:plugins:code:pdf-viewer` | `:core:domain`, `:libs:plugin-api`, `:libs:plugin-ui-api` |
| `:plugins:code:office-viewer` | `:core:domain`, `:libs:plugin-api`, `:libs:plugin-ui-api` |
| `:plugins:code:media-viewer` | `:core:domain`, `:libs:plugin-api`, `:libs:plugin-ui-api` |
| `:plugins:code:svg-tools` | `:core:domain`, `:libs:plugin-api`, `:libs:plugin-ui-api` |
| `:plugins:code:design-studio` | `:core:domain`, `:libs:plugin-api`, `:libs:plugin-ui-api` |
| `:plugins:code:plantuml-preview` | `:core:domain`, `:libs:plugin-api`, `:libs:plugin-ui-api` |
| `:plugins:code:flutter-generators` | `:core:domain`, `:libs:plugin-api`, `:libs:plugin-ui-api` |
| `:plugins:code:arb-editor` | `:core:domain`, `:libs:plugin-api`, `:libs:plugin-ui-api` |
| `:plugins:code:pubspec-assist` | `:core:domain`, `:libs:plugin-api`, `:libs:plugin-ui-api` |
| `:plugins:code:better-comments` | `:core:domain`, `:libs:plugin-api` |
| `:plugins:code:todo-highlight` | `:core:domain`, `:libs:plugin-api` |
| `:plugins:code:rainbow-brackets` | `:core:domain`, `:libs:plugin-api` |
| `:plugins:code:indent-rainbow` | `:core:domain`, `:libs:plugin-api` |
| `:plugins:code:blockman` | `:core:domain`, `:libs:plugin-api` |
| `:plugins:code:project-manager` | `:core:domain`, `:libs:plugin-api`, `:libs:plugin-ui-api` |
| `:plugins:code:drawio-editor` | `:core:domain`, `:libs:plugin-api`, `:libs:plugin-ui-api` |
| `:plugins:code:version-lens` | `:core:domain`, `:libs:plugin-api` |
| `:plugins:code:lint-reports` | `:core:domain`, `:libs:plugin-api`, `:libs:plugin-ui-api` |
| `:plugins:code:coverage-gutters` | `:core:domain`, `:libs:plugin-api` |
| `:plugins:code:json-to-code` | `:core:domain`, `:libs:plugin-api`, `:libs:plugin-ui-api` |
| `:plugins:code:git-file-history` | `:core:domain`, `:libs:plugin-api`, `:libs:plugin-ui-api`, `:libs:terminal-engine` |
| `:plugins:code:log-helper` | `:core:domain`, `:libs:plugin-api` |
| `:plugins:code:partial-diff` | `:core:domain`, `:libs:plugin-api`, `:libs:plugin-ui-api` |
| `:plugins:code:regex-tester` | `:core:domain`, `:libs:plugin-api`, `:libs:plugin-ui-api` |
| `:plugins:code:markdown-tools` | `:core:domain`, `:libs:plugin-api` |
| `:plugins:code:project-colors` | `:core:domain`, `:libs:plugin-api` |
| `:plugins:code:paste-image` | `:core:domain`, `:libs:plugin-api`, `:libs:plugin-ui-api` |
| `:plugins:code:sftp-sync` | `:core:domain`, `:libs:plugin-api`, `:libs:terminal-engine` |
| `:plugins:code:github-prs` | `:core:domain`, `:libs:plugin-api`, `:libs:plugin-ui-api`, `:libs:terminal-engine` |
| `:plugins:examples:guide-commit-notes` | – |

## Detail: `:app` und seine direkten Abhängigkeiten

```mermaid
flowchart LR
    app --> n_core_common[":core:common"]
    app --> n_core_data[":core:data"]
    app --> n_core_datastore[":core:datastore"]
    app --> n_core_designsystem[":core:designsystem"]
    app --> n_core_domain[":core:domain"]
    app --> n_core_navigation[":core:navigation"]
    app --> n_core_resources[":core:resources"]
    app --> n_core_ui[":core:ui"]
    app --> n_feature_agent[":feature:agent"]
    app --> n_feature_assetstudio[":feature:assetstudio"]
    app --> n_feature_build[":feature:build"]
    app --> n_feature_composepreview[":feature:composepreview"]
    app --> n_feature_debug[":feature:debug"]
    app --> n_feature_dependencies[":feature:dependencies"]
    app --> n_feature_dependencyupdates[":feature:dependencyupdates"]
    app --> n_feature_editor[":feature:editor"]
    app --> n_feature_filetree[":feature:filetree"]
    app --> n_feature_git[":feature:git"]
    app --> n_feature_hardcodedstrings[":feature:hardcodedstrings"]
    app --> n_feature_j2k[":feature:j2k"]
    app --> n_feature_layoutdesigner[":feature:layoutdesigner"]
    app --> n_feature_modulemaker[":feature:modulemaker"]
    app --> n_feature_onboarding[":feature:onboarding"]
    app --> n_feature_plugins[":feature:plugins"]
    app --> n_feature_projectsettings[":feature:projectsettings"]
    app --> n_feature_projectwizard[":feature:projectwizard"]
    app --> n_feature_sdkmanager[":feature:sdkmanager"]
    app --> n_feature_search[":feature:search"]
    app --> n_feature_settings[":feature:settings"]
    app --> n_feature_signing[":feature:signing"]
    app --> n_feature_terminal[":feature:terminal"]
    app --> n_feature_themebuilder[":feature:themebuilder"]
    app --> n_feature_welcome[":feature:welcome"]
    app --> n_feature_x2c[":feature:x2c"]
    app --> n_libs_ai_client[":libs:ai-client"]
    app --> n_libs_command_palette_impl[":libs:command-palette-impl"]
    app --> n_libs_dependency_updater_api[":libs:dependency-updater-api"]
    app --> n_libs_dependency_updater_impl[":libs:dependency-updater-impl"]
    app --> n_libs_gradle_tooling_bridge[":libs:gradle-tooling-bridge"]
    app --> n_libs_indexing_api[":libs:indexing-api"]
    app --> n_libs_indexing_impl[":libs:indexing-impl"]
    app --> n_libs_lsp_client[":libs:lsp-client"]
    app --> n_libs_plugin_api[":libs:plugin-api"]
    app --> n_libs_plugin_impl[":libs:plugin-impl"]
    app --> n_libs_plugin_ui_api[":libs:plugin-ui-api"]
    app --> n_libs_template_engine[":libs:template-engine"]
    app --> n_libs_terminal_engine[":libs:terminal-engine"]
    app --> n_libs_termux_app[":libs:termux-app"]
    app --> n_libs_termux_shared[":libs:termux-shared"]
    app --> n_libs_x2c[":libs:x2c"]
```
