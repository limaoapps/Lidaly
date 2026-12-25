package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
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
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddAPhoto
import androidx.compose.material.icons.rounded.Assignment
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Draw
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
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
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.example.AppLockGuard
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.AdvanceReceiptStatus
import com.example.data.PaymentStatus
import com.example.data.UserProfile
import com.example.data.WorkOrder
import com.example.data.WorkOrderServiceMode
import com.example.data.WorkOrderStatus
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.InfiniteScrollEffect
import com.example.ui.components.PaginationFooter
import com.example.ui.components.PaymentStatusBadge
import com.example.ui.components.PhotoDetailsFormDialog
import com.example.ui.components.PhotoPreviewDialog
import com.example.ui.components.PhotoSourceChoiceDialog
import com.example.ui.components.ProtectedDeleteDialog
import com.example.ui.components.RegisterPaymentDialog
import com.example.ui.components.SearchFilterBar
import com.example.ui.components.SignaturePadDialog
import com.example.ui.components.SwipeDeleteHint
import com.example.ui.components.SwipeToDeleteCardContainer
import com.example.ui.components.WorkOrderStatusBadge
import com.example.ui.components.appTextFieldColors
import com.example.ui.theme.EmeraldSecondary
import com.example.ui.theme.NavyPrimary
import com.example.ui.theme.StatusRed
import com.example.ui.theme.StatusRedBg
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
    deletePassword: String,
    onOpenDetail: (WorkOrder) -> Unit,
    onDeleteWorkOrder: (WorkOrder) -> Unit,
) {
    var selectedFilter by remember { mutableStateOf<WorkOrderStatus?>(null) }
    var searchQuery by remember { mutableStateOf("") }
    var visibleCount by remember { mutableIntStateOf(10) }
    var deleteCandidate by remember { mutableStateOf<WorkOrder?>(null) }
    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    val listState = rememberLazyListState()

    LaunchedEffect(Unit) {
        while (true) {
            kotlinx.coroutines.delay(15_000L)
            nowMillis = System.currentTimeMillis()
        }
    }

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

        if (filtered.isNotEmpty()) {
            item { SwipeDeleteHint() }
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
                SwipeToDeleteCardContainer(
                    onSwipeToDelete = { deleteCandidate = os },
                    testTag = "os_swipe_${os.id}",
                ) {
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
                            val schedLocationText = if (os.scheduledDate.isBlank()) {
                                "${os.clientAddress} • Aguardando reagendamento"
                            } else {
                                val schedLabel = buildString {
                                    append(os.scheduledDate)
                                    os.scheduledTime?.takeIf { it.isNotBlank() }?.let { append(" às $it") }
                                }
                                "${os.clientAddress} • Agendada: $schedLabel"
                            }
                            Text(
                                text = schedLocationText,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Spacer(Modifier.height(10.dp))
                        val isOverdue = os.statusEnum == WorkOrderStatus.SCHEDULED &&
                            BrazilUtils.isWorkOrderScheduledOverdue(os.scheduledDate, os.scheduledTime, nowMillis)
                        val isAwaitingReschedule = os.statusEnum == WorkOrderStatus.SCHEDULED && os.scheduledDate.isBlank()
                        val isDarkSurface = MaterialTheme.colorScheme.surface.red < 0.25f
                        val overdueFg = if (isDarkSurface) Color(0xFFFCA5A5) else StatusRed
                        val overdueBg = if (isDarkSurface) Color(0xFF450A0A) else StatusRedBg
                        val timeDisplay = os.scheduledTime?.takeIf { it.isNotBlank() }
                            ?: os.scheduledDate.takeIf { it.isNotBlank() }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Bottom,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = BrazilUtils.formatCurrency(os.closedValue),
                                    style = MaterialTheme.typography.titleLarge,
                                    color = EmeraldSecondary,
                                    fontWeight = FontWeight.ExtraBold,
                                )
                                if (os.paymentEnum == PaymentStatus.PARTIAL) {
                                    Text(
                                        text = "Pago: ${BrazilUtils.formatCurrency(os.effectivePaidAmount)} • Falta: ${BrazilUtils.formatCurrency(os.remainingAmount)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.error,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                            }

                            Column(
                                horizontalAlignment = Alignment.End,
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                if (os.advancePaymentAmount > 0.0 && os.paymentEnum != PaymentStatus.RECEIVED) {
                                    when (os.advanceReceiptEnum) {
                                        AdvanceReceiptStatus.REJECTED -> {
                                            Surface(
                                                shape = RoundedCornerShape(10.dp),
                                                color = overdueBg,
                                                modifier = Modifier.testTag("os_advance_rejected_badge_${os.id}"),
                                            ) {
                                                Text(
                                                    text = "Sinal recusado",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = overdueFg,
                                                    fontWeight = FontWeight.Bold,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                                )
                                            }
                                        }
                                        AdvanceReceiptStatus.PENDING_REVIEW, AdvanceReceiptStatus.NONE -> {
                                            val advBg = if (isDarkSurface) Color(0xFF451A03) else Color(0xFFFEF3C7)
                                            val advFg = if (isDarkSurface) Color(0xFFFDE68A) else Color(0xFF92400E)
                                            Surface(
                                                shape = RoundedCornerShape(10.dp),
                                                color = advBg,
                                                modifier = Modifier.testTag("os_advance_review_badge_${os.id}"),
                                            ) {
                                                Text(
                                                    text = if (os.advancePaymentMethod.equals("PIX", ignoreCase = true)) {
                                                        "Conferir sinal"
                                                    } else {
                                                        "Sinal a receber"
                                                    },
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = advFg,
                                                    fontWeight = FontWeight.Bold,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                                )
                                            }
                                        }
                                        AdvanceReceiptStatus.CONFIRMED -> Unit
                                    }
                                }
                                if (os.finalPaymentAmount > 0.0 && os.paymentEnum != PaymentStatus.RECEIVED) {
                                    when (os.finalReceiptEnum) {
                                        AdvanceReceiptStatus.REJECTED -> {
                                            Surface(
                                                shape = RoundedCornerShape(10.dp),
                                                color = overdueBg,
                                                modifier = Modifier.testTag("os_final_rejected_badge_${os.id}"),
                                            ) {
                                                Text(
                                                    text = "Restante recusado",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = overdueFg,
                                                    fontWeight = FontWeight.Bold,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                                )
                                            }
                                        }
                                        AdvanceReceiptStatus.PENDING_REVIEW, AdvanceReceiptStatus.NONE -> {
                                            val advBg = if (isDarkSurface) Color(0xFF451A03) else Color(0xFFFEF3C7)
                                            val advFg = if (isDarkSurface) Color(0xFFFDE68A) else Color(0xFF92400E)
                                            Surface(
                                                shape = RoundedCornerShape(10.dp),
                                                color = advBg,
                                                modifier = Modifier.testTag("os_final_review_badge_${os.id}"),
                                            ) {
                                                Text(
                                                    text = if (os.finalPaymentMethod.equals("PIX", ignoreCase = true)) {
                                                        "Conferir restante"
                                                    } else {
                                                        "Restante a receber"
                                                    },
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = advFg,
                                                    fontWeight = FontWeight.Bold,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                                )
                                            }
                                        }
                                        AdvanceReceiptStatus.CONFIRMED -> Unit
                                    }
                                }
                                if (os.paymentEnum == PaymentStatus.RECEIVED) {
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = MaterialTheme.colorScheme.secondaryContainer,
                                        modifier = Modifier.testTag("os_payment_received_badge"),
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                        ) {
                                            Icon(
                                                Icons.Rounded.CheckCircle,
                                                contentDescription = "Pagamento recebido",
                                                tint = EmeraldSecondary,
                                                modifier = Modifier.size(15.dp),
                                            )
                                            Spacer(Modifier.width(5.dp))
                                            Text(
                                                text = "Recebido",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = EmeraldSecondary,
                                                fontWeight = FontWeight.Bold,
                                            )
                                        }
                                    }
                                }

                                if (isAwaitingReschedule) {
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = MaterialTheme.colorScheme.primaryContainer,
                                        modifier = Modifier.testTag("os_awaiting_reschedule_badge_${os.id}"),
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Schedule,
                                                contentDescription = "Aguardando novo horário",
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(15.dp),
                                            )
                                            Spacer(Modifier.width(4.dp))
                                            Text(
                                                text = "Aguardando horário",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.primary,
                                                fontWeight = FontWeight.Bold,
                                            )
                                        }
                                    }
                                } else if (timeDisplay != null) {
                                    if (isOverdue) {
                                        Surface(
                                            shape = RoundedCornerShape(10.dp),
                                            color = overdueBg,
                                            modifier = Modifier.testTag("os_overdue_time_badge_${os.id}"),
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Schedule,
                                                    contentDescription = "OS atrasada",
                                                    tint = overdueFg,
                                                    modifier = Modifier.size(15.dp),
                                                )
                                                Spacer(Modifier.width(4.dp))
                                                Text(
                                                    text = "Atrasada • $timeDisplay",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = overdueFg,
                                                    fontWeight = FontWeight.ExtraBold,
                                                )
                                            }
                                        }
                                    } else {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.testTag("os_scheduled_time_label_${os.id}"),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Schedule,
                                                contentDescription = "Horário agendado",
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(15.dp),
                                            )
                                            Spacer(Modifier.width(4.dp))
                                            Text(
                                                text = timeDisplay,
                                                style = MaterialTheme.typography.labelLarge,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                fontWeight = FontWeight.Bold,
                                            )
                                        }
                                    }
                                }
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

    deleteCandidate?.let { os ->
        ProtectedDeleteDialog(
            itemTitle = os.osNumber,
            itemDescription = "Deseja excluir a Ordem de Serviço ${os.osNumber} de ${os.clientName}?",
            expectedPassword = deletePassword,
            onConfirmDelete = {
                onDeleteWorkOrder(os)
                deleteCandidate = null
            },
            onDismiss = { deleteCandidate = null },
        )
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
        serviceMode: WorkOrderServiceMode,
        onSuccess: () -> Unit,
    ) -> Unit,
    onAutoSave: (
        status: WorkOrderStatus,
        scheduledDate: String,
        beforePhotos: List<String>,
        afterPhotos: List<String>,
        signaturePath: String?,
        signatureUnavailableReason: String?,
        finalNotes: String?,
        serviceMode: WorkOrderServiceMode,
    ) -> Unit = { _, _, _, _, _, _, _, _ -> },
    onRegisterPayment: (Double) -> Unit,
    onConfirmAdvancePayment: () -> Unit = {},
    onRejectAdvanceReceipt: (notifyWhatsApp: Boolean) -> Unit = {},
    onNotifyAdvanceRejectedWhatsApp: () -> Unit = {},
    onConfirmFinalPayment: () -> Unit = {},
    onRejectFinalReceipt: (notifyWhatsApp: Boolean) -> Unit = {},
    onNotifyFinalRejectedWhatsApp: () -> Unit = {},
    onUpdateReceipt: (path: String?, name: String?, mime: String?) -> Unit = { _, _, _ -> },
    onUpdateMaintenanceDate: (String?) -> Unit = {},
    onRequestClientReschedule: (() -> Unit)? = null,
    onOpenProUpgrade: () -> Unit = {},
    onMessage: (String) -> Unit,
    onBack: () -> Unit,
    completionMessage: String = "Seu serviço foi concluído com sucesso. Obrigado pela confiança.",
    deletePassword: String = com.example.data.AppPreferences.DEFAULT_DELETE_PASSWORD,
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val isLocked = os.statusEnum == WorkOrderStatus.COMPLETED || os.statusEnum == WorkOrderStatus.CANCELLED
    var status by remember(os.id) { mutableStateOf(os.statusEnum) }
    var serviceMode by remember(os.id) { mutableStateOf(os.serviceModeEnum) }
    var scheduledDate by remember(os.id) { mutableStateOf(os.scheduledDate) }
    var finalNotes by remember(os.id) { mutableStateOf(os.finalNotes.orEmpty()) }
    val beforePhotos = remember(os.id) { mutableStateListOf(*os.beforePhotoPaths.toTypedArray()) }
    val afterPhotos = remember(os.id) { mutableStateListOf(*os.afterPhotoPaths.toTypedArray()) }
    var signaturePath by remember(os.id) { mutableStateOf(os.signaturePath?.takeIf { it.isNotBlank() }) }
    var signatureUnavailableReason by remember(os.id) {
        mutableStateOf(os.signatureUnavailableReason.orEmpty())
    }
    var showNoSignatureReason by remember(os.id) {
        mutableStateOf(!os.signatureUnavailableReason.isNullOrBlank())
    }
    var signatureError by remember { mutableStateOf<String?>(null) }

    var showSignatureDialog by remember { mutableStateOf(false) }
    var previewPhoto by remember { mutableStateOf<Triple<String, Boolean, Int>?>(null) } // path, isBefore, pairIndex
    var previewReceiptPath by remember { mutableStateOf<String?>(null) }
    var previewFinalReceiptPath by remember { mutableStateOf<String?>(null) }
    var showFinalizeDialog by remember { mutableStateOf(false) }
    var showPaymentDialog by remember { mutableStateOf(false) }
    var showConfirmAdvanceDialog by remember { mutableStateOf(false) }
    var showRejectAdvanceDialog by remember { mutableStateOf(false) }
    var showConfirmFinalDialog by remember { mutableStateOf(false) }
    var showRejectFinalDialog by remember { mutableStateOf(false) }
    var showRescheduleConfirmDialog by remember { mutableStateOf(false) }
    var showReceiptSourceDialog by remember { mutableStateOf(false) }
    var showSwitchToInstallDialog by remember { mutableStateOf(false) }
    var pendingReceiptDelete by remember { mutableStateOf(false) }
    var pendingPhotoDelete by remember { mutableStateOf<Triple<String, Boolean, Int>?>(null) }
    var savedIndicator by remember(os.id) { mutableStateOf(false) }
    var photoSourceTargetIsBefore by remember { mutableStateOf<Boolean?>(null) }
    var targetPairIndex by rememberSaveable(os.id) { mutableIntStateOf(-1) }
    var pendingCameraFilePath by rememberSaveable(os.id) { mutableStateOf<String?>(null) }
    var pendingCameraIsBefore by rememberSaveable(os.id) { mutableStateOf(true) }
    var pendingCameraPairIndex by rememberSaveable(os.id) { mutableIntStateOf(-1) }
    var pendingFormFilePath by rememberSaveable(os.id) { mutableStateOf<String?>(null) }
    var pendingFormIsBefore by rememberSaveable(os.id) { mutableStateOf(true) }
    var pendingFormPairIndex by rememberSaveable(os.id) { mutableIntStateOf(-1) }
    var pendingFormStamp by rememberSaveable(os.id) { mutableStateOf("") }
    var isSavingPhotoForm by remember { mutableStateOf(false) }
    var nowMillis by remember(os.id) { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(os.id) {
        while (true) {
            kotlinx.coroutines.delay(15_000L)
            nowMillis = System.currentTimeMillis()
        }
    }

    val hasValidSignature = !signaturePath.isNullOrBlank()
    val hasValidReason = showNoSignatureReason && signatureUnavailableReason.trim().length >= 5
    val canComplete = hasValidSignature || hasValidReason

    fun sanitizedPhotosForSave(): Pair<List<String>, List<String>> {
        return if (serviceMode == WorkOrderServiceMode.INSTALLATION) {
            emptyList<String>() to afterPhotos.filter { it.isNotBlank() }.take(6)
        } else {
            val cleanBefore = beforePhotos.toList()
            val cleanAfter = afterPhotos.toList()
            cleanBefore to cleanAfter
        }
    }

    fun triggerAutoSave(
        nextStatus: WorkOrderStatus = status,
        nextMode: WorkOrderServiceMode = serviceMode,
    ) {
        if (isLocked) return
        val safeStatus = if (nextStatus == WorkOrderStatus.COMPLETED) status else nextStatus
        val reasonToSave = if (!signaturePath.isNullOrBlank()) null else signatureUnavailableReason.trim().ifBlank { null }
        val (saveBefore, saveAfter) = if (nextMode == WorkOrderServiceMode.INSTALLATION) {
            emptyList<String>() to afterPhotos.filter { it.isNotBlank() }.take(6)
        } else {
            beforePhotos.toList() to afterPhotos.toList()
        }
        onAutoSave(
            safeStatus,
            scheduledDate,
            saveBefore,
            saveAfter,
            signaturePath,
            reasonToSave,
            finalNotes.ifBlank { null },
            nextMode,
        )
        savedIndicator = true
    }

    fun applyCapturedPhoto(savedPath: String, isBefore: Boolean, pairIndex: Int) {
        if (serviceMode == WorkOrderServiceMode.INSTALLATION) {
            val nonBlank = afterPhotos.filter { it.isNotBlank() }
            if (nonBlank.size < 6) {
                afterPhotos.clear()
                afterPhotos.addAll(nonBlank)
                afterPhotos.add(savedPath)
            }
        } else if (isBefore) {
            if (beforePhotos.size < 6) {
                beforePhotos.add(savedPath)
                while (afterPhotos.size < beforePhotos.size) {
                    afterPhotos.add("")
                }
            }
        } else if (pairIndex >= 0) {
            while (afterPhotos.size <= pairIndex) {
                afterPhotos.add("")
            }
            afterPhotos[pairIndex] = savedPath
        } else if (afterPhotos.size < 6) {
            afterPhotos.add(savedPath)
        }
        triggerAutoSave()
    }

    // Automatically mark a newly opened SCHEDULED OS with a booked date as IN_PROGRESS so it stays listed in "Em aberto"
    // (Skip when scheduledDate is blank, meaning it is awaiting client reschedule on the public link)
    LaunchedEffect(os.id) {
        if (!isLocked && os.statusEnum == WorkOrderStatus.SCHEDULED && os.scheduledDate.isNotBlank()) {
            status = WorkOrderStatus.IN_PROGRESS
            triggerAutoSave(WorkOrderStatus.IN_PROGRESS)
        }
    }

    // Debounced auto-save for notes, date, and no-signature reason
    var didRunInitialDebounce by remember(os.id) { mutableStateOf(false) }
    LaunchedEffect(finalNotes, scheduledDate, signatureUnavailableReason, showNoSignatureReason) {
        if (!didRunInitialDebounce) {
            didRunInitialDebounce = true
            return@LaunchedEffect
        }
        if (isLocked) return@LaunchedEffect
        kotlinx.coroutines.delay(550L)
        triggerAutoSave()
    }

    val receiptDocLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        AppLockGuard.clear()
        if (uri != null) {
            scope.launch {
                FileStorageHelper.copyReceiptToPrivateStorage(context, uri)
                    .onSuccess { stored ->
                        onUpdateReceipt(stored.path, stored.displayName, stored.mimeType)
                    }
                    .onFailure { onMessage(it.localizedMessage ?: "Erro ao anexar comprovante.") }
            }
        }
    }

    val receiptPhotoLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        AppLockGuard.clear()
        if (uri != null) {
            scope.launch {
                FileStorageHelper.copyReceiptToPrivateStorage(context, uri)
                    .onSuccess { stored ->
                        onUpdateReceipt(stored.path, stored.displayName, stored.mimeType)
                    }
                    .onFailure { onMessage(it.localizedMessage ?: "Erro ao anexar imagem do comprovante.") }
            }
        }
    }

    val beforePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        AppLockGuard.clear()
        if (uri != null && beforePhotos.size < 6) {
            scope.launch {
                FileStorageHelper.copyImageToPrivateStorage(context, uri, "os_photos")
                    .onSuccess { path ->
                        applyCapturedPhoto(path, isBefore = true, pairIndex = -1)
                        onMessage("Foto Antes salva automaticamente!")
                    }
                    .onFailure { onMessage("Erro ao anexar foto.") }
            }
        }
    }

    val afterPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        AppLockGuard.clear()
        val pairIdx = targetPairIndex
        if (uri != null) {
            scope.launch {
                FileStorageHelper.copyImageToPrivateStorage(context, uri, "os_photos")
                    .onSuccess { path ->
                        applyCapturedPhoto(path, isBefore = false, pairIndex = pairIdx)
                        onMessage(
                            if (serviceMode == WorkOrderServiceMode.INSTALLATION) "Registro salvo automaticamente!"
                            else "Foto Depois vinculada ao par #${pairIdx + 1}!"
                        )
                    }
                    .onFailure { onMessage("Erro ao anexar foto.") }
            }
        }
    }

    val takePictureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture(),
    ) { success ->
        AppLockGuard.clear()
        val file = pendingCameraFilePath?.let { File(it) }
        if (success && file != null && file.exists() && file.length() > 0L) {
            pendingFormFilePath = file.absolutePath
            pendingFormIsBefore = pendingCameraIsBefore
            pendingFormPairIndex = pendingCameraPairIndex
            pendingFormStamp = BrazilUtils.formatPhotoStamp()
        } else {
            file?.let { runCatching { it.delete() } }
        }
        pendingCameraFilePath = null
    }

    fun launchCameraCapture(isBefore: Boolean, pairIndex: Int) {
        if (serviceMode == WorkOrderServiceMode.INSTALLATION && afterPhotos.count { it.isNotBlank() } >= 6) {
            onMessage("Limite de 6 registros atingido.")
            return
        }
        if (serviceMode == WorkOrderServiceMode.PREVENTIVE && isBefore && beforePhotos.size >= 6) {
            onMessage("Limite de 6 pares (Antes/Depois) atingido.")
            return
        }
        try {
            val tempFile = FileStorageHelper.createTempCameraFile(context)
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                tempFile,
            )
            pendingCameraFilePath = tempFile.absolutePath
            pendingCameraIsBefore = isBefore
            pendingCameraPairIndex = pairIndex
            AppLockGuard.allowExternalLaunch()
            takePictureLauncher.launch(uri)
        } catch (_: Exception) {
            AppLockGuard.clear()
            onMessage("Não foi possível abrir a câmera neste aparelho.")
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        AppLockGuard.clear()
        if (granted) {
            launchCameraCapture(pendingCameraIsBefore, pendingCameraPairIndex)
        } else {
            onMessage("Permissão de câmera negada. Ative nas configurações para tirar fotos.")
        }
    }

    fun requestCamera(isBefore: Boolean, pairIndex: Int) {
        pendingCameraIsBefore = isBefore
        pendingCameraPairIndex = pairIndex
        val hasPerm = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.CAMERA,
        ) == PackageManager.PERMISSION_GRANTED
        if (hasPerm) {
            launchCameraCapture(isBefore, pairIndex)
        } else {
            AppLockGuard.allowExternalLaunch()
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    fun currentSnapshot(
        targetStatus: WorkOrderStatus = status,
        completedAt: String? = os.completedDate,
    ): WorkOrder {
        val (saveBefore, saveAfter) = sanitizedPhotosForSave()
        return os.copy(
            status = targetStatus.name,
            serviceMode = serviceMode.name,
            scheduledDate = scheduledDate,
            completedDate = completedAt,
            beforePhotoPaths = saveBefore,
            afterPhotoPaths = saveAfter,
            signaturePath = signaturePath,
            signatureUnavailableReason = if (hasValidSignature) null else signatureUnavailableReason.trim().ifBlank { null },
            finalNotes = finalNotes.ifBlank { null },
        )
    }

    fun openStoredReceipt() {
        val path = os.paymentReceiptPath?.takeIf { it.isNotBlank() } ?: return
        val file = File(path)
        if (!file.exists()) {
            onMessage("Arquivo do comprovante não encontrado neste aparelho.")
            return
        }
        val isPdf = os.paymentReceiptMime?.contains("pdf", ignoreCase = true) == true ||
            path.endsWith(".pdf", ignoreCase = true)
        if (isPdf) {
            try {
                val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                val intent = Intent(Intent.ACTION_VIEW).apply {
                    setDataAndType(uri, "application/pdf")
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                AppLockGuard.allowExternalLaunch()
                context.startActivity(Intent.createChooser(intent, "Abrir comprovante PDF"))
            } catch (_: Exception) {
                AppLockGuard.clear()
                onMessage("Nenhum leitor de PDF encontrado neste aparelho.")
            }
        } else {
            previewReceiptPath = path
        }
    }

    fun openStoredFinalReceipt() {
        val path = os.finalReceiptPath?.takeIf { it.isNotBlank() } ?: return
        val file = File(path)
        if (!file.exists()) {
            onMessage("Arquivo do comprovante do restante não encontrado neste aparelho.")
            return
        }
        val isPdf = os.finalReceiptMime?.contains("pdf", ignoreCase = true) == true ||
            path.endsWith(".pdf", ignoreCase = true)
        if (isPdf) {
            try {
                val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                val intent = Intent(Intent.ACTION_VIEW).apply {
                    setDataAndType(uri, "application/pdf")
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                AppLockGuard.allowExternalLaunch()
                context.startActivity(Intent.createChooser(intent, "Abrir comprovante PDF"))
            } catch (_: Exception) {
                AppLockGuard.clear()
                onMessage("Nenhum leitor de PDF encontrado neste aparelho.")
            }
        } else {
            previewFinalReceiptPath = path
        }
    }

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
                        text = if (!isLocked && savedIndicator) "${os.clientName} • Salvo automaticamente" else os.clientName,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (!isLocked && savedIndicator) EmeraldSecondary else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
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
                Spacer(Modifier.height(14.dp))
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "Valor fechado",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFFCBD5E1),
                        )
                        Text(
                            text = BrazilUtils.formatCurrency(os.closedValue),
                            style = MaterialTheme.typography.headlineMedium,
                            color = Color.White,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1,
                        )
                    }
                    if (os.paymentEnum == PaymentStatus.PARTIAL) {
                        Text(
                            text = "Pago: ${BrazilUtils.formatCurrency(os.effectivePaidAmount)} • Falta receber: ${BrazilUtils.formatCurrency(os.remainingAmount)}",
                            style = MaterialTheme.typography.labelMedium,
                            color = Color(0xFFFDE68A),
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    if (os.advancePaymentAmount > 0.0) {
                        val advMethod = os.advancePaymentMethod.orEmpty()
                        val methodLabel = when (advMethod.uppercase()) {
                            "PIX" -> "Pix"
                            "CARD" -> "Cartão"
                            "CASH" -> "Dinheiro"
                            "TRANSFER" -> "Transferência"
                            else -> advMethod.ifBlank { "a combinar" }
                        }
                        val rest = (os.closedValue - os.advancePaymentAmount).coerceAtLeast(0.0)
                        val advStatus = os.advanceReceiptEnum
                        when (advStatus) {
                            AdvanceReceiptStatus.CONFIRMED -> {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = EmeraldSecondary.copy(alpha = 0.22f),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .border(1.dp, Color(0xFFA7F3D0).copy(alpha = 0.55f), RoundedCornerShape(12.dp))
                                        .testTag("os_detail_advance_confirmed_banner"),
                                ) {
                                    Column(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                        verticalArrangement = Arrangement.spacedBy(2.dp),
                                    ) {
                                        Text(
                                            text = "Sinal conferido: ${BrazilUtils.formatCurrency(os.advancePaymentAmount)} (${os.advancePaymentPercent}% • $methodLabel)",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = Color(0xFFA7F3D0),
                                            fontWeight = FontWeight.Bold,
                                        )
                                        Text(
                                            text = if (rest > 0.01) {
                                                "Valor já somado ao financeiro • Restante na conclusão: ${BrazilUtils.formatCurrency(rest)}."
                                            } else {
                                                "Pagamento total já conferido e confirmado."
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color(0xFFE2E8F0),
                                        )
                                    }
                                }
                            }
                            AdvanceReceiptStatus.REJECTED -> {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = StatusRed.copy(alpha = 0.25f),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .border(1.dp, Color(0xFFFCA5A5).copy(alpha = 0.65f), RoundedCornerShape(12.dp))
                                        .testTag("os_detail_advance_rejected_banner"),
                                ) {
                                    Column(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Text(
                                            text = "Comprovante do sinal recusado (${BrazilUtils.formatCurrency(os.advancePaymentAmount)})",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = Color(0xFFFECACA),
                                            fontWeight = FontWeight.Bold,
                                        )
                                        Text(
                                            text = "O valor não foi contabilizado. O cliente pode enviar um novo comprovante pelo mesmo link.",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color(0xFFE2E8F0),
                                        )
                                        OutlinedButton(
                                            onClick = onNotifyAdvanceRejectedWhatsApp,
                                            colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                                            shape = RoundedCornerShape(10.dp),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .heightIn(min = 48.dp)
                                                .testTag("os_detail_notify_rejected_whatsapp"),
                                        ) {
                                            Icon(Icons.AutoMirrored.Rounded.Chat, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text("Avisar cliente no WhatsApp", maxLines = 1)
                                        }
                                    }
                                }
                            }
                            AdvanceReceiptStatus.PENDING_REVIEW, AdvanceReceiptStatus.NONE -> {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = Color(0xFFFEF3C7).copy(alpha = 0.16f),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .border(1.dp, Color(0xFFFDE68A).copy(alpha = 0.55f), RoundedCornerShape(12.dp))
                                        .testTag("os_detail_advance_banner"),
                                ) {
                                    Column(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        val isPixAdvance = advMethod.equals("PIX", ignoreCase = true)
                                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                            Text(
                                                text = "Sinal informado: ${BrazilUtils.formatCurrency(os.advancePaymentAmount)} (${os.advancePaymentPercent}% • $methodLabel)",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = Color(0xFFFDE68A),
                                                fontWeight = FontWeight.Bold,
                                            )
                                            Text(
                                                text = if (!isPixAdvance) {
                                                    if (rest > 0.01) {
                                                        "Combinado em $methodLabel no atendimento (sem comprovante prévio). Restante: ${BrazilUtils.formatCurrency(rest)}."
                                                    } else {
                                                        "Combinado em $methodLabel no atendimento — confirme quando receber."
                                                    }
                                                } else if (rest > 0.01) {
                                                    "Confira no seu banco antes de confirmar (não entra no caixa ainda). Restante: ${BrazilUtils.formatCurrency(rest)}."
                                                } else {
                                                    "Pagamento total informado — confira no seu banco antes de confirmar."
                                                },
                                                style = MaterialTheme.typography.labelSmall,
                                                color = Color(0xFFE2E8F0),
                                            )
                                        }
                                        if (os.statusEnum != WorkOrderStatus.CANCELLED && os.paymentEnum != PaymentStatus.RECEIVED) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            ) {
                                                Button(
                                                    onClick = { showConfirmAdvanceDialog = true },
                                                    enabled = !isBusy,
                                                    colors = ButtonDefaults.buttonColors(
                                                        containerColor = EmeraldSecondary,
                                                        contentColor = Color.White,
                                                    ),
                                                    shape = RoundedCornerShape(10.dp),
                                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                                    modifier = Modifier
                                                        .weight(1.2f)
                                                        .heightIn(min = 48.dp)
                                                        .testTag("os_confirm_advance_button"),
                                                ) {
                                                    Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                                                    Spacer(Modifier.width(5.dp))
                                                    Text("Confirmar sinal", maxLines = 1, fontWeight = FontWeight.Bold)
                                                }
                                                if (isPixAdvance) {
                                                    OutlinedButton(
                                                        onClick = { showRejectAdvanceDialog = true },
                                                        enabled = !isBusy,
                                                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFFFCA5A5)),
                                                        shape = RoundedCornerShape(10.dp),
                                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                                        modifier = Modifier
                                                            .weight(0.8f)
                                                            .heightIn(min = 48.dp)
                                                            .testTag("os_reject_advance_button"),
                                                    ) {
                                                        Text("Recusar", maxLines = 1, fontWeight = FontWeight.SemiBold)
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                    if (os.finalPaymentAmount > 0.0 && os.paymentEnum != PaymentStatus.RECEIVED) {
                        val finalMethod = os.finalPaymentMethod.orEmpty()
                        val finalMethodLabel = when (finalMethod.uppercase()) {
                            "PIX" -> "Pix"
                            "CARD" -> "Cartão"
                            "CASH" -> "Dinheiro"
                            else -> finalMethod.ifBlank { "a combinar" }
                        }
                        val isPixFinal = finalMethod.equals("PIX", ignoreCase = true)
                        when (os.finalReceiptEnum) {
                            AdvanceReceiptStatus.CONFIRMED -> Unit
                            AdvanceReceiptStatus.REJECTED -> {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = StatusRed.copy(alpha = 0.25f),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .border(1.dp, Color(0xFFFCA5A5).copy(alpha = 0.65f), RoundedCornerShape(12.dp))
                                        .testTag("os_detail_final_rejected_banner"),
                                ) {
                                    Column(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Text(
                                            text = "Comprovante do restante recusado (${BrazilUtils.formatCurrency(os.finalPaymentAmount)})",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = Color(0xFFFECACA),
                                            fontWeight = FontWeight.Bold,
                                        )
                                        Text(
                                            text = "O saldo não foi baixado. O cliente pode enviar um novo comprovante pelo mesmo link.",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color(0xFFE2E8F0),
                                        )
                                        OutlinedButton(
                                            onClick = onNotifyFinalRejectedWhatsApp,
                                            colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                                            shape = RoundedCornerShape(10.dp),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .heightIn(min = 48.dp)
                                                .testTag("os_detail_notify_final_rejected_whatsapp"),
                                        ) {
                                            Icon(Icons.AutoMirrored.Rounded.Chat, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text("Avisar cliente no WhatsApp", maxLines = 1)
                                        }
                                    }
                                }
                            }
                            AdvanceReceiptStatus.PENDING_REVIEW, AdvanceReceiptStatus.NONE -> {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = Color(0xFFFEF3C7).copy(alpha = 0.16f),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .border(1.dp, Color(0xFFFDE68A).copy(alpha = 0.55f), RoundedCornerShape(12.dp))
                                        .testTag("os_detail_final_banner"),
                                ) {
                                    Column(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                            Text(
                                                text = "Restante informado pelo cliente: ${BrazilUtils.formatCurrency(os.finalPaymentAmount)} ($finalMethodLabel)",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = Color(0xFFFDE68A),
                                                fontWeight = FontWeight.Bold,
                                            )
                                            Text(
                                                text = if (isPixFinal) {
                                                    "Confira no seu banco antes de confirmar (só quita no caixa após confirmação)."
                                                } else {
                                                    "Cliente informou pagamento em $finalMethodLabel — confirme após receber."
                                                },
                                                style = MaterialTheme.typography.labelSmall,
                                                color = Color(0xFFE2E8F0),
                                            )
                                        }
                                        if (!os.finalReceiptPath.isNullOrBlank()) {
                                            OutlinedButton(
                                                onClick = { openStoredFinalReceipt() },
                                                colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                                                shape = RoundedCornerShape(10.dp),
                                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .heightIn(min = 48.dp)
                                                    .testTag("os_final_receipt_view_button"),
                                            ) {
                                                Icon(Icons.Rounded.Visibility, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(Modifier.width(6.dp))
                                                Text(
                                                    text = "Ver comprovante (${os.finalReceiptName?.takeIf { it.isNotBlank() } ?: "anexo"})",
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            }
                                        }
                                        if (os.statusEnum == WorkOrderStatus.COMPLETED) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            ) {
                                                Button(
                                                    onClick = { showConfirmFinalDialog = true },
                                                    enabled = !isBusy,
                                                    colors = ButtonDefaults.buttonColors(
                                                        containerColor = EmeraldSecondary,
                                                        contentColor = Color.White,
                                                    ),
                                                    shape = RoundedCornerShape(10.dp),
                                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                                    modifier = Modifier
                                                        .weight(1.2f)
                                                        .heightIn(min = 48.dp)
                                                        .testTag("os_confirm_final_button"),
                                                ) {
                                                    Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                                                    Spacer(Modifier.width(5.dp))
                                                    Text("Confirmar restante", maxLines = 1, fontWeight = FontWeight.Bold)
                                                }
                                                if (isPixFinal) {
                                                    OutlinedButton(
                                                        onClick = { showRejectFinalDialog = true },
                                                        enabled = !isBusy,
                                                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFFFCA5A5)),
                                                        shape = RoundedCornerShape(10.dp),
                                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                                        modifier = Modifier
                                                            .weight(0.8f)
                                                            .heightIn(min = 48.dp)
                                                            .testTag("os_reject_final_button"),
                                                    ) {
                                                        Text("Recusar", maxLines = 1, fontWeight = FontWeight.SemiBold)
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                    if (os.paymentEnum == PaymentStatus.RECEIVED) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = EmeraldSecondary,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("os_detail_received_badge"),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                            ) {
                                Icon(
                                    Icons.Rounded.CheckCircle,
                                    contentDescription = "Pagamento recebido",
                                    tint = Color.White,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = if (!os.paymentDate.isNullOrBlank()) "Recebido (${os.paymentDate})" else "Recebido",
                                    color = Color.White,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            }
                        }
                    } else if (os.statusEnum == WorkOrderStatus.COMPLETED) {
                        Button(
                            onClick = { showPaymentDialog = true },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = EmeraldSecondary,
                                contentColor = Color.White,
                            ),
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("os_detail_mark_paid_button"),
                        ) {
                            Icon(Icons.Rounded.Payments, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = if (os.paymentEnum == PaymentStatus.PARTIAL) "Pagar restante" else "Registrar pagamento",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                        if (os.remainingAmount > 0.0) {
                            OutlinedButton(
                                onClick = {
                                    if (!profile.isPro) {
                                        onOpenProUpgrade()
                                        return@OutlinedButton
                                    }
                                    val msg = WhatsAppHelper.buildPaymentReminderMessage(profile, os)
                                    WhatsAppHelper.sendMessage(context, os.clientPhone, msg)
                                },
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("os_detail_remind_pix_button"),
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.Chat, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = when {
                                        !profile.isPro -> "Cobrar com Pix no WhatsApp • PRO"
                                        profile.pixKey.isNotBlank() -> "Cobrar com Pix no WhatsApp"
                                        else -> "Cobrar no WhatsApp"
                                    },
                                    maxLines = 1,
                                )
                            }
                        }
                    }

                    // Payment Receipt Upload / Viewer inside the top payment card
                    if (os.paymentEnum == PaymentStatus.RECEIVED ||
                        os.paymentEnum == PaymentStatus.PARTIAL ||
                        os.advancePaymentAmount > 0.0 ||
                        os.statusEnum == WorkOrderStatus.COMPLETED ||
                        !os.paymentReceiptPath.isNullOrBlank()
                    ) {
                        val hasReceipt = !os.paymentReceiptPath.isNullOrBlank()
                        val isPdfReceipt = os.paymentReceiptMime?.contains("pdf", ignoreCase = true) == true ||
                            os.paymentReceiptPath?.endsWith(".pdf", ignoreCase = true) == true
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = Color.White.copy(alpha = 0.12f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("os_receipt_section"),
                        ) {
                            if (hasReceipt) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Icon(
                                            imageVector = if (isPdfReceipt) Icons.Rounded.PictureAsPdf else Icons.Rounded.Image,
                                            contentDescription = "Comprovante anexado",
                                            tint = Color(0xFFA7F3D0),
                                            modifier = Modifier.size(20.dp),
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "Comprovante anexado",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = Color(0xFFA7F3D0),
                                                fontWeight = FontWeight.Bold,
                                            )
                                            Text(
                                                text = os.paymentReceiptName?.takeIf { it.isNotBlank() } ?: if (isPdfReceipt) "comprovante.pdf" else "comprovante.jpg",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = Color.White,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Button(
                                            onClick = { openStoredReceipt() },
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = Color.White.copy(alpha = 0.22f),
                                                contentColor = Color.White,
                                            ),
                                            shape = RoundedCornerShape(10.dp),
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(48.dp)
                                                .testTag("os_receipt_view_button"),
                                        ) {
                                            Icon(Icons.Rounded.Visibility, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(5.dp))
                                            Text("Ver", maxLines = 1)
                                        }
                                        OutlinedButton(
                                            onClick = { showReceiptSourceDialog = true },
                                            colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                                            shape = RoundedCornerShape(10.dp),
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(48.dp)
                                                .testTag("os_receipt_replace_button"),
                                        ) {
                                            Icon(Icons.Rounded.UploadFile, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(5.dp))
                                            Text("Trocar", maxLines = 1)
                                        }
                                        IconButton(
                                            onClick = { pendingReceiptDelete = true },
                                            modifier = Modifier.testTag("os_receipt_remove_button"),
                                        ) {
                                            Icon(
                                                Icons.Rounded.Delete,
                                                contentDescription = "Excluir comprovante",
                                                tint = Color(0xFFFCA5A5),
                                            )
                                        }
                                    }
                                }
                            } else {
                                OutlinedButton(
                                    onClick = { showReceiptSourceDialog = true },
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                                    shape = RoundedCornerShape(12.dp),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .testTag("os_receipt_upload_button"),
                                ) {
                                    Icon(Icons.Rounded.AttachFile, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text("Anexar comprovante (Imagem ou PDF)", maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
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
                        color = MaterialTheme.colorScheme.primary,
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
                                    if (st != WorkOrderStatus.COMPLETED) {
                                        triggerAutoSave(st)
                                    }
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

            val awaitingClientSlot = os.statusEnum == WorkOrderStatus.SCHEDULED && os.scheduledDate.isBlank()
            val isOverdue = BrazilUtils.isWorkOrderScheduledOverdue(os.scheduledDate, os.scheduledTime, nowMillis)
            if (onRequestClientReschedule != null &&
                (awaitingClientSlot || isOverdue) &&
                afterPhotos.isEmpty() &&
                signaturePath.isNullOrBlank()
            ) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = if (awaitingClientSlot) {
                                "Aguardando cliente escolher novo horário"
                            } else {
                                "Atendimento em atraso — não pôde ir?"
                            },
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = if (awaitingClientSlot) {
                                "O reagendamento já está liberado no link do orçamento. Se precisar, reenvie o link e a senha pelo WhatsApp."
                            } else {
                                "Libere a vaga na agenda, limpe o alerta de atraso e envie uma mensagem pronta no WhatsApp com o mesmo link e senha para o cliente reagendar."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        OutlinedButton(
                            onClick = { showRescheduleConfirmDialog = true },
                            enabled = !isBusy,
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("os_detail_reschedule_button"),
                        ) {
                            Icon(Icons.Rounded.Schedule, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = if (awaitingClientSlot) {
                                    "Reenviar link no WhatsApp"
                                } else {
                                    "Não pude ir • Reagendar"
                                },
                                fontWeight = FontWeight.SemiBold,
                                textAlign = TextAlign.Center,
                                maxLines = 2,
                            )
                        }
                    }
                }
            }
        }

        // Service Mode Selector & Synchronized Photos Section
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (!isLocked) {
                Text("Tipo de registro fotográfico", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    WorkOrderServiceMode.entries.forEach { mode ->
                        val selected = serviceMode == mode
                        FilterChip(
                            selected = selected,
                            onClick = {
                                if (mode == serviceMode) return@FilterChip
                                if (mode == WorkOrderServiceMode.INSTALLATION && beforePhotos.any { it.isNotBlank() }) {
                                    showSwitchToInstallDialog = true
                                } else {
                                    serviceMode = mode
                                    triggerAutoSave(nextMode = mode)
                                }
                            },
                            label = {
                                Text(
                                    text = if (mode == WorkOrderServiceMode.PREVENTIVE) "Preventiva (Antes/Depois)" else "Instalação Nova",
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = NavyPrimary,
                                selectedLabelColor = Color.White,
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("os_mode_${mode.name.lowercase()}"),
                        )
                    }
                }
            } else {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Build,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = "Modalidade: ${serviceMode.label}",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }

            if (serviceMode == WorkOrderServiceMode.INSTALLATION) {
                val installPhotos = afterPhotos.filter { it.isNotBlank() }
                if (!isLocked || installPhotos.isNotEmpty()) {
                    Text(
                        text = "Registre apenas o que foi instalado ou executado (sem foto de Antes).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    PhotoGallerySection(
                        title = "Registro da instalação (${installPhotos.size}/6)",
                        photos = installPhotos,
                        canAdd = !isLocked && installPhotos.size < 6,
                        onAdd = {
                            targetPairIndex = -1
                            photoSourceTargetIsBefore = false
                        },
                        onPhotoClick = { path -> previewPhoto = Triple(path, false, -1) },
                    )
                }
            } else {
                // Paired Before / After mode
                val pairCount = maxOf(beforePhotos.size, afterPhotos.count { it.isNotBlank() })
                if (!isLocked || pairCount > 0) {
                    Text(
                        text = "Cada foto Antes cria um par numerado. Toque em \"+ Tirar Depois\" dentro do mesmo par para manter tudo sincronizado.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                for (idx in 0 until beforePhotos.size) {
                    val beforePath = beforePhotos[idx]
                    val afterPath = afterPhotos.getOrNull(idx)?.takeIf { it.isNotBlank() }
                    PairedPhotoCard(
                        pairNumber = idx + 1,
                        beforePath = beforePath,
                        afterPath = afterPath,
                        isLocked = isLocked,
                        onOpenBefore = { previewPhoto = Triple(beforePath, true, idx) },
                        onOpenAfter = { path -> previewPhoto = Triple(path, false, idx) },
                        onAddAfter = {
                            targetPairIndex = idx
                            photoSourceTargetIsBefore = false
                        },
                    )
                }
                // Handle any legacy un-paired after photos if afterPhotos is longer than beforePhotos
                val extraAfters = if (afterPhotos.size > beforePhotos.size) {
                    afterPhotos.subList(beforePhotos.size, afterPhotos.size).filter { it.isNotBlank() }
                } else emptyList()
                if (extraAfters.isNotEmpty()) {
                    PhotoGallerySection(
                        title = "Outras fotos depois (${extraAfters.size})",
                        photos = extraAfters,
                        canAdd = false,
                        onAdd = {},
                        onPhotoClick = { path ->
                            val rawIdx = afterPhotos.indexOf(path)
                            previewPhoto = Triple(path, false, rawIdx)
                        },
                    )
                }
                if (!isLocked && beforePhotos.size < 6) {
                    OutlinedButton(
                        onClick = {
                            targetPairIndex = -1
                            photoSourceTargetIsBefore = true
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("os_add_photo_pair_button"),
                    ) {
                        Icon(Icons.Rounded.AddAPhoto, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Novo par • Foto Antes (${beforePhotos.size}/6)",
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }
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
                        colors = ButtonDefaults.buttonColors(
                            containerColor = NavyPrimary,
                            contentColor = Color.White,
                        ),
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
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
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
                            color = MaterialTheme.colorScheme.primary,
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
                    val (saveBefore, saveAfter) = sanitizedPhotosForSave()
                    onSave(
                        status,
                        scheduledDate,
                        doneDate,
                        saveBefore,
                        saveAfter,
                        signaturePath,
                        reasonToSave,
                        finalNotes.ifBlank { null },
                        serviceMode,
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
                    val (saveBefore, saveAfter) = sanitizedPhotosForSave()
                    onSave(
                        WorkOrderStatus.COMPLETED,
                        scheduledDate,
                        doneAt,
                        saveBefore,
                        saveAfter,
                        signaturePath,
                        reasonToSave,
                        finalNotes.ifBlank { null },
                        serviceMode,
                    ) {
                        status = WorkOrderStatus.COMPLETED
                        showFinalizeDialog = true
                    }
                },
                enabled = !isBusy,
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = EmeraldSecondary,
                    contentColor = Color.White,
                ),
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

        // Recurring return / preventive maintenance reminder card
        if (os.statusEnum != WorkOrderStatus.CANCELLED) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = 1.dp,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = if (profile.isPro) "Retorno / Manutenção preventiva"
                        else "Retorno / Manutenção preventiva • PRO",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = when {
                            !profile.isPro -> "Recurso do Lidaly Pro: programe lembretes automáticos de retorno e chame o cliente no WhatsApp."
                            !os.nextMaintenanceDate.isNullOrBlank() ->
                                "Agendado para ${os.nextMaintenanceDate}. Você receberá um alerta no app e no celular próximo da data."
                            else -> "Opcional: programe um aviso automático para chamar este cliente para revisão."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        val baseDate = os.completedDate?.takeIf { it.isNotBlank() }
                            ?: os.scheduledDate.takeIf { it.isNotBlank() }
                            ?: BrazilUtils.currentDateBr()
                        listOf(
                            "Sem retorno" to null,
                            "30 dias" to 30,
                            "90 dias" to 90,
                            "6 meses" to 180,
                            "1 ano" to 365,
                        ).forEach { (label, days) ->
                            val targetDate = if (days == null) null else {
                                val cal = BrazilUtils.parseDateBr(baseDate) ?: java.util.Calendar.getInstance()
                                cal.add(java.util.Calendar.DAY_OF_YEAR, days)
                                BrazilUtils.formatCalendarBr(cal)
                            }
                            val selected = if (days == null) {
                                os.nextMaintenanceDate.isNullOrBlank()
                            } else {
                                os.nextMaintenanceDate == targetDate
                            }
                            androidx.compose.material3.FilterChip(
                                selected = selected,
                                onClick = {
                                    if (profile.isPro) onUpdateMaintenanceDate(targetDate) else onOpenProUpgrade()
                                },
                                label = { Text(label) },
                                modifier = Modifier.testTag("os_maintenance_chip_${label.lowercase().replace(" ", "_")}"),
                            )
                        }
                    }
                    if (!os.nextMaintenanceDate.isNullOrBlank()) {
                        OutlinedButton(
                            onClick = {
                                if (!profile.isPro) {
                                    onOpenProUpgrade()
                                    return@OutlinedButton
                                }
                                val msg = WhatsAppHelper.buildMaintenanceReminderMessage(profile, os)
                                WhatsAppHelper.sendMessage(context, os.clientPhone, msg)
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("os_maintenance_whatsapp_button"),
                        ) {
                            Icon(
                                Icons.AutoMirrored.Rounded.Chat,
                                contentDescription = null,
                                tint = WhatsAppGreen,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(if (profile.isPro) "Enviar lembrete de retorno no WhatsApp" else "Lembrete de retorno • PRO")
                        }
                    }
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
                colors = ButtonDefaults.buttonColors(
                    containerColor = WhatsAppGreen,
                    contentColor = Color.White,
                ),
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
                            triggerAutoSave()
                            onMessage("Assinatura salva automaticamente!")
                        }
                        .onFailure {
                            onMessage(it.localizedMessage ?: "Erro ao salvar assinatura.")
                        }
                }
            },
        )
    }

    previewPhoto?.let { (path, isBefore, pairIdx) ->
        PhotoPreviewDialog(
            path = path,
            onDismiss = { previewPhoto = null },
            onDelete = if (!isLocked) {
                { pendingPhotoDelete = Triple(path, isBefore, pairIdx) }
            } else null,
        )
    }

    previewReceiptPath?.let { path ->
        PhotoPreviewDialog(
            path = path,
            onDismiss = { previewReceiptPath = null },
            onDelete = {
                previewReceiptPath = null
                pendingReceiptDelete = true
            },
        )
    }

    previewFinalReceiptPath?.let { path ->
        PhotoPreviewDialog(
            path = path,
            onDismiss = { previewFinalReceiptPath = null },
            onDelete = null,
        )
    }

    if (showPaymentDialog) {
        RegisterPaymentDialog(
            os = os,
            onDismiss = { showPaymentDialog = false },
            onConfirm = { amount ->
                showPaymentDialog = false
                onRegisterPayment(amount)
            },
        )
    }

    if (showConfirmAdvanceDialog) {
        val isPixAdv = os.advancePaymentMethod.equals("PIX", ignoreCase = true)
        val methodPt = when (os.advancePaymentMethod?.uppercase()) {
            "CARD" -> "Cartão"
            "CASH" -> "Dinheiro"
            else -> "Pix"
        }
        AlertDialog(
            onDismissRequest = { showConfirmAdvanceDialog = false },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("Confirmar recebimento do sinal?", fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    if (isPixAdv) {
                        "Você conferiu no seu banco que ${BrazilUtils.formatCurrency(os.advancePaymentAmount)} (${os.advancePaymentPercent}%) realmente entrou na conta?"
                    } else {
                        "Você já recebeu ${BrazilUtils.formatCurrency(os.advancePaymentAmount)} (${os.advancePaymentPercent}%) em $methodPt do cliente?"
                    }
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showConfirmAdvanceDialog = false
                        onConfirmAdvancePayment()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldSecondary, contentColor = Color.White),
                    modifier = Modifier.testTag("confirm_advance_dialog_yes"),
                ) {
                    Text(if (isPixAdv) "Sim, caiu na conta" else "Sim, recebi")
                }
            },
            dismissButton = {
                TextButton(onClick = { showConfirmAdvanceDialog = false }) {
                    Text("Cancelar")
                }
            },
        )
    }

    if (showRejectAdvanceDialog) {
        AlertDialog(
            onDismissRequest = { showRejectAdvanceDialog = false },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("Recusar comprovante do sinal?", fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "O valor não entrará no financeiro e o link do cliente será liberado para reenviar um comprovante válido."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showRejectAdvanceDialog = false
                        onRejectAdvanceReceipt(true)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = StatusRed, contentColor = Color.White),
                    modifier = Modifier.testTag("reject_advance_dialog_whatsapp"),
                ) {
                    Text("Recusar e avisar no WhatsApp")
                }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(onClick = { showRejectAdvanceDialog = false }) {
                        Text("Cancelar")
                    }
                    TextButton(
                        onClick = {
                            showRejectAdvanceDialog = false
                            onRejectAdvanceReceipt(false)
                        },
                        modifier = Modifier.testTag("reject_advance_dialog_only"),
                    ) {
                        Text("Só recusar", color = StatusRed)
                    }
                }
            },
        )
    }

    if (showConfirmFinalDialog) {
        val isPixFinal = os.finalPaymentMethod.equals("PIX", ignoreCase = true)
        val methodPt = when (os.finalPaymentMethod?.uppercase()) {
            "CARD" -> "Cartão"
            "CASH" -> "Dinheiro"
            else -> "Pix"
        }
        val finalAmt = os.finalPaymentAmount.takeIf { it > 0.0 } ?: os.remainingAmount
        AlertDialog(
            onDismissRequest = { showConfirmFinalDialog = false },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("Confirmar recebimento do restante?", fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    if (isPixFinal) {
                        "Você conferiu no seu banco que ${BrazilUtils.formatCurrency(finalAmt)} realmente entrou na conta?"
                    } else {
                        "Você já recebeu ${BrazilUtils.formatCurrency(finalAmt)} em $methodPt do cliente?"
                    }
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showConfirmFinalDialog = false
                        onConfirmFinalPayment()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldSecondary, contentColor = Color.White),
                    modifier = Modifier.testTag("confirm_final_dialog_yes"),
                ) {
                    Text(if (isPixFinal) "Sim, caiu na conta" else "Sim, recebi")
                }
            },
            dismissButton = {
                TextButton(onClick = { showConfirmFinalDialog = false }) {
                    Text("Cancelar")
                }
            },
        )
    }

    if (showRejectFinalDialog) {
        AlertDialog(
            onDismissRequest = { showRejectFinalDialog = false },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("Recusar comprovante do restante?", fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "O saldo continuará em aberto e o link do cliente será liberado para reenviar um comprovante válido."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showRejectFinalDialog = false
                        onRejectFinalReceipt(true)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = StatusRed, contentColor = Color.White),
                    modifier = Modifier.testTag("reject_final_dialog_whatsapp"),
                ) {
                    Text("Recusar e avisar no WhatsApp")
                }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(onClick = { showRejectFinalDialog = false }) {
                        Text("Cancelar")
                    }
                    TextButton(
                        onClick = {
                            showRejectFinalDialog = false
                            onRejectFinalReceipt(false)
                        },
                        modifier = Modifier.testTag("reject_final_dialog_only"),
                    ) {
                        Text("Só recusar", color = StatusRed)
                    }
                }
            },
        )
    }

    if (showReceiptSourceDialog) {
        AlertDialog(
            onDismissRequest = { showReceiptSourceDialog = false },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("Anexar comprovante", fontWeight = FontWeight.Bold) },
            text = { Text("Escolha se deseja enviar uma imagem da galeria ou um arquivo PDF/imagem do aparelho.") },
            confirmButton = {
                Button(
                    onClick = {
                        showReceiptSourceDialog = false
                        AppLockGuard.allowExternalLaunch()
                        receiptPhotoLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                        )
                    },
                    modifier = Modifier.testTag("os_receipt_source_image_button"),
                ) {
                    Text("Imagem")
                }
            },
            dismissButton = {
                OutlinedButton(
                    onClick = {
                        showReceiptSourceDialog = false
                        AppLockGuard.allowExternalLaunch()
                        receiptDocLauncher.launch(arrayOf("image/*", "application/pdf"))
                    },
                    modifier = Modifier.testTag("os_receipt_source_pdf_button"),
                ) {
                    Text("PDF / Arquivo")
                }
            },
        )
    }

    if (showSwitchToInstallDialog) {
        AlertDialog(
            onDismissRequest = { showSwitchToInstallDialog = false },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("Mudar para Instalação Nova?", fontWeight = FontWeight.Bold) },
            text = {
                Text("Ao mudar para Instalação Nova, as fotos de \"Antes\" serão removidas e ficarão apenas os registros de serviço executado.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        showSwitchToInstallDialog = false
                        val kept = afterPhotos.filter { it.isNotBlank() }.take(6)
                        beforePhotos.clear()
                        afterPhotos.clear()
                        afterPhotos.addAll(kept)
                        serviceMode = WorkOrderServiceMode.INSTALLATION
                        triggerAutoSave(nextMode = WorkOrderServiceMode.INSTALLATION)
                    },
                    modifier = Modifier.testTag("os_switch_install_confirm_button"),
                ) {
                    Text("Mudar mesmo assim")
                }
            },
            dismissButton = {
                TextButton(onClick = { showSwitchToInstallDialog = false }) {
                    Text("Cancelar")
                }
            },
        )
    }

    photoSourceTargetIsBefore?.let { isBefore ->
        val pairIdx = targetPairIndex
        val dialogTitle = when {
            serviceMode == WorkOrderServiceMode.INSTALLATION -> "Adicionar registro da instalação"
            isBefore -> "Novo par • Foto Antes (#${beforePhotos.size + 1})"
            pairIdx >= 0 -> "Foto Depois do par #${pairIdx + 1}"
            else -> "Adicionar foto (Depois)"
        }
        PhotoSourceChoiceDialog(
            title = dialogTitle,
            onDismiss = { photoSourceTargetIsBefore = null },
            onCameraClick = { requestCamera(isBefore, pairIdx) },
            onGalleryClick = {
                AppLockGuard.allowExternalLaunch()
                val req = PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                if (isBefore) beforePicker.launch(req) else afterPicker.launch(req)
            },
        )
    }

    pendingFormFilePath?.let { path ->
        val file = remember(path) { File(path) }
        val isBefore = pendingFormIsBefore
        val pairIdx = pendingFormPairIndex
        val stamp = pendingFormStamp.ifBlank { BrazilUtils.formatPhotoStamp() }
        if (!file.exists()) {
            pendingFormFilePath = null
        } else {
            PhotoDetailsFormDialog(
                imageFile = file,
                stampText = stamp,
                isBefore = isBefore,
                isSaving = isSavingPhotoForm,
                onDismiss = {
                    runCatching { file.delete() }
                    pendingFormFilePath = null
                },
                onSave = { name, description ->
                    isSavingPhotoForm = true
                    scope.launch {
                        FileStorageHelper.saveWatermarkedPhoto(
                            context = context,
                            sourceFile = file,
                            subDir = "os_photos",
                            timestampText = stamp,
                            name = name,
                            description = description,
                        ).onSuccess { savedPath ->
                            applyCapturedPhoto(savedPath, isBefore = isBefore, pairIndex = pairIdx)
                            pendingFormFilePath = null
                            onMessage("Foto salva com data, hora e descrição!")
                        }.onFailure {
                            onMessage(it.localizedMessage ?: "Erro ao salvar a foto.")
                        }
                        isSavingPhotoForm = false
                    }
                },
            )
        }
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
                    colors = ButtonDefaults.buttonColors(
                        containerColor = WhatsAppGreen,
                        contentColor = Color.White,
                    ),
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

    if (showRescheduleConfirmDialog && onRequestClientReschedule != null) {
        AlertDialog(
            onDismissRequest = { showRescheduleConfirmDialog = false },
            containerColor = MaterialTheme.colorScheme.surface,
            icon = {
                Icon(
                    imageVector = Icons.Rounded.Schedule,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                )
            },
            title = {
                Text(
                    text = "Liberar reagendamento?",
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            },
            text = {
                Text(
                    text = "Isso vai liberar o horário desta OS na sua agenda, remover o aviso de atraso e abrir o WhatsApp com uma mensagem pronta contendo o mesmo link e a mesma senha de 5 dígitos para ${os.clientName} escolher um novo dia e horário.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showRescheduleConfirmDialog = false
                        onRequestClientReschedule()
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("os_reschedule_confirm_button"),
                ) {
                    Text("Liberar e abrir WhatsApp", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showRescheduleConfirmDialog = false },
                    modifier = Modifier.height(48.dp),
                ) {
                    Text("Cancelar")
                }
            },
        )
    }

    if (pendingReceiptDelete) {
        ProtectedDeleteDialog(
            itemTitle = "comprovante",
            itemDescription = "Deseja excluir o comprovante anexado na ${os.osNumber}?",
            expectedPassword = deletePassword,
            onConfirmDelete = {
                pendingReceiptDelete = false
                onUpdateReceipt(null, null, null)
            },
            onDismiss = { pendingReceiptDelete = false },
        )
    }

    pendingPhotoDelete?.let { (path, isBefore, pairIdx) ->
        ProtectedDeleteDialog(
            itemTitle = if (serviceMode == WorkOrderServiceMode.INSTALLATION) "registro fotográfico" else if (isBefore) "foto Antes" else "foto Depois",
            itemDescription = if (isBefore && serviceMode == WorkOrderServiceMode.PREVENTIVE) {
                "Deseja excluir a foto Antes do par #${pairIdx + 1}? A foto Depois vinculada a este par também será removida."
            } else {
                "Deseja excluir esta foto da ${os.osNumber}?"
            },
            expectedPassword = deletePassword,
            onConfirmDelete = {
                pendingPhotoDelete = null
                if (serviceMode == WorkOrderServiceMode.INSTALLATION) {
                    afterPhotos.remove(path)
                } else if (isBefore && pairIdx in beforePhotos.indices) {
                    beforePhotos.removeAt(pairIdx)
                    if (pairIdx in afterPhotos.indices) {
                        afterPhotos.removeAt(pairIdx)
                    }
                } else if (!isBefore && pairIdx in afterPhotos.indices) {
                    if (pairIdx < beforePhotos.size) {
                        afterPhotos[pairIdx] = ""
                    } else {
                        afterPhotos.removeAt(pairIdx)
                    }
                } else if (isBefore) {
                    beforePhotos.remove(path)
                } else {
                    afterPhotos.remove(path)
                }
                triggerAutoSave()
            },
            onDismiss = { pendingPhotoDelete = null },
        )
    }
}

@Composable
private fun PairedPhotoCard(
    pairNumber: Int,
    beforePath: String,
    afterPath: String?,
    isLocked: Boolean,
    onOpenBefore: () -> Unit,
    onOpenAfter: (String) -> Unit,
    onAddAfter: () -> Unit,
) {
    val beforeMeta = remember(beforePath) { FileStorageHelper.loadPhotoMetadata(beforePath) }
    val afterMeta = remember(afterPath) { afterPath?.let { FileStorageHelper.loadPhotoMetadata(it) } }
    val hasAfter = !afterPath.isNullOrBlank()

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("os_photo_pair_$pairNumber"),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Par #$pairNumber",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                )
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = if (hasAfter) EmeraldSecondary.copy(alpha = 0.14f) else MaterialTheme.colorScheme.primaryContainer,
                ) {
                    Text(
                        text = if (hasAfter) "Completo" else "Falta Depois",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (hasAfter) EmeraldSecondary else MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                // ANTES
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "ANTES",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(118.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .clickable(onClick = onOpenBefore),
                    ) {
                        AsyncImage(
                            model = File(beforePath),
                            contentDescription = "Foto Antes do par $pairNumber",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                    beforeMeta?.name?.takeIf { it.isNotBlank() }?.let { caption ->
                        Text(
                            text = caption,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                // DEPOIS (synced slot)
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "DEPOIS",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (hasAfter) EmeraldSecondary else MaterialTheme.colorScheme.primary,
                    )
                    if (hasAfter && afterPath != null) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(118.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                                .clickable { onOpenAfter(afterPath) },
                        ) {
                            AsyncImage(
                                model = File(afterPath),
                                contentDescription = "Foto Depois do par $pairNumber",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                        afterMeta?.name?.takeIf { it.isNotBlank() }?.let { caption ->
                            Text(
                                text = caption,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    } else if (!isLocked) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(118.dp)
                                .border(
                                    1.5.dp,
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.45f),
                                    RoundedCornerShape(12.dp),
                                )
                                .clickable(onClick = onAddAfter)
                                .testTag("os_pair_add_after_$pairNumber"),
                        ) {
                            Column(
                                modifier = Modifier.fillMaxSize(),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center,
                            ) {
                                Icon(
                                    Icons.Rounded.AddAPhoto,
                                    contentDescription = "Adicionar foto Depois do par $pairNumber",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(26.dp),
                                )
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = "+ Tirar Depois",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Bold,
                                    textAlign = TextAlign.Center,
                                )
                            }
                        }
                    } else {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(118.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.surfaceContainerLow),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "Sem foto Depois",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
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
                val meta = remember(path) { FileStorageHelper.loadPhotoMetadata(path) }
                Column(
                    modifier = Modifier.width(92.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(
                        modifier = Modifier
                            .size(92.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .clickable { onPhotoClick(path) },
                    ) {
                        AsyncImage(
                            model = File(path),
                            contentDescription = meta?.name?.takeIf { it.isNotBlank() } ?: "Foto da execução",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                    meta?.name?.takeIf { it.isNotBlank() }?.let { caption ->
                        Spacer(Modifier.height(3.dp))
                        Text(
                            text = caption,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}
