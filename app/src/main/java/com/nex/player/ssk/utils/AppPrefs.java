package com.nex.player.ssk.utils;

import android.content.Context;
import android.content.SharedPreferences;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;

import java.lang.reflect.Type;
import java.util.ArrayList;
import java.util.List;

public class AppPrefs {

    private static final String PREFS_NAME = "nex_player_prefs";
    private static final String KEY_PROVIDERS       = "providers";
    private static final String KEY_ACTIVE_PROVIDER = "active_provider_id";
    private static final String KEY_FROM_CACHE      = "from_cache";
    private static final String KEY_RECENT_CHANNELS = "recent_channels";
    private static final int    MAX_RECENT          = 30;

    private final SharedPreferences prefs;
    private final Gson gson;

    private static AppPrefs instance;

    public static AppPrefs get(Context context) {
        if (instance == null) {
            instance = new AppPrefs(context.getApplicationContext());
        }
        return instance;
    }

    private AppPrefs(Context context) {
        prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        gson = new Gson();
    }

    public List<Provider> getProviders() {
        String json = prefs.getString(KEY_PROVIDERS, null);
        if (json == null) return new ArrayList<>();
        Type type = new TypeToken<List<Provider>>() {}.getType();
        try {
            List<Provider> list = gson.fromJson(json, type);
            return list != null ? list : new ArrayList<>();
        } catch (Exception e) {
            return new ArrayList<>();
        }
    }

    public void saveProviders(List<Provider> providers) {
        prefs.edit().putString(KEY_PROVIDERS, gson.toJson(providers)).apply();
    }

    public void addProvider(Provider provider) {
        List<Provider> list = getProviders();
        provider.setId(System.currentTimeMillis());
        list.add(provider);
        saveProviders(list);
        // Newly added playlists become the current provider automatically.
        setActiveProviderId(provider.getId());
        setViewAllPlaylists(false);
    }

    public void removeProvider(long id) {
        List<Provider> list = getProviders();
        list.removeIf(p -> p.getId() == id);
        saveProviders(list);
    }

    public boolean hasProviders() {
        return !getProviders().isEmpty();
    }

    public long getActiveProviderId() {
        return prefs.getLong(KEY_ACTIVE_PROVIDER, -1);
    }

    public void setActiveProviderId(long id) {
        prefs.edit().putLong(KEY_ACTIVE_PROVIDER, id).apply();
    }

    public Provider getActiveProvider() {
        long id = getActiveProviderId();
        if (id == -2) return null; // Explicitly deactivated: do not silently select another playlist.
        if (id == -1) {
            List<Provider> list = getProviders();
            return list.isEmpty() ? null : list.get(0);
        }
        for (Provider p : getProviders()) {
            if (p.getId() == id) return p;
        }
        List<Provider> list = getProviders();
        return list.isEmpty() ? null : list.get(0);
    }

    public boolean isFromCache() {
        return prefs.getBoolean(KEY_FROM_CACHE, false);
    }

    public void setFromCache(boolean fromCache) {
        prefs.edit().putBoolean(KEY_FROM_CACHE, fromCache).apply();
    }

    public List<String> getRecentChannelNames() {
        String json = prefs.getString(KEY_RECENT_CHANNELS, null);
        if (json == null) return new ArrayList<>();
        Type type = new TypeToken<List<String>>() {}.getType();
        try {
            List<String> list = gson.fromJson(json, type);
            return list != null ? list : new ArrayList<>();
        } catch (Exception e) {
            return new ArrayList<>();
        }
    }

    /** Recent entries are keyed by stream URL (falls back to name) so same-named channels stay distinct. */
    private static String recentKey(Channel ch) {
        if (ch.getUrl() != null && !ch.getUrl().isEmpty()) return ch.getUrl();
        return ch.getName();
    }

