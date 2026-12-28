import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.dsl.KotlinVersion

plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "{{packageName}}"
    compileSdk = 37
    defaultConfig { minSdk = 26 }
    buildFeatures { compose = true }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
        // Nur Kotlin-APIs nutzen, die die Kotlin-Laufzeit der App kennt.
        apiVersion.set(KotlinVersion.KOTLIN_2_1)
        languageVersion.set(KotlinVersion.KOTLIN_2_1)
    }
}

// Alles nur zum Kompilieren: Plugin-API, Oberflächen-API + UI3-Bausteine, Compose und Coroutines stellt die App bereit.
dependencies {
    compileOnly(files("libs/codeforge-plugin-sdk.jar"))
    compileOnly(files("libs/codeforge-plugin-ui-sdk.jar"))
    compileOnly(platform(libs.androidx.compose.bom))
    compileOnly(libs.androidx.compose.ui)
    compileOnly(libs.androidx.compose.foundation)
    compileOnly(libs.androidx.compose.material3)
    compileOnly(libs.androidx.compose.material.icons.extended)
    compileOnly(libs.kotlinx.coroutines.core)
    // Unit-Tests (reine Logik) sehen die Hauptklassen mit, daher dieselben Bibliotheken.
    testImplementation(files("libs/codeforge-plugin-sdk.jar"))
    testImplementation(files("libs/codeforge-plugin-ui-sdk.jar"))
    testImplementation(platform(libs.androidx.compose.bom))
    testImplementation(libs.androidx.compose.ui)
    testImplementation(libs.androidx.compose.foundation)
    testImplementation(libs.androidx.compose.material3)
    testImplementation(libs.androidx.compose.material.icons.extended)
    testImplementation(libs.kotlinx.coroutines.core)
    testImplementation(libs.junit)
}

// d8, build-info.json, optionale Signatur (CF_PLUGIN_SIGNING_KEY) → build/plugin/<id>.zip
extra["pluginOutDir"] = "build/plugin"
apply(from = file("gradle/code-plugin.gradle.kts"))
