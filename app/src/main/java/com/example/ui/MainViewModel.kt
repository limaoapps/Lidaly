package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AppRepository
import com.example.data.Appointment
import com.example.data.AppointmentStatus
import com.example.data.CatalogMaterial
import com.example.data.Client
import com.example.data.FinanceSummary
import com.example.data.PaymentStatus
import com.example.data.PlanType
import com.example.data.PublicQuote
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
import com.example.data.WorkOrderStatus
import com.example.util.BrazilUtils
import com.google.firebase.firestore.FirebaseFirestoreException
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

    val publicQuotesState: StateFlow<List<PublicQuote>> =
        repository.observePublicQuotesForOwner(currentUserId)
            .catch { emit(emptyList()) }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = emptyList(),
            )

    private val syncingQuoteIds = mutableSetOf<String>()

    val financeSummary: StateFlow<FinanceSummary> = combine(
        _selectedMonth,
        workOrdersState,
        quotesState,
    ) { month, ordersState, qState ->
        val orders = (ordersState as? UiState.Success)?.data.orEmpty()
        val quotes = (qState as? UiState.Success)?.data.orEmpty()
        val ordersInMonth = orders.filter { it.yearMonth == month }
        val nonCancelled = ordersInMonth.filter { it.statusEnum != WorkOrderStatus.CANCELLED }
        val completed = nonCancelled.filter { it.statusEnum == WorkOrderStatus.COMPLETED }
        val received = nonCancelled.filter { it.paymentEnum == PaymentStatus.RECEIVED }.sumOf { it.closedValue }
        val toReceive = nonCancelled.filter { it.paymentEnum == PaymentStatus.PENDING }.sumOf { it.closedValue }
        val pendingQuotes = quotes.filter { it.statusEnum == QuoteStatus.PENDING }.sumOf { it.totalValue }
        FinanceSummary(
            selectedMonth = month,
            completedCount = completed.size,
            totalBilled = nonCancelled.sumOf { it.closedValue },
            pendingQuotesTotal = pendingQuotes,
            receivedTotal = received,
            toReceiveTotal = toReceive,
            ordersInMonth = ordersInMonth,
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
        // Auto-sync external client approvals/rejections made through public quote links
        viewModelScope.launch {
            combine(publicQuotesState, quotesState) { pubs, qState ->
                pubs to (qState as? UiState.Success)?.data.orEmpty()
            }.collect { (pubs, quotes) ->
                val quotesById = quotes.associateBy { it.id }
                pubs.forEach { pub ->
                    val local = quotesById[pub.quoteId] ?: return@forEach
                    if (local.statusEnum == QuoteStatus.PENDING &&
                        pub.statusEnum != QuoteStatus.PENDING &&
                        syncingQuoteIds.add(local.id)
                    ) {
                        if (pub.statusEnum == QuoteStatus.APPROVED) {
                            val d = pub.scheduledDate?.takeIf { it.isNotBlank() } ?: BrazilUtils.currentDateBr()
                            val t = pub.scheduledTime.orEmpty()
                            repository.approveQuoteAndCreateOs(local, currentProfile().nextOsNumber, d, t)
                                .onSuccess {
                                    val timeLabel = if (t.isNotBlank()) " às $t" else ""
                                    _events.emit("${local.displayCode} aprovado pelo cliente para $d$timeLabel! OS gerada automaticamente.")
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

    /** Free plan allows up to 1 quote created in the current month (yyyy-MM). */
    fun quotesUsedThisMonth(): Int {
        val currentMonth = BrazilUtils.currentYearMonth()
        val quotes = (quotesState.value as? UiState.Success)?.data.orEmpty()
        return quotes.count { it.yearMonth == currentMonth }
    }

    fun canCreateNewQuote(): Boolean {
        val profile = currentProfile()
        return profile.isPro || quotesUsedThisMonth() < FREE_PLAN_MONTHLY_QUOTE_LIMIT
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
                .onSuccess { _events.emit("Agendamento removido.") }
                .onFailure { _events.emit(it.localizedMessage ?: "Erro ao remover agendamento.") }
        }
    }

    fun ensurePublicQuoteLink(quote: Quote, onReady: (token: String, accessCode: String) -> Unit) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.syncPublicQuoteSnapshot(
                profile = currentProfile(),
                quote = quote,
                scheduleConfig = scheduleConfigState.value,
                bookedSlots = bookedSlotLabels(),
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

    fun saveQuote(quote: Quote, onSaved: (String) -> Unit) {
        viewModelScope.launch {
            if (quote.id.isBlank() && !canCreateNewQuote()) {
                _events.emit("Limite do Plano Grátis atingido (1 orçamento/mês). Ative o Plano Pro!")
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
        onSuccess: () -> Unit = {},
    ) {
        viewModelScope.launch {
            _isBusy.value = true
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
            ).onSuccess {
                _events.emit(
                    if (status == WorkOrderStatus.COMPLETED && os.statusEnum != WorkOrderStatus.COMPLETED) {
                        "${os.osNumber} concluída com sucesso!"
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

    fun togglePaymentStatus(os: WorkOrder) {
        if (os.paymentEnum == PaymentStatus.RECEIVED) {
            emitMessage("Pagamento já registrado como RECEBIDO e não pode ser alterado.")
            return
        }
        viewModelScope.launch {
            val date = BrazilUtils.currentDateBr()
            repository.updateWorkOrderPayment(os.id, PaymentStatus.RECEIVED, date)
                .onSuccess {
                    _events.emit("Pagamento da ${os.osNumber} registrado como RECEBIDO!")
                }
                .onFailure { _events.emit(it.localizedMessage ?: "Erro ao atualizar pagamento.") }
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
        plan: PlanType,
        logoPath: String?,
        onSaved: () -> Unit = {},
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.updateProfile(businessName, ownerName, trade, document, phone, plan, logoPath)
                .onSuccess {
                    _events.emit("Perfil salvo com sucesso!")
                    onSaved()
                }
                .onFailure { _events.emit(it.localizedMessage ?: "Erro ao salvar perfil.") }
            _isBusy.value = false
        }
    }

    fun activateProPlan() {
        val p = currentProfile()
        updateProfile(
            businessName = p.businessName,
            ownerName = p.ownerName,
            trade = p.trade,
            document = p.document,
            phone = p.phone,
            plan = PlanType.PRO,
            logoPath = p.logoPath,
        ) {
            viewModelScope.launch { _events.emit("Plano Pro ativado! Orçamentos ilimitados e logo própria liberados.") }
        }
    }

    fun switchToFreePlan() {
        val p = currentProfile()
        updateProfile(
            businessName = p.businessName,
            ownerName = p.ownerName,
            trade = p.trade,
            document = p.document,
            phone = p.phone,
            plan = PlanType.FREE,
            logoPath = p.logoPath,
        )
    }

    fun emitMessage(msg: String) {
        viewModelScope.launch { _events.emit(msg) }
    }

    companion object {
        private const val TAG = "MainVM"
        private const val STOP_TIMEOUT_MILLIS = 5000L
        const val FREE_PLAN_MONTHLY_QUOTE_LIMIT = 1
    }
}
