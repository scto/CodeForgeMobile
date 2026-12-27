plugins {
    alias(libs.plugins.codeforge.android.library)
}

android {
    namespace = "com.codeforge.plugin.gitblame"
}

// Plugin im App-Prozess (API 7): SDK (inkl. ShellLaunchSpec aus :libs:terminal-engine) und Coroutines liefert die App.
dependencies {
    compileOnly(project(":libs:plugin-api"))
    compileOnly(project(":libs:terminal-engine"))
    compileOnly(project(":core:domain"))
    compileOnly(libs.kotlinx.coroutines.core)
    testImplementation(project(":libs:plugin-api"))
    testImplementation(libs.junit)
}

apply(from = rootProject.file("gradle/code-plugin.gradle.kts"))
