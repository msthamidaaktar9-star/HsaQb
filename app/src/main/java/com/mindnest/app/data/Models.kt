package com.mindnest.app.data

data class MindMapRecord(
    val id: Long,
    val title: String,
    val createdAt: Long,
    val updatedAt: Long
)

data class TopicRecord(
    val id: Long,
    val mapId: Long,
    val parentId: Long?,
    val title: String,
    val note: String,
    val color: String,
    val sortOrder: Int
)

data class DocumentRecord(
    val id: Long,
    val title: String,
    val content: String,
    val updatedAt: Long
)

data class TaskRecord(
    val id: Long,
    val title: String,
    val details: String,
    val priority: Int,
    val dueDate: String,
    val isDone: Boolean,
    val createdAt: Long
)

data class SheetRecord(
    val id: Long,
    val title: String,
    val csvContent: String,
    val updatedAt: Long
)

data class TopicRow(val topic: TopicRecord, val depth: Int)
