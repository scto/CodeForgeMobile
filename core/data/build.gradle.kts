plugins {
    alias(libs.plugins.codeforge.android.library)
    alias(libs.plugins.codeforge.android.hilt)
    alias(libs.plugins.codeforge.quality)
    alias(libs.plugins.kotlin.serialization)
}

android {
    namespace = "com.codeforge.core.data"
}

dependencies {
    implementation(project(":core:resources"))
    implementation(project(":core:common"))
    implementation(project(":core:domain"))
    implementation(project(":libs:dependency-updater-api"))
    implementation(project(":libs:code-tools"))
    implementation(project(":libs:indexing-api"))

    implementation(libs.kotlinx.coroutines.core)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.androidx.datastore.preferences)

    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)

    implementation(libs.jgit)
    implementation(libs.jgit.ssh.apache)
    implementation(libs.jgit.lfs)
    implementation(libs.androidx.documentfile)
    implementation(libs.androidx.core.ktx)

    testImplementation(project(":core:testing"))
    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
}

// Git-Tests unabhängig von der globalen Git-Konfiguration des Rechners (z. B. `gpg.format=ssh`, das JGit 6 ablehnt):
// eigenes, leeres Home-Verzeichnis für die Test-JVM.
tasks.withType<Test>().configureEach {
    val home = layout.buildDirectory.dir("test-home").get().asFile
    doFirst { home.mkdirs() }
    systemProperty("user.home", home.absolutePath)
    environment("XDG_CONFIG_HOME", home.absolutePath)
    environment("GIT_CONFIG_NOSYSTEM", "1")
}
