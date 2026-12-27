package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.rounded.Assignment
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.Business
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.HomeRepairService
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Notes
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.TaskAlt
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.Client
import com.example.data.PaymentStatus
import com.example.data.Quote
import com.example.data.QuoteStatus
import com.example.data.TechVisit
import com.example.data.TechVisitStatus
import com.example.data.WorkOrder
import com.example.data.WorkOrderStatus
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.PaginationFooter
import com.example.ui.components.PhotoPreviewDialog
import com.example.ui.components.SearchFilterBar
import com.example.ui.theme.AmberTertiary
import com.example.ui.theme.EmeraldSecondary
import com.example.ui.theme.NavyPrimary
import com.example.ui.theme.StatusRed
import com.example.ui.theme.WhatsAppGreen
import com.example.util.BrazilUtils
import com.example.util.WhatsAppHelper
import java.io.File
import kotlin.math.roundToInt

data class ClientScoreSummary(
    val score: Int?,
    val label: String,
    val subtitle: String,
    val totalQuotes: Int,
    val approvedQuotes: Int,
    val completedOrders: Int,
    val rejectedQuotes: Int,
    val paidOrders: Int,
    val openItems: Int,
)

fun computeClientScore(
    clientQuotes: List<Quote>,
    clientOrders: List<WorkOrder>,
): ClientScoreSummary {
    val totalQuotes = clientQuotes.size
    val approvedQuotes = clientQuotes.count { it.statusEnum == QuoteStatus.APPROVED }
    val rejectedQuotes = clientQuotes.count { it.statusEnum == QuoteStatus.REJECTED }
    val pendingQuotes = clientQuotes.count { it.statusEnum == QuoteStatus.PENDING }

    val nonCancelledOrders = clientOrders.filter { it.statusEnum != WorkOrderStatus.CANCELLED }
    val completedOrders = nonCancelledOrders.count { it.statusEnum == WorkOrderStatus.COMPLETED }
    val paidOrders = nonCancelledOrders.count { it.paymentEnum == PaymentStatus.RECEIVED }
    val openOrders = nonCancelledOrders.count {
        it.statusEnum == WorkOrderStatus.SCHEDULED ||
            it.statusEnum == WorkOrderStatus.IN_PROGRESS ||
            it.statusEnum == WorkOrderStatus.WAITING_MATERIAL
    }
    val unpaidCompletedOrders = nonCancelledOrders.count {
        it.statusEnum == WorkOrderStatus.COMPLETED && it.paymentEnum != PaymentStatus.RECEIVED
    }
    val openItems = openOrders + pendingQuotes

    val totalDecided = approvedQuotes + rejectedQuotes
    val hasHistory = totalQuotes > 0 || nonCancelledOrders.isNotEmpty()
    if (!hasHistory) {
        return ClientScoreSummary(
            score = null,
            label = "Novo cliente",
            subtitle = "Sem histórico de orçamentos ou OS ainda",
            totalQuotes = 0,
            approvedQuotes = 0,
            completedOrders = 0,
            rejectedQuotes = 0,
            paidOrders = 0,
            openItems = 0,
        )
    }

    // Weighted reliability score (0–100):
    // 40 pts: taxa de fechamento de orçamentos (quando há orçamentos decididos)
    // 35 pts: taxa de pagamento das OS concluídas
    // 25 pts: taxa de conclusão e volume de relacionamento (fidelidade)
    val closeRatio = if (totalDecided > 0) approvedQuotes.toDouble() / totalDecided else if (nonCancelledOrders.isNotEmpty()) 0.75 else 0.5
    val payRatio = if (completedOrders > 0) paidOrders.toDouble() / completedOrders else if (paidOrders > 0) 1.0 else 0.7
    val completionBase = if (nonCancelledOrders.isNotEmpty()) completedOrders.toDouble() / nonCancelledOrders.size else 0.5
    val loyaltyBonus = (completedOrders + paidOrders).coerceAtMost(5) / 5.0 * 0.25

    val raw = (closeRatio * 40.0) + (payRatio * 35.0) + (((completionBase * 0.75) + loyaltyBonus).coerceIn(0.0, 1.0) * 25.0)
    // Mild penalty for overdue/unpaid completed orders and many rejections without approvals
    val penalty = (unpaidCompletedOrders * 4.0) + (if (approvedQuotes == 0 && rejectedQuotes >= 2) 10.0 else 0.0)
    val score = (raw - penalty).roundToInt().coerceIn(5, 100)

    val (label, subtitle) = when {
        score >= 85 -> "Ouro • Excelente" to "Histórico sólido de fechamento e pagamentos em dia"
        score >= 65 -> "Confiável" to "Bom relacionamento e boa taxa de conversão"
        score >= 45 -> "Regular" to "Acompanhe orçamentos em aberto e recebimentos"
        else -> "Atenção" to "Alta taxa de rejeição ou pagamentos pendentes"
    }

    return ClientScoreSummary(
        score = score,
        label = label,
        subtitle = subtitle,
        totalQuotes = totalQuotes,
        approvedQuotes = approvedQuotes,
        completedOrders = completedOrders,
        rejectedQuotes = rejectedQuotes,
        paidOrders = paidOrders,
        openItems = openItems,
    )
}

