package com.moaz.cashier.auth

import com.moaz.cashier.ui.tr

import android.content.Context
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseUser
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Where the account (Firebase) gate currently stands. Decided purely from
 * the locally persisted Firebase session, so an already signed-in and
 * verified user opens the app fully offline — only the auth actions
 * themselves (register, login, verify, reset, creating employees) need
 * internet.
 */
sealed interface FirebaseGateState {
    /** No Firebase session: show login / register / forgot-password. */
    data object SignedOut : FirebaseGateState

    /** Signed in but the email is not confirmed yet: show verify screen. */
    data class NeedsVerification(val email: String) : FirebaseGateState

    /** Signed in with a verified email: resolve the local role mapping. */
    data class SignedIn(val uid: String, val email: String) : FirebaseGateState
}

/** Result of the manager creating an employee account. */
data class CreatedEmployeeAccount(
    val uid: String,
    val email: String,
    /** False if the account was created but the verification email failed. */
    val verificationEmailSent: Boolean
)

/**
 * Real email accounts via Firebase Auth (spec 4.1.1, v1.4.0): the manager
 * AND every employee sign in with email + password, confirm their email
 * via the link Firebase sends, and can reset a forgotten password by
 * email. There is no PIN anymore. Roles live in the local `users` mapping
 * table keyed by Firebase UID.
 *
 * Requires the Email/Password provider to be enabled in the Firebase
 * console (Authentication -> Sign-in method) for project cashier-mz.
 */
