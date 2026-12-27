package com.example.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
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
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.AppPreferences
import com.example.data.Client
import com.example.data.TechVisit
import com.example.data.TechVisitStatus
import com.example.data.UserProfile
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.InfiniteScrollEffect
import com.example.ui.components.PaginationFooter
import com.example.ui.components.ProtectedDeleteDialog
import com.example.ui.components.SearchFilterBar
import com.example.ui.components.SearchableClientPickerDialog
import com.example.ui.components.appTextFieldColors
import com.example.ui.theme.EmeraldSecondary
import com.example.ui.theme.NavyPrimary
import com.example.ui.theme.StatusAmber
import com.example.ui.theme.StatusAmberBg
import com.example.ui.theme.StatusBlue
import com.example.ui.theme.StatusBlueBg
import com.example.ui.theme.StatusGreen
import com.example.ui.theme.StatusGreenBg
import com.example.ui.theme.StatusRed
import com.example.ui.theme.StatusRedBg
import com.example.ui.theme.WhatsAppGreen
import com.example.util.BrazilUtils
import com.example.util.WhatsAppHelper

@Composable
fun TechVisitsScreen(
    profile: UserProfile,
    visits: List<TechVisit>,
    clients: List<Client>,
    isBusy: Boolean,
    deletePassword: String = AppPreferences.DEFAULT_DELETE_PASSWORD,
    onSaveVisit: (TechVisit, () -> Unit) -> Unit,
    onDeleteVisit: (TechVisit) -> Unit,
    onConvertToQuote: (TechVisit) -> Unit,
    onNeedClient: () -> Unit,
) {
    val context = LocalContext.current
    var selectedFilter by remember { mutableStateOf<TechVisitStatus?>(null) }
    var searchQuery by remember { mutableStateOf("") }
    var visibleCount by remember { mutableIntStateOf(10) }
    var editingVisit by remember { mutableStateOf<TechVisit?>(null) }
    var selectedVisitForDetail by remember { mutableStateOf<TechVisit?>(null) }
    var showForm by remember { mutableStateOf(false) }
    var deleteCandidate by remember { mutableStateOf<TechVisit?>(null) }
    val listState = rememberLazyListState()

    LaunchedEffect(searchQuery, selectedFilter) {
        visibleCount = 10
    }

    val filtered = remember(visits, selectedFilter, searchQuery) {
        val q = searchQuery.trim()
        visits.filter { visit ->
            val matchesStatus = selectedFilter == null || visit.statusEnum == selectedFilter
            val matchesQuery = q.isEmpty() ||
                visit.clientName.contains(q, ignoreCase = true) ||
                visit.clientPhone.contains(q, ignoreCase = true) ||
                visit.clientAddress.contains(q, ignoreCase = true) ||
                visit.scheduledDate.contains(q, ignoreCase = true) ||
                visit.scheduledTime.contains(q, ignoreCase = true) ||
                visit.notes.orEmpty().contains(q, ignoreCase = true) ||
                visit.findings.orEmpty().contains(q, ignoreCase = true) ||
                visit.actionsTaken.orEmpty().contains(q, ignoreCase = true) ||
                visit.statusEnum.label.contains(q, ignoreCase = true)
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
            item {
                SearchFilterBar(
                    query = searchQuery,
                    onQueryChange = { searchQuery = it },
                    placeholder = "Buscar por cliente, data, endereço ou nota...",
                    testTag = "visits_search_input",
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
                        selected = selectedFilter == null,
                        onClick = { selectedFilter = null },
                        label = { Text("Todas (${visits.size})") },
                    )
                    TechVisitStatus.entries.forEach { st ->
                        val count = visits.count { it.statusEnum == st }
                        FilterChip(
                            selected = selectedFilter == st,
                            onClick = { selectedFilter = st },
                            label = { Text("${st.label} ($count)") },
                        )
                    }
                }
            }

            if (filtered.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Rounded.Build,
                        title = if (searchQuery.isNotBlank()) "Nenhum resultado encontrado" else "Nenhuma visita técnica",
                        message = if (searchQuery.isNotBlank()) {
                            "Nenhuma visita técnica corresponde a \"$searchQuery\"."
                        } else {
                            "Agende visitas de diagnóstico, registre taxa de deslocamento/avaliação e converta direto em orçamento."
                        },
                        actionLabel = when {
                            searchQuery.isNotBlank() -> "Limpar busca"
                            clients.isEmpty() -> "Cadastrar cliente"
                            else -> "Agendar visita"
                        },
                        onAction = {
                            when {
                                searchQuery.isNotBlank() -> searchQuery = ""
                                clients.isEmpty() -> onNeedClient()
                                else -> {
                                    editingVisit = null
                                    showForm = true
                                }
                            }
                        },
                    )
                }
            } else {
                items(paginated, key = { it.id }) { visit ->
                    TechVisitCard(
                        visit = visit,
                        onClick = { selectedVisitForDetail = visit },
                        onEdit = {
                            editingVisit = visit
                            showForm = true
                        },
                        onDelete = { deleteCandidate = visit },
                        onWhatsApp = {
                            WhatsAppHelper.sendMessage(
                                context,
                                visit.clientPhone,
                                buildVisitWhatsAppMessage(profile, visit),
                            )
                        },
                        onConvert = { onConvertToQuote(visit) },
                    )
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
            onClick = {
                if (clients.isEmpty()) {
                    onNeedClient()
                } else {
                    editingVisit = null
                    showForm = true
                }
            },
            icon = { Icon(Icons.Rounded.Add, contentDescription = null) },
            text = { Text("Nova Visita") },
            containerColor = EmeraldSecondary,
            contentColor = Color.White,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp)
                .testTag("add_visit_fab"),
        )
    }

    if (showForm) {
        TechVisitFullScreenForm(
            existing = editingVisit,
            clients = clients,
            isBusy = isBusy,
            onDismiss = { showForm = false },
            onConfirm = { saved ->
                onSaveVisit(saved) { showForm = false }
            },
        )
    }

    selectedVisitForDetail?.let { visit ->
        // Keep fresh snapshot from live visits list if updated
        val latest = visits.firstOrNull { it.id == visit.id } ?: visit
        TechVisitDetailFullScreen(
            visit = latest,
            isBusy = isBusy,
            onDismiss = { selectedVisitForDetail = null },
            onSaveReport = { updated ->
                onSaveVisit(updated) {
                    selectedVisitForDetail = updated
                }
            },
            onWhatsApp = { currentVisit ->
                WhatsAppHelper.sendMessage(
                    context,
                    currentVisit.clientPhone,
                    buildVisitWhatsAppMessage(profile, currentVisit),
                )
            },
            onConvertToQuote = { currentVisit ->
                selectedVisitForDetail = null
                onConvertToQuote(currentVisit)
            },
        )
    }

    deleteCandidate?.let { visit ->
        ProtectedDeleteDialog(
            itemTitle = "visita técnica",
            itemDescription = "Deseja excluir a visita de ${visit.clientName} em ${visit.scheduledDate}?",
            expectedPassword = deletePassword,
            onConfirmDelete = {
                onDeleteVisit(visit)
                deleteCandidate = null
            },
            onDismiss = { deleteCandidate = null },
        )
    }
}

