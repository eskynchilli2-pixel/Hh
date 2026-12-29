package com.example

import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.SmartToy
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SmartToy
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.core.AppPreferences
import com.example.core.NetworkMonitor
import com.example.core.SpeechManager
import com.example.core.VoiceCatalog
import com.example.core.configureAppCheck
import com.example.data.FirestoreRepository
import com.example.data.NexusAiEngine
import com.example.ui.auth.AuthScreen
import com.example.ui.auth.signOutUser
import com.example.ui.bots.BotsScreen
import com.example.ui.bots.BotsViewModel
import com.example.ui.chat.ChatScreen
import com.example.ui.chat.ChatViewModel
import com.example.ui.components.DrawerSection
import com.example.ui.components.NexusDrawerContent
import com.example.ui.components.ThemePickerSheet
import com.example.ui.components.VoicePickerSheet
import com.example.ui.settings.SettingsSheet
import com.example.ui.studio.StudioScreen
import com.example.ui.studio.StudioViewModel
import com.example.ui.theme.NexusAITheme
import com.example.ui.theme.ThemeCatalog
import kotlinx.coroutines.launch
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

private enum class RootTab(
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String,
) {
    CHAT(R.string.tab_chat, Icons.Rounded.ChatBubble, Icons.Outlined.ChatBubbleOutline, "nav_chat"),
    STUDIO(R.string.tab_studio, Icons.Rounded.AutoAwesome, Icons.Outlined.AutoAwesome, "nav_studio"),
    BOTS(R.string.tab_bots, Icons.Rounded.SmartToy, Icons.Outlined.SmartToy, "nav_bots"),
}

class MainActivity : ComponentActivity() {
    private val assistLaunchTrigger = mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure Firebase App Check with launch intent BEFORE UI, ViewModels, or Firebase ops.
        configureAppCheck(this, intent)

        if (isVoiceAssistIntent(intent)) {
            assistLaunchTrigger.intValue++
        }

        enableEdgeToEdge()

        setContent {
            AppRoot(assistTrigger = assistLaunchTrigger.intValue)
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (isVoiceAssistIntent(intent)) {
            assistLaunchTrigger.intValue++
        }
    }

    private fun isVoiceAssistIntent(intent: Intent?): Boolean =
        intent?.action == Intent.ACTION_ASSIST || intent?.action == Intent.ACTION_VOICE_COMMAND
}

@Composable
private fun AppRoot(assistTrigger: Int = 0) {
    var currentUser by remember { mutableStateOf<FirebaseUser?>(Firebase.auth.currentUser) }
    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        NexusAITheme(darkTheme = true) {
            AuthScreen(
                onAuthSuccess = { currentUser = Firebase.auth.currentUser },
            )
        }
    } else {
        key(user.uid) {
            AuthenticatedNexusApp(
                currentUserId = user.uid,
                userDisplayName = user.displayName ?: "Creator",
                userEmail = user.email.orEmpty(),
                assistTrigger = assistTrigger,
            )
        }
    }
}

