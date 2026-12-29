package com.example.daytrackfinal.database;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.room.Database;
import androidx.room.Room;
import androidx.room.RoomDatabase;
import androidx.room.migration.Migration;
import androidx.sqlite.db.SupportSQLiteDatabase;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * DayTrackDatabase.java — Room DB singleton.
 * v2: Added endTime column to tasks table.
 * v3: Added description, repeatDays, reminderEnabled columns to tasks table.
 * v4: Added task_occurrences table for independent per-day recurring task status.
 */
@Database(
        entities = {TaskEntity.class, TaskOccurrenceEntity.class},
        version = 4,
        exportSchema = false
)
public abstract class DayTrackDatabase extends RoomDatabase {

    private static volatile DayTrackDatabase INSTANCE;
    private static final String DATABASE_NAME = "daytrack_db";
    public static final ExecutorService databaseWriteExecutor = Executors.newFixedThreadPool(2);

    public abstract TaskDao taskDao();
    public abstract TaskOccurrenceDao taskOccurrenceDao();

    static final Migration MIGRATION_1_2 = new Migration(1, 2) {
        @Override
        public void migrate(@NonNull SupportSQLiteDatabase database) {
            database.execSQL("ALTER TABLE tasks ADD COLUMN endTime TEXT DEFAULT ''");
        }
    };

    static final Migration MIGRATION_2_3 = new Migration(2, 3) {
        @Override
        public void migrate(@NonNull SupportSQLiteDatabase database) {
            database.execSQL("ALTER TABLE tasks ADD COLUMN description TEXT DEFAULT ''");
            database.execSQL("ALTER TABLE tasks ADD COLUMN repeatDays TEXT DEFAULT ''");
            database.execSQL("ALTER TABLE tasks ADD COLUMN reminderEnabled INTEGER NOT NULL DEFAULT 1");
        }
    };

    static final Migration MIGRATION_3_4 = new Migration(3, 4) {
        @Override
        public void migrate(@NonNull SupportSQLiteDatabase database) {
            database.execSQL(
                    "CREATE TABLE IF NOT EXISTS `task_occurrences` (" +
                            "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                            "`taskId` INTEGER NOT NULL, " +
                            "`dateKey` TEXT, " +
                            "`status` TEXT, " +
                            "`notes` TEXT)"
            );
            database.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS `index_task_occurrences_taskId_dateKey` " +
                            "ON `task_occurrences` (`taskId`, `dateKey`)"
            );
        }
    };

    public static DayTrackDatabase getDatabase(final Context context) {
        if (INSTANCE == null) {
            synchronized (DayTrackDatabase.class) {
                if (INSTANCE == null) {
                    INSTANCE = Room.databaseBuilder(
                                    context.getApplicationContext(),
                                    DayTrackDatabase.class,
                                    DATABASE_NAME)
                            .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4)
                            .build();
                }
            }
        }
        return INSTANCE;
    }
}
