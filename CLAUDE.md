# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Project Overview

This is a React Native 0.81.4 application called "tracklocation" with TypeScript support. The app features real-time location tracking and displays the user's location on a map using React Native Maps. It also includes Firebase Cloud Messaging for push notifications.

## Development Commands

### Core Development
- `npm start` or `yarn start` - Start Metro bundler
- `npm run android` or `yarn android` - Build and run Android app
- `npm run ios` or `yarn ios` - Build and run iOS app

### Code Quality
- `npm run lint` or `yarn lint` - Run ESLint
- `npm test` or `yarn test` - Run Jest tests

### iOS-Specific Setup
For iOS development, you need to install CocoaPods dependencies:
```bash
# First time setup
bundle install
bundle exec pod install

# After updating native dependencies
bundle exec pod install
```

## Project Structure

- **App.tsx** - Main application component (clean and minimal)
- **src/components/** - Reusable UI components
  - **MapScreen.tsx** - Map component with location display
  - **index.ts** - Component exports
- **src/hooks/** - Custom React hooks
  - **useLocation.ts** - Location tracking and permissions
  - **useFirebaseMessaging.ts** - Firebase messaging functionality
  - **index.ts** - Hook exports
- **src/types/** - TypeScript type definitions
  - **index.ts** - Shared types (LocationType, etc.)
- **index.js** - Entry point that registers the App component
- **__tests__/** - Jest test files
- **android/** - Android-specific native code and configuration
- **ios/** - iOS-specific native code and configuration
- **node_modules/** - NPM dependencies

## Technology Stack

- **React Native**: 0.81.4
- **React**: 19.1.0
- **TypeScript**: ^5.8.3
- **Maps**: React Native Maps ^1.26.11
- **Location Services**: @react-native-community/geolocation ^3.4.0
- **Firebase**: React Native Firebase ^23.4.0 (App & Messaging)
- **Testing**: Jest with React Test Renderer
- **Linting**: ESLint with @react-native configuration
- **Bundler**: Metro
- **iOS Dependencies**: CocoaPods (managed via Ruby Bundler)

## Configuration Files

- **.eslintrc.js** - ESLint configuration extending @react-native
- **tsconfig.json** - TypeScript configuration extending @react-native/typescript-config
- **babel.config.js** - Babel configuration using @react-native/babel-preset
- **metro.config.js** - Metro bundler configuration
- **jest.config.js** - Jest testing configuration with react-native preset
- **Gemfile** - Ruby dependencies for CocoaPods management

## Architecture Notes

The app follows a clean, modular architecture with separation of concerns:

### Components
- **MapScreen**: Handles map display, loading states, and error handling
- **App**: Minimal main component that orchestrates hooks and providers

### Custom Hooks
- **useLocation**: Manages location permissions, tracking, and state
- **useFirebaseMessaging**: Handles Firebase setup and notification permissions

### Features
- **MapView**: Full-screen map using React Native Maps with Google Maps
- **Location Tracking**: Real-time user location updates using Geolocation API
- **Permission Handling**: Automatic request for location and notification permissions
- **Firebase Integration**: Cloud messaging for push notifications
- **TypeScript**: Full type safety with organized type definitions
- **Clean Architecture**: Separation of business logic into custom hooks

## Key Features

- **Online/Offline Toggle**: Switch to enable/disable location tracking
- **Real-time location tracking** with 10-meter update threshold
- **Background location tracking** using native Android foreground service
- **Persistent tracking state** - maintains tracking even after app restart
- **Interactive map** with user location marker
- **Location history** saved to device storage
- **Firebase Cloud Messaging** integration
- **Automatic permission requests** for location and notifications
- **Loading states and error handling** for location services

## Important Configuration

- **Google Maps API Key**: Must be set in `android/app/src/main/AndroidManifest.xml`
- **Firebase Configuration**: `google-services.json` must be present in `android/app/`
- **Location Permissions**: Configured in AndroidManifest.xml for fine, coarse, and background location
- **Notification Permissions**: Configured for Android 13+ POST_NOTIFICATIONS
- **Foreground Service**: Native Android service for background location tracking
- **Native Modules**: LocationService module for React Native integration

## Native Android Implementation

The app includes a custom native Android implementation for background location tracking:

### Native Components
- **LocationService.java**: Foreground service for background location tracking
- **LocationServiceModule.java**: React Native bridge module  
- **LocationServicePackage.java**: Package registration for the native module
- **BootReceiver.java**: Handles device boot and package replacement events
- **LocationServiceRestart.java**: BroadcastReceiver for automatic service restarts
- **ServiceWatchdog.java**: Monitors service state and ensures restart reliability

### Service Features
- **Persistent Foreground Service**: Runs with ongoing notification
- **Interactive Notification**: "Stop Tracking" button in notification for easy control
- **Location Tracking**: Updates every 30 seconds with 10-meter minimum distance
- **Dual Provider Support**: Uses both GPS and Network providers for accuracy
- **Automatic Restart**: Service restarts if killed by the system (START_STICKY)
- **Boot Persistence**: Automatically restarts after device reboot or app clearing
- **State Persistence**: Saves tracking state to SharedPreferences
- **Broadcast Updates**: Sends location updates to React Native app
- **Restart Receiver**: BroadcastReceiver to handle service restarts
- **App Independence**: Continues running even when app is completely closed
- **State Synchronization**: React Native app syncs with native state on foreground

### Troubleshooting Background Service

If the location service stops when closing the app:

1. **Check Battery Optimization**: Disable battery optimization for the app
2. **Verify Permissions**: Ensure background location permission is granted
3. **Check Logs**: Use `adb logcat | grep LocationService` to debug
4. **Service State**: The service saves its state to SharedPreferences for persistence

## Development Environment Requirements

- Node.js >= 20
- Ruby >= 2.6.10 (for iOS CocoaPods)
- Android Studio and Android SDK (for Android development)
- Xcode (for iOS development on macOS)