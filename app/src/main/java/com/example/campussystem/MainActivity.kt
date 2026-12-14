package com.example.campussystem

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.example.campussystem.Screen.AuthScreen
import com.example.campussystem.Screen.HomeScreen
import com.example.campussystem.Screen.HomeItem
import com.example.campussystem.Screen.ItemStatusInfo
import com.example.campussystem.Screen.ItemReportScreen
import com.example.campussystem.Screen.NotificationsScreen
import com.example.campussystem.Screen.MyFeedbackScreen
import com.example.campussystem.Screen.ProfileScreen
import com.example.campussystem.Screen.SearchItemsScreen
import com.example.campussystem.Screen.SavedItemsScreen
import com.example.campussystem.Screen.AppointmentsScreen
import com.example.campussystem.Screen.AdminAppointmentsScreen
import com.example.campussystem.Screen.AdminCollectionScreen
import com.example.campussystem.Screen.AdminFeedbackScreen
import com.example.campussystem.Screen.AdminStatsScreen

import com.example.campussystem.ui.theme.CampusSystemTheme
import com.example.campussystem.Data.FeedbackRepository
import com.example.campussystem.Data.RegisteredAccountRepository
import com.example.campussystem.ViewModel.AuthViewModel
import com.example.campussystem.ViewModel.CollectionRecordViewModel
import com.example.campussystem.ViewModel.ItemReportViewModel
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay

