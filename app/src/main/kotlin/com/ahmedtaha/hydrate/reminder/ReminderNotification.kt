package com.ahmedtaha.hydrate.reminder

import android.Manifest
import android.app.Notification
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
import java.time.Instant
import java.util.Locale
import kotlin.random.Random

private const val REMINDER_CHANNEL = "reminders"
private const val REMINDER_NOTIFICATION_ID = 1
private const val REQUEST_OPEN = 0
private const val REQUEST_RECORD = 1
private const val REQUEST_SNOOZE = 2
private const val ADDED_TIMEOUT_MS = 4_000L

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

/** Posts the Reminder notification with rotating copy and Record / Snooze actions. */
fun postReminder(context: Context, remainingMl: Int, firstQuickAmountMl: Int, now: Instant) {
  val lines = context.resources.getStringArray(R.array.reminder_lines)
  val line = lines[Random(now.epochSecond / 60).nextInt(lines.size)]
  val body = String.format(Locale.getDefault(), line, formatNumber(remainingMl))
  val flags = PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT

  val open =
    PendingIntent.getActivity(
      context,
      REQUEST_OPEN,
      Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
      PendingIntent.FLAG_IMMUTABLE,
    )
  val recordIntent =
    PendingIntent.getBroadcast(
      context,
      REQUEST_RECORD,
      Intent(context, NotificationActionReceiver::class.java)
        .setAction(NotificationActionReceiver.ACTION_RECORD)
        .putExtra(NotificationActionReceiver.EXTRA_AMOUNT_ML, firstQuickAmountMl),
      flags,
    )
  val snoozeIntent =
    PendingIntent.getBroadcast(
      context,
      REQUEST_SNOOZE,
      Intent(context, NotificationActionReceiver::class.java).setAction(NotificationActionReceiver.ACTION_SNOOZE),
      flags,
    )

  val notification =
    NotificationCompat.Builder(context, REMINDER_CHANNEL)
      .setSmallIcon(R.drawable.ic_stat_drop)
      .setContentTitle(context.getString(R.string.reminder_title))
      .setContentText(body)
      .setContentIntent(open)
      .setAutoCancel(true)
      .addAction(0, context.getString(R.string.reminder_action_record, formatNumber(firstQuickAmountMl)), recordIntent)
      .addAction(0, context.getString(R.string.reminder_action_snooze), snoozeIntent)
      .build()
  notifyReminder(context, notification)
}

/** Replaces the Reminder with a silent, auto-canceling confirmation after a notification Intake. */
fun postAddedConfirmation(context: Context, amountMl: Int) {
  val notification =
    NotificationCompat.Builder(context, REMINDER_CHANNEL)
      .setSmallIcon(R.drawable.ic_stat_drop)
      .setContentTitle(context.getString(R.string.reminder_added, formatNumber(amountMl)))
      .setSilent(true)
      .setTimeoutAfter(ADDED_TIMEOUT_MS)
      .setAutoCancel(true)
      .build()
  notifyReminder(context, notification)
}

/** Cancels any active Reminder notification. */
fun cancelReminderNotification(context: Context) {
  NotificationManagerCompat.from(context).cancel(REMINDER_NOTIFICATION_ID)
}

private fun notifyReminder(context: Context, notification: Notification) {
  if (
    Build.VERSION.SDK_INT >= 33 &&
      ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
        PackageManager.PERMISSION_GRANTED
  ) {
    return
  }
  NotificationManagerCompat.from(context).notify(REMINDER_NOTIFICATION_ID, notification)
}
