package my.id.nurqalam.app.presentation.components

import android.content.Context
import android.graphics.Typeface
import android.view.Gravity
import android.view.View
import android.view.animation.DecelerateInterpolator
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

/** Progress bar tipis custom dengan animasi lebar (bukan Material). */
class NoorProgress(ctx: Context, max: Int = 100) : FrameLayout(ctx) {

    private val fill: View
    var max: Int = max
        set(v) { field = v.coerceAtLeast(1); paint(animate = false) }
    var progress: Int = 0
        set(v) { field = v.coerceIn(0, max); paint(animate = true) }

    init {
        background = ctx.noorBg(R.color.surface2, 999)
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
        if (animate && lp.width != target) {
            val start = lp.width
            fill.animate().cancel()
            android.animation.ValueAnimator.ofInt(start, target).apply {
                duration = 450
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
 * Grid 30 hari Ramadhan: lingkaran hari, ketuk untuk menandai.
 * Selesai = emas + centang, belum = surface gelap + nomor.
 */
class NoorDayGrid(
    ctx: Context,
    private val isDone: (Int) -> Boolean,
    private val onToggle: (Int) -> Unit
) : LinearLayout(ctx) {

    init {
        orientation = VERTICAL
        layoutParams = LayoutParams(-1, -2)
        render()
    }

    fun render() {
        val ctx = context
        removeAllViews()
        for (chunk in (1..30).chunked(6)) {
            addView(LinearLayout(ctx).apply {
                orientation = HORIZONTAL
                layoutParams = LayoutParams(-1, -2).apply {
                    bottomMargin = ctx.dp(10)
                }
                chunk.forEach { day ->
                    val done = isDone(day)
                    addView(FrameLayout(ctx).apply {
                        background = if (done)
                            ctx.noorBg(R.color.accent, 999)
                        else
                            ctx.noorBg(R.color.surface2, 999, R.color.hairline)
                        isClickable = true; isFocusable = true; pressScale()
                        contentDescription = "Hari ke-$day" +
                            if (done) ", selesai" else ", belum"
                        layoutParams = LayoutParams(0, ctx.dp(52), 1f).apply {
                            setMargins(ctx.dp(4), 0, ctx.dp(4), 0)
                        }
                        if (done) addView(ImageView(ctx).apply {
                            setImageResource(R.drawable.ic_lucide_check)
                            setColorFilter(ctx.color(R.color.on_accent))
                            layoutParams = FrameLayout.LayoutParams(
                                ctx.dp(22), ctx.dp(22), Gravity.CENTER
                            )
                        }) else addView(TextView(ctx).apply {
                            text = "$day"; textSize = 16f; gravity = Gravity.CENTER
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
        background = ctx.noorBg(R.color.surface, 20, R.color.hairline)
        setPadding(ctx.dp(12), ctx.dp(14), ctx.dp(12), ctx.dp(14))
        layoutParams = LayoutParams(0, -2, 1f).apply {
            setMargins(ctx.dp(4), 0, ctx.dp(4), 0)
        }
        valueView = TextView(ctx).apply {
            text = value; textSize = 22f; gravity = Gravity.CENTER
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
            leftMargin = -dp(4); rightMargin = -dp(4); bottomMargin = dp(14)
        }
        stats.forEach { (value, label) -> addView(NoorStatPill(context, value, label)) }
    }
