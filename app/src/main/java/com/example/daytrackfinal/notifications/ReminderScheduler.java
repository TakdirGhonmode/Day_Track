package com.example.daytrackfinal.notifications;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Build;
import android.text.TextUtils;

import com.example.daytrackfinal.database.DateKeyUtil;
import com.example.daytrackfinal.database.TaskEntity;

import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;

/**
 * ReminderScheduler.java
 * Schedules, snoozes, and cancels AlarmManager reminders for DayTrack tasks,
 * with proper next-weekday calculation for recurring tasks.
 */
public class ReminderScheduler {

    private static final String[] DAY_NAMES = {"Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat"};

    public static void scheduleTaskReminder(Context context, TaskEntity task) {
        if (task == null || task.getId() <= 0) return;

        SharedPreferences prefs = context.getSharedPreferences("reminder_prefs", Context.MODE_PRIVATE);
        boolean globalEnabled = prefs.getBoolean("notifications_enabled", true);

        boolean recurring = DateKeyUtil.isRecurring(task);
        if (!globalEnabled || !task.isReminderEnabled()
                || (!recurring && !"Pending".equalsIgnoreCase(task.getStatus()))) {
            cancelTaskReminder(context, task.getId());
            return;
        }

        Calendar triggerCal = computeNextTriggerCalendar(task, prefs);
        if (triggerCal == null) return;

        scheduleAlarm(context, task.getId(), task.getTitle(), triggerCal.getTimeInMillis());
    }

    public static void scheduleSnoozeReminder(Context context, int taskId, String title, int snoozeMinutes) {
        long triggerAt = System.currentTimeMillis() + (snoozeMinutes * 60L * 1000L);
        scheduleAlarm(context, taskId, title, triggerAt);
    }

    private static void scheduleAlarm(Context context, int taskId, String title, long triggerAtMillis) {
        AlarmManager am = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        if (am == null) return;

        PendingIntent pi = buildTriggerPendingIntent(context, taskId, title);

        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                if (am.canScheduleExactAlarms()) {
                    am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pi);
                } else {
                    am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pi);
                }
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pi);
            } else {
                am.set(AlarmManager.RTC_WAKEUP, triggerAtMillis, pi);
            }
        } catch (SecurityException e) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pi);
        }
    }

    public static void cancelTaskReminder(Context context, int taskId) {
        AlarmManager am = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        if (am == null || taskId <= 0) return;

        PendingIntent pi = buildTriggerPendingIntent(context, taskId, "");
        am.cancel(pi);
        pi.cancel();
    }

    private static PendingIntent buildTriggerPendingIntent(Context context, int taskId, String title) {
        Intent intent = new Intent(context, ReminderReceiver.class);
        intent.setAction(ReminderReceiver.ACTION_TRIGGER_REMINDER);
        intent.putExtra(ReminderReceiver.EXTRA_TASK_ID, taskId);
        intent.putExtra(ReminderReceiver.EXTRA_TASK_TITLE, title);

        int flags = PendingIntent.FLAG_UPDATE_CURRENT;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            flags |= PendingIntent.FLAG_IMMUTABLE;
        }
        return PendingIntent.getBroadcast(context, taskId, intent, flags);
    }

    private static Calendar computeNextTriggerCalendar(TaskEntity task, SharedPreferences prefs) {
        long now = System.currentTimeMillis();
        Calendar baseStart = DateKeyUtil.scheduledLabelToCalendar(task.getScheduledDate());

        if (!DateKeyUtil.isRecurring(task)) {
            Calendar single = applyReminderTimeOffset(baseStart, task, prefs);
            if (single == null || single.getTimeInMillis() <= now) {
                return null;
            }
            return single;
        }

        // For repeating tasks, start searching from max(today, scheduled start date)
        Calendar today = Calendar.getInstance();
        Calendar searchDay = baseStart.after(today) ? (Calendar) baseStart.clone() : (Calendar) today.clone();
        String repeat = task.getRepeatDays();

        for (int i = 0; i < 8; i++) {
            String dayName = DAY_NAMES[searchDay.get(Calendar.DAY_OF_WEEK) - 1];
            if (repeat.contains(dayName)) {
                Calendar candidate = applyReminderTimeOffset(searchDay, task, prefs);
                if (candidate != null && candidate.getTimeInMillis() > now) {
                    return candidate;
                }
            }
            searchDay.add(Calendar.DAY_OF_YEAR, 1);
        }
        return null;
    }

    private static Calendar applyReminderTimeOffset(Calendar dateCal, TaskEntity task, SharedPreferences prefs) {
        Calendar cal = (Calendar) dateCal.clone();
        String timing = prefs.getString("reminder_timing", "at_start");

        if ("custom".equals(timing)) {
            cal.set(Calendar.HOUR_OF_DAY, prefs.getInt("custom_hour", 9));
            cal.set(Calendar.MINUTE, prefs.getInt("custom_minute", 45));
            cal.set(Calendar.SECOND, 0);
            cal.set(Calendar.MILLISECOND, 0);
            return cal;
        }

        if (!TextUtils.isEmpty(task.getTime())) {
            try {
                Date t = new SimpleDateFormat("h:mm a", Locale.US).parse(task.getTime().trim());
                if (t != null) {
                    Calendar tc = Calendar.getInstance();
                    tc.setTime(t);
                    cal.set(Calendar.HOUR_OF_DAY, tc.get(Calendar.HOUR_OF_DAY));
                    cal.set(Calendar.MINUTE, tc.get(Calendar.MINUTE));
                    cal.set(Calendar.SECOND, 0);
                    cal.set(Calendar.MILLISECOND, 0);
                }
            } catch (ParseException e) {
                return null;
            }
        }

        if ("5_min".equals(timing)) {
            cal.add(Calendar.MINUTE, -5);
        } else if ("10_min".equals(timing)) {
            cal.add(Calendar.MINUTE, -10);
        }

        return cal;
    }
}
