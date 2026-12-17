import com.codeforge.buildlogic.DownloadUtils
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.internal.os.OperatingSystem
import java.io.File

/**
 * Lädt die Bootstrap-Pakete des Terminals herunter und erzeugt daraus die Assembly-Datei
 * `src/main/cpp/termux-bootstrap-zip.S` (per `.incbin` ins native Modul eingebettet).
 *
 * Angepasst aus assets/TerminalBootstrapPackagesPlugin.kt für CodeForgeMobile. Gegenüber der
 * Vorlage läuft die Arbeit in einem Task (`embedTerminalBootstrap`, hängt an `preBuild`) statt
 * beim Konfigurieren – Gradle-Sync/IDE-Import brauchen so kein Netz mehr.
 *
 * Überschreibbar per `-P…`/`gradle.properties`:
 * - `codeforgeBootstrapVersion`     Release-Tag-Suffix (Standard: [BOOTSTRAP_PACKAGES_VERSION])
 * - `codeforgeBootstrapUrlTemplate` URL mit `%1$s` = Version, `%2$s` = ABI
 * - `codeforgeBootstrapSha256.<abi>` erwartete Prüfsumme je ABI (`aarch64`, `arm`, `x86_64`)
 * - `codeforgeBootstrapSkip=true`   Task überspringen (Offline-/CI-Build mit vorhandener .S-Datei)
 *
 * ACHTUNG: Die Standard-Pakete (AndroidIDE) sind für den Prefix
 * `/data/data/com.itsaky.androidide/files/usr` gebaut. Läuft die App als `com.codeforge.app`,
 * muss über `codeforgeBootstrapUrlTemplate` auf einen passend gebauten Fork gezeigt werden
 * (siehe docs/sub/TERMUX-PORTING.md).
 *
 * @author Thomas Schmid
 */
class TerminalBootstrapPackagesPlugin : Plugin<Project> {

    companion object {
        /** ABI → SHA-256 des Bootstrap-ZIPs. */
        private val BOOTSTRAP_PACKAGES = mapOf(
            "aarch64" to "05bb4a96a74e955333cc96139f6d05df394bfa8f2b18d29a29bb0f6b4b914279",
            "arm" to "2ba9e7e5e0d129776a80e70da115fc6bf258105a008be07fc5087eda30111ad0",
        )

        /** Tag-Suffix des GitHub-Releases. */
        private const val BOOTSTRAP_PACKAGES_VERSION = "16.12.2023"

        private const val PACKAGES_DOWNLOAD_URL =
            "https://github.com/AndroidIDEOfficial/terminal-packages/releases/download/bootstrap-%1\$s/bootstrap-%2\$s.zip"
    }

    override fun apply(target: Project) {
        with(target) {
            val version = (findProperty("codeforgeBootstrapVersion") as String?) ?: BOOTSTRAP_PACKAGES_VERSION
            val urlTemplate = (findProperty("codeforgeBootstrapUrlTemplate") as String?) ?: PACKAGES_DOWNLOAD_URL
            val skip = (findProperty("codeforgeBootstrapSkip") as String?)?.toBoolean() ?: false
            val checksums = BOOTSTRAP_PACKAGES.mapValues { (abi, default) ->
                (findProperty("codeforgeBootstrapSha256.$abi") as String?) ?: default
            }
            val bootstrapOut = layout.buildDirectory.dir("bootstrap-packages").get().asFile
            val asmFile = file("src/main/cpp/termux-bootstrap-zip.S")

            val embed = tasks.register("embedTerminalBootstrap") {
                group = "codeforge"
                description = "Lädt die Bootstrap-Pakete und bettet sie als .S-Blob ein (termux-bootstrap-zip.S)."
                // Auch die ZIPs sind Ausgaben: Der .S-Blob verweist per .incbin auf sie. Fehlen sie (z. B. nach
                // `clean` oder gelöschtem build-Ordner, während die .S in src/ bleibt), muss der Task neu laufen –
                // sonst meldet er UP-TO-DATE und ndk-build findet bootstrap-<abi>.zip nicht.
                outputs.file(asmFile)
                outputs.files(checksums.keys.map { File(bootstrapOut, "bootstrap-$it.zip") })
                inputs.property("version", version)
                inputs.property("urlTemplate", urlTemplate)
                inputs.property("checksums", checksums)
                onlyIf { !skip }

                doLast {
                    val files = checksums.map { (abi, sha256) ->
                        val zip = File(bootstrapOut, "bootstrap-$abi.zip")
                        zip.parentFile.mkdirs()
                        DownloadUtils.doDownload(
                            file = zip,
                            remoteUrl = urlTemplate.format(version, abi),
                            expectedChecksum = sha256,
                            logger = logger,
                        )
                        abi to zip
                    }.toMap()

                    asmFile.parentFile.mkdirs()
                    asmFile.writeText(
                        """
                        .global blob
                        .global blob_size
                        .section .rodata
                    blob:
                    #if defined __aarch64__
                        .incbin "${escapePathOnWindows(files.getValue("aarch64").absolutePath)}"
                    #elif defined __arm__
                        .incbin "${escapePathOnWindows(files.getValue("arm").absolutePath)}"
                    #else
                        .byte 0
                    #endif
                    1:
                    blob_size:
                        .int 1b - blob
                    """.trimIndent() + "\n",
                    )
                }
            }

            tasks.matching { it.name == "preBuild" }.configureEach { dependsOn(embed) }
        }
    }

    private fun escapePathOnWindows(path: String): String =
        if (OperatingSystem.current().isWindows) path.replace("\\", "\\\\") else path
}
