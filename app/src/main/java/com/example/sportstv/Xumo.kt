package com.example.sportstv

import java.net.URI

/** Xumo's public playlist endpoint requires the channel ID as a request parameter. */
internal object Xumo {
    private val path = Regex("/10001/([0-9]+)/hls/(?:playlist|master)\\.m3u8")

    @Suppress("UNUSED_PARAMETER")
    fun resolve(url: String, refresh: Boolean): Stream {
        val uri = URI(url)
        require(uri.scheme == "https" && uri.host == "dbrb49pjoymg4.cloudfront.net" &&
            uri.rawQuery == null && uri.fragment == null && uri.userInfo == null)
        val channelId = requireNotNull(path.matchEntire(uri.path)).groupValues[1]
        return Stream("$url?ads.xumo_channelId=$channelId")
    }
}
