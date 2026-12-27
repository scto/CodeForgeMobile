/**
 * Code-Plugins (API 4, nur Sideload). Alle bauen: `./gradlew :plugins:code:packageAll` → plugins/code/out/<modul>/<id>.zip
 * Signieren: CF_PLUGIN_SIGNING_KEY=/pfad/schluessel.pem setzen (siehe docs/plugins/signaturen.md).
 */
tasks.register("packageAll") {
    group = "codeforge plugin"
    description = "Baut alle Code-Plugins nach plugins/code/out."
    dependsOn(subprojects.map { "${it.path}:packagePlugin" })
}
