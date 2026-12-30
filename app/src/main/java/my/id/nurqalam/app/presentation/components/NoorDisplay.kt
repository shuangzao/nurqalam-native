package my.id.nurqalam.app.presentation.components

import android.content.Context
import android.graphics.Typeface
import android.view.Gravity
import android.view.View
import android.view.animation.DecelerateInterpolator
import android.view.animation.OvershootInterpolator
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import my.id.nurqalam.app.R
import my.id.nurqalam.app.presentation.NoorTheme
import my.id.nurqalam.app.presentation.color
import my.id.nurqalam.app.presentation.dp
import my.id.nurqalam.app.presentation.pressScale

// ── Komponen tampil custom NurQalam "Noor" ───────────────────────────────
// Terpisah & reusable: progress bar, grid 30 hari, pill statistik.

/** Progress bar tipis custom dengan animasi lebar (bukan Material). */
class NoorProgress(ctx: Context, max: Int = 100) : FrameLayout(ctx) {

    private val fill: View
    private var animator: android.animation.ValueAnimator? = null
    var max: Int = max
        set(v) { field = v.coerceAtLeast(1); paint(animate = false) }
    var progress: Int = 0
        set(v) { field = v.coerceIn(0, max); paint(animate = true) }

    init {
        background = ctx.noorBg(NoorTheme.current.surface2, 999) // track tembus: nyambung bg emerald/gelap
        layoutParams = LinearLayout.LayoutParams(-1, ctx.dp(6))
        fill = View(ctx).apply {
            background = ctx.noorBg(R.color.accent, 999)
            layoutParams = LayoutParams(0, -1)
        }
        addView(fill)
        post { paint(animate = false) }
    }

    private fun paint(animate: Boolean) {
        val w = width
        if (w == 0) { post { paint(animate) }; return }
        val target = (w * progress / max.toFloat()).toInt()
            .coerceAtLeast(if (progress > 0) context.dp(6) else 0)
        val lp = fill.layoutParams
        animator?.cancel()
        if (animate && lp.width != target &&
            kotlin.math.abs(target - lp.width) > context.dp(24)
        ) {
            val start = lp.width
            animator = android.animation.ValueAnimator.ofInt(start, target).apply {
                duration = 300
                interpolator = DecelerateInterpolator()
                addUpdateListener {
                    lp.width = it.animatedValue as Int
                    fill.layoutParams = lp
                }
                start()
            }
        } else {
            lp.width = target
            fill.layoutParams = lp
        }
    }
}

/**
 * Grid 30 hari Ramadhan dalam kartu: tile rounded halus (bukan lingkaran
 * oval besar), legend selesai/belum + hitungan, ketuk untuk menandai.
 */
class NoorDayGrid(
    ctx: Context,
    private val isDone: (Int) -> Boolean,
    private val today: Int = 0,
    private val onToggle: (Int) -> Unit
) : LinearLayout(ctx) {

    init {
        orientation = VERTICAL
        background = ctx.noorBg(R.color.surface, 24, R.color.hairline)
        setPadding(ctx.dp(14), ctx.dp(14), ctx.dp(14), ctx.dp(8))
        layoutParams = LayoutParams(-1, -2).apply { bottomMargin = ctx.dp(6) }
        render()
    }

    private fun legendDot(ctx: Context, fill: Int, stroke: Int?): View = View(ctx).apply {
        background = ctx.noorBg(fill, 999, stroke)
        layoutParams = LayoutParams(ctx.dp(10), ctx.dp(10)).apply {
            rightMargin = ctx.dp(6)
        }
    }

    private fun legendText(ctx: Context, text: String, gold: Boolean = false) =
        TextView(ctx).apply {
            this.text = text; textSize = 12f
            fontFeatureSettings = "tnum"
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            setTextColor(ctx.color(if (gold) R.color.accent else R.color.muted))
        }

    fun render() {
        val ctx = context
        removeAllViews()
        val doneCount = (1..30).count { isDone(it) }
        // Legend + hitungan
        addView(LinearLayout(ctx).apply {
            orientation = HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            setPadding(ctx.dp(2), 0, ctx.dp(2), ctx.dp(12))
            addView(legendDot(ctx, R.color.accent, null))
            addView(legendText(ctx, "Selesai"))
            addView(View(ctx).apply {
                layoutParams = LayoutParams(ctx.dp(14), 1)
            })
            addView(legendDot(ctx, R.color.surface2, R.color.hairline))
            addView(legendText(ctx, "Belum"))
            addView(View(ctx).apply {
                layoutParams = LayoutParams(0, 1, 1f)
            })
            addView(legendText(ctx, "$doneCount / 30", gold = true))
        })
        for ((row, chunk) in (1..30).chunked(6).withIndex()) {
            addView(LinearLayout(ctx).apply {
                orientation = HORIZONTAL
                layoutParams = LayoutParams(-1, -2).apply {
                    bottomMargin = ctx.dp(if (row == 4) 6 else 7)
                }
                chunk.forEach { day ->
                    val done = isDone(day)
                    addView(FrameLayout(ctx).apply {
                        background = when {
                            done -> ctx.noorBg(R.color.accent, 14)
                            day == today -> ctx.noorBg(R.color.accent_soft, 14, R.color.accent, 2)
                            else -> ctx.noorBg(R.color.surface2, 14, R.color.hairline)
                        }
                        isClickable = true; isFocusable = true; pressScale()
                        contentDescription = "Hari ke-$day" +
                            if (done) ", selesai" else ", belum"
                        layoutParams = LayoutParams(0, ctx.dp(46), 1f).apply {
                            setMargins(ctx.dp(3), 0, ctx.dp(3), 0)
                        }
                        if (done) addView(ImageView(ctx).apply {
                            setImageResource(R.drawable.ic_lucide_check)
                            setColorFilter(ctx.color(R.color.on_accent))
                            layoutParams = FrameLayout.LayoutParams(
                                ctx.dp(19), ctx.dp(19), Gravity.CENTER
                            )
                        }) else addView(TextView(ctx).apply {
                            text = "$day"; textSize = 14f; gravity = Gravity.CENTER
                            fontFeatureSettings = "tnum"
                            typeface = Typeface.create(
                                "sans-serif-medium", Typeface.NORMAL
                            )
                            setTextColor(ctx.color(R.color.muted))
                            layoutParams = FrameLayout.LayoutParams(
                                -1, -1, Gravity.CENTER
                            )
                        })
                        setOnClickListener {
                            onToggle(day)
                            render()
                        }
                    })
                }
            })
        }
    }
}

