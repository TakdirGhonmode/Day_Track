package com.example.daytrackfinal.database;

import androidx.room.Dao;
import androidx.room.Delete;
import androidx.room.Insert;
import androidx.room.Query;
import androidx.room.Update;

import java.util.List;

@Dao
public interface TaskDao {

    @Query("SELECT * FROM tasks ORDER BY id DESC")
    List<TaskEntity> getAllTasks();

    @Query("SELECT * FROM tasks WHERE id = :taskId LIMIT 1")
    TaskEntity getTaskById(int taskId);

    @Insert
    long insertTask(TaskEntity task);

    @Update
    void updateTask(TaskEntity task);

    @Delete
    void deleteTask(TaskEntity task);

    @Query("SELECT COUNT(*) FROM tasks")
    int getTotalCount();

    @Query("SELECT COUNT(*) FROM tasks WHERE status = 'Completed'")
    int getCompletedCount();

    @Query("SELECT COUNT(*) FROM tasks WHERE status = 'Pending'")
    int getPendingCount();

    @Query("SELECT COUNT(*) FROM tasks WHERE status = 'Missed'")
    int getMissedCount();

    @Query("UPDATE tasks SET status = :newStatus WHERE id = :taskId")
    void updateStatus(int taskId, String newStatus);

    @Query("DELETE FROM tasks")
    void deleteAllTasks();
}
