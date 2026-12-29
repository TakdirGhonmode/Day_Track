package com.example.daytrackfinal;

import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.PopupMenu;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.res.ResourcesCompat;
import androidx.core.view.WindowCompat;

import com.example.daytrackfinal.database.DateKeyUtil;
import com.example.daytrackfinal.database.DayTrackDatabase;
import com.example.daytrackfinal.database.TaskDao;
import com.example.daytrackfinal.database.TaskEntity;
import com.example.daytrackfinal.database.TaskOccurrenceEntity;
import com.example.daytrackfinal.databinding.ActivityScheduleBinding;
import com.example.daytrackfinal.notifications.ReminderScheduler;
import com.example.daytrackfinal.ui.InsetsHelper;
import com.example.daytrackfinal.ui.TaskCompletionHelper;
import com.google.android.material.snackbar.Snackbar;

import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * ScheduleActivity.java - Premium Daily Timeline
 * Builds timeline rows programmatically inside layout_timeline_container (ScrollView).
 * Each hour slot: time label (left) | vertical line + dot | task card (right).
 * "Now" indicator for today. Month navigation arrows. 7-day date strip.
 */
public class ScheduleActivity extends AppCompatActivity {

    private ActivityScheduleBinding binding;
    private DayTrackDatabase db;
    private TaskDao taskDao;

    // The base calendar for the visible week
    private Calendar baseWeekCal = Calendar.getInstance();
    // The selected date (full date for loading tasks)
    private Calendar selectedDate = Calendar.getInstance();

    private static final int TIMELINE_START_HOUR = 6;   // 6 AM
    private static final int TIMELINE_END_HOUR = 23;     // 11 PM
    private static final int HOUR_HEIGHT_DP = 80;        // Height per hour slot in dp

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        WindowCompat.setDecorFitsSystemWindows(getWindow(), false);

        binding = ActivityScheduleBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        InsetsHelper.applyMinTopPaddingInset(binding.layoutScheduleHeader);
        InsetsHelper.applyFooterInsets(binding.bottomNavSchedule);

        db = DayTrackDatabase.getDatabase(this);
        taskDao = db.taskDao();