private enum class ClientHistoryFilter(val label: String) {
    ALL("Todos"),
    WORK_ORDERS("OS"),
    QUOTES("Orçamentos"),
    VISITS("Visitas"),
}

private sealed class ClientHistoryEntry(val sortDateKey: String) {
    data class OrderEntry(val order: WorkOrder) : ClientHistoryEntry(
        dateSortKey(order.completedDate ?: order.scheduledDate, order.scheduledTime)
    )
    data class QuoteEntry(val quote: Quote) : ClientHistoryEntry(
        dateSortKey(quote.scheduledDate ?: "", quote.scheduledTime)
    )
    data class VisitEntry(val visit: TechVisit) : ClientHistoryEntry(
        dateSortKey(visit.scheduledDate, visit.scheduledTime)
    )
}

/**
 * Matches records belonging to a contact by explicit clientId, falling back to normalized
 * full name or matching phone digits (>=10) so legacy records for the same person stay grouped.
 */
fun clientMatchesRecord(
    client: Client,
    recordClientId: String,
    recordName: String,
    recordPhone: String,
): Boolean {
    if (recordClientId.isNotBlank() && recordClientId == client.id) return true
    val clientNameNorm = client.fullName.trim().lowercase()
    val clientTradeNorm = client.tradeName.trim().lowercase()
    val recNameNorm = recordName.trim().lowercase()
    if (clientNameNorm.isNotBlank() && recNameNorm == clientNameNorm) return true
    if (clientTradeNorm.isNotBlank() && recNameNorm == clientTradeNorm) return true
    val clientDigits = BrazilUtils.onlyDigits(client.phone)
    val secDigits = BrazilUtils.onlyDigits(client.secondaryPhone)
    val recDigits = BrazilUtils.onlyDigits(recordPhone)
    if (clientDigits.length >= 10 && recDigits == clientDigits) return true
    if (secDigits.length >= 10 && recDigits == secDigits) return true
    return false
}

private fun dateSortKey(dateBr: String, timeHm: String?): String {
    val parts = dateBr.trim().split("/")
    val iso = if (parts.size == 3) {
        "${parts[2].padStart(4, '0')}-${parts[1].padStart(2, '0')}-${parts[0].padStart(2, '0')}"
    } else "0000-00-00"
    val cleanTime = timeHm?.trim()?.take(5).orEmpty().ifBlank { "00:00" }
    return "${iso}_$cleanTime"
}

