package com.moontv.app

import com.moontv.app.data.SmartBufferPolicy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SmartBufferPolicyTest {
    @Test
    fun `smart buffer prefetches more media at higher speeds`() {
        val normal = SmartBufferPolicy.minBufferMediaMs(1f, smartEnabled = true, stressed = false)
        val double = SmartBufferPolicy.minBufferMediaMs(2f, smartEnabled = true, stressed = false)
        val triple = SmartBufferPolicy.minBufferMediaMs(3f, smartEnabled = true, stressed = false)

        assertTrue(double > normal * 2)
        assertTrue(triple > double)
        assertTrue(triple <= SmartBufferPolicy.MAX_BUFFER_MS)
    }

    @Test
    fun `stressed buffer deepens prefetch and raises resume threshold`() {
        val stableMin = SmartBufferPolicy.minBufferMediaMs(2f, smartEnabled = true, stressed = false)
        val stressedMin = SmartBufferPolicy.minBufferMediaMs(2f, smartEnabled = true, stressed = true)

        assertTrue(stressedMin > stableMin)
        assertTrue(
            SmartBufferPolicy.startAfterRebufferMs(true, stressed = true) >
                SmartBufferPolicy.startAfterRebufferMs(true, stressed = false)
        )
    }

    @Test
    fun `smart buffer starts and resumes faster than standard policy`() {
        assertTrue(
            SmartBufferPolicy.startPlaybackMs(smartEnabled = true, stressed = false) <
                SmartBufferPolicy.startPlaybackMs(smartEnabled = false, stressed = false)
        )
        assertTrue(
            SmartBufferPolicy.startAfterRebufferMs(smartEnabled = true, stressed = false) <
                SmartBufferPolicy.startAfterRebufferMs(smartEnabled = false, stressed = false)
        )
    }

    @Test
    fun `standard policy preserves the previous media-scaled minimum buffer`() {
        assertEquals(15_000, SmartBufferPolicy.minBufferMediaMs(1f, smartEnabled = false, stressed = false))
        assertEquals(30_000, SmartBufferPolicy.minBufferMediaMs(2f, smartEnabled = false, stressed = false))
        assertEquals(240_000, SmartBufferPolicy.maxBufferMediaMs(smartEnabled = false))
    }
}
