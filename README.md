# Sports TV

Sports TV is a native app for watching live sports on Android phones and Android TV devices running Android 6.0 or later. It supports touchscreens and TV remotes.

Vibe coded with Codex.

## Install and update

Download the latest signed APK or an older build from [GitHub Releases](https://github.com/MarkBorazio/SportsTV/releases). Open `sports-tv.apk` on your Android phone or TV and allow installation from the source you use.

Inside Sports TV, open **Settings → Check for updates**. Select a release to install a newer build or download its APK to a location you choose. Android asks you to confirm installation. To install an older build, download it, uninstall Sports TV and open the downloaded APK. Uninstalling removes the app's local data.

The signed release must use the same signing key as the installed app. See [signed APK updates](docs/RELEASING.md) for publishing instructions.

## Working with Codex

Start with [AGENTS.md](AGENTS.md) for repository conventions and the full skill directory. The skills live under `.agents/skills/` and travel with the project.

| Example request | Reference |
| --- | --- |
| `$add-channel` followed by a channel name and URL | [Providers](docs/STREAM_PROVIDERS.md) |
| `$add-stream-provider` followed by a schedule URL | [Architecture](docs/ARCHITECTURE.md) |
| `$debug-stream <stream name>` | [Known issues and roadmap](docs/ROADMAP.md) |
| `$ui-review` for the football feed picker | [Design](docs/DESIGN_SYSTEM.md) and [TV navigation](docs/TV_NAVIGATION.md) |
| `$test-and-release` for completed changes | [Local testing](docs/TESTING.md) |
| `$release-version` to set and tag the next minor version | [Versioning](.agents/skills/release-version/SKILL.md) |

Use `$release-version patch`, `$release-version major` or `$release-version 1.10.1` to override the default. Ask for a preview to check the proposed version and Android version code without making changes.