private val AppBackground = Color(0xFFE8EEFA)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        RegisteredAccountRepository.initialize(applicationContext)
        FeedbackRepository.initialize(applicationContext)

        setContent {
            CampusSystemTheme(darkTheme = false, dynamicColor = false) {
                val vm: AuthViewModel = viewModel()
                val state by vm.state.collectAsState()
                val itemVm: ItemReportViewModel = viewModel()
                val itemState by itemVm.state.collectAsState()
                val collectionVm: CollectionRecordViewModel = viewModel()
                val collectionState by collectionVm.state.collectAsState()

                val context = LocalContext.current
                LaunchedEffect(state.userId) {
                    if (state.userId == null) itemVm.clear() else {
                        itemVm.refresh()
                        itemVm.loadRecentlyViewed(context, state.userId)
                    }
                }
                DisposableEffect(state.userId) {
                    val observer = if (state.userId != null) LifecycleEventObserver { _, event ->
                        if (event == Lifecycle.Event.ON_RESUME) itemVm.refresh()
                    } else null
                    observer?.let { lifecycle.addObserver(it) }
                    onDispose { observer?.let { lifecycle.removeObserver(it) } }
                }
                LaunchedEffect(state.userId, itemState.reports) {
                    if (state.userId != null) {
                        itemVm.loadReportPhotos(itemState.reports)
                    }
                }
                LaunchedEffect(state.userId, itemState.savedItems) {
                    if (state.userId != null) {
                        itemVm.loadSavedItemPhotos(itemState.savedItems)
                    }
                }

                var selectedTab by rememberSaveable(state.userId) {
                    mutableStateOf(if (state.isAdmin) "Stats" else "Home")
                }
                var homeReportFlow by rememberSaveable(state.userId) {
                    mutableStateOf(false)
                }
                var hadSignedInSession by remember { mutableStateOf(false) }
                var lastNavWasAdmin by remember { mutableStateOf(false) }
                SideEffect {
                    if (state.userId != null) {
                        hadSignedInSession = true
                        lastNavWasAdmin = state.isAdmin
                    }
                }
                val homeReportSnackbar = remember(state.userId) { SnackbarHostState() }
                val homeSnackbarScope = rememberCoroutineScope()
                val sessionSnackbar = remember { SnackbarHostState() }
                val sessionSnackbarScope = rememberCoroutineScope()
                LaunchedEffect(state.message) {
                    val notice = state.message?.takeIf {
                        it == "Signed in." || it == "Registered successfully." ||
                                it == "Logged out." ||
                                it == "Account deleted."
                    } ?: return@LaunchedEffect
                    vm.clearMessage()
                    sessionSnackbarScope.launch {
                        if (notice == "Logged out." || notice == "Account deleted.") {
                            delay(280)
                        }
                        sessionSnackbar.showSnackbar(notice, duration = SnackbarDuration.Short)
                    }
                }
                LaunchedEffect(itemState.message) {
                    if (itemState.message == "Report deleted successfully.") {
                        itemVm.clearFeedback()
                        sessionSnackbarScope.launch {
                            sessionSnackbar.showSnackbar(
                                "Report deleted successfully.",
                                duration = SnackbarDuration.Short
                            )
                        }
                    }
                }
                LaunchedEffect(itemState.message, selectedTab, state.isAdmin) {
                    if (!state.isAdmin && selectedTab == "Home" &&
                        itemState.message == "Report submitted successfully.") {
                        homeReportFlow = false
                        itemVm.clearFeedback()
                        homeSnackbarScope.launch {
                            homeReportSnackbar.showSnackbar(
                                "Report submitted successfully.",
                                duration = SnackbarDuration.Short
                            )
                        }
                    }
                }
                LaunchedEffect(itemState.message) {
                    val notice = itemState.message?.takeIf {
                        it == "Added to watchlist successfully" ||
                            it == "Watchlist updated successfully" ||
                            it == "Removed from watchlist successfully"
                    } ?: return@LaunchedEffect
                    itemVm.clearFeedback()
                    sessionSnackbarScope.launch {
                        sessionSnackbar.showSnackbar(notice, duration = SnackbarDuration.Short)
                    }
                }

                LaunchedEffect(itemState.message) {
                    if (itemState.message == "Appointment scheduled successfully.") {
                        selectedTab = "Search"
                        itemVm.showList()
                        homeReportFlow = false
                        itemVm.clearFeedback()
                        sessionSnackbarScope.launch {
                            sessionSnackbar.showSnackbar(
                                "Appointment scheduled successfully.",
                                duration = SnackbarDuration.Short
                            )
                        }
                    }
                }
                LaunchedEffect(state.userId, state.isAdmin) {
                    if (state.isAdmin && selectedTab !in
                        setOf("Stats", "Items", "Visits", "Collect", "CollectHistory", "Profile", "AdminFeedback")) {
                        homeReportFlow = false
                        selectedTab = "Stats"
                    }
                }
                LaunchedEffect(selectedTab) {
                    itemVm.refresh()
                }

                Box(Modifier.fillMaxSize()) {
                    when {
                        state.isRestoringSession -> {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(AppBackground),
                                contentAlignment = Alignment.Center
                            ) {
                                CircularProgressIndicator(
                                    color = Color(0xFF2878BB)
                                )
                            }
                        }

                        state.userId == null -> {
                            AuthScreen(state, vm)
                        }

                        else -> {
                            val navigationItemColors = NavigationBarItemDefaults.colors(
                                indicatorColor = AppBackground
                            )
                            val overlayDestination = when {
                                state.isAdmin && selectedTab == "AdminFeedback" ->
                                    "adminFeedback"
                                state.isAdmin && selectedTab == "Items" && itemState.page == "form" ->
                                    "adminReportForm"
                                state.isAdmin && selectedTab == "Items" && itemState.page == "detail" && itemState.selected != null ->
                                    "adminReportDetail"
                                selectedTab == "Search" && itemState.page == "detail" && itemState.selected != null ->
                                    "searchDetail"
                                selectedTab == "Saved" && itemState.page == "detail" && itemState.selected != null ->
                                    "savedDetail"
                                selectedTab == "My Feedback" -> "feedback"
                                selectedTab == "Notifications" && itemState.page == "detail" &&
                                        itemState.selected != null && itemState.fromNotifications ->
                                    "notificationsDetail"
                                selectedTab == "Notifications" -> "notifications"
                                selectedTab == "Home" && homeReportFlow && itemState.page == "form" ->
                                    "reportForm"
                                selectedTab == "Home" && homeReportFlow && itemState.page == "detail" && itemState.selected != null ->
                                    "reportDetail"
                                else -> null
                            }
                            val baseTab = if (overlayDestination != null ||
                                selectedTab in setOf("My Feedback", "Notifications", "AdminFeedback")) {
                                if (state.isAdmin) "Stats" else "Home"
                            } else selectedTab
                            val overlaySnapshots = remember(state.userId) {
                                mutableStateMapOf<String, com.example.campussystem.ViewModel.ItemReportUiState>()
                            }
                            SideEffect {
                                if (overlayDestination != null) {
                                    overlaySnapshots[overlayDestination] = itemState
                                }
                            }
                            val navEntrance = remember(state.userId) {
                                MutableTransitionState(false).apply { targetState = true }
                            }
                            Box(Modifier.fillMaxSize()) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(AppBackground)
                                ) {
                                    Box(
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        AnimatedContent(
                                            targetState = Triple(baseTab, false, itemState),
                                            modifier = Modifier.fillMaxSize(),
                                            contentKey = { (tab, inReportFlow, reportState) ->
                                                tab to "main"
                                            },
                                            transitionSpec = {
                                                fadeIn(animationSpec = tween(200)) togetherWith
                                                        fadeOut(animationSpec = tween(150))
                                            },
                                            label = "Screen transition"
                                        ) { (tab, inReportFlow, reportState) ->
                                            if (state.isAdmin && tab != "Profile" && tab != "Items" && tab != "Visits" && tab != "Stats" && tab != "Collect" && tab != "CollectHistory") {
                                                ComingSoonScreen(tab)
                                            } else when (tab) {
                                                "Collect", "CollectHistory" -> AdminCollectionScreen(
                                                    reportState = reportState,
                                                    reportVm = itemVm,
                                                    collectionState = collectionState,
                                                    collectionVm = collectionVm,
                                                    initialTab = if (tab == "CollectHistory") 1 else 0
                                                )
                                                "Stats" -> AdminStatsScreen(
                                                    state = reportState,
                                                    onNavigateToLost = {
                                                        itemVm.setListFilter("Lost")
                                                        selectedTab = "Items"
                                                    },
                                                    onNavigateToFound = {
                                                        itemVm.setListFilter("Found")
                                                        selectedTab = "Items"
                                                    },
                                                    onNavigateToVisits = {
                                                        selectedTab = "Visits"
                                                    },
                                                    onNavigateToCollect = {
                                                        selectedTab = "CollectHistory"
                                                    },
                                                    onViewAllFeedback = {
                                                        selectedTab = "AdminFeedback"
                                                    }
                                                )
                                                "Visits" -> AdminAppointmentsScreen(reportState, itemVm)
                                                "Home" -> {
                                                    if (inReportFlow && reportState.page != "list") {
                                                        ItemReportScreen(reportState, state, itemVm) {
                                                            homeReportFlow = false
                                                            itemVm.showList()
                                                        }
                                                    } else HomeScreen(
                                                        state = state,
                                                        recentSearches = reportState.recentlyViewedItems,
                                                        reportedItems = reportState.reports
                                                            .filter { it.ownerId == state.userId && it.kind.equals("lost", ignoreCase = true) }
                                                            .map {
                                                                HomeItem(
                                                                    id = it.id,
                                                                    title = it.itemName,
                                                                    location = it.location,
                                                                    photo = reportState.reportPhotos[it.id],
                                                                    photoLoading = it.hasPhoto &&
                                                                            !reportState.reportPhotos.containsKey(it.id) &&
                                                                            it.id !in reportState.photoLoadFinishedIds,
                                                                    statusInfo = ItemStatusInfo(
                                                                        label = "Lost",
                                                                        containerColor = Color(0xFFFDE9E7),
                                                                        contentColor = Color(0xFFB42318),
                                                                        canBook = false,
                                                                        isReserved = false,
                                                                        isMyAppointment = false
                                                                    )
                                                                )
                                                            },
                                                        hasUnreadMessages = reportState.unreadCount > 0 ||
                                                                (state.userId?.let { uid -> FeedbackRepository.getUserNotifications(uid).any { !it.isRead } } ?: false),
                                                        onSubmitLost = {
                                                            itemVm.newReport("lost")
                                                            homeReportFlow = true
                                                        },
                                                        onAddFound = {
                                                            itemVm.newReport("found")
                                                            homeReportFlow = true
                                                        },
                                                        onViewReports = {
                                                            selectedTab = if (state.isAdmin) "AdminFeedback" else "My Feedback"
                                                        },
                                                        onNotifications = {
                                                            itemVm.showNotificationsList()
                                                            itemVm.refresh()
                                                            selectedTab = "Notifications"
                                                        },
                                                        onViewItem = { id ->
                                                            itemVm.openReport(id)
                                                            homeReportFlow = true
                                                        }
                                                    )
                                                }

                                                "Search" -> SearchItemsScreen(reportState, itemVm)
                                                "Saved" -> SavedItemsScreen(reportState, itemVm)
                                                "Appts" -> AppointmentsScreen(reportState, itemVm)
                                                "Items" -> ItemReportScreen(reportState.copy(page = "list"), state, itemVm) {
                                                    itemVm.showList()
                                                }
                                                "Notifications" -> if (reportState.page == "detail" &&
                                                    reportState.selected != null && reportState.fromNotifications) {
                                                    ItemReportScreen(reportState, state, itemVm) {
                                                        itemVm.showNotificationsList()
                                                    }
                                                } else NotificationsScreen(
                                                    notifications = reportState.notifications,
                                                    userId = state.userId ?: "",
                                                    onBack = {
                                                        itemVm.showNotificationsList()
                                                        selectedTab = "Home"
                                                    },
                                                    onOpen = itemVm::openMatch,
                                                    onOpenFeedback = {
                                                        selectedTab = "My Feedback"
                                                    },
                                                    isLoading = reportState.busy,
                                                    error = reportState.error
                                                )
                                                "My Feedback" -> MyFeedbackScreen(
                                                    userId = state.userId ?: "",
                                                    userName = state.profile?.fullName ?: "Student",
                                                    userEmail = state.email
                                                ) {
                                                    selectedTab = "Home"
                                                }
                                                "Profile" -> ProfileScreen(state, vm)
                                                else -> ComingSoonScreen(tab)
                                            }
                                        }
                                        SnackbarHost(
                                            hostState = homeReportSnackbar,
                                            modifier = Modifier.align(Alignment.BottomCenter)
                                                .padding(bottom = 16.dp)
                                        ) { data ->
                                            Surface(
                                                modifier = Modifier.fillMaxWidth()
                                                    .padding(horizontal = 20.dp),
                                                color = Color(0xFF17233A),
                                                shape = RoundedCornerShape(10.dp),
                                                shadowElevation = 4.dp
                                            ) {
                                                Text(data.visuals.message, color = Color.White,
                                                    fontSize = 15.sp, modifier = Modifier.padding(14.dp))
                                            }
                                        }
                                    }

                                    AnimatedVisibility(
                                        visibleState = navEntrance,
                                        enter = slideInVertically(initialOffsetY = { it }) + fadeIn()
                                    ) {
                                        NavigationBar(
                                            containerColor = Color.White
                                        ) {
                                            if (state.isAdmin) {
                                                listOf(
                                                    "Stats" to Icons.Filled.BarChart,
                                                    "Items" to Icons.Filled.Search,
                                                    "Visits" to Icons.Filled.CalendarToday,
                                                    "Collect" to Icons.Filled.Check,
                                                    "Profile" to Icons.Filled.Person
                                                ).forEach { (tab, icon) ->
                                                    NavigationBarItem(
                                                        selected = selectedTab == tab,
                                                        colors = navigationItemColors,
                                                        onClick = {
                                                            homeReportFlow = false
                                                            selectedTab = tab
                                                        },
                                                        icon = { Icon(icon, contentDescription = tab) },
                                                        label = { Text(tab) }
                                                    )
                                                }
                                            } else {
                                                NavigationBarItem(
                                                    selected = baseTab == "Home",
                                                    colors = navigationItemColors,
                                                    onClick = {
                                                        if (homeReportFlow) {
                                                            homeReportFlow = false
                                                            itemVm.showList()
                                                        }
                                                        selectedTab = "Home"
                                                    },
                                                    icon = {
                                                        Icon(
                                                            Icons.Filled.Home,
                                                            contentDescription = "Home"
                                                        )
                                                    },
                                                    label = { Text("Home") }
                                                )

                                                NavigationBarItem(
                                                    selected = selectedTab == "Search",
                                                    colors = navigationItemColors,
                                                    onClick = {
                                                        homeReportFlow = false
                                                        selectedTab = "Search"
                                                    },
                                                    icon = {
                                                        Icon(
                                                            Icons.Filled.Search,
                                                            contentDescription = "Search"
                                                        )
                                                    },
                                                    label = { Text("Search") }
                                                )

                                                NavigationBarItem(
                                                    selected = selectedTab == "Appts",
                                                    colors = navigationItemColors,
                                                    onClick = { selectedTab = "Appts" },
                                                    icon = {
                                                        Icon(
                                                            Icons.Filled.CalendarToday,
                                                            contentDescription = "Appointments"
                                                        )
                                                    },
                                                    label = { Text("Appts") }
                                                )

                                                NavigationBarItem(
                                                    selected = selectedTab == "Saved",
                                                    colors = navigationItemColors,
                                                    onClick = { selectedTab = "Saved" },
                                                    icon = {
                                                        Icon(
                                                            Icons.Filled.BookmarkBorder,
                                                            contentDescription = "Saved"
                                                        )
                                                    },
                                                    label = { Text("Saved") }
                                                )

                                                NavigationBarItem(
                                                    selected = selectedTab == "Profile",
                                                    colors = navigationItemColors,
                                                    onClick = { selectedTab = "Profile" },
                                                    icon = {
                                                        Icon(
                                                            Icons.Filled.Person,
                                                            contentDescription = "Profile"
                                                        )
                                                    },
                                                    label = { Text("Profile") }
                                                )
                                            }
                                        }
                                    }
                                }
                                AnimatedContent(
                                    targetState = overlayDestination,
                                    modifier = Modifier.fillMaxSize(),
                                    transitionSpec = {
                                        val returning = targetState == null ||
                                                (initialState == "notificationsDetail" && targetState == "notifications") ||
                                                (initialState == "reportForm" && targetState == "reportDetail") ||
                                                (initialState == "adminReportForm" && targetState == "adminReportDetail")
                                        slideInHorizontally(
                                            initialOffsetX = { if (returning) -it else it },
                                            animationSpec = tween(220)
                                        ) togetherWith slideOutHorizontally(
                                            targetOffsetX = { if (returning) it else -it },
                                            animationSpec = tween(220)
                                        )
                                    },
                                    label = "Full screen page"
                                ) { destination ->
                                    if (destination != null) {
                                        val displayedState = if (destination == overlayDestination) itemState
                                        else overlaySnapshots[destination] ?: itemState
                                        Box(modifier = Modifier.fillMaxSize().background(AppBackground)) {
                                            when (destination) {
                                                "adminFeedback" -> AdminFeedbackScreen {
                                                    selectedTab = "Stats"
                                                }
                                                "feedback" -> MyFeedbackScreen(
                                                    userId = state.userId ?: "",
                                                    userName = state.profile?.fullName ?: "Student",
                                                    userEmail = state.email
                                                ) { selectedTab = "Home" }
                                                "notifications" -> NotificationsScreen(
                                                    notifications = displayedState.notifications,
                                                    userId = state.userId ?: "",
                                                    onBack = {
                                                        itemVm.showNotificationsList()
                                                        selectedTab = "Home"
                                                    },
                                                    onOpen = itemVm::openMatch,
                                                    onOpenFeedback = {
                                                        selectedTab = "My Feedback"
                                                    },
                                                    isLoading = destination == overlayDestination && displayedState.busy,
                                                    error = displayedState.error
                                                )
                                                "notificationsDetail" -> displayedState.selected?.let {
                                                    ItemReportScreen(
                                                        displayedState.copy(page = "detail"), state, itemVm
                                                    ) {
                                                        itemVm.showNotificationsList()
                                                    }
                                                }
                                                "reportForm", "reportDetail" -> ItemReportScreen(
                                                    displayedState.copy(page = if (destination == "reportForm")
                                                        "form" else "detail"), state, itemVm
                                                ) {
                                                    homeReportFlow = false
                                                    itemVm.showList()
                                                }
                                                "adminReportForm", "adminReportDetail" -> ItemReportScreen(
                                                    displayedState.copy(page = if (destination == "adminReportForm")
                                                        "form" else "detail"), state, itemVm, itemVm::showList
                                                )
                                                "searchDetail" -> displayedState.selected?.let {
                                                    ItemReportScreen(
                                                        displayedState.copy(page = "detail"), state, itemVm
                                                    ) {
                                                        itemVm.showList()
                                                    }
                                                }
                                                "savedDetail" -> displayedState.selected?.let {
                                                    ItemReportScreen(
                                                        displayedState.copy(page = "detail"), state, itemVm
                                                    ) {
                                                        itemVm.showList()
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                    if (state.userId == null && hadSignedInSession) {
                        val exitBar = remember {
                            MutableTransitionState(true).apply { targetState = false }
                        }
                        AnimatedVisibility(
                            visibleState = exitBar,
                            modifier = Modifier.align(Alignment.BottomCenter),
                            exit = slideOutVertically(targetOffsetY = { it }) + fadeOut()
                        ) {
                            LogoutNavigationBar(lastNavWasAdmin)
                        }
                        LaunchedEffect(exitBar.isIdle, exitBar.currentState) {
                            if (exitBar.isIdle && !exitBar.currentState) {
                                hadSignedInSession = false
                            }
                        }
                    }
                    SnackbarHost(
                        hostState = sessionSnackbar,
                        modifier = Modifier.align(Alignment.BottomCenter)
                            .padding(bottom = if (state.userId == null) 16.dp else 88.dp)
                    ) { data ->
                        Surface(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
                            color = Color(0xFF17233A),
                            shape = RoundedCornerShape(10.dp),
                            shadowElevation = 4.dp
                        ) {
                            Text(data.visuals.message, color = Color.White, fontSize = 15.sp,
                                modifier = Modifier.padding(14.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LogoutNavigationBar(isAdmin: Boolean) {
    val tabs = if (isAdmin) listOf(
        "Stats" to Icons.Filled.BarChart,
        "Items" to Icons.Filled.Search,
        "Visits" to Icons.Filled.CalendarToday,
        "Collect" to Icons.Filled.Check,
        "Profile" to Icons.Filled.Person
    ) else listOf(
        "Home" to Icons.Filled.Home,
        "Search" to Icons.Filled.Search,
        "Appts" to Icons.Filled.CalendarToday,
        "Saved" to Icons.Filled.BookmarkBorder,
        "Profile" to Icons.Filled.Person
    )
    NavigationBar(containerColor = Color.White) {
        tabs.forEach { (tab, icon) ->
            NavigationBarItem(
                selected = tab == "Profile",
                onClick = {},
                colors = NavigationBarItemDefaults.colors(indicatorColor = AppBackground),
                icon = { Icon(icon, contentDescription = tab) },
                label = { Text(tab) }
            )
        }
    }
}

@Composable
private fun ComingSoonScreen(tabName: String) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(AppBackground),
        contentAlignment = Alignment.Center
    ) {
        Text("$tabName screen coming soon")
    }
}
