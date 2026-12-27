---
name: add-channel
description: Add or update a Sports TV channel using an existing resolver or direct HTTPS media link. Use add-stream-provider for a new website format.
---

# Add a channel

Follow [token efficiency](../../../AGENTS.md#token-efficiency) and the [emulator policy](../../../AGENTS.md#emulator-policy). Use an emulator by default unless the user asks to skip it. Physical TV testing requires an explicit request for the current task. Device steps below apply to available, authorized targets. Check the changed entry and reuse existing provider evidence where it still applies.

For an existing site with missing listings or loading failures, follow the [browser troubleshooting workflow](../debug-stream/SKILL.md) from the original listing through video playback before changing the integration.

1. Check [provider support](../../../docs/STREAM_PROVIDERS.md) and [channel data](../../../app/src/main/assets/channels/crichd.json). Compare the address and provider ID against existing entries, including alternate names.
2. For Playsza add a name and stable ID to the appropriate site JSON file. For a new address format check Provider and Catalog first. Keep Fox 501 first unless the owner changes the default. Place new entries alphabetically and distinguish languages or alternate feeds.
3. If the URL is a fixture, temporary playlist or unfamiliar HTML player, determine its stable selection before editing. Do not put a signed address in the bundled list.
   For a new website or unfamiliar player, follow [provider integration](../add-stream-provider/SKILL.md) and verify video playback on the source site before choosing a resolver.
4. Update any affected catalogue counts in README. Check selection, title, switch away and back, relaunch and playback on the authorized devices. Report the exact channel and verification level.
