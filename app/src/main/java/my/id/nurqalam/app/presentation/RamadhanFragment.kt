package my.id.nurqalam.app.presentation

import android.content.Context
import android.graphics.Typeface
import android.os.Bundle
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import androidx.fragment.app.Fragment
import my.id.nurqalam.app.R
import my.id.nurqalam.app.data.Repository
import my.id.nurqalam.app.presentation.components.NoorAmountField
import my.id.nurqalam.app.presentation.components.NoorButton
import my.id.nurqalam.app.presentation.components.NoorButtonStyle
import my.id.nurqalam.app.presentation.components.NoorCheckRow
import my.id.nurqalam.app.presentation.components.NoorChipRow
import my.id.nurqalam.app.presentation.components.NoorDayGrid
import my.id.nurqalam.app.presentation.components.NoorProgress
import my.id.nurqalam.app.presentation.components.NoorSegmented
import my.id.nurqalam.app.presentation.components.NoorStepper
import my.id.nurqalam.app.domain.RamadhanLock
import my.id.nurqalam.app.presentation.components.NoorSwitch
import my.id.nurqalam.app.presentation.components.statRow
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

// ── Ramadhan: hub ringkasan + 5 layar terpisah ───────────────────────────
// Puasa, Tarawih, Khatam, Sedekah, Amal — masing-masing layar sendiri,
// full-bleed (wrapper tanpa padding, spacing per section), komponen custom.

private fun Repository.countDays(prefix: String): Int =
    (1..30).count { trackerGet("${prefix}_$it") }

private fun Repository.longestStreak(prefix: String): Int {
    var best = 0; var run = 0
    for (d in 1..30) {
        if (trackerGet("${prefix}_$d")) { run++; best = maxOf(best, run) } else run = 0
    }
    return best
}

private fun dateKey(offsetDays: Int = 0): String {
    val cal = Calendar.getInstance()
    cal.add(Calendar.DAY_OF_YEAR, offsetDays)
    return SimpleDateFormat("yyyy-MM-dd", Locale.US).format(cal.time)
}

private val AMAL_ITEMS = listOf(
    "Sholat 5 waktu" to "Tepat waktu, berjamaah bila mampu",
    "Tilawah Qur'an" to "Minimal 1 halaman / 1 juz target khatam",
    "Dzikir pagi & petang" to "Al-Ma'tsurat atau dzikir pilihan",
    "Sedekah" to "Walau sedikit, yang penting rutin",
    "Sholat dhuha" to "2–8 rakaat di pagi hari",
    "Tarawih & witir" to "Jangan tinggalkan witir sebelum tidur",
    "Qiyamul lail" to "Bangun sahur sekalian tahajud",
    "Menjaga lisan" to "Tidak ghibah, tidak berkata kasar"
)

/** Kerangka layar Ramadhan: back bar + header + isi, full-bleed. */
private fun Fragment.ramadhanScreen(
    inflater: LayoutInflater, container: ViewGroup?,
    eyebrow: String, title: String, sub: String, icon: Int,
    ramadhanOnly: Boolean = true,
    build: (box: LinearLayout, ctx: Context, repo: Repository) -> Unit
): View {
    val view = inflater.inflate(R.layout.fragment_ramadhan, container, false)
    val root = view.findViewById<LinearLayout>(R.id.root)
    val ctx = requireContext(); val repo = Repository(ctx)
    // Di luar Ramadhan (uji coba mati) layar ini tidak ada: langsung kembali.
    if (ramadhanOnly && !repo.ramadhanVisible()) {
        view.post {
            if (!parentFragmentManager.popBackStackImmediate())
                (activity as? MainActivity)?.show(HomeFragment())
        }
        return view
    }
    val headBox = ctx.sectionBox(topDp = 14)
    headBox.addView(ctx.backBar("Ramadhan", { parentFragmentManager.popBackStack() }))
    headBox.addView(ctx.pageHeader(eyebrow, title, sub, icon))
    root.addView(headBox)
    val box = ctx.sectionBox(bottomDp = 56)
    root.addView(box)
    build(box, ctx, repo)
    return view
}

