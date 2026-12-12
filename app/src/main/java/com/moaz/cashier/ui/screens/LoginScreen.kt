package com.moaz.cashier.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Backspace
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Login
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Store
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moaz.cashier.R
import com.moaz.cashier.auth.PinHasher
import com.moaz.cashier.data.Roles
import com.moaz.cashier.data.User
import com.moaz.cashier.ui.CashierViewModel
import com.moaz.cashier.ui.components.AppCard
import com.moaz.cashier.ui.components.AppTextField
import com.moaz.cashier.ui.components.IconBadge
import com.moaz.cashier.ui.components.InitialAvatar
import com.moaz.cashier.ui.components.PrimaryButton
import com.moaz.cashier.ui.components.StatusPill
import com.moaz.cashier.ui.theme.MzColors
import kotlinx.coroutines.delay

/**
 * PIN login: official logo, user picker, animated PIN dots and a large
 * tactile keypad. First run creates the manager account. Five wrong
 * attempts lock login for one minute (existing ViewModel behavior).
 */
@Composable
fun LoginScreen(viewModel: CashierViewModel) {
    val shopName by viewModel.shopName.collectAsState()
    val needsSetup by viewModel.needsSetup.collectAsState()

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
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 22.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(
                modifier = Modifier.widthIn(max = 520.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .shadow(
                            elevation = 12.dp,
                            shape = RoundedCornerShape(24.dp),
                            clip = false
                        )
                        .clip(RoundedCornerShape(24.dp))
                        .background(Color.Black)
                        .padding(horizontal = 20.dp, vertical = 12.dp)
                ) {
                    Image(
                        painter = painterResource(
                            R.drawable.file_000000007d488211985af202f3499654
                        ),
                        contentDescription = "شعار CASHIER by MZ",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.width(292.dp)
                    )
                }
                Spacer(modifier = Modifier.height(20.dp))
                Text(
                    text = shopName,
                    style = MaterialTheme.typography.headlineSmall,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(5.dp))
                Text(
                    text = "CASHIER by MZ  •  إدارة المحل ونقطة البيع",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(28.dp))

                if (needsSetup) {
                    ManagerSetupForm(viewModel)
                } else {
                    PinLoginForm(viewModel)
                }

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
                        "بياناتك محفوظة على هذا الهاتف وتعمل دون إنترنت",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}

@Composable
private fun ManagerSetupForm(viewModel: CashierViewModel) {
    var name by remember { mutableStateOf("") }
    var pin by remember { mutableStateOf("") }
    var confirmPin by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    AppCard(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(20.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconBadge(
                    icon = Icons.Filled.AdminPanelSettings,
                    color = MzColors.Accent,
                    size = 48.dp,
                    iconSize = 25.dp
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(
                        "إنشاء حساب المدير",
                        style = MaterialTheme.typography.titleLarge
                    )
                    Text(
                        "خطوة أولى لبدء استخدام التطبيق",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Text(
                "أنشئ حساب المدير برقم سري. يمكنك إضافة الموظفين لاحقاً من الإعدادات.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            AppTextField(
                value = name,
                onValueChange = { name = it },
                label = "اسم المدير",
                leadingIcon = Icons.Filled.Person
            )
            AppTextField(
                value = pin,
                onValueChange = { if (it.length <= 8) pin = it },
                label = "الرقم السري (4-8 أرقام)",
                leadingIcon = Icons.Filled.Lock,
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.NumberPassword
                )
            )
            AppTextField(
                value = confirmPin,
                onValueChange = { if (it.length <= 8) confirmPin = it },
                label = "تأكيد الرقم السري",
                leadingIcon = Icons.Filled.CheckCircle,
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.NumberPassword
                )
            )
            error?.let { LoginErrorBanner(it) }
            PrimaryButton(
                text = "إنشاء الحساب والدخول",
                onClick = {
                    when {
                        name.isBlank() -> error = "اكتب اسم المدير"
                        !PinHasher.isValidPin(pin) ->
                            error = "الرقم السري يجب أن يكون 4-8 أرقام"
                        PinHasher.normalizePin(pin) !=
                            PinHasher.normalizePin(confirmPin) ->
                            error = "الرقم السري وتأكيده غير متطابقين"
                        else -> viewModel.createManager(name, pin) { ok ->
                            if (!ok) {
                                error = "تعذر إنشاء الحساب — حاول مرة أخرى"
                            }
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                icon = Icons.Filled.Login
            )
        }
    }
}

@Composable
private fun PinLoginForm(viewModel: CashierViewModel) {
    val users by viewModel.users.collectAsState()
    val lockUntil by viewModel.lockUntilMillis.collectAsState()
    val activeUsers = users.filter { it.active }
    var selectedUserId by remember(activeUsers) {
        mutableStateOf(activeUsers.firstOrNull()?.id)
    }
    var pin by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }

    val locked = now < lockUntil
    LaunchedEffect(lockUntil) {
        while (System.currentTimeMillis() < lockUntil) {
            now = System.currentTimeMillis()
            delay(500)
        }
        now = System.currentTimeMillis()
    }

    AppCard(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(20.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                "اختر المستخدم",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(12.dp))
            if (activeUsers.isEmpty()) {
                LoginErrorBanner("لا يوجد مستخدمون مفعّلون — تواصل مع المدير")
            } else {
                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(activeUsers, key = { it.id }) { user ->
                        UserPickerCard(
                            user = user,
                            selected = selectedUserId == user.id,
                            onClick = {
                                selectedUserId = user.id
                                pin = ""
                                error = null
                            }
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))
            Text(
                "أدخل الرقم السري",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(12.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(11.dp),
                modifier = Modifier.semantics {
                    contentDescription = "تم إدخال ${pin.length} أرقام"
                }
            ) {
                repeat(8) { index ->
                    val filled = index < pin.length
                    val dotSize by animateDpAsState(
                        targetValue = if (filled) 16.dp else 12.dp,
                        animationSpec = tween(durationMillis = 160),
                        label = "pinDotSize"
                    )
                    val dotColor by animateColorAsState(
                        targetValue = if (filled) {
                            MzColors.Accent
                        } else {
                            MaterialTheme.colorScheme.outlineVariant
                        },
                        animationSpec = tween(durationMillis = 160),
                        label = "pinDotColor"
                    )
                    Box(
                        modifier = Modifier
                            .size(18.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(dotSize)
                                .clip(CircleShape)
                                .background(dotColor)
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(18.dp))

            if (locked) {
                val seconds = ((lockUntil - now) / 1000).coerceAtLeast(0)
                LoginErrorBanner(
                    "محاولات خاطئة كثيرة — انتظر $seconds ثانية ثم حاول مجدداً"
                )
                Spacer(modifier = Modifier.height(14.dp))
            }
            error?.let {
                LoginErrorBanner(it)
                Spacer(modifier = Modifier.height(14.dp))
            }

            val keys = listOf(
                listOf("1", "2", "3"),
                listOf("4", "5", "6"),
                listOf("7", "8", "9"),
                listOf("", "0", "back")
            )
            keys.forEach { row ->
                Row(
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    modifier = Modifier.padding(vertical = 6.dp)
                ) {
                    row.forEach { key ->
                        when (key) {
                            "" -> Spacer(modifier = Modifier.size(72.dp))
                            "back" -> Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                contentColor = MaterialTheme.colorScheme.onSurface,
                                border = BorderStroke(
                                    1.dp,
                                    MaterialTheme.colorScheme.outlineVariant
                                ),
                                modifier = Modifier.size(72.dp)
                            ) {
                                IconButton(
                                    onClick = {
                                        if (pin.isNotEmpty()) pin = pin.dropLast(1)
                                    },
                                    enabled = !locked,
                                    modifier = Modifier.fillMaxSize()
                                ) {
                                    Icon(
                                        Icons.Filled.Backspace,
                                        contentDescription = "مسح آخر رقم",
                                        modifier = Modifier.size(30.dp)
                                    )
                                }
                            }
                            else -> Button(
                                onClick = { if (pin.length < 8) pin += key },
                                enabled = !locked,
                                modifier = Modifier.size(72.dp),
                                shape = CircleShape,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor =
                                        MaterialTheme.colorScheme.surfaceVariant,
                                    contentColor = MaterialTheme.colorScheme.onSurface,
                                    disabledContainerColor =
                                        MaterialTheme.colorScheme.surfaceVariant,
                                    disabledContentColor =
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                ),
                                elevation = ButtonDefaults.buttonElevation(
                                    defaultElevation = 1.dp,
                                    pressedElevation = 0.dp
                                ),
                                contentPadding = PaddingValues(0.dp)
                            ) {
                                Text(
                                    key,
                                    fontSize = 25.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(18.dp))
            PrimaryButton(
                text = "دخول",
                onClick = {
                    val user = activeUsers.firstOrNull { it.id == selectedUserId }
                    if (user == null) {
                        error = "اختر المستخدم أولاً"
                    } else if (pin.length < 4) {
                        error = "أدخل الرقم السري"
                    } else {
                        viewModel.login(user, pin) { ok ->
                            if (!ok) {
                                pin = ""
                                error = if (
                                    System.currentTimeMillis() <
                                    viewModel.lockUntilMillis.value
                                ) {
                                    "تم قفل الدخول دقيقة واحدة"
                                } else {
                                    "الرقم السري غير صحيح"
                                }
                            }
                        }
                    }
                },
                enabled = !locked && activeUsers.isNotEmpty(),
                modifier = Modifier.fillMaxWidth(),
                icon = Icons.Filled.Login
            )
        }
    }
}

@Composable
private fun UserPickerCard(
    user: User,
    selected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .width(132.dp)
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        color = if (selected) {
            MaterialTheme.colorScheme.secondaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
        },
        contentColor = MaterialTheme.colorScheme.onSurface,
        border = BorderStroke(
            width = if (selected) 2.dp else 1.dp,
            color = if (selected) {
                MzColors.Accent
            } else {
                MaterialTheme.colorScheme.outlineVariant
            }
        )
    ) {
        Column(
            modifier = Modifier.padding(13.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            InitialAvatar(user.name, size = 50.dp)
            Spacer(modifier = Modifier.height(9.dp))
            Text(
                user.name,
                style = MaterialTheme.typography.titleSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(6.dp))
            StatusPill(
                text = if (user.role == Roles.MANAGER) "مدير" else "موظف",
                color = if (user.role == Roles.MANAGER) {
                    MzColors.Primary
                } else {
                    MzColors.Accent
                },
                icon = if (user.role == Roles.MANAGER) {
                    Icons.Filled.AdminPanelSettings
                } else {
                    Icons.Filled.Store
                }
            )
        }
    }
}

@Composable
private fun LoginErrorBanner(message: String) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.errorContainer,
        contentColor = MaterialTheme.colorScheme.onErrorContainer,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                Icons.Filled.Lock,
                contentDescription = null,
                modifier = Modifier.size(19.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                message,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Bold
            )
        }
    }
}
