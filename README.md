# Quiet Home

A minimalist Android launcher prototype designed to make the home screen calmer and reduce habitual phone checking.

![Quiet Home home screen](docs/images/home.png)

## How it was made

Quiet Home was built through a vibe-coding workflow with AI-assisted implementation. **Touseeb led the product direction, sketched the interface, chose the features, and guided the design revisions and emulator checks.** The app grew through that hands-on feedback cycle.

## Features

- Year-progress dot grid and a user-selected date countdown
- Four configurable, monochrome home shortcuts
- Searchable, text-only list of installed apps
- Optional pause prompt before opening non-important apps or a selected list
- Screen-time estimates using Android Usage Access
- Appearance controls for palette, text, spacing, shortcut size, and motion
- Local settings snapshot and restore
- A lock-screen dot wallpaper flow that uses an image selected by the user

## Build and install

Requirements: Android Studio with Android SDK 35 and JDK 17 or later.

```sh
./gradlew assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

After installation, choose **Quiet Home** in Android's Home app picker to use it as the launcher. Android requires the user to grant Usage Access separately before Quiet Home can show screen-time estimates.

## Privacy and device access

Quiet Home has no network permission. App settings and the backup snapshot are stored locally in the app's private data. Android controls the launcher selection and Usage Access grant. The wallpaper flow only applies an image after the user selects one.

The backup snapshot covers Quiet Home's own settings. It does not back up the phone or read another launcher's private settings.

## Known limits

- Android's system Recents screen, notification shade, and quick settings remain under Android's control.
- The progress dots recalculate when the home screen redraws. A timed midnight refresh is not implemented yet.
- An emulator check found that the settings activity can be difficult to reopen after Quiet Home is selected as the default launcher.
- The app has been checked in an Android emulator. It has not been validated on a physical Samsung Galaxy A34.

See [the emulator check notes](docs/testing.md) for the manual verification summary.

## License

No license has been selected yet.
