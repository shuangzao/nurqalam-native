package my.id.nurqalam.app.presentation

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.location.LocationManager
import android.os.Bundle
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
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
import my.id.nurqalam.app.presentation.components.NoorProgress
import my.id.nurqalam.app.presentation.components.NoorSwitch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.cos
import kotlin.math.sin

/**
 * Beranda NurQalam: hero gurun 6 waktu dengan arc perjalanan
 * matahari/bulan + titik waktu sholat, fase bulan, tracker ringkas,
 * akses cepat, lanjut baca, ayat & doa hari ini, Nura, hadits,
 * imsakiyah. Simple premium, pattern Islami halus, card netral Threads.
 */
class HomeFragment : Fragment() {
    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View {
        val view = inflater.inflate(R.layout.fragment_home, container, false)
        val root = view.findViewById<LinearLayout>(R.id.root)
        val ctx = requireContext()
        val act = requireActivity() as MainActivity
        NurQalamApp.checkCrash(act)
        val repo = Repository(ctx)
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        val salam = when (hour) {
            in 4..10 -> "Selamat pagi"
            in 11..14 -> "Selamat siang"
            in 15..17 -> "Selamat sore"
            else -> "Selamat malam"
        }

        // ── App bar ringkas ──────────────────────────────────────────────
        root.addView(ctx.sectionBox(topDp = 12, bottomDp = 12).apply {
            addView(LinearLayout(ctx).apply {
                orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                addView(ImageView(ctx).apply {
                    setImageResource(R.drawable.ic3d2_quran)
                    scaleType = ImageView.ScaleType.FIT_CENTER
                    layoutParams = LinearLayout.LayoutParams(ctx.dp(40), ctx.dp(40))
                })
                addView(LinearLayout(ctx).apply {
                    orientation = LinearLayout.VERTICAL
                    layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
                        .apply { leftMargin = ctx.dp(11) }
                    addView(TextView(ctx).apply {
                        text = "Assalamu'alaikum"; textSize = 11.5f; maxLines = 1
                        letterSpacing = 0.06f
                        typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                        setTextColor(ctx.color(R.color.accent))
                    })
                    addView(TextView(ctx).apply {
                        text = "NurQalam • $salam"; textSize = 15.5f; maxLines = 1
                        ellipsize = android.text.TextUtils.TruncateAt.END
                        letterSpacing = -0.01f
                        typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                        setTextColor(ctx.color(R.color.text))
                        layoutParams = LinearLayout.LayoutParams(-1, -2)
                            .apply { topMargin = ctx.dp(1) }
                    })
                })
                addView(circleButton(ctx, R.drawable.ic3d3_ai, "Tanya Nura") {
                    act.push(AiChatFragment())
                }.apply {
                    (layoutParams as LinearLayout.LayoutParams).rightMargin = ctx.dp(8)
                })
                addView(circleButton(ctx, R.drawable.ic_lucide_search, "Cari fitur", tint = true) {
                    act.push(LibraryFragment())
                })
                riseIn()
            })
        })

        // ── Hero (skeleton seukuran asli, diisi data cache/network) ─────
        val heroBox = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
        heroBox.addView(heroSkeleton(ctx))
        root.addView(heroBox)

        // ── Tracker ringkas hari ini (data nyata) ────────────────────────
        root.addView(ctx.sectionBox(topDp = 12).apply {
            addView(trackerStrip(ctx, repo, act))
        })

        // ── Countdown Ramadhan + ring (1 bulan sebelum, hilang saat tiba)
        val ramadhanStart = RamadhanLock.nextRamadhanStart()
        if (RamadhanLock.showCountdown() && ramadhanStart != null) {
            val hijriYear = RamadhanLock.hijri(ramadhanStart).first
            val tanggal = SimpleDateFormat("d MMMM yyyy", Locale("id", "ID"))
                .format(ramadhanStart.time)
            val cdCard = ctx.card()
            cdCard.orientation = LinearLayout.HORIZONTAL
            cdCard.gravity = Gravity.CENTER_VERTICAL
            val ringBox = FrameLayout(ctx).apply {
                layoutParams = LinearLayout.LayoutParams(ctx.dp(76), ctx.dp(76))
                    .apply { rightMargin = ctx.dp(14) }
            }
            val ring = RingView(ctx).apply {
                layoutParams = FrameLayout.LayoutParams(-1, -1)
            }
            val ringDays = TextView(ctx).apply {
                gravity = Gravity.CENTER; textSize = 20f
                fontFeatureSettings = "tnum"; includeFontPadding = false
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                setTextColor(ctx.color(R.color.text))
                layoutParams = FrameLayout.LayoutParams(-1, -1, Gravity.CENTER)
            }
            ringBox.addView(ring); ringBox.addView(ringDays)
            cdCard.addView(ringBox)
            val cdText = LinearLayout(ctx).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
            }
            cdText.addView(ctx.eyebrow("Menuju Ramadhan $hijriYear H"))
            val cdBig = TextView(ctx).apply {
                textSize = 19f; fontFeatureSettings = "tnum"
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                setTextColor(ctx.color(R.color.text))
            }
            cdText.addView(cdBig)
            cdText.addView(TextView(ctx).apply {
                text = "1 Ramadhan perkiraan $tanggal • menunggu sidang isbat"
                textSize = 12.5f; setTextColor(ctx.color(R.color.muted))
                setLineSpacing(0f, 1.3f)
                layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = ctx.dp(3) }
            })
            cdCard.addView(cdText)
            root.addView(ctx.sectionBox(topDp = 2, bottomDp = 2).apply { addView(cdCard) })
            lifecycleScope.launch {
                while (isAdded) {
                    val diff = (ramadhanStart.timeInMillis - System.currentTimeMillis()) / 1000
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

        // ── Akses cepat: tile netral, ikon 3D unik ───────────────────────
        root.addView(ctx.sectionBox().apply {
            addView(ctx.sectionHeader("Akses Cepat"))
            addView(quickGrid(ctx, buildList {
                add(Feature(R.drawable.ic3d2_quran, "Al-Qur'an") { act.push(QuranFragment()) })
                add(Feature(R.drawable.ic3d2_kiblat, "Kiblat") { act.push(QiblaFragment()) })
                add(Feature(R.drawable.ic3d2_dzikir, "Dzikir") { act.push(DzikirFragment()) })
                if (repo.ramadhanVisible())
                    add(Feature(R.drawable.ic3d2_puasa, "Ramadhan") { act.push(RamadhanFragment()) })
                else
                    add(Feature(R.drawable.ic3d2_sholat, "Tracker") {
                        act.push(TrackerFragment.newInstance("sholat"))
                    })
                add(Feature(R.drawable.ic3d2_doa, "Doa") { act.push(DoaFragment()) })
                add(Feature(R.drawable.ic3d2_zakat, "Zakat") { act.push(ZakatFragment()) })
                add(Feature(R.drawable.ic3d2_radio, "Radio") { act.push(RadioFragment()) })
                add(Feature(R.drawable.ic3d2_buku, "Semua Fitur") { act.push(LibraryFragment()) })
            }))
        })

        // ── Lanjut baca (posisi nyata) ───────────────────────────────────
        root.addView(ctx.sectionBox(topDp = 4).apply {
            addView(lanjutBacaCard(ctx, repo, act))
        })

        // ── Ayat & doa hari ini ──────────────────────────────────────────
        root.addView(ctx.sectionBox().apply {
            addView(ctx.sectionHeader("Hari Ini"))
            addView(ayatHariIniCard(ctx, act))
            val doaSlot = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
            doaSlot.addView(ctx.skeleton(118))
            addView(doaSlot)
            lifecycleScope.launch {
                val doa = withContext(Dispatchers.IO) {
                    runCatching { Content.doa(ctx) }.getOrNull()
                }
                if (!isAdded || doa.isNullOrEmpty()) return@launch
                val dayOfYear = Calendar.getInstance().get(Calendar.DAY_OF_YEAR)
                val pick = doa[dayOfYear % doa.size]
                doaSlot.clear()
                doaSlot.addView(doaCard(ctx, pick.judul, pick.arab, pick.arti) {
                    act.push(DoaFragment())
                })
            }
        })

        // ── Tanya Nura ───────────────────────────────────────────────────
        root.addView(ctx.sectionBox().apply { addView(nuraCard(ctx, repo, act)) })

        // ── Hadits hari ini ──────────────────────────────────────────────
        val hadits = ctx.card()
        hadits.addLayer(PatternView(ctx, alphaScale = 0.55f), 0)
        hadits.addView(ctx.eyebrow("Hadits Hari Ini"))
        hadits.addView(TextView(ctx).apply {
            text = "“Janganlah kalian saling menzhalimi.”"
            textSize = 19f; setLineSpacing(0f, 1.35f)
            typeface = Typeface.create("serif", Typeface.ITALIC)
            setTextColor(ctx.color(R.color.text))
        })
        hadits.addView(TextView(ctx).apply {
            text = "Hadits qudsi dari Abu Dzar Al-Ghifary (HR. Muslim) • Arbain 24"
            textSize = 12.5f; setTextColor(ctx.color(R.color.muted))
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply {
                topMargin = ctx.dp(8); bottomMargin = ctx.dp(12)
            }
        })
        hadits.addView(ctx.tonalButton("Buka Halaman Hadits") {
            act.push(HaditsFragment())
        }.apply { layoutParams = LinearLayout.LayoutParams(-1, ctx.dp(48)) })
        root.addView(ctx.sectionBox().apply { addView(hadits) })

        // ── Imsakiyah + Ramadhan (diisi setelah data) ────────────────────
        val detailBox = ctx.sectionBox(bottomDp = 44)
        root.addView(detailBox)

        var lat = repo.strGet("home_lat")?.toDoubleOrNull() ?: -6.85
        var lon = repo.strGet("home_lon")?.toDoubleOrNull() ?: 107.92
        var place = repo.strGet("home_place") ?: "Sumedang"
        if (!repo.boolGet("pakai_gps", true)) {
            // Pengaturan: lokasi tetap Sumedang, GPS tidak dipakai
        } else if (ContextCompat.checkSelfPermission(ctx, Manifest.permission.ACCESS_COARSE_LOCATION)
            == PackageManager.PERMISSION_GRANTED) {
            val lm = ctx.getSystemService(LocationManager::class.java)
            val loc = listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER)
                .firstNotNullOfOrNull { p ->
                    try { lm.getLastKnownLocation(p) } catch (_: Exception) { null }
                }
            if (loc != null) {
                lat = loc.latitude; lon = loc.longitude; place = "Lokasi kamu"
                repo.strSet("home_lat", lat.toString())
                repo.strSet("home_lon", lon.toString())
                repo.strSet("home_place", place)
            }
        } else requestPermissions(arrayOf(Manifest.permission.ACCESS_COARSE_LOCATION), 2)

        var sceneJob: Job? = null
        var shownDay: PrayerDay? = null
        var refreshAction: () -> Unit = {}

        fun renderDay(day: PrayerDay) {
            shownDay = day
            heroBox.clear()
            detailBox.clear()
            if (repo.boolGet("notif_adzan", true))
                AdhanScheduler.schedule(ctx, day.times)
            else AdhanScheduler.cancel(ctx)
            val now = Calendar.getInstance()
            val nowMin = now.get(Calendar.HOUR_OF_DAY) * 60 + now.get(Calendar.MINUTE)
            fun minutes(hm: String) = hm.split(":").let { it[0].toInt() * 60 + it[1].toInt() }
            val next = day.times.firstOrNull { minutes(it.second) > nowMin }
            val five = day.times.filter {
                it.first in listOf("Subuh", "Dzuhur", "Ashar", "Maghrib", "Isya")
            }

            // ── Hero gurun + arc perjalanan + glass timeline ─────────────
            val hero = ctx.card().apply {
                radius = ctx.dp(28).toFloat()
                layoutParams = LinearLayout.LayoutParams(-1, ctx.dp(268)).apply {
                    leftMargin = ctx.dp(12); rightMargin = ctx.dp(12)
                    bottomMargin = ctx.dp(2)
                }
                setCardBackgroundColor(ctx.color(R.color.emerald_deep))
                inner.background = null
                inner.setPadding(ctx.dp(16), ctx.dp(14), ctx.dp(16), ctx.dp(14))
            }
            val sceneA = BottomCropImageView(ctx).apply {
                layoutParams = FrameLayout.LayoutParams(-1, -1)
            }
            val sceneB = BottomCropImageView(ctx).apply {
                alpha = 0f
                layoutParams = FrameLayout.LayoutParams(-1, -1)
            }
            val tint = View(ctx).apply { layoutParams = FrameLayout.LayoutParams(-1, -1) }
            val veil = View(ctx).apply {
                background = GradientDrawable(
                    GradientDrawable.Orientation.TOP_BOTTOM,
                    intArrayOf(0xB3000000.toInt(), 0x73000000, 0xCC000000.toInt())
                )
                layoutParams = FrameLayout.LayoutParams(-1, -1)
            }
            hero.addLayer(sceneA, 0)
            hero.addLayer(sceneB, 1)
            hero.addLayer(tint, 2)
            hero.addLayer(PatternView(ctx), 3)
            hero.addLayer(veil, 5)
            val arc = PrayerArcView(ctx).apply {
                layoutParams = FrameLayout.LayoutParams(-1, -1)
            }
            hero.addLayer(arc, 4)
            sceneJob?.cancel()
            sceneJob = lifecycleScope.launch {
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
                    sceneB.animate().alpha(phase.fraction).setDuration(1800).start()
                    tint.setBackgroundColor(phase.tint)
                    arc.update(day, phase)
                    delay(20_000)
                }
            }

            // Baris atas: lokasi + fase bulan/Hijriah (glass pill)
            hero.addView(LinearLayout(ctx).apply {
                orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                addView(glassPill(ctx).apply {
                    addView(ImageView(ctx).apply {
                        setImageResource(R.drawable.ic_lucide_map_pin)
                        setColorFilter(ctx.color(R.color.accent))
                        layoutParams = LinearLayout.LayoutParams(ctx.dp(14), ctx.dp(14))
                            .apply { rightMargin = ctx.dp(5) }
                    })
                    addView(TextView(ctx).apply {
                        text = place; textSize = 12f; maxLines = 1
                        typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                        setTextColor(0xFFF7F3EA.toInt())
                    })
                })
                addView(View(ctx).apply {
                    layoutParams = LinearLayout.LayoutParams(0, 1, 1f)
                })
                addView(glassPill(ctx).apply {
                    val hijriDay = day.hijri.filter { it.isDigit() }
                        .take(2).toIntOrNull() ?: 15
                    addView(MoonPhaseView(ctx, hijriDay).apply {
                        layoutParams = LinearLayout.LayoutParams(ctx.dp(18), ctx.dp(18))
                            .apply { rightMargin = ctx.dp(6) }
                    })
                    addView(TextView(ctx).apply {
                        text = day.hijri; textSize = 12f; maxLines = 1
                        typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                        setTextColor(0xFFF7F3EA.toInt())
                    })
                })
            })

            // Tengah: label + jam besar + countdown pill
            hero.addView(TextView(ctx).apply {
                text = if (next != null) "SHOLAT BERIKUTNYA • ${next.first.uppercase()}"
                else "JADWAL HARI INI SELESAI"
                textSize = 11f; letterSpacing = 0.18f; gravity = Gravity.CENTER
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                setTextColor(0xFFFFD98A.toInt()); setShadowLayer(6f, 0f, 2f, 0xCC000000.toInt())
                layoutParams = LinearLayout.LayoutParams(-1, -2)
                    .apply { topMargin = ctx.dp(10) }
            })
            hero.addView(TextView(ctx).apply {
                text = next?.second ?: "—"; textSize = 52f; maxLines = 1
                letterSpacing = -0.02f; gravity = Gravity.CENTER
                fontFeatureSettings = "tnum"; includeFontPadding = false
                typeface = Typeface.create("sans-serif-light", Typeface.NORMAL)
                setTextColor(0xFFFFFFFF.toInt()); setShadowLayer(10f, 0f, 3f, 0xE6000000.toInt())
                layoutParams = LinearLayout.LayoutParams(-1, -2)
                    .apply { topMargin = ctx.dp(2) }
            })
            val countdown = TextView(ctx).apply {
                textSize = 12.5f; gravity = Gravity.CENTER
                setTextColor(0xFFF7F3EA.toInt())
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                fontFeatureSettings = "tnum"
                background = glassBg(ctx, 999, 0xB3000000.toInt()); setShadowLayer(5f, 0f, 2f, 0xCC000000.toInt())
                maxLines = 1
                setPadding(ctx.dp(14), ctx.dp(6), ctx.dp(14), ctx.dp(6))
                layoutParams = LinearLayout.LayoutParams(-2, -2).apply {
                    gravity = Gravity.CENTER_HORIZONTAL
                    topMargin = ctx.dp(6)
                }
            }
            hero.addView(countdown)
            if (next != null) lifecycleScope.launch {
                while (isAdded) {
                    val target = Calendar.getInstance().apply {
                        set(Calendar.HOUR_OF_DAY, next.second.split(":")[0].toInt())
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

            // Bawah: glass timeline 5 waktu
            hero.addView(LinearLayout(ctx).apply {
                orientation = LinearLayout.HORIZONTAL
                background = glassBg(ctx, 18, 0xD90A0F0D.toInt())
                setPadding(ctx.dp(6), ctx.dp(9), ctx.dp(6), ctx.dp(9))
                layoutParams = LinearLayout.LayoutParams(-1, -2)
                    .apply { topMargin = ctx.dp(11) }
                five.forEach { (name, hm) ->
                    val active = next?.first == name
                    val lewat = minutes(hm) <= nowMin
                    addView(LinearLayout(ctx).apply {
                        orientation = LinearLayout.VERTICAL
                        gravity = Gravity.CENTER_HORIZONTAL
                        layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
                        addView(View(ctx).apply {
                            background = GradientDrawable().apply {
                                shape = GradientDrawable.OVAL
                                setColor(
                                    when {
                                        active -> ctx.color(R.color.accent)
                                        lewat -> 0xFF8FA89A.toInt()
                                        else -> 0x66F7F3EA
                                    }
                                )
                            }
                            val s = if (active) 8 else 6
                            layoutParams = LinearLayout.LayoutParams(ctx.dp(s), ctx.dp(s))
                            if (active) {
                                scaleX = 0.4f; scaleY = 0.4f
                                animate().scaleX(1f).scaleY(1f).setDuration(450)
                                    .setInterpolator(
                                        android.view.animation.OvershootInterpolator(2f)
                                    ).start()
                            }
                        })
                        addView(TextView(ctx).apply {
                            text = name; textSize = 11f; gravity = Gravity.CENTER; maxLines = 1
                            includeFontPadding = false
                            letterSpacing = 0.03f
                            typeface = Typeface.create(
                                if (active) "sans-serif-medium" else "sans-serif",
                                Typeface.NORMAL
                            )
                            setTextColor(
                                if (active) ctx.color(R.color.accent)
                                else 0xCCF7F3EA.toInt()
                            )
                            layoutParams = LinearLayout.LayoutParams(-1, -2)
                                .apply { topMargin = ctx.dp(5) }
                        })
                        addView(TextView(ctx).apply {
                            text = hm; textSize = if (active) 14.5f else 13.5f
                            gravity = Gravity.CENTER; maxLines = 1; includeFontPadding = false
                            fontFeatureSettings = "tnum"
                            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                            setTextColor(
                                if (active) 0xFFFFFFFF.toInt() else 0xE6F7F3EA.toInt()
                            )
                            layoutParams = LinearLayout.LayoutParams(-1, -2)
                                .apply { topMargin = ctx.dp(1) }
                        })
                    })
                }
            })
            heroBox.addView(hero)

            // ── Imsakiyah lengkap ────────────────────────────────────────
            detailBox.addView(ctx.sectionHeader("Imsakiyah Hari Ini", day.gregorian))
            val card = ctx.card()
            day.times.forEachIndexed { i, (name, hm) ->
                if (i > 0) card.addView(ctx.hairline())
                card.addView(ctx.row(name, hm, bold = next?.first == name))
            }
            detailBox.addView(card)

            // ── Buka puasa + alarm sahur (Ramadhan) ──────────────────────
            val maghrib = day.times.firstOrNull { it.first == "Maghrib" }?.second
            val imsak = day.times.firstOrNull { it.first == "Imsak" }?.second
            if (repo.ramadhanVisible() && (maghrib != null || imsak != null)) {
                detailBox.addView(ctx.sectionHeader("Ramadhan"))
                fun menitDari(hm: String): Int {
                    val p = hm.split(":")
                    return p[0].toInt() * 60 + p[1].toInt()
                }
                fun fmtMenit(m: Int) = "%02d:%02d".format((m / 60) % 24, m % 60)
                if (maghrib != null) {
                    val buka = ctx.heroCard()
                    buka.addView(ctx.eyebrow("Buka Puasa • Maghrib $maghrib").apply {
                        gravity = Gravity.CENTER
                    })
                    val countdownBig = TextView(ctx).apply {
                        text = "00:00:00"; textSize = 52f
                        gravity = Gravity.CENTER
                        fontFeatureSettings = "tnum"; includeFontPadding = false
                        letterSpacing = -0.02f
                        typeface = Typeface.create("sans-serif-light", Typeface.NORMAL)
                        setTextColor(ctx.color(R.color.text))
                        layoutParams = LinearLayout.LayoutParams(-1, -2)
                            .apply { topMargin = ctx.dp(12) }
                    }
                    buka.addView(countdownBig)
                    buka.addView(TextView(ctx).apply {
                        text = "jam : menit : detik lagi"
                        textSize = 12f; gravity = Gravity.CENTER
                        setTextColor(ctx.color(R.color.muted))
                        layoutParams = LinearLayout.LayoutParams(-1, -2)
                            .apply { topMargin = ctx.dp(6) }
                    })
                    val statusBuka = TextView(ctx).apply {
                        textSize = 13.5f; gravity = Gravity.CENTER
                        setTextColor(ctx.color(R.color.muted))
                        layoutParams = LinearLayout.LayoutParams(-1, -2)
                            .apply { topMargin = ctx.dp(12) }
                    }
                    buka.addView(statusBuka)
                    val progresPuasa = NoorProgress(ctx, max = 1000).apply {
                        layoutParams = LinearLayout.LayoutParams(-1, ctx.dp(8))
                            .apply { topMargin = ctx.dp(10) }
                    }
                    buka.addView(progresPuasa)
                    if (imsak != null) buka.addView(LinearLayout(ctx).apply {
                        orientation = LinearLayout.HORIZONTAL
                        layoutParams = LinearLayout.LayoutParams(-1, -2)
                            .apply { topMargin = ctx.dp(8) }
                        addView(TextView(ctx).apply {
                            text = "Imsak $imsak"; textSize = 12f
                            fontFeatureSettings = "tnum"
                            setTextColor(ctx.color(R.color.muted))
                            layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
                        })
                        addView(TextView(ctx).apply {
                            text = "Maghrib $maghrib"; textSize = 12f
                            fontFeatureSettings = "tnum"; gravity = Gravity.END
                            setTextColor(ctx.color(R.color.muted))
                            layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
                        })
                    })
                    detailBox.addView(buka)
                    lifecycleScope.launch {
                        while (isAdded) {
                            val nowC = Calendar.getInstance()
                            val target = Calendar.getInstance().apply {
                                set(Calendar.HOUR_OF_DAY, maghrib.split(":")[0].toInt())
                                set(Calendar.MINUTE, maghrib.split(":")[1].toInt())
                                set(Calendar.SECOND, 0)
                            }.timeInMillis
                            val diff = (target - System.currentTimeMillis()) / 1000
                            if (diff <= 0) {
                                countdownBig.text = "00:00:00"
                                statusBuka.text = "Sudah waktu berbuka, selamat berbuka"
                                progresPuasa.progress = 1000
                                break
                            }
                            countdownBig.text = "%02d:%02d:%02d".format(
                                diff / 3600, diff % 3600 / 60, diff % 60
                            )
                            statusBuka.text = "Menuju adzan Maghrib, tetap semangat"
                            if (imsak != null) {
                                val mulai = menitDari(imsak) * 60
                                val selesai = menitDari(maghrib) * 60
                                val kini = nowC.get(Calendar.HOUR_OF_DAY) * 3600 +
                                    nowC.get(Calendar.MINUTE) * 60 +
                                    nowC.get(Calendar.SECOND)
                                progresPuasa.progress =
                                    ((kini - mulai) * 1000 / maxOf(1, selesai - mulai))
                                        .coerceIn(0, 1000)
                            }
                            delay(1000)
                        }
                    }
                }
                if (imsak != null) {
                    val sahurCard = ctx.card()
                    val alarmMenit = menitDari(imsak) - 30
                    sahurCard.addView(LinearLayout(ctx).apply {
                        orientation = LinearLayout.HORIZONTAL
                        gravity = Gravity.CENTER_VERTICAL
                        addView(ImageView(ctx).apply {
                            setImageResource(R.drawable.ic3d3_pagi_petang)
                            scaleType = ImageView.ScaleType.FIT_CENTER
                            layoutParams = LinearLayout.LayoutParams(ctx.dp(46), ctx.dp(46))
                                .apply { rightMargin = ctx.dp(14) }
                        })
                        addView(LinearLayout(ctx).apply {
                            orientation = LinearLayout.VERTICAL
                            layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
                                .apply { rightMargin = ctx.dp(10) }
                            addView(TextView(ctx).apply {
                                text = "Alarm Sahur"; textSize = 16f
                                typeface = Typeface.create(
                                    "sans-serif-medium", Typeface.NORMAL
                                )
                                setTextColor(ctx.color(R.color.text))
                            })
                            addView(TextView(ctx).apply {
                                text = "Berbunyi ${fmtMenit(alarmMenit)} • " +
                                    "30 menit sebelum imsak $imsak"
                                textSize = 13f; setLineSpacing(0f, 1.35f)
                                setTextColor(ctx.color(R.color.muted))
                                layoutParams = LinearLayout.LayoutParams(-1, -2)
                                    .apply { topMargin = ctx.dp(3) }
                            })
                        })
                        addView(NoorSwitch(ctx, repo.trackerGet("alarm_sahur")) { v ->
                            repo.trackerSet("alarm_sahur", v)
                            SahurAlarm.schedule(ctx, imsak, v)
                        })
                    })
                    if (repo.trackerGet("alarm_sahur"))
                        SahurAlarm.schedule(ctx, imsak, true)
                    detailBox.addView(sahurCard)
                }
            }
            detailBox.addView(ctx.tonalButton("Muat ulang jadwal") { refreshAction() })
            detailBox.addView(ctx.sub("Kemenag RI • 5 waktu"))
        }

        fun showError(e: Exception) {
            heroBox.clear(); detailBox.clear()
            val err = ctx.card()
            err.addView(ctx.title("Jadwal belum termuat", 20f))
            err.addView(ctx.sub("Periksa koneksi lalu coba lagi."))
            err.addView(ctx.primaryButton("Coba lagi") { refreshAction() })
            heroBox.addView(ctx.sectionBox(topDp = 4).apply { addView(err) })
        }

        fun refreshInBackground(force: Boolean = false) {
            lifecycleScope.launch {
                runCatching {
                    withContext(Dispatchers.IO) {
                        Repository(ctx).prayerDay(lat, lon, forceRefresh = force)
                    }
                }.onSuccess { fresh ->
                    if (!isAdded) return@onSuccess
                    if (fresh != shownDay) {
                        heroBox.alpha = 0.94f; detailBox.alpha = 0.94f
                        renderDay(fresh)
                        heroBox.animate().alpha(1f).setDuration(450).start()
                        detailBox.animate().alpha(1f).setDuration(450).start()
                    }
                }.onFailure { e ->
                    if (shownDay == null && isAdded)
                        showError(e as? Exception ?: Exception(e))
                }
            }
        }
        refreshAction = { refreshInBackground(force = true) }

        // Cache-first: tampil instan, refresh background tanpa loading.
        val cached = repo.cachedPrayerDay(lat, lon)
        if (cached != null) {
            renderDay(cached)
            if (repo.prayerCacheAgeMs(lat, lon) > 6 * 60 * 60 * 1000L)
                refreshInBackground(force = true)
        } else {
            detailBox.addView(ctx.skeleton(30).apply {
                layoutParams = LinearLayout.LayoutParams(ctx.dp(220), ctx.dp(30))
                    .apply { topMargin = ctx.dp(20); bottomMargin = ctx.dp(10) }
            })
            detailBox.addView(ctx.skeleton(308))
            refreshInBackground(force = true)
        }
        return view
    }
}

// ── Komponen kecil beranda ────────────────────────────────────────────────

private fun circleButton(
    ctx: Context, icon: Int, desc: String, tint: Boolean = false,
    onClick: () -> Unit
): FrameLayout = FrameLayout(ctx).apply {
    setBackgroundResource(R.drawable.bg_circle)
    isClickable = true; isFocusable = true; pressScale()
    contentDescription = desc
    setOnClickListener { onClick() }
    layoutParams = LinearLayout.LayoutParams(ctx.dp(44), ctx.dp(44))
    addView(ImageView(ctx).apply {
        setImageResource(icon)
        scaleType = ImageView.ScaleType.FIT_CENTER
        if (tint) setColorFilter(ctx.color(R.color.text))
        val s = if (tint) 20 else 30
        layoutParams = FrameLayout.LayoutParams(ctx.dp(s), ctx.dp(s), Gravity.CENTER)
    })
}

private fun glassBg(ctx: Context, radiusDp: Int, color: Int = 0xA6000000.toInt()): GradientDrawable =
    GradientDrawable().apply {
        shape = GradientDrawable.RECTANGLE
        cornerRadius = ctx.dp(radiusDp).toFloat()
        setColor(color)
        setStroke(maxOf(1, ctx.dp(1) / 2), 0x66F7F3EA)
    }

private fun glassPill(ctx: Context): LinearLayout = LinearLayout(ctx).apply {
    orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
    background = glassBg(ctx, 999)
    setPadding(ctx.dp(11), ctx.dp(6), ctx.dp(11), ctx.dp(6))
    layoutParams = LinearLayout.LayoutParams(-2, -2)
}

private fun heroSkeleton(ctx: Context): View {
    val card = ctx.card().apply {
        radius = ctx.dp(28).toFloat()
        layoutParams = LinearLayout.LayoutParams(-1, ctx.dp(268)).apply {
            leftMargin = ctx.dp(12); rightMargin = ctx.dp(12); bottomMargin = ctx.dp(2)
        }
        setCardBackgroundColor(ctx.color(R.color.emerald_deep))
        inner.background = null
        inner.setPadding(ctx.dp(16), ctx.dp(14), ctx.dp(16), ctx.dp(14))
    }
    card.addLayer(PatternView(ctx), 0)
    card.addView(LinearLayout(ctx).apply {
        orientation = LinearLayout.HORIZONTAL
        addView(ctx.skeleton(26).apply {
            layoutParams = LinearLayout.LayoutParams(ctx.dp(120), ctx.dp(26))
        })
        addView(View(ctx).apply { layoutParams = LinearLayout.LayoutParams(0, 1, 1f) })
        addView(ctx.skeleton(26).apply {
            layoutParams = LinearLayout.LayoutParams(ctx.dp(130), ctx.dp(26))
        })
    })
    card.addView(ctx.skeleton(14).apply {
        layoutParams = LinearLayout.LayoutParams(ctx.dp(170), ctx.dp(14)).apply {
            gravity = Gravity.CENTER_HORIZONTAL; topMargin = ctx.dp(22)
        }
    })
    card.addView(ctx.skeleton(56).apply {
        layoutParams = LinearLayout.LayoutParams(ctx.dp(150), ctx.dp(56)).apply {
            gravity = Gravity.CENTER_HORIZONTAL; topMargin = ctx.dp(8)
        }
    })
    card.addView(ctx.skeleton(28).apply {
        layoutParams = LinearLayout.LayoutParams(ctx.dp(200), ctx.dp(28)).apply {
            gravity = Gravity.CENTER_HORIZONTAL; topMargin = ctx.dp(10)
        }
    })
    card.addView(ctx.skeleton(58).apply {
        layoutParams = LinearLayout.LayoutParams(-1, ctx.dp(58))
            .apply { topMargin = ctx.dp(16) }
    })
    return card
}

/** Tiga mini-card tracker: sholat, tilawah, dzikir — data nyata. */
private fun trackerStrip(ctx: Context, repo: Repository, act: MainActivity): LinearLayout {
    val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
    val waktu = listOf("Subuh", "Dzuhur", "Ashar", "Maghrib", "Isya")
    val sholatDone = waktu.count { repo.trackerGet("sholat_${today}_$it") }
    val ayat = repo.intGet("ayat_hari_ini")
    val dzikir = repo.intGet("dzikir_count")
    val dzikirTarget = if (repo.intGet("dzikir_target", 33) == 100) 100 else 33

    fun mini(
        icon: Int, label: String, value: String, sub: String,
        progress: Float, onClick: () -> Unit
    ): LinearLayout = LinearLayout(ctx).apply {
        orientation = LinearLayout.VERTICAL
        background = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = ctx.dp(20).toFloat()
            setColor(ctx.color(R.color.surface))
            setStroke(maxOf(1, ctx.dp(1) / 2), ctx.color(R.color.hairline))
        }
        setPadding(ctx.dp(11), ctx.dp(11), ctx.dp(11), ctx.dp(11))
        isClickable = true; isFocusable = true; pressScale()
        contentDescription = label
        setOnClickListener { onClick() }
        layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
        addView(LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            addView(ImageView(ctx).apply {
                setImageResource(icon)
                scaleType = ImageView.ScaleType.FIT_CENTER
                layoutParams = LinearLayout.LayoutParams(ctx.dp(22), ctx.dp(22))
                    .apply { rightMargin = ctx.dp(5) }
            })
            addView(TextView(ctx).apply {
                text = label; textSize = 10f; letterSpacing = 0.04f; maxLines = 1
                ellipsize = android.text.TextUtils.TruncateAt.END
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                setTextColor(ctx.color(R.color.muted))
            })
        })
        addView(TextView(ctx).apply {
            text = value; textSize = 20f; fontFeatureSettings = "tnum"
            includeFontPadding = false
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            setTextColor(ctx.color(R.color.text))
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = ctx.dp(9) }
        })
        addView(TextView(ctx).apply {
            text = sub; textSize = 11f
            setTextColor(ctx.color(R.color.muted))
            maxLines = 1
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = ctx.dp(2) }
        })
        addView(FrameLayout(ctx).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = ctx.dp(999).toFloat()
                setColor(ctx.color(R.color.surface2))
            }
            layoutParams = LinearLayout.LayoutParams(-1, ctx.dp(5))
                .apply { topMargin = ctx.dp(10) }
            addView(View(ctx).apply {
                background = GradientDrawable().apply {
                    shape = GradientDrawable.RECTANGLE
                    cornerRadius = ctx.dp(999).toFloat()
                    setColor(ctx.color(R.color.accent))
                }
                layoutParams = FrameLayout.LayoutParams(0, -1)
                post {
                    val w = (parent as View).width
                    layoutParams = FrameLayout.LayoutParams(
                        (w * progress.coerceIn(0f, 1f)).toInt().coerceAtLeast(
                            if (progress > 0f) ctx.dp(8) else 0
                        ), -1
                    )
                }
            })
        })
        riseIn()
    }

    return LinearLayout(ctx).apply {
        orientation = LinearLayout.HORIZONTAL
        addView(mini(
            R.drawable.ic3d2_sholat, "SHOLAT", "$sholatDone/5",
            if (sholatDone == 5) "Lengkap hari ini" else "Sudah tercatat",
            sholatDone / 5f
        ) { act.push(TrackerFragment.newInstance("sholat")) }.apply {
            (layoutParams as LinearLayout.LayoutParams).rightMargin = ctx.dp(8)
        })
        addView(mini(
            R.drawable.ic3d3_khatam, "TILAWAH", "$ayat",
            "Ayat • target 10",
            ayat / 10f
        ) { act.push(QuranFragment()) }.apply {
            (layoutParams as LinearLayout.LayoutParams).rightMargin = ctx.dp(8)
        })
        addView(mini(
            R.drawable.ic3d2_dzikir, "DZIKIR", "$dzikir",
            "Dari target $dzikirTarget",
            dzikir.toFloat() / dzikirTarget
        ) { act.push(DzikirFragment()) })
    }
}

