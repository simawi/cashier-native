package com.moaz.cashier.auth

import com.moaz.cashier.data.Roles

/**
 * Cloud shop membership (v1.10.15): how an employee account finds
 * its shop on ANY phone, not only the manager's device.
 *
 * Firestore layout (see README for the exact security rules the
 * owner must publish):
 *  - memberships/{uid} = {ownerUid, role, name, email, active}
 *    Written by the manager when creating an employee (the new
 *    account's UID is known from the secondary FirebaseApp), or
 *    claimed by the employee from an invite. The manager also has
 *    a membership row with ownerUid = their own UID.
 *  - invites/{normalizedEmail} = {ownerUid, role, name, email, active}
 *    Written by the manager to link an EXISTING account by email.
 *    On sign-in, an account with no local mapping and no membership
 *    checks for an invite, claims it (writes its membership and
 *    deletes the invite in one batch) and enters as an employee.
 *
 * On membership found, the app creates the local `users` mapping
 * with that role and ownerUid, so sync runs under
 * shops/{managerUid}/... for employees too. Offline, an existing
 * local mapping keeps working exactly as before.
 *
 * This file is pure JVM logic (no Firebase) so it is unit-testable;
 * sync/ShopMembershipManager.kt does the Firestore I/O.
 */
data class ShopMembership(
    val uid: String,
    val ownerUid: String,
    /** Roles.MANAGER | Roles.EMPLOYEE */
    val role: String,
    val name: String,
    val email: String,
    val active: Boolean
) {
    val isManager: Boolean get() = role == Roles.MANAGER

    /** A membership is only trusted when every field is sane. */
    val isValid: Boolean
        get() = uid.isNotBlank() && ownerUid.isNotBlank() &&
            (role == Roles.MANAGER || role == Roles.EMPLOYEE) &&
            name.isNotBlank() &&
            (role != Roles.MANAGER || ownerUid == uid)
}

data class ShopInvite(
    /** Normalized email; also the Firestore document id. */
    val email: String,
    val ownerUid: String,
    /** Roles.EMPLOYEE (invites never grant manager). */
    val role: String,
    val name: String,
    val active: Boolean
) {
    val isValid: Boolean
        get() = email.isNotBlank() && ownerUid.isNotBlank() &&
            role == Roles.EMPLOYEE && name.isNotBlank()
}

object ShopMemberships {

    /**
     * Invite document id for an email: trimmed and lower-cased.
     * Returns "" for input that cannot be an email address, so a
     * malformed invite is never written or looked up.
     */
    fun normalizeEmail(email: String): String {
        val clean = email.trim().lowercase()
        val at = clean.indexOf('@')
        if (at <= 0 || at != clean.lastIndexOf('@') ||
            at == clean.lastIndex || '.' !in clean.substring(at) ||
            clean.any { it.isWhitespace() || it == '/' }
        ) {
            return ""
        }
        return clean
    }

    fun isValidEmail(email: String): Boolean =
        normalizeEmail(email).isNotEmpty()

    /**
     * The membership an employee claims from [invite]: same shop,
     * role and name the manager wrote, bound to the employee's own
     * UID and verified email.
     */
    fun claim(invite: ShopInvite, uid: String, email: String): ShopMembership =
        ShopMembership(
            uid = uid,
            ownerUid = invite.ownerUid,
            role = invite.role,
            name = invite.name,
            email = normalizeEmail(email).ifBlank { email.trim() },
            active = invite.active
        )
}
