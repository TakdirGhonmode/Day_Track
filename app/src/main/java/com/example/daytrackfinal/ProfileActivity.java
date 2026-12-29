package com.example.daytrackfinal;

import android.content.SharedPreferences;
import android.graphics.Color;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.view.WindowCompat;

import com.example.daytrackfinal.database.DayTrackDatabase;
import com.example.daytrackfinal.database.TaskEntity;
import com.example.daytrackfinal.database.TaskOccurrenceEntity;
import com.example.daytrackfinal.databinding.ActivityProfileBinding;
import com.example.daytrackfinal.ui.InsetsHelper;

import java.util.List;

/**
 * ProfileActivity.java
 * Stores and manages offline-first user profile info (Name, Email, Phone, Role, Daily Goal, Bio)
 * plus live productivity stats from Room DB.
 */
public class ProfileActivity extends AppCompatActivity {

    public static final String PREFS_USER_PROFILE = "user_profile_prefs";
    public static final String KEY_FULL_NAME = "full_name";
    public static final String KEY_EMAIL = "email";
    public static final String KEY_PHONE = "phone";
    public static final String KEY_ROLE = "role";
    public static final String KEY_DAILY_GOAL = "daily_goal";
    public static final String KEY_BIO = "bio";

    private ActivityProfileBinding binding;
    private SharedPreferences profilePrefs;
    private int dailyGoal = 5;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        WindowCompat.setDecorFitsSystemWindows(getWindow(), false);

        binding = ActivityProfileBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        InsetsHelper.applyMinTopPaddingInset(binding.layoutProfileHeader);
        InsetsHelper.applyBottomPaddingInset(binding.getRoot());

        profilePrefs = getSharedPreferences(PREFS_USER_PROFILE, MODE_PRIVATE);