/** Grid akses cepat: tile netral lembut, ikon 3D tanpa container keras. */
private fun quickGrid(ctx: Context, features: List<Feature>): LinearLayout =
    LinearLayout(ctx).apply {
        orientation = LinearLayout.VERTICAL
        features.chunked(4).forEach { chunk ->
            addView(LinearLayout(ctx).apply {
                orientation = LinearLayout.HORIZONTAL
                layoutParams = LinearLayout.LayoutParams(-1, -2)
                    .apply { bottomMargin = ctx.dp(8) }
                chunk.forEachIndexed { i, f ->
                    addView(LinearLayout(ctx).apply {
                        orientation = LinearLayout.VERTICAL
                        gravity = Gravity.CENTER_HORIZONTAL
                        background = GradientDrawable().apply {
                            shape = GradientDrawable.RECTANGLE
                            cornerRadius = ctx.dp(20).toFloat()
                            setColor(ctx.color(R.color.surface))
                            setStroke(
                                maxOf(1, ctx.dp(1) / 2), ctx.color(R.color.hairline)
                            )
                        }
                        setPadding(ctx.dp(4), ctx.dp(11), ctx.dp(4), ctx.dp(10))
                        isClickable = true; isFocusable = true; pressScale()
                        contentDescription = f.label
                        setOnClickListener { f.onClick() }
                        layoutParams = LinearLayout.LayoutParams(0, -2, 1f).apply {
                            if (i < chunk.lastIndex) rightMargin = ctx.dp(8)
                        }
                        addView(ImageView(ctx).apply {
                            setImageResource(f.icon)
                            scaleType = ImageView.ScaleType.FIT_CENTER
                            layoutParams = LinearLayout.LayoutParams(ctx.dp(46), ctx.dp(46))
                        })
                        addView(TextView(ctx).apply {
                            text = f.label; textSize = 11.5f; gravity = Gravity.CENTER
                            maxLines = 1
                            typeface = Typeface.create(
                                "sans-serif-medium", Typeface.NORMAL
                            )
                            setTextColor(ctx.color(R.color.text))
                            layoutParams = LinearLayout.LayoutParams(-1, -2)
                                .apply { topMargin = ctx.dp(6) }
                        })
                    })
                }
                repeat(4 - chunk.size) {
                    addView(View(ctx).apply {
                        layoutParams = LinearLayout.LayoutParams(0, 1, 1f)
                    })
                }
            })
        }
        riseIn()
    }