@Composable
fun ClientDetailScreen(
    client: Client,
    workOrders: List<WorkOrder>,
    quotes: List<Quote>,
    techVisits: List<TechVisit>,
    onEditClient: () -> Unit,
    onOpenWorkOrder: (WorkOrder) -> Unit,
    onOpenQuote: (Quote) -> Unit,
    onBack: () -> Unit,
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    var selectedFilter by remember { mutableStateOf(ClientHistoryFilter.ALL) }
    var historySearchQuery by remember { mutableStateOf("") }
    var visibleHistoryCount by remember { mutableIntStateOf(10) }
    var previewPhotoPath by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(selectedFilter, historySearchQuery, client.id) {
        visibleHistoryCount = 10
    }

    val clientOrders = remember(client, workOrders) {
        workOrders.filter { clientMatchesRecord(client, it.clientId, it.clientName, it.clientPhone) }
            .sortedByDescending { dateSortKey(it.completedDate ?: it.scheduledDate, it.scheduledTime) }
    }
    val clientQuotes = remember(client, quotes) {
        quotes.filter { clientMatchesRecord(client, it.clientId, it.clientName, it.clientPhone) }
            .sortedByDescending { it.quoteNumber }
    }
    val clientVisits = remember(client, techVisits) {
        techVisits.filter { clientMatchesRecord(client, it.clientId, it.clientName, it.clientPhone) }
            .sortedByDescending { dateSortKey(it.scheduledDate, it.scheduledTime) }
    }

    val scoreSummary = remember(clientQuotes, clientOrders) {
        computeClientScore(clientQuotes, clientOrders)
    }
    val totalReceived = remember(clientOrders) {
        clientOrders.filter { it.statusEnum != WorkOrderStatus.CANCELLED }.sumOf { it.effectivePaidAmount }
    }
    val totalPending = remember(clientOrders) {
        clientOrders
            .filter { it.statusEnum == WorkOrderStatus.COMPLETED && it.paymentEnum != PaymentStatus.RECEIVED }
            .sumOf { it.remainingAmount }
    }
    val avatarFile = remember(client.photoPath) {
        client.photoPath?.takeIf { it.isNotBlank() }?.let { File(it) }?.takeIf { it.exists() }
    }

    val historyEntries = remember(clientOrders, clientQuotes, clientVisits, selectedFilter, historySearchQuery) {
        val base = when (selectedFilter) {
            ClientHistoryFilter.ALL -> {
                (clientOrders.map { ClientHistoryEntry.OrderEntry(it) } +
                    clientQuotes.map { ClientHistoryEntry.QuoteEntry(it) } +
                    clientVisits.map { ClientHistoryEntry.VisitEntry(it) })
                    .sortedByDescending { it.sortDateKey }
            }
            ClientHistoryFilter.WORK_ORDERS -> clientOrders.map { ClientHistoryEntry.OrderEntry(it) }
            ClientHistoryFilter.QUOTES -> clientQuotes.map { ClientHistoryEntry.QuoteEntry(it) }
            ClientHistoryFilter.VISITS -> clientVisits.map { ClientHistoryEntry.VisitEntry(it) }
        }
        val q = historySearchQuery.trim()
        if (q.isEmpty()) {
            base
        } else {
            base.filter { entry ->
                when (entry) {
                    is ClientHistoryEntry.OrderEntry -> {
                        val os = entry.order
                        os.osNumber.contains(q, ignoreCase = true) ||
                            os.serviceType.contains(q, ignoreCase = true) ||
                            os.description.contains(q, ignoreCase = true) ||
                            os.statusEnum.label.contains(q, ignoreCase = true) ||
                            os.paymentEnum.label.contains(q, ignoreCase = true) ||
                            os.scheduledDate.contains(q, ignoreCase = true) ||
                            os.completedDate.orEmpty().contains(q, ignoreCase = true)
                    }
                    is ClientHistoryEntry.QuoteEntry -> {
                        val qt = entry.quote
                        qt.displayCode.contains(q, ignoreCase = true) ||
                            qt.serviceType.contains(q, ignoreCase = true) ||
                            qt.description.contains(q, ignoreCase = true) ||
                            qt.statusEnum.label.contains(q, ignoreCase = true) ||
                            qt.linkedOsNumber.orEmpty().contains(q, ignoreCase = true) ||
                            qt.scheduledDate.orEmpty().contains(q, ignoreCase = true)
                    }
                    is ClientHistoryEntry.VisitEntry -> {
                        val vs = entry.visit
                        vs.scheduledDate.contains(q, ignoreCase = true) ||
                            vs.scheduledTime.contains(q, ignoreCase = true) ||
                            vs.statusEnum.label.contains(q, ignoreCase = true) ||
                            vs.notes.orEmpty().contains(q, ignoreCase = true) ||
                            vs.findings.orEmpty().contains(q, ignoreCase = true) ||
                            vs.actionsTaken.orEmpty().contains(q, ignoreCase = true) ||
                            "visita técnica".contains(q, ignoreCase = true)
                    }
                }
            }
        }
    }
    val paginatedHistory = remember(historyEntries, visibleHistoryCount) {
        historyEntries.take(visibleHistoryCount)
    }

    val heroDisplayName = client.displayName()
    val initials = remember(heroDisplayName) {
        heroDisplayName
            .trim()
            .split(Regex("\\s+"))
            .filter { it.isNotBlank() }
            .take(2)
            .joinToString("") { it.first().uppercase() }
            .ifBlank { "C" }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Centered Hero Profile Card
        item {
            val isDark = MaterialTheme.colorScheme.surface.red < 0.25f
            val heroGradient = Brush.verticalGradient(
                colors = if (isDark) {
                    listOf(NavyPrimary.copy(alpha = 0.35f), MaterialTheme.colorScheme.surface)
                } else {
                    listOf(NavyPrimary.copy(alpha = 0.10f), MaterialTheme.colorScheme.surface)
                },
            )
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = 2.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("client_detail_hero_card"),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(heroGradient)
                        .padding(horizontal = 20.dp, vertical = 22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    val avatarShape = if (client.isPjClient()) RoundedCornerShape(24.dp) else CircleShape
                    Box(
                        modifier = Modifier
                            .size(96.dp)
                            .clip(avatarShape)
                            .background(NavyPrimary)
                            .border(3.dp, MaterialTheme.colorScheme.surface, avatarShape)
                            .let { mod ->
                                if (avatarFile != null) mod.clickable { previewPhotoPath = avatarFile.absolutePath }
                                else mod
                            }
                            .testTag("client_detail_avatar"),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (avatarFile != null) {
                            AsyncImage(
                                model = avatarFile,
                                contentDescription = "Foto de $heroDisplayName",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                            )
                        } else if (client.isPjClient()) {
                            Icon(
                                imageVector = Icons.Rounded.Business,
                                contentDescription = "Pessoa Jurídica",
                                tint = Color.White,
                                modifier = Modifier.size(44.dp),
                            )
                        } else {
                            Text(
                                text = initials,
                                style = MaterialTheme.typography.headlineLarge,
                                color = Color.White,
                                fontWeight = FontWeight.ExtraBold,
                            )
                        }
                    }

                    Spacer(Modifier.height(12.dp))

                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = if (client.isPjClient()) NavyPrimary.copy(alpha = 0.14f) else EmeraldSecondary.copy(alpha = 0.14f),
                    ) {
                        Text(
                            text = client.clientTypeEnum().label,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (client.isPjClient()) NavyPrimary else EmeraldSecondary,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        )
                    }

                    Spacer(Modifier.height(8.dp))

                    Text(
                        text = heroDisplayName,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.ExtraBold,
                        textAlign = TextAlign.Center,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (client.isPjClient() && client.tradeName.isNotBlank() && !client.tradeName.equals(client.fullName, ignoreCase = true)) {
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = "Razão Social: ${client.fullName}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    Spacer(Modifier.height(10.dp))

                    val addressDisplay = buildString {
                        append(client.formattedAddress())
                        if (client.cep.isNotBlank()) append(" • CEP ${BrazilUtils.formatCep(client.cep)}")
                    }
                    CenteredProfileLine(
                        icon = Icons.Rounded.LocationOn,
                        text = addressDisplay.ifBlank { "Endereço não informado" },
                    )
                    Spacer(Modifier.height(4.dp))
                    val phonesText = buildString {
                        append(BrazilUtils.formatPhone(client.phone).ifBlank { "Telefone não informado" })
                        if (client.secondaryPhone.isNotBlank()) {
                            append(" • ${BrazilUtils.formatPhone(client.secondaryPhone)}")
                        }
                    }
                    CenteredProfileLine(
                        icon = Icons.Rounded.Phone,
                        text = phonesText,
                    )
                    if (client.isPjClient() && client.contactPerson.isNotBlank()) {
                        Spacer(Modifier.height(4.dp))
                        CenteredProfileLine(
                            icon = Icons.Rounded.Person,
                            text = "Responsável: ${client.contactPerson}",
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    CenteredProfileLine(
                        icon = Icons.Rounded.Email,
                        text = client.email.ifBlank { "E-mail não informado" },
                    )
                    Spacer(Modifier.height(4.dp))
                    CenteredProfileLine(
                        icon = Icons.Rounded.Badge,
                        text = buildString {
                            if (client.cpf.isNotBlank()) {
                                append("${client.documentTag()}: ${client.formattedDocument()}")
                            } else {
                                append(if (client.isPjClient()) "CNPJ não informado" else "CPF não informado")
                            }
                            if (client.isPjClient() && client.stateRegistration.isNotBlank()) {
                                append(" • IE: ${client.stateRegistration}")
                            }
                        },
                    )

                    Spacer(Modifier.height(16.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Button(
                            onClick = {
                                WhatsAppHelper.sendMessage(
                                    context,
                                    client.phone,
                                    "Olá, $heroDisplayName! Tudo bem?",
                                )
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = WhatsAppGreen,
                                contentColor = Color.White,
                            ),
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("client_detail_whatsapp_button"),
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.Chat, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(5.dp))
                            Text("WhatsApp", maxLines = 1)
                        }

                        OutlinedButton(
                            onClick = {
                                val digits = BrazilUtils.onlyDigits(client.phone)
                                if (digits.isNotEmpty()) {
                                    val dialIntent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$digits"))
                                    context.startActivity(dialIntent)
                                }
                            },
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("client_detail_call_button"),
                        ) {
                            Icon(Icons.Rounded.Call, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(5.dp))
                            Text("Ligar", maxLines = 1)
                        }

                        OutlinedButton(
                            onClick = onEditClient,
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("client_detail_edit_button"),
                        ) {
                            Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(5.dp))
                            Text("Editar", maxLines = 1)
                        }
                    }
                }
            }
        }

        // Client Score Card
        item {
            ClientScoreCard(
                summary = scoreSummary,
                totalReceived = totalReceived,
                totalPending = totalPending,
            )
        }

        // Notes Card (only if present)
        if (!client.notes.isNullOrBlank()) {
            item {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    shadowElevation = 1.dp,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Box(modifier = Modifier.padding(16.dp)) {
                        InfoRow(
                            icon = Icons.Rounded.Notes,
                            label = "Observações",
                            value = client.notes.trim(),
                        )
                    }
                }
            }
        }

        // History header & filters
        item {
            Spacer(Modifier.height(4.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Rounded.History,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "Histórico do cliente",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
            }
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                val counts = mapOf(
                    ClientHistoryFilter.ALL to (clientOrders.size + clientQuotes.size + clientVisits.size),
                    ClientHistoryFilter.WORK_ORDERS to clientOrders.size,
                    ClientHistoryFilter.QUOTES to clientQuotes.size,
                    ClientHistoryFilter.VISITS to clientVisits.size,
                )
                ClientHistoryFilter.entries.forEach { filter ->
                    val c = counts[filter] ?: 0
                    FilterChip(
                        selected = selectedFilter == filter,
                        onClick = { selectedFilter = filter },
                        label = { Text("${filter.label} ($c)") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = NavyPrimary,
                            selectedLabelColor = Color.White,
                        ),
                        modifier = Modifier.testTag("client_history_filter_${filter.name.lowercase()}"),
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            SearchFilterBar(
                query = historySearchQuery,
                onQueryChange = { historySearchQuery = it },
                placeholder = "Buscar OS, orçamento, serviço ou data...",
                testTag = "client_history_search_input",
            )
        }

        if (historyEntries.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Rounded.History,
                    title = if (historySearchQuery.isNotBlank()) {
                        "Nenhum resultado para \"$historySearchQuery\""
                    } else {
                        "Nenhum registro encontrado"
                    },
                    message = if (historySearchQuery.isNotBlank()) {
                        "Tente buscar por outro número de OS, orçamento, serviço ou data."
                    } else {
                        "Os serviços (OS), orçamentos e visitas técnicas de ${client.fullName} aparecerão automaticamente aqui."
                    },
                    actionLabel = if (historySearchQuery.isNotBlank()) "Limpar busca" else null,
                    onAction = if (historySearchQuery.isNotBlank()) ({ historySearchQuery = "" }) else null,
                )
            }
        } else {
            items(
                items = paginatedHistory,
                key = {
                    when (it) {
                        is ClientHistoryEntry.OrderEntry -> "os_${it.order.id}"
                        is ClientHistoryEntry.QuoteEntry -> "qt_${it.quote.id}"
                        is ClientHistoryEntry.VisitEntry -> "vs_${it.visit.id}"
                    }
                },
            ) { entry ->
                when (entry) {
                    is ClientHistoryEntry.OrderEntry -> ClientOrderHistoryCard(
                        os = entry.order,
                        onClick = { onOpenWorkOrder(entry.order) },
                    )
                    is ClientHistoryEntry.QuoteEntry -> ClientQuoteHistoryCard(
                        quote = entry.quote,
                        onClick = { onOpenQuote(entry.quote) },
                    )
                    is ClientHistoryEntry.VisitEntry -> ClientVisitHistoryCard(visit = entry.visit)
                }
            }
            item {
                PaginationFooter(
                    shownCount = paginatedHistory.size,
                    totalCount = historyEntries.size,
                    onLoadMore = { visibleHistoryCount += 10 },
                )
            }
        }
    }

    previewPhotoPath?.let { path ->
        PhotoPreviewDialog(
            path = path,
            onDismiss = { previewPhotoPath = null },
            onDelete = null,
        )
    }
}

@Composable
private fun CenteredProfileLine(
    icon: ImageVector,
    text: String,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(16.dp),
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun ClientScoreCard(
    summary: ClientScoreSummary,
    totalReceived: Double,
    totalPending: Double,
) {
    val accent = when {
        summary.score == null -> MaterialTheme.colorScheme.primary
        summary.score >= 85 -> EmeraldSecondary
        summary.score >= 65 -> MaterialTheme.colorScheme.primary
        summary.score >= 45 -> AmberTertiary
        else -> StatusRed
    }
    val trackColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
    val sweep = ((summary.score ?: 0).coerceIn(0, 100) / 100f) * 240f

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 2.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("client_score_card"),
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.Star,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "Score do Cliente",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                }
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = accent.copy(alpha = 0.14f),
                ) {
                    Text(
                        text = summary.label,
                        style = MaterialTheme.typography.labelMedium,
                        color = accent,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }
            }

            // Centered Gauge
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(140.dp),
                contentAlignment = Alignment.Center,
            ) {
                Canvas(modifier = Modifier.size(144.dp)) {
                    val strokeWidth = 14.dp.toPx()
                    val diameter = minOf(size.width, size.height) - strokeWidth
                    val topLeft = Offset((size.width - diameter) / 2f, (size.height - diameter) / 2f)
                    val arcSize = Size(diameter, diameter)
                    drawArc(
                        color = trackColor,
                        startAngle = 150f,
                        sweepAngle = 240f,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
                    )
                    if (summary.score != null && sweep > 0f) {
                        drawArc(
                            color = accent,
                            startAngle = 150f,
                            sweepAngle = sweep,
                            useCenter = false,
                            topLeft = topLeft,
                            size = arcSize,
                            style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
                        )
                    }
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = summary.score?.toString() ?: "—",
                        style = MaterialTheme.typography.displaySmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = accent,
                    )
                    Text(
                        text = if (summary.score != null) "de 100 pts" else "sem nota",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Text(
                text = summary.subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )

            // 2x3 Breakdown Grid
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    ScoreStatTile(
                        icon = Icons.Rounded.Description,
                        label = "Orçamentos",
                        value = summary.totalQuotes.toString(),
                        accent = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.weight(1f),
                    )
                    ScoreStatTile(
                        icon = Icons.Rounded.CheckCircle,
                        label = "Fechados",
                        value = summary.approvedQuotes.toString(),
                        accent = EmeraldSecondary,
                        modifier = Modifier.weight(1f),
                    )
                    ScoreStatTile(
                        icon = Icons.Rounded.TaskAlt,
                        label = "Concluídos",
                        value = summary.completedOrders.toString(),
                        accent = EmeraldSecondary,
                        modifier = Modifier.weight(1f),
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    ScoreStatTile(
                        icon = Icons.Rounded.Cancel,
                        label = "Rejeitados",
                        value = summary.rejectedQuotes.toString(),
                        accent = if (summary.rejectedQuotes > 0) StatusRed else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f),
                    )
                    ScoreStatTile(
                        icon = Icons.Rounded.Payments,
                        label = "Pagos",
                        value = summary.paidOrders.toString(),
                        accent = EmeraldSecondary,
                        modifier = Modifier.weight(1f),
                    )
                    ScoreStatTile(
                        icon = Icons.Rounded.Schedule,
                        label = "Em aberto",
                        value = summary.openItems.toString(),
                        accent = if (summary.openItems > 0) AmberTertiary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Total recebido",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = BrazilUtils.formatCurrency(totalReceived),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = EmeraldSecondary,
                    )
                }
                Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.End) {
                    Text(
                        text = "A receber",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = BrazilUtils.formatCurrency(totalPending),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (totalPending > 0.0) StatusRed else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun ScoreStatTile(
    icon: ImageVector,
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun InfoRow(
    icon: ImageVector,
    label: String,
    value: String,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier
                .padding(top = 2.dp)
                .size(18.dp),
        )
        Spacer(Modifier.width(10.dp))
        Column {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = value,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
}

@Composable
private fun MetricMiniCard(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 1.dp,
        modifier = modifier,
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun ClientOrderHistoryCard(
    os: WorkOrder,
    onClick: () -> Unit,
) {
    val badgeColor = when (os.statusEnum) {
        WorkOrderStatus.COMPLETED -> MaterialTheme.colorScheme.secondary
        WorkOrderStatus.SCHEDULED -> MaterialTheme.colorScheme.primary
        WorkOrderStatus.IN_PROGRESS, WorkOrderStatus.WAITING_MATERIAL -> AmberTertiary
        WorkOrderStatus.CANCELLED -> MaterialTheme.colorScheme.error
    }
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("client_history_os_card"),
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(badgeColor.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Rounded.Assignment, contentDescription = null, tint = badgeColor, modifier = Modifier.size(20.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "${os.osNumber} • ${os.serviceType}",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                val dateLabel = buildString {
                    append(os.completedDate?.takeIf { it.isNotBlank() } ?: os.scheduledDate)
                    os.scheduledTime?.takeIf { it.isNotBlank() }?.let { append(" às $it") }
                }
                Text(
                    text = "$dateLabel • ${os.statusEnum.label}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.width(8.dp))
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = BrazilUtils.formatCurrency(os.closedValue),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = os.paymentEnum.label,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (os.paymentEnum == PaymentStatus.RECEIVED) {
                        MaterialTheme.colorScheme.secondary
                    } else {
                        AmberTertiary
                    },
                )
            }
        }
    }
}

@Composable
private fun ClientQuoteHistoryCard(
    quote: Quote,
    onClick: () -> Unit,
) {
    val badgeColor = when (quote.statusEnum) {
        QuoteStatus.APPROVED -> MaterialTheme.colorScheme.secondary
        QuoteStatus.PENDING -> AmberTertiary
        QuoteStatus.REJECTED -> MaterialTheme.colorScheme.error
    }
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("client_history_quote_card"),
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(badgeColor.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Rounded.Description, contentDescription = null, tint = badgeColor, modifier = Modifier.size(20.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "${quote.displayCode} • ${quote.serviceType}",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                val meta = buildString {
                    append(quote.statusEnum.label)
                    quote.linkedOsNumber?.takeIf { it.isNotBlank() }?.let { append(" • $it") }
                    quote.scheduledDate?.takeIf { it.isNotBlank() }?.let { append(" • $it") }
                }
                Text(
                    text = meta,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(8.dp))
            Text(
                text = BrazilUtils.formatCurrency(quote.totalValue),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
            )
        }
    }
}

@Composable
private fun ClientVisitHistoryCard(visit: TechVisit) {
    val badgeColor = when (visit.statusEnum) {
        TechVisitStatus.DONE, TechVisitStatus.CONVERTED -> MaterialTheme.colorScheme.secondary
        TechVisitStatus.SCHEDULED -> MaterialTheme.colorScheme.primary
        TechVisitStatus.CANCELLED -> MaterialTheme.colorScheme.error
    }
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("client_history_visit_card"),
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(badgeColor.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Rounded.HomeRepairService, contentDescription = null, tint = badgeColor, modifier = Modifier.size(20.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Visita técnica • ${visit.statusEnum.label}",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = "${visit.scheduledDate} às ${visit.scheduledTime}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (!visit.notes.isNullOrBlank()) {
                    Text(
                        text = visit.notes.trim(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Spacer(Modifier.width(8.dp))
            Text(
                text = if (visit.visitFee > 0.0) BrazilUtils.formatCurrency(visit.visitFee) else "Grátis",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}
