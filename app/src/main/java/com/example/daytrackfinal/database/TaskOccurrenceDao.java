package com.example.daytrackfinal.database;

import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;

import java.util.List;

@Dao
public interface TaskOccurrenceDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void upsertOccurrence(TaskOccurrenceEntity occurrence);

    @Query("SELECT * FROM task_occurrences WHERE dateKey = :dateKey")
    List<TaskOccurrenceEntity> getOccurrencesForDate(String dateKey);

    @Query("SELECT * FROM task_occurrences WHERE taskId = :taskId AND dateKey = :dateKey LIMIT 1")
    TaskOccurrenceEntity getOccurrence(int taskId, String dateKey);

    @Query("SELECT * FROM task_occurrences")
    List<TaskOccurrenceEntity> getAllOccurrences();

    @Query("DELETE FROM task_occurrences WHERE taskId = :taskId")
    void deleteForTask(int taskId);

    @Query("DELETE FROM task_occurrences")
    void deleteAllOccurrences();
}