private fun lanjutBacaCard(ctx: Context, repo: Repository, act: MainActivity): View {
    val parts = repo.strGet("last_read")?.split(":")
    val sn = parts?.getOrNull(0)?.toIntOrNull()
    val sa = parts?.getOrNull(1)?.toIntOrNull()
    val nama = parts?.getOrNull(2)
    val card = ctx.card()
    card.addLayer(PatternView(ctx, alphaScale = 0.55f), 0)
    card.orientation = LinearLayout.HORIZONTAL
    card.gravity = Gravity.CENTER_VERTICAL
    card.isClickable = true; card.pressScale()
    card.setOnClickListener {
        if (sn != null && sa != null) act.push(SurahFragment.newInstance(sn, sa))
        else act.push(QuranFragment())
    }
    card.addView(ImageView(ctx).apply {
        setImageResource(R.drawable.ic3d3_khatam)
        scaleType = ImageView.ScaleType.FIT_CENTER
        layoutParams = LinearLayout.LayoutParams(ctx.dp(54), ctx.dp(54))
            .apply { rightMargin = ctx.dp(13) }
    })
    card.addView(LinearLayout(ctx).apply {
        orientation = LinearLayout.VERTICAL
        layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
        addView(ctx.eyebrow("Lanjut Baca"))
        addView(TextView(ctx).apply {
            text = if (sn != null && sa != null)
                "${nama ?: "Surah $sn"} • ayat $sa"
            else "Mulai satu ayat saja"
            textSize = 17f
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            setTextColor(ctx.color(R.color.text))
        })
        addView(TextView(ctx).apply {
            text = if (sn != null) "Ketuk untuk melanjutkan tilawah"
            else "Buka Al-Qur'an dan mulai membaca"
            textSize = 12.5f; setTextColor(ctx.color(R.color.muted))
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = ctx.dp(2) }
        })
    })
    card.addView(FrameLayout(ctx).apply {
        background = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(ctx.color(R.color.accent))
        }
        layoutParams = LinearLayout.LayoutParams(ctx.dp(42), ctx.dp(42))
        addView(ImageView(ctx).apply {
            setImageResource(R.drawable.ic_lucide_play)
            setColorFilter(ctx.color(R.color.on_accent))
            layoutParams = FrameLayout.LayoutParams(ctx.dp(18), ctx.dp(18), Gravity.CENTER)
        })
    })
    return card
}

