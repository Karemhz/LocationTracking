package com.tracklocation;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.location.Location;
import android.util.Log;
import com.google.android.gms.location.FusedLocationProviderClient;
import com.google.android.gms.location.LocationServices;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.SetOptions;
import com.google.firebase.Timestamp;
import java.util.HashMap;
import java.util.Map;
import static com.tracklocation.LocationServiceConstants.*;

/**
 * BroadcastReceiver that handles trip response actions (accept/reject/timeout).
 * Processes actions from notification buttons and full-screen activity.
 * Updates Firestore directly from native code.
 */
public class TripResponseReceiver extends BroadcastReceiver {
    private static final String TAG = "TripResponseReceiver";
    private static final String FIRESTORE_COLLECTION = "trips";

    /**
     * Receives and processes trip response intents.
     * Handles accept, reject, and timeout actions for trip requests.
     * @param context Application context
     * @param intent The intent containing the trip response action and data
     */
    @Override
    public void onReceive(Context context, Intent intent) {
        String action = intent.getAction();
        String tripId = intent.getStringExtra(EXTRA_TRIP_ID);
        String response = intent.getStringExtra(EXTRA_TRIP_RESPONSE);

        Log.i(TAG, "🎯 Trip response received - Action: " + action + ", Trip ID: " + tripId + ", Response: " + response);

        if (tripId == null) {
            Log.e(TAG, "❌ Trip ID is null, cannot process response");
            return;
        }

        try {
            switch (action) {
                case ACTION_TRIP_ACCEPT:
                    handleTripAccept(context, tripId);
                    break;
                    
                case ACTION_TRIP_REJECT:
                    handleTripReject(context, tripId);
                    break;
                    
                case ACTION_TRIP_TIMEOUT:
                    handleTripTimeout(context, tripId);
                    break;
                    
                default:
                    Log.w(TAG, "⚠️ Unknown trip action: " + action);
                    break;
            }
        } catch (Exception e) {
            Log.e(TAG, "💥 Error processing trip response", e);
        }
    }

    /**
     * Handles trip acceptance.
     * Cancels notification, closes activity, gets location, and updates Firestore.
     * @param context Application context
     * @param tripId The ID of the accepted trip
     */
    private void handleTripAccept(Context context, String tripId) {
        Log.i(TAG, "✅ Trip accepted: " + tripId);

        // Cancel the trip notification
        TripNotificationManager notificationManager = new TripNotificationManager(context);
        notificationManager.cancelTripNotification(tripId);

        // Close any open trip activity
        closeTripActivity(context, tripId);

        // Get current location and update Firestore directly
        getCurrentLocationAndUpdateFirestore(context, tripId, "accepted");

        Log.i(TAG, "🚀 Trip acceptance processed successfully");
    }

    /**
     * Handles trip rejection.
     * Cancels notification, closes activity, and updates Firestore.
     * @param context Application context
     * @param tripId The ID of the rejected trip
     */
    private void handleTripReject(Context context, String tripId) {
        Log.i(TAG, "❌ Trip rejected: " + tripId);

        // Cancel the trip notification
        TripNotificationManager notificationManager = new TripNotificationManager(context);
        notificationManager.cancelTripNotification(tripId);

        // Close any open trip activity
        closeTripActivity(context, tripId);

        // Update Firestore directly with rejection
        updateFirestore(context, tripId, "rejected", null);

        Log.i(TAG, "🚫 Trip rejection processed successfully");
    }

    /**
     * Handles trip timeout (auto-reject).
     * Called when the driver doesn't respond within the timeout period.
     * @param context Application context
     * @param tripId The ID of the timed-out trip
     */
    private void handleTripTimeout(Context context, String tripId) {
        Log.i(TAG, "⏰ Trip timed out: " + tripId);

        // Cancel the trip notification
        TripNotificationManager notificationManager = new TripNotificationManager(context);
        notificationManager.cancelTripNotification(tripId);

        // Close any open trip activity
        closeTripActivity(context, tripId);

        // Update Firestore directly with timeout
        updateFirestore(context, tripId, "timeout", null);

        Log.i(TAG, "⏱️ Trip timeout processed successfully");
    }

