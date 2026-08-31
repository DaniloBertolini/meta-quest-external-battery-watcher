package com.danilo.bobovrnotifier;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.media.AudioAttributes;
import android.media.AudioFocusRequest;
import android.media.AudioManager;
import android.media.MediaPlayer;
import android.net.Uri;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.util.Log;

import java.util.ArrayList;
import java.util.List;

public final class NotificationHelper {
    // Bumped on every change to the channel's sound/vibration: once a channel
    // exists on a device, Android locks those settings forever, even if the code
    // later says otherwise. A new ID is the only way to make the change apply for
    // anyone who already had an older build installed.
    //
    // v3 makes the channel itself silent and non-vibrating. Sound and vibration
    // are now driven entirely by the app (see playAlert), because the channel
    // can't honour a volume slider or a sound the user changes at runtime.
    public static final String CHANNEL_ID = "bobovr_power_alarm_v3";
    public static final String MONITOR_CHANNEL_ID = "bobovr_monitor";
    public static final int MONITOR_NOTIFICATION_ID = 7002;
    private static final int NOTIFICATION_ID = 7001;
    private static final String TAG = "NotificationHelper";

    private static final String[] OBSOLETE_CHANNEL_IDS = {
            "bobovr_power_alarm", "bobovr_power_alarm_v2"
    };

    // The alert currently playing, if any. Held so that starting a new one
    // interrupts it instead of layering on top — which matters most when the
    // user is auditioning sounds in the settings screen.
    private static Playback current;
    private static final Object PLAYER_LOCK = new Object();

    private static final long FADE_MS = 120;
    private static final int FADE_STEPS = 6;

    private NotificationHelper() {}

    public static void createChannel(Context context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return;

        NotificationManager manager =
                (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);

        // Clean up old channel ids so they don't linger as duplicate entries in
        // the system settings UI.
        for (String obsolete : OBSOLETE_CHANNEL_IDS) {
            manager.deleteNotificationChannel(obsolete);
        }

        NotificationChannel channel = new NotificationChannel(
                CHANNEL_ID, "BOBOVR", NotificationManager.IMPORTANCE_HIGH);
        channel.setDescription("Alertas de energia do BOBOVR");
        channel.setSound(null, null);
        channel.enableVibration(false);
        channel.setBypassDnd(true);
        manager.createNotificationChannel(channel);

        NotificationChannel monitorChannel = new NotificationChannel(
                MONITOR_CHANNEL_ID, "Monitoramento", NotificationManager.IMPORTANCE_MIN);
        monitorChannel.setDescription("Serviço que fica de olho na energia do BOBOVR");
        monitorChannel.setSound(null, null);
        manager.createNotificationChannel(monitorChannel);
    }

