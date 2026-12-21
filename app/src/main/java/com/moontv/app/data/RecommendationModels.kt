package com.moontv.app.data

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import java.util.Locale
import kotlin.math.abs

const val RECOMMENDATION_PAGE_SIZE = 12
internal const val MAX_RECOMMENDATION_PAGE_SIZE = 20

enum class RecommendationTab(val label: String) {
    MOVIE("电影"),
    TV("剧集"),
    SHOW("综艺"),
    CHART("类型榜")
}

enum class MovieCategory(val label: String, val apiValue: String) {
    HOT("热门", "热门"),
    LATEST("最新", "最新"),
    HIGH_RATED("豆瓣高分", "豆瓣高分"),
    HIDDEN_GEMS("冷门佳片", "冷门佳片")
}

enum class MovieRegion(val label: String, val apiValue: String) {
    ALL("全部", "全部"),
    CHINESE("华语", "华语"),
    WESTERN("欧美", "欧美"),
    KOREAN("韩国", "韩国"),
    JAPANESE("日本", "日本")
}

enum class TvType(val label: String, val apiValue: String) {
    ALL("综合", "tv"),
    DOMESTIC("国产剧", "tv_domestic"),
    AMERICAN("美剧", "tv_american"),
    JAPANESE("日剧", "tv_japanese"),
    KOREAN("韩剧", "tv_korean"),
    DOCUMENTARY("纪录片", "tv_documentary"),
    ANIMATION("动画", "tv_animation")
}

enum class ShowType(val label: String, val apiValue: String) {
    ALL("综合", "show"),
    DOMESTIC("国内", "show_domestic"),
    FOREIGN("国外", "show_foreign")
}

enum class ChartGenre(val label: String, val id: String) {
    DRAMA("剧情", "11"),
    COMEDY("喜剧", "24"),
    ACTION("动作", "5"),
    ROMANCE("爱情", "13"),
    SCI_FI("科幻", "17"),
    SUSPENSE("悬疑", "10"),
    ANIMATION("动画", "25"),
    CRIME("犯罪", "3"),
    THRILLER("惊悚", "19"),
    HORROR("恐怖", "20"),
    WAR("战争", "22"),
    FANTASY("奇幻", "16"),
    ADVENTURE("冒险", "15"),
    FAMILY("家庭", "28"),
    HISTORY("历史", "4"),
    DOCUMENTARY("纪录片", "1")
}

sealed interface RecommendationFeed {
    data class Movie(
        val category: MovieCategory,
        val region: MovieRegion
    ) : RecommendationFeed

    data class Tv(val type: TvType) : RecommendationFeed

    data class Show(val type: ShowType) : RecommendationFeed

    data class Chart(val genre: ChartGenre) : RecommendationFeed
}

data class RecommendationQuery(
    val feed: RecommendationFeed,
    val start: Int = 0,
    val limit: Int = RECOMMENDATION_PAGE_SIZE
) {
    val safeStart: Int get() = start.coerceAtLeast(0)
    val safeLimit: Int get() = limit.coerceIn(1, MAX_RECOMMENDATION_PAGE_SIZE)

    val cacheKey: String
        get() = when (val current = feed) {
            is RecommendationFeed.Movie ->
                "movie|${current.category.apiValue}|${current.region.apiValue}"
            is RecommendationFeed.Tv -> "tv|${current.type.apiValue}"
            is RecommendationFeed.Show -> "show|${current.type.apiValue}"
            is RecommendationFeed.Chart -> "chart|${current.genre.id}"
        } + "|$safeStart|$safeLimit"
}

data class RecommendationPage(
    val items: List<RecommendationItem> = emptyList(),
    val start: Int = 0,
    val limit: Int = RECOMMENDATION_PAGE_SIZE,
    val total: Int = 0,
    val hasMore: Boolean = false,
    val fromCache: Boolean = false
)

data class RecommendationItem(
    val id: String,
    val title: String,
    val poster: String,
    val year: String = "",
    val regions: List<String> = emptyList(),
    val genres: List<String> = emptyList(),
    val rating: Double? = null,
    val badge: String? = null,
    val isSeries: Boolean = false,
    val kindLabel: String = "电影",
    val rank: Int? = null
) {
    val yearValue: Int get() = yearValueOf(year)
    val stableKey: String get() = id.ifBlank { "$title|$year" }
    val ratingText: String?
        get() = rating
            ?.takeIf { it > 0.0 && it <= 10.0 }
            ?.let { String.format(Locale.ROOT, "%.1f", it) }

    val metaLine: String
        get() = buildList {
            if (year.isNotBlank()) add(year)
            if (regions.isNotEmpty()) add(regions.take(2).joinToString(" "))
            if (genres.isNotEmpty()) add(genres.take(3).joinToString(" "))
        }.ifEmpty { listOf(kindLabel) }.joinToString(" · ")

    val shortMeta: String
        get() = buildList {
            if (year.isNotBlank()) add(year)
            regions.firstOrNull()?.let(::add) ?: genres.firstOrNull()?.let(::add)
        }.filter { it.isNotBlank() }.ifEmpty { listOf(kindLabel) }.joinToString(" · ")
}

@Serializable
internal data class DoubanRecentHotResponse(
    val total: Int = 0,
    val items: List<DoubanRecentHotItem> = emptyList()
)

