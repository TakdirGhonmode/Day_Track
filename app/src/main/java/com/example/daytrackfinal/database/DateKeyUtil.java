package com.example.daytrackfinal.database;

import android.text.TextUtils;

import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Utility for date-key formatting (yyyy-MM-dd), task date matching,
 * and resolving effective per-day task status for recurring/non-recurring tasks.
 */
public class DateKeyUtil {

    private static final String[] DAY_NAMES = {"Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat"};

    public static String toDateKey(Calendar cal) {
        return new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(cal.getTime());
    }

    public static String todayKey() {
        return toDateKey(Calendar.getInstance());
    }

    public static Calendar dateKeyToCalendar(String dateKey) {
        Calendar cal = Calendar.getInstance();
        if (!TextUtils.isEmpty(dateKey)) {
            try {
                Date d = new SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(dateKey);
                if (d != null) cal.setTime(d);
            } catch (ParseException ignored) { }
        }
        return cal;
    }

    public static Calendar scheduledLabelToCalendar(String label) {
        Calendar cal = Calendar.getInstance();
        if ("Tomorrow".equalsIgnoreCase(label)) {
            cal.add(Calendar.DAY_OF_YEAR, 1);
        } else if (!TextUtils.isEmpty(label) && !"Today".equalsIgnoreCase(label)) {
            try {
                Date d = new SimpleDateFormat("MMM d, yyyy", Locale.getDefault()).parse(label);
                if (d != null) cal.setTime(d);
            } catch (ParseException ignored) { }
        }
        return cal;
    }

    public static String scheduledLabelToDateKey(String label) {
        return toDateKey(scheduledLabelToCalendar(label));
    }

    public static boolean isSameDay(Calendar a, Calendar b) {
        return a.get(Calendar.YEAR) == b.get(Calendar.YEAR)
                && a.get(Calendar.DAY_OF_YEAR) == b.get(Calendar.DAY_OF_YEAR);
    }

    public static boolean taskMatchesCalendar(TaskEntity task, Calendar targetCal) {
        if (task == null || targetCal == null) return false;

        String repeat = task.getRepeatDays();
        if (!TextUtils.isEmpty(repeat)) {
            Calendar startCal = scheduledLabelToCalendar(task.getScheduledDate());
            // Do not show repeating task before its scheduled start date
            Calendar startDay = (Calendar) startCal.clone();
            startDay.set(Calendar.HOUR_OF_DAY, 0);
            startDay.set(Calendar.MINUTE, 0);
            startDay.set(Calendar.SECOND, 0);
            startDay.set(Calendar.MILLISECOND, 0);

            Calendar targetDay = (Calendar) targetCal.clone();
            targetDay.set(Calendar.HOUR_OF_DAY, 0);
            targetDay.set(Calendar.MINUTE, 0);
            targetDay.set(Calendar.SECOND, 0);
            targetDay.set(Calendar.MILLISECOND, 0);

            if (targetDay.before(startDay)) {
                return false;
            }
            String targetWeekday = DAY_NAMES[targetCal.get(Calendar.DAY_OF_WEEK) - 1];
            return repeat.contains(targetWeekday);
        }

        Calendar schedCal = scheduledLabelToCalendar(task.getScheduledDate());
        return isSameDay(targetCal, schedCal);
    }

    public static Map<String, TaskOccurrenceEntity> mapOccurrences(List<TaskOccurrenceEntity> list) {
        Map<String, TaskOccurrenceEntity> map = new HashMap<>();
        if (list != null) {
            for (TaskOccurrenceEntity occ : list) {
                map.put(occ.getTaskId() + "_" + occ.getDateKey(), occ);
            }
        }
        return map;
    }

    public static String getEffectiveStatus(TaskEntity task, String dateKey,
                                            Map<String, TaskOccurrenceEntity> occMap) {
        if (occMap != null) {
            TaskOccurrenceEntity occ = occMap.get(task.getId() + "_" + dateKey);
            if (occ != null && !TextUtils.isEmpty(occ.getStatus())) {
                return occ.getStatus();
            }
        }
        if (!TextUtils.isEmpty(task.getRepeatDays())) {
            // Unlogged occurrence defaults cleanly to Pending
            return "Pending";
        }
        return !TextUtils.isEmpty(task.getStatus()) ? task.getStatus() : "Pending";
    }

    public static boolean isRecurring(TaskEntity task) {
        return task != null && !TextUtils.isEmpty(task.getRepeatDays());
    }
}
