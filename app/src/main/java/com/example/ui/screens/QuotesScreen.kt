package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Assignment
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import java.io.File
import com.example.data.CatalogMaterial
import com.example.data.Client
import com.example.data.PaymentStatus
import com.example.data.Quote
import com.example.data.QuoteMaterialItem
import com.example.data.QuoteStatus
import com.example.data.UserProfile
import com.example.data.WorkOrder
import com.example.data.WorkOrderStatus
import com.example.ui.MainViewModel
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.InfiniteScrollEffect
import com.example.ui.components.PaginationFooter
import com.example.ui.components.ProtectedDeleteDialog
import com.example.ui.components.QuoteStatusBadge
import com.example.ui.components.RegisterPaymentDialog
import com.example.ui.components.SearchFilterBar
import com.example.ui.components.SearchableClientPickerDialog
import com.example.ui.components.SwipeDeleteHint
import com.example.ui.components.SwipeToDeleteCardContainer
import com.example.ui.components.WhatsAppQuoteOptionsDialog
import com.example.ui.components.appTextFieldColors
import com.example.ui.theme.EmeraldSecondary
import com.example.ui.theme.NavyPrimary
import com.example.ui.theme.ProGold
import com.example.ui.theme.WhatsAppGreen
import com.example.util.BrazilUtils
import com.example.util.PdfGenerator
import com.example.util.WhatsAppHelper
import kotlinx.coroutines.launch

