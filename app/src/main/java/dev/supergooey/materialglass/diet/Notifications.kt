package dev.supergooey.materialglass.diet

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
import dev.supergooey.materialglass.MainActivity
import dev.supergooey.materialglass.R
import java.util.Calendar

object ReminderScheduler {
    const val CHANNEL_ID = "nourish_reminders"
    const val ACTION_REMINDER = "app.nourish.diet.ACTION_REMINDER"
    const val EXTRA_TYPE = "type"

    private const val ID_BREAKFAST = 101
    private const val ID_LUNCH = 102
    private const val ID_DINNER = 103
    private const val ID_WATER = 104
    private const val ID_MOTIVATION = 105

    fun ensureChannel(context: Context) {
        val mgr = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val ch = NotificationChannel(
            CHANNEL_ID,
            "Nourish Reminders",
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
            description = "Öğün, su ve motivasyon hatırlatıcıları"
        }
        mgr.createNotificationChannel(ch)
    }

    fun sync(
        context: Context,
        mealReminders: Boolean,
        waterReminders: Boolean,
        motivationReminders: Boolean,
        motivationHour: Int,
    ) {
        ensureChannel(context)
        if (mealReminders) {
            scheduleDaily(context, ID_BREAKFAST, 9, 0, "breakfast")
            scheduleDaily(context, ID_LUNCH, 13, 0, "lunch")
            scheduleDaily(context, ID_DINNER, 19, 0, "dinner")
        } else {
            cancel(context, ID_BREAKFAST)
            cancel(context, ID_LUNCH)
            cancel(context, ID_DINNER)
        }
        if (waterReminders) {
            scheduleDaily(context, ID_WATER, 11, 30, "water")
        } else {
            cancel(context, ID_WATER)
        }
        if (motivationReminders) {
            scheduleDaily(context, ID_MOTIVATION, motivationHour.coerceIn(7, 23), 0, "motivation")
        } else {
            cancel(context, ID_MOTIVATION)
        }
    }

    private fun scheduleDaily(context: Context, reqCode: Int, hour: Int, minute: Int, type: String) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (timeInMillis <= System.currentTimeMillis()) add(Calendar.DAY_OF_YEAR, 1)
        }
        val pi = PendingIntent.getBroadcast(
            context,
            reqCode,
            Intent(context, ReminderReceiver::class.java).apply {
                action = ACTION_REMINDER
                putExtra(EXTRA_TYPE, type)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        am.setInexactRepeating(AlarmManager.RTC_WAKEUP, cal.timeInMillis, AlarmManager.INTERVAL_DAY, pi)
    }

    private fun cancel(context: Context, reqCode: Int) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val pi = PendingIntent.getBroadcast(
            context,
            reqCode,
            Intent(context, ReminderReceiver::class.java).apply { action = ACTION_REMINDER },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        am.cancel(pi)
    }
}

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED) {
            val prefs = context.getSharedPreferences("nourish", Context.MODE_PRIVATE)
            ReminderScheduler.sync(
                context,
                mealReminders = prefs.getBoolean("mealReminders", false),
                waterReminders = prefs.getBoolean("waterReminders", false),
                motivationReminders = prefs.getBoolean("motivationReminders", false),
                motivationHour = prefs.getInt("motivationHour", 20),
            )
            return
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, android.Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return

        ReminderScheduler.ensureChannel(context)
        val type = intent.getStringExtra(ReminderScheduler.EXTRA_TYPE) ?: "motivation"
        val (title, body, id) = when (type) {
            "breakfast" -> Triple("Günaydın 🍳", "Kahvaltını sesli veya tek dokunuşla kaydetmeyi unutma!", 201)
            "lunch" -> Triple("Öğle yemeği vakti 🥗", "Bugünkü protein ve kalori hedefine bir adım daha yaklaş.", 202)
            "dinner" -> Triple("Akşam yemeği 🍽️", "Kalan makrolarına göre AI Koç'tan pratik tarif isteyebilirsin.", 203)
            "water" -> Triple("Su molası 💧", "Bir bardak su içip widget'tan +1 dokunabilirsin.", 204)
            else -> Triple("Bugün harika gidiyorsun ✨", "Küçük ve tutarlı adımlar büyük değişim yaratır. Günlük özetini kontrol et!", 205)
        }
        val openApp = PendingIntent.getActivity(
            context,
            id,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notif = NotificationCompat.Builder(context, ReminderScheduler.CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(body)
            .setContentIntent(openApp)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .build()
        runCatching { NotificationManagerCompat.from(context).notify(id, notif) }
    }
}
