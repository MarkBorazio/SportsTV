# Testing Sports TV

Run from the repository root. Use the checked-in Gradle wrapper. The following shell setup uses Android Studio on macOS. Adjust paths for other installations.

```sh
export JAVA_HOME="/Applications/Android Studio.app/Contents/jbr/Contents/Home"
export ANDROID_HOME="$HOME/Library/Android/sdk"
export PATH="$ANDROID_HOME/platform-tools:$ANDROID_HOME/emulator:$PATH"
sh gradlew assembleDebug testDebugUnitTest lintDebug
emulator -list-avds
adb devices -l
```

Inspect the Gradle task output. NO-SOURCE means no tests ran. Review `app/build/reports/lint-results-debug.html` for warnings. If resource merging reports an internal incremental data error, repeat with the clean task before assembleDebug.

## Devices

This development Mac has Medium_Phone_API_35 and SportsTV_API_34, a 1080p Android TV AVD. Use Android Studio Device Manager or start each missing device in its own terminal.

```sh
emulator -avd Medium_Phone_API_35
emulator -avd SportsTV_API_34
```

Run the following for each target. Replace the example serial with the one from adb devices. Confirm the AVD name and wait for sys.boot_completed to return 1 before installing. Use a test device, as the debug APK updates an existing installation.

```sh
serial=emulator-5554
adb -s "$serial" emu avd name
adb -s "$serial" shell getprop sys.boot_completed
adb -s "$serial" install -r app/build/outputs/apk/debug/app-debug.apk
adb -s "$serial" shell am start -W -n com.example.sportstv/.MainActivity
adb -s "$serial" shell input keyevent KEYCODE_MENU
mkdir -p app/build/previews
adb -s "$serial" exec-out screencap -p > "app/build/previews/$serial.png"
```

For TV confirm `adb -s "$serial" shell pm list features` includes android.software.leanback. Send individual KEYCODE_DPAD_UP, KEYCODE_DPAD_CENTER and KEYCODE_BACK events using the same input command. Check the screen after each transition. Test [the remote paths](TV_NAVIGATION.md) without a mouse.

## Regression matrix

| Change | Evidence to collect |
| --- | --- |
| Playback or provider | Cold start and retry. Verify moving frames over time, pause and resume, then change source. Record which real feeds were tested. |
| Guide | Open each sport, inspect times, open a fixture, return to the same row. Test missing feeds and switching tabs while loading. |
| Failure | Use a controlled unavailable source. Only recovery controls should appear. Restore a working feed and verify playback controls return. |
| UI | Capture phone portrait, phone landscape and TV. Inspect long names, current selection, focus, manual entry, keyboard and Back. |
| Lifecycle | Rotate during playback. Background the app and confirm audio stops. Resume a file near its prior position and a live feed at the live window. |
| Documentation or skills only | Check local links, names, YAML and referenced commands. Device runs are only needed for affected runtime behaviour. |

Restore changed device settings and selections. Stop playback and close emulators started for the test. Keep screenshots, logs and APKs outside Git. Report the build result separately from stream availability.

## Guide and live checks

Build and install the app as above. Install the instrumented tests on the same emulator. Run GuideTest for offline checks covering parser agreement, rollover, daylight saving, duplicates and native link filtering.

```sh
sh gradlew assembleDebugAndroidTest
adb -s "$serial" install -r app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
adb -s "$serial" shell am instrument -w -e class com.example.sportstv.GuideTest com.example.sportstv.test/androidx.test.runner.AndroidJUnitRunner
```

PlaybackTest is opt-in. It loads real streams sequentially with muted audio and waits up to 12 seconds per source for a decoded frame. Run only on a test device with suitable network access. It fails if any feed fails. First-frame success does not establish sustained playback or audio quality.

```sh
adb -s "$serial" shell am instrument -w -e live yes -e class com.example.sportstv.PlaybackTest com.example.sportstv.test/androidx.test.runner.AndroidJUnitRunner
adb -s "$serial" logcat -d -s SportsTVTest:I
```

The phone API 35 and TV API 34 emulator sweep produced the following snapshot on both devices. Provider availability changes over time.

| Result | Original feeds | Additional CricGo feeds |
| --- | --- | --- |
| First frame | Fox 501, A Sports HD, Astro Cricket, CricLife 1, PTV Sports, Sky Cricket, Star Sports 1, Ten Sports, Willow Cricket, Willow HD, Willow Xtra | Same list except CricLife 1 and Willow HD |
| HTTP error | CricLife 2 and 3, Geo Super, Sony Sports Ten 1, 2, 3 and 5, Star Sports 2 and Hindi, SuperSport Cricket, T Sports HD | Same list except CricLife 2 and 3 |
| Timeout | Willow | None |
