---
name: deploy-adb
description: Deploy Sports TV via ADB to both the owner's physical Android TV and phone whenever the owner requests an ADB deployment.
---

# Deploy via ADB

For a general request to deploy via ADB, always attempt both physical devices. If the owner explicitly requests only one device, deploy to that device.

| Device | Default ADB address |
| --- | --- |
| NVIDIA SHIELD Android TV | 192.168.1.179:5555 |
| Samsung phone | 192.168.1.236:32909 |

1. Check the working tree. Build the current debug APK once from the repository root with `sh gradlew -PlocalDevInstall=true assembleDebug`. Use the SDK and JDK environment in [Testing](../../../docs/TESTING.md). The local development package can coexist with the signed app.
2. Attempt `adb connect` for each address independently. Confirm `adb -s ADDRESS get-state` reports `device`. Check the model with `adb -s ADDRESS shell getprop ro.product.model` and the TV feature with `adb -s ADDRESS shell pm list features`. Confirm the address belongs to the intended device before installing. Never use an unqualified ADB target.
3. For each reachable device run `adb -s ADDRESS install -r app/build/outputs/apk/debug/app-debug.apk` and confirm `Success`. Continue with the other device if one fails. Preserve app data. Do not uninstall or clear data to resolve errors.
4. If a device is unreachable or is the wrong device, ask for its current IP and port. If authorization is pending, ask the owner to accept the ADB prompt. When the owner supplies a replacement address, update the corresponding default above and retry that device. Report the outcome for each device separately.
5. Launch the app only if requested. Keep screenshots and APKs outside Git.

Follow the [project instructions](../../../AGENTS.md) for emulator checks and physical device testing. An ADB installation request authorizes installation on the requested devices.
