package app.reportamelo.communityIssues.ui.screens.modals

import app.reportamelo.communityIssues.ui.theme.Dimensions
import app.reportamelo.communityIssues.ui.screens.excludingTabBar
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.reportamelo.commons.ViewOptions
import app.reportamelo.commons.utils.userAlias
import app.reportamelo.communityIssues.LocalAuthViewModel
import app.reportamelo.communityIssues.controllers.LandingViewModel
import app.reportamelo.communityIssues.controllers.ProfileNavigationViewModel
import app.reportamelo.communityIssues.datamodel.AuthViewModel
import app.reportamelo.communityIssues.datamodel.ProfileDataModel
import app.reportamelo.communityIssues.datamodel.Report
import app.reportamelo.communityIssues.datamodel.ReportDataModel
import app.reportamelo.communityIssues.helpers.AppNotificationManager
import app.reportamelo.communityIssues.helpers.ProfileRouter
import app.reportamelo.communityIssues.ui.components.LinkType
import app.reportamelo.communityIssues.ui.components.LinksView
import app.reportamelo.communityIssues.ui.components.ProfileImage
import app.reportamelo.communityIssues.ui.components.rememberSubViewTransitions
import app.reportamelo.communityIssues.ui.components.ThemedButton
import app.reportamelo.communityIssues.ui.components.ThemedButtonStyle
import app.reportamelo.communityIssues.ui.components.ThemedButtonType
import app.reportamelo.communityIssues.ui.components.wizard.ReportWizardContainer
import app.reportamelo.communityIssues.ui.screens.subviews.CommentsSubView
import app.reportamelo.communityIssues.ui.screens.subviews.LicensesSubView
import app.reportamelo.communityIssues.ui.screens.subviews.MyReportsSubView
import app.reportamelo.communityIssues.ui.screens.subviews.ReportTimelineSubView
import app.reportamelo.communityIssues.ui.screens.subviews.ReportsAndViolationsCenterView
import app.reportamelo.communityIssues.ui.screens.subviews.SettingsSubView
import app.reportamelo.repository.UserRepository
import kotlinx.coroutines.launch
import androidx.compose.ui.res.stringResource
import app.reportamelo.communityIssues.R

enum class ProfileDestinations {
    SETTINGS, LICENSES, COMMENTS, REPORTS, MODERATION, SIGN_PETITIONS
}

data class ProfileOption(
    val id: String,
    val title: String,
    val icon: ImageVector,
    val color: Color,
    val destination: ProfileDestinations? = null
)

/**
 * Mirrors `disableCellButton(_ id: String) -> Bool` in iOS `UserProfileView.swift`.
 * When the current session is a Guest user (`UserRepository.shared.isGuestUser()`),
 * all profile cells are disabled EXCEPT `"op:settings"` and `"op:licenses"`.
 */
