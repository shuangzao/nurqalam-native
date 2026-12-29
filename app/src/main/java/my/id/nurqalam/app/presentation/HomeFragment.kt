package my.id.nurqalam.app.presentation

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.location.LocationManager
import android.os.Bundle
import android.util.AttributeSet
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.animation.DecelerateInterpolator
import android.view.animation.OvershootInterpolator
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.google.android.material.card.MaterialCardView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import my.id.nurqalam.app.NurQalamApp
import my.id.nurqalam.app.R
import my.id.nurqalam.app.data.AdhanScheduler
import my.id.nurqalam.app.data.Repository
import my.id.nurqalam.app.data.SahurAlarm
import my.id.nurqalam.app.domain.Content
import my.id.nurqalam.app.domain.PrayerDay
import my.id.nurqalam.app.domain.RamadhanLock
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.cos
import kotlin.math.sin

/**
 * Beranda NurQalam. Seluruh UI dideklarasikan di res/layout/home_*.xml;
 * file ini hanya inflate, binding, state, dan animasi.
 *
 * Hero: urutan layer di home_hero.xml adalah scene -> tint -> pattern ->
 * arc -> scrim/veil -> konten teks paling atas, sehingga scrim dan arc
 * tidak pernah menimpa/meredupkan teks.
 */
class HomeFragment : Fragment() {
    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View = try {
        createHomeView(inflater, container)
    } catch (e: Throwable) {
        runCatching { io.sentry.Sentry.captureException(e) }
        runCatching { io.sentry.Sentry.flush(3000) }
        android.widget.TextView(requireContext()).apply {
            text = "Beranda gagal dimuat. Laporan error sudah dikirim."
            setTextColor(0xFFF7F3EA.toInt()); textSize = 16f
            val pad = (24 * resources.displayMetrics.density).toInt()
            setPadding(pad, pad, pad, pad)
        }
    }

