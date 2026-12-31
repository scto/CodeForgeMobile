plugins {
    alias(libs.plugins.codeforge.android.application)
    alias(libs.plugins.codeforge.android.signing)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.codeforge.android.hilt)
    alias(libs.plugins.codeforge.quality)
    alias(libs.plugins.roborazzi)
}

android {
    namespace = "com.codeforge.app"

    defaultConfig {
        applicationId = "com.codeforge.app"
        versionCode = 31536
        versionName = "3.15.36"

        manifestPlaceholders["TERMUX_PACKAGE_NAME"] = "com.codeforge.app"
        manifestPlaceholders["TERMUX_APP_NAME"] = "CodeForge"

    }

    buildTypes {
        release {
            // Code-Schrumpfung/Obfuskation (R8) und Ressourcen-Shrinking; Regeln: app/proguard-rules.pro und die
            // consumer-rules.pro der Module (proguard-rules.pro wird von der Convention verdrahtet).
            isMinifyEnabled = true
            isShrinkResources = true
            isDebuggable = false
            // Native Debug-Symbole für Absturzberichte (Termux-/Tree-sitter-JNI)
            ndk { debugSymbolLevel = "SYMBOL_TABLE" }
        }
    }

    buildFeatures {
        buildConfig = true
    }

    // Screenshot-Tests (Roborazzi/Robolectric) brauchen Android-Ressourcen in Unit-Tests.
    testOptions {
        unitTests.isIncludeAndroidResources = true
        // Optional: vorab geladene Robolectric-Android-JARs (z. B. hinter Proxy/Offline) – ROBOLECTRIC_DEPS_DIR.
        unitTests.all { test ->
            System.getenv("ROBOLECTRIC_DEPS_DIR")?.let {
                test.systemProperty("robolectric.offline", "true")
                test.systemProperty("robolectric.dependency.dir", it)
            }
        }
    }

    compileOptions {
        isCoreLibraryDesugaringEnabled = true
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
            // JGit/sshd-Jars (OSGi-Metadaten, Lizenztexte) kollidieren beim Zusammenführen
            excludes += "/OSGI-INF/**"
            excludes += "/about.html"
            excludes += "/plugin.properties"
            excludes += "/META-INF/DEPENDENCIES"
            pickFirsts += "kotlin/concurrent/atomics/atomics.kotlin_builtins"
            pickFirsts += "**/*.kotlin_builtins"
        }
    }
}

dependencies {
    implementation(project(":core:common"))
    implementation(project(":core:resources"))
    implementation(project(":core:domain"))
    implementation(project(":core:designsystem"))
    implementation(project(":core:ui"))
    implementation(project(":core:navigation"))
    implementation(project(":core:datastore"))
    implementation(project(":core:data"))

    implementation(project(":feature:onboarding"))
    implementation(project(":feature:welcome"))
    implementation(project(":feature:projectwizard"))
    implementation(project(":feature:editor"))
    implementation(project(":feature:composepreview"))
    implementation(project(":feature:filetree"))
    implementation(project(":feature:terminal"))
    implementation(project(":feature:sdkmanager"))
    implementation(project(":feature:layoutdesigner"))
    implementation(project(":feature:assetstudio"))
    implementation(project(":feature:themebuilder"))
    implementation(project(":feature:git"))
    implementation(project(":feature:agent"))
    implementation(project(":feature:search"))
    implementation(project(":feature:modulemaker"))
    implementation(project(":feature:hardcodedstrings"))
    implementation(project(":feature:plugins"))
    implementation(project(":feature:settings"))
    implementation(project(":feature:dependencyupdates"))
    implementation(project(":feature:dependencies"))
    implementation(project(":feature:build"))
    implementation(project(":feature:signing"))
    implementation(project(":feature:debug"))
    implementation(project(":feature:j2k"))
    implementation(project(":feature:projectsettings"))
    implementation(project(":feature:x2c"))
    implementation(project(":libs:x2c"))

    implementation(project(":libs:termux-app"))
    // UiColorsBridge: Compose-Theme → XML-Views des Terminals (UI3 Schritt 2).
    implementation(project(":libs:termux-shared"))
    implementation(project(":libs:terminal-engine"))
    implementation(project(":libs:template-engine"))
    implementation(project(":libs:gradle-tooling-bridge"))
    implementation(project(":libs:lsp-client"))
    implementation(project(":libs:plugin-api"))
    implementation(project(":libs:plugin-impl"))
    // API 5: Werkzeugfenster, Bildschirme und Einstellungsseiten von Plugins hosten
    implementation(project(":libs:plugin-ui-api"))
    // Hilt-Bindings für Indexierung + Dependency-Updater (Features sehen nur die -api-Module)
    implementation(project(":libs:ai-client"))
    implementation(project(":libs:indexing-api"))
    implementation(project(":libs:indexing-impl"))
    implementation(project(":libs:command-palette-impl"))
    implementation(project(":libs:dependency-updater-api"))
    implementation(project(":libs:dependency-updater-impl"))

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.activity.compose)
    // Theme.Material3.DayNight.NoActionBar (XML-Fenster-Theme in res/values/themes.xml)
    implementation(libs.google.material)
    implementation(libs.androidx.compose.material.icons.extended)

    implementation(libs.hilt.android)
    implementation(libs.hilt.navigation.compose)
    ksp(libs.hilt.compiler)

    coreLibraryDesugaring(libs.desugar.jdk.libs)

    // Screenshots der App (docs/screenshots): ./gradlew :app:recordRoborazziDebug
    testImplementation(libs.junit)
    testImplementation(libs.robolectric)
    testImplementation(libs.roborazzi)
    testImplementation(libs.roborazzi.compose)
    testImplementation(libs.roborazzi.junit.rule)
    testImplementation(platform(libs.androidx.compose.bom))
    testImplementation(libs.androidx.compose.ui.test.junit4)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
}

roborazzi {
    outputDir.set(rootProject.layout.projectDirectory.dir("docs/screenshots"))
}

// BuildConfig-Felder über die Variant-API (AGP 9).
androidComponents {
    onVariants { variant ->
        // Wird von :libs:termux-shared per Reflection aus `com.codeforge.app.BuildConfig` gelesen
        // (TermuxConstants.BUILD_CONFIG_CLASS_NAME / TermuxBootstrap) — muss zum Bootstrap-Paketformat passen.
        variant.buildConfigFields?.put(
            "TERMUX_PACKAGE_VARIANT",
            com.android.build.api.variant.BuildConfigField("String", "\"apt-android-7\"", "Bootstrap-Paketformat")
        )
    }
}
