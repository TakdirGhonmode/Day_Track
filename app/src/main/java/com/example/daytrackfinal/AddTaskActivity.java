package com.example.daytrackfinal;

import android.Manifest;
import android.app.DatePickerDialog;
import android.app.TimePickerDialog;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.view.WindowCompat;

import com.example.daytrackfinal.database.DateKeyUtil;
import com.example.daytrackfinal.database.DayTrackDatabase;
import com.example.daytrackfinal.database.TaskDao;
import com.example.daytrackfinal.database.TaskEntity;
import com.example.daytrackfinal.databinding.ActivityAddTaskBinding;
import com.example.daytrackfinal.notifications.ReminderScheduler;
import com.example.daytrackfinal.ui.InsetsHelper;
import com.google.android.material.snackbar.Snackbar;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;

/**
 * AddTaskActivity.java
 * Full "Create New Task" screen — Phase 2
 *
 * Features:
 *  - Task Name (required)
 *  - Description (0/500 counter)
 *  - Category chips: Study, Work, Health, Personal, Other
 *  - Start Time / End Time — tappable, opens TimePickerDialog with proper AM/PM
 *  - Repeat day chips: Mon Tue Wed Thu Fri Sat Sun + "Every day" shortcut
 *  - Reminder toggle
 *  - Save Task → inserts into Room DB → returns to previous screen
 *  - Cancel → finishes activity
 */
public class AddTaskActivity extends AppCompatActivity {

    private ActivityAddTaskBinding binding;
    private DayTrackDatabase db;
    private TaskDao taskDao;

    // Selected state
    private String selectedCategory = "Study"; // default
    private String selectedScheduledDate = "Today";
    private final Calendar dateCal = Calendar.getInstance();
    private final List<String> selectedDays = new ArrayList<>();
    private boolean isSaving = false;

