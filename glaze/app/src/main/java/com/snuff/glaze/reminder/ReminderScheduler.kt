package com.snuff.glaze.reminder

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.snuff.glaze.data.model.TodoReminder
import java.time.DayOfWeek
import java.time.ZonedDateTime

object ReminderScheduler {

    fun schedule(context: Context, reminder: TodoReminder, todoTitle: String) {
        if (!reminder.enabled || reminder.deletedAt != null) {
            cancel(context, reminder.id)
            return
        }
        val triggerAt = nextTriggerMillis(reminder) ?: return
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, ReminderReceiver::class.java).apply {
            putExtra(ReminderReceiver.EXTRA_REMINDER_ID, reminder.id)
            putExtra(ReminderReceiver.EXTRA_TODO_ID, reminder.todoId)
            putExtra(ReminderReceiver.EXTRA_TODO_TITLE, todoTitle)
        }
        val pi = PendingIntent.getBroadcast(
            context,
            reminder.id.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        runCatching {
            val canExact = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                am.canScheduleExactAlarms()
            } else true
            if (canExact) {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi)
            } else {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi)
            }
        }.getOrNull()
    }

    fun cancel(context: Context, reminderId: String) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, ReminderReceiver::class.java)
        val pi = PendingIntent.getBroadcast(
            context,
            reminderId.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        runCatching { am.cancel(pi) }.getOrNull()
    }

    private fun nextTriggerMillis(reminder: TodoReminder): Long? {
        val now = ZonedDateTime.now()
        val mask = if (reminder.weekdayMask == 0) 0b1111111 else reminder.weekdayMask
        for (offset in 0..7) {
            val candidateDate = now.toLocalDate().plusDays(offset.toLong())
            val bit = when (candidateDate.dayOfWeek) {
                DayOfWeek.MONDAY -> 0
                DayOfWeek.TUESDAY -> 1
                DayOfWeek.WEDNESDAY -> 2
                DayOfWeek.THURSDAY -> 3
                DayOfWeek.FRIDAY -> 4
                DayOfWeek.SATURDAY -> 5
                DayOfWeek.SUNDAY -> 6
                null -> continue
            }
            if ((mask and (1 shl bit)) == 0) continue
            val candidate = candidateDate.atTime(reminder.hour.coerceIn(0, 23), reminder.minute.coerceIn(0, 59))
                .atZone(now.zone)
            if (candidate.isAfter(now.plusSeconds(2))) {
                return candidate.toInstant().toEpochMilli()
            }
        }
        return null
    }
}
