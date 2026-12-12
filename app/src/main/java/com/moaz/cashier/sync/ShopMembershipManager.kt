package com.moaz.cashier.sync

import com.moaz.cashier.ui.tr

import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Source
import com.moaz.cashier.auth.ShopInvite
import com.moaz.cashier.auth.ShopMembership
import com.moaz.cashier.auth.ShopMemberships
import com.moaz.cashier.data.Roles
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/** Outcome of a membership/invite lookup: found, absent, or unknown. */
sealed interface MembershipLookup<out T> {
    data class Found<T>(val value: T) : MembershipLookup<T>
    data object NotFound : MembershipLookup<Nothing>

    /** The check could not run (offline / rules / timeout). */
    data class Failed(val message: String) : MembershipLookup<Nothing>
}

/**
 * Firestore I/O for cloud shop membership (v1.10.15), the piece that
 * lets an employee sign in on any phone and find their shop:
 *
 *  - memberships/{uid} = {ownerUid, role, name, email, active}
 *  - invites/{normalizedEmail} = {ownerUid, role, name, email, active}
 *
 * Reads always use [Source.SERVER]: a cached "not found" or a stale
 * active flag must never decide who may enter. Every call is
 * time-capped so offline sign-in fails clearly instead of hanging,
 * and failures are returned as short Arabic messages — this class
 * never throws (other than coroutine cancellation).
 *
 * The security rules that make this safe (only the owner writes
 * memberships/invites for their shop; an employee may only claim an
 * invite addressed to their verified email, exactly as written;
 * shop data is readable/writable by the owner and active members)
 * are documented in the README and must be published by the owner
 * in the Firebase Console. Until then every call here fails with a
 * permission message and the app keeps working locally/offline.
 */
