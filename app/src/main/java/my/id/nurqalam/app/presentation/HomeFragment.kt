package my.id.nurqalam.app.presentation

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Typeface
import android.location.LocationManager
import android.os.Bundle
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

        // Header persis referensi: NurQalam + tagline, salam di teks atas.
        view.findViewById<TextView>(R.id.home_app_bar_sub).text =
            "Teman ibadah terbaikmu ♥"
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
                    ringDays.textSize = 13.5f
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
            add(Triple(R.drawable.ic_ref_quran, "Al-Qur'an") {
                act.push(QuranFragment())
            })
            add(Triple(R.drawable.ic_ref_kiblat, "Kiblat") {
                act.push(QiblaFragment())
            })
            add(Triple(R.drawable.ic_ref_dzikir, "Dzikir") {
                act.push(DzikirFragment())
            })
            add(Triple(R.drawable.ic_ref_ramadhan, "Ramadhan") {
                act.push(RamadhanFragment())
            })
            add(Triple(R.drawable.ic_ref_doa, "Doa") { act.push(DoaFragment()) })
            add(Triple(R.drawable.ic3d3_hadits, "Hadits") { act.push(HaditsFragment()) })
            add(Triple(R.drawable.ic3d2_radio, "Murottal") { act.push(RadioFragment()) })
            add(Triple(R.drawable.ic3d2_zakat, "Zakat") { act.push(ZakatFragment()) })
        }
        val tileIds = listOf(
            R.id.home_quick_0, R.id.home_quick_1, R.id.home_quick_2,
            R.id.home_quick_3, R.id.home_quick_4, R.id.home_quick_5,
            R.id.home_quick_6, R.id.home_quick_7
        )
        view.findViewById<View>(R.id.home_quick_header)
            .findViewById<View>(R.id.home_section_action).apply {
                visibility = View.VISIBLE
                bindClick { act.push(LibraryFragment()) }
            }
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
                lat = loc.latitude; lon = loc.longitude; place = runCatching {
                    android.location.Geocoder(ctx, Locale("id", "ID"))
                        .getFromLocation(lat, lon, 1)?.firstOrNull()
                        ?.let { it.locality ?: it.subAdminArea ?: it.adminArea }
                }.getOrNull() ?: place
                repo.strSet("home_lat", lat.toString())
                repo.strSet("home_lon", lon.toString())
                repo.strSet("home_place", place)
            }
        } else view.postDelayed({
            if (isAdded) requestPermissions(
                arrayOf(Manifest.permission.ACCESS_COARSE_LOCATION), 2)
        }, 2000)

        view.post {
            val topFrame = view.findViewById<View>(R.id.home_top_scene)
                ?.parent as? View
            (topFrame?.layoutParams as?
                android.widget.LinearLayout.LayoutParams)?.topMargin =
                -SceneInsets.statusPx
            topFrame?.requestLayout()
            view.findViewById<View>(R.id.home_app_bar_row)?.let { row ->
                val bar = row.parent as View
                bar.setPadding(bar.paddingLeft,
                    bar.paddingTop + SceneInsets.statusPx,
                    bar.paddingRight, bar.paddingBottom)
            }
        }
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
                    tint.setBackgroundColor(0)
                    view.findViewById<android.widget.ImageView>(
                        R.id.home_top_scene)?.setImageResource(phase.fromRes)
                    // Satu gambar scene saja (home_top_scene) di belakang
                    // navbar transparan + hero: tidak ada patahan warna.
                    sceneA.visibility = View.GONE
                    sceneB.visibility = View.GONE
                    arc.update(day, phase)
                    delay(20_000)
                }
            }
            hero.findViewById<TextView>(R.id.home_hero_place).text = place
            hero.findViewById<TextView>(R.id.home_hero_hijri).text = day.hijri
            hero.findViewById<TextView>(R.id.home_hero_date).text =
                SimpleDateFormat("EEEE, d MMMM yyyy", Locale("id", "ID"))
                    .format(Date())
            hero.findViewById<TextView>(R.id.home_hero_label).text =
                "Jadwal Hari Ini"
            // Kartu countdown di bawah hero, persis referensi.
            val cdLabel = view.findViewById<TextView>(
                R.id.home_countdown_label)
            val cdTime = view.findViewById<TextView>(
                R.id.home_countdown_time)
            view.findViewById<View>(R.id.home_countdown_detail)
                .bindClick {
                    val scroll = view.findViewById<android.widget.ScrollView>(
                        R.id.home_scroll)
                    scroll.post {
                        scroll.smoothScrollTo(0, detailBox.top)
                    }
                }
            if (next != null) {
                cdLabel.text = "Menuju ${next.first} dalam"
                viewLifecycleOwner.lifecycleScope.launch {
                    while (isAdded) {
                        val target = Calendar.getInstance().apply {
                            set(Calendar.HOUR_OF_DAY,
                                next.second.split(":")[0].toInt())
                            set(Calendar.MINUTE,
                                next.second.split(":")[1].toInt())
                            set(Calendar.SECOND, 0)
                        }.timeInMillis
                        val diff = (target -
                            System.currentTimeMillis()) / 1000
                        if (diff < 0) break
                        cdTime.text = "%02d:%02d:%02d".format(
                            diff / 3600, diff % 3600 / 60, diff % 60)
                        delay(1000)
                    }
                }
            } else {
                cdLabel.text = "Jadwal hari ini selesai"
                cdTime.text = day.gregorian
                cdTime.textSize = 20f
            }

            val timeline = hero.findViewById<LinearLayout>(
                R.id.home_hero_timeline)
            five.forEachIndexed { idx, (name, hm) ->
                val active = next?.first == name
                val lewat = minutes(hm) <= nowMin
                val item = inflater.inflate(
                    R.layout.home_timeline_item, timeline, false)
                val dot = item.findViewById<View>(R.id.home_timeline_dot)
                dot.setBackgroundResource(R.drawable.bg_pill_gold)
                dot.alpha = if (lewat || active) 1f else 0.55f
                // Titik mengikuti lengkung arc referensi: Subuh/Isya
                // lebih rendah, Dzuhur/Ashar/Maghrib lebih tinggi.
                (dot.layoutParams as? android.widget.FrameLayout.LayoutParams)
                    ?.topMargin = ctx.dp(
                        listOf(10, 3, 0, 3, 10).getOrElse(idx) { 0 })
                item.findViewById<View>(R.id.home_timeline_ring)
                    .visibility = if (active) View.VISIBLE else View.GONE
                item.findViewById<ImageView>(R.id.home_timeline_icon)
                    .setImageResource(when (name) {
                        "Subuh" -> R.drawable.ic_prayer_sunrise
                        "Maghrib" -> R.drawable.ic_prayer_sunset
                        "Isya" -> R.drawable.ic_prayer_moon
                        else -> R.drawable.ic_prayer_sun
                    })
                item.findViewById<View>(R.id.home_timeline_soon)
                    .visibility = if (active) View.VISIBLE else View.GONE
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
                    // Di atas gambar hero: emas/putih tetap agar terbaca
                    // di semua scheme termasuk terang.
                    setTextColor(if (active) 0xFFF5D98B.toInt()
                        else 0xFFFFFFFF.toInt())
                }
                item.findViewById<TextView>(R.id.home_timeline_time).apply {
                    text = hm
                    textSize = 13.5f
                    setTextColor(0xFFFFFFFF.toInt())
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
            R.id.home_tracker_sholat, R.drawable.ic_ref_sholat, "Sholat",
            "$sholatDone/5",
            if (sholatDone == 5) "Lengkap hari ini" else "Sudah tercatat",
            sholatDone / 5f
        ) { act.push(TrackerFragment.newInstance("sholat")) }
        mini(
            R.id.home_tracker_tilawah, R.drawable.ic_ref_tilawah, "Tilawah",
            "$ayat", "Ayat • target 10", ayat / 10f
        ) { act.push(QuranFragment()) }
        mini(
            R.id.home_tracker_dzikir, R.drawable.ic_ref_dzikir, "Dzikir",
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

