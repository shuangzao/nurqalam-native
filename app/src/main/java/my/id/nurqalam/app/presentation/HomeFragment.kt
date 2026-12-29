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
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import my.id.nurqalam.app.NurQalamApp
import my.id.nurqalam.app.R
import my.id.nurqalam.app.data.AdhanScheduler
import my.id.nurqalam.app.data.Repository
import my.id.nurqalam.app.data.SahurAlarm
import my.id.nurqalam.app.domain.PrayerDay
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
        val heroBox = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            minimumHeight = ctx.dp(252)
        }
        heroBox.addView(FrameLayout(ctx).apply {
            setBackgroundColor(ctx.color(R.color.emerald_deep))
            layoutParams = LinearLayout.LayoutParams(-1, ctx.dp(252))
            addView(LinearLayout(ctx).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(ctx.dp(16), ctx.dp(18), ctx.dp(16), ctx.dp(16))
                layoutParams = FrameLayout.LayoutParams(-1, -1)
                addView(ctx.skeleton(16).apply {
                    layoutParams = LinearLayout.LayoutParams(ctx.dp(180), ctx.dp(16))
                })
                addView(ctx.skeleton(14).apply {
                    layoutParams = LinearLayout.LayoutParams(ctx.dp(150), ctx.dp(14))
                        .apply { topMargin = ctx.dp(22) }
                })
                addView(ctx.skeleton(58).apply {
                    layoutParams = LinearLayout.LayoutParams(ctx.dp(150), ctx.dp(58))
                        .apply { topMargin = ctx.dp(8) }
                })
                addView(ctx.skeleton(28).apply {
                    layoutParams = LinearLayout.LayoutParams(ctx.dp(210), ctx.dp(28))
                        .apply { topMargin = ctx.dp(10) }
                })
                addView(LinearLayout(ctx).apply {
                    orientation = LinearLayout.HORIZONTAL
                    layoutParams = LinearLayout.LayoutParams(-1, -2)
                        .apply { topMargin = ctx.dp(22) }
                    repeat(5) {
                        addView(ctx.skeleton(34).apply {
                            layoutParams = LinearLayout.LayoutParams(0, ctx.dp(34), 1f)
                                .apply { rightMargin = ctx.dp(8) }
                        })
                    }
                })
            })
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

        var lat = repo.strGet("home_lat")?.toDoubleOrNull() ?: -6.85
        var lon = repo.strGet("home_lon")?.toDoubleOrNull() ?: 107.92
        var place = repo.strGet("home_place") ?: "Sumedang"
        if (!repo.boolGet("pakai_gps", true)) {
            // Pengaturan: lokasi tetap Sumedang, GPS tidak dipakai
        } else if (ContextCompat.checkSelfPermission(ctx, Manifest.permission.ACCESS_COARSE_LOCATION)
            == PackageManager.PERMISSION_GRANTED) {
            val lm = ctx.getSystemService(LocationManager::class.java)
            val loc = listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER)
                .firstNotNullOfOrNull { p -> try { lm.getLastKnownLocation(p) } catch (_: Exception) { null } }
            if (loc != null) {
                lat = loc.latitude; lon = loc.longitude; place = "Lokasi kamu"
                repo.strSet("home_lat", lat.toString())
                repo.strSet("home_lon", lon.toString())
                repo.strSet("home_place", place)
            }
        } else requestPermissions(arrayOf(Manifest.permission.ACCESS_COARSE_LOCATION), 2)

        var countdownJob: Job? = null
        var bukaJob: Job? = null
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

            // Hero emerald
            heroBox.clear()
            val hero = ctx.heroCard().apply {
                radius = 0f; strokeWidth = 0
                layoutParams = LinearLayout.LayoutParams(-1, -2)
                setCardBackgroundColor(ctx.color(R.color.emerald_deep))
                inner.background = null
                inner.setPadding(ctx.dp(16), ctx.dp(18), ctx.dp(16), ctx.dp(16))
                // Pemandangan gurun tanpa bangunan, 6 suasana waktu.
                val sceneA = ImageView(ctx).apply {
                    scaleType = ImageView.ScaleType.CENTER_CROP
                    layoutParams = FrameLayout.LayoutParams(-1, -1)
                }
                val sceneB = ImageView(ctx).apply {
                    scaleType = ImageView.ScaleType.CENTER_CROP
                    alpha = 0f
                    layoutParams = FrameLayout.LayoutParams(-1, -1)
                }
                val tint = View(ctx).apply {
                    layoutParams = FrameLayout.LayoutParams(-1, -1)
                }
                val celestial = HeroCelestialView(ctx).apply {
                    layoutParams = FrameLayout.LayoutParams(-1, -1)
                }
                val veil = View(ctx).apply {
                    background = android.graphics.drawable.GradientDrawable(
                        android.graphics.drawable.GradientDrawable.Orientation.TOP_BOTTOM,
                        intArrayOf(0x59081F17.toInt(), 0x2E081F17.toInt(), 0xB3081F17.toInt()))
                    layoutParams = FrameLayout.LayoutParams(-1, -1)
                }
                addLayer(sceneA, 0)
                addLayer(sceneB, 1)
                addLayer(tint, 2)
                addLayer(celestial, 3)
                addLayer(veil, 4)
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
                        sceneB.animate().alpha(phase.fraction)
                            .setDuration(1800).start()
                        tint.setBackgroundColor(phase.tint)
                        celestial.update(phase.sunProgress, phase.nightAlpha)
                        delay(20_000)
                    }
                }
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
                    setImageResource(R.drawable.ic_lucide_moon_star)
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
                        setTextColor(ctx.color(R.color.muted))
                        layoutParams = LinearLayout.LayoutParams(-1, -2)
                            .apply { topMargin = ctx.dp(6) }
                    })
                    val statusBuka = TextView(ctx).apply {
                        textSize = 13.5f; gravity = Gravity.CENTER
                        setTextColor(ctx.color(R.color.muted))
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
                                setTextColor(ctx.color(R.color.muted))
                                layoutParams = LinearLayout.LayoutParams(
                                    0, -2, 1f)
                            })
                            addView(TextView(ctx).apply {
                                text = "Maghrib $maghrib"; textSize = 12f
                                fontFeatureSettings = "tnum"
                                gravity = Gravity.END
                                setTextColor(ctx.color(R.color.muted))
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
            detailBox.addView(ctx.tonalButton("Muat ulang jadwal") { refreshAction() })
            detailBox.addView(ctx.sub("Kemenag RI • 5 waktu"))        }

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
                        // Layout tetap: konten lama tidak dikosongkan dulu,
                        // penggantian hanya saat data baru siap + fade halus.
                        heroBox.alpha = 0.94f; detailBox.alpha = 0.94f
                        renderDay(fresh)
                        heroBox.animate().alpha(1f).setDuration(450).start()
                        detailBox.animate().alpha(1f).setDuration(450).start()
                    }
                }.onFailure { e ->
                    if (shownDay == null && isAdded) showError(e as? Exception ?: Exception(e))
                    // Ada cache tampil: refresh gagal diam-diam, UI tetap.
                }
            }
        }
        refreshAction = { refreshInBackground(force = true) }

        // Cache-first: tampil instan dari cache lokal (jadwal, lokasi,
        // Hijriah), refresh background berkala tanpa loading bar.
        val cached = repo.cachedPrayerDay(lat, lon)
        if (cached != null) {
            renderDay(cached)
            if (repo.prayerCacheAgeMs(lat, lon) > 6 * 60 * 60 * 1000L) {
                refreshInBackground(force = true)
            }
        } else {
            // Pertama kali tanpa cache: skeleton seukuran konten asli.
            detailBox.addView(ctx.skeleton(30).apply {
                layoutParams = LinearLayout.LayoutParams(ctx.dp(220), ctx.dp(30))
                    .apply { topMargin = ctx.dp(20); bottomMargin = ctx.dp(10) }
            })
            detailBox.addView(ctx.skeleton(308))
            refreshInBackground(force = true)
        }
        return view
    }

