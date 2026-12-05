package com.example

import android.app.Activity
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.data.firebase.UiState
import com.example.data.firebase.configureAppCheck
import com.example.data.local.LocalWorkspaceStore
import com.example.data.local.OFFLINE_LOCAL_USER_ID
import com.example.data.model.FolderModule
import com.example.data.preferences.AppThemeMode
import com.example.data.preferences.ThemePreferenceStore
import com.example.data.repository.AiAssistantRepository
import com.example.data.repository.LearningRepository
import com.example.data.repository.ProductivityRepository
import com.example.notifications.DhanProReminderManager
import com.example.ui.DhanProViewModel
import com.example.ui.auth.AuthScreen
import com.example.ui.auth.signOutUser
import com.example.ui.components.DhanProPage
import com.example.ui.components.DhanProShell
import com.example.ui.components.DhanProWelcomeNoticeDialog
import com.example.ui.components.ReminderSettingsDialog
import com.example.ui.screens.AiChatScreen
import com.example.ui.screens.CalendarScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.MindMapScreen
import com.example.ui.screens.NotesScreen
import com.example.ui.screens.RoadmapScreen
import com.example.ui.screens.ScheduleScreen
import com.example.ui.screens.WishTreeScreen
import com.example.ui.theme.DhanProTheme
import com.example.util.NetworkStatusMonitor
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.firestoreSettings
import com.google.firebase.firestore.persistentCacheSettings
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure App Check with launch intent before any UI or Firebase operations
        configureAppCheck(this, intent)
        DhanProReminderManager.ensureChannel(applicationContext)

        enableEdgeToEdge()
        setContent {
            val context = LocalContext.current
            val themeStore = remember(context) { ThemePreferenceStore(context.applicationContext) }
            val networkMonitor = remember(context) { NetworkStatusMonitor(context.applicationContext) }
            DisposableEffect(networkMonitor) {
                onDispose { networkMonitor.release() }
            }
            val themeMode by themeStore.themeModeFlow.collectAsStateWithLifecycle(initialValue = AppThemeMode.SYSTEM)
            val offlineModeEnabled by themeStore.offlineModeEnabledFlow.collectAsStateWithLifecycle(initialValue = false)
            val systemDark = isSystemInDarkTheme()
            val isDark = when (themeMode) {
                AppThemeMode.SYSTEM -> systemDark
                AppThemeMode.LIGHT -> false
                AppThemeMode.DARK -> true
            }
            val scope = rememberCoroutineScope()
            val view = LocalView.current
            if (!view.isInEditMode) {
                SideEffect {
                    val window = (view.context as? Activity)?.window
                    if (window != null) {
                        val insetsController = WindowCompat.getInsetsController(window, view)
                        insetsController.isAppearanceLightStatusBars = !isDark
                        insetsController.isAppearanceLightNavigationBars = !isDark
                    }
                }
            }

            DhanProTheme(darkTheme = isDark) {
                DhanProAppRoot(
                    themeStore = themeStore,
                    isOnlineFlow = networkMonitor.isOnline,
                    offlineModeEnabled = offlineModeEnabled,
                    onSetOfflineModeEnabled = { enabled ->
                        scope.launch { themeStore.setOfflineModeEnabled(enabled) }
                    },
                    themeMode = themeMode,
                    isDarkTheme = isDark,
                    onChangeThemeMode = { mode ->
                        scope.launch { themeStore.setThemeMode(mode) }
                    },
                    onQuickToggleTheme = {
                        val next = if (isDark) AppThemeMode.LIGHT else AppThemeMode.DARK
                        scope.launch { themeStore.setThemeMode(next) }
                    },
                )
            }
        }
    }
}

