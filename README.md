# Focus Lock (Accessibility version)

This is the `accessibility` branch. The standard version, which needs no Accessibility Service, is on the [`daily-limits`](../../tree/daily-limits) branch.

An Android app that limits how long you can use the apps that eat your time. You set the limit in advance; once it is used up, the app is blocked and the setting can't be changed until the block ends.

Uses an Accessibility Service to learn when you switch apps. It does not read the screen, and has no internet permission.

## Features

- **Per-app time limits**, for example 30 minutes of Instagram.
- **Choose how long the block lasts:** until midnight, or a set time such as 1 or 2 hours, after which you get a fresh allowance.
- **No easy way out:** while an app is blocked, its switch and settings are frozen.
- **Edit any time before the limit is reached.** Changes apply immediately; once the time is used up, they wait for the block to end.
- **One emergency exit a day:** the first reboot while something is blocked gives 10 extra minutes.
- Light and dark themes, app search and a progress bar for each limited app.

## How it works

Android tells the Accessibility Service when the window on screen changes. Focus Lock then checks the open app once and, if it has a limit, waits for its time left. There is no repeated checking while nothing changes. The time used comes from Android's usage statistics.

| Permission | Why it is needed |
|---|---|
| Usage access | Count how long each app is on screen |
| Display over other apps | Show the block screen |
| Accessibility | Learn when you switch apps |
| Run at startup | Give the reboot bonus |

All data stays on the phone.

### Install

1. Download the newest release marked **(Accessibility)** from [Releases](../../releases).
2. Open the app and allow the three permissions it asks for.
3. If the Accessibility switch is greyed out, open the app's info page, then the menu, and choose **Allow restricted settings**.

It installs beside the standard version as **Focus Lock A11y**. Set limits in only one of the two at a time.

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

Then open Focus Lock, grant the permissions it asks for and switch on a limit. To try it quickly, set a 1-minute limit on an app you don't need.

## Project layout

```
app/src/main/java/com/example/focuslock2o/
├── domain/        Limit rules and usage counting (plain Kotlin, unit tested)
├── data/          Saved settings, usage statistics, installed apps
├── service/       Accessibility service and boot receiver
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
