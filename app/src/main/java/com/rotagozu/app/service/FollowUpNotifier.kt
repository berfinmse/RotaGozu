package com.rotagozu.app.service

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.rotagozu.app.MainActivity
import com.rotagozu.app.R

/** Yürüyüş bitince türü bilinmeyen tespitler için "Burada ne vardı?" bildirimi gönderir. */
class FollowUpNotifier(private val context: Context) {

    private val manager = context.getSystemService(NotificationManager::class.java)

    fun ask(pointIds: List<String>) {
        if (!canNotify()) return
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, "Tespit soruları", NotificationManager.IMPORTANCE_DEFAULT),
        )
        pointIds.forEach { pointId ->
            // Etiket olarak nokta kimliği verildiği için her nokta ayrı bir bildirim olur.
            manager.notify(
                pointId,
                NOTIFICATION_ID,
                NotificationCompat.Builder(context, CHANNEL_ID)
                    .setSmallIcon(R.drawable.ic_warning)
                    .setContentTitle("Burada ne vardı?")
                    .setContentText("Yürüyüşünde bir sarsıntı algılandı. Fotoğraf ekleyip türünü seç.")
                    .setContentIntent(openReportIntent(pointId))
                    .setAutoCancel(true)
                    .build(),
            )
        }
    }

    private fun openReportIntent(pointId: String): PendingIntent {
        val intent = Intent(context, MainActivity::class.java)
            .putExtra(MainActivity.EXTRA_REPORT_POINT_ID, pointId)
            .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        return PendingIntent.getActivity(
            context,
            pointId.hashCode(),
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
    }

    private fun canNotify() = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
        PackageManager.PERMISSION_GRANTED

    private companion object {
        const val CHANNEL_ID = "follow_up"
        const val NOTIFICATION_ID = 2
    }
}
