# Plus Key Mapper

Map the physical Plus Key on compatible OnePlus 13s phones to apps and Android settings. The project started as a personal tool for the OnePlus 13s and was built with Codex.

## What it does

- Open an installed app with a single, double, triple, or long press.
- Open an Android settings screen, such as Wi-Fi or Bluetooth, with a double or triple press.
- Start and stop listening from a resizable Home-screen widget.
- Request Android unlock before opening an action from the lock screen.

## Compatibility

Version 1.6.0 targets Android 16 and can install on Android 14 or newer. It was installed on a OnePlus 13s (CPH2723) running OxygenOS 16.0.10.600. Earlier builds were tested on that phone. Triple press in 1.6.0 and support for other models or firmware are unverified. Detection depends on whether the firmware logs Plus Key events.

## Install and set up

1. Download the signed APK from the [1.6.0 release](https://github.com/salunkherohit/plus-key-mapper/releases/tag/v1.6.0). The release package includes its SHA-256 checksum.
2. On the phone, set the built-in **Plus Key** action to **None**.
3. With Android SDK Platform-Tools installed, connect the phone and authorize USB debugging. From the directory containing the APK, run:

   ```sh
   adb install -r Plus-Key-Mapper.apk
   adb shell pm grant local.pluskey.mapper android.permission.READ_LOGS
   ```

4. Open Plus Key Mapper and choose your mappings. For direct opening, tap **Enable direct launches** and enable **Plus Key overlay-free launches** in Accessibility. You can also use shortcut notifications. In that mode, tap the notification after pressing the Plus Key.
5. Tap **Start**, approve Android's log-access prompt if shown, then test from Home. You can disconnect USB and disable debugging after setup.

See the [setup guide](docs/Plus-Key-Mapper-Setup-Guide.pdf) for permission troubleshooting, lock-screen behavior, and widget setup. If OxygenOS stops the listener after clearing Recents or rebooting, start it again in the mapper.

The listener filters for the system's Plus Key events. The Accessibility service supports direct launches with no screen-reading or touch-control capabilities. The app has no internet permission.

## Build from source

On macOS or Linux, install JDK 17, Android SDK Platform 36, Android SDK Build-Tools 36.0.0, and `zip`. Set `JAVA_HOME` and make its `bin` directory available on `PATH`. Set `ANDROID_HOME` to your Android SDK directory, then run:

```sh
./scripts/build-apk.sh
```

The script writes `build/Plus-Key-Mapper-unsigned.apk`. Sign it locally with your own Android signing key before installing it. A locally signed build upgrades an installed APK only if the signing keys match. Keep signing keys outside the repository.

## Report a compatibility issue

Include the phone model, full OxygenOS build, gesture, lock state, and launch mode (direct or notification). Omit full system logs, serial numbers, and pairing codes.
