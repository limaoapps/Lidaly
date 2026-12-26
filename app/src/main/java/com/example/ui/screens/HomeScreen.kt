package com.example.ui.screens

import androidx.compose.animation.animateColor
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Assignment
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.ReportProblem
import androidx.compose.material.icons.rounded.RequestQuote
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.FinanceSummary
import com.example.data.Quote
import com.example.data.QuoteStatus
import com.example.data.UserProfile
import com.example.data.WorkOrder
import com.example.data.WorkOrderStatus
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.QuoteStatusBadge
import com.example.ui.components.WorkOrderStatusBadge
import com.example.ui.theme.EmeraldLight
import com.example.ui.theme.EmeraldSecondary
import com.example.ui.theme.NavyPrimary
import com.example.ui.theme.ProGold
import com.example.ui.theme.StatusRed
import com.example.util.BrazilUtils

@Composable
fun HomeScreen(
    profile: UserProfile,
    finance: FinanceSummary,
    quotes: List<Quote>,
    workOrders: List<WorkOrder>,
    clientsCount: Int,
    activeWarrantyClaimsCount: Int = 0,
    openQuoteRequestsCount: Int = 0,
    overdueWorkOrders: List<WorkOrder> = emptyList(),
    hideMonetaryValues: Boolean = false,
    onToggleHideMonetaryValues: () -> Unit = {},
    onNewClient: () -> Unit,
    onNewQuote: () -> Unit,
    onOpenWorkOrders: () -> Unit,
    onOpenWarrantyClaims: () -> Unit = {},
    onOpenQuoteRequests: () -> Unit = {},
    onOpenFinance: () -> Unit,
    onOpenPendingQuote: (Quote) -> Unit,
    onOpenWorkOrderDetail: (WorkOrder) -> Unit,
    onOpenProUpgrade: () -> Unit,
) {
    fun money(amount: Double): String = if (hideMonetaryValues) "*****" else BrazilUtils.formatCurrency(amount)
    var showOverduePicker by remember { mutableStateOf(false) }
    val activeOrders = workOrders.filter {
        it.statusEnum == WorkOrderStatus.SCHEDULED ||
            it.statusEnum == WorkOrderStatus.IN_PROGRESS ||
            it.statusEnum == WorkOrderStatus.WAITING_MATERIAL
    }.take(4)

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // Hero Banner Card
        item {
            Surface(
                shape = RoundedCornerShape(24.dp),
                shadowElevation = 6.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onOpenFinance),
            ) {
                Box(modifier = Modifier.fillMaxWidth()) {
                    Image(
                        painter = painterResource(id = R.drawable.img_home_banner),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.matchParentSize(),
                    )
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .background(
                                Brush.horizontalGradient(
                                    colors = listOf(
                                        NavyPrimary.copy(alpha = 0.88f),
                                        NavyPrimary.copy(alpha = 0.55f),
                                    )
                                )
                            )
                    )
                    Column(modifier = Modifier.padding(20.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Olá, ${profile.ownerName.ifBlank { "Profissional" }.substringBefore(" ")}",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = profile.trade.ifBlank { "Prestador de Serviços" },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color(0xFFD7E5F8),
                                )
                            }
                            Surface(
                                color = if (profile.isPro) ProGold else Color.White.copy(alpha = 0.2f),
                                shape = RoundedCornerShape(999.dp),
                                modifier = Modifier
                                    .clickable { if (!profile.isPro) onOpenProUpgrade() },
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    if (profile.isPro) {
                                        Icon(
                                            Icons.Rounded.Star,
                                            contentDescription = null,
                                            tint = Color(0xFF422006),
                                            modifier = Modifier.size(14.dp),
                                        )
                                        Spacer(Modifier.width(4.dp))
                                    }
                                    Text(
                                        text = if (profile.isPro) "PRO" else "GRÁTIS",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (profile.isPro) Color(0xFF422006) else Color.White,
                                        fontWeight = FontWeight.ExtraBold,
                                    )
                                }
                            }
                        }

                        Spacer(Modifier.height(18.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "Faturado em ${BrazilUtils.formatMonthLabel(finance.selectedMonth)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFFCBD5E1),
                            )
                            IconButton(
                                onClick = onToggleHideMonetaryValues,
                                modifier = Modifier.testTag("home_toggle_money_visibility"),
                            ) {
                                Icon(
                                    imageVector = if (hideMonetaryValues) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                    contentDescription = if (hideMonetaryValues) "Mostrar valores" else "Ocultar valores",
                                    tint = Color.White,
                                )
                            }
                        }
                        Text(
                            text = money(finance.totalBilled),
                            style = MaterialTheme.typography.displaySmall,
                            color = Color.White,
                            fontWeight = FontWeight.ExtraBold,
                        )

                        Spacer(Modifier.height(14.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            MiniHeroMetric(
                                label = "Recebido",
                                value = money(finance.receivedTotal),
                                dotColor = EmeraldLight,
                                modifier = Modifier.weight(1f),
                            )
                            MiniHeroMetric(
                                label = "A receber",
                                value = money(finance.toReceiveTotal),
                                dotColor = ProGold,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }
        }

        // Quick Actions (Big field-ready buttons)
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                QuickActionTile(
                    icon = Icons.Rounded.PersonAdd,
                    label = "Novo\nCliente",
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    bg = MaterialTheme.colorScheme.primaryContainer,
                    onClick = onNewClient,
                    tag = "home_new_client_button",
                    modifier = Modifier.weight(1f),
                )
                QuickActionTile(
                    icon = Icons.Rounded.Add,
                    label = "Novo\nOrçamento",
                    tint = EmeraldSecondary,
                    bg = MaterialTheme.colorScheme.secondaryContainer,
                    onClick = onNewQuote,
                    tag = "home_new_quote_button",
                    modifier = Modifier.weight(1f),
                )
                QuickActionTile(
                    icon = Icons.Rounded.Assignment,
                    label = "Ordens\n(${activeOrders.size})",
                    tint = MaterialTheme.colorScheme.tertiary,
                    bg = MaterialTheme.colorScheme.tertiaryContainer,
                    onClick = onOpenWorkOrders,
                    tag = "home_open_os_button",
                    modifier = Modifier.weight(1f),
                )
            }
        }

        // Prominent Quote Request Alert card — ONLY visible when at least one client request is OPEN
        if (openQuoteRequestsCount > 0) {
            item {
                val isDarkSurface = MaterialTheme.colorScheme.surface.red < 0.25f
                val cardBg = if (isDarkSurface) Color(0xFF064E3B) else Color(0xFFECFDF5)
                val accentColor = if (isDarkSurface) Color(0xFF6EE7B7) else EmeraldSecondary

                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = cardBg,
                    shadowElevation = 4.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(width = 2.dp, color = accentColor, shape = RoundedCornerShape(18.dp))
                        .clickable(onClick = onOpenQuoteRequests)
                        .testTag("home_quote_requests_alert_button"),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(46.dp)
                                .clip(CircleShape)
                                .background(EmeraldSecondary),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.RequestQuote,
                                contentDescription = "Novo pedido de orçamento",
                                tint = Color.White,
                                modifier = Modifier.size(26.dp),
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Novo pedido de orçamento",
                                style = MaterialTheme.typography.titleMedium,
                                color = accentColor,
                                fontWeight = FontWeight.ExtraBold,
                            )
                            Text(
                                text = if (openQuoteRequestsCount == 1) {
                                    "1 solicitação aguardando análise • Toque para abrir"
                                } else {
                                    "$openQuoteRequestsCount solicitações aguardando • Toque para abrir"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                        Surface(
                            color = EmeraldSecondary,
                            shape = CircleShape,
                        ) {
                            Text(
                                text = openQuoteRequestsCount.toString(),
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White,
                                fontWeight = FontWeight.ExtraBold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            )
                        }
                    }
                }
            }
        }

        // Prominent Warranty Alert button — ONLY visible when at least one warranty claim is active
        if (activeWarrantyClaimsCount > 0) {
            item {
                val infiniteTransition = rememberInfiniteTransition(label = "warranty_pulse")
                val pulsingBorderColor by infiniteTransition.animateColor(
                    initialValue = StatusRed,
                    targetValue = Color(0xFFFCA5A5),
                    animationSpec = infiniteRepeatable(
                        animation = tween(durationMillis = 650),
                        repeatMode = RepeatMode.Reverse,
                    ),
                    label = "warranty_border_color",
                )
                val isDarkSurface = MaterialTheme.colorScheme.surface.red < 0.25f
                val cardBg = if (isDarkSurface) Color(0xFF450A0A) else Color(0xFFFDECEA)
                val accentColor = if (isDarkSurface) Color(0xFFFCA5A5) else StatusRed

                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = cardBg,
                    shadowElevation = 4.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(width = 2.5.dp, color = pulsingBorderColor, shape = RoundedCornerShape(18.dp))
                        .clickable(onClick = onOpenWarrantyClaims)
                        .testTag("home_warranty_alert_button"),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(46.dp)
                                .clip(CircleShape)
                                .background(StatusRed),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ReportProblem,
                                contentDescription = "Garantia acionada",
                                tint = Color.White,
                                modifier = Modifier.size(26.dp),
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Garantia acionada",
                                style = MaterialTheme.typography.titleMedium,
                                color = accentColor,
                                fontWeight = FontWeight.ExtraBold,
                            )
                            Text(
                                text = if (activeWarrantyClaimsCount == 1) {
                                    "1 solicitação ativa • Toque para ver relato e fotos"
                                } else {
                                    "$activeWarrantyClaimsCount solicitações ativas • Toque para ver relato e fotos"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                        Surface(
                            color = StatusRed,
                            shape = CircleShape,
                        ) {
                            Text(
                                text = activeWarrantyClaimsCount.toString(),
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White,
                                fontWeight = FontWeight.ExtraBold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            )
                        }
                    }
                }
            }
        }

        // Prominent Overdue OS Alert card — ONLY visible when at least one scheduled OS is past its start time
        if (overdueWorkOrders.isNotEmpty()) {
            item {
                val infiniteTransition = rememberInfiniteTransition(label = "overdue_os_pulse")
                val pulsingBorderColor by infiniteTransition.animateColor(
                    initialValue = StatusRed,
                    targetValue = Color(0xFFFCA5A5),
                    animationSpec = infiniteRepeatable(
                        animation = tween(durationMillis = 650),
                        repeatMode = RepeatMode.Reverse,
                    ),
                    label = "overdue_os_border_color",
                )
                val isDarkSurface = MaterialTheme.colorScheme.surface.red < 0.25f
                val cardBg = if (isDarkSurface) Color(0xFF450A0A) else Color(0xFFFDECEA)
                val accentColor = if (isDarkSurface) Color(0xFFFCA5A5) else StatusRed
                val firstOs = overdueWorkOrders.first()
                val schedSummary = buildString {
                    append(firstOs.scheduledDate)
                    firstOs.scheduledTime?.takeIf { it.isNotBlank() }?.let { append(" às $it") }
                }

                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = cardBg,
                    shadowElevation = 4.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(width = 2.5.dp, color = pulsingBorderColor, shape = RoundedCornerShape(18.dp))
                        .clickable {
                            if (overdueWorkOrders.size == 1) {
                                onOpenWorkOrderDetail(firstOs)
                            } else {
                                showOverduePicker = true
                            }
                        }
                        .testTag("home_overdue_os_alert_button"),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(46.dp)
                                .clip(CircleShape)
                                .background(StatusRed),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Schedule,
                                contentDescription = "OS atrasada",
                                tint = Color.White,
                                modifier = Modifier.size(26.dp),
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (overdueWorkOrders.size == 1) {
                                    "OS atrasada • ${firstOs.osNumber}"
                                } else {
                                    "OS em atraso"
                                },
                                style = MaterialTheme.typography.titleMedium,
                                color = accentColor,
                                fontWeight = FontWeight.ExtraBold,
                            )
                            Text(
                                text = if (overdueWorkOrders.size == 1) {
                                    "${firstOs.clientName} ($schedSummary) • Toque para iniciar"
                                } else {
                                    "${overdueWorkOrders.size} ordens aguardando início • Toque para abrir"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Surface(
                            color = StatusRed,
                            shape = CircleShape,
                        ) {
                            Text(
                                text = overdueWorkOrders.size.toString(),
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White,
                                fontWeight = FontWeight.ExtraBold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            )
                        }
                    }
                }
            }
        }

        // Compact overview row
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                SummaryCounterCard(
                    title = "Clientes",
                    value = clientsCount.toString(),
                    modifier = Modifier.weight(1f),
                )
                SummaryCounterCard(
                    title = "Aguardando",
                    value = quotes.count { it.statusEnum == QuoteStatus.PENDING }.toString(),
                    modifier = Modifier.weight(1f),
                )
                SummaryCounterCard(
                    title = "Concluídas",
                    value = finance.completedCount.toString(),
                    modifier = Modifier.weight(1f),
                )
            }
        }

        // Pro Banner if Free
        if (!profile.isPro) {
            item {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClick = onOpenProUpgrade),
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(CircleShape)
                                .background(ProGold),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Rounded.Star, contentDescription = null, tint = Color(0xFF422006))
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Ative o Plano Pro",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = "Orçamentos ilimitados, logo própria e PDF personalizado.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f),
                            )
                        }
                        Text(
                            text = "Ver",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
        }

        // Active Work Orders
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "OS em execução",
                    style = MaterialTheme.typography.titleLarge,
                )
                TextButton(onClick = onOpenWorkOrders) {
                    Text("Ver todas")
                }
            }
        }

        if (activeOrders.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Rounded.Assignment,
                    title = "Sem OS em aberto",
                    message = "Quando um cliente aprovar um orçamento, a Ordem de Serviço (#0001) será gerada aqui automaticamente.",
                )
            }
        } else {
            items(activeOrders, key = { it.id }) { os ->
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    shadowElevation = 1.dp,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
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
                            WorkOrderStatusBadge(os.statusEnum)
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = money(os.closedValue),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(12.dp)) }
    }

    if (showOverduePicker && overdueWorkOrders.isNotEmpty()) {
        AlertDialog(
            onDismissRequest = { showOverduePicker = false },
            title = { Text("OS em atraso (${overdueWorkOrders.size})") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    overdueWorkOrders.forEach { os ->
                        val whenStr = buildString {
                            append(os.scheduledDate)
                            os.scheduledTime?.takeIf { it.isNotBlank() }?.let { append(" às $it") }
                        }
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    showOverduePicker = false
                                    onOpenWorkOrderDetail(os)
                                }
                                .testTag("home_overdue_picker_item_${os.id}"),
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(
                                    text = "${os.osNumber} • ${os.clientName}",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    text = "${os.serviceType} • $whenStr",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = StatusRed,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showOverduePicker = false }) {
                    Text("Fechar")
                }
            },
        )
    }
}

@Composable
private fun MiniHeroMetric(
    label: String,
    value: String,
    dotColor: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = Color.White.copy(alpha = 0.14f),
        shape = RoundedCornerShape(12.dp),
        modifier = modifier,
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(dotColor),
                )
                Spacer(Modifier.width(6.dp))
                Text(label, style = MaterialTheme.typography.labelSmall, color = Color(0xFFE2E8F0))
            }
            Spacer(Modifier.height(2.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                color = Color.White,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun QuickActionTile(
    icon: ImageVector,
    label: String,
    tint: Color,
    bg: Color,
    onClick: () -> Unit,
    tag: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 2.dp,
        modifier = modifier
            .height(98.dp)
            .clickable(onClick = onClick)
            .testTag(tag),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(bg),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(22.dp))
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                lineHeight = MaterialTheme.typography.labelSmall.lineHeight,
            )
        }
    }
}

@Composable
private fun SummaryCounterCard(
    title: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.ExtraBold,
            )
            Text(
                text = title,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
