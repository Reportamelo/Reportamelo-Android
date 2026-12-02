package app.reportamelo.communityIssues.ui.screens

import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import app.reportamelo.communityIssues.LocalAuthViewModel
import app.reportamelo.communityIssues.controllers.LandingViewModel
import app.reportamelo.communityIssues.ui.components.rememberSubViewTransitions
import app.reportamelo.communityIssues.ui.screens.tabs.CitySelectionView
import app.reportamelo.communityIssues.ui.screens.tabs.EssentialInformationView
import app.reportamelo.communityIssues.ui.screens.tabs.Notifications
import app.reportamelo.communityIssues.ui.screens.tabs.UserPersonalizationView

enum class LandingNavigation {
    Login,
    SelectCity,
    PersonalizeProfile,
    EssentialInfo
}

@Composable
fun LandingView(
    modifier: Modifier = Modifier,
    landingViewModel: LandingViewModel = LandingViewModel.shared
) {
    val navController = rememberNavController()
    val authViewModel = LocalAuthViewModel.current

    val currentPath by landingViewModel.path.collectAsState()
    val selectedCity by landingViewModel.selectedCity.collectAsState()
    val userPersonalizationDataModel by landingViewModel.userPersonalizationDataModel.collectAsState()
    val profile by landingViewModel.profile.collectAsState()

    LaunchedEffect(currentPath) {
        if (currentPath.isNotEmpty()) {
            navController.navigate(currentPath.last().name)
        }
    }

    val transitions = rememberSubViewTransitions()

    // Same push/pop motion as the profile sub-views: navigate() moves forward, popBackStack()
    // (back button or system back) plays the mirror image.
    NavHost(
        navController = navController,
        startDestination = LandingNavigation.Login.name,
        modifier = modifier,
        enterTransition = { transitions.enter(forward = true) },
        exitTransition = { transitions.exit(forward = true) },
        popEnterTransition = { transitions.enter(forward = false) },
        popExitTransition = { transitions.exit(forward = false) }
    ) {
        composable(LandingNavigation.Login.name) {
            LoginView(
                onTokenReceived = { payload, type ->
                    landingViewModel.handleLogin(payload, type, authViewModel)
                },
                onOtpLogin = { result ->
                    landingViewModel.handleOtpLogin(result, authViewModel)
                }
            )
        }
        composable(LandingNavigation.SelectCity.name) {
            CitySelectionView(
                selectedCity = selectedCity,
                onCitySelected = { city ->
                    landingViewModel.setSelectedCity(city)
                },
                nextStep = {
                    navController.navigate(LandingNavigation.PersonalizeProfile.name)
                }
            )
        }
        composable(LandingNavigation.PersonalizeProfile.name) {
            UserPersonalizationView(
                userPersonalizationDataModel = userPersonalizationDataModel,
                profile = profile,
                onBack = {
                    landingViewModel.navigateBack()
                    navController.popBackStack()
                },
                onNextStep = {
                    navController.navigate(LandingNavigation.EssentialInfo.name)
                }
            )
        }
        composable(LandingNavigation.EssentialInfo.name) {
            var notifications by remember { mutableStateOf(Notifications(app = false, email = false, web = false)) }
            EssentialInformationView(
                notifications = notifications,
                onNotificationsChanged = { notifications = it },
                finalStep = {
                    landingViewModel.completeUserOnboarding(
                        notifications = app.reportamelo.models.Notifications(
                            app = notifications.app,
                            email = notifications.email,
                            web = notifications.web
                        ),
                        appState = authViewModel
                    )
                }
            )
        }
    }
}
