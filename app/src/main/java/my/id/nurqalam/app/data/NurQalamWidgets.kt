package my.id.nurqalam.app.data

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.VibrationEffect
import android.os.Vibrator
import android.widget.RemoteViews
import my.id.nurqalam.app.R
import my.id.nurqalam.app.domain.Content
import my.id.nurqalam.app.domain.RamadhanLock
import my.id.nurqalam.app.presentation.MainActivity
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

/**
 * Lima widget tambahan NurQalam (liquid glass compact, RemoteViews):
 * Ayat Hari Ini, Menuju Ramadhan, Dzikir Pagi/Petang, Tasbih, Jadwal Sholat.
 * Semua data nyata: cache jadwal sholat + prefs "nurqalam" yang sama dengan
 * aplikasi (dzikir_count/target/index, tracker mutaba'ah), konten doa dari
 * assets/content.json, ayat dari Qur'an offline bila sudah terunduh, dan
 * kalender Hijriah lokal (RamadhanLock). Tidak ada fetch jaringan dari widget.
 */
object WidgetData {
    internal fun prefs(ctx: Context) =
        ctx.getSharedPreferences("nurqalam", Context.MODE_PRIVATE)

    internal fun openIntent(ctx: Context, open: String?, code: Int): PendingIntent =
        NurQalamWidget.openIntent(ctx, open, code)

    internal fun openAyatIntent(ctx: Context, surah: Int, ayat: Int, code: Int): PendingIntent {
        val intent = Intent(ctx, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            .putExtra(NurQalamWidget.EXTRA_OPEN, "ayat")
            .putExtra(NurQalamWidget.EXTRA_SURAH, surah)
            .putExtra(NurQalamWidget.EXTRA_AYAT, ayat)
        return PendingIntent.getActivity(
            ctx, code, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }

    internal fun broadcast(ctx: Context, cls: Class<*>, action: String, code: Int): PendingIntent =
        PendingIntent.getBroadcast(
            ctx, code, Intent(ctx, cls).setAction(action),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)

    /** Segarkan semua widget NurQalam (utama + lima tambahan). */
    fun refreshAll(ctx: Context) {
        val mgr = AppWidgetManager.getInstance(ctx)
        listOf(
            NurQalamWidget::class.java, AyatWidget::class.java,
            RamadhanWidget::class.java, DzikirPagiPetangWidget::class.java,
            TasbihWidget::class.java, JadwalSholatWidget::class.java
        ).forEach { cls ->
            val ids = mgr.getAppWidgetIds(ComponentName(ctx, cls))
            if (ids.isNotEmpty()) ctx.sendBroadcast(
                Intent(ctx, cls)
                    .setAction(AppWidgetManager.ACTION_APPWIDGET_UPDATE)
                    .putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids))
        }
    }

    /**
     * Satu ketukan tasbih, sama persis dengan DzikirFragment:
     * mencapai target -> hitungan ulang 0 dan bacaan lanjut berikutnya.
     */
    fun tapDzikir(ctx: Context) {
        val p = prefs(ctx)
        val target = if (p.getInt("dzikir_target", 33) == 100) 100 else 33
        var count = p.getInt("dzikir_count", 0) + 1
        var index = p.getInt("dzikir_index", 0)
            .coerceIn(0, NurQalamWidget.dzikirNames.lastIndex)
        val done = count >= target
        if (done) {
            count = 0
            index = (index + 1) % NurQalamWidget.dzikirNames.size
        }
        p.edit().putInt("dzikir_count", count).putInt("dzikir_index", index)
            .putInt("dzikir_target", target).apply()
        runCatching {
            val vib = ctx.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
            vib.vibrate(
                if (done) VibrationEffect.createWaveform(longArrayOf(0, 90, 60, 140), -1)
                else VibrationEffect.createOneShot(30, VibrationEffect.DEFAULT_AMPLITUDE))
        }
    }

    internal fun dzikirState(ctx: Context): Triple<String, Int, Int> {
        val p = prefs(ctx)
        val index = p.getInt("dzikir_index", 0)
            .coerceIn(0, NurQalamWidget.dzikirNames.lastIndex)
        val target = if (p.getInt("dzikir_target", 33) == 100) 100 else 33
        return Triple(NurQalamWidget.dzikirNames[index], p.getInt("dzikir_count", 0), target)
    }
}

// ── Ayat Hari Ini ────────────────────────────────────────────────────────────

class AyatWidget : AppWidgetProvider() {
    override fun onUpdate(ctx: Context, mgr: AppWidgetManager, ids: IntArray) {
        ids.forEach { update(ctx, mgr, it) }
        // Ayat utuh dari Qur'an offline (bila sudah terunduh) dimuat di latar,
        // lalu widget digambar ulang. Tanpa unduhan: teks pilihan di bawah.
        val pending = goAsync()
        Thread {
            runCatching { fetchOfflineAyat(ctx) }
            ids.forEach { update(ctx, mgr, it) }
            pending.finish()
        }.start()
    }

