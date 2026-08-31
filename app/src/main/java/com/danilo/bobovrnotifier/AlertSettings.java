package com.danilo.bobovrnotifier;

import android.content.Context;
import android.content.SharedPreferences;

/**
 * User preferences for the alert, backed by SharedPreferences.
 *
 * Read fresh on every alert rather than cached, so a change made in the UI
 * applies to the very next alert without restarting the service.
 */
public final class AlertSettings {
    private static final String PREFS = "alert_settings";
    private static final String KEY_SOUND = "sound";
    private static final String KEY_VOLUME = "volume_percent";
    private static final String KEY_VIBRATE = "vibrate";
    private static final String KEY_DURATION = "duration_seconds";

    public static final int DEFAULT_VOLUME_PERCENT = 100;

    /** The sounds in res/raw are all exactly MAX_DURATION_SECONDS long. */
    public static final int MIN_DURATION_SECONDS = 1;
    public static final int MAX_DURATION_SECONDS = 5;

    private final SharedPreferences prefs;

    public AlertSettings(Context context) {
        this.prefs = context.getApplicationContext()
                .getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    public AlertSound getSound() {
        return AlertSound.fromKey(prefs.getString(KEY_SOUND, AlertSound.SIRENE.key));
    }

    public void setSound(AlertSound sound) {
        prefs.edit().putString(KEY_SOUND, sound.key).apply();
    }

    /** 0..100, as shown on the slider. */
    public int getVolumePercent() {
        int value = prefs.getInt(KEY_VOLUME, DEFAULT_VOLUME_PERCENT);
        return Math.max(0, Math.min(100, value));
    }

    public void setVolumePercent(int percent) {
        prefs.edit().putInt(KEY_VOLUME, Math.max(0, Math.min(100, percent))).apply();
    }

    /** How long the alert plays, in seconds. */
    public int getDurationSeconds() {
        int value = prefs.getInt(KEY_DURATION, MAX_DURATION_SECONDS);
        return Math.max(MIN_DURATION_SECONDS, Math.min(MAX_DURATION_SECONDS, value));
    }

    public void setDurationSeconds(int seconds) {
        prefs.edit().putInt(KEY_DURATION, Math.max(MIN_DURATION_SECONDS,
                Math.min(MAX_DURATION_SECONDS, seconds))).apply();
    }

    public boolean isVibrationEnabled() {
        return prefs.getBoolean(KEY_VIBRATE, true);
    }

    public void setVibrationEnabled(boolean enabled) {
        prefs.edit().putBoolean(KEY_VIBRATE, enabled).apply();
    }

    /**
     * The slider percentage converted to a MediaPlayer gain.
     *
     * MediaPlayer.setVolume takes a linear amplitude scale, but loudness is
     * perceived roughly logarithmically — a linear mapping makes the whole
     * bottom half of the slider sound nearly silent. This is the same
     * logarithmic curve the platform uses for its own volume sliders, so the
     * steps feel evenly spaced.
     */
    public float getPlaybackVolume() {
        int percent = getVolumePercent();
        if (percent <= 0) return 0f;
        if (percent >= 100) return 1f;
        return (float) (1 - Math.log(101 - percent) / Math.log(101));
    }
}
