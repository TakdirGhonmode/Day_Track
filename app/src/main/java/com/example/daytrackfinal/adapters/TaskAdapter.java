package com.example.daytrackfinal.adapters;

import android.content.Context;
import android.graphics.Color;
import android.view.LayoutInflater;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.widget.PopupMenu;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.example.daytrackfinal.R;
import com.example.daytrackfinal.database.TaskEntity;
import com.example.daytrackfinal.databinding.ItemTaskHomeBinding;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class TaskAdapter extends RecyclerView.Adapter<TaskAdapter.TaskViewHolder> {

    public interface OnTaskActionListener {
        void onTaskClick(TaskEntity task);
        void onStatusChange(TaskEntity task, String newStatus);
        void onDelete(TaskEntity task);
    }

    private List<TaskEntity> tasks = new ArrayList<>();
    private Map<Integer, String> effectiveStatusMap = new HashMap<>();
    private final OnTaskActionListener listener;

    public TaskAdapter(OnTaskActionListener listener) {
        this.listener = listener;
    }

    public void setTasks(List<TaskEntity> newTasks) {
        setTasks(newTasks, null);
    }

    public void setTasks(List<TaskEntity> newTasks, Map<Integer, String> statusOverrides) {
        this.tasks = (newTasks != null) ? newTasks : new ArrayList<>();
        this.effectiveStatusMap = (statusOverrides != null) ? statusOverrides : new HashMap<>();
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public TaskViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        ItemTaskHomeBinding binding = ItemTaskHomeBinding.inflate(
                LayoutInflater.from(parent.getContext()), parent, false);
        return new TaskViewHolder(binding);
    }

    @Override
    public void onBindViewHolder(@NonNull TaskViewHolder holder, int position) {
        TaskEntity task = tasks.get(position);
        String overrideStatus = effectiveStatusMap.get(task.getId());
        holder.bind(task, overrideStatus, listener);
    }

    @Override
    public int getItemCount() {
        return tasks.size();
    }

    public static class TaskViewHolder extends RecyclerView.ViewHolder {

        private final ItemTaskHomeBinding binding;

        public TaskViewHolder(ItemTaskHomeBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }

        public void bind(TaskEntity task, String overrideStatus, OnTaskActionListener listener) {
            Context context = itemView.getContext();
            binding.tvTaskTitle.setText(task.getTitle());
            binding.tvTaskTime.setText(task.getTime());

            // Bind Category Icon & Background
            String category = task.getCategory() != null ? task.getCategory() : "Other";
            if ("Coding".equalsIgnoreCase(category)) {
                binding.frameCategory.setBackgroundResource(R.drawable.bg_cat_code);
                binding.ivCategoryIcon.setImageResource(R.drawable.ic_cat_code);
            } else if ("Study".equalsIgnoreCase(category)) {
                binding.frameCategory.setBackgroundResource(R.drawable.bg_cat_study);
                binding.ivCategoryIcon.setImageResource(R.drawable.ic_cat_study);
            } else if ("Work".equalsIgnoreCase(category)) {
                binding.frameCategory.setBackgroundResource(R.drawable.bg_cat_work);
                binding.ivCategoryIcon.setImageResource(R.drawable.ic_cat_work);
            } else if ("Health".equalsIgnoreCase(category)) {
                binding.frameCategory.setBackgroundResource(R.drawable.bg_cat_health);
                binding.ivCategoryIcon.setImageResource(R.drawable.ic_cat_health);
            } else if ("Personal".equalsIgnoreCase(category)) {
                binding.frameCategory.setBackgroundResource(R.drawable.bg_cat_personal);
                binding.ivCategoryIcon.setImageResource(R.drawable.ic_cat_personal);
            } else {
                binding.frameCategory.setBackgroundResource(R.drawable.bg_cat_other);
                binding.ivCategoryIcon.setImageResource(R.drawable.ic_cat_other);
            }

            // Bind Status Badge using effective per-day status
            final String status = overrideStatus != null
                    ? overrideStatus
                    : (task.getStatus() != null ? task.getStatus() : "Pending");
            if ("Completed".equalsIgnoreCase(status)) {
                binding.layoutStatusBadge.setBackgroundResource(R.drawable.bg_status_completed);
                binding.ivStatusIcon.setImageResource(R.drawable.ic_status_done_circle);
                binding.tvStatusText.setText("Completed");
                binding.tvStatusText.setTextColor(Color.parseColor("#A7F3C4"));
            } else if ("Missed".equalsIgnoreCase(status)) {
                binding.layoutStatusBadge.setBackgroundResource(R.drawable.bg_status_missed);
                binding.ivStatusIcon.setImageResource(R.drawable.ic_status_missed_circle);
                binding.tvStatusText.setText("Missed");
                binding.tvStatusText.setTextColor(Color.parseColor("#FFB4B4"));
            } else {
                // Pending
                binding.layoutStatusBadge.setBackgroundResource(R.drawable.bg_status_pending);
                binding.ivStatusIcon.setImageResource(R.drawable.ic_status_pending_circle);
                binding.tvStatusText.setText("Pending");
                binding.tvStatusText.setTextColor(Color.parseColor("#FFD58A"));
            }

            // Direct status badge click (cycle status)
            binding.layoutStatusBadge.setOnClickListener(v -> {
                String nextStatus;
                if ("Pending".equalsIgnoreCase(status)) {
                    nextStatus = "Completed";
                } else if ("Completed".equalsIgnoreCase(status)) {
                    nextStatus = "Missed";
                } else {
                    nextStatus = "Pending";
                }
                if (listener != null) {
                    listener.onStatusChange(task, nextStatus);
                }
            });

            // Card click -> Edit Task
            binding.getRoot().setOnClickListener(v -> {
                if (listener != null) {
                    listener.onTaskClick(task);
                }
            });

            // Three-dot popup menu
            binding.btnMoreMenu.setOnClickListener(v -> {
                PopupMenu popup = new PopupMenu(context, v);
                popup.getMenu().add(0, 5, 0, "View Details");
                popup.getMenu().add(0, 1, 1, "Mark as Completed");
                popup.getMenu().add(0, 2, 2, "Mark as Pending");
                popup.getMenu().add(0, 3, 3, "Mark as Missed");
                popup.getMenu().add(0, 4, 4, "Delete Task");

                popup.setOnMenuItemClickListener(item -> {
                    if (listener == null) return false;
                    int id = item.getItemId();
                    if (id == 5) {
                        listener.onTaskClick(task);
                        return true;
                    } else if (id == 1) {
                        listener.onStatusChange(task, "Completed");
                        return true;
                    } else if (id == 2) {
                        listener.onStatusChange(task, "Pending");
                        return true;
                    } else if (id == 3) {
                        listener.onStatusChange(task, "Missed");
                        return true;
                    } else if (id == 4) {
                        listener.onDelete(task);
                        return true;
                    }
                    return false;
                });
                popup.show();
            });
        }
    }
}
