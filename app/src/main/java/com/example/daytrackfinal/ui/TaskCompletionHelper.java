package com.example.daytrackfinal.ui;

import android.app.Activity;
import android.content.Intent;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.TextView;

import com.example.daytrackfinal.EditTaskActivity;
import com.example.daytrackfinal.R;
import com.example.daytrackfinal.database.DateKeyUtil;
import com.example.daytrackfinal.database.DayTrackDatabase;
import com.example.daytrackfinal.database.TaskDao;
import com.example.daytrackfinal.database.TaskEntity;
import com.example.daytrackfinal.database.TaskOccurrenceEntity;
import com.google.android.material.bottomsheet.BottomSheetDialog;

/**
 * Reusable BottomSheet helper for Screen 10 (Task Completion) & Delete confirmation.
 * Saves per-date occurrence status cleanly so recurring tasks stay independent per day.
 */
public class TaskCompletionHelper {

    public interface OnTaskUpdatedListener {
        void onTaskUpdated(TaskEntity task, String newStatus);
    }

    public static void showCompletionSheet(Activity activity, TaskEntity task,
                                           TaskDao taskDao, OnTaskUpdatedListener listener) {
        showCompletionSheet(activity, task, DateKeyUtil.todayKey(), taskDao, listener);
    }

    public static void showCompletionSheet(Activity activity, TaskEntity task, String dateKey,
                                           TaskDao taskDao, OnTaskUpdatedListener listener) {
        final String targetDateKey = !TextUtils.isEmpty(dateKey) ? dateKey : DateKeyUtil.todayKey();
        BottomSheetDialog dialog = new BottomSheetDialog(activity,
                com.google.android.material.R.style.Theme_Design_BottomSheetDialog);
        View view = LayoutInflater.from(activity).inflate(R.layout.dialog_task_completion, null);
        dialog.setContentView(view);

        FrameLayout frameCat = view.findViewById(R.id.frame_sheet_cat);
        ImageView ivCat = view.findViewById(R.id.iv_sheet_cat_icon);
        TextView tvTitle = view.findViewById(R.id.tv_sheet_title);
        TextView tvTime = view.findViewById(R.id.tv_sheet_time);
        TextView tvCatPill = view.findViewById(R.id.tv_sheet_category_pill);
        EditText etNotes = view.findViewById(R.id.et_completion_notes);

        tvTitle.setText(task.getTitle());
        tvTime.setText(task.getTimeRange());
        String cat = !TextUtils.isEmpty(task.getCategory()) ? task.getCategory() : "Other";
        tvCatPill.setText(cat);
        applyCategory(frameCat, ivCat, cat);

        view.findViewById(R.id.btn_mark_completed).setOnClickListener(v ->
                saveStatusWithNotes(activity, task, targetDateKey, "Completed",
                        etNotes.getText().toString().trim(), taskDao, dialog, listener));

        view.findViewById(R.id.btn_mark_missed).setOnClickListener(v ->
                saveStatusWithNotes(activity, task, targetDateKey, "Missed",
                        etNotes.getText().toString().trim(), taskDao, dialog, listener));

        view.findViewById(R.id.btn_reschedule).setOnClickListener(v -> {
            dialog.dismiss();
            Intent intent = new Intent(activity, EditTaskActivity.class);
            intent.putExtra(EditTaskActivity.EXTRA_TASK_ID, task.getId());
            activity.startActivityForResult(intent, 1002);
        });

        dialog.show();
    }

    private static void saveStatusWithNotes(Activity activity, TaskEntity task, String dateKey,
                                            String newStatus, String note, TaskDao taskDao,
                                            BottomSheetDialog dialog, OnTaskUpdatedListener listener) {
        if (!TextUtils.isEmpty(note)) {
            String existing = task.getDescription();
            if (TextUtils.isEmpty(existing)) {
                task.setDescription(note);
            } else if (!existing.contains(note)) {
                task.setDescription(existing + "\nNote: " + note);
            }
        }

        DayTrackDatabase db = DayTrackDatabase.getDatabase(activity);
        DayTrackDatabase.databaseWriteExecutor.execute(() -> {
            db.taskOccurrenceDao().upsertOccurrence(
                    new TaskOccurrenceEntity(task.getId(), dateKey, newStatus, note));

            // Only overwrite TaskEntity.status for non-recurring tasks
            if (!DateKeyUtil.isRecurring(task)) {
                task.setStatus(newStatus);
            }
            taskDao.updateTask(task);

            activity.runOnUiThread(() -> {
                dialog.dismiss();
                if (listener != null) {
                    listener.onTaskUpdated(task, newStatus);
                }
            });
        });
    }

    public static void showDeleteBottomSheet(Activity activity, TaskEntity task,
                                             Runnable onConfirmDelete) {
        BottomSheetDialog dialog = new BottomSheetDialog(activity,
                com.google.android.material.R.style.Theme_Design_BottomSheetDialog);
        View view = LayoutInflater.from(activity).inflate(R.layout.dialog_delete_confirm, null);
        dialog.setContentView(view);

        TextView tvMsg = view.findViewById(R.id.tv_delete_message);
        tvMsg.setText("Are you sure you want to delete \"" + task.getTitle()
                + "\"? Its scheduled reminder will also be cancelled.");

        view.findViewById(R.id.btn_sheet_cancel).setOnClickListener(v -> dialog.dismiss());
        view.findViewById(R.id.btn_sheet_delete).setOnClickListener(v -> {
            dialog.dismiss();
            if (onConfirmDelete != null) {
                onConfirmDelete.run();
            }
        });

        dialog.show();
    }

    public static void applyCategory(FrameLayout frame, ImageView iv, String category) {
        switch (category != null ? category : "") {
            case "Study":
                frame.setBackgroundResource(R.drawable.bg_cat_study);
                iv.setImageResource(R.drawable.ic_cat_study);
                break;
            case "Work":
                frame.setBackgroundResource(R.drawable.bg_cat_work);
                iv.setImageResource(R.drawable.ic_cat_work);
                break;
            case "Health":
                frame.setBackgroundResource(R.drawable.bg_cat_health);
                iv.setImageResource(R.drawable.ic_cat_health);
                break;
            case "Personal":
                frame.setBackgroundResource(R.drawable.bg_cat_personal);
                iv.setImageResource(R.drawable.ic_cat_personal);
                break;
            case "Coding":
                frame.setBackgroundResource(R.drawable.bg_cat_code);
                iv.setImageResource(R.drawable.ic_cat_code);
                break;
            default:
                frame.setBackgroundResource(R.drawable.bg_cat_other);
                iv.setImageResource(R.drawable.ic_cat_other);
                break;
        }
    }
}
