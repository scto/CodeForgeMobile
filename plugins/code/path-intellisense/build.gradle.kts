plugins {
    alias(libs.plugins.codeforge.android.library)
}

android {
    namespace = "com.codeforge.plugin.pathintellisense"
}

// Plugin im App-Prozess (API 5): SDK und Coroutines kommen zur Laufzeit aus der App.
dependencies {
    compileOnly(project(":libs:plugin-api"))
    compileOnly(project(":core:domain"))
    compileOnly(libs.kotlinx.coroutines.core)
    testImplementation(project(":libs:plugin-api"))
    testImplementation(libs.junit)
}

apply(from = rootProject.file("gradle/code-plugin.gradle.kts"))
