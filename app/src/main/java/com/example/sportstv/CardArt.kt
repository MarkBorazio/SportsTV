package com.example.sportstv

import java.util.Locale

/** Match explicit catalogue identities first. Never infer a sport from a team name. */
internal object CardArt {
    fun sport(name: String?) = when (name?.lowercase(Locale.ROOT)) {
        "cornhole" -> R.drawable.sport_cornhole
        "gaelic games" -> R.drawable.sport_gaelic
        "kabaddi" -> R.drawable.sport_kabaddi
        "bowling" -> R.drawable.card_sport_1f3b3
        "pickleball" -> R.drawable.sport_pickleball
        "strongman" -> R.drawable.sport_strongman
        "extreme sports" -> R.drawable.card_sport_1f6f9
        "mixed sports", "college sports" -> R.drawable.card_sport_1f3c6
        "basketball", "nba" -> R.drawable.card_sport_1f3c0
        "cricket" -> R.drawable.card_sport_1f3cf
        "football", "soccer" -> R.drawable.card_sport_26bd
        "american football", "nfl" -> R.drawable.card_sport_1f3c8
        "baseball" -> R.drawable.card_sport_26be
        "hockey", "ice hockey" -> R.drawable.card_sport_1f3d2
        "formula 1", "nascar" -> R.drawable.card_sport_1f3ce
        "motorsports" -> R.drawable.card_sport_1f3c1
        "motogp" -> R.drawable.card_sport_1f3cd
        "boxing", "mma", "ufc", "fighting" -> R.drawable.card_sport_1f94a
        "wwe" -> R.drawable.card_sport_1f93c
        "tennis" -> R.drawable.card_sport_1f3be
        "golf" -> R.drawable.card_sport_26f3
        "rugby", "aussie rules", "australian rules" -> R.drawable.card_sport_1f3c9
        "darts" -> R.drawable.card_sport_1f3af
        "volleyball" -> R.drawable.card_sport_1f3d0
        "handball" -> R.drawable.card_sport_1f93e
        "horse racing" -> R.drawable.card_sport_1f3c7
        "cycling" -> R.drawable.card_sport_1f6b4
        "snooker" -> R.drawable.card_sport_1f3b1
        "lacrosse" -> R.drawable.card_sport_1f94d
        else -> null
    }

