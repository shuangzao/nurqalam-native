package my.id.nurqalam.app.presentation.components

import android.content.Context
import android.graphics.Typeface
import android.view.Gravity
import android.view.View
import android.view.animation.OvershootInterpolator
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.graphics.drawable.GradientDrawable
import android.graphics.Color
import my.id.nurqalam.app.R
import my.id.nurqalam.app.presentation.color
import my.id.nurqalam.app.presentation.dp
import my.id.nurqalam.app.presentation.pressScale

/** Pilihan tampilan tersimpan per fitur. */
fun Context.viewModeGrid(key: String, defaultGrid: Boolean = false): Boolean =
    getSharedPreferences("nurqalam", Context.MODE_PRIVATE)
        .getBoolean("viewmode_$key", defaultGrid)

/**
 * Toggle Daftar/Grid segmented sliding compact.
 * Pilihan disimpan; indikator pill putih meluncur spring.
 */
class NoorViewModeToggle(
    ctx: Context,
    private val key: String,
    defaultGrid: Boolean = false,
    private val onChange: (grid: Boolean) -> Unit
) : FrameLayout(ctx) {

    var grid: Boolean = ctx.viewModeGrid(key, defaultGrid)
        private set

    private val indicator = View(ctx)
    private val labels = mutableListOf<Pair<ImageView, TextView>>()

    init {
        background = ctx.noorBg(R.color.surface, 16, R.color.hairline)
        layoutParams = LinearLayout.LayoutParams(ctx.dp(184), ctx.dp(46)).apply {
            gravity = Gravity.END
            topMargin = ctx.dp(4); bottomMargin = ctx.dp(10)
        }
        indicator.background = ctx.noorBg(R.color.pill, 12)
        addView(indicator, LayoutParams(0, -1).apply {
            setMargins(ctx.dp(4), ctx.dp(4), ctx.dp(4), ctx.dp(4))
        })
        val row = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            elevation = ctx.dp(1).toFloat()
        }
        addView(row, LayoutParams(-1, -1))
        listOf(
            R.drawable.ic_lucide_list to "Daftar",
            R.drawable.ic_lucide_layout_grid to "Grid"
        ).forEachIndexed { i, (icon, label) ->
            val seg = LinearLayout(ctx).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER
                isClickable = true; isFocusable = true; pressScale()
                contentDescription = "Tampilan $label"
                layoutParams = LinearLayout.LayoutParams(0, -1, 1f)
                setOnClickListener {
                    val wantGrid = i == 1
                    if (grid != wantGrid) {
                        grid = wantGrid
                        ctx.getSharedPreferences("nurqalam", Context.MODE_PRIVATE)
                            .edit().putBoolean("viewmode_$key", grid).apply()
                        paint(animate = true)
                        onChange(grid)
                    }
                }
            }
            val iconView = ImageView(ctx).apply {
                setImageResource(icon)
                layoutParams = LinearLayout.LayoutParams(ctx.dp(17), ctx.dp(17)).apply {
                    rightMargin = ctx.dp(6)
                }
            }
            val textView = TextView(ctx).apply {
                text = label; textSize = 13.5f
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                includeFontPadding = false
            }
            seg.addView(iconView); seg.addView(textView)
            labels += iconView to textView
            row.addView(seg)
        }
        post { paint(animate = false) }
    }

    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) {
        super.onSizeChanged(w, h, ow, oh)
        post { paint(animate = false) }
    }

    private fun paint(animate: Boolean) {
        val ctx = context
        labels.forEachIndexed { i, (icon, text) ->
            val active = (i == 1) == grid
            val color = ctx.color(if (active) R.color.on_pill else R.color.muted)
            icon.setColorFilter(color); text.setTextColor(color)
        }
        if (width == 0) return
        val segW = (width - ctx.dp(8)) / 2
        val lp = indicator.layoutParams as LayoutParams
        lp.width = segW; indicator.layoutParams = lp
        val targetX = if (grid) segW.toFloat() else 0f
        if (animate) {
            indicator.animate().translationX(targetX).setDuration(340)
                .setInterpolator(OvershootInterpolator(0.9f)).start()
        } else indicator.translationX = targetX
    }
}

/**
 * Masonry/staggered: kolom vertikal, tinggi mengikuti isi.
 * Item panjang dipotong elegan (maks 330dp) dengan fade di bawah;
 * klik tetap membuka detail. Distribusi ke kolom terpendek (ukur nyata).
 */
fun LinearLayout.addGridRows(views: List<View>, columns: Int = 2, gapDp: Int = 10) {
    val ctx = context
    val row = LinearLayout(ctx).apply {
        orientation = LinearLayout.HORIZONTAL
        layoutParams = LinearLayout.LayoutParams(-1, -2)
    }
    val cols = (0 until columns).map { i ->
        LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, -2, 1f).apply {
                if (i < columns - 1) rightMargin = ctx.dp(gapDp)
            }
        }.also { row.addView(it) }
    }
    val heights = IntArray(columns)
    val screenW = ctx.resources.displayMetrics.widthPixels
    val colW = (screenW - ctx.dp(32 + gapDp * (columns - 1))) / columns
    val maxH = ctx.dp(330)
    views.forEach { view ->
        (view.parent as? android.view.ViewGroup)?.removeView(view)
        view.measure(
            View.MeasureSpec.makeMeasureSpec(colW, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED))
        val measured = view.measuredHeight
        val target = heights.indices.minByOrNull { heights[it] } ?: 0
        val item: View = if (measured > maxH) {
            // Preview terpotong + fade elegan; klik diteruskan ke kartu.
            FrameLayout(ctx).apply {
                clipChildren = true; clipToPadding = true
                view.layoutParams = FrameLayout.LayoutParams(-1, measured)
                addView(view)
                addView(View(ctx).apply {
                    background = GradientDrawable(
                        GradientDrawable.Orientation.TOP_BOTTOM,
                        intArrayOf(Color.TRANSPARENT,
                            ctx.color(R.color.bg)))
                    layoutParams = FrameLayout.LayoutParams(-1, ctx.dp(72))
                        .apply { gravity = Gravity.BOTTOM }
                    isClickable = false; isFocusable = false
                })
                layoutParams = LinearLayout.LayoutParams(-1, maxH)
                    .apply { bottomMargin = ctx.dp(gapDp) }
            }
        } else {
            view.layoutParams = LinearLayout.LayoutParams(-1, -2)
                .apply { bottomMargin = ctx.dp(gapDp) }
            view
        }
        cols[target].addView(item)
        heights[target] += minOf(measured, maxH) + ctx.dp(gapDp)
    }
    addView(row)
}

/** Fade+geser halus saat layout daftar/grid berganti. */
fun View.animateLayoutSwap() {
    alpha = 0f; translationY = context.dp(8).toFloat()
    animate().alpha(1f).translationY(0f).setDuration(280)
        .setInterpolator(android.view.animation.DecelerateInterpolator()).start()
}
