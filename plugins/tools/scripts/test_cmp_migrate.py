"""Tests für cmp_migrate.py: python3 -m unittest plugins/tools/scripts/test_cmp_migrate.py"""
import os
import sys
import tempfile
import unittest

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import cmp_migrate as cm  # noqa: E402

CATALOG = """[versions]
agp = "9.5.3"
kotlin = "2.3.21"

[libraries]
androidx-core-ktx = { module = "androidx.core:core-ktx", version = "1.13.1" }

[plugins]
android-application = { id = "com.android.application", version.ref = "agp" }
kotlin-compose = { id = "org.jetbrains.kotlin.plugin.compose", version.ref = "kotlin" }
"""
APP_BUILD = """plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "com.example.demo"
    compileSdk = 36
    defaultConfig { minSdk = 26 }
    buildFeatures { compose = true }
}

dependencies {
    implementation(libs.androidx.core.ktx)
}
"""
SRC = "app/src/main/kotlin/com/example/demo"
FILES = {
    f"{SRC}/MainActivity.kt": """package com.example.demo

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import com.example.demo.ui.Greeting
import com.example.demo.ui.helper

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { Greeting(name() + helper()) }
    }
}
""",
    f"{SRC}/ui/Greeting.kt": """package com.example.demo.ui

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.painterResource
import androidx.compose.foundation.Image
import com.example.demo.R

@Composable
fun Greeting(name: String) {
    Text(stringResource(R.string.hello, name))
    Image(painterResource(id = R.drawable.logo), contentDescription = null)
    Text(formatName(name))
}

internal fun helper() = 1
""",
    f"{SRC}/ui/Names.kt": """package com.example.demo.ui

fun formatName(name: String): String = name.trim()
""",
    f"{SRC}/ui/Toaster.kt": """package com.example.demo.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import android.widget.Toast

@Composable
fun ToastButton() {
    val c = LocalContext.current
    Toast.makeText(c, "x", Toast.LENGTH_SHORT).show()
}
""",
    f"{SRC}/ui/UsesToaster.kt": """package com.example.demo.ui

import androidx.compose.runtime.Composable

@Composable
fun Wrapper() { ToastButton() }
""",
    f"{SRC}/Util.kt": """package com.example.demo

fun name(): String = "n"
""",
    "app/src/main/res/values/strings.xml": """<?xml version="1.0" encoding="utf-8"?>
<resources>
    <string name="app_name">Demo</string>
    <string name="hello">Hallo %1$s</string>
</resources>
""",
    "app/src/main/res/values-en/strings.xml": """<resources>
    <string name="hello">Hello %1$s</string>
</resources>
""",
    "app/src/main/res/drawable/logo.xml": "<vector/>",
}


