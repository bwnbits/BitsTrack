# BitsTrack

BitsTrack is an Android app that displays network download and upload speeds and
tracks data usage while its monitoring service is running. It also offers a
floating speed overlay and a Quick Settings tile for toggling monitoring.

**Repository:** [github.com/bwnbits/BitsTrack](https://github.com/bwnbits/BitsTrack)

## Features

- Live download and upload speeds in an ongoing notification.
- Daily and monthly data usage totals while monitoring is active.
- Optional floating speed overlay, with configurable display options.
- Quick Settings tile to start or stop monitoring.
- Optional monthly data limit and daily usage alerts.
- Settings summary for today, the last seven days, and the current month.
- Settings action to check and download the latest APK from GitHub Releases.
- Android settings for themes, units, and overlay behavior.

Network totals are based on Android's device-wide traffic counters while
BitsTrack is monitoring. They may not match your carrier's billing totals.

## Requirements

- Android Studio with Android SDK Platform 36.1 (the build can download it if
  the SDK manager and licenses are configured).
- JDK 17 or newer.
- Android device or emulator running Android 7.0 (API 24) or newer to install
  and run the app.

## Build the debug APK

1. Clone the repository and open it in Android Studio, or run the commands
   below from the repository root.
2. Ensure Android SDK is installed and available to Gradle. Android Studio
   normally configures this automatically. For a terminal build, set
   `ANDROID_HOME` or `ANDROID_SDK_ROOT`, or create a local `local.properties`
   file containing your SDK path, for example:

   ```properties
   sdk.dir=/path/to/Android/Sdk
   ```

   `local.properties` is machine-specific and should not be committed.
3. Build the APK:

   ```bash
   ./gradlew :app:assembleDebug
   ```

   On Windows, run `gradlew.bat :app:assembleDebug`.
4. Find the APK at:

   ```text
   app/build/outputs/apk/debug/app-debug.apk
   ```

To install on a connected device with Android Debug Bridge:

```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

In Android Studio, you can also select the `app` configuration and use
**Run** to build and install on a selected emulator or device.

## Using the app

Start monitoring in BitsTrack to see live speeds and usage in the notification.
Open **Settings → Data usage summary** to view locally recorded daily, weekly,
and monthly usage. Totals are recorded only while monitoring is running.
Choose **Settings → GitHub release** to check for the latest release and
download its APK; Android's download notification lets you open the downloaded
file to install it.
Enable the floating overlay in settings if you want speeds displayed over other
apps; Android will ask you to grant the required display-over-other-apps
permission. Notification permission may also be required by Android. Add the
BitsTrack tile from your device's Quick Settings editor if you want to toggle
monitoring there.

Permission names, prompts, and background-service behavior can vary across
Android versions and device manufacturers.

## Project details

- **Application ID:** `com.ar.bitstrack`
- **Language:** Kotlin
- **UI:** Jetpack Compose and Material 3, with Android preference screens
- **Minimum Android version:** Android 7.0 (API 24)
- **Target SDK:** 36
- **Build system:** Gradle wrapper, Android Gradle Plugin, and Kotlin Compose
  plugin

## Release builds

You can create a release APK with:

```bash
./gradlew :app:assembleRelease
```

Configure your own release signing credentials before distributing a release
build. Do not commit keystores or signing secrets to the repository.
BitsTrack uses Android's `specialUse` foreground-service type for continuous
network monitoring; if publishing through Google Play, declare this use case in
the Play Console and follow its foreground-service policies.

## Contact

- **GitHub:** [bwnbits/BitsTrack](https://github.com/bwnbits/BitsTrack)
- **LinkedIn:** [Abhishek Ruhela](https://www.linkedin.com/in/abhishekruhela/)
- **Email:** [bwnbits@gmail.com](mailto:bwnbits@gmail.com)

## License and disclaimer

BitsTrack is provided under the [MIT License](LICENSE).

The software is provided "AS IS", without warranty of any kind. To the fullest
extent permitted by law, the author is not liable for damage to a device,
operating system, data, or other property, or for data loss, inaccurate usage
figures, service interruptions, or other issues arising from installing or
using the app. You are responsible for deciding whether to install and use it
and for reviewing Android's permission prompts. Use it at your own risk. This
notice does not exclude rights or liabilities that cannot legally be excluded.