/** Pill statistik kecil: nilai besar + label, untuk ringkasan layar. */
class NoorStatPill(ctx: Context, value: String, label: String) : LinearLayout(ctx) {

    private val valueView: TextView
    var value: String
        get() = valueView.text.toString()
        set(v) { valueView.text = v }

    init {
        orientation = VERTICAL; gravity = Gravity.CENTER_HORIZONTAL
        background = ctx.noorBg(R.color.surface, 18, R.color.hairline)
        setPadding(ctx.dp(10), ctx.dp(12), ctx.dp(10), ctx.dp(12))
        layoutParams = LayoutParams(0, -2, 1f).apply {
            setMargins(ctx.dp(4), 0, ctx.dp(4), 0)
        }
        valueView = TextView(ctx).apply {
            text = value; textSize = 20f; gravity = Gravity.CENTER
            fontFeatureSettings = "tnum"
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            setTextColor(ctx.color(R.color.accent))
        }
        addView(valueView)
        addView(TextView(ctx).apply {
            text = label; textSize = 12f; gravity = Gravity.CENTER
            setTextColor(ctx.color(R.color.muted))
            layoutParams = LayoutParams(-1, -2).apply { topMargin = ctx.dp(3) }
        })
    }
}

/** Baris tiga pill statistik sejajar. */
fun Context.statRow(stats: List<Pair<String, String>>): LinearLayout =
    LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        layoutParams = LinearLayout.LayoutParams(-1, -2).apply {
            leftMargin = -dp(4); rightMargin = -dp(4); bottomMargin = dp(12)
        }
        stats.forEach { (value, label) -> addView(NoorStatPill(context, value, label)) }
    }

/** Format ukuran unduhan: "1,2 MB" / "340 KB" (koma desimal Indonesia). */
fun formatBytes(bytes: Long): String = when {
    bytes >= 1024 * 1024 -> "%.1f MB".format(bytes / 1048576.0).replace('.', ',')
    bytes >= 1024 -> "${bytes / 1024} KB"
    else -> "$bytes B"
}

/**
 * Status unduhan yang jelas & tidak hilang: persen besar bergerak real,
 * detail MB/ayat, bar, dan status selesai/gagal. Dipakai popup konten
 * offline + unduhan pembaruan.
 */
class NoorDownloadStatus(ctx: Context) : LinearLayout(ctx) {
    private val percentView = TextView(ctx)
    private val detailView = TextView(ctx)
    private val statusView = TextView(ctx)
    private val bar = NoorProgress(ctx, max = 1000)

    init {
        orientation = VERTICAL
        layoutParams = LayoutParams(-1, -2).apply { bottomMargin = ctx.dp(14) }
        percentView.apply {
            text = "0%"; textSize = 34f; fontFeatureSettings = "tnum"
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            setTextColor(ctx.color(R.color.accent))
        }
        detailView.apply {
            text = "Belum mulai"; textSize = 14f; fontFeatureSettings = "tnum"
            setTextColor(ctx.color(R.color.text))
            layoutParams = LayoutParams(-1, -2).apply {
                topMargin = ctx.dp(2); bottomMargin = ctx.dp(10)
            }
        }
        bar.layoutParams = LayoutParams(-1, ctx.dp(8))
        statusView.apply {
            text = ""; textSize = 13f; setLineSpacing(0f, 1.32f)
            setTextColor(ctx.color(R.color.muted))
            layoutParams = LayoutParams(-1, -2).apply { topMargin = ctx.dp(10) }
        }
        addView(percentView); addView(detailView); addView(bar); addView(statusView)
    }

