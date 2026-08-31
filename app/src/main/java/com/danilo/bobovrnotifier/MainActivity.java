package com.danilo.bobovrnotifier;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.os.Build;
import android.os.Bundle;
import android.content.pm.PackageManager;
import android.widget.CheckBox;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Button;
import android.view.Gravity;
import android.view.ViewGroup;
import android.graphics.Color;

public class MainActivity extends Activity {
    private static final int NOTIFICATION_PERMISSION = 100;
    private static final int TEXT_COLOR = Color.WHITE;
    private static final int MUTED_TEXT_COLOR = Color.parseColor("#B0B0B0");

    private AlertSettings settings;
    private TextView volumeLabel;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        settings = new AlertSettings(this);
        NotificationHelper.createChannel(this);
        startForegroundService(new Intent(this, PowerMonitorService.class));

        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(60, 60, 60, 60);

        layout.addView(heading("BOBOVR Notifier", 28));
        layout.addView(paragraph("Aguardando a desconexão da alimentação.\n\n" +
                "Quando o BOBOVR acabar e o Quest 2 detectar a perda de energia, " +
                "um alerta sonoro será enviado."));

        layout.addView(heading("Volume do alerta", 20));
        volumeLabel = paragraph("");
        layout.addView(volumeLabel);
        layout.addView(buildVolumeSlider());

        layout.addView(heading("Som do alerta", 20));
        layout.addView(buildSoundPicker());

        layout.addView(buildVibrationToggle());

        Button test = new Button(this);
        test.setText("Testar alerta");
        test.setOnClickListener(v -> NotificationHelper.showPowerDisconnected(this, true));
        layout.addView(test);

        ScrollView scroller = new ScrollView(this);
        scroller.addView(layout);
        setContentView(scroller);

        updateVolumeLabel();

        if (Build.VERSION.SDK_INT >= 33 &&
                checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, NOTIFICATION_PERMISSION);
        }
    }

    @Override
    protected void onPause() {
        // Don't let an audition keep playing after the user leaves the screen.
        NotificationHelper.stopAlert();
        super.onPause();
    }

    private SeekBar buildVolumeSlider() {
        SeekBar slider = new SeekBar(this);
        slider.setMax(100);
        slider.setProgress(settings.getVolumePercent());
        slider.setPadding(0, 20, 0, 40);
        slider.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar bar, int progress, boolean fromUser) {
                settings.setVolumePercent(progress);
                updateVolumeLabel();
            }

            @Override
            public void onStartTrackingTouch(SeekBar bar) {}

            @Override
            public void onStopTrackingTouch(SeekBar bar) {
                // Audition only once the user settles on a value, otherwise the
                // sound would restart on every pixel of the drag.
                preview();
            }
        });
        return slider;
    }

    private RadioGroup buildSoundPicker() {
        RadioGroup group = new RadioGroup(this);
        group.setOrientation(RadioGroup.VERTICAL);

        AlertSound selected = settings.getSound();
        for (AlertSound sound : AlertSound.values()) {
            RadioButton button = new RadioButton(this);
            button.setId(sound.ordinal() + 1); // RadioGroup needs non-zero ids
            button.setText(sound.label);
            button.setTextSize(20);
            button.setTextColor(TEXT_COLOR);
            button.setPadding(20, 20, 0, 0);
            button.setChecked(sound == selected);
            group.addView(button);

            TextView description = paragraph(sound.description);
            description.setTextSize(15);
            description.setTextColor(MUTED_TEXT_COLOR);
            description.setPadding(90, 0, 0, 10);
            group.addView(description);
        }

        group.setOnCheckedChangeListener((g, checkedId) -> {
            settings.setSound(AlertSound.values()[checkedId - 1]);
            preview();
        });
        return group;
    }

    private CheckBox buildVibrationToggle() {
        CheckBox toggle = new CheckBox(this);
        toggle.setText("Vibrar junto com o alerta");
        toggle.setTextSize(20);
        toggle.setTextColor(TEXT_COLOR);
        toggle.setPadding(20, 40, 0, 40);
        toggle.setChecked(settings.isVibrationEnabled());
        toggle.setOnCheckedChangeListener((v, checked) -> settings.setVibrationEnabled(checked));
        return toggle;
    }

    /** Plays the currently selected sound at the currently selected volume. */
    private void preview() {
        NotificationHelper.playAlert(this, settings.getSound(), settings.getPlaybackVolume());
    }

    private void updateVolumeLabel() {
        int percent = settings.getVolumePercent();
        volumeLabel.setText(percent == 0
                ? "Mudo — nenhum som será tocado"
                : percent + "%");
    }

    private TextView heading(String text, int sizeSp) {
        TextView view = new TextView(this);
        view.setText(text);
        view.setTextSize(sizeSp);
        view.setTextColor(TEXT_COLOR);
        view.setPadding(0, 40, 0, 10);
        return view;
    }

    private TextView paragraph(String text) {
        TextView view = new TextView(this);
        view.setText(text);
        view.setTextSize(17);
        view.setTextColor(TEXT_COLOR);
        view.setLayoutParams(new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return view;
    }
}