@Composable
private fun AuthenticatedNexusApp(
    currentUserId: String,
    userDisplayName: String,
    userEmail: String,
    assistTrigger: Int = 0,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val aiEngine = remember { NexusAiEngine() }
    val networkMonitor = remember(context) { NetworkMonitor(context) }
    val appPreferences = remember(context) { AppPreferences(context) }

    val chatViewModel: ChatViewModel = viewModel(
        key = "chat_$currentUserId",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val db = FirebaseFirestore.getInstance(app.getString(R.string.firestore_database_id))
                val repo = FirestoreRepository(db)
                ChatViewModel(repo, aiEngine, networkMonitor, appPreferences, currentUserId, userDisplayName)
            }
        },
    )

    val speechManager = remember(context, aiEngine, chatViewModel) {
        SpeechManager(
            context = context,
            aiVoiceProvider = { text, voice, lang ->
                aiEngine.synthesizeSpeech(text, voice, lang)
            },
            isCloudAllowed = {
                networkMonitor.isCurrentlyOnline() && !chatViewModel.manualOfflineMode.value
            },
        )
    }
    DisposableEffect(speechManager) {
        onDispose { speechManager.release() }
    }

    val studioViewModel: StudioViewModel = viewModel(
        key = "studio_$currentUserId",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val db = FirebaseFirestore.getInstance(app.getString(R.string.firestore_database_id))
                val repo = FirestoreRepository(db)
                StudioViewModel(repo, aiEngine, networkMonitor, appPreferences, currentUserId)
            }
        },
    )

    val botsViewModel: BotsViewModel = viewModel(
        key = "bots_$currentUserId",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val db = FirebaseFirestore.getInstance(app.getString(R.string.firestore_database_id))
                val repo = FirestoreRepository(db)
                BotsViewModel(repo, currentUserId)
            }
        },
    )

    val account by chatViewModel.account.collectAsStateWithLifecycle()
    val chatUiState by chatViewModel.uiState.collectAsStateWithLifecycle()
    val threads by chatViewModel.threads.collectAsStateWithLifecycle()
    val isOnline by chatViewModel.isOnline.collectAsStateWithLifecycle()
    val manualOfflineMode by chatViewModel.manualOfflineMode.collectAsStateWithLifecycle()
    val deviceHasNetwork by chatViewModel.deviceHasNetwork.collectAsStateWithLifecycle()
    val selectedVoiceId by chatViewModel.selectedVoiceId.collectAsStateWithLifecycle()
    val autoReadAloud by chatViewModel.autoReadAloud.collectAsStateWithLifecycle()
    val themeAccentArgb by chatViewModel.themeAccentArgb.collectAsStateWithLifecycle()
    val selectedVoice = remember(selectedVoiceId) { VoiceCatalog.byId(selectedVoiceId) }
    val isSpeaking by speechManager.speakingState.collectAsStateWithLifecycle()
    val isLoadingVoice by speechManager.loadingVoiceState.collectAsStateWithLifecycle()
    val activeSpeakingId by speechManager.activeSpeakingId.collectAsStateWithLifecycle()
    val voiceSource by speechManager.voiceSource.collectAsStateWithLifecycle()
    val voiceWarning by speechManager.voiceWarning.collectAsStateWithLifecycle()
    val darkMode = account?.darkModeEnabled ?: true

    var activeTab by remember { mutableStateOf(RootTab.CHAT) }
    var showSettings by remember { mutableStateOf(false) }
    var showVoicePicker by remember { mutableStateOf(false) }
    var showThemePicker by remember { mutableStateOf(false) }
    var voiceRequestToken by remember(assistTrigger) { mutableIntStateOf(assistTrigger) }
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)

    if (drawerState.isOpen) {
        BackHandler {
            scope.launch { drawerState.close() }
        }
    } else if (activeTab != RootTab.CHAT) {
        BackHandler { activeTab = RootTab.CHAT }
    }

    val activeDrawerSection = when (activeTab) {
        RootTab.CHAT -> DrawerSection.CHAT
        RootTab.STUDIO -> DrawerSection.STUDIO
        RootTab.BOTS -> DrawerSection.BOTS
    }

    NexusAITheme(
        darkTheme = darkMode,
        accentColor = ThemeCatalog.colorFromArgb(themeAccentArgb),
    ) {
        ModalNavigationDrawer(
            drawerState = drawerState,
            drawerContent = {
                NexusDrawerContent(
                    userDisplayName = userDisplayName,
                    userEmail = userEmail,
                    account = account,
                    threads = threads,
                    activeThreadId = chatUiState.activeThreadId,
                    activeSection = activeDrawerSection,
                    isOnline = isOnline,
                    manualOfflineMode = manualOfflineMode,
                    darkMode = darkMode,
                    autoReadAloud = autoReadAloud,
                    selectedVoiceName = "${selectedVoice.name} (${selectedVoice.gender.label})",
                    onNewChat = {
                        chatViewModel.startNewChat()
                        activeTab = RootTab.CHAT
                    },
                    onSelectSection = { section ->
                        activeTab = when (section) {
                            DrawerSection.CHAT -> RootTab.CHAT
                            DrawerSection.STUDIO -> RootTab.STUDIO
                            DrawerSection.BOTS -> RootTab.BOTS
                        }
                    },
                    onOpenVoiceMode = {
                        activeTab = RootTab.CHAT
                        voiceRequestToken++
                    },
                    onOpenVoicePicker = { showVoicePicker = true },
                    onOpenThemePicker = { showThemePicker = true },
                    onSelectThread = { thread ->
                        chatViewModel.openThread(thread)
                        activeTab = RootTab.CHAT
                    },
                    onDeleteThread = chatViewModel::deleteThread,
                    onToggleOfflineMode = chatViewModel::setOfflineMode,
                    onToggleDarkMode = chatViewModel::toggleDarkMode,
                    onToggleAutoReadAloud = chatViewModel::setAutoReadAloud,
                    onOpenProfileSettings = { showSettings = true },
                    onCloseDrawer = { scope.launch { drawerState.close() } },
                )
            },
        ) {
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val useRail = maxWidth >= 600.dp

                if (useRail) {
                    Scaffold(
                        contentWindowInsets = WindowInsets.safeDrawing,
                        containerColor = MaterialTheme.colorScheme.background,
                    ) { innerPadding ->
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(innerPadding),
                        ) {
                            NavigationRail(
                                containerColor = MaterialTheme.colorScheme.surface,
                                modifier = Modifier.fillMaxHeight(),
                            ) {
                                Spacer(modifier = Modifier.weight(1f))
                                RootTab.entries.forEach { tab ->
                                    val selected = activeTab == tab
                                    NavigationRailItem(
                                        selected = selected,
                                        onClick = { activeTab = tab },
                                        icon = {
                                            Icon(
                                                imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                contentDescription = stringResource(tab.labelRes),
                                            )
                                        },
                                        label = { Text(stringResource(tab.labelRes)) },
                                        modifier = Modifier.testTag(tab.testTag),
                                    )
                                }
                                Spacer(modifier = Modifier.weight(1f))
                                IconButton(
                                    onClick = { showSettings = true },
                                    modifier = Modifier.padding(bottom = 12.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Settings,
                                        contentDescription = "Settings",
                                    )
                                }
                            }

                            Box(modifier = Modifier.weight(1f)) {
                                TabContent(
                                    activeTab = activeTab,
                                    userDisplayName = userDisplayName,
                                    voiceRequestToken = voiceRequestToken,
                                    chatViewModel = chatViewModel,
                                    studioViewModel = studioViewModel,
                                    botsViewModel = botsViewModel,
                                    speechManager = speechManager,
                                    selectedVoice = selectedVoice,
                                    onOpenDrawer = { scope.launch { drawerState.open() } },
                                    onOpenSettings = { showSettings = true },
                                    onOpenVoicePicker = { showVoicePicker = true },
                                    onOpenThemePicker = { showThemePicker = true },
                                    onNavigateToChat = { activeTab = RootTab.CHAT },
                                    onNavigateToStudio = { activeTab = RootTab.STUDIO },
                                    onNavigateToBots = { activeTab = RootTab.BOTS },
                                )
                            }
                        }
                    }
                } else {
                    Scaffold(
                        contentWindowInsets = WindowInsets.safeDrawing,
                        containerColor = MaterialTheme.colorScheme.background,
                        bottomBar = {
                            NavigationBar(
                                containerColor = MaterialTheme.colorScheme.surface,
                                modifier = Modifier.navigationBarsPadding(),
                            ) {
                                RootTab.entries.forEach { tab ->
                                    val selected = activeTab == tab
                                    NavigationBarItem(
                                        selected = selected,
                                        onClick = { activeTab = tab },
                                        icon = {
                                            Icon(
                                                imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                contentDescription = stringResource(tab.labelRes),
                                            )
                                        },
                                        label = { Text(stringResource(tab.labelRes)) },
                                        modifier = Modifier.testTag(tab.testTag),
                                    )
                                }
                            }
                        },
                    ) { innerPadding ->
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(innerPadding),
                        ) {
                            TabContent(
                                activeTab = activeTab,
                                userDisplayName = userDisplayName,
                                voiceRequestToken = voiceRequestToken,
                                chatViewModel = chatViewModel,
                                studioViewModel = studioViewModel,
                                botsViewModel = botsViewModel,
                                speechManager = speechManager,
                                selectedVoice = selectedVoice,
                                onOpenDrawer = { scope.launch { drawerState.open() } },
                                onOpenSettings = { showSettings = true },
                                onOpenVoicePicker = { showVoicePicker = true },
                                onOpenThemePicker = { showThemePicker = true },
                                onNavigateToChat = { activeTab = RootTab.CHAT },
                                onNavigateToStudio = { activeTab = RootTab.STUDIO },
                                onNavigateToBots = { activeTab = RootTab.BOTS },
                            )
                        }
                    }
                }
            }
        }

        if (showSettings) {
            SettingsSheet(
                userDisplayName = userDisplayName,
                userEmail = userEmail,
                account = account,
                online = isOnline,
                manualOfflineMode = manualOfflineMode,
                deviceHasNetwork = deviceHasNetwork,
                darkMode = darkMode,
                humanTone = chatUiState.humanTone,
                autoReadAloud = autoReadAloud,
                selectedLanguage = chatUiState.selectedLanguage,
                selectedVoiceName = "${selectedVoice.name} (${selectedVoice.gender.label})",
                onToggleOfflineMode = chatViewModel::setOfflineMode,
                onToggleDarkMode = chatViewModel::toggleDarkMode,
                onToggleHumanTone = chatViewModel::toggleHumanTone,
                onToggleAutoReadAloud = chatViewModel::setAutoReadAloud,
                onSelectLanguage = chatViewModel::selectLanguage,
                onOpenThemePicker = { showThemePicker = true },
                onOpenVoicePicker = { showVoicePicker = true },
                onOpenSystemAssistantSettings = {
                    val assistIntent = Intent(Settings.ACTION_VOICE_INPUT_SETTINGS)
                    runCatching { context.startActivity(assistIntent) }
                        .onFailure {
                            runCatching { context.startActivity(Intent(Settings.ACTION_SETTINGS)) }
                        }
                },
                onSignOut = {
                    showSettings = false
                    signOutUser(credentialManager, scope)
                },
                onDismiss = { showSettings = false },
            )
        }

        if (showThemePicker) {
            ThemePickerSheet(
                currentAccentArgb = themeAccentArgb,
                onSelectAccentArgb = chatViewModel::setThemeAccentArgb,
                onDismiss = { showThemePicker = false },
            )
        }

        if (showVoicePicker) {
            VoicePickerSheet(
                selectedVoiceId = selectedVoiceId,
                activeSpeakingId = activeSpeakingId,
                isSpeaking = isSpeaking,
                isLoadingVoice = isLoadingVoice,
                isOnline = isOnline,
                voiceSource = voiceSource,
                voiceWarning = voiceWarning,
                onSelectVoice = { voice ->
                    chatViewModel.selectVoice(voice)
                },
                onPreviewVoice = { voice ->
                    speechManager.speak(
                        text = voice.sampleLine,
                        voice = voice,
                        itemId = "preview_${voice.id}",
                        cacheKey = "preview_${voice.id}",
                    )
                },
                onStopPreview = { speechManager.stopSpeaking() },
                onDismiss = {
                    speechManager.clearError()
                    showVoicePicker = false
                },
            )
        }
    }
}

