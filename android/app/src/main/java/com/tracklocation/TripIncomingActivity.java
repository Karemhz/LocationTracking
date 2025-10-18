package com.tracklocation;

import android.app.Activity;
import android.app.KeyguardManager;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.media.AudioAttributes;
import android.media.AudioManager;
import android.media.MediaPlayer;
import android.media.RingtoneManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.CountDownTimer;
import android.os.Handler;
import android.os.PowerManager;
import android.util.Log;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.TextView;
import static com.tracklocation.LocationServiceConstants.*;

/**
 * Full-screen activity for incoming trip requests.
 * Displays trip details with accept/reject buttons and countdown timer.
 * Designed to show over lock screen and wake device when screen is off.
 */
public class TripIncomingActivity extends Activity {
    private static final String TAG = "TripIncomingActivity";

    // UI Components
    private TextView tripIdText;
    private TextView passengerNameText;
    private TextView pickupLocationText;
    private TextView destinationLocationText;
    private TextView tripDetailsText;
    private TextView countdownText;
    private Button acceptButton;
    private Button rejectButton;

    // Trip data
    private String tripId;
    private String pickupLocation;
    private String destinationLocation;
    private String passengerName;
    private String tripDistance;
    private String estimatedDuration;
    private String tripFare;

    // Timeout and alerts
    private CountDownTimer countdownTimer;
    private MediaPlayer mediaPlayer;
    private PowerManager.WakeLock wakeLock;
    private TripResponseReceiver responseReceiver;

    /**
     * Activity lifecycle: Called when activity is created.
     * Sets up full-screen display, extracts trip data, and initializes UI.
     */
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        
        Log.i(TAG, "🚀 Trip incoming activity created");
        
        // Configure activity to show over lock screen and wake device
        setupFullScreenActivity();
        
        // Set the content view (we'll create the layout next)
        setupUI();
        
        // Extract trip data from intent
        extractTripData();
        
        // Display trip information
        displayTripData();
        
        // Start countdown timer
        startCountdownTimer();
        
        // Stop the background sound service (activity will play sound itself)
        stopBackgroundSoundService();

        // Play alert sound
        playTripAlertSound();

        // Register for trip response broadcasts
        registerResponseReceiver();

