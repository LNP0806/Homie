package com.homie.app.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.PersonOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.style.TextOverflow
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.navigation.NavGraph
import androidx.navigation.NavGraph.Companion.findStartDestination
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.homie.app.feature.admin.ui.AdminDashboardScreen
import com.homie.app.feature.admin.ui.AdminManagementScreen
import com.homie.app.feature.admin.ui.AdminModerationScreen
import com.homie.app.feature.coliving.ui.AgreementScreen
import com.homie.app.feature.coliving.ui.ChoresScreen
import com.homie.app.feature.coliving.ui.HouseholdBoardScreen
import com.homie.app.feature.coliving.ui.SplitExpensesScreen
import com.homie.app.feature.identity.ui.KycVerificationScreen
import com.homie.app.feature.identity.ui.LifestyleQuizScreen
import com.homie.app.feature.identity.ui.MyProfileScreen
import com.homie.app.feature.identity.ui.NotificationsScreen
import com.homie.app.feature.identity.ui.OnboardingAuthScreen
import com.homie.app.feature.identity.ui.SettingsPrivacyScreen
import com.homie.app.feature.identity.ui.UserProfileCompatibilityScreen
import com.homie.app.feature.listings.ui.CreateEditListingScreen
import com.homie.app.feature.listings.ui.HomeFeedScreen
import com.homie.app.feature.listings.ui.ListingDetailScreen
import com.homie.app.feature.listings.ui.MapViewScreen
import com.homie.app.feature.listings.ui.MyAndSavedListingsScreen
import com.homie.app.feature.listings.ui.ReportAndHistoryScreen
import com.homie.app.feature.listings.ui.SearchFilterScreen
import com.homie.app.feature.matching.autopilot.AutopilotHost
import com.homie.app.feature.matching.autopilot.AutopilotViewModel
import com.homie.app.feature.matching.autopilot.LocalAutopilotCommandBus
import com.homie.app.feature.matching.autopilot.ScrollDirection
import com.homie.app.feature.matching.autopilot.ui.AutopilotLayer
import com.homie.app.feature.matching.autopilot.ui.injectScroll
import com.homie.app.feature.matching.autopilot.ui.autopilotTouchObserver
import com.homie.app.feature.matching.ui.AiAssistantScreen
import com.homie.app.feature.matching.ui.CallHost
import com.homie.app.feature.matching.ui.CallScreen
import com.homie.app.feature.matching.ui.InCallBar
import com.homie.app.feature.matching.ui.AppointmentsScreen
import com.homie.app.feature.matching.ui.ChatScreen
import com.homie.app.feature.matching.ui.MatchExplorerScreen
import com.homie.app.feature.matching.ui.MatchesAndRequestsScreen
import com.homie.app.feature.matching.ui.ReviewsScreen
import com.homie.app.feature.matching.ui.SquadScreen

private data class BottomNavTab(
    val route: String,
    val label: String,
    val icon: ImageVector
)

private val bottomTabs = listOf(
    BottomNavTab(HomieRoutes.HOME_FEED, "Khám phá", Icons.Default.Explore),
    BottomNavTab(HomieRoutes.MATCH_EXPLORER, "Ghép đôi", Icons.Default.FavoriteBorder),
    BottomNavTab(HomieRoutes.MATCHES_AND_REQUESTS, "Nhắn tin", Icons.Default.ChatBubbleOutline),
    BottomNavTab(HomieRoutes.HOUSEHOLD_BOARD, "Phòng chung", Icons.Default.Groups),
    BottomNavTab(HomieRoutes.MY_PROFILE, "Hồ sơ", Icons.Default.PersonOutline)
)

/** Route the nav graph starts at: the app when someone is signed in, the sign-in screen otherwise. */
internal fun startRouteFor(signedIn: Boolean): String =
    if (signedIn) HomieRoutes.HOME_FEED else HomieRoutes.ONBOARDING_AUTH

