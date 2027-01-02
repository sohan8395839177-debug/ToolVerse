package com.example

import android.os.Bundle
import androidx.core.content.edit
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CheckBox
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ads.AdsConsentManager
import com.example.ads.ToolVerseAdManager
import com.example.firebase.ToolVerseRepository
import com.example.firebase.attemptAutoSignIn
import com.example.firebase.configureAppCheck
import com.example.firebase.findActivity
import com.example.firebase.linkPendingGoogleCredentialIfAvailable
import com.example.firebase.mapAuthError
import com.example.firebase.onGoogleSignInClicked
import com.example.firebase.sendToolVersePasswordReset
import com.example.firebase.signOutFromToolVerse
import com.example.registry.ToolDefinition
import com.example.ui.components.ToolVerseLogoMark
import com.example.ui.components.resolveEffectivePhotoUrl
import com.example.ui.screens.AccountScreen
import com.example.ui.screens.AdminScreen
import com.example.ui.screens.AiStudioScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.BillingScreen
import com.example.ui.screens.EditProfileScreen
import com.example.ui.screens.ExploreScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.LegalScreen
import com.example.ui.screens.NotificationsScreen
import com.example.ui.screens.ProductivityScreen
import com.example.ui.screens.ToolWorkspaceScreen
import com.example.ui.theme.ToolVerseTheme
import com.example.viewmodel.AiViewModel
import com.example.viewmodel.DataState
import com.example.viewmodel.LocalWorkspaceStore
import com.example.viewmodel.MainViewModel
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth

private enum class TopTab(val label: String, val icon: ImageVector) {
    HOME("Home", Icons.Outlined.Home),
    EXPLORE("Explore", Icons.Outlined.Explore),
    AI("AI Studio", Icons.Outlined.AutoAwesome),
    TASKS("Tasks", Icons.Outlined.CheckBox),
    ACCOUNT("Account", Icons.Outlined.Person)
}

private enum class OverlayPage {
    NONE, NOTIFICATIONS, BILLING, ADMIN, LEGAL, EDIT_PROFILE
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Must run immediately after super.onCreate before any Firebase calls.
        configureAppCheck(this, intent)
        enableEdgeToEdge()
        setContent {
            ToolVerseRoot()
        }
    }
}

