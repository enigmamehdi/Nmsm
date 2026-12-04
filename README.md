# NetStat - Network Speed Monitor

[![Build](https://github.com/enigmamehdi/net-stat/actions/workflows/build-floating-overlay.yml/badge.svg)](https://github.com/enigmamehdi/net-stat/actions/workflows/build-floating-overlay.yml)
[![Android](https://img.shields.io/badge/Android-API%2028%2B-brightgreen.svg)](https://developer.android.com/about/versions/pie)
[![Kotlin](https://img.shields.io/badge/Kotlin-2.1.0-blue.svg)](https://kotlinlang.org)
[![License](https://img.shields.io/badge/License-MIT-yellow.svg)](LICENSE)

NetStat monitors real-time download and upload speeds and displays them in a customizable, draggable floating window. The app also includes a live speed graph and Material You theming.

<p align="center">
  <img src="screenshots/main_light.png" width="250" alt="Main Screen"/>
  <img src="screenshots/settings_light.png" width="250" alt="Settings"/>
</p>

## Features

- 📊 **Real-time Monitoring** — Track download and upload speeds.
- 🪟 **Floating Speed Window** — Display live speeds above other apps and drag the window anywhere on screen.
- ↔️ **Flexible Layout** — Show download and upload on separate rows or side by side, with adjustable horizontal spacing.
- 🎨 **Custom Appearance** — Set independent download and upload text colors, background color and opacity, optional border and border color, and font size.
- ⬇️ **Direction Markers** — Choose arrows, triangles, letters, or no marker.
- 📏 **Speed Units** — Automatic or fixed units, with automatic scaling to KB/s and MB/s.
- 🙈 **Low-Speed Filter** — Optionally hide each direction while its speed is below 1 KB/s.
- 📈 **Speed History Graph** — View the last 60 seconds of download and upload activity.
- 🌗 **Theme Modes** — Light, Dark, or System default, with dynamic colors on supported Android versions.
- 🚀 **Start on Boot** — Optionally resume monitoring after device startup.
- 🔋 **Background Monitoring** — Uses an Android foreground service to keep monitoring active.

## Requirements

- Android 9.0 (API 28) or higher
- Notification permission on Android 13+
- Display-over-other-apps permission to use the floating window

## Installation

### From Releases
1. Download the latest APK from [GitHub Releases](https://github.com/enigmamehdi/net-stat/releases).
2. Install it on your Android device.
3. Grant notification permission when prompted.
4. Enable **Display over other apps** in Android settings to use the floating window.

### Build from Source

```bash
git clone https://github.com/enigmamehdi/net-stat.git
cd net-stat

# Build debug APK
./gradlew assembleDebug

# Install on a connected device
./gradlew installDebug
```

## Usage

1. Open NetStat and tap **Start Monitoring**.
2. Grant notification permission if Android requests it.
3. Enable **Display over other apps** when prompted.
4. Enable the floating window in Settings.
5. Drag the floating window to position it.
6. Customize its layout, spacing, colors, opacity, border, font size, and speed display.
7. View detailed live speeds and the 60-second history graph on the main screen.

## Tech Stack

- **Language**: Kotlin
- **UI**: Material 3 / Material You with dynamic colors
- **Architecture**: Android foreground service, overlay window, and LocalBroadcastManager
- **Build**: Gradle / Android Gradle Plugin
- **Min SDK**: 28 (Android 9)
- **Target SDK**: 36 (Android 16)

## Contributing

Contributions are welcome! Please feel free to submit a Pull Request.

## License

This project is licensed under the MIT License - see the [LICENSE](LICENSE) file for details.

## Acknowledgments

- [Material Design 3](https://m3.material.io/) for design guidelines
- Android team for the TrafficStats API