        setupMonthNav();
        buildDateStrip();
        setupBottomNav();
        setupFab();
        loadTasksForSelectedDay();
    }

    // ===== MONTH NAVIGATION =====
    private void setupMonthNav() {
        updateMonthLabel();

        binding.btnScheduleMenu.setOnClickListener(v -> {
            PopupMenu popup = new PopupMenu(this, v);
            popup.getMenu().add(0, 1, 0, "Jump to Today");
            popup.getMenu().add(0, 2, 1, "Add New Task");
            popup.getMenu().add(0, 3, 2, "View History");
            popup.setOnMenuItemClickListener(item -> {
                if (item.getItemId() == 1) {
                    baseWeekCal = Calendar.getInstance();
                    selectedDate = Calendar.getInstance();
                    updateMonthLabel();
                    buildDateStrip();
                    loadTasksForSelectedDay();
                    return true;
                } else if (item.getItemId() == 2) {
                    startActivityForResult(new Intent(this, AddTaskActivity.class), 1001);
                    return true;
                } else if (item.getItemId() == 3) {
                    startActivity(new Intent(this, HistoryActivity.class));
                    return true;
                }
                return false;
            });
            popup.show();
        });

        binding.btnPrevMonth.setOnClickListener(v -> {
            baseWeekCal.add(Calendar.WEEK_OF_YEAR, -1);
            selectedDate.setTime(baseWeekCal.getTime());
            updateMonthLabel();
            buildDateStrip();
            loadTasksForSelectedDay();
        });

        binding.btnNextMonth.setOnClickListener(v -> {
            baseWeekCal.add(Calendar.WEEK_OF_YEAR, 1);
            selectedDate.setTime(baseWeekCal.getTime());
            updateMonthLabel();
            buildDateStrip();
            loadTasksForSelectedDay();
        });
    }

    private void updateMonthLabel() {
        SimpleDateFormat fmt = new SimpleDateFormat("MMMM yyyy", Locale.getDefault());
        binding.tvScheduleMonth.setText(fmt.format(selectedDate.getTime()));
    }

    // ===== DATE STRIP (7 days) =====
    private void buildDateStrip() {
        binding.layoutDateStrip.removeAllViews();
        Calendar cal = (Calendar) baseWeekCal.clone();
        cal.add(Calendar.DAY_OF_YEAR, -3); // 3 days before base so base is in center

        String[] dayNames = {"Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat"};
        Calendar today = Calendar.getInstance();

        for (int i = 0; i < 7; i++) {
            final Calendar chipDate = (Calendar) cal.clone();
            int dayOfWeek = cal.get(Calendar.DAY_OF_WEEK) - 1; // 0=Sun
            int dayOfMonth = cal.get(Calendar.DAY_OF_MONTH);
            String dayName = dayNames[dayOfWeek];

            boolean isSelected = isSameDay(cal, selectedDate);
            boolean isToday = isSameDay(cal, today);

            LinearLayout chip = new LinearLayout(this);
            chip.setOrientation(LinearLayout.VERTICAL);
            chip.setGravity(Gravity.CENTER);

            LinearLayout.LayoutParams chipParams = new LinearLayout.LayoutParams(
                    dpToPx(54), dpToPx(68));
            chipParams.setMarginEnd(dpToPx(8));
            chip.setLayoutParams(chipParams);
            chip.setPadding(0, dpToPx(8), 0, dpToPx(8));

            TextView tvDayName = new TextView(this);
            tvDayName.setText(dayName);
            tvDayName.setTextSize(11);
            tvDayName.setGravity(Gravity.CENTER);
            setFont(tvDayName, R.font.inter_regular);

            TextView tvDayNum = new TextView(this);
            tvDayNum.setText(String.valueOf(dayOfMonth));
            tvDayNum.setTextSize(16);
            tvDayNum.setGravity(Gravity.CENTER);
            setFont(tvDayNum, R.font.inter_bold);

            chip.addView(tvDayName);
            chip.addView(tvDayNum);

            if (isSelected) {
                chip.setBackgroundResource(R.drawable.bg_date_chip_active);
                tvDayName.setTextColor(Color.parseColor("#101713"));
                tvDayNum.setTextColor(Color.parseColor("#101713"));
            } else {
                chip.setBackgroundResource(R.drawable.bg_date_chip_inactive);
                tvDayName.setTextColor(Color.parseColor("#A3B5A9"));
                tvDayNum.setTextColor(isToday ? Color.parseColor("#4ADE80") : Color.WHITE);
            }

            chip.setClickable(true);
            chip.setFocusable(true);
            chip.setOnClickListener(v -> {
                selectedDate.setTime(chipDate.getTime());
                updateMonthLabel();
                buildDateStrip();
                loadTasksForSelectedDay();
            });

            binding.layoutDateStrip.addView(chip);
            cal.add(Calendar.DAY_OF_YEAR, 1);
        }

        // Auto-scroll to center the selected chip
        binding.scrollDateStrip.post(() ->
                binding.scrollDateStrip.scrollTo(
                        Math.max(0, dpToPx(54 + 8) * 3 - binding.scrollDateStrip.getWidth() / 2 + dpToPx(27)),
                        0));
    }

    // ===== LOAD TASKS & BUILD TIMELINE =====
    public void loadTasksForSelectedDay() {
        final Calendar targetCal = (Calendar) selectedDate.clone();
        final String targetDateKey = DateKeyUtil.toDateKey(targetCal);
        DayTrackDatabase.databaseWriteExecutor.execute(() -> {
            List<TaskEntity> allTasks = taskDao.getAllTasks();
            Map<String, TaskOccurrenceEntity> occMap = DateKeyUtil.mapOccurrences(
                    db.taskOccurrenceDao().getOccurrencesForDate(targetDateKey));
            List<TaskEntity> matching = new ArrayList<>();

            if (allTasks != null) {
                for (TaskEntity task : allTasks) {
                    if (DateKeyUtil.taskMatchesCalendar(task, targetCal)) {
                        matching.add(task);
                    }
                }
                Collections.sort(matching, (a, b) -> {
                    int minA = parseTimeToMinutes(a.getTime());
                    int minB = parseTimeToMinutes(b.getTime());
                    return Integer.compare(minA, minB);
                });
            }

            final List<TaskEntity> tasks = matching;

            runOnUiThread(() -> {
                if (tasks.isEmpty()) {
                    binding.scrollTimeline.setVisibility(View.GONE);
                    binding.layoutScheduleEmpty.setVisibility(View.VISIBLE);
                } else {
                    binding.layoutScheduleEmpty.setVisibility(View.GONE);
                    binding.scrollTimeline.setVisibility(View.VISIBLE);
                    buildTimeline(tasks, targetDateKey, occMap);
                }
            });
        });
    }

    /**
     * Builds the vertical timeline programmatically.
     * Dynamically expands before 6 AM if any task starts earlier, and handles
     * stacked/multiple tasks per hour without clipping.
     */
    private void buildTimeline(List<TaskEntity> tasks, String targetDateKey,
                               Map<String, TaskOccurrenceEntity> occMap) {
        binding.layoutTimelineContainer.removeAllViews();

        boolean isToday = isSameDay(selectedDate, Calendar.getInstance());
        int nowMinutes = -1;
        if (isToday) {
            Calendar now = Calendar.getInstance();
            nowMinutes = now.get(Calendar.HOUR_OF_DAY) * 60 + now.get(Calendar.MINUTE);
        }

        int startHour = TIMELINE_START_HOUR;
        for (TaskEntity task : tasks) {
            int taskHour = parseTimeToMinutes(task.getTime()) / 60;
            if (taskHour < startHour) {
                startHour = taskHour;
            }
        }

        boolean nowIndicatorAdded = false;

        for (int hour = startHour; hour <= TIMELINE_END_HOUR; hour++) {
            int hourStartMinutes = hour * 60;
            int nextHourMinutes = (hour + 1) * 60;

            List<TaskEntity> hourTasks = new ArrayList<>();
            for (TaskEntity task : tasks) {
                int taskMinutes = parseTimeToMinutes(task.getTime());
                if (taskMinutes >= hourStartMinutes && taskMinutes < nextHourMinutes) {
                    hourTasks.add(task);
                }
            }

            if (isToday && !nowIndicatorAdded && nowMinutes >= hourStartMinutes && nowMinutes < nextHourMinutes) {
                View nowView = createNowIndicator();
                binding.layoutTimelineContainer.addView(nowView);
                nowIndicatorAdded = true;
            }

            View hourRow = createHourRow(hour, hourTasks, targetDateKey, occMap);
            binding.layoutTimelineContainer.addView(hourRow);
        }

        if (isToday && !nowIndicatorAdded && nowMinutes < startHour * 60) {
            View nowView = createNowIndicator();
            binding.layoutTimelineContainer.addView(nowView, 0);
        }
    }

    /**
     * Creates a single hour row that expands cleanly if multiple tasks share the same hour.
     */
    private View createHourRow(int hour, List<TaskEntity> hourTasks, String targetDateKey,
                               Map<String, TaskOccurrenceEntity> occMap) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        row.setMinimumHeight(dpToPx(HOUR_HEIGHT_DP));
        row.setGravity(Gravity.TOP);
        row.setPadding(dpToPx(16), 0, dpToPx(16), 0);

        // --- Time label (left, 70dp) ---
        TextView tvTime = new TextView(this);
        String amPm = hour < 12 ? "AM" : "PM";
        int displayHour = hour % 12;
        if (displayHour == 0) displayHour = 12;
        tvTime.setText(displayHour + ":00 " + amPm);
        tvTime.setTextColor(Color.parseColor("#6B7B73"));
        tvTime.setTextSize(12);
        setFont(tvTime, R.font.inter_regular);
        LinearLayout.LayoutParams timeParams = new LinearLayout.LayoutParams(dpToPx(70), ViewGroup.LayoutParams.WRAP_CONTENT);
        tvTime.setLayoutParams(timeParams);
        row.addView(tvTime);

        // --- Timeline column (vertical line + dot) ---
        FrameLayout timelineCol = new FrameLayout(this);
        LinearLayout.LayoutParams colParams = new LinearLayout.LayoutParams(dpToPx(24), ViewGroup.LayoutParams.MATCH_PARENT);
        timelineCol.setLayoutParams(colParams);

        // Vertical line
        View line = new View(this);
        FrameLayout.LayoutParams lineParams = new FrameLayout.LayoutParams(dpToPx(2), ViewGroup.LayoutParams.MATCH_PARENT);
        lineParams.gravity = Gravity.CENTER_HORIZONTAL;
        line.setLayoutParams(lineParams);
        line.setBackgroundColor(Color.parseColor("#2A3D33"));
        timelineCol.addView(line);

        // Dot at top
        View dot = new View(this);
        int dotSize = dpToPx(8);
        FrameLayout.LayoutParams dotParams = new FrameLayout.LayoutParams(dotSize, dotSize);
        dotParams.gravity = Gravity.CENTER_HORIZONTAL | Gravity.TOP;
        dotParams.topMargin = dpToPx(4);
        dot.setLayoutParams(dotParams);

        if (!hourTasks.isEmpty()) {
            String status = DateKeyUtil.getEffectiveStatus(hourTasks.get(0), targetDateKey, occMap);
            if ("Completed".equals(status)) {
                dot.setBackgroundResource(R.drawable.bg_timeline_dot_active);
            } else if ("Missed".equals(status)) {
                dot.setBackground(createCircleDrawable(Color.parseColor("#EF4444")));
            } else {
                dot.setBackground(createCircleDrawable(Color.parseColor("#F5A623")));
            }
        } else {
            dot.setBackground(createCircleDrawable(Color.parseColor("#2A3D33")));
        }
        timelineCol.addView(dot);
        row.addView(timelineCol);

        // --- Task card area (right, fill remaining) ---
        if (!hourTasks.isEmpty()) {
            LinearLayout taskArea = new LinearLayout(this);
            taskArea.setOrientation(LinearLayout.VERTICAL);
            LinearLayout.LayoutParams taskAreaParams = new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            taskAreaParams.leftMargin = dpToPx(8);
            taskArea.setLayoutParams(taskAreaParams);

            for (TaskEntity task : hourTasks) {
                String effectiveStatus = DateKeyUtil.getEffectiveStatus(task, targetDateKey, occMap);
                View card = createTaskCard(task, effectiveStatus, targetDateKey);
                taskArea.addView(card);
            }
            row.addView(taskArea);
        } else {
            View spacer = new View(this);
            LinearLayout.LayoutParams spacerParams = new LinearLayout.LayoutParams(0, 1, 1f);
            spacer.setLayoutParams(spacerParams);
            row.addView(spacer);
        }

        return row;
    }

    /**
     * Creates a premium task card matching the reference design.
     * Left accent bar + category icon + title + time range + status badge.
     */
    private View createTaskCard(TaskEntity task, String effectiveStatus, String targetDateKey) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams cardLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        cardLp.bottomMargin = dpToPx(6);
        card.setLayoutParams(cardLp);

        int cardBg;
        int accentColor;
        switch (effectiveStatus) {
            case "Completed":
                cardBg = R.drawable.bg_schedule_card_completed;
                accentColor = Color.parseColor("#4ADE80");
                break;
            case "Missed":
                cardBg = R.drawable.bg_schedule_card_missed;
                accentColor = Color.parseColor("#EF4444");
                break;
            default:
                cardBg = R.drawable.bg_schedule_card_pending;
                accentColor = Color.parseColor("#F5A623");
                break;
        }
        card.setBackgroundResource(cardBg);

        // Left accent bar (4dp)
        View accentBar = new View(this);
        LinearLayout.LayoutParams barLp = new LinearLayout.LayoutParams(dpToPx(4), ViewGroup.LayoutParams.MATCH_PARENT);
        accentBar.setLayoutParams(barLp);
        accentBar.setBackgroundColor(accentColor);
        card.addView(accentBar);

        // Content area
        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams contentLp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        content.setLayoutParams(contentLp);
        content.setPadding(dpToPx(12), dpToPx(10), dpToPx(12), dpToPx(10));

        // Row 1: Category icon + title
        LinearLayout row1 = new LinearLayout(this);
        row1.setOrientation(LinearLayout.HORIZONTAL);
        row1.setGravity(Gravity.CENTER_VERTICAL);

        FrameLayout catFrame = new FrameLayout(this);
        LinearLayout.LayoutParams catFrameLp = new LinearLayout.LayoutParams(dpToPx(30), dpToPx(30));
        catFrame.setLayoutParams(catFrameLp);
        applyCategoryBackground(catFrame, task.getCategory());

        ImageView catIcon = new ImageView(this);
        FrameLayout.LayoutParams catIconLp = new FrameLayout.LayoutParams(dpToPx(16), dpToPx(16));
        catIconLp.gravity = Gravity.CENTER;
        catIcon.setLayoutParams(catIconLp);
        applyCategoryIcon(catIcon, task.getCategory());
        catFrame.addView(catIcon);
        row1.addView(catFrame);

        TextView tvTitle = new TextView(this);
        LinearLayout.LayoutParams titleLp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        titleLp.leftMargin = dpToPx(8);
        tvTitle.setLayoutParams(titleLp);
        tvTitle.setText(task.getTitle());
        tvTitle.setTextColor(Color.WHITE);
        tvTitle.setTextSize(14);
        tvTitle.setMaxLines(1);
        setFont(tvTitle, R.font.inter_semibold);
        row1.addView(tvTitle);

        content.addView(row1);

        // Row 2: Time range (with clock icon)
        LinearLayout row2 = new LinearLayout(this);
        row2.setOrientation(LinearLayout.HORIZONTAL);
        row2.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams row2Lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        row2Lp.topMargin = dpToPx(5);
        row2Lp.leftMargin = dpToPx(38);
        row2.setLayoutParams(row2Lp);

        ImageView clockIcon = new ImageView(this);
        clockIcon.setLayoutParams(new LinearLayout.LayoutParams(dpToPx(12), dpToPx(12)));
        clockIcon.setImageResource(R.drawable.ic_time_clock);
        row2.addView(clockIcon);

        TextView tvTimeRange = new TextView(this);
        LinearLayout.LayoutParams trLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        trLp.leftMargin = dpToPx(5);
        tvTimeRange.setLayoutParams(trLp);
        tvTimeRange.setText(task.getTimeRange());
        tvTimeRange.setTextColor(Color.parseColor("#A3B5A9"));
        tvTimeRange.setTextSize(11);
        setFont(tvTimeRange, R.font.inter_regular);
        row2.addView(tvTimeRange);

        content.addView(row2);

        // Row 3: Status badge
        LinearLayout row3 = new LinearLayout(this);
        row3.setOrientation(LinearLayout.HORIZONTAL);
        row3.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams row3Lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        row3Lp.topMargin = dpToPx(5);
        row3Lp.leftMargin = dpToPx(38);
        row3.setLayoutParams(row3Lp);

        ImageView statusIcon = new ImageView(this);
        statusIcon.setLayoutParams(new LinearLayout.LayoutParams(dpToPx(13), dpToPx(13)));

        TextView tvStatus = new TextView(this);
        LinearLayout.LayoutParams stLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        stLp.leftMargin = dpToPx(4);
        tvStatus.setLayoutParams(stLp);
        tvStatus.setTextSize(11);
        setFont(tvStatus, R.font.inter_medium);

        switch (effectiveStatus) {
            case "Completed":
                statusIcon.setImageResource(R.drawable.ic_status_done_circle);
                tvStatus.setText("Completed");
                tvStatus.setTextColor(Color.parseColor("#4ADE80"));
                break;
            case "Missed":
                statusIcon.setImageResource(R.drawable.ic_status_missed_circle);
                tvStatus.setText("Missed");
                tvStatus.setTextColor(Color.parseColor("#EF4444"));
                break;
            default:
                statusIcon.setImageResource(R.drawable.ic_status_pending_circle);
                tvStatus.setText("Pending");
                tvStatus.setTextColor(Color.parseColor("#F5A623"));
                break;
        }

        row3.addView(statusIcon);
        row3.addView(tvStatus);
        content.addView(row3);

        card.addView(content);

        // Tap card -> Task Details for this date
        card.setClickable(true);
        card.setFocusable(true);
        card.setOnClickListener(v -> openTaskDetails(task, targetDateKey));

        // Long press for popup menu (edit / status change / delete)
        card.setOnLongClickListener(v -> {
            showTaskPopup(v, task, targetDateKey);
            return true;
        });

        return card;
    }

    /**
     * Creates the "Now" red indicator line.
     */
    private View createNowIndicator() {
        LinearLayout nowRow = new LinearLayout(this);
        nowRow.setOrientation(LinearLayout.HORIZONTAL);
        nowRow.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams rowLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dpToPx(20));
        nowRow.setLayoutParams(rowLp);
        nowRow.setPadding(dpToPx(16), 0, dpToPx(16), 0);

        // "Now" label
        TextView tvNow = new TextView(this);
        LinearLayout.LayoutParams nowLp = new LinearLayout.LayoutParams(dpToPx(70), ViewGroup.LayoutParams.WRAP_CONTENT);
        tvNow.setLayoutParams(nowLp);
        tvNow.setText("Now");
        tvNow.setTextColor(Color.parseColor("#EF4444"));
        tvNow.setTextSize(11);
        setFont(tvNow, R.font.inter_semibold);

        // Red dot
        View redDot = new View(this);
        int dotSize = dpToPx(10);
        LinearLayout.LayoutParams dotLp = new LinearLayout.LayoutParams(dotSize, dotSize);
        redDot.setLayoutParams(dotLp);
        redDot.setBackground(createCircleDrawable(Color.parseColor("#EF4444")));

        // Red line
        View redLine = new View(this);
        LinearLayout.LayoutParams lineLp = new LinearLayout.LayoutParams(0, dpToPx(2), 1f);
        redLine.setLayoutParams(lineLp);
        redLine.setBackgroundColor(Color.parseColor("#EF4444"));

        nowRow.addView(tvNow);
        nowRow.addView(redDot);
        nowRow.addView(redLine);

        return nowRow;
    }

    // ===== POPUP MENU =====
    private void openTaskDetails(TaskEntity task, String dateKey) {
        Intent intent = new Intent(this, TaskDetailsActivity.class);
        intent.putExtra(TaskDetailsActivity.EXTRA_TASK_ID, task.getId());
        intent.putExtra(TaskDetailsActivity.EXTRA_DATE_KEY, dateKey);
        startActivityForResult(intent, 1002);
    }

    private void openEditTask(TaskEntity task) {
        Intent intent = new Intent(this, EditTaskActivity.class);
        intent.putExtra(EditTaskActivity.EXTRA_TASK_ID, task.getId());
        startActivityForResult(intent, 1002);
    }

    private void showTaskPopup(View anchor, TaskEntity task, String dateKey) {
        PopupMenu popup = new PopupMenu(this, anchor);
        popup.getMenu().add(0, 6, 0, "View Details");
        popup.getMenu().add(0, 5, 1, "Edit Task");
        popup.getMenu().add(0, 1, 2, "Mark Complete");
        popup.getMenu().add(0, 2, 3, "Mark Pending");
        popup.getMenu().add(0, 3, 4, "Mark Missed");
        popup.getMenu().add(0, 4, 5, "Delete Task");
        popup.setOnMenuItemClickListener(item -> {
            switch (item.getItemId()) {
                case 6: openTaskDetails(task, dateKey); return true;
                case 5: openEditTask(task); return true;
                case 1:
                    TaskCompletionHelper.showCompletionSheet(this, task, dateKey, taskDao, (u, st) -> {
                        if (!DateKeyUtil.isRecurring(u)) {
                            ReminderScheduler.cancelTaskReminder(this, u.getId());
                        } else {
                            DayTrackDatabase.databaseWriteExecutor.execute(() ->
                                    ReminderScheduler.scheduleTaskReminder(this, u));
                        }
                        loadTasksForSelectedDay();
                    });
                    return true;
                case 2: updateTaskStatus(task, dateKey, "Pending"); return true;
                case 3: updateTaskStatus(task, dateKey, "Missed"); return true;
                case 4: deleteTask(task); return true;
            }
            return false;
        });
        popup.show();
    }

    private void updateTaskStatus(TaskEntity task, String dateKey, String newStatus) {
        DayTrackDatabase.databaseWriteExecutor.execute(() -> {
            db.taskOccurrenceDao().upsertOccurrence(
                    new TaskOccurrenceEntity(task.getId(), dateKey, newStatus, ""));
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
            loadTasksForSelectedDay();
        });
    }

    private void deleteTask(TaskEntity task) {
        TaskCompletionHelper.showDeleteBottomSheet(this, task, () -> {
            DayTrackDatabase.databaseWriteExecutor.execute(() -> {
                ReminderScheduler.cancelTaskReminder(this, task.getId());
                db.taskOccurrenceDao().deleteForTask(task.getId());
                taskDao.deleteTask(task);
                loadTasksForSelectedDay();
            });
            Snackbar.make(binding.getRoot(), "Task deleted.", Snackbar.LENGTH_SHORT).show();
        });
    }

    // ===== CATEGORY HELPERS =====
    private void applyCategoryBackground(FrameLayout frame, String category) {
        switch (category != null ? category : "") {
            case "Study":  frame.setBackgroundResource(R.drawable.bg_cat_study); break;
            case "Work":   frame.setBackgroundResource(R.drawable.bg_cat_work); break;
            case "Health": frame.setBackgroundResource(R.drawable.bg_cat_health); break;
            case "Personal": frame.setBackgroundResource(R.drawable.bg_cat_personal); break;
            default:       frame.setBackgroundResource(R.drawable.bg_cat_code); break;
        }
    }

    private void applyCategoryIcon(ImageView iv, String category) {
        switch (category != null ? category : "") {
            case "Study":  iv.setImageResource(R.drawable.ic_cat_study); break;
            case "Work":   iv.setImageResource(R.drawable.ic_cat_work); break;
            case "Health": iv.setImageResource(R.drawable.ic_cat_health); break;
            case "Personal": iv.setImageResource(R.drawable.ic_cat_personal); break;
            default:       iv.setImageResource(R.drawable.ic_cat_code); break;
        }
    }

    // ===== BOTTOM NAVIGATION =====
    private void setupBottomNav() {
        binding.navTabHome.setOnClickListener(v -> {
            Intent intent = new Intent(this, MainActivity.class);
            intent.setFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
            startActivity(intent);
            if (android.os.Build.VERSION.SDK_INT >= 34) {
                overrideActivityTransition(OVERRIDE_TRANSITION_CLOSE, android.R.anim.fade_in, android.R.anim.fade_out);
            } else {
                //noinspection deprecation
                overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out);
            }
        });

        binding.navTabSchedule.setOnClickListener(v -> { /* already here */ });

        binding.navTabReports.setOnClickListener(v -> {
            startActivity(new Intent(this, ReportsActivity.class));
            finish();
        });

        binding.navTabSettings.setOnClickListener(v -> {
            startActivity(new Intent(this, SettingsActivity.class));
            finish();
        });
    }

    // ===== FAB =====
    private void setupFab() {
        binding.fabScheduleAdd.setOnClickListener(v -> {
            Intent intent = new Intent(this, AddTaskActivity.class);
            startActivityForResult(intent, 1001);
        });
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, android.content.Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if ((requestCode == 1001 || requestCode == 1002) && resultCode == RESULT_OK) {
            loadTasksForSelectedDay();
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        loadTasksForSelectedDay();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        binding = null;
    }

    // ===== UTILITY METHODS =====

    /** Parse "10:00 AM" or "2:30 PM" to total minutes from midnight */
    private int parseTimeToMinutes(String timeStr) {
        if (timeStr == null || timeStr.isEmpty()) return 0;
        try {
            SimpleDateFormat sdf = new SimpleDateFormat("h:mm a", Locale.US);
            Date d = sdf.parse(timeStr);
            if (d != null) {
                Calendar c = Calendar.getInstance();
                c.setTime(d);
                return c.get(Calendar.HOUR_OF_DAY) * 60 + c.get(Calendar.MINUTE);
            }
        } catch (ParseException e) {
            // ignore
        }
        return 0;
    }

    private boolean isSameDay(Calendar a, Calendar b) {
        return a.get(Calendar.YEAR) == b.get(Calendar.YEAR)
                && a.get(Calendar.DAY_OF_YEAR) == b.get(Calendar.DAY_OF_YEAR);
    }

    private android.graphics.drawable.GradientDrawable createCircleDrawable(int color) {
        android.graphics.drawable.GradientDrawable gd = new android.graphics.drawable.GradientDrawable();
        gd.setShape(android.graphics.drawable.GradientDrawable.OVAL);
        gd.setColor(color);
        return gd;
    }

    private void setFont(TextView tv, int fontRes) {
        try {
            Typeface tf = ResourcesCompat.getFont(this, fontRes);
            if (tf != null) tv.setTypeface(tf);
        } catch (Exception e) {
            // fallback to default
        }
    }

    private int dpToPx(int dp) {
        float density = getResources().getDisplayMetrics().density;
        return Math.round(dp * density);
    }
}
