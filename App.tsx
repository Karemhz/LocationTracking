/**
 * Track Location App
 * React Native app with map and location tracking
 *
 * @format
 */

import React, { useEffect, useState } from 'react';
import { StatusBar, View, Button, Alert, NativeModules } from 'react-native';
import Clipboard from '@react-native-clipboard/clipboard';
import { SafeAreaProvider } from 'react-native-safe-area-context';
import { MapScreen, TripNotificationTest } from './src/components';
import {
  useLocation,
  useFirebaseMessaging,
  useLocationTracking,
  useTripResponseHandler,
} from './src/hooks';

const { TripNotification } = NativeModules;

function App() {
  const { location, loading, requestLocationPermissions } = useLocation();
  const {
    fcmToken,
    requestNotificationPermissions,
    initializeFirebaseMessaging,
  } = useFirebaseMessaging();
  const {
    isTracking,
    isLoading: isTrackingLoading,
    location: trackingLocation,
    toggleTracking,
  } = useLocationTracking();

  // Initialize trip response handler to listen for accept/reject/timeout events
  useTripResponseHandler();

  const [showTripTest, setShowTripTest] = useState(false);

  useEffect(() => {
    const initializeApp = async () => {
      // Initialize TripNotification module to ensure broadcast receiver is registered
      if (TripNotification && TripNotification.initialize) {
        try {
          console.log('🔧 Initializing TripNotification module...');
          const result = await TripNotification.initialize();
          console.log('✅', result);
        } catch (error) {
          console.error(
            '❌ Failed to initialize TripNotification module:',
            error,
          );
        }
      } else {
        console.error(
          '❌ TripNotification module or initialize method not found!',
        );
      }

      // Request permissions and initialize services
      await requestLocationPermissions();
      await requestNotificationPermissions();
      await initializeFirebaseMessaging();
    };

    initializeApp();
  }, [
    requestLocationPermissions,
    requestNotificationPermissions,
    initializeFirebaseMessaging,
  ]);

  // Use tracking location if available, otherwise fall back to regular location
  const currentLocation = trackingLocation || location;

  if (showTripTest) {
    return (
      <SafeAreaProvider>
        <StatusBar barStyle="dark-content" backgroundColor="#ffffff" />
        <View style={{ flex: 1 }}>
          <TripNotificationTest />
          <View style={{ padding: 20 }}>
            <Button
              title="← Back to Map"
              onPress={() => setShowTripTest(false)}
            />
          </View>
        </View>
      </SafeAreaProvider>
    );
  }

  return (
    <SafeAreaProvider>
      <StatusBar barStyle="dark-content" backgroundColor="#ffffff" />
      <View style={{ flex: 1 }}>
        <MapScreen
          location={currentLocation}
          loading={loading}
          isTracking={isTracking}
          isTrackingLoading={isTrackingLoading}
          onToggleTracking={toggleTracking}
        />

        <View
          style={{ position: 'absolute', top: 70, right: 20, zIndex: 1000 }}
        >
          <Button
            title="Direct Test"
            onPress={async () => {
              try {
                console.log('🧪 Testing native module directly...');
                if (!TripNotification) {
                  Alert.alert('Error', 'TripNotification module not found');
                  return;
                }
                const result =
                  await TripNotification.showTestTripNotification();
                Alert.alert('Success', result);
              } catch (error) {
                console.error('Test failed:', error);
                Alert.alert('Error', String(error));
              }
            }}
          />
        </View>
        <View
          style={{ position: 'absolute', top: 110, right: 20, zIndex: 1000 }}
        >
          <Button
            title="📋 FCM Token"
            onPress={() => {
              if (fcmToken) {
                Clipboard.setString(fcmToken);
                Alert.alert(
                  'FCM Token Copied!',
                  `Token has been copied to clipboard.\n\nToken: ${fcmToken.substring(
                    0,
                    20,
                  )}...`,
                  [{ text: 'OK' }],
                );
              } else {
                Alert.alert(
                  'No Token',
                  'FCM token is not available yet. Please wait for initialization.',
                );
              }
            }}
          />
        </View>
      </View>
    </SafeAreaProvider>
  );
}

export default App;
