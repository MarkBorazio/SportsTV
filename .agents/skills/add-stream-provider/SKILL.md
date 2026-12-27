---
name: add-stream-provider
description: Add or audit Sports TV providers, discovery hierarchies and ExoPlayer routes. Use Brave to verify direct requests, HTML fallbacks and playback for every distinct feed on mobile and TV.
---

# Integrate a provider

Follow [token efficiency](../../../AGENTS.md#token-efficiency) and the [emulator policy](../../../AGENTS.md#emulator-policy). Use an emulator by default unless the user asks to skip it. Physical TV testing requires an explicit request for the current task. Device steps below apply to available, authorized targets. Group feeds by resolver and summarize coverage by outcome. Keep detailed results local.

Read [provider boundaries](../../../docs/STREAM_PROVIDERS.md) and [data flow](../../../docs/ARCHITECTURE.md). For existing failures also follow the [browser troubleshooting workflow](../debug-stream/SKILL.md).

Only add live event streams and linear TV. Channels may air recorded programmes between events. Exclude on-demand videos and replay libraries. For linear HLS, confirm that the media sequence advances across refreshes and the playlist has no end marker. For scheduled broadcasts, verify the event window and test an active match separately from an empty guide.

## Trace the working website

1. Start monitoring network requests in a visible Brave session before opening the homepage. Map the site's actual structure, which may include sports, competitions, guides, events, channels, languages or alternate servers in different orders. Record stable identifiers, pagination, refresh requests, time zones, empty states and when links appear.
2. Click through to a live video in each player family. Close advertising tabs, return to the original player and retry Play a few times if intercepted. Stop tapping once loading starts. Avoid ad links, prompts and downloads. Confirm the correct video advances for several seconds.
3. Compare initial responses with subsequent JSON, document fragments, session requests, playlists and media segments. Verify which requests work independently and which depend on earlier steps. Keep notes redacted. Never store browser cookies, credentials or signed media addresses in the repo.

## Implement direct requests first

Prefer a verified direct request for each independent step. Compare results with the site, including pagination and unavailable fixtures. When a direct route fails or its format changes, use a bounded fallback to the original published markup. When HTML is the only listing or player source, retain that parser and document the evidence. Do not invent URL patterns from a single example.

For a public linear broadcaster, use a direct catalogue entry when the published HLS URL is stable. Record logo provenance in [card-artwork.txt](../../../app/src/main/assets/card-artwork.txt). Verify the media sequence advances and a video track decodes. Keep regional variants distinct and omit session URLs or signed queries from bundled assets.

Register the provider in Provider.kt. Return stable selections and resolve temporary addresses at playback time. Detect the player by validated host, path and response format before choosing a resolver. Reuse existing Media3 handlers when compatible. Keep headers scoped to their destinations, and keep player scripts out of the app. Use the shared Browse stack, device-local times, refresh and focus restoration. Hide tabs when there is only one choice.

## Verify and iterate

1. Add fixtures for direct success, fallback, changed markup, empty listings and distinct servers. Demonstrate one advancing stream through Browse on each authorized device.
2. Run the [provider sweep](../../../docs/TESTING.md) for all available fixtures and channels on the authorized devices. Deduplicate identical sources while preserving alternate feeds. Record unlisted, unsupported, failed and untested cases separately.
3. For every playback failure, open that exact game, server and language in Brave. Compare the first differing request or decoding step. Fix the shared format where possible and repeat the affected cases plus a working control. If the browser also fails, report the stage and status.
4. Follow [test and release](../test-and-release/SKILL.md). For device runs, include screenshots of app navigation, advancing video and errors, plus per-device coverage and any remaining limitations. Document the provider contract and fallback behavior.

Record resolver branches with Resolution.Step and test the sequence. Keep route records free of addresses and request data. Follow the [audit procedure](../../../docs/TESTING.md) to report direct, cached, initial discovery, retries and fallback counts separately on the authorized devices. Verify alternative broadcaster identity during a scheduled event before claiming that the event picture was confirmed.

Verify player IDs separately for each origin before adding a stable mapping. Test a cold start, a stale mapping and a forced retry. Report the response format of direct requests. A direct request to an HTML embed still requires parsing and must remain visible in the audit.

For LiveLeagues, compare each numbered broadcast independently. Check the linked MLBBox baseball guide separately. Separate offline player responses, unsupported Android formats and advancing frames with unrelated programming. Verify session renewal across the provider refresh interval. The per-sport sample in [testing](../../../docs/TESTING.md) is a smoke check only.
