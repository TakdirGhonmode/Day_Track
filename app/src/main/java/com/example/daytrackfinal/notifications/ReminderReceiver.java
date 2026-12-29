package com.example.daytrackfinal.notifications;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.media.AudioAttributes;
import android.media.RingtoneManager;
import android.net.Uri;
import android.os.Build;
import android.os.ParcelFileDescriptor;
import android.text.TextUtils;

import androidx.core.app.NotificationCompat;
import androidx.core.content.ContextCompat;

import com.example.daytrackfinal.R;
import com.example.daytrackfinal.TaskDetailsActivity;
import com.example.daytrackfinal.database.DateKeyUtil;
import com.example.daytrackfinal.database.DayTrackDatabase;
import com.example.daytrackfinal.database.TaskDao;
import com.example.daytrackfinal.database.TaskEntity;
import com.example.daytrackfinal.database.TaskOccurrenceDao;
import com.example.daytrackfinal.database.TaskOccurrenceEntity;

/**
 * ReminderReceiver.java
 * Handles scheduled alarms, snooze, per-occurrence Done actions,
 * timed sound playback via ReminderSoundService with safe fallback,
 * and non-persisting preview notifications.
 */
public class ReminderReceiver extends BroadcastReceiver {

    public static final String ACTION_TRIGGER_REMINDER = "com.example.daytrackfinal.ACTION_TRIGGER_REMINDER";
    public static final String ACTION_SNOOZE_REMINDER = "com.example.daytrackfinal.ACTION_SNOOZE_REMINDER";
    public static final String ACTION_COMPLETE_TASK = "com.example.daytrackfinal.ACTION_COMPLETE_TASK";
    public static final String ACTION_STOP_SOUND = "com.example.daytrackfinal.ACTION_STOP_SOUND";

    public static final String EXTRA_TASK_ID = "extra_task_id";
    public static final String EXTRA_TASK_TITLE = "extra_task_title";

    @Override
    public void onReceive(Context context, Intent intent) {
        if (intent == null || intent.getAction() == null) return;

        int taskId = intent.getIntExtra(EXTRA_TASK_ID, 0);
        String taskTitle = intent.getStringExtra(EXTRA_TASK_TITLE);
        if (TextUtils.isEmpty(taskTitle)) taskTitle = "DayTrack Task";

        NotificationManager nm = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);

        if (ACTION_STOP_SOUND.equals(intent.getAction())) {
            context.stopService(new Intent(context, ReminderSoundService.class));
            return;
        }

        if (ACTION_SNOOZE_REMINDER.equals(intent.getAction())) {
            context.stopService(new Intent(context, ReminderSoundService.class));
            if (nm != null && taskId > 0) nm.cancel(taskId);
            SharedPreferences prefs = context.getSharedPreferences("reminder_prefs", Context.MODE_PRIVATE);
            int snoozeMins = prefs.getInt("snooze_duration", 10);
            ReminderScheduler.scheduleSnoozeReminder(context, taskId, taskTitle, snoozeMins);
            return;
        }

        if (ACTION_COMPLETE_TASK.equals(intent.getAction())) {
            context.stopService(new Intent(context, ReminderSoundService.class));
            if (nm != null && taskId > 0) nm.cancel(taskId);
            if (taskId > 0) {
                PendingResult pendingResult = goAsync();
                DayTrackDatabase db = DayTrackDatabase.getDatabase(context);
                TaskDao dao = db.taskDao();
                TaskOccurrenceDao occDao = db.taskOccurrenceDao();
                String todayKey = DateKeyUtil.todayKey();
                DayTrackDatabase.databaseWriteExecutor.execute(() -> {
                    try {
                        TaskEntity task = dao.getTaskById(taskId);
                        occDao.upsertOccurrence(new TaskOccurrenceEntity(taskId, todayKey, "Completed", ""));
                        if (task != null) {
                            if (!DateKeyUtil.isRecurring(task)) {
                                dao.updateStatus(taskId, "Completed");
                                ReminderScheduler.cancelTaskReminder(context, taskId);
                            } else {
                                ReminderScheduler.scheduleTaskReminder(context, task);
                            }
                        }
                    } finally {
                        pendingResult.finish();
                    }
                });
            }
            return;
        }