@Composable
fun HomieApp(
    isDarkMode: Boolean,
    onToggleDarkMode: (Boolean) -> Unit,
    onSignOut: (() -> Unit)? = null,
    /** False only when a real sign-in is required and nobody is signed in: start at, and return to, the sign-in screen. */
    signedIn: Boolean = true,
    /** Emits when the ongoing-call notification is tapped, to bring the call screen back. */
    openCallRequests: Flow<Unit> = emptyFlow()
) {
    val navController = rememberNavController()
    val startRoute = remember { startRouteFor(signedIn) }
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val showBottomBar = currentRoute in HomieRoutes.topLevelTabs

    val autopilot = hiltViewModel<AutopilotViewModel>()
    val currentSignedIn by rememberUpdatedState(signedIn)
    val navigateTo: (String) -> Unit = { route ->
        // The AI assistant is the floating chat now: every entry that used to push its screen opens the panel instead.
        if (route == HomieRoutes.AI_ASSISTANT) {
            if (currentSignedIn) autopilot.openPanel()
        } else {
            val fromAuth = navController.currentDestination?.route == HomieRoutes.ONBOARDING_AUTH
            if (fromAuth && route == HomieRoutes.LIFESTYLE_QUIZ) {
                // Place HOME_FEED as the root before pushing LIFESTYLE_QUIZ so back/skip always returns to the app.
                navController.navigate(HomieRoutes.HOME_FEED) {
                    launchSingleTop = true
                    popUpTo(HomieRoutes.ONBOARDING_AUTH) { inclusive = true }
                }
                navController.navigate(HomieRoutes.LIFESTYLE_QUIZ) {
                    launchSingleTop = true
                }
            } else {
                navController.navigate(route) {
                    launchSingleTop = true
                    // Leaving the sign-in screen: back must never return to it while signed in.
                    if (fromAuth && route != HomieRoutes.ONBOARDING_AUTH) {
                        popUpTo(HomieRoutes.ONBOARDING_AUTH) { inclusive = true }
                    }
                }
            }
        }
    }
    val navigateTab: (String) -> Unit = { route ->
        val popRootId = navController.graph.findNode(HomieRoutes.HOME_FEED)?.id
            ?: navController.graph.findStartDestination().id
        navController.navigate(route) {
            popUpTo(popRootId) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }
    // Reset stack & clear autopilot whenever signed out (including process-death restore onto an auth route).
    var wasSignedIn by remember { mutableStateOf(signedIn) }
    LaunchedEffect(signedIn, currentRoute) {
        if (!signedIn) {
            if (wasSignedIn) {
                autopilot.reset()
            }
            if (currentRoute != null && currentRoute != HomieRoutes.ONBOARDING_AUTH) {
                val bottom = navController.currentBackStack.value.firstOrNull { it.destination !is NavGraph }
                navController.navigate(HomieRoutes.ONBOARDING_AUTH) {
                    if (bottom != null) popUpTo(bottom.destination.id) { inclusive = true }
                    launchSingleTop = true
                }
            }
        }
        wasSignedIn = signedIn
    }
    val navigateBack: () -> Unit = {
        if (navController.previousBackStackEntry != null) {
            navController.popBackStack()
        }
    }
    // previousBackStackEntry is null at the root: popping it would leave a blank screen, so report "nothing to go back to".
    val goBack: () -> Boolean = { navController.previousBackStackEntry != null && navController.popBackStack() }
    val contentView = LocalView.current
    DisposableEffect(autopilot, navController, contentView) {
        val host = object : AutopilotHost {
            override fun navigate(route: String) {
                if (!currentSignedIn) return
                if (route in HomieRoutes.topLevelTabs) navigateTab(route) else navigateTo(route)
            }

            override fun currentRoute(): String? = navController.currentDestination?.route
            override fun back(): Boolean = goBack()
            override fun popTo(route: String): Boolean = navController.popBackStack(route, inclusive = false)
            override suspend fun scroll(direction: ScrollDirection, onGesture: (Long) -> Unit): Boolean = injectScroll(
                contentView.rootView.findViewById(android.R.id.content) ?: contentView,
                direction,
                topAreaOnly = autopilot.panelOpen.value && !autopilot.collapsed.value,
                onGesture = onGesture
            )
        }
        autopilot.bindHost(host)
        onDispose { autopilot.unbindHost(host) }
    }

    val openCall: () -> Unit = {
        if (currentSignedIn && navController.currentDestination?.route != HomieRoutes.CALL) {
            navigateTo(HomieRoutes.CALL)
        }
    }
    val currentOpenCall by rememberUpdatedState(openCall)
    LaunchedEffect(Unit) { openCallRequests.collect { currentOpenCall() } }

    CompositionLocalProvider(LocalAutopilotCommandBus provides autopilot.bus) {
    Box {
    Scaffold(
        bottomBar = {
            Column {
            // A call that runs while another screen is open: tap to return to it.
            if (signedIn && currentRoute != HomieRoutes.CALL) {
                InCallBar(onReturn = openCall, applyNavBarPadding = !showBottomBar)
            }
            if (showBottomBar) {
                NavigationBar(modifier = Modifier.autopilotTouchObserver { autopilot.onUserTouch(it) }) {
                    bottomTabs.forEach { tab ->
                        NavigationBarItem(
                            selected = currentRoute == tab.route,
                            onClick = { navigateTab(tab.route) },
                            icon = { Icon(imageVector = tab.icon, contentDescription = tab.label) },
                            label = {
                                Text(
                                    text = tab.label,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis,
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                        )
                    }
                }
            }
            }
        }
    ) { innerPadding ->
        // Consume what this scaffold already padded, so screens with their own Scaffold/TopAppBar don't add the status/nav bar again.
        Box(modifier = Modifier.fillMaxSize().padding(innerPadding).consumeWindowInsets(innerPadding)) {
        NavHost(
            navController = navController,
            startDestination = startRoute,
            modifier = Modifier.fillMaxSize().autopilotTouchObserver { autopilot.onUserTouch(it) }
        ) {
            // Module 1: Identity & Trust
            composable(HomieRoutes.ONBOARDING_AUTH) {
                OnboardingAuthScreen(onNavigate = navigateTo)
            }
            composable(HomieRoutes.LIFESTYLE_QUIZ) {
                LifestyleQuizScreen(onBack = navigateBack, onNavigate = navigateTo)
            }
            composable(HomieRoutes.MY_PROFILE) {
                MyProfileScreen(onNavigate = navigateTo, onSignOut = onSignOut)
            }
            composable(HomieRoutes.KYC_VERIFICATION) {
                KycVerificationScreen(onBack = navigateBack)
            }
            composable(
                route = HomieRoutes.USER_COMPATIBILITY,
                arguments = listOf(navArgument("userId") { type = NavType.StringType })
            ) { entry ->
                val userId = entry.arguments?.getString("userId").orEmpty()
                UserProfileCompatibilityScreen(
                    userId = userId,
                    onBack = navigateBack,
                    onNavigate = navigateTo
                )
            }
            composable(HomieRoutes.NOTIFICATIONS) {
                NotificationsScreen(onBack = navigateBack, onNavigate = navigateTo)
            }
            composable(HomieRoutes.SETTINGS_PRIVACY) {
                SettingsPrivacyScreen(
                    isDarkMode = isDarkMode,
                    onToggleDarkMode = onToggleDarkMode,
                    onBack = navigateBack,
                    onNavigate = navigateTo
                )
            }

            // Module 2: Listings & Discovery
            composable(HomieRoutes.HOME_FEED) {
                HomeFeedScreen(onNavigate = navigateTo)
            }
            composable(HomieRoutes.CREATE_EDIT_LISTING) {
                CreateEditListingScreen(onBack = navigateBack)
            }
            composable(
                route = HomieRoutes.LISTING_DETAIL,
                arguments = listOf(navArgument("listingId") { type = NavType.StringType })
            ) { entry ->
                val listingId = entry.arguments?.getString("listingId").orEmpty()
                ListingDetailScreen(
                    listingId = listingId,
                    onBack = navigateBack,
                    onNavigate = navigateTo
                )
            }
            composable(HomieRoutes.SEARCH_FILTER) {
                SearchFilterScreen(onBack = navigateBack, onNavigate = navigateTo)
            }
            composable(HomieRoutes.MAP_VIEW) {
                MapViewScreen(onBack = navigateBack, onNavigate = navigateTo)
            }
            composable(HomieRoutes.MY_AND_SAVED_LISTINGS) {
                MyAndSavedListingsScreen(onBack = navigateBack, onNavigate = navigateTo)
            }
            composable(HomieRoutes.REPORT_AND_HISTORY) {
                ReportAndHistoryScreen(onBack = navigateBack, onNavigate = navigateTo)
            }

            // Module 3: Matching & Communication
            composable(HomieRoutes.MATCH_EXPLORER) {
                MatchExplorerScreen(onNavigate = navigateTo)
            }
            composable(HomieRoutes.MATCHES_AND_REQUESTS) {
                MatchesAndRequestsScreen(onNavigate = navigateTo)
            }
            composable(
                route = HomieRoutes.CHAT,
                arguments = listOf(navArgument("conversationId") { type = NavType.StringType })
            ) { entry ->
                val conversationId = entry.arguments?.getString("conversationId").orEmpty()
                ChatScreen(
                    conversationId = conversationId,
                    onBack = navigateBack,
                    onNavigate = navigateTo
                )
            }
            composable(
                route = HomieRoutes.CHAT_WITH,
                arguments = listOf(navArgument("userId") { type = NavType.StringType })
            ) {
                ChatScreen(
                    conversationId = "",
                    onBack = navigateBack,
                    onNavigate = navigateTo
                )
            }
            composable(HomieRoutes.CALL) {
                CallScreen(
                    onClose = {
                        if (navController.currentDestination?.route == HomieRoutes.CALL &&
                            navController.previousBackStackEntry != null
                        ) {
                            navController.popBackStack()
                        }
                    },
                    onOpenChat = { conversationId ->
                        navController.popBackStack(HomieRoutes.CALL, inclusive = true)
                        navigateTo(HomieRoutes.chat(conversationId))
                    }
                )
            }
            composable(HomieRoutes.APPOINTMENTS) {
                AppointmentsScreen(onBack = navigateBack)
            }
            composable(HomieRoutes.SQUAD) {
                SquadScreen(onBack = navigateBack, onNavigate = navigateTo)
            }
            composable(HomieRoutes.REVIEWS) {
                ReviewsScreen(onBack = navigateBack)
            }
            composable(HomieRoutes.AI_ASSISTANT) {
                AiAssistantScreen(onBack = navigateBack)
            }

            // Module 4: Co-living & Admin
            composable(HomieRoutes.HOUSEHOLD_BOARD) {
                HouseholdBoardScreen(onNavigate = navigateTo)
            }
            composable(HomieRoutes.AGREEMENT) {
                AgreementScreen(onBack = navigateBack)
            }
            composable(HomieRoutes.SPLIT_EXPENSES) {
                SplitExpensesScreen(onBack = navigateBack)
            }
            composable(HomieRoutes.CHORES) {
                ChoresScreen(onBack = navigateBack)
            }
            composable(HomieRoutes.ADMIN_DASHBOARD) {
                AdminDashboardScreen(onBack = navigateBack, onNavigate = navigateTo)
            }
            composable(HomieRoutes.ADMIN_MODERATION) {
                AdminModerationScreen(onBack = navigateBack)
            }
            composable(HomieRoutes.ADMIN_MANAGEMENT) {
                AdminManagementScreen(onBack = navigateBack)
            }
        }
        if (signedIn && currentRoute != HomieRoutes.CALL) {
            AutopilotLayer(viewModel = autopilot, showRobot = showBottomBar)
        }
        }
    }
    if (signedIn) CallHost(currentRoute = currentRoute, callRoute = HomieRoutes.CALL, openCall = openCall)
    }
    }
}
