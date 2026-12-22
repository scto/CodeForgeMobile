plugins {
    alias(libs.plugins.codeforge.android.library.compose)
    alias(libs.plugins.codeforge.quality)
}

android {
    namespace = "com.codeforge.libs.plugin_ui_api"
}

// SDK-Modul für Plugin-Oberflächen (Compose). Getrennt von :libs:plugin-api, damit Plugins ohne UI kein Compose
// brauchen. Plugins binden es `compileOnly` ein; zur Laufzeit kommen Compose und dieses Modul aus der App
// (DexClassLoader mit App-Classloader als Parent) – Plugins müssen gegen dieselbe Compose-Version kompilieren.
dependencies {
    api(project(":core:domain"))
    api(project(":libs:ui3-kit"))
    // API 9: PluginEditorScope reicht die EditorSession aus dem Plugin-SDK durch.
    api(project(":libs:plugin-api"))
}

// Öffentliche API des Plugin-SDK einfrieren (Binary-Compatibility-Validator).
// AGP 9 mit eingebautem Kotlin: Das Plugin findet keine Kotlin-Kompilierung mehr und legt apiDump/apiCheck nicht an.
// Deshalb hier von Hand auf dem kompilierten Release-JAR (dasselbe, das scripts/build_plugin_sdk.py verpackt).
//   ./gradlew :libs:plugin-api:apiCheck   prüft gegen api/<modul>.api (Teil von `check`)
//   ./gradlew :libs:plugin-api:apiDump    schreibt die Datei nach beabsichtigter Änderung neu (mit committen)
val apiFileName = "${project.name}.api"
val classesJar = layout.buildDirectory.file(
    "intermediates/compile_library_classes_jar/release/bundleLibCompileToJarRelease/classes.jar"
)

val apiBuild = tasks.register("apiBuild", kotlinx.validation.KotlinApiBuildTask::class.java) {
    group = "verification"
    description = "Erzeugt die API-Beschreibung aus dem Release-JAR."
    dependsOn("bundleLibCompileToJarRelease")
    inputJar.set(classesJar)
    outputApiFile.set(layout.buildDirectory.file("api/$apiFileName"))
}

tasks.register("apiCheck", kotlinx.validation.KotlinApiCompareTask::class.java) {
    group = "verification"
    description = "Prüft, dass die öffentliche API unverändert ist (sonst apiDump)."
    projectApiFile.set(layout.projectDirectory.file("api/$apiFileName"))
    generatedApiFile.set(apiBuild.flatMap { it.outputApiFile })
}

tasks.register("apiDump", Copy::class.java) {
    group = "verification"
    description = "Schreibt api/$apiFileName nach einer beabsichtigten API-Änderung neu."
    from(apiBuild.flatMap { it.outputApiFile })
    into(layout.projectDirectory.dir("api"))
}

tasks.matching { it.name == "check" }.configureEach { dependsOn("apiCheck") }
