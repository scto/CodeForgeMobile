// Modul: :feature:editor
package com.codeforge.feature.editor.treesitter

import com.codeforge.core.domain.extension.TreeSitterLibraryProbe
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

/** Stellt den Zustand von Plugin-Tree-sitter-Bibliotheken für die Einstellungen bereit (API 6). */
@Module
@InstallIn(SingletonComponent::class)
object TreeSitterProbeModule {
    /** Prüfung über die Editor-Laufzeit (gleicher Cache wie beim Öffnen von Dateien). */
    @Provides
    fun treeSitterLibraryProbe(): TreeSitterLibraryProbe = TreeSitterLibraryProbe(TreeSitterLanguageSupport::probePluginLibrary)
}
