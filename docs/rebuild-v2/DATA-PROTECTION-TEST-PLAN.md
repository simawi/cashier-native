# CASHIER v2.0 — Data Protection & Migration Test Plan

Status: **planned; not yet executed**  
Target branch: `rebuild/v2`  
Baseline: Room schema version 8; backup format version 3.

## Purpose

Protect existing shop records before any schema redesign or in-place upgrade. This plan is a gate: no production schema migration, destructive import, or release candidate may proceed until the applicable checks pass.

## Verified implementation facts

- Room database: `cashier.db`, schema version 8, 26 entities, `exportSchema = false`.
- Database builder registers migrations 1→2 through 7→8 and does not register destructive fallback.
- Migration 1→2 converts monetary values from Double major units to Long minor units using SQLite `ROUND(value * 100)`.
- Migration 2→3 replaces legacy PIN user rows with Firebase UID-based account mappings. Shop tables are documented as untouched, but local PIN identities do not migrate and users must re-authenticate.
- Migration 7→8 is a no-op schema migration for Room default-value identity annotations. The source explicitly warns that fresh-created pre-v8 databases may fail Room post-migration schema validation because SQL defaults differ.
- Backup format is `cashier-by-mz-backup`, version 3. Parser supports v1/v2 and strict `parseOrThrow`; user account mappings are intentionally excluded.
- Existing JVM backup validator tests cover well-formed data, duplicate/non-positive IDs, negative money, broken variant references, and missing base currency.

## Mandatory test matrix

| ID | Scenario | Required assertions | Gate |
|---|---|---|---|
| DB-01 | Fresh install at schema v8 | Room opens; all 26 entities validate; currency seed appears once | Blocker |
| DB-02 | Upgrade each supported historical schema (v1…v7) | Migration completes; row counts and primary keys preserved | Blocker |
| DB-03 | Fresh-created v7 database → v8 | Room validates defaults; no missing/extra columns or indexes | Blocker |
| DB-04 | v1→v2 monetary conversion | Products, sales, items, expenses, payments match expected minor units, including fractional and negative edge fixtures where allowed | Blocker |
| DB-05 | v2→v3 identity transition | Shop data unchanged; old PIN rows handled as documented; Firebase re-auth path verified | Blocker |
| DB-06 | Backup v3 export → parse → restore → export | Every supported table and field round-trips; IDs and relationships preserved | Blocker |
| DB-07 | Legacy backup v1 and v2 restore | Defaults for newer fields are correct; no silently dropped supported records | Blocker |
| DB-08 | Malformed/truncated backup | Parse fails before any live data deletion or mutation | Blocker |
| DB-09 | Interrupted restore / disk-full simulation | Transaction rollback leaves original database intact | Blocker |
| DB-10 | Duplicate IDs and broken foreign references | Validator rejects invalid payload before restore | Blocker |
| DB-11 | Money boundary cases | Long overflow, rounding, zero, currency precision and totals remain deterministic | Blocker |
| DB-12 | Offline queue retained across upgrade | Pending outbox rows survive; no duplicate push on retry | Blocker |

## Required fixtures

Create synthetic, non-production fixtures for:
1. A fresh database created by every historical schema version supported for upgrade.
2. A v1 database with non-round monetary values (for example 1.005 and 12.345 where schema permits) and linked sale items.
3. A fresh-created v7 database and a v1→v7 migrated database, to expose the documented default-value divergence.
4. A populated v8 database containing every entity type, null optional references, Unicode Arabic text, and pending sync rows.
5. Backup files for formats v1, v2, v3 plus malformed and oversized payloads.

Never use a customer's live database as a test fixture. Use anonymized synthetic data or a separately authorized copy.

## Test implementation sequence

1. Enable Room schema export and commit the generated v8 schema snapshot without changing the database version or migration logic.
2. Add the Room testing dependency and migration-test harness.
3. Add historical schema fixtures and migration tests for every supported path.
4. Add backup round-trip integration tests using a temporary database.
5. Add restore atomicity tests: validate first, then restore in a transaction or into a staged database, and swap only after full validation.
6. Record test command, environment, fixture version, and results in this document.

## Current blockers and release guardrails

- **DB-03 is an explicit known risk** from the migration source; do not ship the no-op 7→8 migration until fresh-created v7 fixtures pass Room validation.
- **DB-04 is financially sensitive**; verify exact expected values, not only successful migration.
- **DB-05 requires a clear account recovery/re-authentication path** because PIN credentials are not migrated.
- Backup excludes Firebase user mappings; restoration must not imply that employee/manager access accounts are restored.
- Do not add `fallbackToDestructiveMigration`, delete `cashier.db`, or overwrite the live database during validation.
- Release signing must use an owner-controlled production keystore; the current release build uses the debug signing config and is not Play Store-ready.

## Exit criteria

All blocker tests pass on CI and at least one Android emulator/device test run; backup restore is demonstrated on a staged copy; no unexplained row-count, amount, relationship, or schema differences remain; and the owner approves the migration/release plan.
