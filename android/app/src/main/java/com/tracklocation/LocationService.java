package com.tracklocation;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.util.Log;
import androidx.core.app.NotificationCompat;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.HashMap;
import java.util.Map;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.Timestamp;
import static com.tracklocation.LocationServiceConstants.*;

public class LocationService extends Service {
    private static final String TAG = TAG_LOCATION_SERVICE;
    
    // Thread-safe flag to track if service should be running
    private static final AtomicBoolean shouldKeepRunning = new AtomicBoolean(false);

    private LocationManager locationManager;
    private LocationListener locationListener;
    private Location lastSavedLocation;
    private long lastLocationTime = 0;
    private Handler statusHandler;
    private Runnable statusRunnable;
    private Handler notificationHandler;
    private Runnable notificationVerifyRunnable;
    private long serviceStartTime;
    private int locationUpdateCount = 0;
    private NotificationManager notificationManager;

    // Firestore integration
    private FirebaseFirestore firestore;
    private String userId;

    // ============ SERVICE STATE MANAGEMENT METHODS ============
    
    /**
     * Sets the flag that determines if the service should keep running.
     * Thread-safe method using AtomicBoolean.
     * @param keepRunning true if service should continue running, false to stop
     */
    public static void setShouldKeepRunning(boolean keepRunning) {
        shouldKeepRunning.set(keepRunning);
    }
    
    /**
     * Gets the current state of the service running flag.
     * Thread-safe method using AtomicBoolean.
     * @return true if service should be running, false otherwise
     */
    public static boolean getShouldKeepRunning() {
        return shouldKeepRunning.get();
    }
    
    /**
     * Persists the tracking state to SharedPreferences for recovery after app restart.
     * @param context Application context for accessing SharedPreferences
     * @param state The tracking state to save (true = tracking, false = stopped)
     */
    private void saveTrackingState(Context context, boolean state) {
        SharedPreferences prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        prefs.edit().putBoolean(KEY_SHOULD_KEEP_RUNNING, state).apply();
        Log.i(TAG, "💾 Saved tracking state: " + state);
    }
    
    /**
     * Loads the previously saved tracking state from SharedPreferences.
     * Used during service creation to determine if tracking should resume.
     * @param context Application context for accessing SharedPreferences
     * @return The previously saved tracking state (defaults to false if not found)
     */
    private boolean loadTrackingState(Context context) {
        SharedPreferences prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        boolean state = prefs.getBoolean(KEY_SHOULD_KEEP_RUNNING, false);
        Log.i(TAG, "📥 Loaded tracking state: " + state);
        return state;
    }

    /**
     * Persists the user ID to SharedPreferences for recovery after app/service restart.
     * @param userId The user ID to save
     */
    private void saveUserId(String userId) {
        if (userId != null) {
            SharedPreferences prefs = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
            prefs.edit().putString("userId", userId).apply();
            Log.i(TAG, "💾 Saved user ID: " + userId);
        }
    }

    /**
     * Loads the previously saved user ID from SharedPreferences.
     * @return The previously saved user ID (null if not found)
     */
    private String loadUserId() {
        SharedPreferences prefs = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        String id = prefs.getString("userId", null);
        return id;
    }

    // ============ SERVICE LIFECYCLE METHODS ============

    /**
     * Service lifecycle: Called when the service is first created.
     * Initializes all components: notification system, location manager, status logging,
     * and loads the persistent tracking state.
     */
    @Override
    public void onCreate() {
        super.onCreate();
        notificationManager = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
        createNotificationChannel();
        initializeLocationManager();
        initializeStatusLogger();
        initializeNotificationVerifier();

        // Initialize Firestore
        firestore = FirebaseFirestore.getInstance();
        Log.i(TAG, "🔥 Firestore initialized for location updates");

        // Load the tracking state from preferences
        shouldKeepRunning.set(loadTrackingState(this));
        Log.i(TAG, "🏗️ Service created, shouldKeepRunning: " + shouldKeepRunning.get());
    }

