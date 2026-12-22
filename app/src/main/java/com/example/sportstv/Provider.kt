package com.example.sportstv

/** A single registration describes each site's catalogue, fixture and feed routes. */
enum class Provider(
    val title: String,
    val home: String,
    val player: String? = null,
    val sports: List<String> = emptyList(),
    private val playback: (String, Boolean) -> Stream = { url, _ -> Stream(url) },
    private val listings: (String) -> List<Fixture> = { emptyList() },
    private val options: (String, Boolean) -> List<Channel> = { _, _ -> emptyList() }
) {
    CRICHD("CricHD", Guide.home, "https://playsza.st/player.php?", listOf("Cricket"), Playsza::resolve,
        { Guide.cricket(Sources.readPage(Guide.home)) },
        { url, _ -> Guide.streams(Sources.readPage(url)) }),
    CRICGO("CricGo", Guide.cricGoHome, "https://playsza.ru/watch.php?", listOf("Cricket"), Playsza::resolve,
        { Guide.cricGo(Sources.readPage(Guide.cricGoHome)) },
        { url, _ -> Guide.streams(Sources.readPage(url)) }),
    SBS("CricHD SBS", Football.matches, null, listOf("Football"), Football::resolve,
        { Football.currentListings() },
        { url, _ -> Football.feeds(url, Sources.readPage(url)).map { it.first } }),
    FOOTY("FootyStreams", Guide.footyHome, null, Guide.routes.keys.toList(), { url, _ -> Stream(url) },
        { Guide.footy(Sources.readPage(Guide.footyHome + Guide.routes.getValue(it)), it) },
        FootyStreams::feeds),
    REDBULL("Red Bull TV", "https://www.redbull.com/int-en/"),
    FUELTV("FUEL TV", "https://plus.fuel.tv/watch-live"),
    BEINXTRA("beIN SPORTS XTRA", "https://www.beinsportsxtra.com/es"),
    LACROSSE("Lacrosse TV", "https://www.klowdtv.com/"),
    WPT("World Poker Tour", "https://www.worldpokertour.com/"),
    SPORT1("SPORT1", "https://www.sport1.de/"),
    AFL("AFL", Afl.home, sports = listOf(Afl.sport),
        playback = { url, _ -> Afl.resolve(url) },
        listings = { Afl.current() },
        options = { url, _ -> Afl.feeds(url) }),
    FLOSPORTS("FloSports", "https://www.flosports.tv/"),
    TENNIS("Tennis Channel", "https://www.tennischannel.com/live"),
    RALLY("Rally.TV", "https://www.rally.tv/"),
    HORSETV("Horse TV", "https://www.horse.tv/"),
    MONSTERJAM("Monster Jam", "https://www.monsterjam.com/"),
    GOLF("30A Golf Kingdom", "https://30a-tv.com/");

    val directCatalog get() = sports.isEmpty() && player == null

    val channels get() = Catalog.byProvider[this].orEmpty()
    private fun owns(url: String) = if (directCatalog) channels.any { it.url == url }
        else url.startsWith(home) || player?.let(url::startsWith) == true

    fun fixtures(sport: String): List<Fixture> {
        require(sport in sports)
        return listings(sport).sortedBy { it.startMillis ?: Long.MAX_VALUE }
    }

    fun resolve(url: String, refresh: Boolean = false) = playback(url, refresh)

    fun feeds(page: String, refresh: Boolean = false): List<Channel> {
        require(page.startsWith(home))
        return options(page, refresh)
    }

    companion object {
        fun forUrl(url: String) = entries.firstOrNull { it.owns(url) }
    }
}
