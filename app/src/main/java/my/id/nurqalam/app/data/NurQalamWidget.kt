package my.id.nurqalam.app.data

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.widget.RemoteViews
import my.id.nurqalam.app.R
import my.id.nurqalam.app.presentation.MainActivity
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.time.chrono.HijrahDate
import java.time.format.DateTimeFormatter
import java.util.Calendar
import java.util.Locale

/**
 * Widget liquid-glass NurQalam.
 * RemoteViews tidak mendukung blur latar sungguhan; efek kaca dibuat dari
 * gradient translusen, highlight, border terang, dan kartu berlapis.
 */
class NurQalamWidget : AppWidgetProvider() {
    override fun onUpdate(ctx: Context, mgr: AppWidgetManager, ids: IntArray) {
        ids.forEach { update(ctx, mgr, it) }
    }

    override fun onAppWidgetOptionsChanged(
        ctx: Context, mgr: AppWidgetManager, id: Int, newOptions: Bundle
    ) = update(ctx, mgr, id)

    override fun onReceive(ctx: Context, intent: Intent) {
        super.onReceive(ctx, intent)
        if (intent.action == ACTION_DZIKIR) {
            WidgetData.tapDzikir(ctx)
            WidgetData.refreshAll(ctx)
        }
    }

    companion object {
        const val ACTION_DZIKIR = "my.id.nurqalam.app.WIDGET_DZIKIR"
        const val EXTRA_OPEN = "open"
        const val EXTRA_SURAH = "surah"
        const val EXTRA_AYAT = "ayat"

        private val prayerCards = intArrayOf(
            R.id.prayer_0, R.id.prayer_1, R.id.prayer_2, R.id.prayer_3, R.id.prayer_4)
        private val prayerNames = intArrayOf(
            R.id.prayer_name_0, R.id.prayer_name_1, R.id.prayer_name_2,
            R.id.prayer_name_3, R.id.prayer_name_4)
        private val prayerTimes = intArrayOf(
            R.id.prayer_time_0, R.id.prayer_time_1, R.id.prayer_time_2,
            R.id.prayer_time_3, R.id.prayer_time_4)
        internal val dzikirNames = listOf(
            "Subhanallah", "Alhamdulillah", "Allahu Akbar",
            "Laa ilaaha illallah", "Astaghfirullah",
            "Allahumma shalli 'ala Muhammad")
        private val quotes = listOf(
            "Ingatlah Allah, hati menjadi tenang. (QS. Ar-Ra'd: 28)",
            "Sesungguhnya Allah bersama orang sabar. (QS. Al-Baqarah: 153)",
            "Bersyukurlah, Allah menambah nikmatmu. (QS. Ibrahim: 7)",
            "Allah tidak membebani di luar kemampuan. (QS. Al-Baqarah: 286)",
            "Berdoalah, Allah akan mengabulkan. (QS. Ghafir: 60)",
            "Cukuplah Allah sebagai penolong. (QS. Ali 'Imran: 173)",
            "Jangan berputus asa dari rahmat Allah. (QS. Az-Zumar: 53)")

        fun update(ctx: Context, mgr: AppWidgetManager, id: Int) {
            val prefs = ctx.getSharedPreferences("nurqalam", Context.MODE_PRIVATE)
            val options = mgr.getAppWidgetOptions(id)
            val width = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 320)
            val height = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 320)
            val layout = when {
                width < 210 || height < 190 -> R.layout.widget_nurqalam_small
                width < 300 || height < 300 -> R.layout.widget_nurqalam_medium
                else -> R.layout.widget_nurqalam
            }
            val views = RemoteViews(ctx.packageName, layout)
            val data = prayerData(prefs)
            val count = prefs.getInt("dzikir_count", 0)
            val target = if (prefs.getInt("dzikir_target", 33) == 100) 100 else 33
            val dzikirIndex = prefs.getInt("dzikir_index", 0)
                .coerceIn(0, dzikirNames.lastIndex)
            val day = Calendar.getInstance().get(Calendar.DAY_OF_YEAR)

            if (layout != R.layout.widget_nurqalam_small)
                views.setTextViewText(R.id.widget_location, data.location)
            views.setTextViewText(R.id.widget_hijri, data.hijri)
            views.setTextViewText(R.id.widget_next, data.nextName)
            views.setTextViewText(R.id.widget_time, data.nextTime)
            views.setTextViewText(R.id.widget_detail, data.countdown)
            views.setProgressBar(R.id.widget_day_progress, 100, data.dayProgress, false)
            views.setTextViewText(R.id.widget_dzikir, count.toString())
            if (layout != R.layout.widget_nurqalam_small) {
                views.setTextViewText(
                    R.id.widget_dzikir_target,
                    if (layout == R.layout.widget_nurqalam) "/$target"
                    else "$count dari $target")
                views.setTextViewText(R.id.widget_dzikir_label, dzikirNames[dzikirIndex])
                views.setTextViewText(R.id.widget_quote, quotes[day % quotes.size])
            }
            views.setProgressBar(
                R.id.widget_dzikir_ring, 100,
                if (target > 0) (count * 100 / target).coerceIn(0, 100) else 0,
                false)

