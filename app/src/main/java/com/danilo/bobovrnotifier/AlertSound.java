package com.danilo.bobovrnotifier;

/** The alert sounds the user can pick between, in the order they appear in the UI. */
public enum AlertSound {
    SIRENE("sirene", "Sirene", "Dois tons alternados, o mais chamativo", R.raw.alert_sirene),
    BIPES("bipes", "Bipes", "Grupos de bipes curtos e agudos", R.raw.alert_bipes),
    GRAVE("grave", "Grave", "Alarme grave pulsante, menos estridente", R.raw.alert_grave),
    SINO("sino", "Sino", "Sequência de sinos, o mais suave", R.raw.alert_sino);

    /** Stable key persisted in preferences — never rename these. */
    public final String key;
    public final String label;
    public final String description;
    public final int rawResId;

    AlertSound(String key, String label, String description, int rawResId) {
        this.key = key;
        this.label = label;
        this.description = description;
        this.rawResId = rawResId;
    }

    public static AlertSound fromKey(String key) {
        for (AlertSound sound : values()) {
            if (sound.key.equals(key)) return sound;
        }
        return SIRENE;
    }
}
