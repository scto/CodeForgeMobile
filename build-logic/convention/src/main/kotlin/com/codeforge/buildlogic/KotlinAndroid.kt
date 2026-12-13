package com.codeforge.buildlogic

import com.android.build.api.dsl.CommonExtension
import org.gradle.api.Project
import org.gradle.kotlin.dsl.withType
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.tasks.KotlinCompile

internal fun configureKotlinAndroid(
    commonExtension: CommonExtension,
) {
    // AGP 9: CommonExtension ist nicht mehr parametrisiert; Blöcke über die Getter ansprechen.
    commonExtension.apply {
        compileSdk = BuildConfig.compileSdk
        buildToolsVersion = BuildConfig.buildToolsVersion
        defaultConfig.apply {
            minSdk = BuildConfig.minSdk
        }
        compileOptions.apply {
            sourceCompatibility = BuildConfig.javaVersion
            targetCompatibility = BuildConfig.javaVersion
        }
    }
}

internal fun Project.configureKotlin() {
    tasks.withType<KotlinCompile>().configureEach {
        compilerOptions {
            jvmTarget.set(JvmTarget.fromTarget(BuildConfig.kotlinJvmTarget))
            // Annotationen an Konstruktor-Properties (z. B. @StringRes val id) gelten für Parameter und Feld – das
            // künftige Standardverhalten (KT-73255); vermeidet die Warnung in allen Modulen.
            freeCompilerArgs.add("-Xannotation-default-target=param-property")
        }
    }
}
