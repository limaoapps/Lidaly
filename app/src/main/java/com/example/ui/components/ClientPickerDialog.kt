package com.example.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.Client
import com.example.ui.theme.EmeraldSecondary
import com.example.ui.theme.NavyPrimary
import com.example.util.BrazilUtils

@Composable
fun SearchableClientPickerDialog(
    clients: List<Client>,
    selectedClientId: String?,
    onDismiss: () -> Unit,
    onSelect: (Client) -> Unit,
    searchTestTag: String = "client_picker_search_input",
) {
    var query by remember { mutableStateOf("") }
    val filtered = remember(clients, query) {
        val q = query.trim()
        val qDigits = BrazilUtils.onlyDigits(q)
        if (q.isEmpty()) clients
        else clients.filter { client ->
            client.fullName.contains(q, ignoreCase = true) ||
                client.tradeName.contains(q, ignoreCase = true) ||
                client.contactPerson.contains(q, ignoreCase = true) ||
                client.phone.contains(q, ignoreCase = true) ||
                client.city.contains(q, ignoreCase = true) ||
                client.street.contains(q, ignoreCase = true) ||
                client.cpf.contains(q, ignoreCase = true) ||
                (qDigits.isNotEmpty() && (
                    BrazilUtils.onlyDigits(client.cpf).contains(qDigits) ||
                        BrazilUtils.onlyDigits(client.phone).contains(qDigits) ||
                        BrazilUtils.onlyDigits(client.secondaryPhone).contains(qDigits)
                    ))
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime))
                .padding(horizontal = 20.dp, vertical = 16.dp),
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Selecionar cliente",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Fechar")
                    }
                }

                SearchFilterBar(
                    query = query,
                    onQueryChange = { query = it },
                    placeholder = "Buscar por nome, empresa, CPF/CNPJ ou telefone...",
                    testTag = searchTestTag,
                )

                if (filtered.isEmpty()) {
                    Text(
                        text = "Nenhum cliente encontrado para \"$query\".",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 16.dp),
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = false)
                            .heightIn(max = 360.dp),
                    ) {
                        items(filtered, key = { it.id }) { client ->
                            val isSelected = client.id == selectedClientId
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onSelect(client) }
                                    .padding(vertical = 12.dp, horizontal = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            text = client.displayName(),
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = if (isSelected) EmeraldSecondary else MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f, fill = false),
                                        )
                                        if (client.isPjClient()) {
                                            Spacer(Modifier.width(6.dp))
                                            Surface(
                                                shape = RoundedCornerShape(6.dp),
                                                color = NavyPrimary.copy(alpha = 0.12f),
                                            ) {
                                                Text(
                                                    text = "PJ",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = NavyPrimary,
                                                    fontWeight = FontWeight.Bold,
                                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                                                )
                                            }
                                        }
                                    }
                                    val sub = buildString {
                                        val formattedPhone = BrazilUtils.formatPhone(client.phone).ifBlank { client.phone }
                                        if (formattedPhone.isNotBlank()) append(formattedPhone)
                                        if (client.cpf.isNotBlank()) {
                                            if (isNotEmpty()) append(" • ")
                                            append("${client.documentTag()}: ${client.formattedDocument()}")
                                        }
                                        val addr = client.formattedAddress()
                                        if (addr.isNotBlank()) {
                                            if (isNotEmpty()) append(" • ")
                                            append(addr)
                                        }
                                    }
                                    if (sub.isNotBlank()) {
                                        Text(
                                            text = sub,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                                if (isSelected) {
                                    Icon(
                                        Icons.Rounded.CheckCircle,
                                        contentDescription = "Selecionado",
                                        tint = EmeraldSecondary,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                            }
                            HorizontalDivider()
                        }
                    }
                }
            }
        }
    }
}
