package com.codeforge.core.data

import com.codeforge.core.domain.repository.GitSafeDirectoryRepository

/** Test-Fake: merkt sich, für welche Repositories `ensure` aufgerufen wurde. */
class FakeGitSafeDirectoryRepository : GitSafeDirectoryRepository {
    val ensuredRoots = mutableListOf<String>()

    override fun ensure(repoRoot: String): Result<Boolean> {
        ensuredRoots += repoRoot
        return Result.success(false)
    }
}
