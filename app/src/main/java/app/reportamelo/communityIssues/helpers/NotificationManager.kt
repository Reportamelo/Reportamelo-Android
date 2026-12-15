package app.reportamelo.communityIssues.helpers

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.util.Log
import androidx.core.app.ActivityCompat
import androidx.core.app.NotificationChannelCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import app.reportamelo.commons.AppPreferences
import app.reportamelo.commons.DeviceService
import app.reportamelo.commons.KeychainToken
import app.reportamelo.commons.LegacyKeychain
import app.reportamelo.communityIssues.R
import app.reportamelo.communityIssues.datamodel.SettingsStore
import app.reportamelo.repository.UserRepository
import com.google.firebase.messaging.FirebaseMessaging
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

object AppNotificationManager {
    private const val TAG = "AppNotificationManager"
    private const val PREF_DEVICE_TOKEN = "push_device_token"

    /** Must match `com.google.firebase.messaging.default_notification_channel_id` in the manifest. */
    const val CHANNEL_ID = "reportamelo_default"
    const val EXTRA_FROM_PUSH = "app.reportamelo.extra.FROM_PUSH"

    // Payload keys sent by the backend in the FCM `data` block.
    const val KEY_TITLE = "title"
    const val KEY_BODY = "body"
    const val KEY_URL = "url"
    const val KEY_REPORT_ID = "reportId"
    const val KEY_ROUTE = "route"

    /** `route` value the backend sends for report follow-ups (FCMMessage.Data in the Go service). */
    const val ROUTE_REPORTS = "reports"

    private val syncScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    fun isValidDeviceToken(token: String?): Boolean {
        if (token.isNullOrBlank()) return false
        if (token.contains("completion:state", ignoreCase = true)) return false
        if (token.contains("session:state", ignoreCase = true)) return false
        return true
    }

    /**
     * True for the device identifier (ANDROID_ID) that versions without FCM stored and sent as
     * the push token. It is not an FCM token, so it must never be registered again.
     */
    private fun isDeviceIdentifier(token: String): Boolean {
        val deviceId = AppPreferences.appContext?.let { context ->
            runCatching { DeviceService(context).getDeviceId() }.getOrNull()
        }
        return token == deviceId || token == LegacyKeychain.getToken(KeychainToken.DEVICE_ID)
    }

    private fun readInitialDeviceToken(): String {
        val raw = AppPreferences.getString(PREF_DEVICE_TOKEN)
        return if (isValidDeviceToken(raw) && !isDeviceIdentifier(raw!!)) {
            raw
        } else {
            if (!raw.isNullOrEmpty()) {
                AppPreferences.remove(PREF_DEVICE_TOKEN)
            }
            ""
        }
    }

    private val _isPermissionGrantedFlow = MutableStateFlow(false)
    val isPermissionGrantedFlow: StateFlow<Boolean> = _isPermissionGrantedFlow.asStateFlow()

    private val _deviceTokenFlow = MutableStateFlow(readInitialDeviceToken())
    val deviceTokenFlow: StateFlow<String> = _deviceTokenFlow.asStateFlow()

    var isPermissionGranted: Boolean
        get() = _isPermissionGrantedFlow.value
        set(value) {
            _isPermissionGrantedFlow.value = value
        }

    var deviceToken: String
        get() = _deviceTokenFlow.value
        set(value) {
            val sanitized = value.takeIf { isValidDeviceToken(it) } ?: ""
            _deviceTokenFlow.value = sanitized
            if (sanitized.isNotEmpty()) {
                AppPreferences.setString(PREF_DEVICE_TOKEN, sanitized)
            } else {
                AppPreferences.remove(PREF_DEVICE_TOKEN)
            }
        }