private fun buildVisitWhatsAppMessage(profile: UserProfile, visit: TechVisit): String {
    val sender = profile.businessName.ifBlank { profile.ownerName.ifBlank { "Lidaly" } }
    return buildString {
        appendLine("Olá, ${visit.clientName}! Tudo bem?")
        appendLine()
        appendLine("Segue as informações da *visita técnica* de *$sender*:")
        appendLine("📅 *Data:* ${visit.scheduledDate}")
        if (visit.scheduledTime.isNotBlank()) appendLine("⏰ *Horário:* ${visit.scheduledTime}")
        if (visit.clientAddress.isNotBlank()) appendLine("📍 *Local:* ${visit.clientAddress}")
        if (visit.visitFee > 0) appendLine("💰 *Taxa de visita:* ${BrazilUtils.formatCurrency(visit.visitFee)}")
        visit.findings?.takeIf { it.isNotBlank() }?.let { appendLine("🔎 *O que foi averiguado:* $it") }
        visit.actionsTaken?.takeIf { it.isNotBlank() }?.let { appendLine("🛠️ *O que foi feito:* $it") }
        visit.notes?.takeIf { it.isNotBlank() }?.let { appendLine("📝 *Obs:* $it") }
        appendLine()
        appendLine("Qualquer dúvida ou se quiser fechar o orçamento, é só me chamar!")
    }
}