/** Hero emerald full-bleed untuk ringkasan di hub. */
private fun Context.heroBand(build: LinearLayout.() -> Unit): android.widget.FrameLayout =
    android.widget.FrameLayout(this).apply {
        layoutParams = LinearLayout.LayoutParams(-1, -2).apply {
            leftMargin = dp(12); rightMargin = dp(12); bottomMargin = dp(14)
        }
        elevation = dp(5).toFloat()
        val innerBand = LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        background = android.graphics.drawable.GradientDrawable(
            android.graphics.drawable.GradientDrawable.Orientation.TOP_BOTTOM,
            intArrayOf(0xD9143A2B.toInt(), 0xB30A2018.toInt(), 0xCC06170F.toInt())
        ).apply {
            cornerRadius = dp(24).toFloat()
            setStroke(dp(1), 0x4DE8C476)
        }
        setPadding(dp(18), dp(16), dp(18), dp(16))
        layoutParams = android.widget.FrameLayout.LayoutParams(-1, -2)
        build()
        }
        addView(innerBand)
        // Ornamen arabesque emas menempel pinggiran kiri-kanan kartu.
        listOf(Gravity.START to 1f, Gravity.END to -1f).forEach { (g, flip) ->
            addView(android.widget.ImageView(context).apply {
                setImageResource(R.drawable.ornament_edge)
                scaleType = android.widget.ImageView.ScaleType.CENTER_CROP
                scaleX = flip; alpha = 0.3f
                layoutParams = android.widget.FrameLayout.LayoutParams(
                    dp(44), dp(104), g or Gravity.TOP)
            })
        }
        riseIn()
    }

private fun Context.heroEyebrow(text: String) = TextView(this).apply {
    this.text = text.uppercase(); textSize = 11f; letterSpacing = 0.18f
    typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
    setTextColor(color(R.color.accent))
}

private fun Context.heroBig(text: String, size: Float = 30f) = TextView(this).apply {
    this.text = text; textSize = size; fontFeatureSettings = "tnum"
    letterSpacing = -0.02f
    typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
    setTextColor(color(R.color.text))
    layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(8) }
}

private fun Context.heroSub(text: String) = TextView(this).apply {
    this.text = text; textSize = 13f; setLineSpacing(0f, 1.32f)
    setTextColor(color(R.color.muted))
    layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(6) }
}

// ── Hub ───────────────────────────────────────────────────────────────────
class RamadhanFragment : Fragment() {
    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View {
        val view = inflater.inflate(R.layout.fragment_ramadhan, container, false)
        val root = view.findViewById<LinearLayout>(R.id.root)
        val ctx = requireContext(); val repo = Repository(ctx)
        val act = requireActivity() as MainActivity
        // Di luar Ramadhan hub ini tidak ada di menu; bila terlanjur
        // terbuka (back stack lama) langsung kembali ke beranda.
        if (!repo.ramadhanVisible()) {
            view.post { act.goHome() }
            return view
        }

        root.addView(ctx.sceneHeader(
            R.drawable.scene_mosque, "Bulan Suci", "Ramadhan",
            "Puasa, tarawih, khatam, sedekah & amal — tersimpan di HP kamu",
            bleedDp = 0, topBleedDp = 0, heightDp = 300, pillEyebrow = true
        ))

        val puasa = repo.countDays("puasa")
        val tarawih = repo.countDays("tarawih")
        val juz = repo.intGet("khatam_juz").coerceIn(0, 30)
        val sedekah = repo.intGet("sedekah_total").toLong()
        val amalHariIni = AMAL_ITEMS.count {
            repo.trackerGet("amal_${dateKey()}_${it.first}")
        }

        // Hero ringkasan full-bleed
        root.addView(ctx.heroBand {
            addView(LinearLayout(ctx).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                addView(android.widget.ImageView(ctx).apply {
                    setImageResource(R.drawable.ic_gold_calendar)
                    setColorFilter(ctx.color(R.color.accent))
                    layoutParams = LinearLayout.LayoutParams(ctx.dp(20), ctx.dp(20))
                        .apply { rightMargin = ctx.dp(9) }
                })
                addView(ctx.heroEyebrow("Perjalanan Ramadhan"))
                addView(View(ctx).apply {
                    background = android.graphics.drawable.GradientDrawable(
                        android.graphics.drawable.GradientDrawable.Orientation.LEFT_RIGHT,
                        intArrayOf(0x99E8C476.toInt(), 0x00000000))
                    layoutParams = LinearLayout.LayoutParams(0, maxOf(1, ctx.dp(1)), 1f)
                        .apply { leftMargin = ctx.dp(12) }
                })
            })
            // Dua kolom statistik compact, teks tidak pecah
            addView(LinearLayout(ctx).apply {
                orientation = LinearLayout.HORIZONTAL
                layoutParams = LinearLayout.LayoutParams(-1, -2).apply {
                    topMargin = ctx.dp(10)
                }
                fun kolom(icon: Int, nilai: String, label: String) = LinearLayout(ctx).apply {
                    orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL
                    layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
                    addView(android.widget.FrameLayout(ctx).apply {
                        setBackgroundResource(R.drawable.bg_glass_circle)
                        layoutParams = LinearLayout.LayoutParams(ctx.dp(52), ctx.dp(52)).apply {
                            gravity = Gravity.CENTER_HORIZONTAL; bottomMargin = ctx.dp(8)
                        }
                        addView(android.widget.ImageView(ctx).apply {
                            setImageResource(icon)
                            scaleType = android.widget.ImageView.ScaleType.FIT_CENTER
                            layoutParams = android.widget.FrameLayout.LayoutParams(
                                ctx.dp(34), ctx.dp(34), Gravity.CENTER)
                        })
                    })
                    addView(TextView(ctx).apply {
                        text = nilai; textSize = 27f; gravity = Gravity.CENTER; fontFeatureSettings = "tnum"
                        letterSpacing = -0.02f; maxLines = 1
                        typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                        setTextColor(ctx.color(R.color.text))
                    })
                    addView(TextView(ctx).apply {
                        text = label; textSize = 12f; maxLines = 1; gravity = Gravity.CENTER
                        setTextColor(ctx.color(R.color.muted))
                        layoutParams = LinearLayout.LayoutParams(-1, -2).apply {
                            topMargin = ctx.dp(2)
                        }
                    })
                }
                addView(kolom(R.drawable.ic3d2_puasa, "$puasa/30", "Hari puasa"))
                addView(View(ctx).apply {
                    setBackgroundColor(0x33E8C476)
                    layoutParams = LinearLayout.LayoutParams(maxOf(1, ctx.dp(1) / 2), -1)
                })
                addView(kolom(R.drawable.ic3d2_masjid, "$tarawih/30", "Malam tarawih"))
                addView(View(ctx).apply {
                    setBackgroundColor(0x33E8C476)
                    layoutParams = LinearLayout.LayoutParams(maxOf(1, ctx.dp(1) / 2), -1)
                })
                addView(kolom(R.drawable.ic3d2_quran, "$juz/30", "Juz khatam"))
            })
            addView(NoorProgress(ctx, max = 60).apply {
                progress = puasa + tarawih
                layoutParams = LinearLayout.LayoutParams(-1, ctx.dp(6)).apply {
                    topMargin = ctx.dp(14); bottomMargin = ctx.dp(8)
                }
            })
            addView(ctx.heroSub(when {
                puasa + tarawih >= 60 -> "Masya Allah, puasa & tarawih tuntas."
                puasa + tarawih == 0 -> "Mulai dari menu di bawah, ketuk hari untuk mencatat."
                else -> "${60 - puasa - tarawih} catatan lagi menuju tuntas • " +
                    "Sedekah ${rupiah(sedekah)}"
            }))
        })