private data class HeroPhase(
    val fromRes: Int, val toRes: Int, val fraction: Float,
    val tint: Int, val sunProgress: Float, val nightAlpha: Float
)

/**
 * Fase hero mengikuti jadwal sholat hari ini: anchor subuh, pagi,
 * siang, ashar, maghrib, isya. Di antara anchor, gambar crossfade
 * dan tint berubah bertahap (smoothstep), tidak lompat mendadak.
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
    val tints = listOf(0x2E3B2A5E, 0x140E4A3A, 0x0A0E4A3A,
        0x1F7A4A12, 0x336B2410, 0x2E06121F)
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
    val fraction = raw * raw * (3f - 2f * raw) // smoothstep
    fun lerpColor(a: Int, b: Int, f: Float): Int {
        fun ch(shift: Int): Int {
            val av = (a shr shift) and 0xFF; val bv = (b shr shift) and 0xFF
            return (av + (bv - av) * f).toInt().coerceIn(0, 255)
        }
        return (ch(24) shl 24) or (ch(16) shl 16) or (ch(8) shl 8) or ch(0)
    }
    val sunProgress = ((nowMin - syuruq) / maxOf(1, maghrib - syuruq))
        .coerceIn(0f, 1f)
    val nightAlpha = when {
        nowMin >= isya || nowMin < subuh -> 1f
        nowMin >= maghrib -> (nowMin - maghrib) / maxOf(1, isya - maghrib)
        nowMin < syuruq -> 1f - (nowMin - subuh) / maxOf(1, syuruq - subuh)
        else -> 0f
    }.coerceIn(0f, 1f)
    return HeroPhase(from.second, to.second, fraction,
        lerpColor(fromTint, toTint, fraction), sunProgress, nightAlpha)
}

/** Matahari/bulan bergerak pelan melintasi hero + bintang saat malam. */
private class HeroCelestialView(context: android.content.Context) : View(context) {
    private val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
    private var sunProgress = 0.5f
    private var nightAlpha = 0f

