package com.example.util

import com.example.data.Appointment
import com.example.data.AppointmentStatus
import com.example.data.PaymentStatus
import com.example.data.PublicQuote
import com.example.data.PublicQuoteRequest
import com.example.data.Quote
import com.example.data.QuoteStatus
import com.example.data.TechVisit
import com.example.data.TechVisitStatus
import com.example.data.WorkOrder
import com.example.data.WorkOrderStatus
import java.util.Calendar
import java.util.Locale

enum class NotificationSeverity {
    URGENT,
    WARNING,
    INFO,
}

enum class NotificationCategory(val label: String) {
    WORK_ORDER("OS"),
    SCHEDULE("Agenda"),
    TECH_VISIT("Visita"),
    PAYMENT("Pagamento"),
    QUOTE("Orçamento"),
    WARRANTY("Garantia"),
}

sealed interface NotificationTarget {
    data class OpenWorkOrder(val osId: String) : NotificationTarget
    data class OpenQuote(val quoteId: String) : NotificationTarget
    data object OpenSchedule : NotificationTarget
    data object OpenTechVisits : NotificationTarget
    data object OpenWarranties : NotificationTarget
    data object OpenQuoteRequests : NotificationTarget
    data object OpenFinance : NotificationTarget
}

data class AppNotification(
    val id: String,
    val title: String,
    val message: String,
    val meta: String,
    val severity: NotificationSeverity,
    val category: NotificationCategory,
    val target: NotificationTarget,
    val sortOrder: Int,
)

object NotificationBuilder {
    private val localeBr = Locale.Builder().setLanguage("pt").setRegion("BR").build()