        // Ramadhan otomatis kalender; toggle ini hanya uji coba tes
        val lockActive = repo.ramadhanLockActive()
        val hijri = RamadhanLock.hijri()
        val lockBox = ctx.sectionBox(topDp = 14)
        val lockCard = ctx.card().ornamentEdges(0.45f).silhouetteFoot(64, 0.55f, endOnly = true)
        lockCard.addView(LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            addView(android.widget.FrameLayout(ctx).apply {
                setBackgroundResource(R.drawable.bg_glass_circle)
                layoutParams = LinearLayout.LayoutParams(ctx.dp(56), ctx.dp(56)).apply {
                    rightMargin = ctx.dp(14)
                }
                addView(android.widget.ImageView(ctx).apply {
                    setImageResource(R.drawable.ic_gold_lock)
                    setColorFilter(ctx.color(R.color.accent))
                    scaleType = android.widget.ImageView.ScaleType.FIT_CENTER
                    layoutParams = android.widget.FrameLayout.LayoutParams(
                        ctx.dp(30), ctx.dp(30), Gravity.CENTER)
                })
            })
            addView(LinearLayout(ctx).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
                addView(ctx.eyebrow(if (lockActive) "Lock Ramadhan Aktif" else "Lock Ramadhan"))
                addView(TextView(ctx).apply {
                    text = when {
                        RamadhanLock.isRamadhan() ->
                            "Bulan puasa • hari ke-${RamadhanLock.ramadhanDay()} Ramadhan ${hijri.first} H"
                        repo.ramadhanTrial() ->
                            "Mode uji coba (tes) • hari ini ${hijri.third}/${hijri.second}/${hijri.first} H, belum Ramadhan"
                        else -> "Tampil otomatis saat 1 Ramadhan, tanpa server"
                    }
                    textSize = 14f; setLineSpacing(0f, 1.32f)
                    setTextColor(ctx.color(R.color.muted))
                })
            })
            addView(NoorSwitch(ctx, checked = repo.ramadhanTrial()) { v ->
                repo.setRamadhanTrial(v)
                // Matikan uji coba di luar Ramadhan: semua menu Ramadhan
                // hilang, kembali ke sistem otomatis kalender.
                if (!v && !RamadhanLock.isRamadhan()) act.recreate()
                else root.snack("Mode uji coba Ramadhan aktif (tes)")
            })
        })
        lockBox.addView(lockCard)
        root.addView(lockBox)

        // Menu 5 layar
        val menuBox = ctx.sectionBox(bottomDp = 8)
        menuBox.addView(LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply {
                topMargin = ctx.dp(14); bottomMargin = ctx.dp(10)
            }
            addView(RosetteView(ctx).apply {
                layoutParams = LinearLayout.LayoutParams(ctx.dp(24), ctx.dp(24))
                    .apply { rightMargin = ctx.dp(10) }
            })
            addView(LinearLayout(ctx).apply {
                orientation = LinearLayout.VERTICAL
                addView(TextView(ctx).apply {
                    text = "Menu Ramadhan"; textSize = 19f
                    typeface = Typeface.create("serif", Typeface.BOLD)
                    setTextColor(ctx.color(R.color.text))
                })
                addView(TextView(ctx).apply {
                    text = "Fitur Islami pilihan untukmu"; textSize = 12.5f
                    setTextColor(ctx.color(R.color.accent))
                })
            })
            addView(View(ctx).apply {
                setBackgroundColor(0x40E8C476)
                layoutParams = LinearLayout.LayoutParams(0, maxOf(1, ctx.dp(1) / 2), 1f)
                    .apply { leftMargin = ctx.dp(12); rightMargin = ctx.dp(12) }
            })
            addView(TextView(ctx).apply {
                text = "Lihat Semua"; textSize = 13f
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                setTextColor(ctx.color(R.color.accent))
            })
            addView(android.widget.ImageView(ctx).apply {
                setImageResource(R.drawable.ic_lucide_chevron_right)
                setColorFilter(ctx.color(R.color.accent))
                layoutParams = LinearLayout.LayoutParams(ctx.dp(18), ctx.dp(18))
            })
        })
        data class MenuItem(
            val icon: Int, val title: String, val desc: String,
            val open: () -> Unit
        )
        val menu = listOf(
            MenuItem(
                R.drawable.ic3d2_puasa, "Puasa",
                "$puasa dari 30 hari • streak terpanjang ${repo.longestStreak("puasa")} hari"
            ) { act.push(PuasaFragment()) },
            MenuItem(
                R.drawable.ic3d2_quran, "Al-Qur'an",
                "$juz dari 30 juz khatam"
            ) { act.push(KhatamFragment()) },
            MenuItem(
                R.drawable.ic3d2_dzikir, "Dzikir",
                "Tarawih $tarawih dari 30 malam"
            ) { act.push(TarawihFragment()) },
            MenuItem(
                R.drawable.ic3d2_sedekah, "Sedekah", "Total ${rupiah(sedekah)}"
            ) { act.push(SedekahFragment()) },
            MenuItem(
                R.drawable.ic3d3_amal, "Lainnya",
                "Amal hari ini $amalHariIni dari ${AMAL_ITEMS.size}"
            ) { act.push(AmalFragment()) }
        )
        val menuCard = ctx.card().ornamentEdges(0.35f)
        menuCard.orientation = LinearLayout.HORIZONTAL
        menuCard.gravity = Gravity.CENTER_VERTICAL
        menu.forEach { item ->
            menuCard.addView(LinearLayout(ctx).apply {
                orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL
                isClickable = true; isFocusable = true; pressScale()
                contentDescription = item.title
                setOnClickListener { item.open() }
                layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
                addView(android.widget.FrameLayout(ctx).apply {
                    setBackgroundResource(R.drawable.bg_glass_circle)
                    layoutParams = LinearLayout.LayoutParams(ctx.dp(52), ctx.dp(52)).apply {
                        gravity = Gravity.CENTER_HORIZONTAL
                    }
                    addView(android.widget.ImageView(ctx).apply {
                        setImageResource(item.icon)
                        scaleType = android.widget.ImageView.ScaleType.FIT_CENTER
                        layoutParams = android.widget.FrameLayout.LayoutParams(
                            ctx.dp(34), ctx.dp(34), Gravity.CENTER)
                    })
                })
                addView(TextView(ctx).apply {
                    text = item.title.substringBefore(" "); textSize = 11.5f
                    gravity = Gravity.CENTER; maxLines = 1
                    ellipsize = android.text.TextUtils.TruncateAt.END
                    setTextColor(ctx.color(R.color.text))
                    layoutParams = LinearLayout.LayoutParams(-1, -2).apply {
                        topMargin = ctx.dp(7)
                    }
                })
            })
        }
        menuBox.addView(menuCard)
        root.addView(menuBox)

        val footBox = ctx.sectionBox(bottomDp = 56)
        footBox.addView(ctx.ornament())
        footBox.addView(TextView(ctx).apply {
            text = "\"Barang siapa berpuasa Ramadhan karena iman dan mengharap " +
                "pahala, diampuni dosa-dosanya yang telah lalu.\" — HR. Bukhari & Muslim"
            textSize = 14f; gravity = Gravity.CENTER; setLineSpacing(0f, 1.38f)
            typeface = Typeface.create("serif", Typeface.ITALIC)
            setTextColor(ctx.color(R.color.muted))
            setPadding(ctx.dp(8), ctx.dp(6), ctx.dp(8), 0)
        })
        root.addView(footBox)
        return view
    }
}

