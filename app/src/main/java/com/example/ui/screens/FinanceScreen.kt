package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.AppPreferences
import com.example.data.Expense
import com.example.data.ExpenseCategory
import com.example.data.FinanceSummary
import com.example.data.PaymentStatus
import com.example.data.UserProfile
import com.example.data.WorkOrder
import com.example.data.WorkOrderStatus
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.PaymentStatusBadge
import com.example.ui.components.ProtectedDeleteDialog
import com.example.ui.components.appTextFieldColors
import com.example.ui.theme.EmeraldSecondary
import com.example.ui.theme.NavyPrimary
import com.example.ui.theme.StatusAmber
import com.example.ui.theme.StatusBlue
import com.example.ui.theme.WhatsAppGreen
import com.example.util.BrazilUtils
import com.example.util.WhatsAppHelper
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

@Composable
fun FinanceScreen(
    profile: UserProfile,
    finance: FinanceSummary,
    isPro: Boolean = true,
    deletePassword: String = AppPreferences.DEFAULT_DELETE_PASSWORD,
    hideMonetaryValues: Boolean = false,
    onToggleHideMonetaryValues: () -> Unit = {},
    onChangeMonth: (String) -> Unit,
    onSaveExpense: (Expense) -> Unit = {},
    onDeleteExpense: (Expense) -> Unit = {},
    onOpenOrder: (WorkOrder) -> Unit,
    onOpenProUpgrade: () -> Unit = {},
) {
    val context = LocalContext.current
    var showAddExpenseDialog by remember { mutableStateOf(false) }
    var deleteExpenseCandidate by remember { mutableStateOf<Expense?>(null) }

    fun money(amount: Double): String = if (hideMonetaryValues) "*****" else BrazilUtils.formatCurrency(amount)
    fun shiftMonth(delta: Int): String {
        return try {
            val fmt = SimpleDateFormat("yyyy-MM", Locale.US)
            val cal = Calendar.getInstance()
            cal.time = fmt.parse(finance.selectedMonth) ?: cal.time
            cal.add(Calendar.MONTH, delta)
            fmt.format(cal.time)
        } catch (_: Exception) {
            BrazilUtils.currentYearMonth()
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Month Switcher
        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = 1.dp,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = { if (isPro) onChangeMonth(shiftMonth(-1)) else onOpenProUpgrade() }) {
                        Icon(
                            imageVector = if (isPro) Icons.AutoMirrored.Rounded.KeyboardArrowLeft else Icons.Rounded.Lock,
                            contentDescription = "Mês anterior",
                        )
                    }
                    Text(
                        text = if (isPro) BrazilUtils.formatMonthLabel(finance.selectedMonth)
                        else "${BrazilUtils.formatMonthLabel(finance.selectedMonth)} • Mês atual",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    IconButton(onClick = { if (isPro) onChangeMonth(shiftMonth(1)) else onOpenProUpgrade() }) {
                        Icon(
                            imageVector = if (isPro) Icons.AutoMirrored.Rounded.KeyboardArrowRight else Icons.Rounded.Lock,
                            contentDescription = "Próximo mês",
                        )
                    }
                }
            }
        }

        // Main Net Profit & Total Billed Hero Card
        item {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = NavyPrimary,
                modifier = Modifier
                    .fillMaxWidth()
                    .let { if (!isPro) it.clickable(onClick = onOpenProUpgrade) else it },
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = if (isPro) "Lucro líquido do mês" else "Faturado do mês • Lucro líquido (PRO)",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFFCBD5E1),
                        )
                        IconButton(
                            onClick = onToggleHideMonetaryValues,
                            modifier = Modifier.testTag("finance_toggle_money_visibility"),
                        ) {
                            Icon(
                                imageVector = if (hideMonetaryValues) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                contentDescription = if (hideMonetaryValues) "Mostrar valores" else "Ocultar valores",
                                tint = Color.White,
                            )
                        }
                    }
                    Text(
                        text = if (isPro) money(finance.netProfit) else money(finance.totalBilled),
                        style = MaterialTheme.typography.displaySmall,
                        color = if (!isPro || finance.netProfit >= 0) Color(0xFFA7F3D0) else Color(0xFFFCA5A5),
                        fontWeight = FontWeight.ExtraBold,
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = if (isPro) {
                            "Faturado: ${money(finance.totalBilled)} • ${finance.completedCount} serviço(s) concluído(s)"
                        } else {
                            "${finance.completedCount} serviço(s) concluído(s) • Toque para liberar despesas e lucro líquido"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = Color(0xFFCBD5E1),
                    )
                }
            }
        }

        // KPI Cards (Recebidos, Despesas, A receber, Orç. Pendentes)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    FinanceKpiCard(
                        label = "Recebidos",
                        value = money(finance.receivedTotal),
                        accent = EmeraldSecondary,
                        modifier = Modifier.weight(1f),
                    )
                    FinanceKpiCard(
                        label = if (isPro) "Despesas" else "Despesas (PRO)",
                        value = if (isPro) money(finance.expensesTotal) else "PRO",
                        accent = MaterialTheme.colorScheme.error,
                        modifier = Modifier
                            .weight(1f)
                            .let { if (!isPro) it.clickable(onClick = onOpenProUpgrade) else it },
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    FinanceKpiCard(
                        label = "A receber",
                        value = money(finance.toReceiveTotal),
                        accent = StatusAmber,
                        modifier = Modifier.weight(1f),
                    )
                    FinanceKpiCard(
                        label = "Orç. Pendentes",
                        value = money(finance.pendingQuotesTotal),
                        accent = StatusBlue,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }

        // Visual Canvas Bar Chart
        item {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = 1.dp,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Text(
                        text = "Resumo visual do mês",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    Spacer(Modifier.height(14.dp))
                    val errorColor = MaterialTheme.colorScheme.error
                    val maxVal = listOf(finance.receivedTotal, finance.expensesTotal, finance.toReceiveTotal, 100.0).max()
                    Canvas(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(120.dp),
                    ) {
                        val bars = listOf(
                            finance.receivedTotal to EmeraldSecondary,
                            finance.expensesTotal to errorColor,
                            finance.toReceiveTotal to StatusAmber,
                        )
                        val barWidth = size.width / 5.5f
                        val spacing = (size.width - barWidth * bars.size) / (bars.size + 1)
                        val trackH = size.height - 16f

                        bars.forEachIndexed { idx, (value, color) ->
                            val left = spacing + idx * (barWidth + spacing)
                            drawRoundRect(
                                color = Color(0xFFE2E8F0).copy(alpha = 0.55f),
                                topLeft = Offset(left, 8f),
                                size = Size(barWidth, trackH),
                                cornerRadius = CornerRadius(14f, 14f),
                            )
                            val ratio = (value / maxVal).toFloat().coerceIn(0f, 1f)
                            val h = (trackH * ratio).coerceAtLeast(if (value > 0) 10f else 0f)
                            drawRoundRect(
                                color = color,
                                topLeft = Offset(left, 8f + trackH - h),
                                size = Size(barWidth, h),
                                cornerRadius = CornerRadius(14f, 14f),
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                    ) {
                        ChartLegend("Recebidos", EmeraldSecondary)
                        ChartLegend("Despesas", errorColor)
                        ChartLegend("A receber", StatusAmber)
                    }
                }
            }
        }

        // Expenses Section
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Despesas (${finance.expensesInMonth.size})",
                    style = MaterialTheme.typography.titleLarge,
                )
                Button(
                    onClick = { if (isPro) showAddExpenseDialog = true else onOpenProUpgrade() },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isPro) EmeraldSecondary else NavyPrimary,
                        contentColor = Color.White,
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("finance_add_expense_button"),
                ) {
                    Icon(
                        imageVector = if (isPro) Icons.Rounded.Add else Icons.Rounded.Lock,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(if (isPro) "Nova despesa" else "Despesa • PRO")
                }
            }
        }

        if (finance.expensesInMonth.isEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    shadowElevation = 1.dp,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            Icons.Rounded.ReceiptLong,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.width(12.dp))
                        Text(
                            text = "Nenhuma despesa registrada neste mês. Lance combustível, peças ou alimentação para acompanhar seu lucro real.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        } else {
            items(finance.expensesInMonth, key = { "exp_${it.id}" }) { expense ->
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    shadowElevation = 1.dp,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 14.dp, end = 4.dp, top = 10.dp, bottom = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = expense.description,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "${expense.categoryEnum.label} • ${expense.dateBr}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Text(
                            text = "- ${money(expense.amount)}",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.error,
                        )
                        IconButton(onClick = { deleteExpenseCandidate = expense }) {
                            Icon(
                                Icons.Rounded.Delete,
                                contentDescription = "Excluir despesa",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }

        // Monthly Orders Breakdown
        item {
            Spacer(Modifier.height(4.dp))
            Text(
                text = "Lançamentos do mês (${finance.ordersInMonth.size})",
                style = MaterialTheme.typography.titleLarge,
            )
        }

        if (finance.ordersInMonth.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Rounded.AccountBalanceWallet,
                    title = "Sem movimentações neste mês",
                    message = "Assim que orçamentos forem aprovados e OS geradas, os valores aparecerão aqui automaticamente.",
                )
            }
        } else {
            items(finance.ordersInMonth, key = { it.id }) { os ->
                val canRemindPayment = os.statusEnum == WorkOrderStatus.COMPLETED &&
                    os.paymentEnum != PaymentStatus.RECEIVED &&
                    os.remainingAmount > 0.0
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    shadowElevation = 1.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("finance_os_card_${os.id}"),
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${os.osNumber} • ${os.clientName}",
                                    style = MaterialTheme.typography.titleSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "${os.serviceType} • ${os.scheduledDate}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                if (os.paymentEnum == PaymentStatus.PARTIAL) {
                                    Spacer(Modifier.height(2.dp))
                                    Text(
                                        text = "Pago: ${money(os.effectivePaidAmount)} • Falta: ${money(os.remainingAmount)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = StatusAmber,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                }
                            }
                            Spacer(Modifier.width(10.dp))
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = money(os.closedValue),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                )
                                Spacer(Modifier.height(4.dp))
                                PaymentStatusBadge(os.paymentEnum)
                            }
                        }
                        if (canRemindPayment) {
                            Spacer(Modifier.height(10.dp))
                            OutlinedButton(
                                onClick = {
                                    if (!isPro) {
                                        onOpenProUpgrade()
                                        return@OutlinedButton
                                    }
                                    val msg = WhatsAppHelper.buildPaymentReminderMessage(profile, os)
                                    WhatsAppHelper.sendMessage(context, os.clientPhone, msg)
                                },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("finance_remind_pix_button"),
                            ) {
                                Icon(
                                    imageVector = if (isPro) Icons.AutoMirrored.Rounded.Chat else Icons.Rounded.Lock,
                                    contentDescription = null,
                                    tint = if (isPro) WhatsAppGreen else MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    if (isPro) "Cobrar ${money(os.remainingAmount)} no WhatsApp"
                                    else "Cobrar com Pix no WhatsApp • PRO"
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddExpenseDialog) {
        AddExpenseDialog(
            onDismiss = { showAddExpenseDialog = false },
            onSave = { expense ->
                onSaveExpense(expense)
                showAddExpenseDialog = false
            },
        )
    }

    deleteExpenseCandidate?.let { exp ->
        ProtectedDeleteDialog(
            itemTitle = "despesa",
            itemDescription = "Deseja excluir \"${exp.description}\" (${BrazilUtils.formatCurrency(exp.amount)})?",
            expectedPassword = deletePassword,
            onConfirmDelete = {
                onDeleteExpense(exp)
                deleteExpenseCandidate = null
            },
            onDismiss = { deleteExpenseCandidate = null },
        )
    }
}

@Composable
private fun AddExpenseDialog(
    onDismiss: () -> Unit,
    onSave: (Expense) -> Unit,
) {
    var description by remember { mutableStateOf("") }
    var amountText by remember { mutableStateOf("") }
    var category by remember { mutableStateOf(ExpenseCategory.FUEL) }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Nova despesa", fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it; error = null },
                    label = { Text("Descrição *") },
                    placeholder = { Text("Ex: Gasolina, parafuso, almoço...") },
                    singleLine = true,
                    colors = appTextFieldColors(),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("expense_desc_input"),
                )
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it; error = null },
                    label = { Text("Valor (R$) *") },
                    placeholder = { Text("Ex: 85,00") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    colors = appTextFieldColors(),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("expense_amount_input"),
                )
                Text("Categoria", style = MaterialTheme.typography.labelMedium)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    ExpenseCategory.entries.forEach { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text(cat.label) },
                        )
                    }
                }
                error?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val value = BrazilUtils.parseCurrency(amountText)
                    when {
                        description.isBlank() -> error = "Informe a descrição da despesa."
                        value <= 0.0 -> error = "Informe um valor maior que zero."
                        else -> {
                            onSave(
                                Expense(
                                    description = description.trim(),
                                    amount = value,
                                    category = category.name,
                                    dateBr = BrazilUtils.currentDateBr(),
                                    yearMonth = BrazilUtils.currentYearMonth(),
                                )
                            )
                        }
                    }
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = EmeraldSecondary,
                    contentColor = Color.White,
                ),
                modifier = Modifier.testTag("expense_save_button"),
            ) {
                Text("Salvar")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar")
            }
        },
    )
}

@Composable
private fun FinanceKpiCard(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 1.dp,
        modifier = modifier,
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                color = accent,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun ChartLegend(label: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
            Icons.Rounded.Payments,
            contentDescription = null,
            tint = color,
            modifier = Modifier.height(14.dp),
        )
        Spacer(Modifier.width(4.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