@Serializable
internal data class DoubanRecentHotItem(
    val id: String = "",
    val title: String = "",
    val pic: DoubanPic? = null,
    val rating: DoubanRating? = null,
    val uri: String = "",
    @SerialName("card_subtitle")
    val cardSubtitle: String = "",
    @SerialName("is_new")
    val isNew: Boolean = false,
    @SerialName("episodes_info")
    val episodesInfo: String = "",
    val type: String = ""
)

@Serializable
internal data class DoubanPic(
    val large: String = "",
    val normal: String = ""
)

@Serializable
internal data class DoubanRating(
    val count: Int = 0,
    val max: Double = 10.0,
    @SerialName("star_count")
    val starCount: Double = 0.0,
    val value: Double = 0.0
)

@Serializable
internal data class DoubanChartItem(
    val id: String = "",
    val title: String = "",
    @SerialName("cover_url")
    val coverUrl: String = "",
    @SerialName("release_date")
    val releaseDate: String = "",
    val regions: List<String> = emptyList(),
    val types: List<String> = emptyList(),
    val score: String = "",
    @SerialName("vote_count")
    val voteCount: Int = 0,
    val rank: Int = 0
)

internal data class ParsedCardSubtitle(
    val year: String,
    val regions: List<String>,
    val genres: List<String>
)

private val yearPattern = Regex("(?:19|20)\\d{2}")
private val tagSeparator = Regex("[\\s/]+")

internal fun parseYearOf(value: String): String =
    yearPattern.find(value)?.value.orEmpty()

internal fun parseCardSubtitle(value: String): ParsedCardSubtitle {
    val parts = value.split("/").map { it.trim() }.filter { it.isNotEmpty() }
    if (parts.isEmpty()) return ParsedCardSubtitle("", emptyList(), emptyList())
    val hasYear = parseYearOf(parts.first()).isNotBlank()
    val offset = if (hasYear) 1 else 0
    return ParsedCardSubtitle(
        year = if (hasYear) parseYearOf(parts.first()) else "",
        regions = parts.getOrNull(offset)?.let(::splitTags).orEmpty(),
        genres = parts.getOrNull(offset + 1)?.let(::splitTags).orEmpty()
    )
}

private fun splitTags(value: String): List<String> =
    value.split(tagSeparator).map { it.trim() }.filter { it.isNotEmpty() }

internal fun DoubanRecentHotItem.toRecommendationItem(
    isSeries: Boolean,
    kindLabel: String
): RecommendationItem? {
    val cleanTitle = title.trim()
    if (cleanTitle.isBlank()) return null
    val subtitle = parseCardSubtitle(cardSubtitle)
    val cleanEpisodes = episodesInfo.trim()
    val badge = cleanEpisodes.takeIf { it.isNotEmpty() }
        ?: when {
            isNew && isSeries -> "新上线"
            isNew -> "新片"
            else -> null
        }
    val poster = pic?.large?.trim()?.takeIf { it.isNotEmpty() }
        ?: pic?.normal?.trim().orEmpty()
    return RecommendationItem(
        id = id.trim().ifBlank { "hot:$cleanTitle|${subtitle.year}" },
        title = cleanTitle,
        poster = poster,
        year = subtitle.year,
        regions = subtitle.regions,
        genres = subtitle.genres,
        rating = rating?.value?.takeIf { it > 0.0 && it <= 10.0 },
        badge = badge,
        isSeries = isSeries,
        kindLabel = kindLabel
    )
}

internal fun DoubanChartItem.toRecommendationItem(): RecommendationItem? {
    val cleanTitle = title.trim()
    if (cleanTitle.isBlank()) return null
    // 类型榜的 release_date 常为重映日期（经典片会显示最近重映年份），首页不展示。
    val rawYear = parseYearOf(releaseDate)
    val cleanRank = rank.takeIf { it > 0 }
    return RecommendationItem(
        id = id.trim().ifBlank { "chart:$cleanTitle|$rawYear" },
        title = cleanTitle,
        poster = coverUrl.trim(),
        year = "",
        regions = regions.map { it.trim() }.filter { it.isNotEmpty() },
        genres = types.map { it.trim() }.filter { it.isNotEmpty() },
        rating = score.toDoubleOrNull()?.takeIf { it > 0.0 && it <= 10.0 },
        badge = cleanRank?.let { "TOP $it" },
        isSeries = false,
        kindLabel = "电影",
        rank = cleanRank
    )
}

/**
 * 从搜索聚合结果里为推荐条目选出最合适的片源：
 * 优先同名条目，其次匹配电影/剧集类型与年份，再按搜索相关度排序。
 */
fun selectRecommendationMatch(
    groups: List<MovieGroup>,
    item: RecommendationItem
): MovieGroup? {
    if (groups.isEmpty()) return null
    val targetTitle = normalizeTitle(item.title)
    val exact = groups.filter { it.normalizedTitle == targetTitle }
    val candidates = if (exact.isNotEmpty()) exact else groups.filter { it.score > 0 }
    if (candidates.isEmpty()) return null
    val targetYear = item.yearValue
    return candidates.minWithOrNull(
        compareBy<MovieGroup> { if (it.isSeries == item.isSeries) 0 else 1 }
            .thenBy {
                if (targetYear > 0 && it.yearValue > 0) {
                    abs(it.yearValue - targetYear)
                } else {
                    5000
                }
            }
            .thenByDescending { it.score }
            .thenByDescending { it.yearValue }
            .thenBy { it.title }
    )
}
