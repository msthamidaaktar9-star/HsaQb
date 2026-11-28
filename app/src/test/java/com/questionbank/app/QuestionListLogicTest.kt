package com.questionbank.app

import com.questionbank.app.domain.question.CqLabel
import com.questionbank.app.domain.question.SavedGroup
import com.questionbank.app.domain.question.SavedSubQuestion
import com.questionbank.app.ui.question.cardCount
import com.questionbank.app.ui.question.foundLine
import com.questionbank.app.ui.question.questionCount
import com.questionbank.app.ui.question.ratingText
import com.questionbank.app.ui.question.selectedText
import com.questionbank.app.ui.question.totalLine
import com.questionbank.app.ui.question.totalText
import org.junit.Assert.assertEquals
import org.junit.Test

/** Pure texts of the question list (v0.2.27). */
class QuestionListLogicTest {
    private fun sub(id: String) = SavedSubQuestion(id, CqLabel.KA, 1.0, "t", "")
    private val groups = listOf(
        SavedGroup("s1", "u", listOf(sub("a"), sub("b"), sub("c"))),
        SavedGroup(null, "", listOf(sub("d"))),
    )

    @Test
    fun subQuestionTotalIsStillAvailable() {
        assertEquals(4, questionCount(groups))
        assertEquals(0, questionCount(emptyList()))
    }

    @Test
    fun cardCountCountsCardsNotSubQuestions() {
        // 1 stimulus with ক খ গ + 1 single question = 2 cards, although there are 4 sub-questions (Step 1 / A2).
        assertEquals(2, cardCount(groups))
        assertEquals(0, cardCount(emptyList()))
        // a stimulus with ক খ গ ঘ is still ONE card
        assertEquals(1, cardCount(listOf(SavedGroup("s9", "u", listOf(sub("a"), sub("b"), sub("c"), sub("d"))))))
    }

    @Test
    fun linesUseBengaliDigitsAndCountCards() {
        assertEquals("মোট ২ টি প্রশ্ন", totalLine(groups))
        assertEquals("২ টি প্রশ্ন পাওয়া গেছে", foundLine(groups))
        assertEquals("১২ টি প্রশ্ন পাওয়া গেছে", foundLine(List(12) { SavedGroup(null, "", listOf(sub("x$it"))) }))
    }

    @Test
    fun countRowTexts() {
        assertEquals("নির্বাচিত: ০", selectedText(0))
        assertEquals("নির্বাচিত: ১২", selectedText(12))
        assertEquals("মোট: ৭", totalText(visible = 7, total = 7, filtered = false))
        assertEquals("দৃশ্যমান ৩ / মোট ১২", totalText(visible = 3, total = 12, filtered = true))
    }

    @Test
    fun ratingBadgeShowsABengaliDigitAndAStar() {
        assertEquals("৩★", ratingText(3))
        assertEquals("৫★", ratingText(5))
    }
}
