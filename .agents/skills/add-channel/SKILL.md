---
name: add-channel
description: Add or update a Sports TV channel using an existing resolver or direct HTTPS media link. Use add-stream-provider for a new website format.
---

# Add a channel

1. Check [provider support](../../../docs/STREAM_PROVIDERS.md) and [Sources.kt](../../../app/src/main/java/com/example/sportstv/Sources.kt). Compare the address and provider ID against existing entries, including alternate names.
2. For Playsza use `feed("Display name", "channel_id")`. For a stable public media address use `Channel("Display name", "https://…")`. Keep Fox 501 first unless the owner changes the default. Place new entries alphabetically and distinguish languages or alternate feeds.
3. If the URL is a fixture, temporary playlist or unfamiliar HTML player, determine its stable selection before editing. Do not put a signed address in the bundled list.
4. Update any affected catalogue counts in README. Check selection, title, switch away and back, relaunch and playback on both devices. Report the exact channel and verification level.
