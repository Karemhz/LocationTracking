package com.tracklocation;

/**
 * Constants used throughout the LocationService and related components.
 * Centralizes all magic numbers, strings, and configuration values.
 */
public final class LocationServiceConstants {
    
    // ============ TIMING CONSTANTS ============
    
    /** Location update interval in milliseconds (15 seconds) */
    public static final long LOCATION_UPDATE_INTERVAL_MS = 15_000;
    
    /** Status logging interval in milliseconds (15 seconds) */
    public static final long STATUS_LOG_INTERVAL_MS = 15_000;
    
    /** Notification verification interval in milliseconds (30 seconds) */
    public static final long NOTIFICATION_VERIFY_INTERVAL_MS = 30_000;
    
    /** Maximum location age before considering it stale (5 minutes) */
    public static final long MAX_LOCATION_AGE_MS = 300_000;
    
    /** Minimum time between location filtering checks (45 seconds) */
    public static final long MIN_LOCATION_FILTER_INTERVAL_MS = 45_000;
    
    // ============ DISTANCE CONSTANTS ============
    
    /** Minimum distance change required for location updates (30 meters) */
    public static final float MIN_DISTANCE_CHANGE_METERS = 30f;
    
    /** Minimum distance for custom location filtering (30 meters) */
    public static final float MIN_CUSTOM_FILTER_DISTANCE_METERS = 30f;
    
    /** Maximum acceptable location accuracy (100 meters) */
    public static final float MAX_LOCATION_ACCURACY_METERS = 100f;
    
    // ============ NOTIFICATION CONSTANTS ============
    
    /** Notification channel ID for location service */
    public static final String NOTIFICATION_CHANNEL_ID = "LocationServiceChannel";
    
    /** Notification ID for the persistent location tracking notification */
    public static final int LOCATION_NOTIFICATION_ID = 1;
    
    /** Notification channel name */
    public static final String NOTIFICATION_CHANNEL_NAME = "Location Tracking Service";
    
    /** Notification channel description */
    public static final String NOTIFICATION_CHANNEL_DESCRIPTION = 
        "Persistent location tracking notifications - cannot be dismissed while tracking is active";
    
    // ============ ACTION CONSTANTS ============
    
    /** Intent action to stop location tracking from notification */
    public static final String ACTION_STOP_TRACKING = "STOP_TRACKING";
    
    /** Intent action to restore dismissed notification */
    public static final String ACTION_RESTORE_NOTIFICATION = "RESTORE_NOTIFICATION";
    
    /** Broadcast action for location updates */
    public static final String ACTION_LOCATION_UPDATE = "com.tracklocation.LOCATION_UPDATE";
    
    // ============ PREFERENCE CONSTANTS ============
    
    /** SharedPreferences file name for location service settings */
    public static final String PREFS_NAME = "LocationServicePrefs";
    
    /** Key for storing the tracking state preference */
    public static final String KEY_SHOULD_KEEP_RUNNING = "shouldKeepRunning";
    
    // ============ LOCATION UPDATE CONSTANTS ============
    
    /** How often to update the notification with new statistics */
    public static final int NOTIFICATION_UPDATE_FREQUENCY = 5;
    
    /** Request code for main notification pending intent */
    public static final int REQUEST_CODE_MAIN_INTENT = 0;
    
    /** Request code for stop action pending intent */
    public static final int REQUEST_CODE_STOP_INTENT = 1;
    
    /** Request code for delete protection pending intent */
    public static final int REQUEST_CODE_DELETE_INTENT = 2;
    
    // ============ LOG TAGS ============
    
    /** Log tag for LocationService */
    public static final String TAG_LOCATION_SERVICE = "LocationService";
    
    /** Log tag for notification operations */
    public static final String TAG_NOTIFICATION = "LocationNotification";
    
    /** Log tag for location tracking */
    public static final String TAG_LOCATION_TRACKER = "LocationTracker";
    
    /** Log tag for service state management */
    public static final String TAG_STATE_MANAGER = "ServiceState";
    
    // ============ EXTRAS CONSTANTS ============
    
    /** Intent extra key for latitude */
    public static final String EXTRA_LATITUDE = "latitude";
    
    /** Intent extra key for longitude */
    public static final String EXTRA_LONGITUDE = "longitude";
    
    /** Intent extra key for location accuracy */
    public static final String EXTRA_ACCURACY = "accuracy";
    
