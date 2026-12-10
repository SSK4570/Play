package com.nex.player.ssk.player;

import android.app.PictureInPictureParams;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.Base64;
import android.util.Log;
import android.util.Rational;
import android.view.GestureDetector;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.ImageView;
import android.widget.Toast;

import androidx.annotation.OptIn;
import androidx.appcompat.app.AppCompatActivity;
import androidx.media3.common.C;
import androidx.media3.common.MediaItem;
import androidx.media3.common.PlaybackException;
import androidx.media3.common.Player;
import androidx.media3.common.Tracks;
import androidx.media3.common.TrackSelectionOverride;
import androidx.media3.common.TrackSelectionParameters;
import androidx.media3.common.util.UnstableApi;
import androidx.media3.datasource.DefaultHttpDataSource;
import androidx.media3.exoplayer.DefaultLoadControl;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.exoplayer.drm.DefaultDrmSessionManager;
import androidx.media3.exoplayer.drm.FrameworkMediaDrm;
import androidx.media3.exoplayer.drm.HttpMediaDrmCallback;
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory;
import androidx.media3.exoplayer.trackselection.AdaptiveTrackSelection;
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector;
import androidx.media3.ui.AspectRatioFrameLayout;
import androidx.media3.ui.PlayerView;

import com.bumptech.glide.Glide;
import com.bumptech.glide.load.engine.DiskCacheStrategy;
import com.nex.player.ssk.R;
import com.nex.player.ssk.utils.Channel;
import com.nex.player.ssk.utils.AppPrefs;
import com.nex.player.ssk.utils.ThemeManager;

import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

@OptIn(markerClass = UnstableApi.class)
public class PlayerActivity extends AppCompatActivity {

    private static final String TAG = "PlayerActivity";
    public static final String EXTRA_CHANNEL = "channel";
    public static final String EXTRA_CHANNELS = "channels";

    private ExoPlayer   player;
    private DefaultTrackSelector trackSelector;
    private TrackSelectionHelper swbTrackSelectionHelper;
    private PlayerView  playerView;
    private ProgressBar pbBuffering, epgProgress, playerProgress;
    private View        controlsOverlay, errorOverlay;
    private TextView    tvError, tvChannelNamePlayer, tvBitrate, tvHdBadge;
    private TextView    tvChannelNameEpg, tvHdBadgeEpg, tvBitrateEpg;
    private TextView    tvEpgTitlePlayer, tvCurrentTime;
    private ImageView   ivChannelLogoTop;

    private Channel channel;
    private java.util.ArrayList<Channel> channelList = new java.util.ArrayList<>();
    private boolean controlsVisible = false;
    private boolean controlsLocked = false;
    private boolean userSeeking = false;
    private int aspectModeIndex = 0;   // 0 = Fit (default), 1 = Fill, 2 = Zoom, 3 = Full
    private static final String[] ASPECT_LABELS = {"Fit", "Fill", "Zoom", "Full"};
    private TextView tvLiveElapsed, tvLiveLabel, btnFitLabel;
    private ImageView btnMute, btnFullscreenIcon;
    private boolean muted = false;
    private static final int SEEK_MAX = 1000;
    private GestureDetector gestureDetector;
    private final Runnable updateBufferProgress = new Runnable() {
        @Override public void run() {
            updateStreamProgress();
            if (player != null) handler.postDelayed(this, 500);
        }
    };
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable hideControls = this::hideControlsOverlay;
    private final Runnable updateTime   = new Runnable() {
        @Override public void run() {
            updateCurrentTime();
            handler.postDelayed(this, 30_000);
        }
    };