@Composable
fun QuotesScreen(
    profile: UserProfile,
    quotes: List<Quote>,
    workOrders: List<com.example.data.WorkOrder> = emptyList(),
    usedThisMonth: Int,
    publicQuoteBaseUrl: String,
    deletePassword: String,
    whatsappShowMaterialPrices: Boolean,
    whatsappShowTravelFee: Boolean,
    whatsappShowLaborValue: Boolean = true,
    onCreateQuote: () -> Unit,
    onEditQuote: (Quote) -> Unit,
    onDuplicateQuote: (Quote) -> Unit = {},
    onDeleteQuote: (Quote) -> Unit,
    onEnsurePublicLink: (Quote, showMaterialPrices: Boolean, showTravelFee: Boolean, showLaborValue: Boolean, (token: String, accessCode: String) -> Unit) -> Unit,
    onPreviewPublicQuote: (Quote) -> Unit,
    onOpenWorkOrder: (WorkOrder) -> Unit = {},
    onRegisterPayment: (WorkOrder, Double) -> Unit = { _, _ -> },
    onOpenProUpgrade: () -> Unit,
    onMessage: (String) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var filterStatus by remember { mutableStateOf<QuoteStatus?>(null) }
    var filterOnlyOpenOs by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var visibleCount by remember { mutableIntStateOf(10) }
    var deleteCandidate by remember { mutableStateOf<Quote?>(null) }
    var whatsAppCandidate by remember { mutableStateOf<Quote?>(null) }
    var materialsListCandidate by remember { mutableStateOf<Quote?>(null) }
    var paymentCandidate by remember { mutableStateOf<WorkOrder?>(null) }
    val listState = rememberLazyListState()

    LaunchedEffect(searchQuery, filterStatus, filterOnlyOpenOs) {
        visibleCount = 10
    }

    val openOsByQuoteId = remember(workOrders) {
        workOrders.filter { os ->
            os.statusEnum == WorkOrderStatus.SCHEDULED ||
                os.statusEnum == WorkOrderStatus.IN_PROGRESS ||
                os.statusEnum == WorkOrderStatus.WAITING_MATERIAL
        }.mapNotNull { os -> os.quoteId?.takeIf { it.isNotBlank() }?.let { it to os } }.toMap()
    }
    val openOsById = remember(workOrders) {
        workOrders.filter { os ->
            os.statusEnum == WorkOrderStatus.SCHEDULED ||
                os.statusEnum == WorkOrderStatus.IN_PROGRESS ||
                os.statusEnum == WorkOrderStatus.WAITING_MATERIAL
        }.associateBy { it.id }
    }
    fun findOpenOsFor(quote: Quote): WorkOrder? =
        quote.linkedOsId?.let { openOsById[it] } ?: openOsByQuoteId[quote.id]

    val completedOsByQuoteId = remember(workOrders) {
        workOrders.filter { it.statusEnum == WorkOrderStatus.COMPLETED }
            .mapNotNull { os -> os.quoteId?.takeIf { it.isNotBlank() }?.let { it to os } }
            .toMap()
    }
    val completedOsById = remember(workOrders) {
        workOrders.filter { it.statusEnum == WorkOrderStatus.COMPLETED }
            .associateBy { it.id }
    }
    fun findCompletedOsFor(quote: Quote): WorkOrder? =
        quote.linkedOsId?.let { completedOsById[it] } ?: completedOsByQuoteId[quote.id]

    val openQuotesCount = remember(quotes, openOsByQuoteId, openOsById) {
        quotes.count { findOpenOsFor(it) != null }
    }

    val filtered = remember(quotes, filterStatus, filterOnlyOpenOs, searchQuery, openOsByQuoteId, openOsById) {
        val q = searchQuery.trim()
        quotes.filter { quote ->
            val matchesStatus = when {
                filterOnlyOpenOs -> findOpenOsFor(quote) != null
                filterStatus == null -> true
                else -> quote.statusEnum == filterStatus
            }
            val matchesQuery = q.isEmpty() ||
                quote.clientName.contains(q, ignoreCase = true) ||
                quote.displayCode.contains(q, ignoreCase = true) ||
                quote.serviceType.contains(q, ignoreCase = true) ||
                quote.description.contains(q, ignoreCase = true) ||
                quote.warranty.contains(q, ignoreCase = true) ||
                quote.linkedOsNumber.orEmpty().contains(q, ignoreCase = true) ||
                quote.statusEnum.label.contains(q, ignoreCase = true)
            matchesStatus && matchesQuery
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

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // SaaS Plan Quota Banner
            if (!profile.isPro) {
                item {
                    val limitReached = usedThisMonth >= MainViewModel.FREE_PLAN_MONTHLY_QUOTE_LIMIT
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = if (limitReached) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.Rounded.Star, contentDescription = null, tint = ProGold)
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Plano Grátis: $usedThisMonth/${MainViewModel.FREE_PLAN_MONTHLY_QUOTE_LIMIT} orçamento(s) no mês",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    text = if (limitReached) "Limite atingido! Ative o Lidaly Pro para criar ilimitado."
                                    else "Ative o Lidaly Pro para orçamentos ilimitados, Pix e logo própria.",
                                    style = MaterialTheme.typography.bodySmall,
                                )
                            }
                            TextButton(onClick = onOpenProUpgrade) {
                                Text("Seja Pro", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            // Search Bar
            item {
                SearchFilterBar(
                    query = searchQuery,
                    onQueryChange = { searchQuery = it },
                    placeholder = "Buscar por cliente, código, serviço ou status...",
                    testTag = "quotes_search_input",
                )
            }

            // Filter Chips
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FilterChip(
                        selected = filterStatus == null && !filterOnlyOpenOs,
                        onClick = {
                            filterStatus = null
                            filterOnlyOpenOs = false
                        },
                        label = { Text("Todos (${quotes.size})") },
                    )
                    FilterChip(
                        selected = filterOnlyOpenOs,
                        onClick = {
                            filterStatus = null
                            filterOnlyOpenOs = true
                        },
                        label = { Text("Em aberto ($openQuotesCount)") },
                        modifier = Modifier.testTag("quotes_filter_open_chip"),
                    )
                    QuoteStatus.entries.forEach { st ->
                        val count = quotes.count { it.statusEnum == st }
                        FilterChip(
                            selected = !filterOnlyOpenOs && filterStatus == st,
                            onClick = {
                                filterOnlyOpenOs = false
                                filterStatus = st
                            },
                            label = { Text("${st.label} ($count)") },
                        )
                    }
                }
            }

            if (filtered.isNotEmpty()) {
                item { SwipeDeleteHint() }
            }

            if (filtered.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Rounded.Description,
                        title = if (searchQuery.isNotBlank()) "Nenhum resultado encontrado" else "Nenhum orçamento aqui",
                        message = if (searchQuery.isNotBlank()) {
                            "Nenhum orçamento corresponde a \"$searchQuery\"."
                        } else {
                            "Monte orçamentos detalhados com materiais, mão de obra, prazo e garantia. Envie em PDF ou WhatsApp."
                        },
                        actionLabel = if (searchQuery.isNotBlank()) "Limpar busca" else "Novo orçamento",
                        onAction = {
                            if (searchQuery.isNotBlank()) searchQuery = "" else onCreateQuote()
                        },
                    )
                }
            } else {
                items(paginated, key = { it.id }) { quote ->
                    SwipeToDeleteCardContainer(
                        onSwipeToDelete = { deleteCandidate = quote },
                        testTag = "quote_swipe_${quote.id}",
                    ) {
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
                                    text = quote.displayCode,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Bold,
                                )
                                QuoteStatusBadge(quote.statusEnum)
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = quote.clientName,
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = quote.serviceType,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Spacer(Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = BrazilUtils.formatCurrency(quote.totalValue),
                                    style = MaterialTheme.typography.titleLarge,
                                    color = EmeraldSecondary,
                                    fontWeight = FontWeight.ExtraBold,
                                )
                                quote.linkedOsNumber?.takeIf { it.isNotBlank() }?.let { osCode ->
                                    Text(
                                        text = "Gerou $osCode",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                }
                            }
                            if (!quote.scheduledDate.isNullOrBlank()) {
                                val timeSuffix = if (!quote.scheduledTime.isNullOrBlank()) " às ${quote.scheduledTime}" else ""
                                Text(
                                    text = "Agendado: ${quote.scheduledDate}$timeSuffix",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Spacer(Modifier.height(4.dp))
                            }
                            if (quote.statusEnum == QuoteStatus.PENDING) {
                                val createdSec = quote.createdAt?.seconds ?: 0L
                                val daysWaiting = if (createdSec > 0L) {
                                    ((System.currentTimeMillis() / 1000L - createdSec) / 86_400L).toInt()
                                } else 0
                                if (daysWaiting >= 3) {
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = MaterialTheme.colorScheme.tertiaryContainer,
                                    ) {
                                        Text(
                                            text = "Sem resposta há $daysWaiting dia(s) • Faça follow-up",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onTertiaryContainer,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                        )
                                    }
                                    Spacer(Modifier.height(4.dp))
                                }
                            }
                            if (quote.statusEnum == QuoteStatus.PENDING && !quote.accessCode.isNullOrBlank()) {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = MaterialTheme.colorScheme.secondaryContainer,
                                ) {
                                    Text(
                                        text = "Senha cliente: ${quote.accessCode}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = EmeraldSecondary,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    )
                                }
                                Spacer(Modifier.height(4.dp))
                            }
                            val completedOs = findCompletedOsFor(quote)
                            if (completedOs != null && completedOs.paymentEnum == PaymentStatus.PARTIAL) {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                ) {
                                    Text(
                                        text = "Pago: ${BrazilUtils.formatCurrency(completedOs.effectivePaidAmount)} • Falta: ${BrazilUtils.formatCurrency(completedOs.remainingAmount)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    )
                                }
                                Spacer(Modifier.height(4.dp))
                            }
                            Spacer(Modifier.height(8.dp))

                            // Action buttons row
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                if (quote.statusEnum == QuoteStatus.PENDING) {
                                    OutlinedButton(
                                        onClick = { onPreviewPublicQuote(quote) },
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .height(48.dp)
                                            .testTag("preview_public_quote_button"),
                                    ) {
                                        Icon(Icons.Rounded.Link, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Link cliente")
                                    }
                                    OutlinedButton(
                                        onClick = { onEditQuote(quote) },
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.height(48.dp),
                                    ) {
                                        Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Editar")
                                    }
                                }
                                OutlinedButton(
                                    onClick = {
                                        if (profile.isPro) onDuplicateQuote(quote) else onOpenProUpgrade()
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("quote_duplicate_button"),
                                ) {
                                    Icon(
                                        imageVector = if (profile.isPro) Icons.Rounded.ContentCopy else Icons.Rounded.Lock,
                                        contentDescription = null,
                                        tint = if (profile.isPro) MaterialTheme.colorScheme.primary else ProGold,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(if (profile.isPro) "Duplicar" else "Duplicar • PRO")
                                }
                                findOpenOsFor(quote)?.let { openOs ->
                                    Button(
                                        onClick = { onOpenWorkOrder(openOs) },
                                        shape = RoundedCornerShape(12.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = EmeraldSecondary,
                                            contentColor = Color.White,
                                        ),
                                        modifier = Modifier
                                            .height(48.dp)
                                            .testTag("quote_open_os_button"),
                                    ) {
                                        Icon(Icons.Rounded.Assignment, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Abrir ${openOs.osNumber}")
                                    }
                                }
                                completedOs?.let { doneOs ->
                                    if (doneOs.paymentEnum == PaymentStatus.RECEIVED) {
                                        Surface(
                                            shape = RoundedCornerShape(12.dp),
                                            color = MaterialTheme.colorScheme.secondaryContainer,
                                            modifier = Modifier.height(48.dp),
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 14.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                Icon(
                                                    Icons.Rounded.CheckCircle,
                                                    contentDescription = "Pagamento recebido",
                                                    tint = EmeraldSecondary,
                                                    modifier = Modifier.size(18.dp),
                                                )
                                                Spacer(Modifier.width(6.dp))
                                                Text(
                                                    text = "Recebido",
                                                    style = MaterialTheme.typography.labelLarge,
                                                    color = EmeraldSecondary,
                                                    fontWeight = FontWeight.Bold,
                                                )
                                            }
                                        }
                                    } else {
                                        Button(
                                            onClick = { paymentCandidate = doneOs },
                                            shape = RoundedCornerShape(12.dp),
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = EmeraldSecondary,
                                                contentColor = Color.White,
                                            ),
                                            modifier = Modifier
                                                .height(48.dp)
                                                .testTag("quote_register_payment_button"),
                                        ) {
                                            Icon(Icons.Rounded.Payments, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text(if (doneOs.paymentEnum == PaymentStatus.PARTIAL) "Pagar restante" else "Pagar")
                                        }
                                    }
                                }
                                OutlinedButton(
                                    onClick = {
                                        val hasMaterials = quote.materialItems.isNotEmpty() || quote.materials.isNotBlank()
                                        if (hasMaterials) {
                                            materialsListCandidate = quote
                                        } else {
                                            onMessage("Este orçamento não possui materiais cadastrados.")
                                        }
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("quote_materials_list_button"),
                                ) {
                                    Icon(
                                        Icons.Rounded.Inventory2,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text("Lista de materiais")
                                }
                                OutlinedButton(
                                    onClick = {
                                        scope.launch {
                                            PdfGenerator.generateQuotePdf(context, profile, quote)
                                                .onSuccess { file ->
                                                    PdfGenerator.sharePdf(context, file, "Orçamento ${quote.displayCode}")
                                                }
                                                .onFailure {
                                                    onMessage("Erro ao gerar PDF: ${it.localizedMessage}")
                                                }
                                        }
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.height(48.dp),
                                ) {
                                    Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("PDF")
                                }
                                OutlinedButton(
                                    onClick = { whatsAppCandidate = quote },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.height(48.dp),
                                ) {
                                    Icon(
                                        Icons.AutoMirrored.Rounded.Chat,
                                        contentDescription = null,
                                        tint = WhatsAppGreen,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text("WhatsApp")
                                }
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

        ExtendedFloatingActionButton(
            onClick = onCreateQuote,
            icon = { Icon(Icons.Rounded.Add, contentDescription = null) },
            text = { Text("Novo Orçamento") },
            containerColor = NavyPrimary,
            contentColor = Color.White,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp)
                .testTag("add_quote_fab"),
        )
    }

    deleteCandidate?.let { quote ->
        ProtectedDeleteDialog(
            itemTitle = quote.displayCode,
            itemDescription = "Deseja excluir o orçamento ${quote.displayCode} de ${quote.clientName}?",
            expectedPassword = deletePassword,
            onConfirmDelete = {
                onDeleteQuote(quote)
                deleteCandidate = null
            },
            onDismiss = { deleteCandidate = null },
        )
    }

    whatsAppCandidate?.let { quote ->
        WhatsAppQuoteOptionsDialog(
            quote = quote,
            initialShowMaterialPrices = whatsappShowMaterialPrices,
            initialShowTravelFee = whatsappShowTravelFee,
            initialShowLaborValue = whatsappShowLaborValue,
            onDismiss = { whatsAppCandidate = null },
            onSend = { showPrices, showTravel, showLabor ->
                whatsAppCandidate = null
                val sendWithTokenAndPin: (String, String) -> Unit = { token, pin ->
                    val cleanBase = publicQuoteBaseUrl.trim().trimEnd('/')
                    val separator = if (cleanBase.contains("?")) "&" else "?"
                    val url = "$cleanBase${separator}token=$token"
                    val msg = WhatsAppHelper.buildQuoteMessage(
                        profile = profile,
                        quote = quote,
                        publicApprovalUrl = url,
                        accessCode = pin,
                        showMaterialPrices = showPrices,
                        showTravelFee = showTravel,
                        showLaborValue = showLabor,
                    )
                    WhatsAppHelper.sendMessage(context, quote.clientPhone, msg)
                }
                onEnsurePublicLink(quote, showPrices, showTravel, showLabor, sendWithTokenAndPin)
            },
        )
    }

    paymentCandidate?.let { os ->
        RegisterPaymentDialog(
            os = os,
            onDismiss = { paymentCandidate = null },
            onConfirm = { amount ->
                paymentCandidate = null
                onRegisterPayment(os, amount)
            },
        )
    }

    materialsListCandidate?.let { quote ->
        MaterialsListShareDialog(
            quote = quote,
            onDismiss = { materialsListCandidate = null },
            onSendWhatsApp = { includePrices ->
                materialsListCandidate = null
                val msg = WhatsAppHelper.buildMaterialsListMessage(
                    profile = profile,
                    quote = quote,
                    includePrices = includePrices,
                )
                WhatsAppHelper.sendMessage(context, quote.clientPhone, msg)
            },
            onSendPdf = { includePrices ->
                materialsListCandidate = null
                scope.launch {
                    PdfGenerator.generateMaterialsListPdf(
                        context = context,
                        profile = profile,
                        quote = quote,
                        includePrices = includePrices,
                    )
                        .onSuccess { file ->
                            PdfGenerator.sharePdf(context, file, "Lista de Materiais ${quote.displayCode}")
                        }
                        .onFailure {
                            onMessage("Erro ao gerar PDF da lista: ${it.localizedMessage}")
                        }
                }
            },
        )
    }
}

@Composable
private fun MaterialsListShareDialog(
    quote: Quote,
    onDismiss: () -> Unit,
    onSendWhatsApp: (includePrices: Boolean) -> Unit,
    onSendPdf: (includePrices: Boolean) -> Unit,
) {
    var includePrices by remember { mutableStateOf(false) }
    val itemCount = remember(quote) {
        if (quote.materialItems.isNotEmpty()) {
            quote.materialItems.size
        } else {
            WhatsAppHelper.formatMaterialsList(quote, showPrices = false)
                .lines()
                .count { it.isNotBlank() }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(20.dp),
        icon = {
            Icon(
                imageVector = Icons.Rounded.Inventory2,
                contentDescription = null,
                tint = NavyPrimary,
            )
        },
        title = {
            Text(
                text = "Enviar lista de materiais",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "${quote.displayCode} • ${quote.clientName}\n$itemCount item(ns) prontos para enviar ao cliente.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { includePrices = !includePrices }
                        .padding(vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Checkbox(
                        checked = includePrices,
                        onCheckedChange = { includePrices = it },
                        modifier = Modifier.testTag("materials_list_include_prices_checkbox"),
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = "Incluir preços dos materiais",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
                Button(
                    onClick = { onSendPdf(includePrices) },
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = NavyPrimary,
                        contentColor = Color.White,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("materials_list_send_pdf_button"),
                ) {
                    Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Enviar em PDF (com logo)")
                }
                Button(
                    onClick = { onSendWhatsApp(includePrices) },
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = WhatsAppGreen,
                        contentColor = Color.White,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("materials_list_send_whatsapp_button"),
                ) {
                    Icon(Icons.AutoMirrored.Rounded.Chat, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Enviar no WhatsApp (Texto)")
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Fechar")
            }
        },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuoteFormScreen(
    profile: UserProfile,
    clients: List<Client>,
    catalogItems: List<CatalogMaterial>,
    existingQuote: Quote?,
    isBusy: Boolean,
    defaultExecutionTerm: String = "2 dias úteis",
    defaultWarranty: String = "90 dias",
    publicQuoteBaseUrl: String = "",
    whatsappShowMaterialPrices: Boolean = true,
    whatsappShowTravelFee: Boolean = true,
    whatsappShowLaborValue: Boolean = true,
    prefillClientId: String? = null,
    prefillTravelFee: Double? = null,
    prefillSector: String? = null,
    prefillDescription: String? = null,
    prefillRequestPhotos: List<String> = emptyList(),
    onSaveCatalogItem: (CatalogMaterial, () -> Unit) -> Unit = { _, done -> done() },
    onEnsurePublicLink: (Quote, showMaterialPrices: Boolean, showTravelFee: Boolean, showLaborValue: Boolean, (token: String, accessCode: String) -> Unit) -> Unit = { q, _, _, _, cb ->
        cb(q.publicToken.orEmpty(), q.accessCode.orEmpty())
    },
    onSave: (Quote, (String) -> Unit) -> Unit,
    onNeedClient: () -> Unit,
    onMessage: (String) -> Unit,
    onBack: () -> Unit,
    deletePassword: String = com.example.data.AppPreferences.DEFAULT_DELETE_PASSWORD,
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var selectedClient by remember(existingQuote, clients, prefillClientId) {
        mutableStateOf(
            clients.firstOrNull { it.id == (existingQuote?.clientId ?: prefillClientId) }
                ?: clients.firstOrNull()
        )
    }
    var showClientPicker by remember { mutableStateOf(false) }
    var serviceMenuExpanded by remember { mutableStateOf(false) }
    var warrantyMenuExpanded by remember { mutableStateOf(false) }

    var serviceType by remember(existingQuote, prefillSector) {
        mutableStateOf(existingQuote?.serviceType ?: prefillSector.orEmpty())
    }
    var description by remember(existingQuote, prefillDescription) {
        mutableStateOf(existingQuote?.description ?: prefillDescription.orEmpty())
    }
    val requestPhotos = remember(existingQuote, prefillRequestPhotos) {
        mutableStateListOf<String>().apply {
            val source = existingQuote?.requestPhotoPaths?.takeIf { it.isNotEmpty() } ?: prefillRequestPhotos
            addAll(source.filter { it.isNotBlank() }.take(4))
        }
    }
    var zoomedRequestPhotoPath by remember { mutableStateOf<String?>(null) }
    var pendingRequestPhotoDeleteIndex by remember { mutableStateOf<Int?>(null) }
    val materialItems = remember(existingQuote) {
        mutableStateListOf<QuoteMaterialItem>().apply {
            addAll(existingQuote?.materialItems.orEmpty())
        }
    }
    var showAddMaterialDialog by remember { mutableStateOf(false) }
    var editingMaterialIndex by remember { mutableStateOf<Int?>(null) }
    var pendingMaterialDeleteIndex by remember { mutableStateOf<Int?>(null) }
    var showCatalogPickerDialog by remember { mutableStateOf(false) }
    var pendingWhatsAppQuote by remember { mutableStateOf<Quote?>(null) }
    val availableSectors = remember(profile.sectors) {
        profile.sectors.filter { it.isNotBlank() }.distinct().ifEmpty { BrazilUtils.commonServiceTypes }
    }

    var laborInput by remember(existingQuote) {
        mutableStateOf(existingQuote?.laborValue?.takeIf { it > 0 }?.toString().orEmpty())
    }
    var travelInput by remember(existingQuote, prefillTravelFee) {
        val initial = existingQuote?.travelFee?.takeIf { it > 0 } ?: prefillTravelFee?.takeIf { it > 0 }
        mutableStateOf(initial?.toString().orEmpty())
    }
    var executionTerm by remember(existingQuote, defaultExecutionTerm) {
        mutableStateOf(existingQuote?.executionTerm?.ifBlank { defaultExecutionTerm } ?: defaultExecutionTerm)
    }
    var warranty by remember(existingQuote, defaultWarranty) {
        val raw = existingQuote?.warranty?.ifBlank { defaultWarranty } ?: defaultWarranty
        val normalized = BrazilUtils.warrantyOptions.firstOrNull { it.equals(raw, ignoreCase = true) } ?: "90 dias"
        mutableStateOf(normalized)
    }
    var formError by remember { mutableStateOf<String?>(null) }

    val materialsTotal = materialItems.sumOf { it.subtotal }
    val laborValue = BrazilUtils.parseCurrency(laborInput)
    val travelValue = BrazilUtils.parseCurrency(travelInput)
    val totalValue = materialsTotal + laborValue + travelValue

    fun formatMaterialQty(qty: Double): String =
        if (qty % 1.0 == 0.0) qty.toInt().toString() else String.format("%.2f", qty).replace('.', ',')

    fun formattedMaterialsText(): String {
        if (materialItems.isNotEmpty()) {
            return materialItems.joinToString("\n") { item ->
                "• ${formatMaterialQty(item.quantity)} ${item.unit} ${item.name} — ${BrazilUtils.formatCurrency(item.subtotal)}"
            }
        }
        return existingQuote?.materials.orEmpty()
    }

    fun buildCurrentQuote(): Quote? {
        val client = selectedClient
        if (client == null) {
            formError = "Selecione ou cadastre um cliente primeiro."
            return null
        }
        if (serviceType.isBlank()) {
            formError = "Informe o tipo de serviço."
            return null
        }
        if (totalValue <= 0.0) {
            formError = "Informe materiais, mão de obra ou deslocamento."
            return null
        }
        return Quote(
            id = existingQuote?.id.orEmpty(),
            quoteNumber = existingQuote?.quoteNumber ?: profile.nextQuoteNumber,
            clientId = client.id,
            clientName = client.displayName().take(120),
            clientCpf = client.formattedDocument(),
            clientPhone = BrazilUtils.formatPhone(client.phone).ifBlank { client.phone },
            clientAddress = client.formattedAddress(),
            serviceType = serviceType.trim(),
            description = description.trim(),
            materials = formattedMaterialsText(),
            materialsTotal = materialsTotal,
            materialItems = materialItems.toList(),
            laborValue = laborValue,
            travelFee = travelValue,
            totalValue = totalValue,
            executionTerm = executionTerm.trim(),
            warranty = warranty.trim(),
            yearMonth = existingQuote?.yearMonth ?: BrazilUtils.currentYearMonth(),
            publicToken = existingQuote?.publicToken,
            accessCode = existingQuote?.accessCode,
            scheduledDate = existingQuote?.scheduledDate,
            scheduledTime = existingQuote?.scheduledTime,
            requestPhotoPaths = requestPhotos.toList(),
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Voltar")
            }
            Text(
                text = if (existingQuote == null) "Novo Orçamento" else "Editar ${existingQuote.displayCode}",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
            )
        }

        if (clients.isEmpty()) {
            EmptyStateCard(
                icon = Icons.Rounded.Description,
                title = "Cadastre um cliente primeiro",
                message = "Para emitir um orçamento profissional, adicione nome, telefone e endereço do cliente.",
                actionLabel = "Cadastrar cliente agora",
                onAction = onNeedClient,
            )
            return@Column
        }

        // Client Selector with right-side search icon button
        Box(modifier = Modifier.fillMaxWidth()) {
            OutlinedTextField(
                value = selectedClient?.let { client ->
                    val name = client.displayName()
                    if (client.city.isNotBlank()) "$name • ${client.city}/${client.state}"
                    else name
                }.orEmpty(),
                onValueChange = {},
                readOnly = true,
                label = { Text("Cliente selecionado *") },
                placeholder = { Text("Toque para buscar cliente") },
                trailingIcon = {
                    IconButton(
                        onClick = { showClientPicker = true },
                        modifier = Modifier.testTag("quote_client_search_icon"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = "Pesquisar cliente",
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    }
                },
                shape = RoundedCornerShape(14.dp),
                colors = appTextFieldColors(),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("quote_client_selector"),
            )
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .padding(end = 52.dp)
                    .clickable { showClientPicker = true },
            )
        }

        // Service type dropdown + editable
        ExposedDropdownMenuBox(
            expanded = serviceMenuExpanded,
            onExpandedChange = { serviceMenuExpanded = !serviceMenuExpanded },
        ) {
            OutlinedTextField(
                value = serviceType,
                onValueChange = { serviceType = it; formError = null },
                label = { Text("Tipo de serviço *") },
                placeholder = { Text("Ex: Instalação de quadro elétrico") },
                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = serviceMenuExpanded) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = appTextFieldColors(),
                modifier = Modifier
                    .fillMaxWidth()
                    .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryEditable)
                    .testTag("quote_service_input"),
            )
            ExposedDropdownMenu(
                expanded = serviceMenuExpanded,
                onDismissRequest = { serviceMenuExpanded = false },
                containerColor = MaterialTheme.colorScheme.surface,
            ) {
                availableSectors.forEach { option ->
                    DropdownMenuItem(
                        text = { Text(option) },
                        onClick = {
                            serviceType = option
                            serviceMenuExpanded = false
                        },
                    )
                }
            }
        }

        OutlinedTextField(
            value = description,
            onValueChange = { description = it },
            label = { Text("Descrição detalhada") },
            minLines = 3,
            maxLines = 5,
            shape = RoundedCornerShape(14.dp),
            colors = appTextFieldColors(),
            modifier = Modifier.fillMaxWidth(),
        )

        if (requestPhotos.isNotEmpty()) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = 1.dp,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "Fotos enviadas pelo cliente (${requestPhotos.size})",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = "Toque na foto para ampliar.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        itemsIndexed(requestPhotos) { idx, path ->
                            val file = File(path)
                            Box(
                                modifier = Modifier
                                    .size(92.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(MaterialTheme.colorScheme.surfaceVariant)
                                    .clickable { zoomedRequestPhotoPath = path }
                                    .testTag("quote_request_photo_$idx"),
                            ) {
                                AsyncImage(
                                    model = file,
                                    contentDescription = "Foto do cliente ${idx + 1}",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize(),
                                )
                                IconButton(
                                    onClick = { pendingRequestPhotoDeleteIndex = idx },
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .testTag("quote_request_photo_delete_$idx"),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(26.dp)
                                            .clip(RoundedCornerShape(999.dp))
                                            .background(Color.Black.copy(alpha = 0.65f)),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Close,
                                            contentDescription = "Remover foto",
                                            tint = Color.White,
                                            modifier = Modifier.size(16.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Structured Materials Section
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surface,
            shadowElevation = 1.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Materiais inclusos (${materialItems.size})",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = BrazilUtils.formatCurrency(materialsTotal),
                        style = MaterialTheme.typography.titleSmall,
                        color = EmeraldSecondary,
                        fontWeight = FontWeight.ExtraBold,
                    )
                }

                // Two explicit action buttons: manual entry & catalog picker
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedButton(
                        onClick = {
                            editingMaterialIndex = null
                            showAddMaterialDialog = true
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("add_material_manual_button"),
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Adicionar item", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Button(
                        onClick = { showCatalogPickerDialog = true },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = NavyPrimary,
                            contentColor = Color.White,
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("pick_material_catalog_button"),
                    ) {
                        Icon(Icons.Rounded.Inventory2, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Do catálogo", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }

                if (materialItems.isEmpty()) {
                    Text(
                        text = "Nenhum material adicionado. Adicione manualmente (item, unidade, valor) ou escolha itens já salvos no Catálogo.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    materialItems.forEachIndexed { idx, item ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = item.name,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = "${formatMaterialQty(item.quantity)} ${item.unit} × ${BrazilUtils.formatCurrency(item.unitPrice)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = BrazilUtils.formatCurrency(item.subtotal),
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    IconButton(onClick = {
                                        editingMaterialIndex = idx
                                        showAddMaterialDialog = true
                                    }) {
                                        Icon(
                                            Icons.Rounded.Edit,
                                            contentDescription = "Editar material",
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                    IconButton(onClick = { pendingMaterialDeleteIndex = idx }) {
                                        Icon(
                                            Icons.Rounded.Delete,
                                            contentDescription = "Remover material",
                                            tint = MaterialTheme.colorScheme.error,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedTextField(
                value = laborInput,
                onValueChange = { laborInput = it; formError = null },
                label = { Text("Mão de obra (R$) *") },
                placeholder = { Text("450,00") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = appTextFieldColors(),
                modifier = Modifier
                    .weight(1f)
                    .testTag("quote_labor_input"),
            )
            OutlinedTextField(
                value = travelInput,
                onValueChange = { travelInput = it },
                label = { Text("Deslocamento (R$)") },
                placeholder = { Text("50,00") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = appTextFieldColors(),
                modifier = Modifier.weight(1f),
            )
        }

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedTextField(
                value = executionTerm,
                onValueChange = { executionTerm = it },
                label = { Text("Prazo de execução") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = appTextFieldColors(),
                modifier = Modifier.weight(1f),
            )
            ExposedDropdownMenuBox(
                expanded = warrantyMenuExpanded,
                onExpandedChange = { warrantyMenuExpanded = !warrantyMenuExpanded },
                modifier = Modifier.weight(1f),
            ) {
                OutlinedTextField(
                    value = warranty,
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("Garantia") },
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = warrantyMenuExpanded) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = appTextFieldColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable)
                        .testTag("quote_warranty_dropdown"),
                )
                ExposedDropdownMenu(
                    expanded = warrantyMenuExpanded,
                    onDismissRequest = { warrantyMenuExpanded = false },
                    containerColor = MaterialTheme.colorScheme.surface,
                ) {
                    BrazilUtils.warrantyOptions.forEach { option ->
                        DropdownMenuItem(
                            text = { Text(option) },
                            onClick = {
                                warranty = option
                                warrantyMenuExpanded = false
                            },
                        )
                    }
                }
            }
        }

        // Highlighted Total Bar
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = NavyPrimary,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "VALOR TOTAL",
                    style = MaterialTheme.typography.titleSmall,
                    color = Color(0xFFD7E5F8),
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = BrazilUtils.formatCurrency(totalValue),
                    style = MaterialTheme.typography.headlineMedium,
                    color = Color.White,
                    fontWeight = FontWeight.ExtraBold,
                )
            }
        }

        formError?.let { msg ->
            Surface(
                color = MaterialTheme.colorScheme.errorContainer,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = msg,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(12.dp),
                )
            }
        }

        // Required 3 action buttons: Salvar, PDF Profissional, WhatsApp
        Button(
            onClick = {
                val q = buildCurrentQuote() ?: return@Button
                onSave(q) { onBack() }
            },
            enabled = !isBusy,
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = EmeraldSecondary,
                contentColor = Color.White,
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
                .testTag("save_quote_button"),
        ) {
            if (isBusy) {
                CircularProgressIndicator(modifier = Modifier.size(22.dp), color = Color.White, strokeWidth = 2.dp)
            } else {
                Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text("Salvar orçamento", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            OutlinedButton(
                onClick = {
                    val q = buildCurrentQuote() ?: return@OutlinedButton
                    scope.launch {
                        PdfGenerator.generateQuotePdf(context, profile, q)
                            .onSuccess { file ->
                                PdfGenerator.sharePdf(context, file, "Orçamento ${q.displayCode}")
                            }
                            .onFailure {
                                onMessage("Erro ao gerar PDF: ${it.localizedMessage}")
                            }
                    }
                },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(50.dp)
                    .testTag("generate_quote_pdf_button"),
            ) {
                Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Gerar PDF profissional", maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Button(
                onClick = {
                    val q = buildCurrentQuote() ?: return@Button
                    val token = q.publicToken?.takeIf { it.isNotBlank() }
                    val pin = q.accessCode?.takeIf { it.length == 5 }
                    if (token == null || pin == null) {
                        onMessage("Salve o orçamento primeiro para gerar o link e a senha de 5 dígitos.")
                        return@Button
                    }
                    pendingWhatsAppQuote = q
                },
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = WhatsAppGreen,
                    contentColor = Color.White,
                ),
                modifier = Modifier
                    .weight(1f)
                    .height(50.dp)
                    .testTag("send_quote_whatsapp_button"),
            ) {
                Icon(Icons.AutoMirrored.Rounded.Chat, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("WhatsApp", maxLines = 1)
            }
        }

        Spacer(Modifier.height(24.dp))
    }

    if (showAddMaterialDialog) {
        val editing = editingMaterialIndex?.let { materialItems.getOrNull(it) }
        AddQuoteMaterialDialog(
            existing = editing,
            onDismiss = {
                showAddMaterialDialog = false
                editingMaterialIndex = null
            },
            onConfirm = { newItem, saveToCatalog ->
                val idx = editingMaterialIndex
                if (idx != null && idx in materialItems.indices) {
                    materialItems[idx] = newItem
                } else {
                    materialItems.add(newItem)
                }
                if (saveToCatalog) {
                    onSaveCatalogItem(
                        CatalogMaterial(
                            name = newItem.name,
                            unit = newItem.unit,
                            unitPrice = newItem.unitPrice,
                        )
                    ) {}
                }
                formError = null
                showAddMaterialDialog = false
                editingMaterialIndex = null
            },
        )
    }

    if (showClientPicker) {
        SearchableClientPickerDialog(
            clients = clients,
            selectedClientId = selectedClient?.id,
            onDismiss = { showClientPicker = false },
            onSelect = { client ->
                selectedClient = client
                showClientPicker = false
                formError = null
            },
            searchTestTag = "quote_client_search_input",
        )
    }

    if (showCatalogPickerDialog) {
        CatalogPickerDialog(
            catalogItems = catalogItems,
            onDismiss = { showCatalogPickerDialog = false },
            onSelect = { mat, qty ->
                materialItems.add(
                    QuoteMaterialItem(
                        name = mat.name,
                        unit = mat.unit,
                        quantity = qty,
                        unitPrice = mat.unitPrice,
                    )
                )
                formError = null
            },
        )
    }

    pendingMaterialDeleteIndex?.let { idx ->
        val item = materialItems.getOrNull(idx)
        if (item != null) {
            ProtectedDeleteDialog(
                itemTitle = "material do orçamento",
                itemDescription = "Deseja excluir \"${item.name}\" deste orçamento?",
                expectedPassword = deletePassword,
                onConfirmDelete = {
                    if (idx in materialItems.indices) {
                        materialItems.removeAt(idx)
                    }
                    pendingMaterialDeleteIndex = null
                },
                onDismiss = { pendingMaterialDeleteIndex = null },
            )
        } else {
            pendingMaterialDeleteIndex = null
        }
    }

    zoomedRequestPhotoPath?.let { path ->
        Dialog(onDismissRequest = { zoomedRequestPhotoPath = null }) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = Color.Black,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Box(modifier = Modifier.fillMaxWidth()) {
                    AsyncImage(
                        model = File(path),
                        contentDescription = "Foto do cliente ampliada",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(0.85f)
                            .padding(8.dp),
                    )
                    IconButton(
                        onClick = { zoomedRequestPhotoPath = null },
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(6.dp)
                            .testTag("quote_request_photo_zoom_close"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Fechar foto",
                            tint = Color.White,
                        )
                    }
                }
            }
        }
    }

    pendingRequestPhotoDeleteIndex?.let { idx ->
        if (idx in requestPhotos.indices) {
            ProtectedDeleteDialog(
                itemTitle = "foto do orçamento",
                itemDescription = "Deseja remover esta foto enviada pelo cliente do orçamento?",
                expectedPassword = deletePassword,
                onConfirmDelete = {
                    if (idx in requestPhotos.indices) {
                        requestPhotos.removeAt(idx)
                    }
                    pendingRequestPhotoDeleteIndex = null
                },
                onDismiss = { pendingRequestPhotoDeleteIndex = null },
            )
        } else {
            pendingRequestPhotoDeleteIndex = null
        }
    }

    pendingWhatsAppQuote?.let { q ->
        WhatsAppQuoteOptionsDialog(
            quote = q,
            initialShowMaterialPrices = whatsappShowMaterialPrices,
            initialShowTravelFee = whatsappShowTravelFee,
            initialShowLaborValue = whatsappShowLaborValue,
            onDismiss = { pendingWhatsAppQuote = null },
            onSend = { showPrices, showTravel, showLabor ->
                pendingWhatsAppQuote = null
                onEnsurePublicLink(q, showPrices, showTravel, showLabor) { token, pin ->
                    val cleanBase = publicQuoteBaseUrl.trim().trimEnd('/')
                    val separator = if (cleanBase.contains("?")) "&" else "?"
                    val url = "$cleanBase${separator}token=$token"
                    val msg = WhatsAppHelper.buildQuoteMessage(
                        profile = profile,
                        quote = q,
                        publicApprovalUrl = url,
                        accessCode = pin,
                        showMaterialPrices = showPrices,
                        showTravelFee = showTravel,
                        showLaborValue = showLabor,
                    )
                    WhatsAppHelper.sendMessage(context, q.clientPhone, msg)
                }
            },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddQuoteMaterialDialog(
    existing: QuoteMaterialItem?,
    onDismiss: () -> Unit,
    onConfirm: (QuoteMaterialItem, saveToCatalog: Boolean) -> Unit,
) {
    var name by remember(existing) { mutableStateOf(existing?.name.orEmpty()) }
    var unit by remember(existing) { mutableStateOf(existing?.unit ?: "un") }
    var qtyInput by remember(existing) {
        val initial = existing?.quantity ?: 1.0
        mutableStateOf(if (initial % 1.0 == 0.0) initial.toInt().toString() else initial.toString())
    }
    var priceInput by remember(existing) {
        mutableStateOf(existing?.unitPrice?.takeIf { it > 0 }?.toString().orEmpty())
    }
    var saveToCatalog by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    val qty = BrazilUtils.parseCurrency(qtyInput).coerceAtLeast(0.0)
    val unitPrice = BrazilUtils.parseCurrency(priceInput)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        BackHandler(onBack = onDismiss)
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = MaterialTheme.colorScheme.background,
            topBar = {
                TopAppBar(
                    title = {
                        Text(
                            text = if (existing == null) "Adicionar Material" else "Editar Material",
                            fontWeight = FontWeight.Bold,
                        )
                    },
                    navigationIcon = {
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Voltar")
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background,
                    ),
                )
            },
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .consumeWindowInsets(innerPadding)
                    .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime))
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it; error = null },
                    label = { Text("Item / Material *") },
                    placeholder = { Text("Ex: Disjuntor bipolar 32A") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    shape = RoundedCornerShape(14.dp),
                    colors = appTextFieldColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("manual_material_name_input"),
                )
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Unidade", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        materialUnits.forEach { u ->
                            FilterChip(
                                selected = unit == u,
                                onClick = { unit = u },
                                label = { Text(u) },
                            )
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = qtyInput,
                        onValueChange = { qtyInput = it; error = null },
                        label = { Text("Quantidade *") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        colors = appTextFieldColors(),
                        modifier = Modifier.weight(0.42f),
                    )
                    OutlinedTextField(
                        value = priceInput,
                        onValueChange = { priceInput = it; error = null },
                        label = { Text("Valor unit. (R$) *") },
                        placeholder = { Text("0,00") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        colors = appTextFieldColors(),
                        modifier = Modifier
                            .weight(0.58f)
                            .testTag("manual_material_price_input"),
                    )
                }
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Subtotal do item", style = MaterialTheme.typography.titleSmall)
                        Text(
                            text = BrazilUtils.formatCurrency(qty * unitPrice),
                            style = MaterialTheme.typography.titleLarge,
                            color = EmeraldSecondary,
                            fontWeight = FontWeight.ExtraBold,
                        )
                    }
                }
                if (existing == null) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(
                            checked = saveToCatalog,
                            onCheckedChange = { saveToCatalog = it },
                        )
                        Text(
                            text = "Salvar também no catálogo de materiais",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }
                error?.let {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = it,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(12.dp),
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                Button(
                    colors = ButtonDefaults.buttonColors(
                        containerColor = EmeraldSecondary,
                        contentColor = Color.White,
                    ),
                    shape = RoundedCornerShape(16.dp),
                    onClick = {
                        when {
                            name.isBlank() -> error = "Informe o nome do item."
                            qty <= 0.0 -> error = "A quantidade deve ser maior que zero."
                            unitPrice < 0.0 -> error = "Valor inválido."
                            else -> onConfirm(
                                QuoteMaterialItem(
                                    name = name.trim(),
                                    unit = unit,
                                    quantity = qty,
                                    unitPrice = unitPrice,
                                ),
                                saveToCatalog,
                            )
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("confirm_manual_material_button"),
                ) {
                    Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (existing == null) "Adicionar ao orçamento" else "Atualizar item",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CatalogPickerDialog(
    catalogItems: List<CatalogMaterial>,
    onDismiss: () -> Unit,
    onSelect: (CatalogMaterial, Double) -> Unit,
) {
    var search by remember { mutableStateOf("") }
    var selectedQtyItem by remember { mutableStateOf<CatalogMaterial?>(null) }
    var qtyInput by remember { mutableStateOf("1") }
    var addedCounts by remember { mutableStateOf<Map<String, Int>>(emptyMap()) }
    var lastAddedMessage by remember { mutableStateOf<String?>(null) }
    val totalAdded = addedCounts.values.sum()

    LaunchedEffect(lastAddedMessage) {
        if (lastAddedMessage != null) {
            kotlinx.coroutines.delay(3500L)
            lastAddedMessage = null
        }
    }

    val filtered = remember(catalogItems, search) {
        if (search.isBlank()) catalogItems
        else catalogItems.filter {
            it.name.contains(search, ignoreCase = true) ||
                it.category.orEmpty().contains(search, ignoreCase = true) ||
                it.unit.contains(search, ignoreCase = true)
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        BackHandler {
            if (selectedQtyItem != null) selectedQtyItem = null else onDismiss()
        }
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = MaterialTheme.colorScheme.background,
            topBar = {
                TopAppBar(
                    title = {
                        Text(
                            text = if (selectedQtyItem == null) "Selecionar do Catálogo" else "Definir Quantidade",
                            fontWeight = FontWeight.Bold,
                        )
                    },
                    navigationIcon = {
                        IconButton(onClick = {
                            if (selectedQtyItem != null) selectedQtyItem = null else onDismiss()
                        }) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Voltar")
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background,
                    ),
                )
            },
            bottomBar = {
                if (selectedQtyItem == null && totalAdded > 0) {
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        shadowElevation = 4.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime)),
                    ) {
                        Button(
                            onClick = onDismiss,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = EmeraldSecondary,
                                contentColor = Color.White,
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp)
                                .height(50.dp)
                                .testTag("catalog_picker_done_button"),
                        ) {
                            Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "Concluir ($totalAdded ${if (totalAdded == 1) "item adicionado" else "itens adicionados"})",
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }
            },
        ) { innerPadding ->
            val picked = selectedQtyItem
            if (picked == null) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .consumeWindowInsets(innerPadding)
                        .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime))
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    SearchFilterBar(
                        query = search,
                        onQueryChange = { search = it },
                        placeholder = "Buscar material...",
                        testTag = "catalog_picker_search_input",
                    )

                    lastAddedMessage?.let { msg ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("catalog_added_feedback_banner"),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = null,
                                    tint = EmeraldSecondary,
                                    modifier = Modifier.size(18.dp),
                                )
                                Text(
                                    text = msg,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    }

                    if (filtered.isEmpty()) {
                        EmptyStateCard(
                            icon = Icons.Rounded.Inventory2,
                            title = if (catalogItems.isEmpty()) "Catálogo vazio" else "Nada encontrado",
                            message = if (catalogItems.isEmpty()) {
                                "Cadastre itens em Mais > Catálogo ou use \"Adicionar item\" e marque \"Salvar também no catálogo\"."
                            } else "Nenhum material encontrado para \"$search\".",
                        )
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            items(filtered, key = { it.id }) { mat ->
                                val addedQty = addedCounts[mat.id] ?: 0
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = MaterialTheme.colorScheme.surface,
                                    shadowElevation = 1.dp,
                                    onClick = {
                                        selectedQtyItem = mat
                                        qtyInput = "1"
                                    },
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
                                                text = mat.name,
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.SemiBold,
                                            )
                                            Text(
                                                text = "Unidade: ${mat.unit}" +
                                                    if (!mat.category.isNullOrBlank()) " • ${mat.category}" else "",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                            if (addedQty > 0) {
                                                Spacer(Modifier.height(4.dp))
                                                Surface(
                                                    shape = RoundedCornerShape(6.dp),
                                                    color = MaterialTheme.colorScheme.secondaryContainer,
                                                ) {
                                                    Text(
                                                        text = "Adicionado ($addedQty)",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = EmeraldSecondary,
                                                        fontWeight = FontWeight.Bold,
                                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                                    )
                                                }
                                            }
                                        }
                                        Text(
                                            text = BrazilUtils.formatCurrency(mat.unitPrice),
                                            style = MaterialTheme.typography.titleMedium,
                                            color = EmeraldSecondary,
                                            fontWeight = FontWeight.Bold,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                val qty = BrazilUtils.parseCurrency(qtyInput).coerceAtLeast(0.0)
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .consumeWindowInsets(innerPadding)
                        .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime))
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(picked.name, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                            Text(
                                text = "${BrazilUtils.formatCurrency(picked.unitPrice)} por ${picked.unit}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    OutlinedTextField(
                        value = qtyInput,
                        onValueChange = { qtyInput = it },
                        label = { Text("Quantidade (${picked.unit})") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        colors = appTextFieldColors(),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("Subtotal", style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = BrazilUtils.formatCurrency(qty * picked.unitPrice),
                                style = MaterialTheme.typography.titleLarge,
                                color = EmeraldSecondary,
                                fontWeight = FontWeight.ExtraBold,
                            )
                        }
                    }
                    Button(
                        colors = ButtonDefaults.buttonColors(
                            containerColor = EmeraldSecondary,
                            contentColor = Color.White,
                        ),
                        shape = RoundedCornerShape(16.dp),
                        onClick = {
                            val finalQty = BrazilUtils.parseCurrency(qtyInput).coerceAtLeast(1.0)
                            val qtyLabel = if (finalQty % 1.0 == 0.0) finalQty.toInt().toString() else finalQty.toString()
                            onSelect(picked, finalQty)
                            addedCounts = addedCounts + (picked.id to ((addedCounts[picked.id] ?: 0) + 1))
                            lastAddedMessage = "${picked.name} ($qtyLabel ${picked.unit}) adicionado ao orçamento!"
                            selectedQtyItem = null
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .testTag("catalog_picker_add_button"),
                    ) {
                        Text(
                            text = "Adicionar ao orçamento",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
        }
    }
}
