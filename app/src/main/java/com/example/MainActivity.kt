package com.example

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Inbox
import androidx.compose.material.icons.outlined.Send
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Inbox
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.auth.signOutUser
import com.example.data.AccentTheme
import com.example.data.AnonymousMessage
import com.example.data.AskDropRepository
import com.example.data.MessageStatus
import com.example.data.ReportTargetType
import com.example.data.ThemeMode
import com.example.data.UiState
import com.example.data.UserAccount
import com.example.data.safeEnum
import com.example.ui.components.CrisisSupportDialog
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.DropScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.InboxScreen
import com.example.ui.screens.NotificationsScreen
import com.example.ui.screens.OnboardingScreen
import com.example.ui.screens.PromptsScreen
import com.example.ui.screens.ReplyStudioScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.AskDropTheme
import com.example.ui.viewmodel.AskDropViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.callbackFlow

class MainActivity : ComponentActivity() {
    private val deepLinkHandle = MutableStateFlow<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        deepLinkHandle.value = extractHandleFromIntent(intent)
        setContent {
            val handle by deepLinkHandle.collectAsStateWithLifecycle()
            AskDropRoot(
                deepLinkHandle = handle,
                onClearDeepLink = { deepLinkHandle.value = null },
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        extractHandleFromIntent(intent)?.let { deepLinkHandle.value = it }
    }

    private fun extractHandleFromIntent(intent: Intent?): String? {
        val data = intent?.data ?: return null
        val rawHandle = when {
            data.scheme == BrandConfig.DEEP_LINK_SCHEME && data.host == BrandConfig.DEEP_LINK_HOST ->
                data.lastPathSegment
            BrandConfig.hasLiveWebDomain &&
                data.scheme == "https" &&
                data.host.equals(BrandConfig.LINK_DOMAIN, ignoreCase = true) &&
                data.pathSegments.firstOrNull() == BrandConfig.DEEP_LINK_HOST ->
                data.pathSegments.getOrNull(1)
            else -> null
        }
        return rawHandle?.trim()?.removePrefix("@")?.takeIf { it.isNotBlank() }
    }
}

private fun FirebaseAuth.authStateFlow(): Flow<FirebaseUser?> = callbackFlow {
    val listener = FirebaseAuth.AuthStateListener { auth -> trySend(auth.currentUser) }
    addAuthStateListener(listener)
    awaitClose { removeAuthStateListener(listener) }
}

private enum class MainTab(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
) {
    HOME("Home", Icons.Rounded.Home, Icons.Outlined.Home),
    INBOX("Inbox", Icons.Rounded.Inbox, Icons.Outlined.Inbox),
    DROP("Drop", Icons.Rounded.Send, Icons.Outlined.Send),
    DISCOVER("Discover", Icons.Rounded.AutoAwesome, Icons.Outlined.AutoAwesome),
}

private sealed interface SubScreen {
    data object None : SubScreen
    data class ReplyStudio(val message: AnonymousMessage) : SubScreen
    data object Notifications : SubScreen
    data object Settings : SubScreen
}

@Composable
fun AskDropRoot(
    deepLinkHandle: String?,
    onClearDeepLink: () -> Unit,
    auth: FirebaseAuth = Firebase.auth,
) {
    val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)
    val user = currentUser

    if (user == null) {
        AskDropTheme {
            AuthScreen(onAuthSuccess = {})
        }
    } else {
        key(user.uid) {
            AuthenticatedHost(
                currentUserId = user.uid,
                initialDisplayName = user.displayName ?: "",
                deepLinkHandle = deepLinkHandle,
                onClearDeepLink = onClearDeepLink,
            )
        }
    }
}

