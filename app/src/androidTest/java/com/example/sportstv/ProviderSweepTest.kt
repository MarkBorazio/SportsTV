package com.example.sportstv

import android.graphics.Bitmap
import android.os.SystemClock
import androidx.media3.exoplayer.ExoPlayer
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import java.util.concurrent.Executors
import org.junit.Assume.assumeTrue
import org.junit.Test

/** Opt-in device audit. A result is recorded per stable source, with no network URLs. */
@androidx.media3.common.util.UnstableApi
class ProviderSweepTest {
    private val inst = InstrumentationRegistry.getInstrumentation()
    private val args = InstrumentationRegistry.getArguments()
    private val folder by lazy { File(inst.targetContext.filesDir, "audit").apply { mkdirs() } }
    private val seen = mutableMapOf<String, String>()

    @Test fun audit() {
        assumeTrue(args.getString("audit") == "yes")
        val scope = args.getString("scope") ?: "all"
        require(scope in setOf("all", "channels", "events", "direct", "recheck") ||
            Provider.entries.any { it.name == scope })
        val retry = if (scope == "recheck") {
            val rows = File(folder, "all.tsv").readLines().drop(1).map { it.split('\t') }
            val keys = rows.filter { it[1] == "timeout" }.map { it[2] }.toSet()
            rows.filter { it[2] in keys }.map { it.first() }.toSet()
        } else emptySet()
        val prefs = inst.targetContext.getSharedPreferences("MainActivity", 0)
        val original = prefs.all.filterValues { it is String }
        val pool = Executors.newFixedThreadPool(3)
        val report = File(folder, "$scope.tsv")
        val routes = File(folder, "$scope-routes.tsv")
        routes.writeText("image\tsteps\n")
        report.writeText("source\tstatus\timage\n")
        try {
            ActivityScenario.launch(MainActivity::class.java).use { activity ->
                fun check(item: Channel, label: String, parent: Channel? = null) {
                    if (scope == "recheck" && label !in retry) return
                    if (args.getString("sourceFilter")?.let { !label.contains(it, true) } == true) return
                    seen[item.url]?.let { key ->
                        report.appendText("$label\tsame stream\t$key.jpg\n")
                        return
                    }
                    val key = "$scope-${seen.size + 1}"
                    seen[item.url] = key
                    activity.onActivity { it.select(item.url, item.name, parent) }
                    val end = SystemClock.elapsedRealtime() + if (scope == "recheck") 65000 else 35000
                    fun capture(suffix: String) {
                        val shot = inst.uiAutomation.takeScreenshot() ?: return
                        try {
                            File(folder, "$key$suffix.jpg").outputStream().use {
                                shot.compress(Bitmap.CompressFormat.JPEG, 82, it)
                            }
                        } finally {
                            shot.recycle()
                        }
                    }
                    // CurrentPosition is relative to a sliding HLS window. Count actual output.
                    var decoder: androidx.media3.exoplayer.DecoderCounters? = null
                    var firstFrames = 0
                    var lastFrames = 0
                    var start = -1L
                    var result = "timeout"
                    while (SystemClock.elapsedRealtime() < end) {
                        Thread.sleep(400)
                        val waiting = start < 0
                        activity.onActivity {
                            val player = it.video.player
                            if (it.failed) result = "failed"
                            if (player != null && player.isPlaying && player.videoSize.width > 0) {
                                val counters = (player as? ExoPlayer)?.videoDecoderCounters ?: return@onActivity
                                counters.ensureUpdated()
                                val frames = counters.renderedOutputBufferCount
                                if (frames <= 0) return@onActivity
                                val now = SystemClock.elapsedRealtime()
                                if (decoder !== counters) {
                                    decoder = counters
                                    start = now
                                    firstFrames = frames
                                }
                                if (now - start >= 2200 && frames > lastFrames && frames - firstFrames >= 12)
                                    result = "advanced"
                                lastFrames = frames
                            }
                        }
                        if (waiting && start >= 0) capture("-first")
                        if (result != "timeout") break
                    }
                    Thread.sleep(250)
                    var steps = ""
                    activity.onActivity { steps = it.resolutionSteps.joinToString(">") }
                    routes.appendText("$key.jpg\t$steps\n")
                    android.util.Log.i("SportsTVAudit", "$key $result renderedDelta=${lastFrames - firstFrames}")
                    capture("")
                    report.appendText("$label\t$result\t$key.jpg\n")
                }
                if (scope != "channels") for (site in Provider.entries.reversed()) {
                    if (scope !in listOf("all", "events", "recheck", site.name)) continue
                    for (sport in site.sports) {
                        if (scope == "recheck" && retry.none { it.startsWith("${site.name} $sport ") }) continue
                        val fixtures = try { site.fixtures(sport) } catch (_: Exception) {
                            report.appendText("${site.name} $sport\tguide error\t-\n")
                            continue
                        }
                        report.appendText("${site.name} $sport\t${fixtures.size} fixtures\t-\n")
                        val now = System.currentTimeMillis()
                        val available = fixtures.filter { fixture ->
                            val scheduled = (fixture.startMillis ?: 0L) > now
                            if (scheduled) report.appendText("${site.name} $sport ${fixture.title}\tscheduled\t-\n")
                            !scheduled
                        }
                        val sample = args.getString("samplePerSport") == "yes"
                        val selected = if (sample) available.take(1) else available
                        val jobs = selected.map { fixture -> pool.submit<Result<List<Channel>>> {
                            runCatching { site.feeds(fixture.url) }
                        } }
                        selected.zip(jobs).forEach { (fixture, job) ->
                            val feeds = job.get()
                            val label = "${site.name} $sport ${fixture.title}"
                            report.appendText("$label\t${feeds.exceptionOrNull()?.javaClass?.simpleName ?: "${feeds.getOrThrow().size} feeds"}\t-\n")
                            val sources = feeds.getOrNull().orEmpty()
                            (if (sample) sources.take(1) else sources).forEach { feed ->
                                check(feed, "$label / ${feed.name}", Channel(fixture.title, fixture.url))
                            }
                        }
                    }
                }
                val providerFilter = args.getString("providers")?.split(',')?.toSet()
                if (scope == "direct") Provider.entries.filter {
                    it.directCatalog && (providerFilter == null || it.name in providerFilter)
                }.forEach { site ->
                    site.channels.forEach { check(it, it.name) }
                }
                if (scope == "all" || scope == "channels" || scope == "recheck") channels.forEach { check(it, it.name) }
            }
        } finally {
            pool.shutdownNow()
            val editor = prefs.edit()
            for (key in listOf("name", "url", "fixture", "fixtureTitle")) editor.putString(key, original[key] as? String)
            editor.commit()
        }
    }
}