@Composable
private fun ToolVerseRoot() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { lazy(LazyThreadSafetyMode.NONE) { CredentialManager.create(context) } }
    val auth = remember(context) {
        if (FirebaseApp.getApps(context).isNotEmpty()) {
            try {
                Firebase.auth
            } catch (_: Exception) {
                null
            }
        } else {
            null
        }
    }

    var currentUser by remember { mutableStateOf<FirebaseUser?>(auth?.currentUser) }
    var guestModeActive by rememberSaveable { mutableStateOf(false) }
    var autoSignInAttempted by rememberSaveable { mutableStateOf(false) }
    var authBusy by remember { mutableStateOf(false) }
    var emailBusy by remember { mutableStateOf(false) }
    var authError by remember { mutableStateOf<String?>(null) }
    var authInfo by remember { mutableStateOf<String?>(null) }

    val consentManager = remember(context) { AdsConsentManager(context.applicationContext) }
    val adManager = remember(context, consentManager) { ToolVerseAdManager(context.applicationContext, consentManager) }
    val canRequestAds by consentManager.canRequestAds.collectAsStateWithLifecycle()
    val isPrivacyOptionsRequired by consentManager.isPrivacyOptionsRequired.collectAsStateWithLifecycle()

    LaunchedEffect(context) {
        val activity = context.findActivity()
        if (activity != null) {
            consentManager.gatherConsent(activity)
        }
    }

    DisposableEffect(auth) {
        if (auth == null) {
            onDispose { }
        } else {
            val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
                currentUser = firebaseAuth.currentUser
            }
            auth.addAuthStateListener(listener)
            onDispose { auth.removeAuthStateListener(listener) }
        }
    }

    // Attempt silent Google One Tap sign-in once on initial unauthenticated launch.
    LaunchedEffect(auth, currentUser, guestModeActive) {
        if (auth != null && currentUser == null && !guestModeActive && !autoSignInAttempted) {
            autoSignInAttempted = true
            attemptAutoSignIn(
                context = context,
                credentialManager = credentialManager.value,
                onAuthSuccess = {
                    authError = null
                    authInfo = null
                    currentUser = auth.currentUser
                },
                onUnauthenticated = { /* Stay on AuthScreen cleanly */ },
                scope = scope
            )
        }
    }

    val user = currentUser
    val appContext = context.applicationContext

    fun checkAndLinkPendingGoogleCredential() {
        scope.launch {
            linkPendingGoogleCredentialIfAvailable()
                .onSuccess { linked ->
                    if (linked) {
                        authInfo = "Your Google account has been linked to this profile."
                    }
                }
                .onFailure { err ->
                    authError = mapAuthError(err)
                }
        }
    }

    if (user == null && !guestModeActive) {
        ToolVerseTheme(darkTheme = isSystemInDarkTheme()) {
            AuthScreen(
                isSigningIn = authBusy,
                isEmailBusy = emailBusy,
                errorMessage = authError,
                infoMessage = authInfo,
                onSignInClick = {
                    if (authBusy || emailBusy) return@AuthScreen
                    if (auth == null) {
                        authError = "Firebase is not configured in this APK build. Add GOOGLE_SERVICES_JSON in GitHub Secrets and rebuild."
                        return@AuthScreen
                    }
                    authBusy = true
                    authError = null
                    authInfo = null
                    onGoogleSignInClicked(
                        context = context,
                        credentialManager = credentialManager.value,
                        onAuthSuccess = {
                            authBusy = false
                            authError = null
                            authInfo = null
                            currentUser = auth.currentUser
                            checkAndLinkPendingGoogleCredential()
                        },
                        onAuthError = { msg ->
                            authBusy = false
                            authError = msg
                        },
                        scope = scope,
                        onAuthCancelled = { authBusy = false }
                    )
                },
                onSendPasswordReset = { email ->
                    if (authBusy || emailBusy) return@AuthScreen
                    emailBusy = true
                    authError = null
                    authInfo = null
                    sendToolVersePasswordReset(
                        context = context,
                        email = email,
                        scope = scope,
                        onSuccess = { msg -> authInfo = msg },
                        onError = { msg -> authError = msg },
                        onComplete = { emailBusy = false }
                    )
                },
                onContinueAsGuest = {
                    if (authBusy || emailBusy) return@AuthScreen
                    authError = null
                    authInfo = null
                    guestModeActive = true
                }
            )
        }
    } else {
        val scopeKey = user?.uid ?: LocalWorkspaceStore.GUEST_UID
        key(scopeKey) {
            val prefsKey = "disabled_tools_$scopeKey"
            val mainVm: MainViewModel = if (user != null && auth != null) {
                val repository = remember(user.uid) { ToolVerseRepository(appContext) }
                viewModel(
                    key = scopeKey,
                    factory = MainViewModel.provideFactory(
                        repository = repository,
                        userId = user.uid,
                        displayName = user.displayName ?: "ToolVerse User",
                        email = user.email,
                        photoUrl = user.photoUrl?.toString(),
                        initialDisabledToolIds = emptySet(),
                        onPersistDisabledToolIds = { ids ->
                            appContext.getSharedPreferences("toolverse_admin_prefs", android.content.Context.MODE_PRIVATE)
                                .edit { putStringSet(prefsKey, ids.toSet()) }
                        }
                    )
                )
            } else {
                val localStore = remember(appContext) { LocalWorkspaceStore(appContext) }
                viewModel(
                    key = scopeKey,
                    factory = MainViewModel.provideGuestFactory(
                        localStore = localStore,
                        initialDisabledToolIds = emptySet(),
                        onPersistDisabledToolIds = { ids ->
                            appContext.getSharedPreferences("toolverse_admin_prefs", android.content.Context.MODE_PRIVATE)
                                .edit { putStringSet(prefsKey, ids.toSet()) }
                        }
                    )
                )
            }

            LaunchedEffect(scopeKey) {
                val saved = withContext(Dispatchers.IO) {
                    appContext.getSharedPreferences("toolverse_admin_prefs", android.content.Context.MODE_PRIVATE)
                        .getStringSet(prefsKey, emptySet())
                        ?.toSet()
                        .orEmpty()
                }
                mainVm.hydrateDisabledToolIds(saved)
            }

            val aiVm: AiViewModel = viewModel(key = scopeKey)
            ToolVerseAppShell(
                mainVm = mainVm,
                aiVm = aiVm,
                isSigningIn = authBusy,
                authError = authError,
                onDismissAuthError = { authError = null },
                consentManager = consentManager,
                adManager = adManager,
                canRequestAds = canRequestAds,
                isPrivacyOptionsRequired = isPrivacyOptionsRequired,
                onSignInClick = {
                    if (authBusy || emailBusy) return@ToolVerseAppShell
                    if (auth == null) {
                        authError = "Firebase is not configured in this APK build. Add GOOGLE_SERVICES_JSON in GitHub Secrets and rebuild to enable optional Google Sync."
                        return@ToolVerseAppShell
                    }
                    authBusy = true
                    authError = null
                    onGoogleSignInClicked(
                        context = context,
                        credentialManager = credentialManager.value,
                        onAuthSuccess = {
                            authBusy = false
                            authError = null
                            currentUser = auth.currentUser
                            checkAndLinkPendingGoogleCredential()
                        },
                        onAuthError = { msg ->
                            authBusy = false
                            authError = msg
                        },
                        scope = scope,
                        onAuthCancelled = { authBusy = false }
                    )
                },
                onSignOut = {
                    signOutFromToolVerse(credentialManager.value, scope) {
                        authBusy = false
                        emailBusy = false
                        authError = null
                        authInfo = null
                        currentUser = null
                        guestModeActive = false
                        autoSignInAttempted = true
                    }
                }
            )
        }
    }
}

