package my.id.nurqalam.app.data

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import my.id.nurqalam.app.R
import my.id.nurqalam.app.presentation.MainActivity
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

/** Widget layar utama: sholat berikutnya + tombol dzikir +1 interaktif. */
class NurQalamWidget : AppWidgetProvider() {
    override fun onUpdate(ctx: Context, mgr: AppWidgetManager, ids: IntArray) {
        ids.forEach { update(ctx, mgr, it) }
    }

    override fun onReceive(ctx: Context, intent: Intent) {
        super.onReceive(ctx, intent)
        if (intent.action == ACTION_DZIKIR) {
            val prefs = ctx.getSharedPreferences("nurqalam", Context.MODE_PRIVATE)
            prefs.edit().putInt("dzikir_count", prefs.getInt("dzikir_count", 0) + 1).apply()
            val mgr = AppWidgetManager.getInstance(ctx)
            mgr.getAppWidgetIds(ComponentName(ctx, NurQalamWidget::class.java))
                .forEach { update(ctx, mgr, it) }
        }
    }

    companion object {
        const val ACTION_DZIKIR = "my.id.nurqalam.app.WIDGET_DZIKIR"

        fun update(ctx: Context, mgr: AppWidgetManager, id: Int) {
            val prefs = ctx.getSharedPreferences("nurqalam", Context.MODE_PRIVATE)
            val views = RemoteViews(ctx.packageName, R.layout.widget_nurqalam)
            val (judul, detail) = nextPrayer(prefs)
            views.setTextViewText(R.id.widget_next, judul)
            views.setTextViewText(R.id.widget_detail, detail)
            views.setTextViewText(
                R.id.widget_dzikir, "Dzikir ${prefs.getInt("dzikir_count", 0)}")
            val open = PendingIntent.getActivity(
                ctx, 0, Intent(ctx, MainActivity::class.java),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            views.setOnClickPendingIntent(R.id.widget_root, open)
            val dzikir = PendingIntent.getBroadcast(
                ctx, 1, Intent(ctx, NurQalamWidget::class.java).setAction(ACTION_DZIKIR),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            views.setOnClickPendingIntent(R.id.widget_tap, dzikir)
            mgr.updateAppWidget(id, views)
        }

        private fun nextPrayer(prefs: android.content.SharedPreferences): Pair<String, String> {
            val today = SimpleDateFormat("dd-MM-yyyy", Locale.US)
                .format(Calendar.getInstance().time)
            val raw = prefs.all.entries
                .firstOrNull { it.key.startsWith("prayer_$today") }?.value as? String
                ?: return "NurQalam" to "Buka aplikasi untuk jadwal sholat"
            return runCatching {
                val t = JSONObject(raw).getJSONObject("data").getJSONObject("timings")
                val names = listOf(
                    "Fajr" to "Subuh", "Dhuhr" to "Dzuhur", "Asr" to "Ashar",
                    "Maghrib" to "Maghrib", "Isha" to "Isya")
                val now = Calendar.getInstance()
                val nowMin = now.get(Calendar.HOUR_OF_DAY) * 60 + now.get(Calendar.MINUTE)
                val next = names.map { (k, label) ->
                    val hm = t.getString(k).take(5).split(":")
                    label to (hm[0].toInt() * 60 + hm[1].toInt())
                }.firstOrNull { it.second > nowMin }
                if (next == null) "Isya selesai" to "Subuh besok, istirahat yang cukup"
                else {
                    val sisa = next.second - nowMin
                    "${next.first} ${"%02d:%02d".format(next.second / 60, next.second % 60)}" to
                        "Sholat berikutnya • ${sisa / 60} jam ${sisa % 60} menit lagi"
                }
            }.getOrElse { "NurQalam" to "Ketuk untuk membuka" }
        }
    }
}
