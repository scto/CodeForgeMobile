// Modul: :core:domain
package com.codeforge.core.domain.repository

/** Öffentlicher SSH-Schlüssel: Datei [path] und Inhalt [text] (eine Zeile im OpenSSH-Format). */
data class GitSshPublicKey(val path: String, val text: String)

/**
 * SSH-Schlüssel für Git-Remotes (`git@github.com:…`, `ssh://…`). Liegen im `~/.ssh` der App-Umgebung, also dort, wo
 * auch `ssh`/`git` im Terminal suchen; `known_hosts` und `config` gelten für beide.
 */
interface GitSshKeyRepository {
    /** Verzeichnis `~/.ssh` (wird bei Bedarf angelegt). */
    fun sshDirectory(): String

    /** Vorhandener öffentlicher Schlüssel (`id_ed25519.pub`, `id_ecdsa.pub`, `id_rsa.pub`), sonst `null`. */
    suspend fun publicKey(): Result<GitSshPublicKey?>

    /**
     * Erzeugt ein neues Ed25519-Schlüsselpaar `id_ed25519` (ohne Passphrase) mit [comment] (z. B. E-Mail).
     * Ein vorhandenes Paar wird nur mit [overwrite] ersetzt.
     */
    suspend fun generateKey(comment: String, overwrite: Boolean = false): Result<GitSshPublicKey>
}
