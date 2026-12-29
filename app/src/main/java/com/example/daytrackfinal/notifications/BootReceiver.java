package com.example.daytrackfinal.notifications;

import android.app.AlarmManager;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

import com.example.daytrackfinal.database.DayTrackDatabase;
import com.example.daytrackfinal.database.TaskEntity;

import java.util.List;

/**
 * BootReceiver.java
 * Restores scheduled DayTrack alarms after device reboot, time change,
 * timezone change, or exact-alarm permission state grant.
 */
public class BootReceiver extends BroadcastReceiver {

    @Override
    public void onReceive(Context context, Intent intent) {
        if (intent == null || intent.getAction() == null) return;

        String action = intent.getAction();
        if (Intent.ACTION_BOOT_COMPLETED.equals(action)
                || Intent.ACTION_TIME_CHANGED.equals(action)
                || Intent.ACTION_TIMEZONE_CHANGED.equals(action)
                || AlarmManager.ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED.equals(action)) {

            PendingResult pendingResult = goAsync();
            DayTrackDatabase.databaseWriteExecutor.execute(() -> {
                try {
                    List<TaskEntity> tasks = DayTrackDatabase.getDatabase(context).taskDao().getAllTasks();
                    if (tasks != null) {
                        for (TaskEntity task : tasks) {
                            ReminderScheduler.scheduleTaskReminder(context, task);
                        }
                    }
                } finally {
                    pendingResult.finish();
                }
            });
        }
    }
}
