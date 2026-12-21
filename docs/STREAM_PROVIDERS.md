# Stream providers

| Entry point | Stable selection | Resolution |
| --- | --- | --- |
| Bundled channels | Playsza player URL with channel ID | [Sources.kt](../app/src/main/java/com/example/sportstv/Sources.kt) reads the player and embed and extracts the literal HLS playlist without executing scripts. |
| [Cricket](https://crichd.mobile/) | A Playsza link from a fixture or channel | [Guide.kt](../app/src/main/java/com/example/sportstv/Guide.kt) reads the homepage and selected page. Parse the source date and clock as UTC. Display dates and times in the device zone. |
| [CricGo](https://cricgo.pro/) | Playsza.ru watch URL | The channel catalogue and event guide use the same resolver with separate provider origins. Parse ISO UTC countdowns. |
| [FootyStreams](https://www.footystreams.pk/) | Event URL | [FootyStreams.kt](../app/src/main/java/com/example/sportstv/FootyStreams.kt) checks for advertised media links and inspects up to four linked player pages. Script-only embeds are excluded. |
| [Football](https://crichd.sbs/schedule/football/) | Fixture URL with a feed key in the fragment | [Football.kt](../app/src/main/java/com/example/sportstv/Football.kt) converts timestamps to device time, reads named HLS options and reloads the fixture on retry. |
| Enter URL | User-entered HTTPS address | Direct HLS, DASH or progressive media goes to Media3. File extensions aid format detection. The address is saved locally. |

## Integration boundaries

The existing SBS football provider reads ondemand.st HLS entries pointing to messi.damitv.st. Browser-only embeds are omitted. A feed key can disappear if the provider rotates the underlying filename. Offer another feed when available. Some sports servers have returned HTTP 403 even with a valid listing.

The URL validator checks HTTPS, host and absence of embedded user credentials. It cannot guarantee playable media. Scope provider-specific headers to that provider. Keep discovery restricted to intended listing and player URLs. Ignore advertisements and arbitrary page scripts.

For a parser change, compare a populated page, an upcoming fixture with no links and a changed or malformed row. Preserve alternate languages and distinct servers while deduplicating identical selections. Keep sanitized examples free of expiring parameters. Verify actual playback using [the test matrix](TESTING.md).
