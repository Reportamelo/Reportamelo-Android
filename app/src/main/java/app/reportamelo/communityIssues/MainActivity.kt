package app.reportamelo.communityIssues

import android.os.Bundle
import android.content.Context
import android.content.Intent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.core.util.Consumer
import app.reportamelo.communityIssues.ui.theme.CommunityIssueReporterTheme
import app.reportamelo.communityIssues.ui.screens.WelcomeView
import app.reportamelo.commons.AppPreferences
import app.reportamelo.commons.NetworkMonitor
import app.reportamelo.communityIssues.datamodel.SettingsStore
import app.reportamelo.communityIssues.helpers.AppLanguageManager
import app.reportamelo.communityIssues.helpers.AppNotificationManager
import app.reportamelo.communityIssues.helpers.DeepLinkRouter
import app.reportamelo.network.KeychainService
import app.reportamelo.services.SubscriptionManager

class MainActivity : ComponentActivity() {
    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(AppLanguageManager.wrap(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        AppPreferences.init(applicationContext)
        KeychainService.init(applicationContext)
        SubscriptionManager.init(applicationContext)
        SettingsStore.shared.applyTelemetrySetting()
        AppNotificationManager.createNotificationChannel(applicationContext)
        AppNotificationManager.checkAuthorizationStatus(applicationContext)
        enableEdgeToEdge()
        // Cold start from an App Link or a push notification tap: the router keeps it pending
        // until TabBarView is ready. Skipped on recreation (rotation) so it isn't routed twice.
        if (savedInstanceState == null) {
            intent?.takeIf { it.action == Intent.ACTION_VIEW }?.data?.let { uri ->
                DeepLinkRouter.shared.handleIncomingURL(uri)
            }
            AppNotificationManager.notificationData(intent)?.let(AppNotificationManager::handleNotificationTap)
        }
        setContent {
            val networkMonitor = remember { NetworkMonitor(applicationContext) }
            
            CommunityIssueReporterTheme {
                DependencyProvider(
                    networkMonitor = networkMonitor
                ) {
                    // Start navigation logic (WelcomeView hosts NavController)
                    WelcomeView()
                    
                    // Handle deep links similarly to iOS onOpenURL
                    DisposableEffect(Unit) {
                        val listener = Consumer<Intent> { intent ->
                            intent.data?.let { uri ->
                                // GIDSignIn equivalent or DeepLinkRouter
                                DeepLinkRouter.shared.handleIncomingURL(uri)
                            }
                            // Push notification tapped while the activity was already running
                            AppNotificationManager.notificationData(intent)
                                ?.let(AppNotificationManager::handleNotificationTap)
                        }
                        addOnNewIntentListener(listener)
                        onDispose { removeOnNewIntentListener(listener) }
                    }
                }
            }
        }
    }
}
