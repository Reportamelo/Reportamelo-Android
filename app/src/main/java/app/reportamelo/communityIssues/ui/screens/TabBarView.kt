package app.reportamelo.communityIssues.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import app.reportamelo.communityIssues.R
import app.reportamelo.communityIssues.controllers.LandingViewModel
import app.reportamelo.communityIssues.helpers.DeepLinkRouter
import app.reportamelo.communityIssues.ui.screens.modals.UserProfileScreen
import app.reportamelo.communityIssues.ui.screens.tabs.CreateReportView
import app.reportamelo.communityIssues.ui.screens.tabs.InsightsView
import app.reportamelo.communityIssues.ui.screens.tabs.MapExplorerView
import app.reportamelo.communityIssues.ui.theme.CommunityIssueReporterTheme
import app.reportamelo.repository.UserRepository

@Composable
fun TabBarView(
    modifier: Modifier = Modifier,
    landingViewModel: LandingViewModel = LandingViewModel.shared
) {
    val isPreview = LocalInspectionMode.current
    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    var previewRoute by remember { mutableStateOf("issues") }
    val currentRoute = if (isPreview) previewRoute else navBackStackEntry?.destination?.route
    val isGuest by landingViewModel.isGuest.collectAsState()
    val isGuestSession = isGuest || UserRepository.shared.isGuestUser()
    val activeTab by DeepLinkRouter.shared.activeTab.collectAsState()

    // Also keyed on the NavHost being ready: a tab requested before it (push tap on a cold start)
    // is applied as soon as there is a current route instead of being dropped.
    LaunchedEffect(activeTab, currentRoute != null) {
        if (!isPreview) {
            // 0 (the re-trigger SettingsSubView writes) and any unmapped index do not navigate
            val target = TabDestination.fromActiveTab(activeTab)
            if (target != null && currentRoute != null && currentRoute != target.route) {
                navigateToTab(navController, target.route)
            }
        }
    }

    // https://reportamelo.app/reports/create (welcome email): open the create report tab even when
    // activeTab already holds its index, then consume the request
    val createReportRequested by DeepLinkRouter.shared.createReportRequested.collectAsState()
    LaunchedEffect(createReportRequested, currentRoute != null) {
        if (!isPreview && createReportRequested && currentRoute != null) {
            if (currentRoute != TabDestination.ADD.route) {
                navigateToTab(navController, TabDestination.ADD.route)
            }
            DeepLinkRouter.shared.consumeCreateReportRequest()
        }
    }

    // Equivalent to iOS .task { router.isReadyToRoute = true; router.processPendingDeepLink() }
    // and .onDisappear { router.isReadyToRoute = false }: a link opened on a cold start or before
    // logging in waits until the tabs are on screen
    if (!isPreview) {
        DisposableEffect(Unit) {
            val router = DeepLinkRouter.shared
            router.isReadyToRoute = true
            router.processPendingDeepLink()
            onDispose { router.isReadyToRoute = false }
        }
    }

    // Equivalent to iOS .alert("Status Update", isPresented: $router.presentAlert)
    val presentDeepLinkAlert by DeepLinkRouter.shared.presentAlert.collectAsState()
    val deepLinkMessage by DeepLinkRouter.shared.message.collectAsState()
    if (presentDeepLinkAlert) {
        AlertDialog(
            onDismissRequest = { DeepLinkRouter.shared.dismissAlert() },
            title = { Text(stringResource(R.string.status_update)) },
            text = { Text(deepLinkMessage) },
            confirmButton = {
                TextButton(onClick = { DeepLinkRouter.shared.dismissAlert() }) {
                    Text("OK")
                }
            }
        )
    }

    val onSelect: (TabDestination) -> Unit = { destination ->
        if (isPreview) {
            previewRoute = destination.route
        } else {
            DeepLinkRouter.shared.activeTab.value = destination.activeTabIndex
            navigateToTab(navController, destination.route)
        }
    }

    Scaffold(
        modifier = modifier,
        // The tabs draw their own top insets; only the bar's bottom space is reserved (§6)
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        bottomBar = {
            AppNavigationBar(
                currentRoute = currentRoute,
                isGuestSession = isGuestSession,
                onSelect = onSelect
            )
        },
        floatingActionButton = {
            AddReportFab(
                visible = currentRoute != TabDestination.ADD.route,
                onClick = { onSelect(TabDestination.ADD) }
            )
        }
    ) { paddingValues ->
        val tabBarBottomPadding = paddingValues.calculateBottomPadding()
        CompositionLocalProvider(LocalTabBarBottomPadding provides tabBarBottomPadding) {
            if (isPreview) {
                val destination = TabDestination.fromRoute(currentRoute) ?: TabDestination.ISSUES
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.background)
                        .padding(bottom = tabBarBottomPadding),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = destination.icon,
                            contentDescription = null,
                            modifier = Modifier.size(48.dp),
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "${stringResource(destination.label)} Preview",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            } else {
                NavHost(
                    navController = navController,
                    startDestination = TabDestination.ISSUES.route,
                    // Opaque backdrop so the window never shows through while two tabs cross-fade
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.background)
                        .padding(bottom = tabBarBottomPadding),
                    enterTransition = { fadeThroughEnter() },
                    exitTransition = { fadeThroughExit() },
                    popEnterTransition = { fadeThroughEnter() },
                    popExitTransition = { fadeThroughExit() }
                ) {
                    composable(TabDestination.ISSUES.route) { MapExplorerView() }
                    composable(TabDestination.INSIGHTS.route) { InsightsView() }
                    composable(TabDestination.PROFILE.route) {
                        UserProfileScreen(
                            landingViewModel = landingViewModel,
                            followsProfileRouter = true
                        )
                    }
                    composable(TabDestination.ADD.route) { CreateReportView() }
                }
            }
        }
    }
}

