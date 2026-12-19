package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.Quote
import com.example.data.QuoteStatus
import com.example.data.ScheduleConfig
import com.example.data.UserProfile
import com.example.ui.components.appTextFieldColors
import com.example.ui.theme.EmeraldSecondary
import com.example.ui.theme.NavyPrimary
import com.example.ui.theme.WhatsAppGreen
import com.example.util.BrazilUtils
import com.example.util.WhatsAppHelper

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ApproveQuoteFullScreen(
    quote: Quote,
    nextOsNumber: Long,
    scheduleConfig: ScheduleConfig,
    bookedSlotLabels: Set<String>,
    isBusy: Boolean,
    onConfirm: (scheduledDate: String, scheduledTime: String) -> Unit,
    onBack: () -> Unit,
) {
    BackHandler(onBack = onBack)

    val nextOsCode = BrazilUtils.formatOsNumber(nextOsNumber)
    var selectedDate by remember { mutableStateOf(quote.scheduledDate?.takeIf { it.isNotBlank() } ?: BrazilUtils.currentDateBr()) }
    var selectedTime by remember { mutableStateOf(quote.scheduledTime.orEmpty()) }
    var error by remember { mutableStateOf<String?>(null) }

    Column(modifier = Modifier.fillMaxSize()) {
        TopAppBar(
            title = { Text("Aprovar e gerar $nextOsCode", fontWeight = FontWeight.Bold) },
            navigationIcon = {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Voltar")
                }
            },
            colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = NavyPrimary,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = "${quote.displayCode} → $nextOsCode",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color(0xFFD7E5F8),
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = quote.clientName,
                        style = MaterialTheme.typography.titleLarge,
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = quote.serviceType,
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color(0xFFD7E5F8),
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = BrazilUtils.formatCurrency(quote.totalValue),
                        style = MaterialTheme.typography.headlineSmall,
                        color = Color.White,
                        fontWeight = FontWeight.ExtraBold,
                    )
                }
            }

            Text(
                text = "Escolha a data da execução",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
            CalendarMonthView(
                selectedDateBr = selectedDate,
                workDays = scheduleConfig.workDays,
                onSelectDate = {
                    selectedDate = it
                    selectedTime = ""
                    error = null
                },
            )

            Text(
                text = "Escolha um horário disponível ($selectedDate)",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
            AvailableSlotGrid(
                selectedDateBr = selectedDate,
                scheduleConfig = scheduleConfig,
                bookedSlotLabels = bookedSlotLabels,
                selectedTime = selectedTime,
                onSelectTime = {
                    selectedTime = it
                    error = null
                },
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
                colors = ButtonDefaults.buttonColors(containerColor = EmeraldSecondary),
                onClick = {
                    when {
                        selectedTime.isBlank() -> error = "Selecione um horário livre para gerar a $nextOsCode."
                        bookedSlotLabels.contains("${selectedDate}_${selectedTime}") -> error = "Este horário já foi reservado."
                        else -> onConfirm(selectedDate, selectedTime)
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("confirm_approve_generate_os_button"),
            ) {
                if (isBusy) {
                    CircularProgressIndicator(modifier = Modifier.size(22.dp), color = Color.White, strokeWidth = 2.dp)
                } else {
                    Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Gerar $nextOsCode",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PublicQuotePreviewScreen(
    profile: UserProfile,
    quote: Quote,
    scheduleConfig: ScheduleConfig,
    bookedSlotLabels: Set<String>,
    publicQuoteBaseUrl: String,
    isBusy: Boolean,
    onEnsurePublicLink: (Quote, (token: String, accessCode: String) -> Unit) -> Unit,
    onApproveWithSchedule: (scheduledDate: String, scheduledTime: String, accessCodeAttempt: String) -> Unit,
    onReject: (accessCodeAttempt: String) -> Unit,
    onMessage: (String) -> Unit,
    onBack: () -> Unit,
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    @Suppress("DEPRECATION")
    val clipboard = LocalClipboardManager.current

    var pinInput by remember(quote.id) { mutableStateOf("") }
    var pinError by remember(quote.id) { mutableStateOf<String?>(null) }
    var isUnlocked by remember(quote.id) { mutableStateOf(false) }
    var verifiedPin by remember(quote.id) { mutableStateOf("") }

    var showScheduler by remember { mutableStateOf(false) }
    var selectedDate by remember { mutableStateOf(BrazilUtils.currentDateBr()) }
    var selectedTime by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    val cleanBase = publicQuoteBaseUrl.trim().trimEnd('/')
    val sep = if (cleanBase.contains("?")) "&" else "?"
    val publicUrl = quote.publicToken?.takeIf { it.isNotBlank() }?.let { "$cleanBase${sep}token=$it" }
    val currentPin = quote.accessCode?.takeIf { it.length == 5 }
    val expectedHash = if (!quote.publicToken.isNullOrBlank() && currentPin != null) {
        BrazilUtils.sha256Hex("${quote.publicToken}:$currentPin")
    } else null

    Column(modifier = Modifier.fillMaxSize()) {
        TopAppBar(
            title = { Text("Página Pública do Cliente", fontWeight = FontWeight.Bold) },
            navigationIcon = {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Voltar")
                }
            },
            colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Public link share box
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(Icons.Rounded.Link, contentDescription = null, tint = NavyPrimary)
                        Text(
                            text = "Link de aprovação do cliente",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = NavyPrimary,
                        )
                    }
                    Text(
                        text = publicUrl ?: "Toque abaixo para gerar o link público e a senha de 5 dígitos.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color.White,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(Icons.Rounded.Key, contentDescription = null, tint = EmeraldSecondary, modifier = Modifier.size(18.dp))
                                Column {
                                    Text(
                                        text = "Senha exclusiva desta sessão",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    Text(
                                        text = currentPin ?: "-----",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = NavyPrimary,
                                    )
                                }
                            }
                            OutlinedButton(
                                onClick = {
                                    val copyPinAction: (String, String) -> Unit = { _, pin ->
                                        clipboard.setText(AnnotatedString(pin))
                                        onMessage("Senha de 5 dígitos copiada!")
                                    }
                                    val existingTok = quote.publicToken
                                    if (!existingTok.isNullOrBlank() && currentPin != null) {
                                        copyPinAction(existingTok, currentPin)
                                    } else {
                                        onEnsurePublicLink(quote, copyPinAction)
                                    }
                                },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("copy_quote_pin_button"),
                            ) {
                                Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(15.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Copiar senha")
                            }
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedButton(
                            onClick = {
                                val copyAction: (String, String) -> Unit = { token, pin ->
                                    val link = "$cleanBase${sep}token=$token"
                                    clipboard.setText(AnnotatedString("$link\nSenha: $pin"))
                                    onMessage("Link e senha copiados!")
                                }
                                val existing = quote.publicToken
                                if (!existing.isNullOrBlank() && currentPin != null) copyAction(existing, currentPin)
                                else onEnsurePublicLink(quote, copyAction)
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("copy_quote_link_button"),
                        ) {
                            Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Copiar link")
                        }
                        Button(
                            onClick = {
                                val sendAction: (String, String) -> Unit = { token, pin ->
                                    val link = "$cleanBase${sep}token=$token"
                                    val msg = WhatsAppHelper.buildQuoteMessage(profile, quote, link, pin)
                                    WhatsAppHelper.sendMessage(context, quote.clientPhone, msg)
                                }
                                val existing = quote.publicToken
                                if (!existing.isNullOrBlank() && currentPin != null) sendAction(existing, currentPin)
                                else onEnsurePublicLink(quote, sendAction)
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = WhatsAppGreen),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("send_public_link_whatsapp_button"),
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.Chat, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Enviar")
                        }
                    }
                }
            }

            // 5-digit session PIN gate (client view)
            if (!isUnlocked) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surface,
                    shadowElevation = 2.dp,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Lock,
                            contentDescription = null,
                            tint = NavyPrimary,
                            modifier = Modifier.size(36.dp),
                        )
                        Text(
                            text = "Acesso protegido por senha",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = NavyPrimary,
                            textAlign = TextAlign.Center,
                        )
                        Text(
                            text = "Visão do cliente (${quote.displayCode}): digite a senha exclusiva de 5 dígitos enviada no WhatsApp para visualizar, aceitar ou rejeitar.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                        OutlinedTextField(
                            value = pinInput,
                            onValueChange = { raw ->
                                pinInput = BrazilUtils.onlyDigits(raw).take(5)
                                pinError = null
                            },
                            label = { Text("Senha de 5 dígitos") },
                            placeholder = { Text("00000") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            colors = appTextFieldColors(),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("public_quote_pin_input"),
                        )
                        pinError?.let { msg ->
                            Text(
                                text = msg,
                                color = MaterialTheme.colorScheme.error,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                        Button(
                            onClick = {
                                when {
                                    expectedHash == null || quote.publicToken.isNullOrBlank() -> {
                                        onEnsurePublicLink(quote) { _, _ ->
                                            pinError = "Link e senha gerados! Digite a senha exibida acima."
                                        }
                                    }
                                    pinInput.length != 5 -> {
                                        pinError = "Digite os 5 dígitos da senha."
                                    }
                                    BrazilUtils.sha256Hex("${quote.publicToken}:$pinInput") != expectedHash -> {
                                        pinError = "Senha incorreta para este orçamento. Cada cliente possui uma senha exclusiva."
                                    }
                                    else -> {
                                        verifiedPin = pinInput
                                        isUnlocked = true
                                        pinError = null
                                    }
                                }
                            },
                            enabled = !isBusy,
                            colors = ButtonDefaults.buttonColors(containerColor = NavyPrimary),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("public_quote_unlock_button"),
                        ) {
                            Icon(Icons.Rounded.Key, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Acessar orçamento", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            } else {

            // Client-facing quote presentation card
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = 2.dp,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = profile.businessName.ifBlank { profile.ownerName.ifBlank { "Autônomo Pro" } },
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.ExtraBold,
                        color = NavyPrimary,
                    )
                    Text(
                        text = "${quote.displayCode} • ${quote.serviceType}",
                        style = MaterialTheme.typography.titleSmall,
                        color = EmeraldSecondary,
                        fontWeight = FontWeight.Bold,
                    )
                    HorizontalDivider()
                    Text("Cliente: ${quote.clientName}", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                    if (quote.description.isNotBlank()) {
                        Text("Descrição", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(quote.description, style = MaterialTheme.typography.bodyMedium)
                    }
                    if (quote.materials.isNotBlank()) {
                        Text("Materiais", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(quote.materials, style = MaterialTheme.typography.bodySmall)
                    }
                    HorizontalDivider()
                    DetailValueRow("Mão de obra", BrazilUtils.formatCurrency(quote.laborValue))
                    if (quote.materialsTotal > 0) {
                        DetailValueRow("Materiais", BrazilUtils.formatCurrency(quote.materialsTotal))
                    }
                    if (quote.travelFee > 0) {
                        DetailValueRow("Deslocamento", BrazilUtils.formatCurrency(quote.travelFee))
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Valor Total", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(
                            text = BrazilUtils.formatCurrency(quote.totalValue),
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = EmeraldSecondary,
                        )
                    }
                    if (quote.executionTerm.isNotBlank() || quote.warranty.isNotBlank()) {
                        HorizontalDivider()
                        if (quote.executionTerm.isNotBlank()) DetailValueRow("Prazo de execução", quote.executionTerm)
                        if (quote.warranty.isNotBlank()) DetailValueRow("Garantia", quote.warranty)
                    }
                }
            }

            if (quote.statusEnum == QuoteStatus.APPROVED) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text("Orçamento Aprovado", style = MaterialTheme.typography.titleMedium, color = EmeraldSecondary, fontWeight = FontWeight.Bold)
                        val whenText = listOfNotNull(quote.scheduledDate, quote.scheduledTime?.takeIf { it.isNotBlank() }).joinToString(" às ")
                        if (whenText.isNotBlank()) {
                            Text("Execução agendada para: $whenText", style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            } else if (quote.statusEnum == QuoteStatus.REJECTED) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.errorContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = "Orçamento recusado pelo cliente.",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(16.dp),
                    )
                }
            } else {
                if (!showScheduler) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        OutlinedButton(
                            onClick = { onReject(verifiedPin) },
                            enabled = !isBusy,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(52.dp)
                                .testTag("public_quote_reject_button"),
                        ) {
                            Icon(Icons.Rounded.Close, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                            Spacer(Modifier.width(6.dp))
                            Text("Rejeitar", color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold)
                        }
                        Button(
                            onClick = { showScheduler = true },
                            enabled = !isBusy,
                            colors = ButtonDefaults.buttonColors(containerColor = EmeraldSecondary),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(52.dp)
                                .testTag("public_quote_approve_button"),
                        ) {
                            Icon(Icons.Rounded.CheckCircle, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("Aprovar", fontWeight = FontWeight.Bold)
                        }
                    }
                } else {
                    Text(
                        text = "Escolha o dia desejado para a execução",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    CalendarMonthView(
                        selectedDateBr = selectedDate,
                        workDays = scheduleConfig.workDays,
                        onSelectDate = {
                            selectedDate = it
                            selectedTime = ""
                            error = null
                        },
                    )
                    Text(
                        text = "Horários livres ($selectedDate)",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    AvailableSlotGrid(
                        selectedDateBr = selectedDate,
                        scheduleConfig = scheduleConfig,
                        bookedSlotLabels = bookedSlotLabels,
                        selectedTime = selectedTime,
                        onSelectTime = {
                            selectedTime = it
                            error = null
                        },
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
                        colors = ButtonDefaults.buttonColors(containerColor = EmeraldSecondary),
                        shape = RoundedCornerShape(16.dp),
                        onClick = {
                            if (selectedTime.isBlank()) {
                                error = "Selecione um horário livre."
                            } else {
                                onApproveWithSchedule(selectedDate, selectedTime, verifiedPin)
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .testTag("public_quote_confirm_schedule_button"),
                    ) {
                        if (isBusy) {
                            CircularProgressIndicator(modifier = Modifier.size(22.dp), color = Color.White, strokeWidth = 2.dp)
                        } else {
                            Text("Confirmar aprovação e agendar", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun DetailValueRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
    }
}