    public static Notification buildMonitorNotification(Context context) {
        Intent openIntent = new Intent(context, MainActivity.class);
        PendingIntent pendingIntent = PendingIntent.getActivity(
                context, 0, openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        Notification.Builder builder = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
                ? new Notification.Builder(context, MONITOR_CHANNEL_ID)
                : new Notification.Builder(context);

        return builder.setSmallIcon(R.drawable.ic_battery)
                .setContentTitle("BOBOVR Notifier ativo")
                .setContentText("Monitorando a energia do Quest 2.")
                .setPriority(Notification.PRIORITY_MIN)
                .setOngoing(true)
                .setContentIntent(pendingIntent)
                .build();
    }

    public static void showPowerDisconnected(Context context, boolean test) {
        createChannel(context);

        NotificationManager manager =
                (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);

        Intent openIntent = new Intent(context, MainActivity.class);
        PendingIntent pendingIntent = PendingIntent.getActivity(
                context, 0, openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        String title = test ? "Teste do BOBOVR Notifier" : "BOBOVR desconectado!";
        String text = test
                ? "Se você ouviu o alerta, a notificação está funcionando."
                : "O Quest 2 deixou de receber energia. Verifique a bateria B2.";

        Notification.Builder builder = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
                ? new Notification.Builder(context, CHANNEL_ID)
                : new Notification.Builder(context);

        builder.setSmallIcon(R.drawable.ic_battery)
                .setContentTitle(title)
                .setContentText(text)
                .setStyle(new Notification.BigTextStyle().bigText(text))
                .setPriority(Notification.PRIORITY_HIGH)
                .setCategory(Notification.CATEGORY_ALARM)
                .setAutoCancel(true)
                .setContentIntent(pendingIntent);

        manager.notify(NOTIFICATION_ID, builder.build());

        AlertSettings settings = new AlertSettings(context);
        int durationSeconds = settings.getDurationSeconds();
        playAlert(context, settings.getSound(), settings.getPlaybackVolume(), durationSeconds);
        if (settings.isVibrationEnabled()) vibrate(context, durationSeconds);
    }

    /**
     * Plays the alert at the given sound/volume, cutting it off after
     * `durationSeconds`.
     *
     * On Horizon OS (Quest) `dumpsys audio` reports STREAM_ALARM as "aliased to
     * STREAM_MUSIC", so an alarm-usage sound gets NO independent system volume —
     * it comes out at exactly the same level as the game, and the headset's volume
     * buttons move both together. That is why the volume setting is applied here,
     * as a gain on our own player, instead of on a system stream.
     *
     * What makes the alert audible mid-game is:
     *   1. requesting transient audio focus, so the running game ducks its own
     *      audio while the alert plays, and
     *   2. the alert being distinctly non-notification.
     */
    public static void playAlert(final Context context, AlertSound sound, float volume,
                                 int durationSeconds) {
        stopAlert();
        if (volume <= 0f) return;

        try {
            final AudioManager audioManager =
                    (AudioManager) context.getSystemService(Context.AUDIO_SERVICE);

            AudioAttributes attributes = new AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build();

            final AudioFocusHolder focus = requestDuckingFocus(audioManager, attributes);

            MediaPlayer player = new MediaPlayer();
            final Playback playback = new Playback(player, focus, audioManager);
            player.setAudioAttributes(attributes);
            player.setDataSource(context,
                    Uri.parse("android.resource://" + context.getPackageName() + "/" + sound.rawResId));
            player.setOnCompletionListener(new MediaPlayer.OnCompletionListener() {
                @Override
                public void onCompletion(MediaPlayer mp) {
                    finish(playback);
                }
            });
            player.setOnErrorListener(new MediaPlayer.OnErrorListener() {
                @Override
                public boolean onError(MediaPlayer mp, int what, int extra) {
                    Log.w(TAG, "MediaPlayer erro what=" + what + " extra=" + extra);
                    finish(playback);
                    return true;
                }
            });
            player.prepare();
            player.setVolume(volume, volume);
            synchronized (PLAYER_LOCK) {
                current = playback;
            }
            player.start();
            scheduleFadeOut(playback, volume, durationSeconds * 1000L);
        } catch (Exception e) {
            Log.w(TAG, "Falha ao tocar o alerta de alarme", e);
        }
    }

    /** Stops the alert currently playing, if any. Safe to call when nothing is. */
    public static void stopAlert() {
        Playback playback;
        synchronized (PLAYER_LOCK) {
            playback = current;
            current = null;
        }
        if (playback != null) playback.release();
    }

    /**
     * Ends the alert at `durationMs` with a brief fade instead of a hard cut.
     *
     * The sounds are continuous tones, so stopping mid-waveform produces an
     * audible click; ramping the gain down over the last few frames avoids it.
     */
    private static void scheduleFadeOut(final Playback playback, final float volume,
                                        long durationMs) {
        final Handler handler = new Handler(Looper.getMainLooper());
        long fadeMs = Math.min(FADE_MS, durationMs);
        long fadeStart = durationMs - fadeMs;

        for (int step = 1; step <= FADE_STEPS; step++) {
            final float level = volume * (1f - (float) step / FADE_STEPS);
            handler.postDelayed(new Runnable() {
                @Override
                public void run() {
                    playback.setVolumeIfCurrent(level);
                }
            }, fadeStart + fadeMs * step / FADE_STEPS);
        }

        handler.postDelayed(new Runnable() {
            @Override
            public void run() {
                finish(playback);
            }
        }, durationMs);
    }

    private static void finish(Playback playback) {
        synchronized (PLAYER_LOCK) {
            if (current != playback) return; // already superseded or stopped
            current = null;
        }
        playback.release();
    }

    /**
     * One in-flight alert: the player plus the audio focus it holds.
     *
     * Kept together because the focus has to be abandoned whenever the player
     * goes away — including when the alert is cut short, where onCompletion
     * never fires and the game would otherwise stay ducked indefinitely.
     */
    private static final class Playback {
        private final MediaPlayer player;
        private final AudioFocusHolder focus;
        private final AudioManager audioManager;
        private boolean released;

        Playback(MediaPlayer player, AudioFocusHolder focus, AudioManager audioManager) {
            this.player = player;
            this.focus = focus;
            this.audioManager = audioManager;
        }

        void release() {
            synchronized (this) {
                if (released) return;
                released = true;
            }
            try {
                player.stop();
            } catch (Exception e) {
                Log.w(TAG, "Falha ao parar o alerta", e);
            }
            player.release();
            focus.abandon(audioManager);
        }

        void setVolumeIfCurrent(float level) {
            synchronized (this) {
                if (released) return;
                try {
                    player.setVolume(level, level);
                } catch (Exception e) {
                    Log.w(TAG, "Falha ao ajustar o volume do alerta", e);
                }
            }
        }
    }

    // Vibration is driven here rather than by the notification channel so the
    // user can toggle it without the channel having to be recreated.
    private static void vibrate(Context context, int durationSeconds) {
        long[] pattern = buzzPattern(durationSeconds * 1000L);
        try {
            Vibrator vibrator = (Vibrator) context.getSystemService(Context.VIBRATOR_SERVICE);
            if (vibrator == null || !vibrator.hasVibrator()) return;

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator.vibrate(VibrationEffect.createWaveform(pattern, -1));
            } else {
                vibrator.vibrate(pattern, -1);
            }
        } catch (Exception e) {
            Log.w(TAG, "Falha ao vibrar", e);
        }
    }

    /** 500ms buzzes separated by 250ms, truncated to fit `totalMs`. */
    private static long[] buzzPattern(long totalMs) {
        final long buzz = 500;
        final long gap = 250;
        List<Long> pattern = new ArrayList<>();
        pattern.add(0L); // initial delay before the first buzz

        long elapsed = 0;
        while (elapsed < totalMs) {
            long thisBuzz = Math.min(buzz, totalMs - elapsed);
            pattern.add(thisBuzz);
            elapsed += thisBuzz;
            if (elapsed >= totalMs) break;
            long thisGap = Math.min(gap, totalMs - elapsed);
            pattern.add(thisGap);
            elapsed += thisGap;
        }

        long[] result = new long[pattern.size()];
        for (int i = 0; i < result.length; i++) result[i] = pattern.get(i);
        return result;
    }

    // Small holder so the API 26+ AudioFocusRequest object can be abandoned later
    // without leaking the API-level branching into the playback code.
    private static final class AudioFocusHolder {
        private final Object request; // AudioFocusRequest on API 26+, else null
        private final AudioManager.OnAudioFocusChangeListener listener;

        AudioFocusHolder(Object request, AudioManager.OnAudioFocusChangeListener listener) {
            this.request = request;
            this.listener = listener;
        }

        void abandon(AudioManager audioManager) {
            if (audioManager == null) return;
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && request != null) {
                    audioManager.abandonAudioFocusRequest((AudioFocusRequest) request);
                } else if (listener != null) {
                    audioManager.abandonAudioFocus(listener);
                }
            } catch (Exception e) {
                Log.w(TAG, "Falha ao liberar o foco de audio", e);
            }
        }
    }

    private static AudioFocusHolder requestDuckingFocus(AudioManager audioManager,
                                                        AudioAttributes attributes) {
        // No-op listener: we don't react to focus loss, the alert is short and
        // must finish regardless of what else wants the audio.
        AudioManager.OnAudioFocusChangeListener listener =
                new AudioManager.OnAudioFocusChangeListener() {
                    @Override
                    public void onAudioFocusChange(int focusChange) {}
                };

        if (audioManager == null) return new AudioFocusHolder(null, listener);

        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                AudioFocusRequest request = new AudioFocusRequest.Builder(
                        AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
                        .setAudioAttributes(attributes)
                        .setOnAudioFocusChangeListener(listener)
                        .build();
                audioManager.requestAudioFocus(request);
                return new AudioFocusHolder(request, listener);
            }
            audioManager.requestAudioFocus(listener, AudioManager.STREAM_ALARM,
                    AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK);
        } catch (Exception e) {
            Log.w(TAG, "Falha ao pedir foco de audio", e);
        }
        return new AudioFocusHolder(null, listener);
    }
}
