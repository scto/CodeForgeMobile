package com.codeforge.core.data.repository

import android.content.Context
import com.codeforge.core.domain.repository.GitSshKeyRepository
import com.codeforge.core.domain.repository.GitSshPublicKey
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

/** SSH-Schlüssel im `~/.ssh` der App-Umgebung (`files/home/.ssh`, wie im Terminal). */
@Singleton
class GitSshKeyRepositoryImpl @Inject constructor(
    @ApplicationContext private val context: Context,
) : GitSshKeyRepository {

    private fun dir() = File(File(context.filesDir, "home"), ".ssh")

    override fun sshDirectory(): String = dir().apply { mkdirs() }.path

    override suspend fun publicKey(): Result<GitSshPublicKey?> =
        withContext(Dispatchers.IO) { runCatching { GitSsh.publicKey(dir()) } }

    override suspend fun generateKey(comment: String, overwrite: Boolean): Result<GitSshPublicKey> =
        withContext(Dispatchers.IO) { runCatching { GitSsh.generate(dir(), comment.trim(), overwrite) } }
}