@Composable
private fun DhanProAppRoot(
    themeStore: ThemePreferenceStore,
    isOnlineFlow: StateFlow<Boolean>,
    offlineModeEnabled: Boolean,
    onSetOfflineModeEnabled: (Boolean) -> Unit,
    themeMode: AppThemeMode,
    isDarkTheme: Boolean,
    onChangeThemeMode: (AppThemeMode) -> Unit,
    onQuickToggleTheme: () -> Unit,
) {
    val context = LocalContext.current
    val auth = remember(context) {
        if (FirebaseApp.getApps(context).isNotEmpty()) Firebase.auth else null
    }
    var currentUser by remember(auth) { mutableStateOf(auth?.currentUser) }
    val isOnline by isOnlineFlow.collectAsStateWithLifecycle()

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

    val user = currentUser
    when {
        user != null -> {
            key(user.uid) {
                DhanProWorkspace(
                    currentUserId = user.uid,
                    userDisplayName = user.displayName ?: user.email?.substringBefore("@") ?: "Pengguna",
                    userEmail = user.email.orEmpty(),
                    themeStore = themeStore,
                    isOnlineFlow = isOnlineFlow,
                    isOfflineLocalMode = false,
                    onDisableOfflineLocalMode = { onSetOfflineModeEnabled(false) },
                    themeMode = themeMode,
                    isDarkTheme = isDarkTheme,
                    onChangeThemeMode = onChangeThemeMode,
                    onQuickToggleTheme = onQuickToggleTheme,
                )
            }
        }
        offlineModeEnabled -> {
            key(OFFLINE_LOCAL_USER_ID) {
                DhanProWorkspace(
                    currentUserId = OFFLINE_LOCAL_USER_ID,
                    userDisplayName = "Mode Offline",
                    userEmail = "",
                    themeStore = themeStore,
                    isOnlineFlow = isOnlineFlow,
                    isOfflineLocalMode = true,
                    onDisableOfflineLocalMode = { onSetOfflineModeEnabled(false) },
                    themeMode = themeMode,
                    isDarkTheme = isDarkTheme,
                    onChangeThemeMode = onChangeThemeMode,
                    onQuickToggleTheme = onQuickToggleTheme,
                )
            }
        }
        else -> {
            AuthScreen(
                isOnline = isOnline,
                isDarkTheme = isDarkTheme,
                onToggleTheme = onQuickToggleTheme,
                onAuthSuccess = {
                    onSetOfflineModeEnabled(false)
                    currentUser = auth?.currentUser
                },
                onEnterOfflineMode = { onSetOfflineModeEnabled(true) },
            )
        }
    }
}

