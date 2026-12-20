package com.example.notify

import android.Manifest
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
import com.example.MainActivity
import com.example.R
import com.example.domain.SanctuarySchedule
import java.util.Calendar

/**
 * Battery-friendly, Play-policy-compliant scheduler for optional dawn and night
 * sanctuary invitations using inexact repeating alarms (no exact-alarm permission).
 */
object SanctuaryReminders {
    const val CHANNEL_ID = "sanctuary_gentle"
    private const val ACTION_DAWN = "com.example.notify.ACTION_DAWN"
    private const val ACTION_NIGHT = "com.example.notify.ACTION_NIGHT"
    private const val REQ_DAWN = 4101
    private const val REQ_NIGHT = 4102

    fun hasPermission(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return true
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val mgr = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        if (mgr.getNotificationChannel(CHANNEL_ID) != null) return
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Invitaciones del santuario",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "Avisos suaves y opcionales al alba o a la noche."
            enableVibration(false)
            setSound(null, null)
        }
        mgr.createNotificationChannel(channel)
    }

    fun sync(context: Context, schedule: SanctuarySchedule) {
        ensureChannel(context)
        val alarm = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        scheduleOrCancel(alarm, context, schedule.dawnEnabled, schedule.dawnHour, schedule.dawnMinute, ACTION_DAWN, REQ_DAWN)
        scheduleOrCancel(alarm, context, schedule.nightEnabled, schedule.nightHour, schedule.nightMinute, ACTION_NIGHT, REQ_NIGHT)
    }

    private fun scheduleOrCancel(
        alarm: AlarmManager,
        context: Context,
        enabled: Boolean,
        hour: Int,
        minute: Int,
        action: String,
        reqCode: Int
    ) {
        val intent = Intent(context, SanctuaryReminderReceiver::class.java).apply { this.action = action }
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        val pending = PendingIntent.getBroadcast(context, reqCode, intent, flags)
        alarm.cancel(pending)
        if (!enabled || !hasPermission(context)) return

        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, hour.coerceIn(0, 23))
            set(Calendar.MINUTE, minute.coerceIn(0, 59))
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (timeInMillis <= System.currentTimeMillis()) {
                add(Calendar.DAY_OF_YEAR, 1)
            }
        }
        runCatching {
            alarm.setInexactRepeating(
                AlarmManager.RTC_WAKEUP,
                cal.timeInMillis,
                AlarmManager.INTERVAL_DAY,
                pending
            )
        }
    }

    fun showNotification(context: Context, isDawn: Boolean) {
        if (!hasPermission(context)) return
        ensureChannel(context)
        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pi = PendingIntent.getActivity(
            context,
            if (isDawn) 4201 else 4202,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val title = if (isDawn) "Primera luz en tu santuario" else "El farol de la noche ya respira"
        val body = if (isDawn) {
            "Cinco minutos de suspiro y una intención bastan para abrir el día."
        } else {
            "Deja que la luz baje contigo y guarda una calma pequeña antes de dormir."
        }
        val note = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(body)
            .setContentIntent(pi)
            .setAutoCancel(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .build()
        runCatching {
            NotificationManagerCompat.from(context).notify(if (isDawn) 4301 else 4302, note)
        }
    }
}

class SanctuaryReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val isDawn = intent.action == "com.example.notify.ACTION_DAWN"
        SanctuaryReminders.showNotification(context, isDawn)
    }
}
