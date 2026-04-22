# Volume Booster 🔊

> A lightweight Android audio amplification tool with real-time system volume control and bilingual UI.

[![Release](https://img.shields.io/github/v/release/fraugz/VolumeBooster)](https://github.com/fraugz/VolumeBooster/releases/latest)
[![Android](https://img.shields.io/badge/Android-5.0%2B-green)](https://github.com/fraugz/VolumeBooster/releases/latest)
[![License](https://img.shields.io/github/license/fraugz/VolumeBooster)](LICENSE)
[![Language](https://img.shields.io/badge/language-Java-orange)](https://github.com/fraugz/VolumeBooster/search?l=java)

---

| Language | Document |
|----------|----------|
| English  | [README.md](README.md) |
| Español  | [README.es.md](README.es.md) |

---

## Features

- 🎚️ **Adjustable Amplification**: 0-20 dB gain control with real-time dB display
- 🔊 **System Volume Control**: Integrated system volume adjustment
- 🌐 **Bilingual UI**: English and Spanish — detected automatically from device language
- 🎯 **Foreground Service**: Runs in background with low-profile notification
- ⚡ **Lightweight**: Minimal battery impact, efficient audio processing
- 💾 **Persistent Settings**: Remembers your gain preference
- 📱 **Minimum Android 5.0 (API 21)**

---

## Download

**[⬇️ Download latest APK](https://github.com/fraugz/VolumeBooster/releases/latest)**

---

## Localization

The app detects your device's language automatically:
- **English** - Default language
- **Español** - Spanish (when device language is set to Spanish)

All UI strings are fully translated and stored in resource files (`values/` and `values-es/`).

---

## Build from source

### Android Studio (recommended)

1. Clone the repository.
2. Open the project in Android Studio.
3. Wait for Gradle sync to complete.
4. Run on a device or emulator (API 21+).

### Command line

```bash
./gradlew assembleDebug
```

Output: `app/build/outputs/apk/debug/app-debug.apk`

**Requirements:** JDK 8+, Android SDK 34.

---

## How it works

1. **Enable the boost** — Toggle the switch to activate audio amplification
2. **Adjust level** — Use the seek bar to set your desired dB boost (0-20 dB)
3. **Monitor system volume** — See and adjust device volume independently
4. **Reset anytime** — Button to restore default settings

### Technical Details

- Uses `LoudnessEnhancer` audio effect from Android's audio processing framework
- Runs as a foreground service to ensure continuous operation
- Handles device restarts automatically via `START_STICKY`
- Graceful error handling with user feedback for incompatible devices

---

## Feedback & Support

Found a bug or have suggestions? Reach out:

- 🐛 **Bug report** → [Open an Issue](https://github.com/fraugz/VolumeBooster/issues)
- 💡 **Feature request** → [Discussions](https://github.com/fraugz/VolumeBooster/discussions)

---

## Roadmap

- Preset profiles (Music, Podcasts, Movies)
- Volume normalization for dynamic content
- Audio output routing (speaker, headphones, Bluetooth)
- Material You theming (Android 12+)
- Notification quick settings tile (Android 7+)

---

## Architecture

- **MainActivity** — UI, settings, and service control
- **VolumeBoostService** — Foreground service managing audio amplification

---

## License

Distributed under the MIT License. See [LICENSE](LICENSE) for details.
