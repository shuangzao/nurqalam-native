package my.id.nurqalam.app.presentation

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Typeface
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
import coil.load
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import my.id.nurqalam.app.NurQalamApp
import my.id.nurqalam.app.R
import my.id.nurqalam.app.data.AdhanScheduler
import my.id.nurqalam.app.data.Repository
import my.id.nurqalam.app.data.SahurAlarm
import my.id.nurqalam.app.domain.RamadhanLock
import my.id.nurqalam.app.presentation.components.NoorProgress
import my.id.nurqalam.app.presentation.components.NoorSwitch
import my.id.nurqalam.app.presentation.components.noorBg
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

class HomeFragment : Fragment() {
    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        val view = inflater.inflate(R.layout.fragment_home, container, false)
        val root = view.findViewById<LinearLayout>(R.id.root)
        val ctx = requireContext()
        val act = requireActivity() as MainActivity
        NurQalamApp.checkCrash(act)
        val repo = Repository(ctx)

        // ── App bar: logo + nama + lokasi ────────────────────────────────
        val appBarBox = ctx.sectionBox(topDp = 14, bottomDp = 16)
        root.addView(appBarBox)
        appBarBox.addView(LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            addView(ImageView(ctx).apply {
                setImageResource(R.drawable.ic3d2_quran)
                scaleType = ImageView.ScaleType.FIT_CENTER
                layoutParams = LinearLayout.LayoutParams(ctx.dp(46), ctx.dp(46))
            })
            addView(LinearLayout(ctx).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, -2, 1f).apply { leftMargin = ctx.dp(12) }
                addView(TextView(ctx).apply {
                    text = "NurQalam"; textSize = 19f; letterSpacing = -0.01f
                    typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                    setTextColor(ctx.color(R.color.text))
                })
                addView(TextView(ctx).apply {
                    text = "Ahlan wa Sahlan"; textSize = 13f
                    setTextColor(ctx.color(R.color.muted))
                })
            })
            addView(FrameLayout(ctx).apply {
                setBackgroundResource(R.drawable.bg_circle)
                isClickable = true; pressScale()
                setOnClickListener { act.push(LibraryFragment()) }
                layoutParams = LinearLayout.LayoutParams(ctx.dp(44), ctx.dp(44))
                addView(ImageView(ctx).apply {
                    setImageResource(R.drawable.ic_lucide_search)
                    setColorFilter(ctx.color(R.color.text))
                    layoutParams = FrameLayout.LayoutParams(ctx.dp(20), ctx.dp(20), Gravity.CENTER)
                })
            })
            riseIn()
        })

        // ── Hero jadwal (diisi setelah data datang) ──────────────────────
        val heroBox = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
        heroBox.addView(ctx.skeleton(252).apply {
            setBackgroundColor(ctx.color(R.color.emerald_deep))
            layoutParams = LinearLayout.LayoutParams(-1, ctx.dp(252))
        })
        root.addView(heroBox)

        // ── Countdown Ramadhan: muncul 1 bulan sebelum, hilang saat tiba ──
        val ramadhanStart = RamadhanLock.nextRamadhanStart()
        if (RamadhanLock.showCountdown() && ramadhanStart != null) {
            val hijriYear = RamadhanLock.hijri(ramadhanStart).first
            val tanggal = SimpleDateFormat("d MMMM yyyy", Locale("id", "ID"))
                .format(ramadhanStart.time)
            val cdCard = ctx.card()
            cdCard.orientation = LinearLayout.HORIZONTAL
            cdCard.gravity = Gravity.CENTER_VERTICAL
            cdCard.addView(ImageView(ctx).apply {
                setImageResource(R.drawable.ic3d2_puasa)
                scaleType = ImageView.ScaleType.FIT_CENTER
                layoutParams = LinearLayout.LayoutParams(ctx.dp(56), ctx.dp(56))
                    .apply { rightMargin = ctx.dp(14) }
            })
            val cdText = LinearLayout(ctx).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
            }
            cdText.addView(ctx.eyebrow("Menuju Ramadhan $hijriYear H"))
            val cdBig = TextView(ctx).apply {
                textSize = 26f; fontFeatureSettings = "tnum"
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                setTextColor(ctx.color(R.color.text))
            }
            cdText.addView(cdBig)
            cdText.addView(TextView(ctx).apply {
                text = "1 Ramadhan perkiraan $tanggal • menunggu sidang isbat"
                textSize = 13f; setTextColor(ctx.color(R.color.muted))
                layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = ctx.dp(2) }
            })
            cdCard.addView(cdText)
            cdCard.riseIn()
            root.addView(ctx.sectionBox(topDp = 14, bottomDp = 2).apply { addView(cdCard) })
            // Hitung mundur hidup: hari • jam • menit • detik
            lifecycleScope.launch {
                while (isAdded) {
                    val diff = (ramadhanStart.timeInMillis - System.currentTimeMillis()) / 1000
                    if (diff <= 0) { cdBig.text = "Ramadhan telah tiba"; break }
                    cdBig.text = "%d hari %02d:%02d:%02d lagi".format(
                        diff / 86400, diff % 86400 / 3600, diff % 3600 / 60, diff % 60)
                    delay(1000)
                }
            }
        }

        // ── Akses cepat ──────────────────────────────────────────────────
        val cepatBox = ctx.sectionBox()
        root.addView(cepatBox)
        cepatBox.addView(ctx.sectionHeader("Akses Cepat"))
        cepatBox.addView(ctx.featureGrid(buildList {
            add(Feature(R.drawable.ic3d2_quran, "Al-Qur'an") { act.push(QuranFragment()) })
            add(Feature(R.drawable.ic3d2_kiblat, "Kiblat") { act.push(QiblaFragment()) })
            add(Feature(R.drawable.ic3d2_dzikir, "Dzikir") { act.push(DzikirFragment()) })
            if (repo.ramadhanVisible())
                add(Feature(R.drawable.ic3d2_puasa, "Ramadhan") { act.push(RamadhanFragment()) })
            add(Feature(R.drawable.ic3d2_sholat, "Tracker Sholat") { act.push(TrackerFragment.newInstance("sholat")) })
            add(Feature(R.drawable.ic3d2_zakat, "Kalkulator Zakat") { act.push(ZakatFragment()) })
            add(Feature(R.drawable.ic3d2_radio, "Radio Murottal") { act.push(RadioFragment()) })
            add(Feature(R.drawable.ic3d2_buku, "Semua Fitur") { act.push(LibraryFragment()) })
        }))

        // ── Tanya Nura (fitur terpisah, modul diunduh sekali) ─────────────
        val aiCard = ctx.heroCard()
        aiCard.orientation = LinearLayout.HORIZONTAL
        aiCard.gravity = Gravity.CENTER_VERTICAL
        aiCard.isClickable = true; aiCard.pressScale()
        aiCard.setOnClickListener { act.push(AiChatFragment()) }
        aiCard.addView(ImageView(ctx).apply {
            setImageResource(R.drawable.ic3d3_ai)
            scaleType = ImageView.ScaleType.FIT_CENTER
            layoutParams = LinearLayout.LayoutParams(ctx.dp(54), ctx.dp(54)).apply {
                rightMargin = ctx.dp(12)
            }
        })
        aiCard.addView(LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
            addView(ctx.eyebrow("Asisten AI NurQalam"))
            addView(TextView(ctx).apply {
                text = "Tanya Nura"; textSize = 18f
                typeface = android.graphics.Typeface.create(
                    "sans-serif-medium", android.graphics.Typeface.NORMAL)
                setTextColor(ctx.color(R.color.text))
            })
            addView(TextView(ctx).apply {
                text = if (my.id.nurqalam.app.data.AiModule.installed(ctx))
                    "Nura menjawab berdalil dari konten NurQalam"
                else "Unduh sekali, lalu tanya Nura berdalil dari konten NurQalam"
                textSize = 13f; setTextColor(ctx.color(R.color.muted))
                setLineSpacing(0f, 1.32f)
                layoutParams = LinearLayout.LayoutParams(-1, -2).apply {
                    topMargin = ctx.dp(2)
                }
            })
        })
        aiCard.addView(ImageView(ctx).apply {
            setImageResource(R.drawable.ic_lucide_chevron_right)
            setColorFilter(ctx.color(R.color.accent))
            layoutParams = LinearLayout.LayoutParams(ctx.dp(22), ctx.dp(22))
        })
        root.addView(ctx.sectionBox().apply { addView(aiCard) })

        // ── Lanjutkan membaca ────────────────────────────────────────────
        val ayatHariIni = repo.intGet("ayat_hari_ini")
        val lanjut = ctx.card()
        lanjut.orientation = LinearLayout.HORIZONTAL; lanjut.gravity = Gravity.CENTER_VERTICAL
        lanjut.isClickable = true; lanjut.pressScale()
        lanjut.setOnClickListener { act.push(QuranFragment()) }
        lanjut.addView(ImageView(ctx).apply {
            setImageResource(R.drawable.ic3d3_khatam)
            scaleType = ImageView.ScaleType.FIT_CENTER
            layoutParams = LinearLayout.LayoutParams(ctx.dp(52), ctx.dp(52)).apply { rightMargin = ctx.dp(12) }
        })
        lanjut.addView(LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
            addView(ctx.eyebrow("Tilawah hari ini"))
            addView(TextView(ctx).apply {
                text = if (ayatHariIni > 0) "$ayatHariIni ayat dibaca" else "Mulai satu ayat saja"
                textSize = 17f
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                setTextColor(ctx.color(R.color.text))
            })
            addView(TextView(ctx).apply {
                text = "Target: 10 ayat/hari"
                textSize = 13f; setTextColor(ctx.color(R.color.muted))
                layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = ctx.dp(2) }
            })
        })
        lanjut.addView(ImageView(ctx).apply {
            setImageResource(R.drawable.ic_lucide_chevron_right)
            setColorFilter(ctx.color(R.color.accent))
            layoutParams = LinearLayout.LayoutParams(ctx.dp(22), ctx.dp(22))
        })
        root.addView(ctx.sectionBox().apply { addView(lanjut) })

        // ── Hadits hari ini ──────────────────────────────────────────────
        val hadits = ctx.card()
        hadits.addView(TextView(ctx).apply {
            text = "“"; textSize = 44f; setTextColor(ctx.color(R.color.accent))
            typeface = Typeface.create("serif", Typeface.NORMAL)
            layoutParams = LinearLayout.LayoutParams(-1, ctx.dp(34))
        })
        hadits.addView(TextView(ctx).apply {
            text = "Janganlah kalian saling menzhalimi."
            textSize = 20f; setLineSpacing(0f, 1.35f)
            typeface = Typeface.create("serif", Typeface.ITALIC)
            setTextColor(ctx.color(R.color.text))
        })
        hadits.addView(TextView(ctx).apply {
            text = "Hadits qudsi dari Abu Dzar Al-Ghifary (HR. Muslim) • Arbain 24"
            textSize = 13f; setTextColor(ctx.color(R.color.muted))
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply {
                topMargin = ctx.dp(10); bottomMargin = ctx.dp(14)
            }
        })
        hadits.addView(ctx.tonalButton("Buka Halaman Hadits") {
            act.push(HaditsFragment())
        }.apply { layoutParams = LinearLayout.LayoutParams(-1, ctx.dp(50)) })
        root.addView(ctx.sectionBox().apply { addView(hadits) })

        // ── Jadwal lengkap + alat Ramadhan (diisi setelah data) ──────────
        val detailBox = ctx.sectionBox(bottomDp = 44)
        root.addView(detailBox)

        var lat = -6.85; var lon = 107.92; var place = "Sumedang"
        if (!repo.boolGet("pakai_gps", true)) {
            // Pengaturan: lokasi tetap Sumedang, GPS tidak dipakai
        } else if (ContextCompat.checkSelfPermission(ctx, Manifest.permission.ACCESS_COARSE_LOCATION)
            == PackageManager.PERMISSION_GRANTED) {
            val lm = ctx.getSystemService(LocationManager::class.java)
            val loc = listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER)
                .firstNotNullOfOrNull { p -> try { lm.getLastKnownLocation(p) } catch (_: Exception) { null } }
            if (loc != null) { lat = loc.latitude; lon = loc.longitude; place = "Lokasi kamu" }
        } else requestPermissions(arrayOf(Manifest.permission.ACCESS_COARSE_LOCATION), 2)

        act.loading(true)
        lifecycleScope.launch {
            try {
                val day = withContext(Dispatchers.IO) { Repository(ctx).prayerDay(lat, lon) }
                if (repo.boolGet("notif_adzan", true))
                    AdhanScheduler.schedule(ctx, day.times)
                else AdhanScheduler.cancel(ctx)
                val now = Calendar.getInstance()
                val nowMin = now.get(Calendar.HOUR_OF_DAY) * 60 + now.get(Calendar.MINUTE)
                fun minutes(hm: String) = hm.split(":").let { it[0].toInt() * 60 + it[1].toInt() }
                val next = day.times.firstOrNull { minutes(it.second) > nowMin }

                // Hero emerald
                heroBox.clear()
                val hero = ctx.heroCard().apply {
                    radius = 0f; strokeWidth = 0
                    layoutParams = LinearLayout.LayoutParams(-1, -2)
                    setCardBackgroundColor(ctx.color(R.color.emerald_deep))
                    inner.background = null
                    inner.setPadding(ctx.dp(16), ctx.dp(18), ctx.dp(16), ctx.dp(16))
                    // Ornamen Ramadhan (lentera & bulan sabit) di belakang hero
                    val ornament = ImageView(ctx).apply {
                        load(R.drawable.bg_ornament)
                        scaleType = ImageView.ScaleType.CENTER_CROP
                        alpha = 0.42f
                        layoutParams = FrameLayout.LayoutParams(-1, -1)
                    }
                    val veil = View(ctx).apply {
                        setBackgroundColor(0x8C081F17.toInt())
                        layoutParams = FrameLayout.LayoutParams(-1, -1)
                    }
                    addLayer(ornament, 0)
                    addLayer(veil, 1)
                }
                hero.addView(LinearLayout(ctx).apply {
                    orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                    addView(ImageView(ctx).apply {
                        setImageResource(R.drawable.ic_lucide_map_pin)
                        setColorFilter(ctx.color(R.color.accent))
                        layoutParams = LinearLayout.LayoutParams(ctx.dp(16), ctx.dp(16)).apply {
                            rightMargin = ctx.dp(6)
                        }
                    })
                    addView(TextView(ctx).apply {
                        text = "$place • ${day.hijri}"; textSize = 13f
                        setTextColor(0xFFBFE3D2.toInt())
                        layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
                    })
                    addView(ImageView(ctx).apply {
                        setImageResource(R.drawable.ic3d2_masjid)
                        scaleType = ImageView.ScaleType.FIT_CENTER
                        layoutParams = LinearLayout.LayoutParams(ctx.dp(44), ctx.dp(44))
                    })
                })
                hero.addView(TextView(ctx).apply {
                    text = if (next != null) "SHOLAT BERIKUTNYA • ${next.first.uppercase()}"
                        else "JADWAL HARI INI SELESAI"
                    textSize = 11f; letterSpacing = 0.18f
                    typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                    setTextColor(ctx.color(R.color.accent))
                    layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = ctx.dp(10) }
                })
                hero.addView(TextView(ctx).apply {
                    text = next?.second ?: "—"; textSize = 58f; letterSpacing = -0.02f
                    fontFeatureSettings = "tnum"
                    typeface = Typeface.create("sans-serif-light", Typeface.NORMAL)
                    setTextColor(0xFFF7F3EA.toInt())
                    layoutParams = LinearLayout.LayoutParams(-1, -2)
                })
                val countdown = TextView(ctx).apply {
                    textSize = 13f; setTextColor(ctx.color(R.color.accent))
                    typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                    setBackgroundResource(R.drawable.bg_chip_pill)
                    setPadding(ctx.dp(14), ctx.dp(7), ctx.dp(14), ctx.dp(7))
                    layoutParams = LinearLayout.LayoutParams(-2, -2).apply { bottomMargin = ctx.dp(18) }
                }
                hero.addView(countdown)
                // Strip 5 waktu
                val strip = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL }
                day.times.filter { it.first in listOf("Subuh", "Dzuhur", "Ashar", "Maghrib", "Isya") }
                    .forEach { (name, hm) ->
                        val active = next?.first == name
                        strip.addView(LinearLayout(ctx).apply {
                            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL
                            layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
                            setPadding(0, ctx.dp(8), 0, ctx.dp(2))
                            addView(TextView(ctx).apply {
                                text = name; textSize = 11f; gravity = Gravity.CENTER
                                letterSpacing = 0.04f
                                typeface = Typeface.create(
                                    if (active) "sans-serif-medium" else "sans-serif",
                                    Typeface.NORMAL
                                )
                                setTextColor(if (active) ctx.color(R.color.accent) else 0xFF9FC4B2.toInt())
                            })
                            addView(TextView(ctx).apply {
                                text = hm; textSize = if (active) 15f else 14f
                                gravity = Gravity.CENTER
                                fontFeatureSettings = "tnum"
                                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                                setTextColor(
                                    if (active) 0xFFFFFFFF.toInt() else 0xFFD8E6DE.toInt()
                                )
                                layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = ctx.dp(3) }
                            })
                            // Indikator aktif: titik emas kecil + garis tipis, tanpa oval
                            addView(View(ctx).apply {
                                setBackgroundResource(R.drawable.bg_nav_indicator)
                                alpha = if (active) 1f else 0f
                                layoutParams = LinearLayout.LayoutParams(ctx.dp(18), ctx.dp(3))
                                    .apply { topMargin = ctx.dp(7) }
                                if (active) {
                                    scaleX = 0.2f
                                    animate().scaleX(1f).setDuration(450)
                                        .setInterpolator(android.view.animation.DecelerateInterpolator())
                                        .start()
                                }
                            })
                        })
                    }
                hero.addView(View(ctx).apply {
                    setBackgroundColor(0xFF2E5B47.toInt())
                    layoutParams = LinearLayout.LayoutParams(-1, 1).apply { bottomMargin = ctx.dp(6) }
                })
                hero.addView(strip)
                heroBox.addView(hero)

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

                // Imsakiyah lengkap
                detailBox.addView(ctx.sectionHeader("Imsakiyah Hari Ini", day.gregorian))
                val card = ctx.card()
                day.times.forEachIndexed { i, (name, hm) ->
                    if (i > 0) card.addView(ctx.hairline())
                    card.addView(ctx.row(name, hm, bold = next?.first == name))
                }
                detailBox.addView(card)

                // Buka puasa + alarm sahur: hero nyaman, segmen waktu,
                // progres puasa hari ini, sahur satu baris rapi.
                val maghrib = day.times.firstOrNull { it.first == "Maghrib" }?.second
                val imsak = day.times.firstOrNull { it.first == "Imsak" }?.second
                if (repo.ramadhanVisible() && (maghrib != null || imsak != null)) {
                    detailBox.addView(ctx.sectionHeader("Ramadhan"))
                    fun menitDari(hm: String): Int {
                        val p = hm.split(":")
                        return p[0].toInt() * 60 + p[1].toInt()
                    }
                    fun fmtMenit(m: Int) =
                        "%02d:%02d".format((m / 60) % 24, m % 60)
                    if (maghrib != null) {
                        val hero = ctx.heroCard()
                        hero.addView(ctx.eyebrow(
                            "Buka Puasa • Maghrib $maghrib").apply {
                            gravity = Gravity.CENTER
                        })
                        // Simple: satu angka besar, tanpa kotak-kotak
                        val countdownBig = TextView(ctx).apply {
                            text = "00:00:00"; textSize = 56f
                            gravity = Gravity.CENTER
                            fontFeatureSettings = "tnum"
                            includeFontPadding = false
                            letterSpacing = -0.02f
                            typeface = Typeface.create(
                                "sans-serif-light", Typeface.NORMAL)
                            setTextColor(ctx.color(R.color.text))
                            layoutParams = LinearLayout.LayoutParams(-1, -2)
                                .apply { topMargin = ctx.dp(14) }
                        }
                        hero.addView(countdownBig)
                        hero.addView(TextView(ctx).apply {
                            text = "jam : menit : detik lagi"
                            textSize = 12f; gravity = Gravity.CENTER
                            setTextColor(0xFFBFE3D2.toInt())
                            layoutParams = LinearLayout.LayoutParams(-1, -2)
                                .apply { topMargin = ctx.dp(6) }
                        })
                        val statusBuka = TextView(ctx).apply {
                            textSize = 13.5f; gravity = Gravity.CENTER
                            setTextColor(0xFFBFE3D2.toInt())
                            layoutParams = LinearLayout.LayoutParams(-1, -2)
                                .apply { topMargin = ctx.dp(14) }
                        }
                        hero.addView(statusBuka)
                        val progresPuasa = NoorProgress(ctx, max = 1000).apply {
                            layoutParams = LinearLayout.LayoutParams(-1, ctx.dp(8))
                                .apply { topMargin = ctx.dp(10) }
                        }
                        hero.addView(progresPuasa)
                        if (imsak != null) hero.addView(
                            LinearLayout(ctx).apply {
                                orientation = LinearLayout.HORIZONTAL
                                layoutParams = LinearLayout.LayoutParams(-1, -2)
                                    .apply { topMargin = ctx.dp(8) }
                                addView(TextView(ctx).apply {
                                    text = "Imsak $imsak"; textSize = 12f
                                    fontFeatureSettings = "tnum"
                                    setTextColor(0xFFBFE3D2.toInt())
                                    layoutParams = LinearLayout.LayoutParams(
                                        0, -2, 1f)
                                })
                                addView(TextView(ctx).apply {
                                    text = "Maghrib $maghrib"; textSize = 12f
                                    fontFeatureSettings = "tnum"
                                    gravity = Gravity.END
                                    setTextColor(0xFFBFE3D2.toInt())
                                    layoutParams = LinearLayout.LayoutParams(
                                        0, -2, 1f)
                                })
                            })
                        detailBox.addView(hero)
                        lifecycleScope.launch {
                            while (isAdded) {
                                val now = Calendar.getInstance()
                                val target = Calendar.getInstance().apply {
                                    set(Calendar.HOUR_OF_DAY,
                                        maghrib.split(":")[0].toInt())
                                    set(Calendar.MINUTE,
                                        maghrib.split(":")[1].toInt())
                                    set(Calendar.SECOND, 0)
                                }.timeInMillis
                                val diff = (target -
                                    System.currentTimeMillis()) / 1000
                                if (diff <= 0) {
                                    countdownBig.text = "00:00:00"
                                    statusBuka.text =
                                        "Sudah waktu berbuka, selamat berbuka"
                                    progresPuasa.progress = 1000
                                    break
                                }
                                countdownBig.text = "%02d:%02d:%02d".format(
                                    diff / 3600, diff % 3600 / 60, diff % 60)
                                statusBuka.text =
                                    "Menuju adzan Maghrib, tetap semangat"
                                if (imsak != null) {
                                    val mulai = menitDari(imsak) * 60
                                    val selesai = menitDari(maghrib) * 60
                                    val kini = now.get(Calendar.HOUR_OF_DAY) *
                                        3600 + now.get(Calendar.MINUTE) * 60 +
                                        now.get(Calendar.SECOND)
                                    progresPuasa.progress =
                                        ((kini - mulai) * 1000 /
                                            maxOf(1, selesai - mulai))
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
                                layoutParams = LinearLayout.LayoutParams(
                                    ctx.dp(46), ctx.dp(46)).apply {
                                    rightMargin = ctx.dp(14)
                                }
                            })
                            addView(LinearLayout(ctx).apply {
                                orientation = LinearLayout.VERTICAL
                                layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
                                    .apply { rightMargin = ctx.dp(10) }
                                addView(TextView(ctx).apply {
                                    text = "Alarm Sahur"; textSize = 16f
                                    typeface = Typeface.create(
                                        "sans-serif-medium", Typeface.NORMAL)
                                    setTextColor(ctx.color(R.color.text))
                                })
                                addView(TextView(ctx).apply {
                                    text = "Berbunyi ${fmtMenit(alarmMenit)} • " +
                                        "30 menit sebelum imsak $imsak"
                                    textSize = 13f
                                    setLineSpacing(0f, 1.35f)
                                    setTextColor(ctx.color(R.color.muted))
                                    layoutParams = LinearLayout.LayoutParams(
                                        -1, -2).apply { topMargin = ctx.dp(3) }
                                })
                            })
                            addView(NoorSwitch(ctx,
                                repo.trackerGet("alarm_sahur")) { v ->
                                repo.trackerSet("alarm_sahur", v)
                                SahurAlarm.schedule(ctx, imsak, v)
                            })
                        })
                        if (repo.trackerGet("alarm_sahur"))
                            SahurAlarm.schedule(ctx, imsak, true)
                        detailBox.addView(sahurCard)
                    }
                }
                detailBox.addView(ctx.tonalButton("Muat ulang jadwal") { act.show(HomeFragment()) })
                detailBox.addView(ctx.sub("Kemenag RI • 5 waktu"))
            } catch (e: Exception) {
                heroBox.clear()
                val err = ctx.card()
                err.addView(ctx.title("Jadwal belum termuat", 20f))
                err.addView(ctx.sub("Periksa koneksi lalu coba lagi. (${e.message})"))
                err.addView(ctx.primaryButton("Coba lagi") { act.show(HomeFragment()) })
                heroBox.addView(ctx.sectionBox(topDp = 4).apply { addView(err) })
            } finally { act.loading(false) }
        }
        return view
    }
}
