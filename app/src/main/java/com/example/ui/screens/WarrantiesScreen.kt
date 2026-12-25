package com.example.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.Quote
import com.example.data.UserProfile
import com.example.data.WorkOrder
import com.example.data.WorkOrderStatus
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.InfiniteScrollEffect
import com.example.ui.components.PaginationFooter
import com.example.ui.components.SearchFilterBar
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.draw.clip
import com.example.ui.theme.EmeraldSecondary
import com.example.ui.theme.NavyPrimary
import com.example.ui.theme.StatusAmber
import com.example.ui.theme.StatusAmberBg
import com.example.ui.theme.StatusGreen
import com.example.ui.theme.StatusGreenBg
import com.example.ui.theme.StatusRed
import com.example.ui.theme.StatusRedBg
import com.example.ui.theme.WhatsAppGreen
import com.example.util.BrazilUtils
import com.example.util.PdfGenerator
import com.example.util.WhatsAppHelper
import kotlinx.coroutines.launch

@Composable
fun WarrantiesScreen(
    profile: UserProfile,
    workOrders: List<WorkOrder>,
    quotes: List<Quote>,
    defaultWarranty: String,
    onMessage: (String) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var searchQuery by remember { mutableStateOf("") }
    var selectedTerm by remember { mutableStateOf<String?>(null) }
    var visibleCount by remember { mutableIntStateOf(10) }
    val listState = rememberLazyListState()

    val quoteById = remember(quotes) { quotes.associateBy { it.id } }
    val completedOrders = remember(workOrders) {
        workOrders.filter { it.statusEnum == WorkOrderStatus.COMPLETED }
    }

    LaunchedEffect(searchQuery, selectedTerm) {
        visibleCount = 10
    }

    val filtered = remember(completedOrders, quoteById, defaultWarranty, searchQuery, selectedTerm) {
        val q = searchQuery.trim()
        val fallback = defaultWarranty.ifBlank { "90 dias" }
        completedOrders.filter { os ->
            val term = os.quoteId?.let { quoteById[it]?.warranty }?.takeIf { it.isNotBlank() } ?: fallback
            val issuedDate = os.completedDate?.takeIf { it.isNotBlank() } ?: os.scheduledDate
            val matchesTerm = selectedTerm == null || term.equals(selectedTerm, ignoreCase = true)
            val matchesQuery = q.isEmpty() ||
                os.osNumber.contains(q, ignoreCase = true) ||
                os.clientName.contains(q, ignoreCase = true) ||
                os.serviceType.contains(q, ignoreCase = true) ||
                term.contains(q, ignoreCase = true) ||
                issuedDate.contains(q, ignoreCase = true)
            matchesTerm && matchesQuery
        }
    }
    val paginated = remember(filtered, visibleCount) {
        filtered.take(visibleCount)
    }

    InfiniteScrollEffect(
        listState = listState,
        loadedCount = paginated.size,
        totalCount = filtered.size,
        onLoadMore = { visibleCount += 10 },
    )

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = NavyPrimary,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        Icons.Rounded.VerifiedUser,
                        contentDescription = null,
                        tint = Color(0xFFA7F3D0),
                        modifier = Modifier.size(34.dp),
                    )
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(
                            text = "${completedOrders.size} serviço(s) com garantia",
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = "Prazo padrão configurado: ${defaultWarranty.ifBlank { "90 dias" }}",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFFD7E5F8),
                        )
                    }
                }
            }
        }

        item {
            SearchFilterBar(
                query = searchQuery,
                onQueryChange = { searchQuery = it },
                placeholder = "Buscar por OS, cliente, serviço ou prazo...",
                testTag = "warranties_search_input",
            )
        }

        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FilterChip(
                    selected = selectedTerm == null,
                    onClick = { selectedTerm = null },
                    label = { Text("Todas (${completedOrders.size})") },
                )
                BrazilUtils.warrantyOptions.forEach { termOption ->
                    FilterChip(
                        selected = selectedTerm == termOption,
                        onClick = { selectedTerm = if (selectedTerm == termOption) null else termOption },
                        label = { Text(termOption) },
                    )
                }
            }
        }

        if (filtered.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Rounded.VerifiedUser,
                    title = if (searchQuery.isNotBlank() || selectedTerm != null) "Nenhum resultado encontrado" else "Nenhum certificado emitido",
                    message = if (searchQuery.isNotBlank() || selectedTerm != null) {
                        "Nenhuma garantia corresponde aos filtros selecionados."
                    } else {
                        "Quando uma Ordem de Serviço for concluída, ela aparecerá aqui com o prazo de garantia pronto para gerar PDF e enviar no WhatsApp."
                    },
                    actionLabel = if (searchQuery.isNotBlank() || selectedTerm != null) "Limpar filtros" else null,
                    onAction = if (searchQuery.isNotBlank() || selectedTerm != null) ({
                        searchQuery = ""
                        selectedTerm = null
                    }) else null,
                )
            }
        } else {
            items(paginated, key = { it.id }) { os ->
                val warrantyTerm = os.quoteId
                    ?.let { quoteById[it]?.warranty }
                    ?.takeIf { it.isNotBlank() }
                    ?: defaultWarranty.ifBlank { "90 dias" }
                val issuedDate = os.completedDate?.takeIf { it.isNotBlank() } ?: os.scheduledDate
                val countdown = remember(issuedDate, warrantyTerm, os.warrantyExpiresAt) {
                    val base = BrazilUtils.computeWarrantyCountdown(issuedDate, warrantyTerm)
                    val lockedExpiry = os.warrantyExpiresAt?.trim().orEmpty()
                    if (lockedExpiry.isNotBlank()) {
                        base.copy(
                            remainingDays = BrazilUtils.computeRemainingDaysUntil(lockedExpiry),
                            expiresDateBr = lockedExpiry,
                        )
                    } else {
                        base
                    }
                }
                val isDarkSurface = MaterialTheme.colorScheme.surface.red < 0.25f
                val badgeFg: Color
                val badgeBg: Color
                val countdownLabel: String
                when {
                    countdown.remainingDays >= 30 -> {
                        badgeFg = if (isDarkSurface) Color(0xFF34D399) else StatusGreen
                        badgeBg = if (isDarkSurface) Color(0xFF064E3B) else StatusGreenBg
                        countdownLabel = "${countdown.remainingDays} dias restantes"
                    }
                    countdown.remainingDays in 1..29 -> {
                        badgeFg = if (isDarkSurface) Color(0xFFFBBF24) else StatusAmber
                        badgeBg = if (isDarkSurface) Color(0xFF78350F) else StatusAmberBg
                        countdownLabel = if (countdown.remainingDays == 1) {
                            "1 dia restante"
                        } else {
                            "${countdown.remainingDays} dias restantes"
                        }
                    }
                    else -> {
                        badgeFg = if (isDarkSurface) Color(0xFFF87171) else StatusRed
                        badgeBg = if (isDarkSurface) Color(0xFF450A0A) else StatusRedBg
                        countdownLabel = "Garantia vencida (0 dias)"
                    }
                }
                val progressFraction = (countdown.remainingDays.toFloat() / countdown.totalDays.toFloat()).coerceIn(0f, 1f)

                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    shadowElevation = 1.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("warranty_item_card"),
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = os.osNumber,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.ExtraBold,
                            )
                            Surface(color = badgeBg, shape = RoundedCornerShape(999.dp)) {
                                Text(
                                    text = countdownLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = badgeFg,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                )
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = os.clientName,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = os.serviceType,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(8.dp))
                        // Visual countdown bar
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(999.dp))
                                .background(badgeBg),
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(if (countdown.remainingDays == 0) 1f else progressFraction)
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(badgeFg),
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        Icons.Rounded.CalendarToday,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(13.dp),
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text(
                                        text = "Emitido: $issuedDate • Prazo: $warrantyTerm",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Text(
                                    text = if (countdown.remainingDays == 0) {
                                        "Expirou em ${countdown.expiresDateBr}"
                                    } else {
                                        "Válida até ${countdown.expiresDateBr}"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = badgeFg,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                            Text(
                                text = BrazilUtils.formatCurrency(os.closedValue),
                                style = MaterialTheme.typography.titleSmall,
                                color = EmeraldSecondary,
                                fontWeight = FontWeight.ExtraBold,
                            )
                        }
                        Spacer(Modifier.height(12.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            OutlinedButton(
                                onClick = {
                                    scope.launch {
                                        PdfGenerator.generateWarrantyPdf(context, profile, os, warrantyTerm)
                                            .onSuccess { file ->
                                                PdfGenerator.sharePdf(context, file, "Garantia ${os.osNumber}")
                                            }
                                            .onFailure {
                                                onMessage("Erro ao gerar certificado de garantia.")
                                            }
                                    }
                                },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("warranty_pdf_button"),
                            ) {
                                Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Certificado PDF", maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            Button(
                                onClick = {
                                    val sender = profile.businessName.ifBlank { profile.ownerName.ifBlank { "Lidaly" } }
                                    val msg = buildString {
                                        appendLine("Olá, ${os.clientName}!")
                                        appendLine()
                                        appendLine("Segue o registro de *Garantia* do seu serviço (${os.osNumber}) realizado por *$sender*:")
                                        appendLine("🔧 *Serviço:* ${os.serviceType}")
                                        appendLine("📅 *Concluído em:* $issuedDate")
                                        appendLine("🛡️ *Prazo de garantia:* *$warrantyTerm*")
                                        appendLine()
                                        appendLine("Guarde esta mensagem como comprovante. Estamos à disposição!")
                                    }
                                    WhatsAppHelper.sendMessage(context, os.clientPhone, msg)
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = WhatsAppGreen,
                                    contentColor = Color.White,
                                ),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("warranty_whatsapp_button"),
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.Chat, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("WhatsApp", maxLines = 1)
                            }
                        }
                    }
                }
            }
            item {
                PaginationFooter(
                    shownCount = paginated.size,
                    totalCount = filtered.size,
                    onLoadMore = { visibleCount += 10 },
                )
            }
        }
    }
}
