import { useState, useCallback } from 'react';
import { Platform, PermissionsAndroid, Alert } from 'react-native';
import Geolocation from '@react-native-community/geolocation';
import { LocationType } from '../types';

export const useLocation = () => {
  const [location, setLocation] = useState<LocationType | null>(null);
  const [loading, setLoading] = useState(true);

  const getCurrentLocation = useCallback(() => {
    Geolocation.getCurrentPosition(
      position => {
        const { latitude, longitude } = position.coords;
        setLocation({
          latitude,
          longitude,
          latitudeDelta: 0.01,
          longitudeDelta: 0.01,
        });
        setLoading(false);
      },
      error => {
        console.error('Location error:', error);
        Alert.alert('Location Error', 'Unable to get your current location.');
        setLoading(false);
      },
      {
        enableHighAccuracy: true,
        // timeout: 15000,
        maximumAge: 10000,
      },
    );

    // Watch position for real-time updates
    const watchId = Geolocation.watchPosition(
      position => {
        const { latitude, longitude } = position.coords;
        setLocation({
          latitude,
          longitude,
          latitudeDelta: 0.01,
          longitudeDelta: 0.01,
        });
      },
      error => {
        console.error('Location watch error:', error);
      },
      {
        enableHighAccuracy: true,
        distanceFilter: 10, // Update when user moves 10 meters
      },
    );

    return () => Geolocation.clearWatch(watchId);
  }, []);

  const requestLocationPermissions = useCallback(async () => {
    if (Platform.OS === 'android') {
      try {
        // Request location permissions
        const locationGranted = await PermissionsAndroid.requestMultiple([
          PermissionsAndroid.PERMISSIONS.ACCESS_FINE_LOCATION,
          PermissionsAndroid.PERMISSIONS.ACCESS_COARSE_LOCATION,
        ]);

        const locationPermissionGranted =
          locationGranted[
            PermissionsAndroid.PERMISSIONS.ACCESS_FINE_LOCATION
          ] === 'granted' ||
          locationGranted[
            PermissionsAndroid.PERMISSIONS.ACCESS_COARSE_LOCATION
          ] === 'granted';

        if (locationPermissionGranted) {
          getCurrentLocation();
        } else {
          Alert.alert(
            'Permission Denied',
            'Location permission is required to show your position on the map.',
          );
          setLoading(false);
        }
      } catch (err) {
        console.warn('Permission request error:', err);
        setLoading(false);
      }
    } else {
      getCurrentLocation();
    }
  }, [getCurrentLocation]);

  return {
    location,
    loading,
    requestLocationPermissions,
  };
};
