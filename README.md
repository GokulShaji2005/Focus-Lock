# Focus Lock (Standard version)

This is the `daily-limits` branch. A version that uses an Accessibility Service is on the [`accessibility`](../../tree/accessibility) branch.

An Android app that limits how long you can use the apps that eat your time. You set the limit in advance; once it is used up, the app is blocked and the setting can't be changed until the block ends.

No accessibility service, no battery-optimisation exemption and no internet permission.

## Features

- **Per-app time limits**, for example 30 minutes of Instagram.
- **Choose how long the block lasts:** until midnight, or a set time such as 1 or 2 hours, after which you get a fresh allowance.
- **No easy way out:** while an app is blocked, its switch and settings are frozen.
- **Edit any time before the limit is reached.** Changes apply immediately; once the time is used up, they wait for the block to end.
- **One emergency exit a day:** the first reboot while something is blocked gives 10 extra minutes.
- Light and dark themes, app search and a progress bar for each limited app.

## Install

Download the newest release marked **(Standard)** from [Releases](../../releases).

## How it works

A foreground service checks, while the phone is unlocked, which app is in front. It adds up today's time from Android's usage statistics and opens the block screen when an allowance runs out.

To save battery it does not check at a fixed rate:

- **Time left on every limit:** it waits for the smallest time left, at least 10 seconds and at most 15 minutes.
- **An app is blocked:** every 3 seconds, so reopening it doesn't work.
- **Phone locked or no limits set:** no checks.

| Permission | Why it is needed |
|---|---|
| Usage access | Count how long each app is on screen |
| Display over other apps | Show the block screen |
| Foreground service | Keep watching the limits |
| Run at startup | Resume after a reboot |
| Notifications (optional) | Show that Focus Lock is running |

All data stays on the phone.

### Extra steps on Xiaomi, Redmi and POCO phones

In **Settings → Apps → Manage apps → Focus Lock**:

1. **Other permissions → Display pop-up windows while running in the background.** Without it, the block screen never appears.
2. Turn on **Autostart**, so it restarts after a reboot.

Other manufacturers may have similar background restrictions. The app shows a setup card on the brands known to need one, and has a **Blocking not working?** link on the home screen.

## Build and run

Requirements:

- Android Studio with Android SDK 36.1
- JDK 17 or newer
- A phone or emulator running Android 10 (API 29) or newer

```bash
git clone <repository-url>
cd <repository-folder>
./gradlew assembleDebug        # build the APK
./gradlew installDebug         # install on a connected device
./gradlew testDebugUnitTest    # run the tests
```

On Windows PowerShell or Command Prompt, use `.\gradlew` instead of `./gradlew`.

Then open Focus Lock, grant the two permissions it asks for and switch on a limit. To try it quickly, set a 1-minute limit on an app you don't need.

## Project layout

```
app/src/main/java/com/example/focuslock2o/
├── domain/        Limit rules and usage counting (plain Kotlin, unit tested)
├── data/          Saved settings, usage statistics, installed apps
├── service/       Monitoring service and boot receiver
├── permissions/   Permission checks
└── ui/            Compose screens, block screen, theme
```

Built with Kotlin, Jetpack Compose, Material 3, Coroutines and DataStore.

## Limitations

Focus Lock is a self-control aid, not a parental control. A normal app cannot stop you from:

- uninstalling or force-stopping it,
- removing its permissions,
- changing the phone's date or time.

It also does not count apps shown in picture-in-picture.

## Status

Early version. The limit rules and usage counting have unit tests. Behaviour has not been verified across a range of devices, and the app is not published on Google Play.
