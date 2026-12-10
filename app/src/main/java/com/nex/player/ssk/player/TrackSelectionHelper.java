package com.nex.player.ssk.player;

import com.nex.player.ssk.R;

import android.app.Dialog;
import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.text.Spannable;
import android.text.SpannableString;
import android.text.style.ForegroundColorSpan;
import android.text.style.StyleSpan;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.media3.common.C;
import androidx.media3.common.Format;
import androidx.media3.common.MediaItem;
import androidx.media3.common.MimeTypes;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector;
import androidx.media3.exoplayer.trackselection.MappingTrackSelector;
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector.Parameters;
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector.SelectionOverride;
import androidx.media3.ui.PlayerView;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;

@androidx.annotation.OptIn(markerClass = androidx.media3.common.util.UnstableApi.class)
public class TrackSelectionHelper {

    private Context context;
    private ExoPlayer player;
    private DefaultTrackSelector trackSelector;
    private PlayerView playerView;
    private boolean isTv;  // true when running on TV

    private int selectedResolutionIndex = -1; // 0 = Auto
    private int selectedAudioIndex = 0;        // now index of actual audio track (no mute)
    private int selectedSpeedIndex = 3;        // default "Normal" (1.0x)
    private int selectedSubtitleIndex = 0;     // 0 = Off

    private static final String[] SPEED_LABELS = {"0.25x", "0.5x", "0.75x", "Normal", "1.25x", "1.5x", "2x"};
    private static final float[] SPEED_VALUES = {0.25f, 0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 2.0f};

    private static final int ACCENT_COLOR = Color.parseColor("#FF0000");
    private static final int SHEET_BG_COLOR = Color.parseColor("#DD1B1B1B");
    private static final int ROW_SELECTED_BG = Color.parseColor("#3D1010");
    private static final int SECONDARY_TEXT_COLOR = Color.parseColor("#B3FFFFFF");

    public TrackSelectionHelper(Context context, PlayerView playerView, ExoPlayer player,
                                DefaultTrackSelector trackSelector, boolean isTv) {
        this.context = context;
        this.player = player;
        this.trackSelector = trackSelector;
        this.playerView = playerView;
        this.isTv = isTv;
    }

    public void setPlayer(ExoPlayer player) {
        this.player = player;
    }

    public void initializePlayer(final String videoUrl) {
        playerView.setPlayer(player);
        Uri videoUri = Uri.parse(videoUrl);
        MediaItem mediaItem = new MediaItem.Builder()
                .setUri(videoUri)
                .build();
        player.setMediaItem(mediaItem);
        player.prepare();
        player.play();
    }

    // =========================================================================
    // MAIN SETTINGS PANEL (Video / Audio tabs, slides in from the right)
    // =========================================================================

    private static class TrackOption {
        String primaryLabel;
        String secondaryLabel;
        int rendererIndex;
        SelectionOverride override; // null means "Auto" / "None"
        boolean isMuteOption;       // no longer used, kept for compatibility

        TrackOption(String primaryLabel, String secondaryLabel, int rendererIndex,
                    SelectionOverride override, boolean isMuteOption) {
            this.primaryLabel = primaryLabel;
            this.secondaryLabel = secondaryLabel;
            this.rendererIndex = rendererIndex;
            this.override = override;
            this.isMuteOption = isMuteOption;
        }
    }