    /**
     * Service lifecycle: Called each time the service is started.
     * Handles different intent actions: stop tracking, restore notification, or start tracking.
     * Configures the service as START_STICKY for automatic restart by the system.
     * @param intent The intent used to start the service (may contain action commands)
     * @param flags Additional data about this start request
     * @param startId A unique integer representing this specific request to start
     * @return START_STICKY to ensure service is restarted if killed by system
     */
    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        Log.i(TAG, "🚀 LOCATION SERVICE STARTING");
        Log.i(TAG, "Flags: " + flags + ", StartId: " + startId);
        
        // Check if this is a stop request from notification
        if (intent != null && ACTION_STOP_TRACKING.equals(intent.getAction())) {
            Log.i(TAG, "🛑 Stop tracking requested from notification");
            shouldKeepRunning.set(false);
            saveTrackingState(this, false);
            stopSelf();
            return START_NOT_STICKY;
        }
        
        // Check if this is a notification restore request
        if (intent != null && ACTION_RESTORE_NOTIFICATION.equals(intent.getAction())) {
            Log.i(TAG, "🔄 Restoring dismissed notification");
            updateNotification();
            return START_STICKY;
        }

        // Get user ID from intent (required for Firestore updates)
        if (intent != null && intent.hasExtra("userId")) {
            userId = intent.getStringExtra("userId");
            Log.i(TAG, "👤 User ID received: " + userId);
            // Save user ID to SharedPreferences for service restarts
            saveUserId(userId);
        } else {
            // Try to load from SharedPreferences (for service restarts)
            userId = loadUserId();
            if (userId != null) {
                Log.i(TAG, "👤 User ID loaded from preferences: " + userId);
            } else {
                Log.w(TAG, "⚠️ No user ID provided - Firestore updates will be skipped");
            }
        }

        // Set the flag that we should keep running
        shouldKeepRunning.set(true);
        saveTrackingState(this, true);
        
        // Create notification for foreground service
        Notification notification = createNotification();
        startForeground(LOCATION_NOTIFICATION_ID, notification);
        Log.i(TAG, "📱 Foreground service started with notification");
        
        // Start location updates
        startLocationUpdates();
        
        // Start status logging and notification verification
        serviceStartTime = System.currentTimeMillis();
        startStatusLogging();
        startNotificationVerification();
        