    override fun onAppWidgetOptionsChanged(
        ctx: Context, mgr: AppWidgetManager, id: Int, newOptions: Bundle
    ) = update(ctx, mgr, id)

    companion object {
        // surah, ayat, nama surah, potongan Arab, arti — berganti tiap hari.
        private data class Pilihan(
            val surah: Int, val ayat: Int, val nama: String,
            val arab: String, val arti: String
        )

        private val pilihan = listOf(
            Pilihan(13, 28, "Ar-Ra'd", "أَلَا بِذِكْرِ اللَّهِ تَطْمَئِنُّ الْقُلُوبُ",
                "Ingatlah, hanya dengan mengingat Allah hati menjadi tenteram."),
            Pilihan(2, 153, "Al-Baqarah", "إِنَّ اللَّهَ مَعَ الصَّابِرِينَ",
                "Sesungguhnya Allah beserta orang-orang yang sabar."),
            Pilihan(94, 6, "Asy-Syarh", "إِنَّ مَعَ الْعُسْرِ يُسْرًا",
                "Sesungguhnya beserta kesulitan ada kemudahan."),
            Pilihan(65, 3, "Ath-Thalaq", "وَمَن يَتَوَكَّلْ عَلَى اللَّهِ فَهُوَ حَسْبُهُ",
                "Barang siapa bertawakal kepada Allah, niscaya Allah akan mencukupkan keperluannya."),
            Pilihan(14, 7, "Ibrahim", "لَئِن شَكَرْتُمْ لَأَزِيدَنَّكُمْ",
                "Jika kamu bersyukur, niscaya Aku akan menambah nikmat kepadamu."),
            Pilihan(40, 60, "Ghafir", "ادْعُونِي أَسْتَجِبْ لَكُمْ",
                "Berdoalah kepada-Ku, niscaya akan Kuperkenankan bagimu."),
            Pilihan(2, 286, "Al-Baqarah", "لَا يُكَلِّفُ اللَّهُ نَفْسًا إِلَّا وُسْعَهَا",
                "Allah tidak membebani seseorang melainkan sesuai dengan kesanggupannya."),
            Pilihan(39, 53, "Az-Zumar", "لَا تَقْنَطُوا مِن رَّحْمَةِ اللَّهِ",
                "Janganlah kamu berputus asa dari rahmat Allah."),
            Pilihan(3, 173, "Ali 'Imran", "حَسْبُنَا اللَّهُ وَنِعْمَ الْوَكِيلُ",
                "Cukuplah Allah menjadi penolong kami dan Allah adalah sebaik-baik pelindung."),
            Pilihan(55, 13, "Ar-Rahman", "فَبِأَيِّ آلَاءِ رَبِّكُمَا تُكَذِّبَانِ",
                "Maka nikmat Tuhanmu yang manakah yang kamu dustakan?"),
            Pilihan(2, 152, "Al-Baqarah", "فَاذْكُرُونِي أَذْكُرْكُمْ",
                "Ingatlah Aku, niscaya Aku ingat kepadamu."),
            Pilihan(29, 69, "Al-'Ankabut", "وَالَّذِينَ جَاهَدُوا فِينَا لَنَهْدِيَنَّهُمْ سُبُلَنَا",
                "Orang-orang yang berjihad mencari keridaan Kami, Kami tunjukkan jalan-jalan Kami."),
            Pilihan(112, 1, "Al-Ikhlas", "قُلْ هُوَ اللَّهُ أَحَدٌ",
                "Katakanlah: Dialah Allah, Yang Maha Esa."),
            Pilihan(108, 1, "Al-Kautsar", "إِنَّا أَعْطَيْنَاكَ الْكَوْثَرَ",
                "Sesungguhnya Kami telah memberimu nikmat al-Kautsar.")
        )

        private fun hariIni(): Pilihan {
            val cal = Calendar.getInstance()
            val epochDay = cal.timeInMillis / 86_400_000L
            return pilihan[(epochDay % pilihan.size).toInt()]
        }

        private fun cacheKey(): String =
            "widget_ayat_" + SimpleDateFormat("yyyy-MM-dd", Locale.US)
                .format(Calendar.getInstance().time)

        /** Simpan ayat utuh dari cache Qur'an offline ke prefs (sekali per hari). */
        private fun fetchOfflineAyat(ctx: Context) {
            val p = WidgetData.prefs(ctx)
            if (p.getString(cacheKey(), null) != null) return
            val repo = Repository(ctx)
            if (!repo.hasOfflineQuran()) return // widget tidak pernah mengunduh
            val pick = hariIni()
            val (surah, ayatList) = repo.ayatList(pick.surah)
            val ayat = ayatList.firstOrNull { it.nomor == pick.ayat } ?: return
            p.edit().putString(
                cacheKey(),
                listOf(ayat.arab, ayat.arti, "QS. ${surah.latin}: ${pick.ayat}")
                    .joinToString("\u0001")).apply()
        }

        fun update(ctx: Context, mgr: AppWidgetManager, id: Int) {
            val pick = hariIni()
            var arab = pick.arab
            var arti = pick.arti
            var sumber = "QS. ${pick.nama}: ${pick.ayat}"
            WidgetData.prefs(ctx).getString(cacheKey(), null)
                ?.split("\u0001")?.takeIf { it.size == 3 }?.let {
                    arab = it[0]; arti = it[1]; sumber = it[2]
                }
            val views = RemoteViews(ctx.packageName, R.layout.widget_ayat)
            views.setTextViewText(R.id.ayat_arab, arab)
            views.setTextViewText(R.id.ayat_arti, arti)
            views.setTextViewText(R.id.ayat_sumber, sumber)
            views.setOnClickPendingIntent(
                R.id.ayat_root, WidgetData.openAyatIntent(ctx, pick.surah, pick.ayat, 100))
            views.setOnClickPendingIntent(
                R.id.ayat_buka, WidgetData.openAyatIntent(ctx, pick.surah, pick.ayat, 101))
            val share = Intent(Intent.ACTION_SEND)
                .setType("text/plain")
                .putExtra(Intent.EXTRA_TEXT, "$arab\n\n\"$arti\"\n— $sumber\nvia NurQalam")
            views.setOnClickPendingIntent(
                R.id.ayat_share,
                PendingIntent.getActivity(
                    ctx, 102,
                    Intent.createChooser(share, "Bagikan ayat")
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE))
            mgr.updateAppWidget(id, views)
        }
    }
}

// ── Menuju Ramadhan ──────────────────────────────────────────────────────────

class RamadhanWidget : AppWidgetProvider() {
    override fun onUpdate(ctx: Context, mgr: AppWidgetManager, ids: IntArray) =
        ids.forEach { update(ctx, mgr, it) }

