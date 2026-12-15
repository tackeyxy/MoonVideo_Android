package com.moontv.app.util

/**
 * 返回选集网格的展示顺序。元素始终是真实的 0-based 集索引：
 * 倒序只反转展示序列，点击、选中态和播放器跳转继续使用真实索引，避免集号错位。
 */
fun episodeDisplayIndices(count: Int, reversed: Boolean): List<Int> {
    if (count <= 0) return emptyList()
    return if (reversed) (count - 1 downTo 0).toList() else (0 until count).toList()
}
