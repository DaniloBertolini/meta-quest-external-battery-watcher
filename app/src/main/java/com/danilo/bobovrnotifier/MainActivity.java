package com.danilo.bobovrnotifier;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.os.Build;
import android.os.Bundle;
import android.content.pm.PackageManager;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Button;
import android.view.Gravity;
import android.graphics.Color;

public class MainActivity extends Activity {
    private static final int NOTIFICATION_PERMISSION = 100;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        NotificationHelper.createChannel(this);
        startForegroundService(new Intent(this, PowerMonitorService.class));

        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setGravity(Gravity.CENTER);
        layout.setPadding(40, 40, 40, 40);

        TextView title = new TextView(this);
        title.setText("BOBOVR Notifier");
        title.setTextSize(28);
        title.setTextColor(Color.WHITE);
        title.setGravity(Gravity.CENTER);

        TextView info = new TextView(this);
        info.setText("Aguardando a desconexão da alimentação.\n\n" +
                "Quando o BOBOVR acabar e o Quest 2 detectar a perda de energia, " +
                "um alerta sonoro será enviado.");
        info.setTextSize(18);
        info.setTextColor(Color.WHITE);
        info.setGravity(Gravity.CENTER);
        info.setPadding(0, 30, 0, 30);

        Button test = new Button(this);
        test.setText("Testar alerta");
        test.setOnClickListener(v -> NotificationHelper.showPowerDisconnected(this, true));

        layout.addView(title);
        layout.addView(info);
        layout.addView(test);
        setContentView(layout);

        if (Build.VERSION.SDK_INT >= 33 &&
                checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, NOTIFICATION_PERMISSION);
        }
    }
}
