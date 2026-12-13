package com.nex.player.ssk.ui;

import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.KeyEvent;
import android.view.View;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.nex.player.ssk.R;
import com.nex.player.ssk.player.PlayerActivity;
import com.nex.player.ssk.provider.AddProviderActivity;
import com.nex.player.ssk.provider.ChannelCache;
import com.nex.player.ssk.provider.EpgParser;
import com.nex.player.ssk.provider.PlaylistLoader;
import com.nex.player.ssk.utils.AppPrefs;
import com.nex.player.ssk.utils.Channel;
import com.nex.player.ssk.utils.M3UParser;
import com.nex.player.ssk.utils.Provider;
import com.nex.player.ssk.utils.ThemeManager;
import com.nex.player.ssk.utils.TvUtil;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Android TV home. Everything is reachable with a remote (D-pad + OK + Back):
 * pick a group, pick a channel, play it, add a provider, open settings.
 * All playlists that are switched on are loaded together.
 */
public class TvMainActivity extends AppCompatActivity {

    private static final String GROUP_ALL    = "All Channels";
    private static final String GROUP_RECENT = "Recent";

    private RecyclerView  rvGroups, rvChannels;
    private ProgressBar   progressBar;
    private View          tvCategoryHeader, tvToolbar, tvRoot;
    private TextView      tvCategoryHeaderText, tvAppTitle, tvPlaylistInfo, tvEmpty;
    private TextView      btnAdd, btnRefresh, btnSettings;

    private GroupAdapter   groupAdapter;
    private ChannelAdapter channelAdapter;

