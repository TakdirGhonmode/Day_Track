package com.example.daytrackfinal;

import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.text.TextUtils;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.view.WindowCompat;

import com.example.daytrackfinal.database.DayTrackDatabase;
import com.example.daytrackfinal.database.TaskDao;
import com.example.daytrackfinal.database.TaskEntity;
import com.example.daytrackfinal.databinding.ActivitySettingsBinding;
import com.example.daytrackfinal.notifications.ReminderScheduler;
import com.example.daytrackfinal.ui.InsetsHelper;
import com.google.android.material.snackbar.Snackbar;

import java.util.List;

/**
 * SettingsActivity.java — Screen 12: Settings
 * Manages appearance info, notification preferences (synced with reminder_prefs),
 * default timing, week start day, export records, clear tasks, and About/Privacy.
 */
public class SettingsActivity extends AppCompatActivity {

    private ActivitySettingsBinding binding;
    private SharedPreferences remPrefs;
    private TaskDao taskDao;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        WindowCompat.setDecorFitsSystemWindows(getWindow(), false);

        binding = ActivitySettingsBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        InsetsHelper.applyMinTopPaddingInset(binding.layoutSettingsHeader);
        InsetsHelper.applyFooterInsets(binding.bottomNavSettings);

        remPrefs = getSharedPreferences("reminder_prefs", MODE_PRIVATE);
        taskDao = DayTrackDatabase.getDatabase(this).taskDao();

