# BikeComp

BikeComp 1.0 is a portrait-oriented Android cycling dashboard built with Jetpack Compose. It combines live GPS telemetry, CyclOSM/OpenStreetMap map data, GPX route visualization, elevation data, Bluetooth power-meter support with a calculated-power fallback, and optional Bluetooth Low Energy heart-rate monitoring.

The app keeps the screen on and shows a dark, swipeable ride dashboard with a map-focused navigation page and a detailed ride-data page.

## Features

- Load a GPX route from the device and automatically fit it to the map.
- Follow the current GPS position on the map.
- Use course-up or north-up map orientation.
- View route progress and elevation along the loaded GPX track.
- Start with a default map position and automatically center loaded routes.
- Color route segments by estimated grade.
- Track speed, distance, moving time, and estimated power.
- Pair a Bluetooth LE cycling power meter and use its live readings instead of estimated power.
- Automatically import current wind speed and direction for the GPS location.
- Pair a Bluetooth LE heart-rate monitor and display live heart rate.
- View an elevation profile with current elevation and remaining route distance.
- Reset all ride totals and telemetry history with **Reset Ride**.
- Keep the screen active throughout the ride.

## Ride dashboard

Swipe horizontally between two pages:

- **Map** gives 40% of its page to the live route map, 30% to a grade-colored elevation profile with a filled area, and the remaining space to distance, grade, power, GPX, and heart-rate controls.
- **Ride data** shows the complete telemetry summary, distributed across the page.

The ride-data page contains:

- **Speed** in km/h
- **Distance** accumulated from accepted GPS position updates
- **Average speed** calculated from accumulated distance and moving time
- **Average wattage** calculated from the power samples (meter readings when available, otherwise estimated power) since the ride was reset
- **Moving time** accumulated while speed is at least 8 km/h
- **Power** in watts, from a connected power meter or the existing estimate when no meter is connected
- **Heart rate** in beats per minute from a paired BLE monitor
- **Elevation** and remaining route distance on the map page
- **Distance completion** as a percentage of the loaded GPX route

The status badges report:

- GPS coordinates, waiting for a fix, or missing location permission
- The number of parsed GPX track points
- Heart-rate state: off, scanning, connecting, or connected

## GPX support

`GpxParser` reads GPX `<trkpt>` elements and extracts:

- Latitude and longitude from the track-point attributes
- Elevation from the `<ele>` element
- Cumulative distance from the start, calculated between consecutive track points

Track points with invalid or missing latitude or longitude values are skipped. Missing elevation values default to `0.0`. The application chooses the nearest route track point for elevation and remaining-distance calculations.

Route segments use a grade color scale from steep downhill green through blue/neutral and uphill orange/red. The scale is calculated from elevation and distance over neighboring track points.

## Heart-rate monitor support

BikeComp connects to a Bluetooth Low Energy heart-rate monitor through the standard Heart Rate Service UUID. Use **Pair HR** to scan for a matching device. The button changes to **Scanning...**, **Connecting...**, or **HR: bpm** according to connection state; selecting it while connected or scanning disconnects and stops the operation.

Heart-rate data is displayed on the dashboard. The BLE parser supports both 8-bit and 16-bit heart-rate measurement formats.

On Android 12 and newer, BikeComp requests `BLUETOOTH_SCAN` and `BLUETOOTH_CONNECT` at pairing time. On older Android versions, it starts BLE scanning without requesting those runtime permissions.

## Power meter support

Use **Pair PM** to scan for a Bluetooth LE cycling power meter that provides the standard Cycling Power Service. While connected, live meter readings replace the calculated power on the dashboard and are included in ride power samples. If the meter is disconnected or no reading is available yet, BikeComp continues using its calculated power estimate. Selecting the button while scanning or connected stops the scan or disconnects the meter.

Power-meter scanning uses the same Bluetooth permissions as heart-rate pairing.

## Location and power estimate

BikeComp requests fine and coarse location permissions and uses Android's Fused Location Provider for high-accuracy current and last-known positions. GPS bearing is used for course-up navigation when the rider is moving at least 8 km/h.

Accumulated distance is updated from the previous GPS position only while the reported speed is above 0.5 m/s. Moving time is accumulated from location update intervals while speed is at least 8 km/h. Ride totals, including average power's accumulated sample sum and count, continue until **Reset Ride** is pressed or the app is restarted.

When route and GPS data are available, estimated power is calculated from speed and route grade using:

- Rider and bicycle mass: 70 kg
- Aerodynamic drag area: 0.40 m²
- Rolling resistance coefficient: 0.005
- Air density: 1.225 kg/m³
- Gravity: 9.80665 m/s²
- Maximum modeled downhill/uphill grade clamping
- Drivetrain efficiency: 97%

Calculated power is zero below 1 km/h. It is an estimate, not a calibrated power-meter reading; a connected meter's reported watts are used instead.

## Requirements

- Android device with GPS and location services
- Fine or coarse location permission for live ride tracking
- Bluetooth enabled for optional BLE heart-rate and cycling power meters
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