// ── Layar Puasa ───────────────────────────────────────────────────────────
class PuasaFragment : Fragment() {
    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View = ramadhanScreen(
        inflater, container, "Ramadhan", "Puasa",
        "Ketuk hari untuk menandai puasa selesai", R.drawable.ic3d2_puasa
    ) { box, ctx, repo ->
        val stats = ctx.statRow(listOf("0" to "Selesai", "30" to "Sisa hari", "0" to "Streak"))
        box.addView(stats)
        val progress = NoorProgress(ctx, max = 30).apply {
            layoutParams = LinearLayout.LayoutParams(-1, ctx.dp(6)).apply {
                topMargin = ctx.dp(2); bottomMargin = ctx.dp(10)
            }
        }
        box.addView(progress)
        val label = ctx.sub("").apply {
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply {
                bottomMargin = ctx.dp(2)
            }
        }
        box.addView(label)

        fun refresh() {
            val done = repo.countDays("puasa")
            (stats.getChildAt(0) as? View)?.let {
                (it as? my.id.nurqalam.app.presentation.components.NoorStatPill)
                    ?.value = "$done"
            }
            (stats.getChildAt(1) as? my.id.nurqalam.app.presentation.components.NoorStatPill)
                ?.value = "${30 - done}"
            (stats.getChildAt(2) as? my.id.nurqalam.app.presentation.components.NoorStatPill)
                ?.value = "${repo.longestStreak("puasa")}"
            progress.progress = done
            label.text = when {
                done >= 30 -> "Masya Allah, puasa Ramadhan tuntas 30 hari."
                done == 0 -> "Belum ada catatan. Ketuk hari pertama untuk mulai."
                else -> "Sudah $done hari, sisa ${30 - done} hari lagi. Istiqamah!"
            }
        }

        box.addView(ctx.sectionHeader("Catatan 30 Hari"))
        lateinit var grid: NoorDayGrid
        grid = NoorDayGrid(ctx, isDone = { repo.trackerGet("puasa_$it") }, today = RamadhanLock.ramadhanDay().takeIf { it > 0 } ?: Calendar.getInstance().get(Calendar.DAY_OF_MONTH)) { day ->
            repo.trackerSet("puasa_$day", !repo.trackerGet("puasa_$day"))
            refresh()
        }
        box.addView(grid)
        refresh()

        box.addView(ctx.sectionHeader("Pengingat"))
        val tips = ctx.card()
        listOf(
            "Niat puasa" to "Niat di malam hari sebelum fajar untuk puasa Ramadhan.",
            "Sahur" to "Sahur itu berkah, walau hanya seteguk air. Alarm sahur ada di Beranda.",
            "Berbuka" to "Segerakan berbuka saat maghrib, mulai dengan kurma atau air."
        ).forEachIndexed { i, (judul, desc) ->
            if (i > 0) tips.addView(ctx.hairline())
            tips.addView(ctx.listRow(null, judul, desc))
        }
        box.addView(tips)
        box.addView(NoorButton(ctx, "Reset Catatan Puasa", NoorButtonStyle.TONAL) {
            for (d in 1..30) repo.trackerSet("puasa_$d", false)
            grid.render(); refresh()
            box.snack("Catatan puasa direset")
        })
    }
}

