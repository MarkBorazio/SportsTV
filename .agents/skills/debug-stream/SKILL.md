---
name: debug-stream
description: Diagnose missing or stale channels, broken schedules, empty fixtures, feed discovery errors and streams that fail to load or play.
---

# Diagnose discovery and playback

Follow [token efficiency](../../../AGENTS.md#token-efficiency) and the [emulator policy](../../../AGENTS.md#emulator-policy). Use an emulator by default unless the user asks to skip it. Physical TV testing requires an explicit request for the current task. Device steps below apply to available, authorized targets. Filter traces to the failing stage. Reuse a current browser trace of the same event and server when it already shows the failure. Repeat only missing or changed steps.

Identify the affected source and device. Reproduce with [the test setup](../../../docs/TESTING.md). Compare a known working feed on the same device. Separate the following stages.

| Symptom | Check |
| --- | --- |
| Missing channels or guide entries | Compare the rendered list and listing requests with app pagination, parsing, filters and cached results |
| Empty fixture | Listing markup, start time, supported hosts and feed filtering |
| Resolution failure | Stable ID, player page, embed and playlist extraction |
| HTTP error | Failing request type, status and whether a fresh selection still fails |
| Audio only or stall | Media3 error code, renderer, device codec support and segment availability |
| Retry or overlay issue | Generation checks, bounded automatic refresh, controller visibility and focus |

## Browser playback check

Run this check for every website loading or playback issue, including existing providers and failures before the app displays any channels.

1. Start recording network activity in a visible browser before opening the source website. Use Brave by default and also check the browser the user reports working. Navigate from the original channel list or schedule through the affected sport, event, Watch link and server. Follow the actual controls through to Play, even when the reported problem is an empty list. If the item is missing on the site, record that and play a comparable live item on the same provider as a separate control.
2. Many sites intercept the first few taps with ads or pop-ups. Close new ad tabs, return to the intended player and tap Play again a few times, pausing between attempts. Avoid ad links, downloads and permission prompts. Stop tapping when loading begins so another tap does not pause playback.
3. Confirm the intended video advances over several seconds using playback time and decoded frames. A loaded page, an ad or a successful playlist response alone cannot establish playback. If taps never reach the player, report the browser test as inconclusive.
4. Compare each browser step with the app, starting with listing responses and rendered rows. Trace selection IDs, redirects, nested players, session setup, playlist and media segments. Check which requests need headers, when links expire and whether segments need decoding. Record only redacted findings. Keep browser testing separate from native app playback.
5. Find the first point where the app diverges from the working browser flow. Use that evidence to fix the corresponding discovery, resolver or playback code and add a regression test. If the browser cannot play the target, report the last verified step and continue testing what can be reproduced. Avoid inferring that a stream is offline from an empty app list.

## Native verification

Repeat the original journey on both phone and TV. Verify the affected item appears, selects the intended feed and plays advancing video. Report listing recovery and playback results separately.

For FootyStreams use footyEvent with the sport and event arguments to check the guide before playback. Report a direct playlist test separately from opening the listing. Wrapped media can require local segment decoding.

For LiveTV use the liveTvFeed test with a current fixture URL. Check session resolution, manifest status and segment decoding separately. For shared-player guides, verify each published server independently.

Use process-scoped logcat only as needed. Redact full URLs, tokens and cookies. Compare a different broadcaster when available. A server rejection alone does not establish a parser bug. Keep retries bounded and preserve the provider’s access requirements.

If a fix is warranted, verify the original failure, manual recovery and a working control source. Report the last successful stage, confirmed cause or uncertainty, and any remaining provider dependency. Update [known issues](../../../docs/ROADMAP.md) when evidence changes.

Join each device’s route report to its playback results by image. Separate initial HTML, HTML retries and direct-request fallbacks. Check timeouts again with the recheck scope. Treat a linear broadcaster outside its scheduled session as channel playback only.
