# {{projectName}}

Kotlin-Multiplatform-Projekt mit Compose Multiplatform – Aufbau wie der KMP-Assistent von Android Studio (AGP 9).

| Modul | Inhalt |
|---|---|
| `shared` | Gemeinsamer Code und gemeinsame Oberfläche (`commonMain`: `App`, `HomeViewModel`, `Greeting`, `expect fun getPlatform()`); Ziele Android, JVM, iOS, JS, Wasm |
| `androidApp` | Android-App (`MainActivity` → `App()`) |
| `desktopApp` | Desktop-App (JVM, Compose Hot Reload) |
| `webApp` | Web-App (Kotlin/JS und Kotlin/Wasm) |
| `iosApp` | iOS-Einstieg (SwiftUI); Xcode-Projekt nur auf macOS, siehe `iosApp/README.md` |

## Bauen und Starten

* Android: `./gradlew :androidApp:assembleDebug`
* Desktop: `./gradlew :desktopApp:run` (mit Hot Reload: `./gradlew :desktopApp:hotRun --auto`)
* Web (Wasm): `./gradlew :webApp:wasmJsBrowserDevelopmentRun`, Web (JS): `./gradlew :webApp:jsBrowserDevelopmentRun`
* Tests: `./gradlew :shared:jvmTest` bzw. `:shared:testAndroidHostTest`

Auf dem Smartphone (CodeForgeMobile) lassen sich Android, Desktop-JVM-Tests und Web bauen; iOS-Ziele werden
übersprungen (`kotlin.native.ignoreDisabledTargets=true`).