    public void showSettingsDialog() {
        MappingTrackSelector.MappedTrackInfo mappedTrackInfo = trackSelector.getCurrentMappedTrackInfo();
        if (mappedTrackInfo == null) {
            Toast.makeText(context, "Track info not available", Toast.LENGTH_SHORT).show();
            return;
        }

        // ---- Build VIDEO options ----
        List<TrackOption> videoOptions = new ArrayList<>();
        int videoRendererIndex = -1;

        for (int rendererIndex = 0; rendererIndex < mappedTrackInfo.getRendererCount(); rendererIndex++) {
            if (mappedTrackInfo.getRendererType(rendererIndex) == C.TRACK_TYPE_VIDEO) {
                videoRendererIndex = rendererIndex;
                videoOptions.add(new TrackOption("Auto", "Adaptive", rendererIndex, null, false));

                for (int groupIndex = 0; groupIndex < mappedTrackInfo.getTrackGroups(rendererIndex).length; groupIndex++) {
                    for (int trackIndex = 0; trackIndex < mappedTrackInfo.getTrackGroups(rendererIndex).get(groupIndex).length; trackIndex++) {
                        Format format = mappedTrackInfo.getTrackGroups(rendererIndex).get(groupIndex).getFormat(trackIndex);
                        String resLabel = getResolutionLabel(format.width, format.height);
                        String codec = getCodecLabel(format.sampleMimeType);
                        String bitrate = formatBitrate(format.bitrate);

                        StringBuilder secondary = new StringBuilder();
                        if (!codec.isEmpty()) secondary.append(codec);
                        if (!bitrate.isEmpty()) {
                            if (secondary.length() > 0) secondary.append(" • ");
                            secondary.append(bitrate);
                        }

                        videoOptions.add(new TrackOption(resLabel, secondary.toString(), rendererIndex,
                                new SelectionOverride(groupIndex, trackIndex), false));
                    }
                }
                break;
            }
        }

        if (selectedResolutionIndex < 0 || selectedResolutionIndex >= videoOptions.size()) {
            int currentIdx = getCurrentVideoOptionIndex(videoOptions, videoRendererIndex, mappedTrackInfo);
            selectedResolutionIndex = currentIdx >= 0 ? currentIdx : 0;
        }

        // ---- Build AUDIO options (no mute option) ----
        List<TrackOption> audioOptions = new ArrayList<>();
        int audioRendererIndex = -1;

        for (int rendererIndex = 0; rendererIndex < mappedTrackInfo.getRendererCount(); rendererIndex++) {
            if (mappedTrackInfo.getRendererType(rendererIndex) == C.TRACK_TYPE_AUDIO) {
                audioRendererIndex = rendererIndex;

                List<String> rawLabels = new ArrayList<>();
                for (int groupIndex = 0; groupIndex < mappedTrackInfo.getTrackGroups(rendererIndex).length; groupIndex++) {
                    for (int trackIndex = 0; trackIndex < mappedTrackInfo.getTrackGroups(rendererIndex).get(groupIndex).length; trackIndex++) {
                        Format format = mappedTrackInfo.getTrackGroups(rendererIndex).get(groupIndex).getFormat(trackIndex);
                        String lang = getAudioLanguageLabel(format, rawLabels.size());
                        rawLabels.add(lang);
                        String channels = getChannelLabel(format.channelCount);

                        audioOptions.add(new TrackOption(lang, channels, rendererIndex,
                                new SelectionOverride(groupIndex, trackIndex), false));
                    }
                }
                break;
            }
        }

        // Adjust selectedAudioIndex: now it should point to a real track (or 0 if none)
        if (audioOptions.isEmpty()) {
            selectedAudioIndex = 0;
        } else if (selectedAudioIndex < 0 || selectedAudioIndex >= audioOptions.size()) {
            int currentIdx = getCurrentAudioOptionIndex(audioOptions, audioRendererIndex, mappedTrackInfo);
            selectedAudioIndex = currentIdx >= 0 ? currentIdx : 0;
        }

        showRightPanel(videoOptions, audioOptions, mappedTrackInfo);
    }

    private void showRightPanel(List<TrackOption> videoOptions, List<TrackOption> audioOptions,
                                MappingTrackSelector.MappedTrackInfo mappedTrackInfo) {

        final Dialog dialog = new Dialog(context, R.style.CustomDialogTheme);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);

        int dp4 = AndroidUtilities.dp(4);
        int dp8 = AndroidUtilities.dp(8);
        int dp12 = AndroidUtilities.dp(12);
        int dp16 = AndroidUtilities.dp(16);
        int dp20 = AndroidUtilities.dp(20);

