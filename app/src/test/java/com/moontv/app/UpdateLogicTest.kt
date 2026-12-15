package com.moontv.app

import com.moontv.app.data.UpdateInfo
import com.moontv.app.data.UpdateManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test

class UpdateLogicTest {
    private fun info(
        versionName: String,
        versionCode: Long = 0,
        sha256: String? = null
    ) = UpdateInfo(
        versionName = versionName,
        versionCode = versionCode,
        notes = "notes",
        downloadUrls = listOf("https://example.com/MoonVideo-v$versionName.apk"),
        size = 100,
        sha256 = sha256
    )

    @Test
    fun `manifest wins even when GitHub API still returns an old release`() {
        val manifest = info("1.0.2", versionCode = 3)
        val api = info("1.0.1")

        val selected = UpdateManager.selectUpdate("1.0.1", 2, manifest, api)

        assertSame(manifest, selected)
    }

    @Test
    fun `only versionCode increased in manifest is still an update`() {
        val manifest = info("1.0.1", versionCode = 3)

        val selected = UpdateManager.selectUpdate("1.0.1", 2, manifest, null)

        assertSame(manifest, selected)
    }

    @Test
    fun `api is used as fallback when manifest has no update or is missing`() {
        val api = info("1.0.2")

        val selected = UpdateManager.selectUpdate("1.0.1", 2, null, api)

        assertSame(api, selected)
    }

    @Test
    fun `no update when both sources are not newer than current`() {
        val manifest = info("1.0.1", versionCode = 2)
        val api = info("1.0.1")

        assertNull(UpdateManager.selectUpdate("1.0.1", 2, manifest, api))
    }

    @Test
    fun `higher manifest version is preferred over lower API release`() {
        val manifest = info("1.0.3", versionCode = 4)
        val api = info("1.0.2")

        assertSame(manifest, UpdateManager.selectUpdate("1.0.1", 2, manifest, api))
    }

    @Test
    fun `version comparison handles multi digit segments and prefixes`() {
        assertEquals(1, UpdateManager.compareVersions("1.0.10", "1.0.2"))
        assertEquals(0, UpdateManager.compareVersions("v1.0.2", "1.0.2"))
        assertEquals(1, UpdateManager.compareVersions("2.0", "1.99.99"))
        assertEquals(-1, UpdateManager.compareVersions("1.0.2", "1.0.3"))
    }

    @Test
    fun `version normalization strips prefixes and suffixes`() {
        assertEquals("1.0.2", UpdateManager.normalizeVersion("v1.0.2"))
        assertEquals("1.0.2", UpdateManager.normalizeVersion("V1.0.2-beta"))
        assertEquals("2.3", UpdateManager.normalizeVersion("2.3"))
    }
}
