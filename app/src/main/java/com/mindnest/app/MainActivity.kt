package com.mindnest.app

import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.weight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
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
import androidx.compose.material3.Divider
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.mindnest.app.data.DocumentRecord
import com.mindnest.app.data.MindMapRecord
import com.mindnest.app.data.MindNestDatabase
import com.mindnest.app.data.SheetRecord
import com.mindnest.app.data.TaskRecord
import com.mindnest.app.data.TopicRecord
import com.mindnest.app.domain.TreeOps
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

private enum class MainTab(val label: String) { MAPS("Maps"), DOCS("Docs"), TASKS("Tasks"), SHEETS("Sheets"), MORE("More") }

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
    var nodeDialog by remember { mutableStateOf(false) }
    var nodeDialogTitle by remember { mutableStateOf("") }
    var nodeDialogNote by remember { mutableStateOf("") }
    var nodeDialogMode by remember { mutableStateOf("child") }
    var editingTopic by remember { mutableStateOf<TopicRecord?>(null) }
    var editingDocument by remember { mutableStateOf<DocumentRecord?>(null) }
    var editingTask by remember { mutableStateOf<TaskRecord?>(null) }
    var editingSheet by remember { mutableStateOf<SheetRecord?>(null) }
    var editorTitle by remember { mutableStateOf("") }
    var editorBody by remember { mutableStateOf("") }
    var taskPriority by remember { mutableStateOf(2) }
    var taskDueDate by remember { mutableStateOf("") }
    var taskDetails by remember { mutableStateOf("") }

    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri: Uri? ->
        if (uri != null) scope.launch {
            try {
                val backup = withContext(Dispatchers.IO) { database.exportBackup() }
                withContext(Dispatchers.IO) {
                    context.contentResolver.openOutputStream(uri)?.bufferedWriter()?.use { it.write(backup) }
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
                        MainTab.values().forEach { item ->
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
                            onCreateMap = { showMapDialog = true },
                            onAddChild = { nodeDialogMode = "child"; nodeDialogTitle = ""; nodeDialogNote = ""; nodeDialog = true },
                            onAddSibling = { nodeDialogMode = "sibling"; nodeDialogTitle = ""; nodeDialogNote = ""; nodeDialog = true },
                            onEditTopic = {
                                editingTopic = it; nodeDialogMode = "edit"; nodeDialogTitle = it.title; nodeDialogNote = it.note; nodeDialog = true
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
        TextEntryDialog("New mind map", "Map name", mapTitle, onValueChange = { mapTitle = it },
            onDismiss = { showMapDialog = false }, onConfirm = {
                val title = mapTitle.ifBlank { "Untitled mind map" }
                scope.launch {
                    try {
                        val newId = withContext(Dispatchers.IO) { database.createMap(title) }
                        selectedMapId = newId
                        refreshAll()
                    } catch (error: Exception) { snackbar.showSnackbar(error.message ?: "Could not create map") }
                }
                showMapDialog = false; mapTitle = ""
            })
    }
    if (nodeDialog) {
        TextEntryDialog(if (nodeDialogMode == "edit") "Edit topic" else if (nodeDialogMode == "sibling") "New sibling topic" else "New child topic",
            "Topic name", nodeDialogTitle, onValueChange = { nodeDialogTitle = it },
            secondaryValue = nodeDialogNote, secondaryLabel = "Note (optional)", onSecondaryChange = { nodeDialogNote = it },
            onDismiss = { nodeDialog = false }, onConfirm = {
                val mapId = selectedMapId
                if (mapId != null) {
                    if (nodeDialogMode == "edit") editingTopic?.let { old -> databaseAction {
                        database.updateTopic(old.copy(title = nodeDialogTitle, note = nodeDialogNote))
                    } }
                    else databaseAction {
                        val selected = topics.firstOrNull { it.id == selectedTopicId }
                        val parentId = if (nodeDialogMode == "sibling") selected?.parentId else selected?.id
                        database.addTopic(mapId, parentId, nodeDialogTitle, nodeDialogNote)
                    }
                }
                nodeDialog = false
            })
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
    onAddChild: () -> Unit, onAddSibling: () -> Unit, onEditTopic: (TopicRecord) -> Unit,
    onDeleteTopic: (Long) -> Unit, onDeleteMap: (Long) -> Unit
) {
    val selectedMap = maps.firstOrNull { it.id == selectedMapId }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (selectedMap == null) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column {
                    Text("Your mind maps", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    Text("Capture ideas and connect them", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Button(onClick = onCreateMap) { Icon(Icons.Default.Add, null); Spacer(Modifier.width(4.dp)); Text("New map") }
            }
            if (maps.isEmpty()) EmptyState("No mind maps yet", "Create your first map to start organizing ideas.", "Create mind map", onCreateMap)
            maps.forEach { map ->
                Card(Modifier.fillMaxWidth().clickable { onSelectMap(map.id) }) {
                    Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.AccountTree, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(28.dp))
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(map.title, fontWeight = FontWeight.SemiBold)
                            Text("Updated ${java.text.DateFormat.getDateInstance().format(java.util.Date(map.updatedAt))}",
                                style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        IconButton(onClick = { onDeleteMap(map.id) }) { Icon(Icons.Default.Delete, contentDescription = "Delete map") }
                    }
                }
            }
        } else {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { onSelectMap(null) }) { Icon(Icons.Default.ArrowBack, contentDescription = "Back to maps") }
                Column {
                    Text(selectedMap.title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Text("Tap a topic to select it", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilledTonalButton(onClick = onAddChild) { Icon(Icons.Default.Add, null); Text("Child") }
                FilledTonalButton(onClick = onAddSibling) { Icon(Icons.Default.Add, null); Text("Sibling") }
            }
            val rows = TreeOps.flatten(topics)
            rows.forEach { row ->
                val chosen = row.topic.id == selectedTopicId
                Card(Modifier.fillMaxWidth().padding(start = (row.depth * 18).dp)
                    .clickable { onSelectTopic(row.topic.id) },
                    colors = androidx.compose.material3.CardDefaults.cardColors(
                        containerColor = if (chosen) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceVariant
                    )) {
                    Row(Modifier.padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(10.dp).background(parseColor(row.topic.color), CircleShape))
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text(row.topic.title, fontWeight = if (chosen) FontWeight.Bold else FontWeight.Medium)
                            if (row.topic.note.isNotBlank()) Text(row.topic.note, style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
            val selected = topics.firstOrNull { it.id == selectedTopicId }
            if (selected != null) {
                Divider()
                Text("Selected topic: ${selected.title}", fontWeight = FontWeight.SemiBold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { onEditTopic(selected) }) { Icon(Icons.Default.Edit, null); Text("Edit") }
                    OutlinedButton(onClick = { onDeleteTopic(selected.id) }) { Icon(Icons.Default.Delete, null); Text("Delete") }
                }
            }
            if (topics.isEmpty()) EmptyState("Empty map", "Add a root topic or import an existing backup.", "Add topic", onAddChild)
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
        Text("More", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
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
        Text("MindNest · Open source starter · Version 1.0.0", style = MaterialTheme.typography.labelSmall,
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

private fun parseColor(hex: String): Color = try { Color(android.graphics.Color.parseColor(hex)) } catch (_: Exception) { Color(0xFFE9DDFB) }