    private List<Channel>              allChannels     = new ArrayList<>();
    private Map<String, List<Channel>> groupedChannels = new LinkedHashMap<>();
    private String                     currentGroup    = null;
    private String                     loadedSignature = null;

    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final Handler         handler  = new Handler(Looper.getMainLooper());

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_tv_main);

        tvRoot               = findViewById(R.id.tvRoot);
        tvToolbar            = findViewById(R.id.tvToolbar);
        rvGroups             = findViewById(R.id.rvGroups);
        rvChannels           = findViewById(R.id.rvChannels);
        progressBar          = findViewById(R.id.progressBar);
        tvCategoryHeader     = findViewById(R.id.tvCategoryHeader);
        tvCategoryHeaderText = findViewById(R.id.tvCategoryHeaderText);
        tvAppTitle           = findViewById(R.id.tvAppTitle);
        tvPlaylistInfo       = findViewById(R.id.tvPlaylistInfo);
        tvEmpty              = findViewById(R.id.tvEmpty);
        btnAdd               = findViewById(R.id.btnTvAdd);
        btnRefresh           = findViewById(R.id.btnTvRefresh);
        btnSettings          = findViewById(R.id.btnTvSettings);

        tvCategoryHeader.setOnClickListener(v -> showGroupList());
        btnAdd.setOnClickListener(v -> startActivity(new Intent(this, AddProviderActivity.class)));
        btnSettings.setOnClickListener(v -> startActivity(new Intent(this, SettingsActivity.class)));
        btnRefresh.setOnClickListener(v -> refreshChannels());

        rvGroups.setLayoutManager(new LinearLayoutManager(this));
        rvChannels.setLayoutManager(new LinearLayoutManager(this));

        groupAdapter = new GroupAdapter(new ArrayList<>(), new HashMap<>(), group -> {
            currentGroup = group;
            showChannelsForGroup(group);
        });
        rvGroups.setAdapter(groupAdapter);

        // Selecting a channel with OK plays it (Recent is saved by the player once it starts).
        channelAdapter = new ChannelAdapter(new ArrayList<>(), ch -> {
            com.nex.player.ssk.player.PlaybackQueue.set(channelAdapter.getItems());
            startActivity(new Intent(this, PlayerActivity.class)
                    .putExtra(PlayerActivity.EXTRA_CHANNEL, ch));
        });
        rvChannels.setAdapter(channelAdapter);
    }

    @Override
    protected void onResume() {
        super.onResume();
        applyTheme();
        AppPrefs prefs = AppPrefs.get(this);
        if (!prefs.hasProviders()) { showNoProvider(); return; }
        tvEmpty.setVisibility(View.GONE);

        String sig = signature();
        if (!sig.equals(loadedSignature)) {
            loadChannels();                       // playlists added / switched / edited
        } else if (!allChannels.isEmpty()) {      // coming back from the player: refresh Recent
            if (currentGroup == null) displayChannels(allChannels, false);
            else if (GROUP_RECENT.equals(currentGroup)) showChannelsForGroup(GROUP_RECENT);
        }
    }

    private String signature() {
        StringBuilder sb = new StringBuilder();
        for (Provider p : AppPrefs.get(this).getActiveProviders())
            sb.append(p.getId()).append('|').append(p.getName()).append('|')
              .append(p.getUrl()).append('|').append(p.getFilePath()).append(';');
        return sb.toString();
    }

    private void applyTheme() {
        ThemeManager.Palette p = ThemeManager.get(this);
        float d = getResources().getDisplayMetrics().density;
        tvRoot.setBackgroundColor(p.background);
        tvToolbar.setBackgroundColor(p.toolbar);
        tvCategoryHeader.setBackgroundColor(p.card);
        tvCategoryHeaderText.setTextColor(p.accent);
        tvPlaylistInfo.setTextColor(p.accent);
        tvEmpty.setTextColor(p.muted);
        progressBar.setIndeterminateTintList(ColorStateList.valueOf(p.accent));
        for (TextView b : new TextView[]{btnAdd, btnRefresh, btnSettings}) {
            GradientDrawable bg = new GradientDrawable();
            bg.setCornerRadius(24 * d);
            bg.setColor(b == btnAdd ? p.accent : p.card);
            b.setBackground(bg);
            b.setTextColor(Color.WHITE);
        }
        TvUtil.focusify(Color.WHITE, 24, false, btnAdd, btnRefresh, btnSettings, tvCategoryHeader);
    }

    private void showNoProvider() {
        loadedSignature = null;
        allChannels = new ArrayList<>();
        rvGroups.setVisibility(View.GONE);
        rvChannels.setVisibility(View.GONE);
        tvCategoryHeader.setVisibility(View.GONE);
        tvPlaylistInfo.setText("");
        tvEmpty.setText("No playlist yet.\nSelect  + ADD PROVIDER  at the top and press OK to add your M3U link.");
        tvEmpty.setVisibility(View.VISIBLE);
        btnAdd.requestFocus();
    }

    private void refreshChannels() {
        for (Provider p : AppPrefs.get(this).getActiveProviders()) ChannelCache.clear(this, p.getId());
        currentGroup = null;
        loadChannels();
    }

    private void loadChannels() {
        final List<Provider> providers = AppPrefs.get(this).getActiveProviders();
        if (providers.isEmpty()) { showNoProvider(); return; }
        loadedSignature = signature();
        tvPlaylistInfo.setText(providers.size() == 1
                ? providers.get(0).getName()
                : providers.size() + " playlists active");
        final boolean autoReload = AppPrefs.get(this).isAutoReload();
        progressBar.setVisibility(View.VISIBLE);

        executor.execute(() -> {
            List<Channel> merged = new ArrayList<>();
            String firstError = null;
            int ok = 0;
            for (Provider provider : providers) {
                try {
                    List<Channel> list = PlaylistLoader.load(this, provider, autoReload);
                    merged.addAll(list);
                    ok++;
                    loadEpgAsync(provider, list);
                } catch (Exception e) {
                    if (firstError == null) firstError = provider.getName() + ": " + e.getMessage();
                }
            }
            final String err = firstError;
            final boolean allFailed = ok == 0;
            handler.post(() -> {
                progressBar.setVisibility(View.GONE);
                if (err != null) Toast.makeText(this, "Error: " + err, Toast.LENGTH_LONG).show();
                if (allFailed) loadedSignature = null;   // retry next time the screen opens
                displayChannels(merged, true);
            });
        });
    }

    private void loadEpgAsync(Provider provider, List<Channel> channels) {
        String epgUrl = provider.getEpgUrl();
        if (epgUrl == null || epgUrl.isEmpty()) epgUrl = M3UParser.getLastParsedEpgUrl();
        if (epgUrl == null || epgUrl.isEmpty()) return;
        final String eu = epgUrl;
        executor.execute(() -> {
            EpgParser.applyEpg(eu, channels);
            handler.post(() -> { if (channelAdapter != null) channelAdapter.notifyDataSetChanged(); });
        });
    }

    private void displayChannels(List<Channel> channels, boolean focusFirst) {
        allChannels     = channels;
        groupedChannels = M3UParser.groupChannels(channels);
        List<String> groups = new ArrayList<>();
        groups.add(GROUP_RECENT); groups.add(GROUP_ALL);
        groups.addAll(groupedChannels.keySet());
        Map<String, Integer> countMap = new HashMap<>();
        countMap.put(GROUP_RECENT, AppPrefs.get(this).resolveRecent(channels).size());
        countMap.put(GROUP_ALL,    channels.size());
        for (Map.Entry<String, List<Channel>> e : groupedChannels.entrySet())
            countMap.put(e.getKey(), e.getValue().size());
        groupAdapter.update(groups, countMap);
        if (channels.isEmpty()) {
            tvEmpty.setText("No channels found in the active playlists.\nOpen SETTINGS to check your providers.");
            tvEmpty.setVisibility(View.VISIBLE);
        } else {
            tvEmpty.setVisibility(View.GONE);
        }
        rvGroups.setVisibility(View.VISIBLE);
        rvChannels.setVisibility(View.GONE);
        tvCategoryHeader.setVisibility(View.GONE);
        if (focusFirst) focusFirst(rvGroups);
    }

    private void showChannelsForGroup(String group) {
        List<Channel> channels;
        if (GROUP_RECENT.equals(group)) {
            channels = AppPrefs.get(this).resolveRecent(allChannels);
            if (channels.isEmpty())
                Toast.makeText(this, "No recent channels yet — play a channel first", Toast.LENGTH_SHORT).show();
        } else if (GROUP_ALL.equals(group)) {
            channels = allChannels;
        } else {
            channels = groupedChannels.getOrDefault(group, new ArrayList<>());
        }
        channelAdapter.update(channels);
        rvGroups.setVisibility(View.GONE);
        rvChannels.setVisibility(View.VISIBLE);
        tvCategoryHeaderText.setText(".. / " + group);
        tvCategoryHeader.setVisibility(View.VISIBLE);
        focusFirst(rvChannels);
    }

    private void showGroupList() {
        currentGroup = null;
        displayChannels(allChannels, true);
    }

    /** Put D-pad focus on the first item of a list once it has been laid out. */
    private void focusFirst(RecyclerView rv) {
        handler.postDelayed(() -> {
            RecyclerView.ViewHolder vh = rv.findViewHolderForAdapterPosition(0);
            if (vh != null) vh.itemView.requestFocus();
        }, 150);
    }

    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        if (keyCode == KeyEvent.KEYCODE_BACK && currentGroup != null) { showGroupList(); return true; }
        if (keyCode == KeyEvent.KEYCODE_MENU) {
            startActivity(new Intent(this, SettingsActivity.class));
            return true;
        }
        return super.onKeyDown(keyCode, event);
    }

    @Override
    protected void onDestroy() { super.onDestroy(); executor.shutdown(); }
}
