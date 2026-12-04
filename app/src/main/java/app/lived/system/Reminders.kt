package app.lived.system

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.app.Notification
import app.lived.LivedApplication
import app.lived.R
import app.lived.data.Item
import app.lived.data.Sections
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

/**
 * "A year ago today…" notifications. A gentle daily check (inexact, so it costs nothing in
 * battery) looks for memories lived on this day in an earlier year.
 */
object Reminders {
    private const val CHANNEL = "anniversaries"
    private const val ACTION_CHECK = "app.lived.action.CHECK_ANNIVERSARIES"

    fun sync(context: Context, enabled: Boolean) {
        val alarms = context.getSystemService(AlarmManager::class.java) ?: return
        val pending = checkIntent(context)
        if (!enabled) {
            alarms.cancel(pending)
            return
        }
        ensureChannel(context)
        // Next 9:30 in the morning: a calm moment to be reminded of something nice.
        val now = LocalDateTime.now()
        var next = now.toLocalDate().atTime(LocalTime.of(9, 30))
        if (!next.isAfter(now)) next = next.plusDays(1)
        val at = next.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        alarms.setInexactRepeating(AlarmManager.RTC, at, AlarmManager.INTERVAL_DAY, pending)
    }

    private fun checkIntent(context: Context): PendingIntent = PendingIntent.getBroadcast(
        context, 0,
        Intent(context, ReminderReceiver::class.java).setAction(ACTION_CHECK),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    private fun ensureChannel(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        if (manager.getNotificationChannel(CHANNEL) != null) return
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL, "On this day", NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = "A note when something you lived happened on this day in an earlier year"
            },
        )
    }

    fun canNotify(context: Context): Boolean =
        context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    /** Posts one notification per anniversary today. */
    fun checkNow(context: Context) {
        val data = (context.applicationContext as LivedApplication).repository.state.value
        if (!data.remindersEnabled || !canNotify(context)) return
        val today = LocalDate.now()
        Sections.anniversaries(data.items, today).forEach { item ->
            notifyFor(context, item, today.year - LocalDate.ofEpochDay(item.livedOn!!).year)
        }
    }

    /** Shows what a reminder looks like, using a real memory. */
    fun preview(context: Context, item: Item): Boolean {
        if (!canNotify(context) || item.livedOn == null) return false
        notifyFor(context, item, years = maxOf(1, LocalDate.now().year - LocalDate.ofEpochDay(item.livedOn).year))
        return true
    }

    private fun notifyFor(context: Context, item: Item, years: Int) {
        ensureChannel(context)
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        val title = if (years == 1) "A year ago today" else "$years years ago today"
        val body = buildString {
            append(item.title)
            item.place?.let { append(" · ").append(it.name) }
        }
        val builder = Notification.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(body)
            .setColor(0xFF2F4B3C.toInt())
            .setAutoCancel(true)
            .setContentIntent(DeepLink.pendingIntent(context, DeepLink.Memory(item.id), item.id.hashCode()))
        val photo = item.photo?.let { runCatching { BitmapFactory.decodeFile(it) }.getOrNull() }
        when {
            photo != null -> builder.setLargeIcon(photo).setStyle(Notification.BigPictureStyle().bigPicture(photo).setSummaryText(body))
            item.note.isNotBlank() -> builder.setStyle(Notification.BigTextStyle().bigText("$body\n${item.note}"))
        }
        manager.notify(item.id.hashCode(), builder.build())
    }
}

/** Fires the daily check, and re-arms it after a reboot or an app update. */
class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val enabled = (context.applicationContext as LivedApplication).repository.state.value.remindersEnabled
        when (intent.action) {
            Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_MY_PACKAGE_REPLACED -> Reminders.sync(context, enabled)
            else -> Reminders.checkNow(context)
        }
    }
}