// ── Layar Tarawih ─────────────────────────────────────────────────────────
class TarawihFragment : Fragment() {
    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View = ramadhanScreen(
        inflater, container, "Ramadhan", "Tarawih",
        "Ketuk malam untuk menandai tarawih selesai", R.drawable.ic3d3_tarawih
    ) { box, ctx, repo ->
        val stats = ctx.statRow(listOf("0" to "Malam", "30" to "Sisa", "0" to "Streak"))
        box.addView(stats)
        val progress = NoorProgress(ctx, max = 30).apply {
            layoutParams = LinearLayout.LayoutParams(-1, ctx.dp(6)).apply {
                topMargin = ctx.dp(2); bottomMargin = ctx.dp(10)
            }
        }
        box.addView(progress)
        val label = ctx.sub("").apply {
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply {
                bottomMargin = ctx.dp(2)
            }
        }
        box.addView(label)

        fun refresh() {
            val done = repo.countDays("tarawih")
            (stats.getChildAt(0) as? my.id.nurqalam.app.presentation.components.NoorStatPill)
                ?.value = "$done"
            (stats.getChildAt(1) as? my.id.nurqalam.app.presentation.components.NoorStatPill)
                ?.value = "${30 - done}"
            (stats.getChildAt(2) as? my.id.nurqalam.app.presentation.components.NoorStatPill)
                ?.value = "${repo.longestStreak("tarawih")}"
            progress.progress = done
            label.text = when {
                done >= 30 -> "Masya Allah, tarawih tuntas 30 malam."
                done == 0 -> "Belum ada catatan. Malam pertama jangan terlewat."
                else -> "Sudah $done malam, sisa ${30 - done} malam lagi."
            }
        }

        box.addView(ctx.sectionHeader("Rakaat Tarawih", "Pilihan yang biasa kamu kerjakan"))
        box.addView(NoorSegmented(
            ctx, listOf("8 rakaat + witir", "20 rakaat + witir"),
            selected = repo.intGet("tarawih_rakaat").coerceIn(0, 1)
        ) { i -> repo.intSet("tarawih_rakaat", i) })

        box.addView(ctx.sectionHeader("Catatan 30 Malam"))
        lateinit var grid: NoorDayGrid
        grid = NoorDayGrid(ctx, isDone = { repo.trackerGet("tarawih_$it") }, today = RamadhanLock.ramadhanDay().takeIf { it > 0 } ?: Calendar.getInstance().get(Calendar.DAY_OF_MONTH)) { day ->
            repo.trackerSet("tarawih_$day", !repo.trackerGet("tarawih_$day"))
            refresh()
        }
        box.addView(grid)
        refresh()

        box.addView(ctx.sectionHeader("Pengingat"))
        val tips = ctx.card()
        listOf(
            "Witir" to "Tutup malam dengan witir, jangan ditinggalkan.",
            "Berjamaah" to "Tarawih berjamaah di masjid pahalanya besar, " +
                "di rumah juga sah dan tetap berpahala.",
            "Lailatul Qadar" to "Hidupkan 10 malam terakhir, terutama malam ganjil."
        ).forEachIndexed { i, (judul, desc) ->
            if (i > 0) tips.addView(ctx.hairline())
            tips.addView(ctx.listRow(null, judul, desc))
        }
        box.addView(tips)
        box.addView(NoorButton(ctx, "Reset Catatan Tarawih", NoorButtonStyle.TONAL) {
            for (d in 1..30) repo.trackerSet("tarawih_$d", false)
            grid.render(); refresh()
            box.snack("Catatan tarawih direset")
        })
    }
}

