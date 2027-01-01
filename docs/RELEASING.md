# Signed APK updates

Settings checks the public MarkBorazio/SportsTV GitHub Releases page for releases containing `sports-tv.apk`. The newest appears first. Selecting a release downloads it to the app cache. Sports TV checks the package name, signing certificate and build number before handing it to Android. Android asks the user to allow installs from Sports TV and confirm the installation.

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

The workflow signs the APK with the configured key and publishes it to GitHub Releases. Its build number is 10000 plus the workflow run number. Keep the workflow and signing key consistent for subsequent releases.

Earlier debug APKs were signed by individual GitHub runners. Install the first signed build manually if Android reports a different signing key. This requires uninstalling the old app and removes its app data. Subsequent signed builds can update in place. The separate [debug workflow](../.github/workflows/publish-apk.yml) remains available for development and its APKs do not appear in the updater.
