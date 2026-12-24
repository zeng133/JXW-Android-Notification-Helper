# JXW Android Notification Helper

A small, privacy-conscious notification diagnostic app for Android devices, initially targeting Android 8.1 / API 27 and remaining compatible with Android 5.0 / API 21.

## First version

- Send normal- and high-importance test notifications.
- Check whether this app's NotificationListenerService permission is enabled.
- Record notification-listener callbacks (package, channel, notification ID and time; no message text is collected).
- Run an on-demand, read-only Root diagnostic through `su -c`.
- Inspect Zen Mode, device provisioning, current user, NotificationManager and SystemUI process state.
- No logcat collection, no system partition writes, no settings changes, and no data clearing.

## Smart Root behavior

The app does not request Root at startup. Root is requested only when **Run Root diagnostics** is tapped. The first `su -c id` call allows Magisk or another su manager to display its normal authorization prompt. If Root is unavailable or denied, the app reports the failure and the non-Root features remain usable.

The diagnostic command is fixed in the app; arbitrary shell commands are not accepted from the UI.

## Compatibility

- minSdk: 21 (Android 5.0)
- targetSdk: 28 (avoids requiring newer platform behavior for the Android 8.1 target device)
- Java-only; no native libraries or NDK dependency. This keeps the APK compatible with ARMv7 (`armeabi-v7a`).
- On Android 13+, the app also requests the runtime notification permission.

## Build

Requires JDK 17, Android SDK Platform 35, and Gradle 8.7.

```sh
gradle assembleDebug
```

APK output:

```
app/build/outputs/apk/debug/app-debug.apk
```

GitHub Actions builds the Debug APK on every push and pull request and publishes it as a workflow artifact.

## Diagnostic notes

A callback from this app's notification listener proves that NotificationManager delivered that event to this listener. It does **not** by itself prove that SystemUI rendered the notification. The Root report is read-only evidence and does not attempt to repair or modify the system.
