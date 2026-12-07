package com.example.petportion;

import android.Manifest;
import android.app.TimePickerDialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.text.format.DateFormat;
import android.view.View;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import com.example.petportion.databinding.ActivityReminderBinding;

import java.util.Calendar;

public class ReminderActivity extends AppCompatActivity {
    private ActivityReminderBinding binding;
    private SharedPreferences settings;

    private final ActivityResultLauncher<String> permission = registerForActivityResult(
            new ActivityResultContracts.RequestPermission(), allowed -> render());

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        settings = FeedingReminder.settings(this);
        FeedingReminder.ensureChannel(this);
        binding = ActivityReminderBinding.inflate(getLayoutInflater());
        ScreenAppearance.setUp(this, binding.getRoot(), binding.toolbar);
        binding.enabled.setChecked(settings.getBoolean("enabled", false));
        binding.enabled.setOnCheckedChangeListener((button, checked) -> {
            settings.edit().putBoolean("enabled", checked).apply();
            FeedingReminder.schedule(this);
            if (checked && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                    && ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                    != PackageManager.PERMISSION_GRANTED) {
                permission.launch(Manifest.permission.POST_NOTIFICATIONS);
            }
            render();
        });
        binding.time.setOnClickListener(view -> new TimePickerDialog(this,
                (picker, hour, minute) -> {
                    settings.edit().putInt("hour", hour).putInt("minute", minute).apply();
                    FeedingReminder.schedule(this);
                    render();
                }, settings.getInt("hour", 19), settings.getInt("minute", 0),
                DateFormat.is24HourFormat(this)).show());
        binding.notificationSettings.setOnClickListener(view -> {
            Intent intent = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
                    ? new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                            .putExtra(Settings.EXTRA_APP_PACKAGE, getPackageName())
                    : new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                            Uri.fromParts("package", getPackageName(), null));
            startActivity(intent);
        });
    }

    @Override protected void onResume() {
        super.onResume();
        render();
    }

    private void render() {
        Calendar time = Calendar.getInstance();
        time.set(Calendar.HOUR_OF_DAY, settings.getInt("hour", 19));
        time.set(Calendar.MINUTE, settings.getInt("minute", 0));
        binding.time.setText(getString(R.string.reminder_time,
                DateFormat.getTimeFormat(this).format(time.getTime())));
        boolean blocked = binding.enabled.isChecked() && !FeedingReminder.canNotify(this);
        binding.notificationSettings.setVisibility(blocked ? View.VISIBLE : View.GONE);
        binding.blocked.setVisibility(blocked ? View.VISIBLE : View.GONE);
    }
}
