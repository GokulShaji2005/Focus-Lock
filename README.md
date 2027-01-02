# Focus Lock

An Android app that limits how long you can use the apps that eat your time. Set a daily limit; once it is used up, the app is blocked.

## Two versions

Each version lives on its own branch, with its own README.

| | [Standard](../../tree/daily-limits) (`daily-limits`) | [Accessibility](../../tree/accessibility) (`accessibility`) |
|---|---|---|
| How it detects the open app | Checks on a schedule | Android reports app switches |
| Permissions | Usage access, display over other apps | Usage access, display over other apps, accessibility |
| Setup | Easier | Accessibility must be turned on too |
| Battery use | Low | Expected to be lower (not measured yet) |
| Google Play approval | Likely easier | Likely harder |

**Which to use:** start with Standard. Choose Accessibility if you are happy to turn on an Accessibility Service and want blocking as soon as an app opens.

## Download

Get the APK from [Releases](../../releases). The release title ends with **(Standard)** or **(Accessibility)**. The two install side by side, but set limits in only one at a time.

To read or build the code, switch to the branch you want:

```bash
git switch daily-limits     # or: git switch accessibility
```
