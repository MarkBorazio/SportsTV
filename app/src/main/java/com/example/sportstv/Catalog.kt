package com.example.sportstv

import android.app.Application
import org.json.JSONArray
import org.json.JSONObject

data class Channel(val name: String, val url: String, val videoOnly: Boolean = false)

val channels get() = Catalog.all
fun channelFor(url: String) = Catalog.byUrl[url]

class SportsApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        Catalog.load(this)
    }
}

object Catalog {
    lateinit var byWebsite: Map<Website, List<Channel>>
        private set
    lateinit var all: List<Channel>
        private set
    lateinit var byUrl: Map<String, Channel>
        private set

    private var embeds = emptyMap<String, String>()
    internal fun embed(url: String) = embeds[url]

    fun load(app: Application) {
        val ids = JSONObject(app.assets.open("playsza.json").bufferedReader().use { it.readText() })
        embeds = buildMap {
            for (site in Website.entries) {
                val prefix = site.player ?: continue
                val routes = ids.optJSONObject(site.name.lowercase()) ?: continue
                for (id in routes.keys()) {
                    val embed = routes.getString(id)
                    require(embed.matches(Regex("[A-Za-z0-9_-]+")))
                    put("${prefix}id=$id", embed)
                }
            }
        }
        byWebsite = Website.entries.associateWith { site ->
            val player = site.player
            if (player == null && !site.directCatalog) return@associateWith emptyList()
            val path = "channels/${site.name.lowercase()}.json"
            val rows = JSONArray(app.assets.open(path).bufferedReader().use { it.readText() })
            List(rows.length()) { index ->
                val row = rows.getJSONObject(index)
                val name = row.getString("name")
                if (site.directCatalog) {
                    val url = row.getString("url")
                    require(validSource(url) && java.net.URI(url).rawQuery == null)
                    return@List Channel(name, url)
                }
                val id = row.getString("id")
                require(id.matches(Regex("[A-Za-z0-9_-]+")))
                val label = if (site == Website.CRICGO) "$name · ${site.title}" else name
                Channel(label, "${player}id=$id", row.optBoolean("videoOnly"))
            }
        }
        all = byWebsite.values.flatten()
        byUrl = all.associateBy { it.url }
    }
}