    /** Called every time a channel starts playing. Newest first, no duplicates. */
    public void addRecentChannel(Channel ch) {
        if (ch == null) return;
        String key = recentKey(ch);
        if (key == null || key.isEmpty()) return;
        List<String> recent = getRecentChannelNames();
        recent.remove(key);
        if (ch.getName() != null) recent.remove(ch.getName());   // drop old name-only entry
        recent.add(0, key);
        if (recent.size() > MAX_RECENT) recent = new ArrayList<>(recent.subList(0, MAX_RECENT));
        prefs.edit().putString(KEY_RECENT_CHANNELS, gson.toJson(recent)).apply();
    }

    /** The recent channels that exist in the currently loaded list, newest first. */
    public List<Channel> resolveRecent(List<Channel> loaded) {
        List<Channel> out = new ArrayList<>();
        for (String key : getRecentChannelNames()) {
            for (Channel ch : loaded) {
                if (key.equals(recentKey(ch)) || key.equals(ch.getName())) {
                    if (!out.contains(ch)) out.add(ch);
                    break;
                }
            }
        }
        return out;
    }

    // ── Theme ─────────────────────────────────────────────────────────────
    public static final String THEME_DARK_RED    = "dark_red";
    public static final String THEME_DARK_YELLOW = "dark_yellow";
    public static final String THEME_DARK_PURPLE = "dark_purple";
    public static final String THEME_DARK_BLUE   = "dark_blue";
    private static final String KEY_THEME = "app_theme";

    public String getTheme() {
        return prefs.getString(KEY_THEME, THEME_DARK_RED);
    }
    public void setTheme(String theme) {
        prefs.edit().putString(KEY_THEME, theme).apply();
    }

    // ── Player quality ─────────────────────────────────────────────────────
    public static final String QUALITY_LOW    = "low";
    public static final String QUALITY_MEDIUM = "medium";
    public static final String QUALITY_HIGH   = "high";
    private static final String KEY_QUALITY = "player_quality";

    public String getPlayerQuality() {
        return prefs.getString(KEY_QUALITY, QUALITY_HIGH);
    }
    public void setPlayerQuality(String quality) {
        prefs.edit().putString(KEY_QUALITY, quality).apply();
    }

    // ── EPG support in player ─────────────────────────────────────────────
    private static final String KEY_EPG_IN_PLAYER = "epg_in_player";

    public boolean isEpgInPlayer() {
        return prefs.getBoolean(KEY_EPG_IN_PLAYER, true);
    }
    public void setEpgInPlayer(boolean enabled) {
        prefs.edit().putBoolean(KEY_EPG_IN_PLAYER, enabled).apply();
    }

    // ── Auto-reload playlist on app open ──────────────────────────────────
    private static final String KEY_AUTO_RELOAD = "auto_reload";

    public boolean isAutoReload() {
        return prefs.getBoolean(KEY_AUTO_RELOAD, true);
    }
    public void setAutoReload(boolean enabled) {
        prefs.edit().putBoolean(KEY_AUTO_RELOAD, enabled).apply();
    }


    // ── Multiple playlists: view all together ─────────────────────────────
    private static final String KEY_VIEW_ALL_PLAYLISTS = "view_all_playlists";

    public boolean isViewAllPlaylists() {
        return prefs.getBoolean(KEY_VIEW_ALL_PLAYLISTS, false) && getProviders().size() > 1;
    }
    public void setViewAllPlaylists(boolean all) {
        prefs.edit().putBoolean(KEY_VIEW_ALL_PLAYLISTS, all).apply();
    }

    // ── Player resize mode (0 = Fit, 1 = Fill, 2 = Zoom) ──────────────────
    private static final String KEY_RESIZE_MODE = "player_resize_mode";

    public int getResizeMode() { return prefs.getInt(KEY_RESIZE_MODE, 0); }
    public void setResizeMode(int mode) { prefs.edit().putInt(KEY_RESIZE_MODE, mode).apply(); }

}