@Composable
private fun AuthenticatedHost(
    currentUserId: String,
    initialDisplayName: String,
    deepLinkHandle: String?,
    onClearDeepLink: () -> Unit,
) {
    val vm: AskDropViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) { "APPLICATION_KEY missing" }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                AskDropViewModel(AskDropRepository(db), currentUserId)
            }
        },
    )

    val accountState by vm.accountState.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    val messagesState by vm.messagesState.collectAsStateWithLifecycle()
    val instagramConnection by vm.instagramConnection.collectAsStateWithLifecycle()
    val instagramIdentities by vm.instagramIdentities.collectAsStateWithLifecycle()
    val replies by vm.replies.collectAsStateWithLifecycle()
    val notifications by vm.notifications.collectAsStateWithLifecycle()
    val reports by vm.reports.collectAsStateWithLifecycle()
    val blocks by vm.blocks.collectAsStateWithLifecycle()
    val activeProfiles by vm.activeProfiles.collectAsStateWithLifecycle()
    val publishedCards by vm.publishedCards.collectAsStateWithLifecycle()
    val prompts by vm.questionPrompts.collectAsStateWithLifecycle()
    val toastMessage by vm.toastMessage.collectAsStateWithLifecycle()
    val crisisAlert by vm.crisisAlertVisible.collectAsStateWithLifecycle()
    val isBusy by vm.isBusy.collectAsStateWithLifecycle()

    val themeMode = safeEnum(settings.themeMode, ThemeMode.SYSTEM)
    val accentTheme = safeEnum(settings.accentTheme, AccentTheme.ELECTRIC)

    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    LaunchedEffect(toastMessage) {
        val msg = toastMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        vm.clearMessage()
    }

    AskDropTheme(themeMode = themeMode, accentTheme = accentTheme) {
        if (crisisAlert) {
            CrisisSupportDialog(onDismiss = { vm.dismissCrisisAlert() })
        }

        when (val state = accountState) {
            is UiState.Loading -> {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            }
            is UiState.Error -> {
                OnboardingScreen(
                    viewModel = vm,
                    initialDisplayName = initialDisplayName,
                )
            }
            is UiState.Success -> {
                val account: UserAccount? = state.data
                if (account == null || !account.onboardingComplete) {
                    OnboardingScreen(
                        viewModel = vm,
                        initialDisplayName = initialDisplayName,
                    )
                } else {
                    MainAppShell(
                        account = account,
                        vm = vm,
                        messagesState = messagesState,
                        instagramConnection = instagramConnection,
                        instagramIdentities = instagramIdentities,
                        replies = replies,
                        notifications = notifications,
                        reports = reports,
                        blocks = blocks,
                        activeProfiles = activeProfiles,
                        publishedCards = publishedCards,
                        prompts = prompts,
                        settings = settings,
                        isBusy = isBusy,
                        snackbarHostState = snackbarHostState,
                        deepLinkHandle = deepLinkHandle,
                        onClearDeepLink = onClearDeepLink,
                        onSignOut = { signOutUser(credentialManager, scope) },
                        onDeleteAccount = {
                            vm.deleteAccount(account) {
                                signOutUser(credentialManager, scope)
                            }
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun MainAppShell(
    account: UserAccount,
    vm: AskDropViewModel,
    messagesState: UiState<List<AnonymousMessage>>,
    instagramConnection: com.example.data.InstagramConnection,
    instagramIdentities: Map<String, com.example.data.InstagramIdentity>,
    replies: List<com.example.data.ReplyCard>,
    notifications: List<com.example.data.NotificationItem>,
    reports: List<com.example.data.AbuseReport>,
    blocks: List<com.example.data.BlockedSource>,
    activeProfiles: List<com.example.data.PublicProfile>,
    publishedCards: List<com.example.data.PublishedCard>,
    prompts: List<com.example.data.QuestionPrompt>,
    settings: com.example.data.UserSettings,
    isBusy: Boolean,
    snackbarHostState: SnackbarHostState,
    deepLinkHandle: String?,
    onClearDeepLink: () -> Unit,
    onSignOut: () -> Unit,
    onDeleteAccount: () -> Unit,
) {
    var activeTab by remember { mutableStateOf(MainTab.HOME) }
    var subScreen by remember { mutableStateOf<SubScreen>(SubScreen.None) }
    var pendingDropHandle by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(deepLinkHandle) {
        if (!deepLinkHandle.isNullOrBlank()) {
            pendingDropHandle = deepLinkHandle
            subScreen = SubScreen.None
            activeTab = MainTab.DROP
            onClearDeepLink()
        }
    }

    val messagesList = (messagesState as? UiState.Success)?.data ?: emptyList()
    val unreadMessages = remember(messagesList) {
        messagesList.count { it.messageStatusEnum() == MessageStatus.UNREAD }
    }
    val unreadNotifs = remember(notifications) { notifications.count { !it.read } }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 700.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                if (!useRail && subScreen is SubScreen.None) {
                    NavigationBar {
                        MainTab.entries.forEach { tab ->
                            val selected = activeTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { activeTab = tab },
                                icon = {
                                    if (tab == MainTab.INBOX && unreadMessages > 0) {
                                        BadgedBox(badge = { Badge { Text(unreadMessages.coerceAtMost(99).toString()) } }) {
                                            Icon(if (selected) tab.selectedIcon else tab.unselectedIcon, contentDescription = tab.label)
                                        }
                                    } else {
                                        Icon(if (selected) tab.selectedIcon else tab.unselectedIcon, contentDescription = tab.label)
                                    }
                                },
                                label = { Text(tab.label) },
                            )
                        }
                    }
                }
            },
        ) { innerPadding ->
            Row(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
                if (useRail && subScreen is SubScreen.None) {
                    NavigationRail {
                        MainTab.entries.forEach { tab ->
                            val selected = activeTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { activeTab = tab },
                                icon = {
                                    if (tab == MainTab.INBOX && unreadMessages > 0) {
                                        BadgedBox(badge = { Badge { Text(unreadMessages.coerceAtMost(99).toString()) } }) {
                                            Icon(if (selected) tab.selectedIcon else tab.unselectedIcon, contentDescription = tab.label)
                                        }
                                    } else {
                                        Icon(if (selected) tab.selectedIcon else tab.unselectedIcon, contentDescription = tab.label)
                                    }
                                },
                                label = { Text(tab.label) },
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                    when (val sub = subScreen) {
                        is SubScreen.ReplyStudio -> {
                            val existingReply = replies.firstOrNull { it.messageId == sub.message.id }
                            ReplyStudioScreen(
                                account = account,
                                message = sub.message,
                                existingReply = existingReply,
                                defaultShowWatermark = settings.showWatermarkOnCards,
                                isBusy = isBusy,
                                onBack = { subScreen = SubScreen.None },
                                onSaveReply = { text, template, showId, showWm, publish, existingId, onSaved ->
                                    vm.saveReply(account, sub.message, text, template, showId, showWm, publish, existingId, onSaved)
                                },
                                onToast = vm::showMessage,
                            )
                        }
                        SubScreen.Notifications -> {
                            NotificationsScreen(
                                notifications = notifications,
                                onBack = { subScreen = SubScreen.None },
                                onMarkRead = { vm.markNotificationRead(it.id) },
                                onMarkAllRead = { vm.markAllNotificationsRead(notifications) },
                                onOpenInbox = {
                                    subScreen = SubScreen.None
                                    activeTab = MainTab.INBOX
                                },
                            )
                        }
                        SubScreen.Settings -> {
                            val context = LocalContext.current
                            SettingsScreen(
                                account = account,
                                settings = settings,
                                reports = reports,
                                blocks = blocks,
                                instagramConnection = instagramConnection,
                                isBusy = isBusy,
                                buildExportJson = {
                                    vm.repository.buildExportJson(account, settings, messagesList, replies, reports)
                                },
                                onBack = { subScreen = SubScreen.None },
                                onUpdateProfile = { name, bio, avatar, prompt ->
                                    vm.updateProfile(account, name, bio, avatar, prompt)
                                },
                                onChangeUsername = { vm.changeUsername(account, settings, it) },
                                onUpdateSettings = { vm.updateSettings(account, it) },
                                onConnectInstagram = {
                                    vm.startInstagramConnect { authUrl ->
                                        runCatching {
                                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(authUrl)))
                                        }.onFailure {
                                            vm.showMessage("Could not open browser for Instagram sign-in.")
                                        }
                                    }
                                },
                                onDisconnectInstagram = vm::disconnectInstagram,
                                onAppealReport = vm::appealReport,
                                onRemoveBlock = vm::removeBlock,
                                onOpenCrisisResources = vm::openCrisisAlert,
                                onSignOut = onSignOut,
                                onDeleteAccount = onDeleteAccount,
                                onToast = vm::showMessage,
                            )
                        }
                        SubScreen.None -> {
                            when (activeTab) {
                                MainTab.HOME -> HomeScreen(
                                    account = account,
                                    messages = messagesList,
                                    repliesCount = replies.size,
                                    unreadNotifications = unreadNotifs,
                                    onOpenInbox = { activeTab = MainTab.INBOX },
                                    onOpenDropSelf = {
                                        pendingDropHandle = account.username
                                        activeTab = MainTab.DROP
                                    },
                                    onOpenNotifications = { subScreen = SubScreen.Notifications },
                                    onOpenSettings = { subScreen = SubScreen.Settings },
                                    onOpenMessageReply = { msg ->
                                        vm.updateMessageStatus(msg.id, MessageStatus.READ)
                                        subScreen = SubScreen.ReplyStudio(msg)
                                    },
                                    onToast = vm::showMessage,
                                )
                                MainTab.INBOX -> InboxScreen(
                                    messagesState = messagesState,
                                    instagramIdentities = instagramIdentities,
                                    onReplyMessage = { subScreen = SubScreen.ReplyStudio(it) },
                                    onMarkRead = { vm.updateMessageStatus(it.id, MessageStatus.READ) },
                                    onToggleStar = vm::toggleMessageStar,
                                    onArchive = { vm.updateMessageStatus(it.id, MessageStatus.ARCHIVED) },
                                    onDelete = { vm.deleteMessage(it.id) },
                                    onReport = vm::submitReport,
                                    onBlockSource = vm::blockSourceFromMessage,
                                    onGoToDrop = {
                                        pendingDropHandle = account.username
                                        activeTab = MainTab.DROP
                                    },
                                )
                                MainTab.DROP -> DropScreen(
                                    currentAccount = account,
                                    activeProfiles = activeProfiles,
                                    initialHandle = pendingDropHandle,
                                    blockLinks = settings.blockLinksInMessages,
                                    isBusy = isBusy,
                                    onLookupProfile = vm::lookupProfile,
                                    onSendDrop = vm::sendAnonymousDrop,
                                    onReportProfile = { id, reason, details ->
                                        vm.submitReport(ReportTargetType.PROFILE, id, reason, details)
                                    },
                                    onClearInitialHandle = { pendingDropHandle = null },
                                )
                                MainTab.DISCOVER -> PromptsScreen(
                                    account = account,
                                    prompts = prompts,
                                    publishedCards = publishedCards,
                                    onPinPromptToProfile = { promptText ->
                                        vm.updateProfile(
                                            account = account,
                                            displayName = account.displayName,
                                            bio = account.bio,
                                            avatarPreset = account.avatarPreset,
                                            promptText = promptText,
                                        )
                                    },
                                    onDeletePublishedCard = vm::deletePublishedCard,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
