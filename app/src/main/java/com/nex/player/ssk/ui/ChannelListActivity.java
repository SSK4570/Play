package com.nex.player.ssk.ui;

import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.nex.player.ssk.R;
import com.nex.player.ssk.player.PlayerActivity;
import com.nex.player.ssk.provider.ChannelCache;
import com.nex.player.ssk.utils.AppPrefs;
import com.nex.player.ssk.utils.Channel;
import com.nex.player.ssk.provider.EpgParser;
import com.nex.player.ssk.utils.M3UParser;
import com.nex.player.ssk.utils.Provider;
import com.nex.player.ssk.utils.ThemeManager;

import java.io.InputStream;
import java.net.URL;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class ChannelListActivity extends AppCompatActivity {

    private static final String GROUP_ALL    = "All Channels";
    private static final String GROUP_RECENT = "Recent";

    private RecyclerView  rvGroups, rvChannels;
    private ProgressBar   progressBar;
    private View          tvCategoryHeader, emptyState, searchBar;
    private TextView      tvCategoryHeaderText;
    private LinearLayout  playlistChips;
    private View          playlistBar;

    private GroupAdapter   groupAdapter;
    private ChannelAdapter channelAdapter;

    private List<Channel>              allChannels     = new ArrayList<>();
    private Map<String, List<Channel>> groupedChannels = new LinkedHashMap<>();
    private String                     currentGroup    = null;

    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final Handler         handler  = new Handler(Looper.getMainLooper());

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_channel_list);
        initViews();
        setupToolbar();
        setupSearch();
        if (getIntent().getBooleanExtra("search_mode", false)) openSearch();
        loadChannels();
    }

    private void initViews() {
        rvGroups             = findViewById(R.id.rvGroups);
        rvChannels           = findViewById(R.id.rvChannels);
        progressBar          = findViewById(R.id.progressBar);
        tvCategoryHeader     = findViewById(R.id.tvCategoryHeader);
        tvCategoryHeaderText = findViewById(R.id.tvCategoryHeaderText);
        emptyState           = findViewById(R.id.emptyState);
        searchBar            = findViewById(R.id.searchBar);
        playlistChips        = findViewById(R.id.playlistChips);
        playlistBar          = findViewById(R.id.playlistBar);

        rvGroups.setLayoutManager(new LinearLayoutManager(this));
        rvChannels.setLayoutManager(new LinearLayoutManager(this));

        groupAdapter = new GroupAdapter(new ArrayList<>(), new HashMap<>(), group -> {
            currentGroup = group;
            showChannelsForGroup(group);
        });
        rvGroups.setAdapter(groupAdapter);

        channelAdapter = new ChannelAdapter(new ArrayList<>(), this::openPlayer);
        rvChannels.setAdapter(channelAdapter);

        // Category header click = go back to group list
        tvCategoryHeader.setOnClickListener(v -> showGroupList());
    }

    private void setupToolbar() {
        findViewById(R.id.btnSearch).setOnClickListener(v -> openSearch());
        findViewById(R.id.btnLiveTab).setOnClickListener(v -> showGroupList());
        findViewById(R.id.btnSettings).setOnClickListener(v ->
                startActivity(new Intent(this, SettingsActivity.class)));
        findViewById(R.id.btnPower).setOnClickListener(v -> finishAffinity());
    }

    private void setupSearch() {
        EditText etSearch = findViewById(R.id.etSearch);
        etSearch.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int i, int c, int a) {}
            @Override public void onTextChanged(CharSequence s, int i, int b, int c) { filterChannels(s.toString()); }
            @Override public void afterTextChanged(Editable s) {}
        });
    }

    private void openSearch() {
        searchBar.setVisibility(View.VISIBLE);
        rvGroups.setVisibility(View.GONE);
        rvChannels.setVisibility(View.VISIBLE);
        channelAdapter.update(allChannels);
        tvCategoryHeaderText.setText("Search");
        tvCategoryHeader.setVisibility(View.VISIBLE);
    }

    private void filterChannels(String query) {
        if (query.isEmpty()) { channelAdapter.update(allChannels); return; }
        List<Channel> filtered = new ArrayList<>();
        String q = query.toLowerCase();
        for (Channel ch : allChannels)
            if (ch.getName() != null && ch.getName().toLowerCase().contains(q))
                filtered.add(ch);
        channelAdapter.update(filtered);
        rvGroups.setVisibility(View.GONE);
        rvChannels.setVisibility(View.VISIBLE);
    }

    /** Every playlist that is switched on is loaded together. */
    private List<Provider> selectedProviders() {
        return AppPrefs.get(this).getActiveProviders();
    }

    /** Chip row: [All] + one chip per playlist. Chips switch playlists on/off (multi-select). */
    private void buildPlaylistChips() {
        try { buildPlaylistChipsInternal(); } catch (Exception e) { playlistBar.setVisibility(View.GONE); }
    }

    private void buildPlaylistChipsInternal() {
        AppPrefs prefs = AppPrefs.get(this);
        List<Provider> all = prefs.getProviders();
        playlistChips.removeAllViews();
        if (all.size() < 2) { playlistBar.setVisibility(View.GONE); return; }
        playlistBar.setVisibility(View.VISIBLE);

        List<Long> active = prefs.getActiveProviderIds();
        addChip("All (" + all.size() + ")", active.size() == all.size(), () -> {
            prefs.setAllProvidersActive();
            reloadForPlaylistChange();
        });
        for (Provider p : all) {
            boolean sel = active.contains(p.getId());
            addChip((p.getName() == null || p.getName().isEmpty()) ? String.valueOf(p.getDisplayUrl()) : p.getName(), sel, () -> {
                if (!prefs.setProviderActive(p.getId(), !sel)) {
                    Toast.makeText(this, "At least one playlist must stay active", Toast.LENGTH_SHORT).show();
                    return;
                }
                reloadForPlaylistChange();
            });
        }
    }

    private void addChip(String label, boolean selected, Runnable onClick) {
        TextView chip = new TextView(this);
        chip.setText(label);
        chip.setMaxLines(1);
        chip.setEllipsize(android.text.TextUtils.TruncateAt.END);
        chip.setMaxWidth((int) (200 * getResources().getDisplayMetrics().density));
        chip.setTextSize(13);
        chip.setTextColor(selected ? 0xFFFFFFFF : 0xFFB5BCCB);
        chip.setTypeface(chip.getTypeface(), selected ? android.graphics.Typeface.BOLD : android.graphics.Typeface.NORMAL);
        ThemeManager.Palette pal = ThemeManager.get(this);
        android.graphics.drawable.GradientDrawable cbg = new android.graphics.drawable.GradientDrawable();
        cbg.setCornerRadius(24 * getResources().getDisplayMetrics().density);
        cbg.setColor(selected ? pal.accent : pal.card);
        chip.setBackground(cbg);
        chip.setFocusable(true);
        int h = (int) (16 * getResources().getDisplayMetrics().density);
        int v = (int) (8 * getResources().getDisplayMetrics().density);
        chip.setPadding(h, v, h, v);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMarginEnd((int) (8 * getResources().getDisplayMetrics().density));
        chip.setLayoutParams(lp);
        chip.setOnClickListener(x -> onClick.run());
        playlistChips.addView(chip);
    }

    private void reloadForPlaylistChange() {
        currentGroup = null;
        allChannels = new ArrayList<>();
        searchBar.setVisibility(View.GONE);
        loadChannels();
    }

    /** Fetch one playlist (cache first unless auto-reload is on). Runs on a worker thread. */
    private List<Channel> fetchProviderChannels(Provider provider, boolean autoReload) throws Exception {
        if (autoReload) {
            ChannelCache.clear(this, provider.getId());
        } else if (ChannelCache.hasCached(this, provider.getId())) {
            List<Channel> cached = ChannelCache.load(this, provider.getId());
            if (!cached.isEmpty()) return cached;
        }
        List<Channel> channels;
        if (provider.getType() == Provider.TYPE_M3U_FILE) {
            InputStream is = getContentResolver().openInputStream(
                    android.net.Uri.parse(provider.getFilePath()));
            channels = M3UParser.parse(is);
        } else {
            java.net.HttpURLConnection conn =
                    (java.net.HttpURLConnection) new URL(provider.getUrl()).openConnection();
            conn.setConnectTimeout(15_000);
            conn.setReadTimeout(30_000);
            conn.setInstanceFollowRedirects(true);
            conn.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 10) AppleWebKit/537.36");
            channels = M3UParser.parse(conn.getInputStream());
            conn.disconnect();
        }
        ChannelCache.save(this, provider.getId(), channels);
        return channels;
    }

    private void loadChannels() {
        buildPlaylistChips();
        final List<Provider> providers = selectedProviders();
        if (providers.isEmpty()) { showEmpty(); return; }

        final boolean autoReload = AppPrefs.get(this).isAutoReload();
        AppPrefs.get(this).setFromCache(false);
        progressBar.setVisibility(View.VISIBLE);

        executor.execute(() -> {
            List<Channel> merged = new ArrayList<>();
            String firstError = null;
            int okCount = 0;
            for (Provider provider : providers) {
                try {
                    List<Channel> list = fetchProviderChannels(provider, autoReload);
                    merged.addAll(list);
                    okCount++;
                    loadEpgAsync(provider, list);
                } catch (Exception e) {
                    if (firstError == null) firstError = provider.getName() + ": " + e.getMessage();
                }
            }
            final List<Channel> result = merged;
            final String err = firstError;
            final boolean allFailed = okCount == 0;
            handler.post(() -> {
                progressBar.setVisibility(View.GONE);
                if (err != null) Toast.makeText(this, "Error: " + err, Toast.LENGTH_LONG).show();
                if (allFailed) showEmpty(); else displayChannels(result);
            });
        });
    }

    private void loadEpgAsync(Provider provider, List<Channel> channels) {
        // Priority: provider's saved EPG URL > x-tvg-url from M3U header
        String epgUrl = provider.getEpgUrl();
        if (epgUrl == null || epgUrl.isEmpty()) epgUrl = M3UParser.getLastParsedEpgUrl();
        if (epgUrl == null || epgUrl.isEmpty()) return;
        final String finalEpgUrl = epgUrl;
        executor.execute(() -> {
            EpgParser.applyEpg(finalEpgUrl, channels);
            handler.post(() -> {
                if (channelAdapter != null) channelAdapter.notifyDataSetChanged();
            });
        });
    }

    private void refreshChannels() {
        for (Provider provider : selectedProviders()) ChannelCache.clear(this, provider.getId());
        currentGroup = null;
        allChannels.clear();
        loadChannels();
    }

    private void displayChannels(List<Channel> channels) {
        allChannels     = channels;
        groupedChannels = M3UParser.groupChannels(channels);
        if (channels.isEmpty()) { showEmpty(); return; }
        emptyState.setVisibility(View.GONE);

        List<String> groups = new ArrayList<>();
        groups.add(GROUP_RECENT);
        groups.add(GROUP_ALL);
        groups.addAll(groupedChannels.keySet());

        Map<String, Integer> countMap = new HashMap<>();
        countMap.put(GROUP_RECENT, AppPrefs.get(this).resolveRecent(channels).size());
        countMap.put(GROUP_ALL,    channels.size());
        for (Map.Entry<String, List<Channel>> e : groupedChannels.entrySet())
            countMap.put(e.getKey(), e.getValue().size());

        groupAdapter.update(groups, countMap);
        rvGroups.setVisibility(View.VISIBLE);
        rvChannels.setVisibility(View.GONE);
        tvCategoryHeader.setVisibility(View.GONE);
    }

    private void showChannelsForGroup(String group) {
        List<Channel> channels;
        if (GROUP_RECENT.equals(group)) {
            channels = AppPrefs.get(this).resolveRecent(allChannels);
            if (channels.isEmpty())
                Toast.makeText(this, "No recent channels yet — play a channel and it appears here", Toast.LENGTH_SHORT).show();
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
    }

    private void showGroupList() {
        currentGroup = null;
        searchBar.setVisibility(View.GONE);
        rvChannels.setVisibility(View.GONE);
        rvGroups.setVisibility(View.VISIBLE);
        tvCategoryHeader.setVisibility(View.GONE);
        EditText et = findViewById(R.id.etSearch);
        if (et != null) et.setText("");
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (allChannels == null || allChannels.isEmpty()) return;
        if (searchBar.getVisibility() == View.VISIBLE) return;
        if (currentGroup == null) displayChannels(allChannels);
        else if (GROUP_RECENT.equals(currentGroup)) showChannelsForGroup(GROUP_RECENT);
    }

    private void showEmpty() {
        emptyState.setVisibility(View.VISIBLE);
        rvGroups.setVisibility(View.GONE);
        rvChannels.setVisibility(View.GONE);
    }

    private void openPlayer(Channel channel) {
        startActivity(new Intent(this, PlayerActivity.class)
                .putExtra(PlayerActivity.EXTRA_CHANNEL, channel));
    }

    @Override
    public void onBackPressed() {
        if (searchBar.getVisibility() == View.VISIBLE) {
            searchBar.setVisibility(View.GONE);
            showGroupList();
        } else if (currentGroup != null) {
            showGroupList();
        } else {
            super.onBackPressed();
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        executor.shutdown();
    }
}
