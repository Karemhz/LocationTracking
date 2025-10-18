/**
 * React hook for handling trip responses and Firestore updates
 * Automatically listens to trip response events and updates Firestore
 */

import { useEffect } from 'react';
import { NativeModules, NativeEventEmitter, Platform } from 'react-native';
import Geolocation from '@react-native-community/geolocation';
import { tripFirebaseService } from '../services/TripFirebaseService';

const { TripNotification } = NativeModules;

export const useTripResponseHandler = () => {
  useEffect(() => {
    console.log('🔥 useTripResponseHandler: Initializing...', {
      platform: Platform.OS,
      moduleAvailable: !!TripNotification,
    });

    if (Platform.OS !== 'android' || !TripNotification) {
      console.log('⚠️ TripNotification module not available or not on Android');
      return;
    }

    const eventEmitter = new NativeEventEmitter(TripNotification);
    console.log('📡 EventEmitter created for TripNotification');

    // Listen for trip accept events
    const acceptSubscription = eventEmitter.addListener('onTripAccept', async (data: { tripId: string; timestamp: number }) => {
      console.log(`✅ Trip accepted event received: ${data.tripId}`);

      try {
        // Get current driver location
        Geolocation.getCurrentPosition(
          async (position) => {
            const { latitude, longitude } = position.coords;

            // Update Firestore with accepted status and driver location
            await tripFirebaseService.updateTripStatus(data.tripId, 'accepted', {
              latitude,
              longitude,
            });

            console.log(`🔥 Trip ${data.tripId} marked as accepted in Firestore with location: ${latitude}, ${longitude}`);
          },
          async (error) => {
            console.error('💥 Failed to get driver location:', error);

            // Update Firestore without location if location unavailable
            await tripFirebaseService.updateTripStatus(data.tripId, 'accepted');
            console.log(`🔥 Trip ${data.tripId} marked as accepted in Firestore (no location)`);
          },
          {
            enableHighAccuracy: true,
            timeout: 5000,
            maximumAge: 10000,
          }
        );
      } catch (error) {
        console.error(`💥 Failed to handle trip acceptance for ${data.tripId}:`, error);
      }
    });

    // Listen for trip reject events
    const rejectSubscription = eventEmitter.addListener('onTripReject', async (data: { tripId: string; timestamp: number }) => {
      console.log(`❌ Trip rejected event received: ${data.tripId}`);

      try {
        await tripFirebaseService.updateTripStatus(data.tripId, 'rejected');
        console.log(`🔥 Trip ${data.tripId} marked as rejected in Firestore`);
      } catch (error) {
        console.error(`💥 Failed to handle trip rejection for ${data.tripId}:`, error);
      }
    });

    // Listen for trip timeout events
    console.log('📝 Registering onTripTimeout listener...');
    const timeoutSubscription = eventEmitter.addListener('onTripTimeout', async (data: { tripId: string; timestamp: number }) => {
      console.log(`⏰ Trip timeout event received: ${data.tripId}`, data);
      console.log('🔥 Attempting to update Firestore with timeout status...');

      try {
        await tripFirebaseService.updateTripStatus(data.tripId, 'timeout');
        console.log(`✅ SUCCESS: Trip ${data.tripId} marked as timed out in Firestore`);
      } catch (error) {
        console.error(`💥 FAILED to handle trip timeout for ${data.tripId}:`, error);
        console.error('Error details:', JSON.stringify(error, null, 2));
      }
    });

    console.log('✅ Trip response event listeners registered:', {
      accept: !!acceptSubscription,
      reject: !!rejectSubscription,
      timeout: !!timeoutSubscription,
    });

    // Cleanup function to remove event listeners
    return () => {
      acceptSubscription.remove();
      rejectSubscription.remove();
      timeoutSubscription.remove();
      console.log('🧹 Trip response event listeners cleaned up');
    };
  }, []);
};

export default useTripResponseHandler;
