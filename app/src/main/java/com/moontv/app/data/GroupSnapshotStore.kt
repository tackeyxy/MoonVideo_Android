package com.moontv.app.data

import android.content.Context
import com.moontv.app.util.sha256Hex
import com.moontv.app.util.writeTextAtomically
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.util.concurrent.Executors

/**
 * 持久化最近打开过的影片详情快照。
 * 详情页导航只传 groupKey，进程重建后仍能恢复线路、海报和选集数据。
 */
object GroupSnapshotStore {
    private const val DIR_NAME = "group_snapshots"
    private const val MAX_FILES = 24
    private const val MEMORY_LIMIT = 8

    private val json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
        encodeDefaults = true
    }
    private val lock = Any()
    private val memory = object : LinkedHashMap<String, MovieGroup>(MEMORY_LIMIT, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, MovieGroup>?): Boolean =
            size > MEMORY_LIMIT
    }
    private val writer = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "group-snapshot-writer").apply { isDaemon = true }
    }

    fun put(context: Context, group: MovieGroup) {
        synchronized(lock) {
            memory[group.key] = group
        }
        val appContext = context.applicationContext
        writer.execute {
            runCatching {
                val dir = File(appContext.filesDir, DIR_NAME).apply { mkdirs() }
                val target = File(dir, "${sha256Hex(group.key)}.json")
                writeTextAtomically(target, json.encodeToString(group))
                target.setLastModified(System.currentTimeMillis())
                trim(dir)
            }
        }
    }

    fun find(context: Context, key: String): MovieGroup? {
        synchronized(lock) {
            memory[key]?.let { return it }
        }
        val file = File(
            File(context.applicationContext.filesDir, DIR_NAME),
            "${sha256Hex(key)}.json"
        )
        if (!file.isFile) return null
        val group = runCatching {
            json.decodeFromString<MovieGroup>(file.readText(Charsets.UTF_8))
        }.getOrNull()?.takeIf { it.key == key } ?: return null
        synchronized(lock) {
            memory[key] = group
        }
        return group
    }

    private fun trim(dir: File) {
        val files = dir.listFiles { file -> file.isFile && file.name.endsWith(".json") }
            ?.sortedByDescending { it.lastModified() }
            ?: return
        files.drop(MAX_FILES).forEach { it.delete() }
    }
}
