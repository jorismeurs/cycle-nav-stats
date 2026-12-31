# BikeComp Android APK

This folder contains the prebuilt Android debug package for **BikeComp 1.0**.

| Package detail | Value |
| --- | --- |
| Application name | BikeComp |
| Package ID | `com.example.bikecomp` |
| Version name | `1.0` |
| Version code | `1` |
| Build type | `debug` |
| Minimum Android version | Android 8.0 (API 26) |
| Target SDK | API 35 |
| APK file | [`app-debug.apk`](app-debug.apk) |
| Build metadata | [`output-metadata.json`](output-metadata.json) |

The APK is 14 MB and has the following SHA-256 checksum:

```text
ca760e02b763c1b92e4e2b604b4f52abdaeeb42de9121bf3c40d4ace1c81d609
```

## Install

### From a file

1. Download [`app-debug.apk`](app-debug.apk) to an Android device.
2. Open the APK from the Files or Downloads app.
3. Allow installation from that app or trusted local source if Android asks.
4. Review the requested permissions and select **Install**.
5. Open BikeComp from the app launcher.

Installing a new copy with the same package ID may replace an existing installation, provided it is signed with the same key. Debug builds are intended for testing and are not Play Store release builds.

### With Android Debug Bridge (ADB)

On a computer with ADB and a connected Android device:

```sh
adb install -r apk/app-debug.apk
```

To verify the package checksum before installation:

```sh
sha256sum apk/app-debug.apk
```

The reported SHA-256 should match the checksum above.

## Required device capabilities

- Android 8.0 or newer
- GPS/location services for live tracking
- Fine or coarse location access
- Internet access for CyclOSM map tiles and Open-Meteo wind data
- Storage access through the Android file picker to select GPX routes
- Bluetooth Low Energy support is optional and is used only for heart-rate monitors

Location and Bluetooth permissions are requested when the associated features are used. They can be denied or revoked in Android settings.

## Included features

- GPX route loading and progress
- Live GPS tracking and course-up navigation
- Distance, moving time, elevation, speed, grade, and estimated-power calculations
- CyclOSM/OpenStreetMap and elevation profiles
- Optional Bluetooth LE heart-rate monitoring
- Configurable map course and north-up orientation
- Automatic wind information lookup

For application behavior and data-handling details, see the [project README](../README.md) and [privacy policy](../PRIVACY_POLICY.md).

## Build details

The package was built as an Android application debug variant from the source in [`app`](../app). The source is configured with:

- Jetpack Compose and Material 3
- Gradle Android plugin
- osmdroid
- Google Play Services Fused Location Provider
- Android Bluetooth Low Energy APIs

To rebuild the debug APK from the repository root:

```sh
./gradlew :app:assembleDebug
```

The rebuilt package is written to `app/build/outputs/apk/debug/app-debug.apk`.
