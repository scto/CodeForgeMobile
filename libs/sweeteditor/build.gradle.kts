// Modul: :libs:sweeteditor
// Übernommen aus lumkit/SweetEditorCompose (editor + highlight, AGPL-3.0), Stand siehe
// third_party/sweeteditor/UPSTREAM_COMMIT; erzeugt mit third_party/sweeteditor/vendor.py. Native Kerne (SweetEditor,
// SweetLine) als .so aus den Maven-AARs 0.1.7 (arm64-v8a, x86_64). Eigener Code-Stil des Originals: kein Detekt.
plugins {
    alias(libs.plugins.codeforge.android.library.compose)
}

android {
    namespace = "io.github.lumkit.sweeteditor"
    defaultConfig {
        consumerProguardFiles("consumer-rules.pro")
    }
}

kotlin {
    compilerOptions {
        freeCompilerArgs.add("-Xcontext-parameters")
    }
}

dependencies {
    implementation(platform(libs.androidx.compose.bom))
    api(libs.androidx.compose.ui)
    api("androidx.compose.foundation:foundation")
    api("androidx.compose.runtime:runtime")
    implementation(libs.kotlinx.coroutines.android)
}
