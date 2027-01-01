# Signed APK updates

Settings checks the public MarkBorazio/SportsTV GitHub Releases page for releases containing `sports-tv.apk`. The newest appears first. Selecting a release offers Install update and Download APK. Downloads are checked for integrity and cached privately. Install checks the package name, signing certificate and build number before opening Android’s installer. Download APK opens the Android file picker to save a copy. Android normally blocks in place downgrades. Save the older APK, uninstall Sports TV and install the saved APK manually. Uninstalling removes local app data.

## Set up signing once

Create a dedicated Android signing keystore outside the repository. Keep a secure backup of the keystore and passwords. Every future APK must use the same key. For example, run the following locally and choose a private path for the keystore.

```sh
export KEYSTORE_PATH="$HOME/sportstv-release.p12"
keytool -genkeypair -keystore "$KEYSTORE_PATH" -alias sportstv -keyalg RSA -keysize 4096 -validity 10000
```

Authenticate the GitHub CLI with access to manage repository Actions secrets, then set these repository secrets. Enter the passwords when prompted. The alias must match the key in the keystore.

```sh
base64 < "$KEYSTORE_PATH" | gh secret set SPORTSTV_KEYSTORE_BASE64 --repo MarkBorazio/SportsTV
gh secret set SPORTSTV_STORE_PASSWORD --repo MarkBorazio/SportsTV
gh secret set SPORTSTV_KEY_ALIAS --repo MarkBorazio/SportsTV
gh secret set SPORTSTV_KEY_PASSWORD --repo MarkBorazio/SportsTV
```

Run the [Publish signed APK workflow](../.github/workflows/publish-signed-apk.yml) from GitHub Actions or with the CLI.

```sh
gh workflow run publish-signed-apk.yml --repo MarkBorazio/SportsTV --ref main
```

The workflow signs the APK with the configured key and publishes it to GitHub Releases. The workflow chooses the next sequential build number from published signed releases. Android version codes retain an offset of 10000 for compatibility with the first signed installation. The app and release titles display build 1, 2, 3 and so on. Keep the signing key consistent for subsequent releases.

Earlier debug APKs were signed by individual GitHub runners. Install the first signed build manually if Android reports a different signing key. This requires uninstalling the old app and removes its app data. Subsequent signed builds can update in place. The separate [debug workflow](../.github/workflows/publish-apk.yml) remains available for development and its APKs do not appear in the updater.
