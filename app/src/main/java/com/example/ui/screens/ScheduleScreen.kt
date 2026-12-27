package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.EventBusy
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Settings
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
import androidx.compose.material3.FilterChipDefaults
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
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.AppPreferences
import com.example.data.Appointment
import com.example.data.AppointmentStatus
import com.example.data.Client
import com.example.data.ScheduleConfig
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ProtectedDeleteDialog
import com.example.ui.components.appTextFieldColors
import com.example.ui.theme.EmeraldSecondary
import com.example.ui.theme.NavyPrimary
import com.example.util.BrazilUtils
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

private val localeBr = Locale.Builder().setLanguage("pt").setRegion("BR").build()

@Composable
fun ScheduleScreen(
    scheduleConfig: ScheduleConfig,
    appointments: List<Appointment>,
    clients: List<Client>,
    isBusy: Boolean,
    deletePassword: String = AppPreferences.DEFAULT_DELETE_PASSWORD,
    onSaveConfig: (ScheduleConfig, () -> Unit) -> Unit,
    onSaveAppointment: (Appointment, () -> Unit) -> Unit,
    onDeleteAppointment: (String) -> Unit,
    onOpenWorkOrder: (String) -> Unit,
    onNeedClient: () -> Unit,
) {
    var selectedDate by remember { mutableStateOf(BrazilUtils.currentDateBr()) }
    var showConfigForm by remember { mutableStateOf(false) }
    var showNewAppointmentForm by remember { mutableStateOf(false) }
    var preselectedTime by remember { mutableStateOf<String?>(null) }
    var deleteCandidate by remember { mutableStateOf<Appointment?>(null) }
    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }

    LaunchedEffect(Unit) {
        while (true) {
            delay(15_000L)
            nowMillis = System.currentTimeMillis()
        }
    }

    val activeAppointments = remember(appointments) {
        appointments.filter { it.statusEnum != AppointmentStatus.CANCELLED }
    }
    val markedDates = remember(activeAppointments) {
        activeAppointments.map { it.scheduledDate }.toSet()
    }
    val dayAppointments = remember(activeAppointments, selectedDate) {
        activeAppointments.filter { it.scheduledDate == selectedDate }
            .associateBy { it.scheduledTime }
    }
    val selectedCal = remember(selectedDate) { BrazilUtils.parseDateBr(selectedDate) }
    val isWorkDay = selectedCal != null && scheduleConfig.workDays.contains(selectedCal.get(Calendar.DAY_OF_WEEK))
    val daySlots = remember(scheduleConfig) { scheduleConfig.generateSlots() }
    val visibleDaySlots = remember(daySlots, dayAppointments, selectedDate, nowMillis) {
        daySlots.filter { slot ->
            dayAppointments[slot] != null || !BrazilUtils.isDateTimeInPast(selectedDate, slot)
        }
    }

    val workDaysSummary = remember(scheduleConfig.workDays) {
        val ordered = listOf(
            Calendar.MONDAY, Calendar.TUESDAY, Calendar.WEDNESDAY,
            Calendar.THURSDAY, Calendar.FRIDAY, Calendar.SATURDAY, Calendar.SUNDAY,
        )
        ordered.filter { scheduleConfig.workDays.contains(it) }
            .joinToString(", ") { BrazilUtils.dayOfWeekShortLabel(it) }
            .ifBlank { "Nenhum dia configurado" }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Business hours summary + config button
            item {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    shadowElevation = 1.dp,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Horário de atendimento",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            Text(
                                text = String.format(
                                    "%02d:00 às %02d:00 • %d min",
                                    scheduleConfig.startHour,
                                    scheduleConfig.endHour,
                                    scheduleConfig.slotIntervalMinutes,
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = workDaysSummary,
                                style = MaterialTheme.typography.labelSmall,
                                color = EmeraldSecondary,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        OutlinedButton(
                            onClick = { showConfigForm = true },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("schedule_settings_button"),
                        ) {
                            Icon(Icons.Rounded.Settings, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Configurar")
                        }
                    }
                }
            }

            // Monthly calendar
            item {
                CalendarMonthView(
                    selectedDateBr = selectedDate,
                    workDays = scheduleConfig.workDays,
                    markedDatesBr = markedDates,
                    allowNonWorkDays = true,
                    blockPastDates = true,
                    onSelectDate = { selectedDate = it },
                )
            }

            // Selected day header
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Agenda de $selectedDate",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = "${dayAppointments.size} ocupado(s)",
                        style = MaterialTheme.typography.labelMedium,
                        color = EmeraldSecondary,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }

            if (!isWorkDay) {
                item {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Icon(
                                Icons.Rounded.EventBusy,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Dia sem atendimento",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    text = "Este dia não está marcado como dia útil nas configurações da agenda.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
                // Still show any existing appointments booked on this date
                if (dayAppointments.isNotEmpty()) {
                    items(dayAppointments.values.sortedBy { it.scheduledTime }, key = { it.id }) { appt ->
                        BookedSlotCard(
                            appointment = appt,
                            onOpenWorkOrder = onOpenWorkOrder,
                            onDelete = { deleteCandidate = appt },
                        )
                    }
                }
            } else {
                if (visibleDaySlots.isEmpty()) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surface,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier.padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Icon(
                                    Icons.Rounded.Schedule,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Sem horários disponíveis hoje",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    Text(
                                        text = "Os horários deste dia já passaram. Escolha outro dia no calendário acima.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                } else {
                    items(visibleDaySlots, key = { it }) { slot ->
                        val appt = dayAppointments[slot]
                        if (appt != null) {
                            BookedSlotCard(
                                appointment = appt,
                                onOpenWorkOrder = onOpenWorkOrder,
                                onDelete = { deleteCandidate = appt },
                            )
                        } else {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                onClick = {
                                    if (!BrazilUtils.isDateTimeInPast(selectedDate, slot)) {
                                        preselectedTime = slot
                                        showNewAppointmentForm = true
                                    } else {
                                        nowMillis = System.currentTimeMillis()
                                    }
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("free_slot_$slot"),
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    ) {
                                        Icon(
                                            Icons.Rounded.Schedule,
                                            contentDescription = null,
                                            tint = EmeraldSecondary,
                                            modifier = Modifier.size(20.dp),
                                        )
                                        Text(
                                            text = slot,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.primary,
                                        )
                                    }
                                    Surface(
                                        color = MaterialTheme.colorScheme.secondaryContainer,
                                        shape = RoundedCornerShape(999.dp),
                                    ) {
                                        Text(
                                            text = "Livre • Agendar",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = EmeraldSecondary,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        ExtendedFloatingActionButton(
            onClick = {
                val safeDate = if (BrazilUtils.isDateBeforeToday(selectedDate)) {
                    BrazilUtils.currentDateBr()
                } else {
                    selectedDate
                }
                val bookedOnSafeDate = activeAppointments
                    .filter { it.scheduledDate == safeDate }
                    .map { it.scheduledTime }
                    .toSet()
                preselectedTime = daySlots.firstOrNull {
                    !bookedOnSafeDate.contains(it) && !BrazilUtils.isDateTimeInPast(safeDate, it)
                }
                selectedDate = safeDate
                showNewAppointmentForm = true
            },
            icon = { Icon(Icons.Rounded.Add, contentDescription = null) },
            text = { Text("Novo Agendamento") },
            containerColor = NavyPrimary,
            contentColor = Color.White,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp)
                .testTag("add_appointment_fab"),
        )
    }

    if (showConfigForm) {
        ScheduleSettingsFullScreen(
            currentConfig = scheduleConfig,
            isBusy = isBusy,
            onDismiss = { showConfigForm = false },
            onSave = { updated ->
                onSaveConfig(updated) { showConfigForm = false }
            },
        )
    }

    if (showNewAppointmentForm) {
        AppointmentFormFullScreen(
            scheduleConfig = scheduleConfig,
            appointments = activeAppointments,
            clients = clients,
            initialDate = selectedDate,
            initialTime = preselectedTime,
            isBusy = isBusy,
            onNeedClient = {
                showNewAppointmentForm = false
                onNeedClient()
            },
            onDismiss = { showNewAppointmentForm = false },
            onSave = { appt ->
                onSaveAppointment(appt) {
                    selectedDate = appt.scheduledDate
                    showNewAppointmentForm = false
                }
            },
        )
    }

    deleteCandidate?.let { appt ->
        ProtectedDeleteDialog(
            itemTitle = "agendamento",
            itemDescription = "Deseja excluir o agendamento de ${appt.clientName} em ${appt.scheduledDate} às ${appt.scheduledTime} e liberar o horário?",
            expectedPassword = deletePassword,
            onConfirmDelete = {
                onDeleteAppointment(appt.id)
                deleteCandidate = null
            },
            onDismiss = { deleteCandidate = null },
        )
    }
}

@Composable
private fun BookedSlotCard(
    appointment: Appointment,
    onOpenWorkOrder: (String) -> Unit,
    onDelete: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.primaryContainer,
        border = BorderStroke(1.dp, NavyPrimary.copy(alpha = 0.25f)),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = !appointment.workOrderId.isNullOrBlank()) {
                appointment.workOrderId?.let(onOpenWorkOrder)
            },
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = appointment.scheduledTime,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Surface(
                        color = NavyPrimary,
                        shape = RoundedCornerShape(999.dp),
                    ) {
                        Text(
                            text = appointment.osNumber ?: "Ocupado",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                        )
                    }
                }
                Text(
                    text = appointment.clientName,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = appointment.serviceType,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            IconButton(onClick = onDelete) {
                Icon(
                    Icons.Rounded.Delete,
                    contentDescription = "Liberar horário",
                    tint = MaterialTheme.colorScheme.error,
                )
            }
        }
    }
}

@Composable
fun CalendarMonthView(
    selectedDateBr: String,
    workDays: List<Int>,
    markedDatesBr: Set<String> = emptySet(),
    allowNonWorkDays: Boolean = false,
    blockPastDates: Boolean = false,
    onSelectDate: (String) -> Unit,
) {
    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(30_000L)
            nowMillis = System.currentTimeMillis()
        }
    }
    val todayCal = remember(nowMillis) { BrazilUtils.startOfTodayCal() }
    val todayYear = todayCal.get(Calendar.YEAR)
    val todayMonth = todayCal.get(Calendar.MONTH)
    val todayDay = todayCal.get(Calendar.DAY_OF_MONTH)
    val todayBr = remember(nowMillis) { BrazilUtils.formatCalendarBr(todayCal) }

    val initialCal = remember {
        val parsed = BrazilUtils.parseDateBr(selectedDateBr)
        when {
            parsed == null -> todayCal
            blockPastDates && parsed.before(todayCal) -> todayCal
            else -> parsed
        }
    }
    var displayYear by remember { mutableIntStateOf(initialCal.get(Calendar.YEAR)) }
    var displayMonth by remember { mutableIntStateOf(initialCal.get(Calendar.MONTH)) }

    if (blockPastDates && (displayYear < todayYear || (displayYear == todayYear && displayMonth < todayMonth))) {
        displayYear = todayYear
        displayMonth = todayMonth
    }

    val canGoPrevMonth = !blockPastDates ||
        displayYear > todayYear ||
        (displayYear == todayYear && displayMonth > todayMonth)
    val monthLabel = remember(displayYear, displayMonth) {
        val c = Calendar.getInstance(localeBr).apply {
            set(Calendar.YEAR, displayYear)
            set(Calendar.MONTH, displayMonth)
            set(Calendar.DAY_OF_MONTH, 1)
        }
        SimpleDateFormat("MMMM 'de' yyyy", localeBr).format(c.time)
            .replaceFirstChar { it.titlecase(localeBr) }
    }

    val dayCells = remember(displayYear, displayMonth, blockPastDates, todayYear, todayMonth, todayDay) {
        val cal = Calendar.getInstance(localeBr).apply {
            set(Calendar.YEAR, displayYear)
            set(Calendar.MONTH, displayMonth)
            set(Calendar.DAY_OF_MONTH, 1)
        }
        val firstDayOffset = cal.get(Calendar.DAY_OF_WEEK) - 1 // Sunday=0
        val maxDay = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
        val cells = mutableListOf<Calendar?>()
        repeat(firstDayOffset) { cells.add(null) }
        for (d in 1..maxDay) {
            cells.add(
                Calendar.getInstance(localeBr).apply {
                    set(Calendar.YEAR, displayYear)
                    set(Calendar.MONTH, displayMonth)
                    set(Calendar.DAY_OF_MONTH, d)
                }
            )
        }
        while (cells.size % 7 != 0) cells.add(null)
        cells.chunked(7)
    }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 1.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(
                    enabled = canGoPrevMonth,
                    onClick = {
                        if (!canGoPrevMonth) return@IconButton
                        if (displayMonth == 0) {
                            displayMonth = 11
                            displayYear--
                        } else displayMonth--
                    },
                    modifier = Modifier.testTag("calendar_prev_month"),
                ) {
                    Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, contentDescription = "Mês anterior")
                }
                Text(
                    text = monthLabel,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                )
                IconButton(
                    onClick = {
                        if (displayMonth == 11) {
                            displayMonth = 0
                            displayYear++
                        } else displayMonth++
                    },
                    modifier = Modifier.testTag("calendar_next_month"),
                ) {
                    Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = "Próximo mês")
                }
            }

            Row(modifier = Modifier.fillMaxWidth()) {
                listOf("D", "S", "T", "Q", "Q", "S", "S").forEach { label ->
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            dayCells.forEach { week ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    week.forEach { cal ->
                        if (cal == null) {
                            Spacer(modifier = Modifier.weight(1f).height(48.dp))
                        } else {
                            val dateBr = BrazilUtils.formatCalendarBr(cal)
                            val dow = cal.get(Calendar.DAY_OF_WEEK)
                            val isWorking = workDays.contains(dow)
                            val isPast = blockPastDates && cal.apply {
                                set(Calendar.HOUR_OF_DAY, 0)
                                set(Calendar.MINUTE, 0)
                                set(Calendar.SECOND, 0)
                                set(Calendar.MILLISECOND, 0)
                            }.before(todayCal)
                            if (isPast) {
                                Spacer(modifier = Modifier.weight(1f).height(48.dp))
                            } else {
                                val isSelected = dateBr == selectedDateBr
                                val isToday = dateBr == todayBr
                                val hasEvents = markedDatesBr.contains(dateBr)
                                val clickable = isWorking || allowNonWorkDays

                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = when {
                                        isSelected -> NavyPrimary
                                        !isWorking -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                                        else -> Color.Transparent
                                    },
                                    border = if (isToday && !isSelected) {
                                        BorderStroke(1.5.dp, EmeraldSecondary)
                                    } else null,
                                    onClick = { if (clickable) onSelectDate(dateBr) },
                                    enabled = clickable,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp),
                                ) {
                                    Column(
                                        modifier = Modifier.fillMaxSize(),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.Center,
                                    ) {
                                        Text(
                                            text = cal.get(Calendar.DAY_OF_MONTH).toString(),
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = if (isSelected || isToday) FontWeight.Bold else FontWeight.Normal,
                                            color = when {
                                                isSelected -> Color.White
                                                !isWorking -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
                                                else -> MaterialTheme.colorScheme.onSurface
                                            },
                                        )
                                        if (hasEvents) {
                                            Box(
                                                modifier = Modifier
                                                    .size(5.dp)
                                                    .clip(CircleShape)
                                                    .background(if (isSelected) Color.White else EmeraldSecondary),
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
    }
}

@Composable
fun AvailableSlotGrid(
    selectedDateBr: String,
    scheduleConfig: ScheduleConfig,
    bookedSlotLabels: Set<String>,
    selectedTime: String,
    blockPastTimes: Boolean = false,
    onSelectTime: (String) -> Unit,
) {
    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(15_000L)
            nowMillis = System.currentTimeMillis()
        }
    }
    val selectedCal = remember(selectedDateBr) { BrazilUtils.parseDateBr(selectedDateBr) }
    val todayBr = remember(nowMillis) { BrazilUtils.currentDateBr() }
    val isPastDate = blockPastTimes && remember(selectedDateBr, nowMillis) {
        BrazilUtils.isDateBeforeToday(selectedDateBr)
    }
    val isWorkDay = selectedCal != null && scheduleConfig.workDays.contains(selectedCal.get(Calendar.DAY_OF_WEEK))
    val slots = remember(scheduleConfig) { scheduleConfig.generateSlots() }
    val nowMinutes = remember(nowMillis) {
        val now = Calendar.getInstance(localeBr)
        now.get(Calendar.HOUR_OF_DAY) * 60 + now.get(Calendar.MINUTE)
    }

    if (isPastDate) {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.errorContainer,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                text = "Esta data já passou. Escolha hoje ou uma data futura no calendário.",
                color = MaterialTheme.colorScheme.onErrorContainer,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(14.dp),
            )
        }
        return
    }

    if (!isWorkDay) {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.errorContainer,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                text = "Não há atendimento neste dia da semana. Escolha um dia útil no calendário.",
                color = MaterialTheme.colorScheme.onErrorContainer,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(14.dp),
            )
        }
        return
    }

    val visibleSlots = remember(slots, selectedDateBr, todayBr, blockPastTimes, nowMinutes) {
        if (blockPastTimes && selectedDateBr == todayBr) {
            slots.filter { time ->
                val slotMinutes = BrazilUtils.parseTimeToMinutes(time) ?: 0
                slotMinutes > nowMinutes
            }
        } else {
            slots
        }
    }

    if (visibleSlots.isEmpty()) {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                text = "Não há mais horários disponíveis hoje. Escolha o próximo dia no calendário.",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(14.dp),
            )
        }
        return
    }

    val rows = remember(visibleSlots) { visibleSlots.chunked(3) }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        rows.forEach { rowSlots ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                rowSlots.forEach { time ->
                    val isBooked = bookedSlotLabels.contains("${selectedDateBr}_${time}")
                    val isPassed = false
                    val isUnavailable = isBooked
                    val isSelected = time == selectedTime && !isUnavailable

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = when {
                            isSelected -> EmeraldSecondary
                            isUnavailable -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
                            else -> MaterialTheme.colorScheme.surface
                        },
                        border = BorderStroke(
                            width = 1.dp,
                            color = when {
                                isSelected -> EmeraldSecondary
                                isUnavailable -> Color.Transparent
                                else -> MaterialTheme.colorScheme.outlineVariant
                            },
                        ),
                        onClick = { if (!isUnavailable) onSelectTime(time) },
                        enabled = !isUnavailable,
                        modifier = Modifier
                            .weight(1f)
                            .height(54.dp)
                            .testTag("slot_picker_$time"),
                    ) {
                        Column(
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text(
                                text = time,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = when {
                                    isSelected -> Color.White
                                    isUnavailable -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                                    else -> NavyPrimary
                                },
                            )
                            Text(
                                text = when {
                                    isBooked -> "Ocupado"
                                    isPassed -> "Passou"
                                    isSelected -> "Escolhido"
                                    else -> "Livre"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = when {
                                    isSelected -> Color.White.copy(alpha = 0.9f)
                                    isUnavailable -> MaterialTheme.colorScheme.error.copy(alpha = 0.7f)
                                    else -> EmeraldSecondary
                                },
                            )
                        }
                    }
                }
                repeat(3 - rowSlots.size) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun ScheduleSettingsFullScreen(
    currentConfig: ScheduleConfig,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSave: (ScheduleConfig) -> Unit,
) {
    val orderedDays = listOf(
        Calendar.MONDAY, Calendar.TUESDAY, Calendar.WEDNESDAY,
        Calendar.THURSDAY, Calendar.FRIDAY, Calendar.SATURDAY, Calendar.SUNDAY,
    )
    val selectedDays = remember(currentConfig) {
        mutableStateListOf<Int>().apply { addAll(currentConfig.workDays) }
    }
    var startHour by remember(currentConfig) { mutableIntStateOf(currentConfig.startHour) }
    var endHour by remember(currentConfig) { mutableIntStateOf(currentConfig.endHour) }
    var interval by remember(currentConfig) { mutableIntStateOf(currentConfig.slotIntervalMinutes) }
    var startExpanded by remember { mutableStateOf(false) }
    var endExpanded by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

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
                    title = { Text("Configurações da Agenda", fontWeight = FontWeight.Bold) },
                    navigationIcon = {
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Voltar")
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
                )
            },
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .consumeWindowInsets(innerPadding)
                    .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime))
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = "Dias de atendimento",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            text = "Os clientes só poderão agendar nos dias marcados abaixo.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            orderedDays.forEach { day ->
                                val active = selectedDays.contains(day)
                                FilterChip(
                                    selected = active,
                                    onClick = {
                                        if (active) selectedDays.remove(day) else selectedDays.add(day)
                                        error = null
                                    },
                                    label = { Text(BrazilUtils.dayOfWeekShortLabel(day)) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = EmeraldSecondary,
                                        selectedLabelColor = Color.White,
                                    ),
                                )
                            }
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    ExposedDropdownMenuBox(
                        expanded = startExpanded,
                        onExpandedChange = { startExpanded = !startExpanded },
                        modifier = Modifier.weight(1f),
                    ) {
                        OutlinedTextField(
                            value = String.format("%02d:00", startHour),
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Início") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = startExpanded) },
                            shape = RoundedCornerShape(14.dp),
                            colors = appTextFieldColors(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable),
                        )
                        ExposedDropdownMenu(
                            expanded = startExpanded,
                            onDismissRequest = { startExpanded = false },
                            containerColor = MaterialTheme.colorScheme.surface,
                        ) {
                            (5..20).forEach { h ->
                                DropdownMenuItem(
                                    text = { Text(String.format("%02d:00", h)) },
                                    onClick = {
                                        startHour = h
                                        if (endHour <= h) endHour = (h + 1).coerceAtMost(23)
                                        startExpanded = false
                                        error = null
                                    },
                                )
                            }
                        }
                    }

                    ExposedDropdownMenuBox(
                        expanded = endExpanded,
                        onExpandedChange = { endExpanded = !endExpanded },
                        modifier = Modifier.weight(1f),
                    ) {
                        OutlinedTextField(
                            value = String.format("%02d:00", endHour),
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Término") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = endExpanded) },
                            shape = RoundedCornerShape(14.dp),
                            colors = appTextFieldColors(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable),
                        )
                        ExposedDropdownMenu(
                            expanded = endExpanded,
                            onDismissRequest = { endExpanded = false },
                            containerColor = MaterialTheme.colorScheme.surface,
                        ) {
                            ((startHour + 1)..23).forEach { h ->
                                DropdownMenuItem(
                                    text = { Text(String.format("%02d:00", h)) },
                                    onClick = {
                                        endHour = h
                                        endExpanded = false
                                        error = null
                                    },
                                )
                            }
                        }
                    }
                }

                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = "Intervalo entre horários",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            listOf(30, 60, 90, 120).forEach { min ->
                                FilterChip(
                                    selected = interval == min,
                                    onClick = { interval = min },
                                    label = { Text(if (min == 60) "1h" else if (min == 120) "2h" else "${min}m") },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = NavyPrimary,
                                        selectedLabelColor = Color.White,
                                    ),
                                )
                            }
                        }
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

                Button(
                    enabled = !isBusy,
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = EmeraldSecondary,
                        contentColor = Color.White,
                    ),
                    onClick = {
                        when {
                            selectedDays.isEmpty() -> error = "Selecione pelo menos um dia de atendimento."
                            endHour <= startHour -> error = "O horário final deve ser maior que o inicial."
                            else -> onSave(
                                currentConfig.copy(
                                    workDays = selectedDays.distinct().sorted(),
                                    startHour = startHour,
                                    endHour = endHour,
                                    slotIntervalMinutes = interval,
                                )
                            )
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("save_schedule_config_button"),
                ) {
                    if (isBusy) {
                        CircularProgressIndicator(modifier = Modifier.size(22.dp), color = Color.White, strokeWidth = 2.dp)
                    } else {
                        Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Salvar configurações", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AppointmentFormFullScreen(
    scheduleConfig: ScheduleConfig,
    appointments: List<Appointment>,
    clients: List<Client>,
    initialDate: String,
    initialTime: String?,
    isBusy: Boolean,
    onNeedClient: () -> Unit,
    onDismiss: () -> Unit,
    onSave: (Appointment) -> Unit,
) {
    var selectedClient by remember(clients) { mutableStateOf(clients.firstOrNull()) }
    var clientExpanded by remember { mutableStateOf(false) }
    var serviceType by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    val safeInitialDate = remember(initialDate, scheduleConfig) {
        if (BrazilUtils.isDateBeforeToday(initialDate)) {
            val cal = BrazilUtils.startOfTodayCal()
            val allSlots = scheduleConfig.generateSlots()
            var picked = BrazilUtils.formatCalendarBr(cal)
            for (offset in 0..60) {
                val cand = (cal.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, offset) }
                val candBr = BrazilUtils.formatCalendarBr(cand)
                val isWork = scheduleConfig.workDays.contains(cand.get(Calendar.DAY_OF_WEEK))
                val hasFuture = allSlots.any { !BrazilUtils.isDateTimeInPast(candBr, it) }
                if (isWork && hasFuture) {
                    picked = candBr
                    break
                }
            }
            picked
        } else {
            initialDate
        }
    }
    val safeInitialTime = remember(safeInitialDate, initialTime) {
        val candidate = initialTime.orEmpty()
        if (candidate.isNotBlank() && !BrazilUtils.isDateTimeInPast(safeInitialDate, candidate)) {
            candidate
        } else {
            ""
        }
    }
    var selectedDate by remember { mutableStateOf(safeInitialDate) }
    var selectedTime by remember { mutableStateOf(safeInitialTime) }
    var error by remember { mutableStateOf<String?>(null) }

    val bookedLabels = remember(appointments) {
        appointments.map { "${it.scheduledDate}_${it.scheduledTime}" }.toSet()
    }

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
                    title = { Text("Novo Agendamento", fontWeight = FontWeight.Bold) },
                    navigationIcon = {
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Voltar")
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
                )
            },
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .consumeWindowInsets(innerPadding)
                    .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime))
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (clients.isEmpty()) {
                    EmptyStateCard(
                        icon = Icons.Rounded.CalendarMonth,
                        title = "Cadastre um cliente primeiro",
                        message = "Para agendar um horário, adicione nome, telefone e endereço do cliente.",
                        actionLabel = "Cadastrar cliente",
                        onAction = onNeedClient,
                    )
                    return@Column
                }

                ExposedDropdownMenuBox(
                    expanded = clientExpanded,
                    onExpandedChange = { clientExpanded = !clientExpanded },
                ) {
                    OutlinedTextField(
                        value = selectedClient?.displayName().orEmpty(),
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Cliente *") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = clientExpanded) },
                        shape = RoundedCornerShape(14.dp),
                        colors = appTextFieldColors(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable),
                    )
                    ExposedDropdownMenu(
                        expanded = clientExpanded,
                        onDismissRequest = { clientExpanded = false },
                        containerColor = MaterialTheme.colorScheme.surface,
                    ) {
                        clients.forEach { c ->
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        if (c.isPjClient()) "${c.displayName()} (PJ)" else c.displayName()
                                    )
                                },
                                onClick = {
                                    selectedClient = c
                                    clientExpanded = false
                                    error = null
                                },
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = serviceType,
                    onValueChange = { serviceType = it; error = null },
                    label = { Text("Serviço *") },
                    placeholder = { Text("Ex: Manutenção elétrica") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    shape = RoundedCornerShape(14.dp),
                    colors = appTextFieldColors(),
                    modifier = Modifier.fillMaxWidth(),
                )

                Text(
                    text = "Escolha o dia",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                )
                CalendarMonthView(
                    selectedDateBr = selectedDate,
                    workDays = scheduleConfig.workDays,
                    blockPastDates = true,
                    onSelectDate = {
                        selectedDate = it
                        selectedTime = ""
                        error = null
                    },
                )

                Text(
                    text = "Horários disponíveis ($selectedDate)",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                )
                AvailableSlotGrid(
                    selectedDateBr = selectedDate,
                    scheduleConfig = scheduleConfig,
                    bookedSlotLabels = bookedLabels,
                    selectedTime = selectedTime,
                    blockPastTimes = true,
                    onSelectTime = {
                        selectedTime = it
                        error = null
                    },
                )

                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Observações (opcional)") },
                    minLines = 2,
                    shape = RoundedCornerShape(14.dp),
                    colors = appTextFieldColors(),
                    modifier = Modifier.fillMaxWidth(),
                )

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

                Button(
                    enabled = !isBusy,
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = EmeraldSecondary,
                        contentColor = Color.White,
                    ),
                    onClick = {
                        val client = selectedClient
                        when {
                            client == null -> error = "Selecione um cliente."
                            serviceType.isBlank() -> error = "Informe o serviço."
                            BrazilUtils.isDateBeforeToday(selectedDate) -> {
                                error = "Não é possível agendar em data anterior a hoje."
                                selectedDate = BrazilUtils.currentDateBr()
                                selectedTime = ""
                            }
                            selectedTime.isBlank() -> error = "Escolha um horário livre."
                            BrazilUtils.isTimePastToday(selectedDate, selectedTime) -> {
                                error = "Esse horário já passou hoje segundo o relógio do aparelho. Escolha um horário futuro ou outra data."
                                selectedTime = ""
                            }
                            bookedLabels.contains("${selectedDate}_${selectedTime}") -> error = "Este horário já está ocupado."
                            else -> onSave(
                                Appointment(
                                    slotKey = BrazilUtils.buildSlotKey(selectedDate, selectedTime),
                                    clientId = client.id,
                                    clientName = client.displayName().take(120),
                                    clientPhone = BrazilUtils.formatPhone(client.phone).ifBlank { client.phone },
                                    clientAddress = client.formattedAddress(),
                                    serviceType = serviceType.trim(),
                                    scheduledDate = selectedDate,
                                    scheduledTime = selectedTime,
                                    notes = notes.trim().ifBlank { null },
                                )
                            )
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("save_appointment_button"),
                ) {
                    if (isBusy) {
                        CircularProgressIndicator(modifier = Modifier.size(22.dp), color = Color.White, strokeWidth = 2.dp)
                    } else {
                        Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Confirmar agendamento", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }
}
