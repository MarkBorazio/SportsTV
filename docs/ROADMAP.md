# Sports TV roadmap

These are follow-up candidates. Confirm priorities with the owner before starting new features.

## Known issues

- **FootyStreams darts.** The original Streamer player uses a browser session. The event also lists SPORT1 for scheduled coverage in German. Check the picture during the next live session and verify the broadcast schedule each season.

- **Football availability.** TNT Sports 2 UK and Sky Sport 2 NZ returned HTTP errors during initial testing. Fox Sports 2 USA and Movistar passed 15-second native playback checks on phone and TV after adding session resolution and PNG segment decoding. Recheck other servers individually. Keep alternate feed selection available when a server rejects playback.
- **Feed identity.** Football uses a playlist filename as its feed key. Check how retries behave when the provider changes that filename. Avoid silently switching broadcasters.
- **Provider changes.** The guide relies on HTML patterns. Extend the instrumented parser tests when a site changes its markup.
- **Physical TV checks.** Confirm remote navigation, overscan and decoder behaviour on a real TV or Shield in addition to the emulator.

## Possible improvements

- Favourite channels for quick access from the remote.

Move resolved items into the relevant [test cases](TESTING.md) or [provider notes](STREAM_PROVIDERS.md) and remove stale limitations.
