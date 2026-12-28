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
