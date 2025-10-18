import { useCallback, useEffect, useState } from 'react';
import { NativeModules, Platform, Alert } from 'react-native';

const { TripNotification } = NativeModules;

interface PermissionStatus {
  hasPermission: boolean;
  androidVersion: number;
  permissionRequired: boolean;
  isLoading: boolean;
  error: string | null;
}

/**
 * Hook for managing USE_FULL_SCREEN_INTENT permission on Android 14+.
 * Handles permission checking and requesting for trip notifications.
 */
export const useFullScreenIntentPermission = () => {
  const [status, setStatus] = useState<PermissionStatus>({
    hasPermission: false,
    androidVersion: 0,
    permissionRequired: false,
    isLoading: true,
    error: null,
  });

  const checkPermission = useCallback(async () => {
    if (Platform.OS !== 'android') {
      setStatus({
        hasPermission: true,
        androidVersion: 0,
        permissionRequired: false,
        isLoading: false,
        error: null,
      });
      return;
    }

    try {
      setStatus(prev => ({ ...prev, isLoading: true, error: null }));
      
      const result = await TripNotification.checkFullScreenIntentPermission();
      
      setStatus({
        hasPermission: result.hasPermission,
        androidVersion: result.androidVersion,
        permissionRequired: result.permissionRequired,
        isLoading: false,
        error: null,
      });

      console.log('📱 Full-screen intent permission status:', result);
      
    } catch (error) {
      console.error('💥 Failed to check full-screen intent permission:', error);
      setStatus(prev => ({
        ...prev,
        isLoading: false,
        error: error instanceof Error ? error.message : 'Unknown error',
      }));
    }
  }, []);

  const requestPermission = useCallback(async () => {
    if (Platform.OS !== 'android') {
      return true;
    }

    try {
      await TripNotification.requestFullScreenIntentPermission();
      
      // Show user guidance
      Alert.alert(
        'Permission Required',
        'To receive trip notifications when your screen is off, please enable "Full screen intent" permission for this app in the settings that just opened.',
        [
          { text: 'OK', onPress: () => checkPermission() }
        ]
      );
      
      return true;
    } catch (error) {
      console.error('💥 Failed to request full-screen intent permission:', error);
      
      Alert.alert(
        'Permission Error',
        'Failed to open permission settings. Please manually enable "Full screen intent" permission in your device settings.',
        [{ text: 'OK' }]
      );
      
      return false;
    }
  }, [checkPermission]);

  const ensurePermission = useCallback(async (): Promise<boolean> => {
    if (Platform.OS !== 'android') {
      return true;
    }

    await checkPermission();
    
    // Wait for status to update
    return new Promise((resolve) => {
      setTimeout(() => {
        if (status.hasPermission || !status.permissionRequired) {
          resolve(true);
        } else {
          Alert.alert(
            'Permission Required',
            'Trip notifications require "Full screen intent" permission to work when your screen is off. Would you like to enable this now?',
            [
              { text: 'Cancel', onPress: () => resolve(false) },
              { 
                text: 'Enable', 
                onPress: async () => {
                  const success = await requestPermission();
                  resolve(success);
                }
              }
            ]
          );
        }
      }, 100);
    });
  }, [status.hasPermission, status.permissionRequired, checkPermission, requestPermission]);

  useEffect(() => {
    checkPermission();
  }, [checkPermission]);

  return {
    status,
    checkPermission,
    requestPermission,
    ensurePermission,
    isPermissionRequired: status.permissionRequired,
    hasPermission: status.hasPermission,
  };
};