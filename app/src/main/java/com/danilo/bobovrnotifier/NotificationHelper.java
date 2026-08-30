package com.danilo.bobovrnotifier;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.media.AudioAttributes;
import android.net.Uri;
import android.os.Build;

public final class NotificationHelper {
    public static final String CHANNEL_ID = "bobovr_power_alarm";
    public static final String MONITOR_CHANNEL_ID = "bobovr_monitor";
    public static final int MONITOR_NOTIFICATION_ID = 7002;
    private static final int NOTIFICATION_ID = 7001;

    private NotificationHelper() {}

    public static void createChannel(Context context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return;

        NotificationManager manager =
                (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);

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
    }
}