        Log.i(TAG, "✅ Trip activity setup completed for trip: " + tripId);
    }

    /**
     * Configures the activity to display full-screen over lock screen.
     * Wakes the device and keeps screen on during trip request.
     * Updated for Android 14+ compatibility.
     */
    private void setupFullScreenActivity() {
        Log.d(TAG, "🔧 Setting up full-screen activity for Android " + Build.VERSION.SDK_INT);
        
        // Configure window flags before setting content view
        Window window = getWindow();
        
        // Modern approach for Android O MR1 (API 27) and above
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            // Use activity methods instead of window flags
            setShowWhenLocked(true);
            setTurnScreenOn(true);
            
            // Request to dismiss keyguard for better UX
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                KeyguardManager keyguardManager = (KeyguardManager) getSystemService(Context.KEYGUARD_SERVICE);
                if (keyguardManager != null) {
                    keyguardManager.requestDismissKeyguard(this, new KeyguardManager.KeyguardDismissCallback() {
                        @Override
                        public void onDismissSucceeded() {
                            Log.d(TAG, "🔓 Keyguard dismissed successfully");
                        }

                        @Override
                        public void onDismissError() {
                            Log.w(TAG, "⚠️ Failed to dismiss keyguard");
                        }

                        @Override
                        public void onDismissCancelled() {
                            Log.d(TAG, "🚫 Keyguard dismiss cancelled");
                        }
                    });
                }
            }
            
            Log.d(TAG, "✅ Modern activity methods applied");
        } else {
            // Legacy approach for older Android versions
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED |
                WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON |
                WindowManager.LayoutParams.FLAG_DISMISS_KEYGUARD
            );
            Log.d(TAG, "✅ Legacy window flags applied");
        }
        
        // Common window flags for all versions
        window.addFlags(
            WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON |
            WindowManager.LayoutParams.FLAG_FULLSCREEN |
            WindowManager.LayoutParams.FLAG_ALLOW_LOCK_WHILE_SCREEN_ON
        );
        
        // Set highest brightness for visibility
        WindowManager.LayoutParams layoutParams = window.getAttributes();
        layoutParams.screenBrightness = 1.0f; // Maximum brightness
        window.setAttributes(layoutParams);
        
        // Acquire wake lock with proper timeout
        acquireWakeLock();
        
        Log.i(TAG, "🚀 Full-screen activity setup completed");
    }
    
    /**
     * Acquires wake lock to ensure device stays awake during trip request.
     * Uses proper wake lock management for Android 14+ compatibility.
     */
    private void acquireWakeLock() {
        try {
            PowerManager powerManager = (PowerManager) getSystemService(Context.POWER_SERVICE);
            if (powerManager != null) {
                // Use PARTIAL_WAKE_LOCK instead of FULL_WAKE_LOCK for better battery management
                // ACQUIRE_CAUSES_WAKEUP is deprecated but still needed for older devices
                int wakeLockFlags = PowerManager.PARTIAL_WAKE_LOCK;
                
                if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
                    wakeLockFlags |= PowerManager.ACQUIRE_CAUSES_WAKEUP;
                }
                
                wakeLock = powerManager.newWakeLock(wakeLockFlags, "TripIncoming:WakeLock");
                
                // Set timeout to prevent battery drain
                wakeLock.acquire(TRIP_TIMEOUT_DURATION_MS + 5000); // Extra 5 seconds buffer
                
                Log.d(TAG, "🔋 Wake lock acquired with " + (TRIP_TIMEOUT_DURATION_MS / 1000) + "s timeout");
            }
        } catch (Exception e) {
            Log.e(TAG, "💥 Failed to acquire wake lock", e);
        }
    }

    /**
     * Sets up the user interface programmatically.
     * Creates and arranges all UI components for trip display.
     */
    private void setupUI() {
        // For now, create a simple programmatic layout
        // In a real app, you would create an XML layout file
        
        setContentView(createMainLayout());
        
        // UI components are already created in createMainLayout()
        // No need to findViewById since we created them programmatically
        
        // Set button click listeners
        acceptButton.setOnClickListener(v -> acceptTrip());
        rejectButton.setOnClickListener(v -> rejectTrip());
    }

    /**
     * Creates a modern, centered layout for the trip incoming screen.
     * Features smooth design with rounded cards and proper spacing.
     */
    private View createMainLayout() {
        // Create root container with centering
        android.widget.FrameLayout rootLayout = new android.widget.FrameLayout(this);
        rootLayout.setBackgroundColor(0xFF0D1117); // Dark modern background
        
        // Create main content container with vertical centering
        android.widget.LinearLayout mainLayout = new android.widget.LinearLayout(this);
        mainLayout.setOrientation(android.widget.LinearLayout.VERTICAL);
        mainLayout.setGravity(android.view.Gravity.CENTER);
        
        // Add padding and create card-like appearance
        mainLayout.setPadding(48, 48, 48, 48);
        
        // Create content card container
        android.widget.LinearLayout cardLayout = new android.widget.LinearLayout(this);
        cardLayout.setOrientation(android.widget.LinearLayout.VERTICAL);
        cardLayout.setPadding(40, 40, 40, 40);
        cardLayout.setBackgroundColor(0xFF21262D); // Card background
        
        // Set rounded corners effect (simulated with elevation)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            cardLayout.setElevation(16f);
        }
        
        // Title with larger, more prominent styling
        TextView titleText = new TextView(this);
        titleText.setText("🚗 NEW TRIP REQUEST");
        titleText.setTextColor(0xFFFFFFFF);
        titleText.setTextSize(28);
        titleText.setTypeface(null, android.graphics.Typeface.BOLD);
        titleText.setGravity(android.view.Gravity.CENTER);
        titleText.setPadding(0, 0, 0, 32);
        cardLayout.addView(titleText);
        
        // Passenger name with emphasis
        passengerNameText = new TextView(this);
        passengerNameText.setId(android.view.View.generateViewId());
        passengerNameText.setTextColor(0xFF58A6FF); // Modern blue accent
        passengerNameText.setTextSize(24);
        passengerNameText.setTypeface(null, android.graphics.Typeface.BOLD);
        passengerNameText.setGravity(android.view.Gravity.CENTER);
        passengerNameText.setPadding(0, 0, 0, 24);
        cardLayout.addView(passengerNameText);
        
        // Location container with modern styling
        android.widget.LinearLayout locationContainer = new android.widget.LinearLayout(this);
        locationContainer.setOrientation(android.widget.LinearLayout.VERTICAL);
        locationContainer.setPadding(24, 24, 24, 24);
        locationContainer.setBackgroundColor(0xFF161B22); // Darker container
        
        // Pickup location with icon-like styling
        pickupLocationText = new TextView(this);
        pickupLocationText.setId(android.view.View.generateViewId());
        pickupLocationText.setTextColor(0xFF56D364); // Green for pickup
        pickupLocationText.setTextSize(18);
        pickupLocationText.setGravity(android.view.Gravity.CENTER);
        pickupLocationText.setPadding(0, 0, 0, 16);
        locationContainer.addView(pickupLocationText);
        
        // Route arrow
        TextView arrowText = new TextView(this);
        arrowText.setText("⬇");
        arrowText.setTextColor(0xFF7C8B9C);
        arrowText.setTextSize(24);
        arrowText.setGravity(android.view.Gravity.CENTER);
        arrowText.setPadding(0, 0, 0, 16);
        locationContainer.addView(arrowText);
        
        // Destination location
        destinationLocationText = new TextView(this);
        destinationLocationText.setId(android.view.View.generateViewId());
        destinationLocationText.setTextColor(0xFFFF6B6B); // Red for destination
        destinationLocationText.setTextSize(18);
        destinationLocationText.setGravity(android.view.Gravity.CENTER);
        destinationLocationText.setPadding(0, 0, 0, 0);
        locationContainer.addView(destinationLocationText);
        
        cardLayout.addView(locationContainer);
        
        // Trip details in a styled container
        tripDetailsText = new TextView(this);
        tripDetailsText.setId(android.view.View.generateViewId());
        tripDetailsText.setTextColor(0xFFF0F6FC);
        tripDetailsText.setTextSize(16);
        tripDetailsText.setGravity(android.view.Gravity.CENTER);
        tripDetailsText.setPadding(24, 24, 24, 32);
        tripDetailsText.setBackgroundColor(0xFF0D1117);
        cardLayout.addView(tripDetailsText);
        
        // Countdown with pulsing effect styling
        countdownText = new TextView(this);
        countdownText.setId(android.view.View.generateViewId());
        countdownText.setTextColor(0xFFFFAB00); // Amber warning color
        countdownText.setTextSize(20);
        countdownText.setTypeface(null, android.graphics.Typeface.BOLD);
        countdownText.setGravity(android.view.Gravity.CENTER);
        countdownText.setPadding(0, 0, 0, 32);
        cardLayout.addView(countdownText);
        
        // Modern button container with proper spacing
        android.widget.LinearLayout buttonLayout = new android.widget.LinearLayout(this);
        buttonLayout.setOrientation(android.widget.LinearLayout.HORIZONTAL);
        buttonLayout.setGravity(android.view.Gravity.CENTER);
        
        // Accept button with modern styling
        acceptButton = new Button(this);
        acceptButton.setId(android.view.View.generateViewId());
        acceptButton.setText("✅ ACCEPT");
        acceptButton.setTextColor(0xFFFFFFFF);
        acceptButton.setBackgroundColor(0xFF238636); // GitHub green
        acceptButton.setTextSize(18);
        acceptButton.setTypeface(null, android.graphics.Typeface.BOLD);
        acceptButton.setPadding(48, 24, 48, 24);
        
        // Add elevation for button
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            acceptButton.setElevation(8f);
        }
        
        android.widget.LinearLayout.LayoutParams acceptParams = new android.widget.LinearLayout.LayoutParams(
            android.widget.LinearLayout.LayoutParams.WRAP_CONTENT, 
            android.widget.LinearLayout.LayoutParams.WRAP_CONTENT);
        acceptParams.setMargins(0, 0, 24, 0);
        acceptParams.weight = 1;
        buttonLayout.addView(acceptButton, acceptParams);
        
        // Reject button with modern styling
        rejectButton = new Button(this);
        rejectButton.setId(android.view.View.generateViewId());
        rejectButton.setText("❌ REJECT");
        rejectButton.setTextColor(0xFFFFFFFF);
        rejectButton.setBackgroundColor(0xFFDA3633); // GitHub red
        rejectButton.setTextSize(18);
        rejectButton.setTypeface(null, android.graphics.Typeface.BOLD);
        rejectButton.setPadding(48, 24, 48, 24);
        
        // Add elevation for button
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            rejectButton.setElevation(8f);
        }
        
        android.widget.LinearLayout.LayoutParams rejectParams = new android.widget.LinearLayout.LayoutParams(
            android.widget.LinearLayout.LayoutParams.WRAP_CONTENT, 
            android.widget.LinearLayout.LayoutParams.WRAP_CONTENT);
        rejectParams.setMargins(24, 0, 0, 0);
        rejectParams.weight = 1;
        buttonLayout.addView(rejectButton, rejectParams);
        
        cardLayout.addView(buttonLayout);
        
        // Trip ID at the bottom, subtle
        tripIdText = new TextView(this);
        tripIdText.setId(android.view.View.generateViewId());
        tripIdText.setTextColor(0xFF7C8B9C);
        tripIdText.setTextSize(12);
        tripIdText.setGravity(android.view.Gravity.CENTER);
        tripIdText.setPadding(0, 24, 0, 0);
        cardLayout.addView(tripIdText);
        
        mainLayout.addView(cardLayout);
        
        // Center the main layout in the frame
        android.widget.FrameLayout.LayoutParams frameParams = new android.widget.FrameLayout.LayoutParams(
            android.widget.FrameLayout.LayoutParams.MATCH_PARENT,
            android.widget.FrameLayout.LayoutParams.WRAP_CONTENT,
            android.view.Gravity.CENTER);
        rootLayout.addView(mainLayout, frameParams);
        
        return rootLayout;
    }

    /**
     * Extracts trip data from the launching intent.
     * Retrieves all trip details passed from the Firebase messaging service.
     */
    private void extractTripData() {
        Intent intent = getIntent();
        
        tripId = intent.getStringExtra(EXTRA_TRIP_ID);
        pickupLocation = intent.getStringExtra(EXTRA_PICKUP_LOCATION);
        destinationLocation = intent.getStringExtra(EXTRA_DESTINATION_LOCATION);
        passengerName = intent.getStringExtra(EXTRA_PASSENGER_NAME);
        tripDistance = intent.getStringExtra(EXTRA_TRIP_DISTANCE);
        estimatedDuration = intent.getStringExtra(EXTRA_ESTIMATED_DURATION);
        tripFare = intent.getStringExtra(EXTRA_TRIP_FARE);
        
        Log.i(TAG, "📋 Trip data extracted - ID: " + tripId + ", Passenger: " + passengerName);
        Log.d(TAG, "📍 Route: " + pickupLocation + " → " + destinationLocation);
    }

    /**
     * Displays the trip data in the modern UI components.
     * Updates all text views with properly formatted trip information.
     */
    private void displayTripData() {
        // Trip ID (subtle, at bottom)
        if (tripIdText != null) {
            tripIdText.setText("ID: " + (tripId != null ? tripId : "Unknown"));
        }
        
        // Passenger name (prominent, blue accent)
        if (passengerNameText != null) {
            passengerNameText.setText(passengerName != null ? passengerName : "Unknown Passenger");
        }
        
        // Pickup location (green, with icon)
        if (pickupLocationText != null) {
            pickupLocationText.setText("📍 " + (pickupLocation != null ? pickupLocation : "Unknown Location"));
        }
        
        // Destination location (red, with icon)
        if (destinationLocationText != null) {
            destinationLocationText.setText("🎯 " + (destinationLocation != null ? destinationLocation : "Unknown Destination"));
        }
        
        // Trip details (centered, formatted nicely)
        String detailsText = String.format(
            "📏 %s  •  ⏱️ %s  •  💰 %s",
            tripDistance != null ? tripDistance : "Unknown",
            estimatedDuration != null ? estimatedDuration : "Unknown", 
            tripFare != null ? tripFare : "Unknown"
        );
        
        if (tripDetailsText != null) tripDetailsText.setText(detailsText);
        
        Log.d(TAG, "🖼️ Trip data displayed in UI");
    }

    /**
     * Starts the countdown timer for trip timeout.
     * Updates UI every second and auto-rejects when time expires.
     */
    private void startCountdownTimer() {
        countdownTimer = new CountDownTimer(TRIP_TIMEOUT_DURATION_MS, TRIP_COUNTDOWN_INTERVAL_MS) {
            @Override
            public void onTick(long millisUntilFinished) {
                int secondsRemaining = (int) (millisUntilFinished / 1000);
                
                if (countdownText != null) {
                    countdownText.setText("Auto-reject in: " + secondsRemaining + "s");
                }
                
                Log.d(TAG, "⏱️ Countdown: " + secondsRemaining + "s remaining");
            }

            @Override
            public void onFinish() {
                Log.i(TAG, "⏰ Trip timeout reached - auto-rejecting");
                timeoutTrip();
            }
        };
        
        countdownTimer.start();
        Log.i(TAG, "⏱️ Countdown timer started");
    }

    /**
     * Stops the background TripSoundService since the activity will handle sound playback.
     * Called when the activity successfully launches.
     */
    private void stopBackgroundSoundService() {
        try {
            Intent soundServiceIntent = new Intent(this, TripSoundService.class);
            soundServiceIntent.setAction(ACTION_STOP_TRIP_SOUND);
            soundServiceIntent.putExtra(EXTRA_TRIP_ID, tripId);

            startService(soundServiceIntent);
            Log.i(TAG, "🔇 Stopped background sound service - activity will handle sound");

        } catch (Exception e) {
            Log.e(TAG, "⚠️ Failed to stop background sound service", e);
        }
    }

    /**
     * Plays the custom song.mp3 to grab the driver's attention.
     * Uses custom sound from raw resources with looping for maximum alertness.
     */
    private void playTripAlertSound() {
        try {
            // Use custom song.mp3 from raw resources
            Uri customSoundUri = Uri.parse("android.resource://" + getPackageName() + "/" + R.raw.song);
            Log.i(TAG, "🎵 Playing custom sound: " + customSoundUri);

            mediaPlayer = new MediaPlayer();
            mediaPlayer.setDataSource(this, customSoundUri);
            
            // Use STREAM_RING for ringtone or STREAM_ALARM for alarm sounds
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                // Use AudioAttributes for modern Android versions
                AudioAttributes audioAttributes = new AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_NOTIFICATION_RINGTONE)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .setLegacyStreamType(AudioManager.STREAM_RING)
                    .build();
                mediaPlayer.setAudioAttributes(audioAttributes);
            } else {
                // Legacy approach for older Android versions
                mediaPlayer.setAudioStreamType(AudioManager.STREAM_RING);
            }
            
            mediaPlayer.setLooping(true); // Loop until trip is responded to
            
            mediaPlayer.setOnPreparedListener(mp -> {
                mp.start();
                Log.d(TAG, "🎵 Custom trip sound started playing");
            });
            
            mediaPlayer.setOnErrorListener((mp, what, extra) -> {
                Log.e(TAG, "❌ MediaPlayer error: what=" + what + ", extra=" + extra);
                return false; // Let the framework handle the error
            });
            
            mediaPlayer.prepareAsync();

        } catch (Exception e) {
            Log.e(TAG, "❌ Failed to play custom trip sound", e);
        }
    }

    /**
     * Stops the custom sound alert.
     * Called when trip is accepted, rejected, or times out.
     */
    private void stopTripAlertSound() {
        if (mediaPlayer != null) {
            if (mediaPlayer.isPlaying()) {
                mediaPlayer.stop();
            }
            mediaPlayer.release();
            mediaPlayer = null;
            Log.d(TAG, "🔇 Custom trip sound stopped");
        }
    }

    /**
     * Registers a broadcast receiver to listen for trip response events.
     * Allows the activity to close when response is handled elsewhere.
     */
    private void registerResponseReceiver() {
        responseReceiver = new TripResponseReceiver();
        IntentFilter filter = new IntentFilter(ACTION_TRIP_RESPONSE);
        
        // Android 14+ requires explicit export flag for BroadcastReceiver registration
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(responseReceiver, filter, Context.RECEIVER_NOT_EXPORTED);
        } else {
            registerReceiver(responseReceiver, filter);
        }
        
        Log.d(TAG, "📻 Trip response receiver registered");
    }


    /**
     * Handles trip acceptance.
     * Sends accept intent and closes activity.
     */
    private void acceptTrip() {
        Log.i(TAG, "✅ Trip accepted by user: " + tripId);
        
        Intent acceptIntent = new Intent(this, TripResponseReceiver.class);
        acceptIntent.setAction(ACTION_TRIP_ACCEPT);
        acceptIntent.putExtra(EXTRA_TRIP_ID, tripId);
        acceptIntent.putExtra(EXTRA_TRIP_RESPONSE, TRIP_RESPONSE_ACCEPT);
        
        sendBroadcast(acceptIntent);
        finishActivity();
    }

    /**
     * Handles trip rejection.
     * Sends reject intent and closes activity.
     */
    private void rejectTrip() {
        Log.i(TAG, "❌ Trip rejected by user: " + tripId);
        
        Intent rejectIntent = new Intent(this, TripResponseReceiver.class);
        rejectIntent.setAction(ACTION_TRIP_REJECT);
        rejectIntent.putExtra(EXTRA_TRIP_ID, tripId);
        rejectIntent.putExtra(EXTRA_TRIP_RESPONSE, TRIP_RESPONSE_REJECT);
        
        sendBroadcast(rejectIntent);
        finishActivity();
    }

    /**
     * Handles trip timeout (auto-reject).
     * Sends timeout intent and closes activity.
     */
    private void timeoutTrip() {
        Log.i(TAG, "⏰ Trip timed out: " + tripId);
        
        Intent timeoutIntent = new Intent(this, TripResponseReceiver.class);
        timeoutIntent.setAction(ACTION_TRIP_TIMEOUT);
        timeoutIntent.putExtra(EXTRA_TRIP_ID, tripId);
        timeoutIntent.putExtra(EXTRA_TRIP_RESPONSE, TRIP_RESPONSE_TIMEOUT);
        
        sendBroadcast(timeoutIntent);
        finishActivity();
    }

    /**
     * Cleans up and finishes the activity.
     * Stops sound, cancels timer, and releases resources.
     */
    private void finishActivity() {
        stopTripAlertSound();
        
        if (countdownTimer != null) {
            countdownTimer.cancel();
        }
        
        finish();
    }

    /**
     * Activity lifecycle: Called when activity is destroyed.
     * Cleans up resources and unregisters receivers.
     */
    @Override
    protected void onDestroy() {
        super.onDestroy();
        
        // Clean up resources
        stopTripAlertSound();
        
        if (countdownTimer != null) {
            countdownTimer.cancel();
        }
        
        if (wakeLock != null && wakeLock.isHeld()) {
            wakeLock.release();
            Log.d(TAG, "🔋 Wake lock released");
        }
        
        if (responseReceiver != null) {
            unregisterReceiver(responseReceiver);
        }
        
        Log.i(TAG, "💥 Trip incoming activity destroyed");
    }

    /**
     * Handles back button press.
     * Prevents accidental dismissal of trip request.
     */
    @Override
    public void onBackPressed() {
        // Do nothing - prevent accidental dismissal
        Log.d(TAG, "🚫 Back button pressed - ignoring to prevent accidental dismissal");
    }
}