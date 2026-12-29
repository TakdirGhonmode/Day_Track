package com.example.daytrackfinal;

import android.content.Intent;
import android.graphics.Color;
import android.os.Bundle;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.view.WindowCompat;

import com.example.daytrackfinal.database.DateKeyUtil;
import com.example.daytrackfinal.database.DayTrackDatabase;
import com.example.daytrackfinal.database.TaskDao;
import com.example.daytrackfinal.database.TaskEntity;
import com.example.daytrackfinal.database.TaskOccurrenceEntity;
import com.example.daytrackfinal.databinding.ActivityHistoryBinding;
import com.example.daytrackfinal.ui.InsetsHelper;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * HistoryActivity.java — Screen 13: Task History
 * Filters tasks by selected date & status using per-day TaskOccurrence records.
 */
public class HistoryActivity extends AppCompatActivity {

    private ActivityHistoryBinding binding;
    private DayTrackDatabase db;
    private TaskDao taskDao;

    private final Calendar baseWeekCal = Calendar.getInstance();
    private final Calendar selectedDate = Calendar.getInstance();
    private String selectedFilter = "All";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        WindowCompat.setDecorFitsSystemWindows(getWindow(), false);

        binding = ActivityHistoryBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        InsetsHelper.applyMinTopPaddingInset(binding.layoutHistoryHeader);
        InsetsHelper.applyFooterInsets(binding.layoutHistFilters);

        db = DayTrackDatabase.getDatabase(this);
        taskDao = db.taskDao();

