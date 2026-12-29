package com.example.daytrackfinal.database;

import androidx.room.Entity;
import androidx.room.Index;
import androidx.room.PrimaryKey;

/**
 * Stores per-date completion/status logs for tasks (especially recurring tasks)
 * so completing Monday does not overwrite Wednesday or Friday.
 */
@Entity(
        tableName = "task_occurrences",
        indices = {@Index(value = {"taskId", "dateKey"}, unique = true)}
)
public class TaskOccurrenceEntity {

    @PrimaryKey(autoGenerate = true)
    private int id;

    private int taskId;
    private String dateKey; // yyyy-MM-dd
    private String status;  // Completed, Pending, Missed
    private String notes;

    public TaskOccurrenceEntity(int taskId, String dateKey, String status, String notes) {
        this.taskId = taskId;
        this.dateKey = dateKey;
        this.status = status;
        this.notes = notes != null ? notes : "";
    }

    public int getId() { return id; }
    public void setId(int id) { this.id = id; }

    public int getTaskId() { return taskId; }
    public void setTaskId(int taskId) { this.taskId = taskId; }

    public String getDateKey() { return dateKey; }
    public void setDateKey(String dateKey) { this.dateKey = dateKey; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public String getNotes() { return notes; }
    public void setNotes(String notes) { this.notes = notes; }
}
