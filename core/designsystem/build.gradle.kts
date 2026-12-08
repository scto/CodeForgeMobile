plugins {
    alias(libs.plugins.codeforge.android.library.compose)
    alias(libs.plugins.codeforge.quality)
}

android {
    namespace = "com.codeforge.core.designsystem"
}

dependencies {
    implementation(project(":core:resources"))
    implementation(project(":core:datastore"))
    implementation(project(":core:domain"))
    api(project(":libs:theme-kit"))
    api(project(":libs:ui3-kit"))
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material3.adaptive)
    implementation(libs.androidx.compose.material.icons.extended)

    testImplementation(libs.junit)
    testImplementation(project(":core:testing"))
}
