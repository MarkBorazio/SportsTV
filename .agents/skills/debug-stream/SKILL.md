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

For SBS use the matchFeed test. Check session resolution, manifest status, segment status and PNG unpacking separately.

Use process-scoped logcat only as needed. Redact full URLs, tokens and cookies. Compare a different broadcaster when available. A server rejection alone does not establish a parser bug. Keep retries bounded and preserve the provider’s access requirements.

If a fix is warranted, verify the original failure, manual recovery and a working control source. Report the last successful stage, confirmed cause or uncertainty, and any remaining provider dependency. Update [known issues](../../../docs/ROADMAP.md) when evidence changes.