fun disableCellButton(
    id: String,
    userRepository: UserRepository = UserRepository.shared
): Boolean {
    if (userRepository.isGuestUser()) {
        return !(id == "op:settings" || id == "op:licenses")
    }
    return false
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UserProfileScreen(
    modifier: Modifier = Modifier,
    authViewModel: AuthViewModel = LocalAuthViewModel.current,
    landingViewModel: LandingViewModel = LandingViewModel.shared,
    userRepository: UserRepository = UserRepository.shared,
    isGuest: Boolean? = null,
    userName: String? = null,
    userAlias: String? = null,
    onNavigate: ((ProfileDestinations) -> Unit)? = null,
    onDismiss: (() -> Unit)? = null,
    onLogout: (() -> Unit)? = null,
    /** Only the profile tab follows [ProfileRouter]; the map's bottom-sheet copy must not consume it. */
    followsProfileRouter: Boolean = false
) {
    val coroutineScope = rememberCoroutineScope()
    var isLoading by remember { mutableStateOf(false) }
    // Kept in a ViewModel so the open sub-view outlives the activity being recreated (the modify
    // wizard locks to portrait). The map's sheet copy gets its own instance.
    val navigation: ProfileNavigationViewModel =
        viewModel(key = "ProfileNavigation-$followsProfileRouter")
    val navigationState by navigation.state.collectAsState()
    val currentDestination = navigationState.currentDestination
    val reportToModify = navigationState.reportToModify
    val timelineReportId = navigationState.timelineReportId

    // Leaving the screen still drops the stack, as the plain `remember` state did; recreating the
    // activity does not
    val activity = LocalActivity.current
    DisposableEffect(navigation) {
        onDispose {
            if (activity?.isChangingConfigurations != true) navigation.popToRoot()
        }
    }

    if (followsProfileRouter) {
        val routerRequest by ProfileRouter.shared.request.collectAsState()
        LaunchedEffect(routerRequest) {
            val request = routerRequest ?: return@LaunchedEffect
            // iOS popToRoot(): close whatever was stacked on top of the profile
            val destination = request.destination
            // Guests can't open the profile cells (disableCellButton), so they stay on the root
            navigation.popToRoot(destination?.takeUnless { userRepository.isGuestUser() })
            ProfileRouter.shared.consume()
        }
    }

    val profileDataModel by landingViewModel.profile.collectAsState()
    val landingIsGuest by landingViewModel.isGuest.collectAsState()

    val effectiveIsGuest = isGuest ?: (userRepository.isGuestUser() || landingIsGuest)
    val effectiveUserName = userName ?: userRepository.getName()
    val effectiveUserAlias = userAlias ?: userAlias(userRepository.getUsername())

    LaunchedEffect(effectiveIsGuest, effectiveUserName) {
        profileDataModel.refreshFromRepository()
        profileDataModel.setUserName(effectiveUserName)
        profileDataModel.setIsGuest(effectiveIsGuest)
    }

    val transitions = rememberSubViewTransitions()
    val route: ProfileRoute = when {
        reportToModify != null -> ProfileRoute.ModifyReport(reportToModify)
        timelineReportId != null -> ProfileRoute.Timeline(timelineReportId)
        currentDestination != null && currentDestination != ProfileDestinations.SIGN_PETITIONS ->
            ProfileRoute.Destination(currentDestination)
        else -> ProfileRoute.Root
    }

    // A single back handler pops one level of the stack. Sub-views that open a layer of their own
    // (Settings -> city selection, the wizard steps) register theirs later, so they still win
    // while that layer is open.
    BackHandler(enabled = route != ProfileRoute.Root) {
        navigation.back()
    }

    val options = listOf(
        ProfileOption(
            id = "op:reports",
            title = stringResource(R.string.my_reports),
            icon = Icons.Default.MarkChatUnread,
            color = Color(0xFF007AFF),
            destination = ProfileDestinations.REPORTS
        ),
        ProfileOption(
            id = "op:comments",
            title = stringResource(R.string.my_comments),
            icon = Icons.Default.ChatBubble,
            color = Color(0xFFFF9500),
            destination = ProfileDestinations.COMMENTS
        ),
        ProfileOption(
            id = "op:settings",
            title = stringResource(R.string.settings),
            icon = Icons.Default.Settings,
            color = Color(0xFF8E8E93),
            destination = ProfileDestinations.SETTINGS
        ),
        ProfileOption(
            id = "op:moderationCenter",
            title = stringResource(R.string.moderation_center),
            icon = Icons.Default.HowToReg,
            color = Color(0xFFFF3B30),
            destination = ProfileDestinations.MODERATION
        ),
        ProfileOption(
            id = "op:licenses",
            title = stringResource(R.string.licenses),
            icon = Icons.Default.Description,
            color = Color(0xFF34C759),
            destination = ProfileDestinations.LICENSES
        )
    )

    val isDark = isSystemInDarkTheme()
    val baseBackgroundColor = if (isDark) MaterialTheme.colorScheme.background else Color(0xFFF6F6F8)
    val cardBackgroundColor = if (isDark) MaterialTheme.colorScheme.surfaceVariant else Color.White

    AnimatedContent(
        targetState = route,
        modifier = modifier,
        transitionSpec = {
            transitions.transform(forward = targetState.depth > initialState.depth)
        },
        contentKey = { it.key },
        label = "ProfileRoute"
    ) { target ->
        when (target) {
            is ProfileRoute.ModifyReport -> ReportWizardContainer(
                model = ReportDataModel.shared,
                onCompletion = { _, _ -> navigation.closeModify() },
                reportToModify = target.report
            )

            is ProfileRoute.Timeline -> ReportTimelineSubView(
                reportId = target.reportId,
                onBack = { navigation.closeTimeline() }
            )

            is ProfileRoute.Destination -> when (target.destination) {
                ProfileDestinations.REPORTS -> MyReportsSubView(
                    subViewName = stringResource(R.string.my_reports),
                    mode = ViewOptions.LIST_AND_MODIFY,
                    onReportToModify = { navigation.openModify(it) },
                    onOpenTimeline = { navigation.openTimeline(it) },
                    onBack = { navigation.closeDestination() }
                )

                ProfileDestinations.COMMENTS -> CommentsSubView(
                    subViewName = stringResource(R.string.my_comments),
                    mode = ViewOptions.LIST,
                    onBack = { navigation.closeDestination() }
                )

                ProfileDestinations.SETTINGS -> SettingsSubView(
                    subViewName = stringResource(R.string.settings),
                    onBack = { navigation.closeDestination() },
                    onAccountDeleted = {
                        // iOS: appState.logout() + landingController.logout(), back to the login screen
                        navigation.closeDestination()
                        authViewModel.logout()
                        landingViewModel.logout(authViewModel)
                        landingViewModel.setAccountDeleted(true)
                        onLogout?.invoke()
                    }
                )

                ProfileDestinations.MODERATION -> ReportsAndViolationsCenterView(
                    onBack = { navigation.closeDestination() }
                )

                ProfileDestinations.LICENSES -> LicensesSubView(
                    subViewName = stringResource(R.string.licenses),
                    onBack = { navigation.closeDestination() }
                )

                // Not reachable from this screen: the route maps it to Root
                ProfileDestinations.SIGN_PETITIONS -> Unit
            }

            ProfileRoute.Root -> {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(baseBackgroundColor)
                    .background(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                Color(0xFF9F7BF6).copy(alpha = 0.25f),
                                Color.Transparent
                            ),
                            center = Offset(0f, 0f),
                            radius = 850f
                        )
                    )
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                ) {
                    // Top bar with centered "Profile" title
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .padding(horizontal = 16.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = stringResource(R.string.profile),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onBackground,
                            textAlign = TextAlign.Center
                        )

                        if (onDismiss != null) {
                            IconButton(
                                onClick = onDismiss,
                                modifier = Modifier.align(Alignment.CenterEnd)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = stringResource(R.string.close)
                                )
                            }
                        }
                    }

                    // Scrollable Profile Header & Options Card
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState()),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Spacer(modifier = Modifier.height(8.dp))

                        ProfileImage(
                            profile = profileDataModel
                        )

                        Spacer(modifier = Modifier.height(14.dp))

                        Text(
                            text = effectiveUserName,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground
                        )

                        Spacer(modifier = Modifier.height(4.dp))

                        Text(
                            text = effectiveUserAlias,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Spacer(modifier = Modifier.height(24.dp))

                        // Inset grouped rounded card for Profile Options
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp),
                            shape = RoundedCornerShape(24.dp),
                            color = cardBackgroundColor,
                            tonalElevation = 0.dp,
                            shadowElevation = 0.5.dp
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp)
                            ) {
                                options.forEachIndexed { index, option ->
                                    val isDisabled = if (effectiveIsGuest) {
                                        !(option.id == "op:settings" || option.id == "op:licenses")
                                    } else {
                                        disableCellButton(option.id, userRepository)
                                    }

                                    ProfileCellView(
                                        option = option,
                                        isDisabled = isDisabled,
                                        onClick = {
                                            option.destination?.let { destination ->
                                                onNavigate?.invoke(destination)
                                                navigation.openDestination(destination)
                                            }
                                        }
                                    )

                                    if (index < options.lastIndex) {
                                        HorizontalDivider(
                                            modifier = Modifier.padding(start = 66.dp, end = 16.dp),
                                            thickness = 0.5.dp,
                                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                                        )
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(24.dp))
                    }

                    // Bottom Section: Log Out button & Terms/Privacy/EULA/Policies links
                    // Mirrors iOS .safeAreaInset(edge: .bottom). Inside the Profile tab
                    // (onDismiss == null) TabBarView already reserves the navigation bar and the
                    // section only leaves room for the FAB floating over it
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .windowInsetsPadding(WindowInsets.navigationBars.excludingTabBar())
                            .padding(horizontal = 20.dp)
                            .padding(
                                top = 8.dp,
                                bottom = if (onDismiss == null) Dimensions.FabClearance else 16.dp
                            ),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        ThemedButton(
                            message = stringResource(R.string.log_out),
                            type = ThemedButtonType.OUTLINE,
                            style = ThemedButtonStyle.NORMAL,
                            isLoading = isLoading,
                            onClick = {
                                coroutineScope.launch {
                                    isLoading = true
                                    try {
                                        // Needs the session, so before closing it (best effort)
                                        AppNotificationManager.deactivateDeviceToken()
                                        userRepository.logout()
                                    } catch (_: Exception) {
                                        // Ephemeral guest sessions (30m) or offline states still log out locally
                                    } finally {
                                        isLoading = false
                                        landingViewModel.logout(authViewModel)
                                        onLogout?.invoke()
                                    }
                                }
                            }
                        )

                        LinksView(
                            type = LinkType.Full,
                            modifier = Modifier.padding(horizontal = 12.dp)
                        )
                    }
                }
            }
            }
        }
    }
}

