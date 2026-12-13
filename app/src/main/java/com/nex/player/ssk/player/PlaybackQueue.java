package com.nex.player.ssk.player;

import com.nex.player.ssk.utils.Channel;

import java.util.ArrayList;
import java.util.List;

/** The channel list the user is watching from, so the remote can go to the previous / next channel. */
public final class PlaybackQueue {
    private PlaybackQueue() {}

    private static List<Channel> channels = new ArrayList<>();

    public static void set(List<Channel> list) {
        channels = list == null ? new ArrayList<>() : new ArrayList<>(list);
    }

    private static int indexOf(Channel c) {
        for (int i = 0; i < channels.size(); i++) {
            Channel x = channels.get(i);
            if (x == c) return i;
            if (x.getUrl() != null && x.getUrl().equals(c.getUrl())
                    && (x.getName() == null || x.getName().equals(c.getName()))) return i;
        }
        return -1;
    }

    /** Channel before (-1) or after (+1) the current one, wrapping around. Null if there is none. */
    public static Channel neighbour(Channel current, int delta) {
        if (channels.size() < 2) return null;
        int i = indexOf(current);
        if (i < 0) return null;
        int n = channels.size();
        return channels.get(((i + delta) % n + n) % n);
    }
}
