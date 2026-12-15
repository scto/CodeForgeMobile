plugins {
    alias(libs.plugins.codeforge.android.library.compose)
}

android {
    namespace = "com.codeforge.plugin.ghactions"
}

// Plugin im App-Prozess: SDK, UI-API, Compose und Material-Symbole kommen aus der App; org.json liefert Android.
dependencies {
    compileOnly(project(":libs:plugin-api"))
    compileOnly(project(":libs:plugin-ui-api"))
    compileOnly(project(":core:domain"))
    compileOnly(libs.androidx.compose.material.icons.extended)
    testImplementation(project(":libs:plugin-api"))
    testImplementation(libs.junit)
    testImplementation(libs.org.json)
}

apply(from = rootProject.file("gradle/code-plugin.gradle.kts"))
