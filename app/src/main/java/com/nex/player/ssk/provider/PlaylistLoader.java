package com.nex.player.ssk.provider;

import android.content.Context;
import android.net.Uri;

import com.nex.player.ssk.utils.Channel;
import com.nex.player.ssk.utils.M3UParser;
import com.nex.player.ssk.utils.Provider;

import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.List;

/** Loads one playlist (cache first unless auto-reload is on). Call from a worker thread. */
public final class PlaylistLoader {
    private PlaylistLoader() {}

    public static List<Channel> load(Context ctx, Provider provider, boolean autoReload) throws Exception {
        if (autoReload) {
            ChannelCache.clear(ctx, provider.getId());
        } else if (ChannelCache.hasCached(ctx, provider.getId())) {
            List<Channel> cached = ChannelCache.load(ctx, provider.getId());
            if (!cached.isEmpty()) return cached;
        }
        List<Channel> channels;
        if (provider.getType() == Provider.TYPE_M3U_FILE) {
            InputStream is = ctx.getContentResolver().openInputStream(Uri.parse(provider.getFilePath()));
            channels = M3UParser.parse(is);
        } else {
            HttpURLConnection conn = (HttpURLConnection) new URL(provider.getUrl()).openConnection();
            conn.setConnectTimeout(15_000);
            conn.setReadTimeout(30_000);
            conn.setInstanceFollowRedirects(true);
            conn.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 10) AppleWebKit/537.36");
            channels = M3UParser.parse(conn.getInputStream());
            conn.disconnect();
        }
        ChannelCache.save(ctx, provider.getId(), channels);
        return channels;
    }
}