    private final ActivityResultLauncher<String> notifPermLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), granted -> {});

    // Start time values (default 10:00 AM)
    private int startHour = 10;
    private int startMinute = 0;

    // End time values (default 11:30 AM)
    private int endHour = 11;
    private int endMinute = 30;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        WindowCompat.setDecorFitsSystemWindows(getWindow(), false);

        binding = ActivityAddTaskBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        binding.getRoot().setClipToPadding(false);
        InsetsHelper.applyBottomPaddingInset(binding.getRoot());

        db = DayTrackDatabase.getDatabase(this);
        taskDao = db.taskDao();

        setupCategoryChips();
        setupTimePickers();
        setupRepeatDays();
        setupReminderToggle();
        setupDescriptionCounter();
        setupButtons();
    }

    // ================================================================
    // CATEGORY CHIPS
    // ================================================================
    private void setupCategoryChips() {
        // Start with Study selected (green)
        highlightCategory("Study");

        binding.chipCatStudy.setOnClickListener(v -> highlightCategory("Study"));
        binding.chipCatWork.setOnClickListener(v -> highlightCategory("Work"));
        binding.chipCatHealth.setOnClickListener(v -> highlightCategory("Health"));
        binding.chipCatPersonal.setOnClickListener(v -> highlightCategory("Personal"));
        binding.chipCatOther.setOnClickListener(v -> highlightCategory("Other"));
    }

    private void highlightCategory(String category) {
        selectedCategory = category;

        // Reset all chips to unselected
        resetChip(binding.chipCatStudy, binding.tvChipStudy);
        resetChip(binding.chipCatWork, binding.tvChipWork);
        resetChip(binding.chipCatHealth, binding.tvChipHealth);
        resetChip(binding.chipCatPersonal, binding.tvChipPersonal);
        resetChip(binding.chipCatOther, binding.tvChipOther);

        // Highlight selected chip
        LinearLayout selected;
        TextView selectedTv;
        switch (category) {
            case "Work":
                selected = binding.chipCatWork;
                selectedTv = binding.tvChipWork;
                break;
            case "Health":
                selected = binding.chipCatHealth;
                selectedTv = binding.tvChipHealth;
                break;
            case "Personal":
                selected = binding.chipCatPersonal;
                selectedTv = binding.tvChipPersonal;
                break;
            case "Other":
                selected = binding.chipCatOther;
                selectedTv = binding.tvChipOther;
                break;
            default: // Study
                selected = binding.chipCatStudy;
                selectedTv = binding.tvChipStudy;
                break;
        }
        selected.setBackgroundResource(R.drawable.bg_chip_selected);
        selectedTv.setTextColor(0xFF101713); // dark text on green bg
    }

    private void resetChip(LinearLayout chip, TextView tv) {
        chip.setBackgroundResource(R.drawable.bg_chip_unselected);
        tv.setTextColor(0xFFA3B5A9);
    }

    // ================================================================
    // TIME PICKERS — proper AM/PM dialog
    // ================================================================
    private void setupTimePickers() {
        // Show initial values
        binding.tvStartTime.setText(formatTime(startHour, startMinute));
        binding.tvEndTime.setText(formatTime(endHour, endMinute));

        // Start Time tap → opens TimePickerDialog (12-hour with AM/PM)
        binding.btnStartTime.setOnClickListener(v -> {
            TimePickerDialog dialog = new TimePickerDialog(
                    this,
                    android.R.style.Theme_DeviceDefault_Dialog,
                    (view, hourOfDay, minute) -> {
                        startHour = hourOfDay;
                        startMinute = minute;
                        binding.tvStartTime.setText(formatTime(hourOfDay, minute));
                        // Also update reminder label
                        updateReminderLabel();
                    },
                    startHour,
                    startMinute,
                    false // false = 12-hour format with AM/PM
            );
            dialog.setTitle("Select Start Time");
            dialog.show();
        });

        // End Time tap → opens TimePickerDialog (supports overnight tasks; rejects identical start=end)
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
                    false // 12-hour AM/PM
            );
            dialog.setTitle("Select End Time");
            dialog.show();
        });

        binding.tvScheduledDate.setText(selectedScheduledDate);
        binding.btnScheduledDate.setOnClickListener(v -> {
            DatePickerDialog datePicker = new DatePickerDialog(
                    this,
                    android.R.style.Theme_DeviceDefault_Dialog,
                    (view, year, month, dayOfMonth) -> {
                        dateCal.set(year, month, dayOfMonth);
                        selectedScheduledDate = formatPickedDate(dateCal);
                        binding.tvScheduledDate.setText(selectedScheduledDate);
                    },
                    dateCal.get(Calendar.YEAR),
                    dateCal.get(Calendar.MONTH),
                    dateCal.get(Calendar.DAY_OF_MONTH)
            );
            datePicker.show();
        });
    }

    private String formatPickedDate(Calendar picked) {
        Calendar today = Calendar.getInstance();
        Calendar tomorrow = Calendar.getInstance();
        tomorrow.add(Calendar.DAY_OF_YEAR, 1);
        if (DateKeyUtil.isSameDay(picked, today)) return "Today";
        if (DateKeyUtil.isSameDay(picked, tomorrow)) return "Tomorrow";
        return new SimpleDateFormat("MMM d, yyyy", Locale.getDefault()).format(picked.getTime());
    }

    /**
     * Converts 24-hour hour/minute values to "h:mm AM/PM" format.
     * Examples: (10,0) → "10:00 AM", (13,30) → "1:30 PM", (0,5) → "12:05 AM"
     */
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

    private void updateReminderLabel() {
        binding.tvReminderTimeLabel.setText("At task start  •  " + formatTime(startHour, startMinute));
    }

    // ================================================================
    // REPEAT DAY CHIPS
    // ================================================================
    private void setupRepeatDays() {
        TextView[] dayChips = {
            binding.chipMon, binding.chipTue, binding.chipWed,
            binding.chipThu, binding.chipFri, binding.chipSat, binding.chipSun
        };
        String[] dayNames = {"Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun"};

        for (int i = 0; i < dayChips.length; i++) {
            final String dayName = dayNames[i];
            final TextView chip = dayChips[i];
            chip.setOnClickListener(v -> toggleDay(chip, dayName));
        }

        // "Every day" shortcut — selects/deselects all days
        binding.tvEveryDay.setOnClickListener(v -> {
            boolean allSelected = selectedDays.size() == 7;
            selectedDays.clear();

            if (!allSelected) {
                // Select all
                for (String d : dayNames) selectedDays.add(d);
                for (TextView chip : dayChips) {
                    chip.setBackgroundResource(R.drawable.bg_chip_selected);
                    chip.setTextColor(0xFF101713);
                }
                binding.tvEveryDay.setTextColor(0xFF4ADE80);
            } else {
                // Deselect all
                for (TextView chip : dayChips) {
                    chip.setBackgroundResource(R.drawable.bg_chip_unselected);
                    chip.setTextColor(0xFFA3B5A9);
                }
                binding.tvEveryDay.setTextColor(0xFF4ADE80);
            }
        });
    }

    private void toggleDay(TextView chip, String dayName) {
        if (selectedDays.contains(dayName)) {
            selectedDays.remove(dayName);
            chip.setBackgroundResource(R.drawable.bg_chip_unselected);
            chip.setTextColor(0xFFA3B5A9);
        } else {
            selectedDays.add(dayName);
            chip.setBackgroundResource(R.drawable.bg_chip_selected);
            chip.setTextColor(0xFF101713);
        }
    }

    // ================================================================
    // REMINDER TOGGLE
    // ================================================================
    private void setupReminderToggle() {
        // Show/hide reminder time row based on toggle state
        binding.switchReminder.setOnCheckedChangeListener((buttonView, isChecked) -> {
            binding.layoutReminderTimeRow.setVisibility(isChecked ? View.VISIBLE : View.GONE);
            binding.btnCustomizeReminder.setVisibility(isChecked ? View.VISIBLE : View.GONE);
        });

        // Reminder row tap → opens start time picker again (or could open custom reminder in Phase 3)
        binding.layoutReminderTimeRow.setOnClickListener(v -> {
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
            dialog.setTitle("Reminder Time");
            dialog.show();
        });

        // Customize reminder → opens CustomizeReminderActivity
        binding.btnCustomizeReminder.setOnClickListener(v -> {
            android.content.Intent intent = new android.content.Intent(this, CustomizeReminderActivity.class);
            startActivity(intent);
        });
    }

    // ================================================================
    // DESCRIPTION CHARACTER COUNTER
    // ================================================================
    private void setupDescriptionCounter() {
        binding.etDescription.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override
            public void afterTextChanged(Editable s) {
                int len = s != null ? s.length() : 0;
                binding.tvCharCount.setText(len + "/500");
                // Turn red when near limit
                binding.tvCharCount.setTextColor(len > 450 ? 0xFFEF4444 : 0xFF4A5D53);
            }
        });
    }

    // ================================================================
    // BUTTONS: Back, Save, Cancel
    // ================================================================
    private void setupButtons() {

        // Back arrow → finish
        binding.btnBack.setOnClickListener(v -> finish());

        // Cancel text → finish
        binding.btnCancel.setOnClickListener(v -> finish());

        // Save Task
        binding.btnSaveTask.setOnClickListener(v -> {
            if (isSaving) return;

            String title = binding.etTaskName.getText() != null
                    ? binding.etTaskName.getText().toString().trim() : "";

            // Validate task name
            if (TextUtils.isEmpty(title)) {
                binding.etTaskName.setError("Task name is required");
                binding.etTaskName.requestFocus();
                Snackbar.make(binding.getRoot(),
                        "Please enter a task name", Snackbar.LENGTH_SHORT).show();
                return;
            }

            isSaving = true;
            binding.btnSaveTask.setEnabled(false);

            if (binding.switchReminder.isChecked() && Build.VERSION.SDK_INT >= 33
                    && ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                    != PackageManager.PERMISSION_GRANTED) {
                notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS);
            }

            // Build time strings — stored as "10:00 AM" format
            String startTimeStr = formatTime(startHour, startMinute);
            String endTimeStr = formatTime(endHour, endMinute);
            String description = binding.etDescription.getText() != null
                    ? binding.etDescription.getText().toString().trim() : "";
            String repeatDaysStr = TextUtils.join(",", selectedDays);
            boolean reminderOn = binding.switchReminder.isChecked();

            // Save to Room DB (with endTime, description, repeatDays, reminderEnabled)
            TaskEntity newTask = new TaskEntity(
                    title,
                    startTimeStr,
                    endTimeStr,
                    selectedCategory,
                    "Pending",
                    selectedScheduledDate,
                    description,
                    repeatDaysStr,
                    reminderOn
            );

            DayTrackDatabase.databaseWriteExecutor.execute(() -> {
                long insertedId = taskDao.insertTask(newTask);
                newTask.setId((int) insertedId);
                ReminderScheduler.scheduleTaskReminder(this, newTask);
                runOnUiThread(() -> {
                    Toast.makeText(this, "Task saved!", Toast.LENGTH_SHORT).show();
                    // Return to Home / Schedule with result
                    setResult(RESULT_OK);
                    finish();
                });
            });
        });

        // 3-dot menu → placeholder
        binding.btnAddTaskMore.setOnClickListener(v ->
                Toast.makeText(this, "More options coming soon", Toast.LENGTH_SHORT).show()
        );
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        binding = null;
    }
}
