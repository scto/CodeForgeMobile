# iosApp

Das iOS-Projekt lässt sich nur auf macOS mit Xcode bauen.

1. In Xcode „File › New › Project › iOS App“ (SwiftUI) in diesem Ordner anlegen, Name `iosApp`,
   Bundle-ID `{{packageName}}.ios` (siehe `Configuration/Config.xcconfig`).
2. Die erzeugten `iOSApp.swift`/`ContentView.swift` durch die Dateien in `iosApp/` ersetzen.
3. Unter „Build Phases“ vor „Compile Sources“ ein Run-Script einfügen:
   `cd "$SRCROOT/.." && ./gradlew :shared:embedAndSignAppleFrameworkForXcode`
4. „Build Settings › Framework Search Paths“: `$(SRCROOT)/../shared/build/xcode-frameworks/$(CONFIGURATION)/$(SDK_NAME)`,
   „Other Linker Flags“: `-framework Shared`.