    override fun onAppWidgetOptionsChanged(
        ctx: Context, mgr: AppWidgetManager, id: Int, newOptions: Bundle
    ) = update(ctx, mgr, id)

    companion object {
        private val bulanHijri = listOf(
            "Muharram", "Safar", "Rabiulawal", "Rabiulakhir", "Jumadilawal",
            "Jumadilakhir", "Rajab", "Syaban", "Ramadhan", "Syawal",
            "Dzulqaidah", "Dzulhijah")

        fun update(ctx: Context, mgr: AppWidgetManager, id: Int) {
            val (tahunH, bulanH, tanggalH) = RamadhanLock.hijri()
            val hijriHariIni = "$tanggalH ${bulanHijri.getOrElse(bulanH - 1) { "" }} $tahunH H"
            val views = RemoteViews(ctx.packageName, R.layout.widget_ramadhan)
            views.setTextViewText(R.id.ramadhan_hijri, hijriHariIni)
            if (RamadhanLock.isRamadhan()) {
                val hariKe = RamadhanLock.ramadhanDay()
                views.setTextViewText(R.id.ramadhan_judul, "RAMADHAN $tahunH H")
                views.setTextViewText(R.id.ramadhan_angka, hariKe.toString())
                views.setTextViewText(R.id.ramadhan_satuan, "hari ke-$hariKe")
                views.setTextViewText(
                    R.id.ramadhan_detail,
                    "Bulan puasa sedang berjalan • semoga diterima")
                views.setProgressBar(R.id.ramadhan_progress, 30, hariKe, false)
            } else {
                val sisa = RamadhanLock.daysUntilRamadhan().coerceAtLeast(0)
                val tahunRamadhan = if (bulanH < 9) tahunH else tahunH + 1
                val mulai = RamadhanLock.nextRamadhanStart()?.let {
                    SimpleDateFormat("EEEE, d MMMM yyyy", Locale("id", "ID")).format(it.time)
                } ?: ""
                views.setTextViewText(R.id.ramadhan_judul, "MENUJU RAMADHAN $tahunRamadhan H")
                views.setTextViewText(R.id.ramadhan_angka, sisa.toString())
                views.setTextViewText(R.id.ramadhan_satuan, "hari lagi")
                views.setTextViewText(
                    R.id.ramadhan_detail,
                    if (mulai.isNotEmpty()) "1 Ramadhan • $mulai" else "1 Ramadhan $tahunRamadhan H")
                // Perkiraan perjalanan tahun Hijriah menuju Ramadhan (±354 hari).
                views.setProgressBar(
                    R.id.ramadhan_progress, 354, (354 - sisa).coerceIn(0, 354), false)
            }
            views.setOnClickPendingIntent(
                R.id.ramadhan_root, WidgetData.openIntent(ctx, "ramadhan", 110))
            mgr.updateAppWidget(id, views)
        }
    }
}

// ── Dzikir Pagi / Petang ─────────────────────────────────────────────────────

class DzikirPagiPetangWidget : AppWidgetProvider() {
    override fun onUpdate(ctx: Context, mgr: AppWidgetManager, ids: IntArray) {
        ids.forEach { update(ctx, mgr, it) }
        // Jumlah bacaan nyata dari content.json, dihitung sekali lalu di-cache.
        if (WidgetData.prefs(ctx).getInt("widget_doa_pp_count", 0) <= 0) {
            val pending = goAsync()
            Thread {
                runCatching {
                    val n = Content.doa(ctx).count { it.kategori == "Pagi & Petang" }
                    if (n > 0) WidgetData.prefs(ctx).edit()
                        .putInt("widget_doa_pp_count", n).apply()
                }
                ids.forEach { update(ctx, mgr, it) }
                pending.finish()
            }.start()
        }
    }