private data class AyatPilihan(
    val arab: String, val arti: String, val ref: String, val surah: Int, val ayat: Int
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

private fun ayatHariIniCard(ctx: Context, act: MainActivity): View {
    val dayOfYear = Calendar.getInstance().get(Calendar.DAY_OF_YEAR)
    val pick = AYAT_HARI_INI[dayOfYear % AYAT_HARI_INI.size]
    val card = ctx.card()
    card.addLayer(PatternView(ctx, alphaScale = 0.7f), 0)
    card.isClickable = true; card.pressScale()
    card.setOnClickListener { act.push(SurahFragment.newInstance(pick.surah, pick.ayat)) }
    card.addView(LinearLayout(ctx).apply {
        orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
        addView(ctx.eyebrow("Ayat Hari Ini").apply {
            layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
        })
        addView(TextView(ctx).apply {
            text = pick.ref; textSize = 12f
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            setTextColor(ctx.color(R.color.accent))
        })
    })
    card.addView(ctx.arabText(pick.arab, 27f).apply { gravity = Gravity.CENTER })
    card.addView(TextView(ctx).apply {
        text = pick.arti; textSize = 14f; gravity = Gravity.CENTER
        setLineSpacing(0f, 1.4f)
        setTextColor(ctx.color(R.color.muted))
        layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = ctx.dp(4) }
    })
    return card
}

