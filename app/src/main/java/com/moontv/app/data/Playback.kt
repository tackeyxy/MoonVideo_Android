package com.moontv.app.data

import android.content.Context
import android.content.Intent
import com.moontv.app.PlayerActivity

data class PlaybackVariant(
    val id: String,
    val source: String,
    val sourceName: String,
    val episodes: List<String>,
    val poster: String = ""
)

data class PlaybackPayload(
    val groupKey: String,
    val title: String,
    val poster: String,
    val year: String,
    val typeName: String,
    val variants: List<PlaybackVariant>,
    val variantIndex: Int,
    val episodeIndex: Int,
    val startPositionMs: Long = 0
) {
    val currentVariant: PlaybackVariant
        get() = variants[variantIndex.coerceIn(0, (variants.size - 1).coerceAtLeast(0))]
}

fun MovieGroup.toPlaybackPayload(
    variantIndex: Int = 0,
    episodeIndex: Int = 0,
    startPositionMs: Long = 0
): PlaybackPayload {
    val safeVariantIndex = variantIndex.coerceIn(0, (variants.size - 1).coerceAtLeast(0))
    return PlaybackPayload(
        groupKey = key,
        title = title,
        poster = poster,
        year = year,
        typeName = typeName,
        variants = variants.map {
            PlaybackVariant(
                id = it.id,
                source = it.source,
                sourceName = it.sourceName,
                episodes = it.episodes,
                poster = it.poster
            )
        },
        variantIndex = safeVariantIndex,
        episodeIndex = episodeIndex.coerceIn(
            0,
            (variants[safeVariantIndex].episodes.size - 1).coerceAtLeast(0)
        ),
        startPositionMs = startPositionMs
    )
}

/**
 * 播放参数通过内存单例传给独立的播放 Activity，避免把超长选集列表塞进 Intent。
 */
object PlaybackSession {
    var payload: PlaybackPayload? = null
        private set

    fun start(context: Context, payload: PlaybackPayload) {
        this.payload = payload
        context.startActivity(Intent(context, PlayerActivity::class.java))
    }

    fun clear() {
        payload = null
    }
}
