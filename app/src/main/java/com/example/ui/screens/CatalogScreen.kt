package com.example.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.AppPreferences
import com.example.data.CatalogMaterial
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ProtectedDeleteDialog
import com.example.ui.components.SearchFilterBar
import com.example.ui.components.appTextFieldColors
import com.example.ui.theme.EmeraldSecondary
import com.example.util.BrazilUtils

val materialUnits = listOf("un", "m", "m²", "kg", "lt", "cx", "rl", "pç", "kit")

@Composable
fun CatalogScreen(
    items: List<CatalogMaterial>,
    isBusy: Boolean,
    deletePassword: String = AppPreferences.DEFAULT_DELETE_PASSWORD,
    onSave: (CatalogMaterial, () -> Unit) -> Unit,
    onDelete: (CatalogMaterial) -> Unit,
) {
    var search by remember { mutableStateOf("") }
    var editingItem by remember { mutableStateOf<CatalogMaterial?>(null) }
    var showForm by remember { mutableStateOf(false) }
    var deleteCandidate by remember { mutableStateOf<CatalogMaterial?>(null) }

    val filtered = remember(items, search) {
        if (search.isBlank()) items
        else items.filter {
            it.name.contains(search, ignoreCase = true) ||
                it.category.orEmpty().contains(search, ignoreCase = true) ||
                it.unit.contains(search, ignoreCase = true)
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                SearchFilterBar(
                    query = search,
                    onQueryChange = { search = it },
                    placeholder = "Buscar material, unidade ou categoria",
                    testTag = "catalog_search_input",
                )
            }

            if (filtered.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Rounded.Inventory2,
                        title = "Catálogo de materiais vazio",
                        message = "Cadastre cabos, disjuntores, tintas, tubos e insumos com unidade e preço para selecionar rapidamente nos orçamentos.",
                        actionLabel = "Adicionar material",
                        onAction = {
                            editingItem = null
                            showForm = true
                        },
                    )
                }
            } else {
                items(filtered, key = { it.id }) { mat ->
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surface,
                        shadowElevation = 1.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                editingItem = mat
                                showForm = true
                            }
                            .testTag("catalog_item_card"),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = mat.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                )
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Text(
                                        text = "Unidade: ${mat.unit}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    mat.category?.takeIf { it.isNotBlank() }?.let { cat ->
                                        Surface(
                                            color = MaterialTheme.colorScheme.primaryContainer,
                                            shape = RoundedCornerShape(999.dp),
                                        ) {
                                            Text(
                                                text = cat,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                            )
                                        }
                                    }
                                }
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = BrazilUtils.formatCurrency(mat.unitPrice),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = EmeraldSecondary,
                                    fontWeight = FontWeight.ExtraBold,
                                )
                                IconButton(onClick = {
                                    editingItem = mat
                                    showForm = true
                                }) {
                                    Icon(Icons.Rounded.Edit, contentDescription = "Editar material")
                                }
                                IconButton(onClick = { deleteCandidate = mat }) {
                                    Icon(
                                        Icons.Rounded.Delete,
                                        contentDescription = "Excluir material",
                                        tint = MaterialTheme.colorScheme.error,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        ExtendedFloatingActionButton(
            onClick = {
                editingItem = null
                showForm = true
            },
            icon = { Icon(Icons.Rounded.Add, contentDescription = null) },
            text = { Text("Novo Material") },
            containerColor = EmeraldSecondary,
            contentColor = Color.White,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp)
                .testTag("add_catalog_item_fab"),
        )
    }

    if (showForm) {
        CatalogItemFullScreenForm(
            existing = editingItem,
            isBusy = isBusy,
            onDismiss = { showForm = false },
            onConfirm = { saved ->
                onSave(saved) { showForm = false }
            },
        )
    }

    deleteCandidate?.let { mat ->
        ProtectedDeleteDialog(
            itemTitle = "material",
            itemDescription = "Deseja excluir \"${mat.name}\" do catálogo?",
            expectedPassword = deletePassword,
            onConfirmDelete = {
                onDelete(mat)
                deleteCandidate = null
            },
            onDismiss = { deleteCandidate = null },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CatalogItemFullScreenForm(
    existing: CatalogMaterial?,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (CatalogMaterial) -> Unit,
) {
    var name by remember(existing) { mutableStateOf(existing?.name.orEmpty()) }
    var unit by remember(existing) { mutableStateOf(existing?.unit ?: "un") }
    var priceInput by remember(existing) {
        mutableStateOf(existing?.unitPrice?.takeIf { it > 0 }?.toString().orEmpty())
    }
    var category by remember(existing) { mutableStateOf(existing?.category.orEmpty()) }
    var error by remember { mutableStateOf<String?>(null) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = MaterialTheme.colorScheme.background,
            topBar = {
                TopAppBar(
                    title = {
                        Text(
                            text = if (existing == null) "Novo Material" else "Editar Material",
                            fontWeight = FontWeight.Bold,
                        )
                    },
                    navigationIcon = {
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Voltar")
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background,
                    ),
                )
            },
        ) { padding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .consumeWindowInsets(padding)
                    .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime))
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it; error = null },
                    label = { Text("Nome do item *") },
                    placeholder = { Text("Ex: Cabo flexível 2,5mm") },
                    singleLine = true,
                    colors = appTextFieldColors(),
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
                Text("Unidade", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    materialUnits.forEach { u ->
                        FilterChip(
                            selected = unit == u,
                            onClick = { unit = u },
                            label = { Text(u) },
                        )
                    }
                }
                OutlinedTextField(
                    value = priceInput,
                    onValueChange = { priceInput = it; error = null },
                    label = { Text("Valor unitário (R$) *") },
                    placeholder = { Text("0,00") },
                    colors = appTextFieldColors(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = category,
                    onValueChange = { category = it },
                    label = { Text("Categoria (opcional)") },
                    placeholder = { Text("Elétrica, Hidráulica, Pintura...") },
                    singleLine = true,
                    colors = appTextFieldColors(),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
                error?.let {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            it,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(12.dp),
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                Button(
                    enabled = !isBusy,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = EmeraldSecondary,
                        contentColor = Color.White,
                    ),
                    shape = RoundedCornerShape(16.dp),
                    onClick = {
                        val price = BrazilUtils.parseCurrency(priceInput)
                        when {
                            name.isBlank() -> error = "Informe o nome do material."
                            price < 0.0 -> error = "Valor inválido."
                            else -> onConfirm(
                                CatalogMaterial(
                                    id = existing?.id.orEmpty(),
                                    name = name.trim(),
                                    unit = unit.ifBlank { "un" },
                                    unitPrice = price,
                                    category = category.trim().ifBlank { null },
                                )
                            )
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("save_catalog_item_button"),
                ) {
                    if (isBusy) {
                        CircularProgressIndicator(modifier = Modifier.size(22.dp), color = Color.White, strokeWidth = 2.dp)
                    } else {
                        Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Salvar Material", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
