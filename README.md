# Sports TV

Android 6.0+ phone and TV player using AndroidX Media3 ExoPlayer. Open this directory in Android Studio with SDK 35 and JDK 17 or Android Studio's bundled JDK. Run the app or build with `sh gradlew assembleDebug`. The APK is in `app/build/outputs/apk/debug/`.

## Watching

Fox 501 opens on first launch. Tap the video for controls. On TV press Up with controls hidden, then OK for Browse. Menu opens the picker directly. Info opens the guide for the current sport. Down returns focus from Browse to playback controls.

On a channel or fixture, press Left to jump to the tabs or Right to reach Enter URL. Back returns from a feed list to its fixtures.

Choose a channel from the list. For a custom source, select **Enter URL** at the bottom of the menu. Paste an HTTPS HLS (.m3u8), MPEG-DASH (.mpd) or progressive media URL such as MP4. Choose Play stream to remember that address locally, or Fox 501 to restore the default. Avoid saving sensitive links on shared devices. Codec support depends on the device. Use direct manifests with recognizable extensions. Generic HTML pages, DRM license setup and custom login flows are unsupported.

## CricHD match guide

Choose **Browse → Cricket** to load the current match schedule (UTC) and channel pages from [CricHD](https://crichd.mobile/). Select a match or station to see the available feeds and languages. Select a feed to start native playback. Upcoming games may have no links yet. Retry checks the page again.

The main picker includes 23 bundled feeds from 21 channel pages, including the alternate Willow feeds. It works independently of the guide. The guide fetches the homepage and then just the selected listing. It recognizes Playsza watch links and ignores unrelated scripts, pop-ups and chat. Changes to the site markup may require updates to Guide.kt. Availability depends on the broadcaster and your network.

## Football

Select **Browse → Football** or press Info and choose the Football tab. Sports TV reads the [football schedule](https://crichd.sbs/schedule/football/) when opened and displays league names and kickoff times in the device time zone. Select a fixture to load its current HLS options. The player refreshes the selected feed from the match page on retry.

A listed server may reject playback or be offline before kickoff. Use **Match feeds** after a playback error to select another server. Only native feeds appear in this list. The native player does not execute website scripts.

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
