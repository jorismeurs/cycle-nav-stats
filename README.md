# BikeComp

BikeComp 1.0 is a portrait-oriented Android cycling dashboard built with Jetpack Compose. It combines live GPS telemetry, CyclOSM/OpenStreetMap map data, GPX route visualization, elevation data, estimated power, and optional Bluetooth Low Energy heart-rate monitoring.

The app keeps the screen on, shows a dark interface, and uses a two-page swipeable layout:

1. A live route map and ride summary.
2. Four live telemetry graphs.

## Features

- Load GPX track points from device storage using the Android file picker.
- Automatically fit a loaded GPX route into the map when it has enough geographic span.
- Display route start and finish markers.
- Render a dark backing route line with route segments colored by estimated grade.
- Follow the rider location with a yellow location overlay.
- Automatically switch to course-up when speed reaches 8 km/h and recenter while auto-follow is enabled.
- Manually disable auto-follow by moving or zooming the map and return with **Recenter**.
- Switch to north-up below 8 km/h or when auto-follow is disabled.
- Show GPS coordinates, GPX track-point count, and heart-rate connection status on the map.
- Track speed, accumulated distance, moving time, estimated power, and heart rate.
- View an elevation profile with current elevation and remaining route distance.
- Swipe between the ride dashboard and live speed, heart-rate, moving-time, and power graphs.
- Reset all ride totals and telemetry history with **Reset Ride**.
- Keep the screen active throughout the ride.

## Ride dashboard

The first page contains:

- **Speed** in km/h
- **Distance** accumulated from accepted GPS position updates
- **Moving time** accumulated while speed is at least 8 km/h
- **Estimated power** in watts
- **Heart rate** in beats per minute from a paired BLE monitor
- **Elevation** and remaining route distance

The status badges report:

- GPS coordinates, waiting for a fix, or missing location permission
- The number of parsed GPX track points
- Heart-rate state: off, scanning, connecting, or connected

The second page draws the latest telemetry values. BikeComp retains the latest 900 samples, displayed across four graph cards:

- Speed
- Heart rate
- Moving time
- Estimated power

## GPX support

`GpxParser` reads GPX `<trkpt>` elements and extracts:

- Latitude and longitude from the track-point attributes
- Elevation from the `<ele>` element
- Cumulative distance from the start, calculated between consecutive track points

Track points with invalid or missing latitude or longitude values are skipped. Missing elevation values default to `0.0`. The application chooses the nearest route track point for elevation and remaining-distance calculations.

Route segments use a grade color scale from steep downhill green through blue/neutral and uphill orange/red. The scale is calculated from elevation and distance over neighboring track points.

## Heart-rate monitor support

BikeComp connects to a Bluetooth Low Energy heart-rate monitor through the standard Heart Rate Service UUID. Use **Pair HR** to scan for a matching device. The button changes to **Scanning...**, **Connecting...**, or **HR: bpm** according to connection state; selecting it while connected or scanning disconnects and stops the operation.

Heart-rate data is displayed on the dashboard and in the telemetry graph. The BLE parser supports both 8-bit and 16-bit heart-rate measurement formats.

On Android 12 and newer, BikeComp requests `BLUETOOTH_SCAN` and `BLUETOOTH_CONNECT` at pairing time. On older Android versions, it starts BLE scanning without requesting those runtime permissions.

## Location and power estimate

BikeComp requests fine and coarse location permissions and uses Android's Fused Location Provider for high-accuracy current and last-known positions. GPS bearing is used for course-up navigation when the rider is moving at least 8 km/h.

Accumulated distance is updated from the previous GPS position only while the reported speed is above 0.5 m/s. Moving time is accumulated from location update intervals while speed is at least 8 km/h. Both totals continue until **Reset Ride** is pressed or the app is restarted.

When route and GPS data are available, estimated power is calculated from speed and route grade using:

- Rider and bicycle mass: 70 kg
- Aerodynamic drag area: 0.40 m²
- Rolling resistance coefficient: 0.005
- Air density: 1.225 kg/m³
- Gravity: 9.80665 m/s²
- Maximum modeled downhill/uphill grade clamping
- Drivetrain efficiency: 97%

Power is zero below 1 km/h. This is an estimate, not a calibrated power-meter reading.

## Requirements

- Android device with GPS and location services
- Fine or coarse location permission for live ride tracking
- Bluetooth enabled for an optional BLE heart-rate monitor
- Android 12 or newer requires Bluetooth scan and connection permissions for pairing
- Internet access for the CyclOSM tiles and attribution
- Device storage access through the system file picker to load GPX files

## Install

The repository includes the BikeComp 1.0 debug APK:

[`apk/app-debug.apk`](apk/app-debug.apk)

To install it on an Android device, enable installation from trusted local sources if required and open the APK.

## Build from source

Open the Android source in Android Studio or an equivalent Gradle-based Android build environment with an Android SDK configured. The source uses Jetpack Compose, Material 3, osmdroid, Android Location Services, and Google Play Services Fused Location Provider.

The repository currently contains the Android source tree and prebuilt APK, but no Gradle wrapper or Gradle build scripts.
