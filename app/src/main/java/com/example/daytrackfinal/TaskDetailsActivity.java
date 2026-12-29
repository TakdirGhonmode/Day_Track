package com.example.daytrackfinal;

import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.os.Bundle;
import android.text.TextUtils;
import android.widget.PopupMenu;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.view.WindowCompat;

import com.example.daytrackfinal.database.DateKeyUtil;
import com.example.daytrackfinal.database.DayTrackDatabase;
import com.example.daytrackfinal.database.TaskDao;
import com.example.daytrackfinal.database.TaskEntity;
import com.example.daytrackfinal.database.TaskOccurrenceEntity;
import com.example.daytrackfinal.databinding.ActivityTaskDetailsBinding;
import com.example.daytrackfinal.notifications.ReminderScheduler;
import com.example.daytrackfinal.notifications.ReminderSoundService;
import com.example.daytrackfinal.ui.InsetsHelper;
import com.example.daytrackfinal.ui.TaskCompletionHelper;
import com.google.android.material.snackbar.Snackbar;

import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;

/**
 * TaskDetailsActivity.java — Screen 7: Task Details
 * Shows full task summary, calculated duration, reminder configuration,
 * completion BottomSheet, Edit Task, and Delete confirmation BottomSheet.
 */
public class TaskDetailsActivity extends AppCompatActivity {

    public static final String EXTRA_TASK_ID = "extra_task_id";
    public static final String EXTRA_DATE_KEY = "extra_date_key";

    private ActivityTaskDetailsBinding binding;
    private DayTrackDatabase db;
    private TaskDao taskDao;

    private int taskId = -1;
    private String dateKey;
    private TaskEntity currentTask;
    private String effectiveStatus = "Pending";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        WindowCompat.setDecorFitsSystemWindows(getWindow(), false);

        binding = ActivityTaskDetailsBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        binding.getRoot().setClipToPadding(false);
        InsetsHelper.applyBottomPaddingInset(binding.getRoot());
        stopService(new Intent(this, ReminderSoundService.class));

        db = DayTrackDatabase.getDatabase(this);
        taskDao = db.taskDao();

