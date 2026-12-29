package com.example.daytrackfinal;

import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.OvershootInterpolator;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.view.WindowCompat;

import com.example.daytrackfinal.databinding.ActivitySplashBinding;

public class SplashActivity extends AppCompatActivity {

    public static final String PREF_NAME = "daytrack_prefs";
    public static final String KEY_ONBOARDING_COMPLETED = "key_onboarding_completed";
    private static final int SPLASH_DELAY_MS = 2500;

    private ActivitySplashBinding binding;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable navigationRunnable = this::proceedToNextScreen;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        WindowCompat.setDecorFitsSystemWindows(getWindow(), false);

        binding = ActivitySplashBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        prepareInitialAnimationState();
        startSplashAnimations();

        handler.postDelayed(navigationRunnable, SPLASH_DELAY_MS);
    }

    private void prepareInitialAnimationState() {
        // Waves
        binding.ivTopWaves.setAlpha(0f);
        binding.ivTopWaves.setScaleX(0.92f);
        binding.ivTopWaves.setScaleY(0.92f);

        binding.ivBottomWaves.setAlpha(0f);
        binding.ivBottomWaves.setScaleX(0.92f);
        binding.ivBottomWaves.setScaleY(0.92f);

        // Logo & Glow
        binding.ivLogo.setAlpha(0f);
        binding.ivLogo.setScaleX(0.7f);
        binding.ivLogo.setScaleY(0.7f);

        binding.ivLogoGlow.setAlpha(0f);
        binding.ivLogoGlow.setScaleX(0.6f);
        binding.ivLogoGlow.setScaleY(0.6f);

        // Brand name & tagline
        binding.layoutBrandName.setAlpha(0f);
        binding.layoutBrandName.setTranslationY(35f);

        binding.tvTagline.setAlpha(0f);
        binding.tvTagline.setTranslationY(22f);

        // Divider
        binding.ivDivider.setAlpha(0f);
        binding.ivDivider.setScaleX(0.5f);

        // Progress spinner
        binding.progressSplash.setAlpha(0f);
    }

    private void startSplashAnimations() {
        DecelerateInterpolator decelerate = new DecelerateInterpolator();

        // 1. Fluid decorative background waves gentle fade & settle
        binding.ivTopWaves.animate()
                .alpha(1f)
                .scaleX(1f)
                .scaleY(1f)
                .setDuration(1000)
                .setInterpolator(decelerate)
                .start();

        binding.ivBottomWaves.animate()
                .alpha(1f)
                .scaleX(1f)
                .scaleY(1f)
                .setDuration(1000)
                .setInterpolator(decelerate)
                .start();

        // 2. Central Logo scale-up with slight overshoot & glow expansion
        binding.ivLogo.animate()
                .alpha(1f)
                .scaleX(1f)
                .scaleY(1f)
                .setDuration(850)
                .setInterpolator(new OvershootInterpolator(1.15f))
                .start();

        binding.ivLogoGlow.animate()
                .alpha(0.75f)
                .scaleX(1.15f)
                .scaleY(1.15f)
                .setDuration(950)
                .setInterpolator(decelerate)
                .start();

        // 3. Brand name slide-up and fade-in
        binding.layoutBrandName.animate()
                .alpha(1f)
                .translationY(0f)
                .setStartDelay(350)
                .setDuration(600)
                .setInterpolator(decelerate)
                .start();

        // 4. Tagline fade-in and slide-up
        binding.tvTagline.animate()
                .alpha(1f)
                .translationY(0f)
                .setStartDelay(500)
                .setDuration(600)
                .setInterpolator(decelerate)
                .start();

        // 5. Decorative divider expand and fade-in
        binding.ivDivider.animate()
                .alpha(1f)
                .scaleX(1f)
                .setStartDelay(650)
                .setDuration(500)
                .setInterpolator(decelerate)
                .start();

        // 6. Minimal circular green loading indicator fade-in
        binding.progressSplash.animate()
                .alpha(1f)
                .setStartDelay(850)
                .setDuration(450)
                .start();
    }

    @SuppressWarnings("deprecation")
    private void proceedToNextScreen() {
        if (isFinishing() || isDestroyed()) {
            return;
        }

        SharedPreferences prefs = getSharedPreferences(PREF_NAME, MODE_PRIVATE);
        boolean isOnboardingCompleted = prefs.getBoolean(KEY_ONBOARDING_COMPLETED, false);

        Intent intent;
        if (isOnboardingCompleted) {
            intent = new Intent(SplashActivity.this, MainActivity.class);
        } else {
            intent = new Intent(SplashActivity.this, OnboardingActivity.class);
        }

        startActivity(intent);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            overrideActivityTransition(OVERRIDE_TRANSITION_OPEN, android.R.anim.fade_in, android.R.anim.fade_out);
        } else {
            overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out);
        }
        finish();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        handler.removeCallbacks(navigationRunnable);
        if (binding != null) {
            binding.ivTopWaves.animate().cancel();
            binding.ivBottomWaves.animate().cancel();
            binding.ivLogo.animate().cancel();
            binding.ivLogoGlow.animate().cancel();
            binding.layoutBrandName.animate().cancel();
            binding.tvTagline.animate().cancel();
            binding.ivDivider.animate().cancel();
            binding.progressSplash.animate().cancel();
            binding = null;
        }
    }
}