@Composable
private fun TechVisitCard(
    visit: TechVisit,
    onClick: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onWhatsApp: () -> Unit,
    onConvert: () -> Unit,
) {
    val (bg, fg) = when (visit.statusEnum) {
        TechVisitStatus.SCHEDULED -> StatusBlueBg to StatusBlue
        TechVisitStatus.DONE -> StatusAmberBg to StatusAmber
        TechVisitStatus.CONVERTED -> StatusGreenBg to StatusGreen
        TechVisitStatus.CANCELLED -> StatusRedBg to StatusRed
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("tech_visit_card"),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Rounded.CalendarMonth,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = buildString {
                            append(visit.scheduledDate)
                            if (visit.scheduledTime.isNotBlank()) append(" • ${visit.scheduledTime}")
                        },
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold,
                    )
                }
                Surface(color = bg, shape = RoundedCornerShape(999.dp)) {
                    Text(
                        text = visit.statusEnum.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = fg,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }
            }

            Spacer(Modifier.height(6.dp))
            Text(
                text = visit.clientName,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )

            if (visit.clientAddress.isNotBlank()) {
                Spacer(Modifier.height(2.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Rounded.LocationOn,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(14.dp),
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = visit.clientAddress,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            visit.findings?.takeIf { it.isNotBlank() }?.let { f ->
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Averiguado: $f",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            visit.actionsTaken?.takeIf { it.isNotBlank() }?.let { a ->
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "Feito: $a",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            visit.notes?.takeIf { it.isNotBlank() }?.let { notes ->
                Spacer(Modifier.height(6.dp))
                Text(
                    text = notes,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (visit.findings.isNullOrBlank() && visit.actionsTaken.isNullOrBlank()) {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Toque no card para registrar o que foi averiguado e feito",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                )
            }

            if (visit.visitFee > 0) {
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Taxa de visita: ${BrazilUtils.formatCurrency(visit.visitFee)}",
                    style = MaterialTheme.typography.titleSmall,
                    color = EmeraldSecondary,
                    fontWeight = FontWeight.ExtraBold,
                )
            }

            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (visit.statusEnum != TechVisitStatus.CONVERTED && visit.statusEnum != TechVisitStatus.CANCELLED) {
                    Button(
                        onClick = onConvert,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = NavyPrimary,
                            contentColor = Color.White,
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("convert_visit_to_quote_button"),
                    ) {
                        Icon(Icons.Rounded.Description, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Gerar Orçamento")
                    }
                }
                OutlinedButton(
                    onClick = onWhatsApp,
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
                IconButton(onClick = onEdit) {
                    Icon(Icons.Rounded.Edit, contentDescription = "Editar visita")
                }
                IconButton(onClick = onDelete) {
                    Icon(
                        Icons.Rounded.Delete,
                        contentDescription = "Excluir visita",
                        tint = MaterialTheme.colorScheme.error,
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TechVisitFullScreenForm(
    existing: TechVisit?,
    clients: List<Client>,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (TechVisit) -> Unit,
) {
    var selectedClient by remember(existing, clients) {
        mutableStateOf(
            clients.firstOrNull { it.id == existing?.clientId } ?: clients.firstOrNull()
        )
    }
    var showClientPicker by remember { mutableStateOf(false) }
    var showDatePicker by remember { mutableStateOf(false) }
    var showTimePicker by remember { mutableStateOf(false) }
    val defaultDateAndTime = remember(existing) {
        if (existing != null) {
            existing.scheduledDate to existing.scheduledTime
        } else {
            // Never auto-pick a system hour — user must explicitly choose the visit time.
            BrazilUtils.currentDateBr() to ""
        }
    }
    var date by remember(existing) { mutableStateOf(defaultDateAndTime.first) }
    var time by remember(existing) { mutableStateOf(defaultDateAndTime.second) }
    var feeInput by remember(existing) {
        mutableStateOf(existing?.visitFee?.takeIf { it > 0 }?.toString().orEmpty())
    }
    var notes by remember(existing) { mutableStateOf(existing?.notes.orEmpty()) }
    var status by remember(existing) { mutableStateOf(existing?.statusEnum ?: TechVisitStatus.SCHEDULED) }
    var error by remember { mutableStateOf<String?>(null) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = MaterialTheme.colorScheme.background,
            topBar = {
                TopAppBar(
                    title = {
                        Text(
                            text = if (existing == null) "Agendar Visita Técnica" else "Editar Visita Técnica",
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
        ) { padding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .consumeWindowInsets(padding)
                    .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime))
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                // Searchable client selector
                Box(modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = selectedClient?.displayName().orEmpty(),
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Cliente *") },
                        placeholder = { Text("Toque para buscar cliente") },
                        trailingIcon = {
                            Icon(
                                Icons.Rounded.Search,
                                contentDescription = "Buscar cliente",
                                tint = MaterialTheme.colorScheme.primary,
                            )
                        },
                        supportingText = selectedClient?.formattedAddress()?.takeIf { it.isNotBlank() }?.let { addr ->
                            { Text(addr, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                        },
                        colors = appTextFieldColors(),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("visit_client_selector"),
                    )
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .clickable { showClientPicker = true },
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    // Calendar DatePicker field
                    Box(modifier = Modifier.weight(1.2f)) {
                        OutlinedTextField(
                            value = date,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Data *") },
                            placeholder = { Text("dd/MM/aaaa") },
                            trailingIcon = {
                                Icon(
                                    Icons.Rounded.CalendarMonth,
                                    contentDescription = "Abrir calendário",
                                    tint = MaterialTheme.colorScheme.primary,
                                )
                            },
                            singleLine = true,
                            colors = appTextFieldColors(),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("visit_date_selector"),
                        )
                        Box(
                            modifier = Modifier
                                .matchParentSize()
                                .clickable { showDatePicker = true },
                        )
                    }
                    Box(modifier = Modifier.weight(0.8f)) {
                        OutlinedTextField(
                            value = time,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Horário *") },
                            placeholder = { Text("Escolher") },
                            trailingIcon = {
                                Icon(
                                    Icons.Rounded.Schedule,
                                    contentDescription = "Escolher horário",
                                    tint = MaterialTheme.colorScheme.primary,
                                )
                            },
                            singleLine = true,
                            colors = appTextFieldColors(),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("visit_time_selector"),
                        )
                        Box(
                            modifier = Modifier
                                .matchParentSize()
                                .clickable { showTimePicker = true },
                        )
                    }
                }

                OutlinedTextField(
                    value = feeInput,
                    onValueChange = { feeInput = it },
                    label = { Text("Taxa de visita (R$)") },
                    placeholder = { Text("0,00") },
                    colors = appTextFieldColors(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth(),
                )

                Text("Status", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    TechVisitStatus.entries.forEach { st ->
                        FilterChip(
                            selected = status == st,
                            onClick = { status = st },
                            label = { Text(st.label) },
                        )
                    }
                }

                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Diagnóstico / observações") },
                    minLines = 3,
                    maxLines = 5,
                    colors = appTextFieldColors(),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth(),
                )

                error?.let {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            it,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(12.dp),
                        )
                    }
                }

                Spacer(Modifier.height(8.dp))
                Button(
                    enabled = !isBusy,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = EmeraldSecondary,
                        contentColor = Color.White,
                    ),
                    shape = RoundedCornerShape(16.dp),
                    onClick = {
                        val client = selectedClient
                        val cleanDate = date.trim()
                        val cleanTime = time.trim()
                        val timeRegex = Regex("^([01]\\d|2[0-3]):[0-5]\\d$")
                        val todayUtcMillis = BrazilUtils.parseDateBrToUtcMillis(BrazilUtils.currentDateBr())
                        val selectedUtcMillis = BrazilUtils.parseDateBrToUtcMillis(cleanDate)
                        val enforceFuture = existing == null || status == TechVisitStatus.SCHEDULED
                        val isPastDate = enforceFuture && todayUtcMillis != null && selectedUtcMillis != null && selectedUtcMillis < todayUtcMillis
                        val isPastTimeToday = if (enforceFuture && cleanDate == BrazilUtils.currentDateBr() && timeRegex.matches(cleanTime)) {
                            val nowCal = java.util.Calendar.getInstance()
                            val nowMinutes = nowCal.get(java.util.Calendar.HOUR_OF_DAY) * 60 + nowCal.get(java.util.Calendar.MINUTE)
                            val parts = cleanTime.split(":")
                            val chosenMinutes = parts[0].toInt() * 60 + parts[1].toInt()
                            chosenMinutes <= nowMinutes
                        } else {
                            false
                        }
                        when {
                            client == null -> error = "Selecione um cliente."
                            cleanDate.isBlank() || selectedUtcMillis == null -> error = "Informe uma data válida para a visita."
                            cleanTime.isBlank() -> error = "Escolha um horário para a visita técnica."
                            !timeRegex.matches(cleanTime) -> error = "Informe um horário válido (HH:mm)."
                            isPastDate -> error = "Não é possível agendar uma visita em data anterior a hoje."
                            isPastTimeToday -> {
                                time = ""
                                error = "Esse horário já passou hoje. Escolha um horário futuro ou outra data."
                            }
                            else -> onConfirm(
                                TechVisit(
                                    id = existing?.id.orEmpty(),
                                    clientId = client.id,
                                    clientName = client.displayName().take(120),
                                    clientPhone = BrazilUtils.formatPhone(client.phone).ifBlank { client.phone },
                                    clientAddress = client.formattedAddress(),
                                    scheduledDate = cleanDate,
                                    scheduledTime = cleanTime,
                                    visitFee = BrazilUtils.parseCurrency(feeInput),
                                    notes = notes.trim().ifBlank { null },
                                    findings = existing?.findings,
                                    actionsTaken = existing?.actionsTaken,
                                    status = status.name,
                                )
                            )
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("save_tech_visit_button"),
                ) {
                    if (isBusy) {
                        CircularProgressIndicator(modifier = Modifier.size(22.dp), color = Color.White, strokeWidth = 2.dp)
                    } else {
                        Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Salvar Visita Técnica", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }

    if (showClientPicker) {
        SearchableClientPickerDialog(
            clients = clients,
            selectedClientId = selectedClient?.id,
            onDismiss = { showClientPicker = false },
            onSelect = { client ->
                selectedClient = client
                showClientPicker = false
                error = null
            },
        )
    }

    if (showDatePicker) {
        val todayUtcMillis = remember {
            BrazilUtils.parseDateBrToUtcMillis(BrazilUtils.currentDateBr()) ?: 0L
        }
        val todayYear = remember { java.util.Calendar.getInstance().get(java.util.Calendar.YEAR) }
        val initialMillis = remember(date) {
            val parsed = BrazilUtils.parseDateBrToUtcMillis(date)
            if (parsed != null && (existing != null || parsed >= todayUtcMillis)) parsed else todayUtcMillis
        }
        val futureOnlyDates = remember(existing, todayUtcMillis, todayYear) {
            object : SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long): Boolean {
                    return existing != null || utcTimeMillis >= todayUtcMillis
                }

                override fun isSelectableYear(year: Int): Boolean {
                    return existing != null || year >= todayYear
                }
            }
        }
        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = initialMillis,
            selectableDates = futureOnlyDates,
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { millis ->
                            val pickedDate = BrazilUtils.formatDatePickerMillisToBr(millis)
                            date = pickedDate
                            val enforceFuture = existing == null || status == TechVisitStatus.SCHEDULED
                            if (enforceFuture && time.isNotBlank() && BrazilUtils.isTimePastToday(pickedDate, time)) {
                                time = ""
                                error = "Escolha um horário futuro para a data selecionada."
                            } else {
                                error = null
                            }
                        }
                        showDatePicker = false
                    },
                ) {
                    Text("Confirmar", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text("Cancelar")
                }
            },
        ) {
            DatePicker(state = datePickerState)
        }
    }

    if (showTimePicker) {
        val initialHour = remember(time) {
            time.split(":").getOrNull(0)?.toIntOrNull()?.coerceIn(0, 23) ?: 9
        }
        val initialMinute = remember(time) {
            time.split(":").getOrNull(1)?.toIntOrNull()?.coerceIn(0, 59) ?: 0
        }
        val timePickerState = rememberTimePickerState(
            initialHour = initialHour,
            initialMinute = initialMinute,
            is24Hour = true,
        )
        AlertDialog(
            onDismissRequest = { showTimePicker = false },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("Escolher horário", fontWeight = FontWeight.Bold) },
            text = {
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center,
                ) {
                    TimePicker(state = timePickerState)
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val candidate = String.format("%02d:%02d", timePickerState.hour, timePickerState.minute)
                        val enforceFuture = existing == null || status == TechVisitStatus.SCHEDULED
                        if (enforceFuture && date == BrazilUtils.currentDateBr()) {
                            val nowCal = java.util.Calendar.getInstance()
                            val nowMinutes = nowCal.get(java.util.Calendar.HOUR_OF_DAY) * 60 + nowCal.get(java.util.Calendar.MINUTE)
                            val chosenMinutes = timePickerState.hour * 60 + timePickerState.minute
                            if (chosenMinutes <= nowMinutes) {
                                time = ""
                                error = "Esse horário já passou hoje. Escolha um horário futuro ou outra data."
                                showTimePicker = false
                                return@TextButton
                            }
                        }
                        time = candidate
                        error = null
                        showTimePicker = false
                    },
                ) {
                    Text("Confirmar", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showTimePicker = false }) {
                    Text("Cancelar")
                }
            },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TechVisitDetailFullScreen(
    visit: TechVisit,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSaveReport: (TechVisit) -> Unit,
    onWhatsApp: (TechVisit) -> Unit,
    onConvertToQuote: (TechVisit) -> Unit,
) {
    var findings by remember(visit.id, visit.findings) { mutableStateOf(visit.findings.orEmpty()) }
    var actionsTaken by remember(visit.id, visit.actionsTaken) { mutableStateOf(visit.actionsTaken.orEmpty()) }
    var status by remember(visit.id, visit.status) { mutableStateOf(visit.statusEnum) }

    fun currentSnapshot(): TechVisit = visit.copy(
        findings = findings.trim().ifBlank { null },
        actionsTaken = actionsTaken.trim().ifBlank { null },
        status = status.name,
    )

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = MaterialTheme.colorScheme.background,
            topBar = {
                TopAppBar(
                    title = {
                        Text(
                            text = "Relatório da Visita Técnica",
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
        ) { padding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .consumeWindowInsets(padding)
                    .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime))
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    shadowElevation = 1.dp,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = visit.clientName,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = buildString {
                                append(visit.scheduledDate)
                                if (visit.scheduledTime.isNotBlank()) append(" • ${visit.scheduledTime}")
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold,
                        )
                        if (visit.clientAddress.isNotBlank()) {
                            Text(
                                text = visit.clientAddress,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (visit.visitFee > 0) {
                            Text(
                                text = "Taxa de visita: ${BrazilUtils.formatCurrency(visit.visitFee)}",
                                style = MaterialTheme.typography.titleSmall,
                                color = EmeraldSecondary,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        visit.notes?.takeIf { it.isNotBlank() }?.let { obs ->
                            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                            Text(
                                text = "Observações iniciais: $obs",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }

                Text("Status da visita", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    TechVisitStatus.entries.forEach { st ->
                        FilterChip(
                            selected = status == st,
                            onClick = { status = st },
                            label = { Text(st.label) },
                        )
                    }
                }

                OutlinedTextField(
                    value = findings,
                    onValueChange = { findings = it },
                    label = { Text("O que foi averiguado") },
                    placeholder = { Text("Descreva o problema encontrado, medições, peças com defeito...") },
                    minLines = 3,
                    maxLines = 6,
                    colors = appTextFieldColors(),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("visit_detail_findings_input"),
                )

                OutlinedTextField(
                    value = actionsTaken,
                    onValueChange = { actionsTaken = it },
                    label = { Text("O que foi feito na visita técnica") },
                    placeholder = { Text("Descreva os testes, ajustes ou serviços realizados durante a visita...") },
                    minLines = 3,
                    maxLines = 6,
                    colors = appTextFieldColors(),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("visit_detail_actions_input"),
                )

                Button(
                    enabled = !isBusy,
                    onClick = { onSaveReport(currentSnapshot()) },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = EmeraldSecondary,
                        contentColor = Color.White,
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("visit_detail_save_button"),
                ) {
                    if (isBusy) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), color = Color.White, strokeWidth = 2.dp)
                    } else {
                        Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Salvar informações da visita", fontWeight = FontWeight.Bold)
                    }
                }

                HorizontalDivider()

                if (visit.statusEnum != TechVisitStatus.CONVERTED && visit.statusEnum != TechVisitStatus.CANCELLED) {
                    Button(
                        onClick = { onConvertToQuote(currentSnapshot()) },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = NavyPrimary,
                            contentColor = Color.White,
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("visit_detail_convert_quote_button"),
                    ) {
                        Icon(Icons.Rounded.Description, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Gerar Orçamento", fontWeight = FontWeight.Bold)
                    }
                }

                OutlinedButton(
                    onClick = { onWhatsApp(currentSnapshot()) },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("visit_detail_whatsapp_button"),
                ) {
                    Icon(
                        Icons.AutoMirrored.Rounded.Chat,
                        contentDescription = null,
                        tint = WhatsAppGreen,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("Enviar WhatsApp", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