    private fun createHomeView(
        inflater: LayoutInflater, container: ViewGroup?
    ): View {
        val view = inflater.inflate(R.layout.home_fragment, container, false)
        val ctx = requireContext()
        val act = requireActivity() as MainActivity
        val repo = Repository(ctx)
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        val salam = when (hour) {
            in 4..10 -> "Selamat pagi"
            in 11..14 -> "Selamat siang"
            in 15..17 -> "Selamat sore"
            else -> "Selamat malam"
        }

        view.findViewById<TextView>(R.id.home_app_bar_title).text =
            "NurQalam • $salam"
        view.findViewById<View>(R.id.home_btn_nura).bindClick {
            act.push(AiChatFragment())
        }
        view.findViewById<View>(R.id.home_btn_search).bindClick {
            act.push(LibraryFragment())
        }
        // app bar + skeleton tampil instan tanpa alpha 0 (anti blank hitam)

        val heroBox = view.findViewById<LinearLayout>(R.id.home_hero_box)
        val detailBox = view.findViewById<LinearLayout>(R.id.home_detail_box)
        
        listOf(
            R.id.home_skeleton_hero_left, R.id.home_skeleton_hero_right,
            R.id.home_skeleton_hero_label, R.id.home_skeleton_hero_time,
            R.id.home_skeleton_hero_countdown, R.id.home_skeleton_hero_timeline
        ).forEach { view.findViewById<View>(it).pulseSkeleton() }

        bindTracker(view, repo, act)

        val ramadhanStart = RamadhanLock.nextRamadhanStart()
        if (RamadhanLock.showCountdown() && ramadhanStart != null) {
            view.findViewById<View>(R.id.home_ramadhan_countdown_section)
                .visibility = View.VISIBLE
            view.findViewById<View>(R.id.home_ramadhan_countdown_card).riseIn()
            val hijriYear = RamadhanLock.hijri(ramadhanStart).first
            val tanggal = SimpleDateFormat("d MMMM yyyy", Locale("id", "ID"))
                .format(ramadhanStart.time)
            view.findViewById<TextView>(R.id.home_ramadhan_eyebrow).text =
                "MENUJU RAMADHAN $hijriYear H"
            view.findViewById<TextView>(R.id.home_ramadhan_date).text =
                "1 Ramadhan perkiraan $tanggal • menunggu sidang isbat"
            val ring = view.findViewById<HomeRingView>(R.id.home_ramadhan_ring)
            val ringDays = view.findViewById<TextView>(
                R.id.home_ramadhan_ring_days)
            val cdBig = view.findViewById<TextView>(R.id.home_ramadhan_big)
            viewLifecycleOwner.lifecycleScope.launch {
                while (isAdded) {
                    val diff = (ramadhanStart.timeInMillis -
                        System.currentTimeMillis()) / 1000
                    if (diff <= 0) {
                        cdBig.text = "Ramadhan telah tiba"; ringDays.text = "0"
                        ring.progress = 1f; break
                    }
                    val days = diff / 86400
                    ringDays.text = "$days\nhari"
                    ringDays.textSize = 15f
                    ring.progress = (1f - days / 30f).coerceIn(0.02f, 1f)
                    cdBig.text = "%02d:%02d:%02d lagi".format(
                        diff % 86400 / 3600, diff % 3600 / 60, diff % 60)
                    delay(1000)
                }
            }
        }

        bindHomeSectionHeader(
            view.findViewById(R.id.home_quick_header), "Akses Cepat")
        val features = buildList {
            add(Triple(R.drawable.ic3d2_quran, "Al-Qur'an") {
                act.push(QuranFragment())
            })
            add(Triple(R.drawable.ic3d2_kiblat, "Kiblat") {
                act.push(QiblaFragment())
            })
            add(Triple(R.drawable.ic3d2_dzikir, "Dzikir") {
                act.push(DzikirFragment())
            })
            if (repo.ramadhanVisible())
                add(Triple(R.drawable.ic3d2_puasa, "Ramadhan") {
                    act.push(RamadhanFragment())
                })
            else
                add(Triple(R.drawable.ic3d2_sholat, "Tracker") {
                    act.push(TrackerFragment.newInstance("sholat"))
                })
            add(Triple(R.drawable.ic3d2_doa, "Doa") { act.push(DoaFragment()) })
            add(Triple(R.drawable.ic3d2_zakat, "Zakat") {
                act.push(ZakatFragment())
            })
            add(Triple(R.drawable.ic3d2_radio, "Radio") {
                act.push(RadioFragment())
            })
            add(Triple(R.drawable.ic3d2_buku, "Semua Fitur") {
                act.push(LibraryFragment())
            })
        }
        val tileIds = listOf(
            R.id.home_quick_0, R.id.home_quick_1, R.id.home_quick_2,
            R.id.home_quick_3, R.id.home_quick_4, R.id.home_quick_5,
            R.id.home_quick_6, R.id.home_quick_7
        )
        features.forEachIndexed { i, (icon, label, onClick) ->
            val tile = view.findViewById<View>(tileIds[i])
            tile.contentDescription = label
            tile.findViewById<ImageView>(R.id.home_quick_icon)
                .setImageResource(icon)
            tile.findViewById<TextView>(R.id.home_quick_label).text = label
            tile.bindClick(onClick)
        }
        view.findViewById<View>(R.id.home_quick_grid).riseIn()

        bindLanjutBaca(view, repo, act)

        bindHomeSectionHeader(
            view.findViewById(R.id.home_hari_ini_header), "Hari Ini")
        bindAyatHariIni(view, act)
        val doaSlot = view.findViewById<LinearLayout>(R.id.home_doa_slot)
        view.findViewById<View>(R.id.home_skeleton_doa).pulseSkeleton()
        viewLifecycleOwner.lifecycleScope.launch {
            val doa = withContext(Dispatchers.IO) {
                runCatching { Content.doa(ctx) }.getOrNull()
            }
            if (!isAdded || doa.isNullOrEmpty()) return@launch
            val dayOfYear = Calendar.getInstance().get(Calendar.DAY_OF_YEAR)
            val pick = doa[dayOfYear % doa.size]
            doaSlot.clear()
            val card = inflater.inflate(R.layout.home_doa_card, doaSlot, false)
            card.findViewById<TextView>(R.id.home_doa_title).text = pick.judul
            card.findViewById<TextView>(R.id.home_doa_arab)
                .bindArab(ctx, pick.arab, 24f)
            card.findViewById<TextView>(R.id.home_doa_arti).text = pick.arti
            card.bindClick { act.push(DoaFragment()) }
            card.riseIn()
            doaSlot.addView(card)
        }

        val nuraCard = view.findViewById<View>(R.id.home_nura_card)
        view.findViewById<TextView>(R.id.home_nura_sub).text =
            if (my.id.nurqalam.app.data.AiModule.installed(ctx))
                "Jawaban berdalil dari konten NurQalam"
            else "Unduh sekali, lalu tanya berdalil"
        nuraCard.bindClick { act.push(AiChatFragment()) }
        nuraCard.riseIn()
        view.findViewById<View>(R.id.home_hadits_card).riseIn()
        view.findViewById<View>(R.id.home_hadits_button).bindClick {
            act.push(HaditsFragment())
        }

        var lat = repo.strGet("home_lat")?.toDoubleOrNull() ?: -6.85
        var lon = repo.strGet("home_lon")?.toDoubleOrNull() ?: 107.92
        var place = repo.strGet("home_place") ?: "Sumedang"
        if (!repo.boolGet("pakai_gps", true)) {
            // Pengaturan: lokasi tetap Sumedang, GPS tidak dipakai
        } else if (ContextCompat.checkSelfPermission(
                ctx, Manifest.permission.ACCESS_COARSE_LOCATION)
            == PackageManager.PERMISSION_GRANTED) {
            val lm = ctx.getSystemService(LocationManager::class.java)
            val loc = listOf(
                LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER)
                .firstNotNullOfOrNull { p ->
                    try { lm.getLastKnownLocation(p) } catch (_: Exception) { null }
                }
            if (loc != null) {
                lat = loc.latitude; lon = loc.longitude; place = "Lokasi kamu"
                repo.strSet("home_lat", lat.toString())
                repo.strSet("home_lon", lon.toString())
                repo.strSet("home_place", place)
            }
        } else view.postDelayed({
            if (isAdded) requestPermissions(
                arrayOf(Manifest.permission.ACCESS_COARSE_LOCATION), 2)
        }, 2000)

        var sceneJob: Job? = null
        var shownDay: PrayerDay? = null
        var refreshAction: () -> Unit = {}

        fun renderDay(day: PrayerDay) {
            if (day == shownDay) return // hindari inflate ulang/kedip
            shownDay = day
            heroBox.clear()
            detailBox.clear()
            runCatching {
                if (repo.boolGet("notif_adzan", true))
                    AdhanScheduler.schedule(ctx, day.times)
                else AdhanScheduler.cancel(ctx)
            }
            val now = Calendar.getInstance()
            val nowMin = now.get(Calendar.HOUR_OF_DAY) * 60 +
                now.get(Calendar.MINUTE)
            fun minutes(hm: String) =
                hm.split(":").let { it[0].toInt() * 60 + it[1].toInt() }
            val next = day.times.firstOrNull { minutes(it.second) > nowMin }
            val five = day.times.filter {
                it.first in listOf("Subuh", "Dzuhur", "Ashar", "Maghrib", "Isya")
            }

            val hero = inflater.inflate(R.layout.home_hero, heroBox, false)
            val sceneA = hero.findViewById<HomeBottomCropImageView>(
                R.id.home_hero_scene_a)
            val sceneB = hero.findViewById<HomeBottomCropImageView>(
                R.id.home_hero_scene_b)
            val tint = hero.findViewById<View>(R.id.home_hero_tint)
            val arc = hero.findViewById<HomePrayerArcView>(R.id.home_hero_arc)
            sceneJob?.cancel()
            sceneJob = viewLifecycleOwner.lifecycleScope.launch {
                while (isAdded) {
                    val phase = heroPhase(day)
                    if (sceneA.tag != phase.fromRes) {
                        sceneA.tag = phase.fromRes
                        sceneA.setImageResource(phase.fromRes)
                    }
                    if (sceneB.tag != phase.toRes) {
                        sceneB.tag = phase.toRes
                        sceneB.setImageResource(phase.toRes)
                    }
                    sceneB.animate().alpha(phase.fraction)
                        .setDuration(1800).start()
                    tint.setBackgroundColor(phase.tint)
                    arc.update(day, phase)
                    delay(20_000)
                }
            }
            hero.findViewById<TextView>(R.id.home_hero_place).text = place
            hero.findViewById<HomeMoonPhaseView>(R.id.home_hero_moon)
                .hijriDay = day.hijri.filter { it.isDigit() }
                    .take(2).toIntOrNull() ?: 15
            hero.findViewById<TextView>(R.id.home_hero_hijri).text = day.hijri
            hero.findViewById<TextView>(R.id.home_hero_label).text =
                if (next != null)
                    "SHOLAT BERIKUTNYA • ${next.first.uppercase()}"
                else "JADWAL HARI INI SELESAI"
            // Jadwal selesai: sembunyikan jam besar. Teks "—" pada 52sp
            // terlihat seperti garis putih melayang di tengah hero.
            hero.findViewById<TextView>(R.id.home_hero_time).apply {
                if (next != null) text = next.second
                else visibility = View.GONE
            }
            val countdown = hero.findViewById<TextView>(
                R.id.home_hero_countdown)
            if (next != null) viewLifecycleOwner.lifecycleScope.launch {
                while (isAdded) {
                    val target = Calendar.getInstance().apply {
                        set(Calendar.HOUR_OF_DAY,
                            next.second.split(":")[0].toInt())
                        set(Calendar.MINUTE, next.second.split(":")[1].toInt())
                        set(Calendar.SECOND, 0)
                    }.timeInMillis
                    val diff = (target - System.currentTimeMillis()) / 1000
                    if (diff < 0) break
                    countdown.text = "dalam %d jam %02d menit %02d detik"
                        .format(diff / 3600, diff % 3600 / 60, diff % 60)
                    delay(1000)
                }
            } else countdown.text = day.gregorian

            val timeline = hero.findViewById<LinearLayout>(
                R.id.home_hero_timeline)
            five.forEach { (name, hm) ->
                val active = next?.first == name
                val lewat = minutes(hm) <= nowMin
                val item = inflater.inflate(
                    R.layout.home_timeline_item, timeline, false)
                val dot = item.findViewById<View>(R.id.home_timeline_dot)
                dot.setBackgroundResource(when {
                    active -> R.drawable.bg_circle_accent
                    lewat -> R.drawable.bg_widget_dot_done
                    else -> R.drawable.bg_widget_dot
                })
                val dotSize = ctx.dp(if (active) 8 else 6)
                dot.layoutParams = dot.layoutParams.apply {
                    width = dotSize; height = dotSize
                }
                if (active) {
                    dot.scaleX = 0.4f; dot.scaleY = 0.4f
                    dot.animate().scaleX(1f).scaleY(1f).setDuration(450)
                        .setInterpolator(OvershootInterpolator(2f)).start()
                }
                item.findViewById<TextView>(R.id.home_timeline_name).apply {
                    text = name
                    typeface = Typeface.create(
                        if (active) "sans-serif-medium" else "sans-serif",
                        Typeface.NORMAL)
                    setTextColor(if (active) ctx.color(R.color.accent)
                        else 0xCCF7F3EA.toInt())
                }
                item.findViewById<TextView>(R.id.home_timeline_time).apply {
                    text = hm
                    textSize = if (active) 14.5f else 13.5f
                    setTextColor(if (active) 0xFFFFFFFF.toInt()
                        else 0xE6F7F3EA.toInt())
                }
                timeline.addView(item)
            }
            hero.riseIn()
            heroBox.addView(hero)

            val detail = inflater.inflate(
                R.layout.home_detail, detailBox, false)
            bindHomeSectionHeader(
                detail.findViewById(R.id.home_imsak_header),
                "Imsakiyah Hari Ini", day.gregorian)
            detail.findViewById<View>(R.id.home_imsak_card).riseIn()
            val rows = detail.findViewById<LinearLayout>(R.id.home_imsak_rows)
            day.times.forEachIndexed { i, (name, hm) ->
                val bold = next?.first == name
                val row = inflater.inflate(
                    R.layout.home_imsak_row, rows, false)
                row.findViewById<View>(R.id.home_imsak_hairline).visibility =
                    if (i > 0) View.VISIBLE else View.GONE
                row.findViewById<TextView>(R.id.home_imsak_name).apply {
                    text = name
                    if (bold) {
                        typeface = Typeface.create(
                            "sans-serif-medium", Typeface.NORMAL)
                        setTextColor(ctx.color(R.color.accent))
                    }
                }
                row.findViewById<TextView>(R.id.home_imsak_time).apply {
                    text = hm
                    if (bold) {
                        typeface = Typeface.create(
                            "sans-serif-medium", Typeface.NORMAL)
                        setTextColor(ctx.color(R.color.accent))
                    }
                }
                rows.addView(row)
            }
            bindRamadhanDetail(detail, day, repo)
            detail.findViewById<View>(R.id.home_reload_button).bindClick {
                refreshAction()
            }
            detailBox.addView(detail)
        }

        fun showError() {
            heroBox.clear(); detailBox.clear()
            val err = inflater.inflate(R.layout.home_error, heroBox, false)
            err.findViewById<View>(R.id.home_error_card).riseIn()
            err.findViewById<View>(R.id.home_error_button).bindClick {
                refreshAction()
            }
            heroBox.addView(err)
        }

        fun refreshInBackground(force: Boolean = false) {
            viewLifecycleOwner.lifecycleScope.launch {
                runCatching {
                    withContext(Dispatchers.IO) {
                        Repository(ctx).prayerDay(lat, lon, forceRefresh = force)
                    }
                }.onSuccess { fresh ->
                    if (!isAdded) return@onSuccess
                    if (fresh != shownDay) {
                        heroBox.alpha = 0.94f; detailBox.alpha = 0.94f
                        runCatching { renderDay(fresh) }.onFailure {
                            io.sentry.Sentry.captureException(it); showError()
                        }
                        heroBox.animate().alpha(1f).setDuration(450).start()
                        detailBox.animate().alpha(1f).setDuration(450).start()
                    }
                }.onFailure {
                    if (shownDay == null && isAdded) showError()
                }
            }
        }
        refreshAction = { refreshInBackground(force = true) }

        val cached = runCatching { repo.cachedPrayerDay(lat, lon) }.getOrNull()
        if (cached != null && runCatching { renderDay(cached) }.onFailure { io.sentry.Sentry.captureException(it) }.isSuccess) {
            if (repo.prayerCacheAgeMs(lat, lon) > 6 * 60 * 60 * 1000L)
                refreshInBackground(force = true)
        } else {
            val skeleton = inflater.inflate(
                R.layout.home_detail_skeleton, detailBox, false)
            skeleton.findViewById<View>(R.id.home_skeleton_detail_title)
                .pulseSkeleton()
            skeleton.findViewById<View>(R.id.home_skeleton_detail_card)
                .pulseSkeleton()
            detailBox.addView(skeleton)
            refreshInBackground(force = true)
        }
        return view
    }

