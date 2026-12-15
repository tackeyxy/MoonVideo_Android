package com.moontv.app

import com.moontv.app.util.episodeDisplayIndices
import org.junit.Assert.assertEquals
import org.junit.Test

class EpisodeOrderTest {
    @Test
    fun `forward order keeps real episode indices`() {
        assertEquals(listOf(0, 1, 2, 3, 4), episodeDisplayIndices(5, reversed = false))
    }

    @Test
    fun `reverse order reverses display only and still maps to real indices`() {
        val displayed = episodeDisplayIndices(46, reversed = true)

        assertEquals(46, displayed.size)
        assertEquals(45, displayed.first())
        assertEquals(0, displayed.last())
        // 倒序下第一个格子显示“第 46 集”，点击时传入真实索引 45。
        assertEquals(46, displayed.first() + 1)
    }

    @Test
    fun `empty and single episode lists are safe`() {
        assertEquals(emptyList<Int>(), episodeDisplayIndices(0, reversed = true))
        assertEquals(emptyList<Int>(), episodeDisplayIndices(0, reversed = false))
        assertEquals(listOf(0), episodeDisplayIndices(1, reversed = true))
    }
}
