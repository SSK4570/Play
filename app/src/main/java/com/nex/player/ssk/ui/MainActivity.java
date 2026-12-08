package com.nex.player.ssk.ui;

import android.app.Dialog;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import com.nex.player.ssk.R;
import com.nex.player.ssk.provider.AddProviderActivity;
import com.nex.player.ssk.utils.AppPrefs;
import com.nex.player.ssk.utils.ThemeManager;

public class MainActivity extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        setupToolbar();
        setupCenterClick();
        setupBottomButtons();
        updateCacheBadge();
        ThemeManager.applyHome(this);
    }

    @Override
    protected void onResume() {
        super.onResume();
        updateCacheBadge();
        ThemeManager.applyHome(this);
    }

    private void setupToolbar() {
        findViewById(R.id.btnSearch).setOnClickListener(v -> openChannelList(true));
        findViewById(R.id.btnLiveStream).setOnClickListener(v -> handleLiveStream());
        findViewById(R.id.btnSettings).setOnClickListener(v ->
                startActivity(new Intent(this, SettingsActivity.class)));
        findViewById(R.id.btnPower).setOnClickListener(v -> finishAffinity());
    }

    private void setupCenterClick() {
        View center = findViewById(R.id.ivLiveStreamIcon);
        View label = findViewById(R.id.tvLiveStream);
        View.OnClickListener cl = v -> handleLiveStream();
        center.setOnClickListener(cl);
        label.setOnClickListener(cl);
        View explore = findViewById(R.id.btnExploreChannels);
        if (explore != null) explore.setOnClickListener(cl);
    }

    private void setupBottomButtons() {
        findViewById(R.id.btnBottomSearch).setOnClickListener(v -> openChannelList(true));
        findViewById(R.id.btnBottomSettings).setOnClickListener(v ->
                startActivity(new Intent(this, SettingsActivity.class)));
    }

    private void handleLiveStream() {
        // Explore Channels: open the provider setup directly when no playlist exists.
        if (!AppPrefs.get(this).hasProviders()) {
            startActivity(new Intent(this, AddProviderActivity.class));
        } else {
            openChannelList(false);
        }
    }

    private void openChannelList(boolean searchMode) {
        if (!AppPrefs.get(this).hasProviders()) {
            showNoProviderDialog();
            return;
        }
        Intent intent = new Intent(this, ChannelListActivity.class);
        intent.putExtra("search_mode", searchMode);
        startActivity(intent);
    }

    private void showNoProviderDialog() {
        Dialog dialog = new Dialog(this, R.style.NexDialog);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        dialog.setContentView(R.layout.dialog_no_provider);
        dialog.getWindow().setLayout(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.WRAP_CONTENT
        );
        dialog.getWindow().setBackgroundDrawableResource(android.R.color.transparent);

        dialog.findViewById(R.id.btnConfigureProvider).setOnClickListener(v -> {
            dialog.dismiss();
            startActivity(new Intent(this, AddProviderActivity.class));
        });

        dialog.show();
    }

    private void updateCacheBadge() {
        // FROM CACHE badge removed — no longer shown
    }
}
