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

/**
 * Settings screen.
 *
 * Laid out to fit a Quest 2D panel without scrolling: every control is visible
 * at once, so nothing important hides below the fold. Hence the single-line
 * value labels and the horizontal sound picker rather than a list of options
 * with descriptions.
 */
public class MainActivity extends Activity {
    private static final int NOTIFICATION_PERMISSION = 100;
    private static final int TEXT_COLOR = Color.WHITE;
    private static final int MUTED_TEXT_COLOR = Color.parseColor("#B0B0B0");

    private AlertSettings settings;
    private TextView volumeValue;
    private TextView durationValue;
    private TextView soundDescription;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        settings = new AlertSettings(this);
        NotificationHelper.createChannel(this);
        startForegroundService(new Intent(this, PowerMonitorService.class));

        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(48, 32, 48, 32);

        TextView title = new TextView(this);
        title.setText("BOBOVR Notifier");
        title.setTextSize(24);
        title.setTextColor(TEXT_COLOR);
        layout.addView(title);

        TextView status = new TextView(this);
        status.setText("Monitorando a energia do Quest 2.");
        status.setTextSize(14);
        status.setTextColor(MUTED_TEXT_COLOR);
        status.setPadding(0, 0, 0, 8);
        layout.addView(status);

        volumeValue = valueLabel();
        layout.addView(labelRow("Volume", volumeValue));
        layout.addView(buildVolumeSlider());

        durationValue = valueLabel();
        layout.addView(labelRow("Duração", durationValue));
        layout.addView(buildDurationSlider());

        layout.addView(sectionLabel("Som"));
        layout.addView(buildSoundPicker());

        soundDescription = new TextView(this);
        soundDescription.setTextSize(13);
        soundDescription.setTextColor(MUTED_TEXT_COLOR);
        soundDescription.setSingleLine(true);
        layout.addView(soundDescription);

        layout.addView(buildVibrationToggle());

        Button test = new Button(this);
        test.setText("Testar alerta");
        test.setOnClickListener(v -> NotificationHelper.showPowerDisconnected(this, true));
        layout.addView(test);

        // Kept as a safety net for unusually small panels; with the layout above
        // the content should fit without ever needing to scroll.
        ScrollView scroller = new ScrollView(this);
        scroller.addView(layout);
        setContentView(scroller);

        updateVolumeLabel();
        updateDurationLabel();
        updateSoundDescription();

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
        slider.setOnSeekBarChangeListener(new SliderListener() {
            @Override
            public void onProgressChanged(SeekBar bar, int progress, boolean fromUser) {
                settings.setVolumePercent(progress);
                updateVolumeLabel();
            }
        });
        return slider;
    }

    private SeekBar buildDurationSlider() {
        SeekBar slider = new SeekBar(this);
        slider.setMax(AlertSettings.MAX_DURATION_SECONDS - AlertSettings.MIN_DURATION_SECONDS);
        slider.setProgress(settings.getDurationSeconds() - AlertSettings.MIN_DURATION_SECONDS);
        slider.setOnSeekBarChangeListener(new SliderListener() {
            @Override
            public void onProgressChanged(SeekBar bar, int progress, boolean fromUser) {
                settings.setDurationSeconds(progress + AlertSettings.MIN_DURATION_SECONDS);
                updateDurationLabel();
            }
        });
        return slider;
    }

    private RadioGroup buildSoundPicker() {
        RadioGroup group = new RadioGroup(this);
        group.setOrientation(RadioGroup.HORIZONTAL);

        AlertSound selected = settings.getSound();
        for (AlertSound sound : AlertSound.values()) {
            RadioButton button = new RadioButton(this);
            button.setId(sound.ordinal() + 1); // RadioGroup needs non-zero ids
            button.setText(sound.label);
            button.setTextSize(16);
            button.setTextColor(TEXT_COLOR);
            button.setSingleLine(true);
            button.setChecked(sound == selected);
            group.addView(button, new RadioGroup.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        }

        group.setOnCheckedChangeListener((g, checkedId) -> {
            settings.setSound(AlertSound.values()[checkedId - 1]);
            updateSoundDescription();
            preview();
        });
        return group;
    }

    private CheckBox buildVibrationToggle() {
        CheckBox toggle = new CheckBox(this);
        toggle.setText("Vibrar junto com o alerta");
        toggle.setTextSize(16);
        toggle.setTextColor(TEXT_COLOR);
        toggle.setPadding(toggle.getPaddingLeft(), 16, 0, 16);
        toggle.setChecked(settings.isVibrationEnabled());
        toggle.setOnCheckedChangeListener((v, checked) -> settings.setVibrationEnabled(checked));
        return toggle;
    }

    /** Plays the currently selected sound with the currently selected settings. */
    private void preview() {
        NotificationHelper.playAlert(this, settings.getSound(),
                settings.getPlaybackVolume(), settings.getDurationSeconds());
    }

    private void updateVolumeLabel() {
        int percent = settings.getVolumePercent();
        volumeValue.setText(percent == 0 ? "mudo" : percent + "%");
    }

    private void updateSoundDescription() {
        soundDescription.setText(settings.getSound().description);
    }

    private void updateDurationLabel() {
        durationValue.setText(settings.getDurationSeconds() + "s");
    }

    /** A "Volume        100%" row: name on the left, current value on the right. */
    private LinearLayout labelRow(String name, TextView value) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setPadding(0, 16, 0, 0);

        TextView label = sectionLabel(name);
        label.setPadding(0, 0, 0, 0);
        row.addView(label, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        row.addView(value);
        return row;
    }

    private TextView sectionLabel(String text) {
        TextView view = new TextView(this);
        view.setText(text);
        view.setTextSize(17);
        view.setTextColor(TEXT_COLOR);
        view.setPadding(0, 16, 0, 0);
        return view;
    }

    private TextView valueLabel() {
        TextView view = new TextView(this);
        view.setTextSize(17);
        view.setTextColor(MUTED_TEXT_COLOR);
        view.setGravity(Gravity.END);
        return view;
    }

    /**
     * Auditions the alert once the user settles on a value — reacting to every
     * step of a drag would restart the sound continuously.
     */
    private abstract class SliderListener implements SeekBar.OnSeekBarChangeListener {
        @Override
        public void onStartTrackingTouch(SeekBar bar) {}

        @Override
        public void onStopTrackingTouch(SeekBar bar) {
            preview();
        }
    }
}
