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
import com.example.ui.components.WhatsAppQuoteOptionsDialog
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
    val todayBr = remember { BrazilUtils.currentDateBr() }
    val initialDate = remember(quote.scheduledDate) {
        val qDate = quote.scheduledDate.orEmpty()
        if (qDate.isNotBlank() && !BrazilUtils.isDateBeforeToday(qDate)) qDate else todayBr
    }
    val initialTime = remember(initialDate, quote.scheduledTime) {
        val qTime = quote.scheduledTime.orEmpty()
        if (qTime.isNotBlank() && !BrazilUtils.isDateTimeInPast(initialDate, qTime)) qTime else ""
    }
    var selectedDate by remember { mutableStateOf(initialDate) }
    var selectedTime by remember { mutableStateOf(initialTime) }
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
                blockPastDates = true,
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
                blockPastTimes = true,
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
                colors = ButtonDefaults.buttonColors(
                    containerColor = EmeraldSecondary,
                    contentColor = Color.White,
                ),
                onClick = {
                    when {
                        BrazilUtils.isDateBeforeToday(selectedDate) -> {
                            error = "Não é possível agendar em data anterior a hoje."
                            selectedDate = BrazilUtils.currentDateBr()
                            selectedTime = ""
                        }
                        selectedTime.isBlank() -> error = "Selecione um horário livre para gerar a $nextOsCode."
                        BrazilUtils.isTimePastToday(selectedDate, selectedTime) -> {
                            error = "Esse horário já passou hoje segundo o relógio do aparelho. Escolha um horário futuro ou outra data."
                            selectedTime = ""
                        }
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
    whatsappShowMaterialPrices: Boolean,
    whatsappShowTravelFee: Boolean,
    whatsappShowLaborValue: Boolean = true,
    isBusy: Boolean,
    onEnsurePublicLink: (Quote, showMaterialPrices: Boolean, showTravelFee: Boolean, showLaborValue: Boolean, (token: String, accessCode: String) -> Unit) -> Unit,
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
    var showWhatsAppOptions by remember { mutableStateOf(false) }
    var previewShowMaterialPrices by remember(quote.id, whatsappShowMaterialPrices) { mutableStateOf(whatsappShowMaterialPrices) }
    var previewShowTravelFee by remember(quote.id, whatsappShowTravelFee) { mutableStateOf(whatsappShowTravelFee) }
    var previewShowLaborValue by remember(quote.id, whatsappShowLaborValue) { mutableStateOf(whatsappShowLaborValue) }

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
                        Icon(Icons.Rounded.Link, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer)
                        Text(
                            text = "Link de aprovação do cliente",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                    }
                    Text(
                        text = publicUrl ?: "Toque abaixo para gerar o link público e a senha de 5 dígitos.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surface,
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
                                        color = MaterialTheme.colorScheme.primary,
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
                                        onEnsurePublicLink(quote, previewShowMaterialPrices, previewShowTravelFee, previewShowLaborValue, copyPinAction)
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
                                else onEnsurePublicLink(quote, previewShowMaterialPrices, previewShowTravelFee, previewShowLaborValue, copyAction)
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
                            onClick = { showWhatsAppOptions = true },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = WhatsAppGreen,
                                contentColor = Color.White,
                            ),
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
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(36.dp),
                        )
                        Text(
                            text = "Acesso protegido por senha",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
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
                                        onEnsurePublicLink(quote, previewShowMaterialPrices, previewShowTravelFee, previewShowLaborValue) { _, _ ->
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
                                        isUnlocked = true
                                        pinError = null
                                    }
                                }
                            },
                            enabled = !isBusy,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = NavyPrimary,
                                contentColor = Color.White,
                            ),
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
                        text = profile.businessName.ifBlank { profile.ownerName.ifBlank { "Lidaly" } },
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.primary,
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
                    val previewMaterials = WhatsAppHelper.formatMaterialsList(quote, previewShowMaterialPrices)
                    if (previewMaterials.isNotBlank()) {
                        Text("Materiais", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(previewMaterials, style = MaterialTheme.typography.bodySmall)
                    }
                    HorizontalDivider()
                    val laborCombined = quote.laborValue + quote.travelFee
                    val showBreakdown = previewShowLaborValue && (previewShowMaterialPrices || quote.materialsTotal <= 0.0)
                    if (showBreakdown && laborCombined > 0) {
                        DetailValueRow("Mão de obra", BrazilUtils.formatCurrency(laborCombined))
                    }
                    if (previewShowMaterialPrices && quote.materialsTotal > 0) {
                        DetailValueRow("Materiais", BrazilUtils.formatCurrency(quote.materialsTotal))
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
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = "Prévia somente leitura",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                        Text(
                            text = "Somente o cliente pode aprovar, recusar e agendar este orçamento pelo link e senha enviados no WhatsApp.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
                        )
                    }
                }
            }
            }
            Spacer(Modifier.height(24.dp))
        }
    }

    if (showWhatsAppOptions) {
        WhatsAppQuoteOptionsDialog(
            quote = quote,
            initialShowMaterialPrices = whatsappShowMaterialPrices,
            initialShowTravelFee = whatsappShowTravelFee,
            initialShowLaborValue = whatsappShowLaborValue,
            onDismiss = { showWhatsAppOptions = false },
            onSend = { showPrices, showTravel, showLabor ->
                showWhatsAppOptions = false
                previewShowMaterialPrices = showPrices
                previewShowTravelFee = showTravel
                previewShowLaborValue = showLabor
                onEnsurePublicLink(quote, showPrices, showTravel, showLabor) { token, pin ->
                    val link = "$cleanBase${sep}token=$token"
                    val msg = WhatsAppHelper.buildQuoteMessage(
                        profile = profile,
                        quote = quote,
                        publicApprovalUrl = link,
                        accessCode = pin,
                        showMaterialPrices = showPrices,
                        showTravelFee = showTravel,
                        showLaborValue = showLabor,
                    )
                    WhatsAppHelper.sendMessage(context, quote.clientPhone, msg)
                }
            },
        )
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
