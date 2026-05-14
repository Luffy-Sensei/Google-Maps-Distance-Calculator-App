# Google Maps Distance Calculator App 🗺️

An interactive Android application that integrates the Google Maps API to track user location, select geographic coordinates, and calculate real-world distances. 

**Assignment Score:** 9 / 10 🏆

---

## 📱 Features

### Core Functional Requirements
*   **Google Maps Integration:** Renders a fully interactive Google Map on launch using the official Google Maps SDK.
*   **Live Location Tracking:** Requests runtime permissions to pinpoint, marker, and automatically center the camera on the user's current location.
*   **Two-Point Selection:** Tap-to-select architecture. The first tap places **Point A**, and the second tap places **Point B** with explicit visual markers.
*   **Distance Calculation:** Computation of the precise geodesic distance between Point A and Point B, displayed dynamically on-screen.

### Advanced Features Implemented
*   **Visual Polyline:** Draws a clear vector line on the map connecting Point A and Point B for visual routing.
*   **Interactive Markers:** Features customized descriptive marker titles identifying points.
*   **Session Reset:** Dedicated "Clear/Reset" action button to instantly wipe active markers and polylines for new calculations.
*   **Permission Handling:** Graceful failure states and user guidance if location permissions are denied.

---

## 🛠️ UI Components

The application interface is structured cleanly for user accessibility, containing:
1.  **SupportMapFragment:** Full-screen responsive map canvas.
2.  **Distance Display HUD:** Real-time text overlay showing distances in Kilometers (km) / Meters (m).
3.  **Control Layout:** Floating Reset/Clear button for rapid map clearing.

---

## 🚀 Getting Started

### Prerequisites
*   Android Studio (Ladybug or newer)
*   Android SDK Platform 34+
*   A Google Maps API Key

### Installation & Setup

1.  **Clone the repository:**
    ```bash
    git clone github.com
    ```
2.  **Open in Android Studio:**
    Select `File > Open` and navigate to the project directory.

3.  **Configure API Key:**
    Add your API key into your `local.properties` file or `AndroidManifest.xml` depending on your build configuration:
    ```properties
    MAPS_API_KEY=YOUR_ACTUAL_API_KEY_HERE
    ```
4.  **Build and Run:**
    Sync Gradle and deploy the application to a physical Android device or emulator with Google Play Services enabled.

---

## 🛠️ Built With
*   **Language:** Kotlin / Java
*   **IDE:** Android Studio
*   **API:** Google Maps SDK for Android
*   **Build System:** Gradle

## 🎬 Demo & Video Walkthrough
<p align="center">
  <a href="https://drive.google.com/file/d/1YzXewLGxNk3CsmNCtV8bPKRinTsuOhHg/view?usp=drive_link">
    <img src="shields.io🎥%20Watch%20Demo-Google%20Drive-blue?style=for-the-badge&logo=googledrive" alt="Watch Demo Video">
  </a>
</p>
