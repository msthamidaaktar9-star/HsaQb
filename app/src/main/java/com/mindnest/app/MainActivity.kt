package com.mindnest.app

import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AccountTree
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.TaskAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.withFrameNanos
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.BorderStroke
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.mindnest.app.data.DocumentRecord
import com.mindnest.app.data.MindMapRecord
import com.mindnest.app.data.MindNestDatabase
import com.mindnest.app.data.SheetRecord
import com.mindnest.app.data.TaskRecord
import com.mindnest.app.data.TopicRecord
import com.mindnest.app.domain.TreeOps
import com.mindnest.app.domain.MindMapLayoutEngine
import com.mindnest.app.domain.MindMapNodePosition
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val database = MindNestDatabase(applicationContext)
        setContent { MindNestApp(database) }
    }
}

private enum class MainTab(val label: String) { MAPS("MindMap"), DOCS("Doc"), TASKS("Todo"), SHEETS("Sheet"), MORE("Mine") }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MindNestApp(database: MindNestDatabase) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    var tab by remember { mutableStateOf(MainTab.MAPS) }
    var maps by remember { mutableStateOf(emptyList<MindMapRecord>()) }
    var documents by remember { mutableStateOf(emptyList<DocumentRecord>()) }
    var tasks by remember { mutableStateOf(emptyList<TaskRecord>()) }
    var sheets by remember { mutableStateOf(emptyList<SheetRecord>()) }
    var topics by remember { mutableStateOf(emptyList<TopicRecord>()) }
    var selectedMapId by remember { mutableStateOf<Long?>(null) }
    var selectedTopicId by remember { mutableStateOf<Long?>(null) }
    var darkMode by remember { mutableStateOf(false) }
    var editorDialogOpen by remember { mutableStateOf(false) }
    var taskDialogOpen by remember { mutableStateOf(false) }
    var sheetDialogOpen by remember { mutableStateOf(false) }

    suspend fun refreshAll() {
        val snapshot = withContext(Dispatchers.IO) {
            Snapshot(database.getMaps(), database.getDocuments(), database.getTasks(), database.getSheets(),
                selectedMapId?.let(database::getTopics).orEmpty())
        }
        maps = snapshot.maps
        documents = snapshot.documents
        tasks = snapshot.tasks
        sheets = snapshot.sheets
        topics = snapshot.topics
        if (selectedMapId != null && maps.none { it.id == selectedMapId }) selectedMapId = null
    }

    fun databaseAction(action: () -> Unit) {
        scope.launch {
            try {
                withContext(Dispatchers.IO) { action() }
                refreshAll()
            } catch (error: Exception) {
                snackbar.showSnackbar(error.message ?: "Could not save data")
            }
        }
    }

    LaunchedEffect(Unit) { refreshAll() }
    LaunchedEffect(selectedMapId) {
        val id = selectedMapId
        topics = if (id == null) emptyList() else withContext(Dispatchers.IO) { database.getTopics(id) }
        selectedTopicId = null
    }

    var showMapDialog by remember { mutableStateOf(false) }
    var mapTitle by remember { mutableStateOf("") }
    var renameMapId by remember { mutableStateOf<Long?>(null) }
    var nodeDialog by remember { mutableStateOf(false) }
    var nodeDialogTitle by remember { mutableStateOf("") }
    var nodeDialogNote by remember { mutableStateOf("") }
    var nodeDialogColor by remember { mutableStateOf("#E9DDFB") }
    var nodeDialogMode by remember { mutableStateOf("child") }
    var editingTopic by remember { mutableStateOf<TopicRecord?>(null) }
    var editingDocument by remember { mutableStateOf<DocumentRecord?>(null) }
    var editingTask by remember { mutableStateOf<TaskRecord?>(null) }
    var editingSheet by remember { mutableStateOf<SheetRecord?>(null) }
    var editorTitle by remember { mutableStateOf("") }
    var editorBody by remember { mutableStateOf("") }
    var taskPriority by remember { mutableIntStateOf(2) }
    var taskDueDate by remember { mutableStateOf("") }
    var taskDetails by remember { mutableStateOf("") }

    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri: Uri? ->
        if (uri != null) scope.launch {
            try {
                val backup = withContext(Dispatchers.IO) { database.exportBackup() }
                withContext(Dispatchers.IO) {
                    context.contentResolver.openOutputStream(uri, "wt")?.bufferedWriter()?.use { it.write(backup) }
                        ?: error("Unable to open destination file")
                }
                snackbar.showSnackbar("Offline backup exported")
            } catch (error: Exception) { snackbar.showSnackbar(error.message ?: "Export failed") }
        }
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) scope.launch {
            try {
                val content = withContext(Dispatchers.IO) {
                    context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                        ?: error("Unable to read selected file")
                }
                withContext(Dispatchers.IO) { database.importBackup(content) }
                selectedMapId = null
                refreshAll()
                snackbar.showSnackbar("Backup restored on this device")
            } catch (error: Exception) { snackbar.showSnackbar(error.message ?: "Import failed") }
        }
    }

    MaterialTheme(colorScheme = if (darkMode) androidx.compose.material3.darkColorScheme() else androidx.compose.material3.lightColorScheme()) {
        Surface(modifier = Modifier.fillMaxSize()) {
            Scaffold(
                topBar = {
                    TopAppBar(
                        title = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(Modifier.size(32.dp).background(MaterialTheme.colorScheme.primary, CircleShape), contentAlignment = Alignment.Center) {
                                    Text("M", color = MaterialTheme.colorScheme.onPrimary, fontWeight = FontWeight.Bold)
                                }
                                Spacer(Modifier.width(10.dp))
                                Column {
                                    Text("MindNest", fontWeight = FontWeight.Bold)
                                    Text("Offline workspace", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    )
                },
                snackbarHost = { SnackbarHost(snackbar) },
                bottomBar = {
                    NavigationBar {
                        MainTab.entries.forEach { item ->
                            NavigationBarItem(
                                selected = tab == item,
                                onClick = { tab = item; selectedMapId = null },
                                icon = { Icon(tabIcon(item), contentDescription = item.label) },
                                label = { Text(item.label) }
                            )
                        }
                    }
                }
            ) { padding ->
                Box(Modifier.fillMaxSize().padding(padding)) {
                    when (tab) {
                        MainTab.MAPS -> MapsScreen(
                            maps, topics, selectedMapId, selectedTopicId,
                            onSelectMap = { selectedMapId = it },
                            onSelectTopic = { selectedTopicId = it },
                            onCreateMap = { renameMapId = null; mapTitle = ""; showMapDialog = true },
                            onRenameMap = { renameMapId = it.id; mapTitle = it.title; showMapDialog = true },
                            onAddChild = { nodeDialogMode = "child"; nodeDialogTitle = ""; nodeDialogNote = ""; nodeDialogColor = "#E9DDFB"; nodeDialog = true },
                            onAddSibling = { nodeDialogMode = "sibling"; nodeDialogTitle = ""; nodeDialogNote = ""; nodeDialogColor = "#DCEBFF"; nodeDialog = true },
                            onEditTopic = {
                                editingTopic = it; nodeDialogMode = "edit"; nodeDialogTitle = it.title; nodeDialogNote = it.note; nodeDialogColor = it.color; nodeDialog = true
                            },
                            onDeleteTopic = { databaseAction { database.deleteTopic(it) }; selectedTopicId = null },
                            onDeleteMap = { databaseAction { database.deleteMap(it) }; selectedMapId = null }
                        )
                        MainTab.DOCS -> DocumentsScreen(documents, onCreate = {
                            editingDocument = null; editorTitle = ""; editorBody = ""; editorDialogOpen = true
                        }, onEdit = {
                            editingDocument = it; editorTitle = it.title; editorBody = it.content; editorDialogOpen = true
                        }, onDelete = { databaseAction { database.deleteDocument(it) } })
                        MainTab.TASKS -> TasksScreen(tasks, onCreate = {
                            editingTask = null; editorTitle = ""; taskDetails = ""; taskPriority = 2; taskDueDate = ""; taskDialogOpen = true
                        }, onEdit = {
                            editingTask = it; editorTitle = it.title; taskDetails = it.details
                            taskPriority = it.priority; taskDueDate = it.dueDate; taskDialogOpen = true
                        }, onToggle = { id, done -> databaseAction { database.toggleTask(id, done) } },
                            onDelete = { databaseAction { database.deleteTask(it) } })
                        MainTab.SHEETS -> SheetsScreen(sheets, onCreate = {
                            editingSheet = null; editorTitle = ""; editorBody = "Name,Value\nItem 1,\n"; sheetDialogOpen = true
                        }, onEdit = {
                            editingSheet = it; editorTitle = it.title; editorBody = it.csvContent; sheetDialogOpen = true
                        }, onDelete = { databaseAction { database.deleteSheet(it) } })
                        MainTab.MORE -> MoreScreen(
                            darkMode = darkMode,
                            onDarkModeChange = { darkMode = it },
                            onExport = { exportLauncher.launch("mindnest-backup.json") },
                            onImport = { importLauncher.launch(arrayOf("application/json", "text/json", "*/*")) }
                        )
                    }
                }
            }
        }
    }

    if (showMapDialog) {
        TextEntryDialog(if (renameMapId == null) "New mind map" else "Rename mind map", "Map name", mapTitle, onValueChange = { mapTitle = it },
            onDismiss = { showMapDialog = false; renameMapId = null }, onConfirm = {
                val title = mapTitle.ifBlank { "Untitled mind map" }
                scope.launch {
                    try {
                        val existingId = renameMapId
                        if (existingId == null) {
                            val newId = withContext(Dispatchers.IO) { database.createMap(title) }
                            selectedMapId = newId
                        } else {
                            withContext(Dispatchers.IO) { database.renameMap(existingId, title) }
                        }
                        refreshAll()
                    } catch (error: Exception) { snackbar.showSnackbar(error.message ?: "Could not save map") }
                }
                showMapDialog = false; mapTitle = ""; renameMapId = null
            })
    }
    if (nodeDialog) {
        TopicEntryDialog(
            title = if (nodeDialogMode == "edit") "Edit topic" else if (nodeDialogMode == "sibling") "New sibling topic" else "New child topic",
            topicTitle = nodeDialogTitle,
            note = nodeDialogNote,
            color = nodeDialogColor,
            onTitleChange = { nodeDialogTitle = it },
            onNoteChange = { nodeDialogNote = it },
            onColorChange = { nodeDialogColor = it },
            onDismiss = { nodeDialog = false },
            onConfirm = {
                val mapId = selectedMapId
                if (mapId != null) {
                    if (nodeDialogMode == "edit") editingTopic?.let { old -> databaseAction {
                        database.updateTopic(old.copy(title = nodeDialogTitle, note = nodeDialogNote, color = nodeDialogColor))
                    } }
                    else databaseAction {
                        val selected = topics.firstOrNull { it.id == selectedTopicId }
                        val parentId = if (nodeDialogMode == "sibling") selected?.parentId else selected?.id
                        database.addTopic(mapId, parentId, nodeDialogTitle, nodeDialogNote, nodeDialogColor)
                    }
                }
                nodeDialog = false
            }
        )
    }
    if (editorDialogOpen) {
        TextEntryDialog("Document", "Title", editorTitle, onValueChange = { editorTitle = it },
            secondaryValue = editorBody, secondaryLabel = "Write your notes", onSecondaryChange = { editorBody = it },
            onDismiss = { editorDialogOpen = false }, onConfirm = {
                val id = editingDocument?.id
                databaseAction { database.saveDocument(id, editorTitle, editorBody) }
                editorDialogOpen = false
            }, multiline = true)
    }
    if (taskDialogOpen) {
        TaskEntryDialog(editorTitle, taskDetails, taskPriority, taskDueDate,
            onTitle = { editorTitle = it }, onDetails = { taskDetails = it }, onPriority = { taskPriority = it },
            onDueDate = { taskDueDate = it }, onDismiss = { taskDialogOpen = false }, onConfirm = {
                databaseAction { database.saveTask(editingTask?.id, editorTitle, taskDetails, taskPriority, taskDueDate, editingTask?.isDone ?: false) }
                taskDialogOpen = false
            })
    }
    if (sheetDialogOpen) {
        TextEntryDialog("Sheet editor", "Sheet name", editorTitle, onValueChange = { editorTitle = it },
            secondaryValue = editorBody, secondaryLabel = "CSV content", onSecondaryChange = { editorBody = it },
            onDismiss = { sheetDialogOpen = false }, onConfirm = {
                databaseAction { database.saveSheet(editingSheet?.id, editorTitle, editorBody) }
                sheetDialogOpen = false
            }, multiline = true)
    }
}

private data class Snapshot(
    val maps: List<MindMapRecord>, val documents: List<DocumentRecord>, val tasks: List<TaskRecord>,
    val sheets: List<SheetRecord>, val topics: List<TopicRecord>
)

@Composable
private fun tabIcon(tab: MainTab) = when (tab) {
    MainTab.MAPS -> Icons.Default.AccountTree
    MainTab.DOCS -> Icons.Default.Description
    MainTab.TASKS -> Icons.Default.TaskAlt
    MainTab.SHEETS -> Icons.Default.GridOn
    MainTab.MORE -> Icons.Default.Settings
}

@Composable
private fun MapsScreen(
    maps: List<MindMapRecord>, topics: List<TopicRecord>, selectedMapId: Long?, selectedTopicId: Long?,
    onSelectMap: (Long?) -> Unit, onSelectTopic: (Long) -> Unit, onCreateMap: () -> Unit,
    onRenameMap: (MindMapRecord) -> Unit,
    onAddChild: () -> Unit, onAddSibling: () -> Unit, onEditTopic: (TopicRecord) -> Unit,
    onDeleteTopic: (Long) -> Unit, onDeleteMap: (Long) -> Unit
) {
    val selectedMap = maps.firstOrNull { it.id == selectedMapId }
    var outlineMode by remember(selectedMapId) { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().padding(horizontal = 14.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (selectedMap == null) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Your ideas, connected", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    Text("Offline mind maps and personal workspace", color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodySmall)
                }
                Button(onClick = onCreateMap) { Icon(Icons.Default.Add, null); Spacer(Modifier.width(4.dp)); Text("New map") }
            }
            if (maps.isEmpty()) {
                EmptyState("Start with one big idea", "Create a mind map, then branch out with child and sibling topics.", "Create mind map", onCreateMap)
            } else {
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    WorkspaceStat("${maps.size}", "Mind maps")
                    WorkspaceStat("5", "Areas")
                    WorkspaceStat("Offline", "Private storage")
                }
                maps.forEach { map ->
                    Card(Modifier.fillMaxWidth().clickable { onSelectMap(map.id) }) {
                        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                            MiniMapMark()
                            Spacer(Modifier.width(14.dp))
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text(map.title, fontWeight = FontWeight.SemiBold)
                                Text("Updated ${java.text.DateFormat.getDateInstance().format(java.util.Date(map.updatedAt))}",
                                    style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            IconButton(onClick = { onDeleteMap(map.id) }) { Icon(Icons.Default.Delete, contentDescription = "Delete map") }
                        }
                    }
                }
                Text("Tip: open a map to add branches, color topics and switch between map and outline views.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { onSelectMap(null) }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to maps") }
                Column(Modifier.weight(1f)) {
                    Text(selectedMap.title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, maxLines = 1)
                    Text("${topics.size} topics · saved on this device", style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                TextButton(onClick = { onRenameMap(selectedMap) }) { Text("Rename") }
                TextButton(onClick = { outlineMode = !outlineMode }) { Text(if (outlineMode) "Map view" else "Outline") }
            }
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilledTonalButton(onClick = onAddChild) { Icon(Icons.Default.Add, null); Spacer(Modifier.width(4.dp)); Text("Child") }
                FilledTonalButton(onClick = onAddSibling, enabled = selectedTopicId != null) {
                    Icon(Icons.Default.Add, null); Spacer(Modifier.width(4.dp)); Text("Sibling")
                }
                OutlinedButton(onClick = { topics.firstOrNull { it.id == selectedTopicId }?.let(onEditTopic) }, enabled = selectedTopicId != null) {
                    Icon(Icons.Default.Edit, null); Spacer(Modifier.width(4.dp)); Text("Edit")
                }
                OutlinedButton(onClick = { selectedTopicId?.let(onDeleteTopic) }, enabled = selectedTopicId != null) {
                    Icon(Icons.Default.Delete, null); Spacer(Modifier.width(4.dp)); Text("Delete")
                }
            }
            if (outlineMode) {
                Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    TreeOps.flatten(topics).forEach { row ->
                        val chosen = row.topic.id == selectedTopicId
                        Card(
                            Modifier.fillMaxWidth().padding(start = (row.depth * 16).dp).clickable { onSelectTopic(row.topic.id) },
                            colors = androidx.compose.material3.CardDefaults.cardColors(
                                containerColor = if (chosen) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceVariant
                            )
                        ) {
                            Row(Modifier.padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                                Box(Modifier.size(10.dp).background(parseColor(row.topic.color), CircleShape))
                                Spacer(Modifier.width(9.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(row.topic.title, fontWeight = if (chosen) FontWeight.Bold else FontWeight.Medium)
                                    if (row.topic.note.isNotBlank()) Text(row.topic.note, maxLines = 2,
                                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
            } else {
                MindMapCanvas(topics = topics, selectedTopicId = selectedTopicId, onSelectTopic = onSelectTopic,
                    modifier = Modifier.weight(1f).fillMaxWidth())
            }
            val selected = topics.firstOrNull { it.id == selectedTopicId }
            if (selected != null) {
                Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.secondaryContainer) {
                    Row(Modifier.padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(9.dp).background(parseColor(selected.color), CircleShape))
                        Spacer(Modifier.width(8.dp))
                        Text(selected.title, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f), maxLines = 1)
                        TextButton(onClick = { onEditTopic(selected) }) { Text("Details") }
                    }
                }
            }
        }
    }
}

@Composable
private fun WorkspaceStat(value: String, label: String) {
    Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.surfaceVariant) {
        Column(Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
            Text(value, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun MiniMapMark() {
    Row(Modifier.size(width = 54.dp, height = 44.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
        Box(Modifier.size(13.dp).background(Color(0xFF8B78D8), RoundedCornerShape(4.dp)))
        Column(Modifier.padding(start = 3.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            repeat(2) { index ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.width(11.dp).height(2.dp).background(Color(0xFFB6A6E8)))
                    Box(Modifier.size(width = 17.dp, height = 8.dp).background(if (index == 0) Color(0xFF9AC6EE) else Color(0xFF8BC9B5), RoundedCornerShape(4.dp)))
                }
            }
        }
    }
}

@Composable
private fun MindMapCanvas(
    topics: List<TopicRecord>,
    selectedTopicId: Long?,
    onSelectTopic: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val layout = remember(topics) { MindMapLayoutEngine.layout(topics) }
    val horizontalScroll = rememberScrollState()
    val verticalScroll = rememberScrollState()
    BoxWithConstraints(modifier.clip(RoundedCornerShape(14.dp)).background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f))) {
        val density = LocalDensity.current
        LaunchedEffect(layout.width, maxWidth) {
            withFrameNanos { }
            val root = layout.nodes.firstOrNull()
            val firstChildId = root?.let { rootNode -> layout.links.firstOrNull { it.parentId == rootNode.topic.id }?.childId }
            val firstChild = firstChildId?.let { id -> layout.nodes.firstOrNull { it.topic.id == id } }
            val focusCenter = if (root != null && firstChild != null) (root.centerX + firstChild.centerX) / 2f
                else root?.centerX ?: layout.width / 2f
            val centeredOffsetDp = (focusCenter - maxWidth.value / 2f).coerceAtLeast(0f)
            horizontalScroll.scrollTo(with(density) { centeredOffsetDp.dp.roundToPx() }.coerceAtMost(horizontalScroll.maxValue))
        }
        if (topics.isEmpty()) {
            EmptyState("Empty mind map", "Add your first topic to begin.", "Add topic") { }
        } else {
            Box(Modifier.horizontalScroll(horizontalScroll).verticalScroll(verticalScroll)) {
                Box(Modifier.width(layout.width.dp).height(layout.height.dp)) {
                    Canvas(Modifier.fillMaxSize()) {
                        val scale = this.density
                        val positions = layout.nodes.associateBy { it.topic.id }
                        layout.links.forEach { link ->
                            val parent = positions[link.parentId] ?: return@forEach
                            val child = positions[link.childId] ?: return@forEach
                            val fromX = if (link.side > 0) parent.left + parent.width else parent.left
                            val toX = if (link.side > 0) child.left else child.left + child.width
                            val from = androidx.compose.ui.geometry.Offset(fromX * scale, parent.centerY * scale)
                            val to = androidx.compose.ui.geometry.Offset(toX * scale, child.centerY * scale)
                            val middle = (from.x + to.x) / 2f
                            val path = Path().apply {
                                moveTo(from.x, from.y)
                                cubicTo(middle, from.y, middle, to.y, to.x, to.y)
                            }
                            drawPath(path, parseColor(child.topic.color).copy(alpha = 0.9f), style = Stroke(width = 3.dp.toPx()))
                        }
                    }
                    layout.nodes.forEach { node ->
                        MindMapTopicCard(node, selected = node.topic.id == selectedTopicId,
                            onClick = { onSelectTopic(node.topic.id) })
                    }
                }
            }
            Surface(Modifier.align(Alignment.TopStart).padding(8.dp), shape = RoundedCornerShape(8.dp), color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f)) {
                Text("Scroll to explore the map", Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
                    style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun MindMapTopicCard(node: MindMapNodePosition, selected: Boolean, onClick: () -> Unit) {
    Card(
        modifier = Modifier.offset(x = node.left.dp, y = node.top.dp).width(node.width.dp).height(node.height.dp)
            .testTag("topic-node-${node.topic.title}").clickable(onClick = onClick),
        shape = RoundedCornerShape(15.dp),
        border = if (selected) BorderStroke(2.dp, MaterialTheme.colorScheme.primary) else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        colors = androidx.compose.material3.CardDefaults.cardColors(containerColor = parseColor(node.topic.color)),
        elevation = androidx.compose.material3.CardDefaults.cardElevation(defaultElevation = if (selected) 5.dp else 2.dp)
    ) {
        Column(Modifier.fillMaxSize().padding(horizontal = 11.dp, vertical = 8.dp), verticalArrangement = Arrangement.Center) {
            Text(node.topic.title, fontWeight = FontWeight.SemiBold, color = Color(0xFF252238), maxLines = 2,
                style = MaterialTheme.typography.bodyMedium)
            if (node.topic.note.isNotBlank()) Text(node.topic.note, color = Color(0xFF57536A), maxLines = 1,
                style = MaterialTheme.typography.labelSmall)
        }
    }
}

@Composable
private fun DocumentsScreen(items: List<DocumentRecord>, onCreate: () -> Unit, onEdit: (DocumentRecord) -> Unit, onDelete: (Long) -> Unit) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        ScreenHeader("Documents", "Notes, plans and meeting records", onCreate)
        if (items.isEmpty()) EmptyState("No documents yet", "Keep your notes privately on this device.", "New document", onCreate)
        items.forEach { doc ->
            Card(Modifier.fillMaxWidth().clickable { onEdit(doc) }) {
                Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Description, null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(doc.title, fontWeight = FontWeight.SemiBold)
                        Text(doc.content.ifBlank { "No content" }.take(90), style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    IconButton(onClick = { onDelete(doc.id) }) { Icon(Icons.Default.Delete, contentDescription = "Delete document") }
                }
            }
        }
    }
}

@Composable
private fun TasksScreen(items: List<TaskRecord>, onCreate: () -> Unit, onEdit: (TaskRecord) -> Unit,
                        onToggle: (Long, Boolean) -> Unit, onDelete: (Long) -> Unit) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        ScreenHeader("Tasks", "Priorities, due dates and progress", onCreate)
        if (items.isEmpty()) EmptyState("Nothing on your list", "Add a task and keep your next step clear.", "Add task", onCreate)
        items.forEach { task ->
            Card(Modifier.fillMaxWidth()) {
                Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = task.isDone, onCheckedChange = { onToggle(task.id, it) })
                    Column(Modifier.weight(1f).clickable { onEdit(task) }) {
                        Text(task.title, fontWeight = FontWeight.SemiBold,
                            color = if (task.isDone) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface)
                        Text(buildString {
                            append("Priority ${task.priority}")
                            if (task.dueDate.isNotBlank()) append(" · ${task.dueDate}")
                            if (task.details.isNotBlank()) append(" · ${task.details}")
                        }, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    IconButton(onClick = { onDelete(task.id) }) { Icon(Icons.Default.Delete, contentDescription = "Delete task") }
                }
            }
        }
    }
}

@Composable
private fun SheetsScreen(items: List<SheetRecord>, onCreate: () -> Unit, onEdit: (SheetRecord) -> Unit, onDelete: (Long) -> Unit) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        ScreenHeader("Sheets", "Simple offline CSV tables", onCreate)
        if (items.isEmpty()) EmptyState("No sheets yet", "Create a lightweight table and export it whenever you need.", "New sheet", onCreate)
        items.forEach { sheet ->
            Card(Modifier.fillMaxWidth().clickable { onEdit(sheet) }) {
                Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.GridOn, null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(sheet.title, fontWeight = FontWeight.SemiBold)
                        Text(sheet.csvContent.lineSequence().take(2).joinToString(" · ").take(100),
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    IconButton(onClick = { onDelete(sheet.id) }) { Icon(Icons.Default.Delete, contentDescription = "Delete sheet") }
                }
            }
        }
    }
}

