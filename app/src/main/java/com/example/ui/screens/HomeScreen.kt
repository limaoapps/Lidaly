package com.example.ui.screens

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Assignment
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import com.example.util.BrazilUtils

@Composable
fun HomeScreen(
    profile: UserProfile,
    finance: FinanceSummary,
    quotes: List<Quote>,
    workOrders: List<WorkOrder>,
    clientsCount: Int,
    onNewClient: () -> Unit,
    onNewQuote: () -> Unit,
    onOpenWorkOrders: () -> Unit,
    onOpenFinance: () -> Unit,
    onOpenQuoteApproval: (Quote) -> Unit,
    onOpenWorkOrderDetail: (WorkOrder) -> Unit,
    onOpenProUpgrade: () -> Unit,
) {
    val pendingQuotes = quotes.filter { it.statusEnum == QuoteStatus.PENDING }.take(3)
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

                        Text(
                            text = "Faturado em ${BrazilUtils.formatMonthLabel(finance.selectedMonth)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFFCBD5E1),
                        )
                        Text(
                            text = BrazilUtils.formatCurrency(finance.totalBilled),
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
                                value = BrazilUtils.formatCurrency(finance.receivedTotal),
                                dotColor = EmeraldLight,
                                modifier = Modifier.weight(1f),
                            )
                            MiniHeroMetric(
                                label = "A receber",
                                value = BrazilUtils.formatCurrency(finance.toReceiveTotal),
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
                    tint = NavyPrimary,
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

        // Pending Quotes Section
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Orçamentos pendentes",
                    style = MaterialTheme.typography.titleLarge,
                )
                TextButton(onClick = onNewQuote) {
                    Text("+ Criar")
                }
            }
        }

        if (pendingQuotes.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Rounded.Description,
                    title = "Nenhum orçamento aguardando",
                    message = "Crie um orçamento profissional com PDF e envie pelo WhatsApp para fechar mais serviços.",
                    actionLabel = "Criar orçamento",
                    onAction = onNewQuote,
                )
            }
        } else {
            items(pendingQuotes, key = { it.id }) { quote ->
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    shadowElevation = 1.dp,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "${quote.displayCode} • ${quote.clientName}",
                                style = MaterialTheme.typography.titleSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            Spacer(Modifier.width(8.dp))
                            QuoteStatusBadge(quote.statusEnum)
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = quote.serviceType,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = BrazilUtils.formatCurrency(quote.totalValue),
                                style = MaterialTheme.typography.titleLarge,
                                color = EmeraldSecondary,
                                fontWeight = FontWeight.Bold,
                            )
                            Button(
                                onClick = { onOpenQuoteApproval(quote) },
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = EmeraldSecondary),
                                modifier = Modifier.height(48.dp),
                            ) {
                                Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Aprovar e Gerar OS")
                            }
                        }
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
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpenWorkOrderDetail(os) },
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
                                text = BrazilUtils.formatCurrency(os.closedValue),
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
