package com.tracklocation;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.Build;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import com.facebook.react.bridge.Arguments;
import com.facebook.react.bridge.ReactApplicationContext;
import com.facebook.react.bridge.ReactContextBaseJavaModule;
import com.facebook.react.bridge.ReactMethod;
import com.facebook.react.bridge.ReadableMap;
import com.facebook.react.bridge.WritableMap;
import com.facebook.react.bridge.Promise;
import com.facebook.react.modules.core.DeviceEventManagerModule;
import android.util.Log;
import static com.tracklocation.LocationServiceConstants.*;

/**
 * React Native module for handling trip notifications.
 * Bridges Firebase messaging from React Native to native Android trip handling.
 */
public class TripNotificationModule extends ReactContextBaseJavaModule {
    private static final String TAG = "TripNotificationModule";
    private static final String MODULE_NAME = "TripNotification";

    private final ReactApplicationContext reactContext;
    private TripResponseBroadcastReceiver tripResponseReceiver;

    /**
     * Creates a new trip notification module.
     * @param reactContext React Native application context
     */
    public TripNotificationModule(ReactApplicationContext reactContext) {
        super(reactContext);
        this.reactContext = reactContext;
        registerTripResponseReceiver();
    }

    /**
     * Registers broadcast receiver to listen for trip responses.
     */
    private void registerTripResponseReceiver() {
        try {
            tripResponseReceiver = new TripResponseBroadcastReceiver();
            IntentFilter filter = new IntentFilter(ACTION_TRIP_RESPONSE);

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                reactContext.registerReceiver(tripResponseReceiver, filter, Context.RECEIVER_NOT_EXPORTED);
            } else {
                reactContext.registerReceiver(tripResponseReceiver, filter);
            }

            Log.i(TAG, "✅ Trip response broadcast receiver registered");
        } catch (Exception e) {
            Log.e(TAG, "💥 Failed to register trip response receiver", e);
        }
    }

    @NonNull
    @Override
    public String getName() {
        return MODULE_NAME;
    }

    /**
     * Initializes the module and ensures broadcast receiver is registered.
     * Call this from React Native on app start to ensure the module is ready.
     * @param promise Promise to resolve when initialization is complete
     */
    @ReactMethod
    public void initialize(Promise promise) {
        try {
            Log.i(TAG, "🔧 TripNotificationModule.initialize() called from React Native");
            Log.i(TAG, "✅ Module initialized and broadcast receiver is active");
            promise.resolve("TripNotificationModule initialized successfully");
        } catch (Exception e) {
            Log.e(TAG, "💥 Error initializing module", e);
            promise.reject("INIT_ERROR", "Failed to initialize TripNotificationModule", e);
        }
    }

    /**
     * Handles incoming trip notifications from React Native Firebase messaging.
     * Extracts trip data and triggers native Android trip notification flow.
     * @param tripData ReadableMap containing trip information from Firebase
     * @param promise Promise to resolve when notification is processed
     */
    @ReactMethod
    public void handleTripNotification(ReadableMap tripData, Promise promise) {
        try {
            Log.i(TAG, "🚗 Trip notification received from React Native");
            
            // Extract trip data from React Native
            String tripId = tripData.hasKey("trip_id") ? tripData.getString("trip_id") : null;
            String pickupLocation = tripData.hasKey("pickup_location") ? tripData.getString("pickup_location") : null;
            String destinationLocation = tripData.hasKey("destination_location") ? tripData.getString("destination_location") : null;
            String passengerName = tripData.hasKey("passenger_name") ? tripData.getString("passenger_name") : "Unknown Passenger";
            String tripDistance = tripData.hasKey("trip_distance") ? tripData.getString("trip_distance") : "Unknown";
            String estimatedDuration = tripData.hasKey("estimated_duration") ? tripData.getString("estimated_duration") : "Unknown";
            String tripFare = tripData.hasKey("trip_fare") ? tripData.getString("trip_fare") : "Unknown";
            
            Log.i(TAG, "📋 Processing trip - ID: " + tripId + ", Passenger: " + passengerName);
            Log.d(TAG, "🗺️ Route: " + pickupLocation + " → " + destinationLocation);
            
            // Validate required fields
            if (tripId == null || tripId.isEmpty()) {
                promise.reject("INVALID_TRIP_DATA", "Trip ID is required");
                return;
            }
            
            if (pickupLocation == null || pickupLocation.isEmpty()) {
                promise.reject("INVALID_TRIP_DATA", "Pickup location is required");
                return;
            }
            
            if (destinationLocation == null || destinationLocation.isEmpty()) {
                promise.reject("INVALID_TRIP_DATA", "Destination location is required");
                return;
            }
            
            // Create intent for trip notification service
            Intent tripServiceIntent = new Intent(reactContext, TripNotificationService.class);
            tripServiceIntent.setAction(ACTION_SHOW_TRIP_ACTIVITY);
            
            // Add all trip data to intent
            tripServiceIntent.putExtra(EXTRA_TRIP_ID, tripId);
            tripServiceIntent.putExtra(EXTRA_PICKUP_LOCATION, pickupLocation);
            tripServiceIntent.putExtra(EXTRA_DESTINATION_LOCATION, destinationLocation);
            tripServiceIntent.putExtra(EXTRA_PASSENGER_NAME, passengerName);
            tripServiceIntent.putExtra(EXTRA_TRIP_DISTANCE, tripDistance);
            tripServiceIntent.putExtra(EXTRA_ESTIMATED_DURATION, estimatedDuration);
            tripServiceIntent.putExtra(EXTRA_TRIP_FARE, tripFare);
            
            // Start the trip notification service
            reactContext.startService(tripServiceIntent);
            
            Log.i(TAG, "✅ Trip notification service started successfully");
            promise.resolve("Trip notification triggered successfully");
            
        } catch (Exception e) {
            Log.e(TAG, "💥 Error handling trip notification", e);
            promise.reject("TRIP_NOTIFICATION_ERROR", "Failed to process trip notification: " + e.getMessage());
        }
    }

    /**
     * Manually triggers a test trip notification for development/testing purposes.
     * @param promise Promise to resolve when test notification is created
     */
    @ReactMethod
    public void showTestTripNotification(Promise promise) {
        try {
            Log.i(TAG, "🧪 Creating test trip notification");
            
            // Create test trip data
            Intent tripServiceIntent = new Intent(reactContext, TripNotificationService.class);
            tripServiceIntent.setAction(ACTION_SHOW_TRIP_ACTIVITY);
            
            // Add test trip data
            tripServiceIntent.putExtra(EXTRA_TRIP_ID, "TEST_TRIP_" + System.currentTimeMillis());
            tripServiceIntent.putExtra(EXTRA_PICKUP_LOCATION, "123 Main St, Downtown");
            tripServiceIntent.putExtra(EXTRA_DESTINATION_LOCATION, "456 Oak Ave, Uptown");
            tripServiceIntent.putExtra(EXTRA_PASSENGER_NAME, "John Test");
            tripServiceIntent.putExtra(EXTRA_TRIP_DISTANCE, "5.2 km");
            tripServiceIntent.putExtra(EXTRA_ESTIMATED_DURATION, "12 minutes");
            tripServiceIntent.putExtra(EXTRA_TRIP_FARE, "$8.50");
            
            // Start the trip notification service
            reactContext.startService(tripServiceIntent);
            
            Log.i(TAG, "✅ Test trip notification created successfully");
            promise.resolve("Test trip notification created");
            
        } catch (Exception e) {
            Log.e(TAG, "💥 Error creating test trip notification", e);
            promise.reject("TEST_NOTIFICATION_ERROR", "Failed to create test notification: " + e.getMessage());
        }
    }

    /**
     * Cancels any active trip notifications.
     * @param tripId The ID of the trip to cancel notifications for
     * @param promise Promise to resolve when notifications are cancelled
     */
    @ReactMethod
    public void cancelTripNotification(String tripId, Promise promise) {
        try {
            Log.i(TAG, "🚫 Cancelling trip notification for trip: " + tripId);
            
            TripNotificationManager notificationManager = new TripNotificationManager(reactContext);
            notificationManager.cancelTripNotification(tripId);
            
            Log.i(TAG, "✅ Trip notification cancelled successfully");
            promise.resolve("Trip notification cancelled");
            
        } catch (Exception e) {
            Log.e(TAG, "💥 Error cancelling trip notification", e);
            promise.reject("CANCEL_NOTIFICATION_ERROR", "Failed to cancel notification: " + e.getMessage());
        }
    }

    /**
     * Checks if the app has permission to use full-screen intents (Android 14+).
     * @param promise React Native promise for async handling
     */
    @ReactMethod
    public void checkFullScreenIntentPermission(Promise promise) {
        try {
            boolean hasPermission = FullScreenIntentPermissionHelper.canUseFullScreenIntent(reactContext);
            
            WritableMap result = Arguments.createMap();
            result.putBoolean("hasPermission", hasPermission);
            result.putInt("androidVersion", Build.VERSION.SDK_INT);
            result.putBoolean("permissionRequired", Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE);
            
            promise.resolve(result);
            Log.i(TAG, "✅ Full-screen intent permission checked: " + hasPermission);
            
        } catch (Exception e) {
            Log.e(TAG, "💥 Failed to check full-screen intent permission", e);
            promise.reject("PERMISSION_CHECK_ERROR", "Failed to check permission: " + e.getMessage());
        }
    }

    /**
     * Requests full-screen intent permission from the user (Android 14+).
     * @param promise React Native promise for async handling
     */
    @ReactMethod
    public void requestFullScreenIntentPermission(Promise promise) {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                FullScreenIntentPermissionHelper.requestFullScreenIntentPermission(reactContext);
                promise.resolve("Permission request launched");
                Log.i(TAG, "✅ Full-screen intent permission request launched");
            } else {
                promise.resolve("Permission not required on this Android version");
                Log.i(TAG, "ℹ️ Full-screen intent permission not required on Android " + Build.VERSION.SDK_INT);
            }
            
        } catch (Exception e) {
            Log.e(TAG, "💥 Failed to request full-screen intent permission", e);
            promise.reject("PERMISSION_REQUEST_ERROR", "Failed to request permission: " + e.getMessage());
        }
    }

    /**
     * Sends an event to React Native JavaScript layer.
     * @param eventName The name of the event
     * @param params The event parameters
     */
    private void sendEvent(String eventName, @Nullable WritableMap params) {
        try {
            reactContext
                .getJSModule(DeviceEventManagerModule.RCTDeviceEventEmitter.class)
                .emit(eventName, params);
            Log.d(TAG, "📤 Event sent to React Native: " + eventName);
        } catch (Exception e) {
            Log.e(TAG, "💥 Failed to send event to React Native: " + eventName, e);
        }
    }

    /**
     * Called when the module is destroyed.
     * Unregisters broadcast receiver.
     */
    @Override
    public void onCatalystInstanceDestroy() {
        super.onCatalystInstanceDestroy();
        try {
            if (tripResponseReceiver != null) {
                reactContext.unregisterReceiver(tripResponseReceiver);
                Log.i(TAG, "🧹 Trip response receiver unregistered");
            }
        } catch (Exception e) {
            Log.e(TAG, "💥 Error unregistering trip response receiver", e);
        }
    }

    /**
     * Inner class for receiving trip response broadcasts.
     */
    private class TripResponseBroadcastReceiver extends BroadcastReceiver {
        @Override
        public void onReceive(Context context, Intent intent) {
            if (ACTION_TRIP_RESPONSE.equals(intent.getAction())) {
                String tripId = intent.getStringExtra(EXTRA_TRIP_ID);
                String response = intent.getStringExtra(EXTRA_TRIP_RESPONSE);
                long timestamp = intent.getLongExtra(EXTRA_TIMESTAMP, System.currentTimeMillis());
                boolean sendToRN = intent.getBooleanExtra("send_to_rn", false);

                // Only forward to React Native if flag is set
                if (sendToRN) {
                    Log.i(TAG, "📱 Forwarding trip response to React Native - Trip: " + tripId + ", Response: " + response);

                    WritableMap params = Arguments.createMap();
                    params.putString("tripId", tripId);
                    params.putString("response", response);
                    params.putDouble("timestamp", (double) timestamp);

                    // Send different event based on response type
                    if (TRIP_RESPONSE_ACCEPT.equals(response)) {
                        sendEvent("onTripAccept", params);
                    } else if (TRIP_RESPONSE_REJECT.equals(response)) {
                        sendEvent("onTripReject", params);
                    } else if (TRIP_RESPONSE_TIMEOUT.equals(response)) {
                        sendEvent("onTripTimeout", params);
                    }
                }
            }
        }
    }
}