    private fun bindTracker(view: View, repo: Repository, act: MainActivity) {
        val ctx = requireContext()
        val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        val waktu = listOf("Subuh", "Dzuhur", "Ashar", "Maghrib", "Isya")
        val sholatDone = waktu.count { repo.trackerGet("sholat_${today}_$it") }
        val ayat = repo.intGet("ayat_hari_ini")
        val dzikir = repo.intGet("dzikir_count")
        val dzikirTarget =
            if (repo.intGet("dzikir_target", 33) == 100) 100 else 33

        fun mini(
            rootId: Int, icon: Int, label: String, value: String, sub: String,
            progress: Float, onClick: () -> Unit
        ) {
            val card = view.findViewById<View>(rootId)
            card.contentDescription = label
            card.findViewById<ImageView>(R.id.home_tracker_icon)
                .setImageResource(icon)
            card.findViewById<TextView>(R.id.home_tracker_label).text = label
            card.findViewById<TextView>(R.id.home_tracker_value).text = value
            card.findViewById<TextView>(R.id.home_tracker_sub).text = sub
            val track = card.findViewById<View>(
                R.id.home_tracker_progress_track)
            val fill = card.findViewById<View>(
                R.id.home_tracker_progress_fill)
            track.post {
                val target = (track.width * progress.coerceIn(0f, 1f)).toInt()
                    .coerceAtLeast(if (progress > 0f) ctx.dp(8) else 0)
                fill.layoutParams = fill.layoutParams.apply { width = target }
            }
            card.bindClick(onClick)
            card.riseIn()
        }
        mini(
            R.id.home_tracker_sholat, R.drawable.ic3d2_sholat, "SHOLAT",
            "$sholatDone/5",
            if (sholatDone == 5) "Lengkap hari ini" else "Sudah tercatat",
            sholatDone / 5f
        ) { act.push(TrackerFragment.newInstance("sholat")) }
        mini(
            R.id.home_tracker_tilawah, R.drawable.ic3d3_khatam, "TILAWAH",
            "$ayat", "Ayat • target 10", ayat / 10f
        ) { act.push(QuranFragment()) }
        mini(
            R.id.home_tracker_dzikir, R.drawable.ic3d2_dzikir, "DZIKIR",
            "$dzikir", "Dari target $dzikirTarget",
            dzikir.toFloat() / dzikirTarget
        ) { act.push(DzikirFragment()) }
    }

