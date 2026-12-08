package app.mosaic.android

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import app.mosaic.core.AppData
import app.mosaic.core.Days
import app.mosaic.core.HabitKind
import app.mosaic.core.Now
import app.mosaic.core.ScheduleKind
import app.mosaic.core.addWaterContainer
import app.mosaic.core.completeHabit
import kotlinx.coroutines.launch
import java.util.Calendar

object Notifications {
    const val CHANNEL = "reminders"

    fun createChannel(context: Context) {
        val nm = context.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel(CHANNEL, "Reminders", NotificationManager.IMPORTANCE_DEFAULT).apply {
            description = "Water, habits, morning plan and evening nudge"
        })
    }

    fun canPost(context: Context) = Build.VERSION.SDK_INT < 33 ||
        ContextCompat.checkSelfPermission(context, android.Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    fun openApp(context: Context, link: String): PendingIntent = PendingIntent.getActivity(
        context, link.hashCode(),
        Intent(context, MainActivity::class.java).putExtra(MainActivity.EXTRA_LINK, link).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    fun action(context: Context, kind: String, arg: String, notifId: Int): PendingIntent = PendingIntent.getBroadcast(
        context, (kind + arg).hashCode(),
        Intent(context, ActionReceiver::class.java).putExtra("kind", kind).putExtra("arg", arg).putExtra("notif", notifId),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    fun show(context: Context, id: Int, title: String, text: String, link: String, actions: List<Pair<String, PendingIntent>> = emptyList()) {
        if (!canPost(context)) return
        val b = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat)
            .setContentTitle(title)
            .setContentText(text)
            .setColor(0xFFFF6A3D.toInt())
            .setAutoCancel(true)
            .setContentIntent(openApp(context, link))
        actions.forEach { (label, pi) -> b.addAction(0, label, pi) }
        @Suppress("MissingPermission")
        NotificationManagerCompat.from(context).notify(id, b.build())
    }
}

/**
 * Every reminder schedules only its next occurrence. When it fires, [ReminderReceiver]
 * shows it (if still relevant) and calls [scheduleAll] again. Inexact alarms are fine
 * for nudges and need no special permission.
 */
object Reminders {
    private const val WATER = 1
    private const val MORNING = 2
    private const val EVENING = 3

    fun scheduleAll(context: Context, data: AppData) {
        val r = data.reminders
        set(context, WATER, "water", "", if (r.waterOn) nextWater(r.waterEveryMin, r.waterStart, r.waterEnd) else null)
        set(context, MORNING, "morning", "", if (r.morningOn) nextAt(r.morningMinute) else null)
        set(context, EVENING, "evening", "", if (r.eveningOn) nextAt(r.eveningMinute) else null)
        data.habits.forEach { h ->
            val at = h.reminderMinute
            set(context, habitCode(h.id), "habit", h.id, if (r.habitsOn && !h.archived && at != null) nextAt(at) else null)
        }
    }

    fun habitCode(id: String) = 1000 + (id.hashCode() and 0xFFFF)

    private fun set(context: Context, code: Int, kind: String, arg: String, at: Long?) {
        val am = context.getSystemService(AlarmManager::class.java)
        val pi = PendingIntent.getBroadcast(
            context, code,
            Intent(context, ReminderReceiver::class.java).putExtra("kind", kind).putExtra("arg", arg),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        if (at == null) am.cancel(pi) else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
    }

    private fun cal(minuteOfDay: Int, dayOffset: Int = 0): Long = Calendar.getInstance().apply {
        add(Calendar.DAY_OF_YEAR, dayOffset)
        set(Calendar.HOUR_OF_DAY, minuteOfDay / 60)
        set(Calendar.MINUTE, minuteOfDay % 60)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis

    private fun nextAt(minute: Int): Long {
        val t = cal(minute)
        return if (t > System.currentTimeMillis() + 30_000) t else cal(minute, 1)
    }

    private fun nextWater(every: Int, start: Int, end: Int): Long {
        val now = Now.minute()
        // Next slot on the grid start, start+every, ... so reminders land on predictable times.
        var slot = start
        while (slot <= now) slot += every
        return if (slot <= end) cal(slot) else cal(start, 1)
    }
}

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext as MosaicApp
        val data = app.store.data.value
        val days = Days(data)
        val today = days.today
        val d = days.day(today)
        val r = data.reminders
        when (intent.getStringExtra("kind")) {
            "water" -> {
                val goal = data.goals.waterMl
                val now = Now.minute()
                val pace = if (r.waterEnd > r.waterStart) ((now - r.waterStart).toDouble() / (r.waterEnd - r.waterStart)).coerceIn(0.0, 1.0) else 1.0
                val onPace = d.waterMl >= goal * pace
                if (d.waterMl < goal && !(r.waterSmart && onPace)) {
                    val actions = data.prefs.quickContainers.mapNotNull { id -> data.containers.firstOrNull { it.id == id } }.map {
                        "+${it.ml} ml" to Notifications.action(context, "water", it.id, 1)
                    }
                    Notifications.show(context, 1, "Time for water", "${d.waterMl} of $goal ml so far today", "water", actions)
                }
            }
            "morning" -> {
                val habits = d.habits.size
                val goals = days.activeGoals(d.date).size
                val body = listOfNotNull(
                    "$habits habit${if (habits == 1) "" else "s"}".takeIf { habits > 0 },
                    "$goals goal${if (goals == 1) "" else "s"}".takeIf { goals > 0 },
                ).joinToString(" and ").ifEmpty { "A fresh square to fill" }
                Notifications.show(context, 2, "Good morning", "$body today", "today")
            }
            "evening" -> {
                val missing = buildList {
                    if (d.weightKg == null) add("weight")
                    if (d.sleep == null) add("sleep")
                    if (d.checks.any { it.answer == null }) add("checks")
                    val open = d.habits.count { it.completion < 1.0 && it.habit.schedule.kind != ScheduleKind.TIMES_PER_WEEK }
                    if (open > 0) add("$open habits")
                }
                if (missing.isNotEmpty()) Notifications.show(context, 3, "Before bed", "Still open: ${missing.joinToString(", ")}", "today")
            }
            "habit" -> {
                val id = intent.getStringExtra("arg") ?: ""
                val hp = d.habits.firstOrNull { it.habit.id == id }
                if (hp != null && hp.completion < 1.0) {
                    val h = hp.habit
                    val label = if (h.kind == HabitKind.BOOL) "Done" else "Mark complete"
                    Notifications.show(
                        context, Reminders.habitCode(id), (h.icon + " " + h.name).trim(), "Time for this habit",
                        "today", listOf(label to Notifications.action(context, "habit", id, Reminders.habitCode(id))),
                    )
                }
            }
        }
        Reminders.scheduleAll(context, data)
    }
}

/** Notification action buttons: log without opening the app. */
class ActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext as MosaicApp
        val kind = intent.getStringExtra("kind")
        val arg = intent.getStringExtra("arg") ?: return
        val notif = intent.getIntExtra("notif", 0)
        val today = Now.today()
        when (kind) {
            "water" -> app.store.update { it.addWaterContainer(today, arg) }
            "habit" -> app.store.update { it.completeHabit(arg, today) }
        }
        NotificationManagerCompat.from(context).cancel(notif)
        val pending = goAsync()
        app.scope.launch {
            try { app.store.flush() } finally { pending.finish() }
        }
    }
}

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        Reminders.scheduleAll(context, MosaicApp.store(context).data.value)
    }
}
