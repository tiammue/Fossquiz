package com.fossquiz.app.spanish

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

class SpanishAnswerGraderTest {
    private val items = SpanishSeedData.defaultItems(Instant.EPOCH).associateBy { it.displaySpanish }
    private val elProblema = items.getValue("el problema")
    private val laInformacion = items.getValue("la informaci\u00f3n")
    private val elLibro = items.getValue("el libro")

    @Test
    fun stage1AcceptsArticleChipPlusNounAndFullTypedInput() {
        val chipResult = SpanishAnswerGrader.gradeStage1(elProblema, SpanishArticle.EL, "problema")
        assertEquals(GradeStatus.EXACT, chipResult.status)
        assertTrue(chipResult.isCorrect)

        val typedResult = SpanishAnswerGrader.gradeStage1(elProblema, null, "el problema")
        assertEquals(GradeStatus.EXACT, typedResult.status)
        assertTrue(typedResult.isCorrect)
    }

    @Test
    fun stage1NeverAcceptsBareNounAndFlagsPartialArticleLapse() {
        val bareResult = SpanishAnswerGrader.gradeStage1(elProblema, null, "problema")
        assertEquals(GradeStatus.ARTICLE_LAPSE, bareResult.status)
        assertFalse(bareResult.isCorrect)
        assertTrue(bareResult.isPartialArticleLapse)
        assertNotNull(bareResult.genderRuleHint)

        val wrongArticle = SpanishAnswerGrader.gradeStage1(elProblema, SpanishArticle.LA, "problema")
        assertEquals(GradeStatus.ARTICLE_LAPSE, wrongArticle.status)
        assertTrue(wrongArticle.isPartialArticleLapse)
        assertEquals("Greek -ma root \u2192 masculine (el)", wrongArticle.genderRuleHint)
    }

    @Test
    fun stage1WarnsOnRegularMissingAccentButRejectsMeaningChangingAccent() {
        val accentWarn = SpanishAnswerGrader.gradeStage1(laInformacion, SpanishArticle.LA, "informacion")
        assertEquals(GradeStatus.CORRECT_WITH_ACCENT_WARNING, accentWarn.status)
        assertTrue(accentWarn.isCorrect)
        assertNotNull(accentWarn.accentWarning)

        // 'él' (he) vs 'el' (the) changes meaning -> must NOT be counted as correct
        val meaningChange = SpanishAnswerGrader.gradeStage1(elProblema, null, "\u00e9l problema")
        assertEquals(GradeStatus.INCORRECT, meaningChange.status)
        assertFalse(meaningChange.isCorrect)
        assertNotNull(meaningChange.meaningChangingAccentError)
    }

    @Test
    fun stage2ClozeGradesExactAccentLenientMeaningChangingAndArticleErrors() {
        val exact = SpanishAnswerGrader.gradeStage2Cloze(elProblema, "El problema")
        assertEquals(GradeStatus.EXACT, exact.status)

        val lenient = SpanishAnswerGrader.gradeStage2Cloze(laInformacion, "la informacion")
        assertEquals(GradeStatus.CORRECT_WITH_ACCENT_WARNING, lenient.status)
        assertTrue(lenient.isCorrect)
        assertNotNull(lenient.accentWarning)

        val meaningError = SpanishAnswerGrader.gradeStage2Cloze(elProblema, "\u00e9l problema")
        assertEquals(GradeStatus.INCORRECT, meaningError.status)
        assertNotNull(meaningError.meaningChangingAccentError)

        val wrongArt = SpanishAnswerGrader.gradeStage2Cloze(elProblema, "la problema")
        assertEquals(GradeStatus.ARTICLE_LAPSE, wrongArt.status)
        assertTrue(wrongArt.isPartialArticleLapse)
        assertEquals(elProblema.genderRuleHint, wrongArt.genderRuleHint)

        val bareNoun = SpanishAnswerGrader.gradeStage2Cloze(elProblema, "problema")
        assertEquals(GradeStatus.ARTICLE_LAPSE, bareNoun.status)
    }

    @Test
    fun stage3ProductionGradesFullSentenceWithAccentAndArticleRules() {
        val exact = SpanishAnswerGrader.gradeStage3Production(elProblema, "El problema es muy dif\u00edcil.")
        assertEquals(GradeStatus.EXACT, exact.status)
        assertNull(exact.accentWarning)

        val lenient = SpanishAnswerGrader.gradeStage3Production(elProblema, "el problema es muy dificil")
        assertEquals(GradeStatus.CORRECT_WITH_ACCENT_WARNING, lenient.status)
        assertTrue(lenient.isCorrect)
        assertNotNull(lenient.accentWarning)

        // 'esta' (this) vs 'está' (is) changes meaning
        val meaningChange = SpanishAnswerGrader.gradeStage3Production(elLibro, "El libro esta sobre el escritorio.")
        assertEquals(GradeStatus.INCORRECT, meaningChange.status)
        assertFalse(meaningChange.isCorrect)
        assertNotNull(meaningChange.meaningChangingAccentError)

        val articleLapse = SpanishAnswerGrader.gradeStage3Production(elProblema, "La problema es muy dif\u00edcil.")
        assertEquals(GradeStatus.ARTICLE_LAPSE, articleLapse.status)
        assertTrue(articleLapse.isPartialArticleLapse)
    }

    @Test
    fun buildClozePartsSplitsSentenceCleanlyAroundTarget() {
        val parts = SpanishAnswerGrader.buildClozeParts("El problema es muy dif\u00edcil.", "El problema")
        assertEquals("", parts.beforeBlank)
        assertEquals("El problema", parts.target)
        assertEquals(" es muy dif\u00edcil.", parts.afterBlank)
    }
}
