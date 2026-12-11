//! Profil `gradle.properties` (Gradle 8/9, AGP 8.x/9.x, Kotlin).

use super::ValueType::{Bool, Enum, Int, JvmArgs, Path, PathList};
use super::{KeyDef, Schema, Status, ValueRule};

pub const SCHEMA: Schema = Schema {
    keys: KEYS,
    namespaces: &["org.gradle.", "android.defaults.buildfeatures.", "android.r8.", "android.", "kotlin.", "ksp."],
};

pub const KEYS: &[KeyDef] = &[
    // org.gradle.*
    KeyDef::new("org.gradle.jvmargs", JvmArgs, "JVM-Argumente für den Gradle-Daemon.")
        .default("-Xmx512m -XX:MaxMetaspaceSize=384m"),
    KeyDef::new("org.gradle.daemon", Bool, "Gradle-Daemon verwenden.").default("true"),
    KeyDef::new("org.gradle.daemon.idletimeout", Int { min: 0 }, "Leerlaufzeit des Daemons in Millisekunden.")
        .default("10800000"),
    KeyDef::new("org.gradle.parallel", Bool, "Projekte parallel bauen.").default("false"),
    KeyDef::new("org.gradle.caching", Bool, "Build-Cache aktivieren.").default("false"),
    KeyDef::new("org.gradle.caching.debug", Bool, "Cache-Schlüssel je Task protokollieren.").default("false"),
    KeyDef::new("org.gradle.configuration-cache", Bool, "Configuration Cache aktivieren (stabil seit Gradle 8.1).")
        .default("false"),
    KeyDef::new("org.gradle.configuration-cache.problems", Enum(&["fail", "warn"]), "Umgang mit Configuration-Cache-Problemen.")
        .default("fail"),
    KeyDef::new("org.gradle.configureondemand", Bool, "Nur benötigte Projekte konfigurieren (inkubierend, mit Configuration Cache nicht sinnvoll).")
        .default("false"),
    KeyDef::new("org.gradle.console", Enum(&["auto", "plain", "rich", "verbose", "colored"]), "Konsolenausgabe.")
        .default("auto"),
    KeyDef::new("org.gradle.logging.level", Enum(&["quiet", "warn", "lifecycle", "info", "debug"]), "Log-Level.")
        .default("lifecycle"),
    KeyDef::new("org.gradle.warning.mode", Enum(&["all", "fail", "summary", "none"]), "Anzeige von Deprecation-Warnungen.")
        .default("summary"),
    KeyDef::new("org.gradle.workers.max", Int { min: 1 }, "Maximale Anzahl Worker.")
        .default("Anzahl CPU-Kerne"),
    KeyDef::new("org.gradle.priority", Enum(&["low", "normal"]), "Prozesspriorität des Daemons.").default("normal"),
    KeyDef::new("org.gradle.vfs.watch", Bool, "Dateisystem beobachten.").default("true"),
    KeyDef::new("org.gradle.java.home", Path, "JDK für den Gradle-Build."),
    KeyDef::new("org.gradle.java.installations.paths", PathList, "Zusätzliche JDK-Installationen (Komma-getrennt)."),
    KeyDef::new("org.gradle.java.installations.auto-download", Bool, "Toolchains automatisch herunterladen.")
        .default("true"),
    KeyDef::new("org.gradle.debug", Bool, "Daemon mit Debugger starten.").default("false"),
    KeyDef::new("org.gradle.unsafe.configuration-cache", Bool, "Alter Name des Configuration-Cache-Schalters.").status(
        Status::Deprecated {
            replacement: Some("org.gradle.configuration-cache"),
            note: "seit Gradle 8.1 veraltet",
        },
    ),
    KeyDef::new("org.gradle.unsafe.configuration-cache-problems", Enum(&["fail", "warn"]), "Alter Name für den Umgang mit Configuration-Cache-Problemen.")
        .status(Status::Deprecated {
            replacement: Some("org.gradle.configuration-cache.problems"),
            note: "seit Gradle 8.1 veraltet",
        }),
    // android.*
    KeyDef::new("android.useAndroidX", Bool, "AndroidX statt Support Library verwenden.")
        .default("true (AGP 9)")
        .rules(&[ValueRule::RedundantDefault { value: "true", since_agp: 9 }]),
    KeyDef::new("android.enableJetifier", Bool, "Support-Library-Abhängigkeiten nach AndroidX umschreiben.")
        .default("false")
        .rules(&[ValueRule::Discouraged {
            value: "true",
            note: "Jetifier ist nur für alte Support-Library-Abhängigkeiten nötig und kostet Build-Zeit",
        }]),
    KeyDef::new("android.nonTransitiveRClass", Bool, "R-Klassen enthalten nur eigene Ressourcen.")
        .default("true (AGP 8)")
        .rules(&[ValueRule::RedundantDefault { value: "true", since_agp: 8 }]),
    KeyDef::new("android.nonFinalResIds", Bool, "Ressourcen-IDs sind nicht final.")
        .default("true (AGP 8)")
        .rules(&[ValueRule::RedundantDefault { value: "true", since_agp: 8 }]),
    KeyDef::new("android.defaults.buildfeatures.buildconfig", Bool, "BuildConfig für alle Module erzeugen.")
        .default("false")
        .status(Status::Deprecated {
            replacement: None,
            note: "stattdessen `buildFeatures { buildConfig = true }` im Modul setzen",
        }),
    KeyDef::new("android.defaults.buildfeatures.aidl", Bool, "AIDL für alle Module aktivieren.").status(Status::Removed {
        since_agp: Some(9),
        note: "stattdessen `buildFeatures { aidl = true }` im Modul setzen",
    }),
    KeyDef::new("android.defaults.buildfeatures.renderscript", Bool, "RenderScript für alle Module aktivieren.")
        .status(Status::Removed {
            since_agp: Some(9),
            note: "stattdessen `buildFeatures { renderScript = true }` im Modul setzen",
        }),
    KeyDef::new("android.defaults.buildfeatures.resvalues", Bool, "resValues für alle Module.").default("false (AGP 9)"),
    KeyDef::new("android.defaults.buildfeatures.shaders", Bool, "Shader-Kompilierung für alle Module.").default("false (AGP 9)"),
    KeyDef::new("android.r8.integratedResourceShrinking", Bool, "Integriertes Resource Shrinking in R8.").status(
        Status::Removed { since_agp: Some(9), note: "in AGP 9 Standard; das Setzen ist ein Build-Fehler" },
    ),
    KeyDef::new("android.enableNewResourceShrinker.preciseShrinking", Bool, "Präzises Resource Shrinking.").status(
        Status::Removed { since_agp: Some(9), note: "in AGP 9 Standard; das Setzen ist ein Build-Fehler" },
    ),
    KeyDef::new("android.newDsl", Bool, "Neue AGP-DSL.")
        .default("true (AGP 9)")
        .rules(&[ValueRule::DeprecatedOptOut {
            value: "false",
            note: "Opt-out aus der neuen DSL ist veraltet und entfällt mit AGP 10",
        }]),
    KeyDef::new("android.builtInKotlin", Bool, "In AGP integrierte Kotlin-Unterstützung.")
        .default("true (AGP 9)")
        .rules(&[ValueRule::Discouraged {
            value: "false",
            note: "Opt-out aus Built-in Kotlin; nur als Übergang vorgesehen",
        }]),
    KeyDef::new("android.uniquePackageNames", Bool, "Paketnamen müssen eindeutig sein.").default("true (AGP 9)"),
    KeyDef::new("android.dependency.useConstraints", Bool, "Abhängigkeits-Constraints zwischen Konfigurationen.")
        .default("false (AGP 9)"),
    KeyDef::new("android.enableAppCompileTimeRClass", Bool, "R-Klasse zur Compile-Zeit für Apps.").default("true (AGP 9)"),
    KeyDef::new("android.sdk.defaultTargetSdkToCompileSdkIfUnset", Bool, "targetSdk fällt auf compileSdk zurück.")
        .default("true (AGP 9)"),
    KeyDef::new("android.onlyEnableUnitTestForTheTestedBuildType", Bool, "Unit-Tests nur für den getesteten Build-Typ.")
        .default("true (AGP 9)"),
    KeyDef::new("android.default.androidx.test.runner", Bool, "AndroidX-Test-Runner als Standard.").default("true (AGP 9)"),
    KeyDef::new("android.proguard.failOnMissingFiles", Bool, "Fehlende ProGuard-Dateien sind ein Fehler.")
        .default("true (AGP 9)"),
    KeyDef::new("android.r8.optimizedResourceShrinking", Bool, "Optimiertes Resource Shrinking in R8.").default("true (AGP 9)"),
    KeyDef::new("android.r8.strictFullModeForKeepRules", Bool, "Strikter Full Mode für Keep-Regeln.").default("true (AGP 9)"),
    KeyDef::new("android.r8.proguardAndroidTxt.disallowed", Bool, "`proguard-android.txt` verbieten.").default("true (AGP 9)"),
    KeyDef::new("android.r8.globalOptionsInConsumerRules.disallowed", Bool, "Globale Optionen in Consumer-Regeln verbieten.")
        .default("true (AGP 9)"),
    KeyDef::new("android.sourceset.disallowProvider", Bool, "Provider in Source-Sets verbieten.").default("true (AGP 9)"),
    KeyDef::new("android.custom.shader.path.required", Bool, "Eigener Shader-Pfad erforderlich.").default("true (AGP 9)"),
    KeyDef::new("android.enableR8.fullMode", Bool, "R8 Full Mode; `false` = ProGuard-Kompatibilitätsmodus.")
        .default("true"),
    KeyDef::new("android.useNewJarCreator", Bool, "Neuer JAR-Ersteller.").status(Status::Deprecated {
        replacement: None,
        note: "seit AGP 7 erzwungen – Eintrag entfernen",
    }),
    KeyDef::new("android.disableAutomaticComponentCreation", Bool, "Automatische Komponenten-Erstellung abschalten.")
        .status(Status::Deprecated { replacement: None, note: "seit AGP 8 wirkungslos – Eintrag entfernen" }),
    KeyDef::new("android.enableBuildCache", Bool, "Alter AGP-Build-Cache.")
        .status(Status::Removed { since_agp: None, note: "in AGP 7 entfernt – Gradle-Build-Cache verwenden" }),
    KeyDef::new("android.enableR8", Bool, "R8 statt ProGuard.")
        .status(Status::Removed { since_agp: None, note: "in AGP 7 entfernt – R8 ist immer aktiv" }),
    KeyDef::new("android.enableD8", Bool, "D8 statt DX.")
        .status(Status::Removed { since_agp: None, note: "in AGP 7 entfernt – D8 ist immer aktiv" }),
    // kotlin.* / ksp.*
    KeyDef::new("kotlin.code.style", Enum(&["official", "obsolete"]), "Kotlin-Codestil.").default("official"),
    KeyDef::new("kotlin.incremental", Bool, "Inkrementelle Kotlin-Kompilierung.").default("true"),
    KeyDef::new("kotlin.daemon.jvmargs", JvmArgs, "JVM-Argumente für den Kotlin-Daemon."),
    KeyDef::new("kotlin.mpp.androidSourceSetLayoutVersion", Int { min: 1 }, "KMP-Android-Source-Set-Layout.")
        .status(Status::Deprecated { replacement: None, note: "Layout v2 ist Standard – Eintrag entfernen" }),
    KeyDef::new("kotlin.native.ignoreDisabledTargets", Bool, "Warnung zu deaktivierten Native-Targets unterdrücken."),
    KeyDef::new("ksp.useKSP2", Bool, "KSP2 verwenden.").default("true"),
];