    private fun paint(percent: Float, detail: String, status: String) {
        val pct = percent.coerceIn(0f, 100f)
        // Desimal 1 angka: 55/6.236 = 0,9% (bukan 0% bug integer).
        percentView.text = if (pct >= 100f) "100%"
            else "%.1f%%".format(pct).replace('.', ',')
        bar.progress = (pct * 10).toInt().coerceAtLeast(
            if (pct > 0f) 4 else 0)
        detailView.text = detail
        statusView.text = status
    }
    private fun paint(percent: Int, detail: String, status: String) =
        paint(percent.toFloat(), detail, status)

    /** Progres byte real: persen + "1,2 MB dari 3,8 MB". */
    fun showBytes(done: Long, total: Long, label: String) {
        if (total > 0) paint(
            done * 100f / total,
            "${formatBytes(done)} dari ${formatBytes(total)}", label
        ) else paint(0, "${formatBytes(done)} terunduh", label)
    }

    /** Progres hitungan real: persen + "1.240 dari 6.236 ayat". */
    fun showCount(done: Int, total: Int, unit: String, label: String) {
        val pct = if (total > 0) done * 100f / total else 0f
        val fmt = java.text.NumberFormat.getInstance(java.util.Locale("id", "ID"))
        paint(pct, "${fmt.format(done)} dari ${fmt.format(total)} $unit", label)
    }

    fun showPercent(percent: Int, detail: String, label: String) =
        paint(percent, detail, label)
    fun showPercent(percent: Float, detail: String, label: String) =
        paint(percent, detail, label)

    fun success(detail: String, label: String) {
        paint(100, detail, label)
        percentView.setTextColor(context.color(R.color.green))
    }

    fun failure(label: String) {
        statusView.text = label
        percentView.setTextColor(context.color(R.color.danger))
    }

    fun reset(label: String) {
        percentView.setTextColor(context.color(R.color.accent))
        paint(0, "Belum mulai", label)
    }
}

// ── Hasil kalkulator: baris detail terstruktur, stagger animasi ─────────
// Dipakai zakat/waris/fidyah/aqiqah: judul, baris label→nilai (nilai
// aksen tabular rata kanan), catatan kecil. Bukan teks blob polos.
fun Context.calcResultBox(): LinearLayout = LinearLayout(this).apply {
    orientation = LinearLayout.VERTICAL
    visibility = View.GONE
    layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(14) }
}

fun LinearLayout.showCalcResult(
    judul: String,
    rows: List<Pair<String, String>>,
    note: String? = null
) {
    val ctx = context
    removeAllViews()
    visibility = View.VISIBLE
    background = ctx.noorBg(R.color.accent_soft, 20, R.color.hairline)
    setPadding(ctx.dp(16), ctx.dp(14), ctx.dp(16), ctx.dp(14))
    addView(TextView(ctx).apply {
        text = judul.uppercase(); textSize = 11f; letterSpacing = 0.18f
        typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        setTextColor(ctx.color(R.color.accent))
        layoutParams = LinearLayout.LayoutParams(-1, -2)
            .apply { bottomMargin = ctx.dp(10) }
    })
    rows.forEachIndexed { i, (label, nilai) ->
        if (i > 0) addView(View(ctx).apply {
            setBackgroundColor(ctx.color(R.color.hairline))
            layoutParams = LinearLayout.LayoutParams(-1, 1)
                .apply { topMargin = ctx.dp(9); bottomMargin = ctx.dp(9) }
        })
        addView(LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            addView(TextView(ctx).apply {
                text = label; textSize = 14f; setLineSpacing(0f, 1.35f)
                setTextColor(ctx.color(R.color.muted))
                layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
            })
            addView(TextView(ctx).apply {
                text = nilai; textSize = 16f; gravity = Gravity.END
                fontFeatureSettings = "tnum"
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                setTextColor(ctx.color(R.color.text))
                layoutParams = LinearLayout.LayoutParams(-2, -2)
                    .apply { leftMargin = ctx.dp(12) }
            })
            alpha = 0f; translationY = ctx.dp(12).toFloat()
            animate().alpha(1f).translationY(0f)
                .setStartDelay(60L + i * 70L).setDuration(340)
                .setInterpolator(DecelerateInterpolator()).start()
        })
    }
    if (note != null) addView(TextView(ctx).apply {
        text = note; textSize = 12.5f; setLineSpacing(0f, 1.35f)
        setTextColor(ctx.color(R.color.muted))
        layoutParams = LinearLayout.LayoutParams(-1, -2)
            .apply { topMargin = ctx.dp(12) }
        alpha = 0f
        animate().alpha(1f).setStartDelay(60L + rows.size * 70L)
            .setDuration(340).start()
    })
    alpha = 0f; scaleX = 0.98f; scaleY = 0.98f
    animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(320)
        .setInterpolator(OvershootInterpolator(1.4f)).start()
}