    fun buildNotifications(
        nowMillis: Long,
        quotes: List<Quote>,
        workOrders: List<WorkOrder>,
        appointments: List<Appointment>,
        techVisits: List<TechVisit>,
        defaultWarranty: String,
        publicQuotes: List<PublicQuote> = emptyList(),
        publicQuoteRequests: List<PublicQuoteRequest> = emptyList(),
    ): List<AppNotification> {
        val alerts = mutableListOf<AppNotification>()
        val nowCal = Calendar.getInstance(localeBr).apply { timeInMillis = nowMillis }
        val todayStart = startOfDay(nowCal)
        val nowMinutes = nowCal.get(Calendar.HOUR_OF_DAY) * 60 + nowCal.get(Calendar.MINUTE)
        val quoteById = quotes.associateBy { it.id }

        // 1) Work Orders: overdue/missed schedule, incomplete/waiting material, today upcoming, payment pending, warranties
        workOrders.forEach { os ->
            val schedCal = BrazilUtils.parseDateBr(os.scheduledDate)?.let { startOfDay(it) }
            val schedMinutes = parseTimeToMinutes(os.scheduledTime)
            val dateTimeLabel = buildDateTimeLabel(os.scheduledDate, os.scheduledTime)

            when (os.statusEnum) {
                WorkOrderStatus.SCHEDULED -> {
                    when {
                        schedCal != null && schedCal.before(todayStart) -> {
                            val daysLate = daysBetween(schedCal, todayStart).coerceAtLeast(1)
                            val dayText = if (daysLate == 1) "há 1 dia" else "há $daysLate dias"
                            alerts += AppNotification(
                                id = "os_overdue_${os.id}_${os.scheduledDate}_${os.scheduledTime.orEmpty()}",
                                title = "OS atrasada e não iniciada",
                                message = "${os.osNumber} • ${os.clientName} estava agendada para $dateTimeLabel ($dayText) e ainda não foi aberta.",
                                meta = "${os.serviceType} • $dateTimeLabel",
                                severity = NotificationSeverity.URGENT,
                                category = NotificationCategory.WORK_ORDER,
                                target = NotificationTarget.OpenWorkOrder(os.id),
                                sortOrder = 0,
                            )
                        }
                        schedCal != null && isSameDay(schedCal, todayStart) &&
                            schedMinutes != null && nowMinutes > schedMinutes -> {
                            val diffMin = nowMinutes - schedMinutes
                            val delayLabel = formatDelayMinutes(diffMin)
                            alerts += AppNotification(
                                id = "os_today_missed_${os.id}_${os.scheduledDate}_${os.scheduledTime.orEmpty()}",
                                title = "Horário vencido — OS não aberta",
                                message = "${os.osNumber} • ${os.clientName} estava marcada para hoje às ${os.scheduledTime} ($delayLabel de atraso) e ainda está como agendada.",
                                meta = "Hoje às ${os.scheduledTime} • ${os.serviceType}",
                                severity = NotificationSeverity.URGENT,
                                category = NotificationCategory.WORK_ORDER,
                                target = NotificationTarget.OpenWorkOrder(os.id),
                                sortOrder = 1,
                            )
                        }
                        schedCal != null && isSameDay(schedCal, todayStart) -> {
                            val timePart = os.scheduledTime?.takeIf { it.isNotBlank() }?.let { " às $it" } ?: ""
                            alerts += AppNotification(
                                id = "os_today_${os.id}_${os.scheduledDate}_${os.scheduledTime.orEmpty()}",
                                title = "OS agendada para hoje$timePart",
                                message = "${os.osNumber} • ${os.clientName} (${os.serviceType}). Toque para abrir quando iniciar o atendimento.",
                                meta = "Hoje$timePart • ${os.clientAddress}",
                                severity = NotificationSeverity.WARNING,
                                category = NotificationCategory.WORK_ORDER,
                                target = NotificationTarget.OpenWorkOrder(os.id),
                                sortOrder = 25,
                            )
                        }
                    }
                }

                WorkOrderStatus.IN_PROGRESS -> {
                    val isPastDate = schedCal != null && schedCal.before(todayStart)
                    val title = if (isPastDate) "OS em aberto atrasada" else "OS não concluída"
                    val msg = if (isPastDate) {
                        val daysLate = daysBetween(schedCal!!, todayStart).coerceAtLeast(1)
                        val dayText = if (daysLate == 1) "há 1 dia" else "há $daysLate dias"
                        "${os.osNumber} • ${os.clientName} segue em andamento desde $dateTimeLabel ($dayText). Finalize ou atualize o andamento."
                    } else {
                        "${os.osNumber} • ${os.clientName} está em andamento e ainda não foi finalizada."
                    }
                    alerts += AppNotification(
                        id = "os_in_progress_${os.id}_${if (isPastDate) "late" else "open"}_${os.scheduledDate}",
                        title = title,
                        message = msg,
                        meta = "${os.serviceType} • Em andamento",
                        severity = if (isPastDate) NotificationSeverity.URGENT else NotificationSeverity.WARNING,
                        category = NotificationCategory.WORK_ORDER,
                        target = NotificationTarget.OpenWorkOrder(os.id),
                        sortOrder = if (isPastDate) 5 else 22,
                    )
                }

                WorkOrderStatus.WAITING_MATERIAL -> {
                    alerts += AppNotification(
                        id = "os_waiting_${os.id}_${os.scheduledDate}",
                        title = "OS aguardando material",
                        message = "${os.osNumber} • ${os.clientName} está pausada aguardando material.",
                        meta = "${os.serviceType} • $dateTimeLabel",
                        severity = NotificationSeverity.WARNING,
                        category = NotificationCategory.WORK_ORDER,
                        target = NotificationTarget.OpenWorkOrder(os.id),
                        sortOrder = 24,
                    )
                }

                WorkOrderStatus.COMPLETED -> {
                    if (os.paymentEnum != PaymentStatus.RECEIVED && os.remainingAmount > 0.0) {
                        val pendingStr = BrazilUtils.formatCurrency(os.remainingAmount)
                        val statusLabel = if (os.paymentEnum == PaymentStatus.PARTIAL) "pagamento parcial" else "sem pagamento"
                        alerts += AppNotification(
                            id = "pay_pending_${os.id}_${os.paymentStatus}_${os.remainingAmount.toLong()}",
                            title = "Pagamento em aberto",
                            message = "${os.osNumber} • ${os.clientName} ($statusLabel). Falta receber $pendingStr.",
                            meta = "Falta $pendingStr • Concluída em ${os.completedDate ?: os.scheduledDate}",
                            severity = NotificationSeverity.WARNING,
                            category = NotificationCategory.PAYMENT,
                            target = NotificationTarget.OpenWorkOrder(os.id),
                            sortOrder = 28,
                        )
                    }

                    val issuedDate = os.completedDate?.takeIf { it.isNotBlank() } ?: os.scheduledDate
                    val warrantyTerm = os.quoteId
                        ?.let { quoteById[it]?.warranty }
                        ?.takeIf { it.isNotBlank() }
                        ?: defaultWarranty
                    if (issuedDate.isNotBlank() && (warrantyTerm.isNotBlank() || !os.warrantyExpiresAt.isNullOrBlank())) {
                        val baseCd = BrazilUtils.computeWarrantyCountdown(issuedDate, warrantyTerm.ifBlank { "90 dias" })
                        val lockedExpiry = os.warrantyExpiresAt?.trim().orEmpty()
                        val cd = if (lockedExpiry.isNotBlank()) {
                            baseCd.copy(
                                remainingDays = BrazilUtils.computeRemainingDaysUntil(lockedExpiry),
                                expiresDateBr = lockedExpiry,
                            )
                        } else {
                            baseCd
                        }
                        when {
                            cd.remainingDays == 0 -> {
                                alerts += AppNotification(
                                    id = "warranty_exp_${os.id}_0",
                                    title = "Garantia vencida",
                                    message = "A garantia de ${os.osNumber} • ${os.clientName} venceu em ${cd.expiresDateBr}.",
                                    meta = "Prazo: $warrantyTerm",
                                    severity = NotificationSeverity.INFO,
                                    category = NotificationCategory.WARRANTY,
                                    target = NotificationTarget.OpenWarranties,
                                    sortOrder = 70,
                                )
                            }
                            cd.remainingDays in 1..29 -> {
                                alerts += AppNotification(
                                    id = "warranty_exp_${os.id}_soon",
                                    title = "Garantia vencendo (${cd.remainingDays}d)",
                                    message = "A garantia de ${os.osNumber} • ${os.clientName} vence em ${cd.expiresDateBr}.",
                                    meta = "Faltam ${cd.remainingDays} dia(s)",
                                    severity = NotificationSeverity.WARNING,
                                    category = NotificationCategory.WARRANTY,
                                    target = NotificationTarget.OpenWarranties,
                                    sortOrder = 40,
                                )
                            }
                        }
                    }

                    val nextRetStr = os.nextMaintenanceDate?.trim().orEmpty()
                    if (nextRetStr.isNotBlank()) {
                        val retCal = BrazilUtils.parseDateBr(nextRetStr)?.let { startOfDay(it) }
                        if (retCal != null) {
                            val diffDays = ((retCal.timeInMillis - todayStart.timeInMillis) / 86_400_000L).toInt()
                            when {
                                diffDays <= 0 -> {
                                    val label = if (diffDays == 0) "hoje" else "atrasado há ${-diffDays} dia(s)"
                                    alerts += AppNotification(
                                        id = "maint_due_${os.id}_$nextRetStr",
                                        title = "Retorno / manutenção $label",
                                        message = "Hora de entrar em contato com ${os.clientName} (${os.osNumber} • ${os.serviceType}) para revisão/retorno.",
                                        meta = "Data: $nextRetStr",
                                        severity = NotificationSeverity.WARNING,
                                        category = NotificationCategory.SCHEDULE,
                                        target = NotificationTarget.OpenWorkOrder(os.id),
                                        sortOrder = 26,
                                    )
                                }
                                diffDays in 1..7 -> {
                                    alerts += AppNotification(
                                        id = "maint_soon_${os.id}_$nextRetStr",
                                        title = "Retorno em $diffDays dia(s)",
                                        message = "${os.clientName} (${os.osNumber} • ${os.serviceType}) tem manutenção preventiva em $nextRetStr.",
                                        meta = "Data: $nextRetStr",
                                        severity = NotificationSeverity.INFO,
                                        category = NotificationCategory.SCHEDULE,
                                        target = NotificationTarget.OpenWorkOrder(os.id),
                                        sortOrder = 52,
                                    )
                                }
                            }
                        }
                    }
                }

                WorkOrderStatus.CANCELLED -> Unit
            }
        }

        // 2) Tech Visits: overdue or scheduled today
        techVisits.forEach { visit ->
            if (visit.statusEnum != TechVisitStatus.SCHEDULED) return@forEach
            val visitCal = BrazilUtils.parseDateBr(visit.scheduledDate)?.let { startOfDay(it) } ?: return@forEach
            val visitMinutes = parseTimeToMinutes(visit.scheduledTime)
            val dateTimeLabel = buildDateTimeLabel(visit.scheduledDate, visit.scheduledTime)

            when {
                visitCal.before(todayStart) -> {
                    alerts += AppNotification(
                        id = "visit_overdue_${visit.id}_${visit.scheduledDate}_${visit.scheduledTime}",
                        title = "Visita técnica atrasada",
                        message = "Visita de ${visit.clientName} marcada para $dateTimeLabel ainda não foi registrada como realizada.",
                        meta = dateTimeLabel,
                        severity = NotificationSeverity.URGENT,
                        category = NotificationCategory.TECH_VISIT,
                        target = NotificationTarget.OpenTechVisits,
                        sortOrder = 8,
                    )
                }
                isSameDay(visitCal, todayStart) && visitMinutes != null && nowMinutes > visitMinutes -> {
                    val delayLabel = formatDelayMinutes(nowMinutes - visitMinutes)
                    alerts += AppNotification(
                        id = "visit_today_missed_${visit.id}_${visit.scheduledDate}_${visit.scheduledTime}",
                        title = "Horário de visita vencido",
                        message = "Visita técnica de ${visit.clientName} às ${visit.scheduledTime} ($delayLabel de atraso) ainda está em aberto.",
                        meta = "Hoje às ${visit.scheduledTime}",
                        severity = NotificationSeverity.URGENT,
                        category = NotificationCategory.TECH_VISIT,
                        target = NotificationTarget.OpenTechVisits,
                        sortOrder = 9,
                    )
                }
                isSameDay(visitCal, todayStart) -> {
                    val timePart = visit.scheduledTime.takeIf { it.isNotBlank() }?.let { " às $it" } ?: ""
                    alerts += AppNotification(
                        id = "visit_today_${visit.id}_${visit.scheduledDate}_${visit.scheduledTime}",
                        title = "Visita técnica hoje$timePart",
                        message = "Visita marcada com ${visit.clientName}.",
                        meta = "Hoje$timePart • ${visit.clientAddress}",
                        severity = NotificationSeverity.WARNING,
                        category = NotificationCategory.TECH_VISIT,
                        target = NotificationTarget.OpenTechVisits,
                        sortOrder = 32,
                    )
                }
            }
        }

        // 3) Standalone Appointments (without linked OS so we don't duplicate OS alerts)
        appointments.forEach { appt ->
            if (appt.statusEnum != AppointmentStatus.SCHEDULED) return@forEach
            if (!appt.workOrderId.isNullOrBlank()) return@forEach
            val apptCal = BrazilUtils.parseDateBr(appt.scheduledDate)?.let { startOfDay(it) } ?: return@forEach
            val apptMinutes = parseTimeToMinutes(appt.scheduledTime)
            val dateTimeLabel = buildDateTimeLabel(appt.scheduledDate, appt.scheduledTime)

            when {
                apptCal.before(todayStart) ||
                    (isSameDay(apptCal, todayStart) && apptMinutes != null && nowMinutes > apptMinutes) -> {
                    alerts += AppNotification(
                        id = "appt_overdue_${appt.id}_${appt.scheduledDate}_${appt.scheduledTime}",
                        title = "Compromisso vencido na agenda",
                        message = "${appt.clientName} (${appt.serviceType.ifBlank { "Atendimento" }}) estava agendado para $dateTimeLabel.",
                        meta = dateTimeLabel,
                        severity = NotificationSeverity.URGENT,
                        category = NotificationCategory.SCHEDULE,
                        target = NotificationTarget.OpenSchedule,
                        sortOrder = 12,
                    )
                }
                isSameDay(apptCal, todayStart) -> {
                    val timePart = appt.scheduledTime.takeIf { it.isNotBlank() }?.let { " às $it" } ?: ""
                    alerts += AppNotification(
                        id = "appt_today_${appt.id}_${appt.scheduledDate}_${appt.scheduledTime}",
                        title = "Compromisso hoje$timePart",
                        message = "${appt.clientName} • ${appt.serviceType.ifBlank { "Atendimento agendado" }}.",
                        meta = "Hoje$timePart",
                        severity = NotificationSeverity.WARNING,
                        category = NotificationCategory.SCHEDULE,
                        target = NotificationTarget.OpenSchedule,
                        sortOrder = 34,
                    )
                }
            }
        }

        // 4) Quotes awaiting client response or rejected
        quotes.forEach { quote ->
            when (quote.statusEnum) {
                QuoteStatus.PENDING -> {
                    alerts += AppNotification(
                        id = "quote_pending_${quote.id}",
                        title = "Orçamento aguardando cliente",
                        message = "${quote.displayCode} • ${quote.clientName} (${BrazilUtils.formatCurrency(quote.totalValue)}) aguarda aprovação pelo link.",
                        meta = quote.serviceType,
                        severity = NotificationSeverity.INFO,
                        category = NotificationCategory.QUOTE,
                        target = NotificationTarget.OpenQuote(quote.id),
                        sortOrder = 55,
                    )
                }
                QuoteStatus.REJECTED -> {
                    alerts += AppNotification(
                        id = "quote_rejected_${quote.id}",
                        title = "Orçamento recusado",
                        message = "${quote.displayCode} • ${quote.clientName} recusou a proposta de ${BrazilUtils.formatCurrency(quote.totalValue)}.",
                        meta = quote.serviceType,
                        severity = NotificationSeverity.INFO,
                        category = NotificationCategory.QUOTE,
                        target = NotificationTarget.OpenQuote(quote.id),
                        sortOrder = 65,
                    )
                }
                QuoteStatus.APPROVED -> Unit
            }
        }

        // 5) Active Warranty Claims submitted by clients through public link
        publicQuotes.forEach { pub ->
            if (pub.warrantyClaimStatus == "OPEN") {
                alerts += AppNotification(
                    id = "warranty_claim_${pub.id}_${pub.warrantyClaimId ?: pub.warrantyClaimDate.orEmpty()}",
                    title = "Garantia acionada pelo cliente!",
                    message = "${pub.clientName} (${pub.displayCode} • ${pub.serviceType}) acionou a garantia: ${pub.warrantyClaimDescription.orEmpty().take(120)}",
                    meta = "Acionada em ${pub.warrantyClaimDate.orEmpty().ifBlank { "hoje" }} • ${pub.warrantyClaimPhotoCount} foto(s)",
                    severity = NotificationSeverity.URGENT,
                    category = NotificationCategory.WARRANTY,
                    target = NotificationTarget.OpenWarranties,
                    sortOrder = -10,
                )
            }
            if (pub.hasOpenQuoteRequest) {
                val reqTitle = pub.quoteRequestTitle.orEmpty().ifBlank { "Novo pedido de orçamento" }
                alerts += AppNotification(
                    id = "quote_request_${pub.id}_${pub.quoteRequestId ?: pub.quoteRequestDate.orEmpty()}",
                    title = "Novo pedido de orçamento!",
                    message = "${pub.clientName} (${pub.quoteRequestSector.orEmpty()}): $reqTitle",
                    meta = "Enviado em ${pub.quoteRequestDate.orEmpty().ifBlank { "hoje" }} • ${pub.quoteRequestPhotoCount} foto(s)",
                    severity = NotificationSeverity.URGENT,
                    category = NotificationCategory.QUOTE,
                    target = NotificationTarget.OpenQuoteRequests,
                    sortOrder = -15,
                )
            }
        }

        // 6) Standalone open public quote requests (no PIN link)
        publicQuoteRequests.forEach { req ->
            if (req.isOpen) {
                alerts += AppNotification(
                    id = "public_req_${req.id}",
                    title = "Novo pedido pelo link público!",
                    message = "${req.clientName} (${req.sector}): ${req.title}",
                    meta = "Enviado em ${req.createdAtLabel.ifBlank { "hoje" }} • ${req.photoCount} foto(s)",
                    severity = NotificationSeverity.URGENT,
                    category = NotificationCategory.QUOTE,
                    target = NotificationTarget.OpenQuoteRequests,
                    sortOrder = -16,
                )
            }
        }

        return alerts.sortedWith(compareBy<AppNotification> { it.sortOrder }.thenBy { it.title })
    }

