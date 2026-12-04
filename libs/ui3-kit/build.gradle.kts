plugins {
    alias(libs.plugins.codeforge.android.library.compose)
    alias(libs.plugins.codeforge.quality)
}

android {
    namespace = "com.codeforge.libs.ui3_kit"
}

// UI3-Bausteine und Tokens (Abstände, Radien, Größen, Farbrollen über dem ColorScheme). Bewusst ohne Abhängigkeit zu
// App-Modulen: :core:designsystem und :libs:plugin-ui-api binden es per `api` ein, damit App und Plugins dieselben
// Bausteine nutzen. Plugins sehen es über das Plugin-SDK (compileOnly), zur Laufzeit liefert die App die Klassen.
dependencies {
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.material3)
}
