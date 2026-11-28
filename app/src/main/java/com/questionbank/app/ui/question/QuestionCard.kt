package com.questionbank.app.ui.question

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.questionbank.app.domain.question.BoardItem
import com.questionbank.app.domain.question.QuestionCardRules
import com.questionbank.app.domain.question.SavedGroup
import com.questionbank.app.media.ImagePipeline
import com.questionbank.app.media.ImageScope
import com.questionbank.app.ui.format.toBengali
import com.questionbank.app.ui.theme.LocalDarkTheme
import com.questionbank.app.ui.theme.QuestionCardPalette

/** One visual card represents a complete stimulus/question group. */
@Composable
fun QuestionCard(
    number: Int,
    group: SavedGroup,
    boards: List<BoardItem> = emptyList(),
    imagePipeline: ImagePipeline? = null,
    selected: Boolean = false,
    onToggleSelected: ((Boolean) -> Unit)? = null,
    onEdit: (() -> Unit)? = null,
    onDelete: (() -> Unit)? = null,
    onCopy: (() -> Unit)? = null,
) {
    val dark = LocalDarkTheme.current
    var menuOpen by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var showReference by remember(group.referenceText) { mutableStateOf(false) }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("প্রশ্ন কার্ড মুছবেন?") },
            text = { Text("এই কার্ডের অন্তর্ভুক্ত সব প্রশ্ন মুছে যাবে। সার্চের ফলাফলে কিছু প্রশ্ন দেখা গেলেও সম্পূর্ণ গ্রুপটি মুছবে। সংরক্ষিত প্রশ্নপত্রে ব্যবহৃত প্রশ্ন হলে মুছে ফেলা আটকে যেতে পারে।") },
            confirmButton = { TextButton(onClick = { confirmDelete = false; onDelete?.invoke() }) { Text("মুছুন") } },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("বাতিল") } },
        )
    }
    if (showReference) {
        AlertDialog(
            onDismissRequest = { showReference = false },
            text = {
                if (group.referenceText.isBlank()) {
                    Text("কোনো রেফারেন্স লেখা নেই")
                } else {
                    RichLatexText(
                        group.referenceText,
                        Modifier.fillMaxWidth(),
                        color = if (dark) QuestionCardPalette.DarkBoardText else QuestionCardPalette.LightBoardText,
                    )
                }
            },
            confirmButton = { TextButton(onClick = { showReference = false }) { Text("বন্ধ") } },
        )
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        border = BorderStroke(1.5.dp, if (dark) QuestionCardPalette.DarkCardBorder else QuestionCardPalette.LightCardBorder),
    ) {
        Column(Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth()
                    .height(36.dp)
                    .background(QuestionCardPalette.Ribbon)
                    .padding(start = 8.dp, end = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    number.toBengali(),
                    color = Color.White,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.sp,
                )
                if (onToggleSelected != null) {
                    Spacer(Modifier.width(8.dp))
                    Box(
                        modifier = Modifier.size(32.dp)
                            .background(
                                color = if (selected) Color.White else Color.Transparent,
                                shape = RoundedCornerShape(5.dp),
                            )
                            .border(1.dp, Color.White, RoundedCornerShape(5.dp))
                            .clickable { onToggleSelected(!selected) }
                            .semantics {
                                role = Role.Checkbox
                                toggleableState = if (selected) ToggleableState.On else ToggleableState.Off
                                contentDescription = "প্রশ্ন নির্বাচন"
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        if (selected) {
                            Text("✓", color = QuestionCardPalette.Ribbon, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                        }
                    }
                }
                // Kept open for the Step 3 stimulus-category control; no inactive control is rendered in Step 2.
                Spacer(Modifier.weight(1f))
                RatingBadge(QuestionCardRules.rating(group))
                if (onEdit != null || onDelete != null || onCopy != null || group.stimulusId != null) {
                    Spacer(Modifier.width(5.dp))
                    Box {
                        Box(
                            modifier = Modifier.size(30.dp)
                                .clickable { menuOpen = true }
                                .semantics { contentDescription = "আরও বিকল্প" },
                            contentAlignment = Alignment.Center,
                        ) {
                            Text("⋮", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 20.sp)
                        }
                        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                            if (onEdit != null) {
                                DropdownMenuItem(text = { Text("প্রশ্ন সম্পাদনা") }, onClick = { menuOpen = false; onEdit() })
                            }
                            DropdownMenuItem(
                                text = { Text("রেফারেন্স দেখুন") },
                                onClick = { menuOpen = false; showReference = true },
                                enabled = group.stimulusId != null,
                            )
                            if (onCopy != null) {
                                DropdownMenuItem(text = { Text("সম্পূর্ণ গ্রুপ কপি") }, onClick = { menuOpen = false; onCopy() })
                            }
                            if (onDelete != null) {
                                DropdownMenuItem(
                                    text = { Text("সম্পূর্ণ গ্রুপ মুছুন", color = MaterialTheme.colorScheme.error) },
                                    onClick = { menuOpen = false; confirmDelete = true },
                                )
                            }
                        }
                    }
                }
            }

            if (group.paperUsages.isNotEmpty()) {
                Row(
                    modifier = Modifier.fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .background(if (dark) QuestionCardPalette.DarkPaperRow else QuestionCardPalette.LightPaperRow)
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        "ব্যবহৃত প্রশ্নপত্র (${group.paperUsages.size.toBengali()})",
                        color = if (dark) QuestionCardPalette.DarkMuted else QuestionCardPalette.LightMuted,
                        fontSize = 10.sp,
                    )
                    group.paperUsages.forEach { usage ->
                        Text(
                            usage.shortName.ifBlank { usage.title },
                            modifier = Modifier
                                .background(
                                    if (dark) QuestionCardPalette.DarkPaperChip else QuestionCardPalette.LightPaperChip,
                                    RoundedCornerShape(6.dp),
                                )
                                .border(
                                    1.dp,
                                    if (dark) QuestionCardPalette.DarkPaperChipBorder else QuestionCardPalette.LightPaperChipBorder,
                                    RoundedCornerShape(6.dp),
                                )
                                .padding(horizontal = 6.dp, vertical = 2.dp),
                            color = if (dark) QuestionCardPalette.DarkPaperChipText else QuestionCardPalette.LightPaperChipText,
                            fontSize = 10.sp,
                        )
                    }
                }
            }

            val topTags = cardTopTags(group)
            if (topTags.isNotEmpty()) {
                Box(
                    modifier = Modifier.fillMaxWidth()
                        .background(if (dark) QuestionCardPalette.DarkMetaRow else QuestionCardPalette.LightMetaRow)
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                ) {
                    TagChipRow(topTags, boards, Modifier.fillMaxWidth())
                }
            }

            val upperImages = group.stimulusImages.filter { it.placement.equals("TOP", true) }.sortedBy { it.position }
            val lowerImages = group.stimulusImages.filterNot { it.placement.equals("TOP", true) }.sortedBy { it.position }
            Column(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (upperImages.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        upperImages.forEach { image ->
                            if (imagePipeline != null) {
                                MediaFullWidthImage(imagePipeline, image.imageId, ImageScope.TYPE_CQ)
                            } else {
                                Text("ছবি অনুপলব্ধ", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
                if (group.stimulusText.isNotBlank()) {
                    RichLatexText(
                        group.stimulusText,
                        Modifier.fillMaxWidth(),
                        color = if (dark) QuestionCardPalette.DarkHeading else QuestionCardPalette.LightHeading,
                    )
                }
                if (lowerImages.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        lowerImages.forEach { image ->
                            if (imagePipeline != null) {
                                MediaFullWidthImage(imagePipeline, image.imageId, ImageScope.TYPE_CQ)
                            } else {
                                Text("ছবি অনুপলব্ধ", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
                group.subQuestions.forEachIndexed { index, question ->
                    if (index > 0) {
                        androidx.compose.material3.HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    }
                    QuestionCardSubQuestion(question = question, boards = boards, imagePipeline = imagePipeline)
                }
            }
        }
    }
}

@Composable
private fun QuestionCardSubQuestion(
    question: com.questionbank.app.domain.question.SavedSubQuestion,
    boards: List<BoardItem>,
    imagePipeline: ImagePipeline?,
) {
    val dark = LocalDarkTheme.current
    var showSolution by remember(question.id) { mutableStateOf(false) }
    val hasSolution = question.orderedSolutionParts.isNotEmpty() || question.solutionParts.any(String::isNotBlank)
    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Text(
            "${question.label?.letter?.let { "$it." } ?: "প্রশ্ন"} · ${marksText(question.marks)} নম্বর",
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color = if (dark) QuestionCardPalette.DarkHeading else QuestionCardPalette.LightHeading,
        )
        RichLatexText(
            question.text,
            Modifier.fillMaxWidth(),
            color = if (dark) QuestionCardPalette.DarkBoardText else QuestionCardPalette.LightBoardText,
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val buttonShape = RoundedCornerShape(8.dp)
            Box(
                modifier = Modifier.height(28.dp)
                    .background(
                        color = when {
                            !hasSolution -> if (dark) QuestionCardPalette.DarkDisabledSolution else QuestionCardPalette.LightDisabledSolution
                            dark -> QuestionCardPalette.DarkSolutionButton
                            else -> QuestionCardPalette.LightSolutionButton
                        },
                        shape = buttonShape,
                    )
                    .border(
                        1.dp,
                        if (dark) QuestionCardPalette.DarkSolutionBorder else QuestionCardPalette.LightSolutionBorder,
                        buttonShape,
                    )
                    .clickable(enabled = hasSolution) { showSolution = !showSolution }
                    .semantics {
                        role = Role.Button
                        contentDescription = if (showSolution) "সমাধান লুকাও" else "সমাধান দেখো"
                    }
                    .padding(horizontal = 10.dp, vertical = 4.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    if (showSolution) "সমাধান লুকাও" else "সমাধান দেখো",
                    color = when {
                        !hasSolution -> if (dark) QuestionCardPalette.DarkMuted else QuestionCardPalette.LightMuted
                        dark -> QuestionCardPalette.DarkSolutionText
                        else -> QuestionCardPalette.LightSolutionText
                    },
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                )
            }
            if (question.boards.isNotEmpty()) {
                Box(Modifier.weight(1f)) {
                    TagChipRow(question.boards, boards, Modifier.fillMaxWidth())
                }
            } else {
                Spacer(Modifier.weight(1f))
            }
        }
        if (showSolution && hasSolution) {
            Column(
                Modifier.fillMaxWidth()
                    .background(
                        if (dark) QuestionCardPalette.DarkSolutionPanel else QuestionCardPalette.LightSolutionPanel,
                        RoundedCornerShape(9.dp),
                    )
                    .border(
                        1.dp,
                        if (dark) QuestionCardPalette.DarkSolutionBorder else QuestionCardPalette.LightSolutionBorder,
                        RoundedCornerShape(9.dp),
                    )
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(7.dp),
            ) {
                val ordered = question.orderedSolutionParts.sortedBy { it.position }
                if (ordered.isNotEmpty()) {
                    ordered.forEach { part ->
                        if (part.partType == "IMAGE") {
                            val id = part.imageId
                            if (id != null && imagePipeline != null) {
                                MediaThumbnail(imagePipeline, id, ImageScope.TYPE_CQ)
                            } else {
                                Text("সমাধানের ছবি অনুপলব্ধ", style = MaterialTheme.typography.labelSmall)
                            }
                        } else if (!part.textContent.isNullOrBlank()) {
                            RichLatexText(
                                part.textContent,
                                Modifier.fillMaxWidth(),
                                color = if (dark) QuestionCardPalette.DarkBoardText else QuestionCardPalette.LightBoardText,
                            )
                        }
                    }
                } else {
                    question.solutionParts.forEach {
                        RichLatexText(
                            it,
                            Modifier.fillMaxWidth(),
                            color = if (dark) QuestionCardPalette.DarkBoardText else QuestionCardPalette.LightBoardText,
                        )
                    }
                }
            }
        }
    }
}

/** Compact yellow badge; its meaning and rating rules are unchanged. */
@Composable
internal fun RatingBadge(rating: Int) {
    val dark = LocalDarkTheme.current
    val shape = RoundedCornerShape(6.dp)
    Text(
        ratingText(rating),
        modifier = Modifier
            .background(
                if (dark) QuestionCardPalette.DarkRatingBackground else QuestionCardPalette.LightRatingBackground,
                shape,
            )
            .border(
                1.dp,
                if (dark) QuestionCardPalette.DarkRatingBorder else QuestionCardPalette.LightRatingBorder,
                shape,
            )
            .padding(horizontal = 6.dp, vertical = 1.dp),
        color = if (dark) QuestionCardPalette.DarkRatingText else QuestionCardPalette.LightRatingText,
        fontWeight = FontWeight.SemiBold,
        fontSize = 10.sp,
    )
}
