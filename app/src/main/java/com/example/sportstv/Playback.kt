package com.example.sportstv

import android.content.Context
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.MimeTypes
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.hls.HlsDataSourceFactory
import androidx.media3.common.C
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import androidx.media3.exoplayer.hls.DefaultHlsExtractorFactory
import androidx.media3.exoplayer.hls.HlsMediaSource
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.source.MediaSource
import androidx.media3.extractor.ts.DefaultTsPayloadReaderFactory
import androidx.media3.exoplayer.drm.DefaultDrmSessionManager
import androidx.media3.exoplayer.drm.FrameworkMediaDrm
import androidx.media3.exoplayer.drm.LocalMediaDrmCallback
import java.net.URI

@androidx.media3.common.util.UnstableApi
object Playback {
    fun item(stream: Stream, name: String? = null): MediaItem {
        val type = if (stream.renew != null || stream.refreshManifest != null || stream.hls) MimeTypes.APPLICATION_M3U8 else when (URI(stream.url).path.lowercase().substringAfterLast('.')) {
            "m3u8" -> MimeTypes.APPLICATION_M3U8
            "mpd" -> MimeTypes.APPLICATION_MPD
            "mp4" -> MimeTypes.VIDEO_MP4
            else -> null
        }
        return MediaItem.Builder().setUri(stream.url).setMimeType(type)
            .setMediaMetadata(MediaMetadata.Builder().setTitle(name).build()).build()
    }

    fun local(context: Context, stream: Stream): ExoPlayer {
        val http = DefaultHttpDataSource.Factory().setDefaultRequestProperties(stream.headers)
        val segmentHttp = DefaultHttpDataSource.Factory().setDefaultRequestProperties(
            stream.headers.filterKeys { it.equals("User-Agent", true) }
        )
        val factory: MediaSource.Factory = if (stream.clearKeyResponse != null) {
            val drm = DefaultDrmSessionManager.Builder()
                .setUuidAndExoMediaDrmProvider(C.CLEARKEY_UUID, FrameworkMediaDrm.DEFAULT_PROVIDER)
                .build(LocalMediaDrmCallback(stream.clearKeyResponse))
            DefaultMediaSourceFactory(context).setDataSourceFactory(http).setDrmSessionManagerProvider { drm }
        } else if (stream.refreshManifest != null) {
            HlsMediaSource.Factory(HlsDataSourceFactory { type ->
                if (type == C.DATA_TYPE_MANIFEST) {
                    androidx.media3.datasource.ResolvingDataSource(http.createDataSource()) { spec ->
                        spec.withUri(android.net.Uri.parse(stream.refreshManifest.invoke()))
                    }
                } else http.createDataSource()
            })
        } else if (stream.renew != null) {
            HlsMediaSource.Factory(HlsDataSourceFactory { type ->
                if (type == C.DATA_TYPE_MANIFEST) {
                    androidx.media3.datasource.ResolvingDataSource(http.createDataSource()) { spec ->
                        stream.renew.invoke()
                        spec
                    }
                } else http.createDataSource()
            })
        } else if (stream.pngSegments) {
            HlsMediaSource.Factory(HlsDataSourceFactory { type ->
                if (type == C.DATA_TYPE_MEDIA) PngSegmentDataSource(segmentHttp.createDataSource())
                else if (type == C.DATA_TYPE_MANIFEST && stream.segmentList) SegmentListDataSource(http.createDataSource())
                else http.createDataSource()
            })
        } else if (stream.videoOnly) {
            // Some MPEG-TS feeds signal AAC in their PMT but never send audio packets.
            val flags = DefaultTsPayloadReaderFactory.FLAG_IGNORE_AAC_STREAM
            HlsMediaSource.Factory(http).setExtractorFactory(DefaultHlsExtractorFactory(flags, true))
        } else DefaultMediaSourceFactory(context).setDataSourceFactory(http)
        factory.setLoadErrorHandlingPolicy(PlaybackLoadPolicy())
        val tracks = DefaultTrackSelector(context).apply {
            setParameters(buildUponParameters().setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true))
        }
        return ExoPlayer.Builder(context).setSeekBackIncrementMs(15_000).setSeekForwardIncrementMs(15_000)
            .setTrackSelector(tracks).setMediaSourceFactory(factory).build()
    }
}
