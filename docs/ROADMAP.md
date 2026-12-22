# Sports TV roadmap

These are follow-up candidates. Confirm priorities with the owner before starting new features.

## Known issues

- **FootyStreams darts.** The World Darts Championship played in Brave. Its Streamer embed requires a browser session and supplied no direct media link to either emulator. Both emulators still stop at the web player in Browse. A fresh playlist supplied separately from Brave played in Media3 for at least 15 seconds on the Android 14 TV emulator. The Android 15 phone emulator received HTTP 403 on the same playlist. Automatic playlist discovery and reliable phone access remain unresolved.

- **Football availability.** TNT Sports 2 UK and Sky Sport 2 NZ returned HTTP errors during initial testing. Fox Sports 2 USA and Movistar passed 15-second native playback checks on phone and TV after adding session resolution and PNG segment decoding. Recheck other servers individually. Keep alternate feed selection available when a server rejects playback.
- **Feed identity.** Football uses a playlist filename as its feed key. Check how retries behave when the provider changes that filename. Avoid silently switching broadcasters.
- **Provider changes.** The guide relies on HTML patterns. Extend the instrumented parser tests when a site changes its markup.
- **Physical TV checks.** Confirm remote navigation, overscan and decoder behaviour on a real TV or Shield in addition to the emulator.

## Possible improvements

- Favourite channels for quick access from the remote.

Move resolved items into the relevant [test cases](TESTING.md) or [provider notes](STREAM_PROVIDERS.md) and remove stale limitations.
