package com.moontv.app

import com.moontv.app.data.SearchException
import com.moontv.app.data.SearchRepository
import com.moontv.app.data.buildMovieGroups
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeNoException
import org.junit.Test

/**
 * 线上接口集成测试：接口不可达时跳过，避免把网络故障误判为代码回归。
 * 纯逻辑覆盖见 GroupingTest / UpdateLogicTest / EpisodeOrderTest。
 */
class SearchRepositoryTest {
    @Test
    fun searchAndGroupReturnsRelevantResults() = runBlocking {
        val results = try {
            SearchRepository.search("庆余年")
        } catch (e: SearchException) {
            assumeNoException("线上搜索接口不可用，跳过集成测试", e)
            return@runBlocking
        }
        assertTrue("搜索接口应返回结果", results.isNotEmpty())

        val groups = buildMovieGroups(results, "庆余年")
        assertTrue("聚合后应有结果", groups.isNotEmpty())
        assertTrue(
            "应包含片名匹配的聚合结果",
            groups.any { it.normalizedTitle.contains("庆余年") && it.score > 0 }
        )
        assertTrue(
            "同名多线路应被聚合",
            groups.any { it.variants.size > 1 }
        )
        println("raw=${results.size}, groups=${groups.size}, top=${groups.first().title}")
    }
}