@Composable
private fun TabContent(
    activeTab: RootTab,
    userDisplayName: String,
    voiceRequestToken: Int,
    chatViewModel: ChatViewModel,
    studioViewModel: StudioViewModel,
    botsViewModel: BotsViewModel,
    speechManager: SpeechManager,
    selectedVoice: com.example.core.VoiceProfile,
    onOpenDrawer: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenVoicePicker: () -> Unit,
    onOpenThemePicker: () -> Unit,
    onNavigateToChat: () -> Unit,
    onNavigateToStudio: () -> Unit,
    onNavigateToBots: () -> Unit,
) {
    AnimatedContent(
        targetState = activeTab,
        transitionSpec = {
            fadeIn(tween(220)) togetherWith fadeOut(tween(160))
        },
        label = "tabTransition",
    ) { tab ->
        when (tab) {
            RootTab.CHAT -> ChatScreen(
                viewModel = chatViewModel,
                speechManager = speechManager,
                userDisplayName = userDisplayName,
                onOpenDrawer = onOpenDrawer,
                onOpenSettings = onOpenSettings,
                onOpenStudio = onNavigateToStudio,
                onOpenBots = onNavigateToBots,
                onOpenVoicePicker = onOpenVoicePicker,
                onOpenThemePicker = onOpenThemePicker,
                voiceRequestToken = voiceRequestToken,
            )
            RootTab.STUDIO -> StudioScreen(
                viewModel = studioViewModel,
                speechManager = speechManager,
                selectedVoice = selectedVoice,
                onGoOnline = { chatViewModel.setOfflineMode(false) },
            )
            RootTab.BOTS -> BotsScreen(
                viewModel = botsViewModel,
                onChatWithBot = { persona ->
                    chatViewModel.startNewChat(persona)
                    onNavigateToChat()
                },
            )
        }
    }
}
