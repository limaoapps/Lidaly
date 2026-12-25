package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.Assignment
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.rounded.Assignment
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.AppPreferences
import com.example.data.AppRepository
import com.example.data.AppSettings
import com.example.data.AppointmentStatus
import com.example.data.Client
import com.example.data.Quote
import com.example.data.TechVisit
import com.example.data.TechVisitStatus
import com.example.data.ThemeMode
import com.example.data.UiState
import com.example.data.UserProfile
import com.example.data.WorkOrder
import com.example.data.WorkOrderStatus
import com.example.ui.MainViewModel
import com.example.ui.auth.AppLockMode
import com.example.ui.auth.AppLockScreen
import com.example.ui.auth.AuthScreen
import com.example.ui.auth.performSignOut
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.ui.components.ErrorStateCard
import com.example.ui.components.LoadingStateBox
import com.example.ui.components.MaterialChecklistDialog
import com.example.ui.components.ProUpgradeDialog
import com.example.util.WhatsAppHelper
import com.example.ui.screens.CatalogScreen
import com.example.ui.screens.ClientDetailScreen
import com.example.ui.screens.ClientFormScreen
import com.example.ui.screens.ClientsScreen
import com.example.ui.screens.FinanceScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.MoreDestination
import com.example.ui.screens.MoreScreen
import com.example.ui.screens.NotificationsScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.PublicQuotePreviewScreen
import com.example.ui.screens.QuoteFormScreen
import com.example.ui.screens.QuotesScreen
import com.example.ui.screens.ScheduleScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.TechVisitsScreen
import com.example.ui.screens.WarrantiesScreen
import com.example.ui.screens.WarrantyClaimsScreen
import com.example.ui.screens.WorkOrderDetailScreen
import com.example.ui.screens.WorkOrdersScreen
import com.example.ui.screens.clientMatchesRecord
import com.example.ui.theme.AutonomoProTheme
import com.example.util.BrazilUtils
import com.example.util.LocalAlertScheduler
import com.example.util.NotificationBuilder
import com.example.util.NotificationTarget
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.delay

private data class PendingSystemAlert(
    val osId: String?,
    val visitId: String?,
    val type: String?,
    val seq: Long = System.nanoTime(),
)

