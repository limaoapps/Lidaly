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
    RECEIVED("Recebido");

    companion object {
        fun fromRaw(raw: String?): PaymentStatus =
            entries.firstOrNull { it.name == raw } ?: PENDING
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
    val plan: String = PlanType.FREE.name,
    val logoPath: String? = null,
    val nextOsNumber: Long = 1L,
    val nextQuoteNumber: Long = 1L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val planType: PlanType get() = PlanType.fromRaw(plan)
    val isPro: Boolean get() = planType == PlanType.PRO
}

@Keep
@IgnoreExtraProperties
data class Client(
    @DocumentId val id: String = "",
    val userId: String = "",
    val fullName: String = "",
    val cpf: String = "",
    val phone: String = "",
    val cep: String = "",
    val street: String = "",
    val number: String = "",
    val neighborhood: String = "",
    val city: String = "",
    val state: String = "",
    val notes: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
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
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val statusEnum: QuoteStatus get() = QuoteStatus.fromRaw(status)
    val displayCode: String get() = "ORC #${quoteNumber.toString().padStart(4, '0')}"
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
    val yearMonth: String = "",
    val status: String = WorkOrderStatus.SCHEDULED.name,
    val paymentStatus: String = PaymentStatus.PENDING.name,
    val paymentDate: String? = null,
    val beforePhotoPaths: List<String> = emptyList(),
    val afterPhotoPaths: List<String> = emptyList(),
    val signaturePath: String? = null,
    val signatureUnavailableReason: String? = null,
    val finalNotes: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val statusEnum: WorkOrderStatus get() = WorkOrderStatus.fromRaw(status)
    val paymentEnum: PaymentStatus get() = PaymentStatus.fromRaw(paymentStatus)
}

data class FinanceSummary(
    val selectedMonth: String,
    val completedCount: Int,
    val totalBilled: Double,
    val pendingQuotesTotal: Double,
    val receivedTotal: Double,
    val toReceiveTotal: Double,
    val ordersInMonth: List<WorkOrder>,
)