// ── Layar Khatam ──────────────────────────────────────────────────────────
class KhatamFragment : Fragment() {
    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View = ramadhanScreen(
        inflater, container, "Ramadhan", "Khatam Qur'an",
        "Target 1 juz per hari selama Ramadhan", R.drawable.ic3d3_khatam
    ) { box, ctx, repo ->
        // Ring progress besar
        val ringBox = FrameLayout(ctx).apply {
            layoutParams = LinearLayout.LayoutParams(ctx.dp(196), ctx.dp(196)).apply {
                gravity = Gravity.CENTER_HORIZONTAL
                bottomMargin = ctx.dp(8)
            }
        }
        val ring = RingView(ctx).apply {
            layoutParams = FrameLayout.LayoutParams(-1, -1)
        }
        val ringLabel = TextView(ctx).apply {
            gravity = Gravity.CENTER; fontFeatureSettings = "tnum"
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            setTextColor(ctx.color(R.color.text))
            layoutParams = FrameLayout.LayoutParams(-1, -2, Gravity.CENTER)
        }
        ringBox.addView(ring); ringBox.addView(ringLabel)
        box.addView(ringBox)

        val stats = ctx.statRow(listOf("0" to "Juz selesai", "30" to "Sisa juz", "1" to "Juz / hari"))
        box.addView(stats)
        val label = ctx.sub("")
        box.addView(label)

        var stepper: NoorStepper? = null
        var grid: NoorDayGrid? = null

        fun refresh() {
            val juz = repo.intGet("khatam_juz").coerceIn(0, 30)
            ring.progress = juz / 30f
            ringLabel.text = "$juz\njuz"
            ringLabel.textSize = 34f
            (stats.getChildAt(0) as? my.id.nurqalam.app.presentation.components.NoorStatPill)
                ?.value = "$juz"
            (stats.getChildAt(1) as? my.id.nurqalam.app.presentation.components.NoorStatPill)
                ?.value = "${30 - juz}"
            val sisaHari = (30 - repo.countDays("puasa")).coerceAtLeast(1)
            val perHari = if (juz >= 30) 0.0 else (30 - juz).toDouble() / sisaHari
            (stats.getChildAt(2) as? my.id.nurqalam.app.presentation.components.NoorStatPill)
                ?.value = if (juz >= 30) "✓" else
                    String.format(Locale.US, "%.1f", perHari).replace('.', ',')
            label.text = when {
                juz >= 30 -> "Khatam, alhamdulillah. Semoga diterima dan bisa diulang."
                juz == 0 -> "Mulai dari Juz 1 hari ini, satu juz sekitar 20 halaman."
                else -> "Sisa ${30 - juz} juz. Agar khatam tepat waktu, " +
                    "baca sekitar ${String.format(Locale.US, "%.1f", perHari).replace('.', ',')} juz per hari."
            }
            stepper?.let { if (it.value != juz) it.value = juz }
            grid?.render()
        }

        box.addView(ctx.sectionHeader("Juz Selesai"))
        stepper = NoorStepper(
            ctx, repo.intGet("khatam_juz").coerceIn(0, 30),
            min = 0, max = 30, format = { "$it juz" }
        ) { v ->
            repo.intSet("khatam_juz", v)
            refresh()
        }
        box.addView(stepper!!)

        box.addView(ctx.sectionHeader("Peta 30 Juz", "Ketuk juz terakhir yang selesai"))
        grid = NoorDayGrid(
            ctx,
            isDone = { it <= repo.intGet("khatam_juz").coerceIn(0, 30) }
        ) { juz ->
            val now = repo.intGet("khatam_juz").coerceIn(0, 30)
            repo.intSet("khatam_juz", if (juz == now) juz - 1 else juz)
            refresh()
        }
        box.addView(grid!!)
        refresh()

        box.addView(NoorButton(ctx, "Buka Al-Qur'an", NoorButtonStyle.GOLD) {
            (requireActivity() as MainActivity).push(QuranFragment())
        })
        box.addView(NoorButton(ctx, "Reset Target Khatam", NoorButtonStyle.TONAL) {
            repo.intSet("khatam_juz", 0)
            refresh()
            box.snack("Target khatam direset")
        })
    }
}

