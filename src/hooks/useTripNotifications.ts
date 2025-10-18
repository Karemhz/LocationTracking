import { useCallback, useEffect } from 'react';
import { NativeModules, DeviceEventEmitter } from 'react-native';
import messaging from '@react-native-firebase/messaging';

const { TripNotification } = NativeModules;

export interface TripData {
  trip_id: string;
  pickup_location: string;
  destination_location: string;
  passenger_name?: string;
  trip_distance?: string;
  estimated_duration?: string;
  trip_fare?: string;
}

export const useTripNotifications = () => {
  /**
   * Handles incoming trip notifications from Firebase messaging.
   * Processes the message data and triggers native Android trip notification flow.
   */
  const handleTripNotification = useCallback(async (tripData: TripData) => {
    try {
      console.log('🚗 Processing trip notification:', tripData);
      
      // Validate required fields
      if (!tripData.trip_id || !tripData.pickup_location || !tripData.destination_location) {
        throw new Error('Missing required trip data fields');
      }
      
      // Send to native Android module
      const result = await TripNotification.handleTripNotification(tripData);
      console.log('✅ Trip notification processed:', result);
      
      return result;
    } catch (error) {
      console.error('💥 Error handling trip notification:', error);
      throw error;
    }
  }, []);

  /**
   * Creates a test trip notification for development/testing purposes.
   */
  const showTestTripNotification = useCallback(async () => {
    try {
      console.log('🧪 Creating test trip notification');
      const result = await TripNotification.showTestTripNotification();
      console.log('✅ Test notification created:', result);
      return result;
    } catch (error) {
      console.error('💥 Error creating test notification:', error);
      throw error;
    }
  }, []);

  /**
   * Cancels an active trip notification.
   */
  const cancelTripNotification = useCallback(async (tripId: string) => {
    try {
      console.log('🚫 Cancelling trip notification:', tripId);
      const result = await TripNotification.cancelTripNotification(tripId);
      console.log('✅ Trip notification cancelled:', result);
      return result;
    } catch (error) {
      console.error('💥 Error cancelling notification:', error);
      throw error;
    }
  }, []);

  /**
   * Sets up Firebase messaging to handle trip notifications.
   */
  const initializeTripMessaging = useCallback(() => {
    console.log('📨 Initializing trip notification messaging');

    // Handle foreground messages
    const unsubscribeForeground = messaging().onMessage(async (remoteMessage) => {
      console.log('📱 Foreground message received:', remoteMessage);
      
      // Check if this is a trip notification
      const messageData = remoteMessage.data;
      if (messageData && messageData.type === 'trip') {
        console.log('🚗 Trip notification detected in foreground');
        
        // Extract trip data
        const tripData: TripData = {
          trip_id: messageData.trip_id || '',
          pickup_location: messageData.pickup_location || '',
          destination_location: messageData.destination_location || '',
          passenger_name: messageData.passenger_name,
          trip_distance: messageData.trip_distance,
          estimated_duration: messageData.estimated_duration,
          trip_fare: messageData.trip_fare,
        };
        
        // Handle the trip notification
        await handleTripNotification(tripData);
      }
    });

    // Handle background/quit state messages
    messaging().setBackgroundMessageHandler(async (remoteMessage) => {
      console.log('📱 Background message received:', remoteMessage);
      
      // Check if this is a trip notification
      const messageData = remoteMessage.data;
      if (messageData && messageData.type === 'trip') {
        console.log('🚗 Trip notification detected in background');
        
        // Extract trip data
        const tripData: TripData = {
          trip_id: messageData.trip_id || '',
          pickup_location: messageData.pickup_location || '',
          destination_location: messageData.destination_location || '',
          passenger_name: messageData.passenger_name,
          trip_distance: messageData.trip_distance,
          estimated_duration: messageData.estimated_duration,
          trip_fare: messageData.trip_fare,
        };
        
        // Handle the trip notification
        await handleTripNotification(tripData);
      }
    });

    // Handle notification opened app from quit state
    messaging()
      .getInitialNotification()
      .then((remoteMessage) => {
        if (remoteMessage) {
          console.log('📱 App opened from notification:', remoteMessage);
          
          const messageData = remoteMessage.data;
          if (messageData && messageData.type === 'trip') {
            console.log('🚗 App opened from trip notification');
            // Handle initial notification if needed
          }
        }
      });

    return () => {
      unsubscribeForeground();
    };
  }, [handleTripNotification]);

  /**
   * Listen for trip response events from native Android
   */
  const listenForTripResponses = useCallback((callback: (response: any) => void) => {
    const subscription = DeviceEventEmitter.addListener('TripResponse', callback);
    
    console.log('👂 Listening for trip response events');
    
    return () => {
      subscription.remove();
    };
  }, []);

  return {
    handleTripNotification,
    showTestTripNotification,
    cancelTripNotification,
    initializeTripMessaging,
    listenForTripResponses,
  };
};