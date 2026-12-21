package com.example.sportstv

import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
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

    private fun probe(stream: Stream, timeout: Long): String {
        val context = instrumentation.targetContext
        val surface = PlaceholderSurface.newInstance(context, false)
        val done = CountDownLatch(1)
        var result = "timeout"
        var player: ExoPlayer? = null
        try {
            instrumentation.runOnMainSync {
                val http = DefaultHttpDataSource.Factory().setDefaultRequestProperties(stream.headers)
                val factory = DefaultMediaSourceFactory(context).setDataSourceFactory(http)
                val engine = ExoPlayer.Builder(context).setMediaSourceFactory(factory).build()
                player = engine
                engine.volume = 0f
                engine.setVideoSurface(surface)
                engine.addListener(object : Player.Listener {
                    override fun onRenderedFirstFrame() {
                        result = "frame"
                        done.countDown()
                    }
                    override fun onPlayerError(error: PlaybackException) {
                        result = error.errorCodeName
                        done.countDown()
                    }
                })
                engine.setMediaItem(MediaItem.fromUri(stream.url))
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