    fun brand(provider: Provider) = when (provider) {
        Provider.ATG -> R.drawable.card_atg
        Provider.FITE -> R.drawable.card_fite
        Provider.FOXNEWS -> R.drawable.card_foxnews
        Provider.GLORY -> R.drawable.card_glory
        Provider.PGATOUR -> R.drawable.card_pgatour
        Provider.RACERSELECT -> R.drawable.card_racerselect
        Provider.SPORTSFIRST -> R.drawable.card_sportsfirst
        Provider.SPORTSGRID -> R.drawable.card_sportsgrid
        Provider.TRACESPORT -> R.drawable.card_tracesport
        Provider.TSNOCHO -> R.drawable.card_tsnocho
        Provider.UNBEATEN -> R.drawable.card_unbeaten
        Provider.CRICHDIS -> R.drawable.card_crichdis
        Provider.LIVETV -> R.drawable.card_livetv
        Provider.LEAGUEST -> R.drawable.card_leaguest
        Provider.JUSTIN -> R.drawable.card_justintv
        Provider.MAINSPORTS -> R.drawable.card_mainsports
        Provider.VIPLEAGUE -> R.drawable.card_vipleague
        Provider.FIFA -> R.drawable.card_fifa
        Provider.FUBOSPORTS -> R.drawable.card_fubo
        Provider.HBCUGO -> R.drawable.card_hbcu
        Provider.NBCSPORTSNOW -> R.drawable.card_nbcsports
        Provider.SPORTITALIA -> R.drawable.card_sportitalia
        Provider.TYCSPORTS -> R.drawable.card_tyc
        Provider.PAC12 -> R.drawable.card_pac12
        Provider.SCRIPPS -> R.drawable.card_scrippssports
        Provider.RYZSPORTS -> R.drawable.card_ryzsports
        Provider.CORNHOLE -> R.drawable.card_cornhole
        Provider.TG4 -> R.drawable.card_tg4
        Provider.KABADDI -> R.drawable.card_kabaddi
        Provider.TVSBOWLING -> R.drawable.card_bowling
        Provider.TVSCLASSIC -> R.drawable.card_tvsclassic
        Provider.TVSBOXING -> R.drawable.card_tvsboxing
        Provider.TVSTURBO -> R.drawable.card_tvsturbo
        Provider.TVSWOMEN -> R.drawable.card_tvswomen
        Provider.NBACHANNEL -> R.drawable.card_nbachannel
        Provider.NFLCHANNEL -> R.drawable.card_nflchannel
        Provider.TOPRANK -> R.drawable.card_toprank
        Provider.RUGBYPASS -> R.drawable.card_rugbypass
        Provider.AFLSEVEN -> R.drawable.card_afl
        Provider.GOLAZO -> R.drawable.card_golazo
        Provider.UEFACL -> R.drawable.card_uefacl
        Provider.PICKLEBALL -> R.drawable.card_pickleball
        Provider.STRONGMAN -> R.drawable.card_strongman
        Provider.FREESPORTS -> R.drawable.card_freesports
        Provider.OCHO -> R.drawable.card_ocho
        Provider.ACCDN -> R.drawable.card_acc
        Provider.CRICKETGOLD -> R.drawable.card_cricketgold
        Provider.REDBULL -> R.drawable.card_bull
        Provider.FUELTV -> R.drawable.card_fueltv
        Provider.BEINXTRA -> R.drawable.card_beinsportsxtra
        Provider.LACROSSE -> R.drawable.card_lacrossetv
        Provider.WPT -> R.drawable.card_worldpokertour
        Provider.SPORT1 -> R.drawable.card_sportde
        Provider.AFL -> R.drawable.card_afl
        Provider.FLOSPORTS -> R.drawable.card_flo
        Provider.TENNIS -> R.drawable.card_tennischannel
        Provider.RALLY -> R.drawable.card_rallytv
        Provider.HORSETV -> R.drawable.card_horsetv
        Provider.MONSTERJAM -> R.drawable.card_monsterjam
        Provider.GOLF -> R.drawable.card_30agolfkingdom
        else -> null
    }

    fun channel(title: String) = when (title.substringBefore(" · ").removeSuffix(" HD")) {
        "FIFA+ Women" -> R.drawable.card_fifawomen
        "Fox 501", "Fox Cricket" -> R.drawable.card_foxcricket
        "A Sports" -> R.drawable.card_asports
        "Astro Cricket" -> R.drawable.card_astrocricket
        "Geo Super" -> R.drawable.card_geosuper
        "PTV Sports" -> R.drawable.card_ptvsports
        "Sky Cricket" -> R.drawable.card_skysportscricket
        "Sony Sports Ten 1" -> R.drawable.card_sonysportsten1
        "Sony Sports Ten 2" -> R.drawable.card_sonysportsten2
        "Sony Sports Ten 3" -> R.drawable.card_sonysportsten3hindi
        "Sony Sports Ten 5" -> R.drawable.card_sonysportsten5
        "Star Sports 1" -> R.drawable.card_starsports1
        "Star Sports 2" -> R.drawable.card_starsports2
        "Star Sports Hindi" -> R.drawable.card_starsports1hindi
        "SuperSport Cricket" -> R.drawable.card_supersportcricket
        "T Sports" -> R.drawable.card_tsports
        "Willow", "Willow Cricket" -> R.drawable.card_willow
        else -> null
    }

    fun lightPlate(id: Int) = id in setOf(R.drawable.card_foxnews, R.drawable.card_sportsfirst,
        R.drawable.card_foxcricket, R.drawable.card_horsetv,
        R.drawable.card_tennischannel, R.drawable.card_beinsportsxtra, R.drawable.card_asports, R.drawable.card_kabaddi,
        R.drawable.card_bowling, R.drawable.card_freesports, R.drawable.card_pickleball, R.drawable.card_fubo, R.drawable.card_tyc, R.drawable.card_pac12)
}
