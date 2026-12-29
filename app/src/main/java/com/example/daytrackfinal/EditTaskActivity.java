package com.example.daytrackfinal;

import android.app.DatePickerDialog;
import android.app.TimePickerDialog;
import android.content.Intent;
import android.graphics.Color;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.PopupMenu;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.view.WindowCompat;

import com.example.daytrackfinal.database.DayTrackDatabase;
import com.example.daytrackfinal.database.TaskDao;
import com.example.daytrackfinal.database.TaskEntity;
import com.example.daytrackfinal.databinding.ActivityEditTaskBinding;
import com.example.daytrackfinal.notifications.ReminderScheduler;
import com.example.daytrackfinal.ui.InsetsHelper;
import com.google.android.material.snackbar.Snackbar;

import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * EditTaskActivity.java — Screen 6: Edit Task
 * Loads an existing TaskEntity by ID from Room DB and allows editing:
 * Status, Task Name, Description, Category, Start/End Time, Scheduled Date,
 * Repeat Days, Reminder toggle/customization, Save Changes, and Delete Task.
 */
public class EditTaskActivity extends AppCompatActivity {

    public static final String EXTRA_TASK_ID = "extra_task_id";

    private ActivityEditTaskBinding binding;
    private DayTrackDatabase db;
    private TaskDao taskDao;

    private int taskId = -1;
    private TaskEntity currentTask;

    // Editable state
    private String selectedStatus = "Pending";
    private String selectedCategory = "Study";
    private String selectedScheduledDate = "Today";
    private final List<String> selectedDays = new ArrayList<>();

    private int startHour = 10;
    private int startMinute = 0;
    private int endHour = 11;
    private int endMinute = 30;
    private final Calendar dateCal = Calendar.getInstance();
    private boolean isSaving = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        WindowCompat.setDecorFitsSystemWindows(getWindow(), false);

        binding = ActivityEditTaskBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        binding.getRoot().setClipToPadding(false);
        InsetsHelper.applyBottomPaddingInset(binding.getRoot());

        db = DayTrackDatabase.getDatabase(this);
        taskDao = db.taskDao();

