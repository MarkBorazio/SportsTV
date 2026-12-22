package com.example.sportstv

import android.graphics.Bitmap
import android.os.SystemClock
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
        val prefs = inst.targetContext.getSharedPreferences("MainActivity", 0)
        val original = prefs.all.filterValues { it is String }
        val pool = Executors.newFixedThreadPool(3)
        val report = File(folder, "$scope.tsv")
        report.writeText("source\tstatus\timage\n")
        try {
            ActivityScenario.launch(MainActivity::class.java).use { activity ->
                fun check(item: Channel, label: String, parent: Channel? = null) {
                    if (args.getString("sourceFilter")?.let { !label.contains(it, true) } == true) return
                    seen[item.url]?.let { key ->
                        report.appendText("$label\tsame stream\t$key.jpg\n")
                        return
                    }
                    val key = "$scope-${seen.size + 1}"
                    seen[item.url] = key
                    activity.onActivity { it.select(item.url, item.name, parent) }
                    val end = SystemClock.elapsedRealtime() + 35000
                    var start = -1L
                    var result = "timeout"
                    while (SystemClock.elapsedRealtime() < end) {
                        Thread.sleep(400)
                        activity.onActivity {
                            val player = it.video.player
                            if (it.failed) result = "failed"
                            if (player != null && player.isPlaying && player.videoSize.width > 0) {
                                if (start < 0) start = player.currentPosition
                                if (player.currentPosition - start >= 2200) result = "advanced"
                            }
                        }
                        if (result != "timeout") break
                    }
                    Thread.sleep(250)
                    val shot = inst.uiAutomation.takeScreenshot()
                    if (shot != null) {
                        File(folder, "$key.jpg").outputStream().use { shot.compress(Bitmap.CompressFormat.JPEG, 82, it) }
                        shot.recycle()
                    }
                    report.appendText("$label\t$result\t$key.jpg\n")
                }
                if (scope != "channels") for (site in Website.entries.reversed()) {
                    if (scope != "all" && scope != "events" && scope != site.name) continue
                    for (sport in site.sports) {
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
                        val jobs = available.map { fixture -> pool.submit<Result<List<Channel>>> {
                            runCatching { site.feeds(fixture.url) }
                        } }
                        available.zip(jobs).forEach { (fixture, job) ->
                            val feeds = job.get()
                            val label = "${site.name} $sport ${fixture.title}"
                            report.appendText("$label\t${feeds.exceptionOrNull()?.javaClass?.simpleName ?: "${feeds.getOrThrow().size} feeds"}\t-\n")
                            feeds.getOrNull()?.forEach { feed ->
                                check(feed, "$label / ${feed.name}", Channel(fixture.title, fixture.url))
                            }
                        }
                    }
                }
                if (scope == "all" || scope == "channels") channels.forEach { check(it, it.name) }
            }
        } finally {
            pool.shutdownNow()
            val editor = prefs.edit()
            for (key in listOf("name", "url", "fixture", "fixtureTitle")) editor.putString(key, original[key] as? String)
            editor.commit()
        }
    }
}