class MainActivity : ComponentActivity() {
    private var pendingSystemAlertState by mutableStateOf<PendingSystemAlert?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val appPreferences = AppPreferences(applicationContext)
        val initialToken = intent?.data?.getQueryParameter("token")
        extractSystemAlert(intent)?.let { pendingSystemAlertState = it }
        setContent {
            val settings by appPreferences.settings.collectAsStateWithLifecycle()
            val darkTheme = when (settings.themeMode) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }
            val view = androidx.compose.ui.platform.LocalView.current
            if (!view.isInEditMode) {
                androidx.compose.runtime.SideEffect {
                    val window = (view.context as? android.app.Activity)?.window ?: return@SideEffect
                    val controller = androidx.core.view.WindowCompat.getInsetsController(window, view)
                    controller.isAppearanceLightStatusBars = !darkTheme
                    controller.isAppearanceLightNavigationBars = !darkTheme
                }
            }
            AutonomoProTheme(darkTheme = darkTheme) {
                Surface(modifier = Modifier.fillMaxSize()) {
                    AppNavigation(
                        appPreferences = appPreferences,
                        appSettings = settings,
                        initialDeepLinkToken = initialToken,
                        pendingSystemAlert = pendingSystemAlertState,
                        onConsumeSystemAlert = { pendingSystemAlertState = null },
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        extractSystemAlert(intent)?.let { pendingSystemAlertState = it }
    }

    private fun extractSystemAlert(intent: Intent?): PendingSystemAlert? {
        if (intent == null) return null
        val osId = intent.getStringExtra(LocalAlertScheduler.EXTRA_OS_ID)
        val visitId = intent.getStringExtra(LocalAlertScheduler.EXTRA_VISIT_ID)
        val type = intent.getStringExtra(LocalAlertScheduler.EXTRA_ALERT_TYPE)
        return if (!osId.isNullOrBlank() || !visitId.isNullOrBlank() || !type.isNullOrBlank()) {
            PendingSystemAlert(osId = osId, visitId = visitId, type = type)
        } else {
            null
        }
    }
}

private enum class AppTab(
    val shortLabel: String,
    val title: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String,
) {
    HOME("Início", "Lidaly", Icons.Rounded.Home, Icons.Outlined.Home, "nav_home"),
    QUOTES("Orçamento", "Orçamentos", Icons.Rounded.Description, Icons.Outlined.Description, "nav_quotes"),
    WORK_ORDERS("OS", "Ordens de Serviço", Icons.Rounded.Assignment, Icons.Outlined.Assignment, "nav_os"),
    MORE("Mais", "Mais", Icons.Rounded.GridView, Icons.Outlined.GridView, "nav_more"),
}

private sealed interface SubScreen {
    data object None : SubScreen
    data object ClientsList : SubScreen
    data object Schedule : SubScreen
    data object Finance : SubScreen
    data object Catalog : SubScreen
    data object TechVisits : SubScreen
    data object Warranties : SubScreen
    data object WarrantyClaims : SubScreen
    data object Profile : SubScreen
    data object Settings : SubScreen
    data object Notifications : SubScreen
    data class ClientDetail(
        val clientId: String,
        val returnTo: SubScreen = ClientsList,
    ) : SubScreen
    data class ClientForm(
        val existing: Client?,
        val returnTo: SubScreen = ClientsList,
    ) : SubScreen
    data class QuoteForm(
        val existing: Quote?,
        val prefillClientId: String? = null,
        val prefillTravelFee: Double? = null,
        val sourceVisit: TechVisit? = null,
        val returnTo: SubScreen = None,
    ) : SubScreen
    data class PublicQuotePreview(
        val quoteId: String,
        val returnTo: SubScreen = None,
    ) : SubScreen
    data class WorkOrderDetail(
        val osId: String,
        val returnTo: SubScreen = None,
    ) : SubScreen
}

object AppLockGuard {
    @Volatile
    var suppressNextStopLock: Boolean = false

    fun allowExternalLaunch() {
        suppressNextStopLock = true
    }

    fun clear() {
        suppressNextStopLock = false
    }
}

@Composable
private fun AppNavigation(
    appPreferences: AppPreferences,
    appSettings: AppSettings,
    initialDeepLinkToken: String? = null,
    pendingSystemAlert: PendingSystemAlert? = null,
    onConsumeSystemAlert: () -> Unit = {},
) {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val lifecycleOwner = LocalLifecycleOwner.current

    var isAppUnlocked by remember(user?.uid) { mutableStateOf(false) }
    var setupSkippedThisSession by remember(user?.uid) { mutableStateOf(false) }

    DisposableEffect(lifecycleOwner, appSettings.appLockEnabled, appSettings.appLockPinHash) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP && appSettings.appLockEnabled && appSettings.appLockPinHash.isNotBlank()) {
                if (AppLockGuard.suppressNextStopLock) {
                    AppLockGuard.suppressNextStopLock = false
                } else {
                    isAppUnlocked = false
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    if (user == null) {
        AuthScreen(onAuthSuccess = { currentUser = Firebase.auth.currentUser })
    } else {
        val needsSetup = appSettings.appLockPinHash.isBlank() && !setupSkippedThisSession
        val needsUnlock = !needsSetup && appSettings.appLockEnabled && appSettings.appLockPinHash.isNotBlank() && !isAppUnlocked

        // Keep AutonomoProApp mounted so external intents (camera/gallery/WhatsApp) and PIN lock
        // never destroy the open screen, launchers, or pending captured photo state.
        Box(modifier = Modifier.fillMaxSize()) {
            key(user.uid) {
                AutonomoProApp(
                    currentUserId = user.uid,
                    userEmail = user.email,
                    initialDisplayName = user.displayName,
                    appPreferences = appPreferences,
                    appSettings = appSettings,
                    initialDeepLinkToken = initialDeepLinkToken,
                    pendingSystemAlert = pendingSystemAlert,
                    onConsumeSystemAlert = onConsumeSystemAlert,
                )
            }

            if (needsSetup) {
                Surface(modifier = Modifier.fillMaxSize()) {
                    AppLockScreen(
                        mode = AppLockMode.SETUP,
                        expectedPinHash = "",
                        userEmail = user.email,
                        onUnlocked = { isAppUnlocked = true },
                        onPinCreated = { pin ->
                            appPreferences.setAppLockPin(pin, enabled = true)
                            isAppUnlocked = true
                        },
                        onSkipSetup = {
                            setupSkippedThisSession = true
                            isAppUnlocked = true
                        },
                    )
                }
            } else if (needsUnlock) {
                Surface(modifier = Modifier.fillMaxSize()) {
                    AppLockScreen(
                        mode = AppLockMode.UNLOCK,
                        expectedPinHash = appSettings.appLockPinHash,
                        userEmail = user.email,
                        onUnlocked = { isAppUnlocked = true },
                        onPinCreated = {},
                        onSignOut = {
                            isAppUnlocked = false
                            performSignOut(credentialManager, scope)
                        },
                    )
                }
            }
        }
    }
}

private data class PendingChecklist(
    val os: WorkOrder,
    val materials: List<String>,
    val targetTab: AppTab?,
    val returnTo: SubScreen,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AutonomoProApp(
    currentUserId: String,
    userEmail: String?,
    initialDisplayName: String?,
    appPreferences: AppPreferences,
    appSettings: AppSettings,
    initialDeepLinkToken: String? = null,
    pendingSystemAlert: PendingSystemAlert? = null,
    onConsumeSystemAlert: () -> Unit = {},
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: MainViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                MainViewModel(AppRepository(db), currentUserId, initialDisplayName, app.applicationContext)
            }
        },
    )

    val profileState by viewModel.profileState.collectAsStateWithLifecycle()
    val clientsState by viewModel.clientsState.collectAsStateWithLifecycle()
    val quotesState by viewModel.quotesState.collectAsStateWithLifecycle()
    val workOrdersState by viewModel.workOrdersState.collectAsStateWithLifecycle()
    val catalogState by viewModel.catalogState.collectAsStateWithLifecycle()
    val techVisitsState by viewModel.techVisitsState.collectAsStateWithLifecycle()
    val scheduleConfig by viewModel.scheduleConfigState.collectAsStateWithLifecycle()
    val appointmentsState by viewModel.appointmentsState.collectAsStateWithLifecycle()
    val publicQuotes by viewModel.publicQuotesState.collectAsStateWithLifecycle()
    val finance by viewModel.financeSummary.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(viewModel) {
        viewModel.events.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    var currentTab by remember { mutableStateOf(AppTab.HOME) }
    var subScreen by remember { mutableStateOf<SubScreen>(SubScreen.None) }
    var showProDialog by remember { mutableStateOf(false) }
    var deepLinkHandled by remember { mutableStateOf(false) }

    BackHandler(enabled = subScreen is SubScreen.None && currentTab != AppTab.HOME) {
        currentTab = AppTab.HOME
    }

    val profile = (profileState as? UiState.Success)?.data
        ?: UserProfile(userId = currentUserId, ownerName = initialDisplayName ?: "Profissional")
    val clients = (clientsState as? UiState.Success)?.data.orEmpty()
    val quotes = (quotesState as? UiState.Success)?.data.orEmpty()
    val workOrders = (workOrdersState as? UiState.Success)?.data.orEmpty()
    val catalogItems = (catalogState as? UiState.Success)?.data.orEmpty()
    val techVisits = (techVisitsState as? UiState.Success)?.data.orEmpty()
    val appointments = (appointmentsState as? UiState.Success)?.data.orEmpty()

    val bookedSlotLabelsSet = remember(appointments) {
        appointments
            .filter { it.statusEnum != AppointmentStatus.CANCELLED }
            .map { "${it.scheduledDate}_${it.scheduledTime}" }
            .toSet()
    }
    val activeAppointmentsCount = remember(appointments) {
        appointments.count { it.statusEnum != AppointmentStatus.CANCELLED }
    }

    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(15_000L)
            nowMillis = System.currentTimeMillis()
        }
    }

    val activeWarrantyClaimsCount = remember(publicQuotes) {
        publicQuotes.count { it.hasActiveWarrantyClaim }
    }
    val overdueWorkOrders = remember(workOrders, nowMillis) {
        workOrders.filter { os ->
            os.statusEnum == WorkOrderStatus.SCHEDULED &&
                BrazilUtils.isWorkOrderScheduledOverdue(os.scheduledDate, os.scheduledTime, nowMillis)
        }
    }
    val notifications = remember(
        nowMillis,
        quotes,
        workOrders,
        appointments,
        techVisits,
        appSettings.defaultWarranty,
        publicQuotes,
    ) {
        NotificationBuilder.buildNotifications(
            nowMillis = nowMillis,
            quotes = quotes,
            workOrders = workOrders,
            appointments = appointments,
            techVisits = techVisits,
            defaultWarranty = appSettings.defaultWarranty,
            publicQuotes = publicQuotes,
        )
    }
    LaunchedEffect(workOrders, techVisits, profile.isPro) {
        if (profile.isPro) {
            LocalAlertScheduler.syncAlarms(context, workOrders, techVisits)
        } else {
            LocalAlertScheduler.syncAlarms(context, emptyList(), emptyList())
        }
    }
    val unreadNotificationsCount = remember(notifications, appSettings.readNotificationIds) {
        notifications.count { it.id !in appSettings.readNotificationIds }
    }
    val serviceCountsByClientId = remember(clients, workOrders, quotes, techVisits) {
        clients.associate { client ->
            val osCount = workOrders.count { clientMatchesRecord(client, it.clientId, it.clientName, it.clientPhone) }
            val qCount = quotes.count { clientMatchesRecord(client, it.clientId, it.clientName, it.clientPhone) }
            val vCount = techVisits.count { clientMatchesRecord(client, it.clientId, it.clientName, it.clientPhone) }
            client.id to (osCount + qCount + vCount)
        }
    }

