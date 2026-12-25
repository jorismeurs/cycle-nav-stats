# BikeComp

BikeComp is a cycling Android app that combines live GPS telemetry with GPX route navigation. It uses an OpenStreetMap-based map, supports GPX course visualization and elevation, and displays ride statistics during a trip.

## Features

- Load a GPX route from the device and automatically fit it to the map.
- Follow the current GPS position with optional course-up or north-up map orientation.
- Switch between CyclOSM and standard OpenStreetMap map tiles.
- View route start and finish markers.
- Color route segments by estimated grade.
- Track speed, distance, moving time, and estimated power.
- Pair a Bluetooth LE heart-rate monitor and display live heart rate.
- Display an elevation profile and remaining distance along the loaded route.
- Swipe between the ride dashboard and live telemetry graphs.
- Reset the ride statistics while keeping the app open.
- Keep the screen active while the app is running.

## Ride dashboard

The first page shows the route map and a compact ride summary:

- **Speed** in km/h
- **Distance** accumulated from consecutive GPS positions
- **Moving time** while speed is at least 8 km/h
- **Estimated power** in watts
- **Heart rate** from a paired Bluetooth LE monitor
- **Elevation** and remaining route distance

The page also shows the current GPS, GPX, and heart-rate connection status.

The second page provides live graphs for speed, heart rate, moving time, and estimated power. The app retains the latest 900 telemetry samples.

## GPX support

`GpxParser` reads GPX `<trkpt>` elements and extracts:

- Latitude and longitude from the track-point attributes
- Elevation from the `<ele>` element
- Cumulative distance from the start, calculated between consecutive points

Latitude or longitude values that cannot be parsed are skipped. Missing elevation values default to `0.0`.

## Heart-rate monitor support

The app connects to a Bluetooth Low Energy heart-rate monitor through the standard Heart Rate Service. Use **Pair HR** on the dashboard to start scanning; use the same control to disconnect an active connection.

Heart-rate data is shown in both the dashboard and telemetry graph. On Android 12 and newer, the app requests Bluetooth scan and connection permissions when pairing. On older Android versions, it starts BLE scanning directly.

## Location and estimated power

BikeComp requests fine and coarse location permissions and uses the Android Fused Location Provider at high accuracy. The moving-distance calculation uses GPS locations until the app is reset or restarted.

When route and GPS data are available, estimated power is based on speed and route grade using:

- Rider and bicycle mass: 70 kg
- Aerodynamic drag area: 0.40 m²
- Rolling resistance coefficient: 0.005
- Drivetrain efficiency: 97%

Power is shown as zero below 8 km/h. This is an estimate, not a calibrated power-meter measurement.

## Requirements

- Android device with GPS/location services
- Location permission granted for live ride tracking
- Bluetooth enabled for an optional BLE heart-rate monitor
- Bluetooth scan and connection permissions on Android 12 or newer
- Internet access for map tiles

## Running or installing

A prebuilt debug APK is available at [`apk/app-debug.apk`](apk/app-debug.apk).

To build the app from source, open the project in Android Studio or run the Gradle build for the `app` module with an Android SDK configured.
