package com.example.ui.auth

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.AppPreferences
import com.example.ui.theme.EmeraldSecondary
import com.example.ui.theme.NavyPrimary

enum class AppLockMode {
    SETUP,
    UNLOCK,
}

@Composable
fun AppLockScreen(
    mode: AppLockMode,
    expectedPinHash: String,
    userEmail: String? = null,
    onUnlocked: () -> Unit,
    onPinCreated: (String) -> Unit,
    onSkipSetup: (() -> Unit)? = null,
    onSignOut: (() -> Unit)? = null,
) {
    val haptic = LocalHapticFeedback.current
    var digits by remember(mode) { mutableStateOf("") }
    var firstSetupPin by remember(mode) { mutableStateOf<String?>(null) }
    var errorMessage by remember(mode) { mutableStateOf<String?>(null) }

    val isConfirmStep = mode == AppLockMode.SETUP && firstSetupPin != null

    val title = when {
        mode == AppLockMode.UNLOCK -> "App bloqueado"
        isConfirmStep -> "Confirme sua senha"
        else -> "Crie sua senha de acesso"
    }
    val subtitle = when {
        mode == AppLockMode.UNLOCK -> "Digite sua senha de 4 dígitos para abrir o Lidaly."
        isConfirmStep -> "Digite novamente os 4 dígitos para confirmar."
        else -> "Proteja seus orçamentos, clientes e financeiro com uma senha de 4 dígitos."
    }

    fun handleDigit(d: String) {
        if (digits.length >= 4) return
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        errorMessage = null
        val next = digits + d
        digits = next

        if (next.length == 4) {
            when (mode) {
                AppLockMode.UNLOCK -> {
                    val computed = AppPreferences.hashAppLockPin(next)
                    if (computed == expectedPinHash) {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        digits = ""
                        onUnlocked()
                    } else {
                        errorMessage = "Senha incorreta. Tente novamente."
                        digits = ""
                    }
                }
                AppLockMode.SETUP -> {
                    if (firstSetupPin == null) {
                        firstSetupPin = next
                        digits = ""
                    } else if (next == firstSetupPin) {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        digits = ""
                        firstSetupPin = null
                        onPinCreated(next)
                    } else {
                        errorMessage = "As senhas não conferem. Crie novamente."
                        digits = ""
                        firstSetupPin = null
                    }
                }
            }
        }
    }

    fun handleBackspace() {
        if (digits.isNotEmpty()) {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            digits = digits.dropLast(1)
            errorMessage = null
        }
    }

    Surface(
        modifier = Modifier
            .fillMaxSize()
            .testTag("app_lock_screen"),
        color = MaterialTheme.colorScheme.background,
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 24.dp, vertical = 32.dp),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 380.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Surface(
                    shape = CircleShape,
                    color = if (mode == AppLockMode.SETUP) {
                        EmeraldSecondary.copy(alpha = 0.14f)
                    } else {
                        NavyPrimary.copy(alpha = 0.12f)
                    },
                    modifier = Modifier.size(72.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (mode == AppLockMode.SETUP) Icons.Rounded.Shield else Icons.Rounded.Lock,
                            contentDescription = null,
                            tint = if (mode == AppLockMode.SETUP) EmeraldSecondary else MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(34.dp),
                        )
                    }
                }

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onBackground,
                        textAlign = TextAlign.Center,
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                    if (!userEmail.isNullOrBlank()) {
                        Text(
                            text = userEmail,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }

                // 4-digit indicator dots
                Row(
                    horizontalArrangement = Arrangement.spacedBy(18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .padding(vertical = 8.dp)
                        .testTag("app_lock_dots"),
                ) {
                    repeat(4) { index ->
                        val filled = index < digits.length
                        val dotColor by animateColorAsState(
                            targetValue = when {
                                errorMessage != null -> MaterialTheme.colorScheme.error
                                filled -> EmeraldSecondary
                                else -> Color.Transparent
                            },
                            label = "pinDotColor",
                        )
                        val borderColor = when {
                            errorMessage != null -> MaterialTheme.colorScheme.error
                            filled -> EmeraldSecondary
                            else -> MaterialTheme.colorScheme.outlineVariant
                        }
                        Box(
                            modifier = Modifier
                                .size(18.dp)
                                .clip(CircleShape)
                                .background(dotColor)
                                .border(2.dp, borderColor, CircleShape),
                        )
                    }
                }

                Box(
                    modifier = Modifier.height(22.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    errorMessage?.let { msg ->
                        Text(
                            text = msg,
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            textAlign = TextAlign.Center,
                        )
                    }
                }

                // Numeric keypad
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    val rows = listOf(
                        listOf("1", "2", "3"),
                        listOf("4", "5", "6"),
                        listOf("7", "8", "9"),
                    )
                    rows.forEach { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                            row.forEach { digit ->
                                PinKeyButton(
                                    label = digit,
                                    onClick = { handleDigit(digit) },
                                    modifier = Modifier.testTag("pin_key_$digit"),
                                )
                            }
                        }
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(20.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Spacer(modifier = Modifier.size(68.dp))
                        PinKeyButton(
                            label = "0",
                            onClick = { handleDigit("0") },
                            modifier = Modifier.testTag("pin_key_0"),
                        )
                        Box(
                            modifier = Modifier
                                .size(68.dp)
                                .clip(CircleShape)
                                .clickable(
                                    enabled = digits.isNotEmpty(),
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = ripple(bounded = true),
                                    onClick = { handleBackspace() },
                                )
                                .testTag("pin_key_backspace"),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Backspace,
                                contentDescription = "Apagar dígito",
                                tint = if (digits.isNotEmpty()) {
                                    MaterialTheme.colorScheme.onBackground
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
                                },
                                modifier = Modifier.size(26.dp),
                            )
                        }
                    }
                }

                Spacer(Modifier.height(4.dp))
                when {
                    mode == AppLockMode.SETUP && onSkipSetup != null -> {
                        TextButton(
                            onClick = onSkipSetup,
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("app_lock_skip_button"),
                        ) {
                            Text(
                                text = "Configurar depois",
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                    mode == AppLockMode.UNLOCK && onSignOut != null -> {
                        TextButton(
                            onClick = onSignOut,
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("app_lock_sign_out_button"),
                        ) {
                            Text(
                                text = "Esqueci a senha • Sair da conta",
                                color = MaterialTheme.colorScheme.error,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PinKeyButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        shadowElevation = 1.dp,
        modifier = modifier
            .size(68.dp)
            .clip(CircleShape)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = ripple(bounded = true),
                onClick = onClick,
            ),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = label,
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}
