//! Profil `local.properties` (von Android Studio erzeugt, nicht ins VCS).

use super::ValueType::{Enum, Int, Path, Text};
use super::{KeyDef, Schema, Status};

pub const SCHEMA: Schema = Schema { keys: KEYS, namespaces: &["sdk.", "ndk.", "cmake.", "flutter."] };

pub const KEYS: &[KeyDef] = &[
    KeyDef::new(
        "sdk.dir",
        Path,
        "Pfad zum Android SDK. Nötig für Builds ohne `ANDROID_HOME`. Unter Windows `C\\:\\\\Users\\\\…` oder `C:/Users/…` schreiben.",
    ),
    KeyDef::new("ndk.dir", Path, "Pfad zum NDK.").status(Status::Deprecated {
        replacement: None,
        note: "stattdessen `android.ndkVersion` bzw. `android.ndkPath` in `build.gradle(.kts)` setzen",
    }),
    KeyDef::new("cmake.dir", Path, "Pfad zu einer CMake-Installation."),
    KeyDef::new("flutter.sdk", Path, "Pfad zum Flutter-SDK."),
    KeyDef::new("flutter.buildMode", Enum(&["debug", "profile", "release"]), "Flutter-Build-Modus."),
    KeyDef::new("flutter.versionName", Text, "versionName der Flutter-App."),
    KeyDef::new("flutter.versionCode", Int { min: 1 }, "versionCode der Flutter-App."),
];
