# Architecture

One Kotlin app module targets Android phones and TV. The manifest exposes the same activity through the standard and Leanback launchers. Touch is optional. See [build settings](../app/build.gradle.kts) for SDK and Media3 versions.

SportsApplication loads the persisted accent before views are created. Settings saves changes locally and restyles the player controls and Browse in place when the screen closes, keeping the active player attached. AccentTheme calculates contrasting foregrounds and readable accent text.

## From selection to playback

1. [SportsMenu](../app/src/main/java/com/example/sportstv/SportsMenu.kt) displays providers immediately. Sports loads fixtures on the guide executor. Provider selects the listing, feed and resolver functions. Guide normalizes provider timestamps to epoch milliseconds. FixtureTimes formats both date and time using the same device zone. Browse opens directly to Providers. Single-channel live TV providers open playback directly from Providers and show availability there. Other providers own their channel lists and sports guides. A request counter prevents a late result from replacing a newer tab. Returning from a fixture restores the cached list, scroll offset and focus.
2. [MainActivity](../app/src/main/java/com/example/sportstv/MainActivity.kt) saves the selected address and optional name in activity preferences. An explicit selection resets position and requests autoplay. Fixture playback uses the saved fixture title in the player header, including when the feed has a generic name. The first bundled channel is the fresh-install default.
3. The playback worker calls [Sources.resolve](../app/src/main/java/com/example/sportstv/Sources.kt). A Stream carries a media URL and per-source HTTP headers. The activity checks the playback generation before attaching a result on the UI thread.
4. Playback.local builds the Media3 player for both production and instrumentation. MainActivity connects the local player or a connected CastPlayer to PlayerView and requests audio focus. All local streams use a bounded Media3 load policy for playlist and segment failures. A recoverable HTTP, network, manifest or container failure permits one automatic reopening of the selected stream, including direct streams. A behind-live-window error first seeks the local player to its default live position and prepares it again. Respect bounded Retry-After delays. Manual Retry starts another attempt. Cast receivers control their own media requests.
5. The failure screen hides PlayerView and disables controls. Browse remains available. Selections with a fixture reference also offer Match feeds. Temporary FootyStreams media URLs are excluded from preferences. Restoring playback reattaches the player and controller.

## Lifecycle

Rotation and size changes resize the existing PlayerView and any visible menu without restarting playback. On phones, active local playback can enter Android picture-in-picture when the app is backgrounded. Hide the overlay in PiP and keep playing while the window is visible. On stop, release local playback even if Android still reports PiP mode. Dismissing PiP leaves playback paused on the next launch. Keep an active Cast session on other stops. For local playback remember pause state and on-demand position, invalidate pending playback and release the player. Live streams restart at their default position. Saved instance state handles activity recreation. On destroy, dismiss the menu and shut down both executors. Late guide results must also check dialog and activity lifetime.

Keep parsing in the [provider layer](STREAM_PROVIDERS.md). Keep UI, focus and lifecycle work on the main thread. The player and guide have independent request lifetimes.

[TvShelf](../app/src/main/java/com/example/sportstv/TvShelf.kt) lays out the same tagged children as the phone list. Status probes update badges in place. Reapply live-first ordering on entry or explicit refresh. Preserve the current anchor across schedule updates. A malformed response with no usable rows should suggest an app update. Keep network, offline and normal empty states separate.
