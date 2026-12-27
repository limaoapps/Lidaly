package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddAPhoto
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.Business
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.AppLockGuard
import com.example.data.Client
import com.example.data.ClientType
import com.example.data.ViaCepResponse
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ProtectedDeleteDialog
import com.example.ui.components.SearchFilterBar
import com.example.ui.components.SwipeDeleteHint
import com.example.ui.components.SwipeToDeleteCardContainer
import com.example.ui.components.appTextFieldColors
import com.example.ui.theme.EmeraldSecondary
import com.example.ui.theme.NavyPrimary
import com.example.ui.theme.WhatsAppGreen
import com.example.util.BrazilUtils
import com.example.util.CepVisualTransformation
import com.example.util.CnpjVisualTransformation
import com.example.util.CpfVisualTransformation
import com.example.util.FileStorageHelper
import com.example.util.PhoneVisualTransformation
import com.example.util.WhatsAppHelper
import kotlinx.coroutines.launch
import java.io.File

@Composable
fun ClientsScreen(
    clients: List<Client>,
    deletePassword: String,
    serviceCountsByClientId: Map<String, Int> = emptyMap(),
    onAddClient: () -> Unit,
    onOpenClientDetail: (Client) -> Unit,
    onEditClient: (Client) -> Unit,
    onDeleteClient: (Client) -> Unit,
) {
    val context = LocalContext.current
    var searchQuery by remember { mutableStateOf("") }
    var deleteCandidate by remember { mutableStateOf<Client?>(null) }

    val filtered = remember(clients, searchQuery) {
        val q = searchQuery.trim()
        val qDigits = BrazilUtils.onlyDigits(q)
        if (q.isEmpty()) clients
        else clients.filter {
            it.fullName.contains(q, ignoreCase = true) ||
                it.tradeName.contains(q, ignoreCase = true) ||
                it.contactPerson.contains(q, ignoreCase = true) ||
                it.cpf.contains(q, ignoreCase = true) ||
                (qDigits.isNotEmpty() && BrazilUtils.onlyDigits(it.cpf).contains(qDigits)) ||
                it.city.contains(q, ignoreCase = true) ||
                it.phone.contains(q) ||
                it.secondaryPhone.contains(q) ||
                (qDigits.isNotEmpty() && (BrazilUtils.onlyDigits(it.phone).contains(qDigits) || BrazilUtils.onlyDigits(it.secondaryPhone).contains(qDigits)))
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
                    query = searchQuery,
                    onQueryChange = { searchQuery = it },
                    placeholder = "Buscar por nome, empresa, CPF/CNPJ ou cidade",
                    testTag = "clients_search_input",
                )
            }

            if (filtered.isNotEmpty()) {
                item { SwipeDeleteHint() }
            }

            if (filtered.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Rounded.People,
                        title = if (clients.isEmpty()) "Nenhum cliente cadastrado" else "Nenhum cliente encontrado",
                        message = if (clients.isEmpty()) {
                            "Cadastre Pessoa Física ou Jurídica com validação de CPF/CNPJ e busca de endereço pelo ViaCEP."
                        } else {
                            "Tente buscar por outro termo ou cadastre um novo cliente."
                        },
                        actionLabel = "Cadastrar cliente",
                        onAction = onAddClient,
                    )
                }
            } else {
                items(filtered, key = { it.id }) { client ->
                    val clientDisplayName = client.displayName()
                    SwipeToDeleteCardContainer(
                        onSwipeToDelete = { deleteCandidate = client },
                        testTag = "client_swipe_${client.id}",
                    ) {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.surface,
                            shadowElevation = 1.dp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onOpenClientDetail(client) }
                                .testTag("client_item_card"),
                        ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                val initials = remember(clientDisplayName) {
                                    clientDisplayName
                                        .trim()
                                        .split(Regex("\\s+"))
                                        .filter { it.isNotBlank() }
                                        .take(2)
                                        .joinToString("") { it.first().uppercase() }
                                        .ifBlank { "C" }
                                }
                                val avatarFile = remember(client.photoPath) {
                                    client.photoPath?.takeIf { it.isNotBlank() }?.let { File(it) }?.takeIf { it.exists() }
                                }
                                Row(
                                    modifier = Modifier.weight(1f),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(44.dp)
                                            .clip(if (client.isPjClient()) RoundedCornerShape(12.dp) else CircleShape)
                                            .background(NavyPrimary),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        if (avatarFile != null) {
                                            AsyncImage(
                                                model = avatarFile,
                                                contentDescription = "Foto de $clientDisplayName",
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.fillMaxSize(),
                                            )
                                        } else if (client.isPjClient()) {
                                            Icon(
                                                imageVector = Icons.Rounded.Business,
                                                contentDescription = "Pessoa Jurídica",
                                                tint = Color.White,
                                                modifier = Modifier.size(22.dp),
                                            )
                                        } else {
                                            Text(
                                                text = initials,
                                                style = MaterialTheme.typography.titleSmall,
                                                color = Color.White,
                                                fontWeight = FontWeight.Bold,
                                            )
                                        }
                                    }
                                    Spacer(Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        ) {
                                            Text(
                                                text = clientDisplayName,
                                                style = MaterialTheme.typography.titleMedium,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f, fill = false),
                                            )
                                            if (client.isPjClient()) {
                                                Surface(
                                                    shape = RoundedCornerShape(6.dp),
                                                    color = NavyPrimary.copy(alpha = 0.12f),
                                                ) {
                                                    Text(
                                                        text = "PJ",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = NavyPrimary,
                                                        fontWeight = FontWeight.ExtraBold,
                                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                                    )
                                                }
                                            }
                                        }
                                        if (client.isPjClient() && client.tradeName.isNotBlank() && !client.tradeName.equals(client.fullName, ignoreCase = true)) {
                                            Text(
                                                text = client.fullName,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                        val contactLine = buildString {
                                            if (client.cpf.isNotBlank()) {
                                                append("${client.documentTag()}: ${client.formattedDocument()}  •  ")
                                            }
                                            append(BrazilUtils.formatPhone(client.phone).ifBlank { client.phone })
                                        }
                                        Text(
                                            text = contactLine,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        if (client.isPjClient() && client.contactPerson.isNotBlank()) {
                                            Text(
                                                text = "Contato: ${client.contactPerson}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.primary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                    }
                                }
                                Row {
                                    IconButton(
                                        onClick = {
                                            WhatsAppHelper.sendMessage(
                                                context,
                                                client.phone,
                                                "Olá, $clientDisplayName! Aqui é do atendimento profissional.",
                                            )
                                        },
                                    ) {
                                        Icon(
                                            Icons.AutoMirrored.Rounded.Chat,
                                            contentDescription = "Enviar WhatsApp",
                                            tint = WhatsAppGreen,
                                        )
                                    }
                                    IconButton(onClick = { onEditClient(client) }) {
                                        Icon(Icons.Rounded.Edit, contentDescription = "Editar cliente")
                                    }
                                }
                            }
                            Spacer(Modifier.height(6.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    Icons.Rounded.LocationOn,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(Modifier.width(4.dp))
                                val addrText = buildString {
                                    append(client.formattedAddress())
                                    if (client.cep.isNotBlank()) append(" • CEP ${BrazilUtils.formatCep(client.cep)}")
                                }
                                Text(
                                    text = addrText,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            val svcCount = serviceCountsByClientId[client.id] ?: 0
                            Spacer(Modifier.height(8.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                                ) {
                                    Text(
                                        text = when (svcCount) {
                                            0 -> "Ver detalhes e histórico"
                                            1 -> "1 registro no histórico • Toque para ver"
                                            else -> "$svcCount registros no histórico • Toque para ver"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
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
            onClick = onAddClient,
            icon = { Icon(Icons.Rounded.Add, contentDescription = null) },
            text = { Text("Novo Cliente") },
            containerColor = EmeraldSecondary,
            contentColor = Color.White,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp)
                .testTag("add_client_fab"),
        )
    }

    deleteCandidate?.let { client ->
        val label = client.displayName()
        ProtectedDeleteDialog(
            itemTitle = label,
            itemDescription = "Deseja excluir o cliente $label?",
            expectedPassword = deletePassword,
            onConfirmDelete = {
                onDeleteClient(client)
                deleteCandidate = null
            },
            onDismiss = { deleteCandidate = null },
        )
    }
}

@Composable
fun ClientFormScreen(
    existingClient: Client?,
    isBusy: Boolean,
    deletePassword: String = com.example.data.AppPreferences.DEFAULT_DELETE_PASSWORD,
    onLookupCep: suspend (String) -> Result<ViaCepResponse>,
    onSave: (Client) -> Unit,
    onBack: () -> Unit,
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val numberFocusRequester = remember { FocusRequester() }

    var clientType by remember(existingClient) {
        mutableStateOf(
            existingClient?.let {
                if (BrazilUtils.onlyDigits(it.cpf).length > 11) ClientType.PJ else it.clientTypeEnum()
            } ?: ClientType.PF
        )
    }
    var fullName by remember(existingClient) { mutableStateOf(existingClient?.fullName.orEmpty()) }
    var tradeName by remember(existingClient) { mutableStateOf(existingClient?.tradeName.orEmpty()) }
    var docDigits by remember(existingClient) { mutableStateOf(BrazilUtils.onlyDigits(existingClient?.cpf.orEmpty())) }
    var stateRegistration by remember(existingClient) { mutableStateOf(existingClient?.stateRegistration.orEmpty()) }
    var contactPerson by remember(existingClient) { mutableStateOf(existingClient?.contactPerson.orEmpty()) }
    var phoneDigits by remember(existingClient) { mutableStateOf(BrazilUtils.onlyDigits(existingClient?.phone.orEmpty()).take(11)) }
    var secondaryPhoneDigits by remember(existingClient) {
        mutableStateOf(BrazilUtils.onlyDigits(existingClient?.secondaryPhone.orEmpty()).take(11))
    }
    var email by remember(existingClient) { mutableStateOf(existingClient?.email.orEmpty()) }
    var photoPath by remember(existingClient) { mutableStateOf(existingClient?.photoPath) }
    var pendingPhotoDelete by remember { mutableStateOf(false) }
    var cepDigits by remember(existingClient) { mutableStateOf(BrazilUtils.onlyDigits(existingClient?.cep.orEmpty()).take(8)) }
    var street by remember(existingClient) { mutableStateOf(existingClient?.street.orEmpty()) }
    var number by remember(existingClient) { mutableStateOf(existingClient?.number.orEmpty()) }
    var neighborhood by remember(existingClient) { mutableStateOf(existingClient?.neighborhood.orEmpty()) }
    var city by remember(existingClient) { mutableStateOf(existingClient?.city.orEmpty()) }
    var state by remember(existingClient) { mutableStateOf(existingClient?.state.orEmpty()) }
    var notes by remember(existingClient) { mutableStateOf(existingClient?.notes.orEmpty()) }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        AppLockGuard.clear()
        if (uri != null) {
            scope.launch {
                FileStorageHelper.copyImageToPrivateStorage(context, uri, "client_photos")
                    .onSuccess { path -> photoPath = path }
            }
        }
    }

    var isSearchingCep by remember { mutableStateOf(false) }
    var cepError by remember { mutableStateOf<String?>(null) }
    var cepSuccess by remember { mutableStateOf(false) }
    var formError by remember { mutableStateOf<String?>(null) }
    var lastLookedUpCep by remember(existingClient) {
        mutableStateOf(BrazilUtils.onlyDigits(existingClient?.cep.orEmpty()))
    }

    val isPj = clientType == ClientType.PJ
    val expectedDocLength = if (isPj) 14 else 11
    val isDocEntered = docDigits.length == expectedDocLength
    val isDocValid = remember(docDigits, isPj) {
        if (isPj) BrazilUtils.isValidCnpj(docDigits) else BrazilUtils.isValidCpf(docDigits)
    }

    // Auto ViaCEP lookup as soon as 8 digits are typed
    LaunchedEffect(cepDigits) {
        if (cepDigits.length == 8 && cepDigits != lastLookedUpCep) {
            lastLookedUpCep = cepDigits
            cepError = null
            cepSuccess = false
            isSearchingCep = true
            scope.launch {
                onLookupCep(cepDigits)
                    .onSuccess { res ->
                        street = res.logradouro.orEmpty()
                        neighborhood = res.bairro.orEmpty()
                        city = res.localidade.orEmpty()
                        state = res.uf.orEmpty().uppercase()
                        cepSuccess = true
                        cepError = null
                        try {
                            numberFocusRequester.requestFocus()
                        } catch (_: Exception) {
                        }
                    }
                    .onFailure { err ->
                        cepError = err.localizedMessage ?: "CEP inválido ou não encontrado."
                        cepSuccess = false
                    }
                isSearchingCep = false
            }
        } else if (cepDigits.length < 8) {
            cepError = null
            cepSuccess = false
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Voltar")
            }
            Text(
                text = if (existingClient == null) "Cadastrar Cliente" else "Editar Cliente",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
            )
        }

        // PF / PJ selector
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            ClientType.entries.forEach { typeOption ->
                val selected = clientType == typeOption
                val tag = if (typeOption == ClientType.PF) "client_type_pf" else "client_type_pj"
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (selected) NavyPrimary else MaterialTheme.colorScheme.surface,
                    border = androidx.compose.foundation.BorderStroke(
                        width = if (selected) 0.dp else 1.dp,
                        color = if (selected) Color.Transparent else MaterialTheme.colorScheme.outlineVariant,
                    ),
                    shadowElevation = if (selected) 2.dp else 0.dp,
                    onClick = {
                        if (clientType != typeOption) {
                            clientType = typeOption
                            if (typeOption == ClientType.PF && docDigits.length > 11) {
                                docDigits = ""
                            }
                            formError = null
                        }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag(tag),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                    ) {
                        Icon(
                            imageVector = if (typeOption == ClientType.PJ) Icons.Rounded.Business else Icons.Rounded.Person,
                            contentDescription = null,
                            tint = if (selected) Color.White else MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = typeOption.label,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }

        // Centered optional client photo / company logo picker
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            val previewFile = remember(photoPath) {
                photoPath?.takeIf { it.isNotBlank() }?.let { File(it) }?.takeIf { it.exists() }
            }
            Box(
                modifier = Modifier
                    .size(92.dp)
                    .clip(if (isPj) RoundedCornerShape(22.dp) else CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer)
                    .border(
                        width = 2.dp,
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.35f),
                        shape = if (isPj) RoundedCornerShape(22.dp) else CircleShape,
                    )
                    .clickable {
                        AppLockGuard.allowExternalLaunch()
                        photoPicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                        )
                    }
                    .testTag("client_photo_picker"),
                contentAlignment = Alignment.Center,
            ) {
                if (previewFile != null) {
                    AsyncImage(
                        model = previewFile,
                        contentDescription = if (isPj) "Logo da empresa" else "Foto do cliente",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    Icon(
                        imageVector = if (isPj) Icons.Rounded.Business else Icons.Rounded.Person,
                        contentDescription = if (isPj) "Adicionar logo da empresa" else "Adicionar foto do cliente",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(44.dp),
                    )
                }
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(
                    onClick = {
                        AppLockGuard.allowExternalLaunch()
                        photoPicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                        )
                    },
                    modifier = Modifier.testTag("client_photo_pick_button"),
                ) {
                    Icon(Icons.Rounded.AddAPhoto, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        when {
                            previewFile != null && isPj -> "Trocar logo"
                            previewFile != null -> "Trocar foto"
                            isPj -> "Logo da empresa (opcional)"
                            else -> "Foto do cliente (opcional)"
                        }
                    )
                }
                if (previewFile != null) {
                    TextButton(
                        onClick = { pendingPhotoDelete = true },
                        modifier = Modifier.testTag("client_photo_remove_button"),
                    ) {
                        Text("Remover", color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }

        if (isPj) {
            OutlinedTextField(
                value = fullName,
                onValueChange = { fullName = it; formError = null },
                label = { Text("Razão Social *") },
                placeholder = { Text("Ex: Construtora Horizonte Ltda") },
                leadingIcon = { Icon(Icons.Rounded.Business, contentDescription = null) },
                singleLine = true,
                colors = appTextFieldColors(),
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Words,
                    imeAction = ImeAction.Next,
                ),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("client_name_input"),
            )

            OutlinedTextField(
                value = tradeName,
                onValueChange = { tradeName = it; formError = null },
                label = { Text("Nome Fantasia (opcional)") },
                placeholder = { Text("Ex: Horizonte Engenharia") },
                singleLine = true,
                colors = appTextFieldColors(),
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Words,
                    imeAction = ImeAction.Next,
                ),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("client_trade_name_input"),
            )

            OutlinedTextField(
                value = docDigits,
                onValueChange = { input ->
                    docDigits = BrazilUtils.onlyDigits(input).take(14)
                    formError = null
                },
                label = { Text("CNPJ (opcional)") },
                placeholder = { Text("00.000.000/0000-00") },
                leadingIcon = { Icon(Icons.Rounded.Badge, contentDescription = null) },
                visualTransformation = CnpjVisualTransformation,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Number,
                    imeAction = ImeAction.Next,
                ),
                singleLine = true,
                colors = appTextFieldColors(),
                isError = isDocEntered && !isDocValid,
                supportingText = {
                    when {
                        isDocEntered && !isDocValid -> Text("CNPJ inválido. Confira os 14 dígitos ou deixe em branco.")
                        isDocEntered && isDocValid -> Text("CNPJ válido!", color = EmeraldSecondary)
                        docDigits.isNotEmpty() -> Text("Digite todos os 14 dígitos do CNPJ (${docDigits.length}/14).")
                        else -> Text("Opcional. Se preenchido, validaremos automaticamente.")
                    }
                },
                trailingIcon = {
                    if (isDocEntered && isDocValid) {
                        Icon(Icons.Rounded.CheckCircle, contentDescription = "CNPJ válido", tint = EmeraldSecondary)
                    }
                },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("client_cnpj_input"),
            )

            OutlinedTextField(
                value = stateRegistration,
                onValueChange = { stateRegistration = it.take(30); formError = null },
                label = { Text("Inscrição Estadual / Municipal (opcional)") },
                placeholder = { Text("Ex: 110.042.490.114 ou Isento") },
                singleLine = true,
                colors = appTextFieldColors(),
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Characters,
                    imeAction = ImeAction.Next,
                ),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("client_ie_input"),
            )

            OutlinedTextField(
                value = contactPerson,
                onValueChange = { contactPerson = it; formError = null },
                label = { Text("Responsável / Contato na empresa (opcional)") },
                placeholder = { Text("Ex: Carlos Mendes (Manutenção)") },
                leadingIcon = { Icon(Icons.Rounded.Person, contentDescription = null) },
                singleLine = true,
                colors = appTextFieldColors(),
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Words,
                    imeAction = ImeAction.Next,
                ),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("client_contact_person_input"),
            )
        } else {
            OutlinedTextField(
                value = fullName,
                onValueChange = { fullName = it; formError = null },
                label = { Text("Nome completo *") },
                leadingIcon = { Icon(Icons.Rounded.Person, contentDescription = null) },
                singleLine = true,
                colors = appTextFieldColors(),
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Words,
                    imeAction = ImeAction.Next,
                ),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("client_name_input"),
            )

            OutlinedTextField(
                value = docDigits,
                onValueChange = { input ->
                    docDigits = BrazilUtils.onlyDigits(input).take(11)
                    formError = null
                },
                label = { Text("CPF (opcional)") },
                placeholder = { Text("000.000.000-00") },
                leadingIcon = { Icon(Icons.Rounded.Badge, contentDescription = null) },
                visualTransformation = CpfVisualTransformation,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Number,
                    imeAction = ImeAction.Next,
                ),
                singleLine = true,
                colors = appTextFieldColors(),
                isError = isDocEntered && !isDocValid,
                supportingText = {
                    when {
                        isDocEntered && !isDocValid -> Text("CPF inválido. Confira os 11 dígitos ou deixe em branco.")
                        isDocEntered && isDocValid -> Text("CPF válido!", color = EmeraldSecondary)
                        docDigits.isNotEmpty() -> Text("Digite todos os 11 dígitos do CPF (${docDigits.length}/11).")
                        else -> Text("Opcional. Se preenchido, validaremos automaticamente.")
                    }
                },
                trailingIcon = {
                    if (isDocEntered && isDocValid) {
                        Icon(Icons.Rounded.CheckCircle, contentDescription = "CPF válido", tint = EmeraldSecondary)
                    }
                },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("client_cpf_input"),
            )
        }

        OutlinedTextField(
            value = phoneDigits,
            onValueChange = { phoneDigits = BrazilUtils.onlyDigits(it).take(11); formError = null },
            label = { Text(if (isPj) "Telefone / WhatsApp principal *" else "Telefone / WhatsApp *") },
            placeholder = { Text("(00) 00000-0000") },
            leadingIcon = { Icon(Icons.Rounded.Phone, contentDescription = null) },
            visualTransformation = PhoneVisualTransformation,
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Phone,
                imeAction = ImeAction.Next,
            ),
            singleLine = true,
            colors = appTextFieldColors(),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("client_phone_input"),
        )

        OutlinedTextField(
            value = secondaryPhoneDigits,
            onValueChange = { secondaryPhoneDigits = BrazilUtils.onlyDigits(it).take(11); formError = null },
            label = { Text(if (isPj) "Telefone comercial / secundário (opcional)" else "Telefone secundário (opcional)") },
            placeholder = { Text("(00) 0000-0000") },
            leadingIcon = { Icon(Icons.Rounded.Phone, contentDescription = null) },
            visualTransformation = PhoneVisualTransformation,
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Phone,
                imeAction = ImeAction.Next,
            ),
            singleLine = true,
            colors = appTextFieldColors(),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("client_secondary_phone_input"),
        )

        OutlinedTextField(
            value = email,
            onValueChange = { email = it; formError = null },
            label = { Text(if (isPj) "E-mail corporativo (opcional)" else "E-mail (opcional)") },
            placeholder = { Text(if (isPj) "contato@empresa.com.br" else "cliente@exemplo.com") },
            leadingIcon = { Icon(Icons.Rounded.Email, contentDescription = null) },
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Email,
                imeAction = ImeAction.Next,
            ),
            singleLine = true,
            colors = appTextFieldColors(),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("client_email_input"),
        )

        OutlinedTextField(
            value = cepDigits,
            onValueChange = { cepDigits = BrazilUtils.onlyDigits(it).take(8); formError = null },
            label = { Text("CEP (opcional • ViaCEP automático)") },
            placeholder = { Text("00000-000") },
            visualTransformation = CepVisualTransformation,
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Number,
                imeAction = ImeAction.Next,
            ),
            singleLine = true,
            colors = appTextFieldColors(),
            isError = cepError != null,
            trailingIcon = {
                when {
                    isSearchingCep -> CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                    cepSuccess -> Icon(Icons.Rounded.CheckCircle, contentDescription = "CEP encontrado", tint = EmeraldSecondary)
                }
            },
            supportingText = {
                when {
                    isSearchingCep -> Text("Buscando endereço no ViaCEP...")
                    cepError != null -> Text(cepError!!, color = MaterialTheme.colorScheme.error)
                    cepSuccess -> Text("Endereço preenchido pelo ViaCEP!", color = EmeraldSecondary)
                    else -> Text("Opcional. Digite 8 dígitos para autocompletar logradouro, bairro e cidade.")
                }
            },
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("client_cep_input"),
        )

        OutlinedTextField(
            value = street,
            onValueChange = { street = it; formError = null },
            label = { Text(if (isPj) "Endereço / Logradouro *" else "Endereço / Rua *") },
            placeholder = { Text("Ex: Av. Paulista") },
            singleLine = true,
            colors = appTextFieldColors(),
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.Words,
                imeAction = ImeAction.Next,
            ),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("client_address_input"),
        )

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedTextField(
                value = number,
                onValueChange = { number = it; formError = null },
                label = { Text("Número") },
                singleLine = true,
                colors = appTextFieldColors(),
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Text,
                    imeAction = ImeAction.Next,
                ),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .weight(0.4f)
                    .focusRequester(numberFocusRequester)
                    .testTag("client_number_input"),
            )
            OutlinedTextField(
                value = neighborhood,
                onValueChange = { neighborhood = it; formError = null },
                label = { Text("Bairro") },
                singleLine = true,
                colors = appTextFieldColors(),
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Words,
                    imeAction = ImeAction.Next,
                ),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.weight(0.6f),
            )
        }

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedTextField(
                value = city,
                onValueChange = { city = it; formError = null },
                label = { Text("Cidade") },
                singleLine = true,
                colors = appTextFieldColors(),
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Words,
                    imeAction = ImeAction.Next,
                ),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.weight(0.7f),
            )
            OutlinedTextField(
                value = state,
                onValueChange = { state = it.uppercase().take(2); formError = null },
                label = { Text("UF") },
                placeholder = { Text("SP") },
                singleLine = true,
                colors = appTextFieldColors(),
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Characters,
                    imeAction = ImeAction.Next,
                ),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.weight(0.3f),
            )
        }

        OutlinedTextField(
            value = notes,
            onValueChange = { notes = it },
            label = { Text("Observações") },
            placeholder = {
                Text(
                    if (isPj) "Horário de recebimento, setor responsável, portaria, pedido de compra..."
                    else "Ponto de referência, melhor horário, portão..."
                )
            },
            minLines = 2,
            maxLines = 4,
            colors = appTextFieldColors(),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth(),
        )

        formError?.let { msg ->
            Surface(
                color = MaterialTheme.colorScheme.errorContainer,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = msg,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(12.dp),
                )
            }
        }

        Spacer(Modifier.height(6.dp))

        Button(
            onClick = {
                when {
                    fullName.isBlank() -> formError = if (isPj) {
                        "Informe a Razão Social da empresa."
                    } else {
                        "Informe o nome completo do cliente."
                    }
                    phoneDigits.length < 10 -> formError = "Informe um telefone/WhatsApp válido com DDD."
                    secondaryPhoneDigits.isNotEmpty() && secondaryPhoneDigits.length < 10 ->
                        formError = "Telefone secundário incompleto. Informe com DDD ou deixe em branco."
                    email.isNotBlank() && !BrazilUtils.isValidEmail(email) ->
                        formError = "E-mail inválido. Confira o endereço ou deixe em branco."
                    street.isBlank() -> formError = "Informe o endereço / logradouro."
                    docDigits.isNotEmpty() && isPj && !BrazilUtils.isValidCnpj(docDigits) ->
                        formError = "CNPJ inválido! Confira os 14 dígitos ou deixe em branco."
                    docDigits.isNotEmpty() && !isPj && !BrazilUtils.isValidCpf(docDigits) ->
                        formError = "CPF inválido! Confira os 11 dígitos ou deixe em branco."
                    cepDigits.isNotEmpty() && cepDigits.length != 8 ->
                        formError = "CEP incompleto! Digite os 8 dígitos ou deixe em branco."
                    state.isNotEmpty() && state.length != 2 ->
                        formError = "Informe a sigla do estado com 2 letras (ex: SP)."
                    else -> {
                        val client = Client(
                            id = existingClient?.id.orEmpty(),
                            clientType = clientType.name,
                            fullName = fullName.trim(),
                            tradeName = if (isPj) tradeName.trim() else "",
                            cpf = docDigits,
                            stateRegistration = if (isPj) stateRegistration.trim() else "",
                            contactPerson = if (isPj) contactPerson.trim() else "",
                            phone = phoneDigits,
                            secondaryPhone = secondaryPhoneDigits,
                            email = email.trim(),
                            photoPath = photoPath?.takeIf { it.isNotBlank() },
                            cep = cepDigits,
                            street = street.trim(),
                            number = number.trim(),
                            neighborhood = neighborhood.trim(),
                            city = city.trim(),
                            state = state.trim(),
                            notes = notes.trim().ifBlank { null },
                        )
                        onSave(client)
                    }
                }
            },
            enabled = !isBusy,
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = EmeraldSecondary,
                contentColor = Color.White,
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
                .testTag("save_client_button"),
        ) {
            if (isBusy) {
                CircularProgressIndicator(modifier = Modifier.size(22.dp), color = Color.White, strokeWidth = 2.dp)
            } else {
                Text(
                    text = if (existingClient == null) "Salvar Cliente" else "Atualizar Cliente",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
            }
        }

        Spacer(Modifier.height(24.dp))
    }

    if (pendingPhotoDelete) {
        ProtectedDeleteDialog(
            itemTitle = if (isPj) "logo da empresa" else "foto do cliente",
            itemDescription = if (isPj) "Deseja remover a logo do cadastro desta empresa?" else "Deseja remover a foto do cadastro deste cliente?",
            expectedPassword = deletePassword,
            onConfirmDelete = {
                pendingPhotoDelete = false
                photoPath = null
            },
            onDismiss = { pendingPhotoDelete = false },
        )
    }
}
