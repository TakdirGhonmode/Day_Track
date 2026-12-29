package com.example.daytrackfinal.notifications;

import android.app.Notification;
import android.app.NotificationManager;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.media.AudioAttributes;
import android.media.MediaPlayer;
import android.net.Uri;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.text.TextUtils;

import androidx.annotation.Nullable;
import androidx.core.app.ServiceCompat;

/**
 * ReminderSoundService.java
 * Plays the user-selected notification sound for the exact configured ring duration
 * (e.g. 5s, 10s, 15s, 30s, 60s), looping shorter chimes seamlessly and detaching cleanly
 * once finished so the reminder notification stays visible in the tray.
 */
public class ReminderSoundService extends Service {

    public static final String ACTION_START_SOUND = "com.example.daytrackfinal.ACTION_START_REMINDER_SOUND";
    public static final String ACTION_STOP_SOUND = "com.example.daytrackfinal.ACTION_STOP_REMINDER_SOUND";

    public static final String EXTRA_TASK_ID = "extra_task_id";
    public static final String EXTRA_TASK_TITLE = "extra_task_title";
    public static final String EXTRA_CUSTOM_MESSAGE = "extra_custom_message";
    public static final String EXTRA_SOUND_URI = "extra_sound_uri";
    public static final String EXTRA_DURATION_SEC = "extra_duration_sec";
    public static final String EXTRA_VIBRATION = "extra_vibration";
    public static final String EXTRA_SNOOZE_MINS = "extra_snooze_mins";
    public static final String EXTRA_INCLUDE_ACTIONS = "extra_include_actions";

    private final Handler handler = new Handler(Looper.getMainLooper());
    private MediaPlayer mediaPlayer;
    private Runnable stopRunnable;

    private int activeNotifId = 9999;
    private String activeTitle = "DayTrack Reminder";
    private String activeCustomMsg = "";
    private boolean activeVibration = true;
    private int activeSnoozeMins = 10;
    private boolean activeIncludeActions = false;

    @Nullable
    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent == null) {
            stopSelf();
            return START_NOT_STICKY;
        }

        if (ACTION_STOP_SOUND.equals(intent.getAction())) {
            finishRinging(true);
            return START_NOT_STICKY;
        }

        int taskId = intent.getIntExtra(EXTRA_TASK_ID, 0);
        activeNotifId = taskId > 0 ? taskId : 9999;
        activeTitle = intent.getStringExtra(EXTRA_TASK_TITLE);
        if (TextUtils.isEmpty(activeTitle)) activeTitle = "DayTrack Task";
        activeCustomMsg = intent.getStringExtra(EXTRA_CUSTOM_MESSAGE);
        if (activeCustomMsg == null) activeCustomMsg = "";
        activeVibration = intent.getBooleanExtra(EXTRA_VIBRATION, true);
        activeSnoozeMins = intent.getIntExtra(EXTRA_SNOOZE_MINS, 10);
        activeIncludeActions = intent.getBooleanExtra(EXTRA_INCLUDE_ACTIONS, false);
        int durationSec = Math.max(3, Math.min(120, intent.getIntExtra(EXTRA_DURATION_SEC, 10)));

        String soundUriStr = intent.getStringExtra(EXTRA_SOUND_URI);
        Uri parsedUri = !TextUtils.isEmpty(soundUriStr) ? Uri.parse(soundUriStr) : null;

        NotificationManager nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
        String silentChannel = ReminderReceiver.ensureReminderChannel(
                this, nm, null, activeVibration, true);
        Notification notification = ReminderReceiver.buildNotification(
                this,
                activeNotifId,
                activeTitle,
                activeCustomMsg,
                silentChannel,
                null,
                activeVibration,
                activeSnoozeMins,
                activeIncludeActions,
                true
        );

        int fgType = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q
                ? ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
                : 0;
        ServiceCompat.startForeground(this, activeNotifId, notification, fgType);

        startTimedPlayback(parsedUri, durationSec);
        return START_NOT_STICKY;
    }

    private void startTimedPlayback(Uri soundUri, int durationSec) {
        stopAudioOnly();
        try {
            mediaPlayer = new MediaPlayer();
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                mediaPlayer.setAudioAttributes(new AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ALARM)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build());
            }
            Uri safeUri = soundUri != null
                    ? soundUri
                    : ReminderReceiver.resolveSafeSoundUri(this, false, null);
            mediaPlayer.setDataSource(this, safeUri);
            mediaPlayer.setLooping(true);
            mediaPlayer.setOnPreparedListener(mp -> {
                mp.start();
                scheduleStopTimer(durationSec);
            });
            mediaPlayer.setOnErrorListener((mp, what, extra) -> {
                fallbackPlayDefault(durationSec);
                return true;
            });
            mediaPlayer.prepareAsync();
        } catch (Exception e) {
            fallbackPlayDefault(durationSec);
        }
    }

    private void fallbackPlayDefault(int durationSec) {
        stopAudioOnly();
        try {
            Uri defUri = ReminderReceiver.resolveSafeSoundUri(this, false, null);
            mediaPlayer = new MediaPlayer();
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                mediaPlayer.setAudioAttributes(new AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ALARM)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build());
            }
            mediaPlayer.setDataSource(this, defUri);
            mediaPlayer.setLooping(true);
            mediaPlayer.setOnPreparedListener(mp -> {
                mp.start();
                scheduleStopTimer(durationSec);
            });
            mediaPlayer.setOnErrorListener((mp, what, extra) -> {
                finishRinging(false);
                return true;
            });
            mediaPlayer.prepareAsync();
        } catch (Exception ignored) {
            finishRinging(false);
        }
    }

    private void scheduleStopTimer(int durationSec) {
        if (stopRunnable != null) handler.removeCallbacks(stopRunnable);
        stopRunnable = () -> finishRinging(false);
        handler.postDelayed(stopRunnable, durationSec * 1000L);
    }

    private void finishRinging(boolean userStopped) {
        stopAudioOnly();
        NotificationManager nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
        if (userStopped && !activeIncludeActions) {
            // Preview notification dismissed via Stop
            ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE);
        } else {
            ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_DETACH);
            if (nm != null) {
                String silentChannel = ReminderReceiver.ensureReminderChannel(
                        this, nm, null, activeVibration, true);
                Notification quiet = ReminderReceiver.buildNotification(
                        this,
                        activeNotifId,
                        activeTitle,
                        activeCustomMsg,
                        silentChannel,
                        null,
                        activeVibration,
                        activeSnoozeMins,
                        activeIncludeActions,
                        false
                );
                nm.notify(activeNotifId, quiet);
            }
        }
        stopSelf();
    }

    private void stopAudioOnly() {
        if (stopRunnable != null) {
            handler.removeCallbacks(stopRunnable);
            stopRunnable = null;
        }
        if (mediaPlayer != null) {
            try {
                if (mediaPlayer.isPlaying()) mediaPlayer.stop();
                mediaPlayer.release();
            } catch (Exception ignored) { }
            mediaPlayer = null;
        }
    }

    @Override
    public void onDestroy() {
        stopAudioOnly();
        super.onDestroy();
    }
}