        binding.btnBack.setOnClickListener(v -> finish());
        setupMonthNav();
        buildDateStrip();
        setupFilters();
        loadHistory();
    }

    private void setupMonthNav() {
        updateDateLabels();
        binding.btnHistPrev.setOnClickListener(v -> {
            baseWeekCal.add(Calendar.WEEK_OF_YEAR, -1);
            selectedDate.setTime(baseWeekCal.getTime());
            updateDateLabels();
            buildDateStrip();
            loadHistory();
        });
        binding.btnHistNext.setOnClickListener(v -> {
            baseWeekCal.add(Calendar.WEEK_OF_YEAR, 1);
            selectedDate.setTime(baseWeekCal.getTime());
            updateDateLabels();
            buildDateStrip();
            loadHistory();
        });
    }

    private void updateDateLabels() {
        binding.tvHistMonth.setText(new SimpleDateFormat("MMMM yyyy", Locale.getDefault())
                .format(selectedDate.getTime()));
        binding.tvHistSelectedDate.setText(new SimpleDateFormat("EEE, MMM d, yyyy", Locale.getDefault())
                .format(selectedDate.getTime()));
    }

    private void buildDateStrip() {
        binding.layoutHistDates.removeAllViews();
        Calendar cal = (Calendar) baseWeekCal.clone();
        cal.add(Calendar.DAY_OF_YEAR, -3);
        String[] dayNames = {"Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat"};

        for (int i = 0; i < 7; i++) {
            final Calendar chipDate = (Calendar) cal.clone();
            boolean isSelected = DateKeyUtil.isSameDay(cal, selectedDate);

            LinearLayout chip = new LinearLayout(this);
            chip.setOrientation(LinearLayout.VERTICAL);
            chip.setGravity(Gravity.CENTER);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dpToPx(50), dpToPx(64));
            lp.setMarginEnd(dpToPx(6));
            chip.setLayoutParams(lp);
            chip.setBackgroundResource(isSelected
                    ? R.drawable.bg_date_chip_active : R.drawable.bg_date_chip_inactive);

            TextView tvDay = new TextView(this);
            tvDay.setText(dayNames[cal.get(Calendar.DAY_OF_WEEK) - 1]);
            tvDay.setTextSize(11);
            tvDay.setTextColor(Color.parseColor(isSelected ? "#101713" : "#A3B5A9"));
            tvDay.setGravity(Gravity.CENTER);

            TextView tvNum = new TextView(this);
            tvNum.setText(String.valueOf(cal.get(Calendar.DAY_OF_MONTH)));
            tvNum.setTextSize(15);
            tvNum.setTextColor(Color.parseColor(isSelected ? "#101713" : "#FFFFFF"));
            tvNum.setGravity(Gravity.CENTER);

            chip.addView(tvDay);
            chip.addView(tvNum);
            chip.setOnClickListener(v -> {
                selectedDate.setTime(chipDate.getTime());
                updateDateLabels();
                buildDateStrip();
                loadHistory();
            });

            binding.layoutHistDates.addView(chip);
            cal.add(Calendar.DAY_OF_YEAR, 1);
        }
    }

    private void setupFilters() {
        View.OnClickListener listener = v -> {
            if (v == binding.filterAll) selectedFilter = "All";
            else if (v == binding.filterCompleted) selectedFilter = "Completed";
            else if (v == binding.filterMissed) selectedFilter = "Missed";
            else if (v == binding.filterPending) selectedFilter = "Pending";
            updateFilterStyles();
            loadHistory();
        };

        binding.filterAll.setOnClickListener(listener);
        binding.filterCompleted.setOnClickListener(listener);
        binding.filterMissed.setOnClickListener(listener);
        binding.filterPending.setOnClickListener(listener);
    }

    private void updateFilterStyles() {
        styleFilter(binding.filterAll, "All".equals(selectedFilter));
        styleFilter(binding.filterCompleted, "Completed".equals(selectedFilter));
        styleFilter(binding.filterMissed, "Missed".equals(selectedFilter));
        styleFilter(binding.filterPending, "Pending".equals(selectedFilter));
    }

    private void styleFilter(TextView tv, boolean active) {
        tv.setBackgroundResource(active ? R.drawable.bg_chip_selected : R.drawable.bg_chip_unselected);
        tv.setTextColor(Color.parseColor(active ? "#101713" : "#A3B5A9"));
    }

    private void loadHistory() {
        final Calendar targetCal = (Calendar) selectedDate.clone();
        final String targetDateKey = DateKeyUtil.toDateKey(targetCal);
        DayTrackDatabase.databaseWriteExecutor.execute(() -> {
            List<TaskEntity> all = taskDao.getAllTasks();
            Map<String, TaskOccurrenceEntity> occMap = DateKeyUtil.mapOccurrences(
                    db.taskOccurrenceDao().getOccurrencesForDate(targetDateKey));

            List<TaskEntity> filtered = new ArrayList<>();
            Map<Integer, String> statusMap = new HashMap<>();

            int done = 0, missed = 0, pending = 0;
            if (all != null) {
                for (TaskEntity t : all) {
                    if (!DateKeyUtil.taskMatchesCalendar(t, targetCal)) {
                        continue;
                    }
                    String st = DateKeyUtil.getEffectiveStatus(t, targetDateKey, occMap);
                    statusMap.put(t.getId(), st);

                    if ("Completed".equalsIgnoreCase(st)) done++;
                    else if ("Missed".equalsIgnoreCase(st)) missed++;
                    else pending++;

                    if ("All".equals(selectedFilter) || selectedFilter.equalsIgnoreCase(st)) {
                        filtered.add(t);
                    }
                }
            }

            int total = done + missed + pending;
            int pct = total > 0 ? Math.round((done * 100f) / total) : 0;

            final int fDone = done, fMissed = missed, fPending = pending, fPct = pct;
            runOnUiThread(() -> {
                binding.tvHistDone.setText(String.valueOf(fDone));
                binding.tvHistMissed.setText(String.valueOf(fMissed));
                binding.tvHistPending.setText(String.valueOf(fPending));
                binding.tvHistPercent.setText(fPct + "%");
                binding.progressHistRing.setProgress(fPct);

                renderList(filtered, statusMap, targetDateKey);
            });
        });
    }

    private void renderList(List<TaskEntity> tasks, Map<Integer, String> statusMap, String targetDateKey) {
        binding.layoutHistoryList.removeAllViews();
        if (tasks.isEmpty()) {
            binding.tvHistEmpty.setVisibility(View.VISIBLE);
            return;
        }
        binding.tvHistEmpty.setVisibility(View.GONE);
        LayoutInflater inflater = LayoutInflater.from(this);

        for (TaskEntity task : tasks) {
            View row = inflater.inflate(R.layout.item_history_task, binding.layoutHistoryList, false);
            TextView tvTitle = row.findViewById(R.id.tv_hist_title);
            TextView tvTime = row.findViewById(R.id.tv_hist_time);
            TextView tvStatus = row.findViewById(R.id.tv_hist_status);
            View btnEdit = row.findViewById(R.id.btn_hist_edit);

            tvTitle.setText(task.getTitle());
            tvTime.setText(task.getTimeRange() + "  •  " + targetDateKey);

            String status = statusMap.getOrDefault(task.getId(), "Pending");
            tvStatus.setText(status);
            if ("Completed".equalsIgnoreCase(status)) {
                tvStatus.setBackgroundResource(R.drawable.bg_status_completed);
                tvStatus.setTextColor(Color.parseColor("#A7F3C4"));
            } else if ("Missed".equalsIgnoreCase(status)) {
                tvStatus.setBackgroundResource(R.drawable.bg_status_missed);
                tvStatus.setTextColor(Color.parseColor("#FFB4B4"));
            } else {
                tvStatus.setBackgroundResource(R.drawable.bg_status_pending);
                tvStatus.setTextColor(Color.parseColor("#FFD58A"));
            }

            row.setOnClickListener(v -> {
                Intent i = new Intent(this, TaskDetailsActivity.class);
                i.putExtra(TaskDetailsActivity.EXTRA_TASK_ID, task.getId());
                i.putExtra(TaskDetailsActivity.EXTRA_DATE_KEY, targetDateKey);
                startActivity(i);
            });

            btnEdit.setOnClickListener(v -> {
                Intent i = new Intent(this, EditTaskActivity.class);
                i.putExtra(EditTaskActivity.EXTRA_TASK_ID, task.getId());
                startActivity(i);
            });

            binding.layoutHistoryList.addView(row);
        }
    }

    private int dpToPx(int dp) {
        return Math.round(dp * getResources().getDisplayMetrics().density);
    }

    @Override
    protected void onResume() {
        super.onResume();
        loadHistory();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        binding = null;
    }
}
