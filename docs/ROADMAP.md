# Sports TV roadmap

These are follow-up candidates. Confirm priorities with the owner before starting new features.

## Known issues

- **LiveLeagues.** Both Fox AFL TV broadcasts reported offline during checks. Verify channel identity during an AFL broadcast. WWE Network, SA Horse Racing and NASCAR Racehub also returned offline players. Some NBA HLS sources lacked compatible Android DRM signalling. Try another numbered broadcast. Sky Sports F1 showed darts during testing. Confirm event identity independently of frame counts.

- **AFL.** The schedule returned zero fixtures on both emulators. Test a match through Browse during a free web broadcast. Inactive Brightcove metadata alone does not establish match playback.

- **Astro Cricket.** Both providers currently advertise AAC without delivering audio packets. The video-only profile avoids a startup stall. Retest with audio if the broadcaster restores it.

- **FootyStreams darts.** The original Streamer player uses a browser session. The event opens scheduled SPORT1 coverage in German. Refresh the feed list to check for newly published native links. Both emulators showed tournament footage via SPORT1. Whether the session was live or a replay was unverified. Verify the broadcast schedule each season.

- **Football availability.** Sky Sport 2 NZ returned HTTP errors during initial testing. Fox Sports 2 USA and Movistar passed 15-second native playback checks on phone and TV. TNT Sports 2 UK supplied decodable GIF-wrapped segments during the latest check. Android playback of the GIF path remains unverified. Keep alternate feed selection available when a server rejects playback.
- **Feed identity.** Football uses a playlist filename as its feed key. Check how retries behave when the provider changes that filename. Avoid silently switching broadcasters.
- **Provider changes.** The guide relies on HTML patterns. Extend the instrumented parser tests when a site changes its markup.
- **Physical TV checks.** Confirm remote navigation, overscan and decoder behaviour on a real TV or Shield in addition to the emulator.

- **Catalogue availability, 27 December 2026.** A local review decoded 34 of 55 bundled channels. The other 21 cricket entries returned manifest 404s after fresh Watch resolution with unchanged player IDs. See the [catalogue review](TESTING.md#catalogue-review-27-december-2026) for channel names and scope. Recheck when the providers restore their feeds.
- **LiveLeagues player markup.** The first volleyball and snooker broadcasts lacked the supported player markup during the guide review. Other numbered broadcasts exposed it. Browser playback for those first broadcasts remains unverified.

## Possible improvements

- Favourite channels for quick access from the remote.

Move resolved items into the relevant [test cases](TESTING.md) or [provider notes](STREAM_PROVIDERS.md) and remove stale limitations.
