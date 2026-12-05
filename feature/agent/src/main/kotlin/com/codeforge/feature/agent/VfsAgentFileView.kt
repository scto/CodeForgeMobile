/**
 * Modul: :feature:agent
 * @author Thomas Schmid
 */
package com.codeforge.feature.agent

import com.codeforge.libs.agent.AgentFileView
import com.codeforge.libs.indexing_api.ProjectVfs

/** Projektsicht des Agenten über das VFS: Dateiliste aus dem Index, Inhalte aus Cache/Editor-Puffern. */
internal class VfsAgentFileView(private val vfs: ProjectVfs, private val rootPath: String) : AgentFileView {
    override fun files(): List<String>? = vfs.cachedFiles(rootPath)?.map { it.path }

    override fun readText(path: String, maxBytes: Long): String? = vfs.readText(path, maxBytes)
}
