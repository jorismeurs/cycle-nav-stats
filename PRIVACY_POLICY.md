# Privacy Policy

BikeComp processes ride data on the Android device. The app requests location, Bluetooth, and internet permissions to provide navigation, heart-rate and power-meter monitoring, map tiles, and wind estimates.

## Data handled

- **Location:** The app uses the device GPS and network location through Android location services. Location coordinates are used for the live ride map and to request wind conditions from Open-Meteo. The app does not have a separate account or cloud ride-storage service.
- **GPX routes:** GPX files selected by the user are read locally and are not uploaded by the app.
- **Heart rate:** The app receives Bluetooth Low Energy heart-rate measurements from a paired monitor.
- **Power meter:** The app receives Bluetooth Low Energy power measurements from a connected cycling power meter. When no meter reading is available, power is calculated from ride telemetry.
- **Map tiles and wind:** CyclOSM/OpenStreetMap map requests and Open-Meteo requests go to third-party services. Those requests may expose the device IP address and, for wind requests, location coordinates. Map and weather providers process those requests according to their own privacy policies.

Ride statistics are held in memory and are reset when the app restarts. The app's Android backup setting is enabled in the manifest, so Android backup behavior is controlled by the device and backup configuration.

## User choices

Location and Bluetooth permissions can be denied or revoked in Android settings. The app can still be opened, but GPS tracking, heart-rate monitoring, or power-meter monitoring may not work.
