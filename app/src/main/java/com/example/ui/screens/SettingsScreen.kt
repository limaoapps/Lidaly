package com.example.ui.screens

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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Business
import androidx.compose.foundation.clickable
import androidx.compose.material.icons.rounded.AutoDelete
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PrivacyTip
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.data.AppPreferences
import com.example.data.AppSettings
import com.example.data.ThemeMode
import com.example.ui.components.appTextFieldColors
import com.example.ui.theme.EmeraldSecondary
import com.example.ui.theme.NavyPrimary
import com.example.ui.theme.ProGold
import com.example.util.BrazilUtils
import com.example.util.GoogleDriveBackupManager
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    settings: AppSettings,
    userEmail: String?,
    isPro: Boolean = false,
    isDriveBusy: Boolean = false,
    isCleanupBusy: Boolean = false,
    driveStatusMessage: String? = null,
    localMediaSizeBytes: Long = 0L,
    localMediaFilesCount: Int = 0,
    onOpenProfile: () -> Unit = {},
    onThemeModeChange: (ThemeMode) -> Unit,
    onToggleAutoDriveBackup: (Boolean) -> Unit = {},
    onBackupToDrive: () -> Unit = {},
    onRestoreFromDrive: () -> Unit = {},
    onCleanupCloudNow: () -> Unit = {},
    onOpenProUpgrade: () -> Unit = {},
    onOpenPrivacyPolicy: () -> Unit = {},
    onRequestDeleteAccount: () -> Unit = {},
    onSave: (AppSettings) -> Unit,
) {
    var themeMode by remember(settings.themeMode) { mutableStateOf(settings.themeMode) }
    var executionTerm by remember(settings.defaultExecutionTerm) { mutableStateOf(settings.defaultExecutionTerm) }
    var warranty by remember(settings.defaultWarranty) {
        mutableStateOf(
            if (settings.defaultWarranty in BrazilUtils.warrantyOptions) settings.defaultWarranty else "90 dias"
        )
    }
    var warrantyExpanded by remember { mutableStateOf(false) }
    var validityDays by remember(settings.quoteValidityDays) { mutableStateOf(settings.quoteValidityDays) }
    var completionMsg by remember(settings.completionMessage) { mutableStateOf(settings.completionMessage) }
    val publicUrl = settings.publicQuoteBaseUrl.ifBlank {
        "https://gen-lang-client-0704550382.web.app/orcamento.html"
    }
    var waShowMaterialPrices by remember(settings.whatsappShowMaterialPrices) { mutableStateOf(settings.whatsappShowMaterialPrices) }
    var waShowTravelFee by remember(settings.whatsappShowTravelFee) { mutableStateOf(settings.whatsappShowTravelFee) }
    var currentPinInput by remember { mutableStateOf("") }
    var newPinInput by remember { mutableStateOf("") }
    var confirmPinInput by remember { mutableStateOf("") }
    var pinError by remember { mutableStateOf<String?>(null) }

    var appLockEnabled by remember(settings.appLockEnabled) { mutableStateOf(settings.appLockEnabled) }
    var currentAccessPin by remember { mutableStateOf("") }
    var newAccessPin by remember { mutableStateOf("") }
    var confirmAccessPin by remember { mutableStateOf("") }
    var accessPinError by remember { mutableStateOf<String?>(null) }
    var showRestoreConfirmDialog by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Appearance card
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surface,
            shadowElevation = 1.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Palette, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Aparência",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                }
                Text(
                    text = "Escolha o tema visual do aplicativo (paleta azul, verde e fundo suave).",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    ThemeMode.entries.forEach { mode ->
                        FilterChip(
                            selected = themeMode == mode,
                            onClick = {
                                themeMode = mode
                                onThemeModeChange(mode)
                            },
                            label = { Text(mode.label) },
                            modifier = Modifier.testTag("theme_chip_${mode.name.lowercase()}"),
                        )
                    }
                }
            }
        }

        // Company / installer data shortcut card
        Surface(
            onClick = onOpenProfile,
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surface,
            shadowElevation = 1.dp,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("settings_open_profile_card"),
        ) {
            Row(
                modifier = Modifier.padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Rounded.Business, contentDescription = null, tint = EmeraldSecondary)
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Dados da empresa / instalador",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = "Nome, CPF/CNPJ, WhatsApp, endereço e logo usados nos PDFs",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Icon(
                    Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = "Abrir perfil",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        // Quote defaults card
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surface,
            shadowElevation = 1.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Tune, contentDescription = null, tint = EmeraldSecondary)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Padrões de orçamento e mensagens",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = executionTerm,
                        onValueChange = { executionTerm = it },
                        label = { Text("Prazo padrão") },
                        placeholder = { Text("2 dias úteis") },
                        singleLine = true,
                        colors = appTextFieldColors(),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f),
                    )
                    ExposedDropdownMenuBox(
                        expanded = warrantyExpanded,
                        onExpandedChange = { warrantyExpanded = !warrantyExpanded },
                        modifier = Modifier.weight(1f),
                    ) {
                        OutlinedTextField(
                            value = warranty,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Garantia padrão") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = warrantyExpanded) },
                            singleLine = true,
                            colors = appTextFieldColors(),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable),
                        )
                        ExposedDropdownMenu(
                            expanded = warrantyExpanded,
                            onDismissRequest = { warrantyExpanded = false },
                            containerColor = MaterialTheme.colorScheme.surface,
                        ) {
                            BrazilUtils.warrantyOptions.forEach { option ->
                                DropdownMenuItem(
                                    text = { Text(option) },
                                    onClick = {
                                        warranty = option
                                        warrantyExpanded = false
                                    },
                                )
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = validityDays,
                    onValueChange = { input -> validityDays = input.filter { it.isDigit() }.take(3) },
                    label = { Text("Validade do orçamento (dias)") },
                    colors = appTextFieldColors(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                )

                OutlinedTextField(
                    value = completionMsg,
                    onValueChange = { completionMsg = it },
                    label = { Text("Mensagem padrão de conclusão (WhatsApp)") },
                    colors = appTextFieldColors(),
                    minLines = 2,
                    maxLines = 4,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                )

                // Read-only protected public approval URL info
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_public_url_readonly"),
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Link,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = "URL pública de aprovação (somente leitura)",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Spacer(Modifier.weight(1f))
                            Icon(
                                imageVector = Icons.Rounded.Lock,
                                contentDescription = "Protegido contra edição",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(14.dp),
                            )
                        }
                        Text(
                            text = publicUrl,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = "Este endereço fica bloqueado contra edição para evitar alterações acidentais no link enviado aos clientes.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }

        // WhatsApp message visibility defaults card
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surface,
            shadowElevation = 1.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.AutoMirrored.Rounded.Chat, contentDescription = null, tint = EmeraldSecondary)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Mensagem do WhatsApp (padrão)",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                }
                Text(
                    text = "Defina o padrão ao enviar orçamentos. Você também pode alterar na hora de enviar.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                        Text("Mostrar valores dos materiais", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                        Text("A lista de materiais sempre vai na mensagem.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(
                        checked = waShowMaterialPrices,
                        onCheckedChange = { waShowMaterialPrices = it },
                        colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = EmeraldSecondary),
                        modifier = Modifier.testTag("settings_wa_show_material_prices"),
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                        Text("Mostrar deslocamento", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                        Text("Se desativado, oculta a linha mas mantém o valor total.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(
                        checked = waShowTravelFee,
                        onCheckedChange = { waShowTravelFee = it },
                        colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = EmeraldSecondary),
                        modifier = Modifier.testTag("settings_wa_show_travel_fee"),
                    )
                }
            }
        }

        // Delete protection password card
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surface,
            shadowElevation = 1.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Proteção de exclusão",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (settings.deletePassword == AppPreferences.DEFAULT_DELETE_PASSWORD) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.secondaryContainer
                        },
                    ) {
                        Text(
                            text = if (settings.deletePassword == AppPreferences.DEFAULT_DELETE_PASSWORD) {
                                "Padrão: 1234"
                            } else {
                                "Personalizada"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (settings.deletePassword == AppPreferences.DEFAULT_DELETE_PASSWORD) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                EmeraldSecondary
                            },
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        )
                    }
                }
                Text(
                    text = "Senha de 4 dígitos exigida para confirmar qualquer exclusão no sistema (OS, orçamentos, clientes, agenda, visitas, catálogo, despesas, fotos e comprovantes). Deixe em branco para manter a senha atual.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = currentPinInput,
                    onValueChange = {
                        currentPinInput = it.filter(Char::isDigit).take(4)
                        pinError = null
                    },
                    label = { Text("Senha atual (4 dígitos)") },
                    placeholder = { Text("••••") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    colors = appTextFieldColors(),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_current_delete_pin"),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = newPinInput,
                        onValueChange = {
                            newPinInput = it.filter(Char::isDigit).take(4)
                            pinError = null
                        },
                        label = { Text("Nova senha") },
                        placeholder = { Text("4 dígitos") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        colors = appTextFieldColors(),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("settings_new_delete_pin"),
                    )
                    OutlinedTextField(
                        value = confirmPinInput,
                        onValueChange = {
                            confirmPinInput = it.filter(Char::isDigit).take(4)
                            pinError = null
                        },
                        label = { Text("Confirmar") },
                        placeholder = { Text("4 dígitos") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        colors = appTextFieldColors(),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("settings_confirm_delete_pin"),
                    )
                }
                pinError?.let { msg ->
                    Text(
                        text = msg,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }

        // App access PIN lock card
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surface,
            shadowElevation = 1.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            val hasAccessPin = settings.appLockPinHash.isNotBlank()
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Rounded.Shield, contentDescription = null, tint = EmeraldSecondary)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Senha de acesso ao app",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    Switch(
                        checked = appLockEnabled,
                        onCheckedChange = { enabled ->
                            appLockEnabled = enabled
                            accessPinError = null
                        },
                        colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = EmeraldSecondary),
                        modifier = Modifier.testTag("settings_app_lock_switch"),
                    )
                }
                Text(
                    text = if (hasAccessPin) {
                        "Exige uma senha de 4 dígitos ao abrir o app. Deixe os campos em branco para manter a senha atual."
                    } else {
                        "Crie uma senha de 4 dígitos para bloquear a abertura do app e proteger seus dados."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (hasAccessPin) {
                    OutlinedTextField(
                        value = currentAccessPin,
                        onValueChange = {
                            currentAccessPin = it.filter(Char::isDigit).take(4)
                            accessPinError = null
                        },
                        label = { Text("Senha de acesso atual") },
                        placeholder = { Text("••••") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        colors = appTextFieldColors(),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_current_access_pin"),
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = newAccessPin,
                        onValueChange = {
                            newAccessPin = it.filter(Char::isDigit).take(4)
                            accessPinError = null
                        },
                        label = { Text(if (hasAccessPin) "Nova senha" else "Criar senha") },
                        placeholder = { Text("4 dígitos") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        colors = appTextFieldColors(),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("settings_new_access_pin"),
                    )
                    OutlinedTextField(
                        value = confirmAccessPin,
                        onValueChange = {
                            confirmAccessPin = it.filter(Char::isDigit).take(4)
                            accessPinError = null
                        },
                        label = { Text("Confirmar") },
                        placeholder = { Text("4 dígitos") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        colors = appTextFieldColors(),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("settings_confirm_access_pin"),
                    )
                }
                accessPinError?.let { msg ->
                    Text(
                        text = msg,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }

        // Google Drive backup (Pro), restore, and automatic cloud cleanup card
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surface,
            shadowElevation = 1.dp,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("settings_drive_backup_card"),
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(
                            Icons.Rounded.CloudDone,
                            contentDescription = null,
                            tint = EmeraldSecondary,
                            modifier = Modifier.size(26.dp),
                        )
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "Backup no Google Drive",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = userEmail?.takeIf { it.isNotBlank() }
                                    ?.let { "Conta: $it" }
                                    ?: "Vinculado à sua conta Google",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (isPro) MaterialTheme.colorScheme.secondaryContainer else ProGold,
                        modifier = if (!isPro) {
                            Modifier.clickable { onOpenProUpgrade() }
                        } else Modifier,
                    ) {
                        Text(
                            text = if (isPro) "PRO ATIVO" else "PRO",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isPro) EmeraldSecondary else Color(0xFF422006),
                            fontWeight = FontWeight.ExtraBold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        )
                    }
                }

                Text(
                    text = "Clientes, orçamentos, catálogo, visitas, agenda e OS já ficam sincronizados na nuvem. O backup no Google Drive guarda suas fotos, comprovantes, assinaturas e logo na pasta oculta do app (igual ao WhatsApp) para restaurar se trocar de celular.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        val lastBackupText = if (settings.lastDriveBackupAtMillis > 0L) {
                            val formatted = formatTimestampPtBr(settings.lastDriveBackupAtMillis)
                            val sizeStr = GoogleDriveBackupManager.formatBytes(settings.lastDriveBackupSizeBytes)
                            "Último backup: $formatted • ${settings.lastDriveBackupFilesCount} arq. ($sizeStr)"
                        } else {
                            "Nenhum backup de fotos/comprovantes feito neste aparelho ainda."
                        }
                        Text(
                            text = lastBackupText,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        if (settings.lastDriveBackupEmail.isNotBlank()) {
                            Text(
                                text = "Salvo em: ${settings.lastDriveBackupEmail}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Text(
                            text = "Arquivos locais prontos: $localMediaFilesCount arquivo(s) (${GoogleDriveBackupManager.formatBytes(localMediaSizeBytes)})",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                driveStatusMessage?.takeIf { it.isNotBlank() }?.let { msg ->
                    Text(
                        text = msg,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                        Text(
                            text = "Backup automático no Google Drive",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = if (isPro) {
                                "Atualiza o backup automaticamente uma vez por dia ao abrir o app."
                            } else {
                                "Disponível no Lidaly Pro (R$ 29,90/mês)."
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(
                        checked = isPro && settings.autoDriveBackupEnabled,
                        onCheckedChange = { enabled ->
                            if (isPro) {
                                onToggleAutoDriveBackup(enabled)
                            } else {
                                onOpenProUpgrade()
                            }
                        },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.White,
                            checkedTrackColor = EmeraldSecondary,
                        ),
                        modifier = Modifier.testTag("settings_auto_drive_backup_switch"),
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Button(
                        onClick = {
                            if (isPro) onBackupToDrive() else onOpenProUpgrade()
                        },
                        enabled = !isDriveBusy,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = EmeraldSecondary,
                            contentColor = Color.White,
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("settings_drive_backup_button"),
                    ) {
                        if (isDriveBusy) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                color = Color.White,
                                strokeWidth = 2.dp,
                            )
                        } else {
                            Icon(Icons.Rounded.Backup, contentDescription = null, modifier = Modifier.size(18.dp))
                        }
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (isPro) "Fazer backup" else "Ativar Pro",
                            maxLines = 1,
                        )
                    }
                    OutlinedButton(
                        onClick = {
                            if (isPro) showRestoreConfirmDialog = true else onOpenProUpgrade()
                        },
                        enabled = !isDriveBusy,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("settings_drive_restore_button"),
                    ) {
                        Icon(Icons.Rounded.CloudDownload, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Restaurar", maxLines = 1)
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                // Automatic cloud cleanup subsection (available for Free & Pro)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f).padding(end = 8.dp),
                    ) {
                        Icon(
                            Icons.Rounded.AutoDelete,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Column {
                            Text(
                                text = "Limpeza automática da nuvem",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = "Fotos e comprovantes temporários são removidos da nuvem após download ou resolução.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            if (settings.lastCloudCleanupAtMillis > 0L) {
                                Text(
                                    text = "Última limpeza: ${formatTimestampPtBr(settings.lastCloudCleanupAtMillis)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = EmeraldSecondary,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                        }
                    }
                }

                OutlinedButton(
                    onClick = onCleanupCloudNow,
                    enabled = !isCleanupBusy,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("settings_cloud_cleanup_button"),
                ) {
                    if (isCleanupBusy) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                        )
                    } else {
                        Icon(Icons.Rounded.AutoDelete, contentDescription = null, modifier = Modifier.size(18.dp))
                    }
                    Spacer(Modifier.width(8.dp))
                    Text("Limpar agora", maxLines = 1)
                }
            }
        }

        Button(
            onClick = {
                val wantsPinChange = currentPinInput.isNotEmpty() || newPinInput.isNotEmpty() || confirmPinInput.isNotEmpty()
                val updatedDeletePassword = if (wantsPinChange) {
                    when {
                        currentPinInput != settings.deletePassword -> {
                            pinError = "A senha atual está incorreta."
                            return@Button
                        }
                        newPinInput.length != 4 -> {
                            pinError = "A nova senha deve ter exatamente 4 dígitos."
                            return@Button
                        }
                        newPinInput != confirmPinInput -> {
                            pinError = "A confirmação não confere com a nova senha."
                            return@Button
                        }
                        else -> newPinInput
                    }
                } else {
                    settings.deletePassword
                }
                val wantsAccessPinChange = currentAccessPin.isNotEmpty() || newAccessPin.isNotEmpty() || confirmAccessPin.isNotEmpty()
                val hasAccessPin = settings.appLockPinHash.isNotBlank()
                val updatedAccessPinHash = when {
                    wantsAccessPinChange -> {
                        if (hasAccessPin && AppPreferences.hashAppLockPin(currentAccessPin) != settings.appLockPinHash) {
                            accessPinError = "A senha de acesso atual está incorreta."
                            return@Button
                        }
                        if (newAccessPin.length != 4) {
                            accessPinError = "A nova senha de acesso deve ter exatamente 4 dígitos."
                            return@Button
                        }
                        if (newAccessPin != confirmAccessPin) {
                            accessPinError = "A confirmação não confere com a nova senha de acesso."
                            return@Button
                        }
                        AppPreferences.hashAppLockPin(newAccessPin)
                    }
                    appLockEnabled && !hasAccessPin -> {
                        accessPinError = "Defina uma senha de 4 dígitos para ativar o bloqueio do app."
                        return@Button
                    }
                    else -> settings.appLockPinHash
                }
                val finalLockEnabled = if (wantsAccessPinChange) true else (appLockEnabled && updatedAccessPinHash.isNotBlank())

                currentPinInput = ""
                newPinInput = ""
                confirmPinInput = ""
                pinError = null
                currentAccessPin = ""
                newAccessPin = ""
                confirmAccessPin = ""
                accessPinError = null
                onSave(
                    settings.copy(
                        themeMode = themeMode,
                        defaultExecutionTerm = executionTerm.trim().ifBlank { "2 dias úteis" },
                        defaultWarranty = warranty,
                        quoteValidityDays = validityDays.filter { it.isDigit() }.ifBlank { "15" },
                        completionMessage = completionMsg.trim().ifBlank {
                            "Seu serviço foi concluído com sucesso. Obrigado pela confiança."
                        },
                        publicQuoteBaseUrl = publicUrl.trim().ifBlank {
                            "https://gen-lang-client-0704550382.web.app/orcamento.html"
                        },
                        deletePassword = updatedDeletePassword,
                        whatsappShowMaterialPrices = waShowMaterialPrices,
                        whatsappShowTravelFee = waShowTravelFee,
                        whatsappShowLaborValue = true,
                        appLockEnabled = finalLockEnabled,
                        appLockPinHash = updatedAccessPinHash,
                    )
                )
            },
            colors = ButtonDefaults.buttonColors(
                containerColor = EmeraldSecondary,
                contentColor = Color.White,
            ),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
                .testTag("save_settings_button"),
        ) {
            Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
            Text(
                text = "Salvar configurações",
                color = Color.White,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
        }

        // Privacy Policy, Terms, and Account Deletion card
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surface,
            shadowElevation = 1.dp,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("settings_privacy_account_card"),
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.PrivacyTip, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Privacidade, Termos e Conta",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                }
                OutlinedButton(
                    onClick = onOpenPrivacyPolicy,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("settings_open_privacy_policy_button"),
                ) {
                    Icon(Icons.Rounded.PrivacyTip, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Política de Privacidade e Termos", maxLines = 1)
                }
                OutlinedButton(
                    onClick = onRequestDeleteAccount,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = MaterialTheme.colorScheme.error,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("settings_delete_account_button"),
                ) {
                    Icon(Icons.Rounded.DeleteForever, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Excluir minha conta e dados", maxLines = 1)
                }
            }
        }

        Spacer(Modifier.height(24.dp))
    }

    if (showRestoreConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showRestoreConfirmDialog = false },
            containerColor = MaterialTheme.colorScheme.surface,
            title = {
                Text(
                    text = "Restaurar do Google Drive",
                    fontWeight = FontWeight.Bold,
                )
            },
            text = {
                Text(
                    text = "Vamos buscar o último backup salvo na pasta oculta do Google Drive da conta ${userEmail.orEmpty().ifBlank { "conectada" }} e restaurar todas as fotos, comprovantes, assinaturas e logo neste aparelho.\n\nOs registros (clientes, orçamentos, OS e financeiro) já sincronizam automaticamente pela sua conta Google.",
                    style = MaterialTheme.typography.bodyMedium,
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showRestoreConfirmDialog = false
                        onRestoreFromDrive()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = EmeraldSecondary,
                        contentColor = Color.White,
                    ),
                    modifier = Modifier.testTag("confirm_drive_restore_button"),
                ) {
                    Text("Restaurar agora")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showRestoreConfirmDialog = false },
                    modifier = Modifier.testTag("cancel_drive_restore_button"),
                ) {
                    Text("Cancelar")
                }
            },
        )
    }
}

private fun formatTimestampPtBr(millis: Long): String {
    if (millis <= 0L) return ""
    return runCatching {
        SimpleDateFormat("dd/MM/yyyy 'às' HH:mm", Locale.forLanguageTag("pt-BR")).format(Date(millis))
    }.getOrDefault("")
}
