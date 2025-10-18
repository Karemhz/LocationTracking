import React from 'react';
import { StyleSheet, View, Text } from 'react-native';
import { useSafeAreaInsets, SafeAreaView } from 'react-native-safe-area-context';
import MapView, { Marker } from 'react-native-maps';
import { LocationType } from '../types';
import { TrackingToggle } from './TrackingToggle';

interface MapScreenProps {
  location: LocationType | null;
  loading: boolean;
  isTracking: boolean;
  isTrackingLoading: boolean;
  onToggleTracking: () => void;
}

export const MapScreen: React.FC<MapScreenProps> = ({ 
  location, 
  loading, 
  isTracking, 
  isTrackingLoading, 
  onToggleTracking 
}) => {
  const safeAreaInsets = useSafeAreaInsets();

  if (loading) {
    return (
      <View
        style={[
          styles.container,
          styles.loadingContainer,
          { paddingTop: safeAreaInsets.top },
        ]}
      >
        <Text style={styles.loadingText}>Getting your location...</Text>
      </View>
    );
  }

  if (!location) {
    return (
      <SafeAreaView
        style={[
          styles.container,
          styles.loadingContainer,
          { paddingTop: safeAreaInsets.top },
        ]}
      >
        <Text style={styles.errorText}>Unable to get location</Text>
        <Text style={styles.errorSubText}>
          Please make sure location permissions are granted
        </Text>
      </SafeAreaView>
    );
  }

  return (
    <SafeAreaView style={styles.container}>
      <View style={styles.toggleContainer}>
        <TrackingToggle
          isTracking={isTracking}
          isLoading={isTrackingLoading}
          onToggle={onToggleTracking}
        />
      </View>
      
      <MapView
        style={styles.map}
        region={location}
        showsUserLocation={true}
        showsMyLocationButton={true}
        followsUserLocation={true}
        mapType="standard"
      >
        <Marker
          coordinate={{
            latitude: location.latitude,
            longitude: location.longitude,
          }}
          title="Your Location"
          description="You are here"
          pinColor={isTracking ? '#4CAF50' : '#757575'}
        />
      </MapView>
    </SafeAreaView>
  );
};

const styles = StyleSheet.create({
  container: {
    flex: 1,
  },
  toggleContainer: {
    position: 'absolute',
    top: 60,
    left: 0,
    right: 0,
    zIndex: 1000,
    backgroundColor: 'rgba(255, 255, 255, 0.95)',
    paddingVertical: 10,
  },
  map: {
    flex: 1,
  },
  loadingContainer: {
    justifyContent: 'center',
    alignItems: 'center',
    backgroundColor: '#f5f5f5',
  },
  loadingText: {
    fontSize: 18,
    color: '#333',
    marginBottom: 10,
  },
  errorText: {
    fontSize: 18,
    color: '#d32f2f',
    marginBottom: 10,
    textAlign: 'center',
  },
  errorSubText: {
    fontSize: 14,
    color: '#666',
    textAlign: 'center',
    paddingHorizontal: 20,
  },
});