package com.codeforge.plugin.versionlens

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class VersionLensTest {
    @Test
    fun versionCatalog() {
        val toml = """
            [versions]
            agp = "8.7.0"
            kotlin = "2.1.0" # Kommentar
            unused = "1.0"
            [libraries]
            core-ktx = { module = "androidx.core:core-ktx", version = "1.13.1" }
            kotlin-stdlib = { group = "org.jetbrains.kotlin", name = "kotlin-stdlib", version.ref = "kotlin" }
            okhttp = "com.squareup.okhttp3:okhttp:4.12.0"
            [plugins]
            android-application = { id = "com.android.application", version.ref = "agp" }
        """.trimIndent()
        val deps = Dependencies.parse("gradle/libs.versions.toml", toml)
        val byCoord = deps.associateBy { it.coordinate }
        assertEquals("2.1.0", byCoord.getValue("org.jetbrains.kotlin:kotlin-stdlib").let { toml.substring(it.versionStart, it.versionEnd) })
        assertEquals(2, byCoord.getValue("org.jetbrains.kotlin:kotlin-stdlib").line)
        assertEquals("8.7.0", byCoord.getValue("com.android.application:com.android.application.gradle.plugin").version)
        assertEquals("1.13.1", byCoord.getValue("androidx.core:core-ktx").let { toml.substring(it.versionStart, it.versionEnd) })
        assertEquals("4.12.0", byCoord.getValue("com.squareup.okhttp3:okhttp").let { toml.substring(it.versionStart, it.versionEnd) })
        assertEquals(4, deps.size)
    }

    @Test
    fun otherFormats() {
        val gradle = "dependencies {\n    implementation(\"io.coil-kt:coil-compose:2.6.0\")\n    // implementation(\"a:b:1.0\")\n}"
        assertEquals(listOf("io.coil-kt:coil-compose"), Dependencies.parse("app/build.gradle.kts", gradle).map { it.coordinate })
        val pub = "name: app\ndependencies:\n  flutter:\n    sdk: flutter\n  http: ^1.2.0\n  provider: '6.1.1'\ndev_dependencies:\n  lints: ^3.0.0\n"
        val p = Dependencies.parse("pubspec.yaml", pub)
        assertEquals(listOf("http" to "1.2.0", "provider" to "6.1.1", "lints" to "3.0.0"), p.map { it.coordinate to it.version })
        assertEquals("1.2.0", pub.substring(p[0].versionStart, p[0].versionEnd))
        val cargo = "[package]\nversion = \"0.1.0\"\n[dependencies]\nserde = { version = \"1.0\", features = [\"derive\"] }\nanyhow = \"1\"\n"
        assertEquals(listOf("serde" to "1.0", "anyhow" to "1"), Dependencies.parse("Cargo.toml", cargo).map { it.coordinate to it.version })
        val npm = "{\n  \"name\": \"x\",\n  \"version\": \"1.0.0\",\n  \"dependencies\": {\n    \"react\": \"^18.2.0\",\n    \"@types/node\": \"~20.1.0\"\n  }\n}"
        assertEquals(listOf("react" to "18.2.0", "@types/node" to "20.1.0"), Dependencies.parse("package.json", npm).map { it.coordinate to it.version })
    }

    @Test
    fun versionsCompare() {
        assertTrue(Versions.isNewer("1.10.0", "1.9.3"))
        assertTrue(Versions.isNewer("1.0.0", "1.0.0-rc1"))
        assertEquals("2.0.0", Versions.latest("1.0.0", listOf("1.5.0", "2.0.0", "2.1.0-alpha01")))
        assertEquals("2.1.0-alpha01", Versions.latest("2.0.0-beta1", listOf("1.5.0", "2.0.0", "2.1.0-alpha01")))
        assertEquals(listOf("1.0", "1.1"), Registry.parseMavenMetadata("<versions><version>1.0</version><version>1.1</version></versions>"))
    }
}
