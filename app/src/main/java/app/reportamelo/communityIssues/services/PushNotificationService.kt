package app.reportamelo.communityIssues.services

import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.Intent
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import app.reportamelo.commons.AppPreferences
import app.reportamelo.communityIssues.MainActivity
import app.reportamelo.communityIssues.R
import app.reportamelo.communityIssues.helpers.AppNotificationManager
import app.reportamelo.network.KeychainService
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage

/**
 * Receives the push notifications the backend sends through FCM.
 *
 * - [onNewToken]: FCM issued/rotated the registration token → store it and re-register it with
 *   `PATCH /v1/user/device/token` when there is a session with push enabled.
 * - [onMessageReceived]: called for data messages, and for notification messages only while the
 *   app is in the foreground (in background the system shows those itself). Either way we post
 *   the notification so the user sees it; tapping it opens [MainActivity] with the data payload.
 */
class PushNotificationService : FirebaseMessagingService() {

    override fun onCreate() {
        super.onCreate()
        // FCM can start the process without MainActivity (no Application class initialises these).
        if (AppPreferences.appContext == null) {
            AppPreferences.init(applicationContext)
            KeychainService.init(applicationContext)
        }
    }

    override fun onNewToken(token: String) {
        runCatching { Log.d(TAG, "FCM token refreshed") }
        AppNotificationManager.updateDeviceToken(token)
        AppNotificationManager.syncDeviceTokenWithBackend()
    }

    override fun onMessageReceived(message: RemoteMessage) {
        val data = message.data
        val title = message.notification?.title ?: data[AppNotificationManager.KEY_TITLE]
        val body = message.notification?.body ?: data[AppNotificationManager.KEY_BODY]
        if (title.isNullOrBlank() && body.isNullOrBlank()) {
            runCatching { Log.d(TAG, "Silent push received: $data") }
            return
        }
        showNotification(title.orEmpty(), body.orEmpty(), data, message.messageId)
    }

    @SuppressLint("MissingPermission") // Checked through areNotificationsEnabled()
    private fun showNotification(
        title: String,
        body: String,
        data: Map<String, String>,
        messageId: String?
    ) {
        val notificationManager = NotificationManagerCompat.from(this)
        if (!notificationManager.areNotificationsEnabled()) return

        AppNotificationManager.createNotificationChannel(this)

        val tapIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(AppNotificationManager.EXTRA_FROM_PUSH, true)
            data.forEach { (key, value) -> putExtra(key, value) }
        }
        val notificationId = (messageId ?: System.currentTimeMillis().toString()).hashCode()
        val pendingIntent = PendingIntent.getActivity(
            this,
            notificationId,
            tapIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(this, AppNotificationManager.CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_notification)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        notificationManager.notify(notificationId, notification)
    }

    private companion object {
        const val TAG = "PushNotificationService"
    }
}