        taskId = getIntent().getIntExtra(EXTRA_TASK_ID, -1);
        if (taskId == -1) {
            Toast.makeText(this, "Task not found", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        setupHeaderAndMenu();
        setupStatusPills();
        setupTaskNameInput();
        setupDescriptionCounter();
        setupCategoryChips();
        setupSchedulePickers();
        setupRepeatDays();
        setupReminderSection();
        setupBottomActions();

        loadTaskFromDatabase();
    }

    // ================================================================
    // LOAD EXISTING TASK
    // ================================================================
    private void loadTaskFromDatabase() {
        DayTrackDatabase.databaseWriteExecutor.execute(() -> {
            TaskEntity loaded = taskDao.getTaskById(taskId);
            runOnUiThread(() -> {
                if (loaded == null) {
                    Toast.makeText(this, "Task no longer exists", Toast.LENGTH_SHORT).show();
                    finish();
                    return;
                }
                currentTask = loaded;
                populateFields(loaded);
            });
        });
    }

    private void populateFields(TaskEntity task) {
        // Status
        String status = !TextUtils.isEmpty(task.getStatus()) ? task.getStatus() : "Pending";
        highlightStatus(status);

        // Name & Clear button
        binding.etTaskName.setText(task.getTitle() != null ? task.getTitle() : "");
        if (binding.etTaskName.getText() != null) {
            binding.etTaskName.setSelection(binding.etTaskName.getText().length());
        }

        // Description
        String desc = task.getDescription() != null ? task.getDescription() : "";
        binding.etDescription.setText(desc);

        // Category
        String cat = !TextUtils.isEmpty(task.getCategory()) ? task.getCategory() : "Study";
        if ("Coding".equalsIgnoreCase(cat)) {
            cat = "Study";
        }
        highlightCategory(cat);

        // Start Time
        parseTimeIntoCalendar(task.getTime(), true);
        binding.tvStartTime.setText(formatTime(startHour, startMinute));

        // End Time
        if (!TextUtils.isEmpty(task.getEndTime())) {
            parseTimeIntoCalendar(task.getEndTime(), false);
        } else {
            endHour = (startHour + 1) % 24;
            endMinute = startMinute;
        }
        binding.tvEndTime.setText(formatTime(endHour, endMinute));

        // Scheduled Date
        selectedScheduledDate = !TextUtils.isEmpty(task.getScheduledDate())
                ? task.getScheduledDate() : "Today";
        binding.tvScheduledDate.setText(selectedScheduledDate);
        syncDateCalendarFromLabel(selectedScheduledDate);

        // Repeat Days
        selectedDays.clear();
        if (!TextUtils.isEmpty(task.getRepeatDays())) {
            selectedDays.addAll(Arrays.asList(task.getRepeatDays().split(",")));
        }
        refreshDayChips();

        // Reminder
        binding.switchReminder.setChecked(task.isReminderEnabled());
        binding.btnCustomizeReminder.setVisibility(task.isReminderEnabled() ? View.VISIBLE : View.GONE);
        updateReminderLabel();
    }

    // ================================================================
    // HEADER & MENU
    // ================================================================
    private void setupHeaderAndMenu() {
        binding.btnBack.setOnClickListener(v -> finish());

        binding.btnEditTaskMore.setOnClickListener(v -> {
            PopupMenu popup = new PopupMenu(this, v);
            popup.getMenu().add(0, 1, 0, "Reset Changes");
            popup.getMenu().add(0, 2, 1, "Delete Task");
            popup.setOnMenuItemClickListener(item -> {
                if (item.getItemId() == 1 && currentTask != null) {
                    populateFields(currentTask);
                    Snackbar.make(binding.getRoot(), "Changes reset", Snackbar.LENGTH_SHORT).show();
                    return true;
                } else if (item.getItemId() == 2) {
                    confirmAndDelete();
                    return true;
                }
                return false;
            });
            popup.show();
        });
    }

    // ================================================================
    // TASK STATUS PILLS
    // ================================================================
    private void setupStatusPills() {
        binding.pillStatusPending.setOnClickListener(v -> highlightStatus("Pending"));
        binding.pillStatusCompleted.setOnClickListener(v -> highlightStatus("Completed"));
        binding.pillStatusMissed.setOnClickListener(v -> highlightStatus("Missed"));
    }

    private void highlightStatus(String status) {
        selectedStatus = status;

        applyStatusPillStyle(
                binding.pillStatusPending,
                binding.ivStatusPendingIcon,
                binding.tvStatusPendingLabel,
                "Pending".equalsIgnoreCase(status),
                Color.parseColor("#A3B5A9")
        );
        applyStatusPillStyle(
                binding.pillStatusCompleted,
                binding.ivStatusCompletedIcon,
                binding.tvStatusCompletedLabel,
                "Completed".equalsIgnoreCase(status),
                Color.parseColor("#4ADE80")
        );
        applyStatusPillStyle(
                binding.pillStatusMissed,
                binding.ivStatusMissedIcon,
                binding.tvStatusMissedLabel,
                "Missed".equalsIgnoreCase(status),
                Color.parseColor("#EF4444")
        );
    }

    private void applyStatusPillStyle(LinearLayout pill, ImageView icon, TextView label,
                                      boolean isSelected, int unselectedIconColor) {
        if (isSelected) {
            pill.setBackgroundResource(R.drawable.bg_chip_selected);
            label.setTextColor(Color.parseColor("#101713"));
            icon.setColorFilter(Color.parseColor("#101713"));
        } else {
            pill.setBackgroundResource(R.drawable.bg_chip_unselected);
            label.setTextColor(Color.parseColor("#A3B5A9"));
            icon.setColorFilter(unselectedIconColor);
        }
    }

    // ================================================================
    // TASK NAME + CLEAR BUTTON
    // ================================================================
    private void setupTaskNameInput() {
        binding.btnClearName.setOnClickListener(v -> {
            binding.etTaskName.setText("");
            binding.etTaskName.requestFocus();
        });

        binding.etTaskName.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override
            public void afterTextChanged(Editable s) {
                boolean hasText = s != null && s.length() > 0;
                binding.btnClearName.setVisibility(hasText ? View.VISIBLE : View.GONE);
            }
        });
    }

    // ================================================================
    // DESCRIPTION COUNTER
    // ================================================================
    private void setupDescriptionCounter() {
        binding.etDescription.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override
            public void afterTextChanged(Editable s) {
                int len = s != null ? s.length() : 0;
                binding.tvCharCount.setText(len + "/500");
                binding.tvCharCount.setTextColor(len > 450 ? 0xFFEF4444 : 0xFFA3B5A9);
            }
        });
    }

    // ================================================================
    // CATEGORY CHIPS
    // ================================================================
    private void setupCategoryChips() {
        binding.chipCatStudy.setOnClickListener(v -> highlightCategory("Study"));
        binding.chipCatWork.setOnClickListener(v -> highlightCategory("Work"));
        binding.chipCatHealth.setOnClickListener(v -> highlightCategory("Health"));
        binding.chipCatPersonal.setOnClickListener(v -> highlightCategory("Personal"));
        binding.chipCatOther.setOnClickListener(v -> highlightCategory("Other"));
    }

    private void highlightCategory(String category) {
        selectedCategory = category;

        resetCatChip(binding.chipCatStudy, binding.ivChipStudy, binding.tvChipStudy);
        resetCatChip(binding.chipCatWork, binding.ivChipWork, binding.tvChipWork);
        resetCatChip(binding.chipCatHealth, binding.ivChipHealth, binding.tvChipHealth);
        resetCatChip(binding.chipCatPersonal, binding.ivChipPersonal, binding.tvChipPersonal);
        resetCatChip(binding.chipCatOther, binding.ivChipOther, binding.tvChipOther);

        LinearLayout selected;
        ImageView selectedIv;
        TextView selectedTv;
        switch (category) {
            case "Work":
                selected = binding.chipCatWork;
                selectedIv = binding.ivChipWork;
                selectedTv = binding.tvChipWork;
                break;
            case "Health":
                selected = binding.chipCatHealth;
                selectedIv = binding.ivChipHealth;
                selectedTv = binding.tvChipHealth;
                break;
            case "Personal":
                selected = binding.chipCatPersonal;
                selectedIv = binding.ivChipPersonal;
                selectedTv = binding.tvChipPersonal;
                break;
            case "Other":
                selected = binding.chipCatOther;
                selectedIv = binding.ivChipOther;
                selectedTv = binding.tvChipOther;
                break;
            default:
                selected = binding.chipCatStudy;
                selectedIv = binding.ivChipStudy;
                selectedTv = binding.tvChipStudy;
                break;
        }
        selected.setBackgroundResource(R.drawable.bg_chip_selected);
        selectedIv.setColorFilter(0xFF101713);
        selectedTv.setTextColor(0xFF101713);
    }

    private void resetCatChip(LinearLayout chip, ImageView iv, TextView tv) {
        chip.setBackgroundResource(R.drawable.bg_chip_unselected);
        iv.clearColorFilter();
        tv.setTextColor(0xFFA3B5A9);
    }

    // ================================================================
    // SCHEDULE PICKERS (Start Time, End Time, Scheduled Date)
    // ================================================================
    private void setupSchedulePickers() {
        binding.btnStartTime.setOnClickListener(v -> {
            TimePickerDialog dialog = new TimePickerDialog(
                    this,
                    android.R.style.Theme_DeviceDefault_Dialog,
                    (view, hourOfDay, minute) -> {
                        startHour = hourOfDay;
                        startMinute = minute;
                        binding.tvStartTime.setText(formatTime(hourOfDay, minute));
                        updateReminderLabel();
                    },
                    startHour,
                    startMinute,
                    false
            );
            dialog.setTitle("Select Start Time");
            dialog.show();
        });

        binding.btnEndTime.setOnClickListener(v -> {
            TimePickerDialog dialog = new TimePickerDialog(
                    this,
                    android.R.style.Theme_DeviceDefault_Dialog,
                    (view, hourOfDay, minute) -> {
                        if (hourOfDay == startHour && minute == startMinute) {
                            Snackbar.make(binding.getRoot(),
                                    "End time cannot be the same as start time", Snackbar.LENGTH_SHORT).show();
                            return;
                        }
                        endHour = hourOfDay;
                        endMinute = minute;
                        String formatted = formatTime(hourOfDay, minute);
                        if (hourOfDay < startHour || (hourOfDay == startHour && minute < startMinute)) {
                            Snackbar.make(binding.getRoot(),
                                    "Overnight task ends next day at " + formatted, Snackbar.LENGTH_SHORT).show();
                        }
                        binding.tvEndTime.setText(formatted);
                    },
                    endHour,
                    endMinute,
                    false
            );
            dialog.setTitle("Select End Time");
            dialog.show();
        });

        binding.btnScheduledDate.setOnClickListener(v -> {
            DatePickerDialog datePicker = new DatePickerDialog(
                    this,
                    android.R.style.Theme_DeviceDefault_Dialog,
                    (view, year, month, dayOfMonth) -> {
                        dateCal.set(year, month, dayOfMonth);
                        selectedScheduledDate = formatScheduledDate(dateCal);
                        binding.tvScheduledDate.setText(selectedScheduledDate);
                    },
                    dateCal.get(Calendar.YEAR),
                    dateCal.get(Calendar.MONTH),
                    dateCal.get(Calendar.DAY_OF_MONTH)
            );
            datePicker.show();
        });
    }

    private String formatScheduledDate(Calendar picked) {
        Calendar today = Calendar.getInstance();
        Calendar tomorrow = Calendar.getInstance();
        tomorrow.add(Calendar.DAY_OF_YEAR, 1);

        if (isSameDay(picked, today)) return "Today";
        if (isSameDay(picked, tomorrow)) return "Tomorrow";

        SimpleDateFormat sdf = new SimpleDateFormat("MMM d, yyyy", Locale.getDefault());
        return sdf.format(picked.getTime());
    }

    private void syncDateCalendarFromLabel(String label) {
        dateCal.setTime(new Date());
        if ("Tomorrow".equalsIgnoreCase(label)) {
            dateCal.add(Calendar.DAY_OF_YEAR, 1);
        } else if (!"Today".equalsIgnoreCase(label) && !TextUtils.isEmpty(label)) {
            try {
                Date parsed = new SimpleDateFormat("MMM d, yyyy", Locale.getDefault()).parse(label);
                if (parsed != null) dateCal.setTime(parsed);
            } catch (ParseException ignored) {
                // keep today
            }
        }
    }

    private boolean isSameDay(Calendar a, Calendar b) {
        return a.get(Calendar.YEAR) == b.get(Calendar.YEAR)
                && a.get(Calendar.DAY_OF_YEAR) == b.get(Calendar.DAY_OF_YEAR);
    }

    // ================================================================
    // REPEAT DAYS
    // ================================================================
    private void setupRepeatDays() {
        TextView[] dayChips = {
                binding.chipMon, binding.chipTue, binding.chipWed,
                binding.chipThu, binding.chipFri, binding.chipSat, binding.chipSun
        };
        String[] dayNames = {"Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun"};

        for (int i = 0; i < dayChips.length; i++) {
            final String dayName = dayNames[i];
            dayChips[i].setOnClickListener(v -> {
                if (selectedDays.contains(dayName)) {
                    selectedDays.remove(dayName);
                } else {
                    selectedDays.add(dayName);
                }
                refreshDayChips();
            });
        }

        binding.tvEveryDay.setOnClickListener(v -> {
            boolean allSelected = selectedDays.size() == 7;
            selectedDays.clear();
            if (!allSelected) {
                selectedDays.addAll(Arrays.asList(dayNames));
            }
            refreshDayChips();
        });
    }

    private void refreshDayChips() {
        TextView[] dayChips = {
                binding.chipMon, binding.chipTue, binding.chipWed,
                binding.chipThu, binding.chipFri, binding.chipSat, binding.chipSun
        };
        String[] dayNames = {"Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun"};

        for (int i = 0; i < dayChips.length; i++) {
            boolean active = selectedDays.contains(dayNames[i]);
            dayChips[i].setBackgroundResource(
                    active ? R.drawable.bg_chip_selected : R.drawable.bg_chip_unselected);
            dayChips[i].setTextColor(active ? 0xFF101713 : 0xFFA3B5A9);
        }
    }

    // ================================================================
    // REMINDER
    // ================================================================
    private void setupReminderSection() {
        binding.switchReminder.setOnCheckedChangeListener((buttonView, isChecked) -> {
            binding.btnCustomizeReminder.setVisibility(isChecked ? View.VISIBLE : View.GONE);
            binding.tvReminderTimeLabel.setText(
                    isChecked ? "At task start  •  " + formatTime(startHour, startMinute) : "Reminder muted"
            );
        });

        binding.btnCustomizeReminder.setOnClickListener(v -> {
            Intent intent = new Intent(this, CustomizeReminderActivity.class);
            startActivity(intent);
        });
    }

    private void updateReminderLabel() {
        if (binding.switchReminder.isChecked()) {
            binding.tvReminderTimeLabel.setText("At task start  •  " + formatTime(startHour, startMinute));
        } else {
            binding.tvReminderTimeLabel.setText("Reminder muted");
        }
    }

    // ================================================================
    // BOTTOM ACTIONS: SAVE CHANGES / DELETE TASK / CANCEL
    // ================================================================
    private void setupBottomActions() {
        binding.btnSaveChanges.setOnClickListener(v -> saveChanges());
        binding.btnDeleteTask.setOnClickListener(v -> confirmAndDelete());
        binding.btnCancel.setOnClickListener(v -> finish());
    }

    private void saveChanges() {
        if (currentTask == null || isSaving) return;

        String title = binding.etTaskName.getText() != null
                ? binding.etTaskName.getText().toString().trim() : "";

        if (TextUtils.isEmpty(title)) {
            binding.etTaskName.setError("Task name is required");
            binding.etTaskName.requestFocus();
            Snackbar.make(binding.getRoot(), "Please enter a task name", Snackbar.LENGTH_SHORT).show();
            return;
        }

        isSaving = true;
        binding.btnSaveChanges.setEnabled(false);

        String description = binding.etDescription.getText() != null
                ? binding.etDescription.getText().toString().trim() : "";

        currentTask.setTitle(title);
        currentTask.setDescription(description);
        currentTask.setStatus(selectedStatus);
        currentTask.setCategory(selectedCategory);
        currentTask.setTime(formatTime(startHour, startMinute));
        currentTask.setEndTime(formatTime(endHour, endMinute));
        currentTask.setScheduledDate(selectedScheduledDate);
        currentTask.setRepeatDays(TextUtils.join(",", selectedDays));
        currentTask.setReminderEnabled(binding.switchReminder.isChecked());

        DayTrackDatabase.databaseWriteExecutor.execute(() -> {
            taskDao.updateTask(currentTask);
            ReminderScheduler.scheduleTaskReminder(this, currentTask);
            runOnUiThread(() -> {
                Toast.makeText(this, "Task updated!", Toast.LENGTH_SHORT).show();
                setResult(RESULT_OK);
                finish();
            });
        });
    }

    private void confirmAndDelete() {
        if (currentTask == null) return;
        new AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                .setTitle("Delete Task")
                .setMessage("Remove \"" + currentTask.getTitle() + "\" permanently?")
                .setPositiveButton("Delete", (dialog, which) -> {
                    DayTrackDatabase.databaseWriteExecutor.execute(() -> {
                        ReminderScheduler.cancelTaskReminder(this, currentTask.getId());
                        db.taskOccurrenceDao().deleteForTask(currentTask.getId());
                        taskDao.deleteTask(currentTask);
                        runOnUiThread(() -> {
                            Toast.makeText(this, "Task deleted", Toast.LENGTH_SHORT).show();
                            setResult(RESULT_OK);
                            finish();
                        });
                    });
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    // ================================================================
    // TIME HELPERS
    // ================================================================
    private void parseTimeIntoCalendar(String timeStr, boolean isStart) {
        if (TextUtils.isEmpty(timeStr)) return;
        try {
            SimpleDateFormat sdf = new SimpleDateFormat("h:mm a", Locale.US);
            Date parsed = sdf.parse(timeStr.trim());
            if (parsed != null) {
                Calendar c = Calendar.getInstance();
                c.setTime(parsed);
                if (isStart) {
                    startHour = c.get(Calendar.HOUR_OF_DAY);
                    startMinute = c.get(Calendar.MINUTE);
                } else {
                    endHour = c.get(Calendar.HOUR_OF_DAY);
                    endMinute = c.get(Calendar.MINUTE);
                }
            }
        } catch (ParseException ignored) {
            // Keep defaults
        }
    }

    private String formatTime(int hour24, int minute) {
        String amPm;
        int hour12;
        if (hour24 == 0) {
            hour12 = 12;
            amPm = "AM";
        } else if (hour24 < 12) {
            hour12 = hour24;
            amPm = "AM";
        } else if (hour24 == 12) {
            hour12 = 12;
            amPm = "PM";
        } else {
            hour12 = hour24 - 12;
            amPm = "PM";
        }
        return String.format(Locale.getDefault(), "%d:%02d %s", hour12, minute, amPm);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        binding = null;
    }
}
