package com.example.sportstv

import android.app.Application
import org.json.JSONArray
import org.json.JSONObject

data class Channel(val name: String, val url: String, val videoOnly: Boolean = false, val sport: String? = null)

val channels get() = Catalog.all
fun channelFor(url: String) = Catalog.byUrl[url]

class SportsApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        AccentTheme.load(this)
        Catalog.load(this)
    }
}

object Catalog {
    lateinit var byProvider: Map<Provider, List<Channel>>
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
            for (site in Provider.entries) {
                val prefix = site.player ?: continue
                val routes = ids.optJSONObject(site.name.lowercase()) ?: continue
                for (id in routes.keys()) {
                    val embed = routes.getString(id)
                    require(embed.matches(Regex("[A-Za-z0-9_-]+")))
                    put("${prefix}id=$id", embed)
                }
            }
        }
        byProvider = Provider.entries.associateWith { site ->
            val player = site.player
            if (player == null && !site.directCatalog) return@associateWith emptyList()
            val path = "channels/${site.name.lowercase()}.json"
            val rows = JSONArray(app.assets.open(path).bufferedReader().use { it.readText() })
            val primary = List(rows.length()) { index ->
                val row = rows.getJSONObject(index)
                val name = row.getString("name")
                if (site.directCatalog) {
                    val url = row.getString("url")
                    require(validSource(url) && java.net.URI(url).rawQuery == null)
                    return@List Channel(name, url, sport = row.optString("sport").takeIf { it.isNotBlank() })
                }
                val id = row.getString("id")
                require(id.matches(Regex("[A-Za-z0-9_-]+")))
                val label = if (site == Provider.CRICGO) "$name · ${site.title}" else name
                Channel(label, "${player}id=$id", row.optBoolean("videoOnly"))
            }
            if (site != Provider.CRICGO) primary else {
                // Independently published CricHD alternatives remain explicitly labelled.
                val alternatives = JSONArray(app.assets.open("channels/cricgo-backups.json").bufferedReader().use { it.readText() })
                primary + List(alternatives.length()) { index ->
                    val row = alternatives.getJSONObject(index)
                    val id = row.getString("id")
                    require(id.matches(Regex("[A-Za-z0-9_-]+")))
                    Channel(row.getString("name"), "https://playsza.st/player.php?id=$id", row.optBoolean("videoOnly"))
                }
            }
        }
        all = byProvider.values.flatten().distinctBy { it.url }
        byUrl = all.associateBy { it.url }
    }
}
