package com.nex.player.ssk.utils;

import android.content.Context;

import androidx.appcompat.app.AppCompatDelegate;
import androidx.core.os.LocaleListCompat;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/** App language: English by default; the user can pick any language (translated ones switch the app text). */
public final class LanguageManager {
    private LanguageManager() {}

    public static final String DEFAULT = "en";

    /** Languages the app text is translated into. Other languages fall back to English text. */
    private static final Set<String> TRANSLATED = new HashSet<>(
            Arrays.asList("en", "hi", "es", "fr", "ar", "pt", "ru", "bn", "ur", "id", "tr"));

    public static final class Lang {
        public final String code, nativeName, englishName;
        public final boolean translated;
        Lang(String code, String nativeName, String englishName, boolean translated) {
            this.code = code; this.nativeName = nativeName;
            this.englishName = englishName; this.translated = translated;
        }
    }

    private static String normalize(String c) {
        if ("iw".equals(c)) return "he";
        if ("in".equals(c)) return "id";
        if ("ji".equals(c)) return "yi";
        return c;
    }

    private static String cap(String s) {
        return s.isEmpty() ? s : s.substring(0, 1).toUpperCase(Locale.ROOT) + s.substring(1);
    }

    /** Apply the saved language (call at app start and after the user changes it). */
    public static void apply(Context ctx) {
        String code = AppPrefs.get(ctx).getLanguage();
        AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(code));
    }

    public static String displayName(String code) {
        Locale l = new Locale(code);
        String n = l.getDisplayLanguage(l);
        return n == null || n.isEmpty() ? code : cap(n);
    }

    /** Every language Android knows about, English first, then translated ones, then A–Z. */
    public static List<Lang> all() {
        Set<String> seen = new HashSet<>();
        List<Lang> out = new ArrayList<>();
        for (String raw : Locale.getISOLanguages()) {
            String code = normalize(raw);
            if (!seen.add(code)) continue;
            Locale l = new Locale(code);
            String en = l.getDisplayLanguage(Locale.ENGLISH);
            if (en == null || en.isEmpty() || en.equalsIgnoreCase(code)) continue;
            String nat = l.getDisplayLanguage(l);
            if (nat == null || nat.isEmpty()) nat = en;
            out.add(new Lang(code, cap(nat), en, TRANSLATED.contains(code)));
        }
        Collections.sort(out, (a, b) -> {
            if (a.code.equals(DEFAULT)) return -1;
            if (b.code.equals(DEFAULT)) return 1;
            if (a.translated != b.translated) return a.translated ? -1 : 1;
            return a.englishName.compareToIgnoreCase(b.englishName);
        });
        return out;
    }
}
