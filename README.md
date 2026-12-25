# JXW Android Notification Helper

A small, privacy-conscious notification diagnostic app for Android devices, initially targeting Android 8.1 / API 27 and remaining compatible with Android 5.0 / API 21.

## First version

- Send normal- and high-importance test notifications.
- Run a one-shot 51-notification quota test: clears only this app's previous notifications, then posts 51 unique notification IDs (51000–51050) and reports listener POSTED callbacks for this batch.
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

## 51-notification quota test

Open **通知诊断助手** and tap **一次性发送 51 条通知（配额测试）**. Confirm the prompt to run one batch. The app cancels only its own existing notifications, posts 51 notifications on a dedicated channel with unique IDs, and counts matching `NotificationListenerService` POSTED callbacks. It does not repeat automatically, cancel other apps' notifications, or change system settings. A successful `notify()` call is not proof that the system accepted or displayed the notification; compare the callback count with the notification shade and system-side diagnostics.

## Diagnostic notes

A callback from this app's notification listener proves that NotificationManager delivered that event to this listener. It does **not** by itself prove that SystemUI rendered the notification. The Root report is read-only evidence and does not attempt to repair or modify the system.
