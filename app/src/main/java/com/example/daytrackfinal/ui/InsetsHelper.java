package com.example.daytrackfinal.ui;

import android.view.View;
import android.view.ViewGroup;

import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.example.daytrackfinal.R;

/**
 * InsetsHelper.java
 * Ensures edge-to-edge bottom navigation footers, filter bars, and scrollable action buttons
 * sit cleanly above Android 3-button or gesture navigation bars without overlapping system buttons.
 */
public final class InsetsHelper {

    private InsetsHelper() {
    }

    /**
     * Expands a bottom footer / navigation bar smoothly to absorb the system navigationBar inset
     * while keeping all icons & labels centered cleanly above the system buttons.
     */
    public static void applyFooterInsets(View footer) {
        if (footer == null) return;
        final ViewGroup.LayoutParams initLp = footer.getLayoutParams();
        final int baseHeight = initLp != null ? initLp.height : ViewGroup.LayoutParams.WRAP_CONTENT;
        final int basePadBottom = footer.getPaddingBottom();

        footer.setTag(R.id.tag_inset_base_height, baseHeight);
        footer.setTag(R.id.tag_inset_base_pad_bottom, basePadBottom);

        ViewCompat.setOnApplyWindowInsetsListener(footer, (v, insets) -> {
            Insets navBars = insets.getInsets(WindowInsetsCompat.Type.navigationBars());
            Object hTag = v.getTag(R.id.tag_inset_base_height);
            Object pTag = v.getTag(R.id.tag_inset_base_pad_bottom);
            int origHeight = hTag instanceof Integer ? (Integer) hTag : ViewGroup.LayoutParams.WRAP_CONTENT;
            int origPad = pTag instanceof Integer ? (Integer) pTag : 0;

            ViewGroup.LayoutParams lp = v.getLayoutParams();
            if (lp != null && origHeight > 0) {
                lp.height = origHeight + navBars.bottom;
                v.setLayoutParams(lp);
            }
            v.setPadding(v.getPaddingLeft(), v.getPaddingTop(), v.getPaddingRight(), origPad + navBars.bottom);
            return insets;
        });
        ViewCompat.requestApplyInsets(footer);
    }

    /**
     * Adds system navigation bar bottom inset as bottom padding to a scrolling content container
     * so bottom action buttons are never clipped behind system navigation buttons.
     */
    public static void applyBottomPaddingInset(View target) {
        if (target == null) return;
        target.setTag(R.id.tag_inset_base_pad_bottom, target.getPaddingBottom());
        ViewCompat.setOnApplyWindowInsetsListener(target, (v, insets) -> {
            Insets navBars = insets.getInsets(WindowInsetsCompat.Type.navigationBars());
            Object pTag = v.getTag(R.id.tag_inset_base_pad_bottom);
            int origPad = pTag instanceof Integer ? (Integer) pTag : 0;
            v.setPadding(v.getPaddingLeft(), v.getPaddingTop(), v.getPaddingRight(), origPad + navBars.bottom);
            return insets;
        });
        ViewCompat.requestApplyInsets(target);
    }

    /**
     * Ensures a pinned top header stays clear of the device status bar without shrinking existing padding.
     */
    public static void applyMinTopPaddingInset(View header) {
        if (header == null) return;
        header.setTag(R.id.tag_inset_base_pad_top, header.getPaddingTop());
        ViewCompat.setOnApplyWindowInsetsListener(header, (v, insets) -> {
            Insets statusBars = insets.getInsets(WindowInsetsCompat.Type.statusBars());
            Object tTag = v.getTag(R.id.tag_inset_base_pad_top);
            int origTop = tTag instanceof Integer ? (Integer) tTag : 0;
            int minTop = statusBars.top + dpToPx(v, 10);
            v.setPadding(v.getPaddingLeft(), Math.max(origTop, minTop), v.getPaddingRight(), v.getPaddingBottom());
            return insets;
        });
        ViewCompat.requestApplyInsets(header);
    }

    private static int dpToPx(View v, int dp) {
        return Math.round(dp * v.getResources().getDisplayMetrics().density);
    }
}
