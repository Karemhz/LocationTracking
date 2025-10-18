/**
 * Service for handling trip responses and updating Firestore
 * Bridges native Android trip responses with Firebase Firestore updates
 */

import { NativeModules, NativeEventEmitter, Platform } from 'react-native';
import Geolocation from '@react-native-community/geolocation';
import { tripFirebaseService } from './TripFirebaseService';

const { TripNotification } = NativeModules;

export type TripResponseType = 'accept' | 'reject' | 'timeout';

export interface TripResponse {
  tripId: string;
  response: TripResponseType;
  timestamp: number;
}

class TripResponseService {
  private eventEmitter: NativeEventEmitter | null = null;

  constructor() {
    if (Platform.OS === 'android' && TripNotification) {
      this.eventEmitter = new NativeEventEmitter(TripNotification);
      this.setupEventListeners();
    }
  }

  /**
   * Sets up event listeners for trip responses from native Android
   */
  private setupEventListeners() {
    if (!this.eventEmitter) return;

    // Listen for trip accept events
    this.eventEmitter.addListener('onTripAccept', this.handleTripAccept.bind(this));

    // Listen for trip reject events
    this.eventEmitter.addListener('onTripReject', this.handleTripReject.bind(this));

    // Listen for trip timeout events
    this.eventEmitter.addListener('onTripTimeout', this.handleTripTimeout.bind(this));

    console.log('✅ Trip response event listeners registered');
  }

  /**
   * Handles trip acceptance - updates Firestore with status and driver location
   */
  private async handleTripAccept(data: { tripId: string; timestamp: number }) {
    console.log(`✅ Trip accepted: ${data.tripId}`);

    try {
      // Get current driver location
      const location = await this.getCurrentLocation();

      if (location) {
        // Update Firestore with accepted status and driver location
        await tripFirebaseService.updateTripStatus(data.tripId, 'accepted', {
          latitude: location.latitude,
          longitude: location.longitude,
        });

        console.log(`🔥 Trip ${data.tripId} marked as accepted in Firestore with driver location`);
      } else {
        // Update without location if location unavailable
        console.warn('⚠️ Could not get driver location, updating without location');
        await tripFirebaseService.updateTripStatus(data.tripId, 'accepted');
      }
    } catch (error) {
      console.error(`💥 Failed to handle trip acceptance for ${data.tripId}:`, error);
    }
  }

  /**
   * Handles trip rejection - updates Firestore with rejected status
   */
  private async handleTripReject(data: { tripId: string; timestamp: number }) {
    console.log(`❌ Trip rejected: ${data.tripId}`);

    try {
      await tripFirebaseService.updateTripStatus(data.tripId, 'rejected');
      console.log(`🔥 Trip ${data.tripId} marked as rejected in Firestore`);
    } catch (error) {
      console.error(`💥 Failed to handle trip rejection for ${data.tripId}:`, error);
    }
  }

  /**
   * Handles trip timeout - updates Firestore with timeout status
   */
  private async handleTripTimeout(data: { tripId: string; timestamp: number }) {
    console.log(`⏰ Trip timed out: ${data.tripId}`);

    try {
      await tripFirebaseService.updateTripStatus(data.tripId, 'timeout');
      console.log(`🔥 Trip ${data.tripId} marked as timed out in Firestore`);
    } catch (error) {
      console.error(`💥 Failed to handle trip timeout for ${data.tripId}:`, error);
    }
  }

  /**
   * Gets the current driver location using Geolocation API
   * @returns Promise with location coordinates or null if unavailable
   */
  private getCurrentLocation(): Promise<{ latitude: number; longitude: number } | null> {
    return new Promise((resolve) => {
      Geolocation.getCurrentPosition(
        (position) => {
          resolve({
            latitude: position.coords.latitude,
            longitude: position.coords.longitude,
          });
        },
        (error) => {
          console.error('💥 Failed to get current location:', error);
          resolve(null);
        },
        {
          enableHighAccuracy: true,
          timeout: 5000,
          maximumAge: 10000,
        }
      );
    });
  }

  /**
   * Manually updates trip status (for testing or manual calls)
   */
  async updateTripStatus(
    tripId: string,
    status: 'accepted' | 'rejected' | 'timeout',
    includeLocation: boolean = true
  ): Promise<void> {
    try {
      let location = null;

      if (includeLocation && status === 'accepted') {
        location = await this.getCurrentLocation();
      }

      await tripFirebaseService.updateTripStatus(
        tripId,
        status,
        location ? { latitude: location.latitude, longitude: location.longitude } : undefined
      );

      console.log(`✅ Trip ${tripId} status updated to ${status}`);
    } catch (error) {
      console.error(`💥 Failed to update trip status:`, error);
      throw error;
    }
  }

  /**
   * Cleanup event listeners
   */
  destroy() {
    if (this.eventEmitter) {
      this.eventEmitter.removeAllListeners('onTripAccept');
      this.eventEmitter.removeAllListeners('onTripReject');
      this.eventEmitter.removeAllListeners('onTripTimeout');
      console.log('🧹 Trip response event listeners cleaned up');
    }
  }
}

// Export singleton instance
export const tripResponseService = new TripResponseService();

export default tripResponseService;
