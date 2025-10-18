import { useCallback, useState } from 'react';
import { Platform, PermissionsAndroid, NativeModules } from 'react-native';
import messaging, { AuthorizationStatus } from '@react-native-firebase/messaging';

const { TripNotification } = NativeModules;

export const useFirebaseMessaging = () => {
  const [fcmToken, setFcmToken] = useState<string | null>(null);

  const requestNotificationPermissions = useCallback(async () => {
    if (Platform.OS === 'android') {
      try {
        // Request notification permission for Android 13+
        await PermissionsAndroid.request(
          PermissionsAndroid.PERMISSIONS.POST_NOTIFICATIONS,
        );
      } catch (err) {
        console.warn('Notification permission request error:', err);
      }
    }
  }, []);

  const initializeFirebaseMessaging = useCallback(async () => {
    try {
      // Request Firebase messaging permission
      const authStatus = await messaging().requestPermission();
      const enabled =
        authStatus === AuthorizationStatus.AUTHORIZED ||
        authStatus === AuthorizationStatus.PROVISIONAL;

      if (enabled) {
        const token = await messaging().getToken();
        console.log('FCM Token:', token);
        setFcmToken(token);
      }

      // Handle foreground messages
      const unsubscribe = messaging().onMessage(async remoteMessage => {
        console.log('Foreground message received:', remoteMessage);
        
        // Check if this is a trip notification
        if (remoteMessage.data && remoteMessage.data.type === 'trip') {
          console.log('🚗 Trip notification detected in foreground');
          
          try {
            // Call native Android module to handle trip notification
            await TripNotification.handleTripNotification(remoteMessage.data);
            console.log('✅ Trip notification processed successfully');
          } catch (error) {
            console.error('💥 Failed to process trip notification:', error);
          }
        }
      });

      // Handle background messages
      messaging().setBackgroundMessageHandler(async remoteMessage => {
        console.log('Background message received:', remoteMessage);
        
        // Check if this is a trip notification
        if (remoteMessage.data && remoteMessage.data.type === 'trip') {
          console.log('🚗 Trip notification detected in background');
          
          try {
            // Call native Android module to handle trip notification
            await TripNotification.handleTripNotification(remoteMessage.data);
            console.log('✅ Trip notification processed successfully');
          } catch (error) {
            console.error('💥 Failed to process trip notification:', error);
          }
        }
      });

      return unsubscribe;
    } catch (error) {
      console.error('Firebase messaging initialization error:', error);
    }
  }, []);

  return {
    fcmToken,
    requestNotificationPermissions,
    initializeFirebaseMessaging,
  };
};