package com.tracklocation;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.util.Log;

public class BootReceiver extends BroadcastReceiver {
    private static final String TAG = "BootReceiver";
    private static final String PREFS_NAME = "LocationServicePrefs";
    private static final String KEY_SHOULD_KEEP_RUNNING = "shouldKeepRunning";

    @Override
    public void onReceive(Context context, Intent intent) {
        String action = intent.getAction();
        Log.d(TAG, "BootReceiver triggered with action: " + action);

        if (Intent.ACTION_BOOT_COMPLETED.equals(action) || 
            Intent.ACTION_MY_PACKAGE_REPLACED.equals(action) ||
            Intent.ACTION_PACKAGE_REPLACED.equals(action)) {
            
            // Check if tracking was enabled before restart/boot
            SharedPreferences prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
            boolean shouldKeepRunning = prefs.getBoolean(KEY_SHOULD_KEEP_RUNNING, false);
            
            if (shouldKeepRunning) {
                Log.d(TAG, "Restarting LocationService after system event");
                Intent serviceIntent = new Intent(context, LocationService.class);
                context.startForegroundService(serviceIntent);
            }
        }
    }
}