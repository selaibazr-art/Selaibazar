package com.example.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R

object StoreNotificationHelper {

    const val CHANNEL_ORDERS = "selaibazar_orders"
    const val CHANNEL_OFFERS = "selaibazar_offers"

    const val EXTRA_ROUTE = "extra_route"
    const val EXTRA_TARGET_ID = "extra_target_id"

    fun createChannels(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

            val ordersChannel = NotificationChannel(
                CHANNEL_ORDERS,
                context.getString(R.string.notif_channel_orders_name),
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = context.getString(R.string.notif_channel_orders_desc)
                enableVibration(true)
            }

            val offersChannel = NotificationChannel(
                CHANNEL_OFFERS,
                context.getString(R.string.notif_channel_offers_name),
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = context.getString(R.string.notif_channel_offers_desc)
                enableVibration(false)
            }

            manager.createNotificationChannel(ordersChannel)
            manager.createNotificationChannel(offersChannel)
        }
    }

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            NotificationManagerCompat.from(context).areNotificationsEnabled()
        }
    }

    fun postOrderNotification(
        context: Context,
        notificationId: Int,
        title: String,
        body: String,
        orderId: String
    ) {
        postNotification(
            context = context,
            channelId = CHANNEL_ORDERS,
            notificationId = notificationId,
            title = title,
            body = body,
            route = "orders",
            targetId = orderId
        )
    }

    fun postOfferNotification(
        context: Context,
        notificationId: Int,
        title: String,
        body: String,
        productId: String = ""
    ) {
        postNotification(
            context = context,
            channelId = CHANNEL_OFFERS,
            notificationId = notificationId,
            title = title,
            body = body,
            route = if (productId.isNotBlank()) "product" else "notifications",
            targetId = productId
        )
    }

    private fun postNotification(
        context: Context,
        channelId: String,
        notificationId: Int,
        title: String,
        body: String,
        route: String,
        targetId: String
    ) {
        if (!hasNotificationPermission(context)) return
        createChannels(context)

        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_ROUTE, route)
            putExtra(EXTRA_TARGET_ID, targetId)
        }

        val pendingIntent = PendingIntent.getActivity(
            context,
            notificationId,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(
                if (channelId == CHANNEL_ORDERS) NotificationCompat.PRIORITY_HIGH
                else NotificationCompat.PRIORITY_DEFAULT
            )
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        runCatching {
            NotificationManagerCompat.from(context).notify(notificationId, notification)
        }
    }

    fun openAppNotificationSettings(context: Context) {
        val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            }
        } else {
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = Uri.fromParts("package", context.packageName, null)
            }
        }.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(intent) }
    }
}
