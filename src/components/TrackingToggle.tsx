import React from 'react';
import {
  View,
  Text,
  TouchableOpacity,
  StyleSheet,
  ActivityIndicator,
} from 'react-native';

interface TrackingToggleProps {
  isTracking: boolean;
  isLoading: boolean;
  onToggle: () => void;
}

export const TrackingToggle: React.FC<TrackingToggleProps> = ({
  isTracking,
  isLoading,
  onToggle,
}) => {
  return (
    <View style={styles.container}>
      <TouchableOpacity
        style={[
          styles.toggleButton,
          isTracking ? styles.onlineButton : styles.offlineButton,
        ]}
        onPress={onToggle}
        disabled={isLoading}
      >
        {isLoading ? (
          <ActivityIndicator color="#ffffff" size="small" />
        ) : (
          <>
            <View
              style={[
                styles.indicator,
                isTracking ? styles.onlineIndicator : styles.offlineIndicator,
              ]}
            />
            <Text style={styles.buttonText}>
              {isTracking ? 'ONLINE' : 'OFFLINE'}
            </Text>
          </>
        )}
      </TouchableOpacity>
      
      <Text style={styles.statusText}>
        {isTracking
          ? 'Location tracking is active'
          : 'Location tracking is paused'}
      </Text>
    </View>
  );
};

const styles = StyleSheet.create({
  container: {
    alignItems: 'center',
    paddingVertical: 20,
  },
  toggleButton: {
    flexDirection: 'row',
    alignItems: 'center',
    paddingHorizontal: 20,
    paddingVertical: 12,
    borderRadius: 25,
    minWidth: 120,
    justifyContent: 'center',
    elevation: 3,
    shadowColor: '#000',
    shadowOffset: {
      width: 0,
      height: 2,
    },
    shadowOpacity: 0.25,
    shadowRadius: 3.84,
  },
  onlineButton: {
    backgroundColor: '#4CAF50',
  },
  offlineButton: {
    backgroundColor: '#757575',
  },
  indicator: {
    width: 8,
    height: 8,
    borderRadius: 4,
    marginRight: 8,
  },
  onlineIndicator: {
    backgroundColor: '#ffffff',
  },
  offlineIndicator: {
    backgroundColor: '#ffffff',
  },
  buttonText: {
    color: '#ffffff',
    fontSize: 16,
    fontWeight: 'bold',
  },
  statusText: {
    marginTop: 10,
    fontSize: 14,
    color: '#666',
    textAlign: 'center',
  },
});