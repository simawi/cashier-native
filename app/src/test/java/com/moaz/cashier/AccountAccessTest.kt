package com.moaz.cashier

import com.moaz.cashier.auth.AccountAccess
import com.moaz.cashier.auth.AccountDecision
import com.moaz.cashier.data.Roles
import com.moaz.cashier.data.User
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** JVM unit tests for the local account-mapping access decision. */
class AccountAccessTest {

    private fun user(
        uid: String = "uid-1",
        role: String = Roles.EMPLOYEE,
        active: Boolean = true,
        ownerUid: String = ""
    ) = User(
        uid = uid,
        name = "موظف",
        email = "emp@example.com",
        role = role,
        active = active,
        ownerUid = ownerUid,
        createdAt = 0L
    )

    @Test
    fun decide_mappedActiveEntersWithRole() {
        val manager = user(role = Roles.MANAGER)
        assertEquals(
            AccountDecision.Enter(manager),
            AccountAccess.decide(manager, managerExists = true)
        )
        val employee = user()
        assertEquals(
            AccountDecision.Enter(employee),
            AccountAccess.decide(employee, managerExists = true)
        )
    }

    @Test
    fun decide_mappedDisabledIsBlocked() {
        assertEquals(
            AccountDecision.Disabled,
            AccountAccess.decide(user(active = false), managerExists = true)
        )
    }

    @Test
    fun decide_unmappedWithManagerIsNotLinked() {
        assertEquals(
            AccountDecision.NotLinked,
            AccountAccess.decide(mapping = null, managerExists = true)
        )
    }

    @Test
    fun decide_unmappedWithoutManagerIsFirstManager() {
        assertEquals(
            AccountDecision.FirstManager,
            AccountAccess.decide(mapping = null, managerExists = false)
        )
    }

    @Test
    fun canManageEmployees_onlyActiveManager() {
        assertTrue(AccountAccess.canManageEmployees(user(role = Roles.MANAGER)))
        assertFalse(
            AccountAccess.canManageEmployees(
                user(role = Roles.MANAGER, active = false)
            )
        )
        assertFalse(AccountAccess.canManageEmployees(user()))
        assertFalse(AccountAccess.canManageEmployees(null))
    }

    @Test
    fun canModifyEmployee_neverSelfOrAnotherManager() {
        val manager = user(uid = "mgr", role = Roles.MANAGER)
        assertTrue(AccountAccess.canModifyEmployee(manager, user(uid = "emp")))
        assertFalse(AccountAccess.canModifyEmployee(manager, manager))
        assertFalse(
            AccountAccess.canModifyEmployee(
                manager, user(uid = "mgr2", role = Roles.MANAGER)
            )
        )
        assertFalse(AccountAccess.canModifyEmployee(user(), user(uid = "emp")))
        // Own shop's employee (ownerUid = manager) and legacy blank
        // ownerUid rows stay modifiable; another shop's do not.
        assertTrue(
            AccountAccess.canModifyEmployee(
                manager, user(uid = "emp", ownerUid = "mgr")
            )
        )
        assertFalse(
            AccountAccess.canModifyEmployee(
                manager, user(uid = "emp", ownerUid = "other-shop")
            )
        )
    }
}
