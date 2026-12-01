# Release v1.0.1 - Volume Booster

## What's new

- **Stop button in the notification.** You can turn amplification off from the notification without opening the app.
- **Clear errors.** If amplification cannot start on your device, the app now shows the reason instead of switching off silently. "Amplification activated" appears only once it is really on.

## Fixes

- Android 14 and later: amplification now starts. The foreground service was missing the media playback permission those versions require.
- Moving the amplification bar changes the level without restarting the audio effect on every step.
- Rotating the screen or reopening the app no longer restarts amplification.
- Tapping the notification no longer opens a second copy of the screen.
- The screen now reflects that amplification stopped when it is stopped from the notification or by an error.
- An unexpected error no longer leaves the app frozen.

## Before you install

- Requires Android 6.0 or later (v1.0.0 accepted Android 5.0).
- This version is signed with a new release key. If you have v1.0.0 installed, uninstall it first: Android will not install v1.0.1 over it.
## License

MIT License - See LICENSE for details
