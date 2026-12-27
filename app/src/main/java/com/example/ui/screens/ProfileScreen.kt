package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.AppLockGuard
import com.example.R
import com.example.data.PlanType
import com.example.data.UserProfile
import com.example.ui.components.appTextFieldColors
import com.example.ui.theme.EmeraldSecondary
import com.example.ui.theme.NavyPrimary
import com.example.ui.theme.ProGold
import com.example.util.BrazilUtils
import com.example.util.DocumentVisualTransformation
import com.example.util.FileStorageHelper
import com.example.util.PhoneVisualTransformation
import kotlinx.coroutines.launch
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileScreen(
    profile: UserProfile,
    userEmail: String?,
    isBusy: Boolean,
    onSaveProfile: (
        businessName: String,
        ownerName: String,
        trade: String,
        document: String,
        phone: String,
        address: String,
        pixKey: String,
        pixKeyType: String,
        plan: PlanType,
        logoPath: String?,
        sectors: List<String>,
    ) -> Unit,
    onOpenProUpgrade: () -> Unit,
    onManageSubscription: () -> Unit,
    onSignOut: () -> Unit,
    onDeleteAccount: () -> Unit = {},
    onMessage: (String) -> Unit,
    publicIntakeUrl: String = "",
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var businessName by remember(profile.userId, profile.businessName) { mutableStateOf(profile.businessName) }
    var ownerName by remember(profile.userId, profile.ownerName) { mutableStateOf(profile.ownerName) }
    var trade by remember(profile.userId, profile.trade) { mutableStateOf(profile.trade) }
    var document by remember(profile.userId, profile.document) {
        mutableStateOf(BrazilUtils.onlyDigits(profile.document).take(14))
    }
    var phone by remember(profile.userId, profile.phone) {
        mutableStateOf(BrazilUtils.onlyDigits(profile.phone).take(11))
    }
    var address by remember(profile.userId, profile.address) { mutableStateOf(profile.address) }
    var pixKey by remember(profile.userId, profile.pixKey) { mutableStateOf(profile.pixKey) }
    var pixKeyType by remember(profile.userId, profile.pixKeyType) {
        mutableStateOf(profile.pixKeyType.ifBlank { "CPF/CNPJ" })
    }
    var logoPath by remember(profile.userId, profile.logoPath) { mutableStateOf(profile.logoPath) }
    var tradeExpanded by remember { mutableStateOf(false) }
    val selectedSectors = remember(profile.userId, profile.sectors) {
        mutableStateListOf<String>().apply {
            addAll(profile.sectors.distinct().take(3))
        }
    }

    val logoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) {
            scope.launch {
                FileStorageHelper.copyImageToPrivateStorage(context, uri, "logos")
                    .onSuccess { path ->
                        logoPath = path
                        onMessage("Logo selecionada! Clique em salvar perfil para aplicar nos PDFs.")
                    }
                    .onFailure { onMessage("Não foi possível carregar a logo.") }
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Brand / Logo Card
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surface,
            shadowElevation = 2.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier.padding(18.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(72.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(MaterialTheme.colorScheme.primaryContainer)
                        .clickable {
                            if (profile.isPro) {
                                AppLockGuard.allowExternalLaunch()
                                logoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            } else {
                                onOpenProUpgrade()
                            }
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    val file = logoPath?.let { File(it) }
                    if (file != null && file.exists()) {
                        AsyncImage(
                            model = file,
                            contentDescription = "Logo própria",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    } else {
                        Icon(
                            Icons.Rounded.AddPhotoAlternate,
                            contentDescription = "Adicionar logo",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(30.dp),
                        )
                    }
                }
                Spacer(Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = profile.businessName.ifBlank { profile.ownerName.ifBlank { "Lidaly" } },
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                    )
                    userEmail?.let {
                        Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = if (profile.isPro) "Toque na logo para personalizar seus PDFs" else "Logo própria disponível no Plano Pro",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (profile.isPro) EmeraldSecondary else MaterialTheme.colorScheme.primary,
                    )
                }
            }
        }

        // SaaS Plan Card
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = NavyPrimary,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier.padding(18.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_pro_crest),
                    contentDescription = "Plano SaaS",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(64.dp)
                        .clip(RoundedCornerShape(14.dp)),
                )
                Spacer(Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Star, contentDescription = null, tint = ProGold, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = if (profile.isPro) "Lidaly Pro Ativo" else "Plano Grátis",
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    Text(
                        text = if (profile.isPro) {
                            val expPart = if (profile.subscriptionExpiresBr.isNotBlank()) " • Válido até ${profile.subscriptionExpiresBr}" else ""
                            "R$ 29,90/mês$expPart"
                        } else {
                            "3 orç./mês • 5 clientes • 5 itens • 2 visitas/mês"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFD7E5F8),
                    )
                    val linkedEmail = profile.subscriptionEmail.ifBlank { userEmail.orEmpty() }
                    if (linkedEmail.isNotBlank()) {
                        Text(
                            text = "E-mail: $linkedEmail",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFF93C5FD),
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    if (profile.isPro) {
                        TextButton(onClick = onManageSubscription) {
                            Text("Gerenciar assinatura na Play Store", color = Color(0xFFFDE68A))
                        }
                    } else {
                        Button(
                            onClick = onOpenProUpgrade,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = EmeraldSecondary,
                                contentColor = Color.White,
                            ),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("profile_upgrade_pro_button"),
                        ) {
                            Text("Assinar Lidaly Pro • R$ 29,90/mês")
                        }
                    }
                }
            }
        }

        // Plan Comparison
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 1.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Recursos do Lidaly Pro (R$ 29,90/mês)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                listOf(
                    "Orçamentos, clientes, catálogo e visitas ilimitados",
                    "PDF sem marca d'água e com sua logo própria",
                    "Chave Pix nos PDFs e cobrança rápida no WhatsApp",
                    "Financeiro completo com despesas e lucro líquido",
                    "Duplicar orçamentos, follow-up e retorno recorrente",
                    "Backup e restauração automática no Google Drive",
                    "Avisos na barra do celular com app fechado",
                ).forEach { feat ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = EmeraldSecondary, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(feat, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }

        // Profile Form
        Text("Dados profissionais (usados no PDF)", style = MaterialTheme.typography.titleMedium)

        OutlinedTextField(
            value = businessName,
            onValueChange = { businessName = it },
            label = { Text("Nome fantasia / Empresa") },
            singleLine = true,
            colors = appTextFieldColors(),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth(),
        )

        OutlinedTextField(
            value = ownerName,
            onValueChange = { ownerName = it },
            label = { Text("Seu nome completo") },
            singleLine = true,
            colors = appTextFieldColors(),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth(),
        )

        ExposedDropdownMenuBox(
            expanded = tradeExpanded,
            onExpandedChange = { tradeExpanded = !tradeExpanded },
        ) {
            OutlinedTextField(
                value = trade,
                onValueChange = { trade = it },
                label = { Text("Especialidade / Profissão") },
                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = tradeExpanded) },
                singleLine = true,
                colors = appTextFieldColors(),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryEditable),
            )
            ExposedDropdownMenu(
                expanded = tradeExpanded,
                onDismissRequest = { tradeExpanded = false },
                containerColor = MaterialTheme.colorScheme.surface,
            ) {
                BrazilUtils.commonTrades.forEach { t ->
                    DropdownMenuItem(
                        text = { Text(t) },
                        onClick = {
                            trade = t
                            tradeExpanded = false
                        },
                    )
                }
            }
        }

        // Work Sectors Selector (1 to 3 max)
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 1.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Setores de atuação (até 3)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = "Filtra os serviços nos orçamentos e no formulário do cliente.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = if (selectedSectors.isEmpty()) {
                            MaterialTheme.colorScheme.errorContainer
                        } else {
                            EmeraldSecondary.copy(alpha = 0.16f)
                        },
                    ) {
                        Text(
                            text = "${selectedSectors.size}/3",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (selectedSectors.isEmpty()) {
                                MaterialTheme.colorScheme.error
                            } else {
                                EmeraldSecondary
                            },
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        )
                    }
                }
                androidx.compose.foundation.layout.FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    BrazilUtils.commonServiceTypes.forEach { sector ->
                        val isSelected = sector in selectedSectors
                        androidx.compose.material3.FilterChip(
                            selected = isSelected,
                            onClick = {
                                if (isSelected) {
                                    selectedSectors.remove(sector)
                                } else if (selectedSectors.size < 3) {
                                    selectedSectors.add(sector)
                                } else {
                                    onMessage("Você pode escolher no máximo 3 setores de atuação.")
                                }
                            },
                            label = { Text(sector) },
                            leadingIcon = if (isSelected) {
                                {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                            } else null,
                            modifier = Modifier.testTag(
                                "profile_sector_${sector.lowercase().replace(" ", "_")}"
                            ),
                        )
                    }
                }
            }
        }

        if (publicIntakeUrl.isNotBlank()) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 1.dp,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.Link,
                            contentDescription = null,
                            tint = EmeraldSecondary,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Link público da sua empresa",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    Text(
                        text = "Compartilhe no WhatsApp ou Instagram para clientes pedirem orçamento sem senha. Os pedidos chegam direto no app.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = publicIntakeUrl,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 2,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedButton(
                            onClick = {
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                cm?.setPrimaryClip(ClipData.newPlainText("Link de orçamento", publicIntakeUrl))
                                onMessage("Link público copiado!")
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("profile_copy_public_link_button"),
                        ) {
                            Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Copiar link", maxLines = 1)
                        }
                        Button(
                            onClick = {
                                val biz = profile.businessName.ifBlank { profile.ownerName.ifBlank { "nossa empresa" } }
                                val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(
                                        Intent.EXTRA_TEXT,
                                        "Precisa de um orçamento de $biz? Preencha rapidinho por este link (sem senha):\n$publicIntakeUrl"
                                    )
                                }
                                AppLockGuard.allowExternalLaunch()
                                context.startActivity(Intent.createChooser(sendIntent, "Compartilhar link público"))
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = EmeraldSecondary,
                                contentColor = Color.White,
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("profile_share_public_link_button"),
                        ) {
                            Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Compartilhar", maxLines = 1)
                        }
                    }
                }
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedTextField(
                value = document,
                onValueChange = { document = BrazilUtils.onlyDigits(it).take(14) },
                label = { Text(BrazilUtils.documentLabel(document)) },
                placeholder = { Text("000.000.000-00") },
                visualTransformation = DocumentVisualTransformation,
                singleLine = true,
                colors = appTextFieldColors(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .weight(1f)
                    .testTag("profile_document_input"),
            )
            OutlinedTextField(
                value = phone,
                onValueChange = { phone = BrazilUtils.onlyDigits(it).take(11) },
                label = { Text("WhatsApp") },
                placeholder = { Text("(00) 00000-0000") },
                visualTransformation = PhoneVisualTransformation,
                singleLine = true,
                colors = appTextFieldColors(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .weight(1f)
                    .testTag("profile_phone_input"),
            )
        }

        OutlinedTextField(
            value = address,
            onValueChange = { address = it },
            label = { Text("Endereço da empresa / base") },
            placeholder = { Text("Ex: Rua das Flores, 120 - Centro, Cidade/UF") },
            singleLine = false,
            minLines = 2,
            maxLines = 3,
            colors = appTextFieldColors(),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("profile_address_input"),
        )

        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 1.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Chave Pix (recibos e cobranças)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                    )
                    if (!profile.isPro) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = ProGold,
                            modifier = Modifier.clickable { onOpenProUpgrade() },
                        ) {
                            Text(
                                text = "PRO",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFF422006),
                                fontWeight = FontWeight.ExtraBold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                            )
                        }
                    }
                }
                if (!profile.isPro) {
                    Text(
                        text = "Exibir sua chave Pix nos PDFs e mensagens de cobrança está disponível no Lidaly Pro (R$ 29,90/mês).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    OutlinedButton(
                        onClick = onOpenProUpgrade,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                    ) {
                        Text("Liberar Chave Pix no Lidaly Pro")
                    }
                } else {
                    androidx.compose.foundation.layout.FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        listOf("CPF/CNPJ", "Celular", "E-mail", "Aleatória").forEach { type ->
                            val selected = pixKeyType == type
                            androidx.compose.material3.FilterChip(
                                selected = selected,
                                onClick = { pixKeyType = type },
                                label = { Text(type) },
                                modifier = Modifier.testTag("profile_pix_type_${type.lowercase().replace("/", "_")}"),
                            )
                        }
                    }
                    OutlinedTextField(
                        value = pixKey,
                        onValueChange = { pixKey = it },
                        label = { Text("Sua chave Pix ($pixKeyType)") },
                        placeholder = { Text("Informe a chave para recebimento rápido") },
                        singleLine = true,
                        colors = appTextFieldColors(),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("profile_pix_key_input"),
                    )
                }
            }
        }

        Button(
            onClick = {
                onSaveProfile(
                    businessName,
                    ownerName,
                    trade,
                    document,
                    phone,
                    address,
                    pixKey,
                    if (pixKey.isBlank()) "" else pixKeyType,
                    profile.planType,
                    logoPath,
                    selectedSectors.toList(),
                )
            },
            enabled = !isBusy,
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = EmeraldSecondary,
                contentColor = Color.White,
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .testTag("save_profile_button"),
        ) {
            if (isBusy) {
                CircularProgressIndicator(modifier = Modifier.size(22.dp), color = Color.White, strokeWidth = 2.dp)
            } else {
                Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text("Salvar dados profissionais", fontWeight = FontWeight.Bold)
            }
        }

        OutlinedButton(
            onClick = onSignOut,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
                .testTag("sign_out_button"),
        ) {
            Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null, tint = MaterialTheme.colorScheme.onSurface)
            Spacer(Modifier.width(8.dp))
            Text("Sair da conta Google")
        }

        TextButton(
            onClick = onDeleteAccount,
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("profile_delete_account_button"),
        ) {
            Text(
                text = "Excluir minha conta e todos os dados",
                color = MaterialTheme.colorScheme.error,
                fontWeight = FontWeight.SemiBold,
            )
        }

        Spacer(Modifier.height(20.dp))
    }
}
