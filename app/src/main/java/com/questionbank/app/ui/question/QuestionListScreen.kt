package com.questionbank.app.ui.question

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.questionbank.app.domain.question.BoardItem
import com.questionbank.app.domain.question.SavedGroup
import com.questionbank.app.domain.question.QuestionGroupKey
import com.questionbank.app.domain.question.QuestionCardRules
import com.questionbank.app.ui.components.AppHeader
import com.questionbank.app.ui.components.Breadcrumb
import com.questionbank.app.ui.components.HEADER_HEIGHT
import com.questionbank.app.ui.format.toBengali
import com.questionbank.app.ui.format.toBengaliDigits
import com.questionbank.app.ui.theme.HeaderDark
import com.questionbank.app.ui.theme.HeaderLight
import com.questionbank.app.ui.theme.LocalDarkTheme
import com.questionbank.app.media.ImagePipeline

internal fun marksText(marks: Double): String =
    (if (marks % 1.0 == 0.0) marks.toInt().toString() else marks.toString()).toBengaliDigits()

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuestionListScreen(
    viewModel: QuestionListViewModel,
    savedCount: Int,
    onSavedShown: () -> Unit,
    edited: Boolean,
    onEditedShown: () -> Unit,
    onAdd: () -> Unit,
    onEdit: (SavedGroup) -> Unit,
    onDelete: (SavedGroup) -> Unit,
    onCopy: (SavedGroup) -> Unit,
    onBulkDelete: (List<String>) -> Unit,
    onView: (SavedGroup) -> Unit,
    imagePipeline: ImagePipeline,
    onBack: () -> Unit,
    /** Step 1 / A1: a tap on breadcrumb part [index] (0 = subject, 1 = chapter); the last part (the topic) is never tappable. */
    onCrumbClick: (Int) -> Unit = {},
) {
    val groups by viewModel.groups.collectAsState()
    val topicPath by viewModel.topicPath.collectAsState()
    val searchState by viewModel.searchState.collectAsState()
    val boardCatalog by viewModel.boardCatalog.collectAsState()
    val categoryCatalog by viewModel.categoryCatalog.collectAsState()
    val questionTypeCatalog by viewModel.questionTypeCatalog.collectAsState()
    val snackbar = remember { SnackbarHostState() }
    val deleteMessage = viewModel.deleteMessage
    var selectedKeys by remember { mutableStateOf(emptySet<String>()) }
    var sortMode by remember { mutableStateOf("DEFAULT") }
    var sortMenuOpen by remember { mutableStateOf(false) }
    var pendingBulkDelete by remember { mutableStateOf<List<String>?>(null) }

    val searchOpen = viewModel.searchOpen
    val query = viewModel.query
    // Search results replace the list only while the text is not empty (or a board / year filter is on) and its first result has arrived; otherwise the normal list stays.
    val filter = viewModel.filter
    val showSearch = searchOpen && (query.isNotBlank() || !filter.isEmpty) && searchState != SearchUiState.Idle

    // Back closes the search first (the innermost handler wins over the navigation Back).
    BackHandler(enabled = searchOpen) { viewModel.closeSearch() }
    LaunchedEffect(groups, selectedKeys) {
        if (groups != null) {
            val available = groups.orEmpty().mapNotNull { QuestionGroupKey.of(it) }.toSet()
            if (!available.containsAll(selectedKeys)) selectedKeys = selectedKeys.intersect(available)
        }
    }

    LaunchedEffect(savedCount) {
        if (savedCount > 0) {
            snackbar.showSnackbar("${savedCount.toBengali()} টি প্রশ্ন সংরক্ষিত হয়েছে ✓")
            onSavedShown()
        }
    }

    LaunchedEffect(edited) {
        if (edited) {
            snackbar.showSnackbar("পরিবর্তন সংরক্ষিত হয়েছে ✓")
            onEditedShown()
        }
    }

    LaunchedEffect(deleteMessage) {
        if (deleteMessage.isNotBlank()) {
            snackbar.showSnackbar(deleteMessage)
            viewModel.clearDeleteMessage()
        }
    }

    if (pendingBulkDelete != null) androidx.compose.material3.AlertDialog(
        onDismissRequest = { pendingBulkDelete = null },
        title = { Text("নির্বাচিত কার্ডগুলো মুছবেন?") },
        text = { Text("${pendingBulkDelete!!.size.toBengali()} টি সম্পূর্ণ প্রশ্ন কার্ড এবং সেগুলোর সব sub-question মুছে যাবে। সার্চ বা ফিল্টারে আংশিক দেখা গেলেও সম্পূর্ণ কার্ড মুছবে। সংরক্ষিত প্রশ্নপত্রে ব্যবহৃত কোনো প্রশ্ন থাকলে পুরো delete batch বাতিল হবে।") },
        confirmButton = { TextButton(onClick = { val keys = pendingBulkDelete.orEmpty(); pendingBulkDelete = null; selectedKeys = emptySet(); onBulkDelete(keys) }) { Text("সব মুছুন") } },
        dismissButton = { TextButton(onClick = { pendingBulkDelete = null }) { Text("বাতিল") } },
    )

    Scaffold(
        topBar = {
            if (searchOpen) {
                Column {
                    SearchHeader(query = query, onQueryChange = viewModel::onQueryChange, onClose = viewModel::closeSearch)
                    BoardFilterBar(filter = filter, boards = boardCatalog, onChange = viewModel::changeFilter)
                    QuestionFilterBar(filter = filter, categories = categoryCatalog, types = questionTypeCatalog, onChange = viewModel::changeFilter)
                }
            } else {
                AppHeader(
                    // The whole path is in the breadcrumb below, so the title is short (A1).
                    title = "প্রশ্ন",
                    onBack = onBack,
                    actions = {
                        IconButton(
                            onClick = viewModel::openSearch,
                            modifier = Modifier.semantics { contentDescription = "খুঁজুন" },
                        ) { Text("🔍", fontSize = 18.sp) }
                    },
                )
            }
        },
        snackbarHost = { SnackbarHost(snackbar) },
        floatingActionButton = {
            if (!searchOpen) {
                // Step 1 / A3: small button with exactly "+QA"; same action as before (opens the new-question editor).
                Surface(
                    onClick = onAdd,
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    shadowElevation = 6.dp,
                ) {
                    Text(
                        "+QA",
                        modifier = Modifier
                            .padding(horizontal = 14.dp, vertical = 8.dp)
                            .semantics { contentDescription = "নতুন প্রশ্ন যোগ করুন" },
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        },
    ) { innerPadding ->
        Box(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
            Column(Modifier.fillMaxSize()) {
                val visibleGroups = if (showSearch) (searchState as? SearchUiState.Results)?.groups.orEmpty() else groups.orEmpty()
                val sortedVisible = remember(visibleGroups, sortMode) { sortQuestionGroups(visibleGroups, sortMode) }
                val toggleSelection: (String) -> Unit = { key -> selectedKeys = if (key in selectedKeys) selectedKeys - key else selectedKeys + key }

                // Step 1 / A1: breadcrumb subject › chapter › topic. Shown once the names are loaded.
                topicPath?.let { path ->
                    Breadcrumb(
                        crumbs = listOf(path.subjectName, path.chapterName, path.topicName),
                        onCrumbClick = onCrumbClick,
                        verticalPadding = 1.dp, // E4: almost no gap to the count row
                    )
                }
                // Step 1 / A2 + E4: left = selected cards, right = total cards (1 stimulus with ক খ গ ঘ = 1). Fixed, not scrolled away.
                CountRow(
                    selected = selectedText(selectedKeys.size),
                    total = if (groups == null) "" else totalText(visible = sortedVisible.size, total = cardCount(groups.orEmpty()), filtered = showSearch),
                )
                // TEMPORARY (removed in Step 4): sort moves to the Filter panel (E2); select all / delete selected move to the ⋮ menu (D).
                // Kept compact until then so that no existing function is lost between steps.
                Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    val compact = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                    TextButton(onClick = { sortMenuOpen = true }, contentPadding = compact, modifier = Modifier.height(32.dp)) {
                        Text("সাজান: ${when (sortMode) { "RATING" -> "রেটিং"; "MARKS" -> "নম্বর"; "TYPE" -> "প্রশ্নের ধরন"; else -> "ডিফল্ট" }}", fontSize = 13.sp)
                    }
                    DropdownMenu(expanded = sortMenuOpen, onDismissRequest = { sortMenuOpen = false }) {
                        listOf("DEFAULT" to "ডিফল্ট ক্রম", "RATING" to "রেটিং বেশি আগে", "MARKS" to "মোট নম্বর বেশি আগে", "TYPE" to "প্রশ্নের ধরন").forEach { (key, label) ->
                            DropdownMenuItem(text = { Text(label) }, onClick = { sortMode = key; sortMenuOpen = false })
                        }
                    }
                    TextButton(onClick = {
                        val allKeys = groups.orEmpty().mapNotNull { QuestionGroupKey.of(it) }.toSet()
                        selectedKeys = if (allKeys.isNotEmpty() && selectedKeys.containsAll(allKeys)) emptySet() else allKeys
                    }, contentPadding = compact, modifier = Modifier.height(32.dp)) {
                        Text(if (groups.orEmpty().isNotEmpty() && selectedKeys.containsAll(groups.orEmpty().mapNotNull { QuestionGroupKey.of(it) })) "সব নির্বাচন বাতিল" else "সব নির্বাচন", fontSize = 13.sp)
                    }
                    if (selectedKeys.isNotEmpty()) Button(onClick = { pendingBulkDelete = selectedKeys.toList() }, contentPadding = compact, modifier = Modifier.height(32.dp)) {
                        Text("নির্বাচিত মুছুন", fontSize = 13.sp)
                    }
                }
                if (showSearch) SearchBody(searchState, boardCatalog, onEdit, onDelete, onCopy, onView, selectedKeys, toggleSelection, sortedVisible, imagePipeline)
                else ListBody(if (groups == null) null else sortedVisible, boardCatalog, onEdit, onDelete, onCopy, onView, selectedKeys, toggleSelection, imagePipeline)
            }
        }
    }
}

@Composable
private fun ListBody(
    current: List<SavedGroup>?, boards: List<BoardItem>, onEdit: (SavedGroup) -> Unit, onDelete: (SavedGroup) -> Unit,
    onCopy: (SavedGroup) -> Unit, onView: (SavedGroup) -> Unit, selectedKeys: Set<String>, onToggle: (String) -> Unit,
    imagePipeline: ImagePipeline,
) {
    when {
        current == null -> Box(Modifier.fillMaxSize()) { CircularProgressIndicator(modifier = Modifier.align(Alignment.Center)) }
        current.isEmpty() -> Box(Modifier.fillMaxSize()) {
            Text("এই টপিকে এখনো কোনো প্রশ্ন নেই।", modifier = Modifier.align(Alignment.Center).padding(24.dp), style = MaterialTheme.typography.bodyLarge)
        }
        else -> CardList(current, boards, onEdit, onDelete, onCopy, onView, selectedKeys, onToggle, imagePipeline)
    }
}

@Composable
private fun SearchBody(
    state: SearchUiState, boards: List<BoardItem>, onEdit: (SavedGroup) -> Unit, onDelete: (SavedGroup) -> Unit,
    onCopy: (SavedGroup) -> Unit, onView: (SavedGroup) -> Unit, selectedKeys: Set<String>, onToggle: (String) -> Unit, sortedResults: List<SavedGroup>,
    imagePipeline: ImagePipeline,
) {
    when (state) {
        SearchUiState.Idle -> Unit
        SearchUiState.NoTerms -> Message("খোঁজার জন্য অক্ষর বা সংখ্যা লিখুন।")
        is SearchUiState.Failed -> Message("খোঁজা যায়নি। আবার চেষ্টা করুন।", isError = true)
        is SearchUiState.Results -> if (sortedResults.isEmpty()) Message("কোনো প্রশ্ন পাওয়া যায়নি.") else
            CardList(sortedResults, boards, onEdit, onDelete, onCopy, onView, selectedKeys, onToggle, imagePipeline)
    }
}

@Composable
private fun CardList(
    groups: List<SavedGroup>, boards: List<BoardItem>, onEdit: (SavedGroup) -> Unit, onDelete: (SavedGroup) -> Unit,
    onCopy: (SavedGroup) -> Unit, onView: (SavedGroup) -> Unit, selectedKeys: Set<String>, onToggle: (String) -> Unit,
    imagePipeline: ImagePipeline,
) {
    val pageSize = 40
    var shown by remember(groups) { mutableStateOf(pageSize) }
    val page = groups.take(shown)
    LazyColumn(
        modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        itemsIndexed(page, key = { _, group -> QuestionGroupKey.of(group) ?: group.subQuestions.first().id }) { index, group ->
            val key = QuestionGroupKey.of(group).orEmpty()
            QuestionCard(
                number = index + 1,
                group = group,
                boards = boards,
                imagePipeline = imagePipeline,
                selected = key in selectedKeys,
                onToggleSelected = { onToggle(key) },
                onEdit = { onEdit(group) },
                onDelete = { onDelete(group) },
                onCopy = { onCopy(group) },
                onView = { onView(group) },
            )
        }
        if (shown < groups.size) item(key = "load-more") {
            TextButton(onClick = { shown = (shown + pageSize).coerceAtMost(groups.size) }, modifier = Modifier.fillMaxWidth()) {
                Text("আরও ${minOf(pageSize, groups.size - shown).toBengali()} টি দেখুন")
            }
        }
    }
}

private fun sortQuestionGroups(groups: List<SavedGroup>, mode: String): List<SavedGroup> = when (mode) {
    "RATING" -> groups.sortedWith(compareByDescending<SavedGroup> { QuestionCardRules.rating(it) }.thenBy { it.stimulusId ?: it.subQuestions.firstOrNull()?.id.orEmpty() })
    "MARKS" -> groups.sortedWith(compareByDescending<SavedGroup> { it.subQuestions.sumOf { q -> q.marks } }.thenBy { it.stimulusId ?: it.subQuestions.firstOrNull()?.id.orEmpty() })
    "TYPE" -> groups.sortedWith(compareBy<SavedGroup> { it.subQuestions.firstOrNull()?.questionTypeId.orEmpty() }.thenBy { it.stimulusId ?: it.subQuestions.firstOrNull()?.id.orEmpty() })
    else -> groups
}

/** The thin row under the breadcrumb: left "নির্বাচিত: X", right "মোট: Y" (Step 1 / A2, E4). */
@Composable
private fun CountRow(selected: String, total: String) {
    Row(
        modifier = Modifier.fillMaxWidth().heightIn(min = 22.dp).padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(selected, fontSize = 12.sp, maxLines = 1, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(total, fontSize = 12.sp, maxLines = 1, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Header while searching: back arrow (closes the search), the text box with the keyboard open at once, and a clear button. */
@Composable
private fun SearchHeader(query: String, onQueryChange: (String) -> Unit, onClose: () -> Unit) {
    val container = if (LocalDarkTheme.current) HeaderDark else HeaderLight
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    Surface(color = container, contentColor = Color.White, modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .windowInsetsPadding(WindowInsets.statusBars)
                .height(HEADER_HEIGHT)
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onClose, modifier = Modifier.semantics { contentDescription = "খোঁজা বন্ধ করুন" }) {
                Text("←", fontSize = 22.sp, color = Color.White)
            }
            TextField(
                value = query,
                onValueChange = onQueryChange,
                modifier = Modifier.weight(1f).focusRequester(focus),
                singleLine = true,
                placeholder = { Text("প্রশ্ন বা উদ্দীপক খুঁজুন...", fontSize = 14.sp) },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = Color.Transparent,
                    unfocusedContainerColor = Color.Transparent,
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent,
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White,
                    cursorColor = Color.White,
                    focusedPlaceholderColor = Color(0xFFDCE3FF),
                    unfocusedPlaceholderColor = Color(0xFFDCE3FF),
                ),
            )
            if (query.isNotEmpty()) {
                IconButton(onClick = { onQueryChange("") }, modifier = Modifier.semantics { contentDescription = "লেখা মুছুন" }) {
                    Text("✕", fontSize = 18.sp, color = Color.White)
                }
            }
        }
    }
}

@Composable
private fun Message(text: String, isError: Boolean = false) {
    Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
        Text(
            text,
            color = if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