    private fun bindLanjutBaca(view: View, repo: Repository, act: MainActivity) {
        val parts = repo.strGet("last_read")?.split(":")
        val sn = parts?.getOrNull(0)?.toIntOrNull()
        val sa = parts?.getOrNull(1)?.toIntOrNull()
        val nama = parts?.getOrNull(2)
        view.findViewById<TextView>(R.id.home_lanjut_title).text =
            if (sn != null && sa != null) "${nama ?: "Surah $sn"} • ayat $sa"
            else "Mulai satu ayat saja"
        view.findViewById<TextView>(R.id.home_lanjut_sub).text =
            if (sn != null) "Ketuk untuk melanjutkan tilawah"
            else "Buka Al-Qur'an dan mulai membaca"
        val card = view.findViewById<View>(R.id.home_lanjut_card)
        card.bindClick {
            if (sn != null && sa != null)
                act.push(SurahFragment.newInstance(sn, sa))
            else act.push(QuranFragment())
        }
        card.riseIn()
    }

    private fun bindAyatHariIni(view: View, act: MainActivity) {
        val ctx = requireContext()
        val dayOfYear = Calendar.getInstance().get(Calendar.DAY_OF_YEAR)
        val pick = AYAT_HARI_INI[dayOfYear % AYAT_HARI_INI.size]
        view.findViewById<TextView>(R.id.home_ayat_ref).text = pick.ref
        view.findViewById<TextView>(R.id.home_ayat_arab)
            .bindArab(ctx, pick.arab, 27f)
        view.findViewById<TextView>(R.id.home_ayat_arti).text = pick.arti
        val card = view.findViewById<View>(R.id.home_ayat_card)
        card.bindClick {
            act.push(SurahFragment.newInstance(pick.surah, pick.ayat))
        }
        card.riseIn()
    }

    private fun bindRamadhanDetail(
        detail: View, day: PrayerDay, repo: Repository
    ) {
        val ctx = requireContext()
        val maghrib = day.times.firstOrNull { it.first == "Maghrib" }?.second
        val imsak = day.times.firstOrNull { it.first == "Imsak" }?.second
        if (!repo.ramadhanVisible() || (maghrib == null && imsak == null))
            return
        detail.findViewById<View>(R.id.home_ramadhan_detail).visibility =
            View.VISIBLE
        bindHomeSectionHeader(
            detail.findViewById(R.id.home_ramadhan_header), "Ramadhan")
        fun menitDari(hm: String): Int {
            val p = hm.split(":")
            return p[0].toInt() * 60 + p[1].toInt()
        }
        fun fmtMenit(m: Int) = "%02d:%02d".format((m / 60) % 24, m % 60)

        if (maghrib != null) {
            val buka = detail.findViewById<View>(R.id.home_buka_card)
            buka.visibility = View.VISIBLE
            buka.riseIn()
            detail.findViewById<TextView>(R.id.home_buka_eyebrow).text =
                "BUKA PUASA • MAGHRIB $maghrib"
            val countdownBig = detail.findViewById<TextView>(
                R.id.home_buka_countdown)
            val statusBuka = detail.findViewById<TextView>(
                R.id.home_buka_status)
            val track = detail.findViewById<View>(
                R.id.home_buka_progress_track)
            val fill = detail.findViewById<View>(
                R.id.home_buka_progress_fill)
            var progressAnimator: android.animation.ValueAnimator? = null
            var progressValue = 0
            fun setProgress(value: Int) {
                progressValue = value.coerceIn(0, 1000)
                fun paint() {
                    val target = (track.width * progressValue / 1000f).toInt()
                        .coerceAtLeast(if (progressValue > 0) ctx.dp(6) else 0)
                    val start = fill.layoutParams.width.coerceAtLeast(0)
                    progressAnimator?.cancel()
                    if (track.width > 0 &&
                        kotlin.math.abs(target - start) > ctx.dp(24)) {
                        progressAnimator = android.animation.ValueAnimator
                            .ofInt(start, target).apply {
                                duration = 300
                                interpolator = DecelerateInterpolator()
                                addUpdateListener {
                                    fill.layoutParams =
                                        fill.layoutParams.apply {
                                            width = it.animatedValue as Int
                                        }
                                }
                                start()
                            }
                    } else {
                        fill.layoutParams =
                            fill.layoutParams.apply { width = target }
                    }
                }
                if (track.width == 0) track.post { paint() } else paint()
            }
            if (imsak != null) {
                detail.findViewById<View>(R.id.home_buka_times).visibility =
                    View.VISIBLE
                detail.findViewById<TextView>(R.id.home_buka_imsak).text =
                    "Imsak $imsak"
                detail.findViewById<TextView>(R.id.home_buka_maghrib).text =
                    "Maghrib $maghrib"
            }
            viewLifecycleOwner.lifecycleScope.launch {
                while (isAdded) {
                    val nowC = Calendar.getInstance()
                    val target = Calendar.getInstance().apply {
                        set(Calendar.HOUR_OF_DAY,
                            maghrib.split(":")[0].toInt())
                        set(Calendar.MINUTE, maghrib.split(":")[1].toInt())
                        set(Calendar.SECOND, 0)
                    }.timeInMillis
                    val diff = (target - System.currentTimeMillis()) / 1000
                    if (diff <= 0) {
                        countdownBig.text = "00:00:00"
                        statusBuka.text =
                            "Sudah waktu berbuka, selamat berbuka"
                        setProgress(1000)
                        break
                    }
                    countdownBig.text = "%02d:%02d:%02d".format(
                        diff / 3600, diff % 3600 / 60, diff % 60)
                    statusBuka.text = "Menuju adzan Maghrib, tetap semangat"
                    if (imsak != null) {
                        val mulai = menitDari(imsak) * 60
                        val selesai = menitDari(maghrib) * 60
                        val kini = nowC.get(Calendar.HOUR_OF_DAY) * 3600 +
                            nowC.get(Calendar.MINUTE) * 60 +
                            nowC.get(Calendar.SECOND)
                        setProgress(
                            ((kini - mulai) * 1000 /
                                maxOf(1, selesai - mulai)).coerceIn(0, 1000))
                    }
                    delay(1000)
                }
            }
        }

        if (imsak != null) {
            val sahurCard = detail.findViewById<View>(R.id.home_sahur_card)
            sahurCard.visibility = View.VISIBLE
            sahurCard.riseIn()
            val alarmMenit = menitDari(imsak) - 30
            detail.findViewById<TextView>(R.id.home_sahur_sub).text =
                "Berbunyi ${fmtMenit(alarmMenit)} • " +
                    "30 menit sebelum imsak $imsak"
            val switchRoot = detail.findViewById<View>(R.id.home_sahur_switch)
            val track = detail.findViewById<MaterialCardView>(
                R.id.home_sahur_switch_track)
            val thumb = detail.findViewById<MaterialCardView>(
                R.id.home_sahur_switch_thumb)
            var checked = repo.trackerGet("alarm_sahur")
            fun paintSwitch(animate: Boolean) {
                track.setCardBackgroundColor(ctx.color(
                    if (checked) R.color.accent else R.color.surface2))
                track.strokeWidth = if (checked) 0 else ctx.dp(1)
                thumb.setCardBackgroundColor(ctx.color(
                    if (checked) R.color.on_accent else R.color.muted))
                val target = ctx.dp(if (checked) 24 else 4).toFloat()
                if (animate) {
                    thumb.animate().translationX(target).setDuration(240)
                        .setInterpolator(OvershootInterpolator(1.4f)).start()
                } else thumb.translationX = target
            }
            paintSwitch(animate = false)
            switchRoot.bindClick {
                checked = !checked
                paintSwitch(animate = true)
                repo.trackerSet("alarm_sahur", checked)
                SahurAlarm.schedule(ctx, imsak, checked)
            }
            if (repo.trackerGet("alarm_sahur"))
                SahurAlarm.schedule(ctx, imsak, true)
        }
    }
}

