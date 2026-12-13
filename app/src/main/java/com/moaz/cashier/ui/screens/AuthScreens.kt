package com.moaz.cashier.ui.screens

import com.moaz.cashier.ui.tr
import com.moaz.cashier.ui.trf

import android.util.Patterns
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockReset
import androidx.compose.material.icons.filled.Login
import androidx.compose.material.icons.filled.Logout
import androidx.compose.material.icons.filled.MarkEmailRead
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.moaz.cashier.R
import com.moaz.cashier.ui.CashierViewModel
import com.moaz.cashier.ui.rememberIsCompact
import com.moaz.cashier.data.BusinessTypes
import com.moaz.cashier.ui.components.AppCard
import com.moaz.cashier.ui.components.BusinessTypeSelector
import com.moaz.cashier.ui.components.AppTextField
import com.moaz.cashier.ui.components.IconBadge
import com.moaz.cashier.ui.components.PrimaryButton
import com.moaz.cashier.ui.components.SecondaryButton
import com.moaz.cashier.ui.components.readableSemanticColor
import com.moaz.cashier.ui.theme.MzColors
import com.moaz.cashier.ui.theme.MzElevation
import com.moaz.cashier.ui.theme.MzGradients
import com.moaz.cashier.ui.theme.MzRadius
import com.moaz.cashier.ui.theme.MzSpacing
import kotlinx.coroutines.delay

/**
 * Account gate (spec 4.1.1, v1.4.0): real registration/login with email +
 * password via Firebase Auth for the manager AND employees, with a
 * verification link sent to the email. Once signed in and verified, the
 * session persists and the app opens offline; the role comes from the
 * local mapping keyed by Firebase UID. No PIN.
 */

private enum class AuthMode { LOGIN, REGISTER, FORGOT }

@Composable
fun AuthScreen(viewModel: CashierViewModel) {
    var modeName by rememberSaveable { mutableStateOf(AuthMode.LOGIN.name) }
    val mode = AuthMode.values().firstOrNull { it.name == modeName }
        ?: AuthMode.LOGIN

    AuthScaffold(viewModel = viewModel) {
        when (mode) {
            AuthMode.LOGIN -> LoginForm(
                viewModel = viewModel,
                onRegister = { modeName = AuthMode.REGISTER.name },
                onForgot = { modeName = AuthMode.FORGOT.name }
            )
            AuthMode.REGISTER -> RegisterForm(
                viewModel = viewModel,
                onLogin = { modeName = AuthMode.LOGIN.name }
            )
            AuthMode.FORGOT -> ForgotPasswordForm(
                viewModel = viewModel,
                onBack = { modeName = AuthMode.LOGIN.name }
            )
        }
    }
}

