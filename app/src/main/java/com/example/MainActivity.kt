package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.Assignment
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.rounded.Assignment
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.RequestQuote
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.material3.TextButton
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
import com.example.ui.auth.reauthenticateWithGoogle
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
import com.example.ui.screens.DeleteAccountDialog
import com.example.ui.screens.FinanceScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.MoreDestination
import com.example.ui.screens.MoreScreen
import com.example.ui.screens.NotificationsScreen
import com.example.ui.screens.OnboardingScreen
import com.example.ui.screens.PrivacyPolicyScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.PublicQuotePreviewScreen
import com.example.ui.screens.QuoteFormScreen
import com.example.ui.screens.QuoteRequestsScreen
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
import com.example.ui.theme.EmeraldSecondary
import com.example.util.BrazilUtils
import com.example.util.DriveAuthOutcome
import com.example.util.DriveHttpException
import com.example.util.FileStorageHelper
import com.example.util.GoogleDriveBackupManager
import com.example.util.LocalAlertScheduler
import com.example.util.NotificationBuilder
import com.example.util.NotificationTarget
import com.example.util.PlayBillingManager
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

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
    data object QuoteRequests : SubScreen
    data object Profile : SubScreen
    data object Settings : SubScreen
    data object Notifications : SubScreen
    data class PrivacyPolicy(val returnTo: SubScreen = Settings) : SubScreen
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
        val prefillSector: String? = null,
        val prefillDescription: String? = null,
        val prefillRequestPhotos: List<String> = emptyList(),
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

private data class BannerRequest(
    val key: String,
    val title: String,
    val subtitle: String,
)

private enum class PendingDriveAction {
    BACKUP,
    RESTORE,
    AUTO_BACKUP,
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
    val publicQuoteRequests by viewModel.publicQuoteRequestsState.collectAsStateWithLifecycle()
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
    var showDeleteAccountDialog by remember { mutableStateOf(false) }
    var deepLinkHandled by remember { mutableStateOf(false) }

    val lifecycleOwner = LocalLifecycleOwner.current
    val playBillingManager = remember(currentUserId) {
        PlayBillingManager(
            context = context,
            onProEntitlementDetected = { _, _ ->
                viewModel.syncPlaySubscriptionActive(userEmail.orEmpty())
            },
            onSubscriptionInactiveDetected = {
                viewModel.syncPlaySubscriptionInactive(userEmail.orEmpty())
            },
            onUserMessage = { msg -> viewModel.emitMessage(msg) },
        )
    }
    val billingState by playBillingManager.state.collectAsStateWithLifecycle()

