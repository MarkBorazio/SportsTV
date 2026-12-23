# Working on Sports TV

Sports TV is a native Android player for phones and Android TV. Start with [the architecture](docs/ARCHITECTURE.md) and the guide relevant to the change. Check the working tree before editing and preserve unrelated work.

## Product decisions

- Keep playback in Media3 ExoPlayer. Do not introduce WebViews, external match links or browser playback.
- Preserve all sports, existing channels and direct HTTPS playback when adding sources. Keep playback selections inside the catalogue and guides. Prefer verified direct requests with HTML fallback. Hide single tabs and show one Back destination per page. Persist stable provider identifiers and resolve temporary media links at playback time.
- Follow the [design system](docs/DESIGN_SYSTEM.md) and [remote navigation](docs/TV_NAVIGATION.md). Every action must work with touch and a D-pad. Hide player controls throughout errors and browsing.
- This is a public repository. Keep signing files, local SDK paths, credentials, signed playlists, raw provider pages and private logs out of commits.

## Task routing

- Use [$add-channel](.agents/skills/add-channel/SKILL.md) for a new entry on a supported source and [$add-stream-provider](.agents/skills/add-stream-provider/SKILL.md) for a new site or format.
- Use [$debug-stream](.agents/skills/debug-stream/SKILL.md) for missing or stale channels, guide loading problems, empty feed lists and playback faults. Trace the original website through to playing video even when the app fails before showing a player. Use [$ui-review](.agents/skills/ui-review/SKILL.md) for visual and navigation checks.
- Use [$test-and-release](.agents/skills/test-and-release/SKILL.md) for builds, device checks and delivery.
- Use [$release-version](.agents/skills/release-version/SKILL.md) to set the Android version and push its matching Git tag. Default to a minor SemVer bump. Ordinary pushes leave the version unchanged.

## Token efficiency

- Read only relevant files and sections. Search first, then inspect the matching code and its callers. Reuse verified findings. For long tasks, keep a short handoff with decisions, checks and remaining work.
- Filter logs and network traces at the source. Run builds and tests quietly, check exit codes and surface only relevant failures. Keep progress updates and final reports brief.
- Delegate only substantial independent tasks when authorized. Give each agent the smallest useful context and request a concise result. Avoid duplicate investigations.
- Reuse current browser evidence for the same source and failure. Repeat only when the evidence is incomplete, conditions change or a fix needs verification. Preserve requested coverage.

<a id="emulator-policy"></a>

## TV and emulator testing policy

Never test on a physical TV or TV box (including the SHIELD) unless the user explicitly requests physical TV testing for the current task. Never launch or use an emulator unless the user explicitly requests emulator testing for the current task. Permission for one does not cover the other. Use only the requested targets.

A TV-related change, a general request to run tests, an existing ADB connection or permission from a previous task does not count. This rule covers installs, app launches, remote input, screenshots, connected tests and scripts that might select these targets, including running emulators.

Default to focused local checks, JVM tests, builds and lint as appropriate. Authorized physical phones remain available for phone checks. If device checks are skipped, say so briefly and continue delivery. This policy applies to all skills and testing guides.

## Finishing work

Update the affected guides and skills in the same change when architecture, providers, controls or procedures change. Maintain [known issues](docs/ROADMAP.md) as evidence changes.

Follow [testing](docs/TESTING.md). Apply the TV and emulator testing policy above to phone and TV checks. For documentation alone validate links, commands and skill metadata. Distinguish an extracted URL from verified video playback. Report any unavailable checks.

The owner wants successful changes committed and pushed automatically to MarkBorazio/SportsTV on GitHub, normally on main. Respect later task-specific instructions. Review the staged diff, exclude unrelated changes, verify the remote and confirm the pushed SHA. Never force-push or overwrite divergent work. A review or question alone requires no commit.

For every device test, capture screenshots of the actual test results on each device. Link the evidence in the final report. Report the device or emulator name, device type and Android version. Keep screenshots local and outside Git. Never present an injected playlist or a video behind an open menu as proof that selecting a fixture works.
