# BikeComp

BikeComp is an Android cycling dashboard for rides with GPX routes. It combines live GPS telemetry, CyclOSM/OpenStreetMap map data, route elevation, and optional Bluetooth heart-rate monitoring.

## Features

- Load a GPX route from the device and automatically fit it to the map.
- Follow the current GPS position on the map.
- Use course-up or north-up map orientation.
- View route progress and elevation along the loaded GPX track.
- Start with a default map position and automatically center loaded routes.
- Color route segments by estimated grade.
- Track speed, distance, moving time, and estimated power.
- Automatically import current wind speed and direction for the GPS location.
- Pair a Bluetooth LE heart-rate monitor and display live heart rate.
- View an elevation profile with current elevation and remaining route distance.
- Swipe between the ride dashboard and live telemetry graphs.
- Reset ride statistics without closing the app.
- Keep the screen active while BikeComp is running.

## Ride dashboard

The first page combines the route map with a compact ride summary:

- **Speed** in km/h
- **Distance** accumulated from GPS positions
- **Moving time** accumulated while speed is at least 8 km/h
- **Estimated power** in watts
- **Heart rate** from a paired Bluetooth LE monitor
- **Elevation** and remaining route distance

The app also shows the current GPS, GPX, and heart-rate connection status.

The second page provides live graphs for speed, heart rate, moving time, and estimated power. BikeComp retains the latest 900 telemetry samples.

## GPX support

`GpxParser` reads GPX `<trkpt>` elements and extracts:

- Latitude and longitude from the track-point attributes
- Elevation from the `<ele>` element
- Cumulative distance from the start, calculated between consecutive track points

Track points with invalid latitude or longitude values are skipped. Missing elevation values default to `0.0`.

## Heart-rate monitor support

BikeComp connects to a Bluetooth Low Energy heart-rate monitor through the standard Heart Rate Service. Use **Pair HR** on the dashboard to start scanning. Use the same control to disconnect an active connection.

Heart-rate data appears in both the dashboard and telemetry graph. The app uses Android 13's GATT notification API when available and supports older Android notification callbacks.

## Location and power estimate

BikeComp requests fine and coarse location permissions and uses the Android Fused Location Provider at high accuracy. Distance and movement totals continue until **Reset Ride** is pressed or the app is restarted.

When route and GPS data are available, estimated power is calculated from speed and route grade using:

- Rider and bicycle mass: 70 kg
- Aerodynamic drag area: 0.40 m²
- Rolling resistance coefficient: 0.005
- Drivetrain efficiency: 97%

Power is shown as zero below 8 km/h. This is an estimate, not a calibrated power-meter reading.
Current wind conditions are fetched from Open-Meteo using the device's GPS location and refreshed every 10 minutes. Internet access is required; when wind data is unavailable, the power estimate uses calm conditions.

## Requirements

- Android device with GPS/location services
- Location permission granted for live ride tracking
- Bluetooth enabled for an optional BLE heart-rate monitor
- Internet access for CyclOSM map tiles

## Install

The repository includes a prebuilt debug APK:

[`apk/app-debug.apk`](apk/app-debug.apk)

## Build from source

Open the project in Android Studio or run `./gradlew assembleDebug` with Android SDK 35 installed.

## Privacy

BikeComp uses device location, Bluetooth heart-rate data, CyclOSM/OpenStreetMap, and Open-Meteo. See [PRIVACY_POLICY.md](PRIVACY_POLICY.md) for details.

## Contributing

See [CONTRIBUTING.md](CONTRIBUTING.md) and [CODE_OF_CONDUCT.md](CODE_OF_CONDUCT.md). Report security issues privately as described in [SECURITY.md](SECURITY.md).

## License

BikeComp is licensed under the [MIT License](LICENSE).
