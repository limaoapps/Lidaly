package com.example.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Link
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.CatalogMaterial
import com.example.data.Client
import com.example.data.Quote
import com.example.data.QuoteMaterialItem
import com.example.data.QuoteStatus
import com.example.data.UserProfile
import com.example.ui.MainViewModel
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.InfiniteScrollEffect
import com.example.ui.components.PaginationFooter
import com.example.ui.components.QuoteStatusBadge
import com.example.ui.components.SearchFilterBar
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
    usedThisMonth: Int,
    publicQuoteBaseUrl: String,
    onCreateQuote: () -> Unit,
    onEditQuote: (Quote) -> Unit,
    onApproveQuote: (Quote) -> Unit,
    onRejectQuote: (Quote) -> Unit,
    onDeleteQuote: (Quote) -> Unit,
    onEnsurePublicLink: (Quote, (token: String, accessCode: String) -> Unit) -> Unit,
    onPreviewPublicQuote: (Quote) -> Unit,
    onOpenProUpgrade: () -> Unit,
    onMessage: (String) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var filterStatus by remember { mutableStateOf<QuoteStatus?>(null) }
    var searchQuery by remember { mutableStateOf("") }
    var visibleCount by remember { mutableIntStateOf(10) }
    var deleteCandidate by remember { mutableStateOf<Quote?>(null) }
    val listState = rememberLazyListState()

    LaunchedEffect(searchQuery, filterStatus) {
        visibleCount = 10
    }

    val filtered = remember(quotes, filterStatus, searchQuery) {
        val q = searchQuery.trim()
        quotes.filter { quote ->
            val matchesStatus = filterStatus == null || quote.statusEnum == filterStatus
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
                                    text = "Plano Grátis: $usedThisMonth/${MainViewModel.FREE_PLAN_MONTHLY_QUOTE_LIMIT} orçamento no mês",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    text = if (limitReached) "Limite atingido! Ative o Pro para criar ilimitado."
                                    else "Ative o Pro para orçamentos ilimitados e logo própria.",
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
                        selected = filterStatus == null,
                        onClick = { filterStatus = null },
                        label = { Text("Todos (${quotes.size})") },
                    )
                    QuoteStatus.entries.forEach { st ->
                        val count = quotes.count { it.statusEnum == st }
                        FilterChip(
                            selected = filterStatus == st,
                            onClick = { filterStatus = st },
                            label = { Text("${st.label} ($count)") },
                        )
                    }
                }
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
                                quote.linkedOsNumber?.let { osCode ->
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
                                    color = NavyPrimary,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Spacer(Modifier.height(4.dp))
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
                            Spacer(Modifier.height(8.dp))

                            // Action buttons row
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                if (quote.statusEnum == QuoteStatus.PENDING) {
                                    Button(
                                        onClick = { onApproveQuote(quote) },
                                        shape = RoundedCornerShape(12.dp),
                                        colors = ButtonDefaults.buttonColors(containerColor = EmeraldSecondary),
                                        modifier = Modifier.height(48.dp),
                                    ) {
                                        Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Aprovar")
                                    }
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
                                    onClick = {
                                        val sendWithTokenAndPin: (String, String) -> Unit = { token, pin ->
                                            val cleanBase = publicQuoteBaseUrl.trim().trimEnd('/')
                                            val separator = if (cleanBase.contains("?")) "&" else "?"
                                            val url = "$cleanBase${separator}token=$token"
                                            val msg = WhatsAppHelper.buildQuoteMessage(profile, quote, url, pin)
                                            WhatsAppHelper.sendMessage(context, quote.clientPhone, msg)
                                        }
                                        val existingToken = quote.publicToken
                                        val existingPin = quote.accessCode?.takeIf { it.length == 5 }
                                        if (!existingToken.isNullOrBlank() && existingPin != null) {
                                            sendWithTokenAndPin(existingToken, existingPin)
                                        } else {
                                            onEnsurePublicLink(quote, sendWithTokenAndPin)
                                        }
                                    },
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
                                if (quote.statusEnum == QuoteStatus.PENDING) {
                                    IconButton(onClick = { onRejectQuote(quote) }) {
                                        Icon(
                                            Icons.Rounded.Close,
                                            contentDescription = "Recusar orçamento",
                                            tint = MaterialTheme.colorScheme.error,
                                        )
                                    }
                                }
                                IconButton(onClick = { deleteCandidate = quote }) {
                                    Icon(
                                        Icons.Rounded.Delete,
                                        contentDescription = "Excluir orçamento",
                                        tint = MaterialTheme.colorScheme.error,
                                    )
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
        AlertDialog(
            onDismissRequest = { deleteCandidate = null },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("Excluir orçamento?") },
            text = { Text("Remover ${quote.displayCode} de ${quote.clientName}?") },
            confirmButton = {
                TextButton(onClick = {
                    onDeleteQuote(quote)
                    deleteCandidate = null
                }) { Text("Excluir", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { deleteCandidate = null }) { Text("Cancelar") }
            },
        )
    }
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
    prefillClientId: String? = null,
    prefillTravelFee: Double? = null,
    onSaveCatalogItem: (CatalogMaterial, () -> Unit) -> Unit = { _, done -> done() },
    onSave: (Quote, (String) -> Unit) -> Unit,
    onNeedClient: () -> Unit,
    onMessage: (String) -> Unit,
    onBack: () -> Unit,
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
    var clientMenuExpanded by remember { mutableStateOf(false) }
    var serviceMenuExpanded by remember { mutableStateOf(false) }
    var warrantyMenuExpanded by remember { mutableStateOf(false) }

    var serviceType by remember(existingQuote) { mutableStateOf(existingQuote?.serviceType.orEmpty()) }
    var description by remember(existingQuote) { mutableStateOf(existingQuote?.description.orEmpty()) }
    val materialItems = remember(existingQuote) {
        mutableStateListOf<QuoteMaterialItem>().apply {
            addAll(existingQuote?.materialItems.orEmpty())
        }
    }
    var showAddMaterialDialog by remember { mutableStateOf(false) }
    var editingMaterialIndex by remember { mutableStateOf<Int?>(null) }
    var showCatalogPickerDialog by remember { mutableStateOf(false) }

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
            clientName = client.fullName,
            clientCpf = client.cpf,
            clientPhone = client.phone,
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

        // Client Selector
        ExposedDropdownMenuBox(
            expanded = clientMenuExpanded,
            onExpandedChange = { clientMenuExpanded = !clientMenuExpanded },
        ) {
            OutlinedTextField(
                value = selectedClient?.let { client ->
                    if (client.city.isNotBlank()) "${client.fullName} • ${client.city}/${client.state}"
                    else client.fullName
                }.orEmpty(),
                onValueChange = {},
                readOnly = true,
                label = { Text("Cliente selecionado *") },
                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = clientMenuExpanded) },
                shape = RoundedCornerShape(14.dp),
                colors = appTextFieldColors(),
                modifier = Modifier
                    .fillMaxWidth()
                    .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable),
            )
            ExposedDropdownMenu(
                expanded = clientMenuExpanded,
                onDismissRequest = { clientMenuExpanded = false },
                containerColor = MaterialTheme.colorScheme.surface,
            ) {
                clients.forEach { client ->
                    DropdownMenuItem(
                        text = {
                            Column {
                                Text(client.fullName, style = MaterialTheme.typography.titleSmall)
                                Text(client.formattedAddress(), style = MaterialTheme.typography.bodySmall, maxLines = 1)
                            }
                        },
                        onClick = {
                            selectedClient = client
                            clientMenuExpanded = false
                            formError = null
                        },
                    )
                }
            }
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
                BrazilUtils.commonServiceTypes.forEach { option ->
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
                        colors = ButtonDefaults.buttonColors(containerColor = NavyPrimary),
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
                                        color = NavyPrimary,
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
                                    IconButton(onClick = { materialItems.removeAt(idx) }) {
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
            colors = ButtonDefaults.buttonColors(containerColor = EmeraldSecondary),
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
                    val cleanBase = publicQuoteBaseUrl.trim().trimEnd('/')
                    val separator = if (cleanBase.contains("?")) "&" else "?"
                    val url = "$cleanBase${separator}token=$token"
                    val msg = WhatsAppHelper.buildQuoteMessage(profile, q, url, pin)
                    WhatsAppHelper.sendMessage(context, q.clientPhone, msg)
                },
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = WhatsAppGreen),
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
                onMessage("${mat.name} adicionado ao orçamento.")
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
                    .windowInsetsPadding(WindowInsets.navigationBars)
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
                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldSecondary),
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
        ) { innerPadding ->
            val picked = selectedQtyItem
            if (picked == null) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .windowInsetsPadding(WindowInsets.navigationBars)
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    OutlinedTextField(
                        value = search,
                        onValueChange = { search = it },
                        placeholder = { Text("Buscar material...") },
                        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        colors = appTextFieldColors(),
                        modifier = Modifier.fillMaxWidth(),
                    )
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
                        .windowInsetsPadding(WindowInsets.navigationBars)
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
                        colors = ButtonDefaults.buttonColors(containerColor = EmeraldSecondary),
                        shape = RoundedCornerShape(16.dp),
                        onClick = {
                            val finalQty = BrazilUtils.parseCurrency(qtyInput).coerceAtLeast(1.0)
                            onSelect(picked, finalQty)
                            selectedQtyItem = null
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp),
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