private fun doaCard(
    ctx: Context, judul: String, arab: String, arti: String, onClick: () -> Unit
): View {
    val card = ctx.card()
    card.isClickable = true; card.pressScale()
    card.setOnClickListener { onClick() }
    card.addView(LinearLayout(ctx).apply {
        orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
        addView(ImageView(ctx).apply {
            setImageResource(R.drawable.ic3d2_doa)
            scaleType = ImageView.ScaleType.FIT_CENTER
            layoutParams = LinearLayout.LayoutParams(ctx.dp(34), ctx.dp(34))
                .apply { rightMargin = ctx.dp(10) }
        })
        addView(LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
            addView(ctx.eyebrow("Doa Hari Ini").apply {
                layoutParams = LinearLayout.LayoutParams(-1, -2)
            })
            addView(TextView(ctx).apply {
                text = judul; textSize = 15.5f; maxLines = 1
                ellipsize = android.text.TextUtils.TruncateAt.END
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                setTextColor(ctx.color(R.color.text))
            })
        })
        addView(ImageView(ctx).apply {
            setImageResource(R.drawable.ic_lucide_chevron_right)
            setColorFilter(ctx.color(R.color.muted))
            layoutParams = LinearLayout.LayoutParams(ctx.dp(20), ctx.dp(20))
        })
    })
    card.addView(ctx.arabText(arab, 24f).apply {
        maxLines = 2
        ellipsize = android.text.TextUtils.TruncateAt.END
    })
    card.addView(TextView(ctx).apply {
        text = arti; textSize = 13.5f; maxLines = 2
        ellipsize = android.text.TextUtils.TruncateAt.END
        setLineSpacing(0f, 1.38f)
        setTextColor(ctx.color(R.color.muted))
    })
    return card
}

