package com.mindnest.app.data

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

/** Private, on-device SQLite database. No network APIs or cloud SDKs are used. */
class MindNestDatabase(context: Context, databaseName: String = DATABASE_NAME) :
    SQLiteOpenHelper(context.applicationContext, databaseName, null, DATABASE_VERSION) {

    override fun onConfigure(db: SQLiteDatabase) {
        super.onConfigure(db)
        db.setForeignKeyConstraintsEnabled(true)
    }

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("""CREATE TABLE mind_maps (
            id INTEGER PRIMARY KEY AUTOINCREMENT,
            title TEXT NOT NULL,
            created_at INTEGER NOT NULL,
            updated_at INTEGER NOT NULL
        )""".trimIndent())
        db.execSQL("""CREATE TABLE topics (
            id INTEGER PRIMARY KEY AUTOINCREMENT,
            map_id INTEGER NOT NULL,
            parent_id INTEGER,
            title TEXT NOT NULL,
            note TEXT NOT NULL DEFAULT '',
            color TEXT NOT NULL DEFAULT '#E9DDFB',
            sort_order INTEGER NOT NULL DEFAULT 0,
            FOREIGN KEY(map_id) REFERENCES mind_maps(id) ON DELETE CASCADE,
            FOREIGN KEY(parent_id) REFERENCES topics(id) ON DELETE CASCADE
        )""".trimIndent())
        db.execSQL("CREATE INDEX idx_topics_map_parent ON topics(map_id, parent_id, sort_order)")
        db.execSQL("""CREATE TABLE documents (
            id INTEGER PRIMARY KEY AUTOINCREMENT,
            title TEXT NOT NULL,
            content TEXT NOT NULL DEFAULT '',
            updated_at INTEGER NOT NULL
        )""".trimIndent())
        db.execSQL("""CREATE TABLE tasks (
            id INTEGER PRIMARY KEY AUTOINCREMENT,
            title TEXT NOT NULL,
            details TEXT NOT NULL DEFAULT '',
            priority INTEGER NOT NULL DEFAULT 2,
            due_date TEXT NOT NULL DEFAULT '',
            is_done INTEGER NOT NULL DEFAULT 0,
            created_at INTEGER NOT NULL
        )""".trimIndent())
        db.execSQL("""CREATE TABLE sheets (
            id INTEGER PRIMARY KEY AUTOINCREMENT,
            title TEXT NOT NULL,
            csv_content TEXT NOT NULL DEFAULT 'Name,Value',
            updated_at INTEGER NOT NULL
        )""".trimIndent())
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        // Versioned migrations are added here. Never silently drop user data.
        if (oldVersion < 2) {
            // v1 schema is retained as-is for this starter release.
        }
    }

    fun getMaps(): List<MindMapRecord> = readableDatabase.rawQuery(
        "SELECT id,title,created_at,updated_at FROM mind_maps ORDER BY updated_at DESC,id DESC", null
    ).use { cursor -> cursor.toList { MindMapRecord(it.getLong(0), it.getString(1), it.getLong(2), it.getLong(3)) } }

    fun createMap(title: String): Long {
        val cleanTitle = title.trim().ifBlank { "Untitled mind map" }
        val now = System.currentTimeMillis()
        val db = writableDatabase
        // The map row and its root topic are created together, so a failure never leaves an empty map behind.
        db.beginTransaction()
        try {
            val id = db.insertOrThrow("mind_maps", null, ContentValues().apply {
                put("title", cleanTitle); put("created_at", now); put("updated_at", now)
            })
            addTopic(id, null, cleanTitle, "", "#E9DDFB")
            db.setTransactionSuccessful()
            return id
        } finally {
            db.endTransaction()
        }
    }

    fun renameMap(id: Long, title: String) {
        writableDatabase.update("mind_maps", ContentValues().apply {
            put("title", title.trim().ifBlank { "Untitled mind map" })
            put("updated_at", System.currentTimeMillis())
        }, "id=?", arrayOf(id.toString()))
    }

    fun deleteMap(id: Long) {
        writableDatabase.delete("mind_maps", "id=?", arrayOf(id.toString()))
        writableDatabase.delete("topics", "map_id=?", arrayOf(id.toString()))
    }

    fun getTopics(mapId: Long): List<TopicRecord> = readableDatabase.rawQuery(
        "SELECT id,map_id,parent_id,title,note,color,sort_order FROM topics WHERE map_id=? ORDER BY sort_order,id",
        arrayOf(mapId.toString())
    ).use { cursor -> cursor.toList {
        TopicRecord(it.getLong(0), it.getLong(1), if (it.isNull(2)) null else it.getLong(2),
            it.getString(3), it.getString(4), it.getString(5), it.getInt(6))
    } }

    fun addTopic(mapId: Long, parentId: Long?, title: String, note: String = "", color: String = "#E9DDFB"): Long {
        // rawQuery() throws IllegalArgumentException for a null bind value, so a root topic
        // (parentId == null) needs its own "IS NULL" query instead of binding null.
        val cursor = if (parentId == null) {
            readableDatabase.rawQuery(
                "SELECT COALESCE(MAX(sort_order),-1)+1 FROM topics WHERE map_id=? AND parent_id IS NULL",
                arrayOf(mapId.toString())
            )
        } else {
            readableDatabase.rawQuery(
                "SELECT COALESCE(MAX(sort_order),-1)+1 FROM topics WHERE map_id=? AND parent_id=?",
                arrayOf(mapId.toString(), parentId.toString())
            )
        }
        val nextOrder = cursor.use { if (it.moveToFirst()) it.getInt(0) else 0 }
        return writableDatabase.insertOrThrow("topics", null, ContentValues().apply {
            put("map_id", mapId)
            if (parentId == null) putNull("parent_id") else put("parent_id", parentId)
            put("title", title.trim().ifBlank { "New topic" })
            put("note", note); put("color", color); put("sort_order", nextOrder)
        })
    }

    fun updateTopic(topic: TopicRecord) {
        writableDatabase.update("topics", ContentValues().apply {
            put("title", topic.title.trim().ifBlank { "Untitled topic" })
            put("note", topic.note); put("color", topic.color); put("sort_order", topic.sortOrder)
        }, "id=? AND map_id=?", arrayOf(topic.id.toString(), topic.mapId.toString()))
        writableDatabase.update("mind_maps", ContentValues().apply { put("updated_at", System.currentTimeMillis()) },
            "id=?", arrayOf(topic.mapId.toString()))
    }

    fun deleteTopic(id: Long) {
        writableDatabase.delete("topics", "id=?", arrayOf(id.toString()))
        // Defensive cleanup for databases created before FK enforcement was enabled.
        val db = writableDatabase
        val remaining = db.rawQuery("SELECT id FROM topics WHERE parent_id=?", arrayOf(id.toString())).use { c ->
            buildList { while (c.moveToNext()) add(c.getLong(0)) }
        }
        remaining.forEach(::deleteTopic)
    }

    fun getDocuments(): List<DocumentRecord> = readableDatabase.rawQuery(
        "SELECT id,title,content,updated_at FROM documents ORDER BY updated_at DESC,id DESC", null
    ).use { c -> c.toList { DocumentRecord(it.getLong(0), it.getString(1), it.getString(2), it.getLong(3)) } }

    fun saveDocument(id: Long?, title: String, content: String): Long {
        val values = ContentValues().apply {
            put("title", title.trim().ifBlank { "Untitled document" }); put("content", content)
            put("updated_at", System.currentTimeMillis())
        }
        return if (id == null) writableDatabase.insertOrThrow("documents", null, values)
        else { writableDatabase.update("documents", values, "id=?", arrayOf(id.toString())); id }
    }

    fun deleteDocument(id: Long) { writableDatabase.delete("documents", "id=?", arrayOf(id.toString())) }

    fun getTasks(): List<TaskRecord> = readableDatabase.rawQuery(
        "SELECT id,title,details,priority,due_date,is_done,created_at FROM tasks ORDER BY is_done,created_at DESC", null
    ).use { c -> c.toList { TaskRecord(it.getLong(0), it.getString(1), it.getString(2), it.getInt(3),
        it.getString(4), it.getInt(5) != 0, it.getLong(6)) } }

    fun saveTask(id: Long?, title: String, details: String, priority: Int, dueDate: String, isDone: Boolean): Long {
        val values = ContentValues().apply {
            put("title", title.trim().ifBlank { "Untitled task" }); put("details", details)
            put("priority", priority.coerceIn(1, 3)); put("due_date", dueDate); put("is_done", if (isDone) 1 else 0)
            if (id == null) put("created_at", System.currentTimeMillis())
        }
        return if (id == null) writableDatabase.insertOrThrow("tasks", null, values)
        else { writableDatabase.update("tasks", values, "id=?", arrayOf(id.toString())); id }
    }

    fun toggleTask(id: Long, done: Boolean) {
        writableDatabase.update("tasks", ContentValues().apply { put("is_done", if (done) 1 else 0) },
            "id=?", arrayOf(id.toString()))
    }

    fun deleteTask(id: Long) { writableDatabase.delete("tasks", "id=?", arrayOf(id.toString())) }

    fun getSheets(): List<SheetRecord> = readableDatabase.rawQuery(
        "SELECT id,title,csv_content,updated_at FROM sheets ORDER BY updated_at DESC,id DESC", null
    ).use { c -> c.toList { SheetRecord(it.getLong(0), it.getString(1), it.getString(2), it.getLong(3)) } }

    fun saveSheet(id: Long?, title: String, csv: String): Long {
        val values = ContentValues().apply {
            put("title", title.trim().ifBlank { "Untitled sheet" }); put("csv_content", csv)
            put("updated_at", System.currentTimeMillis())
        }
        return if (id == null) writableDatabase.insertOrThrow("sheets", null, values)
        else { writableDatabase.update("sheets", values, "id=?", arrayOf(id.toString())); id }
    }

    fun deleteSheet(id: Long) { writableDatabase.delete("sheets", "id=?", arrayOf(id.toString())) }

    fun exportBackup(): String {
        val root = JSONObject().put("format", "mindnest-backup").put("schemaVersion", 1)
            .put("exportedAt", System.currentTimeMillis())
        root.put("maps", JSONArray().apply { getMaps().forEach { put(JSONObject()
            .put("id", it.id).put("title", it.title).put("createdAt", it.createdAt).put("updatedAt", it.updatedAt)) } })
        root.put("topics", JSONArray().apply { getMaps().forEach { map -> getTopics(map.id).forEach { put(JSONObject()
            .put("id", it.id).put("mapId", it.mapId).put("parentId", it.parentId ?: JSONObject.NULL)
            .put("title", it.title).put("note", it.note).put("color", it.color).put("sortOrder", it.sortOrder)) } } })
        root.put("documents", JSONArray().apply { getDocuments().forEach { put(JSONObject()
            .put("id", it.id).put("title", it.title).put("content", it.content).put("updatedAt", it.updatedAt)) } })
        root.put("tasks", JSONArray().apply { getTasks().forEach { put(JSONObject()
            .put("id", it.id).put("title", it.title).put("details", it.details).put("priority", it.priority)
            .put("dueDate", it.dueDate).put("isDone", it.isDone).put("createdAt", it.createdAt)) } })
        root.put("sheets", JSONArray().apply { getSheets().forEach { put(JSONObject()
            .put("id", it.id).put("title", it.title).put("csvContent", it.csvContent).put("updatedAt", it.updatedAt)) } })
        return root.toString(2)
    }

    @Throws(JSONException::class)
    fun importBackup(json: String) {
        val root = JSONObject(json)
        require(root.optString("format") == "mindnest-backup") { "Unsupported backup format" }
        require(root.optInt("schemaVersion", 0) == 1) { "Unsupported backup version" }
        val db = writableDatabase
        db.beginTransaction()
        try {
            listOf("topics", "documents", "tasks", "sheets", "mind_maps").forEach { db.delete(it, null, null) }
            root.optJSONArray("maps").orEmptyArray().forEach { item -> db.insertOrThrow("mind_maps", null, ContentValues().apply {
                put("id", item.getLong("id")); put("title", item.getString("title"))
                put("created_at", item.optLong("createdAt", System.currentTimeMillis()))
                put("updated_at", item.optLong("updatedAt", System.currentTimeMillis()))
            }) }
            orderParentsFirst(root.optJSONArray("topics").orEmptyArray()).forEach { item -> db.insertOrThrow("topics", null, ContentValues().apply {
                put("id", item.getLong("id")); put("map_id", item.getLong("mapId"))
                if (item.isNull("parentId")) putNull("parent_id") else put("parent_id", item.getLong("parentId"))
                put("title", item.getString("title")); put("note", item.optString("note"))
                put("color", item.optString("color", "#E9DDFB")); put("sort_order", item.optInt("sortOrder"))
            }) }
            root.optJSONArray("documents").orEmptyArray().forEach { item -> db.insertOrThrow("documents", null, ContentValues().apply {
                put("id", item.getLong("id")); put("title", item.getString("title")); put("content", item.optString("content"))
                put("updated_at", item.optLong("updatedAt", System.currentTimeMillis()))
            }) }
            root.optJSONArray("tasks").orEmptyArray().forEach { item -> db.insertOrThrow("tasks", null, ContentValues().apply {
                put("id", item.getLong("id")); put("title", item.getString("title")); put("details", item.optString("details"))
                put("priority", item.optInt("priority", 2)); put("due_date", item.optString("dueDate"))
                put("is_done", if (item.optBoolean("isDone")) 1 else 0)
                put("created_at", item.optLong("createdAt", System.currentTimeMillis()))
            }) }
            root.optJSONArray("sheets").orEmptyArray().forEach { item -> db.insertOrThrow("sheets", null, ContentValues().apply {
                put("id", item.getLong("id")); put("title", item.getString("title"))
                put("csv_content", item.optString("csvContent", "Name,Value"))
                put("updated_at", item.optLong("updatedAt", System.currentTimeMillis()))
            }) }
            db.setTransactionSuccessful()
        } finally { db.endTransaction() }
    }

    fun clearAllData() {
        val db = writableDatabase
        db.beginTransaction()
        try {
            listOf("topics", "documents", "tasks", "sheets", "mind_maps").forEach { db.delete(it, null, null) }
            db.setTransactionSuccessful()
        } finally { db.endTransaction() }
    }

    /**
     * Foreign keys are checked immediately, and exported topics are sorted by sort_order, so a child can
     * appear before its parent. Insert parents first. Topics that can never be reached from a root
     * (dangling parent, cycle, duplicate id) are appended last so the foreign-key check rejects the whole backup.
     */
    private fun orderParentsFirst(items: List<JSONObject>): List<JSONObject> {
        val childrenOf = items.groupBy { if (it.isNull("parentId")) null else it.getLong("parentId") }
        val ordered = ArrayList<JSONObject>(items.size)
        val placed = HashSet<JSONObject>()
        val queue = ArrayDeque(childrenOf[null].orEmpty())
        while (queue.isNotEmpty()) {
            val item = queue.removeFirst()
            if (!placed.add(item)) continue
            ordered += item
            queue.addAll(childrenOf[item.getLong("id")].orEmpty())
        }
        items.filterTo(ordered) { it !in placed }
        return ordered
    }

    private fun JSONArray?.orEmptyArray(): List<JSONObject> = if (this == null) emptyList()
        else (0 until length()).map { getJSONObject(it) }

    private inline fun <T> Cursor.toList(mapper: (Cursor) -> T): List<T> {
        val source = this
        return buildList { while (source.moveToNext()) add(mapper(source)) }
    }

    companion object {
        const val DATABASE_NAME = "mindnest-local.db"
        private const val DATABASE_VERSION = 1
    }
}