@Composable
private fun MoreScreen(darkMode: Boolean, onDarkModeChange: (Boolean) -> Unit, onExport: () -> Unit, onImport: () -> Unit) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text("Mine", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Text("A private workspace that works without an account or network.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Backup & restore", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text("Export all maps, topics, documents, tasks and sheets to a JSON file. Import replaces the current workspace.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Button(onClick = onExport, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Default.FileDownload, null); Spacer(Modifier.width(8.dp)); Text("Export full backup")
                }
                OutlinedButton(onClick = onImport, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Default.FileUpload, null); Spacer(Modifier.width(8.dp)); Text("Import backup")
                }
            }
        }
        Card(Modifier.fillMaxWidth()) {
            Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Dark theme", fontWeight = FontWeight.SemiBold)
                    Text("Appearance is local to this app", style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Switch(checked = darkMode, onCheckedChange = onDarkModeChange)
            }
        }
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Privacy by design", fontWeight = FontWeight.SemiBold)
                Text("No INTERNET permission · No account · No cloud sync · No ads · No premium tier · No AI.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("Data is stored in this app's private local database. Export a backup before clearing app data or uninstalling.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Text("MindNest · Offline Android app · Version 1.1.0", style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun ScreenHeader(title: String, subtitle: String, onCreate: () -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Button(onClick = onCreate) { Icon(Icons.Default.Add, null); Spacer(Modifier.width(4.dp)); Text("New") }
    }
}

