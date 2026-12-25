package com.example.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.UserProfile
import com.example.ui.theme.EmeraldSecondary
import com.example.ui.theme.NavyPrimary
import com.example.ui.theme.ProGold

enum class MoreDestination(
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val useEmeraldAccent: Boolean,
    val testTag: String,
) {
    CLIENTS(
        title = "Clientes",
        subtitle = "Cadastro rápido e ViaCEP",
        icon = Icons.Rounded.People,
        useEmeraldAccent = false,
        testTag = "more_clients_card",
    ),
    SCHEDULE(
        title = "Agendamento",
        subtitle = "Calendário e horários",
        icon = Icons.Rounded.CalendarMonth,
        useEmeraldAccent = true,
        testTag = "more_schedule_card",
    ),
    FINANCE(
        title = "Financeiro",
        subtitle = "Recebidos e a receber",
        icon = Icons.Rounded.AccountBalanceWallet,
        useEmeraldAccent = false,
        testTag = "more_finance_card",
    ),
    CATALOG(
        title = "Catálogo",
        subtitle = "Materiais e preços",
        icon = Icons.Rounded.Inventory2,
        useEmeraldAccent = true,
        testTag = "more_catalog_card",
    ),
    TECH_VISITS(
        title = "Visita Técnica",
        subtitle = "Agenda e diagnóstico",
        icon = Icons.Rounded.Build,
        useEmeraldAccent = false,
        testTag = "more_visits_card",
    ),
    WARRANTIES(
        title = "Garantia",
        subtitle = "Termos e certificados",
        icon = Icons.Rounded.VerifiedUser,
        useEmeraldAccent = true,
        testTag = "more_warranty_card",
    ),
    PROFILE(
        title = "Perfil",
        subtitle = "Logo e plano SaaS",
        icon = Icons.Rounded.Person,
        useEmeraldAccent = false,
        testTag = "more_profile_card",
    ),
    SETTINGS(
        title = "Configurações",
        subtitle = "Tema e padrões",
        icon = Icons.Rounded.Settings,
        useEmeraldAccent = true,
        testTag = "more_settings_card",
    ),
}

@Composable
fun MoreScreen(
    profile: UserProfile,
    clientsCount: Int,
    appointmentsCount: Int,
    catalogCount: Int,
    visitsCount: Int,
    warrantiesCount: Int,
    onNavigate: (MoreDestination) -> Unit,
    onOpenProUpgrade: () -> Unit,
) {
    fun badgeFor(dest: MoreDestination): String? = when (dest) {
        MoreDestination.CLIENTS -> "$clientsCount"
        MoreDestination.SCHEDULE -> "$appointmentsCount"
        MoreDestination.CATALOG -> "$catalogCount"
        MoreDestination.TECH_VISITS -> "$visitsCount"
        MoreDestination.WARRANTIES -> "$warrantiesCount"
        else -> null
    }

    LazyVerticalGrid(
        columns = GridCells.Fixed(2),
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(span = { GridItemSpan(2) }) {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = NavyPrimary,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        if (profile.isPro) onNavigate(MoreDestination.PROFILE)
                        else onOpenProUpgrade()
                    },
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = profile.businessName.ifBlank { profile.ownerName.ifBlank { "Lidaly" } },
                            style = MaterialTheme.typography.titleLarge,
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = if (profile.isPro) "Plano Pro • Recursos ilimitados"
                            else "Plano Grátis • Toque para evoluir ao Pro",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFFD7E5F8),
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Surface(
                        color = if (profile.isPro) ProGold else EmeraldSecondary,
                        shape = RoundedCornerShape(999.dp),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                Icons.Rounded.Star,
                                contentDescription = null,
                                tint = if (profile.isPro) Color(0xFF422006) else Color.White,
                                modifier = Modifier.size(14.dp),
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = if (profile.isPro) "PRO" else "EVOLUIR",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (profile.isPro) Color(0xFF422006) else Color.White,
                                fontWeight = FontWeight.ExtraBold,
                            )
                        }
                    }
                }
            }
        }

        items(MoreDestination.entries) { dest ->
            val iconBg = if (dest.useEmeraldAccent) {
                MaterialTheme.colorScheme.secondaryContainer
            } else {
                MaterialTheme.colorScheme.primaryContainer
            }
            val iconColor = if (dest.useEmeraldAccent) {
                MaterialTheme.colorScheme.onSecondaryContainer
            } else {
                MaterialTheme.colorScheme.onPrimaryContainer
            }
            val badge = badgeFor(dest)

            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = 1.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(126.dp)
                    .clickable { onNavigate(dest) }
                    .testTag(dest.testTag),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(iconBg),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = dest.icon,
                                contentDescription = dest.title,
                                tint = iconColor,
                                modifier = Modifier.size(24.dp),
                            )
                        }
                        if (badge != null) {
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                shape = RoundedCornerShape(999.dp),
                            ) {
                                Text(
                                    text = badge,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                )
                            }
                        }
                    }
                    Column {
                        Text(
                            text = dest.title,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = dest.subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}
