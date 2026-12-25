package com.codeforge.shared.termux.shell.command.runner.terminal;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.Map;

/**
 * CodeForgeMobile: liefert statt der Termux-Login-Shell eine andere Shell (Ubuntu per PRoot). Ist ein Provider
 * gesetzt und gibt er eine {@link Spec} zurück, startet {@link TermuxSession} diese Shell.
 */
public interface SessionShellProvider {

    /** Startbeschreibung einer Shell. */
    final class Spec {
        /** Programm (z. B. proot). */
        @NonNull public final String executable;
        /** Argumente ohne argv[0]. */
        @NonNull public final String[] arguments;
        /** Zusätzliche/überschreibende Umgebungsvariablen. */
        @NonNull public final Map<String, String> environment;
        /** Arbeitsverzeichnis des Prozesses. */
        @NonNull public final String workingDirectory;

        public Spec(@NonNull String executable, @NonNull String[] arguments, @NonNull Map<String, String> environment,
                    @NonNull String workingDirectory) {
            this.executable = executable;
            this.arguments = arguments;
            this.environment = environment;
            this.workingDirectory = workingDirectory;
        }
    }

    /** Login-Shell für [workingDirectory] oder {@code null} für die normale Termux-Shell. */
    @Nullable
    Spec loginShell(@NonNull String workingDirectory);
}
