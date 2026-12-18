package com.moontv.app

import com.moontv.app.data.MovieGroup
import com.moontv.app.data.MovieResult
import com.moontv.app.data.PlaybackPayload
import com.moontv.app.data.PlaybackVariant
import com.moontv.app.data.WatchRecord
import com.moontv.app.data.toPlaybackPayload
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ModelSerializationTest {
    private val json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
        encodeDefaults = true
    }

    private fun variant(
        source: String,
        episodes: Int,
        typeName: String = "国产剧"
    ) = MovieResult(
        id = "id-$source",
        title = "庆余年",
        poster = "https://example.com/$source.jpg",
        episodes = (1..episodes).map { "https://example.com/$source/$it.m3u8" },
        source = source,
        sourceName = "线路$source",
        year = "2019",
        desc = "简介",
        typeName = typeName,
        category = "剧集"
    )

    private fun group(reversedVariants: Boolean = false): MovieGroup {
        val variants = listOf(
            variant("a", 46),
            variant("b", 30)
        ).let { if (reversedVariants) it.reversed() else it }
        return MovieGroup(
            key = "庆余年|2019|tv",
            title = "庆余年",
            normalizedTitle = "庆余年",
            year = "2019",
            yearValue = 2019,
            typeName = "国产剧",
            isSeries = true,
            poster = "https://example.com/a.jpg",
            description = "简介",
            variants = variants,
            score = 10_000
        )
    }

    @Test
    fun `movie group survives json round trip for process restoration`() {
        val original = group()
        val decoded = json.decodeFromString<MovieGroup>(json.encodeToString(original))

        assertEquals(original, decoded)
        assertEquals(2, decoded.variants.size)
        assertTrue(decoded.isSeries)
    }

    @Test
    fun `playback payload survives json round trip with all variants`() {
        val payload = group().toPlaybackPayload(
            variantIndex = 1,
            episodeIndex = 5,
            startPositionMs = 12_345L
        )
        val decoded = json.decodeFromString<PlaybackPayload>(json.encodeToString(payload))

        assertEquals(payload, decoded)
        assertEquals(2, decoded.variants.size)
        assertEquals(30, decoded.currentVariant.episodes.size)
        assertTrue(decoded.isSeries)
    }

    @Test
    fun `watch record resolves stable variant id after source ordering changes`() {
        val original = group()
        val record = WatchRecord(
            groupKey = original.key,
            title = original.title,
            source = "b",
            sourceName = "线路b",
            variantIndex = 1,
            variantId = "id-b",
            episodeIndex = 4,
            positionMs = 120_000,
            durationMs = 2_400_000,
            episodes = original.variants[1].episodes,
            series = true,
            updatedAt = 100
        )
        val reordered = group(reversedVariants = true)

        assertEquals(0, record.resolveVariantIndex(reordered))
        assertTrue(record.matchesVariant("id-b", "b", fallbackIndex = 1))
        assertFalse(record.matchesVariant("id-a", "a", fallbackIndex = 0))
    }

    @Test
    fun `legacy watch record without variant id falls back to source and episodes`() {
        val original = group()
        val legacy = WatchRecord(
            groupKey = original.key,
            title = original.title,
            source = "b",
            sourceName = "线路b",
            variantIndex = 1,
            episodes = original.variants[1].episodes,
            updatedAt = 100
        )
        val reordered = group(reversedVariants = true)

        assertEquals(0, legacy.resolveVariantIndex(reordered))
        assertTrue(legacy.matchesVariant("", "b", fallbackIndex = 1))
    }

    @Test
    fun `single episode series keeps series label from persisted flag`() {
        val record = WatchRecord(
            groupKey = "剧|2024|tv",
            title = "短剧",
            episodes = listOf("https://example.com/1.m3u8"),
            series = true
        )

        assertTrue(record.isSeries)
        assertEquals("第1集", record.episodeLabel)
        assertEquals(true, record.toPlaybackPayload().isSeries)
    }
}
