plugins {
    alias(libs.plugins.codeforge.android.library.compose)
}

android {
    namespace = "com.codeforge.plugin.designstudio"
    // Zeichenfläche, Export und KI kommen aus dem SVG-Studio (gleiche Quellen, eigenes Plugin).
    sourceSets["main"].kotlin.srcDir("../svg-tools/src/main/kotlin")
}

// Plugin im App-Prozess: SDK, Domain-Typen, Compose und Coroutines kommen zur Laufzeit aus der App.
dependencies {
    compileOnly(project(":libs:plugin-api"))
    compileOnly(project(":core:domain"))
    compileOnly(project(":libs:plugin-ui-api"))
    compileOnly(libs.androidx.compose.material.icons.extended)
    compileOnly(libs.kotlinx.coroutines.core)
    testImplementation(project(":libs:plugin-api"))
    testImplementation(project(":core:domain"))
    testImplementation(libs.junit)
}

apply(from = rootProject.file("gradle/code-plugin.gradle.kts"))
