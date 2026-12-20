# Build the Android SRT player

This directory is a standalone Android application project.

## Requirements

- JDK 21
- Android SDK platform 36
- Android Gradle Plugin 9.1.1
- Gradle 9.3.1
- Network access for the initial Gradle dependency resolution

## Build

From this directory, run:

```bash
gradle --version
gradle assembleDebug
```

The expected APK output is:

`build/outputs/apk/debug/player-debug.apk`

The exact output name is controlled by the Android Gradle Plugin and may differ by version.

## Important

- This project has not yet been built in CI or tested on a physical tablet.
- The build requires downloading Gradle and Android/LibVLC dependencies the first time. After dependencies are cached, Gradle can usually build offline with `--offline`.
- The app needs network access only to receive an SRT stream. It does not contain a satellite tuner or DVB-S/S2 RF demodulator.
- A real SRT sender and authorized MPEG-TS source are still required for live playback.
