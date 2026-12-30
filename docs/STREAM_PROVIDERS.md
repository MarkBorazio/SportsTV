# Stream providers

| Entry point | Stable selection | Resolution |
| --- | --- | --- |
| Bundled channels | Playsza player URL with channel ID | [Playsza.kt](../app/src/main/java/com/example/sportstv/Playsza.kt) reuses short-lived playlists from live checks for up to two minutes when expiry allows. A recently learned player ID takes precedence over the bundled mapping for 15 minutes. Unknown IDs, failed embeds and playback retries use the Watch document. |
| [Cricket](https://crichd.mobile/) | A Playsza link from a fixture or channel | [Guide.kt](../app/src/main/java/com/example/sportstv/Guide.kt) reads the homepage and selected page. Parse the source date and clock as UTC. Display dates and times in the device zone. |
| [CricGo](https://cricgo.pro/) | Playsza.ru watch URL | The channel catalogue and event guide use the same resolver with separate provider origins. Parse ISO UTC countdowns. |
| [FootyStreams](https://footystreams.st/) | Event URL (legacy www.footystreams.pk links remain supported) | [FootyStreams.kt](../app/src/main/java/com/example/sportstv/FootyStreams.kt) checks the published PlayerAIO links for native media and supported nested players. Relative PlayerAIO links can lead to Streamer embeds. Check up to four of these for advertised media. If only a web player is found, explain that limitation in Browse. |
| [LiveTV](https://livetv.sx/) | Event URL and published TVope server ID | [LiveTv.kt](../app/src/main/java/com/example/sportstv/LiveTv.kt) reads sport schedules and TVope broadcasts. Resolve the player configuration to a fresh HLS URL at playback. Other player types are excluded. |
| [League.st](https://league.st/) | Sport and match slug, then channel ID | [LeagueSt.kt](../app/src/main/java/com/example/sportstv/LeagueSt.kt) reads the structured schedule and requests a fresh channel configuration through the published mirrors. Retry starts with another mirror. |
| [JustinTV](https://justintv.me/), [MainSports](https://mainsports.im/), [VIPLeague](https://vipleague.gd/) | Event and published server URL | [SharedGuides.kt](../app/src/main/java/com/example/sportstv/SharedGuides.kt) and [VipLeague.kt](../app/src/main/java/com/example/sportstv/VipLeague.kt) parse their guides and server selectors. The shared LiveLeagues player resolver obtains the session. |
| Live broadcaster channels | Stable public HLS playlist | ATG Live, TrillerTV 24/7, Fox Sports News, GLORY Kickboxing, PGA Tour, Racer Select, Sports First TV, SportsGrid, Trace Sport Stars, TSN The Ocho and Unbeaten are separate provider cards. Their channel files use public linear playlists. The [IPTV-org sports directory](https://iptv-org.github.io/iptv/categories/sports.m3u) was used for discovery. Availability may vary by region. |

## CricHD and CricGo

The current Playsza Watch pages use `dembed.php` on playsza.st and `embedz.php` on playsza.ru. The resolver tries the published embed first and can fall back to the older `uembed.php` format on a 404. Watch is reread when a bundled ID is stale. Browser verification is reported when the provider challenges a native request.

The new CricHD player publishes a base64-encoded configuration for a same-origin session POST. The app reads the configuration, uses the returned HLS qualities and renews the selected playlist according to the session lifetime. A playback retry prefers the second published edge when available. Tokens and signed playlists remain in memory. The CricGo embed also supports the existing literal playlist format.

CricGo’s playsza.ru requests returned browser verification during the December 2026 check. The CricGo catalogue therefore also lists explicitly labelled CricHD alternatives for matching channels independently published by CricHD. Select one to use the CricHD source. Availability varies by channel.

## CricHD.is

[CricHD.is](https://crichd.is/) is a separate guide from the Playsza-based CricHD entry. Its home page publishes on-air matches and upcoming rows. The site also publishes score updates in `pulse.json`, but the app reads match titles, times and upcoming fixtures from the home page HTML. The app excludes results and resolves the match’s FreeCDN configuration when selected.

Include both on-air and paused broadcasts in Live now when the site supplies a Watch link. This keeps rain delays and session breaks visible while the provider continues to list the broadcast.

The match page publishes the channel and embed parameters. The embed supplies the CDN edge, playlist path and encoded key as literals. The small decoder in the referenced `newmips.js` removes one character at index 54. The app reads these values without executing scripts and keeps the resulting URL in memory. Refresh fetches a new configuration. Only the observed FreeCDN host and matching channel path are accepted.

Two live matches decoded 30 frames each using the native HLS URL during the December 2026 check. Brave also showed advancing video for the South Africa–England match. The rain-delayed Australia–New Zealand broadcast played on Android phone and TV emulators on December 30. The provider may change its format or restrict access.

## Classic and archive sports

The catalogue includes public linear streams that carry archive programming or repeat sports coverage. Programme schedules and geographic availability vary. These are live channels, so a particular classic game cannot be selected on demand.

| Channels | Coverage |
| --- | --- |
| [TVS Classic Sports](https://www.prlog.org/13009569-tvs-classic-sports-network-celebrates-50-years-as-non-broadcast-television-network.html), TVS Boxing, [TVS Turbo](https://www.pr.com/press-release/851080), TVS Women Sports | Mixed archives including college basketball, NASL soccer, boxing and racing. TVS Bowling remains available separately. |
| [7AFL](https://7plus.com.au/afl) | AFL coverage and discussion. Classic matches are not guaranteed at any particular time. |
| [RugbyPass TV](https://www.world.rugby/media-zone/advisory/1001046?lang=en) | Rugby programmes and match coverage, including archive material. |
| [NBA Channel](https://tubitv.com/live/400000116/nba-fast-channel), [NFL Channel](https://www.nfl.com/watch/nfl-channel-live), Top Rank Classics | Basketball, American football and boxing programming. |
| [CBS Sports Golazo Network](https://www.paramountpressexpress.com/paramount-plus/releases/?view=101931-cbs-sports-golazo-network-a-first-of-its-kind-free-247-streaming-network-in-the-us-dedicated-to-global-soccer-to-launch-april-11), UEFA Champions League | Soccer coverage and match replays. The UEFA channel carries selected competition programming. |

Public linear playlist addresses were discovered through the [IPTV-org sports directory](https://iptv-org.github.io/iptv/categories/sports.m3u) and a [public FAST channel index](https://gist.github.com/bbishop-ai/1f87ee1b73b83d7d8db8becf95b9ebb7). RugbyPass uses the [UK Pluto listing](https://publiciptv.com/channels/rugbypasstvuk). 7AFL was also listed in the [Australian stream directory](https://securitronlinux.com/radio-television-streams/nzau.php). The app opens the stable HTTPS playlist directly through Media3. Redirects are resolved at playback time. Artwork provenance is recorded in [card-artwork.txt](../app/src/main/assets/card-artwork.txt).

The December 2026 checks decoded video from each new playlist locally. TVS Classic showed archival basketball. The sampled 7AFL and RugbyPass pictures were studio or discussion programming. All 11 channels also rendered advancing video on the Android 15 phone and Android 14 TV emulators. The TV clock initially caused certificate failures. The affected channels passed after correcting the clock. A short decode does not establish continuous playback or the availability of a particular match.

## Cricket coverage

LiveTV’s published cricket category uses sport ID 41. JustinTV uses `guide/cricket`, MainSports uses `cricketstreams/live`, and VIPLeague uses `fixtures/cricket`. These guides resolve broadcast selections on demand through their existing native players. The latter three reported no cricket events during the December 2026 check.

[Cricket Gold](https://www.cricket.com.au/cricket-gold) is a separate linear channel with classic cricket and some live domestic coverage. Its public HTTPS playlist was found in the IPTV-org sports directory and decoded locally. The official Cricket Australia artwork is recorded in [card-artwork.txt](../app/src/main/assets/card-artwork.txt). Availability and live match coverage can vary.

For a LiveTV South Africa–England listing, two sampled TVope broadcasts decoded to the advertised cricket match. Another decoded to an unrelated football match. Select another broadcast if the picture does not match the listing. These checks do not establish Android playback or future availability.

## Shared HTTP recovery

[HttpRecovery.kt](../app/src/main/java/com/example/sportstv/HttpRecovery.kt) handles public GET retries and secure redirects for provider requests. Follow at most five redirects, remove the referrer when the origin changes, and never redirect requests carrying an Accept policy. Session POSTs retain their provider-specific handling. Media3 follows supported media redirects and [PlaybackLoadPolicy.kt](../app/src/main/java/com/example/sportstv/PlaybackLoadPolicy.kt) bounds retries for playlist and segment loads. The player can reopen any selected stream once after a recoverable failure. Recovery becomes available again after 30 seconds of resumed playback. Authentication and DRM requirements still apply.

## LiveLeagues

LiveLeagues and MLBBox requests retain the originating guide or event as the referrer. Public page GETs follow up to three same-origin redirects to provider pages. A redirect to the home page is retried when temporary and reported as a moved or ended listing if it persists. Redirects to other origins and session requests are never followed by this handler. The session GET may retry transient failures without following redirects.

Public LiveLeagues and MLBBox GETs retry temporary redirects, timeouts, connection interruptions and HTTP 408, 429, 500, 502, 503 or 504. Allow at most five attempts, with exponential backoff and a 12-second window for starting retries. Respect numeric Retry-After delays within that window. Never replay session POSTs. Keep provider format errors distinct from empty schedules and HTTP failures.

[LiveLeagues.kt](../app/src/main/java/com/example/sportstv/LiveLeagues.kt) mirrors the 24 sport cards at [LiveLeagues](https://liveleagues.st/). Baseball uses the linked [MLBBox guide](https://mlbbox.me/baseball-streams). HTML carries the schedules and broadcast choices. Untimed rows appear as channels. Timed rows use the published UTC offset and device-local display. The site gives no reliable end time, so refresh to remove finished events.

Store the numbered broadcast page. Resolve its current player form and embed on selection using the originating event as the referrer. A playback failure may refresh the selected stream once for an expired link, transient HTTP error, network failure or malformed manifest. Respect short numeric Retry-After delays and leave longer or date-based delays for manual retry. Session-backed feeds use a separate JSON request and renew on playlist reads at the provider’s requested interval. Treat the returned manifest as HLS even when the URL ends in .ts. The second player supplies DASH or HLS metadata and may supply a temporary ClearKey configuration for Android MediaDrm. Keep all session and licence data in memory. Never follow a redirect with those headers. An offline embed must remain distinguishable from an empty schedule.

Inspect the broadcast number as well as the event name when troubleshooting. Different numbered broadcasts may use different players or carry the same channel. Live TV programming can change while an event is off air. Verify the picture before claiming the advertised sport is playing.

## Australian rules

[Afl.kt](../app/src/main/java/com/example/sportstv/Afl.kt) pages through the official AFL broadcasting events JSON from the previous day to include matches already in progress. Only match video entries with a web Brightcove ID and valid broadcast times appear. The fixture stores the ID and UTC window. Expired selections are discarded at startup.

During that window, fetch the public player configuration and request playback metadata from Brightcove. Keep the policy in memory and disable redirects for that request. Only accept unencrypted live AFL HLS sources with zero duration on the expected CDN. No HTML fallback or replay search. Check the [official site](https://www.afl.com.au/) for a current free broadcast before testing through Browse. An empty off-season schedule is legitimate.

## Channel-only providers

Red Bull TV, FUEL TV, beIN SPORTS XTRA, Lacrosse TV, World Poker Tour, SPORT1, FloSports, Tennis Channel NL, Rally.TV, Horse TV, Monster Jam and 30A Golf Kingdom use stable HTTPS HLS entries found through the [IPTV-org sports index](https://iptv-org.github.io/iptv/categories/sports.m3u). These are individual public broadcasts, not complete copies of the websites. Availability and regional programming can change. The app does not fetch the index at runtime.

Register a channel-only Provider with a title and home URL. Add a JSON array of name and url fields under app/src/main/assets/channels using the lowercase enum name. Only catalogue URLs belong to the website. CDN prefixes may be shared between broadcasters. Never add session queries or credentials.

The World Darts Championship opens the labelled SPORT1 option immediately. Refresh the feed list or use Match feeds after a playback error to check the original event for extra published links. Any native alternatives found appear above SPORT1. This is [scheduled German coverage](https://www.sport1.de/news/darts-sport/pdc-darts-wm/2026/12/darts-wm-live-hier-gehts-zum-gratis-livestream-auf-sport1). Review broadcast rights each season. Do not redirect other darts events.

## Specialist channels

The following channels use published HTTPS HLS addresses from the [IPTV-org sports index](https://iptv-org.github.io/iptv/categories/sports.m3u) and [Ireland index](https://iptv-org.github.io/iptv/countries/ie.m3u). They need no HTML discovery. Keep the stable playlist address in the channel catalogue and resolve it through Media3.

| Priority | Channel | Coverage |
| --- | --- | --- |
| 1 | ACL Cornhole TV | Cornhole competitions and programmes |
| 2 | TG4 | Gaelic football and hurling when scheduled |
| 3 | Kabaddi 24x7 | Kabaddi |
| 4 | TVS Bowling Network | Bowling programming |
| 5 | Pickleball Now | Pickleball programming, regional availability |
| 6 | Strongman Champions League | Strongman |
| 7 | World of Freesports | Action and outdoor sports |
| 8 | ESPN8: The Ocho | Mixed sports |
| 9 | ACC Digital Network | College sports |

Each playlist advanced and decoded at least 24 video frames in the local check on 27 December 2026. Programme identity and Android playback were not verified for every stream. TG4 displayed a rights notice on the sampled programme. Its [sports schedule](https://dev.tg4.ie/en/irish-tv-schedule/live-sport/) identifies where each event is available. TG4 is a general channel and does not provide a dedicated Gaelic game feed. Pickleball Now is listed with regional restrictions. Check the current programme and territory before claiming event coverage.

The official [ACL schedule](https://www.iplaycornhole.com/event-schedule/find-the-acl/event-schedule) also lists event broadcasts on other platforms. Those events need a separate native source and were not added as direct channels.

## General sports channels

FIFA+ and FIFA+ Women, Fubo Sports Network, HBCU-GO Sports, NBC Sports NOW, Sportitalia Solocalcio, TyC Sports, Pac-12 Insider and Tennis Channel International use direct HTTPS playlists. The mixed and college sports networks carry changing schedules, including basketball and baseball. Their catalogue entries use a general sports icon because the current programme can vary.

Scripps Sports Network and Ryz Sports Network use the public Xumo channel ID in a playlist request. [Xumo.kt](../app/src/main/java/com/example/sportstv/Xumo.kt) derives that ID from the stable channel path at selection time. The catalogue stores no advertising identifiers or session parameters. Keep this handling limited to the recognized Xumo host and path.

The [IPTV-org directory](https://iptv-org.github.io/) and [Xumo channel directory](https://github.com/BuddyChewChew/xumo-playlist-generator) supplied candidate endpoints. Confirm the picture and advancing playlist before adding a channel. Availability and programme rights vary by territory. No dedicated MLB or NBA TV feed was verified for this addition.

## Integration boundaries

LiveTV lists live rows with a sport prefix and upcoming rows with a date and competition. Parse times using the published UTC offset. Its TVope player exposes a temporary HLS address in the embedded configuration. Keep that address in memory and scope the referrer to the player. Browser-only and peer-to-peer-only entries are omitted.

League.st provides match timestamps, duration and channel IDs in its published schedule. The channel API supplies the player address, which contains a temporary HLS configuration. Media3 receives an explicit HLS MIME type for the PHP endpoint. Alternate mirrors are tried on a failed lookup and on a playback retry.

JustinTV, MainSports and VIPLeague publish server selectors and use the same session format as LiveLeagues. Preserve each published server route. Resolve the session only when a server is selected. The common resolver validates the published player host and handles ClearKey or renewable HLS where required.

PngSegmentDataSource still supports wrapped PNG and GIF segments for compatible feeds. It passes ordinary media through and runs locally.

The URL validator checks HTTPS, host and absence of embedded user credentials. It cannot guarantee playable media. Scope provider-specific headers to that provider. Keep discovery restricted to intended listing and player URLs. Ignore advertisements and arbitrary page scripts.

For a parser change, compare a populated page, an upcoming fixture with no links and a changed or malformed row. Preserve alternate languages and distinct servers while deduplicating identical selections. Keep sanitized examples free of expiring parameters. Verify actual playback using [the test matrix](TESTING.md).

## Request boundaries

Visible Brave traces showed the cricket guides and event links in the initial documents. The player loads a Watch document followed by an embed that supplies the signed HLS URL inline. No independent playlist issuance endpoint appeared. [Playsza mappings](../app/src/main/assets/playsza.json) store the verified player identifiers by provider, including fixture-only feeds. They allow a single direct embed request on a cold start. The embed is still HTML. Only a valid cached playlist avoids both requests. Compare the ID and programme against Watch in Brave when updating these entries. A stale ID that still plays the wrong channel will not trigger an HTTP fallback.

FootyStreams serves its sport listings as documents. Use recognized player links directly when present on the event, and inspect published PlayerAIO wrappers for additional feeds. The Streamer browser session is separate from the direct SPORT1 alternative. Check the provider again for a standalone JSON or playlist route when its player changes.

## Maintaining a site

Register each site in [Provider.kt](../app/src/main/java/com/example/sportstv/Provider.kt). Supply its URL prefixes, sports, fixture loader, feed loader and stream resolver. The menu reads these capabilities. Keep shared formats in one parser, as CricHD and CricGo do with Playsza. Sources.resolve routes registered URLs and passes direct media through. Never execute player scripts.

[Catalog.kt](../app/src/main/java/com/example/sportstv/Catalog.kt) loads per-site JSON from [channels](../app/src/main/assets/channels/crichd.json) for providers with a player prefix. Each item has a display name and provider ID. Set videoOnly only when a stream advertises AAC without sending audio, as observed on Willow and both Astro Cricket entries. Remove that exception if real audio returns.

[Availability.kt](../app/src/main/java/com/example/sportstv/Availability.kt) limits checks to three workers and caches positive results for three minutes and others for one. Playlist checks do not guarantee successful decoding. HTTP 404 and 410 indicate missing playlists. Keep transient failures distinct from confirmed missing media. The default Cast receiver requests media independently of the phone's local HTTP headers.

Streamer playlists on indianservers.st subdomains are supported when published as direct media links. The playlist request uses the player origin. Media requests omit playlist headers. For 1×1 PNG wrappers the decoder reads 188-byte transport packets after IDAT and strips the IEND trailer. Session playlists are temporary and are excluded from playback preferences. The interactive Streamer embed does not expose a stable playlist in its HTML.

### FootyStreams player routes

[FootyPlayer.kt](../app/src/main/java/com/example/sportstv/FootyPlayer.kt) resolves recognized frames on selection. Verified Vivtops ESPN source 0 frames map to HLS directly. Other formats and retries use the Clappr configuration. StreamEC uses the published EmbedCenter renewal request with the original player document as fallback. SegmentListDataSource translates each refresh into a live HLS playlist and preserves sequence numbers and discontinuities. Both routes use PNG segment decoding in local Media3. These routes need active links and are not supported by standard Cast receivers.

A fixture may have no published links yet. Distinguish that case from inaccessible player pages and Streamer embeds without advertised media. Verify each new provider independently on phone and TV.

Feed discovery reads HTML attributes without assuming their order, case or quote style. Cricket feed labels may contain nested markup. Keep provider host and path validation in place when extending these parsers.

## Verification and completed events

CricHD and CricGo use Playsza. If a Watch or embed request returns a recognizable browser verification challenge, show the provider restriction and stop that resolution attempt. Native playback cannot complete an interactive browser challenge. Do not retain browser clearance data.

LiveTV can keep completed matches in its listings. When its event metadata explicitly reports EventCompleted and no supported broadcasts remain, show a finished-match message. An unrecognized page still reports a format error.

On 27 December 2026, normal Brave playback advanced decoded frames on one CricHD and one CricGo Watch page. Native requests to their Playsza hosts received verification challenges. A separate LiveTV Tenerife–Bilbao TVope feed played on the Android TV emulator. These observations do not establish availability for every channel.

## Provider labels

Provider cards show HTML for listings read from page markup, including JSON embedded in a page. AFL uses its broadcasting JSON API and is labelled API. Linear channels with a bundled stream address are labelled Direct. The label describes the listing or catalogue method and does not measure playback reliability.
