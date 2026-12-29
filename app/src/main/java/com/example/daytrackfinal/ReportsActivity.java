package com.example.daytrackfinal;

import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.view.WindowCompat;

import com.example.daytrackfinal.database.DateKeyUtil;
import com.example.daytrackfinal.database.DayTrackDatabase;
import com.example.daytrackfinal.database.TaskDao;
import com.example.daytrackfinal.database.TaskEntity;
import com.example.daytrackfinal.database.TaskOccurrenceEntity;
import com.example.daytrackfinal.databinding.ActivityReportsBinding;
import com.example.daytrackfinal.ui.InsetsHelper;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * ReportsActivity.java — Screen 11: Weekly Reports
 * Filters tasks & per-day occurrences strictly across the selected 7-day window,
 * respecting Monday/Sunday week_start preference.
 */
public class ReportsActivity extends AppCompatActivity {

    private ActivityReportsBinding binding;
    private DayTrackDatabase db;
    private TaskDao taskDao;
    private int weekOffset = 0;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        WindowCompat.setDecorFitsSystemWindows(getWindow(), false);

        binding = ActivityReportsBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        InsetsHelper.applyMinTopPaddingInset(binding.layoutReportsHeader);
        InsetsHelper.applyFooterInsets(binding.bottomNavReports);

        db = DayTrackDatabase.getDatabase(this);
        taskDao = db.taskDao();

