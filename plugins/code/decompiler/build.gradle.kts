plugins {
    alias(libs.plugins.codeforge.android.library.compose)
}

android {
    namespace = "com.codeforge.plugin.decompiler"
}

// Vor `dependencies`, weil das Skript die Konfiguration `pluginLib` anlegt.
apply(from = rootProject.file("gradle/code-plugin.gradle.kts"))

// Plugin im App-Prozess. SDK, Domain-Typen, Compose und Coroutines kommen aus der App;
// die Decompiler (CFR, JADX) bringt das Plugin selbst mit (pluginLib → libs/runtime.jar).
dependencies {
    compileOnly(project(":libs:plugin-api"))
    compileOnly(project(":core:domain"))
    compileOnly(project(":libs:plugin-ui-api"))
    compileOnly(libs.androidx.compose.material.icons.extended)
    compileOnly(libs.kotlinx.coroutines.core)
    "pluginLib"(libs.cfr)
    "pluginLib"(libs.jadx.core)
    "pluginLib"(libs.jadx.dex.input)
    "pluginLib"(libs.jadx.java.input)
    testImplementation(libs.cfr)
    testImplementation(libs.jadx.core)
    testImplementation(libs.jadx.java.input)
    testImplementation(libs.jadx.dex.input)
    testImplementation(libs.junit)
}