private fun nuraCard(ctx: Context, repo: Repository, act: MainActivity): View {
    val card = ctx.card()
    card.addLayer(PatternView(ctx, alphaScale = 0.55f), 0)
    card.isClickable = true; card.pressScale()
    card.setOnClickListener { act.push(AiChatFragment()) }
    card.addView(LinearLayout(ctx).apply {
        orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
        addView(ImageView(ctx).apply {
            setImageResource(R.drawable.ic3d3_ai)
            scaleType = ImageView.ScaleType.FIT_CENTER
            layoutParams = LinearLayout.LayoutParams(ctx.dp(54), ctx.dp(54))
                .apply { rightMargin = ctx.dp(13) }
        })
        addView(LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
            addView(ctx.eyebrow("Asisten AI NurQalam"))
            addView(TextView(ctx).apply {
                text = "Tanya Nura"; textSize = 18f
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                setTextColor(ctx.color(R.color.text))
            })
            addView(TextView(ctx).apply {
                text = if (my.id.nurqalam.app.data.AiModule.installed(ctx))
                    "Jawaban berdalil dari konten NurQalam"
                else "Unduh sekali, lalu tanya berdalil"
                textSize = 12.5f; setTextColor(ctx.color(R.color.muted))
                layoutParams = LinearLayout.LayoutParams(-1, -2)
                    .apply { topMargin = ctx.dp(2) }
            })
        })
        addView(ImageView(ctx).apply {
            setImageResource(R.drawable.ic_lucide_chevron_right)
            setColorFilter(ctx.color(R.color.accent))
            layoutParams = LinearLayout.LayoutParams(ctx.dp(22), ctx.dp(22))
        })
    })
    card.addView(LinearLayout(ctx).apply {
        orientation = LinearLayout.HORIZONTAL
        layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = ctx.dp(13) }
        listOf("Dalil sabar", "Doa pagi", "Arti ayat").forEachIndexed { i, s ->
            addView(TextView(ctx).apply {
                text = s; textSize = 12.5f
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                setTextColor(ctx.color(R.color.text))
                background = GradientDrawable().apply {
                    shape = GradientDrawable.RECTANGLE
                    cornerRadius = ctx.dp(999).toFloat()
                    setColor(ctx.color(R.color.surface2))
                    setStroke(maxOf(1, ctx.dp(1) / 2), ctx.color(R.color.hairline))
                }
                setPadding(ctx.dp(13), ctx.dp(7), ctx.dp(13), ctx.dp(7))
                layoutParams = LinearLayout.LayoutParams(-2, -2).apply {
                    if (i < 2) rightMargin = ctx.dp(8)
                }
            })
        }
    })
    return card
}

