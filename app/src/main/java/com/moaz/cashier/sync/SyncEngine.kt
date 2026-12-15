package com.moaz.cashier.sync

import com.moaz.cashier.ui.tr
import com.moaz.cashier.ui.trf

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Source
import com.moaz.cashier.data.AppDatabase
import com.moaz.cashier.data.CurrencyRate
import com.moaz.cashier.data.Customer
import com.moaz.cashier.data.Expense
import com.moaz.cashier.data.Payment
import com.moaz.cashier.data.Product
import com.moaz.cashier.data.ProductAddon
import com.moaz.cashier.data.ProductVariant
import com.moaz.cashier.data.PromoCode
import com.moaz.cashier.data.Purchase
import com.moaz.cashier.data.PurchaseItem
import com.moaz.cashier.data.Sale
import com.moaz.cashier.data.SaleItem
import com.moaz.cashier.data.Setting
import com.moaz.cashier.data.Supplier
import com.moaz.cashier.data.SupplierPayment
import com.moaz.cashier.data.SettingKeys
import com.moaz.cashier.data.Stocktake
import com.moaz.cashier.data.StocktakeItem
import com.moaz.cashier.data.SyncOps
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull

/** Outcome of one sync attempt, shown to the manager in Settings. */
sealed class SyncResult {
    /** No signed-in owner account — sync cannot run. */
    object NotSignedIn : SyncResult()

    data class Success(
        val pushed: Int,
        val pulled: Int,
        /** Outbox rows quarantined after repeated failures (see SyncEngine). */
        val quarantined: Int = 0
    ) : SyncResult()

    /** Some rows synced, then a failure stopped the run. Queue keeps the rest. */
    data class Partial(
        val pushed: Int,
        val pulled: Int,
        val error: String,
        val quarantined: Int = 0
    ) : SyncResult()

    data class Failed(val error: String) : SyncResult()
}

/**
 * Offline-first cloud sync engine backed by Cloud Firestore (v1.5.0).
 *
 * Local changes are recorded in the sync_queue outbox by the repository, in
 * the same transaction as the change. This engine is the only place that
 * talks to the network:
 *  - PUSH: writes pending outbox rows to Firestore in batches of 200,
 *    repeating until the queue is empty (capped, see MAX_PUSH_BATCHES),
 *    marking each row synced. A PERMISSION_DENIED on one row is isolated
 *    to that row (skipped for the rest of the run, reported as Partial)
 *    so it can never block later rows such as sales; a row an employee
 *    may never write (any DELETE, or a manager-only collection) also
 *    records the failure, so after [MAX_ATTEMPTS] runs it is quarantined
 *    as a dead letter. Other failures (offline, auth, timeout) stop the
 *    run. Rows that have already failed [MAX_ATTEMPTS] times are
 *    quarantined: excluded in the push query itself, and a
 *    (createdAt, id) cursor walks past rows isolated earlier in the
 *    run, so any number of poison rows
 *    at the head of the queue can never starve newer rows behind the
 *    batch limit, and counted in the result. A row with an unknown
 *    operation or entity type is never guessed at (no fall-through
 *    to a document write, never stamped synced): it records a
 *    failure and dead-letters into quarantine like a malformed row.
 *    Only one sync runs at a time, process-wide ([SYNC_MUTEX]).
 *  - PULL: only after the push loop drains, fetches each collection from
 *    the SERVER (never the Firestore cache, so a stale cache can never
 *    overwrite newer local rows or stamp a fake "last sync") and applies
 *    documents locally by id (last-write-wins; deletes made on other
 *    devices are not propagated). Entities that still have a
 *    retryable pending outbox row are skipped, so pull never clobbers
 *    a local change that has not reached the server yet; quarantined
 *    (dead-lettered) rows no longer freeze their entity against pull
 *    forever, and a permission-denied DELETE does not block pull of
 *    its entity either (the server copy is the truth for a delete
 *    the rules refused). Pulled rows are
 *    written through the DAOs directly, bypassing the repository, so they
 *    are never queued back into the outbox. An employee actor only pulls
 *    the collections the rules let employees read
 *    ([EMPLOYEE_READ_COLLECTIONS]); a PERMISSION_DENIED on any other
 *    collection skips just that collection, continues with the rest
 *    (sales included) and is reported as Partial, never as success.
 *
 * Data layout: shops/{ownerUid}/{collection}/{docId}. Collection names
 * follow the existing convention — the plural table name: products,
 * customers, sales, sale_items, expenses, payments, currencies,
 * sale_returns, sale_return_items, product_variants, product_addons,
 * promo_codes, suppliers, purchases, purchase_items, supplier_payments,
 * stocktakes, stocktake_items, settings. Outbox entityTypes for the
 * newer tables may be singular (product_variant, product_addon,
 * promo_code, supplier, purchase, purchase_item, supplier_payment,
 * stocktake, stocktake_item, setting); [collectionFor] pluralizes
 * them to the names above. docId is the entityId as a string — except
 * currencies (docId = currency code) and settings (docId = setting
 * key, only [SettingKeys.SYNCED_KEYS] shop-wide keys), both taken
 * from the payload. Document fields are the parsed JSON payload map
 * (numbers stay [Long]).
 * Security rules (see FIRESTORE-RULES.md) are least-privilege: the
 * manager (ownerUid == own UID) has full access to shops/{ownerUid}/...,
 * while an active employee syncing under the manager's UID may only read
 * [EMPLOYEE_READ_COLLECTIONS], create/update [EMPLOYEE_WRITE_COLLECTIONS]
 * (plus a promo usedCount increment), and never delete anything. The
 * actor is therefore an employee exactly when the signed-in UID differs
 * from [syncNow]'s ownerUid; no role is passed to this engine.
 *
 * Firestore offline persistence is left at its default (enabled). A write
 * that times out here may therefore still land on the server later; that is
 * harmless because the outbox row stays pending and the next sync re-sends
 * the same set/delete, which is idempotent. The 20s timeouts only guard
 * the UI from hanging while offline.
 *
 * It never throws (other than coroutine cancellation) and never blocks
 * sales: callers run it in a background coroutine and only display the
 * result. If Firestore is not enabled in the Firebase Console yet, or the
 * device is offline, it returns [SyncResult.Failed]/[SyncResult.Partial]
 * with a short Arabic message and the app keeps working fully offline.
 *
 * Known limitation (see README): row ids are local autoincrement values,
 * so two devices can collide; single-device backup/restore is the safe
 * use until UUIDs and updated-at timestamps exist. The accounting
 * documents (manual journal / modules JSON in settings) sync as whole
 * documents, last-write-wins: a device with a still-pending local
 * accounting change is protected from pull until it pushes, but if
 * two manager devices edit accounting offline, the later push
 * overwrites the earlier one's whole document (no per-entry merge,
 * so deletions propagate instead of resurrecting).
 */
