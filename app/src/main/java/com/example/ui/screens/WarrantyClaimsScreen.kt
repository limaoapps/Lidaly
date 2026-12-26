package com.example.ui.screens

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Base64
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.rounded.Assignment
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ReportProblem
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.data.PublicQuote
import com.example.data.Quote
import com.example.data.UserProfile
import com.example.data.WorkOrder
import com.example.data.WorkOrderStatus
import com.example.ui.components.EmptyStateCard
import com.example.ui.theme.EmeraldSecondary
import com.example.ui.theme.NavyPrimary
import com.example.ui.theme.StatusAmber
import com.example.ui.theme.StatusAmberBg
import com.example.ui.theme.StatusGreen
import com.example.ui.theme.StatusGreenBg
import com.example.ui.theme.StatusRed
import com.example.ui.theme.StatusRedBg
import com.example.ui.theme.WhatsAppGreen
import com.example.util.BrazilUtils
import com.example.util.WhatsAppHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun WarrantyClaimsScreen(
    profile: UserProfile,
    publicQuotes: List<PublicQuote>,
    quotes: List<Quote>,
    workOrders: List<WorkOrder>,
    isBusy: Boolean,
    onLoadPhotos: suspend (String) -> Result<List<String>>,
    onUpdateClaimStatus: (token: String, status: String) -> Unit,
    onReopenWorkOrder: (os: WorkOrder, publicToken: String) -> Unit,
    onOpenWorkOrder: (WorkOrder) -> Unit,
) {
    val context = LocalContext.current
    val quotesById = remember(quotes) { quotes.associateBy { it.id } }
    val osById = remember(workOrders) { workOrders.associateBy { it.id } }
    val osByQuoteId = remember(workOrders) {
        workOrders.filter { !it.quoteId.isNullOrBlank() }.associateBy { it.quoteId!! }
    }

    val claims = remember(publicQuotes) {
        publicQuotes
            .filter { !it.warrantyClaimStatus.isNullOrBlank() }
            .sortedWith(
                compareBy<PublicQuote> {
                    when (it.warrantyClaimStatus) {
                        "OPEN" -> 0
                        "IN_PROGRESS" -> 1
                        else -> 2
                    }
                }.thenByDescending { it.updatedAt?.seconds ?: 0L }
            )
    }

    val activeCount = remember(claims) { claims.count { it.hasActiveWarrantyClaim } }
    var zoomedBitmap by remember { mutableStateOf<Bitmap?>(null) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = if (activeCount > 0) StatusRed else NavyPrimary,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = if (activeCount > 0) Icons.Rounded.ReportProblem else Icons.Rounded.VerifiedUser,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(34.dp),
                    )
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(
                            text = if (activeCount > 0) {
                                "$activeCount garantia(s) aguardando atendimento"
                            } else {
                                "Nenhuma garantia pendente"
                            },
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = "Reabrir e concluir uma OS de garantia mantém o prazo original (não renova).",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.88f),
                        )
                    }
                }
            }
        }

        if (claims.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Rounded.VerifiedUser,
                    title = "Nenhum acionamento de garantia",
                    message = "Quando um cliente acionar a garantia pelo link do orçamento, a descrição e as fotos aparecerão aqui.",
                )
            }
        } else {
            items(claims, key = { it.id }) { pub ->
                val linkedQuote = quotesById[pub.quoteId]
                val linkedOs = linkedQuote?.linkedOsId?.takeIf { it.isNotBlank() }?.let { osById[it] }
                    ?: osByQuoteId[pub.quoteId]
                val clientPhone = linkedOs?.clientPhone?.takeIf { it.isNotBlank() }
                    ?: linkedQuote?.clientPhone.orEmpty()
                val expiryBr = linkedOs?.warrantyExpiresAt?.takeIf { it.isNotBlank() }
                    ?: pub.warrantyExpiresAt.orEmpty()
                val remainingDays = if (expiryBr.isNotBlank()) {
                    BrazilUtils.computeRemainingDaysUntil(expiryBr)
                } else {
                    0
                }

                WarrantyClaimCard(
                    pub = pub,
                    os = linkedOs,
                    clientPhone = clientPhone,
                    expiryBr = expiryBr,
                    remainingDays = remainingDays,
                    isBusy = isBusy,
                    onLoadPhotos = onLoadPhotos,
                    onZoomPhoto = { zoomedBitmap = it },
                    onWhatsApp = {
                        val sender = profile.businessName.ifBlank { profile.ownerName.ifBlank { "Lidaly" } }
                        val refCode = linkedOs?.osNumber ?: pub.displayCode
                        val msg = buildString {
                            appendLine("Olá, ${pub.clientName}!")
                            appendLine()
                            appendLine("Recebemos seu acionamento de *garantia* referente ao serviço *$refCode - ${pub.serviceType}* realizado por *$sender*.")
                            appendLine("Vamos analisar o ocorrido e retornar para combinar o atendimento.")
                        }
                        WhatsAppHelper.sendMessage(context, clientPhone, msg)
                    },
                    onMarkInProgress = { onUpdateClaimStatus(pub.id, "IN_PROGRESS") },
                    onMarkResolved = { onUpdateClaimStatus(pub.id, "RESOLVED") },
                    onReopenOs = { os -> onReopenWorkOrder(os, pub.id) },
                    onOpenOs = onOpenWorkOrder,
                )
            }
        }
    }

    zoomedBitmap?.let { bmp ->
        Dialog(onDismissRequest = { zoomedBitmap = null }) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = Color.Black,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Box(modifier = Modifier.fillMaxWidth()) {
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = "Foto da garantia ampliada",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(0.85f)
                            .padding(8.dp),
                    )
                    IconButton(
                        onClick = { zoomedBitmap = null },
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(6.dp)
                            .testTag("warranty_claim_zoom_close"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Fechar foto",
                            tint = Color.White,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun WarrantyClaimCard(
    pub: PublicQuote,
    os: WorkOrder?,
    clientPhone: String,
    expiryBr: String,
    remainingDays: Int,
    isBusy: Boolean,
    onLoadPhotos: suspend (String) -> Result<List<String>>,
    onZoomPhoto: (Bitmap) -> Unit,
    onWhatsApp: () -> Unit,
    onMarkInProgress: () -> Unit,
    onMarkResolved: () -> Unit,
    onReopenOs: (WorkOrder) -> Unit,
    onOpenOs: (WorkOrder) -> Unit,
) {
    val isDark = MaterialTheme.colorScheme.surface.red < 0.25f
    val status = pub.warrantyClaimStatus.orEmpty()
    val (badgeLabel, badgeFg, badgeBg) = when (status) {
        "OPEN" -> Triple(
            "Nova solicitação",
            if (isDark) Color(0xFFFCA5A5) else StatusRed,
            if (isDark) Color(0xFF450A0A) else StatusRedBg,
        )
        "IN_PROGRESS" -> Triple(
            "Em atendimento",
            if (isDark) Color(0xFFFBBF24) else StatusAmber,
            if (isDark) Color(0xFF78350F) else StatusAmberBg,
        )
        else -> Triple(
            "Resolvida",
            if (isDark) Color(0xFF34D399) else StatusGreen,
            if (isDark) Color(0xFF064E3B) else StatusGreenBg,
        )
    }

    var bitmaps by remember(pub.id, pub.warrantyClaimId) { mutableStateOf<List<Bitmap>>(emptyList()) }
    var loadingPhotos by remember(pub.id, pub.warrantyClaimId) { mutableStateOf(pub.warrantyClaimPhotoCount > 0) }
    var photoLoadError by remember(pub.id, pub.warrantyClaimId) { mutableStateOf(false) }

    LaunchedEffect(pub.id, pub.warrantyClaimId, pub.warrantyClaimPhotoCount) {
        if (pub.warrantyClaimPhotoCount <= 0) {
            loadingPhotos = false
            bitmaps = emptyList()
            return@LaunchedEffect
        }
        loadingPhotos = true
        photoLoadError = false
        onLoadPhotos(pub.id)
            .onSuccess { dataUrls ->
                val decoded = withContext(Dispatchers.Default) {
                    dataUrls.mapNotNull { decodeDataUrlBitmap(it) }
                }
                bitmaps = decoded
            }
            .onFailure {
                photoLoadError = true
            }
        loadingPhotos = false
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = if (status == "OPEN") 4.dp else 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (status == "OPEN") {
                    Modifier.border(1.5.dp, badgeFg, RoundedCornerShape(18.dp))
                } else {
                    Modifier
                }
            )
            .testTag("warranty_claim_card_${pub.id}"),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = os?.osNumber ?: pub.displayCode,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.ExtraBold,
                )
                Surface(color = badgeBg, shape = RoundedCornerShape(999.dp)) {
                    Text(
                        text = badgeLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = badgeFg,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }
            }

            Spacer(Modifier.height(6.dp))
            Text(
                text = pub.clientName,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = pub.serviceType,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            if (!pub.warrantyClaimDate.isNullOrBlank()) {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Acionada em: ${pub.warrantyClaimDate}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            if (expiryBr.isNotBlank()) {
                Spacer(Modifier.height(4.dp))
                val remText = if (remainingDays > 0) " • faltam $remainingDays dia(s)" else " • vencida"
                Text(
                    text = "Garantia original até $expiryBr$remText (não se renova)",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (remainingDays > 0) EmeraldSecondary else StatusRed,
                    fontWeight = FontWeight.SemiBold,
                )
            }

            Spacer(Modifier.height(10.dp))
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text(
                        text = "Relato do cliente",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = FontWeight.Bold,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = pub.warrantyClaimDescription.orEmpty().ifBlank { "Sem descrição informada." },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }

            if (pub.warrantyClaimPhotoCount > 0) {
                Spacer(Modifier.height(12.dp))
                Text(
                    text = "Fotos enviadas (${pub.warrantyClaimPhotoCount})",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(Modifier.height(6.dp))
                when {
                    loadingPhotos -> {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                            Text(
                                text = "Carregando fotos...",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    photoLoadError -> {
                        Text(
                            text = "Não foi possível carregar as fotos agora.",
                            style = MaterialTheme.typography.bodySmall,
                            color = StatusRed,
                        )
                    }
                    bitmaps.isNotEmpty() -> {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(bitmaps) { bmp ->
                                Image(
                                    bitmap = bmp.asImageBitmap(),
                                    contentDescription = "Foto enviada pelo cliente",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(84.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(MaterialTheme.colorScheme.surfaceVariant)
                                        .clickable { onZoomPhoto(bmp) },
                                )
                            }
                        }
                    }
                    status == "RESOLVED" -> {
                        Text(
                            text = "Fotos já limpas da nuvem automaticamente após a resolução.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (clientPhone.isNotBlank()) {
                    Button(
                        onClick = onWhatsApp,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = WhatsAppGreen,
                            contentColor = Color.White,
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("warranty_claim_whatsapp_${pub.id}"),
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.Chat, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("WhatsApp", maxLines = 1)
                    }
                }

                if (os != null) {
                    val isCompleted = os.statusEnum == WorkOrderStatus.COMPLETED
                    OutlinedButton(
                        onClick = { if (isCompleted) onReopenOs(os) else onOpenOs(os) },
                        enabled = !isBusy,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("warranty_claim_os_${pub.id}"),
                    ) {
                        Icon(
                            imageVector = if (isCompleted) Icons.Rounded.Build else Icons.Rounded.Assignment,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (isCompleted) "Reabrir OS" else "Abrir OS",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            if (pub.hasActiveWarrantyClaim) {
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (status == "OPEN") {
                        OutlinedButton(
                            onClick = onMarkInProgress,
                            enabled = !isBusy,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("warranty_claim_progress_${pub.id}"),
                        ) {
                            Text("Em atendimento", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    Button(
                        onClick = onMarkResolved,
                        enabled = !isBusy,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = EmeraldSecondary,
                            contentColor = Color.White,
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("warranty_claim_resolve_${pub.id}"),
                    ) {
                        Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Resolvida", maxLines = 1)
                    }
                }
            }
        }
    }
}

private fun decodeDataUrlBitmap(dataUrl: String): Bitmap? = runCatching {
    val commaIdx = dataUrl.indexOf(',')
    if (commaIdx < 0) return null
    val base64 = dataUrl.substring(commaIdx + 1)
    val bytes = Base64.decode(base64, Base64.DEFAULT)
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
}.getOrNull()
