package com.example.sportstv

/** How the app obtains the provider's guide or linear stream address. */
enum class ListingSource(val label: String, val description: String) {
    HTML("HTML", "Guide read from HTML pages"),
    API("API", "Guide read from a JSON API"),
    DIRECT("Direct", "Stream address from the channel catalogue")
}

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
        { Sources.readPage(Guide.home).let { html -> Guide.cricket(html).checkedListing(html, "<table") } },
        { url, _ -> Sources.readPage(url).let { html -> Guide.streams(html).checkedListing(html, "<table") } }),
    CRICGO("CricGo", Guide.cricGoHome, "https://playsza.ru/watch.php?", listOf("Cricket"), Playsza::resolve,
        { Sources.readPage(Guide.cricGoHome).let { html -> Guide.cricGo(html).checkedListing(html, "item-name") } },
        { url, _ -> Sources.readPage(url).let { html -> Guide.streams(html).checkedListing(html, "<table") } }),
    CRICHDIS("CricHD.is", CricHdIs.home, sports = listOf("Cricket"),
        playback = CricHdIs::resolve, listings = CricHdIs::current,
        options = { url, _ -> CricHdIs.feeds(url) }),
    LIVETV("LiveTV", LiveTv.home, sports = LiveTv.sports,
        playback = LiveTv::resolve, listings = LiveTv::current,
        options = { url, _ -> LiveTv.feeds(url) }),
    LEAGUEST("League.st", LeagueSt.home, sports = LeagueSt.sports,
        playback = LeagueSt::resolve, listings = LeagueSt::current,
        options = { url, _ -> LeagueSt.feeds(url) }),
    JUSTIN("JustinTV", SharedGuides.JUSTIN.home, sports = SharedGuides.JUSTIN.sports,
        playback = SharedGuides.JUSTIN::resolve, listings = SharedGuides.JUSTIN::current,
        options = { url, _ -> SharedGuides.JUSTIN.feeds(url) }),
    MAINSPORTS("MainSports", SharedGuides.MAIN.home, sports = SharedGuides.MAIN.sports,
        playback = SharedGuides.MAIN::resolve, listings = SharedGuides.MAIN::current,
        options = { url, _ -> SharedGuides.MAIN.feeds(url) }),
    VIPLEAGUE("VIPLeague", VipLeague.home, sports = VipLeague.sports,
        playback = VipLeague::resolve, listings = VipLeague::current,
        options = { url, _ -> VipLeague.feeds(url) }),
    FOOTY("FootyStreams", Guide.footyHome, null, Guide.routes.keys.toList(), { url, _ -> Stream(url) },
        { sport ->
            val html = Sources.readPage(Guide.footyHome + Guide.routes.getValue(sport))
            Guide.footy(html, sport).checkedListing(html, "/events/") },
        FootyStreams::feeds),
    CRICKETGOLD("Cricket Gold", "https://www.cricket.com.au/cricket-gold"),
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
    GOLF("30A Golf Kingdom", "https://30a-tv.com/"),
    CORNHOLE("ACL Cornhole TV", "https://www.iplaycornhole.com/"),
    TG4("TG4", "https://www.tg4.ie/"),
    KABADDI("Kabaddi 24x7", "https://tangotv.in/"),
    TVSBOWLING("TVS Bowling Network", "https://www.watchyour.tv/"),
    TVSCLASSIC("TVS Classic Sports", "https://www.watchyour.tv/"),
    TVSBOXING("TVS Boxing", "https://www.watchyour.tv/"),
    TVSTURBO("TVS Turbo", "https://www.watchyour.tv/"),
    TVSWOMEN("TVS Women Sports", "https://www.watchyour.tv/"),
    NBACHANNEL("The NBA Channel", "https://www.nba.com/"),
    NFLCHANNEL("NFL Channel", "https://www.nfl.com/watch/nfl-channel-live"),
    TOPRANK("Top Rank Classics", "https://www.toprank.com/"),
    RUGBYPASS("RugbyPass TV", "https://www.rugbypass.tv/"),
    AFLSEVEN("7AFL", "https://7plus.com.au/afl"),
    GOLAZO("Golazo Network", "https://www.cbssports.com/soccer/"),
    UEFACL("UEFA Champions League", "https://www.cbssports.com/soccer/"),
    PICKLEBALL("Pickleball Now", "https://www.pickleballnow.in/"),
    STRONGMAN("Strongman Champions League", "https://strongmancl.com/"),
    FREESPORTS("World of Freesports", "https://www.freesporttv.com/"),
    OCHO("ESPN8: The Ocho", "https://www.espn.com/"),
    ACCDN("ACC Digital Network", "https://theacc.com/"),
    FIFA("FIFA+", "https://www.plus.fifa.com/"),
    FUBOSPORTS("Fubo Sports Network", "https://www.fubo.tv/"),
    HBCUGO("HBCU-GO Sports", "https://hbcugo.tv/"),
    NBCSPORTSNOW("NBC Sports NOW", "https://www.nbcsports.com/now"),
    SPORTITALIA("Sportitalia Solocalcio", "https://www.sportitalia.com/"),
    TYCSPORTS("TyC Sports", "https://www.tycsports.com/"),
    PAC12("Pac-12 Insider", "https://pac-12.com/"),
    SCRIPPS("Scripps Sports Network", "https://scrippssportsnetwork.com/", playback = Xumo::resolve),
    RYZSPORTS("Ryz Sports Network", "https://ryzsportsnetwork.com/", playback = Xumo::resolve),
    ATG("ATG Live", "https://www.atg.se/"),
    FITE("TrillerTV 24/7", "https://www.trillertv.com/"),
    FOXNEWS("Fox Sports News", "https://www.foxsports.com.au/"),
    GLORY("GLORY Kickboxing", "https://glorykickboxing.com/"),
    PGATOUR("PGA Tour", "https://www.pgatour.com/"),
    RACERSELECT("Racer Select", "https://racer.com/"),
    SPORTSFIRST("Sports First TV", "https://sportsfirst.tv/"),
    SPORTSGRID("SportsGrid", "https://www.sportsgrid.com/"),
    TRACESPORT("Trace Sport Stars", "https://trace.tv/"),
    TSNOCHO("TSN The Ocho", "https://www.tsn.ca/"),
    UNBEATEN("Unbeaten", "https://inverleigh.com/"),
    LIVELEAGUES("LiveLeagues", LiveLeagues.home, sports = LiveLeagues.sports,
        playback = { url, retry -> LiveLeagues.resolve(url, retry) }, listings = LiveLeagues::current,
        options = { url, _ -> LiveLeagues.feeds(url) });

    val directCatalog get() = sports.isEmpty() && player == null

    val listingSource get() = when {
        this == AFL -> ListingSource.API
        sports.isNotEmpty() || player != null -> ListingSource.HTML
        else -> ListingSource.DIRECT
    }

    val channels get() = Catalog.byProvider[this].orEmpty()
    val singleChannel get() = channels.singleOrNull()?.takeIf { sports.isEmpty() }
    private fun isPage(url: String) = when (this) {
        CRICHDIS -> CricHdIs.owns(url)
        LIVETV -> LiveTv.owns(url)
        LEAGUEST -> LeagueSt.owns(url)
        JUSTIN -> SharedGuides.JUSTIN.owns(url)
        MAINSPORTS -> SharedGuides.MAIN.owns(url)
        VIPLEAGUE -> VipLeague.owns(url)
        LIVELEAGUES -> LiveLeagues.owns(url)
        FOOTY -> url.startsWith(home) || url.startsWith(Guide.legacyFootyHome)
        else -> url.startsWith(home)
    }
    private fun owns(url: String) = if (directCatalog) channels.any { it.url == url }
        else isPage(url) || player?.let(url::startsWith) == true

    fun fixtures(sport: String): List<Fixture> {
        require(sport in sports)
        return listings(sport).sortedBy { it.startMillis ?: Long.MAX_VALUE }
    }

    fun resolve(url: String, refresh: Boolean = false) = playback(url, refresh)

    fun feeds(page: String, refresh: Boolean = false, parent: String? = null): List<Channel> {
        require(isPage(page))
        if (this == LIVELEAGUES) return LiveLeagues.feeds(page, parent)
        return options(page, refresh)
    }

    companion object {
        fun forUrl(url: String) = entries.firstOrNull { it.owns(url) }
    }
}
