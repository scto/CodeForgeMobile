/**
 * Modul: :feature:build
 * @author Thomas Schmid
 */
package com.codeforge.feature.build

import java.io.File

/**
 * Task-Liste für Flutter-Projekte: Der Build bildet `assemble<Variante>` auf `flutter build apk` ab (siehe
 * FlutterCommand in :libs:gradle-tooling-bridge); weitere Befehle laufen als `flutter …`.
 */
internal object FlutterTasks {
    private const val GROUP = "flutter"

    /** Angebotene Tasks (Name = Befehl). */
    val ALL: List<GradleTaskInfo> = listOf(
        GradleTaskInfo("assembleDebug", GROUP, "flutter build apk --debug"),
        GradleTaskInfo("assembleRelease", GROUP, "flutter build apk --release"),
        GradleTaskInfo("assembleProfile", GROUP, "flutter build apk --profile"),
        GradleTaskInfo("flutter pub get", GROUP, "Abhängigkeiten laden"),
        GradleTaskInfo("flutter pub upgrade", GROUP, "Abhängigkeiten aktualisieren"),
        GradleTaskInfo("flutter build appbundle", GROUP, "App Bundle (.aab) bauen"),
        GradleTaskInfo("flutter analyze", GROUP, "Statische Analyse"),
        GradleTaskInfo("flutter test", GROUP, "Tests ausführen"),
        GradleTaskInfo("flutter clean", GROUP, "Build-Ordner löschen"),
        GradleTaskInfo("flutter doctor -v", GROUP, "Installation prüfen"),
        GradleTaskInfo("flutter create --platforms=android .", GROUP, "Android-Ordner (neu) anlegen"),
    )

    /** Flutter-Projekt ohne eigenen Gradle-Wrapper im Wurzelordner. */
    fun isFlutterProject(root: File): Boolean = File(root, "pubspec.yaml").isFile && !File(root, "gradlew").exists()
}