    /**
     * Gets the current driver location and updates Firestore with acceptance.
     * @param context Application context
     * @param tripId The trip ID
     * @param status The status (accepted)
     */
    private void getCurrentLocationAndUpdateFirestore(Context context, String tripId, String status) {
        try {
            FusedLocationProviderClient fusedLocationClient = LocationServices.getFusedLocationProviderClient(context);

            // Request last known location
            fusedLocationClient.getLastLocation()
                .addOnSuccessListener(location -> {
                    if (location != null) {
                        Log.i(TAG, "📍 Got driver location: " + location.getLatitude() + ", " + location.getLongitude());
                        updateFirestore(context, tripId, status, location);
                    } else {
                        Log.w(TAG, "⚠️ Location is null, updating without location");
                        updateFirestore(context, tripId, status, null);
                    }
                })
                .addOnFailureListener(e -> {
                    Log.e(TAG, "💥 Failed to get location: " + e.getMessage());
                    // Update Firestore without location
                    updateFirestore(context, tripId, status, null);
                });
        } catch (SecurityException e) {
            Log.e(TAG, "💥 Location permission not granted: " + e.getMessage());
            // Update Firestore without location
            updateFirestore(context, tripId, status, null);
        }
    }

    /**
     * Updates Firestore with trip response.
     * @param context Application context
     * @param tripId The trip ID
     * @param status The status (accepted, rejected, timeout)
     * @param location The driver's current location (null if not available or not needed)
     */
    private void updateFirestore(Context context, String tripId, String status, Location location) {
        try {
            Log.i(TAG, "🔥 [TripResponseReceiver] Updating Firestore...");
            Log.i(TAG, "   Collection: \"" + FIRESTORE_COLLECTION + "\"");
            Log.i(TAG, "   Document ID: \"" + tripId + "\"");
            Log.i(TAG, "   Status: \"" + status + "\"");
            Log.i(TAG, "   Location provided: " + (location != null));

            FirebaseFirestore db = FirebaseFirestore.getInstance();

            // Prepare update data
            Map<String, Object> updateData = new HashMap<>();
            updateData.put("status", status);
            updateData.put("updated_at", Timestamp.now());

            // Add driver location if available (for accept)
            if (location != null) {
                updateData.put("driver_lat", location.getLatitude());
                updateData.put("driver_long", location.getLongitude());
                Log.i(TAG, "📍 Including driver location: " + location.getLatitude() + ", " + location.getLongitude());
            }

            // Add status-specific timestamp
            if ("accepted".equals(status)) {
                updateData.put("accepted_at", Timestamp.now());
                Log.i(TAG, "✅ Added accepted_at timestamp");
            } else if ("rejected".equals(status)) {
                updateData.put("rejected_at", Timestamp.now());
                Log.i(TAG, "✅ Added rejected_at timestamp");
            } else if ("timeout".equals(status)) {
                updateData.put("timeout_at", Timestamp.now());
                Log.i(TAG, "✅ Added timeout_at timestamp");
            }

            // Update Firestore using set with merge (creates document if doesn't exist)
            Log.i(TAG, "📤 Sending update to Firestore using set() with merge...");
            db.collection(FIRESTORE_COLLECTION)
                .document(tripId)
                .set(updateData, SetOptions.merge())
                .addOnSuccessListener(aVoid -> {
                    Log.i(TAG, "✅✅✅ SUCCESS: Trip " + tripId + " updated successfully in Firestore with status \"" + status + "\"");
                })
                .addOnFailureListener(e -> {
                    Log.e(TAG, "💥💥💥 FAILED to update trip " + tripId + " in Firestore:");
                    Log.e(TAG, "   Error message: " + e.getMessage());
                    Log.e(TAG, "   Full error:", e);
                });

        } catch (Exception e) {
            Log.e(TAG, "💥 Exception while updating Firestore", e);
        }
    }

    /**
     * Closes the trip incoming activity if it's currently open.
     * Sends a close intent to the activity.
     * @param context Application context
     * @param tripId The trip ID to close activity for
     */
    private void closeTripActivity(Context context, String tripId) {
        Intent closeIntent = new Intent(ACTION_TRIP_RESPONSE);
        closeIntent.putExtra(EXTRA_TRIP_ID, tripId);
        closeIntent.putExtra("close_activity", true);
        context.sendBroadcast(closeIntent);

        Log.d(TAG, "📱 Sent close activity intent for trip: " + tripId);
    }
}