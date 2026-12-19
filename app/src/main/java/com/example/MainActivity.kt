package com.example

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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
import com.example.data.TechVisitStatus
import com.example.data.ThemeMode
import com.example.data.UiState
import com.example.data.UserProfile
import com.example.data.WorkOrderStatus
import com.example.ui.MainViewModel
import com.example.ui.auth.AuthScreen
import com.example.ui.auth.performSignOut
import com.example.ui.components.ErrorStateCard
import com.example.ui.components.LoadingStateBox
import com.example.ui.components.ProUpgradeDialog
import com.example.ui.screens.ApproveQuoteFullScreen
import com.example.ui.screens.CatalogScreen
import com.example.ui.screens.ClientFormScreen
import com.example.ui.screens.ClientsScreen
import com.example.ui.screens.FinanceScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.MoreDestination
import com.example.ui.screens.MoreScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.PublicQuotePreviewScreen
import com.example.ui.screens.QuoteFormScreen
import com.example.ui.screens.QuotesScreen
import com.example.ui.screens.ScheduleScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.TechVisitsScreen
import com.example.ui.screens.WarrantiesScreen
import com.example.ui.screens.WorkOrderDetailScreen
import com.example.ui.screens.WorkOrdersScreen
import com.example.ui.theme.AutonomoProTheme
import com.example.util.BrazilUtils
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val appPreferences = AppPreferences(applicationContext)
        val initialToken = intent?.data?.getQueryParameter("token")
        setContent {
            val settings by appPreferences.settings.collectAsStateWithLifecycle()
            val darkTheme = when (settings.themeMode) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }
            AutonomoProTheme(darkTheme = darkTheme) {
                Surface(modifier = Modifier.fillMaxSize()) {
                    AppNavigation(
                        appPreferences = appPreferences,
                        appSettings = settings,
                        initialDeepLinkToken = initialToken,
                    )
                }
            }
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
    HOME("Início", "Autônomo Pro", Icons.Rounded.Home, Icons.Outlined.Home, "nav_home"),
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
    data object Profile : SubScreen
    data object Settings : SubScreen
    data class ClientForm(
        val existing: Client?,
        val returnTo: SubScreen = ClientsList,
    ) : SubScreen
    data class QuoteForm(
        val existing: Quote?,
        val prefillClientId: String? = null,
        val prefillTravelFee: Double? = null,
        val returnTo: SubScreen = None,
    ) : SubScreen
    data class ApproveQuote(
        val quote: Quote,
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

@Composable
fun AppNavigation(
    appPreferences: AppPreferences,
    appSettings: AppSettings,
    initialDeepLinkToken: String? = null,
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
    if (user == null) {
        AuthScreen(onAuthSuccess = { currentUser = Firebase.auth.currentUser })
    } else {
        key(user.uid) {
            AutonomoProApp(
                currentUserId = user.uid,
                userEmail = user.email,
                initialDisplayName = user.displayName,
                appPreferences = appPreferences,
                appSettings = appSettings,
                initialDeepLinkToken = initialDeepLinkToken,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AutonomoProApp(
    currentUserId: String,
    userEmail: String?,
    initialDisplayName: String?,
    appPreferences: AppPreferences,
    appSettings: AppSettings,
    initialDeepLinkToken: String? = null,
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
                MainViewModel(AppRepository(db), currentUserId, initialDisplayName)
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
        SubScreen.Profile -> "Perfil e Plano"
        SubScreen.Settings -> "Configurações"
        else -> null
    }

    if (moreHubTitle != null) {
        BackHandler { subScreen = SubScreen.None }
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
                                        onClick = { subScreen = SubScreen.None },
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
                                onAddClient = {
                                    subScreen = SubScreen.ClientForm(
                                        existing = null,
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
                                onSaveConfig = { cfg, done -> viewModel.saveScheduleConfig(cfg, done) },
                                onSaveAppointment = { appt, done -> viewModel.saveAppointment(appt, done) },
                                onDeleteAppointment = { viewModel.deleteAppointment(it) },
                                onOpenWorkOrder = { osId ->
                                    subScreen = SubScreen.WorkOrderDetail(
                                        osId = osId,
                                        returnTo = SubScreen.Schedule,
                                    )
                                },
                                onNeedClient = {
                                    subScreen = SubScreen.ClientForm(
                                        existing = null,
                                        returnTo = SubScreen.Schedule,
                                    )
                                },
                            )

                            SubScreen.Finance -> FinanceScreen(
                                finance = finance,
                                onChangeMonth = viewModel::selectMonth,
                                onTogglePayment = { viewModel.togglePaymentStatus(it) },
                                onOpenOrder = { os ->
                                    subScreen = SubScreen.WorkOrderDetail(
                                        osId = os.id,
                                        returnTo = SubScreen.Finance,
                                    )
                                },
                            )

                            SubScreen.Catalog -> CatalogScreen(
                                items = catalogItems,
                                isBusy = isBusy,
                                onSave = { item, done -> viewModel.saveCatalogItem(item, done) },
                                onDelete = { viewModel.deleteCatalogItem(it.id) },
                            )

                            SubScreen.TechVisits -> TechVisitsScreen(
                                profile = profile,
                                visits = techVisits,
                                clients = clients,
                                isBusy = isBusy,
                                onSaveVisit = { visit, done -> viewModel.saveTechVisit(visit, done) },
                                onDeleteVisit = { viewModel.deleteTechVisit(it.id) },
                                onConvertToQuote = { visit ->
                                    if (viewModel.canCreateNewQuote()) {
                                        viewModel.saveTechVisit(
                                            visit.copy(status = TechVisitStatus.CONVERTED.name)
                                        ) {}
                                        subScreen = SubScreen.QuoteForm(
                                            existing = null,
                                            prefillClientId = visit.clientId,
                                            prefillTravelFee = visit.visitFee,
                                            returnTo = SubScreen.TechVisits,
                                        )
                                    } else {
                                        showProDialog = true
                                    }
                                },
                                onNeedClient = {
                                    subScreen = SubScreen.ClientForm(
                                        existing = null,
                                        returnTo = SubScreen.TechVisits,
                                    )
                                },
                            )

                            SubScreen.Warranties -> WarrantiesScreen(
                                profile = profile,
                                workOrders = workOrders,
                                quotes = quotes,
                                defaultWarranty = appSettings.defaultWarranty,
                                onMessage = viewModel::emitMessage,
                            )

                            SubScreen.Profile -> ProfileScreen(
                                profile = profile,
                                userEmail = userEmail,
                                isBusy = isBusy,
                                onSaveProfile = { bName, oName, trade, doc, phone, plan, logo ->
                                    viewModel.updateProfile(bName, oName, trade, doc, phone, plan, logo)
                                },
                                onOpenProUpgrade = { showProDialog = true },
                                onSwitchToFree = { viewModel.switchToFreePlan() },
                                onSignOut = {
                                    performSignOut(credentialManager, scope)
                                },
                                onMessage = viewModel::emitMessage,
                            )

                            SubScreen.Settings -> SettingsScreen(
                                settings = appSettings,
                                userEmail = userEmail,
                                onSave = { updated ->
                                    appPreferences.save(updated)
                                    viewModel.emitMessage("Configurações salvas!")
                                },
                            )

                            is SubScreen.ClientForm -> {
                                ClientFormScreen(
                                    existingClient = sub.existing,
                                    isBusy = isBusy,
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
                                    prefillClientId = sub.prefillClientId,
                                    prefillTravelFee = sub.prefillTravelFee,
                                    onSaveCatalogItem = { mat, done ->
                                        viewModel.saveCatalogItem(mat, done)
                                    },
                                    onSave = { quote, done -> viewModel.saveQuote(quote, done) },
                                    onNeedClient = {
                                        subScreen = SubScreen.ClientForm(
                                            existing = null,
                                            returnTo = sub,
                                        )
                                    },
                                    onMessage = viewModel::emitMessage,
                                    onBack = { subScreen = sub.returnTo },
                                )
                            }

                            is SubScreen.ApproveQuote -> {
                                ApproveQuoteFullScreen(
                                    quote = sub.quote,
                                    nextOsNumber = profile.nextOsNumber,
                                    scheduleConfig = scheduleConfig,
                                    bookedSlotLabels = bookedSlotLabelsSet,
                                    isBusy = isBusy,
                                    onConfirm = { date, time ->
                                        viewModel.approveQuote(sub.quote, date, time) { osId ->
                                            currentTab = AppTab.WORK_ORDERS
                                            subScreen = SubScreen.WorkOrderDetail(osId)
                                        }
                                    },
                                    onBack = { subScreen = sub.returnTo },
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
                                        isBusy = isBusy,
                                        onEnsurePublicLink = { q, cb -> viewModel.ensurePublicQuoteLink(q, cb) },
                                        onApproveWithSchedule = { date, time, pin ->
                                            viewModel.respondToPublicQuote(
                                                quote = quote,
                                                approved = true,
                                                accessCodeAttempt = pin,
                                                scheduledDate = date,
                                                scheduledTime = time,
                                            )
                                        },
                                        onReject = { pin ->
                                            viewModel.respondToPublicQuote(
                                                quote = quote,
                                                approved = false,
                                                accessCodeAttempt = pin,
                                            )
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
                                        onSave = { st, sched, done, before, after, sig, sigReason, notes, ok ->
                                            viewModel.updateWorkOrder(os, st, sched, done, before, after, sig, sigReason, notes, ok)
                                        },
                                        onTogglePayment = { viewModel.togglePaymentStatus(os) },
                                        onDelete = {
                                            viewModel.deleteWorkOrder(os.id) { subScreen = sub.returnTo }
                                        },
                                        onMessage = viewModel::emitMessage,
                                        onBack = { subScreen = sub.returnTo },
                                        completionMessage = appSettings.completionMessage,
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
                                            onNewClient = {
                                                subScreen = SubScreen.ClientForm(
                                                    existing = null,
                                                    returnTo = SubScreen.None,
                                                )
                                            },
                                            onNewQuote = { tryOpenNewQuote() },
                                            onOpenWorkOrders = { currentTab = AppTab.WORK_ORDERS },
                                            onOpenFinance = {
                                                currentTab = AppTab.MORE
                                                subScreen = SubScreen.Finance
                                            },
                                            onOpenQuoteApproval = {
                                                subScreen = SubScreen.ApproveQuote(it, returnTo = SubScreen.None)
                                            },
                                            onOpenWorkOrderDetail = { os ->
                                                currentTab = AppTab.WORK_ORDERS
                                                subScreen = SubScreen.WorkOrderDetail(os.id)
                                            },
                                            onOpenProUpgrade = { showProDialog = true },
                                        )

                                        AppTab.QUOTES -> QuotesScreen(
                                            profile = profile,
                                            quotes = quotes,
                                            usedThisMonth = usedQuotesThisMonth,
                                            publicQuoteBaseUrl = appSettings.publicQuoteBaseUrl,
                                            onCreateQuote = { tryOpenNewQuote() },
                                            onEditQuote = {
                                                subScreen = SubScreen.QuoteForm(
                                                    existing = it,
                                                    returnTo = SubScreen.None,
                                                )
                                            },
                                            onApproveQuote = {
                                                subScreen = SubScreen.ApproveQuote(it, returnTo = SubScreen.None)
                                            },
                                            onRejectQuote = { viewModel.rejectQuote(it) },
                                            onDeleteQuote = { viewModel.deleteQuote(it) },
                                            onEnsurePublicLink = { q, cb -> viewModel.ensurePublicQuoteLink(q, cb) },
                                            onPreviewPublicQuote = {
                                                subScreen = SubScreen.PublicQuotePreview(it.id, returnTo = SubScreen.None)
                                            },
                                            onOpenProUpgrade = { showProDialog = true },
                                            onMessage = viewModel::emitMessage,
                                        )

                                        AppTab.WORK_ORDERS -> WorkOrdersScreen(
                                            workOrders = workOrders,
                                            onOpenDetail = {
                                                subScreen = SubScreen.WorkOrderDetail(
                                                    osId = it.id,
                                                    returnTo = SubScreen.None,
                                                )
                                            },
                                            onTogglePayment = { viewModel.togglePaymentStatus(it) },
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
            onDismiss = { showProDialog = false },
            onActivatePro = { viewModel.activateProPlan() },
        )
    }
}
