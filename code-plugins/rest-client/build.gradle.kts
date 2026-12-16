plugins {
    alias(libs.plugins.codeforge.android.library.compose)
}

android {
    namespace = "com.codeforge.plugin.rest"
}

dependencies {
    compileOnly(project(":libs:plugin-api"))
    compileOnly(project(":libs:plugin-ui-api"))
    testImplementation(libs.junit)
    testImplementation(libs.org.json)
}

apply(from = rootProject.file("gradle/code-plugin.gradle.kts"))
