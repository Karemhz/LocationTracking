import React, { useEffect } from 'react';
import { View, Text, TouchableOpacity, StyleSheet, Alert } from 'react-native';
import { useTripNotifications } from '../hooks';

/**
 * Test component for demonstrating trip notification functionality.
 * Provides buttons to test different trip notification scenarios.
 */
export const TripNotificationTest: React.FC = () => {
  const {
    showTestTripNotification,
    cancelTripNotification,
    initializeTripMessaging,
    listenForTripResponses,
  } = useTripNotifications();

  useEffect(() => {
    // Initialize trip messaging when component mounts
    const unsubscribe = initializeTripMessaging();

    // Listen for trip responses
    const unsubscribeResponses = listenForTripResponses((response) => {
      console.log('📻 Trip response received:', response);
      Alert.alert(
        'Trip Response',
        `Trip ${response.trip_id} was ${response.response}`,
        [{ text: 'OK' }]
      );
    });

    return () => {
      unsubscribe?.();
      unsubscribeResponses();
    };
  }, [initializeTripMessaging, listenForTripResponses]);

  const handleTestNotification = async () => {
    try {
      await showTestTripNotification();
      Alert.alert(
        'Test Notification',
        'Test trip notification has been triggered! Check your notifications.',
        [{ text: 'OK' }]
      );
    } catch (error) {
      Alert.alert(
        'Error',
        `Failed to create test notification: ${error}`,
        [{ text: 'OK' }]
      );
    }
  };

  const handleCancelNotification = async () => {
    try {
      await cancelTripNotification('TEST_TRIP_ID');
      Alert.alert(
        'Notification Cancelled',
        'Test trip notification has been cancelled.',
        [{ text: 'OK' }]
      );
    } catch (error) {
      Alert.alert(
        'Error',
        `Failed to cancel notification: ${error}`,
        [{ text: 'OK' }]
      );
    }
  };

  return (
    <View style={styles.container}>
      <Text style={styles.title}>🚗 Trip Notification Test</Text>
      
      <Text style={styles.description}>
        Test the trip notification system with the buttons below.
        The test notification will show a full-screen activity and notification.
      </Text>

      <TouchableOpacity style={styles.button} onPress={handleTestNotification}>
        <Text style={styles.buttonText}>🧪 Show Test Trip Notification</Text>
      </TouchableOpacity>

      <TouchableOpacity 
        style={[styles.button, styles.cancelButton]} 
        onPress={handleCancelNotification}
      >
        <Text style={styles.buttonText}>🚫 Cancel Notifications</Text>
      </TouchableOpacity>

      <View style={styles.infoContainer}>
        <Text style={styles.infoTitle}>📋 Features Tested:</Text>
        <Text style={styles.infoText}>• Full-screen activity (works when screen is off)</Text>
        <Text style={styles.infoText}>• Notification with Accept/Reject buttons</Text>
        <Text style={styles.infoText}>• Sound and vibration alerts</Text>
        <Text style={styles.infoText}>• 30-second timeout with auto-reject</Text>
        <Text style={styles.infoText}>• Screen wake and lock screen bypass</Text>
      </View>
    </View>
  );
};

const styles = StyleSheet.create({
  container: {
    flex: 1,
    padding: 20,
    backgroundColor: '#f5f5f5',
  },
  title: {
    fontSize: 24,
    fontWeight: 'bold',
    textAlign: 'center',
    marginBottom: 10,
    color: '#333',
  },
  description: {
    fontSize: 16,
    textAlign: 'center',
    marginBottom: 30,
    color: '#666',
    lineHeight: 22,
  },
  button: {
    backgroundColor: '#4CAF50',
    padding: 15,
    borderRadius: 10,
    marginBottom: 15,
    elevation: 3,
    shadowColor: '#000',
    shadowOffset: { width: 0, height: 2 },
    shadowOpacity: 0.25,
    shadowRadius: 3.84,
  },
  cancelButton: {
    backgroundColor: '#f44336',
  },
  buttonText: {
    color: 'white',
    fontSize: 16,
    fontWeight: 'bold',
    textAlign: 'center',
  },
  infoContainer: {
    marginTop: 30,
    padding: 20,
    backgroundColor: 'white',
    borderRadius: 10,
    elevation: 2,
    shadowColor: '#000',
    shadowOffset: { width: 0, height: 1 },
    shadowOpacity: 0.22,
    shadowRadius: 2.22,
  },
  infoTitle: {
    fontSize: 18,
    fontWeight: 'bold',
    marginBottom: 10,
    color: '#333',
  },
  infoText: {
    fontSize: 14,
    marginBottom: 5,
    color: '#666',
  },
});