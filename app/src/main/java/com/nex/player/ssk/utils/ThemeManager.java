package com.nex.player.ssk.utils;

import android.app.Activity;
import android.graphics.Color;
import android.content.res.ColorStateList;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.graphics.drawable.StateListDrawable;
import android.view.View;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.core.graphics.ColorUtils;
import androidx.core.view.WindowCompat;

import com.nex.player.ssk.R;

/** Runtime theme palette. Keeps the selected accent in sync without requiring an app restart. */
public final class ThemeManager {
    private ThemeManager() {}

    public static final class Palette {
        public final int accent, accentDark, accentSoft, background, toolbar, card, text, muted;
        Palette(int a, int d, int s, int bg, int tb, int c, int t, int m) {
            accent=a; accentDark=d; accentSoft=s; background=bg; toolbar=tb; card=c; text=t; muted=m;
        }
    }

    /** Click / focus feedback in the app theme colour (never the system's yellow highlight). */
    public static Drawable accentRipple(int accent) {
        return new RippleDrawable(ColorStateList.valueOf(ColorUtils.setAlphaComponent(accent, 95)),
                null, new ColorDrawable(Color.WHITE));
    }

    /** Rounded card: themed outline + tint when focused (D-pad / Android TV) or pressed. */
    public static Drawable focusCard(int fill, int accent, int radiusDp, float density) {
        float r = radiusDp * density;
        GradientDrawable normal = new GradientDrawable();
        normal.setColor(fill); normal.setCornerRadius(r);
        GradientDrawable on = new GradientDrawable();
        on.setColor(ColorUtils.blendARGB(fill, accent, 0.28f)); on.setCornerRadius(r);
        on.setStroke((int) Math.max(2, 3 * density), accent);
        StateListDrawable sl = new StateListDrawable();
        sl.addState(new int[]{android.R.attr.state_focused}, on);
        sl.addState(new int[]{android.R.attr.state_pressed}, on);
        sl.addState(new int[]{}, normal);
        return sl;
    }

    public static Palette get(android.content.Context activity) {
        String key = AppPrefs.get(activity).getTheme();
        if (AppPrefs.THEME_DARK_YELLOW.equals(key))
            return new Palette(Color.rgb(255,190,45), Color.rgb(205,135,15), 0xFF3D3020,
                    0xFF090B10, 0xFF10131B, 0xFF171C26, Color.WHITE, 0xFFADB4C2);
        if (AppPrefs.THEME_DARK_PURPLE.equals(key))
            return new Palette(Color.rgb(176,115,255), Color.rgb(116,66,190), 0xFF322344,
                    0xFF090A11, 0xFF10111B, 0xFF191A28, Color.WHITE, 0xFFADB0C4);
        if (AppPrefs.THEME_DARK_BLUE.equals(key))
            return new Palette(Color.rgb(65,157,255), Color.rgb(35,100,190), 0xFF1B3049,
                    0xFF080B11, 0xFF0D1420, 0xFF151E2B, Color.WHITE, 0xFFADB8C8);
        return new Palette(Color.rgb(239,72,101), Color.rgb(190,30,64), 0xFF3A1D2A,
                0xFF080A10, 0xFF0D1018, 0xFF171B25, Color.WHITE, 0xFFA5ACBA);
    }

    public static void applyHome(Activity activity) {
        Palette p = get(activity);
        activity.getWindow().setStatusBarColor(p.toolbar);
        activity.getWindow().setNavigationBarColor(p.background);
        View root = activity.findViewById(R.id.homeRoot);
        if (root == null) return;
        root.setBackgroundColor(p.background);
        View toolbar = activity.findViewById(R.id.toolbar);
        if (toolbar != null) toolbar.setBackgroundColor(p.toolbar);
        View hero = activity.findViewById(R.id.liveHeroCard);
        if (hero != null) hero.setBackground(gradient(p.accentSoft, 0xFF171B25, p.accent));
        View cta = activity.findViewById(R.id.btnExploreChannels);
        if (cta != null) cta.setBackground(roundedGradient(p.accent, p.accentDark, 28));
        View iconBg = activity.findViewById(R.id.ivLiveStreamIcon);
        if (iconBg != null && iconBg.getParent() instanceof View) {
            ((View) iconBg.getParent()).setBackground(rounded(p.accentSoft, 22));
        }
        int[] iconIds = {R.id.btnBottomSearch, R.id.btnBottomSettings, R.id.btnSearch,
                R.id.btnLiveStream, R.id.btnSettings, R.id.btnPower};
        for (int id : iconIds) {
            View v = activity.findViewById(id);
            if (v != null && id != R.id.btnBottomSearch && id != R.id.btnBottomSettings)
                v.setBackground(rounded(p.card, 15));
            else if (v != null) v.setBackground(stroked(p.card, ColorUtils.setAlphaComponent(p.accent, 55), 22));
        }
        tint(activity.findViewById(R.id.ivLiveStreamIcon), Color.WHITE);
        tint(activity.findViewById(R.id.btnSearch), Color.WHITE);
        tint(activity.findViewById(R.id.btnLiveStream), Color.WHITE);
        tint(activity.findViewById(R.id.btnSettings), Color.WHITE);
        tint(activity.findViewById(R.id.btnPower), p.muted);
        View searchCard = activity.findViewById(R.id.btnBottomSearch);
        View prefCard = activity.findViewById(R.id.btnBottomSettings);
        if (searchCard != null) tintFirstImage(searchCard, p.accent);
        if (prefCard != null) tintFirstImage(prefCard, p.accent);
        TextView welcome = activity.findViewById(R.id.tvWelcomeAccent);
        if (welcome != null) welcome.setTextColor(p.accent);
    }

