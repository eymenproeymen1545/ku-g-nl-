package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.auth.signOutFromApp
import com.example.data.GeminiSummaryRepository
import com.example.data.JournalPage
import com.example.data.JournalRepository
import com.example.data.PaperType
import com.example.data.PreferencesRepository
import com.example.data.UserPreferences
import com.example.data.configureAppCheck
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.DrawingPadScreen
import com.example.ui.screens.FilesAndSettingsScreen
import com.example.ui.screens.GamesAndShopScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.NotebookScreen
import com.example.ui.screens.PinLockScreen
import com.example.ui.screens.PinMode
import com.example.ui.theme.KusGunluguTheme
import com.example.ui.viewmodel.DataUiState
import com.example.ui.viewmodel.JournalViewModel
import com.example.util.LocalAppLanguage
import com.example.util.LocalAppStrings
import com.example.util.ThemeMode
import com.example.util.stringsFor
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch

enum class AppDestination(val tag: String, val icon: ImageVector) {
    HOME("nav_home", Icons.Filled.Home),
    NOTEBOOK("nav_journal", Icons.Filled.MenuBook),
    DRAWING("nav_draw", Icons.Filled.Brush),
    GAMES("nav_games", Icons.Filled.SportsEsports),
    FILES("nav_files", Icons.Filled.FolderOpen)
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Mandatory Firebase App Check wiring with launch intent BEFORE UI or ViewModels
        configureAppCheck(this, intent)

        enableEdgeToEdge()

        val prefsRepo = PreferencesRepository(applicationContext)

        setContent {
            val prefs by prefsRepo.preferencesFlow.collectAsStateWithLifecycle(initialValue = UserPreferences())
            val darkTheme = when (prefs.themeMode) {
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
            }
            val appStrings = remember(prefs.language) { stringsFor(prefs.language) }

            CompositionLocalProvider(
                LocalAppStrings provides appStrings,
                LocalAppLanguage provides prefs.language
            ) {
                KusGunluguTheme(darkTheme = darkTheme) {
                    AppAuthGate(
                        preferences = prefs,
                        preferencesRepository = prefsRepo
                    )
                }
            }
        }
    }
}

@Composable
private fun AppAuthGate(
    preferences: UserPreferences,
    preferencesRepository: PreferencesRepository
) {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    var pinUnlocked by remember { mutableStateOf(false) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
            if (auth.currentUser == null) {
                pinUnlocked = false
            }
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(onAuthSuccess = { currentUser = Firebase.auth.currentUser })
    } else if (preferences.pinEnabled && !pinUnlocked) {
        PinLockScreen(
            mode = PinMode.VERIFY,
            onVerifyPin = { pin ->
                val ok = preferencesRepository.verifyPin(pin, preferences)
                if (ok) pinUnlocked = true
                ok
            }
        )
    } else {
        key(user.uid) {
            AuthenticatedJournalApp(
                currentUserId = user.uid,
                userDisplayName = user.displayName.orEmpty(),
                userEmail = user.email.orEmpty(),
                preferences = preferences,
                preferencesRepository = preferencesRepository,
                onPinUnlocked = { pinUnlocked = true }
            )
        }
    }
}