        loadProfile();
        setupListeners();
        loadTaskStats();
    }

    private void loadProfile() {
        String name = profilePrefs.getString(KEY_FULL_NAME, "");
        String email = profilePrefs.getString(KEY_EMAIL, "");
        String phone = profilePrefs.getString(KEY_PHONE, "");
        String role = profilePrefs.getString(KEY_ROLE, "");
        dailyGoal = profilePrefs.getInt(KEY_DAILY_GOAL, 5);
        String bio = profilePrefs.getString(KEY_BIO, "");

        binding.etProfileName.setText(name);
        binding.etProfileEmail.setText(email);
        binding.etProfilePhone.setText(phone);
        binding.etProfileRole.setText(role);
        binding.etProfileBio.setText(bio);

        updateHeaderPreview(name, role);
        updateGoalUi();
        syncRoleChipHighlights(role);
    }

    private void setupListeners() {
        binding.btnBack.setOnClickListener(v -> finish());
        binding.btnCancel.setOnClickListener(v -> finish());

        TextWatcher headerUpdater = new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override public void afterTextChanged(Editable s) {
                String n = binding.etProfileName.getText() != null
                        ? binding.etProfileName.getText().toString().trim() : "";
                String r = binding.etProfileRole.getText() != null
                        ? binding.etProfileRole.getText().toString().trim() : "";
                updateHeaderPreview(n, r);
                syncRoleChipHighlights(r);
            }
        };
        binding.etProfileName.addTextChangedListener(headerUpdater);
        binding.etProfileRole.addTextChangedListener(headerUpdater);

        TextView[] roleChips = {
                binding.roleStudent, binding.roleDeveloper,
                binding.roleWork, binding.roleFitness
        };
        for (TextView chip : roleChips) {
            chip.setOnClickListener(v -> binding.etProfileRole.setText(chip.getText().toString()));
        }

        binding.btnGoalMinus.setOnClickListener(v -> {
            if (dailyGoal > 1) {
                dailyGoal--;
                updateGoalUi();
            }
        });

        binding.btnGoalPlus.setOnClickListener(v -> {
            if (dailyGoal < 20) {
                dailyGoal++;
                updateGoalUi();
            }
        });

        binding.btnSaveProfile.setOnClickListener(v -> saveProfile());
    }

    private void updateHeaderPreview(String name, String role) {
        if (TextUtils.isEmpty(name)) {
            binding.tvProfileDisplayName.setText("DayTrack User");
            binding.tvProfileInitials.setText("DT");
        } else {
            binding.tvProfileDisplayName.setText(name);
            binding.tvProfileInitials.setText(computeInitials(name));
        }

        binding.tvProfileDisplayRole.setText(
                TextUtils.isEmpty(role) ? "Personal Planner" : role);
    }

    private void updateGoalUi() {
        binding.tvGoalValue.setText(String.valueOf(dailyGoal));
        binding.tvProfileGoalStat.setText(dailyGoal + "/day");
    }

    private void syncRoleChipHighlights(String currentRole) {
        TextView[] chips = {
                binding.roleStudent, binding.roleDeveloper,
                binding.roleWork, binding.roleFitness
        };
        for (TextView chip : chips) {
            boolean match = chip.getText().toString().equalsIgnoreCase(currentRole);
            chip.setBackgroundResource(match
                    ? R.drawable.bg_chip_selected
                    : R.drawable.bg_chip_unselected);
            chip.setTextColor(Color.parseColor(match ? "#101713" : "#A3B5A9"));
        }
    }

    private void loadTaskStats() {
        DayTrackDatabase.databaseWriteExecutor.execute(() -> {
            DayTrackDatabase db = DayTrackDatabase.getDatabase(this);
            List<TaskEntity> tasks = db.taskDao().getAllTasks();
            List<TaskOccurrenceEntity> occs = db.taskOccurrenceDao().getAllOccurrences();

            int total = tasks != null ? tasks.size() : 0;
            int completed = 0;
            if (occs != null && !occs.isEmpty()) {
                for (TaskOccurrenceEntity occ : occs) {
                    if ("Completed".equalsIgnoreCase(occ.getStatus())) completed++;
                }
            } else if (tasks != null) {
                for (TaskEntity t : tasks) {
                    if ("Completed".equalsIgnoreCase(t.getStatus())) completed++;
                }
            }

            final int finalTotal = total;
            final int finalCompleted = completed;
            runOnUiThread(() -> {
                if (binding == null) return;
                binding.tvProfileTotalTasks.setText(String.valueOf(finalTotal));
                binding.tvProfileDoneTasks.setText(String.valueOf(finalCompleted));
            });
        });
    }

    private void saveProfile() {
        String name = binding.etProfileName.getText() != null
                ? binding.etProfileName.getText().toString().trim() : "";
        String email = binding.etProfileEmail.getText() != null
                ? binding.etProfileEmail.getText().toString().trim() : "";
        String phone = binding.etProfilePhone.getText() != null
                ? binding.etProfilePhone.getText().toString().trim() : "";
        String role = binding.etProfileRole.getText() != null
                ? binding.etProfileRole.getText().toString().trim() : "";
        String bio = binding.etProfileBio.getText() != null
                ? binding.etProfileBio.getText().toString().trim() : "";

        if (!TextUtils.isEmpty(email) && !android.util.Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            binding.etProfileEmail.setError("Enter a valid email address");
            binding.etProfileEmail.requestFocus();
            return;
        }

        profilePrefs.edit()
                .putString(KEY_FULL_NAME, name)
                .putString(KEY_EMAIL, email)
                .putString(KEY_PHONE, phone)
                .putString(KEY_ROLE, role)
                .putInt(KEY_DAILY_GOAL, dailyGoal)
                .putString(KEY_BIO, bio)
                .apply();

        Toast.makeText(this, "Profile saved", Toast.LENGTH_SHORT).show();
        finish();
    }

    public static String computeInitials(String fullName) {
        if (TextUtils.isEmpty(fullName)) return "DT";
        String[] parts = fullName.trim().split("\\s+");
        if (parts.length == 1) {
            return parts[0].substring(0, 1).toUpperCase();
        }
        return (parts[0].substring(0, 1) + parts[parts.length - 1].substring(0, 1)).toUpperCase();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        binding = null;
    }
}
