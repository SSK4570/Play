package com.nex.player.ssk;

import android.app.Application;
import android.content.SharedPreferences;

import java.io.PrintWriter;
import java.io.StringWriter;

/** Saves the stack trace of any crash so the next launch can show it (and it can be reported). */
public class NexApp extends Application {
    public static final String CRASH_PREFS = "nex_crash";
    public static final String KEY_LAST = "last";

    @Override
    public void onCreate() {
        super.onCreate();
        com.nex.player.ssk.utils.LanguageManager.apply(this);   // English unless the user chose another language
        final Thread.UncaughtExceptionHandler previous = Thread.getDefaultUncaughtExceptionHandler();
        Thread.setDefaultUncaughtExceptionHandler((thread, error) -> {
            try {
                StringWriter sw = new StringWriter();
                error.printStackTrace(new PrintWriter(sw));
                SharedPreferences sp = getSharedPreferences(CRASH_PREFS, MODE_PRIVATE);
                sp.edit().putString(KEY_LAST, sw.toString()).commit();
            } catch (Throwable ignored) {}
            if (previous != null) previous.uncaughtException(thread, error);
        });
    }
}