@Composable
private fun ToolVerseAppShell(
    mainVm: MainViewModel,
    aiVm: AiViewModel,
    isSigningIn: Boolean,
    authError: String?,
    onDismissAuthError: () -> Unit,
    consentManager: AdsConsentManager,
    adManager: ToolVerseAdManager,
    canRequestAds: Boolean,
    isPrivacyOptionsRequired: Boolean,
    onSignInClick: () -> Unit,
    onSignOut: () -> Unit
) {
    val profileState by mainVm.profileState.collectAsStateWithLifecycle()
    val favoritesState by mainVm.favoritesState.collectAsStateWithLifecycle()
    val recentState by mainVm.recentToolsState.collectAsStateWithLifecycle()
    val reportsState by mainVm.savedReportsState.collectAsStateWithLifecycle()
    val notifState by mainVm.notificationsState.collectAsStateWithLifecycle()
    val notesState by mainVm.notesState.collectAsStateWithLifecycle()
    val todosState by mainVm.todosState.collectAsStateWithLifecycle()
    val habitsState by mainVm.habitsState.collectAsStateWithLifecycle()
    val disabledIds by mainVm.disabledToolIds.collectAsStateWithLifecycle()
    val toastMessage by mainVm.toastMessage.collectAsStateWithLifecycle()

    val selectedPersona by aiVm.selectedPersona.collectAsStateWithLifecycle()
    val chatMessages by aiVm.chatMessages.collectAsStateWithLifecycle()
    val isChatBusy by aiVm.isChatBusy.collectAsStateWithLifecycle()
    val chatError by aiVm.chatError.collectAsStateWithLifecycle()
    val toolAiState by aiVm.toolAiState.collectAsStateWithLifecycle()
    val imageState by aiVm.imageState.collectAsStateWithLifecycle()

    val profile = (profileState as? DataState.Success)?.data
    val effectiveDisplayName = profile?.displayName?.takeIf { it.isNotBlank() } ?: mainVm.userDisplayName
    val effectiveEmail = profile?.email?.takeIf { it.isNotBlank() } ?: mainVm.userEmail
    val effectivePhotoUrl = resolveEffectivePhotoUrl(profile?.photoUrl, mainVm.userPhotoUrl)
    val isAdFree = remember(profile) {
        profile?.adsRemoved == true ||
            (profile?.planTier?.uppercase() in setOf("PRO", "BUSINESS"))
    }
    val hostContext = LocalContext.current

    LaunchedEffect(canRequestAds, isAdFree) {
        if (isAdFree || !canRequestAds) {
            adManager.clearAds()
        } else {
            adManager.preloadAds(isAdFree = false)
        }
    }

    val systemDark = isSystemInDarkTheme()
    var darkModeOverride by remember { mutableStateOf<Boolean?>(null) }
    val isDarkMode = darkModeOverride ?: profile?.darkMode ?: systemDark

    val favorites = (favoritesState as? DataState.Success)?.data.orEmpty()
    val favoriteIds = remember(favorites) { favorites.map { it.toolId }.toSet() }
    val recentTools = (recentState as? DataState.Success)?.data.orEmpty()
    val reports = (reportsState as? DataState.Success)?.data.orEmpty()
    val notifications = (notifState as? DataState.Success)?.data.orEmpty()
    val unreadCount = remember(notifications) { notifications.count { !it.readFlag } }
    val notes = (notesState as? DataState.Success)?.data.orEmpty()
    val todos = (todosState as? DataState.Success)?.data.orEmpty()
    val habits = (habitsState as? DataState.Success)?.data.orEmpty()

    var currentTab by remember { mutableIntStateOf(0) }
    var productivityInitialTab by remember { mutableIntStateOf(1) }
    var exploreCategoryId by remember { mutableStateOf<String?>(null) }
    var activeTool by remember { mutableStateOf<ToolDefinition?>(null) }
    var overlayPage by remember { mutableStateOf(OverlayPage.NONE) }

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(toastMessage) {
        toastMessage?.let {
            snackbarHostState.showSnackbar(it)
            mainVm.clearToast()
        }
    }

    fun openTool(tool: ToolDefinition) {
        mainVm.recordToolOpened(tool)
        activeTool = tool
    }

    fun toggleDarkMode() {
        val next = !isDarkMode
        darkModeOverride = next
        mainVm.setDarkModePreference(next)
    }

    ToolVerseTheme(darkTheme = isDarkMode) {
        val view = androidx.compose.ui.platform.LocalView.current
        LaunchedEffect(isDarkMode) {
            val window = (view.context as? android.app.Activity)?.window
            if (window != null) {
                androidx.core.view.WindowCompat.getInsetsController(window, view).apply {
                    isAppearanceLightStatusBars = !isDarkMode
                    isAppearanceLightNavigationBars = !isDarkMode
                }
            }
        }
        when {
            activeTool != null -> {
                val tool = activeTool!!
                ToolWorkspaceScreen(
                    tool = tool,
                    favoriteIds = favoriteIds,
                    aiState = toolAiState,
                    onBack = { activeTool = null },
                    onToggleFavorite = mainVm::toggleFavorite,
                    onOpenTool = ::openTool,
                    onOpenProductivity = { targetTab ->
                        activeTool = null
                        productivityInitialTab = targetTab
                        currentTab = TopTab.TASKS.ordinal
                    },
                    onRunAiTool = aiVm::runToolPrompt,
                    onResetAiTool = aiVm::resetToolAi,
                    onSaveReport = { title, summary, payload ->
                        mainVm.saveReport(tool, title, summary, payload)
                        adManager.recordMilestoneAndMaybeShowInterstitial(
                            activity = hostContext.findActivity(),
                            isAdFree = isAdFree
                        )
                    },
                    onToast = mainVm::showMessage
                )
            }
            overlayPage == OverlayPage.NOTIFICATIONS -> NotificationsScreen(
                notifications = notifications,
                onBack = { overlayPage = OverlayPage.NONE },
                onMarkRead = mainVm::markNotificationRead,
                onMarkAllRead = mainVm::markAllNotificationsRead,
                onDelete = mainVm::deleteNotification
            )
            overlayPage == OverlayPage.BILLING -> BillingScreen(onBack = { overlayPage = OverlayPage.NONE })
            overlayPage == OverlayPage.ADMIN -> AdminScreen(
                disabledToolIds = disabledIds,
                onToggleEnabled = mainVm::toggleToolEnabledAdmin,
                onBack = { overlayPage = OverlayPage.NONE }
            )
            overlayPage == OverlayPage.LEGAL -> LegalScreen(onBack = { overlayPage = OverlayPage.NONE })
            overlayPage == OverlayPage.EDIT_PROFILE -> EditProfileScreen(
                initialDisplayName = effectiveDisplayName,
                initialEmail = effectiveEmail,
                initialPhotoUrl = effectivePhotoUrl,
                initialPhone = profile?.phone.orEmpty(),
                initialLocation = profile?.location.orEmpty(),
                initialBio = profile?.bio.orEmpty(),
                isGuestMode = mainVm.isGuestMode,
                onBack = { overlayPage = OverlayPage.NONE },
                onSave = { name, email, photo, phone, location, bio, onComplete ->
                    mainVm.updateProfileDetails(name, email, photo, phone, location, bio, onComplete)
                }
            )
            else -> {
                BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                    val useRail = maxWidth >= 600.dp
                    Scaffold(
                        contentWindowInsets = WindowInsets.safeDrawing,
                        snackbarHost = { SnackbarHost(snackbarHostState) },
                        bottomBar = {
                            if (!useRail) {
                                androidx.compose.material3.Surface(
                                    color = androidx.compose.material3.MaterialTheme.colorScheme.surface,
                                    tonalElevation = 0.dp,
                                    shadowElevation = 4.dp,
                                    border = androidx.compose.foundation.BorderStroke(
                                        1.dp,
                                        androidx.compose.material3.MaterialTheme.colorScheme.outlineVariant
                                    )
                                ) {
                                    NavigationBar(
                                        containerColor = androidx.compose.ui.graphics.Color.Transparent,
                                        tonalElevation = 0.dp
                                    ) {
                                        val navColors = androidx.compose.material3.NavigationBarItemDefaults.colors(
                                            selectedIconColor = androidx.compose.material3.MaterialTheme.colorScheme.primary,
                                            selectedTextColor = androidx.compose.material3.MaterialTheme.colorScheme.primary,
                                            indicatorColor = androidx.compose.material3.MaterialTheme.colorScheme.primaryContainer,
                                            unselectedIconColor = androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant,
                                            unselectedTextColor = androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        TopTab.entries.forEachIndexed { idx, tab ->
                                            NavigationBarItem(
                                                selected = currentTab == idx,
                                                onClick = { currentTab = idx },
                                                icon = { Icon(tab.icon, contentDescription = tab.label) },
                                                label = { Text(tab.label, maxLines = 1) },
                                                colors = navColors,
                                                modifier = Modifier.testTag("nav_${tab.name.lowercase()}")
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    ) { innerPadding ->
                        Row(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
                            if (useRail) {
                                androidx.compose.material3.Surface(
                                    color = androidx.compose.material3.MaterialTheme.colorScheme.surface,
                                    tonalElevation = 0.dp,
                                    shadowElevation = 4.dp,
                                    border = androidx.compose.foundation.BorderStroke(
                                        1.dp,
                                        androidx.compose.material3.MaterialTheme.colorScheme.outlineVariant
                                    )
                                ) {
                                    val railColors = androidx.compose.material3.NavigationRailItemDefaults.colors(
                                        selectedIconColor = androidx.compose.material3.MaterialTheme.colorScheme.primary,
                                        selectedTextColor = androidx.compose.material3.MaterialTheme.colorScheme.primary,
                                        indicatorColor = androidx.compose.material3.MaterialTheme.colorScheme.primaryContainer,
                                        unselectedIconColor = androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant,
                                        unselectedTextColor = androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    NavigationRail(
                                        containerColor = androidx.compose.ui.graphics.Color.Transparent,
                                        header = { ToolVerseLogoMark(size = 38.dp, modifier = Modifier.padding(vertical = 10.dp)) }
                                    ) {
                                        TopTab.entries.forEachIndexed { idx, tab ->
                                            NavigationRailItem(
                                                selected = currentTab == idx,
                                                onClick = { currentTab = idx },
                                                icon = { Icon(tab.icon, contentDescription = tab.label) },
                                                label = { Text(tab.label, maxLines = 1) },
                                                colors = railColors
                                            )
                                        }
                                    }
                                }
                            }
                            Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                                when (TopTab.entries[currentTab]) {
                                    TopTab.HOME -> HomeScreen(
                                        userDisplayName = effectiveDisplayName,
                                        userPhotoUrl = effectivePhotoUrl,
                                        isDarkMode = isDarkMode,
                                        unreadNotifications = unreadCount,
                                        favoriteIds = favoriteIds,
                                        recentTools = recentTools,
                                        onToggleDarkMode = ::toggleDarkMode,
                                        onOpenNotifications = { overlayPage = OverlayPage.NOTIFICATIONS },
                                        onOpenAccount = { currentTab = TopTab.ACCOUNT.ordinal },
                                        onOpenExplore = { catId, _ -> exploreCategoryId = catId; currentTab = TopTab.EXPLORE.ordinal },
                                        onOpenAiStudio = { currentTab = TopTab.AI.ordinal },
                                        onOpenTool = ::openTool,
                                        onToggleFavorite = mainVm::toggleFavorite
                                    )
                                    TopTab.EXPLORE -> ExploreScreen(
                                        initialCategoryId = exploreCategoryId,
                                        favoriteIds = favoriteIds,
                                        disabledToolIds = disabledIds,
                                        onOpenTool = ::openTool,
                                        onToggleFavorite = mainVm::toggleFavorite,
                                        canRequestAds = canRequestAds,
                                        isAdFree = isAdFree
                                    )
                                    TopTab.AI -> AiStudioScreen(
                                        selectedPersona = selectedPersona,
                                        chatMessages = chatMessages,
                                        isChatBusy = isChatBusy,
                                        chatError = chatError,
                                        imageState = imageState,
                                        favoriteIds = favoriteIds,
                                        onSelectPersona = aiVm::selectPersona,
                                        onSendMessage = aiVm::sendChatMessage,
                                        onRetryChat = aiVm::retryLastChat,
                                        onClearChat = aiVm::clearChat,
                                        onGenerateImage = aiVm::generateImage,
                                        onOpenTool = ::openTool,
                                        onToggleFavorite = mainVm::toggleFavorite,
                                        onToast = mainVm::showMessage
                                    )
                                    TopTab.TASKS -> ProductivityScreen(
                                        notes = notes,
                                        todos = todos,
                                        habits = habits,
                                        savedReports = reports,
                                        onAddNote = mainVm::addNote,
                                        onUpdateNote = mainVm::updateNote,
                                        onToggleNotePin = mainVm::toggleNotePin,
                                        onDeleteNote = mainVm::deleteNote,
                                        onAddTodo = mainVm::addTodo,
                                        onToggleTodo = mainVm::toggleTodo,
                                        onUpdateTodo = mainVm::updateTodo,
                                        onDeleteTodo = mainVm::deleteTodo,
                                        onClearCompletedTodos = mainVm::clearCompletedTodos,
                                        onAddHabit = mainVm::addHabit,
                                        onUpdateHabitName = mainVm::updateHabitName,
                                        onCheckInHabit = mainVm::checkInHabit,
                                        onUndoHabitCheckIn = mainVm::undoHabitCheckIn,
                                        onDeleteHabit = mainVm::deleteHabit,
                                        onDeleteReport = mainVm::deleteReport,
                                        initialTab = productivityInitialTab,
                                        onToast = mainVm::showMessage
                                    )
                                    TopTab.ACCOUNT -> AccountScreen(
                                        displayName = effectiveDisplayName,
                                        email = effectiveEmail,
                                        photoUrl = effectivePhotoUrl,
                                        profile = profile,
                                        isDarkMode = isDarkMode,
                                        favoriteCount = favoriteIds.size,
                                        reportCount = reports.size,
                                        onToggleDarkMode = ::toggleDarkMode,
                                        onOpenNotifications = { overlayPage = OverlayPage.NOTIFICATIONS },
                                        onOpenBilling = { overlayPage = OverlayPage.BILLING },
                                        onOpenAdmin = { overlayPage = OverlayPage.ADMIN },
                                        onOpenLegal = { overlayPage = OverlayPage.LEGAL },
                                        onOpenEditProfile = { overlayPage = OverlayPage.EDIT_PROFILE },
                                        onSubmitFeedback = mainVm::submitFeedback,
                                        onSignOut = onSignOut,
                                        isGuestMode = mainVm.isGuestMode,
                                        isSigningIn = isSigningIn,
                                        authError = authError,
                                        onDismissAuthError = onDismissAuthError,
                                        onSignInClick = onSignInClick,
                                        canRequestAds = canRequestAds,
                                        isAdFree = isAdFree,
                                        isPrivacyOptionsRequired = isPrivacyOptionsRequired,
                                        onOpenPrivacyOptions = {
                                            val activity = hostContext.findActivity()
                                            if (activity != null) {
                                                consentManager.showPrivacyOptionsForm(activity) { err ->
                                                    if (!err.isNullOrBlank()) mainVm.showMessage(err)
                                                }
                                            }
                                        },
                                        onWatchRewardedAd = {
                                            adManager.showRewardedAd(
                                                activity = hostContext.findActivity(),
                                                isAdFree = isAdFree,
                                                onRewardEarned = {
                                                    mainVm.showMessage("Thank you for supporting ToolVerse!")
                                                },
                                                onUnavailable = mainVm::showMessage
                                            )
                                        }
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
