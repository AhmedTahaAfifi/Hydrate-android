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
import com.ahmedtaha.hydrate.core.designsystem.formatVolume
import com.ahmedtaha.hydrate.settings.VolumeUnit
import java.time.Instant
import java.util.Locale
import kotlin.random.Random

private const val REMINDER_CHANNEL = "reminders"
private const val GOAL_REACHED_CHANNEL = "goal_reached"
private const val REMINDER_NOTIFICATION_ID = 1
private const val GOAL_REACHED_NOTIFICATION_ID = 2
private const val REQUEST_OPEN = 0
private const val REQUEST_RECORD = 1
private const val REQUEST_SNOOZE = 2
private const val ADDED_TIMEOUT_MS = 4_000L

/** Idempotent; called from HydrateApp.onCreate. */
fun createNotificationChannels(context: Context) {
  context.getSystemService(NotificationManager::class.java).createNotificationChannels(
    listOf(
      NotificationChannel(
        REMINDER_CHANNEL,
        context.getString(R.string.channel_reminders),
        NotificationManager.IMPORTANCE_DEFAULT,
      ),
      NotificationChannel(
        GOAL_REACHED_CHANNEL,
        context.getString(R.string.channel_goal_reached),
        NotificationManager.IMPORTANCE_LOW,
      ),
    )
  )
}

/** Posts the Reminder notification with rotating copy and Record / Snooze actions. */
fun postReminder(context: Context, remainingMl: Int, firstQuickAmountMl: Int, unit: VolumeUnit, now: Instant) {
  val resources = context.resources
  val lines = resources.getStringArray(R.array.reminder_lines)
  val line = lines[Random(now.epochSecond / 60).nextInt(lines.size)]
  val body = String.format(Locale.getDefault(), line, formatVolume(resources, remainingMl, unit))
  val flags = PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT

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
      .setContentIntent(openAppIntent(context))
      .setAutoCancel(true)
      .addAction(0, context.getString(R.string.reminder_action_record, formatVolume(resources, firstQuickAmountMl, unit)), recordIntent)
      .addAction(0, context.getString(R.string.reminder_action_snooze), snoozeIntent)
      .build()
  notifyIfAllowed(context, REMINDER_NOTIFICATION_ID, notification)
}

/** Replaces the Reminder with a silent, auto-canceling confirmation after a notification Intake. */
fun postAddedConfirmation(context: Context, amountMl: Int, unit: VolumeUnit) {
  val notification =
    NotificationCompat.Builder(context, REMINDER_CHANNEL)
      .setSmallIcon(R.drawable.ic_stat_drop)
      .setContentTitle(context.getString(R.string.reminder_added, formatVolume(context.resources, amountMl, unit)))
      .setSilent(true)
      .setTimeoutAfter(ADDED_TIMEOUT_MS)
      .setAutoCancel(true)
      .build()
  notifyIfAllowed(context, REMINDER_NOTIFICATION_ID, notification)
}

/** Posts a quiet confirmation when the current Hydration Day's Progress first meets the Daily Goal. */
fun postGoalReached(context: Context) {
  val notification =
    NotificationCompat.Builder(context, GOAL_REACHED_CHANNEL)
      .setSmallIcon(R.drawable.ic_stat_drop)
      .setContentTitle(context.getString(R.string.goal_reached))
      .setContentText(context.getString(R.string.goal_reached_body))
      .setContentIntent(openAppIntent(context))
      .setAutoCancel(true)
      .build()
  notifyIfAllowed(context, GOAL_REACHED_NOTIFICATION_ID, notification)
}

/** Cancels any active Reminder notification. */
fun cancelReminderNotification(context: Context) {
  NotificationManagerCompat.from(context).cancel(REMINDER_NOTIFICATION_ID)
}

/** Cancels any active Goal reached notification. */
fun cancelGoalReachedNotification(context: Context) {
  NotificationManagerCompat.from(context).cancel(GOAL_REACHED_NOTIFICATION_ID)
}

private fun openAppIntent(context: Context): PendingIntent =
  PendingIntent.getActivity(
    context,
    REQUEST_OPEN,
    Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
  )

private fun notifyIfAllowed(context: Context, id: Int, notification: Notification) {
  if (
    Build.VERSION.SDK_INT >= 33 &&
      ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
        PackageManager.PERMISSION_GRANTED
  ) {
    return
  }
  NotificationManagerCompat.from(context).notify(id, notification)
}
