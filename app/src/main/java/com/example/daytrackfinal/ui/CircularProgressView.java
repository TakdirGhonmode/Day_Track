package com.example.daytrackfinal.ui;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.View;
import android.view.animation.DecelerateInterpolator;

import androidx.annotation.Nullable;

public class CircularProgressView extends View {

    private Paint backgroundPaint;
    private Paint progressPaint;
    private RectF arcBounds;
    private float strokeWidth = 26f;
    private int progress = 0;
    private float animatedSweepAngle = 0f;

    public CircularProgressView(Context context) {
        super(context);
        init();
    }

    public CircularProgressView(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        init();
    }

    public CircularProgressView(Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        init();
    }

    private void init() {
        backgroundPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        backgroundPaint.setStyle(Paint.Style.STROKE);
        backgroundPaint.setStrokeWidth(strokeWidth);
        backgroundPaint.setColor(Color.parseColor("#1C3326")); // subtle dark green track

        progressPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        progressPaint.setStyle(Paint.Style.STROKE);
        progressPaint.setStrokeWidth(strokeWidth);
        progressPaint.setStrokeCap(Paint.Cap.ROUND);
        progressPaint.setColor(Color.parseColor("#4ADE80")); // primary accent green

        arcBounds = new RectF();
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        float padding = strokeWidth / 2f + 4f;
        arcBounds.set(padding, padding, w - padding, h - padding);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        // Draw background full circle
        canvas.drawOval(arcBounds, backgroundPaint);

        // Draw progress arc starting at 12 o'clock (-90 degrees)
        if (animatedSweepAngle > 0) {
            canvas.drawArc(arcBounds, -90f, animatedSweepAngle, false, progressPaint);
        }
    }

    public void setProgress(int newProgress) {
        this.progress = Math.max(0, Math.min(100, newProgress));
        float targetSweep = (this.progress / 100f) * 360f;

        ValueAnimator animator = ValueAnimator.ofFloat(animatedSweepAngle, targetSweep);
        animator.setDuration(900);
        animator.setInterpolator(new DecelerateInterpolator());
        animator.addUpdateListener(animation -> {
            animatedSweepAngle = (float) animation.getAnimatedValue();
            invalidate();
        });
        animator.start();
    }

    public int getProgress() {
        return progress;
    }
}
