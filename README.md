# Sports TV

Android 6.0+ phone and TV player using AndroidX Media3 ExoPlayer. Open this directory in Android Studio with SDK 35 and JDK 17 or Android Studio's bundled JDK. Run the app or build with `sh gradlew assembleDebug`. The APK is in `app/build/outputs/apk/debug/`.

## Watching

Fox 501 opens on first launch. Tap the video for controls. On TV press Up with controls hidden, then OK for Browse. Menu opens the picker directly. Info opens Sports. Down returns focus from Browse to playback controls.

On a channel or fixture, press Left to jump to the tabs or Right to reach Enter URL. Back returns from a feed list to its fixtures.

Choose a channel from the list. For a custom source, select **Enter URL** at the bottom of the menu. Paste an HTTPS HLS (.m3u8), MPEG-DASH (.mpd) or progressive media URL such as MP4. Choose Play stream to remember that address locally, or Fox 501 to restore the default. Avoid saving sensitive links on shared devices. Codec support depends on the device. Use direct manifests with recognizable extensions. Generic HTML pages, DRM license setup and custom login flows are unsupported.

## Browse

- **Channels** lists 41 feed URLs for 23 channels. The 18 CricGo alternatives are marked separately and can share an upstream server with the original.
- **Sports** lists cricket, football, basketball, NFL, Formula 1, MotoGP, UFC, rugby, darts and Other. Pick a sport, fixture and available broadcaster. All fixture clocks and dates use the device time zone. A dash means the provider supplied no usable start time.
- **Search** filters bundled channel names, including mirrors. Enter URL stays at the bottom.

The [CricHD directory](https://crichd.lc/) points to CricHD, CricGo and FootyStreams. The crichd.pk link leads to the same FootyStreams site. The existing CricHD SBS football guide remains available. Listings refresh when opened. Some sports have no events between rounds. A schedule listing does not guarantee a playable feed. Some links only appear near kickoff or require a browser. Sports TV only offers native sources.

See [provider notes](docs/STREAM_PROVIDERS.md) for formats and [device testing](docs/TESTING.md) for playback results.

## Adding channels

Append a `Channel("Display name", "https://…")` entry to `channels` in [Sources.kt](app/src/main/java/com/example/sportstv/Sources.kt). The first entry is the default. Use stable public URLs only. Never commit private tokens or signed playback links. New player websites may need their own resolver.

## Source maintenance

Sources.kt passes direct links through and handles playsza.st/player.php links separately. It reads the channel ID and the embed's literal HLS URL on each start or retry. It never runs page scripts. If the provider changes its HTML or requires additional session data, update Sources.resolve and verify with a fresh launch. Keep temporary playlist URLs out of source control.

## Smoke test

1. Launch and check that Fox 501 advances with controls hidden.
2. Pause, rotate the phone and resume. Background the app and check that sound stops.
3. On TV check Up, OK, Down, media keys and Back.
4. Try direct HLS, DASH and MP4 links. Relaunch to check selection persistence.
5. Try a broken link, then use Channels to restore Fox 501.

## Working with Codex

Start with [AGENTS.md](AGENTS.md) for repository conventions and the full skill directory. The skills live under `.agents/skills/` and travel with the project.

| Example request | Reference |
| --- | --- |
| `$add-channel` followed by a channel name and URL | [Providers](docs/STREAM_PROVIDERS.md) |
| `$add-stream-provider` followed by a schedule URL | [Architecture](docs/ARCHITECTURE.md) |
| `$debug-stream SuperSport Cricket` | [Known issues and roadmap](docs/ROADMAP.md) |
| `$ui-review` for the football feed picker | [Design](docs/DESIGN_SYSTEM.md) and [TV navigation](docs/TV_NAVIGATION.md) |
| `$test-and-release` for completed changes | [Local testing](docs/TESTING.md) |
