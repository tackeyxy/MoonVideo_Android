package com.moontv.app

import com.moontv.app.data.SearchRepository
import com.moontv.app.data.buildMovieGroups
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Test

class SearchRepositoryTest {
    @Test
    fun searchAndGroupReturnsRelevantResults() = runBlocking {
        val results = SearchRepository.search("庆余年")
        assertTrue("搜索接口应返回结果", results.isNotEmpty())

        val groups = buildMovieGroups(results, "庆余年")
        assertTrue("聚合后应有结果", groups.isNotEmpty())
        assertTrue(
            "应包含片名匹配的聚合结果",
            groups.any { it.normalizedTitle.contains("庆余年") }
        )
        assertTrue(
            "同名多线路应被聚合",
            groups.any { it.variants.size > 1 }
        )
        println("raw=${results.size}, groups=${groups.size}, top=${groups.first().title}")
    }
}