// Material 3 "fade through" for bottom navigation: the outgoing tab fades out quickly, then the
// incoming one fades in while scaling up from 92%. No lateral movement: tabs are peers, not a stack.
private const val FadeThroughOutMillis = 90
private const val FadeThroughInMillis = 210

private fun fadeThroughEnter(): EnterTransition =
    fadeIn(
        animationSpec = tween(
            durationMillis = FadeThroughInMillis,
            delayMillis = FadeThroughOutMillis,
            easing = LinearOutSlowInEasing
        )
    ) + scaleIn(
        initialScale = 0.92f,
        animationSpec = tween(
            durationMillis = FadeThroughInMillis,
            delayMillis = FadeThroughOutMillis,
            easing = LinearOutSlowInEasing
        )
    )

private fun fadeThroughExit(): ExitTransition =
    fadeOut(animationSpec = tween(durationMillis = FadeThroughOutMillis, easing = FastOutLinearInEasing))

private fun navigateToTab(navController: NavHostController, route: String) {
    navController.navigate(route) {
        popUpTo(navController.graph.findStartDestination().id) {
            saveState = true
        }
        launchSingleTop = true
        restoreState = true
    }
}

/**
 * Material 3 Expressive navigation bar with Issues, Insights and Profile. Create report is not an
 * item: it is the [AddReportFab]. While the current route is `add`, no item is selected.
 */
@Composable
fun AppNavigationBar(
    modifier: Modifier = Modifier,
    currentRoute: String?,
    isGuestSession: Boolean,
    onSelect: (TabDestination) -> Unit
) {
    ShortNavigationBar(modifier = modifier) {
        TabDestination.barItems.forEach { destination ->
            ShortNavigationBarItem(
                modifier = Modifier.testTag("tab_${destination.route}"),
                selected = currentRoute == destination.route,
                onClick = { onSelect(destination) },
                enabled = destination.isEnabled(isGuestSession),
                // The label already names the item; a description here would be read twice
                icon = { Icon(imageVector = destination.icon, contentDescription = null) },
                label = { Text(stringResource(destination.label)) }
            )
        }
    }
}

/** Create report entry point. Hidden on the `add` route, where the wizard footer takes its place. */
@Composable
fun AddReportFab(
    modifier: Modifier = Modifier,
    visible: Boolean,
    onClick: () -> Unit
) {
    AnimatedVisibility(
        modifier = modifier,
        visible = visible,
        enter = scaleIn() + fadeIn(),
        exit = scaleOut() + fadeOut()
    ) {
        FloatingActionButton(
            modifier = Modifier.testTag("tab_add_fab"),
            onClick = onClick
        ) {
            Icon(
                imageVector = TabDestination.ADD.icon,
                contentDescription = stringResource(TabDestination.ADD.label)
            )
        }
    }
}

@Composable
fun UserProfileView(modifier: Modifier = Modifier) {
    UserProfileScreen(modifier = modifier)
}

@Preview(showBackground = true)
@Composable
fun TabBarViewPreview() {
    CommunityIssueReporterTheme {
        TabBarView()
    }
}

@Preview(showBackground = true)
@Composable
fun AppNavigationBarPreview() {
    CommunityIssueReporterTheme {
        AppNavigationBar(
            currentRoute = TabDestination.ISSUES.route,
            isGuestSession = true,
            onSelect = {}
        )
    }
}