class FirebaseAuthManager(
    private val appContext: Context,
    private val auth: FirebaseAuth = FirebaseAuth.getInstance()
) {

    fun currentUser(): FirebaseUser? = auth.currentUser

    fun currentEmail(): String? = auth.currentUser?.email

    /** Local-only gate decision; never touches the network. */
    fun gateState(): FirebaseGateState {
        val user = auth.currentUser ?: return FirebaseGateState.SignedOut
        val email = user.email ?: ""
        return if (user.isEmailVerified) {
            FirebaseGateState.SignedIn(uid = user.uid, email = email)
        } else {
            FirebaseGateState.NeedsVerification(email)
        }
    }

    fun addAuthStateListener(onChanged: () -> Unit) {
        auth.addAuthStateListener { onChanged() }
    }

    /**
     * Creates the account and immediately sends the verification email.
     * On success the user is signed in but unverified, so the gate moves
     * to [FirebaseGateState.NeedsVerification].
     */
    suspend fun register(email: String, password: String): Result<FirebaseUser> =
        authCall {
            val result = auth.createUserWithEmailAndPassword(email, password).await()
            val user = result.user
                ?: throw IllegalStateException(tr("لم يتم إنشاء الحساب"))
            try {
                user.sendEmailVerification().await()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // The account WAS created (and is signed in, unverified);
                // only the verification email failed. Say so accurately:
                // the verify screen offers resend, and re-registering
                // with the same email would fail as already-in-use.
                throw IllegalStateException(
                    tr("أُنشئ الحساب، لكن تعذّر إرسال رابط التأكيد — ") +
                        tr("اطلب رابطاً جديداً من شاشة تأكيد الإيميل")
                )
            }
            user
        }

    suspend fun login(email: String, password: String): Result<FirebaseUser> =
        authCall {
            val result = auth.signInWithEmailAndPassword(email, password).await()
            result.user ?: throw IllegalStateException(tr("تعذر تسجيل الدخول"))
        }

    /**
     * The manager creates an employee account from inside the app WITHOUT
     * disturbing their own session: the account is created on a secondary
     * FirebaseApp instance (same project options, different name), the
     * verification email is sent to the employee, and the secondary
     * instance is signed out again. The employee then confirms their email
     * and signs in with the temporary password the manager set; they can
     * change it anytime via «نسيت كلمة السر».
     */
    suspend fun createEmployeeAccount(
        email: String,
        temporaryPassword: String
    ): Result<CreatedEmployeeAccount> = authCall {
        val secondaryApp = try {
            FirebaseApp.getInstance(SECONDARY_APP_NAME)
        } catch (e: IllegalStateException) {
            FirebaseApp.initializeApp(
                appContext,
                FirebaseApp.getInstance().options,
                SECONDARY_APP_NAME
            )
        }
        val secondaryAuth = FirebaseAuth.getInstance(secondaryApp)
        try {
            val result = secondaryAuth
                .createUserWithEmailAndPassword(email, temporaryPassword)
                .await()
            val employee = result.user
                ?: throw IllegalStateException(tr("لم يتم إنشاء حساب الموظف"))
            val verificationSent = try {
                employee.sendEmailVerification().await()
                true
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // Account exists; the employee can re-request the link from
                // the verify screen after signing in.
                false
            }
            CreatedEmployeeAccount(
                uid = employee.uid,
                email = employee.email ?: email,
                verificationEmailSent = verificationSent
            )
        } finally {
            secondaryAuth.signOut()
        }
    }

    /** Re-sends the verification email to the signed-in user. */
    suspend fun resendVerification(): Result<Unit> = authCall {
        val user = auth.currentUser
            ?: throw IllegalStateException(tr("لا يوجد حساب مسجل الدخول"))
        user.sendEmailVerification().await()
        Unit
    }

    /**
     * Reloads the user from Firebase (needs internet) and reports whether
     * the email is now verified.
     */
    suspend fun reloadAndCheckVerified(): Result<Boolean> = authCall {
        val user = auth.currentUser
            ?: throw IllegalStateException(tr("لا يوجد حساب مسجل الدخول"))
        try {
            user.reload().await()
        } catch (e: FirebaseAuthInvalidUserException) {
            // Account deleted/disabled server-side: the local session
            // is dead — sign out so the gate resolves to SignedOut
            // instead of trapping the user in the app.
            auth.signOut()
            throw e
        }
        auth.currentUser?.isEmailVerified == true
    }

    /**
     * Opportunistic startup reload: refreshes the persisted session from
     * Firebase when online (catching a verified email, a disabled or
     * deleted account) without ever blocking offline entry. Returns true
     * if the reload completed, false when offline/timed out/no session —
     * in which case the caller keeps using the local gate decision.
     * The ONE failure that signs out is
     * [FirebaseAuthInvalidUserException] (account deleted/disabled
     * server-side): the session can never work again, so sign out
     * and return true so the caller re-resolves the gate. Every
     * other error (offline, timeout) keeps offline entry.
     */
    suspend fun reloadQuietly(): Boolean {
        val user = auth.currentUser ?: return false
        return try {
            withTimeoutOrNull(RELOAD_TIMEOUT_MS) {
                user.reload().await()
                true
            } ?: false
        } catch (e: CancellationException) {
            throw e
        } catch (e: FirebaseAuthInvalidUserException) {
            auth.signOut()
            true
        } catch (e: Exception) {
            false
        }
    }

    suspend fun sendPasswordReset(email: String): Result<Unit> = authCall {
        auth.sendPasswordResetEmail(email).await()
        Unit
    }

    fun signOut() {
        auth.signOut()
    }

    /** Clear Arabic message for any auth failure. */
    fun arabicError(error: Throwable): String = when (error) {
        is FirebaseNetworkException ->
            tr("لا يوجد اتصال بالإنترنت — تحقق من الشبكة وحاول مجدداً")
        is FirebaseAuthException -> when (error.errorCode) {
            "ERROR_INVALID_EMAIL" ->
                tr("صيغة الإيميل غير صحيحة")
            "ERROR_WEAK_PASSWORD" ->
                tr("كلمة السر ضعيفة — اختر 6 أحرف أو أكثر")
            "ERROR_EMAIL_ALREADY_IN_USE" ->
                tr("هذا الإيميل مسجل مسبقاً — سجّل الدخول أو استعد كلمة السر")
            "ERROR_WRONG_PASSWORD", "ERROR_INVALID_CREDENTIAL" ->
                tr("الإيميل أو كلمة السر غير صحيحة")
            "ERROR_USER_NOT_FOUND" ->
                tr("لا يوجد حساب بهذا الإيميل — أنشئ حساباً جديداً")
            "ERROR_USER_DISABLED" ->
                tr("هذا الحساب معطّل — تواصل مع الدعم")
            "ERROR_USER_TOKEN_EXPIRED", "ERROR_INVALID_USER_TOKEN" ->
                tr("انتهت جلسة تسجيل الدخول — سجّل الدخول مجدداً")
            "ERROR_TOO_MANY_REQUESTS" ->
                tr("محاولات كثيرة — انتظر قليلاً ثم حاول مجدداً")
            "ERROR_OPERATION_NOT_ALLOWED" ->
                tr("تسجيل الدخول بالإيميل غير مفعّل في إعدادات Firebase")
            "ERROR_NETWORK_REQUEST_FAILED" ->
                tr("لا يوجد اتصال بالإنترنت — تحقق من الشبكة وحاول مجدداً")
            else -> tr("حدث خطأ غير متوقع — حاول مجدداً")
        }
        else -> error.message?.takeIf { it.isNotBlank() }
            ?: tr("حدث خطأ غير متوقع — حاول مجدداً")
    }

    /** Like runCatching, but never swallows coroutine cancellation. */
    private suspend fun <T> authCall(block: suspend () -> T): Result<T> =
        try {
            Result.success(block())
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }

    private companion object {
        const val SECONDARY_APP_NAME = "cashier-employee-creator"

        /** Cap for the opportunistic startup reload so it never hangs. */
        const val RELOAD_TIMEOUT_MS = 10_000L
    }
}
