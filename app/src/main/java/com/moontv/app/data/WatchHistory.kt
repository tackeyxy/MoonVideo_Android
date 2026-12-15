package com.moontv.app.data

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
data class WatchRecord(
    val groupKey: String = "",
    val title: String = "",
    val poster: String = "",
    val year: String = "",
    val typeName: String = "",
    val source: String = "",
    val sourceName: String = "",
    val variantIndex: Int = 0,
    val episodeIndex: Int = 0,
    val positionMs: Long = 0,
    val durationMs: Long = 0,
    val episodes: List<String> = emptyList(),
    val updatedAt: Long = 0
) {
    val isSeries: Boolean get() = episodes.size > 1
    val episodeLabel: String get() = if (isSeries) "第${episodeIndex + 1}集" else "正片"
    val progress: Float
        get() = if (durationMs > 0) (positionMs.toFloat() / durationMs).coerceIn(0f, 1f) else 0f
    val completed: Boolean
        get() = durationMs > 0 && positionMs >= durationMs * 0.96

    fun toPlaybackPayload(): PlaybackPayload = PlaybackPayload(
        groupKey = groupKey,
        title = title,
        poster = poster,
        year = year,
        typeName = typeName,
        variants = listOf(
            PlaybackVariant(
                id = groupKey,
                source = source,
                sourceName = sourceName,
                episodes = episodes,
                poster = poster
            )
        ),
        variantIndex = 0,
        episodeIndex = episodeIndex.coerceIn(0, (episodes.size - 1).coerceAtLeast(0)),
        // 已完成的记录从 0 开始重播，避免一打开就停在片尾。
        startPositionMs = if (completed) 0L else positionMs
    )
}

@Serializable
private data class WatchHistoryData(val records: List<WatchRecord> = emptyList())

/**
 * 本地观看记录，用来在首页显示“继续观看”和恢复播放进度。
 * 与搜索记录不同，观看记录会持久化保存。
 */
object WatchHistory {
    private const val PREFS_NAME = "moonwatch_history"
    private const val KEY_RECORDS = "records"

    private val json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
    }
    private var prefs: SharedPreferences? = null
    private val _records = MutableStateFlow<List<WatchRecord>>(emptyList())
    val records: StateFlow<List<WatchRecord>> = _records.asStateFlow()

    fun init(context: Context) {
        if (prefs != null) return
        prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val raw = prefs?.getString(KEY_RECORDS, null) ?: return
        _records.value = runCatching {
            json.decodeFromString(WatchHistoryData.serializer(), raw).records
        }.getOrDefault(emptyList())
            .filter { it.groupKey.isNotBlank() && it.episodes.isNotEmpty() }
            .sortedByDescending { it.updatedAt }
    }

    fun upsert(record: WatchRecord) {
        if (record.groupKey.isBlank() || record.episodes.isEmpty()) return
        val current = _records.value
        val next = buildList {
            add(record.copy(updatedAt = System.currentTimeMillis()))
            addAll(current.filterNot { it.groupKey == record.groupKey })
        }.take(12)
        _records.value = next
        persist(next)
    }

    fun find(groupKey: String): WatchRecord? = _records.value.firstOrNull { it.groupKey == groupKey }

    fun remove(groupKey: String) {
        val next = _records.value.filterNot { it.groupKey == groupKey }
        _records.value = next
        persist(next)
    }

    fun clear() {
        _records.value = emptyList()
        prefs?.edit()?.remove(KEY_RECORDS)?.apply()
    }

    private fun persist(records: List<WatchRecord>) {
        val raw = json.encodeToString(
            WatchHistoryData.serializer(),
            WatchHistoryData(records)
        )
        prefs?.edit()?.putString(KEY_RECORDS, raw)?.apply()
    }
}

@Serializable
data class UpdateManifest(
    val versionName: String = "",
    val versionCode: Int = 0,
    val notes: String = "",
    val downloadUrl: String = "",
    val size: Long = 0,
    val sha256: String = ""
)
