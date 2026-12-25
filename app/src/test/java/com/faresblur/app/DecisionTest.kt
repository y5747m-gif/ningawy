package com.faresblur.app

import com.faresblur.app.ai.ProtectionDecision
import com.faresblur.app.ai.VisionCategory
import com.faresblur.app.ai.VisionEngine
import com.faresblur.app.ai.VisionResult
import com.faresblur.app.blur.BlurIntensity
import com.faresblur.app.network.SafeSearchPolicy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DecisionTest {

    private fun result(category: VisionCategory, confidence: Float, uncertain: Boolean = false) =
        VisionResult(category = category, confidence = confidence, engine = VisionEngine.TFLITE_MODEL, uncertain = uncertain)

    @Test
    fun `safe content is never protected`() {
        assertFalse(ProtectionDecision.shouldProtect(result(VisionCategory.SAFE, 0.99f), 0.6f, 0.4f, true))
    }

    @Test
    fun `confidence below threshold is not protected`() {
        assertFalse(ProtectionDecision.shouldProtect(result(VisionCategory.EXPLICIT_NUDITY, 0.31f), 0.6f, 0.4f, false))
        assertTrue(
            ProtectionDecision.shouldProtect(
                result(VisionCategory.EXPLICIT_NUDITY, 0.31f, uncertain = true),
                0.6f,
                0.4f,
                protectUncertain = true,
            ),
        )
    }

    @Test
    fun `suggestive content uses the lower threshold`() {
        assertTrue(ProtectionDecision.shouldProtect(result(VisionCategory.SUGGESTIVE, 0.45f), 0.6f, 0.4f, false))
        assertFalse(ProtectionDecision.shouldProtect(result(VisionCategory.SUGGESTIVE, 0.35f), 0.6f, 0.4f, false))
    }

    @Test
    fun `uncertain results follow the configured behaviour`() {
        val evaluated = ProtectionDecision.evaluate(result(VisionCategory.EXPLICIT_NUDITY, 0.2f), 0.6f, 0.4f)
        assertTrue(evaluated.uncertain)
        assertTrue(ProtectionDecision.shouldProtect(evaluated, 0.6f, 0.4f, protectUncertain = true))
    }

    @Test
    fun `blur intensity scales monotonically`() {
        val low = BlurIntensity.of(10)
        val high = BlurIntensity.of(95)
        assertTrue(high.radius > low.radius)
        assertTrue(high.scrimAlpha > low.scrimAlpha)
        assertTrue(high.downscaleFactor <= low.downscaleFactor)
        assertTrue(BlurIntensity.of(0).isOff)
    }

    @Test
    fun `safe search policy matches providers and rejects lookalikes`() {
        assertNotNull(SafeSearchPolicy.directiveFor("www.google.com"))
        assertNotNull(SafeSearchPolicy.directiveFor("m.youtube.com"))
        assertNotNull(SafeSearchPolicy.directiveFor("bing.com"))
        assertNull(SafeSearchPolicy.directiveFor("notgoogle.com"))
        assertNull(SafeSearchPolicy.directiveFor("duckduckgo.com"))
    }

    @Test
    fun `blocklist line parser handles hosts files and comments`() {
        assertEquals("ads.example.com", com.faresblur.app.network.BlocklistRepository.parseListLine("0.0.0.0 ads.example.com"))
        assertEquals("tracker.io", com.faresblur.app.network.BlocklistRepository.parseListLine("  tracker.io  "))
        assertNull(com.faresblur.app.network.BlocklistRepository.parseListLine("# comment"))
        assertNull(com.faresblur.app.network.BlocklistRepository.parseListLine(""))
    }
}