/**
 * Where the profile tab currently is. [depth] gives the transition its direction: going deeper is
 * "forward", going up is "back".
 */
private sealed interface ProfileRoute {
    val depth: Int

    /** Stable identity for `AnimatedContent`, so a refreshed object for the same screen doesn't animate. */
    val key: Any

    data object Root : ProfileRoute {
        override val depth = 0
        override val key: Any = "root"
    }

    data class Destination(val destination: ProfileDestinations) : ProfileRoute {
        override val depth = 1
        override val key: Any = destination
    }

    data class ModifyReport(val report: Report) : ProfileRoute {
        override val depth = 2
        override val key: Any = "modify:${report.id}"
    }

    data class Timeline(val reportId: String) : ProfileRoute {
        override val depth = 2
        override val key: Any = "timeline:$reportId"
    }
}

@Composable
fun ProfileCellView(
    modifier: Modifier = Modifier,
    option: ProfileOption,
    isDisabled: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(enabled = !isDisabled, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 13.dp)
            .alpha(if (isDisabled) 0.42f else 1f),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(option.color),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = option.icon,
                contentDescription = option.title,
                tint = Color.White,
                modifier = Modifier.size(19.dp)
            )
        }

        Spacer(modifier = Modifier.width(16.dp))

        Text(
            text = option.title,
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.Normal,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f)
        )

        Icon(
            imageVector = Icons.Default.ChevronRight,
            contentDescription = null,
            tint = Color(0xFFC7C7CC),
            modifier = Modifier.size(20.dp)
        )
    }
}
