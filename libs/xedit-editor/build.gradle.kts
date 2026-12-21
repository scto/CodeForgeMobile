// Modul: :libs:xedit-editor
// Übernommen aus scto/xedit-app (editor, Apache-2.0, Lzhiyong), Stand c286864. Zweiter Editor neben Sora
// (Plugin-Basis-Plan, Phase 3c). Eigener Code-Stil des Originals: kein Detekt, nur Kompilierung.
plugins {
    alias(libs.plugins.codeforge.android.library)
    alias(libs.plugins.kotlin.serialization)
}

android {
    namespace = "x.github.module.editor"
}

dependencies {
    api(project(":libs:xedit-piecetable"))
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.annotation)
    implementation(libs.google.material)
    implementation(libs.kotlinx.serialization.json)
}
