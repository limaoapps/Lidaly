package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class PlanType(val label: String) {
    FREE("Plano Grátis"),
    PRO("Plano Pro");

    companion object {
        fun fromRaw(raw: String?): PlanType =
            entries.firstOrNull { it.name == raw } ?: FREE
    }
}

enum class QuoteStatus(val label: String) {
    PENDING("Aguardando"),
    APPROVED("Aprovado"),
    REJECTED("Recusado");

    companion object {
        fun fromRaw(raw: String?): QuoteStatus =
            entries.firstOrNull { it.name == raw } ?: PENDING
    }
}

enum class WorkOrderStatus(val label: String) {
    SCHEDULED("Agendado"),
    IN_PROGRESS("Em andamento"),
    WAITING_MATERIAL("Aguardando material"),
    COMPLETED("Concluído"),
    CANCELLED("Cancelado");

    companion object {
        fun fromRaw(raw: String?): WorkOrderStatus =
            entries.firstOrNull { it.name == raw } ?: SCHEDULED
    }
}

enum class PaymentStatus(val label: String) {
    PENDING("A receber"),
    PARTIAL("Parcial"),
    RECEIVED("Recebido");

    companion object {
        fun fromRaw(raw: String?): PaymentStatus =
            entries.firstOrNull { it.name == raw } ?: PENDING
    }
}

enum class AdvanceReceiptStatus(val label: String) {
    NONE(""),
    PENDING_REVIEW("Conferir sinal"),
    CONFIRMED("Sinal confirmado"),
    REJECTED("Comprovante recusado");

    companion object {
        fun fromRaw(raw: String?): AdvanceReceiptStatus =
            entries.firstOrNull { it.name == raw } ?: NONE
    }
}

enum class AppointmentStatus(val label: String) {
    SCHEDULED("Agendado"),
    COMPLETED("Concluído"),
    CANCELLED("Cancelado");

    companion object {
        fun fromRaw(raw: String?): AppointmentStatus =
            entries.firstOrNull { it.name == raw } ?: SCHEDULED
    }
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val businessName: String = "",
    val ownerName: String = "",
    val trade: String = "Prestador de Serviços",
    val document: String = "",
    val phone: String = "",
    val address: String = "",
    val sectors: List<String> = emptyList(),
    val onboardingCompleted: Boolean = false,
    val publicSlug: String = "",
    val pixKey: String = "",
    val pixKeyType: String = "",
    val plan: String = PlanType.FREE.name,
    val subscriptionEmail: String = "",
    val subscriptionExpiresAt: String = "", // ISO yyyy-MM-dd
    val trialUsed: Boolean = false,
    val logoPath: String? = null,
    val nextOsNumber: Long = 1L,
    val nextQuoteNumber: Long = 1L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val planType: PlanType get() = PlanType.fromRaw(plan)
    val subscriptionExpired: Boolean
        get() {
            if (subscriptionExpiresAt.isBlank()) return false
            return try {
                val fmt = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).apply { isLenient = false }
                val exp = fmt.parse(subscriptionExpiresAt.trim()) ?: return false
                val endCal = java.util.Calendar.getInstance().apply {
                    time = exp
                    set(java.util.Calendar.HOUR_OF_DAY, 23)
                    set(java.util.Calendar.MINUTE, 59)
                    set(java.util.Calendar.SECOND, 59)
                }
                System.currentTimeMillis() > endCal.timeInMillis
            } catch (_: Exception) {
                false
            }
        }
    val isPro: Boolean get() = planType == PlanType.PRO && !subscriptionExpired
    val subscriptionExpiresBr: String
        get() {
            val parts = subscriptionExpiresAt.trim().split("-")
            return if (parts.size == 3) "${parts[2]}/${parts[1]}/${parts[0]}" else subscriptionExpiresAt
        }
    val subscriptionRemainingDays: Int
        get() {
            if (subscriptionExpiresAt.isBlank()) return -1
            return try {
                val fmt = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).apply { isLenient = false }
                val exp = fmt.parse(subscriptionExpiresAt.trim()) ?: return -1
                val today = java.util.Calendar.getInstance().apply {
                    set(java.util.Calendar.HOUR_OF_DAY, 0)
                    set(java.util.Calendar.MINUTE, 0)
                    set(java.util.Calendar.SECOND, 0)
                    set(java.util.Calendar.MILLISECOND, 0)
                }
                val diff = exp.time - today.timeInMillis
                (diff / 86_400_000L).toInt().coerceAtLeast(0)
            } catch (_: Exception) {
                -1
            }
        }
}

enum class ClientType(val label: String, val shortLabel: String) {
    PF("Pessoa Física", "PF"),
    PJ("Pessoa Jurídica", "PJ");

    companion object {
        fun fromRaw(raw: String?): ClientType =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: PF
    }
}

