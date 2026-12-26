package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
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
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.RequestQuote
import androidx.compose.material.icons.rounded.Share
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
import com.example.AppLockGuard
import com.example.data.PublicQuote
import com.example.data.PublicQuoteRequest
import com.example.data.Quote
import com.example.data.UserProfile
import com.example.ui.components.EmptyStateCard
import com.example.ui.theme.EmeraldSecondary
import com.example.ui.theme.NavyPrimary
import com.example.ui.theme.StatusGreen
import com.example.ui.theme.StatusGreenBg
import com.example.ui.theme.StatusRed
import com.example.ui.theme.StatusRedBg
import com.example.ui.theme.WhatsAppGreen
import com.example.util.WhatsAppHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private sealed interface UnifiedQuoteRequestItem {
    val itemKey: String
    val status: String
    val updatedSeconds: Long

    data class Standalone(val req: PublicQuoteRequest) : UnifiedQuoteRequestItem {
        override val itemKey: String get() = "pub_${req.id}"
        override val status: String get() = req.status
        override val updatedSeconds: Long get() = req.updatedAt?.seconds ?: req.createdAt?.seconds ?: 0L
    }

    data class Linked(val pub: PublicQuote, val clientPhone: String) : UnifiedQuoteRequestItem {
        override val itemKey: String get() = "lnk_${pub.id}"
        override val status: String get() = pub.quoteRequestStatus.orEmpty()
        override val updatedSeconds: Long get() = pub.updatedAt?.seconds ?: 0L
    }
}

