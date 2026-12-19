package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.FinanceSummary
import com.example.data.PaymentStatus
import com.example.data.WorkOrder
import com.example.data.WorkOrderStatus
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.PaymentStatusBadge
import com.example.ui.theme.EmeraldSecondary
import com.example.ui.theme.NavyPrimary
import com.example.ui.theme.StatusAmber
import com.example.ui.theme.StatusBlue
import com.example.util.BrazilUtils
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

@Composable
fun FinanceScreen(
    finance: FinanceSummary,
    onChangeMonth: (String) -> Unit,
    onTogglePayment: (WorkOrder) -> Unit,
    onOpenOrder: (WorkOrder) -> Unit,
) {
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
        contentPadding = PaddingValues(16.dp),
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
                    IconButton(onClick = { onChangeMonth(shiftMonth(-1)) }) {
                        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, contentDescription = "Mês anterior")
                    }
                    Text(
                        text = BrazilUtils.formatMonthLabel(finance.selectedMonth),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    IconButton(onClick = { onChangeMonth(shiftMonth(1)) }) {
                        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = "Próximo mês")
                    }
                }
            }
        }

        // Main Total Billed Hero Card
        item {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = NavyPrimary,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    Text(
                        text = "Total faturado no mês",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFCBD5E1),
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = BrazilUtils.formatCurrency(finance.totalBilled),
                        style = MaterialTheme.typography.displaySmall,
                        color = Color.White,
                        fontWeight = FontWeight.ExtraBold,
                    )
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = "${finance.completedCount} serviço(s) concluído(s) no mês",
                        style = MaterialTheme.typography.labelLarge,
                        color = Color(0xFFA7F3D0),
                    )
                }
            }
        }

        // 4 KPI Cards (Recebidos, A receber, Pendentes, Concluídos)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    FinanceKpiCard(
                        label = "Recebidos",
                        value = BrazilUtils.formatCurrency(finance.receivedTotal),
                        accent = EmeraldSecondary,
                        modifier = Modifier.weight(1f),
                    )
                    FinanceKpiCard(
                        label = "A receber",
                        value = BrazilUtils.formatCurrency(finance.toReceiveTotal),
                        accent = StatusAmber,
                        modifier = Modifier.weight(1f),
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    FinanceKpiCard(
                        label = "Orç. Pendentes",
                        value = BrazilUtils.formatCurrency(finance.pendingQuotesTotal),
                        accent = StatusBlue,
                        modifier = Modifier.weight(1f),
                    )
                    FinanceKpiCard(
                        label = "Concluídos",
                        value = "${finance.completedCount} OS",
                        accent = NavyPrimary,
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
                        text = "Resumo visual de recebimentos",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    Spacer(Modifier.height(14.dp))
                    val maxVal = listOf(finance.receivedTotal, finance.toReceiveTotal, finance.pendingQuotesTotal, 100.0).max()
                    Canvas(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(124.dp),
                    ) {
                        val bars = listOf(
                            finance.receivedTotal to EmeraldSecondary,
                            finance.toReceiveTotal to StatusAmber,
                            finance.pendingQuotesTotal to StatusBlue,
                        )
                        val barWidth = size.width / 5.5f
                        val spacing = (size.width - barWidth * bars.size) / (bars.size + 1)
                        val trackH = size.height - 16f

                        bars.forEachIndexed { idx, (value, color) ->
                            val left = spacing + idx * (barWidth + spacing)
                            // Track
                            drawRoundRect(
                                color = Color(0xFFE2E8F0),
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
                        ChartLegend("A receber", StatusAmber)
                        ChartLegend("Pendentes", StatusBlue)
                    }
                }
            }
        }

        // Monthly Orders Breakdown
        item {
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
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    shadowElevation = 1.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpenOrder(os) },
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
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
                        }
                        Spacer(Modifier.width(10.dp))
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = BrazilUtils.formatCurrency(os.closedValue),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                            )
                            Spacer(Modifier.height(4.dp))
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = Color.Transparent,
                                modifier = if (os.paymentEnum == PaymentStatus.PENDING && os.statusEnum != WorkOrderStatus.CANCELLED) {
                                    Modifier.clickable { onTogglePayment(os) }
                                } else Modifier,
                            ) {
                                PaymentStatusBadge(os.paymentEnum)
                            }
                        }
                    }
                }
            }
        }
    }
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
