// Modul: :libs:plugin-impl
package com.codeforge.libs.plugin_impl

import com.codeforge.core.domain.workspace.WorkspaceSessionRepository
import com.codeforge.core.domain.workspace.WorkspaceTrustRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

/** Bindet den geöffneten Workspace (Workspace-Datei oder Ordner) und das Workspace-Vertrauen. */
@Module
@InstallIn(SingletonComponent::class)
abstract class WorkspaceSessionModule {
    /** [WorkspaceSessionStore] als [WorkspaceSessionRepository]. */
    @Binds
    @Singleton
    abstract fun bindWorkspaceSessions(impl: WorkspaceSessionStore): WorkspaceSessionRepository

    /** [WorkspaceTrustStore] als [WorkspaceTrustRepository]. */
    @Binds
    @Singleton
    abstract fun bindWorkspaceTrust(impl: WorkspaceTrustStore): WorkspaceTrustRepository
}
