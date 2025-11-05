# MultiStopRouter

Android app demonstrating multi-stop routing with Google Maps, Places autocomplete, and the Directions API. The project is built with Kotlin, Jetpack Compose, and a simple MVVM architecture.

## Prerequisites
- Android Studio Ladybug or newer
- A Google Cloud project with Maps SDK for Android, Places API, and Directions API enabled
- API key with the above services enabled

## Setup
1. Create (or update) a `local.properties` file in the project root and add:
   ```properties
   MAPS_API_KEY=YOUR_ACTUAL_API_KEY
   ```
2. Open the project in Android Studio. Gradle will download the required dependencies.
3. If the Gradle wrapper files are missing, generate them once with:
   ```bash
   gradle wrapper --gradle-version 8.7 --distribution-type bin
   ```
   This step cannot be executed in the offline build environment used to generate this repository, but it will succeed on a machine with internet access.

## Building
Build a release APK via:
```bash
./gradlew assembleRelease
```

## Testing
Run the provided unit test:
```bash
./gradlew test
```

## Features
- Start, intermediate category search, and destination fields with Places autocomplete
- Travel mode switch (driving, walking, cycling, transit)
- Automatic calculation of the fastest Start → Via → Destination route using the Directions API
- Google Maps Compose integration showing markers and the selected route polyline
- In-memory caching for Places details and route responses
- Graceful handling of missing permissions and network issues
