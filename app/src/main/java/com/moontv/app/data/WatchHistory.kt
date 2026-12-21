package com.moontv.app.data

import android.content.Context
import android.content.SharedPreferences
import com.moontv.app.util.writeTextAtomically
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import java.util.concurrent.Executors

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
    val variantId: String = "",
    val episodeIndex: Int = 0,
    val positionMs: Long = 0,
    val durationMs: Long = 0,
    val episodes: List<String> = emptyList(),
    val series: Boolean = false,
    val updatedAt: Long = 0
) {
    val isSeries: Boolean get() = series || episodes.size > 1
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
                id = variantId.ifBlank { groupKey },
                source = source,
                sourceName = sourceName,
                episodes = episodes,
                poster = poster
            )
        ),
        variantIndex = 0,
        episodeIndex = episodeIndex.coerceIn(0, (episodes.size - 1).coerceAtLeast(0)),
        // 已完成的记录从 0 开始重播，避免一打开就停在片尾。
        startPositionMs = if (completed) 0L else positionMs,
        isSeries = isSeries
    )

    /**
     * 线路顺序可能随搜索结果变化，因此优先用 variantId/source 查找真实线路，
     * 旧版本没有 variantId 的记录再回退到线路内容与索引匹配。
     */
    fun resolveVariantIndex(group: MovieGroup): Int {
        val variants = group.variants
        if (variants.isEmpty()) return 0
        if (variantId.isNotBlank()) {
            val byId = variants.indexOfFirst {
                it.id == variantId && (source.isBlank() || it.source == source)
            }
            if (byId >= 0) return byId
        }
        if (source.isNotBlank()) {
            val bySourceAndEpisodes = variants.indexOfFirst {
                it.source == source && it.episodes == episodes
            }
            if (bySourceAndEpisodes >= 0) return bySourceAndEpisodes
            val bySource = variants.indexOfFirst { it.source == source }
            if (bySource >= 0) return bySource
        }
        if (sourceName.isNotBlank()) {
            val byName = variants.indexOfFirst { it.sourceName == sourceName }
            if (byName >= 0) return byName
        }
        return variantIndex.coerceIn(0, variants.lastIndex)
    }

    fun matchesVariant(variantId: String, source: String, fallbackIndex: Int): Boolean {
        if (this.variantId.isNotBlank() && variantId.isNotBlank()) {
            return this.variantId == variantId && (this.source.isBlank() || this.source == source)
        }
        return variantIndex == fallbackIndex &&
            (this.source.isBlank() || source.isBlank() || this.source == source)
    }
}

@Serializable
private data class WatchHistoryData(val records: List<WatchRecord> = emptyList())

/**
 * 本地观看记录，用来在首页显示“继续观看”和恢复播放进度。
 * 与搜索记录不同，观看记录会持久化保存。
 */
object WatchHistory {
    private const val LEGACY_PREFS_NAME = "moonwatch_history"
    private const val LEGACY_KEY_RECORDS = "records"
    private const val FILE_NAME = "watch_history.json"
    private const val MAX_RECORDS = 48

    private val json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
        encodeDefaults = true
    }
    private var stateDir: File? = null
    private var legacyPrefs: SharedPreferences? = null
    private val writer = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "watch-history-writer").apply { isDaemon = true }
    }
    private val _records = MutableStateFlow<List<WatchRecord>>(emptyList())
    val records: StateFlow<List<WatchRecord>> = _records.asStateFlow()

    fun init(context: Context) {
        if (stateDir != null) return
        val appContext = context.applicationContext
        val dir = File(appContext.filesDir, "state").apply { mkdirs() }
        stateDir = dir
        val prefs = appContext.getSharedPreferences(LEGACY_PREFS_NAME, Context.MODE_PRIVATE)
        legacyPrefs = prefs
        val file = File(dir, FILE_NAME)
        val raw = if (file.isFile) {
            runCatching { file.readText(Charsets.UTF_8) }.getOrNull()
        } else {
            prefs.getString(LEGACY_KEY_RECORDS, null)
        }
        _records.value = decode(raw)
        if (!file.isFile && raw != null) {
            val migrated = encode(_records.value)
            if (migrated != null) {
                runCatching { writeTextAtomically(file, migrated) }
                prefs.edit().remove(LEGACY_KEY_RECORDS).apply()
            }
        }
    }

    fun upsert(record: WatchRecord) {
        if (record.groupKey.isBlank() || record.episodes.isEmpty()) return
        val current = _records.value
        val next = buildList {
            add(record.copy(updatedAt = System.currentTimeMillis()))
            addAll(current.filterNot { it.groupKey == record.groupKey })
        }.take(MAX_RECORDS)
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
        legacyPrefs?.edit()?.remove(LEGACY_KEY_RECORDS)?.apply()
        val dir = stateDir ?: return
        writer.execute {
            runCatching { File(dir, FILE_NAME).delete() }
        }
    }

    private fun decode(raw: String?): List<WatchRecord> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            json.decodeFromString(WatchHistoryData.serializer(), raw).records
        }.getOrDefault(emptyList())
            .filter { it.groupKey.isNotBlank() && it.episodes.isNotEmpty() }
            .sortedByDescending { it.updatedAt }
    }

    private fun persist(records: List<WatchRecord>) {
        val raw = encode(records) ?: return
        val dir = stateDir ?: return
        writer.execute {
            runCatching { writeTextAtomically(File(dir, FILE_NAME), raw) }
        }
    }

    private fun encode(records: List<WatchRecord>): String? {
        return runCatching {
            json.encodeToString(
                WatchHistoryData.serializer(),
                WatchHistoryData(records)
            )
        }.getOrNull()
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
