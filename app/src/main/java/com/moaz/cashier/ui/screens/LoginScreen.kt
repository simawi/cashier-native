package com.moaz.cashier.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import com.moaz.cashier.R
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Backspace
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moaz.cashier.auth.PinHasher
import com.moaz.cashier.data.Roles
import com.moaz.cashier.ui.CashierViewModel
import com.moaz.cashier.ui.components.PrimaryButton
import com.moaz.cashier.ui.theme.MzColors
import kotlinx.coroutines.delay

/**
 * PIN login (spec 4.1): MZ brand + shop name, user picker, large numeric
 * keypad with hidden dots, 5 wrong attempts lock login for one minute.
 * First run shows manager-account creation instead.
 */
@Composable
fun LoginScreen(viewModel: CashierViewModel) {
    val shopName by viewModel.shopName.collectAsState()
    val needsSetup by viewModel.needsSetup.collectAsState()

    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(modifier = Modifier.height(32.dp))
        // Official Cashier logo, exactly as sent by the owner (black card
        // behind it so the logo's black background blends in both themes).
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(16.dp))
                .background(Color.Black)
                .padding(horizontal = 16.dp, vertical = 8.dp)
        ) {
            Image(
                painter = painterResource(R.drawable.file_000000007d488211985af202f3499654),
                contentDescription = "شعار Cashier",
                contentScale = ContentScale.Fit,
                modifier = Modifier.width(260.dp)
            )
        }
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = shopName,
            style = MaterialTheme.typography.titleLarge
        )
        Text(
            text = "Cashier — إدارة المحل",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(32.dp))

        if (needsSetup) {
            ManagerSetupForm(viewModel)
        } else {
            PinLoginForm(viewModel)
        }
    }
}

@Composable
private fun ManagerSetupForm(viewModel: CashierViewModel) {
    var name by remember { mutableStateOf("") }
    var pin by remember { mutableStateOf("") }
    var confirmPin by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            "إنشاء حساب المدير",
            style = MaterialTheme.typography.titleMedium
        )
        Text(
            "أول تشغيل: أنشئ حساب المدير برقم سري. المدير يقدر يضيف موظفين بعدين من الإعدادات.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(16.dp))
        OutlinedTextField(
            value = name,
            onValueChange = { name = it },
            label = { Text("اسم المدير") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(modifier = Modifier.height(8.dp))
        OutlinedTextField(
            value = pin,
            onValueChange = { if (it.length <= 8) pin = it },
            label = { Text("الرقم السري (4-8 أرقام)") },
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(modifier = Modifier.height(8.dp))
        OutlinedTextField(
            value = confirmPin,
            onValueChange = { if (it.length <= 8) confirmPin = it },
            label = { Text("تأكيد الرقم السري") },
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
            modifier = Modifier.fillMaxWidth()
        )
        error?.let {
            Spacer(modifier = Modifier.height(8.dp))
            Text(it, color = MaterialTheme.colorScheme.error)
        }
        Spacer(modifier = Modifier.height(16.dp))
        PrimaryButton(
            text = "إنشاء الحساب والدخول",
            onClick = {
                when {
                    name.isBlank() -> error = "اكتب اسم المدير"
                    !PinHasher.isValidPin(pin) ->
                        error = "الرقم السري يجب أن يكون 4-8 أرقام"
                    PinHasher.normalizePin(pin) != PinHasher.normalizePin(confirmPin) ->
                        error = "الرقم السري وتأكيده غير متطابقين"
                    else -> viewModel.createManager(name, pin) { ok ->
                        if (!ok) error = "تعذر إنشاء الحساب — حاول مرة أخرى"
                    }
                }
            },
            modifier = Modifier.fillMaxWidth()
        )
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

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("اختر المستخدم", style = MaterialTheme.typography.titleMedium)
        Spacer(modifier = Modifier.height(12.dp))
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            activeUsers.forEach { user ->
                FilterChip(
                    selected = selectedUserId == user.id,
                    onClick = {
                        selectedUserId = user.id
                        pin = ""
                        error = null
                    },
                    label = {
                        Text(
                            user.name + if (user.role == Roles.MANAGER) " (مدير)" else ""
                        )
                    }
                )
            }
        }
        if (activeUsers.isEmpty()) {
            Text(
                "لا يوجد مستخدمون مفعّلون — تواصل مع المدير",
                color = MaterialTheme.colorScheme.error
            )
        }
        Spacer(modifier = Modifier.height(24.dp))

        // Hidden PIN dots.
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            repeat(8) { index ->
                Box(
                    modifier = Modifier
                        .size(14.dp)
                        .background(
                            color = if (index < pin.length) {
                                MzColors.Accent
                            } else {
                                MaterialTheme.colorScheme.outline
                            },
                            shape = CircleShape
                        )
                )
            }
        }
        Spacer(modifier = Modifier.height(16.dp))

        if (locked) {
            val seconds = ((lockUntil - now) / 1000).coerceAtLeast(0)
            Text(
                "محاولات خاطئة كثيرة — انتظر $seconds ثانية",
                color = MaterialTheme.colorScheme.error,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(16.dp))
        }
        error?.let {
            Text(it, color = MaterialTheme.colorScheme.error)
            Spacer(modifier = Modifier.height(8.dp))
        }

        // Large numeric keypad (touch targets well above 48dp).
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
                        "back" -> IconButton(
                            onClick = { if (pin.isNotEmpty()) pin = pin.dropLast(1) },
                            enabled = !locked,
                            modifier = Modifier.size(72.dp)
                        ) {
                            Icon(
                                Icons.Filled.Backspace,
                                contentDescription = "مسح",
                                modifier = Modifier.size(32.dp)
                            )
                        }
                        else -> Button(
                            onClick = { if (pin.length < 8) pin += key },
                            enabled = !locked,
                            modifier = Modifier.size(72.dp),
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                contentColor = MaterialTheme.colorScheme.onSurface
                            )
                        ) {
                            Text(key, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(16.dp))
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
                            error = if (System.currentTimeMillis() <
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
            modifier = Modifier.fillMaxWidth()
        )
    }
}
