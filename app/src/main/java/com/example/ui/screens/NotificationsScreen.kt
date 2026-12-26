package com.example.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AssignmentLate
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsNone
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ui.components.EmptyStateCard
import com.example.ui.theme.EmeraldSecondary
import com.example.ui.theme.NavyPrimary
import com.example.util.AppNotification
import com.example.util.LocalAlertScheduler
import com.example.util.NotificationCategory
import com.example.util.NotificationSeverity
import com.example.util.NotificationTarget

private enum class NotificationFilter(val label: String) {
    ALL("Todas"),
    UNREAD("Não lidas"),
    URGENT("Urgentes"),
    WORK_ORDER("OS"),
    SCHEDULE("Agenda"),
    PAYMENT("Pagamentos"),
    QUOTE("Orçamentos"),
}

@Composable
fun NotificationsScreen(
    notifications: List<AppNotification>,
    readNotificationIds: Set<String>,
    isPro: Boolean = true,
    onOpenProUpgrade: () -> Unit = {},
    onMarkRead: (String) -> Unit,
    onMarkAllRead: (Collection<String>) -> Unit,
    onNavigate: (NotificationTarget) -> Unit,
    onBack: () -> Unit,
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    var hasNotifPermission by remember {
        mutableStateOf(LocalAlertScheduler.hasNotificationPermission(context))
    }
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        hasNotifPermission = granted
    }

    var selectedFilter by remember { mutableStateOf(NotificationFilter.ALL) }

    val unreadCount = remember(notifications, readNotificationIds) {
        notifications.count { it.id !in readNotificationIds }
    }
    val urgentCount = remember(notifications) {
        notifications.count { it.severity == NotificationSeverity.URGENT }
    }

    val filtered = remember(notifications, readNotificationIds, selectedFilter) {
        when (selectedFilter) {
            NotificationFilter.ALL -> notifications
            NotificationFilter.UNREAD -> notifications.filter { it.id !in readNotificationIds }
            NotificationFilter.URGENT -> notifications.filter { it.severity == NotificationSeverity.URGENT }
            NotificationFilter.WORK_ORDER -> notifications.filter { it.category == NotificationCategory.WORK_ORDER }
            NotificationFilter.SCHEDULE -> notifications.filter {
                it.category == NotificationCategory.SCHEDULE || it.category == NotificationCategory.TECH_VISIT
            }
            NotificationFilter.PAYMENT -> notifications.filter { it.category == NotificationCategory.PAYMENT }
            NotificationFilter.QUOTE -> notifications.filter { it.category == NotificationCategory.QUOTE }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (!isPro) {
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Avisos na barra do celular • PRO",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                            Text(
                                text = "Os alertas dentro do app são grátis. No Lidaly Pro você também é avisado mesmo com o app fechado.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Button(
                            onClick = onOpenProUpgrade,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = NavyPrimary,
                                contentColor = Color.White,
                            ),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.testTag("notifications_pro_upgrade_button"),
                        ) {
                            Text("Ver Pro")
                        }
                    }
                }
            }
        } else if (!hasNotifPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Avisos na barra do celular",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                            Text(
                                text = "Ative para ser avisado de OS e visitas mesmo com o app fechado.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Button(
                            onClick = { permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = EmeraldSecondary,
                                contentColor = Color.White,
                            ),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.testTag("enable_push_notifications_button"),
                        ) {
                            Text("Ativar")
                        }
                    }
                }
            }
        }

        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = 1.dp,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = when {
                                notifications.isEmpty() -> "Tudo em dia por aqui!"
                                unreadCount > 0 -> "$unreadCount alerta(s) não lido(s)"
                                else -> "Todos os alertas lidos"
                            },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = if (urgentCount > 0) {
                                "$urgentCount urgente(s) • ${notifications.size} no total"
                            } else {
                                "${notifications.size} alerta(s) ativo(s) no sistema"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = if (urgentCount > 0) {
                                MaterialTheme.colorScheme.error
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                        )
                    }
                    if (unreadCount > 0) {
                        TextButton(
                            onClick = { onMarkAllRead(notifications.map { it.id }) },
                            modifier = Modifier.testTag("notifications_mark_all_read_button"),
                        ) {
                            Icon(
                                Icons.Rounded.DoneAll,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(4.dp))
                            Text("Ler todas")
                        }
                    }
                }
            }
        }

        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                NotificationFilter.entries.forEach { filter ->
                    val count = when (filter) {
                        NotificationFilter.ALL -> notifications.size
                        NotificationFilter.UNREAD -> unreadCount
                        NotificationFilter.URGENT -> urgentCount
                        NotificationFilter.WORK_ORDER -> notifications.count { it.category == NotificationCategory.WORK_ORDER }
                        NotificationFilter.SCHEDULE -> notifications.count {
                            it.category == NotificationCategory.SCHEDULE || it.category == NotificationCategory.TECH_VISIT
                        }
                        NotificationFilter.PAYMENT -> notifications.count { it.category == NotificationCategory.PAYMENT }
                        NotificationFilter.QUOTE -> notifications.count { it.category == NotificationCategory.QUOTE }
                    }
                    FilterChip(
                        selected = selectedFilter == filter,
                        onClick = { selectedFilter = filter },
                        label = {
                            Text(
                                text = if (count > 0) "${filter.label} ($count)" else filter.label,
                                maxLines = 1,
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = NavyPrimary,
                            selectedLabelColor = Color.White,
                        ),
                        modifier = Modifier.testTag("notifications_filter_${filter.name.lowercase()}"),
                    )
                }
            }
        }

        if (filtered.isEmpty()) {
            item {
                Spacer(Modifier.height(12.dp))
                EmptyStateCard(
                    icon = Icons.Rounded.NotificationsNone,
                    title = if (notifications.isEmpty()) {
                        "Nenhuma notificação no momento"
                    } else {
                        "Nenhum alerta nesta categoria"
                    },
                    message = if (notifications.isEmpty()) {
                        "Quando houver OS agendada atrasada, serviço em aberto, pagamento pendente, visita técnica ou orçamento aguardando resposta, você verá tudo aqui."
                    } else {
                        "Selecione outra aba acima para visualizar os demais alertas."
                    },
                )
            }
        } else {
            items(filtered, key = { it.id }) { notification ->
                val isUnread = notification.id !in readNotificationIds
                NotificationCard(
                    notification = notification,
                    isUnread = isUnread,
                    onClick = {
                        onMarkRead(notification.id)
                        onNavigate(notification.target)
                    },
                )
            }
        }
    }
}

