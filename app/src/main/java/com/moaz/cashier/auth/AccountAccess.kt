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
     * themselves and never another manager.
     */
    fun canModifyEmployee(actor: User?, target: User): Boolean =
        canManageEmployees(actor) &&
            target.role == Roles.EMPLOYEE &&
            target.uid != actor?.uid
}

/** Top-level account gate shown by MainActivity. */
sealed interface AccountState {
    /** Still loading the local account mappings. */
    data object Loading : AccountState

    /** No Firebase session: login / register / forgot-password. */
    data object SignedOut : AccountState

    /** Signed in, email not confirmed yet. */
    data class NeedsVerification(val email: String) : AccountState

    /** First run: verified account, no manager on this device yet. */
    data class NeedsManagerSetup(val email: String) : AccountState

    /** Verified account that may not enter (disabled / not linked). */
    data class Blocked(val message: String) : AccountState

    /** Inside the app with this user's role. */
    data class Ready(val user: User) : AccountState
}
