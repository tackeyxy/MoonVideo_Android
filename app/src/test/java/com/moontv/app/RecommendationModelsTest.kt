package com.moontv.app

import com.moontv.app.data.ChartGenre
import com.moontv.app.data.DoubanChartItem
import com.moontv.app.data.DoubanPic
import com.moontv.app.data.DoubanRating
import com.moontv.app.data.DoubanRecentHotItem
import com.moontv.app.data.MovieCategory
import com.moontv.app.data.MovieGroup
import com.moontv.app.data.MovieRegion
import com.moontv.app.data.MovieResult
import com.moontv.app.data.RecommendationFeed
import com.moontv.app.data.RecommendationItem
import com.moontv.app.data.RecommendationQuery
import com.moontv.app.data.TvType
import com.moontv.app.data.buildMovieGroups
import com.moontv.app.data.parseCardSubtitle
import com.moontv.app.data.selectRecommendationMatch
import com.moontv.app.data.toRecommendationItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RecommendationModelsTest {
    @Test
    fun `parses recent hot movie card subtitle`() {
        val parsed = parseCardSubtitle(
            "2026 / 西班牙 / 剧情 悬疑 惊悚 犯罪 / 奥里奥尔·保罗 / 爱德华·费尔南德斯 马里奥·卡萨斯"
        )

        assertEquals("2026", parsed.year)
        assertEquals(listOf("西班牙"), parsed.regions)
        assertEquals(listOf("剧情", "悬疑", "惊悚", "犯罪"), parsed.genres)
    }

    @Test
    fun `parses subtitle without year and with multiple regions`() {
        val parsed = parseCardSubtitle("美国 英国 / 剧情 动作 科幻 / 某导演 / 演员甲 演员乙")

        assertEquals("", parsed.year)
        assertEquals(listOf("美国", "英国"), parsed.regions)
        assertEquals(listOf("剧情", "动作", "科幻"), parsed.genres)
    }

    @Test
    fun `maps recent hot tv item with episode badge`() {
        val mapped = DoubanRecentHotItem(
            id = "35170007",
            title = "雪中悍刀行",
            pic = DoubanPic(
                large = "https://img3.doubanio.com/large.jpg",
                normal = "https://img3.doubanio.com/normal.jpg"
            ),
            rating = DoubanRating(value = 0.0),
            cardSubtitle = "2026 / 中国大陆 / 剧情 动作 动画 武侠 古装 / 导演 / 演员",
            isNew = true,
            episodesInfo = "更新至4集",
            type = "tv"
        ).toRecommendationItem(isSeries = true, kindLabel = "剧集")

        requireNotNull(mapped)
        assertEquals("https://img3.doubanio.com/large.jpg", mapped.poster)
        assertEquals("更新至4集", mapped.badge)
        assertTrue(mapped.isSeries)
        assertEquals("剧集", mapped.kindLabel)
        assertNull(mapped.ratingText)
        assertEquals("2026 · 中国大陆 · 剧情 动作 动画", mapped.metaLine)
        assertEquals("2026 · 中国大陆", mapped.shortMeta)
    }

    @Test
    fun `maps new movie without episodes and falls back to normal poster`() {
        val mapped = DoubanRecentHotItem(
            id = "1",
            title = "新电影",
            pic = DoubanPic(normal = "https://img9.doubanio.com/normal.jpg"),
            rating = DoubanRating(value = 8.0),
            cardSubtitle = "2026 / 中国大陆 / 剧情",
            isNew = true
        ).toRecommendationItem(isSeries = false, kindLabel = "电影")

        requireNotNull(mapped)
        assertEquals("https://img9.doubanio.com/normal.jpg", mapped.poster)
        assertEquals("新片", mapped.badge)
        assertEquals("8.0", mapped.ratingText)
    }

    @Test
    fun `blank recent hot title is ignored`() {
        val mapped = DoubanRecentHotItem(title = "   ").toRecommendationItem(
            isSeries = false,
            kindLabel = "电影"
        )

        assertNull(mapped)
    }

    @Test
    fun `maps chart item with rank and score`() {
        val mapped = DoubanChartItem(
            id = "1291546",
            title = "霸王别姬",
            coverUrl = "https://img3.doubanio.com/cover.jpg",
            releaseDate = "1993-07-26",
            regions = listOf("中国大陆", "中国香港"),
            types = listOf("剧情", "爱情", "同性"),
            score = "9.6",
            voteCount = 2_000_000,
            rank = 2
        ).toRecommendationItem()

        requireNotNull(mapped)
        assertEquals("", mapped.year)
        assertEquals("TOP 2", mapped.badge)
        assertEquals(2, mapped.rank)
        assertEquals("9.6", mapped.ratingText)
        assertEquals("电影", mapped.kindLabel)
        assertEquals("中国大陆 中国香港 · 剧情 爱情 同性", mapped.metaLine)
        assertEquals("中国大陆", mapped.shortMeta)
    }

    @Test
    fun `query computes stable cache key and clamps paging values`() {
        val query = RecommendationQuery(
            feed = RecommendationFeed.Movie(MovieCategory.HIGH_RATED, MovieRegion.CHINESE),
            start = -3,
            limit = 99
        )

        assertEquals(0, query.safeStart)
        assertEquals(20, query.safeLimit)
        assertEquals("movie|豆瓣高分|华语|0|20", query.cacheKey)

        val chart = RecommendationQuery(
            feed = RecommendationFeed.Chart(ChartGenre.SUSPENSE),
            start = 12,
            limit = 12
        )
        assertEquals("chart|10|12|12", chart.cacheKey)
    }

    @Test
    fun `select match prefers exact title then type and year`() {
        val title = "千与千寻"
        val movie = group(
            title = title,
            year = "2001",
            isSeries = false,
            score = 10_000
        )
        val wrongYear = group(
            title = title,
            year = "2019",
            isSeries = false,
            score = 10_000
        )
        val series = group(
            title = title,
            year = "2001",
            isSeries = true,
            score = 10_000
        )
        val item = RecommendationItem(
            id = "1291561",
            title = title,
            poster = "",
            year = "2001",
            isSeries = false
        )

        val selected = selectRecommendationMatch(
            groups = listOf(series, wrongYear, movie),
            item = item
        )

        assertEquals(movie, selected)
    }

    @Test
    fun `select match returns null when only unrelated weak results exist`() {
        val unrelated = group(
            title = "完全不同的片子",
            year = "2026",
            isSeries = false,
            score = 0
        )
        val item = RecommendationItem(
            id = "1",
            title = "想看的电影",
            poster = "",
            year = "2026"
        )

        assertNull(selectRecommendationMatch(listOf(unrelated), item))
    }

    @Test
    fun `select match allows relevant non exact title fallback`() {
        val titled = MovieResult(
            id = "1",
            title = "想看的电影：特别篇",
            episodes = listOf("https://example.com/1.m3u8"),
            source = "a",
            year = "2025",
            typeName = "剧情片"
        )
        val groups = buildMovieGroups(listOf(titled), "想看的电影")
        val item = RecommendationItem(
            id = "1",
            title = "想看的电影",
            poster = "",
            year = "2025",
            isSeries = false
        )

        val selected = selectRecommendationMatch(groups, item)

        requireNotNull(selected)
        assertEquals("想看的电影：特别篇", selected.title)
    }

    private fun group(
        title: String,
        year: String,
        isSeries: Boolean,
        score: Int
    ): MovieGroup {
        val item = MovieResult(
            id = "id-$title-$year-$isSeries",
            title = title,
            episodes = if (isSeries) {
                listOf("https://example.com/1.m3u8", "https://example.com/2.m3u8")
            } else {
                listOf("https://example.com/movie.m3u8")
            },
            source = "a",
            sourceName = "线路A",
            year = year,
            typeName = if (isSeries) "国产剧" else "剧情片"
        )
        return MovieGroup(
            key = "$title|$year|${if (isSeries) "tv" else "movie"}",
            title = title,
            normalizedTitle = title,
            year = year,
            yearValue = year.toInt(),
            typeName = item.typeName,
            isSeries = isSeries,
            poster = "",
            description = "",
            variants = listOf(item),
            score = score
        )
    }
}