@Composable
fun QuoteRequestsScreen(
    profile: UserProfile,
    publicQuotes: List<PublicQuote>,
    quotes: List<Quote>,
    isBusy: Boolean,
    onLoadPhotos: suspend (String) -> Result<List<String>>,
    onApproveRequest: (PublicQuote) -> Unit,
    onRejectRequest: (token: String) -> Unit,
    publicIntakeUrl: String = "",
    standaloneRequests: List<PublicQuoteRequest> = emptyList(),
    onLoadStandalonePhotos: suspend (String) -> Result<List<String>> = { Result.success(emptyList()) },
    onApproveStandaloneRequest: (PublicQuoteRequest) -> Unit = {},
    onRejectStandaloneRequest: (String) -> Unit = {},
    onCopyMessage: (String) -> Unit = {},
) {
    val context = LocalContext.current
    val quotesById = remember(quotes) { quotes.associateBy { it.id } }

    val unifiedItems = remember(standaloneRequests, publicQuotes, quotesById) {
        val list = mutableListOf<UnifiedQuoteRequestItem>()
        standaloneRequests.forEach { list += UnifiedQuoteRequestItem.Standalone(it) }
        publicQuotes
            .filter { !it.quoteRequestStatus.isNullOrBlank() }
            .forEach { pub ->
                val linkedQuote = quotesById[pub.quoteId]
                list += UnifiedQuoteRequestItem.Linked(pub, linkedQuote?.clientPhone.orEmpty())
            }
        list.sortedWith(
            compareBy<UnifiedQuoteRequestItem> {
                when (it.status) {
                    "OPEN" -> 0
                    "APPROVED" -> 1
                    else -> 2
                }
            }.thenByDescending { it.updatedSeconds }
        )
    }

    val openCount = remember(unifiedItems) { unifiedItems.count { it.status == "OPEN" } }
    var zoomedBitmap by remember { mutableStateOf<Bitmap?>(null) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = if (openCount > 0) EmeraldSecondary else NavyPrimary,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.RequestQuote,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(34.dp),
                    )
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(
                            text = if (openCount > 0) {
                                "$openCount pedido(s) de orçamento aguardando"
                            } else {
                                "Nenhum pedido de orçamento pendente"
                            },
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = "Ao aprovar, os dados, setor e fotos já abrem prontos no novo orçamento.",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.88f),
                        )
                    }
                }
            }
        }

        if (publicIntakeUrl.isNotBlank()) {
            item {
                PublicIntakeLinkCard(
                    businessName = profile.businessName.ifBlank { profile.ownerName.ifBlank { "Lidaly" } },
                    publicIntakeUrl = publicIntakeUrl,
                    onCopy = {
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                        cm?.setPrimaryClip(ClipData.newPlainText("Link de orçamento", publicIntakeUrl))
                        onCopyMessage("Link público copiado!")
                    },
                    onShare = {
                        val biz = profile.businessName.ifBlank { profile.ownerName.ifBlank { "nossa empresa" } }
                        val sendIntent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(
                                Intent.EXTRA_TEXT,
                                "Precisa de um orçamento de $biz? Preencha rapidinho por este link (sem senha):\n$publicIntakeUrl",
                            )
                        }
                        AppLockGuard.allowExternalLaunch()
                        context.startActivity(Intent.createChooser(sendIntent, "Compartilhar link público"))
                    },
                )
            }
        }

        if (unifiedItems.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Rounded.Description,
                    title = "Nenhum pedido de orçamento",
                    message = "Compartilhe seu link público acima. Quando um cliente enviar um pedido (com ou sem fotos), ele aparecerá aqui na hora.",
                )
            }
        } else {
            items(unifiedItems, key = { it.itemKey }) { item ->
                when (item) {
                    is UnifiedQuoteRequestItem.Standalone -> {
                        val req = item.req
                        QuoteRequestCard(
                            cardTestTag = "public_quote_request_card_${req.id}",
                            approveTestTag = "public_quote_request_approve_${req.id}",
                            rejectTestTag = "public_quote_request_reject_${req.id}",
                            whatsappTestTag = "public_quote_request_whatsapp_${req.id}",
                            originLabel = "Link público",
                            status = req.status,
                            sector = req.sector,
                            title = req.title,
                            subtitle = buildString {
                                append("Cliente: ${req.clientName}")
                                if (req.clientPhone.isNotBlank()) append(" • ${req.clientPhone}")
                            },
                            address = req.clientAddress,
                            sentDate = req.createdAtLabel,
                            description = req.description,
                            photoCount = req.photoCount,
                            photoCacheKey = "pub_${req.id}",
                            clientPhone = req.clientPhone,
                            isBusy = isBusy,
                            onLoadPhotos = { onLoadStandalonePhotos(req.id) },
                            onZoomPhoto = { zoomedBitmap = it },
                            onWhatsApp = {
                                val sender = profile.businessName.ifBlank { profile.ownerName.ifBlank { "Lidaly" } }
                                val msg = buildString {
                                    appendLine("Olá, ${req.clientName}!")
                                    appendLine()
                                    appendLine("Recebemos seu pedido de orçamento *${req.title}* enviado pelo link público para *$sender*.")
                                    appendLine("Vamos analisar as informações e retornar com sua proposta em breve.")
                                }
                                WhatsAppHelper.sendMessage(context, req.clientPhone, msg)
                            },
                            onApprove = { onApproveStandaloneRequest(req) },
                            onReject = { onRejectStandaloneRequest(req.id) },
                        )
                    }

                    is UnifiedQuoteRequestItem.Linked -> {
                        val pub = item.pub
                        val clientPhone = item.clientPhone
                        QuoteRequestCard(
                            cardTestTag = "quote_request_card_${pub.id}",
                            approveTestTag = "quote_request_approve_${pub.id}",
                            rejectTestTag = "quote_request_reject_${pub.id}",
                            whatsappTestTag = "quote_request_whatsapp_${pub.id}",
                            originLabel = "Ref. ${pub.displayCode}",
                            status = pub.quoteRequestStatus.orEmpty(),
                            sector = pub.quoteRequestSector.orEmpty(),
                            title = pub.quoteRequestTitle.orEmpty(),
                            subtitle = "Cliente: ${pub.clientName} • Ref. ${pub.displayCode}",
                            address = "",
                            sentDate = pub.quoteRequestDate.orEmpty(),
                            description = pub.quoteRequestDescription.orEmpty(),
                            photoCount = pub.quoteRequestPhotoCount,
                            photoCacheKey = "lnk_${pub.id}_${pub.quoteRequestId.orEmpty()}",
                            clientPhone = clientPhone,
                            isBusy = isBusy,
                            onLoadPhotos = { onLoadPhotos(pub.id) },
                            onZoomPhoto = { zoomedBitmap = it },
                            onWhatsApp = {
                                val sender = profile.businessName.ifBlank { profile.ownerName.ifBlank { "Lidaly" } }
                                val titlePart = pub.quoteRequestTitle.orEmpty().ifBlank { pub.quoteRequestSector.orEmpty() }
                                val msg = buildString {
                                    appendLine("Olá, ${pub.clientName}!")
                                    appendLine()
                                    appendLine("Recebemos seu pedido de orçamento *$titlePart* enviado para *$sender*.")
                                    appendLine("Vamos analisar as informações e retornar com sua proposta em breve.")
                                }
                                WhatsAppHelper.sendMessage(context, clientPhone, msg)
                            },
                            onApprove = { onApproveRequest(pub) },
                            onReject = { onRejectRequest(pub.id) },
                        )
                    }
                }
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
                        contentDescription = "Foto do pedido ampliada",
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
                            .testTag("quote_request_zoom_close"),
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
private fun PublicIntakeLinkCard(
    businessName: String,
    publicIntakeUrl: String,
    onCopy: () -> Unit,
    onShare: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        shadowElevation = 2.dp,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, EmeraldSecondary.copy(alpha = 0.35f), RoundedCornerShape(18.dp))
            .testTag("public_intake_link_card"),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .background(EmeraldSecondary.copy(alpha = 0.14f), RoundedCornerShape(10.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Link,
                        contentDescription = null,
                        tint = EmeraldSecondary,
                        modifier = Modifier.size(20.dp),
                    )
                }
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Link público de orçamento (sem senha)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = "Qualquer cliente de $businessName pode pedir orçamento sem expiração.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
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
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedButton(
                    onClick = onCopy,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("copy_public_intake_link_button"),
                ) {
                    Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Copiar link", maxLines = 1)
                }
                Button(
                    onClick = onShare,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = WhatsAppGreen,
                        contentColor = Color.White,
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("share_public_intake_link_button"),
                ) {
                    Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Compartilhar", maxLines = 1)
                }
            }
        }
    }
}

