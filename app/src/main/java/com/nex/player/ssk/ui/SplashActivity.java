package com.nex.player.ssk.ui;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.WindowManager;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.nex.player.ssk.NexApp;
import com.nex.player.ssk.R;
import com.nex.player.ssk.utils.TvUtil;

public class SplashActivity extends AppCompatActivity {

    private boolean moved = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        TvUtil.applyOrientation(this);          // phone: portrait, TV: landscape
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN);
        setContentView(R.layout.activity_splash);

        SharedPreferences sp = getSharedPreferences(NexApp.CRASH_PREFS, MODE_PRIVATE);
        String crash = sp.getString(NexApp.KEY_LAST, null);
        if (crash != null) {
            sp.edit().remove(NexApp.KEY_LAST).apply();
            showCrash(crash);
        } else {
            new Handler(Looper.getMainLooper()).postDelayed(this::next, 2000);
        }
    }

    private void showCrash(String crash) {
        String shown = crash.length() > 2500 ? crash.substring(0, 2500) + "\n…" : crash;
        new AlertDialog.Builder(this, R.style.NexAlertDialog)
                .setTitle("The app closed unexpectedly last time")
                .setMessage(shown)
                .setCancelable(false)
                .setPositiveButton("Copy error", (d, w) -> {
                    ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
                    if (cm != null) cm.setPrimaryClip(ClipData.newPlainText("NEX PLAYER+ crash", crash));
                    Toast.makeText(this, "Copied — paste it to the developer", Toast.LENGTH_LONG).show();
                    next();
                })
                .setNegativeButton("Continue", (d, w) -> next())
                .show();
    }

    /** Phones open the phone home screen, Android TV opens the TV screen. */
    private void next() {
        if (moved || isFinishing()) return;
        moved = true;
        startActivity(new Intent(this, TvUtil.isTv(this) ? TvMainActivity.class : MainActivity.class));
        finish();
    }
}