@Composable
private fun AuthenticatedJournalApp(
    currentUserId: String,
    userDisplayName: String,
    userEmail: String,
    preferences: UserPreferences,
    preferencesRepository: PreferencesRepository,
    onPinUnlocked: () -> Unit
) {
    val strings = LocalAppStrings.current
    val language = LocalAppLanguage.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    // Keyed by currentUserId with explicit named Firestore database ID
    val viewModel: JournalViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                JournalViewModel(
                    repository = JournalRepository(db),
                    summaryRepository = GeminiSummaryRepository(),
                    currentUserId = currentUserId,
                    initialDisplayName = userDisplayName
                )
            }
        }
    )

    val profileState by viewModel.profileState.collectAsStateWithLifecycle()
    val pagesState by viewModel.pagesState.collectAsStateWithLifecycle()
    val drawingsState by viewModel.drawingsState.collectAsStateWithLifecycle()
    val dailyLog by viewModel.dailyLogState.collectAsStateWithLifecycle()
    val activePageId by viewModel.activePageId.collectAsStateWithLifecycle()
    val isSaving by viewModel.isSaving.collectAsStateWithLifecycle()
    val summaryState by viewModel.summaryState.collectAsStateWithLifecycle()
    val showQuotaDialog by viewModel.showQuotaDialog.collectAsStateWithLifecycle()

    val profile = (profileState as? DataUiState.Success)?.data
    val pages = (pagesState as? DataUiState.Success)?.data ?: emptyList()
    val drawings = (drawingsState as? DataUiState.Success)?.data ?: emptyList()

    var currentDestination by remember { mutableStateOf(AppDestination.HOME) }
    var gamesInitialTab by remember { mutableIntStateOf(0) }
    var drawingAttachTarget by remember { mutableStateOf<JournalPage?>(null) }
    var showPinSetupScreen by remember { mutableStateOf(false) }

    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(viewModel) {
        viewModel.toastMessage.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    // BackHandler for non-Home tabs to return gracefully to Home
    BackHandler(enabled = currentDestination != AppDestination.HOME && !showPinSetupScreen) {
        currentDestination = AppDestination.HOME
    }

    if (showPinSetupScreen) {
        BackHandler { showPinSetupScreen = false }
        PinLockScreen(
            mode = PinMode.CREATE,
            onPinCreated = { newPin ->
                scope.launch {
                    preferencesRepository.enablePin(newPin)
                    onPinUnlocked()
                    showPinSetupScreen = false
                    snackbarHostState.showSnackbar("PIN kilidi etkinleştirildi")
                }
            },
            onCancel = { showPinSetupScreen = false }
        )
        return
    }

    val navLabels = mapOf(
        AppDestination.HOME to strings.navHome,
        AppDestination.NOTEBOOK to strings.navJournal,
        AppDestination.DRAWING to strings.navDraw,
        AppDestination.GAMES to strings.navGames,
        AppDestination.FILES to strings.navFiles
    )

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                if (!useRail) {
                    NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainer) {
                        AppDestination.entries.forEach { dest ->
                            NavigationBarItem(
                                selected = currentDestination == dest,
                                onClick = {
                                    if (dest != AppDestination.DRAWING) drawingAttachTarget = null
                                    currentDestination = dest
                                },
                                icon = { Icon(dest.icon, contentDescription = navLabels[dest]) },
                                label = { Text(navLabels[dest].orEmpty(), maxLines = 1) },
                                modifier = Modifier.testTag(dest.tag)
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail(containerColor = MaterialTheme.colorScheme.surfaceContainer) {
                        AppDestination.entries.forEach { dest ->
                            NavigationRailItem(
                                selected = currentDestination == dest,
                                onClick = {
                                    if (dest != AppDestination.DRAWING) drawingAttachTarget = null
                                    currentDestination = dest
                                },
                                icon = { Icon(dest.icon, contentDescription = navLabels[dest]) },
                                label = { Text(navLabels[dest].orEmpty(), maxLines = 1) },
                                modifier = Modifier.testTag(dest.tag)
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f)) {
                    when (currentDestination) {
                        AppDestination.HOME -> HomeScreen(
                            profile = profile,
                            pages = pages,
                            dailyLog = dailyLog,
                            onContinueJournal = {
                                val targetId = profile?.lastOpenedPageId?.takeIf { id -> pages.any { it.id == id } }
                                    ?: pages.lastOrNull()?.id
                                if (targetId != null) {
                                    viewModel.selectPage(targetId)
                                }
                                currentDestination = AppDestination.NOTEBOOK
                            },
                            onCreateNewPage = {
                                viewModel.createNewPage(PaperType.LINED, language) {
                                    currentDestination = AppDestination.NOTEBOOK
                                }
                            },
                            onOpenDrawingPad = {
                                drawingAttachTarget = null
                                currentDestination = AppDestination.DRAWING
                            },
                            onOpenFiles = { currentDestination = AppDestination.FILES },
                            onOpenGames = {
                                gamesInitialTab = 0
                                currentDestination = AppDestination.GAMES
                            },
                            onOpenPage = { pageId ->
                                viewModel.selectPage(pageId)
                                currentDestination = AppDestination.NOTEBOOK
                            }
                        )

                        AppDestination.NOTEBOOK -> NotebookScreen(
                            profile = profile,
                            pages = pages,
                            activePageId = activePageId,
                            isSaving = isSaving,
                            summaryState = summaryState,
                            onCreateNewPage = { paper ->
                                viewModel.createNewPage(paper, language)
                            },
                            onSelectPage = { viewModel.selectPage(it) },
                            onAutoSavePage = { page, title, content, paper, tags, media ->
                                viewModel.scheduleAutoSave(page, title, content, paper, tags, media)
                            },
                            onSavePageImmediate = { page, title, content, paper, tags, media, photoAdded ->
                                viewModel.savePageImmediate(page, title, content, paper, tags, media, photoAdded, language)
                            },
                            onSaveLocation = { pageId, lat, lng, name, address ->
                                viewModel.savePageLocation(pageId, lat, lng, name, address, language)
                            },
                            onDeletePage = { viewModel.deletePage(it, language) },
                            onSummarizePage = { page, content, title ->
                                viewModel.summarizeOpenPage(page, content, title, language)
                            },
                            onResetSummary = { viewModel.resetSummaryState() },
                            onOpenDrawingForPage = { page ->
                                drawingAttachTarget = page
                                currentDestination = AppDestination.DRAWING
                            }
                        )

                        AppDestination.DRAWING -> DrawingPadScreen(
                            pages = pages,
                            targetPageForAttach = drawingAttachTarget,
                            onDrawingSaved = { title, path, attachedId, count ->
                                viewModel.recordSavedDrawing(title, path, attachedId, count, language)
                            },
                            onAttachToPage = { page, path, title ->
                                viewModel.attachDrawingToPage(page, path, title, language)
                                drawingAttachTarget = null
                                viewModel.selectPage(page.id)
                                currentDestination = AppDestination.NOTEBOOK
                            }
                        )

                        AppDestination.GAMES -> GamesAndShopScreen(
                            profile = profile,
                            dailyLog = dailyLog,
                            initialTab = gamesInitialTab,
                            onCompleteGame = { gameId, pts, isMemory ->
                                viewModel.completeMiniGame(gameId, pts, isMemory, language)
                            },
                            onPurchasePagePack = { viewModel.purchasePagePack(language) }
                        )

                        AppDestination.FILES -> FilesAndSettingsScreen(
                            userDisplayName = userDisplayName,
                            userEmail = userEmail,
                            drawings = drawings,
                            pages = pages,
                            preferences = preferences,
                            onDeleteDrawing = { viewModel.deleteDrawing(it, language) },
                            onSetThemeMode = { mode -> scope.launch { preferencesRepository.setThemeMode(mode) } },
                            onSetLanguage = { lang -> scope.launch { preferencesRepository.setLanguage(lang) } },
                            onTogglePin = { enabled ->
                                if (enabled) {
                                    showPinSetupScreen = true
                                } else {
                                    scope.launch { preferencesRepository.disablePin() }
                                }
                            },
                            onChangePin = { showPinSetupScreen = true },
                            onSignOut = {
                                signOutFromApp(credentialManager, scope)
                            }
                        )
                    }
                }
            }
        }
    }

    if (showQuotaDialog) {
        AlertDialog(
            onDismissRequest = { viewModel.dismissQuotaDialog() },
            title = { Text(strings.quotaExhaustedTitle) },
            text = { Text(strings.quotaExhaustedBody) },
            confirmButton = {
                Button(onClick = {
                    viewModel.dismissQuotaDialog()
                    gamesInitialTab = 2
                    currentDestination = AppDestination.GAMES
                }) {
                    Text(strings.openPageShop)
                }
            },
            dismissButton = {
                TextButton(onClick = { viewModel.dismissQuotaDialog() }) {
                    Text(strings.cancelAction)
                }
            }
        )
    }
}