@Keep
@IgnoreExtraProperties
data class Client(
    @DocumentId val id: String = "",
    val userId: String = "",
    val clientType: String = ClientType.PF.name,
    val fullName: String = "",
    val tradeName: String = "",
    val cpf: String = "",
    val stateRegistration: String = "",
    val contactPerson: String = "",
    val phone: String = "",
    val secondaryPhone: String = "",
    val cep: String = "",
    val street: String = "",
    val number: String = "",
    val neighborhood: String = "",
    val city: String = "",
    val state: String = "",
    val email: String = "",
    val photoPath: String? = null,
    val notes: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    fun clientTypeEnum(): ClientType = ClientType.fromRaw(clientType)

    fun isPjClient(): Boolean = clientTypeEnum() == ClientType.PJ

    fun displayName(): String =
        if (isPjClient() && tradeName.isNotBlank()) tradeName.trim() else fullName.trim()

    fun documentTag(): String =
        if (cpf.isNotBlank()) com.example.util.BrazilUtils.documentLabel(cpf)
        else if (isPjClient()) "CNPJ" else "CPF"

    fun formattedDocument(): String =
        if (cpf.isNotBlank()) com.example.util.BrazilUtils.formatDocument(cpf) else ""

    fun formattedAddress(): String = buildString {
        append(street.trim())
        if (number.isNotBlank()) append(", ${number.trim()}")
        if (neighborhood.isNotBlank()) append(" - ${neighborhood.trim()}")
        if (city.isNotBlank()) append(", ${city.trim()}")
        if (state.isNotBlank()) append("/${state.trim().uppercase()}")
    }.ifBlank { "Endereço não informado" }
}

enum class TechVisitStatus(val label: String) {
    SCHEDULED("Agendada"),
    DONE("Realizada"),
    CONVERTED("Virou orçamento"),
    CANCELLED("Cancelada");

    companion object {
        fun fromRaw(raw: String?): TechVisitStatus =
            entries.firstOrNull { it.name == raw } ?: SCHEDULED
    }
}