private fun View.bindClick(onClick: () -> Unit) {
    pressScale()
    setOnClickListener { onClick() }
}

private fun View.pulseSkeleton() {
    fun pulse() {
        if (!isAttachedToWindow) return
        animate().alpha(0.95f).setDuration(750).withEndAction {
            if (isAttachedToWindow) animate().alpha(0.45f)
                .setDuration(750).withEndAction { pulse() }.start()
        }.start()
    }
    post { pulse() }
}

private fun bindHomeSectionHeader(
    root: View, title: String, desc: String? = null
) {
    root.findViewById<TextView>(R.id.home_section_title).text = title
    root.findViewById<TextView>(R.id.home_section_desc).apply {
        text = desc
        visibility = if (desc != null) View.VISIBLE else View.GONE
    }
    root.riseIn()
}

private fun TextView.bindArab(ctx: Context, value: String, baseSize: Float) {
    text = if (ReadingSettings.tajwid(ctx))
        ReadingSettings.tajwidColorize(ctx, value) else value
    textSize = ReadingSettings.scaledArab(ctx, baseSize)
    typeface = ReadingSettings.typeface(ctx)
    setLineSpacing(0f, ReadingSettings.lineHeight(ctx))
}

private data class AyatPilihan(
    val arab: String, val arti: String, val ref: String,
    val surah: Int, val ayat: Int
)

private val AYAT_HARI_INI = listOf(
    AyatPilihan(
        "فَإِنَّ مَعَ الْعُسْرِ يُسْرًا",
        "Sesungguhnya beserta kesulitan ada kemudahan.",
        "QS. Asy-Syarh: 5", 94, 5
    ),
    AyatPilihan(
        "فَاذْكُرُونِي أَذْكُرْكُمْ وَاشْكُرُوا لِي وَلَا تَكْفُرُونِ",
        "Ingatlah Aku, niscaya Aku ingat kepadamu. Bersyukurlah kepada-Ku.",
        "QS. Al-Baqarah: 152", 2, 152
    ),
    AyatPilihan(
        "أَلَا بِذِكْرِ اللَّهِ تَطْمَئِنُّ الْقُلُوبُ",
        "Ingatlah, hanya dengan mengingat Allah hati menjadi tenteram.",
        "QS. Ar-Ra'd: 28", 13, 28
    ),
    AyatPilihan(
        "وَقَالَ رَبُّكُمُ ادْعُونِي أَسْتَجِبْ لَكُمْ",
        "Tuhanmu berfirman: Berdoalah kepada-Ku, niscaya Kukabulkan.",
        "QS. Ghafir: 60", 40, 60
    ),
    AyatPilihan(
        "وَلَا تَهِنُوا وَلَا تَحْزَنُوا وَأَنتُمُ الْأَعْلَوْنَ إِن كُنتُم مُّؤْمِنِينَ",
        "Janganlah kamu bersikap lemah dan bersedih hati.",
        "QS. Ali 'Imran: 139", 3, 139
    ),
    AyatPilihan(
        "لَئِن شَكَرْتُمْ لَأَزِيدَنَّكُمْ",
        "Jika kamu bersyukur, niscaya Aku tambahkan nikmat kepadamu.",
        "QS. Ibrahim: 7", 14, 7
    ),
    AyatPilihan(
        "وَمَن يَتَّقِ اللَّهَ يَجْعَل لَّهُ مَخْرَجًا",
        "Siapa bertakwa kepada Allah, Dia adakan jalan keluar baginya.",
        "QS. At-Talaq: 2", 65, 2
    )
)

// ── Custom view hero/kartu: dideklarasikan di XML, digambar di sini ──────

/** Gambar gurun dipotong dari bawah: dunes selalu terlihat. */
@android.annotation.SuppressLint("AppCompatCustomView")
class HomeBottomCropImageView : ImageView {
    constructor(ctx: Context) : super(ctx)
    constructor(ctx: Context, attrs: AttributeSet?) : super(ctx, attrs)

    init { scaleType = ScaleType.MATRIX }