    fun checkAuthorizationStatus(context: Context): Boolean {
        val granted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            NotificationManagerCompat.from(context).areNotificationsEnabled()
        }
        isPermissionGranted = granted
        if (granted) {
            registerForRemoteNotifications()
        }
        return granted
    }

    fun onPermissionResult(granted: Boolean) {
        isPermissionGranted = granted
        if (granted) {
            registerForRemoteNotifications()
        } else {
            runCatching { Log.w(TAG, "Notification permission denied") }
        }
    }

    fun updateDeviceToken(token: String) {
        deviceToken = token
    }

    fun requestAuthorization(activity: Activity, requestCode: Int = 1001) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(
                    activity,
                    Manifest.permission.POST_NOTIFICATIONS
                ) == PackageManager.PERMISSION_GRANTED
            ) {
                onPermissionResult(true)
            } else {
                ActivityCompat.requestPermissions(
                    activity,
                    arrayOf(Manifest.permission.POST_NOTIFICATIONS),
                    requestCode
                )
            }
        } else {
            onPermissionResult(true)
        }
    }

    fun handlePermissionsResult(requestCode: Int, grantResults: IntArray) {
        if (requestCode == 1001) {
            val granted = grantResults.isNotEmpty() && grantResults[0] == PackageManager.PERMISSION_GRANTED
            onPermissionResult(granted)
        }
    }

    fun registerForRemoteNotifications() {
        runCatching { Log.d(TAG, "Ready to fetch FCM Token") }
        runCatching {
            FirebaseMessaging.getInstance().token
                .addOnSuccessListener { fcmToken ->
                    if (!fcmToken.isNullOrEmpty() && fcmToken != deviceToken) {
                        updateDeviceToken(fcmToken)
                        syncDeviceTokenWithBackend()
                    }
                }
                .addOnFailureListener { error ->
                    runCatching { Log.w(TAG, "Unable to fetch FCM token", error) }
                }
        }.onFailure { error ->
            // FirebaseApp not initialised (e.g. JVM unit tests): keep the stored token, if any.
            runCatching { Log.w(TAG, "FirebaseMessaging unavailable", error) }
        }
        // No fallback to the device identifier: the backend can only push to an FCM token, so
        // until FCM answers there is simply no token to register.
        val legacyDeviceId = LegacyKeychain.getToken(KeychainToken.DEVICE_ID)
        if (legacyDeviceId != null && !isValidDeviceToken(legacyDeviceId)) {
            LegacyKeychain.deleteToken(KeychainToken.DEVICE_ID)
        }
    }

    /**
     * Tells the backend to stop pushing to this device for the current account
     * (`isActive: false`). Called on logout *before* the session is closed, since the request
     * needs it. Best effort: logout must go on even if this fails (offline, expired session).
     */
    suspend fun deactivateDeviceToken() {
        val token = deviceToken
        if (!isValidDeviceToken(token)) return
        val repository = UserRepository.shared
        if (!repository.isSessionValid()) return
        runCatching { repository.sendDevice(token, isActive = false) }
            .onFailure { error -> runCatching { Log.w(TAG, "Unable to deactivate device token", error) } }
    }

    /**
     * Re-registers the current FCM token with the backend (`PATCH /v1/user/device/token`) when the
     * token changes outside the onboarding/settings screens (FCM rotation, first fetch after launch).
     * Only for a valid session that has push notifications enabled, same as those screens.
     */
    fun syncDeviceTokenWithBackend() {
        val token = deviceToken
        if (!isValidDeviceToken(token)) return
        if (!SettingsStore.shared.enablePushNotifications) return
        val repository = UserRepository.shared
        if (!repository.isSessionValid()) return

        syncScope.launch {
            runCatching { repository.sendDevice(token) }
                .onFailure { error -> runCatching { Log.w(TAG, "Unable to register device token", error) } }
        }
    }

    fun createNotificationChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val channel = NotificationChannelCompat.Builder(
            CHANNEL_ID,
            NotificationManagerCompat.IMPORTANCE_HIGH
        )
            .setName(context.getString(R.string.push_channel_name))
            .setDescription(context.getString(R.string.push_channel_description))
            .build()
        NotificationManagerCompat.from(context).createNotificationChannel(channel)
    }

    /**
     * Extracts the push payload from the intent that opened [MainActivity]: either the one built by
     * PushNotificationService (foreground) or the one the system builds for a notification
     * message tapped while the app was in background (data keys arrive as extras plus `google.*`).
     */
    fun notificationData(intent: Intent?): Map<String, String>? {
        val extras = intent?.extras ?: return null
        val fromPush = extras.getBoolean(EXTRA_FROM_PUSH, false) ||
            extras.containsKey("google.message_id")
        if (!fromPush) return null
        return extras.keySet()
            .filterNot { it == EXTRA_FROM_PUSH || it.startsWith("google.") || it.startsWith("gcm.") }
            .mapNotNull { key -> extras.getString(key)?.let { key to it } }
            .toMap()
    }

    fun handleNotificationTap(data: Map<String, String>) {
        runCatching { Log.d(TAG, "User tapped notification with data: $data") }

        val link = data[KEY_URL]
        val reportId = data[KEY_REPORT_ID]
        when {
            !link.isNullOrBlank() -> DeepLinkRouter.shared.handleIncomingURL(Uri.parse(link))
            !reportId.isNullOrBlank() -> DeepLinkRouter.shared.openReport(reportId)
            data[KEY_ROUTE] == ROUTE_REPORTS -> DeepLinkRouter.shared.openMyReports()
        }
    }
}
