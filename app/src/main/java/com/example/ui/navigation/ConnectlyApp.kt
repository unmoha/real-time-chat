package com.example.ui.navigation

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.Hub
import androidx.compose.material.icons.outlined.People
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.Person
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
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.R
import com.example.data.local.ConnectlyDatabase
import com.example.data.local.ThemePreferences
import com.example.data.model.CallStatus
import com.example.data.model.CallType
import com.example.data.remote.UiState
import com.example.data.repository.CallRepository
import com.example.data.repository.ChatRepository
import com.example.data.repository.UserRepository
import com.example.rtc.RtcCallController
import com.example.ui.ConnectlyViewModel
import com.example.ui.auth.AuthScreen
import com.example.ui.auth.signOutFromConnectly
import com.example.ui.calls.ActiveCallScreen
import com.example.ui.calls.CallsScreen
import com.example.ui.chats.ChatsScreen
import com.example.ui.communities.CommunitiesScreen
import com.example.ui.communities.CreateSpaceDialog
import com.example.ui.components.IncomingCallBanner
import com.example.ui.contacts.ContactsScreen
import com.example.ui.conversation.ConversationInfoScreen
import com.example.ui.conversation.ConversationScreen
import com.example.ui.monetization.ConnectlyPlusScreen
import com.example.ui.profile.ProfileScreen
import com.example.ui.search.GlobalSearchScreen
import com.example.ui.theme.ConnectlyTheme
import com.example.ui.theme.ThemeMode
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch

enum class MainTab(
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String,
) {
    CHATS(R.string.nav_chats, Icons.Rounded.Forum, Icons.Outlined.Forum, "tab_chats"),
    CONTACTS(R.string.nav_contacts, Icons.Rounded.People, Icons.Outlined.People, "tab_contacts"),
    COMMUNITIES(R.string.nav_communities, Icons.Rounded.Hub, Icons.Outlined.Hub, "tab_communities"),
    CALLS(R.string.nav_calls, Icons.Rounded.Call, Icons.Outlined.Call, "tab_calls"),
    PROFILE(R.string.nav_profile, Icons.Rounded.Person, Icons.Outlined.Person, "tab_profile"),
}

@Composable
fun ConnectlyAppRoot() {
    val context = LocalContext.current
    val prefs = remember(context) { ThemePreferences(context) }
    val themeMode by prefs.themeMode.collectAsStateWithLifecycle(initialValue = ThemeMode.DARK)
    val dynamicColor by prefs.dynamicColor.collectAsStateWithLifecycle(initialValue = false)

    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth -> currentUser = auth.currentUser }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    ConnectlyTheme(themeMode = themeMode, dynamicColor = dynamicColor) {
        val user = currentUser
        if (user == null) {
            AuthScreen(onAuthSuccess = { currentUser = Firebase.auth.currentUser })
        } else {
            key(user.uid) {
                AuthenticatedConnectlyShell(
                    firebaseUser = user,
                    themePrefs = prefs,
                    themeMode = themeMode,
                    dynamicColor = dynamicColor,
                )
            }
        }
    }
}

