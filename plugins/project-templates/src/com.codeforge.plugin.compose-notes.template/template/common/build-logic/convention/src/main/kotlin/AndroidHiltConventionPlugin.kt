import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.dependencies

/**
 * Hilt mit KSP.
 *
 * Hilt liest die Kotlin-Metadaten der Klassen mit `kotlin-metadata-jvm`. Die Version, die Dagger mitbringt, kennt nur
 * Metadaten bis zur nächsten Kotlin-Version; nach einem Kotlin-Update (z. B. 2.5.0) bricht der Build sonst mit
 * „Provided Metadata instance has version 2.5.0, while maximum supported version is 2.4.0“ ab (google/dagger#5415).
 * Deshalb wird `kotlin-metadata-jvm` in allen Konfigurationen des Moduls (KSP und Hilts Aggregations-Task) auf die
 * Kotlin-Version aus dem Version Catalog gehoben.
 */
class AndroidHiltConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) {
        with(target) {
            pluginManager.apply("com.google.devtools.ksp")
            pluginManager.apply("com.google.dagger.hilt.android")
            val kotlinVersion = libs.findVersion("kotlin").get().requiredVersion
            configurations.configureEach {
                resolutionStrategy.eachDependency {
                    if (requested.group == "org.jetbrains.kotlin" && requested.name == "kotlin-metadata-jvm") {
                        useVersion(kotlinVersion)
                        because("Hilt muss die Metadaten der verwendeten Kotlin-Version lesen (google/dagger#5415)")
                    }
                }
            }
            dependencies {
                add("implementation", library("hilt-android"))
                add("ksp", library("hilt-compiler"))
                add("ksp", library("kotlin-metadata-jvm"))
            }
        }
    }
}