class CmpMigrateTest(unittest.TestCase):
    def setUp(self):
        self.tmp = tempfile.TemporaryDirectory()
        self.root = self.tmp.name
        self.put("settings.gradle.kts", 'rootProject.name = "demo"\ninclude(":app")\n')
        self.put("build.gradle.kts", "plugins {\n    alias(libs.plugins.android.application) apply false\n}\n")
        self.put("gradle/libs.versions.toml", CATALOG)
        self.put("app/build.gradle.kts", APP_BUILD)
        for p, t in FILES.items():
            self.put(p, t)

    def tearDown(self):
        self.tmp.cleanup()

    def put(self, path, text):
        p = os.path.join(self.root, path)
        os.makedirs(os.path.dirname(p), exist_ok=True)
        with open(p, "w", encoding="utf-8") as f:
            f.write(text)

    def get(self, path):
        with open(os.path.join(self.root, path), encoding="utf-8") as f:
            return f.read()

    def migration(self):
        m = cm.Migration(self.root)
        m.analyse()
        m.plan()
        return m

    def portable_names(self, m):
        return sorted(os.path.basename(k.path) for k in m.files if k.portable)

    def test_finds_app_module(self):
        self.assertEqual(":app", cm.Migration(self.root).app_path)

    def test_classification_and_fixpoint(self):
        m = self.migration()
        self.assertEqual(["Greeting.kt", "Names.kt", "Util.kt"], self.portable_names(m))
        reasons = {os.path.basename(k.path): " ".join(k.reasons) for k in m.files if not k.portable}
        self.assertIn("LocalContext", reasons["Toaster.kt"])
        self.assertIn("ToastButton", reasons["UsesToaster.kt"])
        self.assertIn("Einstieg", reasons["MainActivity.kt"])

    def test_resources_collected(self):
        m = self.migration()
        self.assertEqual({"hello"}, m.res_used["string"])
        self.assertEqual({"logo"}, m.res_used["drawable"])

    def test_r_outside_resource_function_is_not_portable(self):
        self.put(f"{SRC}/ui/Color.kt", "package com.example.demo.ui\n\nimport com.example.demo.R\n\nval c = R.color.red\n")
        m = self.migration()
        self.assertNotIn("Color.kt", self.portable_names(m))

    def test_check_changes_nothing(self):
        before = self.get("app/build.gradle.kts")
        self.migration()
        self.assertEqual(before, self.get("app/build.gradle.kts"))
        self.assertFalse(os.path.exists(os.path.join(self.root, "shared")))

    def test_apply(self):
        m = self.migration()
        m.apply()
        greeting = self.get("shared/src/commonMain/kotlin/com/example/demo/ui/Greeting.kt")
        self.assertIn("stringResource(Res.string.hello, name)", greeting)
        self.assertIn("painterResource(Res.drawable.logo)", greeting)
        self.assertIn("import org.jetbrains.compose.resources.stringResource", greeting)
        self.assertIn("import com.example.demo.shared.resources.*\n\n@Composable", greeting)
        self.assertNotIn("import com.example.demo.R", greeting)
        # internal entfernt, weil MainActivity.kt (bleibt in der App) helper benutzt
        self.assertIn("\nfun helper() = 1", greeting)
        self.assertFalse(os.path.exists(os.path.join(self.root, SRC, "ui/Greeting.kt")))
        self.assertTrue(os.path.exists(os.path.join(self.root, SRC, "ui/Toaster.kt")))
        build = self.get("shared/build.gradle.kts")
        self.assertIn("alias(libs.plugins.androidKotlinMultiplatformLibrary)", build)
        self.assertIn('namespace = "com.example.demo.shared"', build)
        self.assertIn("minSdk = 26", build)
        self.assertIn("jvm()", build)
        self.assertIn("implementation(libs.cmp.material3)", build)
        self.assertIn('packageOfResClass = "com.example.demo.shared.resources"', build)
        cat = self.get("gradle/libs.versions.toml")
        self.assertIn('composeMultiplatform = "%s"' % cm.CMP_VERSION, cat)
        self.assertIn('id = "com.android.kotlin.multiplatform.library", version.ref = "agp"', cat)
        self.assertIn('id = "org.jetbrains.kotlin.multiplatform", version.ref = "kotlin"', cat)
        self.assertEqual(1, cat.count('id = "org.jetbrains.kotlin.plugin.compose"'))
        root = self.get("build.gradle.kts")
        self.assertIn("alias(libs.plugins.composeMultiplatform) apply false", root)
        self.assertIn('include(":shared")', self.get("settings.gradle.kts"))
        self.assertIn('implementation(project(":shared"))', self.get("app/build.gradle.kts"))
        strings = self.get("shared/src/commonMain/composeResources/values/strings.xml")
        self.assertIn('name="hello"', strings)
        self.assertNotIn("app_name", strings)
        self.assertIn('name="hello"', self.get("shared/src/commonMain/composeResources/values-en/strings.xml"))
        self.assertTrue(os.path.exists(os.path.join(self.root, "shared/src/commonMain/composeResources/drawable/logo.xml")))
        self.assertTrue(os.path.exists(os.path.join(self.root, "cmp-migration-report.md")))

    def test_apply_is_idempotent(self):
        self.migration().apply()
        snapshot = {p: self.get(p) for p in ("gradle/libs.versions.toml", "build.gradle.kts", "settings.gradle.kts",
                                             "app/build.gradle.kts")}
        m = self.migration()
        m.apply()
        for p, t in snapshot.items():
            self.assertEqual(t, self.get(p), p)

    def test_old_agp_blocks(self):
        self.put("gradle/libs.versions.toml", CATALOG.replace('agp = "9.5.3"', 'agp = "8.5.0"'))
        m = self.migration()
        self.assertTrue(any("zu alt" in n for n in m.notes))

    def test_parse_input(self):
        self.assertEqual(("apply", "app", "common", ("android", "ios")), cm.parse_input("apply app common android,ios"))
        self.assertEqual(("check", None, "shared", ("android", "jvm")), cm.parse_input(""))


if __name__ == "__main__":
    unittest.main()
