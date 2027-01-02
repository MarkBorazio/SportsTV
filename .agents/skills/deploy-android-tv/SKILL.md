---
name: deploy-android-tv
description: Connect to the owner's Android TV over ADB and install the Sports TV debug APK when the owner explicitly requests deployment to the physical TV.
---

# Deploy to Android TV

Default ADB address: `192.168.1.179:5555`.

For general ADB deployment requests, use [deploy-adb](../deploy-adb/SKILL.md) to attempt both the TV and phone. Use this skill for an explicit TV-only deployment request. Routine tests use an explicitly selected Android TV emulator. Follow [project instructions](../../../AGENTS.md).

1. Check the working tree and build the debug APK from the repository root with `sh gradlew assembleDebug`. Use the SDK and JDK environment in [Testing](../../../docs/TESTING.md).
2. Set `target=192.168.1.179:5555` and run `adb connect "$target"`. Confirm `adb -s "$target" get-state` reports `device`. Check `adb -s "$target" shell pm list features` for `android.software.leanback` before installing. Never select an unqualified ADB target.
3. Install with `adb -s "$target" install -r app/build/outputs/apk/debug/app-debug.apk` and confirm `Success`. Launch with `adb -s "$target" shell am start -W -n com.example.sportstv/.MainActivity` if the owner requests opening the app. Do not uninstall or clear data to resolve installation failures.
4. If the default address cannot connect or is no longer the intended TV, ask the owner for the correct address and port. Once supplied, update the default above in this skill, then retry with the new address. If authorization is pending, have the owner accept the ADB prompt on the TV. Report other failures with the relevant error.

Capture and link screenshots for any requested device tests, recording device name, type and Android version. Keep screenshots and APKs outside Git.
