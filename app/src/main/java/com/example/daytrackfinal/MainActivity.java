package com.example.daytrackfinal;

import android.content.Intent;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.View;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.view.WindowCompat;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.example.daytrackfinal.adapters.TaskAdapter;
import com.example.daytrackfinal.database.DateKeyUtil;
import com.example.daytrackfinal.database.DayTrackDatabase;
import com.example.daytrackfinal.database.TaskDao;
import com.example.daytrackfinal.database.TaskEntity;
import com.example.daytrackfinal.database.TaskOccurrenceEntity;
import com.example.daytrackfinal.databinding.ActivityMainBinding;
import com.example.daytrackfinal.databinding.DialogAddTaskBinding;
import com.example.daytrackfinal.notifications.ReminderScheduler;
import com.example.daytrackfinal.ui.InsetsHelper;
import com.example.daytrackfinal.ui.TaskCompletionHelper;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.snackbar.Snackbar;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class MainActivity extends AppCompatActivity implements TaskAdapter.OnTaskActionListener {

    private ActivityMainBinding binding;
    private TaskAdapter taskAdapter;
    private DayTrackDatabase db;
    private TaskDao taskDao;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        WindowCompat.setDecorFitsSystemWindows(getWindow(), false);

        binding = ActivityMainBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        InsetsHelper.applyFooterInsets(binding.layoutBottomNav);

        db = DayTrackDatabase.getDatabase(this);
        taskDao = db.taskDao();

        setupGreetingAndDate();
        setupRecyclerView();
        setupActions();
        loadTasksAndStats();
    }

    private void setupGreetingAndDate() {
        // Dynamic time-based greeting — proper 4-slot logic (NO emojis)
        // 5 AM  – 11:59 AM → Good morning
        // 12 PM – 4:59 PM  → Good afternoon
        // 5 PM  – 8:59 PM  → Good evening
        // 9 PM  – 4:59 AM  → Good night
        Calendar calendar = Calendar.getInstance();
        int hour = calendar.get(Calendar.HOUR_OF_DAY);
        String baseGreeting;
        if (hour >= 5 && hour < 12) {
            baseGreeting = "Good morning";
        } else if (hour >= 12 && hour < 17) {
            baseGreeting = "Good afternoon";
        } else if (hour >= 17 && hour < 21) {
            baseGreeting = "Good evening";
        } else {
            baseGreeting = "Good night";
        }
        String fullName = getSharedPreferences(ProfileActivity.PREFS_USER_PROFILE, MODE_PRIVATE)
                .getString(ProfileActivity.KEY_FULL_NAME, "").trim();
        if (!TextUtils.isEmpty(fullName)) {
            String firstName = fullName.split("\\s+")[0];
            binding.tvGreeting.setText(baseGreeting + ", " + firstName + "!");
        } else {
            binding.tvGreeting.setText(baseGreeting + "!");
        }

        // Dynamic current date e.g. "Monday, November 23"
        SimpleDateFormat dateFormat = new SimpleDateFormat("EEEE, MMMM d", Locale.getDefault());
        binding.tvCurrentDate.setText(dateFormat.format(new Date()));
    }

    private void setupRecyclerView() {
        taskAdapter = new TaskAdapter(this);
        binding.rvTasks.setLayoutManager(new LinearLayoutManager(this));
        binding.rvTasks.setAdapter(taskAdapter);
    }

    private void setupActions() {
        binding.btnAddTask.setOnClickListener(v -> {
            Intent intent = new Intent(this, AddTaskActivity.class);
            startActivityForResult(intent, 1001);
        });

        binding.btnNotifications.setOnClickListener(v ->
                startActivity(new Intent(this, CustomizeReminderActivity.class))
        );

        binding.ivUserAvatar.setOnClickListener(v ->
                startActivity(new Intent(this, ProfileActivity.class))
        );

        binding.btnViewDetails.setOnClickListener(v ->
                startActivity(new Intent(this, ReportsActivity.class))
        );

        binding.btnSeeAll.setOnClickListener(v -> {
            Intent intent = new Intent(this, ScheduleActivity.class);
            startActivity(intent);
        });

        // Bottom Navigation Tabs
        binding.navTabHome.setOnClickListener(v -> {
            // Already on Home
        });

        // Schedule tab → open ScheduleActivity
        binding.navTabSchedule.setOnClickListener(v -> {
            Intent intent = new Intent(this, ScheduleActivity.class);
            startActivity(intent);
            if (android.os.Build.VERSION.SDK_INT >= 34) {
                overrideActivityTransition(OVERRIDE_TRANSITION_OPEN, android.R.anim.fade_in, android.R.anim.fade_out);
            } else {
                //noinspection deprecation
                overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out);
            }
        });

        binding.navTabReports.setOnClickListener(v ->
                startActivity(new Intent(this, ReportsActivity.class))
        );

        binding.navTabSettings.setOnClickListener(v ->
                startActivity(new Intent(this, SettingsActivity.class))
        );
    }

    public void loadTasksAndStats() {
        final Calendar todayCal = Calendar.getInstance();
        final String todayKey = DateKeyUtil.toDateKey(todayCal);
        DayTrackDatabase.databaseWriteExecutor.execute(() -> {
            List<TaskEntity> allTasks = taskDao.getAllTasks();
            Map<String, TaskOccurrenceEntity> occMap = DateKeyUtil.mapOccurrences(
                    db.taskOccurrenceDao().getOccurrencesForDate(todayKey));

            List<TaskEntity> todayTasks = new ArrayList<>();
            Map<Integer, String> statusOverrides = new HashMap<>();
            int done = 0;
            int pending = 0;
            int missed = 0;

            if (allTasks != null) {
                for (TaskEntity t : allTasks) {
                    if (DateKeyUtil.taskMatchesCalendar(t, todayCal)) {
                        todayTasks.add(t);
                        String eff = DateKeyUtil.getEffectiveStatus(t, todayKey, occMap);
                        statusOverrides.put(t.getId(), eff);
                        if ("Completed".equalsIgnoreCase(eff)) done++;
                        else if ("Missed".equalsIgnoreCase(eff)) missed++;
                        else pending++;
                    }
                }
            }

            int total = todayTasks.size();
            int percent = total > 0 ? Math.round((done * 100f) / total) : 0;
            final int fDone = done;
            final int fPending = pending;
            final int fMissed = missed;
            final int fPercent = percent;

            runOnUiThread(() -> {
                if (todayTasks.isEmpty()) {
                    binding.tvEmptyTasks.setVisibility(View.VISIBLE);
                    binding.rvTasks.setVisibility(View.GONE);
                } else {
                    binding.tvEmptyTasks.setVisibility(View.GONE);
                    binding.rvTasks.setVisibility(View.VISIBLE);
                    taskAdapter.setTasks(todayTasks, statusOverrides);
                }

                binding.tvDoneCount.setText(String.valueOf(fDone));
                binding.tvPendingCount.setText(String.valueOf(fPending));
                binding.tvMissedCount.setText(String.valueOf(fMissed));
                binding.tvProgressPercent.setText(fPercent + "%");
                binding.progressCircularView.setProgress(fPercent);
            });
        });
    }

    private void showAddTaskDialog() {
        BottomSheetDialog dialog = new BottomSheetDialog(this,
                com.google.android.material.R.style.Theme_Design_BottomSheetDialog);
        DialogAddTaskBinding dialogBinding = DialogAddTaskBinding.inflate(getLayoutInflater());
        dialog.setContentView(dialogBinding.getRoot());

        dialogBinding.btnSaveTask.setOnClickListener(v -> {
            String title = dialogBinding.etTaskTitle.getText() != null
                    ? dialogBinding.etTaskTitle.getText().toString().trim() : "";
            String time = dialogBinding.etTaskTime.getText() != null
                    ? dialogBinding.etTaskTime.getText().toString().trim() : "";

            if (TextUtils.isEmpty(title)) {
                dialogBinding.etTaskTitle.setError("Task name cannot be empty");
                return;
            }
            if (TextUtils.isEmpty(time)) {
                time = "10:00 AM";
            }

            String category = "Coding";
            int selectedChipId = dialogBinding.chipGroupCategory.getCheckedChipId();
            if (selectedChipId == R.id.chip_study) {
                category = "Study";
            } else if (selectedChipId == R.id.chip_work) {
                category = "Work";
            }

            TaskEntity newTask = new TaskEntity(title, time, "", category, "Pending", "Today");
            DayTrackDatabase.databaseWriteExecutor.execute(() -> {
                taskDao.insertTask(newTask);
                loadTasksAndStats();
            });

            dialog.dismiss();
            Snackbar.make(binding.getRoot(), "Task added successfully!", Snackbar.LENGTH_SHORT).show();
        });

        dialog.show();
    }

    @Override
    public void onTaskClick(TaskEntity task) {
        Intent intent = new Intent(this, TaskDetailsActivity.class);
        intent.putExtra(TaskDetailsActivity.EXTRA_TASK_ID, task.getId());
        intent.putExtra(TaskDetailsActivity.EXTRA_DATE_KEY, DateKeyUtil.todayKey());
        startActivityForResult(intent, 1002);
    }

    @Override
    public void onStatusChange(TaskEntity task, String newStatus) {
        final String todayKey = DateKeyUtil.todayKey();
        if ("Completed".equalsIgnoreCase(newStatus)) {
            TaskCompletionHelper.showCompletionSheet(this, task, todayKey, taskDao, (updated, st) -> {
                if (!DateKeyUtil.isRecurring(updated)) {
                    ReminderScheduler.cancelTaskReminder(this, updated.getId());
                } else {
                    DayTrackDatabase.databaseWriteExecutor.execute(() ->
                            ReminderScheduler.scheduleTaskReminder(this, updated));
                }
                loadTasksAndStats();
            });
            return;
        }
        DayTrackDatabase.databaseWriteExecutor.execute(() -> {
            db.taskOccurrenceDao().upsertOccurrence(
                    new TaskOccurrenceEntity(task.getId(), todayKey, newStatus, ""));
            if (!DateKeyUtil.isRecurring(task)) {
                taskDao.updateStatus(task.getId(), newStatus);
                if (!"Pending".equalsIgnoreCase(newStatus)) {
                    ReminderScheduler.cancelTaskReminder(this, task.getId());
                } else {
                    ReminderScheduler.scheduleTaskReminder(this, task);
                }
            } else {
                ReminderScheduler.scheduleTaskReminder(this, task);
            }
            loadTasksAndStats();
        });
    }

    @Override
    public void onDelete(TaskEntity task) {
        TaskCompletionHelper.showDeleteBottomSheet(this, task, () -> {
            DayTrackDatabase.databaseWriteExecutor.execute(() -> {
                ReminderScheduler.cancelTaskReminder(this, task.getId());
                db.taskOccurrenceDao().deleteForTask(task.getId());
                taskDao.deleteTask(task);
                loadTasksAndStats();
            });
            Snackbar.make(binding.getRoot(), "Task deleted.", Snackbar.LENGTH_SHORT).show();
        });
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, android.content.Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if ((requestCode == 1001 || requestCode == 1002) && resultCode == RESULT_OK) {
            // Task was saved/updated/deleted — refresh the home screen
            loadTasksAndStats();
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        setupGreetingAndDate();
        loadTasksAndStats();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        binding = null;
    }
}
