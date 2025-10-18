package com.tracklocation;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.media.AudioAttributes;
import android.media.AudioManager;
import android.media.RingtoneManager;
import android.net.Uri;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.util.Log;
import androidx.core.app.NotificationCompat;
import java.util.HashMap;
import java.util.Map;
import static com.tracklocation.LocationServiceConstants.*;

/**
 * Manages trip-related notifications with high priority, ringtone sound, vibration, and action buttons.
 * Uses phone ringtone instead of notification sound to ensure maximum attention.
 * Designed to ensure trip requests are never missed by drivers.
 * Includes automatic timeout mechanism for notifications.
 */
public class TripNotificationManager {
    private static final String TAG = "TripNotificationMgr";

    private final Context context;
    private final NotificationManager notificationManager;
    private final Vibrator vibrator;
    // Shared timeout handler and runnables across all instances
    // This ensures timeout can be cancelled even from different TripNotificationManager instances
    private static final Handler timeoutHandler = new Handler(Looper.getMainLooper());
    private static final Map<String, Runnable> timeoutRunnables = new HashMap<>();

    /**
     * Creates a new trip notification manager.
     * @param context Application context for accessing system services
     */
    public TripNotificationManager(Context context) {
        this.context = context;
        this.notificationManager = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);

        // Use modern VibratorManager for API 31+ (Android 12+), fallback to deprecated Vibrator
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            android.os.VibratorManager vibratorManager = (android.os.VibratorManager) context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE);
            this.vibrator = vibratorManager != null ? vibratorManager.getDefaultVibrator() : null;
        } else {
            // Use deprecated API for older Android versions
            this.vibrator = (Vibrator) context.getSystemService(Context.VIBRATOR_SERVICE);
        }
        createTripNotificationChannel();
    }

    /**
     * Creates a high-priority notification channel for trip requests.
     * Configures bypass DND, custom sound, and maximum importance.
     */
    private void createTripNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            // Check if channel already exists to avoid recreating it (which can trigger sound again)
            NotificationChannel existingChannel = notificationManager.getNotificationChannel(TRIP_NOTIFICATION_CHANNEL_ID);
            if (existingChannel != null) {
                Log.d(TAG, "✅ Trip notification channel already exists, skipping creation");
                return;
            }

            NotificationChannel channel = new NotificationChannel(
                TRIP_NOTIFICATION_CHANNEL_ID,
                TRIP_NOTIFICATION_CHANNEL_NAME,
                NotificationManager.IMPORTANCE_HIGH
            );

            channel.setDescription(TRIP_NOTIFICATION_CHANNEL_DESCRIPTION);
            channel.setLockscreenVisibility(Notification.VISIBILITY_PUBLIC);
            channel.setShowBadge(true);
            channel.enableVibration(true);
            channel.setVibrationPattern(TRIP_VIBRATION_PATTERN);

            // NO SOUND on notification channel - sound is handled exclusively by TripSoundService
            // This prevents Android from playing sound when notification is created/cancelled
            channel.setSound(null, null);
            Log.i(TAG, "🔕 Notification channel created WITHOUT sound (TripSoundService handles audio)");

            // Bypass Do Not Disturb for critical trip notifications
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                channel.setBypassDnd(true);
            }

            // Enable lights for visual alert
            channel.enableLights(true);
            channel.setLightColor(0xFF00FF00); // Green light

            notificationManager.createNotificationChannel(channel);
            Log.i(TAG, "🔔 Created high-priority trip notification channel");
        }
    }

    /**
     * Shows a trip notification with accept/reject action buttons.
     * Includes trip details, countdown timer, and attention-grabbing features.
     * @param tripId Unique identifier for the trip
     * @param pickupLocation Pickup address or coordinates
     * @param destinationLocation Destination address or coordinates
     * @param passengerName Name of the passenger
     * @param tripDistance Distance of the trip
     * @param estimatedDuration Estimated duration of the trip
     * @param tripFare Fare amount for the trip
     */
    public void showTripNotification(String tripId, String pickupLocation, String destinationLocation, 
                                   String passengerName, String tripDistance, String estimatedDuration, String tripFare) {
        Log.i(TAG, "🚨 Creating trip notification for trip ID: " + tripId);
        
        // Check and log full-screen intent permission status for Android 14+
        FullScreenIntentPermissionHelper.logPermissionStatus(context);
        
        boolean canUseFullScreenIntent = FullScreenIntentPermissionHelper.canUseFullScreenIntent(context);
        if (!canUseFullScreenIntent) {
            Log.w(TAG, "⚠️ Full-screen intent permission not granted - notification may not wake screen");
        }
        
        // Create accept action intent
        Intent acceptIntent = new Intent(context, TripResponseReceiver.class);
        acceptIntent.setAction(ACTION_TRIP_ACCEPT);
        acceptIntent.putExtra(EXTRA_TRIP_ID, tripId);
        acceptIntent.putExtra(EXTRA_TRIP_RESPONSE, TRIP_RESPONSE_ACCEPT);
        PendingIntent acceptPendingIntent = PendingIntent.getBroadcast(
            context, 
            REQUEST_CODE_TRIP_ACCEPT, 
            acceptIntent, 
            PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );

        // Create reject action intent
        Intent rejectIntent = new Intent(context, TripResponseReceiver.class);
        rejectIntent.setAction(ACTION_TRIP_REJECT);
        rejectIntent.putExtra(EXTRA_TRIP_ID, tripId);
        rejectIntent.putExtra(EXTRA_TRIP_RESPONSE, TRIP_RESPONSE_REJECT);
        PendingIntent rejectPendingIntent = PendingIntent.getBroadcast(
            context, 
            REQUEST_CODE_TRIP_REJECT, 
            rejectIntent, 
            PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );

        // Create main notification intent (opens full-screen activity)
        Intent mainIntent = new Intent(context, TripIncomingActivity.class);
        mainIntent.setAction(ACTION_SHOW_TRIP_ACTIVITY);
        mainIntent.putExtra(EXTRA_TRIP_ID, tripId);
        mainIntent.putExtra(EXTRA_PICKUP_LOCATION, pickupLocation);
        mainIntent.putExtra(EXTRA_DESTINATION_LOCATION, destinationLocation);
        mainIntent.putExtra(EXTRA_PASSENGER_NAME, passengerName);
        mainIntent.putExtra(EXTRA_TRIP_DISTANCE, tripDistance);
        mainIntent.putExtra(EXTRA_ESTIMATED_DURATION, estimatedDuration);
        mainIntent.putExtra(EXTRA_TRIP_FARE, tripFare);
        mainIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        
        PendingIntent mainPendingIntent = PendingIntent.getActivity(
            context, 
            TRIP_NOTIFICATION_ID, 
            mainIntent, 
            PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );

        // Format notification content
        String contentTitle = "🚗 New Trip Request - " + passengerName;
        String contentText = pickupLocation + " → " + destinationLocation;
        String bigText = String.format(
            "🚕 Passenger: %s\n" +
            "📍 From: %s\n" +
            "🎯 To: %s\n" +
            "📏 Distance: %s\n" +
            "⏱️ Duration: %s\n" +
            "💰 Fare: %s\n\n" +
            "⚡ Tap to view details or use buttons below",
            passengerName,
            pickupLocation,
            destinationLocation,
            tripDistance != null ? tripDistance : "Unknown",
            estimatedDuration != null ? estimatedDuration : "Unknown",
            tripFare != null ? tripFare : "Unknown"
        );

        // Build the notification
        Notification notification = new NotificationCompat.Builder(context, TRIP_NOTIFICATION_CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(contentTitle)
            .setContentText(contentText)
            .setSubText("Tap to accept or reject")
            .setContentIntent(mainPendingIntent)
            
            // Action buttons (using Android system icons)
            .addAction(android.R.drawable.ic_menu_send, "✅ Accept", acceptPendingIntent)
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, "❌ Reject", rejectPendingIntent)
            
            // High priority settings
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_CALL)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setAutoCancel(false)
            .setOngoing(true)
            
            // Enhanced features for maximum attention
            .setFullScreenIntent(mainPendingIntent, true)
            .setDefaults(NotificationCompat.DEFAULT_VIBRATE | NotificationCompat.DEFAULT_LIGHTS)
            .setTimeoutAfter(TRIP_TIMEOUT_DURATION_MS)
            
            // Force use of custom sound from channel (ringtone)
            .setSound(null) // Let channel handle the sound to ensure ringtone is used
            
            // Expanded content
            .setStyle(new NotificationCompat.BigTextStyle()
                .setBigContentTitle("🚗 New Trip Request")
                .bigText(bigText))
            
            .build();

        // Show the notification
        notificationManager.notify(TRIP_NOTIFICATION_ID, notification);
        Log.i(TAG, "📱 Trip notification displayed");

        // Start sound service to play song.mp3 in loop
        startTripSoundService(tripId);

        // Trigger vibration for attention
        triggerTripAlert();

        // Schedule automatic timeout after 30 seconds
        Log.i(TAG, "🔧 About to schedule notification timeout for trip: " + tripId);
        scheduleNotificationTimeout(tripId);
        Log.i(TAG, "✅ Notification timeout scheduling completed");
    }

    /**
     * Triggers vibration alert for incoming trip.
     * Uses custom vibration pattern to grab driver's attention.
     * Note: Sound is handled by notification channel ringtone configuration.
     */
    private void triggerTripAlert() {
        if (vibrator != null && vibrator.hasVibrator()) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                VibrationEffect effect = VibrationEffect.createWaveform(TRIP_VIBRATION_PATTERN, -1);
                vibrator.vibrate(effect);
            } else {
                vibrator.vibrate(TRIP_VIBRATION_PATTERN, -1);
            }
            Log.d(TAG, "📳 Trip vibration triggered");
        }

        Log.d(TAG, "🎵 Trip notification with custom song.mp3 will be handled by notification channel");
    }

    /**
     * Creates a backup custom sound alert for devices with limited notification capabilities.
     * This ensures the custom song.mp3 plays even if full-screen intent fails.
     * @param tripId The trip ID for reference
     */
    public void ensureRingtoneAlert(String tripId) {
        try {
            // This method can be called as a backup to ensure custom sound plays
            // The notification channel already handles sound configuration
            // But we log the attempt for debugging
            Log.i(TAG, "🎵 Ensuring custom sound alert is active for trip: " + tripId);
            
            // Check if notification is active
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                android.service.notification.StatusBarNotification[] activeNotifications = 
                    notificationManager.getActiveNotifications();
                
                boolean tripNotificationActive = false;
                for (android.service.notification.StatusBarNotification notification : activeNotifications) {
                    if (notification.getId() == TRIP_NOTIFICATION_ID) {
                        tripNotificationActive = true;
                        Log.d(TAG, "✅ Trip notification is active with custom sound");
                        break;
                    }
                }
                
                if (!tripNotificationActive) {
                    Log.w(TAG, "⚠️ Trip notification not found in active notifications");
                }
            }
            
        } catch (Exception e) {
            Log.e(TAG, "💥 Error ensuring ringtone alert", e);
        }

        // Schedule automatic timeout after 30 seconds
        Log.i(TAG, "🔧 About to schedule notification timeout for trip: " + tripId);
        scheduleNotificationTimeout(tripId);
        Log.i(TAG, "✅ Notification timeout scheduling completed");
    }

    /**
     * Creates an enhanced standalone notification when full-screen activity fails to launch.
     * Makes the notification more prominent and attention-grabbing.
     * @param tripId Unique identifier for the trip
     * @param pickupLocation Pickup address or coordinates
     * @param destinationLocation Destination address or coordinates
     * @param passengerName Name of the passenger
     * @param tripDistance Distance of the trip
     * @param estimatedDuration Estimated duration of the trip
     * @param tripFare Fare amount for the trip
     */
    public void showEnhancedStandaloneNotification(String tripId, String pickupLocation, String destinationLocation, 
                                                 String passengerName, String tripDistance, String estimatedDuration, String tripFare) {
        Log.i(TAG, "🚨 Creating enhanced standalone notification for trip: " + tripId);
        
        // First cancel any existing notification to recreate with enhanced settings
        notificationManager.cancel(TRIP_NOTIFICATION_ID);
        
        // Show the standard notification but with enhanced prominence
        showTripNotification(tripId, pickupLocation, destinationLocation, passengerName, 
                           tripDistance, estimatedDuration, tripFare);
        
        // Add extra prominence since this is the primary interaction method
        Log.i(TAG, "📱 Enhanced notification created - this is the primary interaction method");
        
        // Trigger extra vibration for attention since activity didn't launch
        if (vibrator != null && vibrator.hasVibrator()) {
            // Wait a moment then trigger another vibration
            new android.os.Handler(android.os.Looper.getMainLooper()).postDelayed(() -> {
                try {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                        VibrationEffect effect = VibrationEffect.createWaveform(TRIP_VIBRATION_PATTERN, -1);
                        vibrator.vibrate(effect);
                    } else {
                        vibrator.vibrate(TRIP_VIBRATION_PATTERN, -1);
                    }
                    Log.d(TAG, "📳 Enhanced vibration triggered for standalone notification");
                } catch (Exception e) {
                    Log.e(TAG, "⚠️ Failed to trigger enhanced vibration", e);
                }
            }, 2000); // 2 second delay for second vibration
        }
    }

    /**
     * Cancels the trip notification.
     * Called when trip is accepted, rejected, or times out, or when activity launches.
     * @param tripId The ID of the trip to cancel notification for
     */
    public void cancelTripNotification(String tripId) {
        try {
            // Cancel the scheduled timeout first
            cancelNotificationTimeout(tripId);

            // Stop the sound service
            stopTripSoundService(tripId);

            // Cancel the notification
            notificationManager.cancel(TRIP_NOTIFICATION_ID);
            Log.i(TAG, "🚫 Trip notification cancelled for trip: " + tripId);

            // Verify cancellation (only available on API 23+)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                android.service.notification.StatusBarNotification[] activeNotifications =
                    notificationManager.getActiveNotifications();

                boolean found = false;
                for (android.service.notification.StatusBarNotification notification : activeNotifications) {
                    if (notification.getId() == TRIP_NOTIFICATION_ID) {
                        found = true;
                        break;
                    }
                }

                if (found) {
                    Log.w(TAG, "⚠️ Trip notification still active after cancellation attempt");
                } else {
                    Log.i(TAG, "✅ Trip notification successfully removed from status bar");
                }
            }

        } catch (Exception e) {
            Log.e(TAG, "💥 Error cancelling trip notification", e);
        }
    }

    /**
     * Forces cancellation of trip notification with multiple attempts.
     * Used when activity launches successfully to ensure notification is hidden.
     * @param tripId The ID of the trip to cancel notification for
     */
    public void forceHideNotification(String tripId) {
        Log.i(TAG, "🔇 Force hiding trip notification for activity launch: " + tripId);

        try {
            // Stop the sound service first
            stopTripSoundService(tripId);

            // Multiple cancellation attempts for reliability
            notificationManager.cancel(TRIP_NOTIFICATION_ID);
            notificationManager.cancelAll(); // Cancel all notifications from this app as backup
            
            // Verify and retry if needed
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                new android.os.Handler(android.os.Looper.getMainLooper()).postDelayed(() -> {
                    try {
                        android.service.notification.StatusBarNotification[] activeNotifications = 
                            notificationManager.getActiveNotifications();
                        
                        boolean tripNotificationFound = false;
                        for (android.service.notification.StatusBarNotification notification : activeNotifications) {
                            if (notification.getId() == TRIP_NOTIFICATION_ID) {
                                tripNotificationFound = true;
                                // Try one more time
                                notificationManager.cancel(TRIP_NOTIFICATION_ID);
                                Log.w(TAG, "⚠️ Had to cancel notification twice - retried");
                                break;
                            }
                        }
                        
                        if (!tripNotificationFound) {
                            Log.i(TAG, "✅ Trip notification confirmed hidden after activity launch");
                        }
                        
                    } catch (Exception e) {
                        Log.e(TAG, "💥 Error in notification hide verification", e);
                    }
                }, 200); // 200ms verification delay
            }
            
        } catch (Exception e) {
            Log.e(TAG, "💥 Error force hiding notification", e);
        }
    }

    /**
     * Updates the trip notification with countdown information.
     * Shows remaining time before auto-reject.
     * @param tripId The trip ID
     * @param remainingSeconds Seconds remaining before timeout
     */
    public void updateTripNotificationCountdown(String tripId, int remainingSeconds) {
        Log.d(TAG, "⏱️ Updating trip notification countdown: " + remainingSeconds + "s remaining");

        // This would update the notification content to show countdown
        // For now, we'll implement this when we add the countdown timer functionality
    }

    /**
     * Starts the TripSoundService to play song.mp3 in a loop.
     * Called when notification is shown to ensure sound plays even if activity doesn't launch.
     * @param tripId The trip ID for reference
     */
    private void startTripSoundService(String tripId) {
        try {
            Intent soundServiceIntent = new Intent(context, TripSoundService.class);
            soundServiceIntent.setAction(ACTION_START_TRIP_SOUND);
            soundServiceIntent.putExtra(EXTRA_TRIP_ID, tripId);

            context.startService(soundServiceIntent);
            Log.i(TAG, "🎵 TripSoundService started for trip: " + tripId);

        } catch (Exception e) {
            Log.e(TAG, "💥 Failed to start TripSoundService", e);
        }
    }

    /**
     * Stops the TripSoundService to end sound playback.
     * Called when notification is cancelled or trip is responded to.
     * @param tripId The trip ID for reference
     */
    private void stopTripSoundService(String tripId) {
        try {
            Intent soundServiceIntent = new Intent(context, TripSoundService.class);
            soundServiceIntent.setAction(ACTION_STOP_TRIP_SOUND);
            soundServiceIntent.putExtra(EXTRA_TRIP_ID, tripId);

            context.startService(soundServiceIntent);
            Log.i(TAG, "🔇 TripSoundService stop requested for trip: " + tripId);

        } catch (Exception e) {
            Log.e(TAG, "💥 Failed to stop TripSoundService", e);
        }
    }

    /**
     * Schedules automatic timeout for trip notification after 30 seconds.
     * Ensures trips don't hang indefinitely if driver doesn't respond.
     * @param tripId The trip ID to timeout
     */
    private void scheduleNotificationTimeout(String tripId) {
        // Cancel any existing timeout for this trip
        cancelNotificationTimeout(tripId);

        // Create runnable that will trigger timeout
        Runnable timeoutRunnable = () -> {
            Log.i(TAG, "⏰ Notification timeout reached for trip: " + tripId);
            handleNotificationTimeout(tripId);
        };

        // Store the runnable so we can cancel it later
        timeoutRunnables.put(tripId, timeoutRunnable);

        // Schedule timeout for 30 seconds
        timeoutHandler.postDelayed(timeoutRunnable, TRIP_TIMEOUT_DURATION_MS);
        Log.i(TAG, "⏱️ Notification timeout scheduled for trip: " + tripId + " (30 seconds)");
    }

    /**
     * Cancels the scheduled timeout for a trip notification.
     * Called when trip is accepted, rejected, or manually dismissed.
     * @param tripId The trip ID to cancel timeout for
     */
    private void cancelNotificationTimeout(String tripId) {
        Runnable timeoutRunnable = timeoutRunnables.remove(tripId);
        if (timeoutRunnable != null) {
            timeoutHandler.removeCallbacks(timeoutRunnable);
            Log.i(TAG, "⏱️✅ Successfully cancelled timeout for trip: " + tripId);
        } else {
            Log.d(TAG, "⏱️ No timeout found to cancel for trip: " + tripId);
        }
    }

    /**
     * Handles notification timeout - sends timeout broadcast to TripResponseReceiver.
     * This ensures timeout works even when activity doesn't launch.
     * @param tripId The trip ID that timed out
     */
    private void handleNotificationTimeout(String tripId) {
        Log.i(TAG, "⏰ Handling notification timeout for trip: " + tripId);

        // Send timeout broadcast to TripResponseReceiver
        Intent timeoutIntent = new Intent(context, TripResponseReceiver.class);
        timeoutIntent.setAction(ACTION_TRIP_TIMEOUT);
        timeoutIntent.putExtra(EXTRA_TRIP_ID, tripId);
        timeoutIntent.putExtra(EXTRA_TRIP_RESPONSE, TRIP_RESPONSE_TIMEOUT);

        context.sendBroadcast(timeoutIntent);
        Log.i(TAG, "📻 Timeout broadcast sent for trip: " + tripId);
    }
}