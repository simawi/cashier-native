package com.moaz.cashier.auth

import com.moaz.cashier.data.Roles
import com.moaz.cashier.data.User

/**
 * Pure account-access decision (v1.4.0), kept free of Android/Firebase so
 * it is unit-testable on the JVM.
 *
 * Everyone signs in with a real email + password account (Firebase Auth).
 * What they may do on THIS device comes from the local mapping row keyed
 * by their Firebase UID:
 *  - mapped + active      -> enter with that role
 *  - mapped + disabled    -> blocked, ask the manager
 *  - unmapped, shop has a manager -> not linked to this shop
 *  - unmapped, no manager yet     -> first run: become the manager
 *
 * Since v1.10.15 an unmapped account first checks its cloud shop
 * membership / invite (memberships/{uid}, invites/{email}) before
 * this local decision is applied, so an employee finds their shop
 * on any phone; see CashierViewModel.resolveAccountState.
 */
sealed interface AccountDecision {
    data class Enter(val user: User) : AccountDecision
    data object Disabled : AccountDecision
    data object NotLinked : AccountDecision
    data object FirstManager : AccountDecision
}

object AccountAccess {

    fun decide(mapping: User?, managerExists: Boolean): AccountDecision =
        when {
            mapping != null && mapping.active -> AccountDecision.Enter(mapping)
            mapping != null -> AccountDecision.Disabled
            managerExists -> AccountDecision.NotLinked
            else -> AccountDecision.FirstManager
        }

    /** Only an active manager may create/disable/remove employee accounts. */
    fun canManageEmployees(actor: User?): Boolean =
        actor != null && actor.active && actor.role == Roles.MANAGER

    /**
     * A manager may disable/enable or remove an employee mapping, but never
     * themselves, never another manager, and never an employee of another
     * shop: a non-blank target [User.ownerUid] must be this manager's shop
     * (their own UID, or the owner recorded on their row). A blank target
     * ownerUid is a legacy local row from before shop membership existed;
     * it belongs to this device's shop and is backfilled when the manager
     * signs in, so it stays modifiable.
     */
    fun canModifyEmployee(actor: User?, target: User): Boolean {
        if (!canManageEmployees(actor) || actor == null) return false
        if (target.role != Roles.EMPLOYEE || target.uid == actor.uid) {
            return false
        }
        val shopOwnerUid = actor.ownerUid.ifBlank { actor.uid }
        return target.ownerUid.isBlank() ||
            target.ownerUid == shopOwnerUid
    }
}

/** Top-level account gate shown by MainActivity. */
sealed interface AccountState {
    /** Still loading the local account mappings. */
    data object Loading : AccountState

    /** No Firebase session: login / register / forgot-password. */
    data object SignedOut : AccountState

    /** Signed in, email not confirmed yet. */
    data class NeedsVerification(val email: String) : AccountState

    /**
     * Verified account with no local mapping: checking its cloud
     * shop membership / invite before deciding (v1.10.15).
     */
    data class CheckingMembership(val email: String) : AccountState

    /**
     * First run: verified account, no manager on this device yet.
     * [membershipChecked] is true only when the online membership /
     * invite check confirmed this account belongs to no shop; when
     * false (offline / check failed) creating a new shop requires
     * the explicit «إنشاء محل جديد» choice on the setup screen, so
     * an employee can never accidentally become manager of an empty
     * shop because the check could not run.
     */
    data class NeedsManagerSetup(
        val email: String,
        val membershipChecked: Boolean = true,
        val checkMessage: String? = null
    ) : AccountState

    /**
     * Verified account that may not enter (disabled / not linked /
     * membership check could not run). [canRetry] shows the
     * re-check button (e.g. after the manager links the account or
     * connectivity returns).
     */
    data class Blocked(
        val message: String,
        val canRetry: Boolean = true
    ) : AccountState

    /** Inside the app with this user's role. */
    data class Ready(val user: User) : AccountState
}