/** Shown while the signed-in user's email is not confirmed yet. */
@Composable
fun VerifyEmailScreen(viewModel: CashierViewModel, email: String) {
    var checking by remember { mutableStateOf(false) }
    var resending by remember { mutableStateOf(false) }
    var cooldown by remember { mutableIntStateOf(0) }
    var error by remember { mutableStateOf<String?>(null) }
    var info by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(cooldown) {
        if (cooldown > 0) {
            delay(1000)
            cooldown -= 1
        }
    }

    AuthScaffold(viewModel = viewModel) {
        AppCard(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(20.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                IconBadge(
                    icon = Icons.Filled.MarkEmailRead,
                    color = MzColors.Accent,
                    size = 64.dp,
                    iconSize = 32.dp
                )
                Text(
                    tr("أكّد إيميلك"),
                    style = MaterialTheme.typography.titleLarge,
                    textAlign = TextAlign.Center
                )
                Text(
                    tr("أرسلنا رابط تأكيد إلى:"),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                Text(
                    email,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    tr("افتح بريدك الإلكتروني واضغط رابط التأكيد، ") +
                        tr("ثم عد إلى هنا واضغط «لقد أكدت حسابي». ") +
                        tr("إذا لم تصلك الرسالة، تحقق من مجلد الرسائل غير المرغوبة (Spam)."),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                error?.let { AuthErrorBanner(it) }
                info?.let { AuthSuccessBanner(it) }
                PrimaryButton(
                    text = tr("لقد أكدت حسابي"),
                    onClick = {
                        if (checking) return@PrimaryButton
                        checking = true
                        error = null
                        info = null
                        viewModel.firebaseCheckVerified { verified, message ->
                            checking = false
                            when {
                                verified -> Unit // gate resolves the local role mapping
                                message != null -> error = message
                                else -> error =
                                    tr("لم يتأكد البريد الإلكتروني بعد — افتح رابط التأكيد ") +
                                        tr("في بريدك أولاً ثم حاول مجدداً")
                            }
                        }
                    },
                    loading = checking,
                    modifier = Modifier.fillMaxWidth(),
                    icon = Icons.Filled.CheckCircle
                )
                SecondaryButton(
                    text = when {
                        resending -> tr("جارٍ الإرسال…")
                        cooldown > 0 -> trf("إعادة الإرسال بعد %s ثانية", cooldown)
                        else -> tr("إعادة إرسال رابط التأكيد")
                    },
                    onClick = {
                        if (resending || cooldown > 0) return@SecondaryButton
                        resending = true
                        error = null
                        info = null
                        viewModel.firebaseResendVerification { message ->
                            resending = false
                            if (message == null) {
                                cooldown = 60
                                info = tr("أرسلنا رابط تأكيد جديد إلى إيميلك")
                            } else {
                                error = message
                            }
                        }
                    },
                    enabled = !resending && cooldown == 0 && !checking,
                    modifier = Modifier.fillMaxWidth(),
                    icon = Icons.Filled.Send
                )
                TextButton(
                    onClick = { viewModel.firebaseSignOut() },
                    enabled = !checking && !resending,
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Icon(
                        Icons.Filled.Logout,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(tr("تسجيل الخروج واستخدام حساب آخر"), textAlign = TextAlign.Center)
                }
            }
        }
    }
}

private fun submitLogin(
    viewModel: CashierViewModel,
    email: String,
    password: String,
    loading: Boolean,
    setLoading: (Boolean) -> Unit,
    setError: (String?) -> Unit
) {
    if (loading) return
    val validation = validateEmail(email)
        ?: if (password.isEmpty()) tr("اكتب كلمة السر") else null
    if (validation != null) {
        setError(validation)
        return
    }
    setLoading(true)
    // Trim: a pasted email with surrounding spaces must not fail login.
    viewModel.firebaseLogin(email.trim(), password) { message ->
        setLoading(false)
        if (message != null) setError(message)
    }
}

@Composable
private fun LoginForm(
    viewModel: CashierViewModel,
    onRegister: () -> Unit,
    onForgot: () -> Unit
) {
    var email by rememberSaveable { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    AppCard(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(20.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            AuthFormHeader(
                title = tr("تسجيل الدخول"),
                subtitle = tr("ادخل بإيميلك وكلمة السر للمتابعة")
            )
            EmailField(
                value = email,
                onValueChange = { email = it },
                enabled = !loading
            )
            PasswordField(
                value = password,
                onValueChange = { password = it },
                label = tr("كلمة السر"),
                enabled = !loading,
                imeAction = ImeAction.Done,
                onImeAction = { submitLogin(viewModel, email, password, loading,
                    { loading = it }, { error = it }) }
            )
            error?.let { AuthErrorBanner(it) }
            PrimaryButton(
                text = tr("دخول"),
                onClick = {
                    submitLogin(viewModel, email, password, loading,
                        { loading = it }, { error = it })
                },
                loading = loading,
                modifier = Modifier.fillMaxWidth(),
                icon = Icons.Filled.Login
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(
                    onClick = onForgot,
                    enabled = !loading,
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                ) {
                    Text(tr("نسيت كلمة السر؟"), textAlign = TextAlign.Center)
                }
                TextButton(
                    onClick = onRegister,
                    enabled = !loading,
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                ) {
                    Text(tr("إنشاء حساب جديد"), textAlign = TextAlign.Center)
                }
            }
        }
    }
}

@Composable
private fun RegisterForm(
    viewModel: CashierViewModel,
    onLogin: () -> Unit
) {
    var email by rememberSaveable { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    AppCard(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(20.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            AuthFormHeader(
                title = tr("إنشاء حساب المدير"),
                subtitle = tr("أول حساب على الجهاز يصبح المدير — سيصلك رابط تأكيد على بريدك الإلكتروني")
            )
            EmailField(
                value = email,
                onValueChange = { email = it },
                enabled = !loading
            )
            PasswordField(
                value = password,
                onValueChange = { password = it },
                label = tr("كلمة السر (6 أحرف أو أكثر)"),
                enabled = !loading
            )
            PasswordField(
                value = confirmPassword,
                onValueChange = { confirmPassword = it },
                label = tr("تأكيد كلمة السر"),
                enabled = !loading,
                imeAction = ImeAction.Done
            )
            error?.let { AuthErrorBanner(it) }
            PrimaryButton(
                text = tr("إنشاء الحساب"),
                onClick = {
                    if (loading) return@PrimaryButton
                    error = validateEmail(email)
                        ?: when {
                            password.length < 6 ->
                                tr("كلمة السر يجب أن تكون 6 أحرف أو أكثر")
                            password != confirmPassword ->
                                tr("كلمة السر وتأكيدها غير متطابقين")
                            else -> null
                        }
                    if (error != null) return@PrimaryButton
                    loading = true
                    viewModel.firebaseRegister(email.trim(), password) { message ->
                        loading = false
                        if (message != null) error = message
                        // On success the gate moves to the verify screen.
                    }
                },
                loading = loading,
                modifier = Modifier.fillMaxWidth(),
                icon = Icons.Filled.PersonAdd
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    tr("عندك حساب؟"),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                TextButton(
                    onClick = onLogin,
                    enabled = !loading,
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text(tr("سجّل الدخول"))
                }
            }
        }
    }
}

@Composable
private fun ForgotPasswordForm(
    viewModel: CashierViewModel,
    onBack: () -> Unit
) {
    var email by rememberSaveable { mutableStateOf("") }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var sent by remember { mutableStateOf(false) }

    AppCard(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(20.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            AuthFormHeader(
                title = tr("استعادة كلمة السر"),
                subtitle = tr("أدخل بريدك الإلكتروني وسنرسل إليك رابط تعيين كلمة سر جديدة")
            )
            EmailField(
                value = email,
                onValueChange = { email = it },
                enabled = !loading,
                imeAction = ImeAction.Done
            )
            error?.let { AuthErrorBanner(it) }
            if (sent) {
                AuthSuccessBanner(
                    tr("أرسلنا رابط استعادة كلمة السر إلى إيميلك — افتحه واتبع الخطوات")
                )
            }
            PrimaryButton(
                text = tr("إرسال رابط الاستعادة"),
                onClick = {
                    if (loading) return@PrimaryButton
                    error = validateEmail(email)
                    if (error != null) return@PrimaryButton
                    loading = true
                    sent = false
                    viewModel.firebaseSendPasswordReset(email.trim()) { message ->
                        loading = false
                        if (message == null) sent = true else error = message
                    }
                },
                loading = loading,
                modifier = Modifier.fillMaxWidth(),
                icon = Icons.Filled.LockReset
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center
            ) {
                TextButton(
                    onClick = onBack,
                    enabled = !loading,
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text(tr("رجوع لتسجيل الدخول"), textAlign = TextAlign.Center)
                }
            }
        }
    }
}

/**
 * Shared gradient + logo header for the account screens.
 *
 * Adaptive (v1.7.0): Compact (phone) keeps the original top-aligned
 * scrolling column. Medium / Expanded (foldable, tablet, landscape)
 * centers the same content vertically in a card capped at 480dp wide;
 * it stays scrollable when the window is short (landscape), so nothing
 * is clipped.
 */
@Composable
private fun AuthScaffold(
    viewModel: CashierViewModel,
    content: @Composable () -> Unit
) {
    val shopName by viewModel.shopName.collectAsState()
    val isCompact = rememberIsCompact()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.58f),
                        MaterialTheme.colorScheme.background,
                        MaterialTheme.colorScheme.background
                    )
                )
            )
    ) {
        if (isCompact) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    // Edge-to-edge: gradient fills the screen, the
                    // scrolling content clears both system bars and
                    // the keyboard (imePadding after bar padding so
                    // the larger inset wins, never double-counted).
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .imePadding()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 22.dp, vertical = 28.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                AuthScaffoldColumn(
                    viewModel = viewModel,
                    shopName = shopName,
                    maxWidth = 520.dp,
                    content = content
                )
            }
        } else {
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                        .navigationBarsPadding()
                        .imePadding()
                        .verticalScroll(rememberScrollState())
                        // At least one viewport tall (minus the vertical
                        // padding, so it does not always overflow by
                        // 64dp), so the card is vertically centered;
                        // grows and scrolls when content is taller.
                        .heightIn(
                            min = (maxHeight - 64.dp).coerceAtLeast(0.dp)
                        )
                        .padding(horizontal = 32.dp, vertical = 32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Surface(
                        shape = RoundedCornerShape(MzRadius.xl),
                        color = MaterialTheme.colorScheme.surface,
                        shadowElevation = MzElevation.hero,
                        modifier = Modifier
                            .widthIn(max = 480.dp)
                            .fillMaxWidth()
                    ) {
                        Box(
                            modifier = Modifier.padding(
                                horizontal = 24.dp,
                                vertical = 28.dp
                            )
                        ) {
                            AuthScaffoldColumn(
                                viewModel = viewModel,
                                shopName = shopName,
                                maxWidth = 480.dp,
                                content = content
                            )
                        }
                    }
                }
            }
        }
    }
}