@Composable
private fun QuoteRequestCard(
    cardTestTag: String,
    approveTestTag: String,
    rejectTestTag: String,
    whatsappTestTag: String,
    originLabel: String,
    status: String,
    sector: String,
    title: String,
    subtitle: String,
    address: String,
    sentDate: String,
    description: String,
    photoCount: Int,
    photoCacheKey: String,
    clientPhone: String,
    isBusy: Boolean,
    onLoadPhotos: suspend () -> Result<List<String>>,
    onZoomPhoto: (Bitmap) -> Unit,
    onWhatsApp: () -> Unit,
    onApprove: () -> Unit,
    onReject: () -> Unit,
) {
    val isDark = MaterialTheme.colorScheme.surface.red < 0.25f
    val (badgeLabel, badgeFg, badgeBg) = when (status) {
        "OPEN" -> Triple(
            "Novo pedido",
            if (isDark) Color(0xFF6EE7B7) else EmeraldSecondary,
            if (isDark) Color(0xFF064E3B) else StatusGreenBg,
        )
        "APPROVED" -> Triple(
            "Aprovado",
            if (isDark) Color(0xFF34D399) else StatusGreen,
            if (isDark) Color(0xFF064E3B) else StatusGreenBg,
        )
        else -> Triple(
            "Recusado",
            if (isDark) Color(0xFFFCA5A5) else StatusRed,
            if (isDark) Color(0xFF450A0A) else StatusRedBg,
        )
    }

    var bitmaps by remember(photoCacheKey) { mutableStateOf<List<Bitmap>>(emptyList()) }
    var loadingPhotos by remember(photoCacheKey) { mutableStateOf(photoCount > 0) }
    var photoLoadError by remember(photoCacheKey) { mutableStateOf(false) }

    LaunchedEffect(photoCacheKey, photoCount) {
        if (photoCount <= 0) {
            loadingPhotos = false
            bitmaps = emptyList()
            return@LaunchedEffect
        }
        loadingPhotos = true
        photoLoadError = false
        onLoadPhotos()
            .onSuccess { dataUrls ->
                val decoded = withContext(Dispatchers.Default) {
                    dataUrls.mapNotNull { decodeRequestDataUrlBitmap(it) }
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
            .testTag(cardTestTag),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Text(
                        text = sector.ifBlank { "Setor não informado" },
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                        shape = RoundedCornerShape(999.dp),
                    ) {
                        Text(
                            text = originLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                        )
                    }
                }
                Spacer(Modifier.width(8.dp))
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
                text = title.ifBlank { "Solicitação de orçamento" },
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (address.isNotBlank()) {
                Spacer(Modifier.height(2.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.LocationOn,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(14.dp),
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = address,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (sentDate.isNotBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "Enviado em: $sentDate",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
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
                        text = "Descrição do problema",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = FontWeight.Bold,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = description.ifBlank { "Sem descrição informada." },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }

            if (photoCount > 0) {
                Spacer(Modifier.height(12.dp))
                Text(
                    text = "Fotos enviadas ($photoCount)",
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
                                    contentDescription = "Foto do pedido enviada pelo cliente",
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
                    status != "OPEN" -> {
                        Text(
                            text = "Fotos já transferidas/limpas da nuvem automaticamente.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            Spacer(Modifier.height(12.dp))
            if (status == "OPEN") {
                Button(
                    onClick = onApprove,
                    enabled = !isBusy,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = EmeraldSecondary,
                        contentColor = Color.White,
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag(approveTestTag),
                ) {
                    Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Aprovar e criar orçamento", fontWeight = FontWeight.Bold, maxLines = 1)
                }
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedButton(
                        onClick = onReject,
                        enabled = !isBusy,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag(rejectTestTag),
                    ) {
                        Text("Recusar", color = StatusRed, maxLines = 1)
                    }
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
                                .testTag(whatsappTestTag),
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.Chat, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("WhatsApp", maxLines = 1)
                        }
                    }
                }
            } else if (clientPhone.isNotBlank()) {
                Button(
                    onClick = onWhatsApp,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = WhatsAppGreen,
                        contentColor = Color.White,
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag(whatsappTestTag),
                ) {
                    Icon(Icons.AutoMirrored.Rounded.Chat, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("WhatsApp", maxLines = 1)
                }
            }
        }
    }
}

private fun decodeRequestDataUrlBitmap(dataUrl: String): Bitmap? = runCatching {
    val commaIdx = dataUrl.indexOf(',')
    if (commaIdx < 0) return null
    val base64 = dataUrl.substring(commaIdx + 1)
    val bytes = Base64.decode(base64, Base64.DEFAULT)
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
}.getOrNull()
