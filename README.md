# AppHider

Hide pre-installed apps (bloatware) on Android without root, using
[Shizuku](https://shizuku.rikka.app/). Hiding an app disables it for your
user, the same as running `adb shell pm disable-user --user 0 <package>`.
The app disappears from the app drawer and stops running, but it is not
deleted, and you can bring it back any time with one tap.

Built for the TCL NxtPaper 70 Pro, works on any phone with Android 11 or newer.

## Features

- List of every installed app, with a switch to hide or show each one.
- Search by app name or package name.
- Filters: Pre-installed, Downloaded, Hidden, All.
- A built-in "don't touch" list of critical apps that can never be hidden
  (System UI, Settings, phone and SMS services, your home screen, dialer,
  SMS app and keyboard, Google Play services, Shizuku, and more).
- Your own "don't touch" list: tap an app and choose "Add to don't-touch list".
- Undo after every change, and "Restore all hidden apps" in the menu.
- Step-by-step help when Shizuku isn't running.

## Install

1. Install Shizuku from the
   [Play Store](https://play.google.com/store/apps/details?id=moe.shizuku.privileged.api)
   or [GitHub](https://github.com/RikkaApps/Shizuku/releases).
2. Download `AppHider.apk` from the
   [latest release](../../releases/latest) and install it.
3. Open AppHider and follow the on-screen steps to start Shizuku and allow access.

## After a reboot

Shizuku stops when the phone restarts. Your hidden apps **stay hidden**; you
only need Shizuku again when you want to hide or restore something:

1. Connect to any Wi-Fi network.
2. Open Shizuku and tap **Start** under "Start via Wireless debugging".
3. Come back to AppHider.

## First-time Shizuku setup (wireless debugging)

1. Settings > About phone > tap **Build number** 7 times to turn on Developer options.
2. In Developer options, turn on **Wireless debugging**.
3. In Shizuku, tap **Pairing** under "Start via Wireless debugging".
4. In Wireless debugging, tap **Pair device with pairing code** and type the
   code into Shizuku's notification.
5. In Shizuku, tap **Start**.

## If something breaks

Open AppHider, start Shizuku, and use **Restore all hidden apps** from the
menu, or switch on the Hidden filter and turn individual apps back on. You can
also restore an app from a computer with
`adb shell pm enable --user 0 <package>`.

## Building

GitHub Actions builds the APK on every push (see `.github/workflows/build.yml`). Each push to `main` publishes it as release `v<versionName>`; bump `versionName` in `app/build.gradle.kts` for a new release.
Locally: `./gradlew assembleRelease` with the Android SDK installed (JDK 17+).

### Optional: stable signing key

Without a signing key, CI signs each build with a fresh debug key, so a new
build may need you to uninstall the old one first (your hidden apps stay
hidden). To sign every build with the same key, create a keystore and add these
repository secrets: `APPHIDER_KEYSTORE_BASE64` (the `.jks` file, base64
encoded), `APPHIDER_KEYSTORE_PASSWORD`, `APPHIDER_KEY_ALIAS`,
`APPHIDER_KEY_PASSWORD`.