    /** Apply the selected palette to the Settings screen as well as system bars. */
    public static void applySettings(Activity activity) {
        Palette p = get(activity);
        applySystemBars(activity);
        View root = activity.findViewById(R.id.settingsRoot);
        if (root != null) root.setBackgroundColor(p.background);
        View toolbar = activity.findViewById(R.id.settingsToolbar);
        if (toolbar != null) toolbar.setBackgroundColor(p.toolbar);
        View themeRow = activity.findViewById(R.id.rowVisualStyle);
        if (themeRow != null) {
            themeRow.setBackground(rounded(p.card, 12));
            if (TvUtil.isTv(activity)) TvUtil.focusify(p.accent, 12, false, themeRow);
            else { if (android.os.Build.VERSION.SDK_INT >= 23) themeRow.setForeground(accentRipple(p.accent)); themeRow.setFocusable(true); }
        }
        View addBtn = activity.findViewById(R.id.btnAddProvider);
        if (addBtn != null) {
            addBtn.setBackground(roundedGradient(p.accent, p.accentDark, 0));
            if (TvUtil.isTv(activity)) TvUtil.focusify(Color.WHITE, 0, false, addBtn);
            else { if (android.os.Build.VERSION.SDK_INT >= 23) addBtn.setForeground(accentRipple(Color.WHITE)); addBtn.setFocusable(true); }
        }
        TextView subtitle = activity.findViewById(R.id.tvThemeSubtitle);
        if (subtitle != null) subtitle.setTextColor(p.accent);
        // Accent-colored section labels and setting icons follow the chosen palette.
        if (root instanceof android.view.ViewGroup) applySettingsChildren((android.view.ViewGroup) root, p);
    }

    private static void applySettingsChildren(android.view.ViewGroup group, Palette p) {
        for (int i = 0; i < group.getChildCount(); i++) {
            View child = group.getChildAt(i);
            if (child instanceof TextView) {
                TextView tv = (TextView) child;
                CharSequence label = tv.getText();
                if (label != null) {
                    String value = label.toString().trim();
                    android.content.Context c = group.getContext();
                    int[] sectionIds = {R.string.t_visual_style, R.string.t_player, R.string.t_about,
                            R.string.t_provider, R.string.t_epg_teleguide};
                    boolean section = value.equalsIgnoreCase("EPG") || value.equalsIgnoreCase("PROVIDERS");
                    for (int id : sectionIds) if (value.equalsIgnoreCase(c.getString(id))) section = true;
                    if (section) tv.setTextColor(p.accent);
                }
            }
            if (child instanceof android.widget.Switch) {
                android.widget.Switch sw = (android.widget.Switch) child;
                android.content.res.ColorStateList thumb = new android.content.res.ColorStateList(
                        new int[][] { new int[] { android.R.attr.state_checked }, new int[] {} },
                        new int[] { p.accent, 0xFF777777 });
                android.content.res.ColorStateList track = new android.content.res.ColorStateList(
                        new int[][] { new int[] { android.R.attr.state_checked }, new int[] {} },
                        new int[] { ColorUtils.setAlphaComponent(p.accent, 110), 0xFF444444 });
                sw.setThumbTintList(thumb);
                sw.setTrackTintList(track);
            }
            if (child instanceof android.view.ViewGroup) applySettingsChildren((android.view.ViewGroup) child, p);
        }
    }

    public static void applySystemBars(Activity activity) {
        Palette p = get(activity);
        activity.getWindow().setStatusBarColor(p.toolbar);
        activity.getWindow().setNavigationBarColor(p.background);
    }

    private static void tint(View v, int color) {
        if (v instanceof ImageView) ((ImageView)v).setColorFilter(color);
    }
    private static void tintFirstImage(View parent, int color) {
        if (parent instanceof android.view.ViewGroup) {
            android.view.ViewGroup group = (android.view.ViewGroup) parent;
            for (int i=0; i<group.getChildCount(); i++) {
                View child = group.getChildAt(i);
                if (child instanceof ImageView) { ((ImageView)child).setColorFilter(color); return; }
            }
        }
    }
    private static GradientDrawable rounded(int color, int radius) {
        GradientDrawable d = new GradientDrawable(); d.setColor(color); d.setCornerRadius(radius * 2f); return d;
    }
    private static GradientDrawable stroked(int color, int stroke, int radius) {
        GradientDrawable d = rounded(color, radius); d.setStroke(2, stroke); return d;
    }
    private static GradientDrawable gradient(int start, int end, int stroke) {
        GradientDrawable d = new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, new int[]{start, end});
        d.setCornerRadius(30f); d.setStroke(2, ColorUtils.setAlphaComponent(stroke, 95)); return d;
    }
    private static GradientDrawable roundedGradient(int start, int end, int radius) {
        GradientDrawable d = new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, new int[]{start, end});
        d.setCornerRadius(radius * 2f); return d;
    }
}
