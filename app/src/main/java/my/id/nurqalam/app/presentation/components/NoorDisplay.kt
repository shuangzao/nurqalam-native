package my.id.nurqalam.app.presentation.components

import android.content.Context
import android.util.AttributeSet
import android.view.LayoutInflater
import android.view.View
import android.view.animation.DecelerateInterpolator
import android.view.animation.OvershootInterpolator
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import my.id.nurqalam.app.R
import my.id.nurqalam.app.presentation.color
import my.id.nurqalam.app.presentation.dp
import my.id.nurqalam.app.presentation.pressScale

// ── Komponen tampil custom NurQalam "Noor" ───────────────────────────────
// Terpisah & reusable: progress bar, grid 30 hari, pill statistik.
// Struktur visual di res/layout/noor_*.xml; Kotlin hanya inflate,
// binding, state, dan animasi.

/** Progress bar tipis custom dengan animasi lebar (bukan Material). */
class NoorProgress(ctx: Context, max: Int = 100) : FrameLayout(ctx) {

    constructor(ctx: Context, attrs: AttributeSet?) : this(ctx, 100)

    private val fill: View
    private var animator: android.animation.ValueAnimator? = null
    var max: Int = max
        set(v) { field = v.coerceAtLeast(1); paint(animate = false) }
    var progress: Int = 0
        set(v) { field = v.coerceIn(0, max); paint(animate = true) }

