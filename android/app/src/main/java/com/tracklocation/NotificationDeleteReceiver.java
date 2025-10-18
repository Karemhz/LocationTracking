package com.tracklocation;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.util.Log;

public class NotificationDeleteReceiver extends BroadcastReceiver {
    private static final String TAG = "NotificationDeleteReceiver";

    @Override
    public void onReceive(Context context, Intent intent) {
        Log.w(TAG, "🚨 Notification dismissal attempted - recreating immediately");
        
        // Check if service should still be running
        if (LocationService.getShouldKeepRunning()) {
            Log.i(TAG, "🔄 Restoring dismissed notification");
            
            // Immediately recreate the notification by sending restore intent to service
            Intent restoreIntent = new Intent(context, LocationService.class);
            restoreIntent.setAction(LocationServiceConstants.ACTION_RESTORE_NOTIFICATION);
            
            try {
                context.startForegroundService(restoreIntent);
            } catch (Exception e) {
                Log.e(TAG, "Error restoring notification", e);
            }
        } else {
            Log.d(TAG, "Service should not be running, allowing dismissal");
        }
    }
}