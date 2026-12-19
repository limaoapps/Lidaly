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
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.unit.dp
import com.example.data.AppSettings
import com.example.data.ThemeMode
import com.example.ui.components.appTextFieldColors
import com.example.ui.theme.EmeraldSecondary
import com.example.ui.theme.NavyPrimary
import com.example.util.BrazilUtils

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    settings: AppSettings,
    userEmail: String?,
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
    var publicUrl by remember(settings.publicQuoteBaseUrl) { mutableStateOf(settings.publicQuoteBaseUrl) }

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
                    Icon(Icons.Rounded.Palette, contentDescription = null, tint = NavyPrimary)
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
                            onClick = { themeMode = mode },
                            label = { Text(mode.label) },
                            modifier = Modifier.testTag("theme_chip_${mode.name.lowercase()}"),
                        )
                    }
                }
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

                OutlinedTextField(
                    value = publicUrl,
                    onValueChange = { publicUrl = it },
                    label = { Text("URL pública de aprovação de orçamento") },
                    placeholder = { Text("https://seusite.web.app/orcamento.html") },
                    supportingText = {
                        Text("Para o link abrir no navegador, publique a pasta public/ no Firebase Hosting (firebase login && firebase deploy --only hosting) ou informe sua URL hospedada.")
                    },
                    colors = appTextFieldColors(),
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }

        // Cloud backup status
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.secondaryContainer,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier.padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    Icons.Rounded.CloudDone,
                    contentDescription = null,
                    tint = EmeraldSecondary,
                    modifier = Modifier.size(28.dp),
                )
                Spacer(Modifier.width(12.dp))
                Column {
                    Text(
                        text = "Backup em nuvem ativo",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = "Clientes, orçamentos, catálogo, visitas, agenda e OS sincronizados${userEmail?.let { " em $it" }.orEmpty()}.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                    )
                }
            }
        }

        Button(
            onClick = {
                onSave(
                    AppSettings(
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
                    )
                )
            },
            colors = ButtonDefaults.buttonColors(containerColor = EmeraldSecondary),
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

        Spacer(Modifier.height(24.dp))
    }
}