    init {
        background = ctx.noorBg(0x2EFFFFFF, 999) // track tembus: nyambung bg emerald/gelap
        layoutParams = LinearLayout.LayoutParams(-1, ctx.dp(6))
        LayoutInflater.from(ctx).inflate(R.layout.noor_progress, this, true)
        fill = findViewById<View>(R.id.noor_progress_fill).apply {
            background = ctx.noorBg(R.color.accent, 999)
        }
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

    fun render() {
        val ctx = context
        val inflater = LayoutInflater.from(ctx)
        removeAllViews()
        val doneCount = (1..30).count { isDone(it) }
        // Legend + hitungan
        val legend = inflater.inflate(R.layout.noor_day_grid_legend, this, false)
        legend.findViewById<View>(R.id.noor_day_legend_done_dot).background =
            ctx.noorBg(R.color.accent, 999)
        legend.findViewById<View>(R.id.noor_day_legend_todo_dot).background =
            ctx.noorBg(R.color.surface2, 999, R.color.hairline)
        legend.findViewById<TextView>(R.id.noor_day_legend_count).text =
            "$doneCount / 30"
        addView(legend)
        for ((row, chunk) in (1..30).chunked(6).withIndex()) {
            val rowView = inflater.inflate(
                R.layout.noor_day_grid_row, this, false) as LinearLayout
            rowView.layoutParams = LayoutParams(-1, -2).apply {
                bottomMargin = ctx.dp(if (row == 4) 6 else 7)
            }
            chunk.forEach { day ->
                val done = isDone(day)
                val tile = inflater.inflate(
                    R.layout.noor_day_tile, rowView, false) as FrameLayout
                tile.background = when {
                    done -> ctx.noorBg(R.color.accent, 14)
                    day == today -> ctx.noorBg(R.color.accent_soft, 14, R.color.accent, 2)
                    else -> ctx.noorBg(R.color.surface2, 14, R.color.hairline)
                }
                tile.pressScale()
                tile.contentDescription = "Hari ke-$day" +
                    if (done) ", selesai" else ", belum"
                tile.findViewById<ImageView>(R.id.noor_day_tile_check).visibility =
                    if (done) View.VISIBLE else View.GONE
                tile.findViewById<TextView>(R.id.noor_day_tile_number).apply {
                    text = "$day"
                    visibility = if (done) View.GONE else View.VISIBLE
                }
                tile.setOnClickListener {
                    onToggle(day)
                    render()
                }
                rowView.addView(tile)
            }
            addView(rowView)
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
        orientation = VERTICAL; gravity = android.view.Gravity.CENTER_HORIZONTAL
        background = ctx.noorBg(R.color.surface, 18, R.color.hairline)
        setPadding(ctx.dp(10), ctx.dp(12), ctx.dp(10), ctx.dp(12))
        layoutParams = LayoutParams(0, -2, 1f).apply {
            setMargins(ctx.dp(4), 0, ctx.dp(4), 0)
        }
        LayoutInflater.from(ctx).inflate(R.layout.noor_stat_pill, this, true)
        valueView = findViewById<TextView>(R.id.noor_stat_value).apply {
            text = value
        }
        findViewById<TextView>(R.id.noor_stat_label).text = label
    }
}

/** Baris tiga pill statistik sejajar. */
fun Context.statRow(stats: List<Pair<String, String>>): LinearLayout {
    val row = LayoutInflater.from(this)
        .inflate(R.layout.noor_stat_row, null, false) as LinearLayout
    // layoutParams root hilang saat inflate tanpa parent: pasang ulang persis.
    row.layoutParams = LinearLayout.LayoutParams(-1, -2).apply {
        leftMargin = -dp(4); rightMargin = -dp(4); bottomMargin = dp(12)
    }
    stats.forEach { (value, label) -> row.addView(NoorStatPill(this, value, label)) }
    return row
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
    private val percentView: TextView
    private val detailView: TextView
    private val statusView: TextView
    private val bar: NoorProgress

    init {
        orientation = VERTICAL
        layoutParams = LayoutParams(-1, -2).apply { bottomMargin = ctx.dp(14) }
        LayoutInflater.from(ctx).inflate(R.layout.noor_download_status, this, true)
        percentView = findViewById(R.id.noor_download_percent)
        detailView = findViewById(R.id.noor_download_detail)
        statusView = findViewById(R.id.noor_download_status_text)
        bar = findViewById<NoorProgress>(R.id.noor_download_bar).apply {
            max = 1000
            layoutParams = LayoutParams(-1, ctx.dp(8))
        }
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
fun Context.calcResultBox(): LinearLayout {
    val box = LayoutInflater.from(this)
        .inflate(R.layout.noor_calc_result, null, false) as LinearLayout
    box.layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(14) }
    return box
}

fun LinearLayout.showCalcResult(
    judul: String,
    rows: List<Pair<String, String>>,
    note: String? = null
) {
    val ctx = context
    val inflater = LayoutInflater.from(ctx)
    removeAllViews()
    visibility = View.VISIBLE
    background = ctx.noorBg(R.color.accent_soft, 20, R.color.hairline)
    setPadding(ctx.dp(16), ctx.dp(14), ctx.dp(16), ctx.dp(14))
    addView(inflater.inflate(R.layout.noor_calc_title, this, false).apply {
        (this as TextView).text = judul.uppercase()
    })
    rows.forEachIndexed { i, (label, nilai) ->
        if (i > 0) addView(
            inflater.inflate(R.layout.noor_calc_divider, this, false))
        val row = inflater.inflate(R.layout.noor_calc_row, this, false)
        row.findViewById<TextView>(R.id.noor_calc_row_label).text = label
        row.findViewById<TextView>(R.id.noor_calc_row_value).text = nilai
        addView(row.apply {
            alpha = 0f; translationY = ctx.dp(12).toFloat()
            animate().alpha(1f).translationY(0f)
                .setStartDelay(60L + i * 70L).setDuration(340)
                .setInterpolator(DecelerateInterpolator()).start()
        })
    }
    if (note != null) addView(
        inflater.inflate(R.layout.noor_calc_note, this, false).apply {
            (this as TextView).text = note
            alpha = 0f
            animate().alpha(1f).setStartDelay(60L + rows.size * 70L)
                .setDuration(340).start()
        })
    alpha = 0f; scaleX = 0.98f; scaleY = 0.98f
    animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(320)
        .setInterpolator(OvershootInterpolator(1.4f)).start()
}