    DisposableEffect(playBillingManager, lifecycleOwner) {
        playBillingManager.startConnection()
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                playBillingManager.refreshPurchases(silent = true)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            playBillingManager.endConnection()
        }
    }

    LaunchedEffect(profileState, billingState.hasActivePlaySubscription) {
        if (profileState is UiState.Success && billingState.hasActivePlaySubscription) {
            viewModel.syncPlaySubscriptionActive(userEmail.orEmpty())
        }
    }

    var isDriveBusy by remember { mutableStateOf(false) }
    var isCleanupBusy by remember { mutableStateOf(false) }
    var driveStatusMessage by remember { mutableStateOf<String?>(null) }
    var pendingDriveAction by remember { mutableStateOf<PendingDriveAction?>(null) }
    var showRestorePromptDialog by remember { mutableStateOf(false) }
    var localMediaRefreshTick by remember { mutableStateOf(0) }
    var startupCleanupDone by remember(currentUserId) { mutableStateOf(false) }
    var startupDriveCheckDone by remember(currentUserId) { mutableStateOf(false) }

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

    val localMediaSizeBytes = remember(localMediaRefreshTick, workOrders.size, quotes.size) {
        GoogleDriveBackupManager.calculateLocalMediaSizeBytes(context)
    }
    val localMediaFilesCount = remember(localMediaRefreshTick, workOrders.size, quotes.size) {
        GoogleDriveBackupManager.countLocalMediaFiles(context)
    }
    val hasFirestoreMediaRefs = remember(workOrders, profile.logoPath) {
        !profile.logoPath.isNullOrBlank() || workOrders.any {
            it.beforePhotoPaths.isNotEmpty() ||
                it.afterPhotoPaths.isNotEmpty() ||
                !it.signaturePath.isNullOrBlank() ||
                !it.paymentReceiptPath.isNullOrBlank() ||
                !it.finalReceiptPath.isNullOrBlank()
        }
    }

    suspend fun executeDriveAction(
        action: PendingDriveAction,
        accessToken: String,
        allowRetryOn401: Boolean = true,
    ) {
        val isManual = action != PendingDriveAction.AUTO_BACKUP
        isDriveBusy = true
        try {
            when (action) {
                PendingDriveAction.BACKUP, PendingDriveAction.AUTO_BACKUP -> {
                    val result = GoogleDriveBackupManager.uploadBackup(
                        context = context,
                        accessToken = accessToken,
                        userEmail = userEmail.orEmpty(),
                    )
                    result.onSuccess { res ->
                        appPreferences.recordDriveBackupSuccess(
                            timestampMillis = res.timestampMillis,
                            sizeBytes = res.sizeBytes,
                            filesCount = res.filesCount,
                            email = userEmail.orEmpty(),
                        )
                        localMediaRefreshTick++
                        val sizeStr = GoogleDriveBackupManager.formatBytes(res.sizeBytes)
                        val msg = "Backup salvo no Google Drive (${res.filesCount} arq. • $sizeStr)."
                        driveStatusMessage = msg
                        if (isManual) viewModel.emitMessage(msg)
                    }.onFailure { err ->
                        if (err is DriveHttpException && err.statusCode == 401 && allowRetryOn401) {
                            GoogleDriveBackupManager.clearToken(context, accessToken)
                            val reauth = GoogleDriveBackupManager.authorize(context)
                            if (reauth is DriveAuthOutcome.Authorized) {
                                executeDriveAction(action, reauth.accessToken, allowRetryOn401 = false)
                                return
                            }
                        }
                        val msg = err.localizedMessage ?: "Falha ao enviar backup para o Google Drive."
                        if (isManual) {
                            driveStatusMessage = msg
                            viewModel.emitMessage(msg)
                        }
                    }
                }
                PendingDriveAction.RESTORE -> {
                    val result = GoogleDriveBackupManager.restoreBackup(
                        context = context,
                        accessToken = accessToken,
                    )
                    result.onSuccess { res ->
                        appPreferences.setDismissedRestorePrompt(true)
                        localMediaRefreshTick++
                        val msg = if (res.restoredFilesCount > 0) {
                            "Restauração concluída! ${res.restoredFilesCount} arquivo(s) recuperado(s) do Google Drive."
                        } else {
                            "Backup encontrado, mas não havia arquivos de mídia para restaurar."
                        }
                        driveStatusMessage = msg
                        viewModel.emitMessage(msg)
                    }.onFailure { err ->
                        if (err is DriveHttpException && err.statusCode == 401 && allowRetryOn401) {
                            GoogleDriveBackupManager.clearToken(context, accessToken)
                            val reauth = GoogleDriveBackupManager.authorize(context)
                            if (reauth is DriveAuthOutcome.Authorized) {
                                executeDriveAction(action, reauth.accessToken, allowRetryOn401 = false)
                                return
                            }
                        }
                        val msg = err.localizedMessage ?: "Falha ao restaurar backup do Google Drive."
                        driveStatusMessage = msg
                        viewModel.emitMessage(msg)
                    }
                }
            }
        } finally {
            isDriveBusy = false
            pendingDriveAction = null
        }
    }

    val driveAuthLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult(),
    ) { activityResult ->
        val action = pendingDriveAction ?: return@rememberLauncherForActivityResult
        when (val outcome = GoogleDriveBackupManager.authorizeResultFromIntent(context, activityResult.data)) {
            is DriveAuthOutcome.Authorized -> {
                scope.launch { executeDriveAction(action, outcome.accessToken) }
            }
            is DriveAuthOutcome.Error -> {
                pendingDriveAction = null
                if (action != PendingDriveAction.AUTO_BACKUP) {
                    driveStatusMessage = outcome.message
                    viewModel.emitMessage(outcome.message)
                }
            }
            is DriveAuthOutcome.NeedsResolution -> {
                pendingDriveAction = null
            }
        }
    }

    fun requestDriveAction(action: PendingDriveAction, allowInteractiveConsent: Boolean) {
        if (!profile.isPro) {
            if (allowInteractiveConsent) showProDialog = true
            return
        }
        if (isDriveBusy) return
        pendingDriveAction = action
        scope.launch {
            when (val outcome = GoogleDriveBackupManager.authorize(context)) {
                is DriveAuthOutcome.Authorized -> {
                    executeDriveAction(action, outcome.accessToken)
                }
                is DriveAuthOutcome.NeedsResolution -> {
                    if (allowInteractiveConsent) {
                        AppLockGuard.allowExternalLaunch()
                        driveAuthLauncher.launch(IntentSenderRequest.Builder(outcome.intentSender).build())
                    } else {
                        pendingDriveAction = null
                    }
                }
                is DriveAuthOutcome.Error -> {
                    pendingDriveAction = null
                    if (allowInteractiveConsent) {
                        driveStatusMessage = outcome.message
                        viewModel.emitMessage(outcome.message)
                    }
                }
            }
        }
    }

    // Automatic startup cloud cleanup sweep (Free & Pro)
    LaunchedEffect(workOrdersState, quotesState, publicQuotes.size, publicQuoteRequests.size) {
        if (!startupCleanupDone &&
            workOrdersState is UiState.Success &&
            quotesState is UiState.Success &&
            (publicQuotes.isNotEmpty() || publicQuoteRequests.isNotEmpty())
        ) {
            startupCleanupDone = true
            viewModel.cleanupProcessedCloudMedia(manual = false) { deleted ->
                if (deleted > 0) {
                    appPreferences.recordCloudCleanup(System.currentTimeMillis())
                }
            }
        }
    }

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

    val publicIntakeUrl = remember(appSettings.publicQuoteBaseUrl, profile.publicSlug) {
        val slug = profile.publicSlug.trim()
        if (slug.isBlank()) ""
        else {
            val cleanBase = appSettings.publicQuoteBaseUrl.trim().trimEnd('/').substringBefore("?")
            val baseDir = cleanBase.substringBeforeLast("/", missingDelimiterValue = "https://gen-lang-client-0704550382.web.app")
            "$baseDir/solicitar.html?empresa=$slug"
        }
    }
    val activeWarrantyClaimsCount = remember(publicQuotes) {
        publicQuotes.count { it.hasActiveWarrantyClaim }
    }
    val openStandaloneRequests = remember(publicQuoteRequests) {
        publicQuoteRequests
            .filter { it.isOpen }
            .sortedByDescending { it.updatedAt?.seconds ?: it.createdAt?.seconds ?: 0L }
    }
    val openQuoteRequests = remember(publicQuotes) {
        publicQuotes
            .filter { it.hasOpenQuoteRequest }
            .sortedByDescending { it.updatedAt?.seconds ?: 0L }
    }
    val openQuoteRequestsCount = openStandaloneRequests.size + openQuoteRequests.size
    var dismissedQuoteRequestBannerIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    val activeBannerRequest = remember(openStandaloneRequests, openQuoteRequests, dismissedQuoteRequestBannerIds, subScreen) {
        if (subScreen is SubScreen.QuoteRequests) null
        else {
            val standalone = openStandaloneRequests.firstOrNull { req ->
                "pub_${req.id}" !in dismissedQuoteRequestBannerIds
            }
            if (standalone != null) {
                BannerRequest(
                    key = "pub_${standalone.id}",
                    title = "Novo pedido pelo link público",
                    subtitle = "${standalone.clientName} • ${standalone.title}",
                )
            } else {
                openQuoteRequests.firstOrNull { pub ->
                    val key = "${pub.id}_${pub.quoteRequestId ?: pub.quoteRequestDate.orEmpty()}"
                    key !in dismissedQuoteRequestBannerIds
                }?.let { pub ->
                    BannerRequest(
                        key = "${pub.id}_${pub.quoteRequestId ?: pub.quoteRequestDate.orEmpty()}",
                        title = "Novo pedido de orçamento",
                        subtitle = "${pub.clientName} • ${pub.quoteRequestTitle.orEmpty().ifBlank { pub.quoteRequestSector.orEmpty() }}",
                    )
                }
            }
        }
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
        publicQuoteRequests,
    ) {
        NotificationBuilder.buildNotifications(
            nowMillis = nowMillis,
            quotes = quotes,
            workOrders = workOrders,
            appointments = appointments,
            techVisits = techVisits,
            defaultWarranty = appSettings.defaultWarranty,
            publicQuotes = publicQuotes,
            publicQuoteRequests = publicQuoteRequests,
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
        SubScreen.QuoteRequests -> "Pedidos de Orçamento"
        SubScreen.Profile -> "Perfil e Plano"
        SubScreen.Settings -> "Configurações"
        SubScreen.Notifications -> "Notificações"
        is SubScreen.PrivacyPolicy -> "Privacidade e Termos"
        is SubScreen.ClientDetail -> "Detalhes do cliente"
        else -> null
    }

    if (moreHubTitle != null) {
        BackHandler {
            subScreen = when (val currentSub = subScreen) {
                is SubScreen.ClientDetail -> currentSub.returnTo
                is SubScreen.PrivacyPolicy -> currentSub.returnTo
                else -> SubScreen.None
            }
        }
    }

    val loadedProfile = (profileState as? UiState.Success)?.data
    val needsOnboarding = loadedProfile != null && !loadedProfile.onboardingCompleted

    // Pro: prompt restore on fresh install/new device OR silently update daily Google Drive backup
    LaunchedEffect(loadedProfile?.isPro, workOrdersState, needsOnboarding, localMediaFilesCount) {
        if (!startupDriveCheckDone &&
            loadedProfile != null &&
            !needsOnboarding &&
            loadedProfile.isPro &&
            workOrdersState is UiState.Success
        ) {
            startupDriveCheckDone = true
            val dayMillis = 24L * 60L * 60L * 1000L
            when {
                localMediaFilesCount == 0 &&
                    !appSettings.dismissedRestorePrompt &&
                    hasFirestoreMediaRefs -> {
                    showRestorePromptDialog = true
                }
                appSettings.autoDriveBackupEnabled &&
                    localMediaFilesCount > 0 &&
                    (System.currentTimeMillis() - appSettings.lastDriveBackupAtMillis) >= dayMillis -> {
                    requestDriveAction(PendingDriveAction.AUTO_BACKUP, allowInteractiveConsent = false)
                }
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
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
                                            subScreen = when (val currentSub = subScreen) {
                                                is SubScreen.ClientDetail -> currentSub.returnTo
                                                is SubScreen.PrivacyPolicy -> currentSub.returnTo
                                                else -> SubScreen.None
                                            }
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
                        .consumeWindowInsets(innerPadding)
                        .let { mod ->
                            when {
                                moreHubTitle != null -> mod.windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime))
                                subScreen !is SubScreen.None -> mod
                                    .windowInsetsPadding(WindowInsets.statusBars)
                                    .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime))
                                else -> mod.imePadding()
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

                            SubScreen.QuoteRequests -> QuoteRequestsScreen(
                                profile = profile,
                                publicQuotes = publicQuotes,
                                quotes = quotes,
                                isBusy = isBusy,
                                onLoadPhotos = viewModel::loadQuoteRequestPhotos,
                                onApproveRequest = { pub ->
                                    if (!viewModel.canCreateNewQuote()) {
                                        showProDialog = true
                                    } else {
                                        viewModel.approveQuoteRequestAndPrepareForm(pub) { savedPhotoPaths ->
                                            val linkedQuote = quotes.firstOrNull { it.id == pub.quoteId }
                                            val matchedClient = clients.firstOrNull { client ->
                                                clientMatchesRecord(
                                                    client = client,
                                                    recordClientId = linkedQuote?.clientId.orEmpty(),
                                                    recordName = pub.clientName,
                                                    recordPhone = linkedQuote?.clientPhone.orEmpty(),
                                                )
                                            }
                                            val prefillTitle = pub.quoteRequestTitle.orEmpty().trim()
                                            val prefillDescRaw = pub.quoteRequestDescription.orEmpty().trim()
                                            val combinedDescription = when {
                                                prefillTitle.isNotBlank() && prefillDescRaw.isNotBlank() ->
                                                    "$prefillTitle\n\n$prefillDescRaw"
                                                prefillTitle.isNotBlank() -> prefillTitle
                                                else -> prefillDescRaw
                                            }
                                            subScreen = SubScreen.QuoteForm(
                                                existing = null,
                                                prefillClientId = matchedClient?.id ?: linkedQuote?.clientId,
                                                prefillSector = pub.quoteRequestSector,
                                                prefillDescription = combinedDescription,
                                                prefillRequestPhotos = savedPhotoPaths,
                                                returnTo = SubScreen.QuoteRequests,
                                            )
                                        }
                                    }
                                },
                                onRejectRequest = { token ->
                                    viewModel.updateQuoteRequestStatus(token, "REJECTED")
                                },
                                publicIntakeUrl = publicIntakeUrl,
                                standaloneRequests = publicQuoteRequests,
                                onLoadStandalonePhotos = viewModel::loadStandaloneRequestPhotos,
                                onApproveStandaloneRequest = { req ->
                                    if (!viewModel.canCreateNewQuote()) {
                                        showProDialog = true
                                    } else {
                                        viewModel.approveStandaloneRequestAndPrepareForm(req, clients) { clientId, savedPhotoPaths ->
                                            val prefillTitle = req.title.trim()
                                            val prefillDescRaw = req.description.trim()
                                            val combinedDescription = when {
                                                prefillTitle.isNotBlank() && prefillDescRaw.isNotBlank() ->
                                                    "$prefillTitle\n\n$prefillDescRaw"
                                                prefillTitle.isNotBlank() -> prefillTitle
                                                else -> prefillDescRaw
                                            }
                                            subScreen = SubScreen.QuoteForm(
                                                existing = null,
                                                prefillClientId = clientId,
                                                prefillSector = req.sector,
                                                prefillDescription = combinedDescription,
                                                prefillRequestPhotos = savedPhotoPaths,
                                                returnTo = SubScreen.QuoteRequests,
                                            )
                                        }
                                    }
                                },
                                onRejectStandaloneRequest = { requestId ->
                                    viewModel.updateStandaloneRequestStatus(requestId, "REJECTED")
                                },
                                onCopyMessage = viewModel::emitMessage,
                            )

                            SubScreen.Profile -> ProfileScreen(
                                profile = profile,
                                userEmail = userEmail,
                                isBusy = isBusy,
                                onSaveProfile = { bName, oName, trade, doc, phone, address, pixKey, pixKeyType, plan, logo, sectors ->
                                    viewModel.updateProfile(
                                        businessName = bName,
                                        ownerName = oName,
                                        trade = trade,
                                        document = doc,
                                        phone = phone,
                                        address = address,
                                        pixKey = pixKey,
                                        pixKeyType = pixKeyType,
                                        plan = plan,
                                        logoPath = logo,
                                        sectors = sectors,
                                    )
                                },
                                onOpenProUpgrade = { showProDialog = true },
                                onManageSubscription = {
                                    AppLockGuard.allowExternalLaunch()
                                    PlayBillingManager.openPlaySubscriptionsManagement(context)
                                },
                                onSignOut = {
                                    performSignOut(credentialManager, scope)
                                },
                                onDeleteAccount = { showDeleteAccountDialog = true },
                                onMessage = viewModel::emitMessage,
                                publicIntakeUrl = publicIntakeUrl,
                            )

                            SubScreen.Settings -> SettingsScreen(
                                settings = appSettings,
                                userEmail = userEmail,
                                isPro = profile.isPro,
                                isDriveBusy = isDriveBusy,
                                isCleanupBusy = isCleanupBusy,
                                driveStatusMessage = driveStatusMessage,
                                localMediaSizeBytes = localMediaSizeBytes,
                                localMediaFilesCount = localMediaFilesCount,
                                onOpenProfile = { subScreen = SubScreen.Profile },
                                onThemeModeChange = { newMode ->
                                    appPreferences.save(appSettings.copy(themeMode = newMode))
                                },
                                onToggleAutoDriveBackup = { enabled ->
                                    appPreferences.setAutoDriveBackupEnabled(enabled)
                                    viewModel.emitMessage(
                                        if (enabled) "Backup automático no Google Drive ativado."
                                        else "Backup automático no Google Drive desativado."
                                    )
                                },
                                onBackupToDrive = {
                                    requestDriveAction(PendingDriveAction.BACKUP, allowInteractiveConsent = true)
                                },
                                onRestoreFromDrive = {
                                    requestDriveAction(PendingDriveAction.RESTORE, allowInteractiveConsent = true)
                                },
                                onCleanupCloudNow = {
                                    if (!isCleanupBusy) {
                                        isCleanupBusy = true
                                        viewModel.cleanupProcessedCloudMedia(manual = true) {
                                            appPreferences.recordCloudCleanup(System.currentTimeMillis())
                                            isCleanupBusy = false
                                        }
                                    }
                                },
                                onOpenProUpgrade = { showProDialog = true },
                                onOpenPrivacyPolicy = {
                                    subScreen = SubScreen.PrivacyPolicy(returnTo = SubScreen.Settings)
                                },
                                onRequestDeleteAccount = { showDeleteAccountDialog = true },
                                onSave = { updated ->
                                    appPreferences.save(updated)
                                    viewModel.emitMessage("Configurações salvas!")
                                },
                            )

                            is SubScreen.PrivacyPolicy -> PrivacyPolicyScreen(
                                onBack = { subScreen = sub.returnTo },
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
                                        NotificationTarget.OpenQuoteRequests -> {
                                            subScreen = SubScreen.QuoteRequests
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
                                    prefillSector = sub.prefillSector,
                                    prefillDescription = sub.prefillDescription,
                                    prefillRequestPhotos = sub.prefillRequestPhotos,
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
                                            openQuoteRequestsCount = openQuoteRequestsCount,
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
                                            onOpenQuoteRequests = {
                                                subScreen = SubScreen.QuoteRequests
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

    // Floating in-app notification banner for new client quote requests
    AnimatedVisibility(
        visible = !needsOnboarding && activeBannerRequest != null,
        enter = slideInVertically(initialOffsetY = { -it }) + fadeIn(),
        exit = slideOutVertically(targetOffsetY = { -it }) + fadeOut(),
        modifier = Modifier
            .align(Alignment.TopCenter)
            .windowInsetsPadding(WindowInsets.statusBars)
            .padding(horizontal = 14.dp, vertical = 10.dp),
    ) {
        val req = activeBannerRequest ?: return@AnimatedVisibility
        val reqKey = req.key
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = com.example.ui.theme.NavyPrimary,
            shadowElevation = 8.dp,
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 560.dp)
                .clickable {
                    dismissedQuoteRequestBannerIds = dismissedQuoteRequestBannerIds + reqKey
                    subScreen = SubScreen.QuoteRequests
                }
                .testTag("floating_quote_request_banner"),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 14.dp, top = 12.dp, bottom = 12.dp, end = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .background(com.example.ui.theme.EmeraldSecondary, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.RequestQuote,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(22.dp),
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = req.title,
                        style = MaterialTheme.typography.titleSmall,
                        color = Color.White,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = req.subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFD7E5F8),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                androidx.compose.material3.TextButton(
                    onClick = {
                        dismissedQuoteRequestBannerIds = dismissedQuoteRequestBannerIds + reqKey
                        subScreen = SubScreen.QuoteRequests
                    },
                    modifier = Modifier.testTag("floating_quote_request_view_button"),
                ) {
                    Text(
                        text = "Ver",
                        color = Color(0xFF6EE7B7),
                        fontWeight = FontWeight.ExtraBold,
                    )
                }
                IconButton(
                    onClick = {
                        dismissedQuoteRequestBannerIds = dismissedQuoteRequestBannerIds + reqKey
                    },
                    modifier = Modifier.testTag("floating_quote_request_dismiss_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Fechar aviso",
                        tint = Color.White.copy(alpha = 0.8f),
                    )
                }
            }
        }
    }

    if (needsOnboarding && loadedProfile != null) {
        OnboardingScreen(
            profile = loadedProfile,
            userEmail = userEmail,
            isBusy = isBusy,
            onComplete = { ownerName, businessName, phone, address, sectors, logoPath ->
                viewModel.completeOnboarding(
                    businessName = businessName,
                    ownerName = ownerName,
                    phone = phone,
                    address = address,
                    sectors = sectors,
                    logoPath = logoPath,
                )
            },
            onMessage = viewModel::emitMessage,
        )
    }
    }

    if (showProDialog) {
        ProUpgradeDialog(
            userEmail = userEmail,
            billingState = billingState,
            onDismiss = { showProDialog = false },
            onSubscribeClick = {
                AppLockGuard.allowExternalLaunch()
                playBillingManager.launchProSubscriptionFlow(
                    activity = context.findActivityOrNull(),
                    userId = currentUserId,
                )
            },
            onRestorePurchaseClick = {
                playBillingManager.refreshPurchases(silent = false)
            },
            onOpenPrivacyPolicy = {
                subScreen = SubScreen.PrivacyPolicy(returnTo = subScreen)
            },
        )
    }

    if (showDeleteAccountDialog) {
        DeleteAccountDialog(
            userEmail = userEmail,
            isBusy = isBusy,
            onDismiss = { showDeleteAccountDialog = false },
            onConfirmDelete = {
                AppLockGuard.allowExternalLaunch()
                viewModel.deleteAccountCompletely(
                    onReauthRequested = { reauthenticateWithGoogle(context, credentialManager) },
                    onBeforeSignOutCleanup = {
                        LocalAlertScheduler.syncAlarms(context, emptyList(), emptyList())
                        FileStorageHelper.clearAllLocalMediaAndPdfs(context)
                        appPreferences.clearAll()
                    },
                    onComplete = {
                        showDeleteAccountDialog = false
                        performSignOut(credentialManager, scope)
                    },
                )
            },
        )
    }

    if (showRestorePromptDialog) {
        AlertDialog(
            onDismissRequest = {
                showRestorePromptDialog = false
                appPreferences.setDismissedRestorePrompt(true)
            },
            containerColor = MaterialTheme.colorScheme.surface,
            title = {
                Text(
                    text = "Restaurar backup do Google Drive?",
                    fontWeight = FontWeight.Bold,
                )
            },
            text = {
                Text(
                    text = "Identificamos registros da sua conta ${userEmail.orEmpty().ifBlank { "Google" }} com fotos ou comprovantes ainda não baixados neste aparelho.\n\nDeseja restaurar tudo do Google Drive agora (igual ao WhatsApp)?",
                    style = MaterialTheme.typography.bodyMedium,
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showRestorePromptDialog = false
                        requestDriveAction(PendingDriveAction.RESTORE, allowInteractiveConsent = true)
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = EmeraldSecondary,
                        contentColor = Color.White,
                    ),
                    modifier = Modifier.testTag("restore_drive_prompt_button"),
                ) {
                    Text("Restaurar agora")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showRestorePromptDialog = false
                        appPreferences.setDismissedRestorePrompt(true)
                    },
                    modifier = Modifier.testTag("restore_drive_prompt_dismiss_button"),
                ) {
                    Text("Agora não")
                }
            },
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

private tailrec fun android.content.Context?.findActivityOrNull(): android.app.Activity? = when (this) {
    is android.app.Activity -> this
    is android.content.ContextWrapper -> baseContext.findActivityOrNull()
    else -> null
}