@Keep
@IgnoreExtraProperties
data class CatalogMaterial(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val unit: String = "un",
    val unitPrice: Double = 0.0,
    val category: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class TechVisit(
    @DocumentId val id: String = "",
    val userId: String = "",
    val clientId: String = "",
    val clientName: String = "",
    val clientPhone: String = "",
    val clientAddress: String = "",
    val scheduledDate: String = "",
    val scheduledTime: String = "",
    val visitFee: Double = 0.0,
    val notes: String? = null,
    val findings: String? = null,
    val actionsTaken: String? = null,
    val status: String = TechVisitStatus.SCHEDULED.name,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val statusEnum: TechVisitStatus get() = TechVisitStatus.fromRaw(status)
}

@Keep
@IgnoreExtraProperties
data class ScheduleConfig(
    @DocumentId val id: String = "default",
    val userId: String = "",
    // Calendar.DAY_OF_WEEK values: 1=Sun, 2=Mon, 3=Tue, 4=Wed, 5=Thu, 6=Fri, 7=Sat
    val workDays: List<Int> = listOf(2, 3, 4, 5, 6, 7, 1),
    val startHour: Int = 8,
    val endHour: Int = 18,
    val slotIntervalMinutes: Int = 60,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    fun generateSlots(): List<String> {
        val interval = slotIntervalMinutes.coerceIn(30, 120)
        val startMin = (startHour.coerceIn(0, 22)) * 60
        val endMin = (endHour.coerceIn(startHour + 1, 23)) * 60
        val list = mutableListOf<String>()
        var m = startMin
        while (m < endMin) {
            val h = m / 60
            val min = m % 60
            list.add(String.format("%02d:%02d", h, min))
            m += interval
        }
        return list
    }
}

@Keep
@IgnoreExtraProperties
data class Appointment(
    @DocumentId val id: String = "",
    val userId: String = "",
    val slotKey: String = "", // yyyy-MM-dd_HHmm
    val clientId: String = "",
    val clientName: String = "",
    val clientPhone: String = "",
    val clientAddress: String = "",
    val serviceType: String = "",
    val scheduledDate: String = "", // dd/MM/yyyy
    val scheduledTime: String = "", // HH:mm
    val quoteId: String? = null,
    val workOrderId: String? = null,
    val osNumber: String? = null,
    val notes: String? = null,
    val status: String = AppointmentStatus.SCHEDULED.name,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val statusEnum: AppointmentStatus get() = AppointmentStatus.fromRaw(status)
}

@Keep
@IgnoreExtraProperties
data class QuoteMaterialItem(
    val name: String = "",
    val unit: String = "un",
    val quantity: Double = 1.0,
    val unitPrice: Double = 0.0,
) {
    val subtotal: Double get() = (quantity * unitPrice).coerceAtLeast(0.0)
}

@Keep
@IgnoreExtraProperties
data class Quote(
    @DocumentId val id: String = "",
    val userId: String = "",
    val quoteNumber: Long = 1L,
    val clientId: String = "",
    val clientName: String = "",
    val clientCpf: String = "",
    val clientPhone: String = "",
    val clientAddress: String = "",
    val serviceType: String = "",
    val description: String = "",
    val materials: String = "",
    val materialsTotal: Double = 0.0,
    val materialItems: List<QuoteMaterialItem> = emptyList(),
    val laborValue: Double = 0.0,
    val travelFee: Double = 0.0,
    val totalValue: Double = 0.0,
    val executionTerm: String = "",
    val warranty: String = "",
    val status: String = QuoteStatus.PENDING.name,
    val yearMonth: String = "",
    val linkedOsId: String? = null,
    val linkedOsNumber: String? = null,
    val publicToken: String? = null,
    val accessCode: String? = null,
    val scheduledDate: String? = null,
    val scheduledTime: String? = null,
    val requestPhotoPaths: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val statusEnum: QuoteStatus get() = QuoteStatus.fromRaw(status)
    val displayCode: String get() = "ORC #${quoteNumber.toString().padStart(4, '0')}"
}

@Keep
@IgnoreExtraProperties
data class PublicQuote(
    @DocumentId val id: String = "",
    val ownerUid: String = "",
    val quoteId: String = "",
    val quoteNumber: Long = 1L,
    val businessName: String = "",
    val businessTrade: String = "",
    val businessPhone: String = "",
    val clientName: String = "",
    val serviceType: String = "",
    val description: String = "",
    val materials: String = "",
    val materialsTotal: Double = 0.0,
    val laborValue: Double = 0.0,
    val travelFee: Double = 0.0,
    val totalValue: Double = 0.0,
    val executionTerm: String = "",
    val warranty: String = "",
    val status: String = QuoteStatus.PENDING.name,
    val scheduledDate: String? = null,
    val scheduledTime: String? = null,
    val workDays: List<Int> = listOf(2, 3, 4, 5, 6, 7, 1),
    val startHour: Int = 8,
    val endHour: Int = 18,
    val slotIntervalMinutes: Int = 60,
    val bookedSlots: List<String> = emptyList(),
    val accessCodeHash: String = "",
    val showMaterialPrices: Boolean = true,
    val showTravelFee: Boolean = true,
    val showLaborValue: Boolean = true,
    val workOrderStatus: String? = null,
    val completedDate: String? = null,
    val completedAtMillis: Long = 0L,
    val warrantyExpiresAt: String? = null,
    val rescheduleUnlocked: Boolean = false,
    val warrantyClaimStatus: String? = null,
    val warrantyClaimId: String? = null,
    val warrantyClaimDescription: String? = null,
    val warrantyClaimDate: String? = null,
    val warrantyClaimPhotoCount: Int = 0,
    val businessPixKey: String = "",
    val businessPixKeyType: String = "",
    val advancePaymentPercent: Int = 0,
    val advancePaymentAmount: Double = 0.0,
    val advancePaymentMethod: String = "",
    val advanceReceiptStatus: String = "",
    val advanceReceiptName: String = "",
    val advanceReceiptMime: String = "",
    val paidAmount: Double = 0.0,
    val paymentStatus: String = PaymentStatus.PENDING.name,
    val finalPaymentMethod: String = "",
    val finalPaymentAmount: Double = 0.0,
    val finalReceiptStatus: String = "",
    val finalReceiptName: String = "",
    val finalReceiptMime: String = "",
    val businessSectors: List<String> = emptyList(),
    val quoteRequestStatus: String? = null,
    val quoteRequestId: String? = null,
    val quoteRequestTitle: String? = null,
    val quoteRequestSector: String? = null,
    val quoteRequestDescription: String? = null,
    val quoteRequestDate: String? = null,
    val quoteRequestPhotoCount: Int = 0,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val statusEnum: QuoteStatus get() = QuoteStatus.fromRaw(status)
    val displayCode: String get() = "ORC #${quoteNumber.toString().padStart(4, '0')}"
    val hasActiveWarrantyClaim: Boolean
        get() = warrantyClaimStatus == "OPEN" || warrantyClaimStatus == "IN_PROGRESS"
    val hasOpenQuoteRequest: Boolean
        get() = quoteRequestStatus == "OPEN"
    val advanceReceiptEnum: AdvanceReceiptStatus get() = AdvanceReceiptStatus.fromRaw(advanceReceiptStatus)
    val finalReceiptEnum: AdvanceReceiptStatus get() = AdvanceReceiptStatus.fromRaw(finalReceiptStatus)
}

enum class WorkOrderServiceMode(val label: String) {
    PREVENTIVE("Preventiva / Manutenção"),
    INSTALLATION("Instalação Nova");

    companion object {
        fun fromRaw(raw: String?): WorkOrderServiceMode =
            entries.firstOrNull { it.name == raw } ?: PREVENTIVE
    }
}

@Keep
@IgnoreExtraProperties
data class WorkOrder(
    @DocumentId val id: String = "",
    val userId: String = "",
    val osNumber: String = "OS #0001",
    val osSequence: Long = 1L,
    val quoteId: String? = null,
    val clientId: String = "",
    val clientName: String = "",
    val clientPhone: String = "",
    val clientAddress: String = "",
    val serviceType: String = "",
    val description: String = "",
    val closedValue: Double = 0.0,
    val scheduledDate: String = "",
    val scheduledTime: String? = null,
    val completedDate: String? = null,
    val completedAtMillis: Long = 0L,
    val warrantyExpiresAt: String? = null,
    val yearMonth: String = "",
    val status: String = WorkOrderStatus.SCHEDULED.name,
    val paymentStatus: String = PaymentStatus.PENDING.name,
    val paidAmount: Double = 0.0,
    val paymentDate: String? = null,
    val advancePaymentPercent: Int = 0,
    val advancePaymentAmount: Double = 0.0,
    val advancePaymentMethod: String? = null,
    val advanceReceiptStatus: String = "",
    val paymentReceiptPath: String? = null,
    val paymentReceiptName: String? = null,
    val paymentReceiptMime: String? = null,
    val finalPaymentMethod: String? = null,
    val finalPaymentAmount: Double = 0.0,
    val finalReceiptStatus: String = "",
    val finalReceiptPath: String? = null,
    val finalReceiptName: String? = null,
    val finalReceiptMime: String? = null,
    val serviceMode: String = WorkOrderServiceMode.PREVENTIVE.name,
    val beforePhotoPaths: List<String> = emptyList(),
    val afterPhotoPaths: List<String> = emptyList(),
    val signaturePath: String? = null,
    val signatureUnavailableReason: String? = null,
    val finalNotes: String? = null,
    val nextMaintenanceDate: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val statusEnum: WorkOrderStatus get() = WorkOrderStatus.fromRaw(status)
    val paymentEnum: PaymentStatus get() = PaymentStatus.fromRaw(paymentStatus)
    val advanceReceiptEnum: AdvanceReceiptStatus get() = AdvanceReceiptStatus.fromRaw(advanceReceiptStatus)
    val finalReceiptEnum: AdvanceReceiptStatus get() = AdvanceReceiptStatus.fromRaw(finalReceiptStatus)
    val serviceModeEnum: WorkOrderServiceMode get() = WorkOrderServiceMode.fromRaw(serviceMode)
    val effectivePaidAmount: Double
        get() = when {
            paymentEnum == PaymentStatus.RECEIVED && paidAmount <= 0.0 -> closedValue.coerceAtLeast(0.0)
            else -> paidAmount.coerceIn(0.0, closedValue.coerceAtLeast(0.0))
        }
    val remainingAmount: Double
        get() = (closedValue - effectivePaidAmount).coerceAtLeast(0.0)
}

enum class ExpenseCategory(val label: String) {
    FUEL("Combustível"),
    MATERIAL("Material"),
    TOOLS("Ferramentas"),
    FOOD("Alimentação"),
    OTHER("Outros");

    companion object {
        fun fromRaw(raw: String?): ExpenseCategory =
            entries.firstOrNull { it.name == raw } ?: OTHER
    }
}

@Keep
@IgnoreExtraProperties
data class Expense(
    @DocumentId val id: String = "",
    val userId: String = "",
    val description: String = "",
    val amount: Double = 0.0,
    val category: String = ExpenseCategory.OTHER.name,
    val dateBr: String = "",
    val yearMonth: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val categoryEnum: ExpenseCategory get() = ExpenseCategory.fromRaw(category)
}

data class FinanceSummary(
    val selectedMonth: String,
    val completedCount: Int,
    val totalBilled: Double,
    val pendingQuotesTotal: Double,
    val receivedTotal: Double,
    val toReceiveTotal: Double,
    val ordersInMonth: List<WorkOrder>,
    val expensesTotal: Double = 0.0,
    val netProfit: Double = receivedTotal,
    val expensesInMonth: List<Expense> = emptyList(),
)

@Keep
@IgnoreExtraProperties
data class PublicQuoteRequest(
    @DocumentId val id: String = "",
    val ownerUid: String = "",
    val publicSlug: String = "",
    val clientName: String = "",
    val clientPhone: String = "",
    val clientAddress: String = "",
    val title: String = "",
    val sector: String = "",
    val description: String = "",
    val photoCount: Int = 0,
    val status: String = "OPEN", // OPEN, APPROVED, REJECTED
    val createdAtLabel: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val isOpen: Boolean get() = status == "OPEN"
}