// ── Visual hero ───────────────────────────────────────────────────────────

/** Gambar gurun dipotong dari bawah: dunes selalu terlihat, bukan langit kosong. */
@android.annotation.SuppressLint("AppCompatCustomView")
private class BottomCropImageView(ctx: Context) : ImageView(ctx) {
    init { scaleType = ScaleType.MATRIX }
    override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) {
        super.onLayout(changed, l, t, r, b)
        val d = drawable ?: return
        if (width == 0 || d.intrinsicWidth <= 0) return
        val scale = maxOf(
            width.toFloat() / d.intrinsicWidth,
            height.toFloat() / d.intrinsicHeight
        )
        val dx = (width - d.intrinsicWidth * scale) / 2f
        // Jangkar bawah 82%: horizon + dunes masuk frame, langit secukupnya.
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

/** Pattern geometri Islami halus: kisi belah ketupat + bintang delapan. */
private class PatternView(ctx: Context, private val alphaScale: Float = 1f) : View(ctx) {
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = ctx.dp(1).toFloat() * 0.8f
        color = ctx.color(R.color.accent)
    }
    private val dot = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = ctx.color(R.color.accent)
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val step = context.dp(54).toFloat()
        val r = step * 0.30f
        stroke.alpha = (26 * alphaScale).toInt()
        dot.alpha = (34 * alphaScale).toInt()
        var row = 0
        var y = -step / 2
        while (y < height + step) {
            var x = if (row % 2 == 0) -step / 2 else 0f
            while (x < width + step) {
                // Bintang delapan tipis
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

/** Fase bulan dari tanggal Hijriah: sabit membesar lalu mengecil. */
private class MoonPhaseView(ctx: Context, private val hijriDay: Int) : View(ctx) {
    private val light = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL; color = 0xFFF2DFA7.toInt()
    }
    private val dark = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL; color = 0x59000000
    }
    private val ring = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = ctx.dp(1).toFloat() * 0.8f
        color = 0x66F7F3EA
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val cx = width / 2f; val cy = height / 2f
        val r = minOf(cx, cy) - ring.strokeWidth
        canvas.drawCircle(cx, cy, r, dark)
        // Fraksi terang: hari 1 sabit tipis, 15 purnama, 29 sabit akhir.
        val frac = (1 - cos(2 * Math.PI * (hijriDay.coerceIn(1, 30) - 1) / 29.5)) / 2
        canvas.save()
        val clip = Path().apply { addCircle(cx, cy, r, Path.Direction.CW) }
        canvas.clipPath(clip)
        val terminator = (1 - 2 * frac).toFloat() * r
        val rect = RectF(cx - r, cy - r, cx + r, cy + r)
        if (hijriDay <= 15) {
            canvas.drawArc(rect, -90f, 180f, true, light)
            val oval = RectF(cx - kotlin.math.abs(terminator), cy - r,
                cx + kotlin.math.abs(terminator), cy + r)
            canvas.drawOval(oval, if (frac < 0.5) dark else light)
        } else {
            canvas.drawArc(rect, 90f, 180f, true, light)
            val oval = RectF(cx - kotlin.math.abs(terminator), cy - r,
                cx + kotlin.math.abs(terminator), cy + r)
            canvas.drawOval(oval, if (frac < 0.5) dark else light)
        }
        canvas.restore()
        canvas.drawCircle(cx, cy, r, ring)
    }
}

