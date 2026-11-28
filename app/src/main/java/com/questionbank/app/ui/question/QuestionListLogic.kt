package com.questionbank.app.ui.question

import com.questionbank.app.domain.question.SavedGroup
import com.questionbank.app.ui.format.toBengali

/** Pure texts of the question list (no Android classes, so they run in plain JVM unit tests). */

/** Number of saved cards; each stimulus group or standalone question is one card. */
fun cardCount(groups: List<SavedGroup>): Int = groups.size

/** Rating badge on the card ribbon: "৩★". */
fun ratingText(rating: Int): String = "${rating.toBengali()}★"

/** Total saved cards in the topic. */
fun totalLine(groups: List<SavedGroup>): String = "মোট: ${cardCount(groups).toBengali()}"

/** Saved cards visible in the current search or filter result. */
fun foundLine(groups: List<SavedGroup>): String = "দৃশ্যমান: ${cardCount(groups).toBengali()}"
