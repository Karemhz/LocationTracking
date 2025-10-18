/**
 * Firebase Firestore service for trip management
 * Handles updating trip status and driver location in Firestore
 */

import firestore from '@react-native-firebase/firestore';

export interface TripUpdateData {
  tripId: string;
  status: 'accepted' | 'rejected' | 'timeout';
  driver_lat?: number;
  driver_long?: number;
  timestamp?: number;
}

export interface LocationData {
  latitude: number;
  longitude: number;
}

class TripFirebaseService {
  private readonly COLLECTION_NAME = 'trips';

  /**
   * Updates trip status and driver location in Firestore when trip is accepted
   * @param tripId The unique identifier for the trip
   * @param status The new status ('accepted', 'rejected', or 'timeout')
   * @param location Optional driver location (required for 'accepted' status)
   */
  async updateTripStatus(
    tripId: string,
    status: 'accepted' | 'rejected' | 'timeout',
    location?: LocationData
  ): Promise<void> {
    try {
      console.log(`🔥 [TripFirebaseService] Starting update...`);
      console.log(`   Collection: "${this.COLLECTION_NAME}"`);
      console.log(`   Document ID: "${tripId}"`);
      console.log(`   Status: "${status}"`);
      console.log(`   Location provided: ${!!location}`);

      const updateData: any = {
        status: status,
        updated_at: firestore.FieldValue.serverTimestamp(),
      };

      // Add driver location if provided (typically for 'accepted' status)
      if (location) {
        updateData.driver_lat = location.latitude;
        updateData.driver_long = location.longitude;
        console.log(`📍 Including driver location: ${location.latitude}, ${location.longitude}`);
      }

      // Add status-specific fields
      if (status === 'accepted') {
        updateData.accepted_at = firestore.FieldValue.serverTimestamp();
        console.log('✅ Added accepted_at timestamp');
      } else if (status === 'rejected') {
        updateData.rejected_at = firestore.FieldValue.serverTimestamp();
        console.log('✅ Added rejected_at timestamp');
      } else if (status === 'timeout') {
        updateData.timeout_at = firestore.FieldValue.serverTimestamp();
        console.log('✅ Added timeout_at timestamp');
      }

      console.log('📊 Final update data:', JSON.stringify(updateData, null, 2));

      // Use set() with merge instead of update() - this creates document if it doesn't exist
      console.log(`📤 Sending update to Firestore using set() with merge...`);
      await firestore()
        .collection(this.COLLECTION_NAME)
        .doc(tripId)
        .set(updateData, { merge: true });

      console.log(`✅✅✅ SUCCESS: Trip ${tripId} updated successfully in Firestore with status "${status}"`);
    } catch (error: any) {
      console.error(`💥💥💥 FAILED to update trip ${tripId} in Firestore:`);
      console.error(`   Error code: ${error?.code}`);
      console.error(`   Error message: ${error?.message}`);
      console.error(`   Full error:`, error);
      throw error;
    }
  }

  /**
   * Updates only the driver's location for an ongoing trip
   * @param tripId The unique identifier for the trip
   * @param location The driver's current location
   */
  async updateDriverLocation(tripId: string, location: LocationData): Promise<void> {
    try {
      console.log(`📍 Updating driver location for trip ${tripId}`);

      await firestore()
        .collection(this.COLLECTION_NAME)
        .doc(tripId)
        .set({
          driver_lat: location.latitude,
          driver_long: location.longitude,
          location_updated_at: firestore.FieldValue.serverTimestamp(),
        }, { merge: true });

      console.log(`✅ Driver location updated for trip ${tripId}`);
    } catch (error) {
      console.error(`💥 Failed to update driver location for trip ${tripId}:`, error);
      throw error;
    }
  }

  /**
   * Gets the current trip data from Firestore
   * @param tripId The unique identifier for the trip
   * @returns The trip data or null if not found
   */
  async getTrip(tripId: string): Promise<any | null> {
    try {
      const tripDoc = await firestore()
        .collection(this.COLLECTION_NAME)
        .doc(tripId)
        .get();

      if (tripDoc.exists) {
        return { id: tripDoc.id, ...tripDoc.data() };
      }

      console.warn(`⚠️ Trip ${tripId} not found in Firestore`);
      return null;
    } catch (error) {
      console.error(`💥 Failed to get trip ${tripId} from Firestore:`, error);
      throw error;
    }
  }

  /**
   * Listens to real-time updates for a specific trip
   * @param tripId The unique identifier for the trip
   * @param onUpdate Callback function called when trip data changes
   * @returns Unsubscribe function to stop listening
   */
  subscribeToTrip(tripId: string, onUpdate: (trip: any) => void): () => void {
    console.log(`👂 Subscribing to real-time updates for trip ${tripId}`);

    const unsubscribe = firestore()
      .collection(this.COLLECTION_NAME)
      .doc(tripId)
      .onSnapshot(
        (documentSnapshot) => {
          if (documentSnapshot.exists) {
            const tripData = { id: documentSnapshot.id, ...documentSnapshot.data() };
            onUpdate(tripData);
          }
        },
        (error) => {
          console.error(`💥 Error listening to trip ${tripId}:`, error);
        }
      );

    return unsubscribe;
  }
}

// Export singleton instance
export const tripFirebaseService = new TripFirebaseService();

export default tripFirebaseService;