@Composable
private fun DhanProWorkspace(
    currentUserId: String,
    userDisplayName: String,
    userEmail: String,
    themeStore: ThemePreferenceStore,
    isOnlineFlow: StateFlow<Boolean>,
    isOfflineLocalMode: Boolean,
    onDisableOfflineLocalMode: () -> Unit,
    themeMode: AppThemeMode,
    isDarkTheme: Boolean,
    onChangeThemeMode: (AppThemeMode) -> Unit,
    onQuickToggleTheme: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val isOnline by isOnlineFlow.collectAsStateWithLifecycle()

    val dailyReminderEnabled by themeStore.dailyReminderEnabledFlow.collectAsStateWithLifecycle(initialValue = false)
    val dailyReminderHour by themeStore.dailyReminderHourFlow.collectAsStateWithLifecycle(initialValue = 8)
    val dailyReminderMinute by themeStore.dailyReminderMinuteFlow.collectAsStateWithLifecycle(initialValue = 0)
    val reminderTodoIds by themeStore.reminderTodoIdsFlow.collectAsStateWithLifecycle(initialValue = emptySet())
    val hasSeenWelcomeNotice by themeStore.hasSeenWelcomeNoticeFlow.collectAsStateWithLifecycle(initialValue = null)

    var showReminderDialog by remember { mutableStateOf(false) }
    var showWelcomeDialog by remember { mutableStateOf(false) }

    val viewModel: DhanProViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val hasFirebase = FirebaseApp.getApps(app).isNotEmpty()
                val db = if (hasFirebase) {
                    val databaseId = app.getString(R.string.firestore_database_id)
                    FirebaseFirestore.getInstance(databaseId).apply {
                        try {
                            firestoreSettings = firestoreSettings {
                                setLocalCacheSettings(persistentCacheSettings {})
                            }
                        } catch (_: IllegalStateException) {
                            // Already configured for this Firestore instance
                        }
                    }
                } else {
                    null
                }
                val auth = if (hasFirebase) Firebase.auth else null
                val localStore = LocalWorkspaceStore(app.applicationContext)
                DhanProViewModel(
                    learningRepo = LearningRepository(db, auth, localStore) { isOnlineFlow.value },
                    productivityRepo = ProductivityRepository(db, auth, localStore) { isOnlineFlow.value },
                    aiRepo = AiAssistantRepository(db, auth, localStore),
                    currentUserId = currentUserId,
                    isOnline = isOnlineFlow,
                )
            }
        },
    )

    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: DhanProPage.DASHBOARD.route
    val currentPage = DhanProPage.entries.firstOrNull { it.route == currentRoute } ?: DhanProPage.DASHBOARD

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(viewModel) {
        viewModel.events.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    val roadmapFoldersState by viewModel.roadmapFolders.collectAsStateWithLifecycle()
    val mindMapFoldersState by viewModel.mindMapFolders.collectAsStateWithLifecycle()
    val noteFoldersState by viewModel.noteFolders.collectAsStateWithLifecycle()

    val roadmapsState by viewModel.roadmaps.collectAsStateWithLifecycle()
    val activeRoadmapId by viewModel.activeRoadmapId.collectAsStateWithLifecycle()
    val activeRoadmapNodesState by viewModel.activeRoadmapNodes.collectAsStateWithLifecycle()

    val mindMapsState by viewModel.mindMaps.collectAsStateWithLifecycle()
    val activeMindMapId by viewModel.activeMindMapId.collectAsStateWithLifecycle()
    val activeMindMapNodesState by viewModel.activeMindMapNodes.collectAsStateWithLifecycle()

    val notesState by viewModel.notes.collectAsStateWithLifecycle()
    val todosState by viewModel.todos.collectAsStateWithLifecycle()
    val logsState by viewModel.activityLogs.collectAsStateWithLifecycle()
    val wishesState by viewModel.wishes.collectAsStateWithLifecycle()

    val chatSessionsState by viewModel.chatSessions.collectAsStateWithLifecycle()
    val activeChatSessionId by viewModel.activeChatSessionId.collectAsStateWithLifecycle()
    val chatMessagesState by viewModel.activeChatMessages.collectAsStateWithLifecycle()
    val aiStreamState by viewModel.aiStreamState.collectAsStateWithLifecycle()
    val isConvertingRoadmap by viewModel.isConvertingRoadmap.collectAsStateWithLifecycle()

    fun navigateTo(page: DhanProPage) {
        navController.navigate(page.route) {
            popUpTo(DhanProPage.DASHBOARD.route) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    DhanProShell(
        currentPage = currentPage,
        userDisplayName = userDisplayName,
        userEmail = userEmail,
        isOnline = isOnline,
        isOfflineLocalMode = isOfflineLocalMode,
        themeMode = themeMode,
        isDarkTheme = isDarkTheme,
        hasActiveReminder = dailyReminderEnabled || reminderTodoIds.isNotEmpty(),
        onChangeThemeMode = onChangeThemeMode,
        onQuickToggleTheme = onQuickToggleTheme,
        onOpenReminders = { showReminderDialog = true },
        onOpenWelcomeNotice = { showWelcomeDialog = true },
        snackbarHostState = snackbarHostState,
        onNavigate = ::navigateTo,
        onSignOutOrSwitchToGoogle = {
            onDisableOfflineLocalMode()
            if (!isOfflineLocalMode) {
                signOutUser(credentialManager, scope)
            }
        },
    ) { isWideScreen ->
        NavHost(
            navController = navController,
            startDestination = DhanProPage.DASHBOARD.route,
        ) {
            composable(DhanProPage.DASHBOARD.route) {
                DashboardScreen(
                    userDisplayName = userDisplayName,
                    isWideScreen = isWideScreen,
                    todosState = todosState,
                    logsState = logsState,
                    roadmapsState = roadmapsState,
                    notesState = notesState,
                    onToggleTodo = viewModel::toggleTodoCompleted,
                    onAddActivityLog = viewModel::logStudyActivity,
                    onAddTodo = { title, dateKey, timeSlot, category, priority, mins ->
                        viewModel.createTodo(title, dateKey, timeSlot, category, priority, null, mins)
                    },
                    onNavigate = ::navigateTo,
                )
            }

            composable(DhanProPage.ROADMAP.route) {
                RoadmapScreen(
                    foldersState = roadmapFoldersState,
                    roadmapsState = roadmapsState,
                    activeRoadmapId = activeRoadmapId,
                    activeNodesState = activeRoadmapNodesState,
                    onSelectRoadmap = viewModel::selectRoadmap,
                    onCreateFolder = { name, hex -> viewModel.createFolder(FolderModule.ROADMAP, name, hex) },
                    onRenameFolder = { id, name -> viewModel.renameFolder(FolderModule.ROADMAP, id, name) },
                    onDeleteFolder = { id -> viewModel.deleteFolder(FolderModule.ROADMAP, id) },
                    onCreateRoadmap = { title, desc, folderId, targetDate ->
                        viewModel.createRoadmap(title, desc, folderId, targetDate, openAfter = true)
                    },
                    onMoveRoadmap = viewModel::moveRoadmapToFolder,
                    onDeleteRoadmap = viewModel::deleteRoadmap,
                    onAddNode = viewModel::addRoadmapNode,
                    onUpdateNode = viewModel::updateRoadmapNode,
                    onUpdateNodePosition = viewModel::updateRoadmapNodePosition,
                    onDeleteNode = viewModel::deleteRoadmapNode,
                    onAutoLayout = viewModel::autoLayoutRoadmap,
                )
            }

            composable(DhanProPage.MIND_MAP.route) {
                MindMapScreen(
                    foldersState = mindMapFoldersState,
                    mindMapsState = mindMapsState,
                    activeMindMapId = activeMindMapId,
                    activeNodesState = activeMindMapNodesState,
                    onSelectMindMap = viewModel::selectMindMap,
                    onCreateFolder = { name, hex -> viewModel.createFolder(FolderModule.MIND_MAP, name, hex) },
                    onRenameFolder = { id, name -> viewModel.renameFolder(FolderModule.MIND_MAP, id, name) },
                    onDeleteFolder = { id -> viewModel.deleteFolder(FolderModule.MIND_MAP, id) },
                    onCreateMindMap = { title, folderId, rootTopic ->
                        viewModel.createMindMap(title, folderId, rootTopic, openAfter = true)
                    },
                    onMoveMindMap = viewModel::moveMindMapToFolder,
                    onDeleteMindMap = viewModel::deleteMindMap,
                    onAddBranch = viewModel::addMindMapBranch,
                    onUpdateNode = viewModel::updateMindMapNode,
                    onUpdateNodePosition = viewModel::updateMindMapNodePosition,
                    onDeleteNode = viewModel::deleteMindMapNode,
                    onConvertToTodos = { nodes -> viewModel.convertMindMapBranchesToTodos(nodes) },
                )
            }

            composable(DhanProPage.AI_CHAT.route) {
                AiChatScreen(
                    isWideScreen = isWideScreen,
                    isOnline = isOnline,
                    sessionsState = chatSessionsState,
                    activeSessionId = activeChatSessionId,
                    messagesState = chatMessagesState,
                    streamState = aiStreamState,
                    isConvertingRoadmap = isConvertingRoadmap,
                    noteFolders = (noteFoldersState as? UiState.Success)?.data.orEmpty(),
                    roadmapFolders = (roadmapFoldersState as? UiState.Success)?.data.orEmpty(),
                    onSelectSession = viewModel::selectChatSession,
                    onNewSession = viewModel::startNewChatSession,
                    onDeleteSession = viewModel::deleteChatSession,
                    onSendMessage = viewModel::sendAiMessage,
                    onClearError = viewModel::clearAiError,
                    onSaveToNotes = viewModel::saveAiReplyToNotes,
                    onConvertToRoadmap = { content, title, folderId ->
                        viewModel.convertAiReplyToRoadmap(content, title, folderId) {
                            navigateTo(DhanProPage.ROADMAP)
                        }
                    },
                )
            }

            composable(DhanProPage.NOTES.route) {
                NotesScreen(
                    foldersState = noteFoldersState,
                    notesState = notesState,
                    onCreateFolder = { name, hex -> viewModel.createFolder(FolderModule.NOTE, name, hex) },
                    onRenameFolder = { id, name -> viewModel.renameFolder(FolderModule.NOTE, id, name) },
                    onDeleteFolder = { id -> viewModel.deleteFolder(FolderModule.NOTE, id) },
                    onSaveNote = viewModel::saveNote,
                    onTogglePin = viewModel::toggleNotePin,
                    onToggleChecklist = viewModel::toggleNoteChecklist,
                    onMoveNote = viewModel::moveNoteToFolder,
                    onDeleteNote = viewModel::deleteNote,
                    persistPhoto = viewModel::persistPickedPhoto,
                )
            }

            composable(DhanProPage.SCHEDULE.route) {
                ScheduleScreen(
                    todosState = todosState,
                    reminderTodoIds = reminderTodoIds,
                    onCreateTodo = { title, dateKey, timeSlot, category, priority, deadline, mins, enableReminder ->
                        viewModel.createTodo(title, dateKey, timeSlot, category, priority, deadline, mins) { newId ->
                            if (enableReminder) {
                                val scheduled = DhanProReminderManager.scheduleTaskReminder(
                                    context = context.applicationContext,
                                    todoId = newId,
                                    title = title,
                                    dateKey = dateKey,
                                    timeSlot = timeSlot,
                                )
                                scope.launch {
                                    if (scheduled) {
                                        themeStore.setTodoReminderEnabled(newId, true)
                                        snackbarHostState.showSnackbar("Pengingat jadwal diaktifkan ($timeSlot)")
                                    } else {
                                        snackbarHostState.showSnackbar("Slot waktu sudah lewat — aktifkan Pengingat Harian atau pilih jam mendatang.")
                                    }
                                }
                            }
                        }
                    },
                    onToggleTodo = { todoId, completed ->
                        viewModel.toggleTodoCompleted(todoId, completed)
                        if (completed) {
                            DhanProReminderManager.cancelTaskReminder(context.applicationContext, todoId)
                            scope.launch { themeStore.setTodoReminderEnabled(todoId, false) }
                        }
                    },
                    onToggleTodoReminder = { todo, enabled ->
                        if (enabled) {
                            val scheduled = DhanProReminderManager.scheduleTaskReminder(
                                context = context.applicationContext,
                                todoId = todo.id,
                                title = todo.title,
                                dateKey = todo.dateKey,
                                timeSlot = todo.timeSlot,
                            )
                            scope.launch {
                                if (scheduled) {
                                    themeStore.setTodoReminderEnabled(todo.id, true)
                                    snackbarHostState.showSnackbar("Pengingat aktif untuk '${todo.title}'")
                                } else {
                                    snackbarHostState.showSnackbar("Slot waktu '${todo.timeSlot}' pada ${todo.dateKey} sudah lewat.")
                                }
                            }
                        } else {
                            DhanProReminderManager.cancelTaskReminder(context.applicationContext, todo.id)
                            scope.launch {
                                themeStore.setTodoReminderEnabled(todo.id, false)
                                snackbarHostState.showSnackbar("Pengingat untuk '${todo.title}' dimatikan")
                            }
                        }
                    },
                    onOpenReminderSettings = { showReminderDialog = true },
                    onDeleteTodo = { todoId ->
                        DhanProReminderManager.cancelTaskReminder(context.applicationContext, todoId)
                        scope.launch { themeStore.setTodoReminderEnabled(todoId, false) }
                        viewModel.deleteTodo(todoId)
                    },
                )
            }

            composable(DhanProPage.CALENDAR.route) {
                CalendarScreen(
                    todosState = todosState,
                    roadmapsState = roadmapsState,
                    onToggleTodo = viewModel::toggleTodoCompleted,
                    onOpenRoadmap = { roadmapId ->
                        viewModel.selectRoadmap(roadmapId)
                        navigateTo(DhanProPage.ROADMAP)
                    },
                )
            }

            composable(DhanProPage.WISH_TREE.route) {
                WishTreeScreen(
                    wishesState = wishesState,
                    onCreateWish = viewModel::createWish,
                    onToggleAchieved = viewModel::toggleWishAchieved,
                    onAddReflection = viewModel::addWishReflection,
                    onDeleteWish = viewModel::deleteWish,
                )
            }
        }
    }

    if (showReminderDialog) {
        ReminderSettingsDialog(
            initialEnabled = dailyReminderEnabled,
            initialHour = dailyReminderHour,
            initialMinute = dailyReminderMinute,
            onDismiss = { showReminderDialog = false },
            onSave = { enabled, hour, minute ->
                showReminderDialog = false
                DhanProReminderManager.scheduleDailyReminder(
                    context = context.applicationContext,
                    enabled = enabled,
                    hour = hour,
                    minute = minute,
                )
                scope.launch {
                    themeStore.setDailyReminder(enabled, hour, minute)
                    val timeText = DhanProReminderManager.formatTime(hour, minute)
                    snackbarHostState.showSnackbar(
                        if (enabled) "Pengingat harian aktif pukul $timeText" else "Pengingat harian dimatikan"
                    )
                }
            },
        )
    }

    if (hasSeenWelcomeNotice == false || showWelcomeDialog) {
        DhanProWelcomeNoticeDialog(
            onDismiss = {
                showWelcomeDialog = false
                if (hasSeenWelcomeNotice == false) {
                    scope.launch { themeStore.setHasSeenWelcomeNotice(true) }
                }
            },
            onOpenReminders = { showReminderDialog = true },
        )
    }
}
