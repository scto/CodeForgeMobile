package com.codeforge.core.data.repository

import com.codeforge.core.domain.repository.GitSshPublicKey
import com.codeforge.core.resources.R
import com.codeforge.core.resources.Res
import org.apache.sshd.common.config.keys.KeyUtils
import org.apache.sshd.common.config.keys.writer.openssh.OpenSSHKeyPairResourceWriter
import org.apache.sshd.common.keyprovider.KeyPairProvider
import org.eclipse.jgit.api.TransportCommand
import org.eclipse.jgit.internal.transport.sshd.OpenSshServerKeyDatabase
import org.eclipse.jgit.transport.CredentialsProvider
import org.eclipse.jgit.transport.SshTransport
import org.eclipse.jgit.transport.sshd.ServerKeyDatabase
import org.eclipse.jgit.transport.sshd.SshdSessionFactory
import org.eclipse.jgit.transport.sshd.SshdSessionFactoryBuilder
import java.io.ByteArrayOutputStream
import java.io.File
import java.net.InetSocketAddress
import java.security.PublicKey

/**
 * SSH für JGit (Apache MINA sshd): Schlüssel und `known_hosts` aus `~/.ssh` der App-Umgebung.
 *
 * Unbekannte Hosts werden beim ersten Kontakt übernommen (`StrictHostKeyChecking=accept-new`, wie bei
 * GitHub/GitLab üblich); ein **geänderter** Hostschlüssel wird weiterhin abgelehnt (Schutz vor Man-in-the-Middle).
 * Ein ausdrücklich gesetztes `StrictHostKeyChecking` aus `~/.ssh/config` hat Vorrang.
 */
internal object GitSsh {

    private val KEY_NAMES = listOf("id_ed25519", "id_ecdsa", "id_rsa")
    private const val ED25519_BITS = 256

    init {
        // Android liefert nur ein gekürztes „BC“-Paket; sshd soll die Standard-Provider (Conscrypt) und für
        // Ed25519 net.i2p nutzen statt eines unvollständigen Bouncy Castle.
        if (System.getProperty("java.vm.vendor").orEmpty().contains("Android", ignoreCase = true)) {
            System.setProperty("org.apache.sshd.security.provider.BC.enabled", "false")
        }
    }

    /** Sitzungsfabrik für [sshDir] (Home = übergeordnetes Verzeichnis). */
    fun sessionFactory(sshDir: File): SshdSessionFactory {
        sshDir.mkdirs()
        return SshdSessionFactoryBuilder()
            .setHomeDirectory(sshDir.parentFile ?: sshDir)
            .setSshDirectory(sshDir)
            .setServerKeyDatabase { _, ssh ->
                AcceptNewServerKeys(OpenSshServerKeyDatabase(false, listOf(File(ssh, "known_hosts").toPath())))
            }
            .build(null)
    }

    /** Setzt Zugangsdaten und – für SSH-Remotes – die Sitzungsfabrik an einem JGit-Transportbefehl. */
    fun <C : TransportCommand<C, *>> C.configure(credentials: CredentialsProvider?, sshDir: File?): C {
        if (credentials != null) setCredentialsProvider(credentials)
        if (sshDir != null) {
            val factory by lazy { sessionFactory(sshDir) }
            setTransportConfigCallback { transport -> (transport as? SshTransport)?.sshSessionFactory = factory }
        }
        return this
    }

    /** `true` für SSH-Adressen (`git@host:pfad`, `ssh://…`). */
    fun isSshUrl(url: String?): Boolean {
        val u = url?.trim().orEmpty()
        return u.startsWith("ssh://") || u.startsWith("git+ssh://") ||
            (!u.contains("://") && Regex("""^[\w.-]+@[\w.-]+:.+""").matches(u))
    }

    /** Erster vorhandener öffentlicher Schlüssel in [sshDir]. */
    fun publicKey(sshDir: File): GitSshPublicKey? = KEY_NAMES.asSequence()
        .map { File(sshDir, "$it.pub") }
        .firstOrNull { it.isFile }
        ?.let { GitSshPublicKey(it.path, it.readText().trim()) }

    /** Erzeugt `id_ed25519`/`id_ed25519.pub` in [sshDir] (Rechte 600/644). */
    fun generate(sshDir: File, comment: String, overwrite: Boolean): GitSshPublicKey {
        sshDir.mkdirs()
        val privateFile = File(sshDir, "id_ed25519")
        val publicFile = File(sshDir, "id_ed25519.pub")
        check(overwrite || !privateFile.exists()) { Res.string(R.string.data_ssh_schluessel_existiert) }
        val pair = KeyUtils.generateKeyPair(KeyPairProvider.SSH_ED25519, ED25519_BITS)
        val privateBytes = ByteArrayOutputStream().also {
            OpenSSHKeyPairResourceWriter.INSTANCE.writePrivateKey(pair, comment, null, it)
        }.toByteArray()
        val publicBytes = ByteArrayOutputStream().also {
            OpenSSHKeyPairResourceWriter.INSTANCE.writePublicKey(pair, comment, it)
        }.toByteArray()
        privateFile.writeBytes(privateBytes)
        privateFile.setReadable(false, false)
        privateFile.setReadable(true, true)
        privateFile.setWritable(false, false)
        privateFile.setWritable(true, true)
        publicFile.writeBytes(publicBytes)
        return GitSshPublicKey(publicFile.path, String(publicBytes, Charsets.UTF_8).trim())
    }

    /** Übernimmt neue Hostschlüssel (accept-new), solange die SSH-Konfiguration nichts Strengeres verlangt. */
    private class AcceptNewServerKeys(private val delegate: ServerKeyDatabase) : ServerKeyDatabase {
        override fun lookup(
            connectAddress: String,
            remoteAddress: InetSocketAddress,
            config: ServerKeyDatabase.Configuration,
        ): List<PublicKey> = delegate.lookup(connectAddress, remoteAddress, config)

        override fun accept(
            connectAddress: String,
            remoteAddress: InetSocketAddress,
            serverKey: PublicKey,
            config: ServerKeyDatabase.Configuration,
            provider: CredentialsProvider?,
        ): Boolean = delegate.accept(connectAddress, remoteAddress, serverKey, AcceptNewConfig(config), provider)
    }

    private class AcceptNewConfig(private val base: ServerKeyDatabase.Configuration) : ServerKeyDatabase.Configuration by base {
        override fun getStrictHostKeyChecking(): ServerKeyDatabase.Configuration.StrictHostKeyChecking =
            when (val s = base.strictHostKeyChecking) {
                ServerKeyDatabase.Configuration.StrictHostKeyChecking.ASK -> ServerKeyDatabase.Configuration.StrictHostKeyChecking.ACCEPT_NEW
                else -> s
            }
    }
}