        syncPreferencesToUi();
        setupListeners();
        setupBottomNav();
    }

    private void syncPreferencesToUi() {
        SharedPreferences profilePrefs = getSharedPreferences(ProfileActivity.PREFS_USER_PROFILE, MODE_PRIVATE);
        String name = profilePrefs.getString(ProfileActivity.KEY_FULL_NAME, "").trim();
        String role = profilePrefs.getString(ProfileActivity.KEY_ROLE, "").trim();
        binding.tvSettingsProfileInitials.setText(ProfileActivity.computeInitials(name));
        binding.tvSettingsProfileName.setText(TextUtils.isEmpty(name) ? "My Profile" : name);
        binding.tvSettingsProfileSub.setText(TextUtils.isEmpty(role)
                ? "Add your name, goal & personal details"
                : role + "  •  Daily Goal: " + profilePrefs.getInt(ProfileActivity.KEY_DAILY_GOAL, 5));

        binding.switchEnableNotifications.setChecked(
                remPrefs.getBoolean("notifications_enabled", true));
        binding.switchSettingsVibration.setChecked(
                remPrefs.getBoolean("vibration", true));
        binding.tvSettingsSound.setText(
                remPrefs.getString("custom_sound_name", "Bell Tone"));

        int soundDur = remPrefs.getInt("sound_duration_sec", 10);
        binding.tvSettingsSoundDuration.setText(soundDur + " sec");

        int snooze = remPrefs.getInt("snooze_duration", 10);
        binding.tvSettingsSnooze.setText(snooze + " minutes");

        String timing = remPrefs.getString("reminder_timing", "at_start");
        binding.tvSettingsTiming.setText(timingToLabel(timing));
        binding.tvSettingsWeekStart.setText(remPrefs.getString("week_start", "Monday"));
    }

    private void setupListeners() {
        binding.rowMyProfile.setOnClickListener(v ->
                startActivity(new Intent(this, ProfileActivity.class)));

        binding.rowTheme.setOnClickListener(v ->
                Snackbar.make(binding.getRoot(), "DayTrack Dark Emerald theme active", Snackbar.LENGTH_SHORT).show());

        binding.switchEnableNotifications.setOnCheckedChangeListener((btn, isChecked) -> {
            remPrefs.edit().putBoolean("notifications_enabled", isChecked).apply();
            if (!btn.isPressed()) return;
            DayTrackDatabase.databaseWriteExecutor.execute(() -> {
                List<TaskEntity> tasks = taskDao.getAllTasks();
                if (tasks != null) {
                    for (TaskEntity t : tasks) {
                        if (isChecked) {
                            ReminderScheduler.scheduleTaskReminder(this, t);
                        } else {
                            ReminderScheduler.cancelTaskReminder(this, t.getId());
                        }
                    }
                }
            });
        });

        binding.switchSettingsVibration.setOnCheckedChangeListener((btn, isChecked) ->
                remPrefs.edit().putBoolean("vibration", isChecked).apply());

        binding.rowDefaultSound.setOnClickListener(v ->
                startActivity(new Intent(this, CustomizeReminderActivity.class)));

        binding.rowSoundDuration.setOnClickListener(v -> {
            String[] options = {"5 sec", "10 sec", "15 sec", "30 sec", "60 sec"};
            int[] values = {5, 10, 15, 30, 60};
            new AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                    .setTitle("Reminder Sound Duration")
                    .setItems(options, (d, which) -> {
                        remPrefs.edit().putInt("sound_duration_sec", values[which]).apply();
                        binding.tvSettingsSoundDuration.setText(options[which]);
                    })
                    .show();
        });

        binding.rowSnoozeDuration.setOnClickListener(v -> {
            String[] options = {"5 minutes", "10 minutes", "15 minutes", "30 minutes"};
            int[] values = {5, 10, 15, 30};
            new AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                    .setTitle("Default Snooze Duration")
                    .setItems(options, (d, which) -> {
                        remPrefs.edit().putInt("snooze_duration", values[which]).apply();
                        binding.tvSettingsSnooze.setText(options[which]);
                    })
                    .show();
        });

        binding.rowDefaultTiming.setOnClickListener(v -> {
            String[] labels = {"At task start", "5 minutes before", "10 minutes before"};
            String[] keys = {"at_start", "5_min", "10_min"};
            new AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                    .setTitle("Default Reminder Timing")
                    .setItems(labels, (d, which) -> {
                        remPrefs.edit().putString("reminder_timing", keys[which]).apply();
                        binding.tvSettingsTiming.setText(labels[which]);
                    })
                    .show();
        });

        binding.rowWeekStart.setOnClickListener(v -> {
            String[] days = {"Monday", "Sunday"};
            new AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                    .setTitle("Week Starts On")
                    .setItems(days, (d, which) -> {
                        remPrefs.edit().putString("week_start", days[which]).apply();
                        binding.tvSettingsWeekStart.setText(days[which]);
                    })
                    .show();
        });

        binding.rowExportRecords.setOnClickListener(v -> exportRecords());

        binding.rowClearTasks.setOnClickListener(v ->
                new AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                        .setTitle("Clear All Tasks")
                        .setMessage("Delete every task stored in DayTrack? This cannot be undone.")
                        .setPositiveButton("Clear", (d, w) ->
                                DayTrackDatabase.databaseWriteExecutor.execute(() -> {
                                    List<TaskEntity> tasks = taskDao.getAllTasks();
                                    if (tasks != null) {
                                        for (TaskEntity t : tasks) {
                                            ReminderScheduler.cancelTaskReminder(this, t.getId());
                                        }
                                    }
                                    DayTrackDatabase.getDatabase(this).taskOccurrenceDao().deleteAllOccurrences();
                                    taskDao.deleteAllTasks();
                                    runOnUiThread(() -> Toast.makeText(
                                            this, "All tasks cleared", Toast.LENGTH_SHORT).show());
                                }))
                        .setNegativeButton("Cancel", null)
                        .show());

        binding.rowAbout.setOnClickListener(v ->
                new AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                        .setTitle("About DayTrack")
                        .setMessage("DayTrack v1.5.0\nPlan. Execute. Improve.\nOffline-first daily planner and smart reminder companion built in native Android Java.")
                        .setPositiveButton("OK", null)
                        .show());

        binding.rowPrivacy.setOnClickListener(v ->
                new AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                        .setTitle("Privacy Information")
                        .setMessage("All tasks, schedules, and reminder settings are stored locally on your device. DayTrack does not upload or share your personal data.")
                        .setPositiveButton("OK", null)
                        .show());
    }

    private void exportRecords() {
        DayTrackDatabase.databaseWriteExecutor.execute(() -> {
            List<TaskEntity> tasks = taskDao.getAllTasks();
            StringBuilder sb = new StringBuilder("DayTrack Task Export\n====================\n");
            if (tasks == null || tasks.isEmpty()) {
                sb.append("No tasks recorded yet.");
            } else {
                for (TaskEntity t : tasks) {
                    sb.append("- ").append(t.getTitle())
                            .append(" | ").append(t.getTimeRange())
                            .append(" | ").append(t.getCategory())
                            .append(" | ").append(t.getStatus())
                            .append(" (").append(t.getScheduledDate()).append(")\n");
                }
            }

            runOnUiThread(() -> {
                Intent share = new Intent(Intent.ACTION_SEND);
                share.setType("text/plain");
                share.putExtra(Intent.EXTRA_SUBJECT, "DayTrack Daily Records");
                share.putExtra(Intent.EXTRA_TEXT, sb.toString());
                startActivity(Intent.createChooser(share, "Export Daily Records"));
            });
        });
    }

    private String timingToLabel(String timing) {
        if ("5_min".equals(timing)) return "5 minutes before";
        if ("10_min".equals(timing)) return "10 minutes before";
        if ("custom".equals(timing)) return "Custom time";
        return "At task start";
    }

    private void setupBottomNav() {
        binding.navTabHome.setOnClickListener(v -> {
            Intent i = new Intent(this, MainActivity.class);
            i.setFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
            startActivity(i);
            finish();
        });
        binding.navTabSchedule.setOnClickListener(v -> {
            startActivity(new Intent(this, ScheduleActivity.class));
            finish();
        });
        binding.navTabReports.setOnClickListener(v -> {
            startActivity(new Intent(this, ReportsActivity.class));
            finish();
        });
        binding.navTabSettings.setOnClickListener(v -> { /* already here */ });
    }

    @Override
    protected void onResume() {
        super.onResume();
        syncPreferencesToUi();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        binding = null;
    }
}
