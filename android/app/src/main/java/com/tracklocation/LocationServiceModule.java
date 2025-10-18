package com.tracklocation;

import android.content.Intent;
import android.content.SharedPreferences;
import android.content.Context;
import android.content.ComponentName;
import android.content.pm.PackageManager;
import android.os.Build;
import androidx.core.content.ContextCompat;
import androidx.annotation.NonNull;
import com.facebook.react.bridge.ReactApplicationContext;
import com.facebook.react.bridge.ReactContextBaseJavaModule;
import com.facebook.react.bridge.ReactMethod;
import com.facebook.react.bridge.Promise;

public class LocationServiceModule extends ReactContextBaseJavaModule {
    private static final String MODULE_NAME = "LocationService";
    private static final String PREFS_NAME = LocationServiceConstants.PREFS_NAME;
    private static final String KEY_SHOULD_KEEP_RUNNING = LocationServiceConstants.KEY_SHOULD_KEEP_RUNNING;
    private static final String ERROR_PERMISSION_DENIED = "PERMISSION_DENIED";
    private static final String ERROR_SERVICE_FAILED = "SERVICE_FAILED";
    private static final String ERROR_INVALID_STATE = "INVALID_STATE";
    private ReactApplicationContext reactContext;

    public LocationServiceModule(ReactApplicationContext reactContext) {
        super(reactContext);
        this.reactContext = reactContext;
    }

    @NonNull
    @Override
    public String getName() {
        return MODULE_NAME;
    }

    private void saveTrackingState(boolean state) {
        SharedPreferences prefs = reactContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        prefs.edit().putBoolean(KEY_SHOULD_KEEP_RUNNING, state).apply();
    }
    
    private boolean hasLocationPermissions() {
        return ContextCompat.checkSelfPermission(reactContext, android.Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
               ContextCompat.checkSelfPermission(reactContext, android.Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED;
    }

    @ReactMethod
    public void startLocationService(String userId, Promise promise) {
        try {
            // Validate context
            if (reactContext == null) {
                promise.reject(ERROR_INVALID_STATE, "React context is null");
                return;
            }

            // Validate userId
            if (userId == null || userId.trim().isEmpty()) {
                promise.reject(ERROR_INVALID_STATE, "User ID is required for Firestore location updates");
                return;
            }

            // Check permissions
            if (!hasLocationPermissions()) {
                promise.reject(ERROR_PERMISSION_DENIED, "Location permissions not granted. Please grant ACCESS_FINE_LOCATION or ACCESS_COARSE_LOCATION permission.");
                return;
            }

            // Check if already running
            if (LocationService.getShouldKeepRunning()) {
                promise.resolve("Location service already running");
                return;
            }

            // Check and log battery optimization status
            BatteryOptimizationHelper.logBatteryOptimizationStatus(reactContext);

            // Set the flag that service should keep running
            LocationService.setShouldKeepRunning(true);
            saveTrackingState(true);

            // Start the service with user ID
            Intent serviceIntent = new Intent(reactContext, LocationService.class);
            serviceIntent.putExtra("userId", userId);
            ComponentName result = reactContext.startForegroundService(serviceIntent);
            
            if (result != null) {
                promise.resolve("Location service started successfully");
            } else {
                // Rollback state if service failed to start
                LocationService.setShouldKeepRunning(false);
                saveTrackingState(false);
                promise.reject(ERROR_SERVICE_FAILED, "Failed to start location service");
            }
            
        } catch (SecurityException e) {
            // Rollback state on security exception
            LocationService.setShouldKeepRunning(false);
            saveTrackingState(false);
            promise.reject(ERROR_PERMISSION_DENIED, "Security exception: " + e.getMessage());
        } catch (Exception e) {
            // Rollback state on any other exception
            LocationService.setShouldKeepRunning(false);
            saveTrackingState(false);
            promise.reject(ERROR_SERVICE_FAILED, "Failed to start service: " + e.getMessage());
        }
    }

    @ReactMethod
    public void stopLocationService(Promise promise) {
        try {
            // Validate context
            if (reactContext == null) {
                promise.reject(ERROR_INVALID_STATE, "React context is null");
                return;
            }
            
            // Set the flag that service should stop
            LocationService.setShouldKeepRunning(false);
            saveTrackingState(false);
            
            Intent serviceIntent = new Intent(reactContext, LocationService.class);
            boolean stopped = reactContext.stopService(serviceIntent);
            
            if (stopped) {
                promise.resolve("Location service stopped successfully");
            } else {
                promise.resolve("Location service was not running");
            }
        } catch (Exception e) {
            promise.reject(ERROR_SERVICE_FAILED, "Failed to stop service: " + e.getMessage());
        }
    }
    
    @ReactMethod
    public void getTrackingState(Promise promise) {
        try {
            if (reactContext == null) {
                promise.reject(ERROR_INVALID_STATE, "React context is null");
                return;
            }
            
            SharedPreferences prefs = reactContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
            boolean isTracking = prefs.getBoolean(KEY_SHOULD_KEEP_RUNNING, false);
            promise.resolve(isTracking);
        } catch (Exception e) {
            promise.reject(ERROR_INVALID_STATE, "Failed to get tracking state: " + e.getMessage());
        }
    }
    
    @ReactMethod
    public void isBatteryOptimizationIgnored(Promise promise) {
        try {
            if (reactContext == null) {
                promise.reject(ERROR_INVALID_STATE, "React context is null");
                return;
            }
            
            boolean isIgnored = BatteryOptimizationHelper.isIgnoringBatteryOptimizations(reactContext);
            promise.resolve(isIgnored);
        } catch (Exception e) {
            promise.reject(ERROR_INVALID_STATE, "Failed to check battery optimization status: " + e.getMessage());
        }
    }
    
    @ReactMethod
    public void requestBatteryOptimizationExemption(Promise promise) {
        try {
            if (reactContext == null) {
                promise.reject(ERROR_INVALID_STATE, "React context is null");
                return;
            }
            
            if (BatteryOptimizationHelper.needsBatteryOptimizationRequest(reactContext)) {
                Intent intent = BatteryOptimizationHelper.getBatteryOptimizationIntent(reactContext);
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                reactContext.startActivity(intent);
                promise.resolve("Battery optimization request opened");
            } else {
                promise.resolve("Already exempted from battery optimization");
            }
        } catch (Exception e) {
            promise.reject(ERROR_SERVICE_FAILED, "Failed to request battery optimization exemption: " + e.getMessage());
        }
    }
}