    private fun startOfDay(cal: Calendar): Calendar = (cal.clone() as Calendar).apply {
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }

    private fun isSameDay(a: Calendar, b: Calendar): Boolean =
        a.get(Calendar.YEAR) == b.get(Calendar.YEAR) &&
            a.get(Calendar.DAY_OF_YEAR) == b.get(Calendar.DAY_OF_YEAR)

    private fun daysBetween(fromStartOfDay: Calendar, toStartOfDay: Calendar): Int {
        val diff = toStartOfDay.timeInMillis - fromStartOfDay.timeInMillis
        return (diff / 86_400_000L).toInt()
    }

    private fun parseTimeToMinutes(time: String?): Int? {
        if (time.isNullOrBlank()) return null
        val parts = time.trim().split(":")
        if (parts.size < 2) return null
        val h = parts[0].toIntOrNull() ?: return null
        val m = parts[1].toIntOrNull() ?: return null
        if (h !in 0..23 || m !in 0..59) return null
        return h * 60 + m
    }

    private fun formatDelayMinutes(diffMinutes: Int): String = when {
        diffMinutes < 60 -> "${diffMinutes} min"
        diffMinutes % 60 == 0 -> "${diffMinutes / 60}h"
        else -> "${diffMinutes / 60}h ${diffMinutes % 60}min"
    }

    private fun buildDateTimeLabel(date: String, time: String?): String = when {
        date.isBlank() && time.isNullOrBlank() -> "data não informada"
        time.isNullOrBlank() -> date
        date.isBlank() -> time
        else -> "$date às $time"
    }
}
