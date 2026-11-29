package com.ahmedtaha.hydrate.reminder

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.ahmedtaha.hydrate.MainActivity
import com.ahmedtaha.hydrate.R
import com.ahmedtaha.hydrate.core.designsystem.formatNumber

private const val REMINDER_CHANNEL = "reminders"
private const val REMINDER_NOTIFICATION_ID = 1

/** Idempotent; called from HydrateApp.onCreate. */
fun createReminderChannel(context: Context) {
  val channel =
    NotificationChannel(
      REMINDER_CHANNEL,
      context.getString(R.string.channel_reminders),
      NotificationManager.IMPORTANCE_DEFAULT,
    )
  context.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
}

// ponytail: one fixed line; rotating copy and the Record/Snooze actions arrive with #12.
fun postReminder(context: Context, remainingMl: Int) {
  if (
    Build.VERSION.SDK_INT >= 33 &&
      ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
        PackageManager.PERMISSION_GRANTED
  ) {
    return
  }
  val open =
    PendingIntent.getActivity(
      context,
      0,
      Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
      PendingIntent.FLAG_IMMUTABLE,
    )
  val notification =
    NotificationCompat.Builder(context, REMINDER_CHANNEL)
      .setSmallIcon(R.drawable.ic_stat_drop)
      .setContentTitle(context.getString(R.string.reminder_title))
      .setContentText(context.getString(R.string.reminder_text, formatNumber(remainingMl)))
      .setContentIntent(open)
      .setAutoCancel(true)
      .build()
  NotificationManagerCompat.from(context).notify(REMINDER_NOTIFICATION_ID, notification)
}
