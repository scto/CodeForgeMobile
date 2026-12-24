package com.codeforge.shared.termux.shell.command.environment;

import androidx.annotation.NonNull;

import com.codeforge.shared.termux.TermuxConstants;

import java.io.File;

/**
 * CodeForgeMobile: aktive Linux-Umgebung (Termux oder Ubuntu per PRoot) und ihre Pfade. Die Wahl steht in
 * {@code files/.cfm-linux}; Ubuntu gilt nur, wenn das Rootfs fertig eingerichtet ist ({@code rootfs/.cf-installed}).
 *
 * <p>Im Ubuntu-Modus ist {@link #prefix()} der Host-Pfad von {@code rootfs/usr}. Weil der App-Ordner in PRoot unter
 * demselben Pfad eingebunden ist, gelten diese Pfade außen (Dateiprüfungen der App) und innen (Prozesse in Ubuntu).
 */
public final class CfLinuxEnvironment {

    private static final String ACTIVE_FILE = ".cfm-linux";
    private static final String UBUNTU = "UBUNTU";
    private static final String MARKER = ".cf-installed";

    private static volatile long cachedStamp = -1;
    private static volatile boolean cachedUbuntu = false;

    private CfLinuxEnvironment() {}

    /** Wurzel der Ubuntu-Dateien. */
    @NonNull
    public static File ubuntuBase() {
        return new File(TermuxConstants.TERMUX_FILES_DIR_PATH, "ubuntu");
    }

    /** Ubuntu-Rootfs (Host-Pfad). */
    @NonNull
    public static File rootfs() {
        return new File(ubuntuBase(), "rootfs");
    }

    /** Ob Ubuntu gewählt und eingerichtet ist (zwischengespeichert, erneuert bei Änderung der Dateien). */
    public static boolean isUbuntu() {
        File choice = new File(TermuxConstants.TERMUX_FILES_DIR_PATH, ACTIVE_FILE);
        File marker = new File(rootfs(), MARKER);
        long stamp = choice.lastModified() * 31 + marker.lastModified();
        if (stamp != cachedStamp) {
            boolean ubuntu = false;
            if (marker.isFile() && choice.isFile()) {
                try {
                    byte[] bytes = java.nio.file.Files.readAllBytes(choice.toPath());
                    ubuntu = UBUNTU.equals(new String(bytes, java.nio.charset.StandardCharsets.UTF_8).trim());
                } catch (java.io.IOException ignored) {
                    ubuntu = false;
                }
            }
            cachedUbuntu = ubuntu;
            cachedStamp = stamp;
        }
        return cachedUbuntu;
    }

    /** Verwirft den Zwischenspeicher (nach dem Umschalten). */
    public static void invalidate() {
        cachedStamp = -1;
    }

    /** Prefix der aktiven Umgebung: Termux {@code $PREFIX} bzw. {@code rootfs/usr}. */
    @NonNull
    public static String prefix() {
        return isUbuntu() ? new File(rootfs(), "usr").getPath() : TermuxConstants.TERMUX_PREFIX_DIR_PATH;
    }

    /** Ordner der JDKs ({@code $PREFIX/lib/jvm}). */
    @NonNull
    public static String jvmDir() {
        return prefix() + "/lib/jvm";
    }

    /** SDK-Root der aktiven Umgebung ohne Properties-Override: Termux {@code $PREFIX/opt/android-sdk}, Ubuntu {@code /opt/android-sdk}. */
    @NonNull
    public static String defaultSdkRoot() {
        return isUbuntu() ? new File(rootfs(), "opt/android-sdk").getPath()
            : TermuxConstants.TERMUX_PREFIX_DIR_PATH + "/opt/android-sdk";
    }
}
