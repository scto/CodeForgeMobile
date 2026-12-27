plugins {
    alias(libs.plugins.codeforge.android.library)
}

android {
    namespace = "com.codeforge.plugin.sftpsync"
}

// Plugin im App-Prozess: SDK, Domain-Typen, Compose und Coroutines kommen zur Laufzeit aus der App.
dependencies {
    compileOnly(project(":libs:plugin-api"))
    compileOnly(project(":core:domain"))
    compileOnly(project(":libs:terminal-engine"))
    compileOnly(libs.kotlinx.coroutines.core)
    testImplementation(project(":libs:plugin-api"))
    testImplementation(project(":core:domain"))
    testImplementation(libs.junit)
    testImplementation(libs.org.json)
}

apply(from = rootProject.file("gradle/code-plugin.gradle.kts"))
