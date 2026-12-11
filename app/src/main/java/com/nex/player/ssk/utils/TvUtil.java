package com.nex.player.ssk.utils;

import android.app.Activity;
import android.app.UiModeManager;
import android.content.Context;
import android.content.pm.ActivityInfo;
import android.content.pm.PackageManager;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.os.Build;
import android.view.View;

import androidx.core.graphics.ColorUtils;

/** Android TV helpers: detection, orientation and a visible D-pad focus look in the theme colour. */
public final class TvUtil {
    private TvUtil() {}

    public static boolean isTv(Context c) {
        UiModeManager um = (UiModeManager) c.getSystemService(Context.UI_MODE_SERVICE);
        if (um != null && um.getCurrentModeType() == Configuration.UI_MODE_TYPE_TELEVISION) return true;
        return c.getPackageManager().hasSystemFeature(PackageManager.FEATURE_LEANBACK);
    }

    /** Phones keep the portrait layout; a TV screen is always landscape. */
    public static void applyOrientation(Activity a) {
        a.setRequestedOrientation(isTv(a)
                ? ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
                : ActivityInfo.SCREEN_ORIENTATION_PORTRAIT);
    }

    /** Outline + tint shown while a view has D-pad focus. */
    public static Drawable focusRing(int accent, int radiusDp, boolean oval, float density) {
        GradientDrawable on = new GradientDrawable();
        if (oval) on.setShape(GradientDrawable.OVAL); else on.setCornerRadius(radiusDp * density);
        on.setColor(ColorUtils.setAlphaComponent(accent, 70));
        on.setStroke((int) Math.max(2, 3 * density), accent);
        GradientDrawable off = new GradientDrawable();
        if (oval) off.setShape(GradientDrawable.OVAL); else off.setCornerRadius(radiusDp * density);
        off.setColor(Color.TRANSPARENT);
        StateListDrawable sl = new StateListDrawable();
        sl.addState(new int[]{android.R.attr.state_focused}, on);
        sl.addState(new int[]{}, off);
        return sl;
    }

    /**
     * Make views focusable with a themed focus ring (TV only, so touch phones are unchanged).
     * Views are also made focusable on phones so keyboards / D-pads work everywhere.
     */
    public static void focusify(int accent, int radiusDp, boolean oval, View... views) {
        for (View v : views) {
            if (v == null) continue;
            v.setFocusable(true);
            if (!isTv(v.getContext())) continue;
            float d = v.getResources().getDisplayMetrics().density;
            if (Build.VERSION.SDK_INT >= 23) v.setForeground(focusRing(accent, radiusDp, oval, d));
            v.setOnFocusChangeListener((x, has) ->
                    x.animate().scaleX(has ? 1.03f : 1f).scaleY(has ? 1.03f : 1f).setDuration(110).start());
        }
    }
}