// ── Layar Sedekah ─────────────────────────────────────────────────────────
class SedekahFragment : Fragment() {
    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View = ramadhanScreen(
        inflater, container, "Ibadah Harian", "Sedekah",
        "Catat sedekahmu, sekecil apa pun", R.drawable.ic3d2_sedekah,
        ramadhanOnly = false
    ) { box, ctx, repo ->
        val totalLabel = TextView(ctx).apply {
            textSize = 34f; fontFeatureSettings = "tnum"
            letterSpacing = -0.02f
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            setTextColor(ctx.color(R.color.accent))
        }
        val stats = ctx.statRow(listOf("0" to "Kali sedekah", "Rp0" to "Rata-rata"))
        val historyBox = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }

        fun entries(): List<Pair<String, Long>> =
            (repo.strGet("sedekah_riwayat") ?: "")
                .split(';').filter { it.isNotBlank() }.mapNotNull {
                    val parts = it.split('|')
                    val nominal = parts.getOrNull(1)?.toLongOrNull()
                    if (parts.size == 2 && nominal != null) parts[0] to nominal else null
                }

        fun refresh() {
            val total = repo.intGet("sedekah_total").toLong()
            totalLabel.text = rupiah(total)
            val list = entries()
            (stats.getChildAt(0) as? my.id.nurqalam.app.presentation.components.NoorStatPill)
                ?.value = "${list.size}"
            (stats.getChildAt(1) as? my.id.nurqalam.app.presentation.components.NoorStatPill)
                ?.value = if (list.isEmpty()) "Rp0" else rupiah(total / list.size)
            historyBox.clear()
            if (list.isEmpty()) {
                historyBox.addView(ctx.sub("Belum ada catatan sedekah."))
            } else {
                list.reversed().take(20).forEachIndexed { i, (tanggal, nominal) ->
                    if (i > 0) historyBox.addView(ctx.hairline())
                    historyBox.addView(ctx.row(tanggal, rupiah(nominal)))
                }
            }
        }

