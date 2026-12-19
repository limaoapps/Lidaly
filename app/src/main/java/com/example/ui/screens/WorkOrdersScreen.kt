package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.rounded.AddAPhoto
import androidx.compose.material.icons.rounded.Assignment
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Draw
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.PaymentStatus
import com.example.data.UserProfile
import com.example.data.WorkOrder
import com.example.data.WorkOrderStatus
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.InfiniteScrollEffect
import com.example.ui.components.PaginationFooter
import com.example.ui.components.PaymentStatusBadge
import com.example.ui.components.PhotoPreviewDialog
import com.example.ui.components.SearchFilterBar
import com.example.ui.components.SignaturePadDialog
import com.example.ui.components.WorkOrderStatusBadge
import com.example.ui.components.appTextFieldColors
import com.example.ui.theme.EmeraldSecondary
import com.example.ui.theme.NavyPrimary
import com.example.ui.theme.WhatsAppGreen
import com.example.util.BrazilUtils
import com.example.util.FileStorageHelper
import com.example.util.PdfGenerator
import com.example.util.WhatsAppHelper
import kotlinx.coroutines.launch
import java.io.File

@Composable
fun WorkOrdersScreen(
    workOrders: List<WorkOrder>,
    onOpenDetail: (WorkOrder) -> Unit,
    onTogglePayment: (WorkOrder) -> Unit,
) {
    var selectedFilter by remember { mutableStateOf<WorkOrderStatus?>(null) }
    var searchQuery by remember { mutableStateOf("") }
    var visibleCount by remember { mutableIntStateOf(10) }
    val listState = rememberLazyListState()

    LaunchedEffect(searchQuery, selectedFilter) {
        visibleCount = 10
    }

    val filtered = remember(workOrders, selectedFilter, searchQuery) {
        val q = searchQuery.trim()
        workOrders.filter { os ->
            val matchesStatus = selectedFilter == null || os.statusEnum == selectedFilter
            val matchesQuery = q.isEmpty() ||
                os.osNumber.contains(q, ignoreCase = true) ||
                os.clientName.contains(q, ignoreCase = true) ||
                os.serviceType.contains(q, ignoreCase = true) ||
                os.clientAddress.contains(q, ignoreCase = true) ||
                os.scheduledDate.contains(q, ignoreCase = true) ||
                os.statusEnum.label.contains(q, ignoreCase = true) ||
                os.paymentEnum.label.contains(q, ignoreCase = true)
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

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            SearchFilterBar(
                query = searchQuery,
                onQueryChange = { searchQuery = it },
                placeholder = "Buscar por OS, cliente, serviço ou status...",
                testTag = "os_search_input",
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
                    label = { Text("Todas (${workOrders.size})") },
                )
                WorkOrderStatus.entries.forEach { st ->
                    val count = workOrders.count { it.statusEnum == st }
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
                    icon = Icons.Rounded.Assignment,
                    title = if (searchQuery.isNotBlank()) "Nenhum resultado encontrado" else "Nenhuma Ordem de Serviço",
                    message = if (searchQuery.isNotBlank()) {
                        "Nenhuma OS corresponde a \"$searchQuery\"."
                    } else {
                        "Quando um orçamento for aprovado na aba Orçamentos, a OS (ex: OS #0001) será gerada automaticamente aqui."
                    },
                    actionLabel = if (searchQuery.isNotBlank()) "Limpar busca" else null,
                    onAction = if (searchQuery.isNotBlank()) ({ searchQuery = "" }) else null,
                )
            }
        } else {
            items(paginated, key = { it.id }) { os ->
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    shadowElevation = 1.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpenDetail(os) }
                        .testTag("os_item_card"),
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = os.osNumber,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.ExtraBold,
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                WorkOrderStatusBadge(os.statusEnum)
                                PaymentStatusBadge(os.paymentEnum)
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = os.clientName,
                            style = MaterialTheme.typography.titleSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = os.serviceType,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(6.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Rounded.LocationOn,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(15.dp),
                            )
                            Spacer(Modifier.width(4.dp))
                            val schedLabel = buildString {
                                append(os.scheduledDate)
                                os.scheduledTime?.takeIf { it.isNotBlank() }?.let { append(" às $it") }
                            }
                            Text(
                                text = "${os.clientAddress} • Agendada: $schedLabel",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Spacer(Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = BrazilUtils.formatCurrency(os.closedValue),
                                style = MaterialTheme.typography.titleLarge,
                                color = EmeraldSecondary,
                                fontWeight = FontWeight.ExtraBold,
                            )
                            if (os.paymentEnum == PaymentStatus.RECEIVED) {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.secondaryContainer,
                                    modifier = Modifier.testTag("os_payment_received_badge"),
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    ) {
                                        Icon(
                                            Icons.Rounded.CheckCircle,
                                            contentDescription = "Pagamento recebido",
                                            tint = EmeraldSecondary,
                                            modifier = Modifier.size(16.dp),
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
                            } else if (os.statusEnum != WorkOrderStatus.CANCELLED) {
                                OutlinedButton(
                                    onClick = { onTogglePayment(os) },
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("os_mark_paid_button"),
                                ) {
                                    Icon(Icons.Rounded.Payments, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Marcar pago")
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
}

@Composable
fun WorkOrderDetailScreen(
    profile: UserProfile,
    os: WorkOrder,
    isBusy: Boolean,
    onSave: (
        status: WorkOrderStatus,
        scheduledDate: String,
        completedDate: String?,
        beforePhotos: List<String>,
        afterPhotos: List<String>,
        signaturePath: String?,
        signatureUnavailableReason: String?,
        finalNotes: String?,
        onSuccess: () -> Unit,
    ) -> Unit,
    onTogglePayment: () -> Unit,
    onDelete: () -> Unit,
    onMessage: (String) -> Unit,
    onBack: () -> Unit,
    completionMessage: String = "Seu serviço foi concluído com sucesso. Obrigado pela confiança.",
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var status by remember(os.id, os.status) { mutableStateOf(os.statusEnum) }
    var scheduledDate by remember(os.id, os.scheduledDate) { mutableStateOf(os.scheduledDate) }
    var finalNotes by remember(os.id, os.finalNotes) { mutableStateOf(os.finalNotes.orEmpty()) }
    val beforePhotos = remember(os.id) { mutableStateListOf(*os.beforePhotoPaths.toTypedArray()) }
    val afterPhotos = remember(os.id) { mutableStateListOf(*os.afterPhotoPaths.toTypedArray()) }
    var signaturePath by remember(os.id, os.signaturePath) { mutableStateOf(os.signaturePath?.takeIf { it.isNotBlank() }) }
    var signatureUnavailableReason by remember(os.id, os.signatureUnavailableReason) {
        mutableStateOf(os.signatureUnavailableReason.orEmpty())
    }
    var showNoSignatureReason by remember(os.id, os.signatureUnavailableReason) {
        mutableStateOf(!os.signatureUnavailableReason.isNullOrBlank())
    }
    var signatureError by remember { mutableStateOf<String?>(null) }

    var showSignatureDialog by remember { mutableStateOf(false) }
    var previewPhoto by remember { mutableStateOf<Pair<String, Boolean>?>(null) } // path to isBefore
    var showFinalizeDialog by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    val isLocked = os.statusEnum == WorkOrderStatus.COMPLETED || os.statusEnum == WorkOrderStatus.CANCELLED
    val hasValidSignature = !signaturePath.isNullOrBlank()
    val hasValidReason = showNoSignatureReason && signatureUnavailableReason.trim().length >= 5
    val canComplete = hasValidSignature || hasValidReason

    val beforePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null && beforePhotos.size < 6) {
            scope.launch {
                FileStorageHelper.copyImageToPrivateStorage(context, uri, "os_photos")
                    .onSuccess { path -> beforePhotos.add(path) }
                    .onFailure { onMessage("Erro ao anexar foto.") }
            }
        }
    }

    val afterPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null && afterPhotos.size < 6) {
            scope.launch {
                FileStorageHelper.copyImageToPrivateStorage(context, uri, "os_photos")
                    .onSuccess { path -> afterPhotos.add(path) }
                    .onFailure { onMessage("Erro ao anexar foto.") }
            }
        }
    }

    fun currentSnapshot(
        targetStatus: WorkOrderStatus = status,
        completedAt: String? = os.completedDate,
    ): WorkOrder = os.copy(
        status = targetStatus.name,
        scheduledDate = scheduledDate,
        completedDate = completedAt,
        beforePhotoPaths = beforePhotos.toList(),
        afterPhotoPaths = afterPhotos.toList(),
        signaturePath = signaturePath,
        signatureUnavailableReason = if (hasValidSignature) null else signatureUnavailableReason.trim().ifBlank { null },
        finalNotes = finalNotes.ifBlank { null },
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Header Bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Voltar")
                }
                Column {
                    Text(
                        text = os.osNumber,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.ExtraBold,
                    )
                    Text(
                        text = os.clientName,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            if (!isLocked) {
                IconButton(onClick = { showDeleteConfirm = true }) {
                    Icon(Icons.Rounded.Delete, contentDescription = "Excluir OS", tint = MaterialTheme.colorScheme.error)
                }
            }
        }

        // Summary Card
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = NavyPrimary,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(18.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    WorkOrderStatusBadge(os.statusEnum)
                    PaymentStatusBadge(os.paymentEnum)
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    text = os.serviceType,
                    style = MaterialTheme.typography.titleLarge,
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                )
                if (os.description.isNotBlank()) {
                    Text(
                        text = os.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFCBD5E1),
                    )
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    text = os.clientAddress,
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFFD7E5F8),
                )
                os.completedDate?.takeIf { it.isNotBlank() }?.let { doneAt ->
                    Text(
                        text = "Concluída em: $doneAt",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color(0xFFA7F3D0),
                    )
                }
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = BrazilUtils.formatCurrency(os.closedValue),
                        style = MaterialTheme.typography.headlineMedium,
                        color = Color.White,
                        fontWeight = FontWeight.ExtraBold,
                    )
                    if (os.paymentEnum == PaymentStatus.RECEIVED) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = EmeraldSecondary,
                            modifier = Modifier.testTag("os_detail_received_badge"),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            ) {
                                Icon(
                                    Icons.Rounded.CheckCircle,
                                    contentDescription = "Pagamento recebido",
                                    tint = Color.White,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = if (!os.paymentDate.isNullOrBlank()) "Recebido (${os.paymentDate})" else "Recebido",
                                    color = Color.White,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    } else if (os.statusEnum != WorkOrderStatus.CANCELLED) {
                        Button(
                            onClick = onTogglePayment,
                            colors = ButtonDefaults.buttonColors(containerColor = EmeraldSecondary),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("os_detail_mark_paid_button"),
                        ) {
                            Text("Confirmar pagamento")
                        }
                    }
                }
            }
        }

        if (isLocked) {
            // Read-only info banner & metadata
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = 1.dp,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = if (os.statusEnum == WorkOrderStatus.COMPLETED) "OS finalizada — somente visualização" else "OS cancelada — somente visualização",
                        style = MaterialTheme.typography.titleSmall,
                        color = NavyPrimary,
                        fontWeight = FontWeight.Bold,
                    )
                    val schedDisplay = buildString {
                        append(os.scheduledDate.ifBlank { "Não informada" })
                        os.scheduledTime?.takeIf { it.isNotBlank() }?.let { append(" às $it") }
                    }
                    Text(
                        text = "Data agendada: $schedDisplay",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    os.completedDate?.takeIf { it.isNotBlank() }?.let { doneAt ->
                        Text(
                            text = "Data de finalização: $doneAt",
                            style = MaterialTheme.typography.bodyMedium,
                            color = EmeraldSecondary,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    os.paymentDate?.takeIf { it.isNotBlank() && os.paymentEnum == PaymentStatus.RECEIVED }?.let { paidAt ->
                        Text(
                            text = "Pagamento recebido em: $paidAt",
                            style = MaterialTheme.typography.bodyMedium,
                            color = EmeraldSecondary,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }
        } else {
            // Status Selector
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Status da execução", style = MaterialTheme.typography.titleMedium)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    WorkOrderStatus.entries.forEach { st ->
                        FilterChip(
                            selected = status == st,
                            onClick = {
                                if (st == WorkOrderStatus.COMPLETED && !canComplete) {
                                    val msg = "Para concluir a OS, colete a assinatura do cliente ou clique em \"Não foi possível assinar\" e informe o motivo."
                                    signatureError = msg
                                    onMessage(msg)
                                } else {
                                    signatureError = null
                                    status = st
                                }
                            },
                            label = { Text(st.label) },
                        )
                    }
                }
            }

            OutlinedTextField(
                value = scheduledDate,
                onValueChange = { scheduledDate = it },
                label = { Text("Data agendada (dd/MM/aaaa)") },
                singleLine = true,
                colors = appTextFieldColors(),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth(),
            )
        }

        // Photos Before (view-only once locked)
        if (!isLocked || beforePhotos.isNotEmpty()) {
            PhotoGallerySection(
                title = "Fotos antes (${beforePhotos.size}/6)",
                photos = beforePhotos,
                canAdd = !isLocked && beforePhotos.size < 6,
                onAdd = {
                    beforePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                },
                onPhotoClick = { path -> previewPhoto = path to true },
            )
        }

        // Photos After (view-only once locked)
        if (!isLocked || afterPhotos.isNotEmpty()) {
            PhotoGallerySection(
                title = "Fotos depois (${afterPhotos.size}/6)",
                photos = afterPhotos,
                canAdd = !isLocked && afterPhotos.size < 6,
                onAdd = {
                    afterPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                },
                onPhotoClick = { path -> previewPhoto = path to false },
            )
        }

        // Client Signature (mandatory to close unless reason provided; strictly read-only once locked)
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = if (isLocked) "Assinatura do cliente" else "Assinatura do cliente *",
                style = MaterialTheme.typography.titleMedium,
            )
            if (!isLocked) {
                Text(
                    text = "Obrigatória para concluir a OS (fotos são opcionais). Caso o cliente não possa assinar, informe o motivo ao lado.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Button(
                        onClick = { showSignatureDialog = true },
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = NavyPrimary),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("open_signature_button"),
                    ) {
                        Icon(Icons.Rounded.Draw, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (!hasValidSignature) "Coletar assinatura" else "Refazer assinatura",
                            maxLines = 1,
                        )
                    }
                    OutlinedButton(
                        onClick = {
                            signaturePath = null
                            showNoSignatureReason = true
                            signatureError = null
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("no_signature_reason_button"),
                    ) {
                        Text("Não foi possível assinar", maxLines = 1)
                    }
                }
            }

            if (isLocked) {
                if (hasValidSignature) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = Color.White,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(120.dp)
                            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp)),
                    ) {
                        val sigFile = signaturePath?.let { File(it) }
                        if (sigFile != null && sigFile.exists()) {
                            AsyncImage(
                                model = sigFile,
                                contentDescription = "Assinatura do cliente",
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(10.dp),
                            )
                        }
                    }
                } else {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = os.signatureUnavailableReason?.takeIf { it.isNotBlank() }?.let {
                                "Sem assinatura — Motivo: $it"
                            } ?: "Sem assinatura registrada.",
                            style = MaterialTheme.typography.bodySmall,
                            color = NavyPrimary,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(12.dp),
                        )
                    }
                }
            } else if (showNoSignatureReason && !hasValidSignature) {
                OutlinedTextField(
                    value = signatureUnavailableReason,
                    onValueChange = {
                        signatureUnavailableReason = it
                        signatureError = null
                    },
                    label = { Text("Motivo / descrição *") },
                    placeholder = { Text("Explique por que o cliente não assinou (mín. 5 caracteres)") },
                    supportingText = {
                        Text("Explique por que o cliente não assinou (mín. 5 caracteres).")
                    },
                    minLines = 2,
                    maxLines = 4,
                    colors = appTextFieldColors(),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("no_signature_reason_input"),
                )
            } else {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = Color.White,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(120.dp)
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp))
                        .let { mod -> if (!isLocked) mod.clickable { showSignatureDialog = true } else mod },
                ) {
                    val sigFile = signaturePath?.let { File(it) }
                    if (sigFile != null && sigFile.exists()) {
                        AsyncImage(
                            model = sigFile,
                            contentDescription = "Assinatura do cliente",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(10.dp),
                        )
                    } else {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = "Toque aqui para coletar a assinatura digital",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFF64748B),
                            )
                        }
                    }
                }
            }

            signatureError?.let { errMsg ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.errorContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = errMsg,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(12.dp),
                    )
                }
            }
        }

        // Final Notes & Save CTA (only while open)
        if (isLocked) {
            if (!os.finalNotes.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    shadowElevation = 1.dp,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = "Observações finais",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = NavyPrimary,
                        )
                        Text(
                            text = os.finalNotes,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }
            }
        } else {
            // Final Notes (editable only while open)
            OutlinedTextField(
                value = finalNotes,
                onValueChange = { finalNotes = it },
                label = { Text("Observações finais da execução") },
                minLines = 3,
                maxLines = 5,
                colors = appTextFieldColors(),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth(),
            )

            // Save progress button (hidden once locked)
            OutlinedButton(
                onClick = {
                    if (status == WorkOrderStatus.COMPLETED && !canComplete) {
                        val msg = "Para concluir a OS, colete a assinatura do cliente ou clique em \"Não foi possível assinar\" e descreva o motivo (mín. 5 caracteres)."
                        signatureError = msg
                        onMessage(msg)
                        return@OutlinedButton
                    }
                    signatureError = null
                    val doneDate = if (status == WorkOrderStatus.COMPLETED) {
                        os.completedDate ?: BrazilUtils.currentDateBr()
                    } else os.completedDate
                    val reasonToSave = if (hasValidSignature) null else signatureUnavailableReason.trim().ifBlank { null }
                    onSave(
                        status,
                        scheduledDate,
                        doneDate,
                        beforePhotos.toList(),
                        afterPhotos.toList(),
                        signaturePath,
                        reasonToSave,
                        finalNotes.ifBlank { null },
                    ) {}
                },
                enabled = !isBusy,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("save_os_progress_button"),
            ) {
                Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Salvar alterações da OS")
            }

            // Finalize Service CTA (if not completed yet)
            Button(
                onClick = {
                    if (!canComplete) {
                        val msg = if (showNoSignatureReason) {
                            "Descreva o motivo de não ter sido possível assinar (mín. 5 caracteres)."
                        } else {
                            "Colete a assinatura do cliente ou clique em \"Não foi possível assinar\" para informar o motivo."
                        }
                        signatureError = msg
                        onMessage(msg)
                        return@Button
                    }
                    signatureError = null
                    val doneAt = BrazilUtils.currentDateBr()
                    val reasonToSave = if (hasValidSignature) null else signatureUnavailableReason.trim().ifBlank { null }
                    onSave(
                        WorkOrderStatus.COMPLETED,
                        scheduledDate,
                        doneAt,
                        beforePhotos.toList(),
                        afterPhotos.toList(),
                        signaturePath,
                        reasonToSave,
                        finalNotes.ifBlank { null },
                    ) {
                        status = WorkOrderStatus.COMPLETED
                        showFinalizeDialog = true
                    }
                },
                enabled = !isBusy,
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = EmeraldSecondary),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .testTag("finalize_os_button"),
            ) {
                if (isBusy) {
                    CircularProgressIndicator(modifier = Modifier.size(22.dp), color = Color.White, strokeWidth = 2.dp)
                } else {
                    Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(22.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Concluir serviço e gerar recibo", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }
            }
        }

        // Receipt PDF & WhatsApp actions
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            OutlinedButton(
                onClick = {
                    val snap = currentSnapshot()
                    scope.launch {
                        PdfGenerator.generateWorkOrderReceiptPdf(context, profile, snap)
                            .onSuccess { file ->
                                PdfGenerator.sharePdf(context, file, "Recibo ${snap.osNumber}")
                            }
                            .onFailure { onMessage("Erro ao gerar recibo PDF.") }
                    }
                },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(50.dp)
                    .testTag("os_receipt_pdf_button"),
            ) {
                Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Recibo PDF")
            }
            Button(
                onClick = {
                    val snap = currentSnapshot()
                    val msg = WhatsAppHelper.buildCompletionMessage(profile, snap, completionMessage)
                    WhatsAppHelper.sendMessage(context, snap.clientPhone, msg)
                },
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = WhatsAppGreen),
                modifier = Modifier
                    .weight(1f)
                    .height(50.dp)
                    .testTag("os_whatsapp_button"),
            ) {
                Icon(Icons.AutoMirrored.Rounded.Chat, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("WhatsApp")
            }
        }

        Spacer(Modifier.height(24.dp))
    }

    if (showSignatureDialog) {
        SignaturePadDialog(
            clientName = os.clientName,
            onDismiss = { showSignatureDialog = false },
            onSave = { strokes, w, h ->
                scope.launch {
                    FileStorageHelper.saveSignaturePng(context, strokes, w, h, os.id)
                        .onSuccess { path ->
                            signaturePath = path
                            signatureUnavailableReason = ""
                            showNoSignatureReason = false
                            signatureError = null
                            showSignatureDialog = false
                            onMessage("Assinatura salva! Agora você pode salvar ou concluir a OS.")
                        }
                        .onFailure {
                            onMessage(it.localizedMessage ?: "Erro ao salvar assinatura.")
                        }
                }
            },
        )
    }

    previewPhoto?.let { (path, isBefore) ->
        PhotoPreviewDialog(
            path = path,
            onDismiss = { previewPhoto = null },
            onDelete = if (!isLocked) {
                { if (isBefore) beforePhotos.remove(path) else afterPhotos.remove(path) }
            } else null,
        )
    }

    if (showFinalizeDialog) {
        val doneSnap = currentSnapshot(WorkOrderStatus.COMPLETED, BrazilUtils.currentDateBr())
        AlertDialog(
            onDismissRequest = { showFinalizeDialog = false },
            containerColor = MaterialTheme.colorScheme.surface,
            icon = { Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = EmeraldSecondary, modifier = Modifier.size(36.dp)) },
            title = { Text("${os.osNumber} concluída!") },
            text = {
                Text("Deseja enviar a mensagem de conclusão pelo WhatsApp ou compartilhar o recibo em PDF agora?\n\n\"$completionMessage\"")
            },
            confirmButton = {
                Button(
                    onClick = {
                        showFinalizeDialog = false
                        val msg = WhatsAppHelper.buildCompletionMessage(profile, doneSnap, completionMessage)
                        WhatsAppHelper.sendMessage(context, doneSnap.clientPhone, msg)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = WhatsAppGreen),
                ) {
                    Text("Enviar WhatsApp")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showFinalizeDialog = false
                        scope.launch {
                            PdfGenerator.generateWorkOrderReceiptPdf(context, profile, doneSnap)
                                .onSuccess { file ->
                                    PdfGenerator.sharePdf(context, file, "Recibo ${doneSnap.osNumber}")
                                }
                        }
                    },
                ) {
                    Text("Gerar Recibo PDF")
                }
            },
        )
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("Excluir ${os.osNumber}?") },
            text = { Text("Esta ação remove a Ordem de Serviço permanentemente.") },
            confirmButton = {
                TextButton(onClick = {
                    showDeleteConfirm = false
                    onDelete()
                }) { Text("Excluir", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) { Text("Cancelar") }
            },
        )
    }
}

@Composable
private fun PhotoGallerySection(
    title: String,
    photos: List<String>,
    canAdd: Boolean,
    onAdd: () -> Unit,
    onPhotoClick: (String) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(title, style = MaterialTheme.typography.titleMedium)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            if (canAdd) {
                item {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier
                            .size(92.dp)
                            .clickable(onClick = onAdd),
                    ) {
                        Column(
                            modifier = Modifier.fillMaxSize(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                        ) {
                            Icon(Icons.Rounded.AddAPhoto, contentDescription = "Adicionar foto", tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.height(4.dp))
                            Text("Adicionar", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }
            items(photos) { path ->
                Box(
                    modifier = Modifier
                        .size(92.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .clickable { onPhotoClick(path) },
                ) {
                    AsyncImage(
                        model = File(path),
                        contentDescription = "Foto da execução",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
        }
    }
}
