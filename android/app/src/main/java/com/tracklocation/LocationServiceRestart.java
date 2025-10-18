package com.tracklocation;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.util.Log;

public class LocationServiceRestart extends BroadcastReceiver {
    private static final String TAG = "LocationServiceRestart";

    @Override
    public void onReceive(Context context, Intent intent) {
        Log.d(TAG, "Service restart receiver triggered");
        
        // Check if we should restart the service
        if (LocationService.getShouldKeepRunning()) {
            Log.d(TAG, "Restarting LocationService");
            Intent serviceIntent = new Intent(context, LocationService.class);
            context.startForegroundService(serviceIntent);
        }
    }
}