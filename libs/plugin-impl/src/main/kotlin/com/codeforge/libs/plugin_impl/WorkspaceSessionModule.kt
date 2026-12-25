// Modul: :libs:plugin-impl
package com.codeforge.libs.plugin_impl

import com.codeforge.core.domain.workspace.WorkspaceSessionRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

/** Bindet den geöffneten Workspace (Workspace-Datei oder Ordner). */
@Module
@InstallIn(SingletonComponent::class)
abstract class WorkspaceSessionModule {
    /** [WorkspaceSessionStore] als [WorkspaceSessionRepository]. */
    @Binds
    @Singleton
    abstract fun bindWorkspaceSessions(impl: WorkspaceSessionStore): WorkspaceSessionRepository
}
