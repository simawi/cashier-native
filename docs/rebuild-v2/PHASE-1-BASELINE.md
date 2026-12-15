# CASHIER v2 — Phase 1 Baseline Audit

**Branch:** `rebuild/v2`  
**Audit date:** 2026-12-15  
**Baseline:** Existing v1.15.3 codebase (versionCode 72)  
**Scope:** Read-only baseline review. No production Kotlin, schema, or user-data files changed.

## 1. Repository and build baseline

- Android native application using Kotlin, Jetpack Compose, Material 3, Room/SQLite, Firebase Authentication, and Cloud Firestore.
- Application ID: `com.moaz.cashier`; minSdk 24; compileSdk/targetSdk 34; Java/Kotlin target 17.
- App module reports `versionName = 1.15.3` and `versionCode = 72`.
- README's leading release notes identify v1.12.4, so release documentation is behind the Gradle version.
- Release build currently signs with the debug signing configuration. This is acceptable only for local/test APK distribution and is not a Google Play release configuration.
- GitHub Actions workflow `.github/workflows/android.yml` is configured for pushes to `main` and manual dispatch. Pushes to `rebuild/v2` do not automatically trigger it as currently written.

## 2. Local database and data preservation

- Room database file: `cashier.db`.
- Current Room schema version: 8; 26 entities are registered.
- Explicit migrations exist from versions 1 through 8; no destructive migration fallback is configured in the database builder.
- `exportSchema = false`; schema snapshots are not currently exported. This reduces the ability to review and regression-test schema evolution.
- The migration source itself documents a specific unresolved validation risk in migration 7→8: fresh-created v7 databases may not have the SQL defaults that Room expects after the entity annotations changed. This requires instrumented upgrade tests using real v7 database fixtures before any migration is shipped.
- Migration history v1→v2 changes money from Double major units to Long minor units. This is financially sensitive and requires exact-value reconciliation tests.
- Migration v2→v3 drops legacy PIN user rows and remaps Firebase identities; shop data is described as retained, but this transition must be included in migration/restore acceptance tests.

## 3. Offline sync

- Repository writes local changes and outbox entries in the same Room transaction, which is a sound offline-first foundation.
- Sync engine uses Firestore, batched pushes, retry/quarantine handling, and server reads for pull.
- The sync source documents two known consistency limitations: deletes from other devices are not propagated completely, and local numeric IDs can collide across devices. These must be addressed before multi-device commercial rollout.
- Pull uses last-write-wins behavior; conflict policy and per-entity ownership need to become explicit in v2.
- Employee/manager access and Firestore rules need deployment-level verification; a rules document in the repository is not proof that those rules are deployed in the live Firebase project.

## 4. Accounting and multi-company readiness

- Existing app includes sales, purchases, expenses, payments, returns, suppliers, shifts, stocktake, and reporting-related entities.
- The current architecture is a single Android application module with a large UI/ViewModel/repository footprint. It is not yet a clean multi-module Clean Architecture structure.
- The current accounting implementation must be audited separately before migration. V2 target is a normalized double-entry journal (journal entries + journal lines), immutable posting/audit trail, period controls, and source-document linkage.
- Multi-company support is a V2 requirement: company/store scope must be designed into ownership, authorization, local queries, sync paths, and unique identifiers before new accounting data is introduced. Do not retrofit this by merely adding a company selector to the UI.

## 5. Security and release readiness

- The release build uses the debug key and has minification disabled. A production signing/keystore process and release hardening are still required.
- Firebase configuration is present in the repository. Treat it as client configuration, not as proof of security; validate Firebase Auth providers, Firestore rules, App Check strategy, and authorization boundaries in the live project.
- No credentials, private keystore, or service-account secrets should be committed to Git.
- The existing test source tree contains unit tests for account access, backup validation, calculator, money, sales calculation, expiry/loyalty/membership, JSON utilities, and voice commands. Test execution status was not established in this audit.

## 6. Phase 1 exit criteria

Do not begin destructive data changes or broad refactors until these are completed:

1. Capture and preserve a known-good v1.15.3 release artifact and its commit SHA.
2. Export representative Room database fixtures for supported schema versions, with anonymized data and verified restore.
3. Add Room schema export and migration tests, including fresh-install and upgrade paths through v8.
4. Verify backup/import round trips with record counts, balances, and attachment/logo checks.
5. Run the existing unit test suite and establish a reproducible CI build on `rebuild/v2`.
6. Inspect live Firebase rules/auth configuration and record the deployed configuration without exposing secrets.
7. Approve the v2 data ownership and multi-company model before changing persisted entities.

## 7. Guardrails

- Work only on `rebuild/v2`; keep `main` untouched.
- Preserve existing customer, product, sale, purchase, payment, expense, and settings data.
- No destructive Room migration, bulk rewrite, or live Firebase schema change without a tested backup and restore path.
- Keep legacy data readable until reconciliation and acceptance checks pass.
- Treat this audit as a source-code review, not as proof that the app has been built, installed, or tested on a device.


## 8. Execution update — 2026-12-15

- Added `.github/workflows/cashier-v2-validation.yml` on `rebuild/v2`. It runs unit tests and assembles a debug APK on branch pushes, pull requests, and manual dispatch; it uploads the debug APK as a 14-day artifact after a successful build.
- The repository root does not contain Gradle wrapper scripts (`gradlew` / `gradlew.bat`). The workflow was corrected to install/use Gradle 8.7 directly rather than invoking a missing wrapper script.
- The first workflow run was cancelled after that correction. A second run was queued for the corrected workflow at the time of this update; no test or build result is claimed yet.
- Located the backup implementation at `app/src/main/java/com/moaz/cashier/util/BackupManager.kt`. It exports backup format v3 and documents legacy v1/v2 parsing compatibility. This is source-level evidence only; export/import round-trip and database restore have not yet been executed.
- The v7→v8 migration remains an explicit release blocker until both fresh-created v7 and migrated v7 database fixtures pass Room validation. No database schema or production data files were modified in this update.