class ShopMembershipManager(
    private val firestore: FirebaseFirestore =
        FirebaseFirestore.getInstance()
) {

    /** memberships/{uid} from the server, or why it could not be read. */
    suspend fun fetchMembership(uid: String): MembershipLookup<ShopMembership> =
        withContext(Dispatchers.IO) {
            try {
                val snapshot = withTimeoutOrNull(TIMEOUT_MS) {
                    firestore.collection(MEMBERSHIPS).document(uid)
                        .get(Source.SERVER).await()
                } ?: return@withContext MembershipLookup.Failed(OFFLINE_MESSAGE)
                val data = snapshot.data
                    ?: return@withContext MembershipLookup.NotFound
                val membership = membershipFrom(uid, data)
                if (membership.isValid) {
                    MembershipLookup.Found(membership)
                } else {
                    MembershipLookup.Failed(
                        tr("بيانات عضوية المحل غير صالحة — راجع المدير")
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                MembershipLookup.Failed(friendlyError(e))
            }
        }

    /** invites/{normalizedEmail} from the server. */
    suspend fun fetchInvite(email: String): MembershipLookup<ShopInvite> =
        withContext(Dispatchers.IO) {
            val normalized = ShopMemberships.normalizeEmail(email)
            if (normalized.isEmpty()) {
                return@withContext MembershipLookup.NotFound
            }
            try {
                val snapshot = withTimeoutOrNull(TIMEOUT_MS) {
                    firestore.collection(INVITES).document(normalized)
                        .get(Source.SERVER).await()
                } ?: return@withContext MembershipLookup.Failed(OFFLINE_MESSAGE)
                val data = snapshot.data
                    ?: return@withContext MembershipLookup.NotFound
                val invite = inviteFrom(normalized, data)
                if (invite.isValid) {
                    MembershipLookup.Found(invite)
                } else {
                    MembershipLookup.Failed(
                        tr("دعوة ربط الحساب غير صالحة — راجع المدير")
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                MembershipLookup.Failed(friendlyError(e))
            }
        }

    /**
     * Employee claims their invite: writes memberships/{uid} exactly
     * as the invite specifies and deletes the invite, in one atomic
     * batch. The rules re-check the invite server-side, so a tampered
     * claim (different shop/role/name) is rejected. Returns null on
     * success, else an Arabic error message.
     */
    suspend fun claimInvite(
        invite: ShopInvite,
        uid: String,
        email: String
    ): String? = writeCall {
        val membership = ShopMemberships.claim(invite, uid, email)
        val batch = firestore.batch()
        batch.set(
            firestore.collection(MEMBERSHIPS).document(uid),
            membershipData(membership)
        )
        batch.delete(
            firestore.collection(INVITES).document(invite.email)
        )
        batch.commit().await()
    }

    /**
     * Manager writes (or refreshes) a membership: their own row, a
     * newly created employee, a legacy local employee being migrated
     * to the cloud, or an active-flag change. Returns null on
     * success, else an Arabic error message.
     */
    suspend fun writeMembership(membership: ShopMembership): String? =
        writeCall {
            firestore.collection(MEMBERSHIPS).document(membership.uid)
                .set(membershipData(membership)).await()
        }

    /** Manager links an existing account by email (creates an invite). */
    suspend fun writeInvite(invite: ShopInvite): String? = writeCall {
        firestore.collection(INVITES).document(invite.email)
            .set(
                mapOf(
                    "ownerUid" to invite.ownerUid,
                    "role" to invite.role,
                    "name" to invite.name,
                    "email" to invite.email,
                    "active" to invite.active
                )
            ).await()
    }

    /** Manager cancels a pending invite. */
    suspend fun deleteInvite(email: String): String? = writeCall {
        val normalized = ShopMemberships.normalizeEmail(email)
        if (normalized.isNotEmpty()) {
            firestore.collection(INVITES).document(normalized)
                .delete().await()
        }
    }

    /**
     * All memberships of one shop (manager refreshing the employee
     * list, e.g. to see an invite that was claimed on the
     * employee's phone). Failed when offline/rules deny the query.
     */
    suspend fun fetchShopMembers(
        ownerUid: String
    ): MembershipLookup<List<ShopMembership>> =
        withContext(Dispatchers.IO) {
            try {
                val snapshot = withTimeoutOrNull(TIMEOUT_MS) {
                    firestore.collection(MEMBERSHIPS)
                        .whereEqualTo("ownerUid", ownerUid)
                        .get(Source.SERVER).await()
                } ?: return@withContext MembershipLookup.Failed(OFFLINE_MESSAGE)
                val members = snapshot.documents.mapNotNull { doc ->
                    doc.data?.let { membershipFrom(doc.id, it) }
                        ?.takeIf { it.isValid }
                }
                MembershipLookup.Found(members)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                MembershipLookup.Failed(friendlyError(e))
            }
        }

    /** Pending invites of one shop (manager view, cancellable). */
    suspend fun fetchShopInvites(
        ownerUid: String
    ): MembershipLookup<List<ShopInvite>> =
        withContext(Dispatchers.IO) {
            try {
                val snapshot = withTimeoutOrNull(TIMEOUT_MS) {
                    firestore.collection(INVITES)
                        .whereEqualTo("ownerUid", ownerUid)
                        .get(Source.SERVER).await()
                } ?: return@withContext MembershipLookup.Failed(OFFLINE_MESSAGE)
                val invites = snapshot.documents.mapNotNull { doc ->
                    doc.data?.let { inviteFrom(doc.id, it) }
                        ?.takeIf { it.isValid }
                }
                MembershipLookup.Found(invites)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                MembershipLookup.Failed(friendlyError(e))
            }
        }

    private fun membershipData(m: ShopMembership): Map<String, Any> =
        mapOf(
            "ownerUid" to m.ownerUid,
            "role" to m.role,
            "name" to m.name,
            "email" to m.email,
            "active" to m.active
        )

    private fun membershipFrom(
        uid: String,
        data: Map<String, Any?>
    ): ShopMembership = ShopMembership(
        uid = uid,
        ownerUid = data["ownerUid"] as? String ?: "",
        role = data["role"] as? String ?: Roles.EMPLOYEE,
        name = data["name"] as? String ?: "",
        email = data["email"] as? String ?: "",
        active = data["active"] as? Boolean ?: false
    )

    private fun inviteFrom(
        email: String,
        data: Map<String, Any?>
    ): ShopInvite = ShopInvite(
        email = email,
        ownerUid = data["ownerUid"] as? String ?: "",
        role = data["role"] as? String ?: Roles.EMPLOYEE,
        name = data["name"] as? String ?: "",
        active = data["active"] as? Boolean ?: false
    )

    /**
     * Runs one Firestore write with a timeout. Firestore persistence
     * may still deliver a timed-out write later; callers treat a
     * timeout as "not confirmed" and the manager-side refresh on
     * sign-in reconciles the state.
     */
    private suspend fun writeCall(block: suspend () -> Unit): String? =
        withContext(Dispatchers.IO) {
            try {
                val done = withTimeoutOrNull(TIMEOUT_MS) {
                    block()
                    true
                }
                if (done == true) null else OFFLINE_MESSAGE
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                friendlyError(e)
            }
        }

    /** Short Arabic message; never leaks raw exceptions. */
    private fun friendlyError(e: Exception): String {
        val code = (e as? FirebaseFirestoreException)?.code
        val raw = (e.message ?: "").lowercase()
        val notEnabled = "has not been used" in raw ||
            "is disabled" in raw ||
            "not enabled" in raw ||
            "does not exist" in raw ||
            "database (default) does not exist" in raw
        return when {
            notEnabled ->
                tr("المزامنة السحابية غير مفعّلة بعد — فعّل Firestore من Firebase Console")
            code == FirebaseFirestoreException.Code.UNAUTHENTICATED ->
                tr("انتهت جلسة تسجيل الدخول — سجّل الدخول مجدداً")
            code == FirebaseFirestoreException.Code.PERMISSION_DENIED ->
                tr("رفض Firestore الوصول — تأكد أن قواعد الأمان الجديدة منشورة في Firebase Console")
            code == FirebaseFirestoreException.Code.UNAVAILABLE ||
                code == FirebaseFirestoreException.Code.DEADLINE_EXCEEDED ->
                OFFLINE_MESSAGE
            else -> tr("تعذّر الوصول إلى بيانات عضوية المحل — حاول مجدداً")
        }
    }

    private companion object {
        const val MEMBERSHIPS = "memberships"
        const val INVITES = "invites"
        const val TIMEOUT_MS = 15_000L

        // Getter, not a cached val: language can switch at runtime.
        val OFFLINE_MESSAGE: String
            get() = tr("لا يوجد اتصال بالإنترنت — تحقق من الشبكة وحاول مجدداً")
    }
}