        box.addView(ctx.eyebrow("Total sedekah Ramadhan"))
        box.addView(totalLabel)
        box.addView(LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply {
                topMargin = ctx.dp(16)
            }
            addView(stats)
        })

        box.addView(ctx.sectionHeader("Catat Sedekah"))
        val nominal = NoorAmountField(ctx, "Nominal sedekah", label = "Nominal")
        box.addView(nominal)
        box.addView(NoorChipRow(
            ctx, listOf("10 rb", "20 rb", "50 rb", "100 rb"), selected = -1
        ) { i ->
            nominal.text = listOf("10.000", "20.000", "50.000", "100.000")[i]
        })
        box.addView(NoorButton(ctx, "Catat Sedekah", NoorButtonStyle.GOLD) {
            val v = nominal.digits()
            if (v > 0) {
                repo.intSet("sedekah_total", (repo.intGet("sedekah_total") + v).toInt())
                val list = entries() + (dateKey() to v)
                repo.strSet(
                    "sedekah_riwayat",
                    list.takeLast(50).joinToString(";") { "${it.first}|${it.second}" }
                )
                nominal.text = ""
                refresh()
                box.snack("Sedekah ${rupiah(v)} tercatat, barakallah")
            } else {
                box.snack("Isi nominal dulu")
            }
        })

        box.addView(ctx.sectionHeader("Riwayat", "20 catatan terakhir"))
        box.addView(historyBox)
        refresh()

        box.addView(NoorButton(ctx, "Batalkan Catatan Terakhir", NoorButtonStyle.TONAL) {
            val list = entries()
            if (list.isEmpty()) {
                box.snack("Belum ada catatan")
            } else {
                val last = list.last()
                repo.intSet(
                    "sedekah_total",
                    (repo.intGet("sedekah_total") - last.second).coerceAtLeast(0).toInt()
                )
                repo.strSet(
                    "sedekah_riwayat",
                    list.dropLast(1).joinToString(";") { "${it.first}|${it.second}" }
                )
                refresh()
                box.snack("Catatan terakhir dibatalkan")
            }
        })
    }
}

// ── Layar Amal Harian ─────────────────────────────────────────────────────
class AmalFragment : Fragment() {
    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View = ramadhanScreen(
        inflater, container, "Ramadhan", "Amal Harian",
        "Checklist amal, centang yang sudah dikerjakan", R.drawable.ic3d3_amal
    ) { box, ctx, repo ->
        var offset = 0
        val progress = NoorProgress(ctx, max = AMAL_ITEMS.size).apply {
            layoutParams = LinearLayout.LayoutParams(-1, ctx.dp(6)).apply {
                topMargin = ctx.dp(14); bottomMargin = ctx.dp(10)
            }
        }
        val label = ctx.sub("").apply {
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply {
                bottomMargin = ctx.dp(12)
            }
        }
        val listBox = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }

        // Progres saja — tanpa rebuild daftar, jadi centang tidak flicker
        fun updateProgress() {
            val key = dateKey(offset)
            val done = AMAL_ITEMS.count { repo.trackerGet("amal_${key}_${it.first}") }
            progress.progress = done
            label.text = when {
                done >= AMAL_ITEMS.size ->
                    "Semua amal ${if (offset == 0) "hari ini" else "kemarin"} tuntas, masya Allah."
                done == 0 -> "Belum ada yang dicentang."
                else -> "$done dari ${AMAL_ITEMS.size} amal selesai."
            }
        }

        fun refresh() {
            val key = dateKey(offset)
            updateProgress()
            listBox.clear()
            val card = ctx.card()
            AMAL_ITEMS.forEachIndexed { i, (item, desc) ->
                if (i > 0) card.addView(ctx.hairline())
                card.addView(NoorCheckRow(
                    ctx, item, desc,
                    checked = repo.trackerGet("amal_${key}_$item")
                ) { v ->
                    repo.trackerSet("amal_${key}_$item", v)
                    updateProgress()
                })
            }
            listBox.addView(card)
        }

        box.addView(NoorSegmented(ctx, listOf("Hari Ini", "Kemarin")) { i ->
            offset = if (i == 0) 0 else -1
            refresh()
        })
        box.addView(progress)
        box.addView(label)
        box.addView(listBox)
        refresh()

        box.addView(ctx.ornament())
        box.addView(TextView(ctx).apply {
            text = "\"Amal yang paling dicintai Allah adalah yang paling " +
                "rutin walaupun sedikit.\" — HR. Bukhari & Muslim"
            textSize = 14f; gravity = Gravity.CENTER; setLineSpacing(0f, 1.38f)
            typeface = Typeface.create("serif", Typeface.ITALIC)
            setTextColor(ctx.color(R.color.muted))
            setPadding(ctx.dp(8), ctx.dp(6), ctx.dp(8), 0)
        })
    }
}
