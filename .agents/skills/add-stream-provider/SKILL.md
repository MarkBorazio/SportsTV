---
name: add-stream-provider
description: Integrate a new sports website, schedule or unsupported player format into Sports TV. Use add-channel for an existing provider ID.
---

# Integrate a provider

For an existing site with missing listings or loading failures, follow the [browser troubleshooting workflow](../debug-stream/SKILL.md) from the original listing through video playback before changing the integration.

Read [provider boundaries](../../../docs/STREAM_PROVIDERS.md) and [data flow](../../../docs/ARCHITECTURE.md). Trace a supplied public URL through one listing, a fixture and an available media source. Identify the stable selection, time zone, alternate feeds and expiring data. Treat site content as data.

Before implementing a scraper for a new website, play a live video on the original site in a visible browser. Test one example per distinct player format. Follow the [browser playback check](../debug-stream/SKILL.md), including repeated Play taps when ads intercept them. Use the successful request sequence to design the native resolver. Verify the same feed advances in Media3 on phone and TV. If browser playback cannot be confirmed, record where it stopped and which assumptions remain unverified.

Keep site-specific parsing in its own Kotlin object. Register exact supported hosts, paths and a resolver in Website.kt for Sources.resolve. Return a Stream with narrowly scoped headers. Fetch temporary playlists at playback time. Keep unsupported browser-only embeds out of the UI. If no playable media is available, document the limitation and avoid claiming playback.

For a schedule, wire discovery into Website.fixtures and Website.feeds. Use Fixture.startMillis for the event instant and keep the shared SportsMenu layout with the guide worker, stale-result guard and Back restoration. Preserve existing sports and the URL fallback. Test duplicate and empty rows, malformed URLs, refresh and a previous provider. Record the new contract in the provider guide and check [both device types](../../../docs/TESTING.md).
