package com.example.ui.screens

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
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import com.example.data.Client
import com.example.data.TechVisit
import com.example.data.TechVisitStatus
import com.example.data.UserProfile
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.InfiniteScrollEffect
import com.example.ui.components.PaginationFooter
import com.example.ui.components.SearchFilterBar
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
                        onEdit = {
                            editingVisit = visit
                            showForm = true
                        },
                        onDelete = { deleteCandidate = visit },
                        onWhatsApp = {
                            val sender = profile.businessName.ifBlank { profile.ownerName.ifBlank { "Autônomo Pro" } }
                            val msg = buildString {
                                appendLine("Olá, ${visit.clientName}! Tudo bem?")
                                appendLine()
                                appendLine("Confirmando nossa *visita técnica* de *$sender*:")
                                appendLine("📅 *Data:* ${visit.scheduledDate}")
                                if (visit.scheduledTime.isNotBlank()) appendLine("⏰ *Horário:* ${visit.scheduledTime}")
                                if (visit.clientAddress.isNotBlank()) appendLine("📍 *Local:* ${visit.clientAddress}")
                                if (visit.visitFee > 0) appendLine("💰 *Taxa de visita:* ${BrazilUtils.formatCurrency(visit.visitFee)}")
                                visit.notes?.takeIf { it.isNotBlank() }?.let { appendLine("📝 *Obs:* $it") }
                                appendLine()
                                appendLine("Qualquer dúvida ou ajuste de horário, é só me chamar!")
                            }
                            WhatsAppHelper.sendMessage(context, visit.clientPhone, msg)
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

    deleteCandidate?.let { visit ->
        AlertDialog(
            onDismissRequest = { deleteCandidate = null },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("Excluir visita técnica?") },
            text = { Text("Remover visita de ${visit.clientName} em ${visit.scheduledDate}?") },
            confirmButton = {
                TextButton(onClick = {
                    onDeleteVisit(visit)
                    deleteCandidate = null
                }) { Text("Excluir", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { deleteCandidate = null }) { Text("Cancelar") }
            },
        )
    }
}

@Composable
private fun TechVisitCard(
    visit: TechVisit,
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
                        tint = NavyPrimary,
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

            visit.notes?.takeIf { it.isNotBlank() }?.let { notes ->
                Spacer(Modifier.height(6.dp))
                Text(
                    text = notes,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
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
                        colors = ButtonDefaults.buttonColors(containerColor = NavyPrimary),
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
    var clientExpanded by remember { mutableStateOf(false) }
    var date by remember(existing) { mutableStateOf(existing?.scheduledDate ?: BrazilUtils.currentDateBr()) }
    var time by remember(existing) { mutableStateOf(existing?.scheduledTime ?: "09:00") }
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
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                ExposedDropdownMenuBox(
                    expanded = clientExpanded,
                    onExpandedChange = { clientExpanded = !clientExpanded },
                ) {
                    OutlinedTextField(
                        value = selectedClient?.fullName.orEmpty(),
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Cliente *") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = clientExpanded) },
                        colors = appTextFieldColors(),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable),
                    )
                    ExposedDropdownMenu(
                        expanded = clientExpanded,
                        onDismissRequest = { clientExpanded = false },
                        containerColor = MaterialTheme.colorScheme.surface,
                    ) {
                        clients.forEach { client ->
                            DropdownMenuItem(
                                text = {
                                    Column {
                                        Text(client.fullName, style = MaterialTheme.typography.titleSmall)
                                        Text(
                                            client.formattedAddress(),
                                            style = MaterialTheme.typography.bodySmall,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                },
                                onClick = {
                                    selectedClient = client
                                    clientExpanded = false
                                    error = null
                                },
                            )
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = date,
                        onValueChange = { date = it; error = null },
                        label = { Text("Data *") },
                        placeholder = { Text("dd/MM/aaaa") },
                        singleLine = true,
                        colors = appTextFieldColors(),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1.2f),
                    )
                    OutlinedTextField(
                        value = time,
                        onValueChange = { time = it },
                        label = { Text("Horário") },
                        placeholder = { Text("09:00") },
                        singleLine = true,
                        colors = appTextFieldColors(),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(0.8f),
                    )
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
                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldSecondary),
                    shape = RoundedCornerShape(16.dp),
                    onClick = {
                        val client = selectedClient
                        when {
                            client == null -> error = "Selecione um cliente."
                            date.isBlank() -> error = "Informe a data da visita."
                            else -> onConfirm(
                                TechVisit(
                                    id = existing?.id.orEmpty(),
                                    clientId = client.id,
                                    clientName = client.fullName,
                                    clientPhone = client.phone,
                                    clientAddress = client.formattedAddress(),
                                    scheduledDate = date.trim(),
                                    scheduledTime = time.trim(),
                                    visitFee = BrazilUtils.parseCurrency(feeInput),
                                    notes = notes.trim().ifBlank { null },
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
}