    // Scene hanya latar: ukuran intrinsik gambar (1080x760 nodpi) tidak
    // boleh menentukan tinggi kartu. Tanpa ini kartu memanjang mengikuti
    // gambar, arc ketarik vertikal, dan ada ruang kosong besar di bawah
    // timeline. Tinggi kartu murni dari konten teks.
    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        setMeasuredDimension(
            resolveSize(0, widthMeasureSpec),
            resolveSize(0, heightMeasureSpec)
        )
    }

    override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) {
        super.onLayout(changed, l, t, r, b)
        val d = drawable ?: return
        if (width == 0 || d.intrinsicWidth <= 0) return
        val scale = maxOf(
            width.toFloat() / d.intrinsicWidth,
            height.toFloat() / d.intrinsicHeight
        )
        val dx = (width - d.intrinsicWidth * scale) / 2f
        val dy = height - d.intrinsicHeight * scale * 0.96f
        imageMatrix = android.graphics.Matrix().apply {
            setScale(scale, scale)
            postTranslate(dx, dy.coerceAtMost(0f))
        }
    }

    override fun setImageResource(resId: Int) {
        super.setImageResource(resId)
        post { requestLayout() }
    }
}

/** Scrim hero: gradien gelap di atas scene/arc, di bawah teks. */
class HomeHeroVeilView : View {
    constructor(ctx: Context) : super(ctx)
    constructor(ctx: Context, attrs: AttributeSet?) : super(ctx, attrs)

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)

    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) {
        super.onSizeChanged(w, h, ow, oh)
        paint.shader = LinearGradient(
            0f, 0f, 0f, h.toFloat(),
            intArrayOf(
                0xB3000000.toInt(), 0x73000000, 0xCC000000.toInt()),
            null, Shader.TileMode.CLAMP
        )
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), paint)
    }
}

private val homeGlassFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    style = Paint.Style.FILL
}
private val homeGlassStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    style = Paint.Style.STROKE
    color = 0x66F7F3EA
}

private fun Canvas.drawHomeGlass(
    view: View, radiusDp: Int, fillColor: Int
) {
    val ctx = view.context
    val stroke = maxOf(1, ctx.dp(1) / 2).toFloat()
    homeGlassFill.color = fillColor
    homeGlassStroke.strokeWidth = stroke
    val rect = RectF(
        stroke / 2, stroke / 2,
        view.width - stroke / 2, view.height - stroke / 2)
    val radius = ctx.dp(radiusDp).toFloat()
    drawRoundRect(rect, radius, radius, homeGlassFill)
    drawRoundRect(rect, radius, radius, homeGlassStroke)
}

/** Glass pill lokasi/Hijriah di atas scrim, di bawah teksnya sendiri. */
class HomeGlassPillLayout : LinearLayout {
    constructor(ctx: Context) : super(ctx)
    constructor(ctx: Context, attrs: AttributeSet?) : super(ctx, attrs)

    init { setWillNotDraw(false) }

    override fun onDraw(canvas: Canvas) {
        canvas.drawHomeGlass(this, 999, 0xA6000000.toInt())
        super.onDraw(canvas)
    }
}

/** Glass pill countdown: lebih gelap agar teks putih kontras tinggi. */
class HomeGlassCountdownLayout : LinearLayout {
    constructor(ctx: Context) : super(ctx)
    constructor(ctx: Context, attrs: AttributeSet?) : super(ctx, attrs)

    init { setWillNotDraw(false) }

    override fun onDraw(canvas: Canvas) {
        canvas.drawHomeGlass(this, 999, 0xB3000000.toInt())
        super.onDraw(canvas)
    }
}

/** Glass timeline 5 waktu: gelap pekat, teks di atasnya. */
class HomeGlassTimelineLayout : LinearLayout {
    constructor(ctx: Context) : super(ctx)
    constructor(ctx: Context, attrs: AttributeSet?) : super(ctx, attrs)

    init { setWillNotDraw(false) }

    override fun onDraw(canvas: Canvas) {
        canvas.drawHomeGlass(this, 18, 0xD90A0F0D.toInt())
        super.onDraw(canvas)
    }
}

/** Pattern geometri Islami halus: kisi belah ketupat + bintang delapan. */
class HomePatternView : View {
    constructor(ctx: Context) : super(ctx)
    constructor(ctx: Context, attrs: AttributeSet?) : super(ctx, attrs)

    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = context.dp(1).toFloat() * 0.8f
        color = context.color(R.color.accent)
        alpha = 26
    }
    private val dot = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = context.color(R.color.accent)
        alpha = 34
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val step = context.dp(54).toFloat()
        val r = step * 0.30f
        var row = 0
        var y = -step / 2
        while (y < height + step) {
            var x = if (row % 2 == 0) -step / 2 else 0f
            while (x < width + step) {
                val path = Path()
                for (i in 0 until 16) {
                    val rr = if (i % 2 == 0) r else r * 0.72f
                    val a = Math.PI * i / 8 - Math.PI / 2
                    val px = x + (rr * cos(a)).toFloat()
                    val py = y + (rr * sin(a)).toFloat()
                    if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
                }
                path.close()
                canvas.drawPath(path, stroke)
                canvas.drawCircle(x, y, context.dp(1).toFloat() * 1.1f, dot)
                x += step
            }
            y += step * 0.86f
            row++
        }
    }
}

/** Rosette bintang delapan untuk header section. */
class HomeRosetteView : View {
    constructor(ctx: Context) : super(ctx)
    constructor(ctx: Context, attrs: AttributeSet?) : super(ctx, attrs)

    private val gold = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = context.dp(1).toFloat() * 1.4f
        color = context.color(R.color.accent)
    }
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = context.color(R.color.accent_soft)
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val cx = width / 2f; val cy = height / 2f
        val rOut = minOf(cx, cy) - gold.strokeWidth
        val rIn = rOut * 0.72f
        val path = Path()
        for (i in 0 until 16) {
            val r = if (i % 2 == 0) rOut else rIn
            val a = Math.PI * i / 8 - Math.PI / 2
            val x = cx + (r * cos(a)).toFloat()
            val y = cy + (r * sin(a)).toFloat()
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        path.close()
        canvas.drawPath(path, fill)
        canvas.drawPath(path, gold)
        canvas.drawCircle(cx, cy, rOut * 0.58f, gold)
    }
}

/** Ring progres countdown Ramadhan. */
class HomeRingView : View {
    constructor(ctx: Context) : super(ctx)
    constructor(ctx: Context, attrs: AttributeSet?) : super(ctx, attrs)

    var progress: Float = 0f
        set(v) {
            val target = v.coerceIn(0f, 1f)
            android.animation.ValueAnimator.ofFloat(field, target).apply {
                duration = 320
                interpolator = DecelerateInterpolator()
                addUpdateListener {
                    field = it.animatedValue as Float; invalidate()
                }
                start()
            }
        }