@Composable
private fun AuthenticatedConnectlyShell(
    firebaseUser: FirebaseUser,
    themePrefs: ThemePreferences,
    themeMode: ThemeMode,
    dynamicColor: Boolean,
) {
    val uid = firebaseUser.uid
    val vm: ConnectlyViewModel = viewModel(
        key = uid,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) { "APPLICATION_KEY missing" }
                val db = FirebaseFirestore.getInstance(app.getString(R.string.firestore_database_id))
                val dao = ConnectlyDatabase.getInstance(app).pendingMessageDao()
                ConnectlyViewModel(
                    userRepo = UserRepository(db, uid),
                    chatRepo = ChatRepository(db, dao, uid),
                    callRepo = CallRepository(db, uid),
                    currentUserId = uid,
                    firebaseUser = firebaseUser,
                )
            }
        },
    )

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val rtcController = remember(context) { RtcCallController(context) }
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(vm) {
        vm.toastMessage.collect { msg -> snackbarHostState.showSnackbar(msg) }
    }

    var selectedTab by remember { mutableStateOf(MainTab.CHATS) }
    var showCreateSpace by remember { mutableStateOf(false) }

    val conversationsState by vm.conversations.collectAsStateWithLifecycle()
    val publicChannelsState by vm.publicChannels.collectAsStateWithLifecycle()
    val publicCommunitiesState by vm.publicCommunities.collectAsStateWithLifecycle()
    val profilesState by vm.discoverableProfiles.collectAsStateWithLifecycle()
    val contactsState by vm.contacts.collectAsStateWithLifecycle()
    val privateUserState by vm.privateUser.collectAsStateWithLifecycle()
    val savedMessagesState by vm.savedMessages.collectAsStateWithLifecycle()
    val storiesState by vm.stories.collectAsStateWithLifecycle()
    val callHistoryState by vm.callHistory.collectAsStateWithLifecycle()
    val chatPrefs by vm.chatPreferences.collectAsStateWithLifecycle()
    val selectedFolder by vm.selectedFolder.collectAsStateWithLifecycle()
    val peerNameMap by vm.peerNameMap.collectAsStateWithLifecycle()
    val billingEntitlement by vm.billingEntitlement.collectAsStateWithLifecycle()

    val autoDownload by themePrefs.autoDownloadMedia.collectAsStateWithLifecycle(initialValue = true)
    val msgNotifs by themePrefs.messageNotifications.collectAsStateWithLifecycle(initialValue = true)
    val callNotifs by themePrefs.callNotifications.collectAsStateWithLifecycle(initialValue = true)

    val incomingRingingCall = remember(callHistoryState, uid) {
        (callHistoryState as? UiState.Success)?.data
            ?.firstOrNull { it.statusEnum == CallStatus.RINGING && it.callerUid != uid }
    }

    NavHost(navController = navController, startDestination = "main") {
        composable("main") {
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val useRail = maxWidth >= 600.dp
                Scaffold(
                    snackbarHost = { SnackbarHost(snackbarHostState) },
                    bottomBar = {
                        if (!useRail) {
                            NavigationBar {
                                MainTab.entries.forEach { tab ->
                                    val selected = selectedTab == tab
                                    NavigationBarItem(
                                        selected = selected,
                                        onClick = { selectedTab = tab },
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
                        }
                    },
                ) { innerPadding ->
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding),
                    ) {
                        if (useRail) {
                            NavigationRail {
                                MainTab.entries.forEach { tab ->
                                    val selected = selectedTab == tab
                                    NavigationRailItem(
                                        selected = selected,
                                        onClick = { selectedTab = tab },
                                        icon = {
                                            Icon(
                                                imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                contentDescription = stringResource(tab.labelRes),
                                            )
                                        },
                                        label = { Text(stringResource(tab.labelRes)) },
                                    )
                                }
                            }
                        }

                        androidx.compose.foundation.layout.Column(modifier = Modifier.weight(1f)) {
                            if (incomingRingingCall != null) {
                                IncomingCallBanner(
                                    call = incomingRingingCall,
                                    onAccept = {
                                        vm.updateCallStatus(incomingRingingCall.id, CallStatus.ACCEPTED)
                                        navController.navigate("call/${incomingRingingCall.id}")
                                    },
                                    onReject = {
                                        vm.updateCallStatus(incomingRingingCall.id, CallStatus.REJECTED)
                                    },
                                    onOpen = {
                                        navController.navigate("call/${incomingRingingCall.id}")
                                    },
                                )
                            }

                            when (selectedTab) {
                                MainTab.CHATS -> ChatsScreen(
                                    conversationsState = conversationsState,
                                    storiesState = storiesState,
                                    preferences = chatPrefs,
                                    peerNameMap = peerNameMap,
                                    selectedFolder = selectedFolder,
                                    currentUserId = uid,
                                    onFolderSelected = vm::setFolder,
                                    onOpenConversation = { id -> navController.navigate("conversation/$id") },
                                    onOpenSavedMessages = {
                                        vm.openSavedMessages { id -> navController.navigate("conversation/$id") }
                                    },
                                    onOpenSearch = { navController.navigate("search") },
                                    onOpenNewSpaceDialog = { showCreateSpace = true },
                                    onPublishStory = vm::publishStory,
                                    onStoryViewed = vm::markStoryViewed,
                                )

                                MainTab.CONTACTS -> ContactsScreen(
                                    contactsState = contactsState,
                                    profilesState = profilesState,
                                    blockedUids = (privateUserState as? UiState.Success)?.data?.blockedUids.orEmpty(),
                                    onStartChat = { peer ->
                                        vm.openDirectChat(peer) { id -> navController.navigate("conversation/$id") }
                                    },
                                    onCallUser = { peer ->
                                        vm.startCall(
                                            calleeUid = peer.uid,
                                            calleeName = peer.displayName,
                                            conversationId = null,
                                            callType = CallType.AUDIO,
                                            onCallCreated = { callId -> navController.navigate("call/$callId") },
                                        )
                                    },
                                    onSaveContact = vm::saveContact,
                                    onRemoveContact = vm::removeContact,
                                    onToggleBlock = vm::toggleBlockUser,
                                )

                                MainTab.COMMUNITIES -> CommunitiesScreen(
                                    conversationsState = conversationsState,
                                    publicChannelsState = publicChannelsState,
                                    publicCommunitiesState = publicCommunitiesState,
                                    currentUserId = uid,
                                    onOpenConversation = { id -> navController.navigate("conversation/$id") },
                                    onToggleSubscribe = vm::toggleChannelMembership,
                                    onCreateSpace = { kind, title, desc, isPublic ->
                                        vm.createSpace(kind, title, desc, isPublic, emptyList()) { id ->
                                            navController.navigate("conversation/$id")
                                        }
                                    },
                                    onJoinByInviteCode = { code ->
                                        vm.joinByInviteCode(code) { id ->
                                            navController.navigate("conversation/$id")
                                        }
                                    },
                                )

                                MainTab.CALLS -> CallsScreen(
                                    callsState = callHistoryState,
                                    currentUserId = uid,
                                    rtcStatus = rtcController.transportStatus,
                                    onRedial = { record ->
                                        val peerUid = if (record.callerUid == uid) record.calleeUid else record.callerUid
                                        val peerName = if (record.callerUid == uid) record.calleeName else record.callerName
                                        vm.startCall(
                                            calleeUid = peerUid,
                                            calleeName = peerName,
                                            conversationId = record.conversationId.ifBlank { null },
                                            callType = record.callTypeEnum,
                                            onCallCreated = { id -> navController.navigate("call/$id") },
                                        )
                                    },
                                    onOpenCall = { id -> navController.navigate("call/$id") },
                                )

                                MainTab.PROFILE -> ProfileScreen(
                                    privateUserState = privateUserState,
                                    savedMessagesState = savedMessagesState,
                                    billingEntitlement = billingEntitlement,
                                    themeMode = themeMode,
                                    dynamicColor = dynamicColor,
                                    autoDownloadMedia = autoDownload,
                                    messageNotifications = msgNotifs,
                                    callNotifications = callNotifs,
                                    onUpdateProfile = vm::updateProfile,
                                    onUpdatePrivacy = vm::updatePrivacy,
                                    onSetOnlineState = vm::setOnlineState,
                                    onDeleteSavedMessage = vm::deleteSavedMessage,
                                    onOpenPlus = { navController.navigate("plus") },
                                    onThemeModeChanged = { m -> scope.launch { themePrefs.setThemeMode(m) } },
                                    onDynamicColorChanged = { e -> scope.launch { themePrefs.setDynamicColor(e) } },
                                    onAutoDownloadChanged = { e -> scope.launch { themePrefs.setAutoDownloadMedia(e) } },
                                    onMessageNotifChanged = { e -> scope.launch { themePrefs.setMessageNotifications(e) } },
                                    onCallNotifChanged = { e -> scope.launch { themePrefs.setCallNotifications(e) } },
                                    onOpenSavedMessages = {
                                        vm.openSavedMessages { id -> navController.navigate("conversation/$id") }
                                    },
                                    onSignOut = {
                                        vm.goOffline()
                                        signOutFromConnectly(credentialManager, scope)
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }

        composable("search") {
            GlobalSearchScreen(
                conversations = (conversationsState as? UiState.Success)?.data.orEmpty(),
                publicChannels = (publicChannelsState as? UiState.Success)?.data.orEmpty(),
                profiles = (profilesState as? UiState.Success)?.data.orEmpty(),
                currentUserId = uid,
                peerNameMap = peerNameMap,
                onBack = { navController.popBackStack() },
                onOpenConversation = { id ->
                    navController.popBackStack()
                    navController.navigate("conversation/$id")
                },
                onOpenProfile = { peer ->
                    vm.openDirectChat(peer) { id ->
                        navController.popBackStack()
                        navController.navigate("conversation/$id")
                    }
                },
            )
        }

        composable(
            route = "conversation/{conversationId}",
            arguments = listOf(navArgument("conversationId") { type = NavType.StringType }),
        ) { entry ->
            val convId = entry.arguments?.getString("conversationId").orEmpty()
            ConversationScreen(
                conversationId = convId,
                viewModel = vm,
                onBack = { navController.popBackStack() },
                onStartCall = { callId -> navController.navigate("call/$callId") },
                onOpenInfo = { id -> navController.navigate("conversationInfo/$id") },
            )
        }

        composable(
            route = "conversationInfo/{conversationId}",
            arguments = listOf(navArgument("conversationId") { type = NavType.StringType }),
        ) { entry ->
            val convId = entry.arguments?.getString("conversationId").orEmpty()
            ConversationInfoScreen(
                conversationId = convId,
                viewModel = vm,
                onBack = { navController.popBackStack() },
                onSpaceRemoved = {
                    navController.popBackStack("main", inclusive = false)
                },
            )
        }

        composable("plus") {
            ConnectlyPlusScreen(
                entitlement = billingEntitlement,
                onBack = { navController.popBackStack() },
                onNotify = vm::emitToast,
            )
        }

        composable(
            route = "call/{callId}",
            arguments = listOf(navArgument("callId") { type = NavType.StringType }),
        ) { entry ->
            val callId = entry.arguments?.getString("callId").orEmpty()
            ActiveCallScreen(
                callId = callId,
                viewModel = vm,
                onClose = { navController.popBackStack() },
            )
        }
    }

    if (showCreateSpace) {
        CreateSpaceDialog(
            onDismiss = { showCreateSpace = false },
            onCreate = { kind, title, desc, isPublic ->
                showCreateSpace = false
                vm.createSpace(kind, title, desc, isPublic, emptyList()) { id ->
                    navController.navigate("conversation/$id")
                }
            },
        )
    }
}
