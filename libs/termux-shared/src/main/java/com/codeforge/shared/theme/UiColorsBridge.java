package com.codeforge.shared.theme;

/**
 * Brücke zwischen dem Compose-Theme der App und den XML-Views des Terminals (UI3 Schritt 2, Teil A.4).
 *
 * Die App veröffentlicht bei jedem Theme-Wechsel die Farben des aktiven Schemas (auch Nutzer-, Dynamic- oder
 * Extension-Theme); {@code TermuxActivity} liest sie beim Fortsetzen und färbt Sitzungsleiste, Drawer, Extra-Tasten
 * und Eingabefeld um. Ohne Veröffentlichung gelten die XML-Farben des CodeForge-Standardschemas.
 */
public final class UiColorsBridge {

    /** Farben eines Schemas als ARGB-Werte. */
    public static final class Colors {
        public final int surfaceLow;
        public final int surfaceHigh;
        public final int onSurface;
        public final int onSurfaceVariant;
        public final int primary;
        public final int outlineVariant;
        public final int error;
        public final boolean isDark;

        public Colors(int surfaceLow, int surfaceHigh, int onSurface, int onSurfaceVariant, int primary,
                      int outlineVariant, int error, boolean isDark) {
            this.surfaceLow = surfaceLow;
            this.surfaceHigh = surfaceHigh;
            this.onSurface = onSurface;
            this.onSurfaceVariant = onSurfaceVariant;
            this.primary = primary;
            this.outlineVariant = outlineVariant;
            this.error = error;
            this.isDark = isDark;
        }

        /** Markenfarbe mit 14 % Deckkraft (gedrückte/aktive Taste, gewählte Sitzung). */
        public int brand14() {
            return (0x24 << 24) | (primary & 0x00FFFFFF);
        }
    }

    private static volatile Colors sColors;
    private static volatile int sVersion;

    private UiColorsBridge() {}

    /** Von der App bei jedem Theme-Wechsel aufgerufen. */
    public static void publish(Colors colors) {
        sColors = colors;
        sVersion++;
    }

    /** Zuletzt veröffentlichte Farben oder {@code null}. */
    public static Colors current() {
        return sColors;
    }

    /** Wächst bei jeder Veröffentlichung; erlaubt Views, unnötiges Umfärben zu überspringen. */
    public static int version() {
        return sVersion;
    }
}
