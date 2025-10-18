package com.tracklocation;

import android.app.Service;
import android.content.Intent;
import android.os.IBinder;
import android.util.Log;
import static com.tracklocation.LocationServiceConstants.*;

/**
 * Service for handling incoming trip notifications.
 * This is a simplified implementation that can be triggered by React Native Firebase messaging.
 * The actual Firebase integration will be handled on the React Native side.
 */
public class TripNotificationService extends Service {
    private static final String TAG = "TripNotificationSvc";

    /**
     * Called when the service is started with trip data from React Native.
     * Processes trip notifications and launches appropriate UI components.
     */
    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        Log.i(TAG, "🚀 TripNotificationService onStartCommand called");
        
        if (intent != null) {
            String action = intent.getAction();
            Log.i(TAG, "📋 Intent action: " + action);
            Log.i(TAG, "🔍 Expected action: " + ACTION_SHOW_TRIP_ACTIVITY);
            Log.i(TAG, "✅ Action match: " + ACTION_SHOW_TRIP_ACTIVITY.equals(action));
            
            if (ACTION_SHOW_TRIP_ACTIVITY.equals(action)) {
                Log.i(TAG, "🚗 Trip notification service triggered - processing trip");
                handleTripNotification(intent);
            } else {
                Log.w(TAG, "⚠️ Unknown or null action received: " + action);
            }
        } else {
            Log.e(TAG, "💥 Null intent received in onStartCommand");
        }
        
        return START_NOT_STICKY;
    }

    /**
     * Handles incoming trip request notifications.
     * Extracts trip data and launches both full-screen activity and notification.
     * @param intent The intent containing trip data
     */
    private void handleTripNotification(Intent intent) {
        try {
            // Extract trip data from the intent
            String tripId = intent.getStringExtra(EXTRA_TRIP_ID);
            String pickupLocation = intent.getStringExtra(EXTRA_PICKUP_LOCATION);
            String destinationLocation = intent.getStringExtra(EXTRA_DESTINATION_LOCATION);
            String passengerName = intent.getStringExtra(EXTRA_PASSENGER_NAME);
            String tripDistance = intent.getStringExtra(EXTRA_TRIP_DISTANCE);
            String estimatedDuration = intent.getStringExtra(EXTRA_ESTIMATED_DURATION);
            String tripFare = intent.getStringExtra(EXTRA_TRIP_FARE);
            
            Log.i(TAG, "🚕 Trip details - ID: " + tripId + ", Passenger: " + passengerName);
            Log.i(TAG, "📍 Route: " + pickupLocation + " → " + destinationLocation);
            Log.i(TAG, "💰 Fare: " + tripFare + ", Distance: " + tripDistance + ", Duration: " + estimatedDuration);
            
            // Validate required trip data
            if (tripId == null || pickupLocation == null || destinationLocation == null) {
                Log.e(TAG, "❌ Invalid trip data - missing required fields");
                return;
            }
            
            // Create trip notification manager first to handle notifications
            TripNotificationManager tripNotificationManager = new TripNotificationManager(this);
            
            // Create intent for full-screen trip activity with enhanced flags
            Intent tripActivityIntent = new Intent(this, TripIncomingActivity.class);
            tripActivityIntent.setAction(ACTION_SHOW_TRIP_ACTIVITY);
            // Essential flags for launching activity from service context
            tripActivityIntent.addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK |           // Required for service context
                Intent.FLAG_ACTIVITY_CLEAR_TOP |          // Clear any existing instances
                Intent.FLAG_ACTIVITY_SINGLE_TOP |         // Don't create duplicate
                Intent.FLAG_ACTIVITY_BROUGHT_TO_FRONT |   // Bring to foreground
                Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS // Don't show in recent apps
            );
            
            // Add trip data to intent
            tripActivityIntent.putExtra(EXTRA_TRIP_ID, tripId);
            tripActivityIntent.putExtra(EXTRA_PICKUP_LOCATION, pickupLocation);
            tripActivityIntent.putExtra(EXTRA_DESTINATION_LOCATION, destinationLocation);
            tripActivityIntent.putExtra(EXTRA_PASSENGER_NAME, passengerName != null ? passengerName : "Unknown Passenger");
            tripActivityIntent.putExtra(EXTRA_TRIP_DISTANCE, tripDistance != null ? tripDistance : "Unknown");
            tripActivityIntent.putExtra(EXTRA_ESTIMATED_DURATION, estimatedDuration != null ? estimatedDuration : "Unknown");
            tripActivityIntent.putExtra(EXTRA_TRIP_FARE, tripFare != null ? tripFare : "Unknown");
            tripActivityIntent.putExtra(EXTRA_TRIP_TIMEOUT, System.currentTimeMillis() + TRIP_TIMEOUT_DURATION_MS);
            
            // Try multiple approaches to ensure activity launches
            boolean activityLaunched = false;
            
            // Method 1: Direct activity launch
            Log.i(TAG, "🚀 Attempting direct activity launch");
            Log.d(TAG, "🔍 Activity intent details:");
            Log.d(TAG, "  - Component: " + tripActivityIntent.getComponent());
            Log.d(TAG, "  - Action: " + tripActivityIntent.getAction());
            Log.d(TAG, "  - Flags: " + Integer.toHexString(tripActivityIntent.getFlags()));
            
            try {
                startActivity(tripActivityIntent);
                activityLaunched = true;
                Log.i(TAG, "✅ Direct activity launch successful");
            } catch (Exception e) {
                Log.e(TAG, "⚠️ Direct activity launch failed", e);
                Log.e(TAG, "💥 Error details: " + e.getMessage());
                Log.e(TAG, "📱 Stack trace: " + android.util.Log.getStackTraceString(e));
            }
            
            // Method 2: Launch via notification with full-screen intent (always create as backup)
            Log.i(TAG, "🔔 Creating full-screen notification");
            try {
                tripNotificationManager.showTripNotification(
                    tripId, 
                    pickupLocation, 
                    destinationLocation, 
                    passengerName != null ? passengerName : "Unknown Passenger",
                    tripDistance,
                    estimatedDuration,
                    tripFare
                );
                Log.i(TAG, "✅ Full-screen notification created successfully");
                
                if (!activityLaunched) {
                    Log.i(TAG, "💡 Activity will launch via full-screen notification");
                }
            } catch (Exception e) {
                Log.e(TAG, "💥 Failed to create notification: " + e.getMessage());
            }
            
            // Log final status
            if (activityLaunched) {
                Log.i(TAG, "🎯 Trip notification processing complete - activity launched directly");
            } else {
                Log.w(TAG, "⚠️ Trip notification processing complete - relying on notification launch");
            }
            
        } catch (Exception e) {
            Log.e(TAG, "💥 Error handling trip notification", e);
        }
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}