            if (layout != R.layout.widget_nurqalam_small) data.times.forEachIndexed { i, (name, time) ->
                views.setTextViewText(prayerNames[i], name)
                views.setTextViewText(prayerTimes[i], time)
                views.setInt(
                    prayerCards[i], "setBackgroundResource",
                    if (i == data.nextIndex) R.drawable.bg_widget_card_active
                    else R.drawable.bg_widget_card)
            }

            views.setOnClickPendingIntent(R.id.widget_root, openIntent(ctx, null, 0))
            views.setOnClickPendingIntent(R.id.widget_quran, openIntent(ctx, "quran", 2))
            views.setOnClickPendingIntent(R.id.widget_kiblat, openIntent(ctx, "kiblat", 3))
            views.setOnClickPendingIntent(R.id.widget_nura, openIntent(ctx, "nura", 4))
            val dzikir = PendingIntent.getBroadcast(
                ctx, 1,
                Intent(ctx, NurQalamWidget::class.java).setAction(ACTION_DZIKIR),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            views.setOnClickPendingIntent(R.id.widget_tap, dzikir)
            mgr.updateAppWidget(id, views)
        }

        internal fun openIntent(ctx: Context, open: String?, code: Int): PendingIntent {
            val intent = Intent(ctx, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            if (open != null) intent.putExtra(EXTRA_OPEN, open)
            return PendingIntent.getActivity(
                ctx, code, intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        }

        internal data class PrayerData(
            val location: String,
            val hijri: String,
            val nextName: String,
            val nextTime: String,
            val countdown: String,
            val dayProgress: Int,
            val nextIndex: Int,
            val times: List<Pair<String, String>>,
            val minutes: List<Int> = emptyList(),
            val hasCache: Boolean = false
        )

        internal fun hijriFallback(): String = runCatching {
            HijrahDate.now().format(
                DateTimeFormatter.ofPattern("d MMMM yyyy", Locale("id", "ID"))) + " H"
        }.getOrElse { "Kalender Hijriah" }

        internal fun prayerData(prefs: android.content.SharedPreferences): PrayerData {
            val labels = listOf("Subuh", "Dzuhur", "Ashar", "Maghrib", "Isya")
            val place = prefs.getString("home_place", null)?.takeIf { it.isNotBlank() }
                ?: "Sumedang"
            val fallback = PrayerData(
                place, hijriFallback(), "NurQalam", "--:--",
                "Buka aplikasi untuk jadwal", 0, -1,
                labels.map { it to "--:--" })
            val today = SimpleDateFormat("dd-MM-yyyy", Locale.US)
                .format(Calendar.getInstance().time)
            val raw = prefs.all.entries
                .firstOrNull { it.key.startsWith("prayer_$today") }?.value as? String
                ?: return fallback
            return runCatching {
                val root = JSONObject(raw).getJSONObject("data")
                val t = root.getJSONObject("timings")
                val keys = listOf("Fajr", "Dhuhr", "Asr", "Maghrib", "Isha")
                val times = keys.mapIndexed { i, key ->
                    labels[i] to t.getString(key).take(5)
                }
                val minutes = times.map {
                    val hm = it.second.split(":")
                    hm[0].toInt() * 60 + hm[1].toInt()
                }
                val now = Calendar.getInstance()
                val nowMin = now.get(Calendar.HOUR_OF_DAY) * 60 +
                    now.get(Calendar.MINUTE)
                val nextIndex = minutes.indexOfFirst { it > nowMin }
                val hijri = runCatching {
                    val h = root.getJSONObject("date").getJSONObject("hijri")
                    "${h.getString("day")} ${h.getJSONObject("month").getString("en")} " +
                        "${h.getString("year")} H"
                }.getOrElse { hijriFallback() }
                val gregorian = SimpleDateFormat("EEE, d MMM", Locale("id", "ID"))
                    .format(now.time)
                if (nextIndex < 0) {
                    PrayerData(
                        place, "$hijri • $gregorian", "Subuh", times[0].second,
                        "Besok • istirahat yang cukup", 100, 0, times,
                        minutes, hasCache = true)
                } else {
                    val sisa = minutes[nextIndex] - nowMin
                    val prev = if (nextIndex == 0) 0 else minutes[nextIndex - 1]
                    val span = (minutes[nextIndex] - prev).coerceAtLeast(1)
                    val progress = ((nowMin - prev) * 100 / span).coerceIn(0, 100)
                    val countdown = if (sisa >= 60)
                        "Mulai ${sisa / 60} jam ${sisa % 60} menit lagi"
                    else "Mulai $sisa menit lagi"
                    PrayerData(
                        place, "$hijri • $gregorian",
                        times[nextIndex].first, times[nextIndex].second,
                        countdown, progress, nextIndex, times,
                        minutes, hasCache = true)
                }
            }.getOrElse { fallback }
        }
    }
}