        setupWeekSwitcher();
        setupActions();
        setupBottomNav();
        loadReportData();
    }

    private Calendar getWeekStartCalendar() {
        SharedPreferences prefs = getSharedPreferences("reminder_prefs", MODE_PRIVATE);
        boolean sundayFirst = "Sunday".equalsIgnoreCase(prefs.getString("week_start", "Monday"));
        int firstDow = sundayFirst ? Calendar.SUNDAY : Calendar.MONDAY;

        Calendar cal = Calendar.getInstance();
        cal.setFirstDayOfWeek(firstDow);
        cal.add(Calendar.WEEK_OF_YEAR, weekOffset);
        cal.set(Calendar.DAY_OF_WEEK, firstDow);
        cal.set(Calendar.HOUR_OF_DAY, 0);
        cal.set(Calendar.MINUTE, 0);
        cal.set(Calendar.SECOND, 0);
        cal.set(Calendar.MILLISECOND, 0);
        return cal;
    }

    private void setupWeekSwitcher() {
        updateWeekLabel();
        binding.btnPrevWeek.setOnClickListener(v -> {
            weekOffset--;
            updateWeekLabel();
            loadReportData();
        });
        binding.btnNextWeek.setOnClickListener(v -> {
            weekOffset++;
            updateWeekLabel();
            loadReportData();
        });
    }

    private void updateWeekLabel() {
        Calendar start = getWeekStartCalendar();
        Calendar end = (Calendar) start.clone();
        end.add(Calendar.DAY_OF_YEAR, 6);

        SimpleDateFormat fmt = new SimpleDateFormat("MMM d", Locale.getDefault());
        binding.tvWeekRange.setText(fmt.format(start.getTime()) + " - " + fmt.format(end.getTime()));
    }

    private void setupActions() {
        binding.btnViewHistory.setOnClickListener(v ->
                startActivity(new Intent(this, HistoryActivity.class)));
    }

    private void loadReportData() {
        final Calendar weekStart = getWeekStartCalendar();
        DayTrackDatabase.databaseWriteExecutor.execute(() -> {
            List<TaskEntity> allTasks = taskDao.getAllTasks();
            Map<String, TaskOccurrenceEntity> occMap = DateKeyUtil.mapOccurrences(
                    db.taskOccurrenceDao().getAllOccurrences());

            int total = 0;
            int completed = 0;
            int missed = 0;
            int pending = 0;

            Map<String, Integer> categoryCounts = new HashMap<>();
            int[] dayTotal = new int[7];
            int[] dayDone = new int[7];
            String[] dayLabels = new String[7];

            Calendar today = Calendar.getInstance();
            int todayIdx = -1;
            String[] shortNames = {"Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat"};

            Calendar dayCursor = (Calendar) weekStart.clone();
            for (int i = 0; i < 7; i++) {
                dayLabels[i] = shortNames[dayCursor.get(Calendar.DAY_OF_WEEK) - 1];
                if (DateKeyUtil.isSameDay(dayCursor, today)) {
                    todayIdx = i;
                }
                String dayKey = DateKeyUtil.toDateKey(dayCursor);

                if (allTasks != null) {
                    for (TaskEntity t : allTasks) {
                        if (DateKeyUtil.taskMatchesCalendar(t, dayCursor)) {
                            total++;
                            dayTotal[i]++;
                            String effStatus = DateKeyUtil.getEffectiveStatus(t, dayKey, occMap);
                            if ("Completed".equalsIgnoreCase(effStatus)) {
                                completed++;
                                dayDone[i]++;
                            } else if ("Missed".equalsIgnoreCase(effStatus)) {
                                missed++;
                            } else {
                                pending++;
                            }

                            String cat = !TextUtils.isEmpty(t.getCategory()) ? t.getCategory() : "Other";
                            categoryCounts.put(cat, categoryCounts.getOrDefault(cat, 0) + 1);
                        }
                    }
                }
                dayCursor.add(Calendar.DAY_OF_YEAR, 1);
            }

            int percent = total > 0 ? Math.round((completed * 100f) / total) : 0;

            String topCat = null;
            int topCount = 0;
            for (Map.Entry<String, Integer> entry : categoryCounts.entrySet()) {
                if (entry.getValue() > topCount) {
                    topCount = entry.getValue();
                    topCat = entry.getKey();
                }
            }

            final int fComp = completed;
            final int fMissed = missed;
            final int fPending = pending;
            final int fTotal = total;
            final int fPercent = percent;
            final int fTodayIdx = todayIdx;
            final String fTopCat = topCat;
            final int fTopCount = topCount;

            runOnUiThread(() -> {
                binding.tvWeeklyPercent.setText(fPercent + "%");
                binding.progressWeekly.setProgress(fPercent);
                binding.tvWeeklyRatio.setText(fComp + " Completed / " + fTotal + " Total Tasks");
                binding.tvReportCompleted.setText(String.valueOf(fComp));
                binding.tvReportMissed.setText(String.valueOf(fMissed));
                binding.tvReportPending.setText(String.valueOf(fPending));

                renderBarChart(dayLabels, dayTotal, dayDone, fTodayIdx);

                if (fTotal == 0) {
                    binding.tvInsightTopCat.setText("No tasks scheduled in this week");
                    binding.tvInsightFocus.setText("Add tasks or switch week to inspect trends");
                } else {
                    binding.tvInsightTopCat.setText(fTopCat + " (" + fTopCount + " occurrence" + (fTopCount > 1 ? "s" : "") + ")");
                    if (fPending > 0 || fMissed > 0) {
                        binding.tvInsightFocus.setText(fPending + " pending & " + fMissed + " missed tasks in this week");
                    } else {
                        binding.tvInsightFocus.setText("Great job — zero pending or missed tasks!");
                    }
                }
            });
        });
    }

    private void renderBarChart(String[] dayKeys, int[] dayTotal, int[] dayDone, int todayIdx) {
        binding.layoutBarChart.removeAllViews();
        int maxBarPx = dpToPx(88);

        for (int i = 0; i < 7; i++) {
            int pct = dayTotal[i] > 0 ? Math.round((dayDone[i] * 100f) / dayTotal[i]) : 0;

            LinearLayout col = new LinearLayout(this);
            col.setOrientation(LinearLayout.VERTICAL);
            col.setGravity(Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
            col.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f));

            TextView tvPct = new TextView(this);
            tvPct.setText(pct + "%");
            tvPct.setTextColor(Color.parseColor(i == todayIdx ? "#4ADE80" : "#A3B5A9"));
            tvPct.setTextSize(10);
            tvPct.setGravity(Gravity.CENTER);
            col.addView(tvPct);

            View bar = new View(this);
            int barHeight = Math.max(dpToPx(8), Math.round((pct / 100f) * maxBarPx));
            LinearLayout.LayoutParams barLp = new LinearLayout.LayoutParams(dpToPx(24), barHeight);
            barLp.topMargin = dpToPx(6);
            barLp.bottomMargin = dpToPx(8);
            bar.setLayoutParams(barLp);
            if (pct > 0) {
                bar.setBackgroundResource(R.drawable.bg_bar_chart_green);
            } else {
                bar.setBackgroundColor(Color.parseColor("#2A3A31"));
            }
            col.addView(bar);

            TextView tvDay = new TextView(this);
            tvDay.setText(dayKeys[i]);
            tvDay.setTextColor(Color.parseColor(i == todayIdx ? "#FFFFFF" : "#A3B5A9"));
            tvDay.setTextSize(11);
            tvDay.setGravity(Gravity.CENTER);
            col.addView(tvDay);

            binding.layoutBarChart.addView(col);
        }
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
        binding.navTabReports.setOnClickListener(v -> { /* already here */ });
        binding.navTabSettings.setOnClickListener(v -> {
            startActivity(new Intent(this, SettingsActivity.class));
            finish();
        });
    }

    private int dpToPx(int dp) {
        return Math.round(dp * getResources().getDisplayMetrics().density);
    }

    @Override
    protected void onResume() {
        super.onResume();
        updateWeekLabel();
        loadReportData();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        binding = null;
    }
}
