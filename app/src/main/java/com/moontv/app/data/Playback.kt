package com.moontv.app.data

import android.content.Context
import android.content.Intent
import com.moontv.app.PlayerActivity
import com.moontv.app.util.writeTextAtomically
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.util.concurrent.Executors

@Serializable
data class PlaybackVariant(
    val id: String,
    val source: String,
    val sourceName: String,
    val episodes: List<String>,
    val poster: String = ""
)

@Serializable
data class PlaybackPayload(
    val groupKey: String,
    val title: String,
    val poster: String,
    val year: String,
    val typeName: String,
    val variants: List<PlaybackVariant>,
    val variantIndex: Int,
    val episodeIndex: Int,
    val startPositionMs: Long = 0,
    val isSeries: Boolean = false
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
        startPositionMs = startPositionMs,
        isSeries = isSeries
    )
}

/**
 * 播放参数通过进程内单例 + 文件快照传给独立的播放 Activity：
 * 避免把超长选集列表塞进 Intent，同时在进程被系统回收后仍能恢复播放页。
 */
object PlaybackSession {
    private const val FILE_NAME = "playback_session.json"
    private val json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
        encodeDefaults = true
    }
    private val writer = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "playback-session-writer").apply { isDaemon = true }
    }

    @Volatile
    var payload: PlaybackPayload? = null
        private set

    fun start(context: Context, payload: PlaybackPayload) {
        this.payload = payload
        persist(context.applicationContext, payload)
        context.startActivity(Intent(context, PlayerActivity::class.java))
    }

    fun update(context: Context, payload: PlaybackPayload) {
        if (payload.groupKey.isBlank() || payload.variants.isEmpty()) return
        this.payload = payload
        persist(context.applicationContext, payload)
    }

    fun restore(context: Context): PlaybackPayload? {
        payload?.let { return it }
        val restored = read(context.applicationContext) ?: return null
        payload = restored
        return restored
    }

    fun clear(context: Context? = null) {
        payload = null
        if (context == null) return
        val file = File(context.applicationContext.filesDir, FILE_NAME)
        writer.execute {
            runCatching { file.delete() }
        }
    }

    private fun persist(context: Context, payload: PlaybackPayload) {
        val raw = runCatching { json.encodeToString(payload) }.getOrNull() ?: return
        val file = File(context.filesDir, FILE_NAME)
        writer.execute {
            runCatching { writeTextAtomically(file, raw) }
        }
    }

    private fun read(context: Context): PlaybackPayload? {
        val file = File(context.filesDir, FILE_NAME)
        if (!file.isFile) return null
        return runCatching {
            json.decodeFromString<PlaybackPayload>(file.readText(Charsets.UTF_8))
        }.getOrNull()?.takeIf { payload ->
            payload.groupKey.isNotBlank() &&
                payload.variants.isNotEmpty() &&
                payload.variants.any { it.episodes.isNotEmpty() }
        }
    }
}
