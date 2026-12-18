package com.moontv.app

import com.moontv.app.data.MovieGroup
import com.moontv.app.data.MovieResult
import com.moontv.app.data.buildMovieGroups
import com.moontv.app.data.normalizeTitle
import com.moontv.app.ui.SearchUiState
import com.moontv.app.ui.TypeFilter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GroupingTest {
    private fun movie(
        title: String,
        year: String = "2024",
        episodes: Int = 1,
        desc: String = "",
        source: String = "source-a",
        sourceName: String = "线路A"
    ) = MovieResult(
        id = "$title-$source",
        title = title,
        poster = "https://example.com/poster.jpg",
        episodes = (1..episodes).map { "https://example.com/$source/$it.m3u8" },
        source = source,
        sourceName = sourceName,
        year = year,
        desc = desc,
        typeName = if (episodes > 1) "国产剧" else "电影"
    )

    @Test
    fun `title match is relevant and unrelated result stays weak`() {
        val raw = listOf(
            movie("庆余年", year = "2019", episodes = 46),
            movie("完全无关的影片", year = "2024")
        )
        val groups = buildMovieGroups(raw, "庆余年")
        val relevant = groups.filter { it.score > 0 }

        assertEquals(1, relevant.size)
        assertEquals("庆余年", relevant.first().title)
        assertTrue(groups.any { it.title == "完全无关的影片" && it.score == 0 })
    }

    @Test
    fun `actor name found in description is treated as relevant`() {
        val raw = listOf(
            movie("警察荣誉", year = "2022", episodes = 38, desc = "张若昀、白鹿主演的都市剧"),
            movie("完全无关的影片", year = "2024", desc = "没有相关演员")
        )
        val groups = buildMovieGroups(raw, "张若昀")
        val relevant = groups.filter { it.score > 0 }

        assertEquals(1, relevant.size)
        assertEquals("警察荣誉", relevant.first().title)
    }

    @Test
    fun `nonsense query has no relevant groups`() {
        val raw = listOf(
            movie("不存在的罪人", desc = "悬疑电影"),
            movie("海墘新路", desc = "家庭电影")
        )
        val groups = buildMovieGroups(raw, "不存在片名xyz")

        assertEquals(2, groups.size)
        assertTrue(groups.all { it.score == 0 })
    }

    @Test
    fun `same title year and type are aggregated into one group`() {
        val raw = listOf(
            movie("庆余年", year = "2019", episodes = 46, source = "s1", sourceName = "线路A"),
            movie("庆余年", year = "2019", episodes = 46, source = "s2", sourceName = "线路B"),
            movie("庆余年", year = "2024", episodes = 31, source = "s3", sourceName = "线路C")
        )
        val groups = buildMovieGroups(raw, "庆余年")
        val firstSeason = groups.first { it.year == "2019" }

        assertEquals(2, firstSeason.variants.size)
        assertEquals(2, firstSeason.sourceCount)
        assertTrue(firstSeason.hasMultipleSources)
        assertEquals(46, firstSeason.episodeCount)
        // 不同年份不会被合并
        assertEquals(2, groups.size)
    }

    @Test
    fun `movie and series with the same title stay separate`() {
        val raw = listOf(
            movie("同名作品", year = "2024", episodes = 1),
            movie("同名作品", year = "2024", episodes = 12)
        )
        val groups = buildMovieGroups(raw, "同名作品")

        assertEquals(2, groups.size)
        assertEquals(1, groups.count { it.isSeries })
        assertEquals(1, groups.count { !it.isSeries })
    }

    @Test
    fun `normalization ignores spaces and punctuation`() {
        assertEquals(normalizeTitle("庆余年 第一季"), normalizeTitle("庆余年·第一季"))
        assertEquals(normalizeTitle("The Last of Us"), normalizeTitle("the last of us"))
    }

    @Test
    fun `zero relevant matches open the filtered state instead of dumping all results`() {
        val groups: List<MovieGroup> = buildMovieGroups(
            listOf(
                movie("不存在的罪人"),
                movie("海墘新路")
            ),
            "不存在片名xyz"
        )
        val filtered = SearchUiState(
            submittedQuery = "不存在片名xyz",
            allGroups = groups,
            rawCount = groups.size
        )

        assertTrue(filtered.hasRelevantFilter)
        assertTrue(filtered.displayedGroups.isEmpty())
        assertEquals(0, filtered.baseCount)
        assertEquals(groups.size, filtered.allGroups.size)

        val showAll = filtered.copy(showAll = true, typeFilter = TypeFilter.ALL)
        assertEquals(groups.size, showAll.displayedGroups.size)
        assertEquals(groups.size, showAll.baseCount)
    }

    @Test
    fun `base count stays correct when a type filter is selected`() {
        val groups = buildMovieGroups(
            listOf(
                movie("庆余年", year = "2019", episodes = 46),
                movie("庆余年 电影版", year = "2024", episodes = 1)
            ),
            "庆余年"
        )
        val state = SearchUiState(
            submittedQuery = "庆余年",
            allGroups = groups,
            rawCount = groups.size
        )
        val onlyMovies = state.copy(typeFilter = TypeFilter.MOVIE)

        assertEquals(2, state.baseCount)
        assertEquals(2, onlyMovies.baseCount)
        assertEquals(1, onlyMovies.displayedGroups.size)
        assertFalse(onlyMovies.displayedGroups.any { it.isSeries })
    }

    @Test
    fun `single episode result with series type is grouped with multi episode sources`() {
        val raw = listOf(
            movie("庆余年", year = "2019", episodes = 1, source = "s1", sourceName = "线路A")
                .copy(typeName = "国产剧", category = "剧集"),
            movie("庆余年", year = "2019", episodes = 46, source = "s2", sourceName = "线路B")
                .copy(typeName = "国产剧", category = "剧集")
        )
        val groups = buildMovieGroups(raw, "庆余年")

        assertEquals(1, groups.size)
        val group = groups.single()
        assertTrue(group.isSeries)
        assertEquals(2, group.variants.size)
    }

    @Test
    fun `movie type stays movie even when only one episode exists`() {
        val raw = listOf(
            movie("某部电影", year = "2024", episodes = 1)
                .copy(typeName = "剧情片", category = "电影")
        )
        val group = buildMovieGroups(raw, "某部电影").single()

        assertFalse(group.isSeries)
        assertEquals("剧情片", group.typeName)
    }

    @Test
    fun `year formatting variants are merged into one group`() {
        val raw = listOf(
            movie("庆余年", year = "2019", episodes = 46, source = "s1", sourceName = "线路A")
                .copy(typeName = "国产剧"),
            movie("庆余年", year = "2019年", episodes = 46, source = "s2", sourceName = "线路B")
                .copy(typeName = "国产剧")
        )
        val groups = buildMovieGroups(raw, "庆余年")

        assertEquals(1, groups.size)
        assertEquals(2, groups.single().variants.size)
        assertEquals(2019, groups.single().yearValue)
    }
}
