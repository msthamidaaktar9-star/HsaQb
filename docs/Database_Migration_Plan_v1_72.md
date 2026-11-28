# Database Migration Plan — v1.72 / Phase 3 recheck

Date: 28 November 2026

## 1. Current database baseline

- Physical database: `QuestionBank.db`.
- Room database version: `1` (`QuestionBankDatabase.version`).
- Committed Room schema: `app/schemas/com.questionbank.app.data.local.QuestionBankDatabase/1.json`.
- Committed identity hash: `786b471dfa14c9ae4739bb81479bab25`.
- Room entities: 35 ordinary application tables.
- Canonical SQL: `database/QuestionBank_SQLite_Schema_v1_1.sql`.
- The `v1_1` portion of the canonical SQL filename is a canonical schema-document label; it is not Room database version `1.1`. Room uses integer version `1`.
- The supplied source history contains no different pre-v1 Room schema export or exact older database fixture. Earlier plan decisions explicitly kept Room version 1 while the project was pre-release and treated the board catalog addition as seed-only because `board_catalog` already existed.

## 2. Migration decision for this package

**No structural database migration is required for this source delta.** No Entity, table, column, index, foreign key, CHECK rule, canonical trigger, FTS definition or Room database version is changed. Therefore:

- Keep Room version at `1`.
- Do not create a no-op `Migration(1, 2)` or bump the version without a schema delta.
- Do not change the exported schema JSON or canonical SQL merely to make a migration artifact exist.
- Preserve the no-destructive-fallback rule.

A real migration chain must be added when an approved schema change exists or when an exact supported older schema is supplied. The next schema revision must increment Room version to `2`, export `2.json`, and provide explicit `Migration(1, 2)` logic. If later versions are supported, every supported source-to-target path must be covered or safely composed. The old schema fixture must be based on an actual committed historical Room export / database, not an invented approximation.

## 3. Board catalog seed versioning

- Built-in board seed version is independent of Android `versionCode`, `versionName` and Room schema version.
- Current seed revision: `1`.
- Marker: `app_metadata.key = 'seed.board_catalog.version'`; `value_json` stores a JSON integer.
- Seed statements remain idempotent `INSERT OR IGNORE` and execute before the marker is advanced.
- Existing `board_id`, `code`, display name and archive status are not overwritten by seed replay. The seed marker only advances; an older app must not downgrade it.
- When a future release adds built-in boards, add the new stable codes to `SeedData`, increment `BOARD_CATALOG_SEED_VERSION`, and keep all existing inserts re-entrant. Never reuse or change an existing built-in code.
- Type_CQ question-type seeds remain their existing fixed-id / fixed-code `INSERT OR IGNORE` set.

## 4. Board rename / archive policy recorded from current behavior

- `board_id` and `code` are identifiers. Application rename operations update `display_name`, not `code`.
- A custom board can be renamed by changing its display name; the code remains stable and cannot be reused as a different identity.
- Archive is a soft state. Archived boards are excluded from the question editor picker, but existing board-year links remain valid and readable.
- Re-activating a board clears the archive flag; it does not create a new board identity.
- The `ON DELETE RESTRICT` foreign keys prevent physical deletion while any Type_CQ or Chapter_CQ stimulus/question link refers to the board. Preserve that restriction.
- The current shared rename/archive DAO accepts a board ID without restricting `board_kind`; the existing UI therefore applies those operations to catalog rows generally. Seed replay deliberately preserves user changes for built-in as well as custom rows. This package does not silently change that established behavior.

## 5. Timestamp and timezone convention

ADR-004 is reaffirmed: all persisted `created_at`, `updated_at`, `assigned_at`, `linked_at` and seed-applied timestamps are Unix epoch milliseconds representing an absolute UTC instant. No local-time string or seconds-based value is stored. Convert to the user's local timezone only for display. Deterministic static seed-row timestamps remain fixed epoch-millisecond values.

## 6. Compatibility fixture and test boundary

Added `app/src/test/resources/migrations/v1_populated.sql`, a representative populated-v1 data fixture covering:

- Type_CQ and Chapter_CQ hierarchy, stimuli, questions and FTS-backed text;
- both scopes' board/year links and category links;
- image metadata and stimulus/solution image references;
- paper, section, source-question snapshots, overrides and paper-image links;
- operation journal state.

Added `DatabaseBootstrapCompatibilityTest` to replay the actual current canonical-object and seed installer against a populated v1 schema. It checks user-version stability, data/link retention, FTS contents, foreign-key integrity, customizations to seeded boards, and monotonic/idempotent seed-version metadata.

**This is a populated-v1 bootstrap/seed compatibility test, not a Room schema migration test.** It does not prove a 1-to-2 migration or interrupted Room migration recovery. No true older schema was present to build that test safely.

## 7. Phase 3 status

Status: **PARTIAL — current-v1 baseline decision and seed-versioning source implemented; real schema migration chain deferred**.

Completed in this update:
- database-version policy and current-v1/no-schema-delta decision documented;
- built-in board seed revision tracking implemented without a Room schema change;
- custom-board identity/archive rules and UTC epoch-millisecond convention documented;
- populated-v1 compatibility fixture and JVM regression tests added.

Still open:
- an exact supported historical schema/database for a real upgrade path;
- production `Migration` objects for each real schema transition;
- Room `MigrationTestHelper` / on-device upgrade coverage with real old-schema fixtures;
- injected interrupted-migration and retry/recovery tests;
- post-migration row-count, FK, CHECK, trigger and FTS integrity report for an actual migration.

Do not mark Phase 3 DONE until those applicable tests pass on a real schema transition. For this package, adding a fabricated migration would increase risk without migrating any real user schema.
