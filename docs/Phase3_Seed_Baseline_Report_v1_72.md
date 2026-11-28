# Phase 3 — v1 baseline and seed recheck

Date: 28 November 2026

## Input package

`QuestionBank_EditorLog_SaveFix_Full.zip` (the supplied 3.3 MB ZIP). ZIP integrity was checked before modification and passed. The owner reports the CI report and Instrumented Test report for this input package are successful; those report files were not included in the supplied inputs, so the result is recorded as owner-confirmed rather than independently re-read here.

## Full relevant files reviewed

- `PROJECT_PLAN_v1_71_COMPILEFIX_CI.txt` (Phase 3 and section 80.4 / current phase ledger)
- `app/src/main/java/com/questionbank/app/data/local/QuestionBankDatabase.kt`
- `app/src/main/java/com/questionbank/app/data/local/SeedData.kt`
- `app/src/main/java/com/questionbank/app/data/local/CanonicalDatabaseObjects.kt`
- `app/src/main/java/com/questionbank/app/data/local/entity/SchemaMigrationsEntity.kt`
- `app/src/main/java/com/questionbank/app/data/local/entity/AppMetadataEntity.kt`
- `app/src/main/java/com/questionbank/app/data/local/entity/BoardCatalogEntity.kt`
- `app/src/main/java/com/questionbank/app/data/local/dao/SharedDataDao.kt`
- `app/src/main/java/com/questionbank/app/data/repository/TypeCqRepositoryImpl.kt`
- `app/src/main/java/com/questionbank/app/data/repository/TypeCqQuestionRepositoryImpl.kt`
- `app/src/test/java/com/questionbank/app/CanonicalSqlContractTest.kt`
- `app/src/test/java/com/questionbank/app/RoomSchemaParityTest.kt`
- `app/src/test/java/com/questionbank/app/BoardRulesTest.kt`
- `app/src/androidTest/java/com/questionbank/app/RoomRuntimeTest.kt`
- `app/src/androidTest/java/com/questionbank/app/QuestionBoardTest.kt`
- `database/QuestionBank_SQLite_Schema_v1_1.sql`
- `app/schemas/com.questionbank.app.data.local.QuestionBankDatabase/1.json`
- `docs/Database_Migration_Plan_v1_70.md`
- `docs/Room_Schema_Parity_Report_v1_70.md`
- `docs/Canonical_Database_Inventory_v1_70.md`
- `docs/Backup_Restore_Design_v1_70.md`
- `docs/Architecture_Decision_Records.md` (ADR-004 and backup/restore decisions)

## Findings

1. Room remains database version `1`, with 35 entities and committed identity hash `786b471dfa14c9ae4739bb81479bab25`.
2. The canonical SQL and Room schema are the current v1 baseline. The supplied source does not include an alternate pre-v1 Room schema or a real database file at a different schema version.
3. `board_catalog` already exists and built-in boards are currently inserted with `INSERT OR IGNORE` on create/open. Historical plan section 50.1 explicitly records that adding the 11 built-in boards did not require a schema migration because the table already existed.
4. `app_metadata` is already a Room entity/table, so a board seed revision marker can be stored without a new column or table.
5. `schema_migrations` exists as an entity/table, but there is no production `Migration` registry/object or Room migration test in this supplied package.
6. `created_at` / `updated_at` are already specified as UTC Unix epoch milliseconds in ADR-004.
7. The generic board rename/archive methods update display name/archive state and do not mutate the stable board code; FK `ON DELETE RESTRICT` remains the physical-deletion guard.

## Source changes

- `SeedData.kt`: added built-in board seed revision `1`, marker key `seed.board_catalog.version`, and an UPSERT statement that only advances the marker. Existing seed INSERTs remain `INSERT OR IGNORE`.
- `QuestionBankDatabase.kt`: writes the board-seed revision marker only after the board seed statements have executed.
- Added a populated-v1 fixture and JVM regression tests for baseline data retention, seed replay, FTS, FK integrity, and seed marker monotonicity.
- No Room Entity, DAO schema, table, column, SQL DDL, Room version, schema JSON, identity hash, backup format, application versionCode/versionName or dependency was changed.

## Verification performed in this work session

- Original input ZIP: `unzip -t` passed.
- Populated fixture SQL: executed against Python SQLite using the canonical SQL schema; one Type_CQ question, one Chapter_CQ question, two paper items, both FTS rows and zero FK violations were observed.
- The Android Gradle/JVM test task for the modified source has not yet been run in this work session. The owner's successful CI/Instrumented reports refer to the supplied baseline ZIP, not this newly modified ZIP.

## Decision

Phase 3 remains **PARTIAL**. Current-v1 seed compatibility is advanced, but no actual schema transition exists in the supplied source to justify a production Migration object. A real migration chain and interrupted-migration recovery tests remain open until the exact old schema and approved target schema are established.
