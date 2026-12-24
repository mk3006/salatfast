# Salat & Fast

Offline-only Android app starter built with Kotlin, Jetpack Compose/Material 3, DataStore, and Jetpack Glance. No location service, network permission, remote API, or internet dependency is used at runtime. Prayer times are calculated on-device from the saved coordinates, time zone, calculation method, Asr rule, and per-prayer offsets.

## Project structure

```text
SalatFast/
├── settings.gradle.kts
├── build.gradle.kts
├── gradle.properties
└── app/
    ├── build.gradle.kts
    └── src/main/
        ├── AndroidManifest.xml
        ├── java/com/example/salatfast/
        │   ├── MainActivity.kt
        │   ├── data/                 # DataStore preferences and settings models
        │   ├── prayer/               # Offline solar prayer-time calculation
        │   ├── alarm/                # AlarmManager, notification, snooze, boot/time receivers
        │   ├── widget/               # Glance widget and manual refresh action
        │   └── ui/                   # ViewModel, Today, Alarms, Fasting, alarm activity
        └── res/
            ├── values/strings.xml
            └── xml/salat_fast_widget_info.xml
```

## Build and run

Open the `SalatFast` folder in Android Studio with JDK 17 and Android SDK 35 installed, then let Gradle sync and run the `app` configuration. The app supports Android 7.0 (API 24) and later. The included build files intentionally do not declare `INTERNET`.

## Platform behavior and permissions

- Android 13+: grant `POST_NOTIFICATIONS` when prompted or reminders will be scheduled but not shown.
- Android 12+: grant **Alarms & reminders** / exact-alarm access from the Alarms screen. When access is denied, scheduling degrades to `setAndAllowWhileIdle` and is inexact.
- Reboot, date, clock, and time-zone broadcasts reload local settings and re-schedule alarms. The app also refreshes the Glance widget on alarm delivery and settings changes while the app process is active. The widget's Refresh action recomputes and updates immediately.
- Widget refresh is event-driven; there is no one-second Glance update loop. Displayed countdowns refresh when the widget is redrawn.
- Fast log entries and settings are stored on-device. Built-in city choices are a small offline convenience list; other coordinates and an IANA time-zone ID can be entered manually.
- Android notification channels retain user-controlled sound/vibration settings once created; to change a channel's system-level behavior, use Android's notification settings for the app.

## Calculation notes

The calculator derives solar noon, sunrise/sunset, Fajr/Isha twilight, and Asr shadow time using a compact solar-position formula. It uses method presets for MWL, ISNA, Umm al-Qura, Egyptian, and Moroccan ministry angles, plus the Shafi/Standard and Hanafi Asr shadow factors. Calculated results are estimates and may differ from local authority timetables, especially at high latitudes; users should check local guidance. No location is fetched automatically.
