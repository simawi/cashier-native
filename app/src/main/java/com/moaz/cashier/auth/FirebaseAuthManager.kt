package com.moaz.cashier.auth

import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseUser
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await

/**
 * Where the owner-account (Firebase) gate currently stands. Decided purely
 * from the locally persisted Firebase session, so an already signed-in and
 * verified owner opens the app fully offline — only the auth actions
 * themselves (register, login, verify, reset) need internet.
 */
sealed interface FirebaseGateState {
    /** No Firebase session: show login / register / forgot-password. */
    data object SignedOut : FirebaseGateState

    /** Signed in but the email is not confirmed yet: show verify screen. */
    data class NeedsVerification(val email: String) : FirebaseGateState

    /** Signed in with a verified email: proceed to the PIN flow. */
    data class SignedIn(val email: String) : FirebaseGateState
}

/**
 * Real owner account via Firebase Auth (spec 4.1.1): registration with
 * email + password, a verification link sent to the email by Firebase,
 * login, and password reset by email. The local manager/employee PIN flow
 * is unchanged and runs after this gate.
 *
 * Requires the Email/Password provider to be enabled in the Firebase
 * console (Authentication -> Sign-in method) for project cashier-mz.
 */
class FirebaseAuthManager(
    private val auth: FirebaseAuth = FirebaseAuth.getInstance()
) {

    fun currentUser(): FirebaseUser? = auth.currentUser

    fun currentEmail(): String? = auth.currentUser?.email

    /** Local-only gate decision; never touches the network. */
    fun gateState(): FirebaseGateState {
        val user = auth.currentUser ?: return FirebaseGateState.SignedOut
        val email = user.email ?: ""
        return if (user.isEmailVerified) {
            FirebaseGateState.SignedIn(email)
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
                ?: throw IllegalStateException("لم يتم إنشاء الحساب")
            user.sendEmailVerification().await()
            user
        }

    suspend fun login(email: String, password: String): Result<FirebaseUser> =
        authCall {
            val result = auth.signInWithEmailAndPassword(email, password).await()
            result.user ?: throw IllegalStateException("تعذر تسجيل الدخول")
        }

    /** Re-sends the verification email to the signed-in user. */
    suspend fun resendVerification(): Result<Unit> = authCall {
        val user = auth.currentUser
            ?: throw IllegalStateException("لا يوجد حساب مسجل الدخول")
        user.sendEmailVerification().await()
        Unit
    }

    /**
     * Reloads the user from Firebase (needs internet) and reports whether
     * the email is now verified.
     */
    suspend fun reloadAndCheckVerified(): Result<Boolean> = authCall {
        val user = auth.currentUser
            ?: throw IllegalStateException("لا يوجد حساب مسجل الدخول")
        user.reload().await()
        auth.currentUser?.isEmailVerified == true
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
            "لا يوجد اتصال بالإنترنت — تحقق من الشبكة وحاول مجدداً"
        is FirebaseAuthException -> when (error.errorCode) {
            "ERROR_INVALID_EMAIL" ->
                "صيغة الإيميل غير صحيحة"
            "ERROR_WEAK_PASSWORD" ->
                "كلمة السر ضعيفة — اختر 6 أحرف أو أكثر"
            "ERROR_EMAIL_ALREADY_IN_USE" ->
                "هذا الإيميل مسجل مسبقاً — سجّل الدخول أو استعد كلمة السر"
            "ERROR_WRONG_PASSWORD", "ERROR_INVALID_CREDENTIAL" ->
                "الإيميل أو كلمة السر غير صحيحة"
            "ERROR_USER_NOT_FOUND" ->
                "لا يوجد حساب بهذا الإيميل — أنشئ حساباً جديداً"
            "ERROR_USER_DISABLED" ->
                "هذا الحساب معطّل — تواصل مع الدعم"
            "ERROR_TOO_MANY_REQUESTS" ->
                "محاولات كثيرة — انتظر قليلاً ثم حاول مجدداً"
            "ERROR_OPERATION_NOT_ALLOWED" ->
                "تسجيل الدخول بالإيميل غير مفعّل في إعدادات Firebase"
            "ERROR_NETWORK_REQUEST_FAILED" ->
                "لا يوجد اتصال بالإنترنت — تحقق من الشبكة وحاول مجدداً"
            else -> "حدث خطأ غير متوقع — حاول مجدداً"
        }
        else -> error.message?.takeIf { it.isNotBlank() }
            ?: "حدث خطأ غير متوقع — حاول مجدداً"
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
}
