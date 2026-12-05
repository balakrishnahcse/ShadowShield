# 🛡️ ShadowShield

> **A proactive personal safety companion that watches over you while you walk alone.**

ShadowShield (also known as SafeWalk) is a comprehensive Android application built to ensure personal safety during solitary commutes, particularly at night or in unfamiliar areas. It combines passive route monitoring, active sensor-based fall detection, and real-time emergency broadcasting to keep users safe without requiring manual intervention during critical moments.

---

## 📖 Overview

Walking alone in unfamiliar or poorly lit areas can be a daunting experience. ShadowShield acts as a digital guardian. By entering a destination, the app actively monitors your journey, keeps you on a safe route, highlights nearby safety points (like hospitals and police stations), and runs a background service to detect sudden impacts or falls. If an emergency is detected, it automatically alerts your trusted contacts with your live location.

## ❗ Problem Statement

Personal safety is a major concern globally. Existing safety applications often rely on the user actively pressing a "panic button" to call for help. However, in scenarios involving sudden accidents, falls, or attacks, the user may be incapacitated or unable to reach their phone. There is a need for a system that can *automatically* detect emergencies and deviations from safe paths.

## 🎯 Objectives

1. Provide a reliable, automated safety net for individuals walking alone.
2. Eliminate the need for manual panic button activation during sudden emergencies.
3. Keep users informed of their surroundings and safe zones.
4. Ensure emergency contacts receive real-time, accurate location data immediately when an anomaly is detected.

## ✨ Key Features

*   **Real-Time 3D Map Tracking:** A custom dark-themed, 3D Google Maps interface built for high visibility at night, displaying the user's live position and heading.
*   **Intelligent Route Monitoring:** Calculates walking routes and actively monitors the user's position. If the user deviates significantly from the safe path, the app triggers visual warnings.
*   **Automatic Fall & Impact Detection:** Utilizes device accelerometer and motion sensors via a background service to detect sudden falls or impacts.
*   **Zero-Touch Emergency Alerts:** If a fall is detected and the user does not respond to the on-screen prompt, the app automatically sends SMS alerts containing a live tracking link to emergency contacts.
*   **Nearby Safety POIs:** Dynamically queries OpenStreetMap (Overpass API) to display nearby hospitals, police stations, and schools as distinct, color-coded markers.
*   **Live Cloud Sync:** Continuously streams the user's location to Firebase Firestore during an active journey or emergency, allowing contacts to track them in real-time.

## 💡 Novelty

Unlike traditional panic-button apps, ShadowShield introduces a **Proactive Safety Loop**. It combines **spatial anomaly detection** (going off-route) with **physical anomaly detection** (accelerometer fall detection). This dual-layered approach ensures that help is dispatched even if the user is completely unresponsive.

## 🛠️ Technology Stack

*   **Language:** Kotlin
*   **UI Framework:** Jetpack Compose (Material Design 3)
*   **Architecture:** MVVM (Model-View-ViewModel) with Clean Architecture principles, Kotlin Coroutines & Flows.
*   **Mapping & Routing:** Google Maps SDK for Android, Google Maps Compose, Android Maps Utils (PolyUtil).
*   **External APIs:** OSM Nominatim (Search/Geocoding), OSRM (Walking Route Generation), Overpass API (Safety POIs).
*   **Backend & Database:** Firebase Firestore (Live location syncing), Firebase Authentication.
*   **Hardware Integration:** Android SensorManager (Accelerometer), FusedLocationProviderClient (High-accuracy GPS), SmsManager.

## 🏗️ System Architecture Overview

ShadowShield follows a reactive architecture:
1.  **UI Layer:** Built entirely in Jetpack Compose, observing `StateFlow` from ViewModels.
2.  **Domain/ViewModel Layer:** `MainViewModel` handles the logic for location tracking, route fetching, and off-route calculation.
3.  **Service Layer:** `FallDetectionService` runs continuously in the background, analyzing sensor data.
4.  **Data Layer:** Retrofit clients handle OSM/OSRM network requests, while Firebase clients push real-time coordinates to the cloud.

## ⚙️ How the Application Works

1.  **Journey Initialization:** The user searches for a destination using the autocomplete search bar.
2.  **Route Calculation:** The app fetches a pedestrian-optimized route and renders a safe path polyline.
3.  **Active Monitoring:** As the user walks, the GPS updates their location on the map. The app continuously compares their live coordinates against the polyline to ensure they are on route.
4.  **Background Sensing:** The `FallDetectionService` listens to accelerometer data. A sudden spike followed by a drop in acceleration triggers a temporary warning state.
5.  **Emergency Trigger:** If the warning is not dismissed within a countdown, or if the user presses the emergency button, the app dispatches SMS messages to saved contacts and flags the Firebase session as an active emergency.

## 🚀 Installation & Setup Instructions

### Prerequisites
*   Android Studio (Latest version)
*   A Google Cloud Project with the Maps SDK for Android enabled.
*   A Firebase Project with Firestore and Authentication enabled.

### Steps
1.  **Clone the repository:**
    ```bash
    git clone https://github.com/yourusername/ShadowShield.git
    cd ShadowShield
    ```
2.  **Firebase Configuration:**
    *   Download your `google-services.json` file from the Firebase Console.
    *   Place it in the `app/` directory of the project.
3.  **Google Maps API Key:**
    *   Open `local.properties` (or your environment variables) and add your API Key:
    *   `MAPS_API_KEY=your_actual_api_key_here`
4.  **Build and Run:**
    *   Sync project with Gradle files.
    *   Deploy to a physical device (Emulators cannot fully test the SMS or Fall Detection sensors accurately).

## 🔒 Required Permissions

The app requests the following critical permissions at runtime to function:
*   `ACCESS_FINE_LOCATION` & `ACCESS_COARSE_LOCATION`: For map tracking and routing.
*   `ACCESS_BACKGROUND_LOCATION`: To track the user even when the screen is off.
*   `SEND_SMS`: To automatically text emergency contacts.
*   `BODY_SENSORS` / `HIGH_SAMPLING_RATE_SENSORS`: For accurate fall detection.

## 📸 Screenshots

| Dashboard | Safe Route Tracking | Emergency Alert |
| :---: | :---: | :---: |
| <img src="screenshots/dashboard.png" width="200"/> | <img src="screenshots/saferoute.png" width="200"/> | <img src="screenshots/alert.png" width="200"/> |

*(Note: Replace placeholder image paths with actual screenshots of the application)*

## 🔮 Future Enhancements

*   **Wearable Integration:** Extend the fall detection logic to WearOS devices for higher accuracy.
*   **Audio Recording:** Automatically start recording ambient audio locally when an emergency is triggered.
*   **Fake Call Simulator:** A widget to simulate an incoming phone call to deter potential threats.
*   **Community Safe Zones:** Allow users to crowdsource and verify well-lit streets or safe havens.

---
*Built with ❤️ for a safer tomorrow.*