    override fun onAppWidgetOptionsChanged(
        ctx: Context, mgr: AppWidgetManager, id: Int, newOptions: Bundle
    ) = update(ctx, mgr, id)

    companion object {
        fun update(ctx: Context, mgr: AppWidgetManager, id: Int) {
            val p = WidgetData.prefs(ctx)
            val today = SimpleDateFormat("yyyy-MM-dd", Locale.US)
                .format(Calendar.getInstance().time)
            // Status nyata dari tracker Mutaba'ah aplikasi.
            val pagiSudah = p.getBoolean("mutabaah_${today}_Dzikir pagi", false)
            val petangSudah = p.getBoolean("mutabaah_${today}_Dzikir petang", false)
            // Jendela waktu dari cache jadwal sholat; tanpa cache pakai jam.
            val data = NurQalamWidget.prayerData(p)
            val now = Calendar.getInstance()
            val nowMin = now.get(Calendar.HOUR_OF_DAY) * 60 + now.get(Calendar.MINUTE)
            val (pagiAktif, petangAktif) = if (data.hasCache && data.minutes.size == 5) {
                (nowMin in data.minutes[0] until data.minutes[1]) to
                    (nowMin in data.minutes[2] until data.minutes[4] + 60)
            } else {
                val h = now.get(Calendar.HOUR_OF_DAY)
                (h in 4..11) to (h in 15..19)
            }
            val jumlah = p.getInt("widget_doa_pp_count", 0)
            val views = RemoteViews(ctx.packageName, R.layout.widget_dzikir_pagi_petang)
            views.setTextViewText(
                R.id.pp_detail,
                if (jumlah > 0) "$jumlah bacaan pagi & petang • Al-Ma'tsurat"
                else "Bacaan pagi & petang • Al-Ma'tsurat")
            fun baris(statusId: Int, sudah: Boolean, aktif: Boolean) {
                views.setTextViewText(
                    statusId, when {
                        sudah -> "Sudah ✓"
                        aktif -> "Waktunya sekarang"
                        else -> "Belum"
                    })
                views.setTextColor(
                    statusId, when {
                        sudah -> 0xFF8BF0BE.toInt()
                        aktif -> 0xFFD6B25E.toInt()
                        else -> 0xFFBFE3D2.toInt()
                    })
            }
            baris(R.id.pp_pagi_status, pagiSudah, pagiAktif)
            baris(R.id.pp_petang_status, petangSudah, petangAktif)
            views.setTextViewText(
                R.id.pp_mulai,
                when {
                    pagiAktif && !pagiSudah -> "Mulai Dzikir Pagi"
                    petangAktif && !petangSudah -> "Mulai Dzikir Petang"
                    pagiSudah && petangSudah -> "Alhamdulillah, tuntas hari ini"
                    else -> "Mulai Dzikir"
                })
            val open = WidgetData.openIntent(ctx, "dzikir_pagi_petang", 120)
            views.setOnClickPendingIntent(R.id.pp_root, open)
            views.setOnClickPendingIntent(R.id.pp_mulai, open)
            mgr.updateAppWidget(id, views)
        }
    }
}

// ── Tasbih ───────────────────────────────────────────────────────────────────

class TasbihWidget : AppWidgetProvider() {
    override fun onUpdate(ctx: Context, mgr: AppWidgetManager, ids: IntArray) =
        ids.forEach { update(ctx, mgr, it) }