    private val track = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND
        color = context.color(R.color.surface2)
    }
    private val arc = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND
    }
    private val glow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }

    private fun progressColor(p: Float): Int {
        val stops = intArrayOf(
            0xFF2E7D6B.toInt(), 0xFFD6B25E.toInt(), 0xFF4CAF7D.toInt())
        val seg = (p.coerceIn(0f, 0.999f) * 2).toInt()
        val frac = p * 2 - seg
        return android.graphics.Color.rgb(
            (android.graphics.Color.red(stops[seg]) +
                (android.graphics.Color.red(stops[seg + 1]) -
                    android.graphics.Color.red(stops[seg])) * frac).toInt(),
            (android.graphics.Color.green(stops[seg]) +
                (android.graphics.Color.green(stops[seg + 1]) -
                    android.graphics.Color.green(stops[seg])) * frac).toInt(),
            (android.graphics.Color.blue(stops[seg]) +
                (android.graphics.Color.blue(stops[seg + 1]) -
                    android.graphics.Color.blue(stops[seg])) * frac).toInt()
        )
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val stroke = width * 0.045f
        track.strokeWidth = stroke; arc.strokeWidth = stroke
        val inset = stroke / 2 + 2f
        val rect = RectF(inset, inset, width - inset, height - inset)
        canvas.drawArc(rect, 0f, 360f, false, track)
        val c = progressColor(progress)
        arc.color = c; glow.color = c
        canvas.drawArc(rect, -90f, 360f * progress, false, arc)
        if (progress > 0f) {
            val a = Math.toRadians(-90.0 + 360.0 * progress)
            val r = (width - inset * 2) / 2f
            val cx = width / 2f + (r * cos(a)).toFloat()
            val cy = height / 2f + (r * sin(a)).toFloat()
            glow.alpha = 70
            canvas.drawCircle(cx, cy, stroke * 1.15f, glow)
            glow.alpha = 255
            canvas.drawCircle(cx, cy, stroke * 0.62f, glow)
        }
    }
}

/** Fase bulan dari tanggal Hijriah. */
class HomeMoonPhaseView : View {
    constructor(ctx: Context) : super(ctx)
    constructor(ctx: Context, attrs: AttributeSet?) : super(ctx, attrs)

    var hijriDay: Int = 15
        set(v) { field = v; invalidate() }

    private val light = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL; color = 0xFFF2DFA7.toInt()
    }
    private val dark = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL; color = 0x59000000
    }
    private val ring = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = context.dp(1).toFloat() * 0.8f
        color = 0x66F7F3EA
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val cx = width / 2f; val cy = height / 2f
        val r = minOf(cx, cy) - ring.strokeWidth
        canvas.drawCircle(cx, cy, r, dark)
        val frac = (1 - cos(
            2 * Math.PI * (hijriDay.coerceIn(1, 30) - 1) / 29.5)) / 2
        canvas.save()
        val clip = Path().apply { addCircle(cx, cy, r, Path.Direction.CW) }
        canvas.clipPath(clip)
        val terminator = (1 - 2 * frac).toFloat() * r
        val rect = RectF(cx - r, cy - r, cx + r, cy + r)
        if (hijriDay <= 15) {
            canvas.drawArc(rect, -90f, 180f, true, light)
            val oval = RectF(
                cx - kotlin.math.abs(terminator), cy - r,
                cx + kotlin.math.abs(terminator), cy + r)
            canvas.drawOval(oval, if (frac < 0.5) dark else light)
        } else {
            canvas.drawArc(rect, 90f, 180f, true, light)
            val oval = RectF(
                cx - kotlin.math.abs(terminator), cy - r,
                cx + kotlin.math.abs(terminator), cy + r)
            canvas.drawOval(oval, if (frac < 0.5) dark else light)
        }
        canvas.restore()
        canvas.drawCircle(cx, cy, r, ring)
    }
}

data class HeroPhase(
    val fromRes: Int, val toRes: Int, val fraction: Float,
    val tint: Int, val sunProgress: Float, val nightAlpha: Float
)

private fun heroPhase(day: PrayerDay): HeroPhase {
    fun min(name: String, fallback: Int): Int =
        day.times.firstOrNull { it.first == name }?.second
            ?.split(":")?.let { it[0].toInt() * 60 + it[1].toInt() }
            ?: fallback
    val subuh = min("Subuh", 270)
    val syuruq = min("Syuruq", 360)
    val dzuhur = min("Dzuhur", 720)
    val ashar = min("Ashar", 930)
    val maghrib = min("Maghrib", 1080)
    val isya = min("Isya", 1170)
    val anchors = listOf(
        subuh to R.drawable.hero_subuh,
        (syuruq + 45) to R.drawable.hero_pagi,
        dzuhur to R.drawable.hero_siang,
        ashar to R.drawable.hero_ashar,
        maghrib to R.drawable.hero_maghrib,
        (isya + 30) to R.drawable.hero_isya
    )
    val tints = listOf(
        0x2E3B2A5E, 0x140E4A3A, 0x0A0E4A3A,
        0x1F7A4A12, 0x336B2410, 0x2E06121F
    )
    val now = Calendar.getInstance()
    val nowMin = now.get(Calendar.HOUR_OF_DAY) * 60f +
        now.get(Calendar.MINUTE) + now.get(Calendar.SECOND) / 60f
    var from = anchors.last(); var to = anchors.first()
    var fromTint = tints.last(); var toTint = tints.first()
    var start = from.first - 24 * 60; var end = to.first
    for (i in anchors.indices) {
        val a = anchors[i]
        val b = anchors[(i + 1) % anchors.size]
        val aMin = a.first
        val bMin = if (b.first > a.first) b.first else b.first + 24 * 60
        val cur = if (nowMin >= aMin) nowMin else nowMin + 24 * 60
        if (cur >= aMin && cur < bMin) {
            from = a; to = b; start = aMin; end = bMin
            fromTint = tints[i]; toTint = tints[(i + 1) % tints.size]
            break
        }
    }
    val cur = if (nowMin >= start) nowMin else nowMin + 24 * 60
    val raw = ((cur - start) / maxOf(1, end - start)).coerceIn(0f, 1f)
    val fraction = raw * raw * (3f - 2f * raw)
    fun lerpColor(a: Int, b: Int, f: Float): Int {
        fun ch(shift: Int): Int {
            val av = (a shr shift) and 0xFF; val bv = (b shr shift) and 0xFF
            return (av + (bv - av) * f).toInt().coerceIn(0, 255)
        }
        return (ch(24) shl 24) or (ch(16) shl 16) or
            (ch(8) shl 8) or ch(0)
    }
    val sunProgress =
        ((nowMin - syuruq) / maxOf(1, maghrib - syuruq)).coerceIn(0f, 1f)
    val nightAlpha = when {
        nowMin >= isya || nowMin < subuh -> 1f
        nowMin >= maghrib -> (nowMin - maghrib) / maxOf(1, isya - maghrib)
        nowMin < syuruq -> 1f - (nowMin - subuh) / maxOf(1, syuruq - subuh)
        else -> 0f
    }.coerceIn(0f, 1f)
    return HeroPhase(
        from.second, to.second, fraction,
        lerpColor(fromTint, toTint, fraction), sunProgress, nightAlpha
    )
}

