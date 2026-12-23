# Sports TV

Sports TV is a native app for watching live sports on Android phones and Android TV devices running Android 6.0 or later. It supports touchscreens and TV remotes.

Vibe coded with Codex.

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