        if (ACTION_TRIGGER_REMINDER.equals(intent.getAction())) {
            PendingResult pendingResult = goAsync();
            DayTrackDatabase db = DayTrackDatabase.getDatabase(context);
            String todayKey = DateKeyUtil.todayKey();
            String finalTitle = taskTitle;
            DayTrackDatabase.databaseWriteExecutor.execute(() -> {
                try {
                    boolean skipNotification = false;
                    TaskEntity task = taskId > 0 ? db.taskDao().getTaskById(taskId) : null;
                    if (task != null) {
                        TaskOccurrenceEntity occ = db.taskOccurrenceDao().getOccurrence(taskId, todayKey);
                        String effective = occ != null ? occ.getStatus() : task.getStatus();
                        if ("Completed".equalsIgnoreCase(effective) || "Missed".equalsIgnoreCase(effective)) {
                            skipNotification = true;
                        }
                        if (DateKeyUtil.isRecurring(task)) {
                            ReminderScheduler.scheduleTaskReminder(context, task);
                        }
                    }
                    if (!skipNotification) {
                        showReminderNotification(context, nm, taskId, finalTitle);
                    }
                } finally {
                    pendingResult.finish();
                }
            });
        }
    }

    public static void showReminderNotification(Context context, NotificationManager nm,
                                                int taskId, String taskTitle) {
        SharedPreferences prefs = context.getSharedPreferences("reminder_prefs", Context.MODE_PRIVATE);
        if (!prefs.getBoolean("notifications_enabled", true)) return;

        boolean vibration = prefs.getBoolean("vibration", true);
        boolean useCustom = prefs.getBoolean("use_custom_sound", false);
        String soundUriStr = prefs.getString("custom_sound_uri", null);
        String customMessage = prefs.getString("reminder_message", "");
        int snoozeMins = prefs.getInt("snooze_duration", 10);
        int durationSec = prefs.getInt("sound_duration_sec", 10);

        Uri customUri = !TextUtils.isEmpty(soundUriStr) ? Uri.parse(soundUriStr) : null;
        dispatchReminderOrPreview(context, nm, taskId, taskTitle, customMessage,
                useCustom, customUri, vibration, snoozeMins, durationSec, true);
    }

    /**
     * Used by CustomizeReminderActivity Test Reminder so unsaved edits do NOT overwrite prefs.
     */
    public static void showPreviewNotification(Context context, NotificationManager nm,
                                               String customMessage, boolean useCustom,
                                               Uri customUri, boolean vibration,
                                               int snoozeMins, int durationSec) {
        dispatchReminderOrPreview(context, nm, 9999, "DayTrack Reminder Preview",
                customMessage, useCustom, customUri, vibration, snoozeMins, durationSec, false);
    }

    private static void dispatchReminderOrPreview(Context context, NotificationManager nm,
                                                  int taskId, String taskTitle, String customMessage,
                                                  boolean useCustom, Uri customUri,
                                                  boolean vibration, int snoozeMins,
                                                  int durationSec, boolean includeTaskActions) {
        Uri soundUri = resolveSafeSoundUri(context, useCustom, customUri);
        try {
            Intent svc = new Intent(context, ReminderSoundService.class);
            svc.setAction(ReminderSoundService.ACTION_START_SOUND);
            svc.putExtra(ReminderSoundService.EXTRA_TASK_ID, taskId);
            svc.putExtra(ReminderSoundService.EXTRA_TASK_TITLE, taskTitle);
            svc.putExtra(ReminderSoundService.EXTRA_CUSTOM_MESSAGE, customMessage);
            svc.putExtra(ReminderSoundService.EXTRA_SOUND_URI, soundUri.toString());
            svc.putExtra(ReminderSoundService.EXTRA_DURATION_SEC, durationSec);
            svc.putExtra(ReminderSoundService.EXTRA_VIBRATION, vibration);
            svc.putExtra(ReminderSoundService.EXTRA_SNOOZE_MINS, snoozeMins);
            svc.putExtra(ReminderSoundService.EXTRA_INCLUDE_ACTIONS, includeTaskActions);
            ContextCompat.startForegroundService(context, svc);
        } catch (Exception e) {
            // Safe fallback to standard notification sound if background FGS is blocked by an OEM
            if (nm == null) return;
            String channelId = ensureReminderChannel(context, nm, soundUri, vibration, false);
            Notification n = buildNotification(
                    context, taskId > 0 ? taskId : 9999, taskTitle, customMessage,
                    channelId, soundUri, vibration, snoozeMins, includeTaskActions, false);
            nm.notify(taskId > 0 ? taskId : 9999, n);
        }
    }

    public static String ensureReminderChannel(Context context, NotificationManager nm,
                                               Uri soundUri, boolean vibration, boolean silent) {
        String key = silent
                ? ("silent_" + vibration)
                : ((soundUri != null ? soundUri.toString() : "default") + "_" + vibration);
        String channelId = "daytrack_rem_" + Math.abs(key.hashCode());

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && nm != null) {
            NotificationChannel existing = nm.getNotificationChannel(channelId);
            if (existing == null) {
                NotificationChannel channel = new NotificationChannel(
                        channelId,
                        "DayTrack Task Reminders",
                        NotificationManager.IMPORTANCE_HIGH);
                channel.setDescription("Scheduled reminders for your DayTrack tasks");
                channel.enableVibration(vibration);
                if (silent) {
                    channel.setSound(null, null);
                } else {
                    AudioAttributes attrs = new AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_NOTIFICATION)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build();
                    channel.setSound(soundUri, attrs);
                }
                nm.createNotificationChannel(channel);
            }
        }
        return channelId;
    }

    public static Notification buildNotification(Context context, int notifId, String taskTitle,
                                                 String customMessage, String channelId,
                                                 Uri soundUri, boolean vibration, int snoozeMins,
                                                 boolean includeTaskActions, boolean includeStopAction) {
        String body = !TextUtils.isEmpty(customMessage)
                ? customMessage
                : "Time for your task! Let's stay on track.";

        int piFlags = PendingIntent.FLAG_UPDATE_CURRENT;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            piFlags |= PendingIntent.FLAG_IMMUTABLE;
        }

        Intent stopIntent = new Intent(context, ReminderReceiver.class);
        stopIntent.setAction(ACTION_STOP_SOUND);
        stopIntent.putExtra(EXTRA_TASK_ID, notifId);
        PendingIntent stopPi = PendingIntent.getBroadcast(context, notifId + 40000, stopIntent, piFlags);

        NotificationCompat.Builder builder = new NotificationCompat.Builder(context, channelId)
                .setSmallIcon(R.drawable.ic_check_save)
                .setContentTitle(taskTitle)
                .setContentText(body)
                .setStyle(new NotificationCompat.BigTextStyle().bigText(body))
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setAutoCancel(true)
                .setDeleteIntent(stopPi);

        if (soundUri != null) {
            builder.setSound(soundUri);
        } else {
            builder.setSilent(true);
        }

        if (includeTaskActions && notifId > 0 && notifId != 9999) {
            Intent openIntent = new Intent(context, TaskDetailsActivity.class);
            openIntent.putExtra(TaskDetailsActivity.EXTRA_TASK_ID, notifId);
            openIntent.putExtra(TaskDetailsActivity.EXTRA_DATE_KEY, DateKeyUtil.todayKey());
            openIntent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
            PendingIntent openPi = PendingIntent.getActivity(context, notifId + 10000, openIntent, piFlags);

            Intent snoozeIntent = new Intent(context, ReminderReceiver.class);
            snoozeIntent.setAction(ACTION_SNOOZE_REMINDER);
            snoozeIntent.putExtra(EXTRA_TASK_ID, notifId);
            snoozeIntent.putExtra(EXTRA_TASK_TITLE, taskTitle);
            PendingIntent snoozePi = PendingIntent.getBroadcast(context, notifId + 20000, snoozeIntent, piFlags);

            Intent doneIntent = new Intent(context, ReminderReceiver.class);
            doneIntent.setAction(ACTION_COMPLETE_TASK);
            doneIntent.putExtra(EXTRA_TASK_ID, notifId);
            doneIntent.putExtra(EXTRA_TASK_TITLE, taskTitle);
            PendingIntent donePi = PendingIntent.getBroadcast(context, notifId + 30000, doneIntent, piFlags);

            builder.setContentIntent(openPi)
                    .addAction(0, "Done", donePi)
                    .addAction(0, "Snooze " + snoozeMins + "m", snoozePi);
        }

        if (includeStopAction) {
            builder.addAction(0, "Stop Sound", stopPi);
        }

        if (!vibration) {
            builder.setVibrate(new long[]{0L});
        }

        return builder.build();
    }

    public static Uri resolveSafeSoundUri(Context context, boolean useCustom, Uri parsed) {
        if (useCustom && parsed != null) {
            try (ParcelFileDescriptor pfd = context.getContentResolver().openFileDescriptor(parsed, "r")) {
                if (pfd != null) {
                    return parsed;
                }
            } catch (Exception ignored) { }
        }
        Uri def = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION);
        return def != null ? def : RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM);
    }
}