        // Return START_STICKY to restart the service if killed by system
        // This ensures the service will be restarted even if the app is closed
        Log.i(TAG, "✅ Service configured as START_STICKY for auto-restart");
        return START_STICKY;
    }

    /**
     * Service binding: This service does not support binding.
     * @param intent The intent that was used to bind to this service
     * @return null because this service does not provide binding
     */
    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    /**
     * Service lifecycle: Called when the service is being destroyed.
     * Handles cleanup and optionally sends restart broadcast if service should keep running.
     * This ensures the service can recover from system kills or memory pressure.
     */
    @Override
    public void onDestroy() {
        super.onDestroy();
        Log.i(TAG, "💥 LocationService destroyed. ShouldKeepRunning: " + shouldKeepRunning.get());
        
        // Stop status logging and notification verification
        stopStatusLogging();
        stopNotificationVerification();
        
        // Only truly stop if we're supposed to stop
        if (!shouldKeepRunning.get()) {
            stopLocationUpdates();
            saveTrackingState(this, false);
        } else {
            // If we should keep running but service is being destroyed, send broadcast to restart
            Log.w(TAG, "🔄 Service destroyed but should keep running - sending restart broadcast");
            stopLocationUpdates();
            
            Intent broadcastIntent = new Intent(this, LocationServiceRestart.class);
            sendBroadcast(broadcastIntent);
        }
    }

    // ============ NOTIFICATION SYSTEM ============

    /**
     * Creates a high-importance notification channel for Android O+ devices.
     * Configures the channel for persistent location tracking with bypass DND capability.
     * The channel is designed to ensure notifications cannot be easily dismissed.
     */
    private void createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel serviceChannel = new NotificationChannel(
                NOTIFICATION_CHANNEL_ID,
                NOTIFICATION_CHANNEL_NAME,
                NotificationManager.IMPORTANCE_HIGH
            );
            serviceChannel.setDescription(NOTIFICATION_CHANNEL_DESCRIPTION);
            serviceChannel.setLockscreenVisibility(Notification.VISIBILITY_PUBLIC);
            serviceChannel.setShowBadge(false);
            serviceChannel.enableVibration(false);
            serviceChannel.setSound(null, null);
            
            // Set bypass Do Not Disturb for critical location service
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                serviceChannel.setBypassDnd(true);
            }
            
            NotificationManager manager = getSystemService(NotificationManager.class);
            if (manager != null) {
                manager.createNotificationChannel(serviceChannel);
                Log.i(TAG, "📱 Created high-importance notification channel");
            }
        }
    }

    /**
     * Creates the persistent notification for the foreground service.
     * Includes real-time location statistics, stop action, and delete protection.
     * The notification updates dynamically with service uptime and location data.
     * @return Configured notification for foreground service
     */
    private Notification createNotification() {
        // Main notification intent - opens app
        Intent notificationIntent = new Intent(this, MainActivity.class);
        PendingIntent pendingIntent = PendingIntent.getActivity(
            this, 
            REQUEST_CODE_MAIN_INTENT, 
            notificationIntent, 
            PendingIntent.FLAG_IMMUTABLE
        );

        // Stop action intent
        Intent stopIntent = new Intent(this, LocationService.class);
        stopIntent.setAction(ACTION_STOP_TRACKING);
        PendingIntent stopPendingIntent = PendingIntent.getService(
            this,
            REQUEST_CODE_STOP_INTENT,
            stopIntent,
            PendingIntent.FLAG_IMMUTABLE
        );

        // Delete intent - handle notification dismissal attempts
        Intent deleteIntent = new Intent(this, NotificationDeleteReceiver.class);
        PendingIntent deletePendingIntent = PendingIntent.getBroadcast(
            this,
            REQUEST_CODE_DELETE_INTENT,
            deleteIntent,
            PendingIntent.FLAG_IMMUTABLE
        );

        return new NotificationCompat.Builder(this, NOTIFICATION_CHANNEL_ID)
            .setContentTitle("🌍 Location Tracking Active")
            .setContentText(getNotificationText())
            .setSubText("Tap for details")
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentIntent(pendingIntent)
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, "Stop Tracking", stopPendingIntent)
            
            // Enhanced persistence settings
            .setOngoing(true)
            .setAutoCancel(false)
            .setLocalOnly(true)
            .setDeleteIntent(deletePendingIntent)
            
            // High priority and visibility
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            
            // Silent but persistent
            .setSilent(true)
            
            // Enhanced style
            .setStyle(new NotificationCompat.BigTextStyle()
                .setBigContentTitle("📍 Location Tracking Details")
                .bigText(getExpandedNotificationText()))
            .build();
    }
    
    /**
     * Generates the main notification text with service statistics.
     * Shows uptime, location update count, and current tracking status.
     * @return Formatted string for notification content text
     */
    private String getNotificationText() {
        if (serviceStartTime == 0) {
            return "Starting location tracking...";
        }
        
        long uptimeMinutes = (System.currentTimeMillis() - serviceStartTime) / 60000;
        return String.format("Active for %dm • %d updates • Tracking...", uptimeMinutes, locationUpdateCount);
    }
    
    /**
     * Generates detailed notification text for expanded (big text) view.
     * Includes comprehensive service statistics and last known location.
     * @return Formatted multi-line string for expanded notification
     */
    private String getExpandedNotificationText() {
        if (serviceStartTime == 0) {
            return "Location tracking service is initializing. Your location will be tracked continuously even when the app is closed.";
        }
        
        long uptimeMinutes = (System.currentTimeMillis() - serviceStartTime) / 60000;
        String lastLocationText = lastSavedLocation != null ? 
            String.format("%.6f, %.6f", lastSavedLocation.getLatitude(), lastSavedLocation.getLongitude()) : 
            "Waiting for location...";
        
        return String.format(
            "🕐 Uptime: %d minutes\n" +
            "📡 Location Updates: %d\n" +
            "📍 Last Location: %s\n",
            uptimeMinutes,
            locationUpdateCount,
            lastLocationText
        );
    }
    
    /**
     * Updates the existing notification with current service statistics.
     * Called periodically to refresh uptime, location count, and status information.
     */
    private void updateNotification() {
        if (notificationManager != null) {
            Notification updatedNotification = createNotification();
            notificationManager.notify(LOCATION_NOTIFICATION_ID, updatedNotification);
            Log.d(TAG, "🔄 Notification updated with current stats");
        }
    }

    // ============ LOCATION TRACKING SYSTEM ============

    /**
     * Initializes the Android LocationManager and LocationListener.
     * Sets up comprehensive location tracking with detailed logging for all location events.
     * Configures listeners for both GPS and Network location providers.
     */
    private void initializeLocationManager() {
        locationManager = (LocationManager) getSystemService(Context.LOCATION_SERVICE);
        
        locationListener = new LocationListener() {
            @Override
            public void onLocationChanged(Location location) {
                Log.d(TAG, "📍 Raw location update received:");
                Log.d(TAG, "  Provider: " + location.getProvider());
                Log.d(TAG, "  Lat/Lng: " + location.getLatitude() + ", " + location.getLongitude());
                Log.d(TAG, "  Accuracy: " + location.getAccuracy() + " meters");
                Log.d(TAG, "  Speed: " + (location.hasSpeed() ? location.getSpeed() + " m/s" : "N/A"));
                Log.d(TAG, "  Bearing: " + (location.hasBearing() ? location.getBearing() + "°" : "N/A"));
                Log.d(TAG, "  Altitude: " + (location.hasAltitude() ? location.getAltitude() + " m" : "N/A"));
                Log.d(TAG, "  Time: " + new java.util.Date(location.getTime()));
                
                handleLocationUpdate(location);
            }

            @Override
            public void onStatusChanged(String provider, int status, android.os.Bundle extras) {
                Log.i(TAG, "📡 Location provider status changed: " + provider + " - " + status);
            }

            @Override
            public void onProviderEnabled(String provider) {
                Log.i(TAG, "✅ Location provider enabled: " + provider);
            }

            @Override
            public void onProviderDisabled(String provider) {
                Log.w(TAG, "❌ Location provider disabled: " + provider);
            }
        };
    }

    /**
     * Starts location updates from both GPS and Network providers.
     * Uses the configured update intervals and distance thresholds.
     * Handles SecurityException if location permissions are not granted.
     */
    private void startLocationUpdates() {
        try {
            if (locationManager != null) {
                Log.i(TAG, "=== STARTING LOCATION UPDATES ===");
                Log.i(TAG, "Update interval: " + LOCATION_UPDATE_INTERVAL_MS + "ms (" + (LOCATION_UPDATE_INTERVAL_MS/1000) + "s)");
                Log.i(TAG, "Distance filter: " + MIN_DISTANCE_CHANGE_METERS + "m");
                
                // Request updates from both GPS and Network providers
                if (locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER)) {
                    locationManager.requestLocationUpdates(
                        LocationManager.GPS_PROVIDER,
                        LOCATION_UPDATE_INTERVAL_MS,
                        MIN_DISTANCE_CHANGE_METERS,
                        locationListener
                    );
                    Log.i(TAG, "✓ GPS location updates started");
                } else {
                    Log.w(TAG, "✗ GPS provider is disabled");
                }

                if (locationManager.isProviderEnabled(LocationManager.NETWORK_PROVIDER)) {
                    locationManager.requestLocationUpdates(
                        LocationManager.NETWORK_PROVIDER,
                        LOCATION_UPDATE_INTERVAL_MS,
                        MIN_DISTANCE_CHANGE_METERS,
                        locationListener
                    );
                    Log.i(TAG, "✓ Network location updates started");
                } else {
                    Log.w(TAG, "✗ Network provider is disabled");
                }
                
                Log.i(TAG, "=== LOCATION TRACKING ACTIVE ===");
            }
        } catch (SecurityException e) {
            Log.e(TAG, "🚫 Location permission not granted", e);
        }
    }

    /**
     * Stops all active location updates and removes location listeners.
     * Called during service shutdown or when tracking is manually stopped.
     */
    private void stopLocationUpdates() {
        if (locationManager != null && locationListener != null) {
            locationManager.removeUpdates(locationListener);
            Log.i(TAG, "=== LOCATION TRACKING STOPPED ===");
        }
    }

    /**
     * Processes a new location update from the system.
     * Applies custom filtering, updates statistics, refreshes notification,
     * and broadcasts the location to the React Native app.
     * @param location The new location data from GPS or Network provider
     */
    private void handleLocationUpdate(Location location) {
        long currentTime = System.currentTimeMillis();
        
        // Custom filtering to handle Android's "too close" behavior
       /*  if (shouldSkipLocation(location, currentTime)) {
            Log.d(TAG, "⏭️ Skipping location update - too close or too frequent");
            return;
        } */
        
        // Update our tracking variables
        lastSavedLocation = location;
        lastLocationTime = currentTime;
        locationUpdateCount++;
        
        // Update notification every 5 location updates or every minute
        if (locationUpdateCount % NOTIFICATION_UPDATE_FREQUENCY == 0 || (currentTime - serviceStartTime) % 60000 < 30000) {
            updateNotification();
        }
        
        // Calculate distance from last location if available
        String distanceInfo = "";
        if (lastSavedLocation != null) {
            float distance = location.distanceTo(lastSavedLocation);
            long timeDiff = currentTime - lastLocationTime;
            distanceInfo = String.format(" | Distance: %.1fm | Time since last: %ds", distance, timeDiff/1000);
        }
        
        Log.i(TAG, "📍 LOCATION PROCESSED: " + String.format("%.6f", location.getLatitude()) +
              ", " + String.format("%.6f", location.getLongitude()) +
              " | Accuracy: " + String.format("%.1f", location.getAccuracy()) + "m" + distanceInfo);

        // Update Firestore with current location
        updateFirestoreLocation(location);

        // Broadcast to React Native app
        Intent intent = new Intent(ACTION_LOCATION_UPDATE);
        intent.putExtra(EXTRA_LATITUDE, location.getLatitude());
        intent.putExtra(EXTRA_LONGITUDE, location.getLongitude());
        intent.putExtra(EXTRA_ACCURACY, location.getAccuracy());
        intent.putExtra(EXTRA_TIMESTAMP, currentTime);
        sendBroadcast(intent);
    }
    
    // ============ LOCATION FILTERING ============
    
    /**
     * Determines if a location update should be filtered out.
     * Applies custom filtering logic for accuracy, timing, and distance.
     * More restrictive than system-level filtering for better data quality.
     * @param newLocation The location to evaluate
     * @param currentTime Current timestamp for timing checks
     * @return true if location should be skipped, false if it should be processed
     */
    private boolean shouldSkipLocation(Location newLocation, long currentTime) {
        // Skip if location is null or invalid
        if (newLocation == null || !newLocation.hasAccuracy()) {
            return true;
        }
        
        // Skip if accuracy is too poor (> 100 meters)
        if (newLocation.getAccuracy() > MAX_LOCATION_ACCURACY_METERS) {
            Log.d(TAG, "❌ Location accuracy too poor: " + newLocation.getAccuracy() + "m");
            return true;
        }
        
        // Skip if too soon since last update (less than 45 seconds)
        if (currentTime - lastLocationTime < MIN_LOCATION_FILTER_INTERVAL_MS) {
            return true;
        }
        
        // If we have a previous location, check distance
        if (lastSavedLocation != null) {
            float distance = newLocation.distanceTo(lastSavedLocation);
            
            // Skip if distance is less than 30 meters (tighter than system filter)
            if (distance < MIN_CUSTOM_FILTER_DISTANCE_METERS) {
                Log.d(TAG, "📏 Location too close to previous: " + String.format("%.1f", distance) + "m");
                return true;
            }
        }
        
        return false;
    }
    
    // ============ STATUS LOGGING SYSTEM ============
    
    /**
     * Initializes the periodic status logging system.
     * Creates a handler and runnable for regular service status reports.
     */
    private void initializeStatusLogger() {
        statusHandler = new Handler(Looper.getMainLooper());
        statusRunnable = new Runnable() {
            @Override
            public void run() {
                logServiceStatus();
                // Log status every 15 seconds
                statusHandler.postDelayed(this, STATUS_LOG_INTERVAL_MS);
            }
        };
    }
    
    /**
     * Starts periodic status logging every 15 seconds.
     * Logs service uptime, location provider status, and recent location data.
     */
    private void startStatusLogging() {
        if (statusHandler != null && statusRunnable != null) {
            statusHandler.post(statusRunnable);
            Log.i(TAG, "📊 Status logging started (every 15 seconds)");
        }
    }
    
    /**
     * Stops the periodic status logging system.
     * Called during service shutdown to clean up resources.
     */
    private void stopStatusLogging() {
        if (statusHandler != null && statusRunnable != null) {
            statusHandler.removeCallbacks(statusRunnable);
            Log.i(TAG, "📊 Status logging stopped");
        }
    }
    
    /**
     * Logs comprehensive service status information.
     * Includes uptime, last location data, and location provider availability.
     * Called periodically to monitor service health and activity.
     */
    private void logServiceStatus() {
        long uptime = System.currentTimeMillis() - serviceStartTime;
        long uptimeMinutes = uptime / 60000;
        
        String lastLocationInfo = "No location yet";
        if (lastSavedLocation != null) {
            long timeSinceLastLocation = System.currentTimeMillis() - lastLocationTime;
            lastLocationInfo = String.format("%.6f, %.6f (%.0fs ago)", 
                lastSavedLocation.getLatitude(), 
                lastSavedLocation.getLongitude(),
                timeSinceLastLocation / 1000.0);
        }
        
        Log.i(TAG, "📊 SERVICE STATUS - Uptime: " + uptimeMinutes + "m | Last location: " + lastLocationInfo);
        
        // Check provider status
        if (locationManager != null) {
            boolean gpsEnabled = locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER);
            boolean networkEnabled = locationManager.isProviderEnabled(LocationManager.NETWORK_PROVIDER);
            Log.i(TAG, "📡 PROVIDERS - GPS: " + (gpsEnabled ? "✓" : "✗") + " | Network: " + (networkEnabled ? "✓" : "✗"));
        }
    }
    
    // ============ NOTIFICATION VERIFICATION SYSTEM ============
    
    /**
     * Initializes the notification verification system.
     * Creates a handler and runnable for periodic notification checks.
     */
    private void initializeNotificationVerifier() {
        notificationHandler = new Handler(Looper.getMainLooper());
        notificationVerifyRunnable = new Runnable() {
            @Override
            public void run() {
                verifyNotificationExists();
                // Verify notification every 30 seconds
                notificationHandler.postDelayed(this, NOTIFICATION_VERIFY_INTERVAL_MS);
            }
        };
    }
    
    /**
     * Starts periodic notification verification every 30 seconds.
     * Ensures the notification remains visible and recreates it if dismissed.
     */
    private void startNotificationVerification() {
        if (notificationHandler != null && notificationVerifyRunnable != null) {
            notificationHandler.post(notificationVerifyRunnable);
            Log.i(TAG, "🔔 Notification verification started (every 30 seconds)");
        }
    }
    
    /**
     * Stops the notification verification system.
     * Called during service shutdown to clean up resources.
     */
    private void stopNotificationVerification() {
        if (notificationHandler != null && notificationVerifyRunnable != null) {
            notificationHandler.removeCallbacks(notificationVerifyRunnable);
            Log.i(TAG, "🔔 Notification verification stopped");
        }
    }
    
    /**
     * Verifies that the service notification is still active.
     * If the notification is missing, recreates it immediately.
     * Also updates existing notifications with current statistics.
     * This is the core mechanism for notification persistence.
     */
    private void verifyNotificationExists() {
        if (!shouldKeepRunning.get()) {
            return; // Service should not be running, don't verify
        }
        
        try {
            if (notificationManager != null) {
                // Check if our notification still exists
                android.service.notification.StatusBarNotification[] activeNotifications = 
                    notificationManager.getActiveNotifications();
                
                boolean notificationExists = false;
                for (android.service.notification.StatusBarNotification notification : activeNotifications) {
                    if (notification.getId() == LOCATION_NOTIFICATION_ID) {
                        notificationExists = true;
                        break;
                    }
                }
                
                if (!notificationExists) {
                    Log.w(TAG, "🚨 Notification missing - recreating immediately");
                    Notification newNotification = createNotification();
                    startForeground(LOCATION_NOTIFICATION_ID, newNotification);
                } else {
                    // Update existing notification with current stats
                    updateNotification();
                }
            }
        } catch (Exception e) {
            Log.e(TAG, "⚠️ Error verifying notification", e);
            // Fallback: recreate notification
            try {
                Notification newNotification = createNotification();
                startForeground(LOCATION_NOTIFICATION_ID, newNotification);
            } catch (Exception fallbackError) {
                Log.e(TAG, "💥 Failed to recreate notification", fallbackError);
            }
        }
    }

    // ============ FIRESTORE INTEGRATION ============

    /**
     * Updates the user's location in Firestore.
     * Stores location data in: users/{userId}/location (document)
     * @param location The location data to store
     */
    private void updateFirestoreLocation(Location location) {
        // Skip if no user ID or Firestore instance
        if (userId == null || firestore == null) {
            if (userId == null) {
                Log.d(TAG, "⏭️ Skipping Firestore update - no user ID");
            }
            return;
        }

        try {
            // Prepare location data
            Map<String, Object> locationData = new HashMap<>();
            locationData.put("latitude", location.getLatitude());
            locationData.put("longitude", location.getLongitude());
            locationData.put("accuracy", location.getAccuracy());
            locationData.put("updated_at", Timestamp.now());

            // Add optional fields if available
            if (location.hasSpeed()) {
                locationData.put("speed", location.getSpeed());
            }
            if (location.hasBearing()) {
                locationData.put("bearing", location.getBearing());
            }
            if (location.hasAltitude()) {
                locationData.put("altitude", location.getAltitude());
            }

            // Update Firestore: users/{userId}/location
            firestore.collection("users")
                .document(userId)
                .collection("location")
                .document("current")
                .set(locationData)
                .addOnSuccessListener(aVoid -> {
                    Log.d(TAG, "✅ Firestore location updated: " +
                        String.format("%.6f, %.6f", location.getLatitude(), location.getLongitude()));
                })
                .addOnFailureListener(e -> {
                    Log.e(TAG, "❌ Failed to update Firestore location", e);
                });

        } catch (Exception e) {
            Log.e(TAG, "💥 Error updating Firestore location", e);
        }
    }
}