        taskId = getIntent().getIntExtra(EXTRA_TASK_ID, -1);
        dateKey = getIntent().getStringExtra(EXTRA_DATE_KEY);
        if (TextUtils.isEmpty(dateKey)) {
            dateKey = DateKeyUtil.todayKey();
        }
        if (taskId == -1) {
            Toast.makeText(this, "Task not found", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        setupListeners();
        loadTask();
    }

    private void setupListeners() {
        binding.btnBack.setOnClickListener(v -> finish());

        binding.btnDetailsMore.setOnClickListener(v -> {
            if (currentTask == null) return;
            PopupMenu popup = new PopupMenu(this, v);
            popup.getMenu().add(0, 1, 0, "Edit Task");
            popup.getMenu().add(0, 2, 1, "Update Status");
            popup.getMenu().add(0, 3, 2, "Delete Task");
            popup.setOnMenuItemClickListener(item -> {
                if (item.getItemId() == 1) {
                    openEditTask();
                    return true;
                } else if (item.getItemId() == 2) {
                    openCompletionSheet();
                    return true;
                } else if (item.getItemId() == 3) {
                    confirmDelete();
                    return true;
                }
                return false;
            });
            popup.show();
        });

        binding.btnDetailsRemSettings.setOnClickListener(v ->
                startActivity(new Intent(this, CustomizeReminderActivity.class)));

        binding.btnDetailsComplete.setOnClickListener(v -> openCompletionSheet());
        binding.btnDetailsEdit.setOnClickListener(v -> openEditTask());
        binding.btnDetailsDelete.setOnClickListener(v -> confirmDelete());

        binding.switchDetailsReminder.setOnCheckedChangeListener((btn, isChecked) -> {
            if (currentTask == null || !btn.isPressed()) return;
            currentTask.setReminderEnabled(isChecked);
            DayTrackDatabase.databaseWriteExecutor.execute(() -> {
                taskDao.updateTask(currentTask);
                ReminderScheduler.scheduleTaskReminder(this, currentTask);
            });
            Snackbar.make(binding.getRoot(),
                    isChecked ? "Reminder enabled" : "Reminder muted",
                    Snackbar.LENGTH_SHORT).show();
        });
    }

    private void loadTask() {
        DayTrackDatabase.databaseWriteExecutor.execute(() -> {
            TaskEntity loaded = taskDao.getTaskById(taskId);
            TaskOccurrenceEntity occ = loaded != null
                    ? db.taskOccurrenceDao().getOccurrence(taskId, dateKey) : null;
            runOnUiThread(() -> {
                if (loaded == null) {
                    finish();
                    return;
                }
                currentTask = loaded;
                if (occ != null && !TextUtils.isEmpty(occ.getStatus())) {
                    effectiveStatus = occ.getStatus();
                } else if (DateKeyUtil.isRecurring(loaded)) {
                    effectiveStatus = "Pending";
                } else {
                    effectiveStatus = !TextUtils.isEmpty(loaded.getStatus()) ? loaded.getStatus() : "Pending";
                }
                bindTask(loaded);
            });
        });
    }

    private void bindTask(TaskEntity task) {
        binding.tvDetailsTitle.setText(task.getTitle());

        String desc = !TextUtils.isEmpty(task.getDescription())
                ? task.getDescription() : "No description added.";
        binding.tvDetailsDescription.setText(desc);

        TaskCompletionHelper.applyCategory(
                binding.frameDetailsCat, binding.ivDetailsCat, task.getCategory());

        String status = effectiveStatus;
        if ("Completed".equalsIgnoreCase(status)) {
            binding.layoutDetailsStatusPill.setBackgroundResource(R.drawable.bg_status_completed);
            binding.ivDetailsStatus.setImageResource(R.drawable.ic_status_done_circle);
            binding.tvDetailsStatus.setText("Completed");
            binding.tvDetailsStatus.setTextColor(Color.parseColor("#A7F3C4"));
        } else if ("Missed".equalsIgnoreCase(status)) {
            binding.layoutDetailsStatusPill.setBackgroundResource(R.drawable.bg_status_missed);
            binding.ivDetailsStatus.setImageResource(R.drawable.ic_status_missed_circle);
            binding.tvDetailsStatus.setText("Missed");
            binding.tvDetailsStatus.setTextColor(Color.parseColor("#FFB4B4"));
        } else {
            binding.layoutDetailsStatusPill.setBackgroundResource(R.drawable.bg_status_pending);
            binding.ivDetailsStatus.setImageResource(R.drawable.ic_status_pending_circle);
            binding.tvDetailsStatus.setText("Pending");
            binding.tvDetailsStatus.setTextColor(Color.parseColor("#FFD58A"));
        }

        binding.tvDetailsStart.setText(!TextUtils.isEmpty(task.getTime()) ? task.getTime() : "--");
        binding.tvDetailsEnd.setText(!TextUtils.isEmpty(task.getEndTime()) ? task.getEndTime() : "--");

        String dateStr = !TextUtils.isEmpty(task.getScheduledDate()) ? task.getScheduledDate() : "Today";
        String repeatStr = !TextUtils.isEmpty(task.getRepeatDays()) ? task.getRepeatDays() : "No repeat";
        binding.tvDetailsRepeat.setText(dateStr + "  •  " + repeatStr);
        binding.tvDetailsDuration.setText(computeDuration(task.getTime(), task.getEndTime()));

        binding.switchDetailsReminder.setChecked(task.isReminderEnabled());

        SharedPreferences remPrefs = getSharedPreferences("reminder_prefs", MODE_PRIVATE);
        String customMsg = remPrefs.getString("reminder_message", "");
        if (TextUtils.isEmpty(customMsg)) {
            customMsg = "\"Time to work on " + task.getTitle() + "\"";
        }
        binding.tvDetailsRemMsg.setText(customMsg);
        binding.tvDetailsSound.setText(remPrefs.getString("custom_sound_name", "Bell Tone"));
    }

    private void openCompletionSheet() {
        if (currentTask == null) return;
        TaskCompletionHelper.showCompletionSheet(this, currentTask, dateKey, taskDao, (updated, newStatus) -> {
            currentTask = updated;
            effectiveStatus = newStatus;
            bindTask(updated);
            if (!DateKeyUtil.isRecurring(updated) && !"Pending".equalsIgnoreCase(newStatus)) {
                ReminderScheduler.cancelTaskReminder(this, updated.getId());
            } else if (DateKeyUtil.isRecurring(updated)) {
                DayTrackDatabase.databaseWriteExecutor.execute(() ->
                        ReminderScheduler.scheduleTaskReminder(this, updated));
            }
            setResult(RESULT_OK);
            Snackbar.make(binding.getRoot(), "Marked as " + newStatus, Snackbar.LENGTH_SHORT).show();
        });
    }

    private void openEditTask() {
        if (currentTask == null) return;
        Intent intent = new Intent(this, EditTaskActivity.class);
        intent.putExtra(EditTaskActivity.EXTRA_TASK_ID, currentTask.getId());
        startActivityForResult(intent, 1002);
    }

    private void confirmDelete() {
        if (currentTask == null) return;
        TaskCompletionHelper.showDeleteBottomSheet(this, currentTask, () ->
                DayTrackDatabase.databaseWriteExecutor.execute(() -> {
                    ReminderScheduler.cancelTaskReminder(this, currentTask.getId());
                    db.taskOccurrenceDao().deleteForTask(currentTask.getId());
                    taskDao.deleteTask(currentTask);
                    runOnUiThread(() -> {
                        Toast.makeText(this, "Task deleted", Toast.LENGTH_SHORT).show();
                        setResult(RESULT_OK);
                        finish();
                    });
                }));
    }

    private String computeDuration(String startStr, String endStr) {
        if (TextUtils.isEmpty(startStr) || TextUtils.isEmpty(endStr)) return "1h 0m";
        try {
            SimpleDateFormat sdf = new SimpleDateFormat("h:mm a", Locale.US);
            Date s = sdf.parse(startStr.trim());
            Date e = sdf.parse(endStr.trim());
            if (s != null && e != null) {
                Calendar cs = Calendar.getInstance();
                cs.setTime(s);
                Calendar ce = Calendar.getInstance();
                ce.setTime(e);
                int diff = (ce.get(Calendar.HOUR_OF_DAY) * 60 + ce.get(Calendar.MINUTE))
                        - (cs.get(Calendar.HOUR_OF_DAY) * 60 + cs.get(Calendar.MINUTE));
                if (diff < 0) diff += 24 * 60; // overnight task support
                if (diff == 0) return "--";
                int hrs = diff / 60;
                int mins = diff % 60;
                if (hrs > 0 && mins > 0) return hrs + "h " + mins + "m";
                if (hrs > 0) return hrs + "h 0m";
                return mins + "m";
            }
        } catch (ParseException ignored) { }
        return "--";
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (resultCode == RESULT_OK) {
            setResult(RESULT_OK);
            loadTask();
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (taskId != -1) {
            loadTask();
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        binding = null;
    }
}