/** Logo header, form card, offline note and language switch. */
@Composable
private fun AuthScaffoldColumn(
    viewModel: CashierViewModel,
    shopName: String,
    maxWidth: Dp,
    content: @Composable () -> Unit
) {
            Column(
                modifier = Modifier
                    .widthIn(max = maxWidth)
                    .fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Expressive hero header: brand gradient band carrying
                // the official logo plate and shop name.
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .shadow(
                            elevation = MzElevation.hero,
                            shape = RoundedCornerShape(MzRadius.xl),
                            clip = false
                        )
                        .clip(RoundedCornerShape(MzRadius.xl))
                        .background(MzGradients.hero())
                        .padding(
                            horizontal = MzSpacing.lg,
                            vertical = MzSpacing.lg
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(
                            modifier = Modifier
                                .shadow(
                                    elevation = MzElevation.raised,
                                    shape = RoundedCornerShape(MzRadius.lg),
                                    clip = false
                                )
                                .clip(RoundedCornerShape(MzRadius.lg))
                                .background(Color.Black)
                                .padding(horizontal = 20.dp, vertical = 12.dp)
                        ) {
                            Image(
                                painter = painterResource(
                                    R.drawable.file_000000007d488211985af202f3499654
                                ),
                                contentDescription = tr("شعار CASHIER"),
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.widthIn(max = 238.dp).width(220.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(MzSpacing.md))
                        Text(
                            text = shopName,
                            style = MaterialTheme.typography.headlineSmall,
                            color = Color.White,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 8.dp)
                        )
                        Spacer(modifier = Modifier.height(5.dp))
                        Text(
                            text = "CASHIER",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.85f),
                            textAlign = TextAlign.Center
                        )
                    }
                }
                Spacer(modifier = Modifier.height(28.dp))

                content()

                Spacer(modifier = Modifier.height(22.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(
                        Icons.Filled.Lock,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        tr("تسجيل الدخول مرة واحدة — بعدها يعمل التطبيق دون إنترنت"),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                }
                Spacer(modifier = Modifier.height(16.dp))
                val language by viewModel.language.collectAsState()
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    androidx.compose.material3.FilterChip(
                        shape = RoundedCornerShape(MzRadius.pill),
                        selected = language !=
                            com.moaz.cashier.ui.AppLanguage.ENGLISH,
                        onClick = {
                            viewModel.saveLanguage(
                                com.moaz.cashier.ui.AppLanguage.ARABIC
                            )
                        },
                        label = { Text("العربية") },
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                    androidx.compose.material3.FilterChip(
                        shape = RoundedCornerShape(MzRadius.pill),
                        selected = language ==
                            com.moaz.cashier.ui.AppLanguage.ENGLISH,
                        onClick = {
                            viewModel.saveLanguage(
                                com.moaz.cashier.ui.AppLanguage.ENGLISH
                            )
                        },
                        label = { Text("English") },
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                }
            }
}

@Composable
private fun AuthFormHeader(title: String, subtitle: String) {
    Column {
        Text(title, style = MaterialTheme.typography.titleLarge)
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun EmailField(
    value: String,
    onValueChange: (String) -> Unit,
    enabled: Boolean,
    imeAction: ImeAction = ImeAction.Next
) {
    AppTextField(
        value = value,
        onValueChange = onValueChange,
        label = tr("الإيميل"),
        placeholder = "name@example.com",
        leadingIcon = Icons.Filled.Email,
        keyboardOptions = KeyboardOptions(
            keyboardType = KeyboardType.Email,
            capitalization = KeyboardCapitalization.None,
            autoCorrect = false,
            imeAction = imeAction
        ),
        enabled = enabled,
        modifier = Modifier.fillMaxWidth()
    )
}

@Composable
private fun PasswordField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    enabled: Boolean,
    imeAction: ImeAction = ImeAction.Next,
    onImeAction: (() -> Unit)? = null
) {
    var visible by remember { mutableStateOf(false) }
    AppTextField(
        value = value,
        onValueChange = onValueChange,
        label = label,
        leadingIcon = Icons.Filled.Lock,
        trailingIcon = {
            IconButton(onClick = { visible = !visible }, enabled = enabled) {
                Icon(
                    imageVector = if (visible) {
                        Icons.Filled.VisibilityOff
                    } else {
                        Icons.Filled.Visibility
                    },
                    contentDescription = if (visible) {
                        tr("إخفاء كلمة السر")
                    } else {
                        tr("إظهار كلمة السر")
                    }
                )
            }
        },
        visualTransformation = if (visible) {
            VisualTransformation.None
        } else {
            PasswordVisualTransformation()
        },
        keyboardOptions = KeyboardOptions(
            keyboardType = KeyboardType.Password,
            capitalization = KeyboardCapitalization.None,
            autoCorrect = false,
            imeAction = imeAction
        ),
        // Default actions keep Next moving focus / Done closing the
        // keyboard when no submit handler is wired.
        keyboardActions = if (onImeAction == null) {
            KeyboardActions.Default
        } else {
            KeyboardActions(
                onDone = { onImeAction.invoke() },
                onNext = { onImeAction.invoke() }
            )
        },
        enabled = enabled,
        modifier = Modifier.fillMaxWidth()
    )
}

private fun validateEmail(email: String): String? {
    val trimmed = email.trim()
    return when {
        trimmed.isEmpty() -> tr("اكتب الإيميل")
        !Patterns.EMAIL_ADDRESS.matcher(trimmed).matches() ->
            tr("صيغة الإيميل غير صحيحة")
        else -> null
    }
}

/**
 * First run: a verified account signed in but no manager exists on this
 * device yet — ask for the manager's name and create the mapping.
 */
@Composable
fun ManagerSetupScreen(
    viewModel: CashierViewModel,
    email: String,
    membershipChecked: Boolean = true,
    checkMessage: String? = null
) {
    var name by rememberSaveable { mutableStateOf("") }
    // When the cloud membership check could not run (offline /
    // rules), creating a shop requires this explicit choice — an
    // employee whose check failed must never become manager of an
    // empty shop by accident.
    var explicitNewShop by rememberSaveable { mutableStateOf(false) }
    var businessTypeId by rememberSaveable {
        mutableStateOf(BusinessTypes.GENERAL)
    }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    AuthScaffold(viewModel = viewModel) {
        AppCard(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(20.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                AuthFormHeader(
                    title = if (membershipChecked) {
                        tr("إعداد حساب المدير")
                    } else {
                        tr("تعذّر التحقق من ربط حسابك")
                    },
                    subtitle = if (membershipChecked) {
                        tr("تأكد بريدك الإلكتروني بنجاح، وحسابك غير مرتبط بأي محل. أدخل اسمك لإنشاء محلك وإكمال إعداد حساب المدير.")
                    } else {
                        tr("تعذّر التحقق سحابياً هل حسابك مرتبط بمحل قائم أم لا. إن كنت موظفاً، لا تنشئ محلاً جديداً — اتصل بالإنترنت واضغط إعادة التحقق، أو اطلب من المدير ربط إيميلك من الإعدادات ← الموظفون.")
                    }
                )
                if (!membershipChecked && checkMessage != null) {
                    Text(
                        checkMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = readableSemanticColor(
                            MaterialTheme.colorScheme.error
                        )
                    )
                    SecondaryButton(
                        text = tr("إعادة التحقق من ربط حسابي بالمحل"),
                        icon = Icons.Filled.Login,
                        onClick = { viewModel.retryMembershipCheck() },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Checkbox(
                            checked = explicitNewShop,
                            onCheckedChange = {
                                explicitNewShop = it
                            }
                        )
                        Text(
                            tr("إنشاء محل جديد — أنا صاحب المحل ولست موظفاً في محل قائم"),
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                Text(
                    email,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                AppTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = tr("اسم المدير"),
                    leadingIcon = Icons.Filled.Person,
                    enabled = !loading,
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Words,
                        imeAction = ImeAction.Done
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    tr("نوع النشاط"),
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.bodyMedium
                )
                Text(
                    tr("يضبط تصنيفات مقترحة وخيارات افتراضية لنشاطك، ويمكنك تغييره لاحقاً من الإعدادات."),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                BusinessTypeSelector(
                    selectedId = businessTypeId,
                    onSelect = { businessTypeId = it }
                )
                error?.let { AuthErrorBanner(it) }
                PrimaryButton(
                    text = if (membershipChecked) {
                        tr("إنشاء حساب المدير والدخول")
                    } else {
                        tr("إنشاء محل جديد")
                    },
                    enabled = membershipChecked || explicitNewShop,
                    onClick = {
                        if (loading) return@PrimaryButton
                        if (name.isBlank()) {
                            error = tr("اكتب اسم المدير")
                            return@PrimaryButton
                        }
                        loading = true
                        error = null
                        viewModel.createFirstManager(name, businessTypeId) { message ->
                            loading = false
                            if (message != null) error = message
                            // On success the gate moves into the app.
                        }
                    },
                    loading = loading,
                    modifier = Modifier.fillMaxWidth(),
                    icon = Icons.Filled.AdminPanelSettings
                )
                TextButton(
                    onClick = { viewModel.firebaseSignOut() },
                    enabled = !loading,
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Icon(
                        Icons.Filled.Logout,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(tr("تسجيل الخروج واستخدام حساب آخر"), textAlign = TextAlign.Center)
                }
            }
        }
    }
}

/** Verified account that may not enter: disabled or not linked to the shop. */
@Composable
fun BlockedAccountScreen(
    viewModel: CashierViewModel,
    message: String,
    canRetry: Boolean = true
) {
    AuthScaffold(viewModel = viewModel) {
        AppCard(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(20.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                IconBadge(
                    icon = Icons.Filled.Lock,
                    color = MzColors.Danger,
                    size = 64.dp,
                    iconSize = 32.dp
                )
                Text(
                    message,
                    style = MaterialTheme.typography.titleLarge,
                    textAlign = TextAlign.Center
                )
                viewModel.firebaseEmail?.let { email ->
                    Text(
                        email,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (canRetry) {
                    PrimaryButton(
                        text = tr("إعادة التحقق"),
                        onClick = { viewModel.retryMembershipCheck() },
                        modifier = Modifier.fillMaxWidth(),
                        icon = Icons.Filled.Login
                    )
                }
                SecondaryButton(
                    text = tr("تسجيل الخروج"),
                    onClick = { viewModel.firebaseSignOut() },
                    modifier = Modifier.fillMaxWidth(),
                    icon = Icons.Filled.Logout
                )
            }
        }
    }
}

/**
 * Shown while the online membership/invite check runs for an
 * account with no local mapping on this phone.
 */
@Composable
fun CheckingMembershipScreen(
    viewModel: CashierViewModel,
    email: String
) {
    AuthScaffold(viewModel = viewModel) {
        AppCard(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(20.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                CircularProgressIndicator(
                    modifier = Modifier.semantics {
                        liveRegion = LiveRegionMode.Polite
                    }
                )
                Text(
                    tr("جارٍ التحقق من ربط حسابك بالمحل…"),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )
                Text(
                    email,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                SecondaryButton(
                    text = tr("تسجيل الخروج"),
                    onClick = { viewModel.firebaseSignOut() },
                    modifier = Modifier.fillMaxWidth(),
                    icon = Icons.Filled.Logout
                )
            }
        }
    }
}

@Composable
private fun AuthErrorBanner(message: String) {
    Surface(
        shape = RoundedCornerShape(MzRadius.sm),
        color = MaterialTheme.colorScheme.errorContainer,
        contentColor = MaterialTheme.colorScheme.onErrorContainer,
        modifier = Modifier
            .fillMaxWidth()
            .semantics { liveRegion = LiveRegionMode.Polite }
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                Icons.Filled.ErrorOutline,
                contentDescription = null,
                modifier = Modifier.size(19.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                message,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun AuthSuccessBanner(message: String) {
    val darkSurface =
        MaterialTheme.colorScheme.surface.luminance() < 0.5f
    Surface(
        shape = RoundedCornerShape(MzRadius.sm),
        color = if (darkSurface) {
            MzColors.Success.copy(alpha = 0.22f)
        } else {
            MzColors.SuccessSoft
        },
        contentColor = readableSemanticColor(MzColors.Success),
        modifier = Modifier
            .fillMaxWidth()
            .semantics { liveRegion = LiveRegionMode.Polite }
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                Icons.Filled.CheckCircle,
                contentDescription = null,
                modifier = Modifier.size(19.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                message,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f)
            )
        }
    }
}