    var restoredOpenOs by remember { mutableStateOf(false) }
    LaunchedEffect(workOrders) {
        if (!restoredOpenOs && initialDeepLinkToken.isNullOrBlank() && pendingSystemAlert == null && workOrders.isNotEmpty()) {
            restoredOpenOs = true
            val savedId = appSettings.lastOpenOsId
            if (!savedId.isNullOrBlank()) {
                val found = workOrders.firstOrNull { it.id == savedId }
                val isStillOpen = found != null && (
                    found.statusEnum == WorkOrderStatus.SCHEDULED ||
                        found.statusEnum == WorkOrderStatus.IN_PROGRESS ||
                        found.statusEnum == WorkOrderStatus.WAITING_MATERIAL
                    )
                if (isStillOpen && subScreen is SubScreen.None) {
                    currentTab = AppTab.WORK_ORDERS
                    subScreen = SubScreen.WorkOrderDetail(osId = savedId, returnTo = SubScreen.None)
                } else if (!isStillOpen) {
                    appPreferences.setLastOpenOsId(null)
                }
            }
        }
    }

    LaunchedEffect(initialDeepLinkToken, quotes) {
        if (!deepLinkHandled && !initialDeepLinkToken.isNullOrBlank() && quotes.isNotEmpty()) {
            val matched = quotes.firstOrNull { it.publicToken == initialDeepLinkToken }
            if (matched != null) {
                deepLinkHandled = true
                currentTab = AppTab.QUOTES
                subScreen = SubScreen.PublicQuotePreview(quoteId = matched.id, returnTo = SubScreen.None)
            }
        }
    }

    val usedQuotesThisMonth = remember(quotes) {
        val currentMonth = BrazilUtils.currentYearMonth()
        quotes.count { it.yearMonth == currentMonth }
    }
    val warrantiesCount = remember(workOrders) {
        workOrders.count { it.statusEnum == WorkOrderStatus.COMPLETED }
    }

    fun tryOpenNewQuote(
        prefillClientId: String? = null,
        prefillTravelFee: Double? = null,
        returnTo: SubScreen = SubScreen.None,
    ) {
        if (viewModel.canCreateNewQuote()) {
            subScreen = SubScreen.QuoteForm(
                existing = null,
                prefillClientId = prefillClientId,
                prefillTravelFee = prefillTravelFee,
                returnTo = returnTo,
            )
        } else {
            showProDialog = true
        }
    }

    var pendingChecklist by remember { mutableStateOf<PendingChecklist?>(null) }

    fun openWorkOrderWithOptionalChecklist(
        os: WorkOrder,
        targetTab: AppTab? = null,
        returnTo: SubScreen = SubScreen.None,
    ) {
        val isOpen = os.statusEnum == WorkOrderStatus.SCHEDULED ||
            os.statusEnum == WorkOrderStatus.IN_PROGRESS ||
            os.statusEnum == WorkOrderStatus.WAITING_MATERIAL
        // Only show checklist prompt when opening a SCHEDULED OS for the first time
        val shouldPromptChecklist = os.statusEnum == WorkOrderStatus.SCHEDULED
        val linkedQuote = if (shouldPromptChecklist) {
            quotes.firstOrNull { (!os.quoteId.isNullOrBlank() && it.id == os.quoteId) || it.linkedOsId == os.id }
        } else null
        val materials = linkedQuote?.let { WhatsAppHelper.extractChecklistMaterials(it) }.orEmpty()
        if (materials.isNotEmpty()) {
            pendingChecklist = PendingChecklist(
                os = os,
                materials = materials,
                targetTab = targetTab,
                returnTo = returnTo,
            )
        } else {
            if (isOpen) appPreferences.setLastOpenOsId(os.id)
            if (targetTab != null) currentTab = targetTab
            subScreen = SubScreen.WorkOrderDetail(osId = os.id, returnTo = returnTo)
        }
    }

    fun triggerTechnicianReschedule(os: WorkOrder) {
        pendingChecklist = null
        appPreferences.setLastOpenOsId(null)
        subScreen = SubScreen.None
        viewModel.releaseOsForReschedule(os) { token, accessCode ->
            val cleanBase = appSettings.publicQuoteBaseUrl.trim().trimEnd('/')
            val separator = if (cleanBase.contains("?")) "&" else "?"
            val publicUrl = token?.takeIf { it.isNotBlank() }?.let { "$cleanBase${separator}token=$it" }
            val msg = WhatsAppHelper.buildTechnicianRescheduleMessage(
                profile = profile,
                os = os,
                publicApprovalUrl = publicUrl,
                accessCode = accessCode,
            )
            WhatsAppHelper.sendMessage(context, os.clientPhone, msg)
        }
    }

    LaunchedEffect(pendingSystemAlert, workOrdersState, quotesState) {
        val alert = pendingSystemAlert ?: return@LaunchedEffect
        if (alert.type == "VISIT") {
            currentTab = AppTab.MORE
            subScreen = SubScreen.TechVisits
            onConsumeSystemAlert()
            return@LaunchedEffect
        }
        val targetOsId = alert.osId?.takeIf { it.isNotBlank() }
        if (targetOsId == null) {
            onConsumeSystemAlert()
            return@LaunchedEffect
        }
        if (workOrdersState !is UiState.Success || quotesState !is UiState.Success) return@LaunchedEffect
        val foundOs = workOrders.firstOrNull { it.id == targetOsId }
        if (foundOs != null) {
            openWorkOrderWithOptionalChecklist(
                os = foundOs,
                targetTab = AppTab.WORK_ORDERS,
                returnTo = SubScreen.None,
            )
        } else {
            currentTab = AppTab.WORK_ORDERS
            subScreen = SubScreen.None
            viewModel.emitMessage("Ordem de serviço não encontrada.")
        }
        onConsumeSystemAlert()
    }

    fun openFromMore(dest: MoreDestination) {
        subScreen = when (dest) {
            MoreDestination.CLIENTS -> SubScreen.ClientsList
            MoreDestination.SCHEDULE -> SubScreen.Schedule
            MoreDestination.FINANCE -> SubScreen.Finance
            MoreDestination.CATALOG -> SubScreen.Catalog
            MoreDestination.TECH_VISITS -> SubScreen.TechVisits
            MoreDestination.WARRANTIES -> SubScreen.Warranties
            MoreDestination.PROFILE -> SubScreen.Profile
            MoreDestination.SETTINGS -> SubScreen.Settings
        }
    }

