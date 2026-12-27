package com.example.ui

import android.content.Context
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AdvanceReceiptStatus
import com.example.data.AppRepository
import com.example.data.Appointment
import com.example.data.AppointmentStatus
import com.example.data.CatalogMaterial
import com.example.data.Client
import com.example.data.Expense
import com.example.data.FinanceSummary
import com.example.data.PaymentStatus
import com.example.data.PlanType
import com.example.data.PublicQuote
import com.example.data.PublicQuoteRequest
import com.example.data.Quote
import com.example.data.QuoteStatus
import com.example.data.ScheduleConfig
import com.example.data.TechVisit
import com.example.data.TechVisitStatus
import com.example.data.UiState
import com.example.data.UserProfile
import com.example.data.ViaCepResponse
import com.example.data.ViaCepService
import com.example.data.WorkOrder
import com.example.data.WorkOrderServiceMode
import com.example.data.WorkOrderStatus
import com.example.util.BrazilUtils
import com.example.util.FileStorageHelper
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class MainViewModel(
    private val repository: AppRepository,
    private val currentUserId: String,
    private val initialDisplayName: String?,
    private val appContext: Context? = null,
) : ViewModel() {

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val events = _events.asSharedFlow()

    private val _selectedMonth = MutableStateFlow(BrazilUtils.currentYearMonth())
    val selectedMonth: StateFlow<String> = _selectedMonth.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private fun <T> Flow<T>.toUiStateFlow(tag: String): StateFlow<UiState<T>> =
        this.map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing $tag", rootError)
                emit(UiState.Error(rootError.localizedMessage ?: "Erro ao carregar $tag."))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading,
            )

    val profileState: StateFlow<UiState<UserProfile?>> =
        repository.observeProfile(currentUserId).toUiStateFlow("perfil")

    val clientsState: StateFlow<UiState<List<Client>>> =
        repository.observeClients(currentUserId).toUiStateFlow("clientes")

    val quotesState: StateFlow<UiState<List<Quote>>> =
        repository.observeQuotes(currentUserId).toUiStateFlow("orçamentos")

    val workOrdersState: StateFlow<UiState<List<WorkOrder>>> =
        repository.observeWorkOrders(currentUserId).toUiStateFlow("ordens de serviço")

    val catalogState: StateFlow<UiState<List<CatalogMaterial>>> =
        repository.observeCatalog(currentUserId).toUiStateFlow("catálogo de materiais")

    val techVisitsState: StateFlow<UiState<List<TechVisit>>> =
        repository.observeTechVisits(currentUserId).toUiStateFlow("visitas técnicas")

    val scheduleConfigState: StateFlow<ScheduleConfig> =
        repository.observeScheduleConfig(currentUserId)
            .catch { emit(ScheduleConfig(userId = currentUserId)) }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = ScheduleConfig(userId = currentUserId),
            )

    val appointmentsState: StateFlow<UiState<List<Appointment>>> =
        repository.observeAppointments(currentUserId).toUiStateFlow("agendamentos")

    val expensesState: StateFlow<UiState<List<Expense>>> =
        repository.observeExpenses(currentUserId).toUiStateFlow("despesas")

    val publicQuotesState: StateFlow<List<PublicQuote>> =
        repository.observePublicQuotesForOwner(currentUserId)
            .catch { emit(emptyList()) }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = emptyList(),
            )

    val publicQuoteRequestsState: StateFlow<List<PublicQuoteRequest>> =
        repository.observePublicQuoteRequests(currentUserId)
            .catch { emit(emptyList()) }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = emptyList(),
            )

    private var lastSyncedPublicProfileKey: String = ""

    private val syncingQuoteIds = mutableSetOf<String>()
    private val lastSyncedRescheduleByOs = mutableMapOf<String, String>()
    private val syncedPublicWorkOrderKey = mutableMapOf<String, String>()
    private val syncedAdvanceReceiptByOs = mutableMapOf<String, String>()
    private val syncedFinalPaymentByOs = mutableMapOf<String, String>()
    private val cleanedCloudKeys = mutableSetOf<String>()

    val financeSummary: StateFlow<FinanceSummary> = combine(
        _selectedMonth,
        workOrdersState,
        quotesState,
        expensesState,
    ) { month, ordersState, qState, eState ->
        val orders = (ordersState as? UiState.Success)?.data.orEmpty()
        val quotes = (qState as? UiState.Success)?.data.orEmpty()
        val expenses = (eState as? UiState.Success)?.data.orEmpty()
        val ordersInMonth = orders.filter { it.yearMonth == month }
        val expensesInMonth = expenses.filter { it.yearMonth == month }
        val nonCancelled = ordersInMonth.filter { it.statusEnum != WorkOrderStatus.CANCELLED }
        val completed = nonCancelled.filter { it.statusEnum == WorkOrderStatus.COMPLETED }
        val received = nonCancelled.sumOf { it.effectivePaidAmount }
        val toReceive = nonCancelled.sumOf { it.remainingAmount }
        val expensesTotal = expensesInMonth.sumOf { it.amount }
        val pendingQuotes = quotes.filter { it.statusEnum == QuoteStatus.PENDING }.sumOf { it.totalValue }
        FinanceSummary(
            selectedMonth = month,
            completedCount = completed.size,
            totalBilled = nonCancelled.sumOf { it.closedValue },
            pendingQuotesTotal = pendingQuotes,
            receivedTotal = received,
            toReceiveTotal = toReceive,
            ordersInMonth = ordersInMonth,
            expensesTotal = expensesTotal,
            netProfit = received - expensesTotal,
            expensesInMonth = expensesInMonth,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = FinanceSummary(
            selectedMonth = BrazilUtils.currentYearMonth(),
            completedCount = 0,
            totalBilled = 0.0,
            pendingQuotesTotal = 0.0,
            receivedTotal = 0.0,
            toReceiveTotal = 0.0,
            ordersInMonth = emptyList(),
        ),
    )

    init {
        viewModelScope.launch {
            repository.ensureProfileExists(initialDisplayName).onFailure {
                _events.emit("Não foi possível inicializar seu perfil: ${it.localizedMessage}")
            }
        }
        // Keep permanent publicProfiles/{slug} in sync with owner business data and sectors
        viewModelScope.launch {
            profileState.collect { st ->
                val p = (st as? UiState.Success)?.data ?: return@collect
                val key = "${p.publicSlug}|${p.businessName}|${p.ownerName}|${p.trade}|${p.phone}|${p.address}|${p.sectors.joinToString(",")}"
                if (key != lastSyncedPublicProfileKey) {
                    lastSyncedPublicProfileKey = key
                    repository.ensurePublicProfileSynced(p)
                }
            }
        }
        // Auto-sync external client approvals/rejections, reschedules, and OS warranty state on public links
        viewModelScope.launch {
            combine(publicQuotesState, quotesState, workOrdersState) { pubs, qState, osState ->
                Triple(
                    pubs,
                    (qState as? UiState.Success)?.data.orEmpty(),
                    (osState as? UiState.Success)?.data.orEmpty(),
                )
            }.collect { (pubs, quotes, workOrders) ->
                val quotesById = quotes.associateBy { it.id }
                val osById = workOrders.associateBy { it.id }
                val osByQuoteId = workOrders.filter { !it.quoteId.isNullOrBlank() }.associateBy { it.quoteId!! }
                pubs.forEach { pub ->
                    val local = quotesById[pub.quoteId] ?: return@forEach
                    if (pub.statusEnum == QuoteStatus.PENDING) {
                        syncingQuoteIds.remove(local.id)
                        return@forEach
                    }
                    if (local.statusEnum == QuoteStatus.PENDING &&
                        pub.statusEnum != QuoteStatus.PENDING &&
                        syncingQuoteIds.add(local.id)
                    ) {
                        if (pub.statusEnum == QuoteStatus.APPROVED) {
                            val d = pub.scheduledDate?.takeIf { it.isNotBlank() } ?: BrazilUtils.currentDateBr()
                            val t = pub.scheduledTime.orEmpty()
                            val storedReceipt = if (pub.advancePaymentPercent > 0 && appContext != null) {
                                val receiptData = repository.fetchAdvanceReceipt(pub.id).getOrNull()
                                if (receiptData != null) {
                                    FileStorageHelper.saveDataUrlReceiptToPrivateStorage(
                                        context = appContext,
                                        dataUrl = receiptData.dataUrl,
                                        displayName = receiptData.fileName.ifBlank { pub.advanceReceiptName },
                                        mimeType = receiptData.mimeType.ifBlank { pub.advanceReceiptMime },
                                        uniqueKey = local.id,
                                    ).getOrNull()
                                } else null
                            } else null
                            val resolvedReceiptStatus = when {
                                pub.advanceReceiptStatus.isNotBlank() -> pub.advanceReceiptStatus
                                pub.advancePaymentPercent > 0 -> AdvanceReceiptStatus.PENDING_REVIEW.name
                                else -> ""
                            }
                            repository.approveQuoteAndCreateOs(
                                quote = local,
                                currentNextOsNumber = currentProfile().nextOsNumber,
                                scheduledDate = d,
                                scheduledTime = t,
                                advancePaymentPercent = pub.advancePaymentPercent,
                                advancePaymentAmount = pub.advancePaymentAmount,
                                advancePaymentMethod = pub.advancePaymentMethod,
                                advanceReceiptStatus = resolvedReceiptStatus,
                                paymentReceiptPath = storedReceipt?.path,
                                paymentReceiptName = storedReceipt?.displayName ?: pub.advanceReceiptName.takeIf { it.isNotBlank() },
                                paymentReceiptMime = storedReceipt?.mimeType ?: pub.advanceReceiptMime.takeIf { it.isNotBlank() },
                            )
                                .onSuccess {
                                    if (storedReceipt != null) {
                                        repository.deleteAdvanceReceipt(pub.id, "receipt")
                                    }
                                    val timeLabel = if (t.isNotBlank()) " às $t" else ""
                                    val advNote = if (pub.advancePaymentAmount > 0.0) {
                                        " Sinal informado: ${BrazilUtils.formatCurrency(pub.advancePaymentAmount)} (${pub.advancePaymentPercent}%) — confira o comprovante na OS."
                                    } else ""
                                    _events.emit("${local.displayCode} aprovado pelo cliente para $d$timeLabel! OS gerada automaticamente.$advNote")
                                }
                                .onFailure {
                                    syncingQuoteIds.remove(local.id)
                                    _events.emit("Cliente aprovou ${local.displayCode}, mas houve conflito: ${it.localizedMessage}")
                                }
                        } else if (pub.statusEnum == QuoteStatus.REJECTED) {
                            repository.rejectQuote(local.id)
                                .onSuccess { _events.emit("${local.displayCode} foi recusado pelo cliente.") }
                                .onFailure { syncingQuoteIds.remove(local.id) }
                        }
                        return@forEach
                    }

                    if (local.statusEnum == QuoteStatus.APPROVED && pub.statusEnum == QuoteStatus.APPROVED) {
                        val linkedOs = local.linkedOsId?.takeIf { it.isNotBlank() }?.let { osById[it] }
                            ?: osByQuoteId[local.id]
                            ?: return@forEach

                        // 1) Detect client-initiated reschedule on the public link
                        val pubDate = pub.scheduledDate.orEmpty().trim()
                        val pubTime = pub.scheduledTime.orEmpty().trim()
                        val osDate = linkedOs.scheduledDate.trim()
                        val osTime = linkedOs.scheduledTime.orEmpty().trim()
                        val pubSec = pub.updatedAt?.seconds ?: 0L
                        val osSec = linkedOs.updatedAt?.seconds ?: 0L
                        if (linkedOs.statusEnum == WorkOrderStatus.SCHEDULED &&
                            pubDate.isNotBlank() && pubTime.isNotBlank() &&
                            (pubDate != osDate || pubTime != osTime) &&
                            pubSec > osSec
                        ) {
                            val key = "$pubDate|$pubTime"
                            if (lastSyncedRescheduleByOs[linkedOs.id] != key) {
                                lastSyncedRescheduleByOs[linkedOs.id] = key
                                repository.syncClientReschedule(local, linkedOs, pubDate, pubTime)
                                    .onSuccess {
                                        _events.emit("Cliente reagendou ${linkedOs.osNumber} para $pubDate às $pubTime!")
                                    }
                                    .onFailure {
                                        _events.emit("Cliente tentou reagendar ${linkedOs.osNumber}, mas houve conflito: ${it.localizedMessage}")
                                    }
                            }
                        }

                        // 2) Sync new or re-uploaded client advance receipt when missing locally or after rejection
                        val localReceiptFileExists = !linkedOs.paymentReceiptPath.isNullOrBlank() &&
                            java.io.File(linkedOs.paymentReceiptPath).exists()
                        val isReuploadedAfterReject = linkedOs.advanceReceiptEnum == AdvanceReceiptStatus.REJECTED &&
                            pub.advanceReceiptEnum == AdvanceReceiptStatus.PENDING_REVIEW
                        val isMissingPendingReceipt = pub.advanceReceiptEnum == AdvanceReceiptStatus.PENDING_REVIEW &&
                            (!localReceiptFileExists || linkedOs.advanceReceiptEnum == AdvanceReceiptStatus.NONE)
                        val isMissingConfirmedReceiptFile = pub.advanceReceiptEnum == AdvanceReceiptStatus.CONFIRMED &&
                            !localReceiptFileExists
                        if (appContext != null &&
                            pub.advancePaymentAmount > 0.0 &&
                            (isReuploadedAfterReject || isMissingPendingReceipt || isMissingConfirmedReceiptFile)
                        ) {
                            val recKey = "${pub.advanceReceiptStatus}|${pub.advanceReceiptName}|${pub.updatedAt?.seconds ?: 0L}"
                            if (syncedAdvanceReceiptByOs[linkedOs.id] != recKey) {
                                syncedAdvanceReceiptByOs[linkedOs.id] = recKey
                                val receiptData = repository.fetchAdvanceReceipt(pub.id).getOrNull()
                                if (receiptData != null) {
                                    val stored = FileStorageHelper.saveDataUrlReceiptToPrivateStorage(
                                        context = appContext,
                                        dataUrl = receiptData.dataUrl,
                                        displayName = receiptData.fileName.ifBlank { pub.advanceReceiptName },
                                        mimeType = receiptData.mimeType.ifBlank { pub.advanceReceiptMime },
                                        uniqueKey = linkedOs.id,
                                    ).getOrNull()
                                    if (stored != null) {
                                        val preserve = if (pub.advanceReceiptEnum == AdvanceReceiptStatus.CONFIRMED) {
                                            AdvanceReceiptStatus.CONFIRMED
                                        } else {
                                            AdvanceReceiptStatus.PENDING_REVIEW
                                        }
                                        repository.attachSyncedAdvanceReceipt(
                                            workOrderId = linkedOs.id,
                                            receiptPath = stored.path,
                                            receiptName = stored.displayName,
                                            receiptMime = stored.mimeType,
                                            preserveStatus = preserve,
                                        ).onSuccess {
                                            repository.deleteAdvanceReceipt(pub.id, "receipt")
                                            if (isReuploadedAfterReject) {
                                                _events.emit("Novo comprovante de sinal enviado por ${linkedOs.clientName} (${linkedOs.osNumber})! Confira na OS.")
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // 3) Sync client-initiated remaining balance payment & receipt (after OS completion)
                        if (pub.finalPaymentAmount > 0.0 && linkedOs.paymentEnum != PaymentStatus.RECEIVED) {
                            val localFinalFileExists = !linkedOs.finalReceiptPath.isNullOrBlank() &&
                                java.io.File(linkedOs.finalReceiptPath).exists()
                            val isPixFinal = pub.finalPaymentMethod.equals("PIX", ignoreCase = true)
                            val finalChanged = kotlin.math.abs(linkedOs.finalPaymentAmount - pub.finalPaymentAmount) > 0.01 ||
                                linkedOs.finalPaymentMethod.orEmpty() != pub.finalPaymentMethod ||
                                linkedOs.finalReceiptStatus != pub.finalReceiptStatus ||
                                linkedOs.finalReceiptName.orEmpty() != pub.finalReceiptName
                            val needsDownloadFinalReceipt = isPixFinal &&
                                pub.finalReceiptEnum == AdvanceReceiptStatus.PENDING_REVIEW &&
                                (!localFinalFileExists || finalChanged)
                            if (finalChanged || needsDownloadFinalReceipt) {
                                val finalKey = "${pub.finalPaymentMethod}|${pub.finalPaymentAmount}|${pub.finalReceiptStatus}|${pub.finalReceiptName}|${pub.updatedAt?.seconds ?: 0L}"
                                if (syncedFinalPaymentByOs[linkedOs.id] != finalKey) {
                                    syncedFinalPaymentByOs[linkedOs.id] = finalKey
                                    val wasRejectedReupload = linkedOs.finalReceiptEnum == AdvanceReceiptStatus.REJECTED &&
                                        pub.finalReceiptEnum == AdvanceReceiptStatus.PENDING_REVIEW
                                    val isFirstClientFinal = linkedOs.finalPaymentAmount <= 0.01 &&
                                        pub.finalReceiptEnum != AdvanceReceiptStatus.CONFIRMED
                                    if (needsDownloadFinalReceipt && appContext != null) {
                                        val receiptData = repository.fetchAdvanceReceipt(pub.id, "final_receipt").getOrNull()
                                        if (receiptData != null) {
                                            val stored = FileStorageHelper.saveDataUrlReceiptToPrivateStorage(
                                                context = appContext,
                                                dataUrl = receiptData.dataUrl,
                                                displayName = receiptData.fileName.ifBlank { pub.finalReceiptName },
                                                mimeType = receiptData.mimeType.ifBlank { pub.finalReceiptMime },
                                                uniqueKey = "final_${linkedOs.id}",
                                            ).getOrNull()
                                            if (stored != null) {
                                                repository.attachSyncedFinalPayment(
                                                    workOrderId = linkedOs.id,
                                                    finalPaymentMethod = pub.finalPaymentMethod,
                                                    finalPaymentAmount = pub.finalPaymentAmount,
                                                    finalReceiptStatus = pub.finalReceiptStatus,
                                                    finalReceiptPath = stored.path,
                                                    finalReceiptName = stored.displayName,
                                                    finalReceiptMime = stored.mimeType,
                                                ).onSuccess {
                                                    repository.deleteAdvanceReceipt(pub.id, "final_receipt")
                                                    if (wasRejectedReupload || isFirstClientFinal) {
                                                        _events.emit("Pagamento restante informado por ${linkedOs.clientName} (${linkedOs.osNumber})! Confira o comprovante na OS.")
                                                    }
                                                }
                                            }
                                        }
                                    } else if (finalChanged) {
                                        repository.attachSyncedFinalPayment(
                                            workOrderId = linkedOs.id,
                                            finalPaymentMethod = pub.finalPaymentMethod,
                                            finalPaymentAmount = pub.finalPaymentAmount,
                                            finalReceiptStatus = pub.finalReceiptStatus,
                                            finalReceiptName = pub.finalReceiptName,
                                            finalReceiptMime = pub.finalReceiptMime,
                                        ).onSuccess {
                                            if (isFirstClientFinal) {
                                                _events.emit("Cliente informou pagamento do restante (${linkedOs.osNumber})! Confirme na OS.")
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // 4) Backfill OS status, completion timestamp, warranty expiry, and paid balance onto publicQuotes/{token}
                        val needsStatusSync = pub.workOrderStatus != linkedOs.status
                        val needsExpirySync = linkedOs.statusEnum == WorkOrderStatus.COMPLETED && pub.warrantyExpiresAt.isNullOrBlank()
                        val needsCompletedMillisSync = linkedOs.statusEnum == WorkOrderStatus.COMPLETED &&
                            linkedOs.completedAtMillis > 0L && pub.completedAtMillis != linkedOs.completedAtMillis
                        val needsPaidSync = kotlin.math.abs(pub.paidAmount - linkedOs.effectivePaidAmount) > 0.01 ||
                            pub.paymentStatus != linkedOs.paymentStatus
                        if (needsStatusSync || needsExpirySync || needsCompletedMillisSync || needsPaidSync) {
                            val syncKey = "${linkedOs.status}|${linkedOs.warrantyExpiresAt.orEmpty()}|${linkedOs.completedAtMillis}|${linkedOs.effectivePaidAmount}|${linkedOs.paymentStatus}"
                            if (syncedPublicWorkOrderKey[pub.id] != syncKey) {
                                syncedPublicWorkOrderKey[pub.id] = syncKey
                                repository.syncPublicWorkOrderState(pub.id, linkedOs, local.warranty)
                            }
                        }
                    }
                }
            }
        }
    }

    fun selectMonth(yearMonth: String) {
        _selectedMonth.value = yearMonth
    }

    fun currentProfile(): UserProfile {
        return (profileState.value as? UiState.Success)?.data
            ?: UserProfile(userId = currentUserId, ownerName = initialDisplayName ?: "Profissional")
    }

    /** Free plan allows up to 3 quotes created in the current month (yyyy-MM). */
    fun quotesUsedThisMonth(): Int {
        val currentMonth = BrazilUtils.currentYearMonth()
        val quotes = (quotesState.value as? UiState.Success)?.data.orEmpty()
        return quotes.count { it.yearMonth == currentMonth }
    }

    fun canCreateNewQuote(): Boolean {
        val profile = currentProfile()
        return profile.isPro || quotesUsedThisMonth() < FREE_PLAN_MONTHLY_QUOTE_LIMIT
    }

    fun canAddClient(): Boolean {
        if (currentProfile().isPro) return true
        val clients = (clientsState.value as? UiState.Success)?.data.orEmpty()
        return clients.size < FREE_PLAN_MAX_CLIENTS
    }

    fun canAddCatalogItem(): Boolean {
        if (currentProfile().isPro) return true
        val items = (catalogState.value as? UiState.Success)?.data.orEmpty()
        return items.size < FREE_PLAN_MAX_CATALOG
    }

    fun techVisitsUsedThisMonth(): Int {
        val parts = BrazilUtils.currentYearMonth().split("-")
        val suffix = if (parts.size == 2) "/${parts[1]}/${parts[0]}" else ""
        val visits = (techVisitsState.value as? UiState.Success)?.data.orEmpty()
        return visits.count { visit ->
            if (suffix.isNotBlank() && visit.scheduledDate.endsWith(suffix)) {
                true
            } else {
                val sec = visit.createdAt?.seconds ?: return@count false
                val ym = java.text.SimpleDateFormat("yyyy-MM", java.util.Locale.US)
                    .format(java.util.Date(sec * 1000L))
                ym == BrazilUtils.currentYearMonth()
            }
        }
    }

    fun canAddTechVisitThisMonth(): Boolean {
        return currentProfile().isPro || techVisitsUsedThisMonth() < FREE_PLAN_MAX_MONTHLY_VISITS
    }

    suspend fun lookupCep(rawCep: String): Result<ViaCepResponse> = ViaCepService.lookup(rawCep)

    fun saveClient(client: Client, onSaved: () -> Unit) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.saveClient(client)
                .onSuccess {
                    _events.emit(if (client.id.isBlank()) "Cliente cadastrado com sucesso!" else "Cliente atualizado!")
                    onSaved()
                }
                .onFailure {
                    _events.emit(it.localizedMessage ?: "Erro ao salvar cliente.")
                }
            _isBusy.value = false
        }
    }

    fun deleteClient(clientId: String) {
        viewModelScope.launch {
            repository.deleteClient(clientId)
                .onSuccess { _events.emit("Cliente removido.") }
                .onFailure { _events.emit(it.localizedMessage ?: "Erro ao excluir cliente.") }
        }
    }

    fun bookedSlotLabels(): List<String> {
        val appts = (appointmentsState.value as? UiState.Success)?.data.orEmpty()
        return appts
            .filter { it.statusEnum != AppointmentStatus.CANCELLED }
            .map { "${it.scheduledDate}_${it.scheduledTime}" }
            .distinct()
    }

    fun saveScheduleConfig(config: ScheduleConfig, onSaved: () -> Unit = {}) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.saveScheduleConfig(config)
                .onSuccess {
                    _events.emit("Configurações da agenda salvas!")
                    onSaved()
                }
                .onFailure { _events.emit(it.localizedMessage ?: "Erro ao salvar agenda.") }
            _isBusy.value = false
        }
    }

    fun saveAppointment(appointment: Appointment, onSaved: () -> Unit = {}) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.saveAppointment(appointment)
                .onSuccess {
                    _events.emit(if (appointment.id.isBlank()) "Horário agendado!" else "Agendamento atualizado!")
                    onSaved()
                }
                .onFailure { _events.emit(it.localizedMessage ?: "Erro ao agendar horário.") }
            _isBusy.value = false
        }
    }

    fun deleteAppointment(appointmentId: String) {
        viewModelScope.launch {
            repository.deleteAppointment(appointmentId)
                .onSuccess { quoteId ->
                    if (!quoteId.isNullOrBlank()) {
                        syncingQuoteIds.remove(quoteId)
                        _events.emit("Horário liberado! O link do cliente voltou para aprovação e novo agendamento.")
                    } else {
                        _events.emit("Agendamento removido e horário liberado.")
                    }
                }
                .onFailure { _events.emit(it.localizedMessage ?: "Erro ao remover agendamento.") }
        }
    }

    fun ensurePublicQuoteLink(
        quote: Quote,
        showMaterialPrices: Boolean = true,
        showTravelFee: Boolean = true,
        showLaborValue: Boolean = true,
        onReady: (token: String, accessCode: String) -> Unit,
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.syncPublicQuoteSnapshot(
                profile = currentProfile(),
                quote = quote,
                scheduleConfig = scheduleConfigState.value,
                bookedSlots = bookedSlotLabels(),
                showMaterialPrices = showMaterialPrices,
                showTravelFee = showTravelFee,
                showLaborValue = showLaborValue,
            ).onSuccess { (token, accessCode) ->
                onReady(token, accessCode)
            }.onFailure {
                _events.emit(it.localizedMessage ?: "Erro ao gerar link público.")
            }
            _isBusy.value = false
        }
    }

    fun respondToPublicQuote(
        quote: Quote,
        approved: Boolean,
        accessCodeAttempt: String,
        scheduledDate: String? = null,
        scheduledTime: String? = null,
        onDone: () -> Unit = {},
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val token = quote.publicToken
            if (!token.isNullOrBlank()) {
                repository.respondToPublicQuote(token, approved, accessCodeAttempt, scheduledDate, scheduledTime)
                    .onSuccess {
                        if (approved) {
                            repository.approveQuoteAndCreateOs(
                                quote,
                                currentProfile().nextOsNumber,
                                scheduledDate ?: BrazilUtils.currentDateBr(),
                                scheduledTime.orEmpty(),
                            ).onSuccess {
                                _events.emit("Aprovação registrada! OS gerada e horário reservado na agenda.")
                                onDone()
                            }.onFailure { _events.emit(it.localizedMessage ?: "Conflito ao reservar horário.") }
                        } else {
                            repository.rejectQuote(quote.id, token)
                            _events.emit("Orçamento marcado como recusado.")
                            onDone()
                        }
                    }
                    .onFailure { _events.emit(it.localizedMessage ?: "Senha inválida ou erro ao responder orçamento.") }
            } else {
                if (approved) {
                    repository.approveQuoteAndCreateOs(
                        quote,
                        currentProfile().nextOsNumber,
                        scheduledDate ?: BrazilUtils.currentDateBr(),
                        scheduledTime.orEmpty(),
                    ).onSuccess {
                        _events.emit("Orçamento aprovado! OS gerada e horário reservado.")
                        onDone()
                    }.onFailure { _events.emit(it.localizedMessage ?: "Erro ao aprovar.") }
                } else {
                    repository.rejectQuote(quote.id)
                    onDone()
                }
            }
            _isBusy.value = false
        }
    }

    fun saveQuote(
        quote: Quote,
        showMaterialPrices: Boolean = true,
        showTravelFee: Boolean = true,
        showLaborValue: Boolean = true,
        onSaved: (String) -> Unit,
    ) {
        viewModelScope.launch {
            if (quote.id.isBlank() && !canCreateNewQuote()) {
                _events.emit("Limite do Plano Grátis atingido ($FREE_PLAN_MONTHLY_QUOTE_LIMIT orçamentos/mês). Ative o Lidaly Pro!")
                return@launch
            }
            _isBusy.value = true
            val nextNum = currentProfile().nextQuoteNumber
            repository.saveQuote(
                quote = quote,
                currentNextQuoteNumber = nextNum,
                profile = currentProfile(),
                scheduleConfig = scheduleConfigState.value,
                bookedSlots = bookedSlotLabels(),
                showMaterialPrices = showMaterialPrices,
                showTravelFee = showTravelFee,
                showLaborValue = showLaborValue,
            )
                .onSuccess { id ->
                    _events.emit(if (quote.id.isBlank()) "Orçamento salvo com sucesso!" else "Orçamento atualizado!")
                    onSaved(id)
                }
                .onFailure { _events.emit(it.localizedMessage ?: "Erro ao salvar orçamento.") }
            _isBusy.value = false
        }
    }

    fun approveQuote(
        quote: Quote,
        scheduledDate: String,
        scheduledTime: String = "",
        onCreatedOs: (String) -> Unit,
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val nextOs = currentProfile().nextOsNumber
            repository.approveQuoteAndCreateOs(quote, nextOs, scheduledDate, scheduledTime)
                .onSuccess { osId ->
                    val code = BrazilUtils.formatOsNumber(nextOs)
                    val timeLabel = if (scheduledTime.isNotBlank()) " às $scheduledTime" else ""
                    _events.emit("Orçamento aprovado! $code agendada para $scheduledDate$timeLabel.")
                    onCreatedOs(osId)
                }
                .onFailure { _events.emit(it.localizedMessage ?: "Erro ao aprovar orçamento.") }
            _isBusy.value = false
        }
    }

    fun rejectQuote(quote: Quote) {
        viewModelScope.launch {
            repository.rejectQuote(quote.id, quote.publicToken)
                .onSuccess { _events.emit("Orçamento marcado como recusado.") }
                .onFailure { _events.emit(it.localizedMessage ?: "Erro ao atualizar orçamento.") }
        }
    }

    fun deleteQuote(quote: Quote) {
        viewModelScope.launch {
            repository.deleteQuote(quote.id, quote.publicToken)
                .onSuccess { _events.emit("Orçamento excluído.") }
                .onFailure { _events.emit(it.localizedMessage ?: "Erro ao excluir orçamento.") }
        }
    }

    fun updateWorkOrder(
        os: WorkOrder,
        status: WorkOrderStatus,
        scheduledDate: String,
        completedDate: String?,
        beforePhotos: List<String>,
        afterPhotos: List<String>,
        signaturePath: String?,
        signatureUnavailableReason: String?,
        finalNotes: String?,
        serviceMode: WorkOrderServiceMode = os.serviceModeEnum,
        onSuccess: () -> Unit = {},
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val linkedQuote = (quotesState.value as? UiState.Success)?.data.orEmpty()
                .firstOrNull { (!os.quoteId.isNullOrBlank() && it.id == os.quoteId) || it.linkedOsId == os.id }
            repository.updateWorkOrderProgress(
                workOrderId = os.id,
                status = status,
                scheduledDate = scheduledDate,
                completedDate = completedDate,
                beforePhotoPaths = beforePhotos,
                afterPhotoPaths = afterPhotos,
                signaturePath = signaturePath,
                signatureUnavailableReason = signatureUnavailableReason,
                finalNotes = finalNotes,
                isAlreadyCompleted = os.statusEnum == WorkOrderStatus.COMPLETED,
                existingWarrantyExpiresAt = os.warrantyExpiresAt,
                existingCompletedDate = os.completedDate,
                existingCompletedAtMillis = os.completedAtMillis,
                currentPaidAmount = os.effectivePaidAmount,
                currentPaymentStatus = os.paymentStatus,
                warrantyTerm = linkedQuote?.warranty.orEmpty(),
                publicToken = linkedQuote?.publicToken,
                serviceMode = serviceMode,
            ).onSuccess {
                _events.emit(
                    if (status == WorkOrderStatus.COMPLETED && os.statusEnum != WorkOrderStatus.COMPLETED) {
                        if (!os.warrantyExpiresAt.isNullOrBlank()) {
                            "${os.osNumber} concluída! Garantia mantida até ${os.warrantyExpiresAt} (não renova)."
                        } else {
                            "${os.osNumber} concluída com sucesso!"
                        }
                    } else {
                        "Ordem de Serviço atualizada!"
                    }
                )
                onSuccess()
            }.onFailure {
                _events.emit(it.localizedMessage ?: "Erro ao atualizar Ordem de Serviço.")
            }
            _isBusy.value = false
        }
    }

    fun autoSaveWorkOrder(
        os: WorkOrder,
        status: WorkOrderStatus,
        scheduledDate: String,
        beforePhotos: List<String>,
        afterPhotos: List<String>,
        signaturePath: String?,
        signatureUnavailableReason: String?,
        finalNotes: String?,
        serviceMode: WorkOrderServiceMode = os.serviceModeEnum,
    ) {
        if (os.statusEnum == WorkOrderStatus.COMPLETED || os.statusEnum == WorkOrderStatus.CANCELLED) return
        if (status == WorkOrderStatus.COMPLETED) return // Completion requires explicit user action
        viewModelScope.launch {
            val linkedQuote = (quotesState.value as? UiState.Success)?.data.orEmpty()
                .firstOrNull { (!os.quoteId.isNullOrBlank() && it.id == os.quoteId) || it.linkedOsId == os.id }
            repository.updateWorkOrderProgress(
                workOrderId = os.id,
                status = status,
                scheduledDate = scheduledDate,
                completedDate = os.completedDate,
                beforePhotoPaths = beforePhotos,
                afterPhotoPaths = afterPhotos,
                signaturePath = signaturePath,
                signatureUnavailableReason = signatureUnavailableReason,
                finalNotes = finalNotes,
                isAlreadyCompleted = false,
                existingWarrantyExpiresAt = os.warrantyExpiresAt,
                existingCompletedDate = os.completedDate,
                existingCompletedAtMillis = os.completedAtMillis,
                currentPaidAmount = os.effectivePaidAmount,
                currentPaymentStatus = os.paymentStatus,
                warrantyTerm = linkedQuote?.warranty.orEmpty(),
                publicToken = linkedQuote?.publicToken,
                serviceMode = serviceMode,
            )
        }
    }

    fun reopenWorkOrderForWarranty(
        os: WorkOrder,
        publicToken: String?,
        onSuccess: () -> Unit = {},
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.reopenWorkOrderForWarranty(os, publicToken)
                .onSuccess {
                    val expiryNote = os.warrantyExpiresAt?.takeIf { it.isNotBlank() }
                        ?.let { " Garantia original mantida até $it." }.orEmpty()
                    _events.emit("${os.osNumber} reaberta para atendimento de garantia.$expiryNote")
                    onSuccess()
                }
                .onFailure {
                    _events.emit(it.localizedMessage ?: "Erro ao reabrir OS para garantia.")
                }
            _isBusy.value = false
        }
    }

    fun releaseOsForReschedule(
        os: WorkOrder,
        onReady: (token: String?, accessCode: String?) -> Unit,
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            lastSyncedRescheduleByOs.remove(os.id)
            val linkedQuote = (quotesState.value as? UiState.Success)?.data.orEmpty()
                .firstOrNull { (!os.quoteId.isNullOrBlank() && it.id == os.quoteId) || it.linkedOsId == os.id }
            repository.releaseOsForClientReschedule(
                os = os,
                linkedQuote = linkedQuote,
                profile = currentProfile(),
                scheduleConfig = scheduleConfigState.value,
                bookedSlots = bookedSlotLabels(),
            ).onSuccess { pair ->
                _events.emit("Horário liberado! Envie o link para ${os.clientName} reagendar.")
                onReady(pair?.first, pair?.second)
            }.onFailure {
                _events.emit(it.localizedMessage ?: "Erro ao liberar reagendamento.")
            }
            _isBusy.value = false
        }
    }

    fun updateWarrantyClaimStatus(
        token: String,
        status: String,
        onSuccess: () -> Unit = {},
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.updateWarrantyClaimStatus(token, status)
                .onSuccess {
                    val label = if (status == "RESOLVED") {
                        repository.deleteWarrantyClaimPhotos(token)
                        "Acionamento marcado como resolvido!"
                    } else {
                        "Acionamento marcado em atendimento!"
                    }
                    _events.emit(label)
                    onSuccess()
                }
                .onFailure {
                    _events.emit(it.localizedMessage ?: "Erro ao atualizar acionamento.")
                }
            _isBusy.value = false
        }
    }

    suspend fun loadWarrantyPhotos(token: String): Result<List<String>> =
        repository.fetchWarrantyClaimPhotos(token)

    suspend fun loadQuoteRequestPhotos(token: String): Result<List<String>> =
        repository.fetchQuoteRequestPhotos(token)

    fun updateQuoteRequestStatus(
        token: String,
        status: String,
        onSuccess: () -> Unit = {},
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.updateQuoteRequestStatus(token, status)
                .onSuccess {
                    val label = if (status == "REJECTED") {
                        repository.deleteQuoteRequestPhotos(token)
                        "Solicitação de orçamento recusada."
                    } else {
                        "Solicitação de orçamento aprovada!"
                    }
                    _events.emit(label)
                    onSuccess()
                }
                .onFailure {
                    _events.emit(it.localizedMessage ?: "Erro ao atualizar solicitação de orçamento.")
                }
            _isBusy.value = false
        }
    }

    fun approveQuoteRequestAndPrepareForm(
        pub: PublicQuote,
        onReady: (savedPhotoPaths: List<String>) -> Unit,
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val savedPaths = mutableListOf<String>()
            if (pub.quoteRequestPhotoCount > 0 && appContext != null) {
                val dataUrls = repository.fetchQuoteRequestPhotos(pub.id).getOrNull().orEmpty()
                dataUrls.take(4).forEachIndexed { idx, dataUrl ->
                    FileStorageHelper.saveDataUrlImageToPrivateStorage(
                        context = appContext,
                        dataUrl = dataUrl,
                        subDir = "quote_requests",
                        uniqueKey = "${pub.id}_${pub.quoteRequestId.orEmpty()}_$idx",
                    ).onSuccess { savedPaths.add(it) }
                }
            }
            repository.updateQuoteRequestStatus(pub.id, "APPROVED")
                .onSuccess {
                    repository.deleteQuoteRequestPhotos(pub.id)
                    _events.emit("Solicitação aprovada! Preencha materiais e valores do orçamento.")
                    onReady(savedPaths)
                }
                .onFailure {
                    _events.emit(it.localizedMessage ?: "Erro ao aprovar solicitação.")
                }
            _isBusy.value = false
        }
    }

    suspend fun loadStandaloneRequestPhotos(requestId: String): Result<List<String>> =
        repository.fetchStandaloneQuoteRequestPhotos(requestId)

    fun updateStandaloneRequestStatus(
        requestId: String,
        status: String,
        onSuccess: () -> Unit = {},
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.updateStandaloneQuoteRequestStatus(requestId, status)
                .onSuccess {
                    val label = if (status == "REJECTED") {
                        repository.deleteStandaloneQuoteRequestPhotos(requestId)
                        "Solicitação recusada."
                    } else {
                        "Solicitação aprovada!"
                    }
                    _events.emit(label)
                    onSuccess()
                }
                .onFailure {
                    _events.emit(it.localizedMessage ?: "Erro ao atualizar solicitação.")
                }
            _isBusy.value = false
        }
    }

    fun approveStandaloneRequestAndPrepareForm(
        req: PublicQuoteRequest,
        existingClients: List<Client>,
        onReady: (clientId: String?, savedPhotoPaths: List<String>) -> Unit,
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val savedPaths = mutableListOf<String>()
            if (req.photoCount > 0 && appContext != null) {
                val dataUrls = repository.fetchStandaloneQuoteRequestPhotos(req.id).getOrNull().orEmpty()
                dataUrls.take(4).forEachIndexed { idx, dataUrl ->
                    FileStorageHelper.saveDataUrlImageToPrivateStorage(
                        context = appContext,
                        dataUrl = dataUrl,
                        subDir = "quote_requests",
                        uniqueKey = "${req.id}_$idx",
                    ).onSuccess { savedPaths.add(it) }
                }
            }

            // Match existing client by phone digits or exact name
            val reqPhoneDigits = BrazilUtils.onlyDigits(req.clientPhone)
            val matchedClient = existingClients.firstOrNull { c ->
                val cDigits = BrazilUtils.onlyDigits(c.phone)
                val phoneMatch = reqPhoneDigits.length >= 8 && cDigits.length >= 8 &&
                    cDigits.takeLast(8) == reqPhoneDigits.takeLast(8)
                val nameMatch = c.fullName.trim().equals(req.clientName.trim(), ignoreCase = true)
                phoneMatch || nameMatch
            }

            var resolvedClientId = matchedClient?.id
            if (resolvedClientId == null && canAddClient()) {
                val safePhone = BrazilUtils.onlyDigits(req.clientPhone).take(11).let {
                    if (it.length >= 10) it else req.clientPhone.trim().padEnd(10, '0').take(20)
                }
                val newClient = Client(
                    fullName = req.clientName.trim().take(120),
                    phone = safePhone,
                    street = req.clientAddress.trim().ifBlank { "Endereço a combinar" }.take(160),
                    notes = "Cadastrado automaticamente via link público",
                )
                repository.saveClient(newClient).onSuccess { newId ->
                    resolvedClientId = newId
                }
            } else if (resolvedClientId == null) {
                _events.emit("Limite de clientes do Plano Grátis atingido — selecione um cliente manualmente.")
            }

            repository.updateStandaloneQuoteRequestStatus(req.id, "APPROVED")
                .onSuccess {
                    repository.deleteStandaloneQuoteRequestPhotos(req.id)
                    _events.emit("Pedido aprovado! Complete os materiais e valores do orçamento.")
                    onReady(resolvedClientId, savedPaths)
                }
                .onFailure {
                    _events.emit(it.localizedMessage ?: "Erro ao aprovar pedido.")
                }
            _isBusy.value = false
        }
    }

    fun registerPayment(os: WorkOrder, amountPaidNow: Double) {
        if (os.statusEnum != WorkOrderStatus.COMPLETED) {
            emitMessage("Conclua a OS antes de registrar o pagamento.")
            return
        }
        if (os.paymentEnum == PaymentStatus.RECEIVED) {
            emitMessage("Pagamento já quitado e não pode ser alterado.")
            return
        }
        viewModelScope.launch {
            val date = BrazilUtils.currentDateBr()
            val linkedQuote = (quotesState.value as? UiState.Success)?.data.orEmpty()
                .firstOrNull { (!os.quoteId.isNullOrBlank() && it.id == os.quoteId) || it.linkedOsId == os.id }
            repository.registerWorkOrderPayment(os, amountPaidNow, date, linkedQuote?.publicToken)
                .onSuccess { status ->
                    val totalPaid = (os.effectivePaidAmount + amountPaidNow).coerceAtMost(os.closedValue)
                    val remaining = (os.closedValue - totalPaid).coerceAtLeast(0.0)
                    if (status == PaymentStatus.RECEIVED) {
                        _events.emit("${os.osNumber} quitada! Pagamento registrado como RECEBIDO.")
                    } else {
                        _events.emit("Pagamento parcial salvo: Pago ${BrazilUtils.formatCurrency(totalPaid)} • Falta ${BrazilUtils.formatCurrency(remaining)}.")
                    }
                }
                .onFailure { _events.emit(it.localizedMessage ?: "Erro ao registrar pagamento.") }
        }
    }

    fun confirmAdvancePayment(os: WorkOrder) {
        viewModelScope.launch {
            _isBusy.value = true
            val linkedQuote = (quotesState.value as? UiState.Success)?.data.orEmpty()
                .firstOrNull { (!os.quoteId.isNullOrBlank() && it.id == os.quoteId) || it.linkedOsId == os.id }
            repository.confirmWorkOrderAdvancePayment(os, linkedQuote?.publicToken)
                .onSuccess { newStatus ->
                    linkedQuote?.publicToken?.takeIf { it.isNotBlank() }?.let { token ->
                        repository.deleteAdvanceReceipt(token, "receipt")
                    }
                    val advStr = BrazilUtils.formatCurrency(os.advancePaymentAmount)
                    val msg = if (newStatus == PaymentStatus.RECEIVED) {
                        "Sinal de $advStr conferido e quitado (${os.osNumber})!"
                    } else {
                        "Sinal de $advStr confirmado em ${os.osNumber}! Saldo restante ficará na conclusão."
                    }
                    _events.emit(msg)
                }
                .onFailure { _events.emit(it.localizedMessage ?: "Erro ao confirmar sinal.") }
            _isBusy.value = false
        }
    }

    fun rejectAdvanceReceipt(os: WorkOrder, onRejected: (token: String?) -> Unit = {}) {
        viewModelScope.launch {
            _isBusy.value = true
            val linkedQuote = (quotesState.value as? UiState.Success)?.data.orEmpty()
                .firstOrNull { (!os.quoteId.isNullOrBlank() && it.id == os.quoteId) || it.linkedOsId == os.id }
            val token = linkedQuote?.publicToken
            syncedAdvanceReceiptByOs.remove(os.id)
            repository.rejectWorkOrderAdvanceReceipt(os, token)
                .onSuccess {
                    token?.takeIf { it.isNotBlank() }?.let { t ->
                        repository.deleteAdvanceReceipt(t, "receipt")
                    }
                    _events.emit("Comprovante recusado. O cliente pode reenviar um comprovante válido pelo link.")
                    onRejected(token)
                }
                .onFailure { _events.emit(it.localizedMessage ?: "Erro ao recusar comprovante.") }
            _isBusy.value = false
        }
    }

    fun confirmFinalPayment(os: WorkOrder) {
        viewModelScope.launch {
            _isBusy.value = true
            val linkedQuote = (quotesState.value as? UiState.Success)?.data.orEmpty()
                .firstOrNull { (!os.quoteId.isNullOrBlank() && it.id == os.quoteId) || it.linkedOsId == os.id }
            repository.confirmWorkOrderFinalPayment(os, linkedQuote?.publicToken)
                .onSuccess { newStatus ->
                    linkedQuote?.publicToken?.takeIf { it.isNotBlank() }?.let { token ->
                        repository.deleteAdvanceReceipt(token, "final_receipt")
                    }
                    val paidNowStr = BrazilUtils.formatCurrency(os.finalPaymentAmount.takeIf { it > 0.0 } ?: os.remainingAmount)
                    val msg = if (newStatus == PaymentStatus.RECEIVED) {
                        "Restante de $paidNowStr confirmado! ${os.osNumber} quitada como RECEBIDO."
                    } else {
                        "Pagamento restante de $paidNowStr confirmado em ${os.osNumber}."
                    }
                    _events.emit(msg)
                }
                .onFailure { _events.emit(it.localizedMessage ?: "Erro ao confirmar pagamento restante.") }
            _isBusy.value = false
        }
    }

    fun rejectFinalReceipt(os: WorkOrder, onRejected: (token: String?) -> Unit = {}) {
        viewModelScope.launch {
            _isBusy.value = true
            val linkedQuote = (quotesState.value as? UiState.Success)?.data.orEmpty()
                .firstOrNull { (!os.quoteId.isNullOrBlank() && it.id == os.quoteId) || it.linkedOsId == os.id }
            val token = linkedQuote?.publicToken
            syncedFinalPaymentByOs.remove(os.id)
            repository.rejectWorkOrderFinalReceipt(os, token)
                .onSuccess {
                    token?.takeIf { it.isNotBlank() }?.let { t ->
                        repository.deleteAdvanceReceipt(t, "final_receipt")
                    }
                    _events.emit("Comprovante do restante recusado. O cliente pode reenviar pelo link.")
                    onRejected(token)
                }
                .onFailure { _events.emit(it.localizedMessage ?: "Erro ao recusar comprovante do restante.") }
            _isBusy.value = false
        }
    }

    fun updateWorkOrderReceipt(
        osId: String,
        receiptPath: String?,
        receiptName: String?,
        receiptMime: String?,
    ) {
        viewModelScope.launch {
            repository.updateWorkOrderReceipt(osId, receiptPath, receiptName, receiptMime)
                .onSuccess {
                    val msg = if (receiptPath.isNullOrBlank()) {
                        "Comprovante removido da OS."
                    } else {
                        "Comprovante anexado à OS!"
                    }
                    _events.emit(msg)
                }
                .onFailure { _events.emit(it.localizedMessage ?: "Erro ao salvar comprovante.") }
        }
    }

    fun deleteWorkOrder(osId: String, onDeleted: () -> Unit) {
        viewModelScope.launch {
            repository.deleteWorkOrder(osId)
                .onSuccess {
                    _events.emit("Ordem de Serviço excluída.")
                    onDeleted()
                }
                .onFailure { _events.emit(it.localizedMessage ?: "Erro ao excluir OS.") }
        }
    }

    fun updateWorkOrderMaintenanceDate(osId: String, nextDate: String?) {
        viewModelScope.launch {
            repository.updateWorkOrderMaintenanceDate(osId, nextDate)
                .onSuccess {
                    val msg = if (nextDate.isNullOrBlank()) {
                        "Lembrete de retorno removido."
                    } else {
                        "Retorno / manutenção agendado para $nextDate!"
                    }
                    _events.emit(msg)
                }
                .onFailure { _events.emit(it.localizedMessage ?: "Erro ao salvar retorno.") }
        }
    }

    fun saveExpense(expense: Expense, onSaved: () -> Unit = {}) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.saveExpense(expense)
                .onSuccess {
                    _events.emit(if (expense.id.isBlank()) "Despesa registrada!" else "Despesa atualizada!")
                    onSaved()
                }
                .onFailure { _events.emit(it.localizedMessage ?: "Erro ao salvar despesa.") }
            _isBusy.value = false
        }
    }

    fun deleteExpense(expenseId: String) {
        viewModelScope.launch {
            repository.deleteExpense(expenseId)
                .onSuccess { _events.emit("Despesa removida.") }
                .onFailure { _events.emit(it.localizedMessage ?: "Erro ao excluir despesa.") }
        }
    }

    fun saveCatalogItem(item: CatalogMaterial, onSaved: () -> Unit = {}) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.saveCatalogItem(item)
                .onSuccess {
                    _events.emit(if (item.id.isBlank()) "Material salvo no catálogo!" else "Material atualizado!")
                    onSaved()
                }
                .onFailure { _events.emit(it.localizedMessage ?: "Erro ao salvar material.") }
            _isBusy.value = false
        }
    }

    fun deleteCatalogItem(itemId: String) {
        viewModelScope.launch {
            repository.deleteCatalogItem(itemId)
                .onSuccess { _events.emit("Material removido do catálogo.") }
                .onFailure { _events.emit(it.localizedMessage ?: "Erro ao remover material.") }
        }
    }

    fun saveTechVisit(visit: TechVisit, onSaved: () -> Unit = {}) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.saveTechVisit(visit)
                .onSuccess {
                    _events.emit(if (visit.id.isBlank()) "Visita técnica agendada!" else "Visita técnica atualizada!")
                    onSaved()
                }
                .onFailure { _events.emit(it.localizedMessage ?: "Erro ao salvar visita técnica.") }
            _isBusy.value = false
        }
    }

    fun deleteTechVisit(visitId: String) {
        viewModelScope.launch {
            repository.deleteTechVisit(visitId)
                .onSuccess { _events.emit("Visita técnica excluída.") }
                .onFailure { _events.emit(it.localizedMessage ?: "Erro ao excluir visita.") }
        }
    }

    fun updateProfile(
        businessName: String,
        ownerName: String,
        trade: String,
        document: String,
        phone: String,
        address: String,
        pixKey: String,
        pixKeyType: String,
        plan: PlanType,
        logoPath: String?,
        sectors: List<String>? = null,
        onSaved: () -> Unit = {},
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.updateProfile(
                businessName = businessName,
                ownerName = ownerName,
                trade = trade,
                document = document,
                phone = phone,
                address = address,
                pixKey = pixKey,
                pixKeyType = pixKeyType,
                plan = plan,
                logoPath = logoPath,
                sectors = sectors,
            )
                .onSuccess {
                    _events.emit("Perfil salvo com sucesso!")
                    onSaved()
                }
                .onFailure { _events.emit(it.localizedMessage ?: "Erro ao salvar perfil.") }
            _isBusy.value = false
        }
    }

    fun completeOnboarding(
        businessName: String,
        ownerName: String,
        phone: String,
        address: String,
        sectors: List<String>,
        logoPath: String?,
        onSaved: () -> Unit = {},
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.completeOnboarding(
                businessName = businessName,
                ownerName = ownerName,
                phone = phone,
                address = address,
                sectors = sectors,
                logoPath = logoPath,
            )
                .onSuccess {
                    _events.emit("Configuração inicial concluída! Bem-vindo ao Lidaly.")
                    onSaved()
                }
                .onFailure { _events.emit(it.localizedMessage ?: "Erro ao salvar cadastro inicial.") }
            _isBusy.value = false
        }
    }

    fun syncPlaySubscriptionActive(email: String) {
        val loaded = (profileState.value as? UiState.Success)?.data ?: return
        val cleanEmail = email.trim().ifBlank { loaded.subscriptionEmail }
        if (loaded.planType == PlanType.PRO && loaded.subscriptionExpiresAt.isBlank() && loaded.subscriptionEmail == cleanEmail) {
            return
        }
        viewModelScope.launch {
            repository.updateSubscription(
                plan = PlanType.PRO,
                subscriptionEmail = cleanEmail,
                subscriptionExpiresAt = "",
                trialUsed = true,
            ).onFailure {
                Log.w(TAG, "Falha ao sincronizar plano PRO: ${it.message}")
            }
        }
    }

    fun syncPlaySubscriptionInactive(email: String = "") {
        val loaded = (profileState.value as? UiState.Success)?.data ?: return
        if (loaded.planType != PlanType.PRO) return
        val cleanEmail = email.trim().ifBlank { loaded.subscriptionEmail }
        viewModelScope.launch {
            repository.updateSubscription(
                plan = PlanType.FREE,
                subscriptionEmail = cleanEmail,
                subscriptionExpiresAt = "",
                trialUsed = loaded.trialUsed,
            ).onFailure {
                Log.w(TAG, "Falha ao sincronizar retorno ao plano grátis: ${it.message}")
            }
        }
    }

    fun deleteAccountCompletely(
        onReauthRequested: suspend () -> Result<Unit>,
        onBeforeSignOutCleanup: suspend () -> Unit,
        onComplete: () -> Unit,
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            try {
                val reauth = onReauthRequested()
                if (reauth.isFailure) {
                    _events.emit(reauth.exceptionOrNull()?.localizedMessage ?: "Confirme sua conta Google para excluir.")
                    return@launch
                }

                val cloudDelete = repository.deleteAllUserCloudData()
                if (cloudDelete.isFailure) {
                    _events.emit(
                        cloudDelete.exceptionOrNull()?.localizedMessage
                            ?: "Erro ao remover dados na nuvem. Tente novamente."
                    )
                    return@launch
                }

                onBeforeSignOutCleanup()

                val user = Firebase.auth.currentUser
                if (user != null) {
                    user.delete().await()
                }
                onComplete()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _events.emit(e.localizedMessage ?: "Erro ao excluir conta. Tente novamente.")
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun cleanupProcessedCloudMedia(
        manual: Boolean = false,
        onComplete: (deletedCount: Int) -> Unit = {},
    ) {
        viewModelScope.launch {
            var deletedCount = 0
            val quotes = (quotesState.value as? UiState.Success)?.data.orEmpty()
            val workOrders = (workOrdersState.value as? UiState.Success)?.data.orEmpty()
            val osById = workOrders.associateBy { it.id }
            val osByQuoteId = workOrders.filter { !it.quoteId.isNullOrBlank() }.associateBy { it.quoteId!! }
            val quotesById = quotes.associateBy { it.id }

            publicQuoteRequestsState.value.forEach { req ->
                if ((req.status == "APPROVED" || req.status == "REJECTED") && req.photoCount > 0) {
                    val key = "standalone_${req.id}_${req.status}"
                    if (manual || cleanedCloudKeys.add(key)) {
                        deletedCount += repository.deleteStandaloneQuoteRequestPhotos(req.id).getOrDefault(0)
                    }
                }
            }

            publicQuotesState.value.forEach { pub ->
                val qStatus = pub.quoteRequestStatus.orEmpty()
                if ((qStatus == "APPROVED" || qStatus == "REJECTED") && pub.quoteRequestPhotoCount > 0) {
                    val key = "qr_${pub.id}_${pub.quoteRequestId.orEmpty()}_$qStatus"
                    if (manual || cleanedCloudKeys.add(key)) {
                        deletedCount += repository.deleteQuoteRequestPhotos(pub.id).getOrDefault(0)
                    }
                }
                if (pub.warrantyClaimStatus == "RESOLVED" && pub.warrantyClaimPhotoCount > 0) {
                    val key = "wc_${pub.id}_${pub.warrantyClaimId.orEmpty()}"
                    if (manual || cleanedCloudKeys.add(key)) {
                        deletedCount += repository.deleteWarrantyClaimPhotos(pub.id).getOrDefault(0)
                    }
                }

                val linkedQuote = quotesById[pub.quoteId]
                val linkedOs = linkedQuote?.linkedOsId?.takeIf { it.isNotBlank() }?.let { osById[it] }
                    ?: osByQuoteId[pub.quoteId]

                val advanceProcessed = pub.advanceReceiptEnum == AdvanceReceiptStatus.CONFIRMED ||
                    pub.advanceReceiptEnum == AdvanceReceiptStatus.REJECTED ||
                    (linkedOs != null && !linkedOs.paymentReceiptPath.isNullOrBlank() &&
                        java.io.File(linkedOs.paymentReceiptPath).exists())
                if (pub.advancePaymentAmount > 0.0 && advanceProcessed) {
                    val key = "adv_${pub.id}_${pub.advanceReceiptStatus}_${pub.advanceReceiptName}"
                    if (manual || cleanedCloudKeys.add(key)) {
                        if (repository.deleteAdvanceReceipt(pub.id, "receipt").getOrDefault(false)) {
                            deletedCount++
                        }
                    }
                }

                val finalProcessed = pub.finalReceiptEnum == AdvanceReceiptStatus.CONFIRMED ||
                    pub.finalReceiptEnum == AdvanceReceiptStatus.REJECTED ||
                    (linkedOs != null && !linkedOs.finalReceiptPath.isNullOrBlank() &&
                        java.io.File(linkedOs.finalReceiptPath).exists())
                if (pub.finalPaymentAmount > 0.0 && finalProcessed) {
                    val key = "fin_${pub.id}_${pub.finalReceiptStatus}_${pub.finalReceiptName}"
                    if (manual || cleanedCloudKeys.add(key)) {
                        if (repository.deleteAdvanceReceipt(pub.id, "final_receipt").getOrDefault(false)) {
                            deletedCount++
                        }
                    }
                }
            }

            if (manual) {
                if (deletedCount > 0) {
                    _events.emit("Limpeza concluída: $deletedCount arquivo(s) temporário(s) removido(s) da nuvem.")
                } else {
                    _events.emit("A nuvem já está limpa! Nenhum arquivo temporário pendente.")
                }
            }
            onComplete(deletedCount)
        }
    }

    fun emitMessage(msg: String) {
        viewModelScope.launch { _events.emit(msg) }
    }

    companion object {
        private const val TAG = "MainVM"
        private const val STOP_TIMEOUT_MILLIS = 5000L
        const val FREE_PLAN_MONTHLY_QUOTE_LIMIT = 3
        const val FREE_PLAN_MAX_CLIENTS = 5
        const val FREE_PLAN_MAX_CATALOG = 5
        const val FREE_PLAN_MAX_MONTHLY_VISITS = 2
        const val TRIAL_DURATION_DAYS = 7
        const val MONTHLY_DURATION_DAYS = 30
        const val PRO_MONTHLY_PRICE_LABEL = "R$ 29,90/mês"
    }
}
