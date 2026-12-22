package com.example.sportstv

import org.json.JSONObject
import java.net.URI
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/** Published AFL web broadcasts only. Never reuse a channel outside its match window. */
internal object Afl {
    const val home = "https://www.afl.com.au/"
    const val sport = "Australian Rules"
    private const val account = "6057984922001"
    private const val player = "Z7wFYUih1"
    private val videoId = Regex("[0-9]{6,20}")

    fun current(): List<Fixture> {
        val now = System.currentTimeMillis()
        val from = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }.format(Date(now - 86400000L))
        val events = mutableListOf<Fixture>()
        for (page in 0 until 10) {
            val url = "https://aflapi.afl.com.au/broadcasting/events?fromDate=$from&pageSize=100&page=$page"
            val data = JSONObject(Sources.readPage(url, home))
            events += fixtures(data, now)
            if (page + 1 >= data.getJSONObject("pageInfo").getInt("numPages")) break
        }
        return events.distinctBy { it.url }
    }

    internal fun fixtures(data: JSONObject, now: Long): List<Fixture> = buildList {
        val events = data.getJSONArray("content")
        for (i in 0 until events.length()) {
            val event = events.getJSONObject(i)
            if (event.optJSONObject("contentReference")?.optString("type") != "AFL_MATCH") continue
            val channels = event.optJSONArray("channels") ?: continue
            for (j in 0 until channels.length()) {
                val channel = channels.getJSONObject(j)
                val start = Guide.instant(channel.optString("startDateTime")) ?: continue
                val end = Guide.instant(channel.optString("endDateTime")) ?: continue
                if (end <= now || end <= start || end - start > 86400000L) continue
                val types = channel.optJSONObject("info")?.optJSONArray("channelTypes") ?: continue
                if ((0 until types.length()).none { types.getJSONObject(it).optString("mediaType") == "VIDEO" }) continue
                val attrs = channel.optJSONArray("customAttributes") ?: continue
                val web = (0 until attrs.length()).map { attrs.getJSONObject(it) }
                    .firstOrNull { it.optString("name") == "brightcove_videoid_web" } ?: continue
                val id = web.optString("value")
                if (!videoId.matches(id)) continue
                val url = "${home}#live/$id/$start/$end"
                add(Fixture(event.getString("name"), url, "AFL · Live coverage", start, sport, end))
            }
        }
    }

    fun feeds(url: String, now: Long = System.currentTimeMillis()): List<Channel> {
        val parts = url.removePrefix("${home}#live/").split('/')
        if (!url.startsWith("${home}#live/") || parts.size != 3 || !videoId.matches(parts[0])) return emptyList()
        val start = parts[1].toLongOrNull() ?: return emptyList()
        val end = parts[2].toLongOrNull() ?: return emptyList()
        return if (now in start until end) listOf(Channel("AFL · Live broadcast", url)) else emptyList()
    }

    fun resolve(url: String): Stream {
        require(feeds(url).isNotEmpty())
        val id = url.substringAfter("#live/").substringBefore('/')
        val config = Sources.readPage("https://players.brightcove.net/$account/${player}_default/config.json", home)
        val policy = JSONObject(config).getJSONObject("video_cloud").getString("policy_key")
        val api = "https://edge.api.brightcove.com/playback/v1/accounts/$account/videos/$id"
        return liveSource(JSONObject(Sources.read(api, home, "application/json;pk=$policy")))
    }

    internal fun liveSource(data: JSONObject): Stream {
        require(data.getLong("duration") == 0L)
        val sources = data.getJSONArray("sources")
        for (index in 0 until sources.length()) {
            val source = sources.getJSONObject(index)
            val url = source.optString("src")
            if (!source.isNull("key_systems") || !validSource(url)) continue
            val uri = URI(url)
            if (uri.host.startsWith("afl-live-") && uri.host.endsWith(".akamaized.net") &&
                uri.path.endsWith(".m3u8")) return Stream(url, mapOf("Referer" to home))
        }
        error("No supported live AFL stream")
    }
}