@Composable
private fun NotificationCard(
    notification: AppNotification,
    isUnread: Boolean,
    onClick: () -> Unit,
) {
    val accentColor = when (notification.severity) {
        NotificationSeverity.URGENT -> MaterialTheme.colorScheme.error
        NotificationSeverity.WARNING -> MaterialTheme.colorScheme.tertiary
        NotificationSeverity.INFO -> MaterialTheme.colorScheme.secondary
    }
    val surfaceColor = MaterialTheme.colorScheme.surface
    val containerColor = when {
        notification.severity == NotificationSeverity.URGENT && isUnread ->
            MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.40f).compositeOver(surfaceColor)
        isUnread -> surfaceColor
        else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f).compositeOver(surfaceColor)
    }
    val borderColor = when {
        notification.severity == NotificationSeverity.URGENT && isUnread ->
            accentColor.copy(alpha = 0.35f)
        isUnread -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)
        else -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
    }
    val icon: ImageVector = when (notification.category) {
        NotificationCategory.WORK_ORDER ->
            if (notification.severity == NotificationSeverity.URGENT) Icons.Rounded.AssignmentLate else Icons.Rounded.Build
        NotificationCategory.SCHEDULE -> Icons.Rounded.CalendarMonth
        NotificationCategory.TECH_VISIT -> Icons.Rounded.NotificationsActive
        NotificationCategory.PAYMENT -> Icons.Rounded.Payments
        NotificationCategory.QUOTE -> Icons.Rounded.Description
        NotificationCategory.WARRANTY -> Icons.Rounded.VerifiedUser
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = containerColor,
        border = BorderStroke(0.75.dp, borderColor),
        shadowElevation = 0.dp,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("notification_card_${notification.category.name.lowercase()}"),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(accentColor.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = notification.category.label,
                    tint = accentColor,
                    modifier = Modifier.size(22.dp),
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = notification.title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = if (isUnread) FontWeight.Bold else FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(Modifier.width(6.dp))
                    if (isUnread) {
                        Box(
                            modifier = Modifier
                                .size(9.dp)
                                .clip(CircleShape)
                                .background(accentColor),
                        )
                    }
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = notification.message,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = if (isUnread) 0.9f else 0.72f),
                )
                Spacer(Modifier.height(6.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = accentColor.copy(alpha = 0.14f),
                    ) {
                        Text(
                            text = when (notification.severity) {
                                NotificationSeverity.URGENT -> "URGENTE"
                                NotificationSeverity.WARNING -> "ATENÇÃO"
                                NotificationSeverity.INFO -> notification.category.label.uppercase()
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = accentColor,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                        )
                    }
                    Text(
                        text = notification.meta,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                }
            }
        }
    }
}
