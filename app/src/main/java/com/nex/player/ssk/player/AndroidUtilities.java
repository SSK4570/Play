package com.nex.player.ssk.player;

import android.content.res.Resources;

/** Small compatibility utility used by the imported DRMPlayer track-selection UI. */
final class AndroidUtilities {
    private AndroidUtilities() {}
    static int dp(float value) {
        return (int) (value * Resources.getSystem().getDisplayMetrics().density + 0.5f);
    }
}
