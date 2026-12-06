package com.mindnest.app

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.mindnest.app.data.MindNestDatabase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class LocalDataFeatureTest {
    @Test fun databaseStoresAndRestoresAllOfflineFeatureTypes() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "feature-test-${System.nanoTime()}.db"
        val db = MindNestDatabase(context, dbName)
        try {
            val mapId = db.createMap("Feature test map")
            val rootId = db.getTopics(mapId).first().id
            db.addTopic(mapId, rootId, "Child topic", "local note")
            db.saveDocument(null, "Offline document", "private text")
            db.saveTask(null, "Test reminder", "local only", 1, "2026-12-10", false)
            db.saveSheet(null, "Offline sheet", "Key,Value\nA,1")

            assertEquals(1, db.getMaps().size)
            assertEquals(2, db.getTopics(mapId).size)
            assertEquals(1, db.getDocuments().size)
            assertEquals(1, db.getTasks().size)
            assertEquals(1, db.getSheets().size)

            val backup = db.exportBackup()
            db.clearAllData()
            db.importBackup(backup)

            assertEquals("Feature test map", db.getMaps().single().title)
            assertEquals("Offline document", db.getDocuments().single().title)
            assertEquals("Test reminder", db.getTasks().single().title)
            assertEquals("Key,Value\nA,1", db.getSheets().single().csvContent)
            assertTrue(db.getTopics(mapId).any { it.title == "Child topic" })
        } finally {
            db.close()
            context.deleteDatabase(dbName)
        }
    }

    @Test fun failedImportTransactionRollsBackAndKeepsExistingWorkspace() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "backup-rollback-${System.nanoTime()}.db"
        val db = MindNestDatabase(context, dbName)
        try {
            db.createMap("Keep after rollback")
            val invalid = """{"format":"mindnest-backup","schemaVersion":1,"maps":[],"topics":[{"id":5,"mapId":999,"parentId":null,"title":"orphan","note":"","color":"#ffffff","sortOrder":0}]}"""
            var rejected = false
            try { db.importBackup(invalid) } catch (error: Exception) { rejected = true }
            assertTrue("The invalid foreign-key backup should be rejected", rejected)
            assertEquals("Keep after rollback", db.getMaps().single().title)
        } finally {
            db.close()
            context.deleteDatabase(dbName)
        }
    }

    @Test fun recordsCanBeEditedCompletedAndDeletedLocally() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "feature-edit-${System.nanoTime()}.db"
        val db = MindNestDatabase(context, dbName)
        try {
            val mapId = db.createMap("Before edit")
            db.renameMap(mapId, "After edit")
            val root = db.getTopics(mapId).single()
            db.updateTopic(root.copy(title = "Renamed root", note = "edited note"))
            assertEquals("After edit", db.getMaps().single().title)
            assertEquals("Renamed root", db.getTopics(mapId).single().title)

            val docId = db.saveDocument(null, "Draft", "v1")
            db.saveDocument(docId, "Final document", "v2")
            assertEquals("v2", db.getDocuments().single().content)

            val taskId = db.saveTask(null, "Finish test", "", 3, "", false)
            db.toggleTask(taskId, true)
            assertTrue(db.getTasks().single().isDone)
            db.deleteTask(taskId)
            assertTrue(db.getTasks().isEmpty())

            val sheetId = db.saveSheet(null, "Table", "A,B\n1,2")
            db.saveSheet(sheetId, "Updated table", "A,B\n3,4")
            assertEquals("Updated table", db.getSheets().single().title)
            db.deleteMap(mapId)
            assertTrue(db.getMaps().isEmpty())
            assertTrue(db.getTopics(mapId).isEmpty())
        } finally {
            db.close()
            context.deleteDatabase(dbName)
        }
    }

    @Test fun malformedBackupDoesNotDestroyExistingWorkspace() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "backup-safety-${System.nanoTime()}.db"
        val db = MindNestDatabase(context, dbName)
        try {
            db.createMap("Keep me")
            try {
                db.importBackup("{\"format\":\"not-mindnest\"}")
            } catch (error: IllegalArgumentException) {
                // Expected validation failure before the import transaction starts.
            }
            assertEquals("Keep me", db.getMaps().single().title)
        } finally {
            db.close()
            context.deleteDatabase(dbName)
        }
    }
}
