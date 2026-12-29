package com.example.daytrackfinal;

import android.Manifest;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.TimePickerDialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.graphics.Color;
import android.media.MediaPlayer;
import android.media.RingtoneManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.OpenableColumns;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.NotificationCompat;
import androidx.core.content.ContextCompat;

import com.example.daytrackfinal.database.DayTrackDatabase;
import com.example.daytrackfinal.database.TaskEntity;
import com.example.daytrackfinal.databinding.ActivityCustomizeReminderBinding;
import com.example.daytrackfinal.notifications.ReminderReceiver;
import com.example.daytrackfinal.notifications.ReminderScheduler;
import com.example.daytrackfinal.ui.InsetsHelper;
import com.google.android.material.snackbar.Snackbar;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;

/**
 * CustomizeReminderActivity.java - Premium Customize Reminder Screen
 * Handles: reminder message, timing selection, custom time picker,
 * notification sound (built-in + user audio via SAF), vibration toggle,
 * snooze duration, live preview, test notification.
 * Persists settings via SharedPreferences.
 */
public class CustomizeReminderActivity extends AppCompatActivity {

    private ActivityCustomizeReminderBinding binding;
    private SharedPreferences prefs;

    // State
    private String selectedTiming = "at_start"; // at_start, 5_min, 10_min, custom
    private int selectedSnooze = 10; // minutes
    private int selectedSoundDurationSec = 10; // seconds (5, 10, 15, 30, 60)
    private int customHour = 9, customMinute = 45;
    private boolean useCustomSound = false;
    private Uri customSoundUri = null;
    private String customSoundName = "Bell Tone";
    private MediaPlayer mediaPlayer;
    private boolean isPlaying = false;
    private final Handler previewHandler = new Handler(Looper.getMainLooper());
    private Runnable previewStopRunnable;

