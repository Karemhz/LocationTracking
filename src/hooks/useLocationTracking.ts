import { useState, useEffect, useCallback } from 'react';
import {
  Platform,
  PermissionsAndroid,
  Alert,
  AppState,
  NativeModules,
} from 'react-native';
import AsyncStorage from '@react-native-async-storage/async-storage';
import Geolocation from '@react-native-community/geolocation';
import { LocationType } from '../types';

const TRACKING_STATE_KEY = 'location_tracking_state';
const LOCATION_DATA_KEY = 'location_data';

// Native module for location service (we'll create this)
const { LocationService } = NativeModules;

export const useLocationTracking = () => {
  const [isTracking, setIsTracking] = useState(false);
  const [isLoading, setIsLoading] = useState(false);
  const [location, setLocation] = useState<LocationType | null>(null);
  const [locationHistory, setLocationHistory] = useState<LocationType[]>([]);
  const [watchId, setWatchId] = useState<number | null>(null);

  // Load location history from storage
  const loadLocationHistory = useCallback(async () => {
    try {
      const savedHistory = await AsyncStorage.getItem(LOCATION_DATA_KEY);
      if (savedHistory) {
        console.log('Loaded location history:', JSON.parse(savedHistory));
        setLocationHistory(JSON.parse(savedHistory));
      }
    } catch (error) {
      console.error('Error loading location history:', error);
    }
  }, []);

  // Save location to history
  const saveLocationToHistory = useCallback(
    async (newLocation: LocationType) => {
      try {
        const updatedHistory = [...locationHistory, newLocation];
        setLocationHistory(updatedHistory);
        await AsyncStorage.setItem(
          LOCATION_DATA_KEY,
          JSON.stringify(updatedHistory),
        );
      } catch (error) {
        console.error('Error saving location:', error);
      }
    },
    [locationHistory],
  );

  // Update location data
  const updateLocationData = useCallback((position: any) => {
    const { latitude, longitude } = position.coords;
    const newLocation: LocationType = {
      latitude,
      longitude,
      latitudeDelta: 0.01,
      longitudeDelta: 0.01,
    };

    setLocation(newLocation);
    saveLocationToHistory(newLocation);
    console.log('Location updated:', {
      latitude,
      longitude,
      timestamp: new Date().toISOString(),
    });
  }, []);

  // Start foreground location tracking
  const startForegroundTracking = useCallback(() => {
    // Get current position
    Geolocation.getCurrentPosition(
      updateLocationData,
      error => console.error('Location error:', error),
      {
        enableHighAccuracy: true,
        timeout: 15000,
        maximumAge: 10000,
      },
    );

    // Watch position for real-time updates
    const id = Geolocation.watchPosition(
      updateLocationData,
      error => console.error('Location watch error:', error),
      {
        enableHighAccuracy: true,
        distanceFilter: 30, // Update when user moves 30 meters - matches native filtering
        interval: 30000, // Update every 60 seconds - matches native timing
        timeout: 20000, // Increase timeout for better reliability
        maximumAge: 60000, // Allow cached locations up to 1 minute old
      },
    );

    setWatchId(id);
  }, [updateLocationData]);

  // Stop foreground tracking
  const stopForegroundTracking = useCallback(() => {
    if (watchId !== null) {
      Geolocation.clearWatch(watchId);
      setWatchId(null);
    }
  }, [watchId]);

  // Start native background service
  const startBackgroundService = useCallback(async () => {
    if (Platform.OS === 'android') {
      try {
        if (LocationService) {
          await LocationService.startLocationService('1');
          console.log('Background location service started');
        } else {
          console.warn('LocationService native module not available');
        }
      } catch (error) {
        console.error('Error starting background service:', error);
      }
    }
  }, []);

  // Stop native background service
  const stopBackgroundService = useCallback(async () => {
    if (Platform.OS === 'android') {
      try {
        if (LocationService) {
          await LocationService.stopLocationService();
          console.log('Background location service stopped');
        }
      } catch (error) {
        console.error('Error stopping background service:', error);
      }
    }
  }, []);

  // Save tracking state to storage
  const saveTrackingState = useCallback(async (state: boolean) => {
    try {
      await AsyncStorage.setItem(TRACKING_STATE_KEY, String(state));
    } catch (error) {
      console.error('Error saving tracking state:', error);
    }
  }, []);

  // Load tracking state from storage and sync with native
  const loadTrackingState = useCallback(async () => {
    try {
      // First check native state (authoritative for notification stops)
      if (LocationService && LocationService.getTrackingState) {
        const nativeState = await LocationService.getTrackingState();
        if (nativeState !== undefined) {
          setIsTracking(nativeState);
          await saveTrackingState(nativeState);
          if (nativeState) {
            startForegroundTracking();
          }
          return;
        }
      }

      // Fallback to AsyncStorage if native state not available
      const savedState = await AsyncStorage.getItem(TRACKING_STATE_KEY);
      if (savedState === 'true') {
        setIsTracking(true);
        startForegroundTracking();
      }
    } catch (error) {
      console.error('Error loading tracking state:', error);
    }
  }, [startForegroundTracking, saveTrackingState]);

  // Load data on app start
  useEffect(() => {
    loadTrackingState();
    loadLocationHistory();
  }, [loadTrackingState, loadLocationHistory]);

  // Handle app state changes for background tracking
  useEffect(() => {
    const handleAppStateChange = (nextAppState: string) => {
      if (nextAppState === 'background' && isTracking) {
        console.log(
          'App going to background, ensuring background service is running',
        );
        // Don't stop foreground tracking, let both run
        // The native service will continue in background
        startBackgroundService();
      } else if (nextAppState === 'active') {
        console.log('App coming to foreground');
        // Sync state with native in case user stopped from notification
        loadTrackingState();
      }
    };

    const subscription = AppState.addEventListener(
      'change',
      handleAppStateChange,
    );
    return () => subscription?.remove();
  }, [isTracking, startBackgroundService, loadTrackingState]);

  const requestBackgroundPermissions = async () => {
    if (Platform.OS === 'android') {
      try {
        // First request foreground location permissions
        const foregroundGranted = await PermissionsAndroid.requestMultiple([
          PermissionsAndroid.PERMISSIONS.ACCESS_FINE_LOCATION,
          PermissionsAndroid.PERMISSIONS.ACCESS_COARSE_LOCATION,
        ]);

        const foregroundPermissionGranted =
          foregroundGranted[
            PermissionsAndroid.PERMISSIONS.ACCESS_FINE_LOCATION
          ] === 'granted' ||
          foregroundGranted[
            PermissionsAndroid.PERMISSIONS.ACCESS_COARSE_LOCATION
          ] === 'granted';

        if (!foregroundPermissionGranted) {
          Alert.alert(
            'Permission Required',
            'Location permission is required for tracking.',
          );
          return false;
        }

        // Then request background location permission
        const backgroundGranted = await PermissionsAndroid.request(
          PermissionsAndroid.PERMISSIONS.ACCESS_BACKGROUND_LOCATION,
          {
            title: 'Background Location Permission',
            message:
              'This app needs access to location in the background to track your location when the app is closed.',
            buttonNeutral: 'Ask Me Later',
            buttonNegative: 'Cancel',
            buttonPositive: 'OK',
          },
        );

        const backgroundPermissionGranted =
          backgroundGranted === PermissionsAndroid.RESULTS.GRANTED;

        // Check battery optimization status
        if (
          backgroundPermissionGranted &&
          LocationService &&
          LocationService.isBatteryOptimizationIgnored
        ) {
          try {
            const isIgnored =
              await LocationService.isBatteryOptimizationIgnored();
            if (!isIgnored) {
              Alert.alert(
                'Battery Optimization',
                'For reliable location tracking, please allow this app to run without battery optimization.',
                [
                  { text: 'Skip', style: 'cancel' },
                  {
                    text: 'Open Settings',
                    onPress: async () => {
                      try {
                        await LocationService.requestBatteryOptimizationExemption();
                      } catch (error) {
                        console.error(
                          'Error requesting battery optimization exemption:',
                          error,
                        );
                      }
                    },
                  },
                ],
              );
            }
          } catch (error) {
            console.error('Error checking battery optimization:', error);
          }
        }

        return backgroundPermissionGranted;
      } catch (err) {
        console.warn('Permission request error:', err);
        return false;
      }
    }
    return true; // iOS handles this differently
  };

  const toggleTracking = async () => {
    setIsLoading(true);

    if (!isTracking) {
      // Starting tracking
      const hasPermission = await requestBackgroundPermissions();
      if (!hasPermission) {
        setIsLoading(false);
        return;
      }

      setIsTracking(true);
      await saveTrackingState(true);
      startForegroundTracking();

      // Also start background service immediately to ensure continuity
      startBackgroundService();

      Alert.alert(
        'Tracking Started',
        'Location tracking is now active. Your location will be tracked even when the app is closed.',
        [{ text: 'OK' }],
      );
    } else {
      // Stopping tracking
      setIsTracking(false);
      await saveTrackingState(false);
      stopForegroundTracking();
      stopBackgroundService();

      Alert.alert('Tracking Stopped', 'Location tracking has been paused.', [
        { text: 'OK' },
      ]);
    }

    setIsLoading(false);
  };

  const clearLocationHistory = async () => {
    try {
      await AsyncStorage.removeItem(LOCATION_DATA_KEY);
      setLocationHistory([]);
    } catch (error) {
      console.error('Error clearing location history:', error);
    }
  };

  return {
    isTracking,
    isLoading,
    location,
    locationHistory,
    toggleTracking,
    clearLocationHistory,
  };
};
