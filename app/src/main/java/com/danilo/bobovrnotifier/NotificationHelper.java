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
import android.util.Log;

public final class NotificationHelper {
    // Bumped from "bobovr_power_alarm": once a channel exists on a device,
    // Android locks its sound/vibration settings forever, even if the code
    // later points at a different sound resource. A new ID forces the new
    // long alarm sound to actually apply for anyone who had the old build.
    public static final String CHANNEL_ID = "bobovr_power_alarm_v2";
    public static final String MONITOR_CHANNEL_ID = "bobovr_monitor";
    public static final int MONITOR_NOTIFICATION_ID = 7002;
    private static final int NOTIFICATION_ID = 7001;
    private static final String TAG = "NotificationHelper";

    private NotificationHelper() {}

    public static void createChannel(Context context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return;

        NotificationManager manager =
                (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);

        // Clean up the old channel id so it doesn't linger as a duplicate
        // entry in the system settings UI.
        manager.deleteNotificationChannel("bobovr_power_alarm");

        Uri sound = Uri.parse("android.resource://" + context.getPackageName() + "/" + R.raw.bobovr_alert);
        AudioAttributes attributes = new AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ALARM)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build();

        NotificationChannel channel = new NotificationChannel(
                CHANNEL_ID, "BOBOVR", NotificationManager.IMPORTANCE_HIGH);
        channel.setDescription("Alertas de energia do BOBOVR");
        channel.setSound(sound, attributes);
        channel.enableVibration(true);
        channel.setVibrationPattern(new long[]{0, 500, 250, 500, 250, 500});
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
        playAlarmSound(context);
    }

    // Plays the alert ourselves, in addition to the notification channel sound.
    //
    // On Horizon OS (Quest) `dumpsys audio` reports STREAM_ALARM as "aliased to
    // STREAM_MUSIC", so an alarm-usage sound gets NO independent volume — it comes
    // out at exactly the same level as the game. Volume alone can therefore never
    // make this stand out. What actually makes it audible mid-game is:
    //   1. requesting transient audio focus, so the running game ducks its own
    //      audio while the alert plays, and
    //   2. the alert being a long, distinctly non-notification siren.
    private static void playAlarmSound(final Context context) {
        try {
            final AudioManager audioManager =
                    (AudioManager) context.getSystemService(Context.AUDIO_SERVICE);

            AudioAttributes attributes = new AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build();

            final AudioFocusHolder focus = requestDuckingFocus(audioManager, attributes);

            MediaPlayer player = new MediaPlayer();
            player.setAudioAttributes(attributes);
            player.setDataSource(context,
                    Uri.parse("android.resource://" + context.getPackageName() + "/" + R.raw.bobovr_alert));
            player.setOnCompletionListener(new MediaPlayer.OnCompletionListener() {
                @Override
                public void onCompletion(MediaPlayer mp) {
                    mp.release();
                    focus.abandon(audioManager);
                }
            });
            player.setOnErrorListener(new MediaPlayer.OnErrorListener() {
                @Override
                public boolean onError(MediaPlayer mp, int what, int extra) {
                    Log.w(TAG, "MediaPlayer erro what=" + what + " extra=" + extra);
                    mp.release();
                    focus.abandon(audioManager);
                    return true;
                }
            });
            player.prepare();
            player.setVolume(1f, 1f);
            player.start();
        } catch (Exception e) {
            Log.w(TAG, "Falha ao tocar o alerta de alarme", e);
        }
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
