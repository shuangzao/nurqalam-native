package my.id.nurqalam.app.data

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import my.id.nurqalam.app.R
import my.id.nurqalam.app.presentation.MainActivity
import java.util.Calendar

class AdhanReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        val name = intent.getStringExtra("name") ?: "Sholat"
        val nm = ctx.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel("adhan", "Adzan", NotificationManager.IMPORTANCE_HIGH))
        val open = PendingIntent.getActivity(ctx, 0, Intent(ctx, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val notif = NotificationCompat.Builder(ctx, "adhan")
            .setSmallIcon(R.drawable.ic_moon)
            .setContentTitle("Waktu $name telah tiba")
            .setContentText("NurQalam — jadwal metode Kemenag")
            .setContentIntent(open).setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH).build()
        try { nm.notify(name.hashCode(), notif) } catch (_: SecurityException) { }
    }
}

object AdhanScheduler {
    fun schedule(ctx: Context, times: List<Pair<String, String>>) {
        val am = ctx.getSystemService(AlarmManager::class.java)
        val now = System.currentTimeMillis()
        times.filter { it.first in listOf("Subuh", "Dzuhur", "Ashar", "Maghrib", "Isya") }
            .forEachIndexed { i, (name, hm) ->
                val parts = hm.split(":"); if (parts.size != 2) return@forEachIndexed
                val cal = Calendar.getInstance().apply {
                    set(Calendar.HOUR_OF_DAY, parts[0].toInt()); set(Calendar.MINUTE, parts[1].toInt())
                    set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
                }
                if (cal.timeInMillis <= now) return@forEachIndexed
                val pi = PendingIntent.getBroadcast(ctx, 100 + i,
                    Intent(ctx, AdhanReceiver::class.java).putExtra("name", name),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
                try {
                    if (Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms())
                        am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, cal.timeInMillis, pi)
                    else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, cal.timeInMillis, pi)
                } catch (_: SecurityException) { }
            }
    }
}
