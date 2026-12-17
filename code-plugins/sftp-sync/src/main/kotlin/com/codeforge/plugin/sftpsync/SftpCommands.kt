package com.codeforge.plugin.sftpsync

/** Erzeugt Shell-Befehle für Upload und Download (rsync, sonst scp). */
object SftpCommands {
    /** In einfache Anführungszeichen setzen. */
    fun q(s: String): String = "'" + s.replace("'", "'\\''") + "'"

    /** Optionen für ssh/scp. */
    fun sshOpts(c: SftpConfig, batch: Boolean = false, scp: Boolean = false): String = buildList {
        add(if (scp) "-P ${c.port}" else "-p ${c.port}")
        if (c.identity.isNotBlank()) add("-i ${q(c.identity)}")
        if (batch) add("-o BatchMode=yes")
    }.joinToString(" ")

    /** Verbindungstest. */
    fun test(c: SftpConfig, batch: Boolean = false): String =
        "ssh ${sshOpts(c, batch)} ${q(c.target)} ${q("echo verbunden: \$(hostname) && uname -sm")}"

    /** Lädt [localFile] nach [remoteFile] hoch (Zielordner wird angelegt). */
    fun uploadFile(c: SftpConfig, localFile: String, remoteFile: String, batch: Boolean = false): String {
        val dir = remoteFile.substringBeforeLast('/', "")
        val mkdir = "ssh ${sshOpts(c, batch)} ${q(c.target)} ${q("mkdir -p " + q(dir.ifEmpty { "." }))}"
        return "$mkdir && " + either(
            "rsync -azs -e ${q("ssh " + sshOpts(c, batch))} ${q(localFile)} ${q(c.target + ":" + remoteFile)}",
            "scp ${sshOpts(c, batch, scp = true)} ${q(localFile)} ${q(c.target + ":" + remoteFile)}",
        )
    }

    /** Synchronisiert den Ordner [localDir] nach [remoteDir] (mit Ausschlüssen; scp ohne Ausschlüsse). */
    fun uploadDir(c: SftpConfig, localDir: String, remoteDir: String, delete: Boolean = c.deleteRemote, batch: Boolean = false): String {
        val mkdir = "ssh ${sshOpts(c, batch)} ${q(c.target)} ${q("mkdir -p " + q(remoteDir))}"
        val excludes = c.exclude.joinToString("") { " --exclude=${q(it)}" }
        val del = if (delete) " --delete" else ""
        return "$mkdir && " + either(
            "rsync -azs --info=progress2$del$excludes -e ${q("ssh " + sshOpts(c, batch))} ${q(localDir.trimEnd('/') + "/")} ${q(c.target + ":" + remoteDir.trimEnd('/') + "/")}",
            "scp -r ${sshOpts(c, batch, scp = true)} ${q(localDir.trimEnd('/'))}/. ${q(c.target + ":" + remoteDir.trimEnd('/') + "/")}",
        )
    }

    /** Holt [remoteFile] nach [localFile]. */
    fun downloadFile(c: SftpConfig, remoteFile: String, localFile: String): String = either(
        "rsync -azs -e ${q("ssh " + sshOpts(c))} ${q(c.target + ":" + remoteFile)} ${q(localFile)}",
        "scp ${sshOpts(c, scp = true)} ${q(c.target + ":" + remoteFile)} ${q(localFile)}",
    )

    /** Holt den Ordner [remoteDir] nach [localDir] (ohne Löschen lokaler Dateien). */
    fun downloadDir(c: SftpConfig, remoteDir: String, localDir: String): String {
        val excludes = c.exclude.joinToString("") { " --exclude=${q(it)}" }
        return either(
            "rsync -azs --info=progress2$excludes -e ${q("ssh " + sshOpts(c))} ${q(c.target + ":" + remoteDir.trimEnd('/') + "/")} ${q(localDir.trimEnd('/') + "/")}",
            "scp -r ${sshOpts(c, scp = true)} ${q(c.target + ":" + remoteDir.trimEnd('/') + "/.")} ${q(localDir.trimEnd('/') + "/")}",
        )
    }

    /** Entfernter Pfad für [relative] (relativ zur Projektwurzel). */
    fun remote(c: SftpConfig, relative: String): String =
        if (relative.isEmpty() || relative == ".") c.remotePath else c.remotePath.trimEnd('/') + "/" + relative.trimStart('/')

    private fun either(rsync: String, scp: String) = "if command -v rsync >/dev/null 2>&1; then $rsync; else $scp; fi"
}
