package com.questionbank.app.ui.question

import com.questionbank.app.domain.question.SavedGroup
import com.questionbank.app.ui.format.toBengali

/** Pure texts of the question list (no Android classes, so they run in plain JVM unit tests). */

/** Number of sub-questions in [groups] (kept for callers that need the sub-question total). */
fun questionCount(groups: List<SavedGroup>): Int = groups.sumOf { it.subQuestions.size }

/**
 * Number of question CARDS in [groups] (Step 1 / A2): one stimulus with ক খ গ ঘ is 1, a single question without a stimulus
 * is 1. [SavedGroup] is exactly one card, so this is the list size.
 */
fun cardCount(groups: List<SavedGroup>): Int = groups.size

/** Left part of the count row: "নির্বাচিত: ২". [selected] is the number of selected cards. */
fun selectedText(selected: Int): String = "নির্বাচিত: ${selected.toBengali()}"

/**
 * Right part of the count row. Without a search/filter: "মোট: ১২". While a search or filter is on, [visible] differs from
 * [total] and it reads "দৃশ্যমান ৩ / মোট ১২" (Q২). Numbers count cards.
 */
fun totalText(visible: Int, total: Int, filtered: Boolean): String =
    if (filtered) "দৃশ্যমান ${visible.toBengali()} / মোট ${total.toBengali()}" else "মোট: ${visible.toBengali()}"

/** Rating badge on the card ribbon: "৩★". */
fun ratingText(rating: Int): String = "${rating.toBengali()}★"

/** Line for the normal list: "মোট ১২ টি প্রশ্ন". The number counts cards (1 stimulus = 1). */
fun totalLine(groups: List<SavedGroup>): String = "মোট ${cardCount(groups).toBengali()} টি প্রশ্ন"

/** Line while searching: "৩ টি প্রশ্ন পাওয়া গেছে". The number counts cards, as the total does. */
fun foundLine(groups: List<SavedGroup>): String = "${cardCount(groups).toBengali()} টি প্রশ্ন পাওয়া গেছে"
