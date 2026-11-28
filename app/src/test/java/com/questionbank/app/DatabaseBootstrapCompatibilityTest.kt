package com.questionbank.app

import com.questionbank.app.data.local.CanonicalDatabaseObjects
import com.questionbank.app.data.local.SeedData
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.sql.Connection
import java.sql.DriverManager

/**
 * Exercises the current Room-v1 bootstrap against a realistically populated v1 database.
 * This is deliberately not presented as a 1-to-2 migration test: the canonical schema has not changed,
 * so an artificial Room migration would be unsafe and would misrepresent the supported upgrade paths.
 */
class DatabaseBootstrapCompatibilityTest {

    @Test
    fun populatedV1DatabaseRetainsUserDataAndBoardCustomizationsOnOpen() {
        DriverManager.getConnection("jdbc:sqlite::memory:").use { connection ->
            createRoomV1Schema(connection)
            applyLegacyV1BootstrapWithoutVersionMarker(connection)
            connection.createStatement().use { it.execute("PRAGMA user_version = 1") }
            splitSql(resourceText("migrations/v1_populated.sql")).forEach { execute(connection, it) }

            // These fields are editable for existing catalog rows. Seed replay must never reset them.
            connection.createStatement().use { statement ->
                statement.executeUpdate(
                    "UPDATE board_catalog SET display_name = 'আমার ঢাকা নাম', is_archived = 1, updated_at = 1700000000600 WHERE code = 'DHA'"
                )
            }

            applyCurrentOpenBootstrap(connection, appliedAt = 1_700_000_000_700L)
            applyCurrentOpenBootstrap(connection, appliedAt = 1_700_000_000_800L)

            assertEquals(1L, scalarLong(connection, "PRAGMA user_version"))
            assertEquals(12L, scalarLong(connection, "SELECT COUNT(*) FROM board_catalog"))
            assertEquals(1L, scalarLong(connection, "SELECT COUNT(*) FROM type_cq_questions WHERE question_id = 't_question_1'"))
            assertEquals(1L, scalarLong(connection, "SELECT COUNT(*) FROM chapter_cq_questions WHERE question_id = 'c_question_1'"))
            assertEquals(1L, scalarLong(connection, "SELECT COUNT(*) FROM type_cq_question_category_links WHERE question_id = 't_question_1'"))
            assertEquals(1L, scalarLong(connection, "SELECT COUNT(*) FROM chapter_cq_question_category_links WHERE question_id = 'c_question_1'"))
            assertEquals(1L, scalarLong(connection, "SELECT COUNT(*) FROM type_cq_solution_parts WHERE part_id = 't_solution_1'"))
            assertEquals(1L, scalarLong(connection, "SELECT COUNT(*) FROM chapter_cq_solution_parts WHERE part_id = 'c_solution_1'"))
            assertEquals(2L, scalarLong(connection, "SELECT COUNT(*) FROM paper_question_items WHERE paper_id = 'paper_1'"))
            assertEquals(1L, scalarLong(connection, "SELECT COUNT(*) FROM paper_item_overrides WHERE item_id = 'paper_item_type_1'"))
            assertEquals(1L, scalarLong(connection, "SELECT COUNT(*) FROM operation_journal WHERE operation_id = 'op_fixture_1'"))
            assertEquals(1L, scalarLong(connection, "SELECT COUNT(*) FROM type_cq_stimulus_images WHERE image_id = 't_image_1'"))
            assertEquals(1L, scalarLong(connection, "SELECT COUNT(*) FROM chapter_cq_stimulus_images WHERE image_id = 'c_image_1'"))
            assertEquals(1L, scalarLong(connection, "SELECT COUNT(*) FROM paper_item_images WHERE paper_image_id = 'paper_image_1'"))
            assertEquals(1L, scalarLong(connection, "SELECT COUNT(*) FROM type_cq_question_fts WHERE type_cq_question_fts MATCH 'প্রতিফলন'"))
            assertEquals(1L, scalarLong(connection, "SELECT COUNT(*) FROM chapter_cq_question_fts WHERE chapter_cq_question_fts MATCH 'ইলেকট্রন'"))

            assertEquals("আমার ঢাকা নাম", scalarText(connection, "SELECT display_name FROM board_catalog WHERE code = 'DHA'"))
            assertEquals(1L, scalarLong(connection, "SELECT is_archived FROM board_catalog WHERE code = 'DHA'"))
            assertEquals("আমার বোর্ড", scalarText(connection, "SELECT display_name FROM board_catalog WHERE code = 'MY_BOARD'"))
            assertEquals(1L, scalarLong(connection, "SELECT is_archived FROM board_catalog WHERE code = 'MY_BOARD'"))
            assertEquals(1L, scalarLong(connection, "SELECT COUNT(*) FROM type_cq_question_boards WHERE board_code = 'MY_BOARD'"))
            assertEquals(1L, scalarLong(connection, "SELECT COUNT(*) FROM chapter_cq_question_boards WHERE board_code = 'DHA'"))

            assertEquals("1", scalarText(connection, "SELECT value_json FROM app_metadata WHERE `key` = 'seed.board_catalog.version'"))
            assertEquals(1_700_000_000_700L, scalarLong(connection, "SELECT updated_at FROM app_metadata WHERE `key` = 'seed.board_catalog.version'"))
            assertEquals(
                35L,
                scalarLong(
                    connection,
                    "SELECT COUNT(*) FROM sqlite_master WHERE type = 'table' AND name NOT LIKE 'sqlite_%' " +
                        "AND name NOT LIKE '%_fts_%' AND name NOT IN ('type_cq_question_fts', 'chapter_cq_question_fts')",
                ),
            )
            assertFalse("foreign_key_check must remain empty", hasRow(connection, "PRAGMA foreign_key_check"))
        }
    }