    override fun onAppWidgetOptionsChanged(
        ctx: Context, mgr: AppWidgetManager, id: Int, newOptions: Bundle
    ) = update(ctx, mgr, id)

    override fun onReceive(ctx: Context, intent: Intent) {
        super.onReceive(ctx, intent)
        val p = WidgetData.prefs(ctx)
        when (intent.action) {
            ACTION_TAP -> WidgetData.tapDzikir(ctx)
            ACTION_RESET -> p.edit().putInt("dzikir_count", 0).apply()
            ACTION_TARGET -> p.edit().putInt(
                "dzikir_target",
                if (p.getInt("dzikir_target", 33) == 100) 33 else 100).apply()
            else -> return
        }
        WidgetData.refreshAll(ctx)
    }

    companion object {
        const val ACTION_TAP = "my.id.nurqalam.app.WIDGET_TASBIH_TAP"
        const val ACTION_RESET = "my.id.nurqalam.app.WIDGET_TASBIH_RESET"
        const val ACTION_TARGET = "my.id.nurqalam.app.WIDGET_TASBIH_TARGET"

        fun update(ctx: Context, mgr: AppWidgetManager, id: Int) {
            val (nama, count, target) = WidgetData.dzikirState(ctx)
            val views = RemoteViews(ctx.packageName, R.layout.widget_tasbih)
            views.setTextViewText(R.id.tasbih_nama, nama)
            views.setTextViewText(R.id.tasbih_count, count.toString())
            views.setTextViewText(R.id.tasbih_target, "dari $target")
            views.setProgressBar(
                R.id.tasbih_ring, 100,
                if (target > 0) (count * 100 / target).coerceIn(0, 100) else 0, false)
            views.setOnClickPendingIntent(
                R.id.tasbih_tap,
                WidgetData.broadcast(ctx, TasbihWidget::class.java, ACTION_TAP, 130))
            views.setOnClickPendingIntent(
                R.id.tasbih_reset,
                WidgetData.broadcast(ctx, TasbihWidget::class.java, ACTION_RESET, 131))
            views.setOnClickPendingIntent(
                R.id.tasbih_target_btn,
                WidgetData.broadcast(ctx, TasbihWidget::class.java, ACTION_TARGET, 132))
            views.setOnClickPendingIntent(
                R.id.tasbih_buka, WidgetData.openIntent(ctx, "tasbih", 133))
            mgr.updateAppWidget(id, views)
        }
    }
}

// ── Jadwal Sholat (timeline) ─────────────────────────────────────────────────

class JadwalSholatWidget : AppWidgetProvider() {
    override fun onUpdate(ctx: Context, mgr: AppWidgetManager, ids: IntArray) =
        ids.forEach { update(ctx, mgr, it) }

