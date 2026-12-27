plugins {
    alias(libs.plugins.codeforge.android.library.compose)
}

android {
    namespace = "com.codeforge.plugin.adbwireless"
}

// Plugin im App-Prozess: SDK (inkl. ShellLaunchSpec), UI-API, Compose und Material-Symbole kommen aus der App.
dependencies {
    compileOnly(project(":libs:plugin-api"))
    compileOnly(project(":libs:plugin-ui-api"))
    compileOnly(project(":libs:terminal-engine"))
    compileOnly(project(":core:domain"))
    compileOnly(libs.androidx.compose.material.icons.extended)
    testImplementation(project(":libs:plugin-api"))
    testImplementation(libs.junit)
}

apply(from = rootProject.file("gradle/code-plugin.gradle.kts"))