    // ── Lifecycle ───────────────────────────────────────────────────────────

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
                | WindowManager.LayoutParams.FLAG_FULLSCREEN);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            getWindow().getAttributes().layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
        }
        setContentView(R.layout.activity_player);
        channel = (Channel) getIntent().getSerializableExtra(EXTRA_CHANNEL);
        java.util.ArrayList<Channel> passedChannels = (java.util.ArrayList<Channel>) getIntent().getSerializableExtra(EXTRA_CHANNELS);
        if (passedChannels != null) channelList = passedChannels;
        if (channel == null) { finish(); return; }
        initViews();
        setupChannel();
        initPlayer();
        handler.post(updateTime);
    }

    @Override protected void onPause()   { super.onPause();   if (player != null && !isPip()) player.pause(); }
    @Override protected void onStop()    { super.onStop();    if (player != null && !isPip()) player.stop();  }
    @Override protected void onDestroy() {
        super.onDestroy();
        handler.removeCallbacksAndMessages(null);
        if (player != null) { player.release(); player = null; }
    }
    private boolean isPip() {
        return Build.VERSION.SDK_INT >= Build.VERSION_CODES.N && isInPictureInPictureMode();
    }

    // ── Views ───────────────────────────────────────────────────────────────

    private void initViews() {
        playerView           = findViewById(R.id.playerView);
        pbBuffering          = findViewById(R.id.pbBuffering);
        controlsOverlay      = findViewById(R.id.controlsOverlay);
        errorOverlay         = findViewById(R.id.errorOverlay);
        tvError              = findViewById(R.id.tvError);
        tvChannelNamePlayer  = findViewById(R.id.tvChannelNamePlayer);
        ivChannelLogoTop     = findViewById(R.id.ivChannelLogoTop);
        tvBitrate            = findViewById(R.id.tvBitrate);
        tvHdBadge            = findViewById(R.id.tvHdBadge);
        tvChannelNameEpg     = findViewById(R.id.tvChannelNameEpg);
        tvHdBadgeEpg         = findViewById(R.id.tvHdBadgeEpg);
        tvBitrateEpg         = findViewById(R.id.tvBitrateEpg);
        tvEpgTitlePlayer     = findViewById(R.id.tvEpgTitlePlayer);
        tvCurrentTime        = findViewById(R.id.tvCurrentTime);
        epgProgress          = findViewById(R.id.epgProgress);
        View epgBar = findViewById(R.id.epgBar);
        boolean showEpg = AppPrefs.get(this).isEpgInPlayer();
        if (epgBar != null) epgBar.setVisibility(showEpg ? View.VISIBLE : View.GONE);
        if (epgProgress != null) {
            epgProgress.setProgressTintList(android.content.res.ColorStateList.valueOf(ThemeManager.get(this).accent));
        }

        gestureDetector = new GestureDetector(this, new GestureDetector.SimpleOnGestureListener() {
            @Override public boolean onDown(MotionEvent e) { return true; }
            @Override public boolean onSingleTapConfirmed(MotionEvent e) {
                if (controlsLocked) unlockControls(); else toggleControls();
                return true;
            }
            @Override public boolean onDoubleTap(MotionEvent e) {
                if (controlsLocked || player == null || !player.isCurrentMediaItemSeekable()) return true;
                boolean right = e.getX() > playerView.getWidth() / 2f;
                long target = player.getCurrentPosition() + (right ? 10_000 : -10_000);
                long dur = player.getDuration();
                if (dur != C.TIME_UNSET && dur > 0) target = Math.min(target, dur);
                player.seekTo(Math.max(0, target));
                Toast.makeText(PlayerActivity.this, right ? "+10s" : "-10s", Toast.LENGTH_SHORT).show();
                return true;
            }
        });
        playerView.setOnTouchListener((v, e) -> { gestureDetector.onTouchEvent(e); return true; });
        tvLiveElapsed     = findViewById(R.id.tvLiveElapsed);
        tvLiveLabel       = findViewById(R.id.tvLiveLabel);
        btnFitLabel       = findViewById(R.id.btnFitControls);
        btnMute           = findViewById(R.id.btnMute);
        btnFullscreenIcon = findViewById(R.id.btnFullscreenBottom);
        int accentColor   = ThemeManager.get(this).accent;
        ((TextView) tvLiveLabel).setBackgroundTintList(android.content.res.ColorStateList.valueOf(accentColor));
        findViewById(R.id.btnPlayerBack).setOnClickListener(v -> finish());
        findViewById(R.id.btnPipTop).setOnClickListener(v -> enterPip());
        findViewById(R.id.btnTopChannels).setOnClickListener(v -> showChannelPicker());
        findViewById(R.id.btnLockTop).setOnClickListener(v -> lockControls());
        View lockedIndicator = findViewById(R.id.ivLocked);
        if (lockedIndicator != null) lockedIndicator.setOnClickListener(v -> unlockControls());
                findViewById(R.id.btnRetry).setOnClickListener(v -> retryPlay());

        // Premium transport controls
        findViewById(R.id.btnPlayPause).setOnClickListener(v -> {
            if (player == null) return;
            if (player.isPlaying()) player.pause(); else player.play();
            updatePlayPauseButton();
            showControlsOverlay();
        });
        findViewById(R.id.btnRewind).setOnClickListener(v -> {
            if (player != null && player.isCurrentMediaItemSeekable())
                player.seekTo(Math.max(0, player.getCurrentPosition() - 10_000));
            showControlsOverlay();
        });
        findViewById(R.id.btnForward).setOnClickListener(v -> {
            if (player != null && player.isCurrentMediaItemSeekable())
                player.seekTo(Math.min(player.getDuration(), player.getCurrentPosition() + 10_000));
            showControlsOverlay();
        });
        // Always start in Fit; each tap cycles Fit -> Fill -> Zoom -> Full -> Fit
        applyAspectMode(0, false);
        btnFitLabel.setOnClickListener(v -> {
            applyAspectMode((aspectModeIndex + 1) % ASPECT_LABELS.length, true);
            showControlsOverlay();
        });
        btnFitLabel.setOnLongClickListener(v -> { showAspectModeDialog(); return true; });
        btnMute.setOnClickListener(v -> {
            if (player == null) return;
            muted = !muted;
            player.setVolume(muted ? 0f : 1f);
            btnMute.setImageResource(muted ? R.drawable.ic_volume_off : R.drawable.ic_volume_up);
            showControlsOverlay();
        });
        findViewById(R.id.btnFullscreenBottom).setOnClickListener(v -> toggleImmersiveMode());
        findViewById(R.id.btnQualityAudio).setOnClickListener(v -> {
            if (swbTrackSelectionHelper != null) swbTrackSelectionHelper.showSettingsDialog();
            else showQualityAudioPanel();
        });
        findViewById(R.id.btnCaptions).setOnClickListener(v -> {
            if (swbTrackSelectionHelper != null) swbTrackSelectionHelper.showSubtitleTrackSelection();
            else showTrackSelectionDialog(C.TRACK_TYPE_TEXT, true);
        });
        View speedButton = findViewById(R.id.btnSpeed);
        if (speedButton != null) speedButton.setOnClickListener(v -> {
            if (swbTrackSelectionHelper != null) swbTrackSelectionHelper.showPlaybackSpeedSelection();
        });
        playerProgress = findViewById(R.id.playerProgress);
        if (playerProgress != null) {
            playerProgress.setMax(SEEK_MAX);
            playerProgress.setProgressTintList(android.content.res.ColorStateList.valueOf(accentColor));
            if (playerProgress instanceof android.widget.SeekBar)
                ((android.widget.SeekBar) playerProgress).setThumbTintList(android.content.res.ColorStateList.valueOf(accentColor));
            playerProgress.setProgress(0);
            playerProgress.setSecondaryProgress(0);
            if (playerProgress instanceof android.widget.SeekBar) {
                ((android.widget.SeekBar) playerProgress).setOnSeekBarChangeListener(
                    new android.widget.SeekBar.OnSeekBarChangeListener() {
                        @Override public void onProgressChanged(android.widget.SeekBar bar, int progress, boolean fromUser) {
                            if (fromUser) {
                                userSeeking = true;
                                if (player != null && player.isCurrentMediaItemSeekable()) {
                                    long d = player.getDuration();
                                    if (d > 0 && d != C.TIME_UNSET)
                                        updateTimeLabels((d * progress) / SEEK_MAX, d, false);
                                }
                            }
                        }
                        @Override public void onStartTrackingTouch(android.widget.SeekBar bar) {
                            userSeeking = true;
                            handler.removeCallbacks(hideControls);
                        }
                        @Override public void onStopTrackingTouch(android.widget.SeekBar bar) {
                            if (player != null && player.isCurrentMediaItemSeekable()) {
                                long duration = player.getDuration();
                                if (duration > 0 && duration != C.TIME_UNSET)
                                    player.seekTo((duration * bar.getProgress()) / (long) SEEK_MAX);
                            }
                            userSeeking = false;
                            showControlsOverlay();
                        }
                    });
            }
        }
    }

    private void setupChannel() {
        String name = channel.getName() != null ? channel.getName() : "";
        tvChannelNamePlayer.setText(name);
        tvChannelNameEpg.setText(name);
        if (ivChannelLogoTop != null) {
            String logoUrl = channel.getLogoUrl();
            if (logoUrl != null && !logoUrl.trim().isEmpty()) {
                Glide.with(this).load(logoUrl).diskCacheStrategy(DiskCacheStrategy.ALL)
                        .placeholder(R.drawable.ic_tv).error(R.drawable.ic_tv)
                        .into(ivChannelLogoTop);
            } else {
                Glide.with(this).clear(ivChannelLogoTop);
                ivChannelLogoTop.setImageResource(R.drawable.ic_tv);
            }
        }
        tvHdBadge.setVisibility(channel.isHD() ? View.VISIBLE : View.GONE);
        tvHdBadgeEpg.setVisibility(channel.isHD() ? View.VISIBLE : View.GONE);
        tvEpgTitlePlayer.setText(channel.hasEpg() ? channel.getEpgTitle() : getString(R.string.no_epg));
        int prog = channel.getEpgProgress();
        if (epgProgress != null && prog >= 0) {
            epgProgress.setProgress(prog);
            epgProgress.setVisibility(View.VISIBLE);
        }
    }

    // ── Player init ─────────────────────────────────────────────────────────

    private void initPlayer() {
        String url     = channel.getUrl();
        String ua      = channel.getUserAgent();
        String referer = channel.getReferer();
        String origin  = channel.getOrigin();
        String cookie  = channel.getCookie();
        String drmUrl  = channel.getDrmLicenseUrl();
        String drmKeys = channel.getDrmKeys();

        // If cookie is embedded in URL as a query param, strip it and move to header
        // e.g. https://host/live/index.mpd?__hdnea__=st=...~exp=...~acl=...
        // We keep the full URL intact (CDN auth token is part of the URL path/query)
        // and ALSO set it as Cookie header
        if (cookie == null || cookie.isEmpty()) {
            String extracted = extractTokenFromUrl(url);
            if (extracted != null) cookie = extracted;
        }

        // Build the HTTP headers map
        Map<String, String> headers = new HashMap<>();
        // User-Agent: set default if none provided
        String userAgent = (ua != null && !ua.isEmpty()) ? ua
                : "Mozilla/5.0 (Linux; Android 10; Mobile) AppleWebKit/537.36 "
                + "(KHTML, like Gecko) Chrome/120.0.0.0 Mobile Safari/537.36";
        headers.put("User-Agent", userAgent);
        if (notEmpty(referer)) headers.put("Referer", referer);
        if (notEmpty(origin))  headers.put("Origin",  origin);
        if (notEmpty(cookie))  headers.put("Cookie",  cookie);

        Log.d(TAG, "Playing URL: " + url);
        Log.d(TAG, "Headers: " + headers);
        if (notEmpty(drmKeys)) Log.d(TAG, "DRM Keys: " + drmKeys);
        if (notEmpty(drmUrl))  Log.d(TAG, "DRM URL: " + drmUrl);

        // ── DataSource factory with all headers ──────────────────────────────
        DefaultHttpDataSource.Factory httpFactory = new DefaultHttpDataSource.Factory()
                .setUserAgent(userAgent)
                .setDefaultRequestProperties(headers)
                .setConnectTimeoutMs(15_000)
                .setReadTimeoutMs(20_000)
                .setAllowCrossProtocolRedirects(true);

        // Same factory for DRM license requests (needs same UA / Cookie)
        DefaultHttpDataSource.Factory drmHttpFactory = new DefaultHttpDataSource.Factory()
                .setUserAgent(userAgent)
                .setDefaultRequestProperties(headers)
                .setConnectTimeoutMs(15_000)
                .setReadTimeoutMs(20_000)
                .setAllowCrossProtocolRedirects(true);

        // ── DRM detection ────────────────────────────────────────────────────
        boolean hasClearKey = notEmpty(drmKeys) && !drmKeys.startsWith("http");
        boolean hasWidevine = notEmpty(drmUrl)  || (notEmpty(drmKeys) && drmKeys.startsWith("http"));

        // If drmKeys is a URL (some playlists put Widevine URL in license_key)
        if (notEmpty(drmKeys) && drmKeys.startsWith("http")) {
            drmUrl  = drmKeys;
            drmKeys = null;
            hasClearKey = false;
            hasWidevine = true;
        }

        // ── Load control: fast start for live TV ─────────────────────────────
        DefaultLoadControl loadControl = new DefaultLoadControl.Builder()
                .setBufferDurationsMs(2_000, 15_000, 1_000, 2_000)
                .build();

        trackSelector =
                new DefaultTrackSelector(this, new AdaptiveTrackSelection.Factory());
        trackSelector.setParameters(trackSelector.buildUponParameters()
                .build());

        ExoPlayer.Builder builder = new ExoPlayer.Builder(this)
                .setTrackSelector(trackSelector)
                .setLoadControl(loadControl);

        // ── Configure DRM session manager on builder ──────────────────────────
        if (hasClearKey) {
            // ClearKey: build inline JSON license as data: URI
            Uri ckLicenseUri = buildClearKeyDataUri(drmKeys);
            Log.d(TAG, "ClearKey URI: " + ckLicenseUri);
            // ExoPlayer ClearKey uses a local MediaDrm — no HTTP needed for license
            // But we still need a DrmSessionManager so the MediaSource handles encryption
            DefaultDrmSessionManager ckManager = new DefaultDrmSessionManager.Builder()
                    .setUuidAndExoMediaDrmProvider(C.CLEARKEY_UUID,
                            FrameworkMediaDrm.DEFAULT_PROVIDER)
                    .setMultiSession(false)
                    .build(new LocalClearKeyCallback(ckLicenseUri.toString()));
            builder.setMediaSourceFactory(new DefaultMediaSourceFactory(this)
                    .setDataSourceFactory(httpFactory)
                    .setDrmSessionManagerProvider(unused -> ckManager));

        } else if (hasWidevine) {
            final String finalDrmUrl = drmUrl;
            HttpMediaDrmCallback wvCallback =
                    new HttpMediaDrmCallback(finalDrmUrl, drmHttpFactory);
            DefaultDrmSessionManager wvManager = new DefaultDrmSessionManager.Builder()
                    .setUuidAndExoMediaDrmProvider(C.WIDEVINE_UUID,
                            FrameworkMediaDrm.DEFAULT_PROVIDER)
                    .setMultiSession(false)
                    .build(wvCallback);
            builder.setMediaSourceFactory(new DefaultMediaSourceFactory(this)
                    .setDataSourceFactory(httpFactory)
                    .setDrmSessionManagerProvider(unused -> wvManager));

        } else {
            builder.setMediaSourceFactory(new DefaultMediaSourceFactory(this)
                    .setDataSourceFactory(httpFactory));
        }

        player = builder.build();
        playerView.setPlayer(player);
        swbTrackSelectionHelper = new TrackSelectionHelper(this, playerView, player,
                trackSelector, getPackageManager().hasSystemFeature(android.content.pm.PackageManager.FEATURE_TELEVISION));
        playerView.setUseController(false);

        // ── MediaItem with DRM config ─────────────────────────────────────────
        MediaItem.Builder mi = new MediaItem.Builder().setUri(Uri.parse(url));

        if (hasClearKey) {
            mi.setDrmConfiguration(new MediaItem.DrmConfiguration.Builder(C.CLEARKEY_UUID)
                    .setLicenseUri(buildClearKeyDataUri(drmKeys))
                    .setMultiSession(false)
                    .build());
        } else if (hasWidevine) {
            mi.setDrmConfiguration(new MediaItem.DrmConfiguration.Builder(C.WIDEVINE_UUID)
                    .setLicenseUri(drmUrl)
                    .build());
        }

        player.setMediaItem(mi.build());
        player.prepare();
        player.setPlayWhenReady(true);

        player.addListener(new Player.Listener() {
            @Override public void onPlaybackStateChanged(int state) {
                pbBuffering.setVisibility(state == Player.STATE_BUFFERING
                        ? View.VISIBLE : View.GONE);
                if (state == Player.STATE_READY) {
                    errorOverlay.setVisibility(View.GONE);
                    updateBitrateInfo();
                }
                updatePlayPauseButton();
                updateStreamProgress();
            }
            @Override public void onIsPlayingChanged(boolean isPlaying) { updatePlayPauseButton(); }
            @Override public void onPlayerError(PlaybackException error) {
                pbBuffering.setVisibility(View.GONE);
                Log.e(TAG, "Player error: " + error.getMessage(), error);
                String msg = friendlyError(error);
                tvError.setText(msg);
                errorOverlay.setVisibility(View.VISIBLE);
            }
        });
        handler.removeCallbacks(updateBufferProgress);
        handler.post(updateBufferProgress);
    }

    // ── Helpers ──────────────────────────────────────────────────────────────

    /**
     * Extract an auth token from the URL query string (hdnea, hdntl, token, etc.)
     * and return it as a cookie string "name=value".
     */
    private static String extractTokenFromUrl(String url) {
        if (url == null || !url.contains("?")) return null;
        String query = url.substring(url.indexOf('?') + 1);
        // Look for known CDN token param names
        for (String param : new String[]{"__hdnea__", "__hdntl__", "hdnea", "hdntl", "token", "auth"}) {
            int idx = query.indexOf(param + "=");
            if (idx >= 0) {
                String val = query.substring(idx);
                // Cut at next & if present
                int end = val.indexOf('&');
                return end >= 0 ? val.substring(0, end) : val;
            }
        }
        return null;
    }

    private static String friendlyError(PlaybackException e) {
        int code = e.errorCode;
        // Use numeric constants — compatible with all media3 versions
        // 2001 = ERROR_CODE_IO_NETWORK_CONNECTION_FAILED
        // 2002 = ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT
        // 2003 = ERROR_CODE_IO_BAD_HTTP_STATUS
        // 6001 = ERROR_CODE_DRM_SCHEME_UNSUPPORTED
        // 6002 = ERROR_CODE_DRM_PROVISIONING_FAILED
        // 6004 = ERROR_CODE_DRM_CONTENT_ERROR
        // 6005 = ERROR_CODE_DRM_LICENSE_ACQUISITION_FAILED
        // 6006 = ERROR_CODE_DRM_DISALLOWED_OPERATION
        // 6007 = ERROR_CODE_DRM_SYSTEM_ERROR
        // 6008 = ERROR_CODE_DRM_DEVICE_REVOKED
        // 6009 = ERROR_CODE_DRM_LICENSE_EXPIRED
        // 4001 = ERROR_CODE_PARSING_MANIFEST_MALFORMED
        if (code == 2001) return "Network connection failed.\nCheck your internet.";
        if (code == 2002) return "Connection timed out.\nServer may be offline.";
        if (code == 2003) return "Server error (HTTP). Stream may be expired.";
        if (code >= 6001 && code <= 6009) return "DRM error (code " + code + ").\nCheck keys or license URL.";
        if (code == 4001) return "Playlist/manifest is malformed or unsupported.";
        return "Playback error.\n" + e.getMessage();
    }

    private static boolean notEmpty(String s) { return s != null && !s.isEmpty(); }

    private Map<String, String> buildHeaders() {
        Map<String, String> h = new HashMap<>();
        if (notEmpty(channel.getUserAgent())) h.put("User-Agent", channel.getUserAgent());
        if (notEmpty(channel.getReferer()))   h.put("Referer",    channel.getReferer());
        if (notEmpty(channel.getOrigin()))    h.put("Origin",     channel.getOrigin());
        if (notEmpty(channel.getCookie()))    h.put("Cookie",     channel.getCookie());
        return h;
    }

    // ── ClearKey helpers ──────────────────────────────────────────────────────

    /**
     * Build ClearKey JSON as a data: URI for ExoPlayer.
     *
     * Input: "KID_hex:KEY_hex" or "KID1:KEY1,KID2:KEY2,..."
     * Output: data:application/json;base64,<ClearKey JSON base64>
     *
     * The JSON format (W3C ClearKey):
     *   {"keys":[{"kty":"oct","k":"<KEY_base64url>","kid":"<KID_base64url>"}],"type":"temporary"}
     */
    private static Uri buildClearKeyDataUri(String keys) {
        if (keys == null || keys.isEmpty()) return null;
        StringBuilder sb = new StringBuilder("{\"keys\":[");
        boolean first = true;
        for (String pair : keys.split(",")) {
            pair = pair.trim();
            if (pair.isEmpty()) continue;
            int colon = pair.indexOf(':');
            if (colon < 1) continue;
            String kidHex = pair.substring(0, colon).trim();
            String keyHex = pair.substring(colon + 1).trim();
            String kidB64 = hexToBase64Url(kidHex);
            String keyB64 = hexToBase64Url(keyHex);
            if (kidB64 == null || keyB64 == null) continue;
            if (!first) sb.append(',');
            first = false;
            sb.append("{\"kty\":\"oct\",\"k\":\"").append(keyB64)
              .append("\",\"kid\":\"").append(kidB64).append("\"}");
        }
        sb.append("],\"type\":\"temporary\"}");
        byte[] json = sb.toString().getBytes(StandardCharsets.UTF_8);
        return Uri.parse("data:application/json;base64,"
                + Base64.encodeToString(json, Base64.NO_WRAP));
    }

    private static String hexToBase64Url(String hex) {
        try {
            if (hex.length() % 2 != 0) hex = "0" + hex;
            byte[] bytes = new byte[hex.length() / 2];
            for (int i = 0; i < bytes.length; i++)
                bytes[i] = (byte) Integer.parseInt(hex.substring(i * 2, i * 2 + 2), 16);
            return Base64.encodeToString(bytes, Base64.URL_SAFE | Base64.NO_WRAP | Base64.NO_PADDING);
        } catch (Exception e) {
            Log.e(TAG, "hexToBase64Url failed: " + hex);
            return null;
        }
    }

    /**
     * A MediaDrmCallback that serves a pre-built ClearKey JSON response locally,
     * without any network request. This avoids ExoPlayer trying to POST to a
     * data: URI and getting a network error.
     */
    private static class LocalClearKeyCallback implements androidx.media3.exoplayer.drm.MediaDrmCallback {
        private final byte[] licenseResponse;

        LocalClearKeyCallback(String dataUri) {
            // dataUri is "data:application/json;base64,<b64>" — decode the JSON bytes
            byte[] decoded;
            try {
                String b64 = dataUri.substring(dataUri.indexOf(',') + 1);
                decoded = Base64.decode(b64, Base64.NO_WRAP);
            } catch (Exception e) {
                decoded = "{}".getBytes(StandardCharsets.UTF_8);
            }
            licenseResponse = decoded;
        }

        @Override
        public byte[] executeProvisionRequest(java.util.UUID uuid,
                androidx.media3.exoplayer.drm.ExoMediaDrm.ProvisionRequest request) {
            return new byte[0];
        }

        @Override
        public byte[] executeKeyRequest(java.util.UUID uuid,
                androidx.media3.exoplayer.drm.ExoMediaDrm.KeyRequest request) {
            // Return the ClearKey JSON directly — no network needed
            return licenseResponse;
        }
    }

    // ── Controls ─────────────────────────────────────────────────────────────

    private void toggleControls() {
        if (controlsLocked) return;
        if (controlsVisible) hideControlsOverlay(); else showControlsOverlay();
    }

    private void lockControls() {
        controlsLocked = true;
        controlsOverlay.setVisibility(View.GONE);
        controlsVisible = false;
        android.widget.ImageView indicator = findViewById(R.id.ivLocked);
        if (indicator != null) {
            indicator.setImageResource(R.drawable.ic_lock);
            indicator.setVisibility(View.VISIBLE);
        }
        View lockButton = findViewById(R.id.btnLockTop);
        if (lockButton instanceof android.widget.ImageButton) ((android.widget.ImageButton) lockButton).setImageResource(R.drawable.ic_unlock);
        handler.removeCallbacks(hideControls);
        android.widget.Toast.makeText(this, "Controls locked · Tap lock to unlock", android.widget.Toast.LENGTH_SHORT).show();
    }

    private void unlockControls() {
        if (!controlsLocked) return;
        controlsLocked = false;
        android.widget.ImageView indicator = findViewById(R.id.ivLocked);
        if (indicator != null) indicator.setVisibility(View.GONE);
        View lockButton = findViewById(R.id.btnLockTop);
        if (lockButton instanceof android.widget.ImageButton) ((android.widget.ImageButton) lockButton).setImageResource(R.drawable.ic_lock);
        showControlsOverlay();
        android.widget.Toast.makeText(this, "Controls unlocked", android.widget.Toast.LENGTH_SHORT).show();
    }

    private void showControlsOverlay() {
        if (controlsLocked) return;
        controlsVisible = true;
        controlsOverlay.setVisibility(View.VISIBLE);
        handler.removeCallbacks(hideControls);
        handler.postDelayed(hideControls, 4_000);
    }

    private void hideControlsOverlay() {
        controlsVisible = false;
        controlsOverlay.setVisibility(View.GONE);
    }

    private void updatePlayPauseButton() {
        View button = findViewById(R.id.btnPlayPause);
        if (button instanceof ImageView) ((ImageView) button).setImageResource(
                player != null && player.isPlaying() ? R.drawable.ic_pause : R.drawable.ic_play_arrow);
    }

    private void retryPlay() {
        errorOverlay.setVisibility(View.GONE);
        if (player != null) { player.prepare(); player.play(); }
    }

    private void updateBitrateInfo() {
        if (player == null) return;
        long bps = player.getVideoFormat() != null ? player.getVideoFormat().bitrate : -1;
        if (bps > 0) {
            String br = bps >= 1_000_000
                    ? String.format(Locale.US, "%.1f Mbps", bps / 1_000_000.0)
                    : String.format(Locale.US, "%d Kbps", bps / 1_000);
            tvBitrate.setText(br);
            if (tvBitrateEpg != null) tvBitrateEpg.setText(br);
        }
    }

    private void updateCurrentTime() {
        if (tvCurrentTime != null)
            tvCurrentTime.setText(new SimpleDateFormat("HH:mm", Locale.getDefault()).format(new Date()));
    }

    private void showAspectModeDialog() {
        final String[] modes = {"Fit", "Fill", "Zoom", "Full"};
        new androidx.appcompat.app.AlertDialog.Builder(this, R.style.NexDialog)
                .setTitle("Screen mode")
                .setSingleChoiceItems(modes, aspectModeIndex, (dialog, which) -> {
                    applyAspectMode(which, true);
                    dialog.dismiss();
                }).setNegativeButton("CANCEL", null).show();
    }

    private void applyAspectMode(int mode, boolean announce) {
        aspectModeIndex = mode;
        switch (mode) {
            case 0:  // Fit - whole picture visible, original ratio
                playerView.setResizeMode(AspectRatioFrameLayout.RESIZE_MODE_FIT);
                if (announce) showSystemBars(); break;
            case 1:  // Fill - stretch to the screen
                playerView.setResizeMode(AspectRatioFrameLayout.RESIZE_MODE_FILL);
                if (announce) showSystemBars(); break;
            case 2:  // Zoom - crop to cover the screen, ratio kept
                playerView.setResizeMode(AspectRatioFrameLayout.RESIZE_MODE_ZOOM);
                if (announce) showSystemBars(); break;
            default: // Full - zoom + hide system bars
                playerView.setResizeMode(AspectRatioFrameLayout.RESIZE_MODE_ZOOM);
                hideSystemBars(); break;
        }
        if (btnFitLabel != null) btnFitLabel.setText(ASPECT_LABELS[mode]);
        if (announce) Toast.makeText(this, ASPECT_LABELS[mode] + " mode", Toast.LENGTH_SHORT).show();
    }

    private void toggleImmersiveMode() {
        boolean hidden = (getWindow().getDecorView().getSystemUiVisibility()
                & View.SYSTEM_UI_FLAG_FULLSCREEN) != 0;
        if (hidden) showSystemBars(); else hideSystemBars();
        if (btnFullscreenIcon != null) btnFullscreenIcon.setImageResource(
                hidden ? R.drawable.ic_fullscreen : R.drawable.ic_fullscreen_exit);
        android.widget.Toast.makeText(this, hidden ? "Fullscreen off" : "Fullscreen on",
                android.widget.Toast.LENGTH_SHORT).show();
    }

    private void hideSystemBars() {
        getWindow().getDecorView().setSystemUiVisibility(
                View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY | View.SYSTEM_UI_FLAG_LAYOUT_STABLE);
    }

    private void showSystemBars() {
        getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LAYOUT_STABLE);
    }

    private void updateStreamProgress() {
        if (player == null || playerProgress == null) return;
        long duration = player.getDuration();
        boolean vod = player.isCurrentMediaItemSeekable() && duration > 0
                && duration != C.TIME_UNSET && !player.isCurrentMediaItemLive();
        playerProgress.setSecondaryProgress(Math.max(0, Math.min(SEEK_MAX, player.getBufferedPercentage() * (SEEK_MAX / 100))));
        if (userSeeking) return;
        if (vod) {
            long pos = player.getCurrentPosition();
            playerProgress.setProgress((int) Math.max(0, Math.min(SEEK_MAX, (pos * SEEK_MAX) / duration)));
            updateTimeLabels(pos, duration, false);
        } else {
            // Live streams stay pinned to the live edge.
            playerProgress.setProgress(SEEK_MAX);
            updateTimeLabels(0, 0, true);
        }
    }

    private void updateTimeLabels(long pos, long duration, boolean live) {
        if (tvLiveLabel != null) tvLiveLabel.setVisibility(live ? View.VISIBLE : View.GONE);
        if (tvLiveElapsed == null) return;
        tvLiveElapsed.setVisibility(live ? View.GONE : View.VISIBLE);
        if (!live) tvLiveElapsed.setText(formatTime(pos) + "  ·  " + formatTime(duration));
    }

    private static String formatTime(long ms) {
        long total = Math.max(0, ms) / 1000;
        long h = total / 3600, m = (total % 3600) / 60, sec = total % 60;
        return h > 0 ? String.format(Locale.US, "%d:%02d:%02d", h, m, sec)
                     : String.format(Locale.US, "%02d:%02d", m, sec);
    }

    private void enterPip() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
            enterPictureInPictureMode(
                    new PictureInPictureParams.Builder().setAspectRatio(new Rational(16, 9)).build());
    }

    private void showQualityAudioPanel() {
        final int accent = ThemeManager.get(this).accent;
        final android.widget.LinearLayout content = new android.widget.LinearLayout(this);
        content.setOrientation(android.widget.LinearLayout.VERTICAL);
        content.setPadding(22, 18, 22, 18);
        content.setBackgroundColor(0xFF15161B);

        TextView heading = new TextView(this);
        heading.setText("Quality & Audio"); heading.setTextColor(0xFFFFFFFF);
        heading.setTextSize(19); heading.setTypeface(null, android.graphics.Typeface.BOLD);
        content.addView(heading);
        TextView subtitle = new TextView(this);
        subtitle.setText("Choose the best stream for your device");
        subtitle.setTextColor(0xFF9A9DA8); subtitle.setTextSize(12);
        subtitle.setPadding(0, 4, 0, 14); content.addView(subtitle);

        android.widget.LinearLayout tabs = new android.widget.LinearLayout(this);
        tabs.setOrientation(android.widget.LinearLayout.HORIZONTAL);
        TextView video = makeDialogTab("VIDEO", true, accent);
        TextView audio = makeDialogTab("AUDIO", false, accent);
        tabs.addView(video, new android.widget.LinearLayout.LayoutParams(0, -2, 1));
        tabs.addView(audio, new android.widget.LinearLayout.LayoutParams(0, -2, 1));
        content.addView(tabs);

        android.widget.LinearLayout options = new android.widget.LinearLayout(this);
        options.setOrientation(android.widget.LinearLayout.VERTICAL);
        options.setPadding(0, 14, 0, 0); content.addView(options);
        final androidx.appcompat.app.AlertDialog dialog = new androidx.appcompat.app.AlertDialog.Builder(this, R.style.NexDialog)
                .setView(content).setNegativeButton("CLOSE", null).create();

        video.setOnClickListener(v -> {
            video.setTextColor(0xFFFFFFFF); audio.setTextColor(0xFFB9BBC4);
            video.setBackgroundTintList(android.content.res.ColorStateList.valueOf(accent));
            audio.setBackgroundColor(0xFF25262C);
            populateTrackOptions(options, C.TRACK_TYPE_VIDEO, false, dialog);
        });
        audio.setOnClickListener(v -> {
            audio.setTextColor(0xFFFFFFFF); video.setTextColor(0xFFB9BBC4);
            audio.setBackgroundTintList(android.content.res.ColorStateList.valueOf(accent));
            video.setBackgroundColor(0xFF25262C);
            populateTrackOptions(options, C.TRACK_TYPE_AUDIO, false, dialog);
        });
        populateTrackOptions(options, C.TRACK_TYPE_VIDEO, false, dialog);
        dialog.show();
    }

    private TextView makeDialogTab(String label, boolean selected, int accent) {
        TextView tab = new TextView(this);
        tab.setText(label); tab.setGravity(android.view.Gravity.CENTER);
        tab.setTextSize(13); tab.setTypeface(null, android.graphics.Typeface.BOLD);
        tab.setTextColor(selected ? 0xFFFFFFFF : 0xFFB9BBC4);
        tab.setPadding(12, 13, 12, 13);
        android.graphics.drawable.GradientDrawable bg = new android.graphics.drawable.GradientDrawable();
        bg.setCornerRadius(28); bg.setColor(selected ? accent : 0xFF25262C);
        tab.setBackground(bg); return tab;
    }

    private void showTrackSelectionDialog(int trackType, boolean captions) {
        final int accent = ThemeManager.get(this).accent;
        android.widget.LinearLayout box = new android.widget.LinearLayout(this);
        box.setOrientation(android.widget.LinearLayout.VERTICAL); box.setPadding(20, 18, 20, 12);
        TextView title = new TextView(this);
        title.setText(captions ? "Subtitles & Captions" : "Audio tracks");
        title.setTag("dialog-title");
        title.setTextColor(0xFFFFFFFF); title.setTextSize(18);
        title.setTypeface(null, android.graphics.Typeface.BOLD); box.addView(title);
        androidx.appcompat.app.AlertDialog dialog = new androidx.appcompat.app.AlertDialog.Builder(this, R.style.NexDialog)
                .setView(box).setNegativeButton("CLOSE", null).create();
        populateTrackOptions(box, trackType, captions, dialog);
        dialog.show();
    }

    private void populateTrackOptions(android.widget.LinearLayout container, int trackType,
                                      boolean captions, androidx.appcompat.app.AlertDialog dialog) {
        int firstOption = (container.getChildCount() > 0
                && "dialog-title".equals(container.getChildAt(0).getTag())) ? 1 : 0;
        if (container.getChildCount() > firstOption) {
            container.removeViews(firstOption, container.getChildCount() - firstOption);
        }
        addTrackOption(container, trackType == C.TRACK_TYPE_VIDEO ? "Auto · Adaptive" :
                (captions ? "Off · No captions" : "Auto · Default audio"), () -> {
            if (player != null) {
                TrackSelectionParameters.Builder b = player.getTrackSelectionParameters().buildUpon()
                        .clearOverridesOfType(trackType).setTrackTypeDisabled(trackType, captions);
                player.setTrackSelectionParameters(b.build());
                android.widget.Toast.makeText(this, captions ? "Captions off" : "Automatic selection", android.widget.Toast.LENGTH_SHORT).show();
            }
            dialog.dismiss();
        }, true);

        if (player == null) return;
        Tracks tracks = player.getCurrentTracks();
        boolean found = false;
        for (Tracks.Group group : tracks.getGroups()) {
            if (group.getType() != trackType) continue;
            for (int i = 0; i < group.length; i++) {
                if (!group.isTrackSupported(i)) continue;
                found = true;
                final int trackIndex = i;
                androidx.media3.common.Format format = group.getTrackFormat(i);
                String label;
                if (trackType == C.TRACK_TYPE_VIDEO) {
                    label = format.height > 0 ? format.height + "p" : (format.label != null ? format.label : "Video track");
                    if (format.bitrate > 0) label += "  ·  " + (format.bitrate / 1000) + " Kbps";
                } else {
                    label = format.label != null ? format.label : (format.language != null ? format.language : "Audio " + (i + 1));
                    if (format.channelCount > 0) label += "  ·  " + format.channelCount + " ch";
                }
                final String choice = label;
                addTrackOption(container, label, () -> {
                    TrackSelectionOverride override = new TrackSelectionOverride(group.getMediaTrackGroup(), java.util.Collections.singletonList(trackIndex));
                    TrackSelectionParameters.Builder b = player.getTrackSelectionParameters().buildUpon()
                            .clearOverridesOfType(trackType).setTrackTypeDisabled(trackType, false)
                            .setOverrideForType(override);
                    player.setTrackSelectionParameters(b.build());
                    android.widget.Toast.makeText(this, choice + " selected", android.widget.Toast.LENGTH_SHORT).show();
                    dialog.dismiss();
                }, false);
            }
        }
        if (!found) {
            TextView empty = new TextView(this);
            empty.setText(trackType == C.TRACK_TYPE_VIDEO ? "The stream uses its native adaptive quality." :
                    (captions ? "No captions are available in this stream." : "No alternate audio tracks are available."));
            empty.setTextColor(0xFF9A9DA8); empty.setTextSize(13); empty.setPadding(12, 16, 12, 16);
            container.addView(empty);
        }
    }

    private void addTrackOption(android.widget.LinearLayout container, String label, Runnable action, boolean highlighted) {
        TextView row = new TextView(this);
        row.setText(label + "     ›"); row.setTextColor(0xFFFFFFFF); row.setTextSize(14);
        row.setPadding(16, 15, 16, 15);
        android.graphics.drawable.GradientDrawable bg = new android.graphics.drawable.GradientDrawable();
        bg.setColor(highlighted ? 0xFF303139 : 0xFF202127); bg.setCornerRadius(16);
        row.setBackground(bg);
        android.widget.LinearLayout.LayoutParams lp = new android.widget.LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = 7; container.addView(row, lp); row.setOnClickListener(v -> action.run());
    }

    private void showChannelPicker() {
        if (channelList == null || channelList.isEmpty()) { showStreamInfo(); return; }
        String[] names = new String[channelList.size()];
        int selected = 0;
        for (int i = 0; i < channelList.size(); i++) {
            Channel item = channelList.get(i);
            names[i] = item.getName() == null ? "Channel " + (i + 1) : item.getName();
            if (item.getUrl() != null && item.getUrl().equals(channel.getUrl())) selected = i;
        }
        new androidx.appcompat.app.AlertDialog.Builder(this, R.style.NexDialog)
                .setTitle("Channels")
                .setSingleChoiceItems(names, selected, (dialog, which) -> {
                    Channel next = channelList.get(which);
                    dialog.dismiss();
                    if (next.getUrl() != null && !next.getUrl().equals(channel.getUrl())) {
                        channel = next;
                        setupChannel();
                        applyAspectMode(0, true);
                        if (player != null) { player.release(); player = null; }
                        errorOverlay.setVisibility(View.GONE);
                        initPlayer();
                        showControlsOverlay();
                    }
                }).setNegativeButton("CLOSE", null).show();
    }

    private void showStreamInfo() {
        StringBuilder sb = new StringBuilder();
        sb.append("URL:\n").append(channel.getUrl()).append("\n\n");
        if (notEmpty(channel.getUserAgent())) sb.append("User-Agent:\n").append(channel.getUserAgent()).append("\n\n");
        if (notEmpty(channel.getReferer()))   sb.append("Referer:\n").append(channel.getReferer()).append("\n\n");
        if (notEmpty(channel.getOrigin()))    sb.append("Origin:\n").append(channel.getOrigin()).append("\n\n");
        if (notEmpty(channel.getCookie()))    sb.append("Cookie:\n").append(channel.getCookie()).append("\n\n");
        if (notEmpty(channel.getDrmLicenseUrl())) sb.append("DRM License URL:\n").append(channel.getDrmLicenseUrl()).append("\n\n");
        if (notEmpty(channel.getDrmKeys()))   sb.append("DRM Keys:\n").append(channel.getDrmKeys());

        new androidx.appcompat.app.AlertDialog.Builder(this, R.style.NexDialog)
                .setTitle(channel.getName())
                .setMessage(sb.toString().trim())
                .setPositiveButton("OK", null)
                .show();
    }

    @Override
    public void onPictureInPictureModeChanged(boolean inPip) {
        super.onPictureInPictureModeChanged(inPip);
        if (controlsOverlay != null)
            controlsOverlay.setVisibility(inPip || !controlsVisible ? View.GONE : View.VISIBLE);
    }
}
