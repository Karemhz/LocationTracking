package com.tracklocation;

import android.app.Service;
import android.content.Intent;
import android.media.AudioAttributes;
import android.media.AudioManager;
import android.media.MediaPlayer;
import android.net.Uri;
import android.os.Build;
import android.os.IBinder;
import android.util.Log;
import static com.tracklocation.LocationServiceConstants.*;

/**
 * Background service for playing trip notification sound in a loop.
 * Used when the full-screen activity doesn't launch and only notification is shown.
 * Ensures the driver hears the custom song.mp3 continuously until responding.
 */
public class TripSoundService extends Service {
    private static final String TAG = "TripSoundService";

    private MediaPlayer mediaPlayer;
    private String currentTripId;

    /**
     * Called when the service is started.
     * Begins playing the custom song.mp3 in a loop.
     */
    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent != null) {
            String action = intent.getAction();

            if (ACTION_START_TRIP_SOUND.equals(action)) {
                currentTripId = intent.getStringExtra(EXTRA_TRIP_ID);
                Log.i(TAG, "🎵 Starting trip sound service for trip: " + currentTripId);
                startPlayingSound();
            } else if (ACTION_STOP_TRIP_SOUND.equals(action)) {
                String tripId = intent.getStringExtra(EXTRA_TRIP_ID);
                Log.i(TAG, "🔇 Stopping trip sound service for trip: " + tripId);
                stopPlayingSound();
                stopSelf();
            }
        }

        return START_NOT_STICKY;
    }

    /**
     * Starts playing the custom song.mp3 from raw resources.
     * Loops continuously until stopped.
     */
    private void startPlayingSound() {
        try {
            // Stop any existing playback first
            if (mediaPlayer != null) {
                stopPlayingSound();
            }

            // Use custom song.mp3 from raw resources
            Uri customSoundUri = Uri.parse("android.resource://" + getPackageName() + "/" + R.raw.song);
            Log.i(TAG, "🎵 Loading custom sound: " + customSoundUri);

            mediaPlayer = new MediaPlayer();
            mediaPlayer.setDataSource(this, customSoundUri);

            // Use STREAM_RING for maximum volume like phone calls
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                AudioAttributes audioAttributes = new AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_NOTIFICATION_RINGTONE)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .setLegacyStreamType(AudioManager.STREAM_RING)
                    .build();
                mediaPlayer.setAudioAttributes(audioAttributes);
            } else {
                mediaPlayer.setAudioStreamType(AudioManager.STREAM_RING);
            }

            // Loop the sound continuously
            mediaPlayer.setLooping(true);

            mediaPlayer.setOnPreparedListener(mp -> {
                mp.start();
                Log.i(TAG, "✅ Trip sound started playing in loop");
            });

            mediaPlayer.setOnErrorListener((mp, what, extra) -> {
                Log.e(TAG, "💥 MediaPlayer error: what=" + what + ", extra=" + extra);
                return false;
            });

            mediaPlayer.prepareAsync();

        } catch (Exception e) {
            Log.e(TAG, "💥 Failed to start playing trip sound", e);
        }
    }

    /**
     * Stops the currently playing sound and releases MediaPlayer resources.
     */
    private void stopPlayingSound() {
        if (mediaPlayer != null) {
            try {
                if (mediaPlayer.isPlaying()) {
                    mediaPlayer.stop();
                    Log.d(TAG, "⏹️ Sound playback stopped");
                }
                mediaPlayer.release();
                Log.d(TAG, "🗑️ MediaPlayer resources released");
            } catch (Exception e) {
                Log.e(TAG, "⚠️ Error stopping MediaPlayer", e);
            }
            mediaPlayer = null;
        }
    }

    @Override
    public void onDestroy() {
        super.onDestroy();
        Log.i(TAG, "💥 TripSoundService destroyed");
        stopPlayingSound();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}
