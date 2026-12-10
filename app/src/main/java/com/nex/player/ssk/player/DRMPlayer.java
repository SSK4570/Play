package com.nex.player.ssk.player;

import android.content.Context;
import android.content.res.Resources;
import android.content.pm.PackageManager;
import android.os.Build;
import android.util.AttributeSet;

import androidx.media3.common.Player;
import androidx.media3.common.Format;
import androidx.media3.common.PlaybackException;
import androidx.media3.common.Tracks;
import androidx.media3.ui.AspectRatioFrameLayout;
import androidx.media3.ui.AspectRatioFrameLayout;
import androidx.media3.ui.PlayerView;
import androidx.media3.ui.SubtitleView;
import androidx.media3.ui.SubtitleView;

import java.util.Collections;

import android.os.Build;
import java.util.Collections;
import java.util.List;


public class DRMPlayer extends PlayerView {
	
	public DRMPlayer(Context context) {
		this(context, null);
	}
	
	public DRMPlayer(Context context, AttributeSet attrs) {
		this(context, attrs, 0);
	}
	
	public DRMPlayer(Context context, AttributeSet attrs, int defStyleAttr) {
		super(context, attrs, defStyleAttr);
		
		setControllerAutoShow(true);
	}
	
	@Override
	protected void onAttachedToWindow() {
		super.onAttachedToWindow();
	}
	
	@Override
	protected void onDetachedFromWindow() {
		super.onDetachedFromWindow();
	}
	
	public static int dpToPx(int dp) {
		return (int) (dp * Resources.getSystem().getDisplayMetrics().density);
	}
	
	public static float pxToDp(float px) {
		return px / Resources.getSystem().getDisplayMetrics().density;
	}
    
    private int trackHeight = 0;
    
	public int getTrackHeight() {
		return trackHeight;
	}
    
    private void setTrackImageViewIcon(int height) {
		
	}
	
	private class PlayerListener implements Player.Listener {
		@Override
		public void onAudioSessionIdChanged(int audioSessionId) {
			
		}
		
		@Override
		public void onIsPlayingChanged(boolean isPlaying) {
			
		}
		
		@Override
		public void onPlayerError(PlaybackException error) {
			if (error.errorCode == PlaybackException.ERROR_CODE_DRM_LICENSE_ACQUISITION_FAILED) {
				
			}
			
			int errorCode = error.errorCode;
			String errorMessage = error.getMessage();
			Throwable cause = error.getCause();
			
		
			System.out.println("Error code: " + errorCode);
			System.out.println("Error message: " + errorMessage);
			android.widget.Toast.makeText(getContext(), errorMessage, android.widget.Toast.LENGTH_LONG).show();
			
			if (cause != null) {
				cause.printStackTrace();
			}
		}
		
		@Override
		public void onTracksChanged(Tracks tracks) {
			if (tracks != null) {
				for (Tracks.Group trackGroup : tracks.getGroups()) {
					for (int i = 0; i < trackGroup.length; i++) {
						Format format = trackGroup.getTrackFormat(i);
						if (format != null && format.height > 0) {
							
							trackHeight = format.height;
							setTrackImageViewIcon(trackHeight);
							return;  
						}
					}
				}
			}
		}
		
		@Override
		public void onPlayerErrorChanged(androidx.media3.common.PlaybackException error) {
			
		}
		
		@Override
		public void onAudioAttributesChanged(androidx.media3.common.AudioAttributes audioAttributes) {
			
		}
		
		@Override
		public void onAvailableCommandsChanged(androidx.media3.common.Player.Commands commands) {
			
		}
		
		@Override
		public void onCues(androidx.media3.common.text.CueGroup cueGroup) {
			
		}
		
		@Override
		public void onCues(java.util.List<androidx.media3.common.text.Cue> cues) {
			
		}
		
		@Override
		public void onDeviceInfoChanged(androidx.media3.common.DeviceInfo deviceInfo) {
			
		}
		
		@Override
		public void onDeviceVolumeChanged(int volume, boolean muted) {
			
		}
		
		@Override
		public void onEvents(androidx.media3.common.Player player, androidx.media3.common.Player.Events events) {
			
		}
		
		@Override
		public void onIsLoadingChanged(boolean isLoading) {
		
		}
		
		@Override
		public void onLoadingChanged(boolean isLoading) {
		
		}
		
		@Override
		public void onMaxSeekToPreviousPositionChanged(long position) {
			
		}
		
		@Override
		public void onMediaItemTransition(androidx.media3.common.MediaItem mediaItem, int reason) {
			
		}
		
		@Override
		public void onMediaMetadataChanged(androidx.media3.common.MediaMetadata mediaMetadata) {
			
		}
		
		@Override
		public void onMetadata(androidx.media3.common.Metadata metadata) {
			
		}
		
		@Override
		public void onPlayWhenReadyChanged(boolean playWhenReady, int reason) {
			
		}
		
		@Override
		public void onPlaybackParametersChanged(androidx.media3.common.PlaybackParameters playbackParameters) {
			
		}
		
		@Override
		public void onPlaybackStateChanged(int playbackState) {
			
		}
		
		@Override
		public void onPlaybackSuppressionReasonChanged(int playbackSuppressionReason) {
		
		}
		
		@Override
		public void onPlayerStateChanged(boolean playWhenReady, int playbackState) {
			
		}
		
		@Override
		public void onPlaylistMetadataChanged(androidx.media3.common.MediaMetadata playlistMetadata) {
			
		}
		
		@Override
		public void onPositionDiscontinuity(int reason) {
			
		}
		
		@Override
		public void onPositionDiscontinuity(androidx.media3.common.Player.PositionInfo oldPosition, androidx.media3.common.Player.PositionInfo newPosition, int reason) {
			
		}
		
		@Override
		public void onRenderedFirstFrame() {
			
		}
		
		@Override
		public void onRepeatModeChanged(int repeatMode) {
			
		}
		
		@Override
		public void onSeekBackIncrementChanged(long seekBackIncrement) {
			
		}
		
		@Override
		public void onSeekForwardIncrementChanged(long seekForwardIncrement) {

		}
		
		@Override
		public void onShuffleModeEnabledChanged(boolean shuffleModeEnabled) {
			
		}
		
		@Override
		public void onSkipSilenceEnabledChanged(boolean skipSilenceEnabled) {
		
		}
		
		@Override
		public void onSurfaceSizeChanged(int width, int height) {
			
		}
		
		@Override
		public void onTimelineChanged(androidx.media3.common.Timeline timeline, int reason) {
			
		}
		
		@Override
		public void onTrackSelectionParametersChanged(androidx.media3.common.TrackSelectionParameters parameters) {
			
		}
		
		@Override
		public void onVideoSizeChanged(androidx.media3.common.VideoSize videoSize) {
		
		}
		
		@Override
		public void onVolumeChanged(float volume) {
			
		}
	}
}
