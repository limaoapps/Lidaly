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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Save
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
import com.example.R
import com.example.data.PlanType
import com.example.data.UserProfile
import com.example.ui.components.appTextFieldColors
import com.example.ui.theme.EmeraldSecondary
import com.example.ui.theme.NavyPrimary
import com.example.ui.theme.ProGold
import com.example.util.BrazilUtils
import com.example.util.FileStorageHelper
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
        plan: PlanType,
        logoPath: String?,
    ) -> Unit,
    onOpenProUpgrade: () -> Unit,
    onSwitchToFree: () -> Unit,
    onSignOut: () -> Unit,
    onMessage: (String) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var businessName by remember(profile.userId, profile.businessName) { mutableStateOf(profile.businessName) }
    var ownerName by remember(profile.userId, profile.ownerName) { mutableStateOf(profile.ownerName) }
    var trade by remember(profile.userId, profile.trade) { mutableStateOf(profile.trade) }
    var document by remember(profile.userId, profile.document) { mutableStateOf(profile.document) }
    var phone by remember(profile.userId, profile.phone) { mutableStateOf(profile.phone) }
    var logoPath by remember(profile.userId, profile.logoPath) { mutableStateOf(profile.logoPath) }
    var tradeExpanded by remember { mutableStateOf(false) }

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
                        text = profile.businessName.ifBlank { profile.ownerName.ifBlank { "Autônomo Pro" } },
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
                            text = if (profile.isPro) "Plano Pro Ativo" else "Plano Grátis",
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    Text(
                        text = if (profile.isPro) "Ilimitado • PDF personalizado • Logo própria"
                        else "Até 1 orçamento/mês • Sem logo própria",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFD7E5F8),
                    )
                    Spacer(Modifier.height(8.dp))
                    if (profile.isPro) {
                        TextButton(onClick = onSwitchToFree) {
                            Text("Voltar para Plano Grátis", color = Color(0xFFFDE68A))
                        }
                    } else {
                        Button(
                            onClick = onOpenProUpgrade,
                            colors = ButtonDefaults.buttonColors(containerColor = EmeraldSecondary),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("profile_upgrade_pro_button"),
                        ) {
                            Text("Conhecer Plano Pro")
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
                Text("Recursos do Plano Pro", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                listOf(
                    "Orçamentos ilimitados por mês",
                    "PDF personalizado com sua logo",
                    "WhatsApp automático pós-conclusão",
                    "Financeiro completo por mês",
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

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedTextField(
                value = document,
                onValueChange = { document = it },
                label = { Text("CPF / CNPJ") },
                singleLine = true,
                colors = appTextFieldColors(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.weight(1f),
            )
            OutlinedTextField(
                value = phone,
                onValueChange = { phone = it },
                label = { Text("WhatsApp") },
                singleLine = true,
                colors = appTextFieldColors(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.weight(1f),
            )
        }

        Button(
            onClick = {
                onSaveProfile(
                    businessName,
                    ownerName,
                    trade,
                    document,
                    phone,
                    profile.planType,
                    logoPath,
                )
            },
            enabled = !isBusy,
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(containerColor = EmeraldSecondary),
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
            Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null, tint = MaterialTheme.colorScheme.error)
            Spacer(Modifier.width(8.dp))
            Text("Sair da conta Google", color = MaterialTheme.colorScheme.error)
        }

        Spacer(Modifier.height(20.dp))
    }
}