    // Permission launcher for notifications (API 33+)
    private final ActivityResultLauncher<String> notifPermLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), granted -> {
                if (granted) {
                    binding.layoutPermissionBanner.setVisibility(View.GONE);
                    Snackbar.make(binding.getRoot(), "Notification permission granted!", Snackbar.LENGTH_SHORT).show();
                } else {
                    Snackbar.make(binding.getRoot(), "Permission denied. Reminders won't work.", Snackbar.LENGTH_LONG).show();
                }
            });

    // SAF file picker launcher
    private final ActivityResultLauncher<Intent> audioPickerLauncher =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
                if (result.getResultCode() == RESULT_OK && result.getData() != null) {
                    Uri uri = result.getData().getData();
                    if (uri != null) {
                        // Persist permission
                        try {
                            getContentResolver().takePersistableUriPermission(uri,
                                    Intent.FLAG_GRANT_READ_URI_PERMISSION);
                        } catch (SecurityException e) {
                            // Some providers don't support persistable
                        }

                        customSoundUri = uri;
                        useCustomSound = true;
                        customSoundName = getFileName(uri);
                        binding.tvSoundName.setText(customSoundName);
                        updateSoundDurationLabel();
                        stopPreview();

                        Snackbar.make(binding.getRoot(), "Sound selected: " + customSoundName, Snackbar.LENGTH_SHORT).show();
                    }
                }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityCustomizeReminderBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        InsetsHelper.applyBottomPaddingInset(binding.getRoot());

        prefs = getSharedPreferences("reminder_prefs", MODE_PRIVATE);
        loadSavedSettings();

        setupHeader();
        setupReminderMessage();
        setupTimingPills();
        setupCustomTime();
        setupSoundSection();
        setupVibration();
        setupSnoozePills();
        setupPreview();
        setupSaveCancel();
        checkNotificationPermission();
    }

    // ===== LOAD SAVED SETTINGS =====
    private void loadSavedSettings() {
        String msg = prefs.getString("reminder_message", "");
        selectedTiming = prefs.getString("reminder_timing", "at_start");
        selectedSnooze = prefs.getInt("snooze_duration", 10);
        selectedSoundDurationSec = prefs.getInt("sound_duration_sec", 10);
        customHour = prefs.getInt("custom_hour", 9);
        customMinute = prefs.getInt("custom_minute", 45);
        boolean repeatRem = prefs.getBoolean("repeat_reminder", true);
        boolean vibration = prefs.getBoolean("vibration", true);
        String soundUriStr = prefs.getString("custom_sound_uri", null);
        customSoundName = prefs.getString("custom_sound_name", "Bell Tone");
        useCustomSound = prefs.getBoolean("use_custom_sound", false);

        if (soundUriStr != null) {
            customSoundUri = Uri.parse(soundUriStr);
        }

        // Apply to UI after views are set up
        binding.etReminderMessage.setText(msg);
        binding.cbRepeatReminder.setChecked(repeatRem);
        binding.switchVibration.setChecked(vibration);
    }

    // ===== HEADER =====
    private void setupHeader() {
        binding.btnBack.setOnClickListener(v -> finish());
        binding.btnMenu.setOnClickListener(v -> {
            android.widget.PopupMenu popup = new android.widget.PopupMenu(this, v);
            popup.getMenu().add(0, 1, 0, "Reset to Default Sound");
            popup.getMenu().add(0, 2, 1, "Send Test Notification");
            popup.setOnMenuItemClickListener(item -> {
                if (item.getItemId() == 1) {
                    stopPreview();
                    useCustomSound = false;
                    customSoundUri = null;
                    customSoundName = "Bell Tone";
                    binding.tvSoundName.setText(customSoundName);
                    updateSoundDurationLabel();
                    prefs.edit()
                            .putBoolean("use_custom_sound", false)
                            .remove("custom_sound_uri")
                            .putString("custom_sound_name", "Bell Tone")
                            .apply();
                    Snackbar.make(binding.getRoot(), "Restored default Bell Tone", Snackbar.LENGTH_SHORT).show();
                    return true;
                } else if (item.getItemId() == 2) {
                    sendTestNotification();
                    return true;
                }
                return false;
            });
            popup.show();
        });
    }

    // ===== REMINDER MESSAGE =====
    private void setupReminderMessage() {
        binding.etReminderMessage.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override public void afterTextChanged(Editable s) {
                int len = s.length();
                binding.tvCharCount.setText(len + "/150");
                // Update preview
                String previewMsg = len > 0 ? s.toString() : "Time for your task! Let's stay on track.";
                binding.tvPreviewMessage.setText(previewMsg);
            }
        });

        // Set initial count
        int initLen = binding.etReminderMessage.getText() != null ? binding.etReminderMessage.getText().length() : 0;
        binding.tvCharCount.setText(initLen + "/150");
    }

    // ===== TIMING PILLS =====
    private void setupTimingPills() {
        View.OnClickListener pillClick = v -> {
            if (v == binding.pillAtStart) selectedTiming = "at_start";
            else if (v == binding.pill5Min) selectedTiming = "5_min";
            else if (v == binding.pill10Min) selectedTiming = "10_min";
            else if (v == binding.pillCustom) selectedTiming = "custom";

            updateTimingPillStyles();

            // Show/hide custom time section
            binding.layoutCustomTime.setVisibility(
                    "custom".equals(selectedTiming) ? View.VISIBLE : View.GONE);
        };

        binding.pillAtStart.setOnClickListener(pillClick);
        binding.pill5Min.setOnClickListener(pillClick);
        binding.pill10Min.setOnClickListener(pillClick);
        binding.pillCustom.setOnClickListener(pillClick);

        // Apply initial state
        updateTimingPillStyles();
        binding.layoutCustomTime.setVisibility(
                "custom".equals(selectedTiming) ? View.VISIBLE : View.GONE);
    }

    private void updateTimingPillStyles() {
        setTimingPill(binding.pillAtStart, "at_start".equals(selectedTiming));
        setTimingPill(binding.pill5Min, "5_min".equals(selectedTiming));
        setTimingPill(binding.pill10Min, "10_min".equals(selectedTiming));
        setTimingPill(binding.pillCustom, "custom".equals(selectedTiming));
    }

    private void setTimingPill(TextView pill, boolean selected) {
        if (selected) {
            pill.setBackgroundResource(R.drawable.bg_chip_selected);
            pill.setTextColor(Color.parseColor("#101713"));
        } else {
            pill.setBackgroundResource(R.drawable.bg_chip_unselected);
            pill.setTextColor(Color.parseColor("#A3B5A9"));
        }
    }

    // ===== CUSTOM TIME =====
    private void setupCustomTime() {
        updateCustomTimeDisplay();

        binding.btnPickTime.setOnClickListener(v -> {
            TimePickerDialog picker = new TimePickerDialog(this,
                    (view, hourOfDay, minute) -> {
                        customHour = hourOfDay;
                        customMinute = minute;
                        updateCustomTimeDisplay();
                        Calendar chosen = Calendar.getInstance();
                        chosen.set(Calendar.HOUR_OF_DAY, hourOfDay);
                        chosen.set(Calendar.MINUTE, minute);
                        if (chosen.getTimeInMillis() <= System.currentTimeMillis()) {
                            Snackbar.make(binding.getRoot(),
                                    "Selected time has passed today — next reminder schedules for tomorrow",
                                    Snackbar.LENGTH_SHORT).show();
                        }
                    },
                    customHour, customMinute, false);
            picker.show();
        });
    }

    private void updateCustomTimeDisplay() {
        Calendar c = Calendar.getInstance();
        c.set(Calendar.HOUR_OF_DAY, customHour);
        c.set(Calendar.MINUTE, customMinute);
        SimpleDateFormat sdf = new SimpleDateFormat("hh:mm a", Locale.US);
        binding.tvCustomTime.setText(sdf.format(c.getTime()));
    }

    // ===== NOTIFICATION SOUND =====
    private void setupSoundSection() {
        binding.tvSoundName.setText(customSoundName);
        updateSoundDurationLabel();

        View.OnClickListener durClick = v -> {
            if (v == binding.dur5) selectedSoundDurationSec = 5;
            else if (v == binding.dur10) selectedSoundDurationSec = 10;
            else if (v == binding.dur15) selectedSoundDurationSec = 15;
            else if (v == binding.dur30) selectedSoundDurationSec = 30;
            else if (v == binding.dur60) selectedSoundDurationSec = 60;
            updateSoundDurationPillStyles();
            updateSoundDurationLabel();
        };

        binding.dur5.setOnClickListener(durClick);
        binding.dur10.setOnClickListener(durClick);
        binding.dur15.setOnClickListener(durClick);
        binding.dur30.setOnClickListener(durClick);
        binding.dur60.setOnClickListener(durClick);
        updateSoundDurationPillStyles();

        // Play/Pause
        binding.btnPlayPause.setOnClickListener(v -> {
            if (isPlaying) {
                stopPreview();
            } else {
                playPreview();
            }
        });

        // Choose Music (SAF picker)
        binding.btnChooseMusic.setOnClickListener(v -> {
            Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            intent.setType("audio/*");
            intent.addCategory(Intent.CATEGORY_OPENABLE);
            intent.addFlags(Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
            intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            audioPickerLauncher.launch(intent);
        });
    }

    private void updateSoundDurationPillStyles() {
        setSnoozePill(binding.dur5, selectedSoundDurationSec == 5);
        setSnoozePill(binding.dur10, selectedSoundDurationSec == 10);
        setSnoozePill(binding.dur15, selectedSoundDurationSec == 15);
        setSnoozePill(binding.dur30, selectedSoundDurationSec == 30);
        setSnoozePill(binding.dur60, selectedSoundDurationSec == 60);
    }

    private void updateSoundDurationLabel() {
        binding.tvSoundDuration.setText("Plays for " + selectedSoundDurationSec + " sec");
    }

    private void playPreview() {
        stopPreview();
        try {
            mediaPlayer = new MediaPlayer();
            if (useCustomSound && customSoundUri != null) {
                mediaPlayer.setDataSource(this, customSoundUri);
            } else {
                Uri defaultUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION);
                mediaPlayer.setDataSource(this, defaultUri);
            }
            mediaPlayer.setLooping(true);
            mediaPlayer.setOnPreparedListener(mp -> {
                mp.start();
                isPlaying = true;
                binding.btnPlayPause.setImageResource(R.drawable.ic_close_x);
                binding.tvSoundDuration.setText("Playing (" + selectedSoundDurationSec + " sec limit)");
                previewStopRunnable = () -> {
                    stopPreview();
                    updateSoundDurationLabel();
                };
                previewHandler.postDelayed(previewStopRunnable, selectedSoundDurationSec * 1000L);
            });
            mediaPlayer.setOnErrorListener((mp, what, extra) -> {
                stopPreview();
                Toast.makeText(this, "Cannot play this audio file — using default sound", Toast.LENGTH_SHORT).show();
                return true;
            });
            mediaPlayer.prepareAsync();
        } catch (Exception e) {
            Toast.makeText(this, "Audio unavailable — falling back to default sound", Toast.LENGTH_SHORT).show();
            stopPreview();
        }
    }

    private void stopPreview() {
        if (previewStopRunnable != null) {
            previewHandler.removeCallbacks(previewStopRunnable);
            previewStopRunnable = null;
        }
        if (mediaPlayer != null) {
            try {
                if (mediaPlayer.isPlaying()) mediaPlayer.stop();
                mediaPlayer.release();
            } catch (Exception e) { /* ignore */ }
            mediaPlayer = null;
        }
        isPlaying = false;
        if (binding != null) {
            binding.btnPlayPause.setImageResource(R.drawable.ic_arrow_right);
            updateSoundDurationLabel();
        }
    }

    // ===== VIBRATION =====
    private void setupVibration() {
        // SwitchCompat already bound via layout, just read on save
    }

    // ===== SNOOZE PILLS =====
    private void setupSnoozePills() {
        View.OnClickListener snoozeClick = v -> {
            if (v == binding.snooze5) selectedSnooze = 5;
            else if (v == binding.snooze10) selectedSnooze = 10;
            else if (v == binding.snooze15) selectedSnooze = 15;
            else if (v == binding.snooze30) selectedSnooze = 30;
            updateSnoozePillStyles();
        };

        binding.snooze5.setOnClickListener(snoozeClick);
        binding.snooze10.setOnClickListener(snoozeClick);
        binding.snooze15.setOnClickListener(snoozeClick);
        binding.snooze30.setOnClickListener(snoozeClick);

        updateSnoozePillStyles();
    }

    private void updateSnoozePillStyles() {
        setSnoozePill(binding.snooze5, selectedSnooze == 5);
        setSnoozePill(binding.snooze10, selectedSnooze == 10);
        setSnoozePill(binding.snooze15, selectedSnooze == 15);
        setSnoozePill(binding.snooze30, selectedSnooze == 30);
    }

    private void setSnoozePill(TextView pill, boolean selected) {
        if (selected) {
            pill.setBackgroundResource(R.drawable.bg_chip_selected);
            pill.setTextColor(Color.parseColor("#101713"));
        } else {
            pill.setBackgroundResource(R.drawable.bg_chip_unselected);
            pill.setTextColor(Color.parseColor("#A3B5A9"));
        }
    }

    // ===== PREVIEW =====
    private void setupPreview() {
        // Update preview time with current time
        SimpleDateFormat sdf = new SimpleDateFormat("hh:mm a", Locale.US);
        binding.tvPreviewTime.setText(sdf.format(Calendar.getInstance().getTime()));

        // Test Reminder button
        binding.btnTestReminder.setOnClickListener(v -> sendTestNotification());
    }

    private void sendTestNotification() {
        NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        String msg = binding.etReminderMessage.getText() != null
                ? binding.etReminderMessage.getText().toString().trim() : "";

        // Preview without mutating persisted SharedPreferences
        ReminderReceiver.showPreviewNotification(
                this,
                nm,
                msg,
                useCustomSound,
                customSoundUri,
                binding.switchVibration.isChecked(),
                selectedSnooze,
                selectedSoundDurationSec
        );
        Snackbar.make(binding.getRoot(), "Test notification sent!", Snackbar.LENGTH_SHORT).show();
    }

    // ===== SAVE / CANCEL =====
    private void setupSaveCancel() {
        binding.btnSaveReminder.setOnClickListener(v -> saveSettings());
        binding.btnCancel.setOnClickListener(v -> finish());
    }

    private void saveSettings() {
        String message = "";
        if (binding.etReminderMessage.getText() != null) {
            message = binding.etReminderMessage.getText().toString().trim();
        }

        SharedPreferences.Editor editor = prefs.edit();
        editor.putString("reminder_message", message);
        editor.putString("reminder_timing", selectedTiming);
        editor.putInt("snooze_duration", selectedSnooze);
        editor.putInt("sound_duration_sec", selectedSoundDurationSec);
        editor.putInt("custom_hour", customHour);
        editor.putInt("custom_minute", customMinute);
        editor.putBoolean("repeat_reminder", binding.cbRepeatReminder.isChecked());
        editor.putBoolean("vibration", binding.switchVibration.isChecked());
        editor.putBoolean("use_custom_sound", useCustomSound);
        editor.putString("custom_sound_name", customSoundName);
        if (customSoundUri != null) {
            editor.putString("custom_sound_uri", customSoundUri.toString());
        } else {
            editor.remove("custom_sound_uri");
        }
        editor.apply();

        // Reschedule pending task alarms with updated timing/settings
        DayTrackDatabase.databaseWriteExecutor.execute(() -> {
            List<TaskEntity> tasks = DayTrackDatabase.getDatabase(this).taskDao().getAllTasks();
            if (tasks != null) {
                for (TaskEntity t : tasks) {
                    ReminderScheduler.scheduleTaskReminder(this, t);
                }
            }
        });

        Snackbar.make(binding.getRoot(), "Reminder settings saved!", Snackbar.LENGTH_SHORT).show();
        setResult(RESULT_OK);
        finish();
    }

    // ===== NOTIFICATION PERMISSION =====
    private void checkNotificationPermission() {
        if (Build.VERSION.SDK_INT >= 33) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                    != PackageManager.PERMISSION_GRANTED) {
                binding.layoutPermissionBanner.setVisibility(View.VISIBLE);
                binding.btnAllowPermission.setOnClickListener(v ->
                        notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS));
            }
        }
    }

    // ===== UTILITY =====
    private String getFileName(Uri uri) {
        String name = "Custom Sound";
        try (Cursor cursor = getContentResolver().query(uri, null, null, null, null)) {
            if (cursor != null && cursor.moveToFirst()) {
                int idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME);
                if (idx >= 0) {
                    name = cursor.getString(idx);
                }
            }
        } catch (Exception e) {
            // ignore
        }
        return name;
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        stopPreview();
        binding = null;
    }
}
