# Sports TV

Android 6.0+ phone and TV player using AndroidX Media3 ExoPlayer. Open this directory in Android Studio with SDK 35 and JDK 17 or Android Studio's bundled JDK. Run the app or build with `sh gradlew assembleDebug`. The APK is in `app/build/outputs/apk/debug/`.

## Watching

Fox 501 opens on first launch. Tap the video for controls. On TV press Up with controls hidden, then OK for Browse. Menu opens the picker directly. Info opens Sports. Down returns focus from Browse to playback controls.

On a channel or fixture, press Left to reach the tabs or the Back control. Back returns one level at a time. During playback, Back hides visible controls. With controls hidden, Back opens the TV menu or backgrounds the app on mobile. Choose Exit in the TV sidebar to confirm exit.


## Browse

Open **Browse** and choose a provider. CricHD and CricGo offer channels and cricket fixtures. CricHD SBS offers football. FootyStreams offers football, basketball, NFL, Formula 1, MotoGP, UFC, rugby, darts and other events.

**LiveLeagues** includes all 24 sports categories, including Aussie Rules, darts, baseball and motorsports. Choose a sport, then a channel or scheduled game and a numbered broadcast. If a feed is offline, use **Match feeds** to try another. The provider sometimes lists channels between broadcasts, including Fox AFL TV.

**AFL → Australian Rules** shows scheduled web broadcasts from the AFL, including state league matches when available. Feeds open during the broadcast window. Coverage depends on what the AFL publishes and does not include every premiership game.

**FloSports** has FloHockey and FloRacing. Tennis Channel NL, Rally.TV, Horse TV, Monster Jam and 30A Golf Kingdom are also available as live TV. These channels can air recorded programmes between events. Sports TV excludes on-demand and replay libraries.

Red Bull TV, FUEL TV, beIN SPORTS XTRA, Lacrosse TV, World Poker Tour and SPORT1 open straight to channels. Select a provider to see its channels or sports.

World Darts Championship offers SPORT1’s German linear channel under FootyStreams → Darts. Check the [broadcast schedule](https://www.sport1.de/tv-programm) before watching. Other programmes air between sessions. Refresh the match feed list to look for additional native feeds on the original event page.

The channel list checks playlist availability without starting video decoders. Live entries sort first, unknowns next and unavailable entries last. Status is a snapshot. Retry remains available. Fixture dates and times use the device zone.

Browse remembers the last page and visible row during the activity session. Use the circular arrow to clear cached checks and reload the current view. Other guide pages load fresh when visited. The menu keeps the same selection when it still exists. On landscape phones the video fits alongside the menu.

The [CricHD directory](https://crichd.lc/) points to CricHD, CricGo and FootyStreams. The crichd.pk link leads to the same FootyStreams site. The existing CricHD SBS football guide remains available. Listings refresh when opened. Some sports have no events between rounds. A schedule listing does not guarantee a playable feed. Some links only appear near kickoff or require a browser. Sports TV only offers native sources.

See [provider notes](docs/STREAM_PROVIDERS.md) for formats and [device testing](docs/TESTING.md) for playback results.

## Cast and rotation

On compatible Android phones, tap the Cast icon next to Browse to choose a Google Cast receiver on your network. The receiver fetches the URL directly. Some feeds require headers or codecs the standard receiver cannot use. Local playback stays available without Play Services. Turning the phone keeps the current player, pause state and position.

## Adding channels and providers

Edit [CricHD](app/src/main/assets/channels/crichd.json) or [CricGo](app/src/main/assets/channels/cricgo.json) using stable channel IDs. The first CricHD entry is the default. See [provider maintenance](docs/STREAM_PROVIDERS.md) for the provider registry, parsing and playback contracts.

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
| `$release-version` to set and tag the next minor version | [Versioning](.agents/skills/release-version/SKILL.md) |

Use `$release-version patch`, `$release-version major` or `$release-version 1.10.1` to override the default. Ask for a preview to check the proposed version and Android version code without making changes.

On TV, browse using the four directional buttons. Browse fills the screen. Move horizontally through cards or vertically between rows. Left from the first card opens the sidebar controls. Right returns to the cards. Channel availability updates in place. Refresh reorders live channels first and keeps your selection when possible.

The TV sidebar offers Back, Refresh and Back to video. For providers with both channels and events, scroll below the channels to find match guides. A pulsing red dot identifies the current selection.
