package com.example.daytrackfinal.database;

import androidx.room.Entity;
import androidx.room.Ignore;
import androidx.room.PrimaryKey;

@Entity(tableName = "tasks")
public class TaskEntity {

    @PrimaryKey(autoGenerate = true)
    private int id;

    private String title;
    private String time;       // Start time e.g. "10:00 AM"
    private String endTime;    // End time e.g. "11:30 AM" (v2)
    private String category;
    private String status;
    private String scheduledDate;
    private String description;      // Task notes (v3)
    private String repeatDays;       // Comma-separated e.g. "Mon,Wed,Fri" (v3)
    private boolean reminderEnabled; // Reminder toggle state (v3)

    // Primary constructor used by Room
    public TaskEntity(String title, String time, String endTime, String category,
                      String status, String scheduledDate, String description,
                      String repeatDays, boolean reminderEnabled) {
        this.title = title;
        this.time = time;
        this.endTime = endTime;
        this.category = category;
        this.status = status;
        this.scheduledDate = scheduledDate;
        this.description = description != null ? description : "";
        this.repeatDays = repeatDays != null ? repeatDays : "";
        this.reminderEnabled = reminderEnabled;
    }

    // Legacy 6-param constructor preserved for quick-add call sites
    @Ignore
    public TaskEntity(String title, String time, String endTime, String category, String status, String scheduledDate) {
        this(title, time, endTime, category, status, scheduledDate, "", "", true);
    }

    public int getId() { return id; }
    public void setId(int id) { this.id = id; }

    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }

    public String getTime() { return time; }
    public void setTime(String time) { this.time = time; }

    public String getEndTime() { return endTime; }
    public void setEndTime(String endTime) { this.endTime = endTime; }

    public String getCategory() { return category; }
    public void setCategory(String category) { this.category = category; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public String getScheduledDate() { return scheduledDate; }
    public void setScheduledDate(String scheduledDate) { this.scheduledDate = scheduledDate; }

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }

    public String getRepeatDays() { return repeatDays; }
    public void setRepeatDays(String repeatDays) { this.repeatDays = repeatDays; }

    public boolean isReminderEnabled() { return reminderEnabled; }
    public void setReminderEnabled(boolean reminderEnabled) { this.reminderEnabled = reminderEnabled; }

    /**
     * Returns a formatted time range string e.g. "10:00 AM - 11:30 AM"
     * If endTime is null or empty, returns just the start time.
     */
    public String getTimeRange() {
        if (endTime != null && !endTime.isEmpty()) {
            return time + " - " + endTime;
        }
        return time;
    }
}
