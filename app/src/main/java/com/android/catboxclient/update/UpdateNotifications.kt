package com.android.catboxclient.update

import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationChannelCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.net.toUri
import com.android.catboxclient.R

/** 「有新版本」的通知。和上傳通知分開，使用者可以單獨關閉這類通知。 */
object UpdateNotifications {
    private const val CHANNEL_ID = "updates"

    private const val NOTIFICATION_ID = 3001

    @SuppressLint("MissingPermission")
    fun notifyAvailable(context: Context) {
        val manager = NotificationManagerCompat.from(context)
        if (!manager.areNotificationsEnabled()) return

        manager.createNotificationChannel(
            NotificationChannelCompat.Builder(
                CHANNEL_ID,
                NotificationManagerCompat.IMPORTANCE_DEFAULT
            )
                .setName(context.getString(R.string.notification_channel_updates))
                .build()
        )

        // 一般的 ACTION_VIEW 會交給預設瀏覽器（不是 Custom Tab）
        val openReleasePage = PendingIntent.getActivity(
            context,
            0,
            Intent(Intent.ACTION_VIEW, UpdateChecker.RELEASES_PAGE_URL.toUri()),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_update)
            .setContentTitle(context.getString(R.string.update_available))
            .setContentText(context.getString(R.string.update_tap_to_download))
            .setContentIntent(openReleasePage)
            .setAutoCancel(true)
            .build()

        manager.notify(NOTIFICATION_ID, notification)
    }
}