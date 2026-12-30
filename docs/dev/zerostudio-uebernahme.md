# Übernahmen aus ZeroStudio

Quelle: [scto/ZeroStudio](https://github.com/scto/ZeroStudio), Lizenz **AGPL-3.0**. CodeForgeMobile steht unter
GPL-3.0; GPL-3.0 §13 erlaubt die Kombination mit AGPL-3.0-Code, die übernommenen Teile behalten aber ihre AGPL-Bedingungen
(u. a. Quellcode-Angebot bei Nutzung über ein Netzwerk). Jede portierte Datei trägt einen Herkunftshinweis.
Keine Rechtsberatung – bei Weitergabe unter anderer Lizenz die Rechteinhaber fragen.

## Übernommen

| ZeroStudio | CodeForgeMobile | Stand |
|---|---|---|
| `core/actions/core` (Action-API und Laufzeit) | `:libs:actions-core`, Paket `com.codeforge.libs.actions` | vollständig, 165 Tests grün (2 Upstream-Testfehler korrigiert) |
| `core/shortcuts/core` (Modelle, Registry, Konfliktprüfung) | `:libs:actions-core`, Paket `com.codeforge.libs.shortcuts` | nur die drei Dateien, die die Action-API braucht |
| – | `ActionCommandBridge` (`:libs:plugin-impl`) | spiegelt Aktionen als `action.<id>` ins IDE-Befehlsverzeichnis |

Bestand an detekt-Funden des portierten Codes: `config/detekt/baseline/libs-actions-core.xml` (2-Leerzeichen-Einzug,
Stil von ZeroStudio). Neue Funde brechen den Build wie überall.

### Eine Aktion anmelden

```kotlin
class GitActions @Inject constructor(private val git: GitRepository) : ActionProvider {
    override val id = ActionProviderId("cfm.git")
    override fun actions(): Collection<ActionHandler> = listOf(
        object : ActionHandler {
            override val definition = ActionDefinition(id = ActionId("cfm.git.fetch-all"), providerId = id, title = "Alle Remotes holen")
            override suspend fun evaluate(context: ActionContext) = ActionState(revision = context.revision)
            override suspend fun execute(request: ActionExecutionRequest) = ActionResult.Success()
        },
    )
}
// irgendwo mit Lebensdauer der App/des Projekts:
val registration = actionRuntime.registerProvider(gitActions) // erscheint als Befehl „action.cfm.git.fetch-all“
```

## Nicht übernommen

- **`core/actions/compose`** (≈ 26 000 Zeilen Material-3-Renderer): eigenes Designsystem, kollidiert mit `:libs:ui3-kit`.
  Für Menüs/Leisten aus Aktionsbäumen (`ActionRuntime.resolveTree`) eigene UI3-Renderer bauen, wenn nötig.
- **`core/actions/src`** (alte `ActionsRegistry`/`ActionItem` mit Android-Menüs und Sora-Abhängigkeit): Altlast, die
  ZeroStudio selbst ablöst.
- **`gradle-tooling/`**: Bewertung siehe unten.

## Bewertung `gradle-tooling` (Stand der Prüfung)

`gradle-tooling/` besteht aus 23 Unterprojekten mit je einer `build.gradle.kts` und ausführlicher Planungs-Doku
(`docs/`, ~1 100 Zeilen) – **ohne eine Zeile Quellcode**. Die Architektur setzt auf die Gradle Tooling API im
App-Prozess; ZeroStudio nennt dafür selbst einen offenen Machbarkeitsnachweis unter Android ART.

Für CodeForgeMobile **derzeit nicht sinnvoll**:

- Es gibt nichts Lauffähiges zu übernehmen; der Plan müsste komplett neu implementiert werden.
- CodeForgeMobile baut Gradle-Projekte bereits zuverlässig über `:libs:gradle-tooling-bridge` (Gradle im Terminal,
  Ausgabe-Parser, aapt2-Override, Flutter-Spiegelung). Die Tooling API auf ART bringt zusätzliche Risiken
  (Klassenlader, Daemon-Kommunikation, Speicher) ohne fertigen Nutzen.
- Lohnende Ideen für später: Gradle-Problems-API-Auswertung (`gradle-diagnostics`) und Kompatibilitätsmatrix
  Gradle/AGP/JDK (`gradle-compatibility`) – beides lässt sich auf die bestehende Bridge aufsetzen.
