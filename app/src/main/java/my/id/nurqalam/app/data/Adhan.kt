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
            .setContentTitle(if (name == "Sahur") "Alarm sahur — 30 menit sebelum imsak" else "Waktu $name telah tiba")
            .setContentText("NurQalam — jadwal metode Kemenag")
            .setContentIntent(open).setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH).build()
        try { nm.notify(name.hashCode(), notif) } catch (_: SecurityException) { }
        // Putar suara adzan terpilih; Subuh memakai slot terpisah
        if (name in listOf("Subuh", "Dzuhur", "Ashar", "Maghrib", "Isya")) {
            val svc = Intent(ctx, AdhanPlayerService::class.java)
                .putExtra("name", name)
            try {
                if (Build.VERSION.SDK_INT >= 26) ctx.startForegroundService(svc)
                else ctx.startService(svc)
            } catch (_: Exception) { }
        }
    }
}

object AdhanScheduler {
    fun cancel(ctx: Context) {
        val am = ctx.getSystemService(AlarmManager::class.java)
        for (i in 0 until 5) {
            val pi = PendingIntent.getBroadcast(ctx, 100 + i,
                Intent(ctx, AdhanReceiver::class.java),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            am.cancel(pi)
        }
    }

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

object SahurAlarm {
    fun schedule(ctx: Context, imsak: String, enabled: Boolean) {
        val am = ctx.getSystemService(AlarmManager::class.java)
        val pi = PendingIntent.getBroadcast(ctx, 200,
            Intent(ctx, AdhanReceiver::class.java).putExtra("name", "Sahur"),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        if (!enabled) { am.cancel(pi); return }
        val parts = imsak.split(":"); if (parts.size != 2) return
        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, parts[0].toInt()); set(Calendar.MINUTE, parts[1].toInt())
            set(Calendar.SECOND, 0); add(Calendar.MINUTE, -30)
        }
        if (cal.timeInMillis <= System.currentTimeMillis()) cal.add(Calendar.DAY_OF_YEAR, 1)
        try {
            if (Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms())
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, cal.timeInMillis, pi)
            else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, cal.timeInMillis, pi)
        } catch (_: SecurityException) { }
    }
}

/** Putar audio adzan terpilih (Subuh terpisah dari adzan biasa). */
class AdhanPlayerService : android.app.Service() {
    private var player: android.media.MediaPlayer? = null
    override fun onBind(intent: Intent?): android.os.IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) { stopSelf(); return START_NOT_STICKY }
        val name = intent?.getStringExtra("name") ?: "Sholat"
        val slot = if (name == "Subuh") "subuh" else "biasa"
        val file = Repository(this).adhanFile(slot)
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel("adhan", "Adzan", NotificationManager.IMPORTANCE_HIGH))
        val stopPi = PendingIntent.getService(
            this, 301,
            Intent(this, AdhanPlayerService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val open = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val notif = NotificationCompat.Builder(this, "adhan")
            .setSmallIcon(R.drawable.ic_moon)
            .setContentTitle("Adzan $name")
            .setContentText(Repository(this).adhanSelectedName(slot))
            .setContentIntent(open)
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .addAction(R.drawable.ic_lucide_x, "Berhenti", stopPi)
            .build()
        if (android.os.Build.VERSION.SDK_INT >= 29) {
            startForeground(302, notif,
                if (android.os.Build.VERSION.SDK_INT >= 34)
                    android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
                else 0)
        } else startForeground(302, notif)
        if (file == null) { stopSelf(); return START_NOT_STICKY }
        player?.release()
        player = android.media.MediaPlayer().apply {
            setDataSource(file.absolutePath)
            setOnPreparedListener { it.start() }
            setOnCompletionListener { stopSelf() }
            setOnErrorListener { _, _, _ -> stopSelf(); true }
            prepareAsync()
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        player?.release(); player = null
        super.onDestroy()
    }

    companion object { const val ACTION_STOP = "my.id.nurqalam.ADHAN_STOP" }
}
