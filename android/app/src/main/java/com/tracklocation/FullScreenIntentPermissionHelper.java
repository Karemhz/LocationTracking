package com.tracklocation;

import android.app.NotificationManager;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.provider.Settings;
import android.util.Log;

/**
 * Helper class for managing USE_FULL_SCREEN_INTENT permission on Android 14+.
 * Handles permission checking and requesting for full-screen intent notifications.
 */
public class FullScreenIntentPermissionHelper {
    private static final String TAG = "FullScreenIntentHelper";

    /**
     * Checks if the app has permission to use full-screen intents.
     * @param context Application context
     * @return true if permission is granted, false otherwise
     */
    public static boolean canUseFullScreenIntent(Context context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) { // Android 14+
            NotificationManager notificationManager = 
                (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
            
            if (notificationManager != null) {
                boolean hasPermission = notificationManager.canUseFullScreenIntent();
                Log.i(TAG, "📱 Full-screen intent permission check: " + hasPermission);
                return hasPermission;
            }
        }
        
        // For Android < 14, full-screen intent is allowed by default
        Log.d(TAG, "📱 Android < 14: Full-screen intent allowed by default");
        return true;
    }

    /**
     * Opens the system settings page where users can grant full-screen intent permission.
     * @param context Application context
     */
    public static void requestFullScreenIntentPermission(Context context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) { // Android 14+
            try {
                Intent intent = new Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT);
                intent.setData(Uri.parse("package:" + context.getPackageName()));
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                
                context.startActivity(intent);
                Log.i(TAG, "🔧 Launched full-screen intent permission settings");
            } catch (Exception e) {
                Log.e(TAG, "💥 Failed to launch permission settings", e);
                
                // Fallback: Open general app settings
                try {
                    Intent fallbackIntent = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS);
                    fallbackIntent.setData(Uri.parse("package:" + context.getPackageName()));
                    fallbackIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    
                    context.startActivity(fallbackIntent);
                    Log.i(TAG, "🔧 Launched app settings as fallback");
                } catch (Exception fallbackError) {
                    Log.e(TAG, "💥 Failed to launch fallback settings", fallbackError);
                }
            }
        } else {
            Log.d(TAG, "📱 Android < 14: No permission request needed");
        }
    }

    /**
     * Checks permission and requests if needed.
     * @param context Application context
     * @return true if permission is already granted, false if request was initiated
     */
    public static boolean ensureFullScreenIntentPermission(Context context) {
        if (canUseFullScreenIntent(context)) {
            return true;
        } else {
            Log.w(TAG, "⚠️ Full-screen intent permission not granted - requesting");
            requestFullScreenIntentPermission(context);
            return false;
        }
    }

    /**
     * Logs the current permission status for debugging.
     * @param context Application context
     */
    public static void logPermissionStatus(Context context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            boolean hasPermission = canUseFullScreenIntent(context);
            Log.i(TAG, "🔍 Permission Status:");
            Log.i(TAG, "  - Android Version: " + Build.VERSION.SDK_INT + " (API " + Build.VERSION.SDK_INT + ")");
            Log.i(TAG, "  - Full-Screen Intent Permission: " + (hasPermission ? "✅ GRANTED" : "❌ DENIED"));
            Log.i(TAG, "  - Package: " + context.getPackageName());
            
            if (!hasPermission) {
                Log.w(TAG, "⚠️ App cannot use full-screen intents on Android 14+");
                Log.w(TAG, "💡 User needs to manually enable the permission in Settings");
            }
        } else {
            Log.i(TAG, "🔍 Permission Status:");
            Log.i(TAG, "  - Android Version: " + Build.VERSION.SDK_INT + " (API " + Build.VERSION.SDK_INT + ")");
            Log.i(TAG, "  - Full-Screen Intent Permission: ✅ GRANTED (default for Android < 14)");
        }
    }
}