@Composable
private fun EmptyState(title: String, subtitle: String, action: String, onAction: () -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.fillMaxWidth().padding(22.dp), horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Default.CheckCircle, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(34.dp))
            Text(title, fontWeight = FontWeight.SemiBold)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            OutlinedButton(onClick = onAction) { Text(action) }
        }
    }
}

@Composable
private fun TextEntryDialog(
    title: String, label: String, value: String, onValueChange: (String) -> Unit,
    onDismiss: () -> Unit, onConfirm: () -> Unit,
    secondaryValue: String? = null, secondaryLabel: String = "Details", onSecondaryChange: ((String) -> Unit)? = null,
    multiline: Boolean = false
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(value, onValueChange, label = { Text(label) }, singleLine = true)
                if (secondaryValue != null && onSecondaryChange != null) {
                    OutlinedTextField(secondaryValue, onSecondaryChange, label = { Text(secondaryLabel) },
                        minLines = if (multiline) 5 else 2, maxLines = if (multiline) 10 else 4)
                }
            }
        },
        confirmButton = { TextButton(onClick = onConfirm) { Text("Save") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun TopicEntryDialog(
    title: String,
    topicTitle: String,
    note: String,
    color: String,
    onTitleChange: (String) -> Unit,
    onNoteChange: (String) -> Unit,
    onColorChange: (String) -> Unit,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    val palette = listOf("#E9DDFB", "#DCEBFF", "#DDF5E8", "#FFF0CC", "#FFE0E5", "#E2E7EF", "#D7F3F2")
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(topicTitle, onTitleChange, label = { Text("Topic name") }, singleLine = true)
                OutlinedTextField(note, onNoteChange, label = { Text("Note / details") }, minLines = 3, maxLines = 5)
                Text("Topic color", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    palette.forEach { item ->
                        Box(
                            Modifier.size(30.dp).clip(CircleShape).background(parseColor(item))
                                .border(if (item == color) 3.dp else 1.dp,
                                    if (item == color) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                                    CircleShape)
                                .semantics { contentDescription = "Select topic color $item" }
                                .clickable { onColorChange(item) }
                        )
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onConfirm, enabled = topicTitle.isNotBlank()) { Text("Save topic") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun TaskEntryDialog(
    title: String, details: String, priority: Int, dueDate: String,
    onTitle: (String) -> Unit, onDetails: (String) -> Unit, onPriority: (Int) -> Unit, onDueDate: (String) -> Unit,
    onDismiss: () -> Unit, onConfirm: () -> Unit
) {
    AlertDialog(onDismissRequest = onDismiss, title = { Text("Task") }, text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(title, onTitle, label = { Text("Task title") }, singleLine = true)
            OutlinedTextField(details, onDetails, label = { Text("Details") })
            Text("Priority: $priority")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                (1..3).forEach { value -> OutlinedButton(onClick = { onPriority(value) }) { Text(value.toString()) } }
            }
            OutlinedTextField(dueDate, onDueDate, label = { Text("Due date (YYYY-MM-DD)") }, singleLine = true)
        }
    }, confirmButton = { TextButton(onClick = onConfirm) { Text("Save") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } })
}

private fun parseColor(hex: String): Color = try { Color(android.graphics.Color.parseColor(hex)) } catch (error: IllegalArgumentException) { Color(0xFFE9DDFB) }
