package com.nex.player.ssk.utils;

import android.content.Context;
import android.content.SharedPreferences;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;

import java.lang.reflect.Type;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.HashSet;

public class AppPrefs {

    private static final String PREFS_NAME = "nex_player_prefs";
    private static final String KEY_PROVIDERS       = "providers";
    private static final String KEY_ACTIVE_PROVIDER = "active_provider_id";
    private static final String KEY_ACTIVE_PROVIDERS = "active_provider_ids";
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
        Set<Long> active = getActiveProviderIds();
        active.add(provider.getId());
        setActiveProviderIds(active);
    }

    public void removeProvider(long id) {
        List<Provider> list = getProviders();
        list.removeIf(p -> p.getId() == id);
        saveProviders(list);
        Set<Long> active = getActiveProviderIds();
        active.remove(id);
        setActiveProviderIds(active);
    }

    public boolean hasProviders() {
        return !getProviders().isEmpty();
    }

    public long getActiveProviderId() {
        Set<Long> ids = getActiveProviderIds();
        if (!ids.isEmpty()) return ids.iterator().next();
        return prefs.getLong(KEY_ACTIVE_PROVIDER, -1);
    }

    public void setActiveProviderId(long id) {
        Set<Long> ids = new HashSet<>();
        if (id >= 0) ids.add(id);
        setActiveProviderIds(ids);
    }

    public Set<Long> getActiveProviderIds() {
        Set<String> stored = prefs.getStringSet(KEY_ACTIVE_PROVIDERS, null);
        Set<Long> ids = new HashSet<>();
        if (stored != null) {
            for (String value : stored) try { ids.add(Long.parseLong(value)); } catch (Exception ignored) {}
        } else {
            long legacy = prefs.getLong(KEY_ACTIVE_PROVIDER, -1);
            if (legacy >= 0) ids.add(legacy);
        }
        return ids;
    }

    public void setActiveProviderIds(Set<Long> ids) {
        Set<String> values = new HashSet<>();
        if (ids != null) for (Long id : ids) if (id != null && id >= 0) values.add(String.valueOf(id));
        long first = -2L;
        if (!values.isEmpty()) { try { first = Long.parseLong(values.iterator().next()); } catch (Exception ignored) {} }
        prefs.edit().putStringSet(KEY_ACTIVE_PROVIDERS, values)
                .putLong(KEY_ACTIVE_PROVIDER, first).apply();
    }

    public boolean isProviderActive(long id) { return getActiveProviderIds().contains(id); }

    public void toggleProviderActive(long id) {
        Set<Long> ids = getActiveProviderIds();
        if (!ids.add(id)) ids.remove(id);
        setActiveProviderIds(ids);
    }

    public List<Provider> getActiveProviders() {
        Set<Long> ids = getActiveProviderIds();
        List<Provider> active = new ArrayList<>();
        for (Provider provider : getProviders()) if (ids.contains(provider.getId())) active.add(provider);
        return active;
    }

    public Provider getActiveProvider() {
        List<Provider> active = getActiveProviders();
        if (!active.isEmpty()) return active.get(0);
        long legacy = prefs.getLong(KEY_ACTIVE_PROVIDER, -1);
        if (legacy == -2) return null;
        List<Provider> all = getProviders();
        return all.isEmpty() ? null : all.get(0);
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

    public void addRecentChannel(String name) {
        if (name == null || name.isEmpty()) return;
        List<String> recent = getRecentChannelNames();
        recent.remove(name);          // remove if already present
        recent.add(0, name);          // add to front
        if (recent.size() > MAX_RECENT) recent = recent.subList(0, MAX_RECENT);
        prefs.edit().putString(KEY_RECENT_CHANNELS, gson.toJson(recent)).apply();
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

}
