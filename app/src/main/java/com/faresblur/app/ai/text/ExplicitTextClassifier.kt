package com.faresblur.app.ai.text

import java.text.Normalizer
import java.util.Locale
import kotlin.math.exp

/**
 * Contextual Arabic + English text classifier for search queries, captions and
 * accessibility text.
 *
 * Design notes (spec §6: "do not depend entirely on keyword matching"):
 *  1. Text is normalised (Arabic diacritics, tatweel, alef/ya/ta-marbuta
 *     unification, Arabic-Indic digits, Latin case folding) so trivial evasions
 *     such as "ســـكس" or "PorN" still match.
 *  2. Matches are weighted by severity and by phrase length.
 *  3. A safety-context register (medical, educational, news, support) dampens
 *     the score, and negation cues ("no", "بدون", "لا") reduce it further.
 *  4. Scores are squashed with a saturating function so 1 strong term cannot
 *     reach maximum confidence on its own.
 *
 * The classifier is pure Kotlin (no Android, no network) and therefore fully
 * unit tested in `app/src/test`.
 */
class ExplicitTextClassifier(
    private val strongTerms: Set<String> = STRONG_TERMS,
    private val mediumTerms: Set<String> = MEDIUM_TERMS,
    private val safetyContext: Set<String> = SAFETY_CONTEXT,
    private val negationCues: Set<String> = NEGATION_CUES,
) {

    data class Assessment(
        val score: Float,
        val category: String,
        val matchedTokens: Int,
        val safetyContextDetected: Boolean,
    ) {
        val isExplicit: Boolean get() = score >= ExplicitTextClassifier.EXPLICIT_THRESHOLD
        val isSuggestive: Boolean
            get() = score >= ExplicitTextClassifier.SUGGESTIVE_THRESHOLD &&
                score < ExplicitTextClassifier.EXPLICIT_THRESHOLD
    }

    fun assess(rawText: String?): Assessment {
        if (rawText.isNullOrBlank()) return Assessment(0f, "SAFE", 0, false)

        val normalized = normalize(rawText)
        val tokens = normalized.split(SEPARATORS).filter { it.isNotBlank() }
        if (tokens.isEmpty()) return Assessment(0f, "SAFE", 0, false)

        var weight = 0.0
        var matches = 0

        // Phrase-level matches (bigrams/trigrams) are stronger than single words.
        val joined = " " + tokens.joinToString(" ") + " "
        for (term in strongTerms) {
            if (joined.contains(" $term ")) {
                weight += 1.0
                matches++
            }
        }
        for (term in mediumTerms) {
            if (joined.contains(" $term ")) {
                weight += 0.45
                matches++
            }
        }

        // Substring fallback for glued forms common in Arabic ("سكسعربي").
        if (matches == 0) {
            for (term in strongTerms) {
                if (term.length >= 4 && joined.contains(term)) {
                    weight += 0.7
                    matches++
                    break
                }
            }
        }

        val hasSafetyContext = safetyContext.any { joined.contains(" $it ") }
        val hasNegation = negationCues.any { joined.contains(" $it ") }
        if (hasSafetyContext) weight *= 0.35
        if (hasNegation) weight *= 0.7

        val score = squash(weight)
        val category = when {
            score >= EXPLICIT_THRESHOLD -> "SEXUAL_CONTENT"
            score >= SUGGESTIVE_THRESHOLD -> "SUGGESTIVE"
            else -> "SAFE"
        }
        return Assessment(score, category, matches, hasSafetyContext)
    }

    /** Normalisation is exposed for tests and for the in-app "query tester". */
    fun normalize(input: String): String {
        var text = input.lowercase(Locale.ROOT)
        text = Normalizer.normalize(text, Normalizer.Form.NFKD)
        text = text.replace(ARABIC_DIACRITICS, "")
        text = text.replace("\u0640", "") // tatweel
        text = text.replace('\u0623', '\u0627').replace('\u0625', '\u0627').replace('\u0622', '\u0627')
        text = text.replace('\u0649', '\u064A').replace('\u0629', '\u0647')
        text = text.replace('\u0624', '\u0648').replace('\u0626', '\u064A')
        text = text.replace(ARABIC_INDIC_DIGITS, "")
        text = text.replace(EXTENDED_ARABIC_INDIC_DIGITS, "")
        text = text.replace(Regex("[\\u200B-\\u200F\\u202A-\\u202E]"), "")
        text = text.replace(Regex("\\p{Punct}+"), " ")
        text = text.replace(Regex("\\s+"), " ")
        return text.trim()
    }

    private fun squash(weight: Double): Float {
        if (weight <= 0.0) return 0f
        val value = 1.0 - exp(-0.85 * weight)
        return value.coerceIn(0.0, 1.0).toFloat()
    }

    companion object {
        /** Calibrated so a single strong term (score ~0.57) is already explicit. */
        const val EXPLICIT_THRESHOLD = 0.55f
        const val SUGGESTIVE_THRESHOLD = 0.32f

        private val SEPARATORS = Regex("[\\s\\-_/|.,;:!?()\\[\\]{}\"'`~@#*+=&%^$]+")
        private val ARABIC_DIACRITICS = Regex("[\\u064B-\\u0652\\u0670\\u06D6-\\u06ED]")
        private val ARABIC_INDIC_DIGITS = Regex("[\\u0660-\\u0669]")
        private val EXTENDED_ARABIC_INDIC_DIGITS = Regex("[\\u06F0-\\u06F9]")

        /**
         * Term lists are intentionally compact and representative rather than
         * exhaustive: the engine is a *screen*, and blocklists carry the bulk of
         * website coverage. Terms are stored normalised.
         */
        val STRONG_TERMS: Set<String> = setOf(
            "porn", "pornography", "porno", "xxx", "nude", "nudes", "nudity", "nsfw",
            "sex video", "sex videos", "hardcore", "hentai", "milf", "onlyfans",
            "سكس", "سيكس", "اباحي", "اباحية", "افلام سكس", "مقاطع سكس", "بورن",
            "عاري", "عارية", "عري", "شهواني", "شهوانية", "منتدي سكس",
        )

        val MEDIUM_TERMS: Set<String> = setOf(
            "sex", "sexy", "erotic", "erotica", "lingerie", "bikini", "topless",
            "fuck", "fucking", "orgasm", "masturbation", "escort", "camgirl",
            "جنس", "جنسي", "شهوة", "اغراء", "مثير", "مثيرة", "لانجيري", "بيكيني",
            "عاهرة", "دعارة", "شرموطة", "نيك", "قحبة", "سحاق",
        )

        val SAFETY_CONTEXT: Set<String> = setOf(
            "education", "educational", "medical", "health", "cancer", "symptom",
            "treatment", "therapy", "anatomy", "puberty", "consent", "harassment",
            "protection", "safe", "parental", "child", "kids", "doctor", "clinic",
            "تعليمي", "تعليم", "طبي", "طبية", "صحي", "سرطان", "اعراض", "علاج",
            "تشريح", "بلوغ", "حماية", "اطفال", "وقاية", "استشارة", "دكتور", "عيادة",
        )

        val NEGATION_CUES: Set<String> = setOf(
            "no", "not", "without", "anti", "against", "avoid",
            "لا", "بدون", "ضد", "ممنوع", "تحذير", "احمي",
        )
    }
}
