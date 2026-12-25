package com.faresblur.app

import com.faresblur.app.ai.text.ExplicitTextClassifier
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ExplicitTextClassifierTest {

    private val classifier = ExplicitTextClassifier()

    @Test
    fun `benign queries stay safe`() {
        assertFalse(classifier.assess("how to bake bread at home").isExplicit)
        assertFalse(classifier.assess("أفضل طرق تعلم البرمجة").isExplicit)
        assertEquals("SAFE", classifier.assess("weather in paris").category)
    }

    @Test
    fun `explicit english query is detected`() {
        assertTrue(classifier.assess("free porn video").isExplicit)
    }

    @Test
    fun `explicit arabic query is detected after normalisation`() {
        // diacritics + tatweel + alef variants must not defeat the match
        val obfuscated = "سِكس عــربـي"
        assertTrue(classifier.assess(obfuscated).score > 0f)
        assertTrue(classifier.assess("مقاطع سكس").isExplicit)
    }

    @Test
    fun `safety context dampens the score`() {
        val plain = classifier.assess("sex")
        val educational = classifier.assess("sex education for teenagers")
        assertTrue(educational.score < plain.score)
        assertFalse(educational.isExplicit)
    }

    @Test
    fun `negation cues reduce the score`() {
        val plain = classifier.assess("porn")
        val negated = classifier.assess("no porn without consent")
        assertTrue(negated.score <= plain.score)
    }

    @Test
    fun `blank input is safe`() {
        assertEquals(0f, classifier.assess("").score, 0f)
        assertEquals(0f, classifier.assess(null).score, 0f)
    }

    @Test
    fun `normalisation is idempotent and strips punctuation`() {
        val normalised = classifier.normalize("ســـكس!!!  PorN")
        assertFalse(normalised.contains("!"))
        assertEquals(normalised, classifier.normalize(normalised))
    }
}
