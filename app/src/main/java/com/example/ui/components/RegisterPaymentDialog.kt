package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.WorkOrder
import com.example.ui.theme.EmeraldSecondary
import com.example.ui.theme.StatusAmber
import com.example.util.BrazilUtils

/**
 * Dialog that lets the user record a full or partial payment for a COMPLETED work order.
 */
@Composable
fun RegisterPaymentDialog(
    os: WorkOrder,
    onDismiss: () -> Unit,
    onConfirm: (amountPaidNow: Double) -> Unit,
) {
    val total = os.closedValue.coerceAtLeast(0.0)
    val alreadyPaid = os.effectivePaidAmount
    val remaining = os.remainingAmount

    var amountInput by remember(os.id, remaining) {
        mutableStateOf(
            if (remaining > 0.0) {
                String.format("%.2f", remaining).replace('.', ',')
            } else {
                ""
            }
        )
    }
    var error by remember { mutableStateOf<String?>(null) }

    val parsedAmount = BrazilUtils.parseCurrency(amountInput).coerceAtLeast(0.0)
    val newTotalPaid = (alreadyPaid + parsedAmount).coerceAtMost(total)
    val newRemaining = (total - newTotalPaid).coerceAtLeast(0.0)
    val willPayInFull = parsedAmount > 0.0 && newRemaining <= 0.01

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        icon = {
            Icon(
                imageVector = Icons.Rounded.Payments,
                contentDescription = null,
                tint = EmeraldSecondary,
            )
        },
        title = {
            Text(
                text = "Registrar pagamento",
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = "${os.osNumber} — ${os.clientName}",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                )

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        SummaryLine("Valor total", BrazilUtils.formatCurrency(total), MaterialTheme.colorScheme.onSurface)
                        SummaryLine("Já pago", BrazilUtils.formatCurrency(alreadyPaid), EmeraldSecondary)
                        SummaryLine("Falta pagar", BrazilUtils.formatCurrency(remaining), StatusAmber)
                    }
                }

                OutlinedTextField(
                    value = amountInput,
                    onValueChange = { raw ->
                        amountInput = raw
                        error = null
                    },
                    label = { Text("Valor pago agora (R$)") },
                    placeholder = { Text("Ex: 500,00") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    colors = appTextFieldColors(),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("payment_amount_input"),
                )

                if (remaining > 0.0) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedButton(
                            onClick = {
                                amountInput = String.format("%.2f", remaining / 2.0).replace('.', ',')
                                error = null
                            },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp),
                        ) {
                            Text("Metade")
                        }
                        OutlinedButton(
                            onClick = {
                                amountInput = String.format("%.2f", remaining).replace('.', ',')
                                error = null
                            },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp),
                        ) {
                            Text("Total")
                        }
                    }
                }

                if (parsedAmount > 0.0 && parsedAmount <= remaining + 0.01) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (willPayInFull) {
                            MaterialTheme.colorScheme.secondaryContainer
                        } else {
                            MaterialTheme.colorScheme.primaryContainer
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = if (willPayInFull) {
                                "Quitação total! A OS será marcada como RECEBIDO."
                            } else {
                                "Ficará registrado: Pago ${BrazilUtils.formatCurrency(newTotalPaid)} • Ainda falta ${BrazilUtils.formatCurrency(newRemaining)}"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = if (willPayInFull) {
                                MaterialTheme.colorScheme.onSecondaryContainer
                            } else {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            },
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(10.dp),
                        )
                    }
                }

                error?.let { msg ->
                    Text(
                        text = msg,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val value = BrazilUtils.parseCurrency(amountInput)
                    when {
                        value <= 0.0 -> error = "Informe um valor maior que zero."
                        value > remaining + 0.01 -> error = "O valor não pode ser maior que o saldo restante (${BrazilUtils.formatCurrency(remaining)})."
                        else -> onConfirm(value.coerceAtMost(remaining))
                    }
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = EmeraldSecondary,
                    contentColor = Color.White,
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .height(48.dp)
                    .testTag("confirm_register_payment_button"),
            ) {
                Text("Confirmar", color = Color.White, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.height(48.dp),
            ) {
                Text("Cancelar")
            }
        },
    )
}

@Composable
private fun SummaryLine(label: String, value: String, valueColor: Color) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            color = valueColor,
            fontWeight = FontWeight.Bold,
        )
    }
}
