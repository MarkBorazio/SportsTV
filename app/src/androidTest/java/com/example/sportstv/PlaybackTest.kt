package com.example.sportstv

import androidx.media3.common.C
import androidx.media3.datasource.HttpDataSource
import androidx.media3.exoplayer.analytics.AnalyticsListener
import androidx.media3.exoplayer.source.LoadEventInfo
import androidx.media3.exoplayer.source.MediaLoadData
import java.io.IOException
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.video.PlaceholderSurface
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

// Explicit opt-in only. This test loads real media on the selected device.
@androidx.media3.common.util.UnstableApi
class PlaybackTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()

    @Test fun footyEvent() {
        val args = InstrumentationRegistry.getArguments()
        assumeTrue(args.getString("live") == "yes" && args.containsKey("event"))
        val page = requireNotNull(args.getString("event"))
        args.getString("sport")?.let { sport ->
            val listing = Provider.FOOTY.fixtures(sport)
            assertTrue("Event missing from $sport", listing.any { it.url == page })
        }
        val feeds = Provider.FOOTY.feeds(page)
        assertTrue("No advertised feed", feeds.isNotEmpty())
        val index = (args.getString("feedNumber")?.toInt() ?: 1) - 1
        require(index in feeds.indices) { "Requested feed missing" }
        val outcome = probe(Sources.resolve(feeds[index].url), 60L, sustained = true)
        assertTrue(outcome, outcome == "frame")
    }

    @Test fun matchFeed() {
        val args = InstrumentationRegistry.getArguments()
        assumeTrue(args.getString("live") == "yes" && args.containsKey("fixture"))
        val page = requireNotNull(args.getString("fixture"))
        require(Regex("""https://crichd\.sbs/live/[\w-]+/""").matches(page))
        val feed = requireNotNull(args.getString("feed")).also { require(it.isNotBlank()) }
        val channel = Provider.SBS.feeds(page).single { it.name.contains(feed, ignoreCase = true) }
        val outcome = probe(Sources.resolve(channel.url), 60L, sustained = true)
        assertTrue("${channel.name} | $outcome", outcome == "frame")
    }

    @Test fun firstFrame() {
        val args = InstrumentationRegistry.getArguments()
        assumeTrue(args.getString("live") == "yes")
        val shards = args.getString("parts")?.toInt() ?: 1
        val part = args.getString("part")?.toInt() ?: 0
        val from = args.getString("from")?.toInt() ?: 0
        require(from in channels.indices)
        require(part in 0 until shards)
        val timeout = (args.getString("seconds")?.toLong() ?: 12L).coerceIn(1L, 60L)
        val failures = mutableListOf<String>()
        channels.forEachIndexed { index, channel ->
            if (index < from || index % shards != part) return@forEachIndexed
            val outcome = try {
                probe(Sources.resolve(channel.url), timeout)
            } catch (e: Exception) {
                e.javaClass.simpleName
            }
            val line = "${channel.name} | $outcome"
            android.util.Log.i("SportsTVTest", line)
            if (outcome != "frame") failures.add(line)
        }
        assertTrue(failures.joinToString("\n"), failures.isEmpty())
    }

    private fun probe(stream: Stream, timeout: Long, sustained: Boolean = false): String {
        val context = instrumentation.targetContext
        val surface = PlaceholderSurface.newInstance(context, false)
        val done = CountDownLatch(1)
        var result = "timeout"
        var player: ExoPlayer? = null
        try {
            instrumentation.runOnMainSync {
                val engine = Playback.local(context, stream)
                player = engine
                // Record only the failed request type and status, never signed addresses.
                var loadError: String? = null
                engine.addAnalyticsListener(object : AnalyticsListener {
                    override fun onLoadError(
                        eventTime: AnalyticsListener.EventTime,
                        loadEventInfo: LoadEventInfo,
                        mediaLoadData: MediaLoadData,
                        error: IOException,
                        wasCanceled: Boolean
                    ) {
                        val stage = when (mediaLoadData.dataType) {
                            C.DATA_TYPE_MANIFEST -> "playlist"
                            C.DATA_TYPE_MEDIA -> "segment"
                            C.DATA_TYPE_DRM -> "key"
                            else -> "other"
                        }
                        val code = (error as? HttpDataSource.InvalidResponseCodeException)?.responseCode
                        loadError = "$stage ${code ?: error.javaClass.simpleName}"
                    }
                })
                engine.volume = 0f
                engine.setVideoSurface(surface)
                if (sustained) {
                    var firstUs = C.TIME_UNSET
                    var frames = 0
                    engine.setVideoFrameMetadataListener { timeUs, _, _, _ ->
                        if (firstUs == C.TIME_UNSET) firstUs = timeUs
                        if (++frames >= 120 && timeUs - firstUs >= 15_000_000L) {
                            result = "frame"
                            done.countDown()
                        }
                    }
                }
                engine.addListener(object : Player.Listener {
                    override fun onRenderedFirstFrame() {
                        if (sustained) return
                        result = "frame"
                        done.countDown()
                    }
                    override fun onPlayerError(error: PlaybackException) {
                        result = loadError ?: error.errorCodeName
                        done.countDown()
                    }
                })
                engine.setMediaItem(Playback.item(stream))
                engine.prepare()
                engine.play()
            }
            done.await(timeout, TimeUnit.SECONDS)
        } finally {
            instrumentation.runOnMainSync { player?.release() }
            surface.release()
        }
        return result
    }
}