/**
 * Arc perjalanan matahari/bulan: garis glow berlapis, titik lima waktu
 * sholat berhalo, penanda matahari (siang) / sabit (malam) yang bergerak
 * mengikuti waktu. View ini di home_hero.xml berada di bawah scrim dan
 * di bawah konten teks, jadi tidak pernah menimpa teks.
 */
class HomePrayerArcView : View {
    constructor(ctx: Context) : super(ctx)
    constructor(ctx: Context, attrs: AttributeSet?) : super(ctx, attrs)

    private val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeWidth = context.dp(7).toFloat()
        color = 0xFFFFD98A.toInt()
        alpha = 90
    }
    private val midPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeWidth = context.dp(3).toFloat()
        color = 0xFFFFD98A.toInt()
        alpha = 140
    }
    private val corePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeWidth = context.dp(1).toFloat() * 1.35f
        color = 0xFFF7F3EA.toInt()
        alpha = 235
        pathEffect = android.graphics.DashPathEffect(
            floatArrayOf(
                context.dp(5).toFloat(), context.dp(5).toFloat()), 0f)
    }
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }
    private val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 1.5f
        color = 0x66000000
    }
    private var day: PrayerDay? = null
    private var phase: HeroPhase? = null

    fun update(day: PrayerDay, phase: HeroPhase) {
        this.day = day; this.phase = phase; invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val day = day ?: return
        val phase = phase ?: return
        val w = width.toFloat(); val h = height.toFloat()
        fun min(name: String, fallback: Int): Int =
            day.times.firstOrNull { it.first == name }?.second
                ?.split(":")?.let { it[0].toInt() * 60 + it[1].toInt() }
                ?: fallback
        val subuh = min("Subuh", 270)
        val isya = min("Isya", 1170)
        val now = Calendar.getInstance()
        val nowMin = now.get(Calendar.HOUR_OF_DAY) * 60f +
            now.get(Calendar.MINUTE) + now.get(Calendar.SECOND) / 60f

        if (phase.nightAlpha > 0.05f) {
            fill.color = 0xFFF7F3EA.toInt()
            for (i in 0 until 42) {
                val x = ((i * 173) % 1000) / 1000f * w
                val y = ((i * 97) % 380) / 1000f * h
                fill.alpha = (150 * phase.nightAlpha).toInt()
                canvas.drawCircle(x, y, if (i % 6 == 0) 2f else 1.1f, fill)
            }
        }

        // Arc di area langit hero, di bawah layer teks. Ujung arc diberi
        // inset 30dp dari tepi kartu agar titik Subuh/Isya + halo penanda
        // tidak kepotong tepi, dan garis ujung berhenti di atas timeline
        // (bukan menembus/menghilang di balik glass timeline).
        val cx = w / 2f
        val cy = h - context.dp(98).toFloat()
        val rx = (w / 2f - context.dp(30)).coerceAtLeast(context.dp(60).toFloat())
        val ry = (cy - context.dp(60)).coerceAtLeast(context.dp(40).toFloat())
        val rect = RectF(cx - rx, cy - ry, cx + rx, cy + ry)
        canvas.drawArc(rect, 180f, 180f, false, glowPaint)
        canvas.drawArc(rect, 180f, 180f, false, midPaint)
        canvas.drawArc(rect, 180f, 180f, false, corePaint)

        fun pointAt(frac: Float): Pair<Float, Float> {
            val a = Math.PI * (1 - frac.coerceIn(0f, 1f))
            return (cx + rx * cos(a)).toFloat() to
                (cy - ry * sin(a)).toFloat()
        }
        fun fracOf(minute: Int): Float =
            (minute - subuh).toFloat() / maxOf(1, isya - subuh)

        // Titik lima waktu sholat: halo lembut + inti terang + ring gelap.
        listOf("Subuh", "Dzuhur", "Ashar", "Maghrib", "Isya").forEach { name ->
            val m = min(name, subuh)
            val (x, y) = pointAt(fracOf(m))
            val lewat = m <= nowMin
            fill.color = if (lewat) 0xFFD6B25E.toInt()
                else 0xFFF7F3EA.toInt()
            fill.alpha = if (lewat) 150 else 110
            canvas.drawCircle(x, y, context.dp(7).toFloat(), fill)
            fill.alpha = 255
            canvas.drawCircle(x, y, context.dp(3).toFloat(), fill)
            canvas.drawCircle(
                x, y, context.dp(3).toFloat() + 1.5f, ringPaint)
        }

        // Penanda bergerak: siang Subuh->Isya, malam Isya->Subuh berikutnya.
        val markerFrac = if (nowMin in subuh.toFloat()..isya.toFloat()) {
            fracOf(nowMin.toInt())
        } else {
            val nightSpan = (24 * 60 - (isya - subuh)).coerceAtLeast(1)
            val elapsed = if (nowMin > isya) nowMin - isya
                else nowMin + 24 * 60 - isya
            (elapsed / nightSpan).coerceIn(0f, 1f)
        }
        val (mx, my) = pointAt(markerFrac)
        if (phase.nightAlpha > 0.55f) {
            fill.color = 0xFFF2DFA7.toInt(); fill.alpha = 110
            canvas.drawCircle(mx, my, context.dp(10).toFloat(), fill)
            fill.alpha = 255
            canvas.drawCircle(mx, my, context.dp(6).toFloat(), fill)
            fill.color = 0xCC0A1426.toInt()
            canvas.drawCircle(
                mx + context.dp(3).toFloat(), my - context.dp(2).toFloat(),
                context.dp(5).toFloat(), fill)
        } else {
            fill.color = 0xFFFFC456.toInt(); fill.alpha = 110
            canvas.drawCircle(mx, my, context.dp(11).toFloat(), fill)
            fill.alpha = 170
            canvas.drawCircle(mx, my, context.dp(7).toFloat(), fill)
            fill.color = 0xFFFFD98A.toInt(); fill.alpha = 255
            canvas.drawCircle(mx, my, context.dp(5).toFloat(), fill)
            fill.color = 0xFFFFF3D6.toInt()
            canvas.drawCircle(mx, my, context.dp(3).toFloat(), fill)
        }
    }
}
