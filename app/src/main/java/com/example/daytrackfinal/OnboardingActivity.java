package com.example.daytrackfinal;

import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Build;
import android.os.Bundle;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.OvershootInterpolator;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.view.WindowCompat;

import com.example.daytrackfinal.databinding.ActivityOnboardingBinding;
import com.example.daytrackfinal.ui.InsetsHelper;

public class OnboardingActivity extends AppCompatActivity {

    private ActivityOnboardingBinding binding;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        WindowCompat.setDecorFitsSystemWindows(getWindow(), false);

        binding = ActivityOnboardingBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        InsetsHelper.applyBottomPaddingInset(binding.onboardingRoot);

        setupListeners();
        prepareInitialAnimationState();
        playEntranceAnimation();
    }

    private void setupListeners() {
        binding.btnGetStarted.setOnClickListener(v -> completeOnboardingAndProceed());
        binding.btnSkip.setOnClickListener(v -> completeOnboardingAndProceed());
    }

    private void prepareInitialAnimationState() {
        binding.layoutTopBar.setAlpha(0f);
        binding.layoutTopBar.setTranslationY(-20f);

        binding.ivIllustration.setAlpha(0f);
        binding.ivIllustration.setScaleX(0.85f);
        binding.ivIllustration.setScaleY(0.85f);

        binding.tvTitlePart1.setAlpha(0f);
        binding.tvTitlePart1.setTranslationY(20f);

        binding.tvTitlePart2.setAlpha(0f);
        binding.tvTitlePart2.setTranslationY(20f);

        binding.ivTitleUnderline.setAlpha(0f);
        binding.ivTitleUnderline.setScaleX(0.4f);

        binding.tvDescription.setAlpha(0f);
        binding.tvDescription.setTranslationY(20f);

        binding.layoutFeatures.setAlpha(0f);
        binding.layoutFeatures.setTranslationY(25f);

        binding.layoutIndicators.setAlpha(0f);

        binding.layoutBottomBar.setAlpha(0f);
        binding.layoutBottomBar.setTranslationY(40f);
    }

    private void playEntranceAnimation() {
        DecelerateInterpolator decelerate = new DecelerateInterpolator();

        // 1. Top Bar slide-down and fade-in
        binding.layoutTopBar.animate()
                .alpha(1f)
                .translationY(0f)
                .setDuration(500)
                .setInterpolator(decelerate)
                .start();

        // 2. Central 3D Stage Illustration zoom-in with slight overshoot
        binding.ivIllustration.animate()
                .alpha(1f)
                .scaleX(1f)
                .scaleY(1f)
                .setStartDelay(150)
                .setDuration(700)
                .setInterpolator(new OvershootInterpolator(1.05f))
                .start();

        // 3. Headline Part 1 & Part 2 slide-up and fade-in
        binding.tvTitlePart1.animate()
                .alpha(1f)
                .translationY(0f)
                .setStartDelay(300)
                .setDuration(500)
                .setInterpolator(decelerate)
                .start();

        binding.tvTitlePart2.animate()
                .alpha(1f)
                .translationY(0f)
                .setStartDelay(350)
                .setDuration(500)
                .setInterpolator(decelerate)
                .start();

        // 4. Underline curve expand
        binding.ivTitleUnderline.animate()
                .alpha(1f)
                .scaleX(1f)
                .setStartDelay(450)
                .setDuration(400)
                .setInterpolator(decelerate)
                .start();

        // 5. Subtitle description
        binding.tvDescription.animate()
                .alpha(1f)
                .translationY(0f)
                .setStartDelay(500)
                .setDuration(500)
                .setInterpolator(decelerate)
                .start();

        // 6. 3 Feature cards
        binding.layoutFeatures.animate()
                .alpha(1f)
                .translationY(0f)
                .setStartDelay(600)
                .setDuration(500)
                .setInterpolator(decelerate)
                .start();

        // 7. Indicators
        binding.layoutIndicators.animate()
                .alpha(1f)
                .setStartDelay(700)
                .setDuration(400)
                .start();

        // 8. "Get Started" floating button
        binding.layoutBottomBar.animate()
                .alpha(1f)
                .translationY(0f)
                .setStartDelay(750)
                .setDuration(500)
                .setInterpolator(decelerate)
                .start();
    }

    @SuppressWarnings("deprecation")
    private void completeOnboardingAndProceed() {
        SharedPreferences prefs = getSharedPreferences(SplashActivity.PREF_NAME, MODE_PRIVATE);
        prefs.edit().putBoolean(SplashActivity.KEY_ONBOARDING_COMPLETED, true).apply();

        Intent intent = new Intent(OnboardingActivity.this, MainActivity.class);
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
        if (binding != null) {
            binding.layoutTopBar.animate().cancel();
            binding.ivIllustration.animate().cancel();
            binding.tvTitlePart1.animate().cancel();
            binding.tvTitlePart2.animate().cancel();
            binding.ivTitleUnderline.animate().cancel();
            binding.tvDescription.animate().cancel();
            binding.layoutFeatures.animate().cancel();
            binding.layoutIndicators.animate().cancel();
            binding.layoutBottomBar.animate().cancel();
            binding = null;
        }
    }
}