    val moreHubTitle: String? = when (subScreen) {
        SubScreen.ClientsList -> "Clientes"
        SubScreen.Schedule -> "Agendamento"
        SubScreen.Finance -> "Financeiro"
        SubScreen.Catalog -> "Catálogo de Materiais"
        SubScreen.TechVisits -> "Visita Técnica"
        SubScreen.Warranties -> "Garantias"
        SubScreen.WarrantyClaims -> "Acionamentos de Garantia"
        SubScreen.Profile -> "Perfil e Plano"
        SubScreen.Settings -> "Configurações"
        SubScreen.Notifications -> "Notificações"
        is SubScreen.ClientDetail -> "Detalhes do cliente"
        else -> null
    }

    if (moreHubTitle != null) {
        BackHandler {
            val currentSub = subScreen
            subScreen = if (currentSub is SubScreen.ClientDetail) currentSub.returnTo else SubScreen.None
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Row(modifier = Modifier.fillMaxSize()) {
            if (useRail && subScreen is SubScreen.None) {
                NavigationRail(
                    containerColor = MaterialTheme.colorScheme.surface,
                    contentColor = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.windowInsetsPadding(WindowInsets.statusBars),
                ) {
                    AppTab.entries.forEach { tab ->
                        val selected = currentTab == tab
                        NavigationRailItem(
                            selected = selected,
                            onClick = { currentTab = tab },
                            colors = NavigationRailItemDefaults.colors(
                                selectedIconColor = MaterialTheme.colorScheme.secondary,
                                selectedTextColor = MaterialTheme.colorScheme.primary,
                                indicatorColor = MaterialTheme.colorScheme.secondaryContainer,
                                unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            ),
                            icon = {
                                Icon(
                                    imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                    contentDescription = tab.title,
                                )
                            },
                            label = { Text(tab.shortLabel, maxLines = 1, softWrap = false) },
                            modifier = Modifier.testTag(tab.testTag),
                        )
                    }
                }
            }

            Scaffold(
                modifier = Modifier.weight(1f),
                snackbarHost = { SnackbarHost(snackbarHostState) },
                contentWindowInsets = WindowInsets(0, 0, 0, 0),
                topBar = {
                    when {
                        subScreen is SubScreen.None -> {
                            TopAppBar(
                                title = {
                                    Text(
                                        text = currentTab.title,
                                        style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.Bold,
                                    )
                                },
                                actions = {
                                    if (currentTab == AppTab.HOME) {
                                        IconButton(
                                            onClick = { subScreen = SubScreen.Notifications },
                                            modifier = Modifier.testTag("home_notifications_button"),
                                        ) {
                                            BadgedBox(
                                                badge = {
                                                    if (unreadNotificationsCount > 0) {
                                                        Badge(
                                                            containerColor = MaterialTheme.colorScheme.error,
                                                            contentColor = Color.White,
                                                        ) {
                                                            Text(
                                                                text = if (unreadNotificationsCount > 99) "99+" else unreadNotificationsCount.toString(),
                                                                style = MaterialTheme.typography.labelSmall,
                                                            )
                                                        }
                                                    }
                                                },
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Notifications,
                                                    contentDescription = "Notificações",
                                                    tint = MaterialTheme.colorScheme.onBackground,
                                                )
                                            }
                                        }
                                    }
                                },
                                colors = TopAppBarDefaults.topAppBarColors(
                                    containerColor = MaterialTheme.colorScheme.background,
                                    scrolledContainerColor = MaterialTheme.colorScheme.surface,
                                ),
                            )
                        }
                        moreHubTitle != null -> {
                            TopAppBar(
                                title = {
                                    Text(
                                        text = moreHubTitle,
                                        style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.Bold,
                                    )
                                },
                                navigationIcon = {
                                    IconButton(
                                        onClick = {
                                            val currentSub = subScreen
                                            subScreen = if (currentSub is SubScreen.ClientDetail) currentSub.returnTo else SubScreen.None
                                        },
                                        modifier = Modifier.testTag("subscreen_back_button"),
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                            contentDescription = "Voltar",
                                        )
                                    }
                                },
                                colors = TopAppBarDefaults.topAppBarColors(
                                    containerColor = MaterialTheme.colorScheme.background,
                                    scrolledContainerColor = MaterialTheme.colorScheme.surface,
                                ),
                            )
                        }
                    }
                },
                bottomBar = {
                    if (!useRail && subScreen is SubScreen.None) {
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surface,
                            contentColor = MaterialTheme.colorScheme.primary,
                            tonalElevation = 0.dp,
                            windowInsets = WindowInsets.navigationBars,
                        ) {
                            AppTab.entries.forEach { tab ->
                                val selected = currentTab == tab
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { currentTab = tab },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = MaterialTheme.colorScheme.secondary,
                                        selectedTextColor = MaterialTheme.colorScheme.primary,
                                        indicatorColor = MaterialTheme.colorScheme.secondaryContainer,
                                        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    ),
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = tab.title,
                                            modifier = Modifier.size(22.dp),
                                        )
                                    },
                                    label = {
                                        Text(
                                            text = tab.shortLabel,
                                            style = MaterialTheme.typography.labelSmall,
                                            maxLines = 1,
                                            softWrap = false,
                                            overflow = TextOverflow.Clip,
                                        )
                                    },
                                    modifier = Modifier.testTag(tab.testTag),
                                )
                            }
                        }
                    }
                },
            ) { innerPadding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .let { mod ->
                            when {
                                moreHubTitle != null -> mod.windowInsetsPadding(WindowInsets.navigationBars)
                                subScreen !is SubScreen.None -> mod
                                    .windowInsetsPadding(WindowInsets.statusBars)
                                    .windowInsetsPadding(WindowInsets.navigationBars)
                                else -> mod
                            }
                        },
                    contentAlignment = Alignment.TopCenter,
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .widthIn(max = 720.dp),
                    ) {
                        val activeError = listOfNotNull(
                            (profileState as? UiState.Error)?.message,
                            (clientsState as? UiState.Error)?.message,
                            (quotesState as? UiState.Error)?.message,
                            (workOrdersState as? UiState.Error)?.message,
                            (catalogState as? UiState.Error)?.message,
                            (techVisitsState as? UiState.Error)?.message,
                        ).firstOrNull()

                        if (activeError != null) {
                            Box(modifier = Modifier.padding(16.dp)) {
                                ErrorStateCard(activeError)
                            }
                        }

                        val isLoadingInitial = profileState is UiState.Loading &&
                            clientsState is UiState.Loading &&
                            quotesState is UiState.Loading

                        when (val sub = subScreen) {
                            SubScreen.ClientsList -> ClientsScreen(
                                clients = clients,
                                deletePassword = appSettings.deletePassword,
                                serviceCountsByClientId = serviceCountsByClientId,
                                onAddClient = {
                                    if (viewModel.canAddClient()) {
                                        subScreen = SubScreen.ClientForm(
                                            existing = null,
                                            returnTo = SubScreen.ClientsList,
                                        )
                                    } else {
                                        viewModel.emitMessage("Limite de ${MainViewModel.FREE_PLAN_MAX_CLIENTS} clientes atingido no Plano Grátis.")
                                        showProDialog = true
                                    }
                                },
                                onOpenClientDetail = { client ->
                                    subScreen = SubScreen.ClientDetail(
                                        clientId = client.id,
                                        returnTo = SubScreen.ClientsList,
                                    )
                                },
                                onEditClient = {
                                    subScreen = SubScreen.ClientForm(
                                        existing = it,
                                        returnTo = SubScreen.ClientsList,
                                    )
                                },
                                onDeleteClient = { viewModel.deleteClient(it.id) },
                            )

                            SubScreen.Schedule -> ScheduleScreen(
                                scheduleConfig = scheduleConfig,
                                appointments = appointments,
                                clients = clients,
                                isBusy = isBusy,
                                deletePassword = appSettings.deletePassword,
                                onSaveConfig = { cfg, done -> viewModel.saveScheduleConfig(cfg, done) },
                                onSaveAppointment = { appt, done -> viewModel.saveAppointment(appt, done) },
                                onDeleteAppointment = { viewModel.deleteAppointment(it) },
                                onOpenWorkOrder = { osId ->
                                    val foundOs = workOrders.firstOrNull { it.id == osId }
                                    if (foundOs != null) {
                                        openWorkOrderWithOptionalChecklist(foundOs, returnTo = SubScreen.Schedule)
                                    } else {
                                        subScreen = SubScreen.WorkOrderDetail(
                                            osId = osId,
                                            returnTo = SubScreen.Schedule,
                                        )
                                    }
                                },
                                onNeedClient = {
                                    if (viewModel.canAddClient()) {
                                        subScreen = SubScreen.ClientForm(
                                            existing = null,
                                            returnTo = SubScreen.Schedule,
                                        )
                                    } else {
                                        viewModel.emitMessage("Limite de ${MainViewModel.FREE_PLAN_MAX_CLIENTS} clientes atingido no Plano Grátis.")
                                        showProDialog = true
                                    }
                                },
                            )

                            SubScreen.Finance -> FinanceScreen(
                                profile = profile,
                                finance = finance,
                                isPro = profile.isPro,
                                deletePassword = appSettings.deletePassword,
                                hideMonetaryValues = appSettings.hideMonetaryValues,
                                onToggleHideMonetaryValues = { appPreferences.toggleHideMonetaryValues() },
                                onChangeMonth = viewModel::selectMonth,
                                onSaveExpense = { exp -> viewModel.saveExpense(exp) },
                                onDeleteExpense = { exp -> viewModel.deleteExpense(exp.id) },
                                onOpenOrder = { os ->
                                    openWorkOrderWithOptionalChecklist(
                                        os = os,
                                        returnTo = SubScreen.Finance,
                                    )
                                },
                                onOpenProUpgrade = { showProDialog = true },
                            )

                            SubScreen.Catalog -> CatalogScreen(
                                items = catalogItems,
                                isBusy = isBusy,
                                deletePassword = appSettings.deletePassword,
                                onSave = { item, done ->
                                    if (item.id.isBlank() && !viewModel.canAddCatalogItem()) {
                                        viewModel.emitMessage("Limite de ${MainViewModel.FREE_PLAN_MAX_CATALOG} materiais atingido no Plano Grátis.")
                                        showProDialog = true
                                    } else {
                                        viewModel.saveCatalogItem(item, done)
                                    }
                                },
                                onDelete = { viewModel.deleteCatalogItem(it.id) },
                            )

                            SubScreen.TechVisits -> TechVisitsScreen(
                                profile = profile,
                                visits = techVisits,
                                clients = clients,
                                isBusy = isBusy,
                                deletePassword = appSettings.deletePassword,
                                onSaveVisit = { visit, done ->
                                    if (visit.id.isBlank() && !viewModel.canAddTechVisitThisMonth()) {
                                        viewModel.emitMessage("Limite de ${MainViewModel.FREE_PLAN_MAX_MONTHLY_VISITS} visitas/mês atingido no Plano Grátis.")
                                        showProDialog = true
                                    } else {
                                        viewModel.saveTechVisit(visit, done)
                                    }
                                },
                                onDeleteVisit = { viewModel.deleteTechVisit(it.id) },
                                onConvertToQuote = { visit ->
                                    if (viewModel.canCreateNewQuote()) {
                                        subScreen = SubScreen.QuoteForm(
                                            existing = null,
                                            prefillClientId = visit.clientId,
                                            prefillTravelFee = visit.visitFee,
                                            sourceVisit = visit,
                                            returnTo = SubScreen.TechVisits,
                                        )
                                    } else {
                                        showProDialog = true
                                    }
                                },
                                onNeedClient = {
                                    if (viewModel.canAddClient()) {
                                        subScreen = SubScreen.ClientForm(
                                            existing = null,
                                            returnTo = SubScreen.TechVisits,
                                        )
                                    } else {
                                        viewModel.emitMessage("Limite de ${MainViewModel.FREE_PLAN_MAX_CLIENTS} clientes atingido no Plano Grátis.")
                                        showProDialog = true
                                    }
                                },
                            )

                            SubScreen.Warranties -> WarrantiesScreen(
                                profile = profile,
                                workOrders = workOrders,
                                quotes = quotes,
                                defaultWarranty = appSettings.defaultWarranty,
                                onMessage = viewModel::emitMessage,
                            )

                            SubScreen.WarrantyClaims -> WarrantyClaimsScreen(
                                profile = profile,
                                publicQuotes = publicQuotes,
                                quotes = quotes,
                                workOrders = workOrders,
                                isBusy = isBusy,
                                onLoadPhotos = viewModel::loadWarrantyPhotos,
                                onUpdateClaimStatus = { token, status ->
                                    viewModel.updateWarrantyClaimStatus(token, status)
                                },
                                onReopenWorkOrder = { os, publicToken ->
                                    viewModel.reopenWorkOrderForWarranty(os, publicToken) {
                                        openWorkOrderWithOptionalChecklist(
                                            os = os.copy(status = WorkOrderStatus.IN_PROGRESS.name),
                                            returnTo = SubScreen.WarrantyClaims,
                                        )
                                    }
                                },
                                onOpenWorkOrder = { os ->
                                    openWorkOrderWithOptionalChecklist(
                                        os = os,
                                        returnTo = SubScreen.WarrantyClaims,
                                    )
                                },
                            )

                            SubScreen.Profile -> ProfileScreen(
                                profile = profile,
                                userEmail = userEmail,
                                isBusy = isBusy,
                                onSaveProfile = { bName, oName, trade, doc, phone, address, pixKey, pixKeyType, plan, logo ->
                                    viewModel.updateProfile(bName, oName, trade, doc, phone, address, pixKey, pixKeyType, plan, logo)
                                },
                                onOpenProUpgrade = { showProDialog = true },
                                onSwitchToFree = { viewModel.switchToFreePlan(userEmail.orEmpty()) },
                                onSignOut = {
                                    performSignOut(credentialManager, scope)
                                },
                                onMessage = viewModel::emitMessage,
                            )

                            SubScreen.Settings -> SettingsScreen(
                                settings = appSettings,
                                userEmail = userEmail,
                                onOpenProfile = { subScreen = SubScreen.Profile },
                                onThemeModeChange = { newMode ->
                                    appPreferences.save(appSettings.copy(themeMode = newMode))
                                },
                                onSave = { updated ->
                                    appPreferences.save(updated)
                                    viewModel.emitMessage("Configurações salvas!")
                                },
                            )

                            SubScreen.Notifications -> NotificationsScreen(
                                notifications = notifications,
                                readNotificationIds = appSettings.readNotificationIds,
                                isPro = profile.isPro,
                                onOpenProUpgrade = { showProDialog = true },
                                onMarkRead = { id -> appPreferences.markNotificationRead(id) },
                                onMarkAllRead = { ids -> appPreferences.markAllNotificationsRead(ids) },
                                onNavigate = { target ->
                                    when (target) {
                                        is NotificationTarget.OpenWorkOrder -> {
                                            val foundOs = workOrders.firstOrNull { it.id == target.osId }
                                            if (foundOs != null) {
                                                openWorkOrderWithOptionalChecklist(
                                                    os = foundOs,
                                                    targetTab = AppTab.WORK_ORDERS,
                                                    returnTo = SubScreen.Notifications,
                                                )
                                            } else {
                                                currentTab = AppTab.WORK_ORDERS
                                                subScreen = SubScreen.None
                                            }
                                        }
                                        is NotificationTarget.OpenQuote -> {
                                            subScreen = SubScreen.PublicQuotePreview(
                                                quoteId = target.quoteId,
                                                returnTo = SubScreen.Notifications,
                                            )
                                        }
                                        NotificationTarget.OpenSchedule -> {
                                            subScreen = SubScreen.Schedule
                                        }
                                        NotificationTarget.OpenTechVisits -> {
                                            subScreen = SubScreen.TechVisits
                                        }
                                        NotificationTarget.OpenWarranties -> {
                                            subScreen = SubScreen.Warranties
                                        }
                                        NotificationTarget.OpenFinance -> {
                                            subScreen = SubScreen.Finance
                                        }
                                    }
                                },
                                onBack = { subScreen = SubScreen.None },
                            )

                            is SubScreen.ClientDetail -> {
                                val client = clients.firstOrNull { it.id == sub.clientId }
                                if (client == null) {
                                    LoadingStateBox()
                                } else {
                                    ClientDetailScreen(
                                        client = client,
                                        workOrders = workOrders,
                                        quotes = quotes,
                                        techVisits = techVisits,
                                        onEditClient = {
                                            subScreen = SubScreen.ClientForm(
                                                existing = client,
                                                returnTo = sub,
                                            )
                                        },
                                        onOpenWorkOrder = { os ->
                                            openWorkOrderWithOptionalChecklist(
                                                os = os,
                                                returnTo = sub,
                                            )
                                        },
                                        onOpenQuote = { quote ->
                                            subScreen = SubScreen.PublicQuotePreview(
                                                quoteId = quote.id,
                                                returnTo = sub,
                                            )
                                        },
                                        onBack = { subScreen = sub.returnTo },
                                    )
                                }
                            }

                            is SubScreen.ClientForm -> {
                                ClientFormScreen(
                                    existingClient = sub.existing,
                                    isBusy = isBusy,
                                    deletePassword = appSettings.deletePassword,
                                    onLookupCep = viewModel::lookupCep,
                                    onSave = { client ->
                                        viewModel.saveClient(client) { subScreen = sub.returnTo }
                                    },
                                    onBack = { subScreen = sub.returnTo },
                                )
                            }

                            is SubScreen.QuoteForm -> {
                                QuoteFormScreen(
                                    profile = profile,
                                    clients = clients,
                                    catalogItems = catalogItems,
                                    existingQuote = sub.existing,
                                    isBusy = isBusy,
                                    defaultExecutionTerm = appSettings.defaultExecutionTerm,
                                    defaultWarranty = appSettings.defaultWarranty,
                                    publicQuoteBaseUrl = appSettings.publicQuoteBaseUrl,
                                    whatsappShowMaterialPrices = appSettings.whatsappShowMaterialPrices,
                                    whatsappShowTravelFee = appSettings.whatsappShowTravelFee,
                                    whatsappShowLaborValue = appSettings.whatsappShowLaborValue,
                                    prefillClientId = sub.prefillClientId,
                                    prefillTravelFee = sub.prefillTravelFee,
                                    onSaveCatalogItem = { mat, done ->
                                        viewModel.saveCatalogItem(mat, done)
                                    },
                                    onEnsurePublicLink = { q, showPrices, showTravel, showLabor, cb ->
                                        viewModel.ensurePublicQuoteLink(q, showPrices, showTravel, showLabor, cb)
                                    },
                                    onSave = { quote, done ->
                                        viewModel.saveQuote(
                                            quote = quote,
                                            showMaterialPrices = appSettings.whatsappShowMaterialPrices,
                                            showTravelFee = appSettings.whatsappShowTravelFee,
                                            showLaborValue = appSettings.whatsappShowLaborValue,
                                            onSaved = { savedQuoteId ->
                                                sub.sourceVisit?.let { visit ->
                                                    viewModel.saveTechVisit(
                                                        visit.copy(status = TechVisitStatus.CONVERTED.name)
                                                    ) {}
                                                }
                                                done(savedQuoteId)
                                            },
                                        )
                                    },
                                    onNeedClient = {
                                        subScreen = SubScreen.ClientForm(
                                            existing = null,
                                            returnTo = sub,
                                        )
                                    },
                                    onMessage = viewModel::emitMessage,
                                    onBack = { subScreen = sub.returnTo },
                                    deletePassword = appSettings.deletePassword,
                                )
                            }

                            is SubScreen.PublicQuotePreview -> {
                                val quote = quotes.firstOrNull { it.id == sub.quoteId }
                                if (quote == null) {
                                    LoadingStateBox()
                                } else {
                                    PublicQuotePreviewScreen(
                                        profile = profile,
                                        quote = quote,
                                        scheduleConfig = scheduleConfig,
                                        bookedSlotLabels = bookedSlotLabelsSet,
                                        publicQuoteBaseUrl = appSettings.publicQuoteBaseUrl,
                                        whatsappShowMaterialPrices = appSettings.whatsappShowMaterialPrices,
                                        whatsappShowTravelFee = appSettings.whatsappShowTravelFee,
                                        whatsappShowLaborValue = appSettings.whatsappShowLaborValue,
                                        isBusy = isBusy,
                                        onEnsurePublicLink = { q, showPrices, showTravel, showLabor, cb ->
                                            viewModel.ensurePublicQuoteLink(q, showPrices, showTravel, showLabor, cb)
                                        },
                                        onMessage = viewModel::emitMessage,
                                        onBack = { subScreen = sub.returnTo },
                                    )
                                }
                            }

                            is SubScreen.WorkOrderDetail -> {
                                val os = workOrders.firstOrNull { it.id == sub.osId }
                                if (os == null) {
                                    LoadingStateBox()
                                } else {
                                    WorkOrderDetailScreen(
                                        profile = profile,
                                        os = os,
                                        isBusy = isBusy,
                                        onSave = { st, sched, done, before, after, sig, sigReason, notes, mode, ok ->
                                            viewModel.updateWorkOrder(os, st, sched, done, before, after, sig, sigReason, notes, mode) {
                                                if (st == WorkOrderStatus.COMPLETED || st == WorkOrderStatus.CANCELLED) {
                                                    appPreferences.setLastOpenOsId(null)
                                                }
                                                ok()
                                            }
                                        },
                                        onAutoSave = { st, sched, before, after, sig, sigReason, notes, mode ->
                                            viewModel.autoSaveWorkOrder(os, st, sched, before, after, sig, sigReason, notes, mode)
                                        },
                                        onRegisterPayment = { amount -> viewModel.registerPayment(os, amount) },
                                        onConfirmAdvancePayment = { viewModel.confirmAdvancePayment(os) },
                                        onRejectAdvanceReceipt = { notifyWhatsApp ->
                                            viewModel.rejectAdvanceReceipt(os) { token ->
                                                if (notifyWhatsApp) {
                                                    val linkedQuote = quotes.firstOrNull {
                                                        (!os.quoteId.isNullOrBlank() && it.id == os.quoteId) || it.linkedOsId == os.id
                                                    }
                                                    val cleanBase = appSettings.publicQuoteBaseUrl.trim().trimEnd('/')
                                                    val sep = if (cleanBase.contains("?")) "&" else "?"
                                                    val resolvedToken = token?.takeIf { it.isNotBlank() } ?: linkedQuote?.publicToken
                                                    val url = resolvedToken?.takeIf { it.isNotBlank() }?.let { "$cleanBase${sep}token=$it" }
                                                    val msg = WhatsAppHelper.buildAdvanceReceiptRejectedMessage(
                                                        profile = profile,
                                                        os = os,
                                                        publicApprovalUrl = url,
                                                        accessCode = linkedQuote?.accessCode,
                                                    )
                                                    AppLockGuard.allowExternalLaunch()
                                                    WhatsAppHelper.sendMessage(context, os.clientPhone, msg)
                                                }
                                            }
                                        },
                                        onNotifyAdvanceRejectedWhatsApp = {
                                            val linkedQuote = quotes.firstOrNull {
                                                (!os.quoteId.isNullOrBlank() && it.id == os.quoteId) || it.linkedOsId == os.id
                                            }
                                            val cleanBase = appSettings.publicQuoteBaseUrl.trim().trimEnd('/')
                                            val sep = if (cleanBase.contains("?")) "&" else "?"
                                            val url = linkedQuote?.publicToken?.takeIf { it.isNotBlank() }?.let { "$cleanBase${sep}token=$it" }
                                            val msg = WhatsAppHelper.buildAdvanceReceiptRejectedMessage(
                                                profile = profile,
                                                os = os,
                                                publicApprovalUrl = url,
                                                accessCode = linkedQuote?.accessCode,
                                            )
                                            AppLockGuard.allowExternalLaunch()
                                            WhatsAppHelper.sendMessage(context, os.clientPhone, msg)
                                        },
                                        onConfirmFinalPayment = { viewModel.confirmFinalPayment(os) },
                                        onRejectFinalReceipt = { notifyWhatsApp ->
                                            viewModel.rejectFinalReceipt(os) { token ->
                                                if (notifyWhatsApp) {
                                                    val linkedQuote = quotes.firstOrNull {
                                                        (!os.quoteId.isNullOrBlank() && it.id == os.quoteId) || it.linkedOsId == os.id
                                                    }
                                                    val cleanBase = appSettings.publicQuoteBaseUrl.trim().trimEnd('/')
                                                    val sep = if (cleanBase.contains("?")) "&" else "?"
                                                    val resolvedToken = token?.takeIf { it.isNotBlank() } ?: linkedQuote?.publicToken
                                                    val url = resolvedToken?.takeIf { it.isNotBlank() }?.let { "$cleanBase${sep}token=$it" }
                                                    val msg = WhatsAppHelper.buildFinalReceiptRejectedMessage(
                                                        profile = profile,
                                                        os = os,
                                                        publicApprovalUrl = url,
                                                        accessCode = linkedQuote?.accessCode,
                                                    )
                                                    AppLockGuard.allowExternalLaunch()
                                                    WhatsAppHelper.sendMessage(context, os.clientPhone, msg)
                                                }
                                            }
                                        },
                                        onNotifyFinalRejectedWhatsApp = {
                                            val linkedQuote = quotes.firstOrNull {
                                                (!os.quoteId.isNullOrBlank() && it.id == os.quoteId) || it.linkedOsId == os.id
                                            }
                                            val cleanBase = appSettings.publicQuoteBaseUrl.trim().trimEnd('/')
                                            val sep = if (cleanBase.contains("?")) "&" else "?"
                                            val url = linkedQuote?.publicToken?.takeIf { it.isNotBlank() }?.let { "$cleanBase${sep}token=$it" }
                                            val msg = WhatsAppHelper.buildFinalReceiptRejectedMessage(
                                                profile = profile,
                                                os = os,
                                                publicApprovalUrl = url,
                                                accessCode = linkedQuote?.accessCode,
                                            )
                                            AppLockGuard.allowExternalLaunch()
                                            WhatsAppHelper.sendMessage(context, os.clientPhone, msg)
                                        },
                                        onUpdateReceipt = { path, name, mime ->
                                            viewModel.updateWorkOrderReceipt(os.id, path, name, mime)
                                        },
                                        onUpdateMaintenanceDate = { nextDate ->
                                            if (profile.isPro) {
                                                viewModel.updateWorkOrderMaintenanceDate(os.id, nextDate)
                                            } else {
                                                showProDialog = true
                                            }
                                        },
                                        onRequestClientReschedule = { triggerTechnicianReschedule(os) },
                                        onOpenProUpgrade = { showProDialog = true },
                                        onMessage = viewModel::emitMessage,
                                        onBack = {
                                            appPreferences.setLastOpenOsId(null)
                                            subScreen = sub.returnTo
                                        },
                                        completionMessage = appSettings.completionMessage,
                                        deletePassword = appSettings.deletePassword,
                                    )
                                }
                            }

                            SubScreen.None -> {
                                if (isLoadingInitial) {
                                    LoadingStateBox()
                                } else {
                                    when (currentTab) {
                                        AppTab.HOME -> HomeScreen(
                                            profile = profile,
                                            finance = finance,
                                            quotes = quotes,
                                            workOrders = workOrders,
                                            clientsCount = clients.size,
                                            activeWarrantyClaimsCount = activeWarrantyClaimsCount,
                                            overdueWorkOrders = overdueWorkOrders,
                                            hideMonetaryValues = appSettings.hideMonetaryValues,
                                            onToggleHideMonetaryValues = { appPreferences.toggleHideMonetaryValues() },
                                            onNewClient = {
                                                if (viewModel.canAddClient()) {
                                                    subScreen = SubScreen.ClientForm(
                                                        existing = null,
                                                        returnTo = SubScreen.None,
                                                    )
                                                } else {
                                                    viewModel.emitMessage("Limite de ${MainViewModel.FREE_PLAN_MAX_CLIENTS} clientes atingido no Plano Grátis.")
                                                    showProDialog = true
                                                }
                                            },
                                            onNewQuote = { tryOpenNewQuote() },
                                            onOpenWorkOrders = { currentTab = AppTab.WORK_ORDERS },
                                            onOpenWarrantyClaims = {
                                                subScreen = SubScreen.WarrantyClaims
                                            },
                                            onOpenFinance = {
                                                currentTab = AppTab.MORE
                                                subScreen = SubScreen.Finance
                                            },
                                            onOpenPendingQuote = {
                                                subScreen = SubScreen.PublicQuotePreview(it.id, returnTo = SubScreen.None)
                                            },
                                            onOpenWorkOrderDetail = { os ->
                                                openWorkOrderWithOptionalChecklist(
                                                    os = os,
                                                    targetTab = AppTab.WORK_ORDERS,
                                                    returnTo = SubScreen.None,
                                                )
                                            },
                                            onOpenProUpgrade = { showProDialog = true },
                                        )

                                        AppTab.QUOTES -> QuotesScreen(
                                            profile = profile,
                                            quotes = quotes,
                                            workOrders = workOrders,
                                            usedThisMonth = usedQuotesThisMonth,
                                            publicQuoteBaseUrl = appSettings.publicQuoteBaseUrl,
                                            deletePassword = appSettings.deletePassword,
                                            whatsappShowMaterialPrices = appSettings.whatsappShowMaterialPrices,
                                            whatsappShowTravelFee = appSettings.whatsappShowTravelFee,
                                            whatsappShowLaborValue = appSettings.whatsappShowLaborValue,
                                            onCreateQuote = { tryOpenNewQuote() },
                                            onEditQuote = {
                                                subScreen = SubScreen.QuoteForm(
                                                    existing = it,
                                                    returnTo = SubScreen.None,
                                                )
                                            },
                                            onDuplicateQuote = { original ->
                                                if (!profile.isPro) {
                                                    showProDialog = true
                                                } else {
                                                    val copy = original.copy(
                                                        id = "",
                                                        quoteNumber = 0L,
                                                        status = com.example.data.QuoteStatus.PENDING.name,
                                                        yearMonth = BrazilUtils.currentYearMonth(),
                                                        linkedOsId = null,
                                                        linkedOsNumber = null,
                                                        publicToken = null,
                                                        accessCode = null,
                                                        scheduledDate = null,
                                                        scheduledTime = null,
                                                        createdAt = null,
                                                        updatedAt = null,
                                                    )
                                                    subScreen = SubScreen.QuoteForm(
                                                        existing = copy,
                                                        returnTo = SubScreen.None,
                                                    )
                                                }
                                            },
                                            onDeleteQuote = { viewModel.deleteQuote(it) },
                                            onEnsurePublicLink = { q, showPrices, showTravel, showLabor, cb ->
                                                viewModel.ensurePublicQuoteLink(q, showPrices, showTravel, showLabor, cb)
                                            },
                                            onPreviewPublicQuote = {
                                                subScreen = SubScreen.PublicQuotePreview(it.id, returnTo = SubScreen.None)
                                            },
                                            onOpenWorkOrder = { openOs ->
                                                openWorkOrderWithOptionalChecklist(
                                                    os = openOs,
                                                    targetTab = AppTab.WORK_ORDERS,
                                                    returnTo = SubScreen.None,
                                                )
                                            },
                                            onRegisterPayment = { os, amount -> viewModel.registerPayment(os, amount) },
                                            onOpenProUpgrade = { showProDialog = true },
                                            onMessage = viewModel::emitMessage,
                                        )

                                        AppTab.WORK_ORDERS -> WorkOrdersScreen(
                                            workOrders = workOrders,
                                            deletePassword = appSettings.deletePassword,
                                            onOpenDetail = { os ->
                                                openWorkOrderWithOptionalChecklist(
                                                    os = os,
                                                    returnTo = SubScreen.None,
                                                )
                                            },
                                            onDeleteWorkOrder = { os ->
                                                viewModel.deleteWorkOrder(os.id) {}
                                            },
                                        )

                                        AppTab.MORE -> MoreScreen(
                                            profile = profile,
                                            clientsCount = clients.size,
                                            appointmentsCount = activeAppointmentsCount,
                                            catalogCount = catalogItems.size,
                                            visitsCount = techVisits.size,
                                            warrantiesCount = warrantiesCount,
                                            onNavigate = { dest -> openFromMore(dest) },
                                            onOpenProUpgrade = { showProDialog = true },
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showProDialog) {
        ProUpgradeDialog(
            userEmail = userEmail,
            trialUsed = profile.trialUsed,
            onDismiss = { showProDialog = false },
            onStartTrial = { viewModel.activateProTrial(userEmail.orEmpty()) },
            onActivatePro = { viewModel.activateProPlan(userEmail.orEmpty()) },
        )
    }

    pendingChecklist?.let { req ->
        val isChecklistOverdue = BrazilUtils.isWorkOrderScheduledOverdue(
            req.os.scheduledDate,
            req.os.scheduledTime,
            nowMillis,
        )
        MaterialChecklistDialog(
            os = req.os,
            materials = req.materials,
            onOpenWorkOrder = {
                pendingChecklist = null
                appPreferences.setLastOpenOsId(req.os.id)
                if (req.targetTab != null) currentTab = req.targetTab
                subScreen = SubScreen.WorkOrderDetail(osId = req.os.id, returnTo = req.returnTo)
            },
            onRequestReschedule = if (isChecklistOverdue) ({ triggerTechnicianReschedule(req.os) }) else null,
            onDismiss = { pendingChecklist = null },
        )
    }
}