private data class HeroPhase(
    val fromRes: Int, val toRes: Int, val fraction: Float,
    val tint: Int, val sunProgress: Float, val nightAlpha: Float
)

/**
 * Fase hero mengikuti jadwal sholat: subuh, pagi, siang, ashar,
 * maghrib, isya. Crossfade + tint smoothstep, tidak lompat mendadak.
 */
private fun heroPhase(day: PrayerDay): HeroPhase {
    fun min(name: String, fallback: Int): Int =
        day.times.firstOrNull { it.first == name }?.second
            ?.split(":")?.let { it[0].toInt() * 60 + it[1].toInt() } ?: fallback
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
        return (ch(24) shl 24) or (ch(16) shl 16) or (ch(8) shl 8) or ch(0)
    }
    val sunProgress = ((nowMin - syuruq) / maxOf(1, maghrib - syuruq)).coerceIn(0f, 1f)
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
 * Arc perjalanan matahari/bulan melintasi hero: garis putus-putus halus,
 * titik lima waktu sholat di sepanjang arc, penanda posisi sekarang
 * (matahari emas siang hari, sabit malam hari), bintang saat malam.
 */
private class PrayerArcView(ctx: Context) : View(ctx) {
    private val arcPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = ctx.dp(1).toFloat() * 1.1f
        color = 0x40F7F3EA
        pathEffect = android.graphics.DashPathEffect(
            floatArrayOf(ctx.dp(4).toFloat(), ctx.dp(5).toFloat()), 0f
        )
    }
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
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
                ?.split(":")?.let { it[0].toInt() * 60 + it[1].toInt() } ?: fallback
        val subuh = min("Subuh", 270)
        val isya = min("Isya", 1170)
        val now = Calendar.getInstance()
        val nowMin = now.get(Calendar.HOUR_OF_DAY) * 60f + now.get(Calendar.MINUTE)

        // Bintang halus saat malam
        if (phase.nightAlpha > 0.05f) {
            fill.color = 0xFFF7F3EA.toInt()
            for (i in 0 until 42) {
                val x = ((i * 173) % 1000) / 1000f * w
                val y = ((i * 97) % 380) / 1000f * h
                fill.alpha = (150 * phase.nightAlpha).toInt()
                canvas.drawCircle(x, y, if (i % 6 == 0) 2f else 1.1f, fill)
            }
        }

        // Arc: elips lebar di sepertiga atas hero
        val cx = w / 2f
        val cy = h * 0.99f
        val rx = w * 0.43f
        val ry = h * 0.33f
        val rect = RectF(cx - rx, cy - ry, cx + rx, cy + ry)
        canvas.drawArc(rect, 180f, 180f, false, arcPaint)

        fun pointAt(frac: Float): Pair<Float, Float> {
            val a = Math.PI * (1 - frac.coerceIn(0f, 1f))
            return (cx + rx * cos(a)).toFloat() to (cy - ry * sin(a)).toFloat()
        }
        fun fracOf(minute: Int): Float =
            (minute - subuh).toFloat() / maxOf(1, isya - subuh)

        // Titik lima waktu sholat
        listOf("Subuh", "Dzuhur", "Ashar", "Maghrib", "Isya").forEach { name ->
            val m = min(name, subuh)
            val (x, y) = pointAt(fracOf(m))
            val lewat = m <= nowMin
            fill.color = if (lewat) 0xFFD6B25E.toInt() else 0x99F7F3EA.toInt()
            fill.alpha = 255
            canvas.drawCircle(x, y, context.dp(3).toFloat(), fill)
            fill.color = 0x40000000
            canvas.drawCircle(x, y, context.dp(3).toFloat() + 1.5f, Paint(
                Paint.ANTI_ALIAS_FLAG
            ).apply {
                style = Paint.Style.STROKE; strokeWidth = 1.5f
                color = 0x40000000
            })
        }

        // Penanda sekarang: matahari / sabit di posisi arc
        val (mx, my) = pointAt(fracOf(nowMin.toInt()))
        if (phase.nightAlpha > 0.55f) {
            fill.color = 0xFFF2DFA7.toInt(); fill.alpha = 255
            canvas.drawCircle(mx, my, context.dp(7).toFloat(), fill)
            fill.color = 0xCC0A1426.toInt()
            canvas.drawCircle(
                mx + context.dp(4).toFloat(), my - context.dp(3).toFloat(),
                context.dp(6).toFloat(), fill
            )
        } else {
            fill.color = 0xFFFFC456.toInt(); fill.alpha = 70
            canvas.drawCircle(mx, my, context.dp(8).toFloat(), fill)
            fill.color = 0xFFFFD98A.toInt(); fill.alpha = 255
            canvas.drawCircle(mx, my, context.dp(4).toFloat(), fill)
            fill.color = 0xFFFFF3D6.toInt()
            canvas.drawCircle(mx, my, context.dp(4).toFloat() * 0.9f, fill)
        }
    }
}
