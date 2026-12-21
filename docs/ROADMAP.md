# Sports TV roadmap

These are follow-up candidates. Confirm priorities with the owner before starting new features.

## Known issues

- **Football availability.** TNT Sports 2 UK and Sky Sport 2 NZ returned HTTP errors during initial testing. Verify an active fixture through first frame and sustained playback on both devices. Keep alternate feed selection available when a server rejects playback.
- **Feed identity.** Football uses a playlist filename as its feed key. Check how retries behave when the provider changes that filename. Avoid silently switching broadcasters.
- **Provider changes.** The guide relies on HTML patterns. Add sanitized parser tests covering duplicate links, missing times, upcoming fixtures and markup changes.
- **Physical TV checks.** Confirm remote navigation, overscan and decoder behaviour on a real TV or Shield in addition to the emulator.

## Possible improvements

- Search or favourites if long lists become hard to navigate.
- Consistent local time display across sports, with explicit time-zone labels.

Move resolved items into the relevant [test cases](TESTING.md) or [provider notes](STREAM_PROVIDERS.md) and remove stale limitations.