    /** Intent extra key for timestamp */
    public static final String EXTRA_TIMESTAMP = "timestamp";
    
    // ============ TRIP NOTIFICATION CONSTANTS ============
    
    /** Notification ID for incoming trip requests */
    public static final int TRIP_NOTIFICATION_ID = 2001;
    
    /** Request code for trip accept action */
    public static final int REQUEST_CODE_TRIP_ACCEPT = 3001;
    
    /** Request code for trip reject action */
    public static final int REQUEST_CODE_TRIP_REJECT = 3002;
    
    /** Request code for trip timeout action */
    public static final int REQUEST_CODE_TRIP_TIMEOUT = 3003;
    
    /** Trip notification channel ID */
    public static final String TRIP_NOTIFICATION_CHANNEL_ID = "TripRequestChannel";
    
    /** Trip notification channel name */
    public static final String TRIP_NOTIFICATION_CHANNEL_NAME = "Trip Requests";
    
    /** Trip notification channel description */
    public static final String TRIP_NOTIFICATION_CHANNEL_DESCRIPTION = 
        "High priority notifications for incoming trip requests with accept/reject actions";
    
    /** Intent action for accepting a trip */
    public static final String ACTION_TRIP_ACCEPT = "TRIP_ACCEPT";
    
    /** Intent action for rejecting a trip */
    public static final String ACTION_TRIP_REJECT = "TRIP_REJECT";
    
    /** Intent action for trip timeout */
    public static final String ACTION_TRIP_TIMEOUT = "TRIP_TIMEOUT";
    
    /** Intent action to show trip incoming activity */
    public static final String ACTION_SHOW_TRIP_ACTIVITY = "com.tracklocation.SHOW_TRIP_ACTIVITY";
    
    /** Broadcast action for trip response */
    public static final String ACTION_TRIP_RESPONSE = "com.tracklocation.TRIP_RESPONSE";

    /** Intent action to start trip sound service */
    public static final String ACTION_START_TRIP_SOUND = "com.tracklocation.START_TRIP_SOUND";

    /** Intent action to stop trip sound service */
    public static final String ACTION_STOP_TRIP_SOUND = "com.tracklocation.STOP_TRIP_SOUND";

    /** Trip timeout duration in milliseconds (30 seconds) */
    public static final long TRIP_TIMEOUT_DURATION_MS = 30_000;
    
    /** Trip countdown update interval in milliseconds (1 second) */
    public static final long TRIP_COUNTDOWN_INTERVAL_MS = 1_000;
    
    /** Trip vibration pattern duration (in milliseconds) */
    public static final long[] TRIP_VIBRATION_PATTERN = {0, 1000, 500, 1000, 500, 1000};
    
    // ============ TRIP INTENT EXTRAS ============
    
    /** Intent extra key for trip ID */
    public static final String EXTRA_TRIP_ID = "trip_id";
    
    /** Intent extra key for pickup location */
    public static final String EXTRA_PICKUP_LOCATION = "pickup_location";
    
    /** Intent extra key for destination location */
    public static final String EXTRA_DESTINATION_LOCATION = "destination_location";
    
    /** Intent extra key for passenger name */
    public static final String EXTRA_PASSENGER_NAME = "passenger_name";
    
    /** Intent extra key for trip distance */
    public static final String EXTRA_TRIP_DISTANCE = "trip_distance";
    
    /** Intent extra key for estimated duration */
    public static final String EXTRA_ESTIMATED_DURATION = "estimated_duration";
    
    /** Intent extra key for trip fare */
    public static final String EXTRA_TRIP_FARE = "trip_fare";
    
    /** Intent extra key for trip response (accept/reject) */
    public static final String EXTRA_TRIP_RESPONSE = "trip_response";
    
    /** Intent extra key for trip timeout timestamp */
    public static final String EXTRA_TRIP_TIMEOUT = "trip_timeout";
    
    // ============ TRIP RESPONSE VALUES ============
    
    /** Trip response value for accept */
    public static final String TRIP_RESPONSE_ACCEPT = "accept";
    
    /** Trip response value for reject */
    public static final String TRIP_RESPONSE_REJECT = "reject";
    
    /** Trip response value for timeout */
    public static final String TRIP_RESPONSE_TIMEOUT = "timeout";
    
    // Prevent instantiation
    private LocationServiceConstants() {
        throw new AssertionError("Constants class should not be instantiated");
    }
}