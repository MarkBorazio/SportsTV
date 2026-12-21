package com.example.sportstv

/** A single registration describes each site's catalogue, fixture and feed routes. */
enum class Website(
    val title: String,
    val home: String,
    val player: String?,
    val sports: List<String>,
    val resolve: (String) -> Stream,
    private val listings: (String) -> List<Fixture>,
    private val options: (String) -> List<Channel>
) {
    CRICHD("CricHD", Guide.home, "https://playsza.st/player.php?", listOf("Cricket"), Playsza::resolve,
        { Guide.cricket(Sources.readPage(Guide.home)) },
        { Guide.streams(Sources.readPage(it)) }),
    CRICGO("CricGo", Guide.cricGoHome, "https://playsza.ru/watch.php?", listOf("Cricket"), Playsza::resolve,
        { Guide.cricGo(Sources.readPage(Guide.cricGoHome)) },
        { Guide.streams(Sources.readPage(it)) }),
    SBS("CricHD SBS", Football.matches, null, listOf("Football"), Football::resolve,
        { Football.listings(Sources.readPage(Football.schedule)) },
        { url -> Football.feeds(url, Sources.readPage(url)).map { it.first } }),
    FOOTY("FootyStreams", Guide.footyHome, null, Guide.routes.keys.toList(), { Stream(it) },
        { Guide.footy(Sources.readPage(Guide.footyHome + Guide.routes.getValue(it)), it) },
        FootyStreams::feeds);

    val channels get() = Catalog.byWebsite[this].orEmpty()
    private fun owns(url: String) = url.startsWith(home) || player?.let(url::startsWith) == true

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