    fun update(sun: Float, night: Float) {
        sunProgress = sun; nightAlpha = night; invalidate()
    }

    override fun onDraw(canvas: android.graphics.Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat(); val h = height.toFloat()
        if (nightAlpha > 0.03f) {
            paint.style = android.graphics.Paint.Style.FILL
            for (i in 0 until 46) {
                val x = ((i * 173) % 1000) / 1000f * w
                val y = ((i * 97) % 430) / 1000f * h
                paint.color = android.graphics.Color.argb(
                    (170 * nightAlpha).toInt(), 247, 243, 234)
                canvas.drawCircle(x, y, if (i % 6 == 0) 2f else 1.1f, paint)
            }
            // Bulan sabit bergerak dari kanan ke kiri sepanjang malam.
            val mx = w * (0.86f - 0.55f * sunProgress)
            val my = h * 0.16f
            paint.color = android.graphics.Color.argb(
                (235 * nightAlpha).toInt(), 247, 230, 184)
            canvas.drawCircle(mx, my, w * 0.026f, paint)
            paint.color = android.graphics.Color.argb(
                (200 * nightAlpha).toInt(), 10, 24, 38)
            canvas.drawCircle(mx + w * 0.014f, my - h * 0.012f, w * 0.022f, paint)
        }
        if (nightAlpha < 0.97f) {
            // Matahari: busur timur -> barat mengikuti Syuruq..Maghrib.
            val sx = w * (0.10f + 0.80f * sunProgress)
            val sy = h * (0.34f - 0.22f *
                kotlin.math.sin(sunProgress * Math.PI).toFloat())
            val alpha = ((1f - nightAlpha) * 255).toInt()
            paint.style = android.graphics.Paint.Style.FILL
            paint.color = android.graphics.Color.argb(alpha / 4, 255, 196, 86)
            canvas.drawCircle(sx, sy, w * 0.055f, paint)
            paint.color = android.graphics.Color.argb(alpha, 255, 220, 140)
            canvas.drawCircle(sx, sy, w * 0.020f, paint)
        }
    }
}
}
