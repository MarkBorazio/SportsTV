package com.example.sportstv

/** A single registration describes each site's catalogue, fixture and feed routes. */
enum class Website(
    val title: String,
    val home: String,
    val player: String? = null,
    val sports: List<String> = emptyList(),
    val resolve: (String) -> Stream = { Stream(it) },
    private val listings: (String) -> List<Fixture> = { emptyList() },
    private val options: (String) -> List<Channel> = { emptyList() }
) {
    CRICHD("CricHD", Guide.home, "https://playsza.st/player.php?", listOf("Cricket"), Playsza::resolve,
        { Guide.cricket(Sources.readPage(Guide.home)) },
        { Guide.streams(Sources.readPage(it)) }),
    CRICGO("CricGo", Guide.cricGoHome, "https://playsza.ru/watch.php?", listOf("Cricket"), Playsza::resolve,
        { Guide.cricGo(Sources.readPage(Guide.cricGoHome)) },
        { Guide.streams(Sources.readPage(it)) }),
    SBS("CricHD SBS", Football.matches, null, listOf("Football"), Football::resolve,
        { Football.currentListings() },
        { url -> Football.feeds(url, Sources.readPage(url)).map { it.first } }),
    FOOTY("FootyStreams", Guide.footyHome, null, Guide.routes.keys.toList(), { Stream(it) },
        { Guide.footy(Sources.readPage(Guide.footyHome + Guide.routes.getValue(it)), it) },
        FootyStreams::feeds),
    REDBULL("Red Bull TV", "https://www.redbull.com/int-en/"),
    FUELTV("FUEL TV", "https://plus.fuel.tv/watch-live"),
    BEINXTRA("beIN SPORTS XTRA", "https://www.beinsportsxtra.com/es"),
    LACROSSE("Lacrosse TV", "https://www.klowdtv.com/"),
    WPT("World Poker Tour", "https://www.worldpokertour.com/"),
    SPORT1("SPORT1", "https://www.sport1.de/");

    val directCatalog get() = sports.isEmpty() && player == null

    val channels get() = Catalog.byWebsite[this].orEmpty()
    private fun owns(url: String) = if (directCatalog) channels.any { it.url == url }
        else url.startsWith(home) || player?.let(url::startsWith) == true

    fun fixtures(sport: String): List<Fixture> {
        require(sport in sports)
        return listings(sport).sortedBy { it.startMillis ?: Long.MAX_VALUE }
    }

    fun feeds(page: String): List<Channel> {
        require(page.startsWith(home))
        return options(page)
    }

    companion object {
        fun forUrl(url: String) = entries.firstOrNull { it.owns(url) }
    }
}
