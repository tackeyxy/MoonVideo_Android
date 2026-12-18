package com.moontv.app.data

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import java.util.Locale

@Serializable
data class SearchResponse(
    val results: List<MovieResult> = emptyList()
)

@Serializable
data class MovieResult(
    val id: String = "",
    val title: String = "",
    val poster: String = "",
    val episodes: List<String> = emptyList(),
    val source: String = "",
    @SerialName("source_name")
    val sourceName: String = "",
    @SerialName("class")
    val category: String = "",
    val year: String = "",
    val desc: String = "",
    @SerialName("type_name")
    val typeName: String = "",
    @SerialName("douban_id")
    val doubanId: Long = 0L
)

@Serializable
data class MovieGroup(
    val key: String,
    val title: String,
    val normalizedTitle: String,
    val year: String,
    val yearValue: Int,
    val typeName: String,
    val isSeries: Boolean,
    val poster: String,
    val description: String,
    val variants: List<MovieResult>,
    val score: Int
) {
    val primary: MovieResult get() = variants.first()
    val episodeCount: Int get() = variants.maxOfOrNull { it.episodes.size } ?: 0
    val sourceCount: Int get() = variants.size
    val hasMultipleSources: Boolean get() = variants.size > 1
}

private val titleSeparators = Regex("[\\s\\p{P}\\p{S}]+")
private val seriesTypePattern = Regex(
    "电视剧|连续剧|剧集|短剧|微短剧|国产剧|港剧|台剧|日剧|韩剧|美剧|英剧|泰剧|海外剧|" +
        "新加坡剧|印度剧|动漫|番剧|动画剧|综艺",
    RegexOption.IGNORE_CASE
)

fun normalizeTitle(value: String): String {
    return value.replace(titleSeparators, "").lowercase(Locale.ROOT)
}

fun yearValueOf(year: String): Int {
    val digits = year.filter { it.isDigit() }
    return if (digits.length >= 4) digits.take(4).toIntOrNull() ?: 0 else 0
}

/** 单集剧集仍需按类型识别为剧集，避免与同名电影或其它多集线路拆组。 */
fun MovieResult.isSeriesLike(): Boolean {
    if (episodes.size > 1) return true
    val typeText = "$typeName $category".trim()
    return typeText.isNotEmpty() && seriesTypePattern.containsMatchIn(typeText)
}

/**
 * 把接口返回的多线路结果按“片名 + 年份 + 电影/剧集”聚合，过滤重复线路，
 * 并按与搜索词的匹配程度、年份进行排序。
 */
fun buildMovieGroups(results: List<MovieResult>, query: String): List<MovieGroup> {
    if (results.isEmpty()) return emptyList()

    val normalizedQuery = normalizeTitle(query)
    val buckets = LinkedHashMap<String, MutableList<MovieResult>>()

    results.forEach { item ->
        if (item.title.isBlank() || item.episodes.isEmpty()) return@forEach
        val normalized = normalizeTitle(item.title)
        val isSeries = item.isSeriesLike()
        val yearKey = yearValueOf(item.year).takeIf { it > 0 }?.toString() ?: "unknown"
        val key = "$normalized|$yearKey|${if (isSeries) "tv" else "movie"}"
        buckets.getOrPut(key) { mutableListOf() }.add(item)
    }

    return buckets.mapNotNull { (key, rawVariants) ->
        val variants = rawVariants
            .distinctBy { "${it.source}|${it.id}|${it.episodes.firstOrNull().orEmpty()}" }
            .sortedWith(
                compareByDescending<MovieResult> { it.episodes.size }
                    .thenBy { it.sourceName }
            )
        val best = variants.firstOrNull() ?: return@mapNotNull null
        val normalized = normalizeTitle(best.title)
        val isSeries = best.isSeriesLike()
        // 接口也会按演员/简介命中（例如搜“张若昀”时标题里没有关键词），
        // 因此标题未命中时再匹配简介与类型，避免把演员搜索全部误判为弱相关。
        val normalizedDescription = normalizeTitle(
            variants.joinToString(" ") {
                listOf(it.desc, it.category, it.typeName, it.year).joinToString(" ")
            }
        )
        val titleScore = when {
            normalizedQuery.isEmpty() -> 0
            normalized == normalizedQuery -> 10_000
            normalized.startsWith(normalizedQuery) -> 8_000 + normalizedQuery.length * 10
            normalized.contains(normalizedQuery) -> 6_000 + normalizedQuery.length * 10 -
                (normalized.length - normalizedQuery.length).coerceAtLeast(0)
            else -> 0
        }
        val score = when {
            titleScore > 0 -> titleScore
            normalizedQuery.isNotEmpty() && normalizedDescription.contains(normalizedQuery) ->
                4_000 + normalizedQuery.length * 10
            else -> 0
        }
        val description = variants.maxByOrNull { it.desc.length }?.desc.orEmpty()
        val poster = variants.firstOrNull { it.poster.isNotBlank() }?.poster.orEmpty()
        val typeName = variants.firstOrNull { it.typeName.isNotBlank() }?.typeName
            ?: variants.firstOrNull { it.category.isNotBlank() }?.category
            ?: if (isSeries) "剧集" else "电影"

        MovieGroup(
            key = key,
            title = best.title,
            normalizedTitle = normalized,
            year = best.year.ifBlank { "未知" },
            yearValue = yearValueOf(best.year),
            typeName = typeName,
            isSeries = isSeries,
            poster = poster,
            description = description,
            variants = variants,
            score = score
        )
    }.sortedWith(
        compareByDescending<MovieGroup> { it.score }
            .thenByDescending { it.yearValue }
            .thenBy { it.title }
    )
}
