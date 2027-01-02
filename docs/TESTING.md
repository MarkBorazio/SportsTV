For Settings navigation changes, verify the full-width destination in phone portrait and landscape and on TV. Check Back returns to Browse. With actual video playing, background the phone from both Browse and Settings and confirm PiP contains video. Expand PiP and check the previous screen returns.

# Testing Sports TV

Check Settings from Browse on phone and TV and confirm it is absent from the player overlay. Select a dark and a light preset, adjust each RGB slider, and verify the decimal and hexadecimal labels and preview. Confirm playback continues without a player restart when returning to the stream. Reopen the app to confirm persistence, verify focus contrast and restore the default preset afterward.

For phone PiP changes, background an actively playing stream, expand the PiP window, then enter PiP again and close it. Verify that no Sports TV audio playback remains after closing. For TV sidebar changes, use the remote to focus Exit and open its confirmation. Cancel should receive initial focus.

Follow the [emulator policy](../AGENTS.md#emulator-policy). Run relevant emulator checks by default unless the user asks to skip them. Select the emulator explicitly for connected tests. Physical TV testing still requires an explicit request for the current task. Local builds, JVM tests and lint can run independently.

Run from the repository root. Use the checked-in Gradle wrapper. The following shell setup uses Android Studio on macOS. Adjust paths for other installations.

```sh
export JAVA_HOME="/Applications/Android Studio.app/Contents/jbr/Contents/Home"
export ANDROID_HOME="$HOME/Library/Android/sdk"
export PATH="$ANDROID_HOME/platform-tools:$ANDROID_HOME/emulator:$PATH"
sh gradlew assembleDebug testDebugUnitTest lintDebug
emulator -list-avds
adb devices -l
```

Inspect the Gradle task output. NO-SOURCE means no tests ran. Review `app/build/reports/lint-results-debug.html` for warnings. If resource merging reports an internal incremental data error, repeat with the clean task before assembleDebug.

For a general ADB deployment, follow the [ADB deployment skill](../.agents/skills/deploy-adb/SKILL.md) to attempt both devices. For a TV-only installation, follow the [Android TV deployment skill](../.agents/skills/deploy-android-tv/SKILL.md).

## Devices

This development Mac has Medium_Phone_API_35 and SportsTV_API_34, a 1080p Android TV AVD. Use Android Studio Device Manager or start each missing device in its own terminal.

```sh
emulator -avd Medium_Phone_API_35
emulator -avd SportsTV_API_34
```

Run the following for each target. Replace the example serial with the one from adb devices. Confirm the AVD name and wait for sys.boot_completed to return 1 before installing. Use a test device, as the debug APK updates an existing installation.

```sh
serial=emulator-5554
adb -s "$serial" emu avd name
adb -s "$serial" shell getprop sys.boot_completed
adb -s "$serial" install -r app/build/outputs/apk/debug/app-debug.apk
adb -s "$serial" shell am start -W -n com.example.sportstv/.MainActivity
adb -s "$serial" shell input keyevent KEYCODE_MENU
mkdir -p app/build/previews
adb -s "$serial" exec-out screencap -p > "app/build/previews/$serial.png"
```

For TV confirm `adb -s "$serial" shell pm list features` includes android.software.leanback. Send individual KEYCODE_DPAD_UP, KEYCODE_DPAD_CENTER and KEYCODE_BACK events using the same input command. Check the screen after each transition. Test [the remote paths](TV_NAVIGATION.md) without a mouse.

## Regression matrix

| Change | Evidence to collect |
| --- | --- |
| Playback or provider | Cold start and retry. Verify moving frames over time, pause and resume, then change source. Record which real feeds were tested. |
| Guide | Open each sport, inspect times, open a fixture, return to the same row. Test missing feeds and switching tabs while loading. |
| Failure | Use a controlled unavailable source. Only recovery controls should appear. Restore a working feed and verify playback controls return. |
| UI | Capture phone portrait, phone landscape and TV. Inspect long names, current selection, focus, Back and exit confirmation. |
| Lifecycle | Rotate during playback. Background the app and confirm audio stops. Resume a file near its prior position and a live feed at the live window. |
| Documentation or skills only | Check local links, names, YAML and referenced commands. Device runs are only needed for affected runtime behaviour. |

Restore changed device settings and selections. Run `adb -s "$serial" shell am force-stop com.example.sportstv` and confirm `adb -s "$serial" shell pidof com.example.sportstv` returns no process. Leave shared emulators running and close emulators started solely for the test when safe. Keep screenshots, logs and APKs outside Git. Report the build result separately from stream availability.

## Guide and live checks

Build and install the app as above. Install the instrumented tests on the same emulator. Run GuideTest for offline checks covering parser agreement, rollover, daylight saving, duplicates and native link filtering.

```sh
sh gradlew assembleDebugAndroidTest
adb -s "$serial" install -r app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
adb -s "$serial" shell am instrument -w -e class com.example.sportstv.GuideTest com.example.sportstv.test/androidx.test.runner.AndroidJUnitRunner
```

PlaybackTest is opt-in. It loads real streams sequentially with muted audio and waits up to 12 seconds per source for a decoded frame. Run only on a test device with suitable network access. It fails if any feed fails. First-frame success does not establish sustained playback or audio quality.

```sh
adb -s "$serial" shell am instrument -w -e live yes -e class com.example.sportstv.PlaybackTest com.example.sportstv.test/androidx.test.runner.AndroidJUnitRunner
adb -s "$serial" logcat -d -s SportsTVTest:I
```

## Device snapshot

The phone API 35 and TV API 34 runs agreed on all 41 entries. Both produced 18 first frames and 23 playlist HTTP 404 responses. These are observations from one run. Recheck when availability matters. Willow now produced video on both emulators using its video-only profile. Audio was absent in the inspected segments.

| Provider | First frame | Playlist HTTP 404 |
| --- | --- | --- |
| CricHD | Fox 501 · Fox Cricket, A Sports HD, Astro Cricket, PTV Sports, Sky Cricket, Star Sports 1, Willow, Willow Cricket, Willow HD, Willow Xtra | CricLife 1, CricLife 2, CricLife 3 · Hindi, Geo Super, Sony Sports Ten 1, Sony Sports Ten 2, Sony Sports Ten 3 · Hindi, Sony Sports Ten 5, Star Sports 2, Star Sports Hindi, SuperSport Cricket, T Sports HD, Ten Sports |
| CricGo | A Sports HD, Astro Cricket, Fox 501 · Fox Cricket, PTV Sports, Sky Cricket, Star Sports 1, Willow Cricket, Willow Xtra | Geo Super, Sony Sports Ten 1, Sony Sports Ten 2, Sony Sports Ten 3 · Hindi, Sony Sports Ten 5, Star Sports 2, Star Sports Hindi, SuperSport Cricket, T Sports HD, Ten Sports |

## Rotation, menu and Cast

- On a phone, check the shared seek and settings controls, then rotate with Browse open and closed. Verify the closed player fills the landscape screen. Background playing video and confirm PiP continues, expand it, and check that paused playback does not enter PiP. On TV, verify the transport row and individual playback selectors with the remote. On both devices, verify equal button sizes, focus styling, 0.125× and 0.25× speeds, dialog Back placement, and that audio and subtitle selectors appear only for multiple supported tracks. Rotate during active playback, then rotate back while Browse is open. Check for one ExoPlayer initialization and no release until backgrounding. Confirm the entire frame remains visible beside the menu.
- Open a provider, select a channel and reopen Browse. Focus Refresh with the D-pad, activate it and confirm focus returns to that channel after sorting. Check a fixture and the top-level Channels list separately.
- On a phone with Play Services, open the Cast chooser. End-to-end handoff requires a receiver on the same network. Check play, pause, changing channels and disconnect on a real receiver before claiming Cast playback.
- While casting on a phone, wait longer than the normal controls timeout and tap the player. Verify the overlay stays visible. Open and close a playback selector and Browse, then disconnect and confirm normal overlay hiding resumes.

### LiveTV match playback

Set `FIXTURE` to a current LiveTV event URL. On an authorized device, select the event and a TVope broadcast through Browse. The optional instrumentation smoke test can also probe the published feed.

```sh
adb shell am instrument -w -e class com.example.sportstv.PlaybackTest#liveTvFeed \
  -e live yes -e fixture "$FIXTURE" -e feedNumber 1 \
  com.example.sportstv.test/androidx.test.runner.AndroidJUnitRunner
```

The smoke test waits for sustained video. It does not establish that Browse navigation works. Verify A-League and Premier League rows, including upcoming dates, separately. Check alternate servers on JustinTV, MainSports and VIPLeague. League.st uses a signed PHP HLS endpoint, so test MIME detection and a fresh mirror after a failed stream.

### FootyStreams live event

Run the same instrumentation command with `PlaybackTest#footyEvent`, `-e live yes` and `-e event` followed by the full FootyStreams event URL instead of the fixture and feed arguments. Add `-e sport Darts` to verify the event appears in the Darts guide before checking the first feed. Select a feed with `-e feedNumber 2` (one-based, defaults to 1). A WebPlayerOnly result means the embed was found without a playable native link.

### Screenshot evidence

For every run, record the emulator identity and save the actual app screen on each device. With ANDROID_SERIAL set, run these commands for each relevant state using a different STATE label. Include the fixture, selected feed and advancing playback or error in the evidence.

```sh
mkdir -p app/build/reports/screens
adb emu avd name
adb shell getprop ro.build.version.release
adb exec-out screencap -p > "app/build/reports/screens/${ANDROID_SERIAL}-${STATE}.png"
```

Review the images and link them in the results. Keep recordings, temporary addresses and test images out of source control.

## Provider sweep

On each emulator install both debug APKs. Set ANDROID_SERIAL explicitly. The opt-in audit opens the real activity, selects each unique source using the menu selection callback, and saves a screenshot and tab-separated report in app-private storage. It exercises network and media playback and may take several minutes. Repeat representative journeys manually through Browse, including D-pad navigation and two captures several seconds apart.

```sh
adb shell am instrument -w -e class com.example.sportstv.ProviderSweepTest -e audit yes com.example.sportstv.test/androidx.test.runner.AndroidJUnitRunner
mkdir -p app/build/reports
adb exec-out run-as com.example.sportstv tar -cf - files/audit > "app/build/reports/${ANDROID_SERIAL}-audit.tar"
```

Use `-e scope channels`, `-e scope events` or a Provider enum name to narrow the run. An optional `-e sourceFilter` selects labels by substring. Inspect the current TSV and referenced images. A passing instrumentation invocation means the audit completed. Only rows marked advanced had positive video width and at least 12 more rendered frames over at least 2.2 seconds, including new output at the last sample. This avoids false timeouts when the HLS window slides. Inspect failed and timeout rows in Brave. Run the longer frame tests for representative feeds.

Use `-e scope LIVELEAGUES` for all LiveLeagues listings. Add `-e samplePerSport yes` for a smoke test that loads each guide and checks only the first broadcast of the first non-future listing in each category. Report samples separately from full sweeps. Copy audit files before repeating the same scope.

Use `-e scope direct` for the channel-only providers. Add `-e providers TVSCLASSIC,NBACHANNEL` to restrict the run to those provider enum names. After a full sweep use `-e scope recheck` to retry timeouts with a 65-second deadline. This reads the previous all.tsv on the same installation. Use the source label to match across runs because capture numbers are local to a run. Recheck only sees feeds still listed.

Join each scope’s results to its `-routes.tsv` by image filename. Count each unique image once. Each step describes a resolver operation and can occur even when playback fails. Background availability, guide and fixture listing requests are excluded. The first decoded video and final result use separate captures when playback starts.

| Step | Meaning |
| --- | --- |
| DIRECT | Direct media, API or learned player request |
| CACHE | Reused a previously resolved playlist |
| INITIAL_HTML | First player discovery from markup |
| EMBED_HTML | Requested a Playsza HTML embed using a bundled, learned or newly discovered ID |
| HTML_FALLBACK | Returned to markup after a direct or cached route |
| HTML_RETRY | Repeated initial Playsza discovery after playback failed |

Count DIRECT followed by EMBED_HTML as a direct embed request that still needs HTML. Only a DIRECT step without HTML indicates fully direct playback resolution. Report how many distinct feeds attempted each route and how many advanced. Count a successful fallback only for an advancing result that used HTML_FALLBACK. Do not call a repeated cold lookup a direct-request fallback.

For counts from one scope, run this inside the extracted files/audit directory. The second column counts distinct attempts that used a step and the third counts those that reached advancing playback. A feed can contribute to more than one step.

```sh
scope=all
awk -F '\t' '
  NR == FNR { if (FNR > 1 && $2 != "same stream") status[$3]=$2; next }
  FNR > 1 && ($1 in status) {
    n=split($2, steps, ">")
    for (i=1; i<=n; i++) {
      step=steps[i]
      if (!seen[$1,step]++) {
        total[step]++
        if (status[$1]=="advanced") passed[step]++
      }
    }
  }
  END { for (step in total) print step, total[step], passed[step]+0 }
' "$scope.tsv" "$scope-routes.tsv"
```


Verify Browse opens to Providers without global tabs. Check that an empty guide still shows Live Now and Upcoming with empty messages. A scheduled event moves into Live Now at kickoff and leaves at the supplied end time. If only a start is published, a started event remains live while listed. Check midnight, noon and local date rollover. Confirm Unavailable remains bold red on dark and lime backgrounds.

## Catalogue review, 27 December 2026

A local audit checked all 55 bundled channels. It fetched the published player and manifest, then attempted video decoding with FFmpeg. The initial pass decoded 29 channels for three seconds. A second pass recovered five channels using a 24 frame check. FUEL TV and Tennis Channel required relaxed HLS extension checks in FFmpeg. This audit does not establish Android playback or programme identity.

| Provider | Decoded video | Manifest HTTP 404 after fresh resolution |
| --- | --- | --- |
| beIN SPORTS XTRA | beIN SPORTS XTRA en Español | — |
| CricGo | A Sports HD, Astro Cricket, Fox 501 · Fox Cricket, PTV Sports, Sky Cricket, Star Sports 1, Star Sports Hindi, Willow Cricket, Willow Xtra | Geo Super, Sony Sports Ten 1, Sony Sports Ten 2, Sony Sports Ten 3 · Hindi, Sony Sports Ten 5, Star Sports 2, SuperSport Cricket, T Sports HD, Ten Sports |
| CricHD | Fox 501 · Fox Cricket, A Sports HD, Astro Cricket, PTV Sports, Sky Cricket, Star Sports 1, Star Sports Hindi, Willow, Willow Cricket, Willow HD, Willow Xtra | CricLife 1, CricLife 2, CricLife 3 · Hindi, Geo Super, Sony Sports Ten 1, Sony Sports Ten 2, Sony Sports Ten 3 · Hindi, Sony Sports Ten 5, Star Sports 2, SuperSport Cricket, T Sports HD, Ten Sports |
| FloSports | FloHockey · Ice hockey, FloRacing · Motorsport | — |
| FUEL TV | FUEL TV AU | — |
| 30A Golf Kingdom | 30A Golf Kingdom | — |
| Horse TV | Horse TV · Equestrian | — |
| Lacrosse TV | Lacrosse TV | — |
| Monster Jam | Monster Jam | — |
| Rally.TV | Rally.TV | — |
| Red Bull TV | Red Bull TV, Red Bull TV AU | — |
| SPORT1 | SPORT1 · Germany | — |
| Tennis Channel | Tennis Channel NL | — |
| World Poker Tour | World Poker Tour | — |

The 21 missing manifests returned 404 again after reading the original Watch pages. Their player IDs matched the bundled mappings. No replacement IDs were established.

The guide review checked all 24 LiveLeagues sport listings and the nine FootyStreams routes. LiveLeagues had three empty listings. Of the remaining first broadcasts, 19 exposed the supported player markup and two, volleyball and snooker, lacked it. Other broadcasts on those two pages exposed the supported markup. FootyStreams had five empty routes, three first events without published player links, and one darts event with a player link. CricHD and CricGo each listed four fixtures, and the football schedule listed 170. The AFL API returned no events. These guide checks did not verify video playback.


## Specialist channel verification

The nine specialist channels were checked locally on 27 December 2026. Each HLS media sequence advanced across two requests and FFmpeg decoded at least 24 video frames. This establishes local decoding and playlist activity. Android playback, sustained event coverage and regional availability remain unverified. TG4 showed a rights notice on the sampled programme. Pickleball Now is marked as regional in the source index.


## General sports channel verification

On 27 December 2026, the added direct channels advanced their HLS media sequences and decoded at least 24 video frames locally. Scripps Sports Network and Ryz Sports Network advanced their sequences and decoded a downloaded media segment. Sampled pictures included soccer, tennis and college basketball. Mixed-sports channels change programmes, so these checks do not establish continuous baseball coverage. Android playback was not checked.


## LiveLeagues redirect recovery

On 27 December 2026, a basketball listing redirected some event URLs to the home page. Brave played the LG Sakers–Goyang Sono broadcast with advancing video frames for 12 seconds. The app-style request sequence also obtained a session and decoded 24 frames locally. The repaired request path retains guide and event referrers, follows bounded same-origin page redirects and reports persistent home redirects as expired listings. JVM tests cover redirect restrictions and retry delays. Android playback was not checked.


## Shared recovery checks

JVM tests cover secure redirect targets, origin changes, transient GET retries, Retry-After limits and media-load retry limits. Verify direct and provider streams separately on Android when device testing is authorized. Cast receivers use their own network stack.


## SBS GIF segments

On 27 December 2026, the Melbourne City–Auckland TNT Sports 2 UK selection returned three GIF segments. Their grayscale payloads passed gzip integrity checks after unescaping, and FFmpeg decoded 24 video frames from the first segment. The browser player did not advance during this check. JVM tests cover payload decoding and invalid data. An Android bitmap round-trip test was added and remains unrun on a device.


## Additional live broadcasters

On 27 December 2026, the eleven new broadcaster playlists advanced their media sequence over a 15-second interval and decoded locally with FFmpeg. The check covered the published linear feeds for ATG Live, TrillerTV 24/7, Fox Sports News, GLORY Kickboxing, PGA Tour, Racer Select, Sports First TV, SportsGrid, Trace Sport Stars, TSN The Ocho and Unbeaten. Programme schedules and regional access can change. Android playback and navigation remain unverified until an authorized device check.

For RGB picker checks, tap each D-pad direction and verify a single value change of one. Hold a direction and verify accelerated repeats. Check the blue default on upgrade and persistence of a later custom selection.

With video playing on TV, repeatedly move Left and Right across Play, Rewind and Forward without activating them. Check that focus stays on the intended control and the overlay remains stable.

For phone Browse layout changes, select a playing stream through Browse and capture portrait Browse with the video visible above it. Check the hamburger, full-screen Settings, and safe areas with a simulated cutout. Rotate with Browse open and closed and verify the entire video frame remains visible. Restore emulator rotation and cutout settings afterward.

Check portrait Browse with three-button system navigation and gesture navigation. Both system bars should remain visible while Browse is open, including after controls time out. Close Browse and rotate to landscape to check that the player controls use the available bottom space. Verify compact speed, audio and subtitle buttons follow the same availability rules as landscape.

With a simulated cutout, verify the video stays inside the safe area while Browse is open in both orientations. Check that landscape shows the whole frame. On a stream with selectable captions, verify they start off and can be enabled even when only one text track is available.

With Browse open in landscape, tap the video and verify the compact controls appear without closing Browse. Use play and a playback selector, then verify the menu stays open after the controls time out.

With a simulated cutout, check that player scrims and the Browse background extend to the screen edges while controls stay clear of the cutout. Scroll to the last Browse row. In portrait Browse, tap the video and check compact play, seek and playback settings controls. Open the color picker and verify the background dims black.

## Public debug APK downloads

The Publish debug APK workflow runs when its workflow file changes on main or when manually dispatched. It creates a public prerelease with a downloadable APK. The runner signs the debug build with its own key, so it may not update an existing installation signed with another key. Production updates require a stable signing key managed outside the repository.

For the phone orientation control, tap it in portrait and landscape, with Browse closed and open. Verify the player and Browse resize without restarting playback. Confirm the control is absent on TV.
