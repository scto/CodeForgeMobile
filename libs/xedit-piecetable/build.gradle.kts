// Modul: :libs:xedit-piecetable
// Übernommen aus scto/xedit-app (piecetable, Apache-2.0, Lzhiyong), Stand c286864. Zweiter Editor neben Sora
// (Plugin-Basis-Plan, Phase 3c). Eigener Code-Stil des Originals: kein Detekt, nur Kompilierung.
plugins {
    alias(libs.plugins.codeforge.android.library)
    alias(libs.plugins.kotlin.serialization)
}

android {
    namespace = "x.github.module.piecetable"
}

dependencies {

    implementation(libs.kotlinx.serialization.json)
}
