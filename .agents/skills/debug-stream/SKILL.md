---
name: debug-stream
description: Diagnose a Sports TV channel, fixture or manual URL that fails, stalls, expires or plays without video.
---

# Diagnose playback

Identify the affected source and device. Reproduce with [the test setup](../../../docs/TESTING.md). Compare a known working feed on the same device. Separate the following stages.

| Symptom | Check |
| --- | --- |
| Empty fixture | Listing markup, start time, supported hosts and feed filtering |
| Resolution failure | Stable ID, player page, embed and playlist extraction |
| HTTP error | Failing request type, status and whether a fresh selection still fails |
| Audio only or stall | Media3 error code, renderer, device codec support and segment availability |
| Retry or overlay issue | Generation checks, bounded automatic refresh, controller visibility and focus |

## Browser playback check

1. Open the original page in a visible browser, preferably the one the user reports working. Select the exact channel and server. Start observing network requests before pressing Play.
2. Many sites intercept the first few taps with ads or pop-ups. Close new ad tabs, return to the intended player and tap Play again a few times, pausing between attempts. Avoid ad links, downloads and permission prompts. Stop tapping when loading begins so another tap does not pause playback.
3. Confirm the intended video advances over several seconds using playback time and decoded frames. A loaded page, an ad or a successful playlist response alone cannot establish playback. If taps never reach the player, report the browser test as inconclusive.
4. Compare the browser and Media3 request sequence from server selection through session setup, playlist and media segments. Check which requests need headers, when links expire and whether segments need decoding. Record only redacted findings. Keep browser testing separate from native app playback.

## Native verification

For SBS use the matchFeed test. Check session resolution, manifest status, segment status and PNG unpacking separately.

Use process-scoped logcat only as needed. Redact full URLs, tokens and cookies. Compare a different broadcaster when available. A server rejection alone does not establish a parser bug. Keep retries bounded and preserve the provider’s access requirements.

If a fix is warranted, verify the original failure, manual recovery and a working control source. Report the last successful stage, confirmed cause or uncertainty, and any remaining provider dependency. Update [known issues](../../../docs/ROADMAP.md) when evidence changes.