    override fun onAppWidgetOptionsChanged(
        ctx: Context, mgr: AppWidgetManager, id: Int, newOptions: Bundle
    ) = update(ctx, mgr, id)

    companion object {
        private val rows = intArrayOf(
            R.id.jadwal_row_0, R.id.jadwal_row_1, R.id.jadwal_row_2,
            R.id.jadwal_row_3, R.id.jadwal_row_4)
        private val dots = intArrayOf(
            R.id.jadwal_dot_0, R.id.jadwal_dot_1, R.id.jadwal_dot_2,
            R.id.jadwal_dot_3, R.id.jadwal_dot_4)
        private val names = intArrayOf(
            R.id.jadwal_name_0, R.id.jadwal_name_1, R.id.jadwal_name_2,
            R.id.jadwal_name_3, R.id.jadwal_name_4)
        private val times = intArrayOf(
            R.id.jadwal_time_0, R.id.jadwal_time_1, R.id.jadwal_time_2,
            R.id.jadwal_time_3, R.id.jadwal_time_4)
        private val statuses = intArrayOf(
            R.id.jadwal_status_0, R.id.jadwal_status_1, R.id.jadwal_status_2,
            R.id.jadwal_status_3, R.id.jadwal_status_4)

        fun update(ctx: Context, mgr: AppWidgetManager, id: Int) {
            val data = NurQalamWidget.prayerData(WidgetData.prefs(ctx))
            val now = Calendar.getInstance()
            val nowMin = now.get(Calendar.HOUR_OF_DAY) * 60 + now.get(Calendar.MINUTE)
            val views = RemoteViews(ctx.packageName, R.layout.widget_jadwal_sholat)
            views.setTextViewText(R.id.jadwal_location, data.location)
            views.setTextViewText(R.id.jadwal_hijri, data.hijri)
            views.setTextViewText(
                R.id.jadwal_next,
                if (data.hasCache) "${data.nextName} ${data.nextTime} • ${data.countdown}"
                else "Buka aplikasi untuk memuat jadwal")
            data.times.forEachIndexed { i, (name, time) ->
                val menit = data.minutes.getOrElse(i) { -1 }
                val berikut = i == data.nextIndex && data.hasCache
                val lewat = data.hasCache && menit in 0 until nowMin && !berikut
                views.setTextViewText(names[i], name)
                views.setTextViewText(times[i], time)
                views.setTextViewText(
                    statuses[i], when {
                        berikut -> "Berikutnya"
                        lewat -> "Sudah lewat"
                        else -> ""
                    })
                views.setInt(
                    rows[i], "setBackgroundResource",
                    if (berikut) R.drawable.bg_widget_card_active
                    else R.drawable.bg_widget_card)
                views.setInt(
                    dots[i], "setBackgroundResource",
                    when {
                        berikut -> R.drawable.bg_widget_dot_active
                        lewat -> R.drawable.bg_widget_dot_done
                        else -> R.drawable.bg_widget_dot
                    })
                val warna = when {
                    berikut -> 0xFFFFFFFF.toInt()
                    lewat -> 0xFF7FA893.toInt()
                    else -> 0xFFD9F5E7.toInt()
                }
                views.setTextColor(names[i], warna)
                views.setTextColor(times[i], warna)
            }
            views.setOnClickPendingIntent(
                R.id.jadwal_root, WidgetData.openIntent(ctx, "jadwal", 140))
            mgr.updateAppWidget(id, views)
        }
    }
}
