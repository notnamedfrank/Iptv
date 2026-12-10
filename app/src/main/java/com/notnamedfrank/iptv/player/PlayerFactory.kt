package com.notnamedfrank.iptv.player

import android.content.Context
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.upstream.DefaultLoadErrorHandlingPolicy
import androidx.media3.extractor.DefaultExtractorsFactory
import androidx.media3.extractor.ts.DefaultTsPayloadReaderFactory
import okhttp3.OkHttpClient

/**
 * Builds an ExoPlayer tuned for live IPTV:
 *  - a deeper buffer than the default, so short network hiccups don't stall the picture,
 *  - waits a little longer after a stall before resuming, so it doesn't stutter repeatedly,
 *  - retries failed network reads several times before giving up,
 *  - OkHttp for networking (follows http <-> https redirects that many panels use).
 */
@OptIn(UnstableApi::class)
object PlayerFactory {

    fun create(context: Context, http: OkHttpClient): ExoPlayer {
        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(
                /* minBufferMs = */ 30_000,
                /* maxBufferMs = */ 90_000,
                /* bufferForPlaybackMs = */ 1_500,
                /* bufferForPlaybackAfterRebufferMs = */ 5_000,
            )
            .setPrioritizeTimeOverSizeThresholds(true)
            .build()

        val extractors = DefaultExtractorsFactory().setTsExtractorFlags(
            DefaultTsPayloadReaderFactory.FLAG_ALLOW_NON_IDR_KEYFRAMES or
                DefaultTsPayloadReaderFactory.FLAG_DETECT_ACCESS_UNITS,
        )

        val mediaSourceFactory = DefaultMediaSourceFactory(OkHttpDataSource.Factory(http), extractors)
            .setLoadErrorHandlingPolicy(DefaultLoadErrorHandlingPolicy(8))

        val renderers = DefaultRenderersFactory(context).setEnableDecoderFallback(true)

        return ExoPlayer.Builder(context, renderers)
            .setLoadControl(loadControl)
            .setMediaSourceFactory(mediaSourceFactory)
            .build()
            .apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(C.USAGE_MEDIA)
                        .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
                        .build(),
                    /* handleAudioFocus = */ true,
                )
            }
    }

    fun mediaItem(url: String): MediaItem = MediaItem.fromUri(url)
}
