package com.example.daytrackfinal.adapters;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.PopupMenu;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.example.daytrackfinal.R;
import com.example.daytrackfinal.database.TaskEntity;

import java.util.ArrayList;
import java.util.List;

/**
 * ScheduleAdapter.java
 * RecyclerView adapter for the Schedule screen timeline.
 * Each row = time label + dot + colored task card.
 */
public class ScheduleAdapter extends RecyclerView.Adapter<ScheduleAdapter.ScheduleViewHolder> {

    public interface OnScheduleActionListener {
        void onStatusChange(TaskEntity task, String newStatus);
        void onDelete(TaskEntity task);
    }

    private List<TaskEntity> tasks = new ArrayList<>();
    private final OnScheduleActionListener listener;

    public ScheduleAdapter(OnScheduleActionListener listener) {
        this.listener = listener;
    }

    public void setTasks(List<TaskEntity> tasks) {
        this.tasks = tasks != null ? tasks : new ArrayList<>();
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ScheduleViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_schedule_task, parent, false);
        return new ScheduleViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ScheduleViewHolder holder, int position) {
        TaskEntity task = tasks.get(position);
        Context ctx = holder.itemView.getContext(); // used for applyCategory and popup

        // --- Time label ---
        holder.tvTime.setText(task.getTime());

        // --- Title ---
        holder.tvTitle.setText(task.getTitle());

        // --- Time range ---
        holder.tvTimeRange.setText("Start " + task.getTime());

        // --- Card background based on status ---
        int cardBg;
        switch (task.getStatus()) {
            case "Completed":
                cardBg = R.drawable.bg_schedule_card_completed;
                break;
            case "Missed":
                cardBg = R.drawable.bg_schedule_card_missed;
                break;
            default: // Pending
                cardBg = R.drawable.bg_schedule_card_pending;
                break;
        }
        holder.cardTask.setBackgroundResource(cardBg);

        // --- Status icon + text ---
        switch (task.getStatus()) {
            case "Completed":
                holder.ivStatusIcon.setImageResource(R.drawable.ic_status_done_circle);
                holder.tvStatus.setText("Completed");
                holder.tvStatus.setTextColor(0xFF4ADE80); // green
                break;
            case "Missed":
                holder.ivStatusIcon.setImageResource(R.drawable.ic_status_missed_circle);
                holder.tvStatus.setText("Missed");
                holder.tvStatus.setTextColor(0xFFEF5350); // red
                break;
            default:
                holder.ivStatusIcon.setImageResource(R.drawable.ic_status_pending_circle);
                holder.tvStatus.setText("Pending");
                holder.tvStatus.setTextColor(0xFFF5A623); // amber
                break;
        }

        // --- Category icon + bg ---
        applyCategory(ctx, holder, task.getCategory());

        // --- Timeline dot color based on status ---
        if ("Completed".equals(task.getStatus())) {
            holder.dotView.setBackgroundResource(R.drawable.bg_timeline_dot_active);
        } else if ("Missed".equals(task.getStatus())) {
            holder.dotView.setBackgroundColor(0xFFEF4444);
        } else {
            holder.dotView.setBackgroundColor(0xFFF59E0B);
        }

        // --- More button (3-dot popup) ---
        holder.btnMore.setOnClickListener(v -> {
            PopupMenu popup = new PopupMenu(ctx, v);
            popup.getMenu().add(0, 1, 0, "Mark Complete");
            popup.getMenu().add(0, 2, 0, "Mark Pending");
            popup.getMenu().add(0, 3, 0, "Mark Missed");
            popup.getMenu().add(0, 4, 0, "Delete Task");
            popup.setOnMenuItemClickListener(item -> {
                switch (item.getItemId()) {
                    case 1: listener.onStatusChange(task, "Completed"); return true;
                    case 2: listener.onStatusChange(task, "Pending"); return true;
                    case 3: listener.onStatusChange(task, "Missed"); return true;
                    case 4: listener.onDelete(task); return true;
                }
                return false;
            });
            popup.show();
        });
    }

    private void applyCategory(Context ctx, ScheduleViewHolder holder, String category) {
        switch (category) {
            case "Study":
                holder.frameCatIcon.setBackgroundResource(R.drawable.bg_cat_study);
                holder.ivCatIcon.setImageResource(R.drawable.ic_cat_study);
                break;
            case "Work":
                holder.frameCatIcon.setBackgroundResource(R.drawable.bg_cat_work);
                holder.ivCatIcon.setImageResource(R.drawable.ic_cat_work);
                break;
            case "Health":
                holder.frameCatIcon.setBackgroundResource(R.drawable.bg_cat_health);
                holder.ivCatIcon.setImageResource(R.drawable.ic_cat_health);
                break;
            default: // Coding
                holder.frameCatIcon.setBackgroundResource(R.drawable.bg_cat_code);
                holder.ivCatIcon.setImageResource(R.drawable.ic_cat_code);
                break;
        }
    }

    @Override
    public int getItemCount() {
        return tasks.size();
    }

    static class ScheduleViewHolder extends RecyclerView.ViewHolder {
        TextView tvTime, tvTitle, tvTimeRange, tvStatus;
        ImageView ivCatIcon, ivStatusIcon, btnMore;
        FrameLayout frameCatIcon;
        LinearLayout cardTask;
        View dotView;

        ScheduleViewHolder(@NonNull View itemView) {
            super(itemView);
            tvTime = itemView.findViewById(R.id.tv_schedule_time);
            tvTitle = itemView.findViewById(R.id.tv_schedule_title);
            tvTimeRange = itemView.findViewById(R.id.tv_schedule_time_range);
            tvStatus = itemView.findViewById(R.id.tv_schedule_status);
            ivCatIcon = itemView.findViewById(R.id.iv_cat_icon);
            ivStatusIcon = itemView.findViewById(R.id.iv_schedule_status_icon);
            btnMore = itemView.findViewById(R.id.btn_schedule_more);
            frameCatIcon = itemView.findViewById(R.id.frame_cat_icon);
            cardTask = itemView.findViewById(R.id.card_schedule_task);
            dotView = itemView.findViewById(R.id.view_timeline_dot);
        }
    }
}