    @Test
    fun boardSeedVersionMarkerIsIdempotentAndNeverMovesBackwards() {
        DriverManager.getConnection("jdbc:sqlite::memory:").use { connection ->
            connection.createStatement().use {
                it.execute("CREATE TABLE app_metadata (`key` TEXT PRIMARY KEY NOT NULL, value_json TEXT NOT NULL, updated_at INTEGER NOT NULL)")
            }

            execute(connection, SeedData.boardCatalogVersionStatement(appliedAt = 100L, version = 1))
            execute(connection, SeedData.boardCatalogVersionStatement(appliedAt = 200L, version = 1))
            assertEquals("1", scalarText(connection, "SELECT value_json FROM app_metadata WHERE `key` = 'seed.board_catalog.version'"))
            assertEquals(100L, scalarLong(connection, "SELECT updated_at FROM app_metadata WHERE `key` = 'seed.board_catalog.version'"))

            execute(connection, SeedData.boardCatalogVersionStatement(appliedAt = 300L, version = 2))
            execute(connection, SeedData.boardCatalogVersionStatement(appliedAt = 400L, version = 1))
            assertEquals("2", scalarText(connection, "SELECT value_json FROM app_metadata WHERE `key` = 'seed.board_catalog.version'"))
            assertEquals(300L, scalarLong(connection, "SELECT updated_at FROM app_metadata WHERE `key` = 'seed.board_catalog.version'"))
        }
    }

    private fun createRoomV1Schema(connection: Connection) {
        connection.createStatement().use { it.execute("PRAGMA foreign_keys = ON") }
        val canonicalSql = resourceText("QuestionBank_SQLite_Schema_v1_1.sql")
        splitSql(canonicalSql)
            .filterNot { statement ->
                statement.startsWith("CREATE VIRTUAL TABLE", ignoreCase = true) ||
                    statement.startsWith("CREATE TRIGGER", ignoreCase = true) ||
                    statement.startsWith("INSERT OR IGNORE INTO paper_categories", ignoreCase = true)
            }
            .forEach { execute(connection, it) }
    }

    /** Mirrors the v1 startup callback before seed-version tracking was added to the current package. */
    private fun applyLegacyV1BootstrapWithoutVersionMarker(connection: Connection) {
        CanonicalDatabaseObjects.statements.forEach { execute(connection, it) }
        SeedData.statements.forEach { execute(connection, it) }
        SeedData.boardStatements.forEach { execute(connection, it) }
    }

    /** Mirrors QuestionBankDatabase.installCanonicalObjects() in the current package. */
    private fun applyCurrentOpenBootstrap(connection: Connection, appliedAt: Long) {
        CanonicalDatabaseObjects.statements.forEach { execute(connection, it) }
        SeedData.statements.forEach { execute(connection, it) }
        SeedData.boardStatements.forEach { execute(connection, it) }
        execute(connection, SeedData.boardCatalogVersionStatement(appliedAt))
    }

    private fun resourceText(path: String): String =
        javaClass.classLoader!!.getResource(path)?.readText() ?: error("Missing test resource: $path")

    private fun execute(connection: Connection, sql: String) {
        connection.createStatement().use { it.execute(sql) }
    }

    private fun scalarLong(connection: Connection, sql: String): Long =
        connection.createStatement().use { statement ->
            statement.executeQuery(sql).use { result ->
                check(result.next()) { "No row returned: $sql" }
                result.getLong(1)
            }
        }

    private fun scalarText(connection: Connection, sql: String): String =
        connection.createStatement().use { statement ->
            statement.executeQuery(sql).use { result ->
                check(result.next()) { "No row returned: $sql" }
                result.getString(1)
            }
        }

    private fun hasRow(connection: Connection, sql: String): Boolean =
        connection.createStatement().use { statement ->
            statement.executeQuery(sql).use { result -> result.next() }
        }

    private fun splitSql(source: String): List<String> {
        val result = mutableListOf<String>()
        val buffer = StringBuilder()
        var inTrigger = false
        for (line in source.lines()) {
            val trimmed = line.trim()
            if (trimmed.isEmpty() || trimmed.startsWith("--")) continue
            if (buffer.isEmpty() && trimmed.startsWith("CREATE TRIGGER", ignoreCase = true)) inTrigger = true
            buffer.append(line).append('\n')
            if (inTrigger) {
                if (Regex("\\bEND\\s*;\\s*$", RegexOption.IGNORE_CASE).containsMatchIn(trimmed)) {
                    result += buffer.toString().trim().removeSuffix(";")
                    buffer.clear()
                    inTrigger = false
                }
            } else if (trimmed.endsWith(";")) {
                result += buffer.toString().trim().removeSuffix(";")
                buffer.clear()
            }
        }
        if (buffer.isNotBlank()) error("Unterminated SQL statement: $buffer")
        return result
    }
}