class SyncEngine(private val db: AppDatabase) {

    /**
     * Runs one sync at a time, process-wide: auto-sync after a sale
     * and a manual sync (or two repository/engine instances) can
     * never interleave pushes/pulls over the same outbox. A call
     * made while another sync runs waits its turn, then syncs
     * whatever is pending by then; it never runs concurrently.
     */
    suspend fun syncNow(ownerUid: String): SyncResult {
        if (ownerUid.isBlank()) return SyncResult.NotSignedIn
        return SYNC_MUTEX.withLock { syncNowLocked(ownerUid) }
    }

    private suspend fun syncNowLocked(ownerUid: String): SyncResult =
        withContext(Dispatchers.IO) {

        var pushed = 0
        var pulled = 0
        // Dead-lettered outbox rows: those already quarantined
        // before this run (counted from the DB inside the try,
        // since the push query now excludes them) plus rows that
        // cross MAX_ATTEMPTS during this run.
        var quarantinedTotal = 0
        // Outbox rows isolated this run after PERMISSION_DENIED: not
        // retried again in this run, never block the rows behind them.
        val permissionSkippedPushIds = mutableSetOf<Long>()
        // Pull collections skipped this run after PERMISSION_DENIED.
        val permissionSkippedPullCollections = mutableListOf<String>()
        // Role is not passed in: the manager syncs under their own UID,
        // an employee under the manager's UID (see class doc). A null
        // actor (signed out / auth unavailable) is unknown, not employee,
        // so nothing is pre-filtered and denials are only isolated.
        val actorUid = try {
            FirebaseAuth.getInstance().currentUser?.uid
        } catch (e: Exception) {
            null
        }
        val isEmployeeActor = !actorUid.isNullOrBlank() && actorUid != ownerUid
        try {
            quarantinedTotal =
                db.syncQueueDao().quarantinedCount(MAX_ATTEMPTS)
            val shop = FirebaseFirestore.getInstance()
                .collection("shops").document(ownerUid)

            // ---- PUSH pending outbox rows, oldest first, until drained ----
            var batches = 0
            var queueDrained = false
            // (createdAt, id) cursor over pushable rows: quarantined
            // rows are excluded by the query and the cursor walks
            // past rows isolated earlier in this run, so neither can
            // fill a batch and starve newer rows behind them.
            var cursorCreatedAt = Long.MIN_VALUE
            var cursorId = Long.MIN_VALUE
            while (batches < MAX_PUSH_BATCHES) {
                batches++
                val pending = db.syncQueueDao().pendingPushableAfter(
                    limit = PUSH_BATCH_SIZE,
                    maxAttempts = MAX_ATTEMPTS,
                    afterCreatedAt = cursorCreatedAt,
                    afterId = cursorId
                )
                if (pending.isEmpty()) {
                    queueDrained = true
                    break
                }
                cursorCreatedAt = pending.last().createdAt
                cursorId = pending.last().id
                var progressed = false
                for (entry in pending) {
                    val collection = collectionFor(entry.entityType)
                    if (entry.entityType !in KNOWN_ENTITY_TYPES ||
                        (entry.operation != SyncOps.UPSERT &&
                            entry.operation != SyncOps.DELETE)
                    ) {
                        // Unknown operation/entity: never guess. An
                        // unknown operation used to fall through to
                        // a document write and be stamped synced, and
                        // an unknown entity wrote to an arbitrary
                        // collection. Record the failure instead; it
                        // dead-letters into quarantine after
                        // MAX_ATTEMPTS and is reported, never silent.
                        db.syncQueueDao().recordFailure(
                            entry.id,
                            tr("عملية مزامنة غير معروفة — عُزلت حتى لا تفسد بيانات السحابة")
                        )
                        if (entry.attempts + 1 >= MAX_ATTEMPTS) {
                            quarantinedTotal++
                        }
                        progressed = true
                        continue
                    }
                    val payload = JsonUtil.parse(entry.payload) as? Map<*, *>
                    val docId = docIdFor(collection, entry.entityId, payload)
                    // Identity must be coherent: a normal entity needs
                    // a real id and a payload carrying that same id,
                    // else the write would land on a bogus document
                    // (or one pull can never apply) yet be stamped
                    // synced. Currencies/settings key on code/key.
                    val payloadId =
                        (payload?.get("id") as? Number)?.toLong()
                    val badIdentity =
                        collection != "currencies" &&
                            collection != "settings" &&
                            (entry.entityId <= 0L ||
                                payloadId != entry.entityId)
                    if (payload == null || docId == null || badIdentity) {
                        // Malformed row: record the failure and move on;
                        // after MAX_ATTEMPTS it is quarantined.
                        db.syncQueueDao().recordFailure(
                            entry.id, tr("بيانات مزامنة غير صالحة")
                        )
                        if (entry.attempts + 1 >= MAX_ATTEMPTS) {
                            quarantinedTotal++
                        }
                        progressed = true
                        continue
                    }
                    if (isEmployeeActor && collection == "settings" &&
                        docId in SettingKeys.ACCOUNTING_KEYS
                    ) {
                        // Accounting documents are manager-only
                        // (FIRESTORE-RULES.md). An employee actor
                        // never uploads them, and the row is not
                        // recorded as a failure: it may be the
                        // manager's pending change on a shared
                        // device, still pushable by the manager.
                        // It is reported as skipped (Partial),
                        // never as synced, and pull keeps
                        // protecting the local copy via
                        // pendingEntityKeys.
                        permissionSkippedPushIds.add(entry.id)
                        progressed = true
                        continue
                    }
                    val doc = shop.collection(collection).document(docId)
                    // withTimeoutOrNull: Firestore calls can hang while
                    // offline. A timeout returns null and is treated as a
                    // failure; the outbox row stays pending.
                    // Systemic failures (offline, auth) must not count
                    // toward quarantine: five offline syncs would
                    // otherwise quarantine healthy rows one by one.
                    var systemicFailure = false
                    var failureException: Exception? = null
                    val failure: String? = try {
                        val done = withTimeoutOrNull(NETWORK_TIMEOUT_MS) {
                            if (entry.operation == SyncOps.DELETE) {
                                doc.delete().await()
                            } else {
                                @Suppress("UNCHECKED_CAST")
                                val data = payload as Map<String, Any>
                                doc.set(data).await()
                            }
                            true
                        }
                        if (done == true) {
                            null
                        } else {
                            systemicFailure = true
                            TIMEOUT_MESSAGE
                        }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        systemicFailure = isSystemic(e)
                        failureException = e
                        friendlyError(e)
                    }
                    if (failure == null) {
                        db.syncQueueDao().markSynced(
                            entry.id, System.currentTimeMillis()
                        )
                        pushed++
                        progressed = true
                    } else if (isPermissionDenied(failureException)) {
                        // Isolate this row only: a permission denial (e.g.
                        // an employee DELETE, which the rules never allow)
                        // must not poison the queue or block later sales.
                        // The row stays pending, so pull also keeps
                        // skipping its entity (no resurrection/clobber).
                        permissionSkippedPushIds.add(entry.id)
                        if (isEmployeeActor &&
                            isEmployeeForbiddenWrite(collection, entry.operation)
                        ) {
                            // Deterministically forbidden for an employee:
                            // record it so repeated runs dead-letter the
                            // row into quarantine instead of retrying it
                            // forever. Denials that could be systemic
                            // (unpublished rules, inactive membership,
                            // manager actor) do NOT count toward
                            // quarantine, so healthy rows are never
                            // dead-lettered by a rules problem.
                            db.syncQueueDao().recordFailure(
                                entry.id,
                                tr("لا تسمح صلاحيات الموظف برفع هذا العنصر — عُزل حتى لا يوقف بقية المزامنة")
                            )
                            if (entry.attempts + 1 >= MAX_ATTEMPTS) {
                                quarantinedTotal++
                            }
                        }
                        progressed = true
                        continue
                    } else {
                        // Other failures (offline, auth, timeout) are
                        // systemic: stop at the first one; the queue
                        // keeps the rest.
                        if (!systemicFailure) {
                            db.syncQueueDao().recordFailure(entry.id, failure)
                            if (entry.attempts + 1 >= MAX_ATTEMPTS) {
                                quarantinedTotal++
                            }
                        }
                        return@withContext SyncResult.Partial(
                            pushed, pulled,
                            withSkippedNote(
                                failure,
                                permissionSkippedPushIds.size,
                                permissionSkippedPullCollections
                            ),
                            quarantinedTotal
                        )
                    }
                }
                // Defensive: a batch that somehow made no progress
                // (the cursor has passed every row) must not loop;
                // the queue is as drained as it can get this run.
                if (!progressed) {
                    queueDrained = true
                    break
                }
            }
            if (!queueDrained) {
                // Batch cap hit with rows still pending: do not pull over
                // unpushed local changes and do not stamp last-sync.
                return@withContext SyncResult.Partial(
                    pushed, pulled,
                    withSkippedNote(
                        tr("تبقّت عناصر كثيرة بانتظار الرفع — شغّل المزامنة مجدداً"),
                        permissionSkippedPushIds.size,
                        permissionSkippedPullCollections
                    ),
                    quarantinedTotal
                )
            }

            // Entities with a still-retryable pending row (or queued
            // while pushing) must not be overwritten by pull.
            // Quarantined rows and permission-denied DELETEs do not
            // block pull (see pendingEntityKeys).
            val pendingKeys =
                pendingEntityKeys(permissionSkippedPushIds)

            // ---- PULL remote documents (server only) and apply by id ----
            // Employees never even request the manager-only collections
            // (suppliers/expenses/purchases/purchase_items/
            // supplier_payments): the rules deny them, and requesting
            // suppliers before sales used to abort the whole pull.
            val pullCollections = if (isEmployeeActor) {
                PULL_COLLECTIONS.filter { it in EMPLOYEE_READ_COLLECTIONS }
            } else {
                PULL_COLLECTIONS
            }
            var pullCollectionsSucceeded = 0
            for (collection in pullCollections) {
                // Rows plus a flag: some document was permission-
                // denied (employee settings fetched one by one).
                val pullResult = try {
                    withTimeoutOrNull(NETWORK_TIMEOUT_MS) {
                        if (isEmployeeActor &&
                            collection == "settings"
                        ) {
                            // Never list the whole settings
                            // collection as an employee: the
                            // accounting documents in it are
                            // manager-only, so a list query would
                            // either leak them (old rules) or be
                            // denied as a whole (new rules).
                            // Fetch each shop-wide key the
                            // employee may read, by name.
                            val docs =
                                mutableListOf<Map<String, Any>>()
                            var denied = false
                            val readableKeys =
                                SettingKeys.SYNCED_KEYS -
                                    SettingKeys.ACCOUNTING_KEYS
                            for (key in readableKeys) {
                                try {
                                    val doc = shop
                                        .collection(collection)
                                        .document(key)
                                        .get(Source.SERVER).await()
                                    val data = doc.data
                                    if (doc.exists() &&
                                        data != null &&
                                        data["key"]?.toString() == key
                                    ) {
                                        docs.add(data)
                                    }
                                } catch (
                                    e: CancellationException
                                ) {
                                    throw e
                                } catch (e: Exception) {
                                    if (isPermissionDenied(e)) {
                                        denied = true
                                    } else {
                                        throw e
                                    }
                                }
                            }
                            docs to denied
                        } else {
                            val snapshot = shop
                                .collection(collection)
                                .get(Source.SERVER).await()
                            val rows = snapshot.documents
                                .mapNotNull { doc ->
                                    val data = doc.data
                                        ?: return@mapNotNull null
                                    // Security: payload identity
                                    // must match the document id,
                                    // else one doc could overwrite
                                    // a different local row (pull
                                    // poisoning).
                                    val payloadId =
                                        (data["id"] as? Number)
                                            ?.toLong()
                                    val ok = when (collection) {
                                        "currencies" ->
                                            data["code"]?.toString() ==
                                                doc.id
                                        "settings" ->
                                            data["key"]?.toString() ==
                                                doc.id
                                        else -> payloadId != null &&
                                            payloadId.toString() ==
                                                doc.id
                                    }
                                    if (ok) data else null
                                }
                            rows to false
                        }
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    if (isPermissionDenied(e)) {
                        // Skip only this collection and keep pulling the
                        // rest (sales included); reported as Partial
                        // below, never as success, no last-sync stamp.
                        permissionSkippedPullCollections.add(collection)
                        continue
                    }
                    return@withContext failureResult(
                        pushed, pulled,
                        withSkippedNote(
                            friendlyError(e),
                            permissionSkippedPushIds.size,
                            permissionSkippedPullCollections
                        ),
                        quarantinedTotal
                    )
                } ?: return@withContext failureResult(
                    pushed, pulled,
                    withSkippedNote(
                        TIMEOUT_MESSAGE,
                        permissionSkippedPushIds.size,
                        permissionSkippedPullCollections
                    ),
                    quarantinedTotal
                )
                if (pullResult.second) {
                    permissionSkippedPullCollections.add(collection)
                } else {
                    pullCollectionsSucceeded++
                }
                pulled += applyPulledRows(
                    collection, pullResult.first, pendingKeys,
                    isEmployeeActor
                )
            }

            // Housekeeping: drop synced outbox rows older than 30 days.
            db.syncQueueDao().deleteSyncedBefore(
                System.currentTimeMillis() - 30L * 24 * 60 * 60 * 1000
            )
            val skippedMessage = skippedNote(
                permissionSkippedPushIds.size,
                permissionSkippedPullCollections
            )
            if (quarantinedTotal > 0 || skippedMessage != null) {
                // Not a full success: leave LAST_SYNC_AT untouched so the
                // manager can see the sync never fully completed. An
                // employee pull pre-filtered to role-allowed collections
                // reaches Success below instead: that is complete for
                // the employee's role, nothing was skipped by a denial.
                val parts = mutableListOf<String>()
                if (quarantinedTotal > 0) {
                    parts.add(tr("اكتملت المزامنة مع عزل عناصر فشلت مراراً"))
                }
                if (skippedMessage != null) parts.add(skippedMessage)
                val message = parts.joinToString(" — ")
                return@withContext if (quarantinedTotal == 0 &&
                    pushed == 0 && pulled == 0 &&
                    pullCollectionsSucceeded == 0
                ) {
                    // Nothing moved at all (e.g. every collection
                    // denied): that is a failure, not a partial sync.
                    SyncResult.Failed(message)
                } else {
                    SyncResult.Partial(
                        pushed, pulled, message, quarantinedTotal
                    )
                }
            }
            // Only a complete push + server pull stamps last-sync; cache
            // reads and failures above never reach this line.
            db.settingDao().upsert(
                Setting(SettingKeys.LAST_SYNC_AT, System.currentTimeMillis().toString())
            )
            SyncResult.Success(pushed, pulled, quarantinedTotal)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            failureResult(
                pushed, pulled,
                withSkippedNote(
                    friendlyError(e),
                    permissionSkippedPushIds.size,
                    permissionSkippedPullCollections
                ),
                quarantinedTotal
            )
        }
    }

    private fun failureResult(
        pushed: Int,
        pulled: Int,
        error: String,
        quarantined: Int = 0
    ): SyncResult =
        if (pushed > 0 || pulled > 0) {
            SyncResult.Partial(pushed, pulled, error, quarantined)
        } else {
            SyncResult.Failed(error)
        }

    /**
     * Honest note about permission-isolated work, or null if nothing was
     * skipped. Skipped work is never folded into a success message.
     */
    private fun skippedNote(
        skippedPushCount: Int,
        skippedPullCollections: List<String>
    ): String? {
        val parts = mutableListOf<String>()
        if (skippedPushCount > 0) {
            parts.add(
                trf(
                    "عُزل %s عنصر رفضته صلاحيات الحساب حتى لا يوقف بقية المزامنة",
                    skippedPushCount
                )
            )
        }
        if (skippedPullCollections.isNotEmpty()) {
            parts.add(
                trf(
                    "تعذّر تنزيل مجموعات لا تسمح بها الصلاحيات: %s",
                    skippedPullCollections.joinToString(", ")
                )
            )
        }
        return parts.takeIf { it.isNotEmpty() }?.joinToString(" — ")
    }

    private fun withSkippedNote(
        error: String,
        skippedPushCount: Int,
        skippedPullCollections: List<String>
    ): String {
        val note = skippedNote(skippedPushCount, skippedPullCollections)
        return if (note == null) error else "$error — $note"
    }

    /**
     * True only for a genuine rules/role PERMISSION_DENIED. "Firestore
     * not created / API disabled" also surfaces as PERMISSION_DENIED but
     * is systemic for every row/collection, so it is excluded here and
     * keeps aborting with its own guidance (see [friendlyError]).
     */
    private fun isPermissionDenied(e: Exception?): Boolean {
        if (e == null || isNotEnabled(e)) return false
        val code = (e as? FirebaseFirestoreException)?.code
        if (code != null) {
            return code == FirebaseFirestoreException.Code.PERMISSION_DENIED
        }
        val raw = (e.message ?: "").lowercase()
        return "permission" in raw || "insufficient permissions" in raw
    }

    /** Firestore database/API not enabled yet (see [friendlyError]). */
    private fun isNotEnabled(e: Exception): Boolean {
        val raw = (e.message ?: "").lowercase()
        return "has not been used" in raw ||
            "is disabled" in raw ||
            "not enabled" in raw ||
            "does not exist" in raw ||
            "database (default) does not exist" in raw
    }

    /**
     * True when the rules can never let an employee do this write:
     * employees never delete, and may only create/update
     * [EMPLOYEE_WRITE_COLLECTIONS]. promo_codes is deliberately absent:
     * an employee may only increment usedCount by one, so a denied promo
     * upsert is isolated/dead-lettered like other forbidden writes.
     */
    private fun isEmployeeForbiddenWrite(
        collection: String,
        operation: String
    ): Boolean =
        operation == SyncOps.DELETE ||
            collection !in EMPLOYEE_WRITE_COLLECTIONS

    /**
     * (collection, entityId) pairs pull must not overwrite: entities
     * with a still-retryable pending outbox row. Quarantined
     * (dead-lettered) rows are excluded by the query, so they never
     * freeze their entity against pull forever; the quarantine is
     * still reported in the sync result. A permission-denied DELETE
     * ([permissionSkippedPushIds]) also does not block pull: the
     * delete was refused by the rules, so the server copy is the
     * truth and may come back, instead of the entity being frozen
     * by a delete that can never land. A denied UPSERT still blocks
     * (pull must not clobber the unsynced local change), as do
     * malformed rows until they quarantine. Currencies key on
     * entityId 0 in the outbox, so their code is read from the
     * payload and hashed into the key via [currencyKey].
     */
    private suspend fun pendingEntityKeys(
        permissionSkippedPushIds: Set<Long> = emptySet()
    ): Set<Pair<String, Long>> {
        val keys = mutableSetOf<Pair<String, Long>>()
        val retryable = db.syncQueueDao().pendingRetryable(
            limit = MAX_PENDING_KEYS, maxAttempts = MAX_ATTEMPTS
        )
        for (entry in retryable) {
            if (entry.entityType !in KNOWN_ENTITY_TYPES) continue
            if (entry.operation == SyncOps.DELETE &&
                entry.id in permissionSkippedPushIds
            ) {
                continue
            }
            val collection = collectionFor(entry.entityType)
            if (collection == "currencies") {
                val payload = JsonUtil.parse(entry.payload) as? Map<*, *>
                val code = payload?.get("code") as? String
                if (!code.isNullOrBlank()) {
                    keys.add(collection to currencyKey(code))
                }
            } else if (collection == "settings") {
                val payload = JsonUtil.parse(entry.payload) as? Map<*, *>
                val key = payload?.get("key") as? String
                if (!key.isNullOrBlank()) {
                    keys.add(collection to currencyKey(key))
                }
            } else {
                keys.add(collection to entry.entityId)
            }
        }
        return keys
    }

    private fun currencyKey(code: String): Long = code.hashCode().toLong()

    /**
     * Firestore collection for an outbox entityType. Existing types are
     * already plural table names and pass through unchanged; the newer
     * singular types are pluralized to the same convention.
     */
    private fun collectionFor(entityType: String): String =
        when (entityType) {
            "product_variant" -> "product_variants"
            "product_addon" -> "product_addons"
            "promo_code" -> "promo_codes"
            "supplier" -> "suppliers"
            "purchase" -> "purchases"
            "purchase_item" -> "purchase_items"
            "supplier_payment" -> "supplier_payments"
            "product" -> "products"
            "customer" -> "customers"
            "sale" -> "sales"
            "sale_item" -> "sale_items"
            "expense" -> "expenses"
            "payment" -> "payments"
            "currency" -> "currencies"
            "sale_return" -> "sale_returns"
            "sale_return_item" -> "sale_return_items"
            "stocktake" -> "stocktakes"
            "stocktake_item" -> "stocktake_items"
            "setting" -> "settings"
            else -> entityType
        }

    /**
     * Firestore document id for an outbox row: the entityId as a string,
     * except currencies whose id is the currency code inside the payload
     * (their outbox entityId is always 0). Null if a currency payload has
     * no usable code.
     */
    private fun docIdFor(collection: String, entityId: Long, payload: Map<*, *>?): String? =
        when (collection) {
            "currencies" ->
                (payload?.get("code") as? String)?.takeIf { it.isNotBlank() }
                    ?: entityId.takeIf { it != 0L }?.toString()
            "settings" ->
                (payload?.get("key") as? String)
                    ?.takeIf { it in SettingKeys.SYNCED_KEYS }
            else -> entityId.toString()
        }

    /** True for failures that say nothing about this row's validity. */
    private fun isSystemic(e: Exception): Boolean {
        val code = (e as? FirebaseFirestoreException)?.code
        if (code != null) {
            return when (code) {
                FirebaseFirestoreException.Code.UNAVAILABLE,
                FirebaseFirestoreException.Code.DEADLINE_EXCEEDED,
                FirebaseFirestoreException.Code.UNAUTHENTICATED,
                FirebaseFirestoreException.Code.PERMISSION_DENIED -> true
                else -> false
            }
        }
        // Wrapped exception without a Firestore code: same raw
        // fallback as friendlyError, so unpublished rules can never
        // quarantine healthy rows one by one.
        val raw = (e.message ?: "").lowercase()
        return "permission" in raw ||
            "insufficient permissions" in raw ||
            "client is offline" in raw ||
            "unavailable" in raw ||
            "has not been used" in raw ||
            "does not exist" in raw
    }

    /** Short Arabic message for a sync failure; never leaks raw exceptions. */
    private fun friendlyError(e: Exception): String {
        val firestoreError = e as? FirebaseFirestoreException
        val code = firestoreError?.code
        // "Firestore not created / API disabled" also surfaces as
        // PERMISSION_DENIED, so use the server message to tell it apart
        // from a genuine rules/ownership denial.
        val raw = (e.message ?: "").lowercase()
        val notEnabled = isNotEnabled(e)
        // v1.10.19: permission-denied must never read as offline.
        // The code is authoritative; the raw message only covers
        // wrapped exceptions that lost their Firestore type.
        // (isPermissionDenied excludes the not-enabled case, which the
        // when below checks first anyway.)
        val permissionDenied = isPermissionDenied(e) ||
            code == FirebaseFirestoreException.Code.PERMISSION_DENIED
        val offline =
            code == FirebaseFirestoreException.Code.UNAVAILABLE ||
                code == FirebaseFirestoreException.Code.DEADLINE_EXCEEDED ||
                (code == null && ("client is offline" in raw ||
                    "unavailable" in raw))
        return when {
            notEnabled ->
                tr("المزامنة السحابية غير مفعّلة بعد — فعّل Firestore من Firebase Console (مشروع cashier-mz) ثم أعد المزامنة")
            code == FirebaseFirestoreException.Code.UNAUTHENTICATED ->
                tr("انتهت جلسة تسجيل الدخول — سجّل الدخول مجدداً ثم أعد المزامنة")
            permissionDenied -> RULES_MESSAGE
            offline -> OFFLINE_MESSAGE
            else -> tr("فشلت المزامنة، حاول مرة أخرى") +
                (code?.let { " (${it.name})" } ?: "")
        }
    }

    /**
     * Applies one collection's pulled documents locally. Returns rows
     * applied. Firestore returns Long/Double/String/Boolean values, which
     * the field helpers below already handle. Direct DAO upserts bypass
     * the repository, so pulled rows are not queued back into the outbox.
     */
    private suspend fun applyPulledRows(
        collection: String,
        rows: List<Map<String, Any?>>,
        pendingKeys: Set<Pair<String, Long>> = emptySet(),
        isEmployeeActor: Boolean = false
    ): Int {
        var applied = 0
        for (row in rows) {
            // Never overwrite an entity that still has a pending local
            // change (e.g. a quarantined outbox row) with the server copy.
            if (collection == "currencies") {
                val code = row.stringField("code")
                if (code != null &&
                    (collection to currencyKey(code)) in pendingKeys
                ) {
                    continue
                }
            } else if (collection == "settings") {
                val key = row.stringField("key")
                if (key != null &&
                    (collection to currencyKey(key)) in pendingKeys
                ) {
                    continue
                }
            } else {
                val rowId = row.longField("id", 0)
                // A document without a real local id would insert a fresh
                // duplicate row on every pull; skip it as malformed.
                if (rowId <= 0L) continue
                if ((collection to rowId) in pendingKeys) continue
            }
            // Reject anomalous negative money/quantity values a
            // corrupt or hostile document could carry; legitimate
            // negatives stay (product/variant stock can dip below
            // zero after a stocktake variance, and a customer's
            // credit balance is derived, never a stored field).
            if (row.hasAnomalousNegative(collection)) continue
            try {
                when (collection) {
                    "settings" -> {
                        // Only shop-wide keys are accepted from the
                        // cloud; device-local settings (language,
                        // printer, logo path...) can never be
                        // overwritten by a pulled document.
                        val key = row.stringField("key") ?: continue
                        if (key !in SettingKeys.SYNCED_KEYS) continue
                        // Defence in depth: accounting documents
                        // are never applied for an employee actor,
                        // even if a stale/old-rules response
                        // somehow contained them.
                        if (isEmployeeActor &&
                            key in SettingKeys.ACCOUNTING_KEYS
                        ) {
                            continue
                        }
                        db.settingDao().upsert(
                            Setting(key, row.stringField("value") ?: "")
                        )
                    }
                    "currencies" -> db.currencyDao().upsert(
                        CurrencyRate(
                            code = row.stringField("code") ?: continue,
                            nameAr = row.stringField("nameAr") ?: "",
                            symbol = row.stringField("symbol") ?: "",
                            digits = row.intField("digits", 2),
                            rateMicros = row.longField("rateMicros", 1_000_000L),
                            isBase = row.boolField("isBase"),
                            sortOrder = row.intField("sortOrder", 0)
                        )
                    )
                    "products" -> db.productDao().upsert(
                        Product(
                            id = row.longField("id", 0),
                            name = row.stringField("name") ?: continue,
                            barcode = row.stringField("barcode") ?: "",
                            category = row.stringField("category") ?: "",
                            costMinor = row.longField("costMinor", 0),
                            priceMinor = row.longField("priceMinor", 0),
                            stock = row.intField("stock", 0),
                            lowStockThreshold = row.intField("lowStockThreshold", 5),
                            soldByWeight = row.boolField("soldByWeight"),
                            scaleCode = row.stringField("scaleCode") ?: "",
                            expiryDate = row.longFieldOrNull("expiryDate")
                        )
                    )
                    "customers" -> db.customerDao().upsert(
                        Customer(
                            id = row.longField("id", 0),
                            name = row.stringField("name") ?: continue,
                            phone = row.stringField("phone") ?: "",
                            note = row.stringField("note") ?: "",
                            loyaltyPoints =
                                row.longField("loyaltyPoints", 0)
                                    .coerceAtLeast(0L)
                        )
                    )
                    "sales" -> db.saleDao().upsertSale(
                        Sale(
                            id = row.longField("id", 0),
                            customerId = row.longFieldOrNull("customerId"),
                            paymentMethod = row.stringField("paymentMethod") ?: "cash",
                            subtotalMinor = row.longField("subtotalMinor", 0),
                            discountMinor = row.longField("discountMinor", 0),
                            totalMinor = row.longField("totalMinor", 0),
                            paidMinor = row.longField("paidMinor", 0),
                            cashPaidMinor = row.longField("cashPaidMinor", 0),
                            transferPaidMinor = row.longField("transferPaidMinor", 0),
                            creditMinor = row.longField("creditMinor", 0),
                            shiftId = row.longFieldOrNull("shiftId"),
                            currencyCode = row.stringField("currencyCode") ?: "SDG",
                            soldByName = row.stringField("soldByName") ?: "",
                            promoCode = row.stringField("promoCode") ?: "",
                            promoDiscountMinor = row.longField("promoDiscountMinor", 0),
                            loyaltyDiscountMinor =
                                row.longField("loyaltyDiscountMinor", 0),
                            loyaltyPointsRedeemed =
                                row.longField("loyaltyPointsRedeemed", 0),
                            loyaltyPointsEarned =
                                row.longField("loyaltyPointsEarned", 0),
                            voided = row.boolField("voided"),
                            createdAt = row.longField("createdAt", System.currentTimeMillis())
                        )
                    )
                    "sale_items" -> db.saleDao().upsertItems(
                        listOf(
                            SaleItem(
                                id = row.longField("id", 0),
                                saleId = row.longField("saleId", 0),
                                productId = row.longField("productId", 0),
                                productName = row.stringField("productName") ?: "",
                                priceMinor = row.longField("priceMinor", 0),
                                costMinor = row.longField("costMinor", 0),
                                quantity = row.intField("quantity", 1),
                                variantId = row.longFieldOrNull("variantId"),
                                variantName = row.stringField("variantName") ?: "",
                                addonsText = row.stringField("addonsText") ?: "",
                                weightGrams = row.intField("weightGrams", 0)
                            )
                        )
                    )
                    "expenses" -> db.expenseDao().upsert(
                        Expense(
                            id = row.longField("id", 0),
                            title = row.stringField("title") ?: continue,
                            category = row.stringField("category") ?: "",
                            amountMinor = row.longField("amountMinor", 0),
                            note = row.stringField("note") ?: "",
                            createdByName = row.stringField("createdByName") ?: "",
                            createdAt = row.longField("createdAt", System.currentTimeMillis()),
                            method = row.methodField("method")
                        )
                    )
                    "payments" -> db.paymentDao().upsert(
                        Payment(
                            id = row.longField("id", 0),
                            customerId = row.longField("customerId", 0),
                            amountMinor = row.longField("amountMinor", 0),
                            method = row.stringField("method") ?: "cash",
                            recordedByName = row.stringField("recordedByName") ?: "",
                            note = row.stringField("note") ?: "",
                            createdAt = row.longField("createdAt", System.currentTimeMillis())
                        )
                    )
                    "sale_returns" -> db.saleReturnDao().upsert(
                        com.moaz.cashier.data.SaleReturn(
                            id = row.longField("id", 0),
                            saleId = row.longField("saleId", 0),
                            customerId = row.longFieldOrNull("customerId"),
                            totalMinor = row.longField("totalMinor", 0),
                            refundMethod = row.stringField("refundMethod") ?: "cash",
                            reason = row.stringField("reason") ?: "",
                            createdByName = row.stringField("createdByName") ?: "",
                            shiftId = row.longFieldOrNull("shiftId"),
                            loyaltyPointsDeducted =
                                row.longField("loyaltyPointsDeducted", 0),
                            loyaltyPointsRestored =
                                row.longField("loyaltyPointsRestored", 0),
                            createdAt = row.longField("createdAt", System.currentTimeMillis())
                        )
                    )
                    "sale_return_items" -> db.saleReturnDao().upsertItems(
                        listOf(
                            com.moaz.cashier.data.SaleReturnItem(
                                id = row.longField("id", 0),
                                returnId = row.longField("returnId", 0),
                                saleItemId = row.longField("saleItemId", 0),
                                productId = row.longField("productId", 0),
                                productName = row.stringField("productName") ?: "",
                                priceMinor = row.longField("priceMinor", 0),
                                costMinor = row.longField("costMinor", 0),
                                quantity = row.intField("quantity", 1),
                                restocked = row.boolFieldOrDefault("restocked", true)
                            )
                        )
                    )
                    "product_variants" -> db.variantDao().upsert(
                        ProductVariant(
                            id = row.longField("id", 0),
                            productId = row.longField("productId", 0),
                            name = row.stringField("name") ?: continue,
                            priceMinor = row.longField("priceMinor", 0),
                            costMinor = row.longField("costMinor", 0),
                            stock = row.intField("stock", 0),
                            barcode = row.stringField("barcode") ?: ""
                        )
                    )
                    "product_addons" -> db.addonDao().upsert(
                        ProductAddon(
                            id = row.longField("id", 0),
                            productId = row.longField("productId", 0),
                            name = row.stringField("name") ?: continue,
                            priceMinor = row.longField("priceMinor", 0),
                            active = row.boolFieldOrDefault("active", true)
                        )
                    )
                    "promo_codes" -> db.promoDao().upsert(
                        PromoCode(
                            id = row.longField("id", 0),
                            code = row.stringField("code") ?: continue,
                            type = row.stringField("type") ?: "percent",
                            value = row.longField("value", 0),
                            minTotalMinor = row.longField("minTotalMinor", 0),
                            expiryAt = row.longField("expiryAt", 0),
                            usageLimit = row.intField("usageLimit", 0),
                            usedCount = row.intField("usedCount", 0),
                            active = row.boolFieldOrDefault("active", true)
                        )
                    )
                    "suppliers" -> db.supplierDao().upsert(
                        Supplier(
                            id = row.longField("id", 0),
                            name = row.stringField("name") ?: continue,
                            phone = row.stringField("phone") ?: "",
                            note = row.stringField("note") ?: ""
                        )
                    )
                    "purchases" -> db.purchaseDao().upsertPurchase(
                        Purchase(
                            id = row.longField("id", 0),
                            supplierId = row.longField("supplierId", 0),
                            totalMinor = row.longField("totalMinor", 0),
                            paidMinor = row.longField("paidMinor", 0),
                            paidMethod = row.methodField("paidMethod"),
                            note = row.stringField("note") ?: "",
                            createdByName = row.stringField("createdByName") ?: "",
                            createdAt = row.longField(
                                "createdAt", System.currentTimeMillis()
                            )
                        )
                    )
                    "purchase_items" -> db.purchaseDao().upsertItems(
                        listOf(
                            PurchaseItem(
                                id = row.longField("id", 0),
                                purchaseId = row.longField("purchaseId", 0),
                                productId = row.longField("productId", 0),
                                productName = row.stringField("productName") ?: "",
                                costMinor = row.longField("costMinor", 0),
                                quantity = row.intField("quantity", 0)
                            )
                        )
                    )
                    "supplier_payments" -> db.purchaseDao().upsertPayment(
                        SupplierPayment(
                            id = row.longField("id", 0),
                            supplierId = row.longField("supplierId", 0),
                            amountMinor = row.longField("amountMinor", 0),
                            method = row.stringField("method") ?: "cash",
                            note = row.stringField("note") ?: "",
                            recordedByName =
                                row.stringField("recordedByName") ?: "",
                            createdAt = row.longField(
                                "createdAt", System.currentTimeMillis()
                            )
                        )
                    )
                    "stocktakes" -> db.stocktakeDao().upsert(
                        Stocktake(
                            id = row.longField("id", 0),
                            createdByName =
                                row.stringField("createdByName") ?: "",
                            note = row.stringField("note") ?: "",
                            createdAt = row.longField(
                                "createdAt", System.currentTimeMillis()
                            ),
                            appliedAt = row.longFieldOrNull("appliedAt"),
                            appliedByName =
                                row.stringField("appliedByName") ?: ""
                        )
                    )
                    "stocktake_items" -> db.stocktakeDao().upsertItems(
                        listOf(
                            StocktakeItem(
                                id = row.longField("id", 0),
                                stocktakeId = row.longField("stocktakeId", 0),
                                productId = row.longField("productId", 0),
                                productName =
                                    row.stringField("productName") ?: "",
                                expectedQty = row.intField("expectedQty", 0),
                                countedQty = row.intField("countedQty", 0)
                            )
                        )
                    )
                    else -> continue
                }
                applied++
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // Skip a malformed document; never let pull crash the app.
            }
        }
        return applied
    }

    /**
     * True when a pulled row carries a negative value in a field
     * that can never legitimately be negative (money, quantities,
     * counts, rates). Missing fields default to 0 and pass, as
     * before. Stock is deliberately not checked (see caller).
     */
    private fun Map<String, Any?>.hasAnomalousNegative(
        collection: String
    ): Boolean {
        fun neg(vararg keys: String): Boolean =
            keys.any { longField(it, 0L) < 0L }
        return when (collection) {
            "currencies" ->
                longField("rateMicros", 1_000_000L) <= 0L ||
                    intField("digits", 2) !in 0..3
            "products" -> neg(
                "costMinor", "priceMinor", "lowStockThreshold"
            )
            "customers" -> false // loyaltyPoints is clamped on apply
            "sales" -> neg(
                "subtotalMinor", "discountMinor", "totalMinor",
                "paidMinor", "cashPaidMinor", "transferPaidMinor",
                "creditMinor", "promoDiscountMinor",
                "loyaltyDiscountMinor", "loyaltyPointsRedeemed",
                "loyaltyPointsEarned"
            )
            "sale_items", "sale_return_items" ->
                neg("priceMinor", "costMinor") ||
                    intField("quantity", 1) < 1 ||
                    intField("weightGrams", 0) < -1
            "expenses", "payments", "supplier_payments" ->
                neg("amountMinor")
            "sale_returns" -> neg(
                "totalMinor", "loyaltyPointsDeducted",
                "loyaltyPointsRestored"
            )
            "product_variants" -> neg("priceMinor", "costMinor")
            "product_addons" -> neg("priceMinor")
            "promo_codes" -> neg(
                "value", "minTotalMinor", "expiryAt",
                "usageLimit", "usedCount"
            )
            "purchases" -> neg("totalMinor", "paidMinor")
            "purchase_items" ->
                neg("costMinor") || intField("quantity", 0) < 0
            "stocktake_items" -> neg("expectedQty", "countedQty")
            else -> false
        }
    }

    private fun Map<*, *>.stringField(key: String): String? =
        this[key] as? String

    /** cash | transfer payment method; missing/invalid defaults to cash. */
    private fun Map<*, *>.methodField(key: String): String =
        stringField(key)?.takeIf { it == "cash" || it == "transfer" }
            ?: "cash"

    private fun Map<*, *>.longField(key: String, default: Long): Long =
        when (val value = this[key]) {
            is Long -> value
            is Int -> value.toLong()
            is Double -> value.toLong()
            is String -> value.toLongOrNull() ?: default
            else -> default
        }

    private fun Map<*, *>.longFieldOrNull(key: String): Long? =
        when (val value = this[key]) {
            is Long -> value
            is Int -> value.toLong()
            is Double -> value.toLong()
            is String -> value.toLongOrNull()
            else -> null
        }

    private fun Map<*, *>.intField(key: String, default: Int): Int =
        longField(key, default.toLong()).toInt()

    private fun Map<*, *>.boolField(key: String): Boolean =
        boolFieldOrDefault(key, false)

    private fun Map<*, *>.boolFieldOrDefault(key: String, default: Boolean): Boolean =
        when (val value = this[key]) {
            is Boolean -> value
            is Long -> value != 0L
            is Int -> value != 0
            is String -> value.equals("true", ignoreCase = true) || value == "1"
            else -> default
        }

    companion object {
        /**
         * Process-wide sync lock (see [syncNow]): one sync at a
         * time even across engine/repository instances.
         */
        private val SYNC_MUTEX = Mutex()

        /**
         * Every outbox entityType the repository may enqueue
         * (singular and plural spellings). Anything else is an
         * unknown/corrupt row: it is never written to Firestore
         * under a guessed collection name and never stamped
         * synced; it records failures into quarantine instead.
         */
        private val KNOWN_ENTITY_TYPES = setOf(
            "products", "product", "customers", "customer",
            "sales", "sale", "sale_items", "sale_item",
            "expenses", "expense", "payments", "payment",
            "currencies", "currency",
            "sale_returns", "sale_return",
            "sale_return_items", "sale_return_item",
            "product_variants", "product_variant",
            "product_addons", "product_addon",
            "promo_codes", "promo_code",
            "suppliers", "supplier",
            "purchases", "purchase",
            "purchase_items", "purchase_item",
            "supplier_payments", "supplier_payment",
            "stocktakes", "stocktake",
            "stocktake_items", "stocktake_item",
            "settings", "setting"
        )

        /** Pull order respects references (sales before their items). */
        private val PULL_COLLECTIONS = listOf(
            "settings", "currencies", "products", "product_variants",
            "product_addons", "customers", "promo_codes", "suppliers",
            "sales", "sale_items", "expenses", "payments",
            "sale_returns", "sale_return_items",
            "purchases", "purchase_items", "supplier_payments",
            "stocktakes", "stocktake_items"
        )

        /**
         * Collections an active employee may read (FIRESTORE-RULES.md).
         * Everything else in [PULL_COLLECTIONS] — suppliers, expenses,
         * purchases, purchase_items, supplier_payments — is manager-only
         * and is never requested for an employee actor.
         */
        private val EMPLOYEE_READ_COLLECTIONS = setOf(
            "settings", "currencies", "products", "product_variants",
            "product_addons", "customers", "promo_codes",
            "sales", "sale_items", "payments",
            "sale_returns", "sale_return_items",
            "stocktakes", "stocktake_items"
        )

        /**
         * Collections an active employee may create/update
         * (FIRESTORE-RULES.md). Deletes are manager-only for every
         * collection; promo_codes only allows a usedCount increment,
         * so it is not a general employee write (see
         * [isEmployeeForbiddenWrite]).
         */
        private val EMPLOYEE_WRITE_COLLECTIONS = setOf(
            "products", "product_variants", "customers",
            "sales", "sale_items", "payments",
            "sale_returns", "sale_return_items",
            "stocktakes", "stocktake_items"
        )

        /** Outbox rows pushed per batch; batches repeat until drained. */
        private const val PUSH_BATCH_SIZE = 200

        /** Safety cap on push batches per run (50 x 200 = 10,000 rows). */
        private const val MAX_PUSH_BATCHES = 50

        /** Failures after which an outbox row is quarantined (skipped). */
        private const val MAX_ATTEMPTS = 5

        /** Upper bound when listing still-pending entities before pull. */
        private const val MAX_PENDING_KEYS = 10_000

        /** Per-call network timeout so offline sync never hangs the UI. */
        private const val NETWORK_TIMEOUT_MS = 20_000L

        // Getters, not cached vals: language can switch at runtime.
        private val OFFLINE_MESSAGE: String
            get() = tr("لا يوجد اتصال بالإنترنت — ستتم المزامنة لاحقاً")

        /** Permission-denied: internet works, the rules do not. */
        private val RULES_MESSAGE: String
            get() = tr("قواعد المزامنة غير منشورة — على صاحب المحل نشر قواعد Firestore من Firebase Console: مشروع cashier-mz ← Firestore Database ← Rules ← لصق القواعد ← Publish، ثم أعد المزامنة")

        /** Ambiguous: never claim the device is offline on a timeout. */
        private val TIMEOUT_MESSAGE: String
            get() = tr("انتهت مهلة المزامنة — ستتم لاحقاً؛ تحقق من الإنترنت، وإن كان يعمل فقد تكون قواعد المزامنة غير منشورة")
    }
}
