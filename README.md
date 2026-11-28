# Attendance & Work Log (Android, iOS & PWA)

Attendance tracker, GPS check-in/check-out, leave balance manager, and daily work log built with React, Vite, Supabase, and Capacitor for native Android and iOS apps.

## Native Mobile Features
- **Capacitor Native Projects**: Ready-to-build native projects in `android/` (Android Studio / Gradle) and `ios/` (Xcode / Swift Package Manager).
- **Native GPS Check-In**: Uses `@capacitor/geolocation` with native iOS and Android location permissions (`NSLocationWhenInUseUsageDescription`, `ACCESS_FINE_LOCATION`).
- **Native Haptics**: Uses `@capacitor/haptics` (iOS Taptic Engine & Android haptics) with Web Vibration fallback.
- **Native Share & Export**: Exports monthly CSV reports and JSON backups via the native iOS/Android Share Sheet (`@capacitor/filesystem` + `@capacitor/share`).
- **Hardware Back Button & Safe Areas**: Android hardware back button closes open sheets/modals before minimizing, and layouts respect iOS Dynamic Island/notch and home indicator safe areas (`env(safe-area-inset-*)`).
- **Installable Offline PWA**: Full `vite-plugin-pwa` manifest, offline service worker precaching, in-app Android/iOS install prompts, and live offline indicator.

## Development & Building

```bash
# Run web dev server
npm run dev

# Build web bundle and sync both Android & iOS native projects
npm run cap:sync

# Open native Android project in Android Studio
npm run cap:android

# Open native iOS project in Xcode (requires macOS)
npm run cap:ios
```