        LinearLayout root = new LinearLayout(context);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp16, dp20, dp16, dp16);

        GradientDrawable sheetBg = new GradientDrawable();
        sheetBg.setColor(SHEET_BG_COLOR);
        sheetBg.setCornerRadii(new float[]{
                AndroidUtilities.dp(20), AndroidUtilities.dp(20),
                0, 0,
                0, 0,
                AndroidUtilities.dp(20), AndroidUtilities.dp(20)
        });
        root.setBackground(sheetBg);

        // ---- Drag handle ----
        View dragHandle = new View(context);
        GradientDrawable handleBg = new GradientDrawable();
        handleBg.setColor(Color.parseColor("#66FFFFFF"));
        handleBg.setCornerRadius(AndroidUtilities.dp(4));
        dragHandle.setBackground(handleBg);
        LinearLayout.LayoutParams handleParams = new LinearLayout.LayoutParams(AndroidUtilities.dp(36), AndroidUtilities.dp(4));
        handleParams.gravity = Gravity.CENTER_HORIZONTAL;
        handleParams.bottomMargin = dp16;
        root.addView(dragHandle, handleParams);

        // ---- Tab pill container ----
        LinearLayout tabContainer = new LinearLayout(context);
        tabContainer.setOrientation(LinearLayout.HORIZONTAL);
        GradientDrawable tabBg = new GradientDrawable();
        tabBg.setColor(Color.parseColor("#33FFFFFF"));
        tabBg.setCornerRadius(AndroidUtilities.dp(24));
        tabContainer.setBackground(tabBg);
        tabContainer.setPadding(dp4, dp4, dp4, dp4);

        TextView tabVideo = new TextView(context);
        TextView tabAudio = new TextView(context);

        setupTabButton(tabVideo, "Video");
        setupTabButton(tabAudio, "Audio");

        tabVideo.setFocusable(true);
        tabVideo.setFocusableInTouchMode(true);
        tabAudio.setFocusable(true);
        tabAudio.setFocusableInTouchMode(true);

        LinearLayout.LayoutParams tabButtonParams = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        tabContainer.addView(tabVideo, tabButtonParams);
        tabContainer.addView(tabAudio, tabButtonParams);

        LinearLayout.LayoutParams tabContainerParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        tabContainerParams.bottomMargin = dp8;
        root.addView(tabContainer, tabContainerParams);

        // ---- Scrollable list area ----
        ScrollView scrollView = new ScrollView(context);
        LinearLayout.LayoutParams scrollParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f);
        scrollView.setLayoutParams(scrollParams);

        LinearLayout videoListContainer = new LinearLayout(context);
        videoListContainer.setOrientation(LinearLayout.VERTICAL);
        videoListContainer.setPadding(0, dp8, 0, 0);

        LinearLayout audioListContainer = new LinearLayout(context);
        audioListContainer.setOrientation(LinearLayout.VERTICAL);
        audioListContainer.setPadding(0, dp8, 0, 0);
        audioListContainer.setVisibility(View.GONE);

        FrameLayout listSwitcher = new FrameLayout(context);
        listSwitcher.addView(videoListContainer, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        listSwitcher.addView(audioListContainer, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        scrollView.addView(listSwitcher, new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        root.addView(scrollView);

        // ---- Populate VIDEO rows ----
        for (int i = 0; i < videoOptions.size(); i++) {
            final TrackOption option = videoOptions.get(i);
            final int indexFinal = i;
            boolean isSelected = (i == selectedResolutionIndex);

            View row = buildOptionRow(option.primaryLabel, option.secondaryLabel, isSelected);
            row.setId(View.generateViewId());

            row.setOnClickListener(v -> {
                selectedResolutionIndex = indexFinal;
                applyVideoSelection(option, mappedTrackInfo);
                dialog.dismiss();
            });

            row.setOnKeyListener((v, keyCode, event) -> {
                if (event.getAction() == KeyEvent.ACTION_DOWN &&
                        (keyCode == KeyEvent.KEYCODE_DPAD_CENTER || keyCode == KeyEvent.KEYCODE_ENTER || keyCode == KeyEvent.KEYCODE_NUMPAD_ENTER)) {
                    v.performClick();
                    return true;
                }
                return false;
            });

            videoListContainer.addView(row);
        }

        // Chain focus for video rows
        for (int i = 0; i < videoListContainer.getChildCount(); i++) {
            View row = videoListContainer.getChildAt(i);
            if (i > 0) {
                row.setNextFocusUpId(videoListContainer.getChildAt(i - 1).getId());
            }
            if (i < videoListContainer.getChildCount() - 1) {
                row.setNextFocusDownId(videoListContainer.getChildAt(i + 1).getId());
            }
        }

        // ---- Populate AUDIO rows ----
        for (int i = 0; i < audioOptions.size(); i++) {
            final TrackOption option = audioOptions.get(i);
            final int indexFinal = i;
            boolean isSelected = (i == selectedAudioIndex);

            View row = buildOptionRow(option.primaryLabel, option.secondaryLabel, isSelected);
            row.setId(View.generateViewId());

            row.setOnClickListener(v -> {
                selectedAudioIndex = indexFinal;
                applyAudioSelection(option, mappedTrackInfo);
                dialog.dismiss();
            });

            row.setOnKeyListener((v, keyCode, event) -> {
                if (event.getAction() == KeyEvent.ACTION_DOWN &&
                        (keyCode == KeyEvent.KEYCODE_DPAD_CENTER || keyCode == KeyEvent.KEYCODE_ENTER || keyCode == KeyEvent.KEYCODE_NUMPAD_ENTER)) {
                    v.performClick();
                    return true;
                }
                return false;
            });

            audioListContainer.addView(row);
        }

        // Chain focus for audio rows
        for (int i = 0; i < audioListContainer.getChildCount(); i++) {
            View row = audioListContainer.getChildAt(i);
            if (i > 0) {
                row.setNextFocusUpId(audioListContainer.getChildAt(i - 1).getId());
            }
            if (i < audioListContainer.getChildCount() - 1) {
                row.setNextFocusDownId(audioListContainer.getChildAt(i + 1).getId());
            }
        }

        // ---- Tab switching logic ----
        tabVideo.setOnClickListener(v -> {
            activateTab(tabVideo, tabAudio);
            videoListContainer.setVisibility(View.VISIBLE);
            audioListContainer.setVisibility(View.GONE);
            if (videoListContainer.getChildCount() > 0) {
                videoListContainer.getChildAt(selectedResolutionIndex).requestFocus();
            }
        });

        tabAudio.setOnClickListener(v -> {
            activateTab(tabAudio, tabVideo);
            audioListContainer.setVisibility(View.VISIBLE);
            videoListContainer.setVisibility(View.GONE);
            if (audioListContainer.getChildCount() > 0) {
                audioListContainer.getChildAt(selectedAudioIndex).requestFocus();
            }
        });

        // Default to Video tab active
        activateTab(tabVideo, tabAudio);

        dialog.setContentView(root);

        Window window = dialog.getWindow();
        if (window != null) {
            window.setBackgroundDrawableResource(android.R.color.transparent);

            try {
                int animStyleId = context.getResources().getIdentifier("RightPanelAnimation", "style", context.getPackageName());
                if (animStyleId != 0) {
                    window.setWindowAnimations(animStyleId);
                }
            } catch (Exception ignored) {
            }

            android.view.WindowManager.LayoutParams params = window.getAttributes();
            params.width = AndroidUtilities.dp(300);
            params.height = ViewGroup.LayoutParams.MATCH_PARENT;
            params.gravity = Gravity.END;
            window.setAttributes(params);
        }

        dialog.setOnShowListener(dialogInterface -> {
            if (videoListContainer.getChildCount() > 0) {
                videoListContainer.getChildAt(selectedResolutionIndex).requestFocus();
            }
        });

        dialog.show();
    }

    private void setupTabButton(TextView tab, String text) {
        tab.setText(text);
        tab.setGravity(Gravity.CENTER);
        tab.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        tab.setTypeface(tab.getTypeface(), Typeface.BOLD);
        tab.setPadding(0, AndroidUtilities.dp(10), 0, AndroidUtilities.dp(10));
    }

    private void activateTab(TextView active, TextView inactive) {
        GradientDrawable activeBg = new GradientDrawable();
        activeBg.setColor(ACCENT_COLOR);
        activeBg.setCornerRadius(AndroidUtilities.dp(20));
        active.setBackground(activeBg);
        active.setTextColor(Color.BLACK);

        inactive.setBackground(null);
        inactive.setTextColor(Color.parseColor("#CCFFFFFF"));
    }

    private View buildOptionRow(String primaryLabel, String secondaryLabel, boolean isSelected) {
        int dp16 = AndroidUtilities.dp(16);
        int dp12 = AndroidUtilities.dp(12);

        LinearLayout row = new LinearLayout(context);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp16, dp12, dp16, dp12);
        row.setClickable(true);
        row.setFocusable(true);
        row.setFocusableInTouchMode(true);

        // Show focus box only on TV
        if (isTv) {
            row.setBackgroundResource(R.drawable.dialog_item_focus_selector);
        } else {
            row.setBackgroundColor(Color.TRANSPARENT);
        }

        LinearLayout.LayoutParams rowParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        rowParams.bottomMargin = AndroidUtilities.dp(4);
        row.setLayoutParams(rowParams);

        TextView label = new TextView(context);
        label.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);

        SpannableString spannable;
        if (secondaryLabel != null && !secondaryLabel.isEmpty()) {
            String fullText = primaryLabel + "  •  " + secondaryLabel;
            spannable = new SpannableString(fullText);
            spannable.setSpan(new StyleSpan(Typeface.BOLD), 0, primaryLabel.length(), Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
            spannable.setSpan(new ForegroundColorSpan(isSelected ? ACCENT_COLOR : Color.WHITE), 0, primaryLabel.length(), Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
            spannable.setSpan(new ForegroundColorSpan(SECONDARY_TEXT_COLOR), primaryLabel.length(), fullText.length(), Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
        } else {
            spannable = new SpannableString(primaryLabel);
            spannable.setSpan(new StyleSpan(Typeface.BOLD), 0, primaryLabel.length(), Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
            spannable.setSpan(new ForegroundColorSpan(isSelected ? ACCENT_COLOR : Color.WHITE), 0, primaryLabel.length(), Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
        label.setText(spannable);

        LinearLayout.LayoutParams labelParams = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        row.addView(label, labelParams);

        if (isSelected) {
            ImageView check = new ImageView(context);
            check.setImageDrawable(context.getResources().getDrawable(android.R.drawable.checkbox_on_background));
            check.setColorFilter(ACCENT_COLOR);
            LinearLayout.LayoutParams checkParams = new LinearLayout.LayoutParams(
                    AndroidUtilities.dp(22), AndroidUtilities.dp(22));
            row.addView(check, checkParams);
        }

        row.setOnFocusChangeListener((v, hasFocus) -> {
            if (isTv) {
                if (hasFocus) {
                    v.animate().scaleX(1.03f).scaleY(1.03f).setDuration(150).start();
                } else {
                    v.animate().scaleX(1f).scaleY(1f).setDuration(150).start();
                }
            }
        });

        return row;
    }

    private void applyVideoSelection(TrackOption option, MappingTrackSelector.MappedTrackInfo mappedTrackInfo) {
        if (option.rendererIndex < 0) return;

        if (option.override == null) {
            Parameters parameters = trackSelector.buildUponParameters()
                    .clearSelectionOverrides(option.rendererIndex)
                    .setRendererDisabled(option.rendererIndex, false)
                    .build();
            trackSelector.setParameters(parameters);
        } else {
            Parameters parameters = trackSelector.buildUponParameters()
                    .clearSelectionOverrides(option.rendererIndex)
                    .setSelectionOverride(option.rendererIndex, mappedTrackInfo.getTrackGroups(option.rendererIndex), option.override)
                    .build();
            trackSelector.setParameters(parameters);
        }
    }

    private void applyAudioSelection(TrackOption option, MappingTrackSelector.MappedTrackInfo mappedTrackInfo) {
        if (option.rendererIndex < 0) return;

        // No mute option anymore, so always apply override
        if (option.override != null) {
            Parameters parameters = trackSelector.buildUponParameters()
                    .clearSelectionOverrides(option.rendererIndex)
                    .setRendererDisabled(option.rendererIndex, false)
                    .setSelectionOverride(option.rendererIndex, mappedTrackInfo.getTrackGroups(option.rendererIndex), option.override)
                    .build();
            trackSelector.setParameters(parameters);
        }
    }

    private int getCurrentVideoOptionIndex(List<TrackOption> options, int rendererIndex, MappingTrackSelector.MappedTrackInfo mappedTrackInfo) {
        if (rendererIndex < 0) return -1;
        Parameters parameters = trackSelector.getParameters();
        SelectionOverride current = parameters.getSelectionOverride(rendererIndex, mappedTrackInfo.getTrackGroups(rendererIndex));

        if (current == null) return 0; // Auto

        for (int i = 1; i < options.size(); i++) {
            SelectionOverride o = options.get(i).override;
            if (o != null && o.groupIndex == current.groupIndex && o.length == current.length) {
                boolean match = true;
                for (int t = 0; t < o.length; t++) {
                    if (o.tracks[t] != current.tracks[t]) {
                        match = false;
                        break;
                    }
                }
                if (match) return i;
            }
        }
        return 0;
    }

    private int getCurrentAudioOptionIndex(List<TrackOption> options, int rendererIndex, MappingTrackSelector.MappedTrackInfo mappedTrackInfo) {
        if (rendererIndex < 0) return -1;
        Parameters parameters = trackSelector.getParameters();

        // Since we have no mute option, if renderer is disabled, return first real track (0)
        if (parameters.getRendererDisabled(rendererIndex)) return 0;

        SelectionOverride current = parameters.getSelectionOverride(rendererIndex, mappedTrackInfo.getTrackGroups(rendererIndex));
        if (current == null) return 0; // fallback to first track

        for (int i = 0; i < options.size(); i++) {
            SelectionOverride o = options.get(i).override;
            if (o != null && o.groupIndex == current.groupIndex && o.length == current.length) {
                boolean match = true;
                for (int t = 0; t < o.length; t++) {
                    if (o.tracks[t] != current.tracks[t]) {
                        match = false;
                        break;
                    }
                }
                if (match) return i;
            }
        }
        return 0;
    }

    // =========================================================================
    // PLAYBACK SPEED (right side panel)
    // =========================================================================

    public void showPlaybackSpeedSelection() {
        List<String> labels = new ArrayList<>();
        for (String s : SPEED_LABELS) {
            labels.add(s);
        }

        showRightSideListPanel("PLAYBACK SPEED", labels, selectedSpeedIndex, which -> {
            selectedSpeedIndex = which;
            if (player != null) {
                player.setPlaybackSpeed(SPEED_VALUES[which]);
            }
        });
    }

    // =========================================================================
    // SUBTITLE (right side panel)
    // =========================================================================

    public void showSubtitleTrackSelection() {
        MappingTrackSelector.MappedTrackInfo mappedTrackInfo = trackSelector.getCurrentMappedTrackInfo();
        if (mappedTrackInfo == null) {
            Toast.makeText(context, "Track info not available", Toast.LENGTH_SHORT).show();
            return;
        }

        for (int rendererIndex = 0; rendererIndex < mappedTrackInfo.getRendererCount(); rendererIndex++) {
            if (mappedTrackInfo.getRendererType(rendererIndex) == C.TRACK_TYPE_TEXT) {
                final int rendererIndexFinal = rendererIndex;

                List<SelectionOverride> overrides = new ArrayList<>();
                List<String> languages = new ArrayList<>();

                for (int groupIndex = 0; groupIndex < mappedTrackInfo.getTrackGroups(rendererIndex).length; groupIndex++) {
                    for (int trackIndex = 0; trackIndex < mappedTrackInfo.getTrackGroups(rendererIndex).get(groupIndex).length; trackIndex++) {
                        Format format = mappedTrackInfo.getTrackGroups(rendererIndex).get(groupIndex).getFormat(trackIndex);
                        overrides.add(new SelectionOverride(groupIndex, trackIndex));
                        languages.add(getAudioLanguageLabel(format, languages.size()));
                    }
                }

                if (languages.isEmpty()) {
                    Toast.makeText(context, "No subtitles available", Toast.LENGTH_SHORT).show();
                    return;
                }

                List<String> dedupedLanguages = dedupeLabels(languages);

                List<String> finalLabels = new ArrayList<>();
                finalLabels.add("Off");
                finalLabels.addAll(dedupedLanguages);

                if (selectedSubtitleIndex < 0 || selectedSubtitleIndex >= finalLabels.size()) {
                    selectedSubtitleIndex = 0;
                }

                showRightSideListPanel("SUBTITLE", finalLabels, selectedSubtitleIndex, which -> {
                    selectedSubtitleIndex = which;

                    if (which == 0) {
                        Parameters parameters = trackSelector.buildUponParameters()
                                .clearSelectionOverrides(rendererIndexFinal)
                                .setRendererDisabled(rendererIndexFinal, true)
                                .build();
                        trackSelector.setParameters(parameters);
                    } else {
                        SelectionOverride selectedOverride = overrides.get(which - 1);
                        Parameters parameters = trackSelector.buildUponParameters()
                                .clearSelectionOverrides(rendererIndexFinal)
                                .setRendererDisabled(rendererIndexFinal, false)
                                .setSelectionOverride(rendererIndexFinal, mappedTrackInfo.getTrackGroups(rendererIndexFinal), selectedOverride)
                                .build();
                        trackSelector.setParameters(parameters);
                    }
                });

                return;
            }
        }

        Toast.makeText(context, "No subtitles available", Toast.LENGTH_SHORT).show();
    }

    // =========================================================================
    // GENERIC RIGHT SIDE LIST PANEL (premium UI)
    // =========================================================================

    private interface OnItemSelectedListener {
        void onSelected(int index);
    }

    private void showRightSideListPanel(String title, List<String> labels, int selectedIndex, OnItemSelectedListener listener) {
        final Dialog dialog = new Dialog(context, R.style.CustomDialogTheme);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);

        int dp4 = AndroidUtilities.dp(4);
        int dp8 = AndroidUtilities.dp(8);
        int dp12 = AndroidUtilities.dp(12);
        int dp16 = AndroidUtilities.dp(16);
        int dp20 = AndroidUtilities.dp(20);

        LinearLayout root = new LinearLayout(context);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp16, dp20, dp16, dp16);

        GradientDrawable sheetBg = new GradientDrawable();
        sheetBg.setColor(SHEET_BG_COLOR);
        sheetBg.setCornerRadii(new float[]{
                AndroidUtilities.dp(20), AndroidUtilities.dp(20),
                0, 0,
                0, 0,
                AndroidUtilities.dp(20), AndroidUtilities.dp(20)
        });
        root.setBackground(sheetBg);

        // Drag handle
        View dragHandle = new View(context);
        GradientDrawable handleBg = new GradientDrawable();
        handleBg.setColor(Color.parseColor("#66FFFFFF"));
        handleBg.setCornerRadius(AndroidUtilities.dp(4));
        dragHandle.setBackground(handleBg);
        LinearLayout.LayoutParams handleParams = new LinearLayout.LayoutParams(AndroidUtilities.dp(36), AndroidUtilities.dp(4));
        handleParams.gravity = Gravity.CENTER_HORIZONTAL;
        handleParams.bottomMargin = dp16;
        root.addView(dragHandle, handleParams);

        // Header
        TextView header = new TextView(context);
        header.setText(title);
        header.setTextColor(Color.WHITE);
        header.setTypeface(header.getTypeface(), Typeface.BOLD);
        header.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        header.setLetterSpacing(0.03f);
        LinearLayout.LayoutParams headerParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        headerParams.bottomMargin = dp16;
        root.addView(header, headerParams);

        // Scrollable list
        ScrollView scrollView = new ScrollView(context);
        LinearLayout.LayoutParams scrollParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f);
        scrollView.setLayoutParams(scrollParams);

        LinearLayout rowsContainer = new LinearLayout(context);
        rowsContainer.setOrientation(LinearLayout.VERTICAL);
        scrollView.addView(rowsContainer, new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        root.addView(scrollView);

        // Build rows
        final View[] rowViews = new View[labels.size()];
        for (int i = 0; i < labels.size(); i++) {
            final int index = i;
            boolean isSelected = (i == selectedIndex);

            View row = buildSelectionRow(labels.get(i), isSelected);
            row.setId(View.generateViewId());

            row.setOnClickListener(v -> {
                listener.onSelected(index);
                dialog.dismiss();
            });

            row.setOnKeyListener((v, keyCode, event) -> {
                if (event.getAction() == KeyEvent.ACTION_DOWN &&
                        (keyCode == KeyEvent.KEYCODE_DPAD_CENTER || keyCode == KeyEvent.KEYCODE_ENTER || keyCode == KeyEvent.KEYCODE_NUMPAD_ENTER)) {
                    v.performClick();
                    return true;
                }
                return false;
            });

            rowsContainer.addView(row);
            rowViews[i] = row;
        }

        // Chain focus between rows
        for (int i = 0; i < rowViews.length; i++) {
            if (i > 0) {
                rowViews[i].setNextFocusUpId(rowViews[i - 1].getId());
            }
            if (i < rowViews.length - 1) {
                rowViews[i].setNextFocusDownId(rowViews[i + 1].getId());
            }
        }

        dialog.setContentView(root);

        Window window = dialog.getWindow();
        if (window != null) {
            window.setBackgroundDrawableResource(android.R.color.transparent);

            try {
                int animStyleId = context.getResources().getIdentifier("RightPanelAnimation", "style", context.getPackageName());
                if (animStyleId != 0) {
                    window.setWindowAnimations(animStyleId);
                }
            } catch (Exception ignored) {
            }

            android.view.WindowManager.LayoutParams params = window.getAttributes();
            params.width = AndroidUtilities.dp(300);
            params.height = ViewGroup.LayoutParams.MATCH_PARENT;
            params.gravity = Gravity.END;
            window.setAttributes(params);
        }

        dialog.setOnShowListener(dialogInterface -> {
            if (selectedIndex >= 0 && selectedIndex < rowViews.length) {
                rowViews[selectedIndex].requestFocus();
            }
        });

        dialog.show();
    }

    private View buildSelectionRow(String label, boolean isSelected) {
        int dp16 = AndroidUtilities.dp(16);
        int dp12 = AndroidUtilities.dp(12);

        LinearLayout row = new LinearLayout(context);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp16, dp12, dp16, dp12);
        row.setClickable(true);
        row.setFocusable(true);
        row.setFocusableInTouchMode(true);

        // Show focus box only on TV
        if (isTv) {
            row.setBackgroundResource(R.drawable.dialog_item_focus_selector);
        } else {
            row.setBackgroundColor(Color.TRANSPARENT);
        }

        LinearLayout.LayoutParams rowParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        rowParams.bottomMargin = AndroidUtilities.dp(4);
        row.setLayoutParams(rowParams);

        TextView labelView = new TextView(context);
        labelView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        SpannableString spannable = new SpannableString(label);
        spannable.setSpan(new StyleSpan(Typeface.BOLD), 0, label.length(), Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
        spannable.setSpan(new ForegroundColorSpan(isSelected ? ACCENT_COLOR : Color.WHITE), 0, label.length(), Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
        labelView.setText(spannable);

        LinearLayout.LayoutParams labelParams = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        row.addView(labelView, labelParams);

        if (isSelected) {
            ImageView check = new ImageView(context);
            check.setImageDrawable(context.getResources().getDrawable(android.R.drawable.checkbox_on_background));
            check.setColorFilter(ACCENT_COLOR);
            LinearLayout.LayoutParams checkParams = new LinearLayout.LayoutParams(
                    AndroidUtilities.dp(22), AndroidUtilities.dp(22));
            row.addView(check, checkParams);
        }

        row.setOnFocusChangeListener((v, hasFocus) -> {
            if (isTv) {
                if (hasFocus) {
                    v.animate().scaleX(1.03f).scaleY(1.03f).setDuration(150).start();
                } else {
                    v.animate().scaleX(1f).scaleY(1f).setDuration(150).start();
                }
            }
        });

        return row;
    }

    // =========================================================================
    // HELPERS
    // =========================================================================

    private List<String> dedupeLabels(List<String> labels) {
        List<String> result = new ArrayList<>();
        HashMap<String, Integer> seenCount = new HashMap<>();

        for (String label : labels) {
            int count = seenCount.getOrDefault(label, 0) + 1;
            seenCount.put(label, count);
            if (count == 1) {
                result.add(label);
            } else {
                result.add(label + " (" + count + ")");
            }
        }
        return result;
    }

    private String getAudioLanguageLabel(Format format, int fallbackIndex) {
        if (format.language != null && !format.language.equals("und")) {
            switch (format.language.toLowerCase()) {
                case "hin": case "hi": return "Hindi";
                case "eng": case "en": return "English";
                case "tam": case "ta": return "Tamil";
                case "tel": case "te": return "Telugu";
                case "kan": case "kn": return "Kannada";
                case "mal": case "ml": return "Malayalam";
                case "ben": case "bn": return "Bengali";
                case "mar": case "mr": return "Marathi";
                case "guj": case "gu": return "Gujarati";
                case "pan": case "pa": return "Punjabi";
                case "urd": case "ur": return "Urdu";
                default: return format.language.toUpperCase();
            }
        }
        if (format.label != null) {
            return format.label;
        }
        return "Track " + (fallbackIndex + 1);
    }

    private String getChannelLabel(int channelCount) {
        if (channelCount <= 0) return "";
        if (channelCount == 1) return "Mono";
        if (channelCount == 2) return "Stereo";
        return channelCount + "ch";
    }

    private String getCodecLabel(String mimeType) {
        if (mimeType == null) return "";
        if (mimeType.equals(MimeTypes.VIDEO_H264)) return "H.264";
        if (mimeType.equals(MimeTypes.VIDEO_H265)) return "H.265";
        if (mimeType.equals(MimeTypes.VIDEO_VP9)) return "VP9";
        if (mimeType.equals(MimeTypes.VIDEO_AV1)) return "AV1";
        return "";
    }

    private String formatBitrate(int bitrate) {
        if (bitrate <= 0) return "";
        if (bitrate >= 1_000_000) {
            return String.format(java.util.Locale.US, "%.1f Mbps", bitrate / 1_000_000f);
        } else {
            return String.format(java.util.Locale.US, "%d kbps", bitrate / 1000);
        }
    }

    private String getResolutionLabel(int width, int height) {
        if (height >= 2160) return "4K";
        if (height >= 1440) return "1440p";
        if (height >= 1080) return "1080p";
        if (height >= 720) return "720p";
        if (height >= 540) return "540p";
        if (height >= 480) return "480p";
        if (height >= 360) return "360p";
        if (height >= 240) return "240p";
        if (height >= 180) return "180p";
        if (height >= 144) return "144p";
        return "Low";
    }
}