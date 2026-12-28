package my.id.nurqalam.app.presentation

import android.content.Context
import android.graphics.Typeface
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.ContextCompat
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.button.MaterialButton
import com.google.android.material.card.MaterialCardView
import com.google.android.material.chip.Chip
import com.google.android.material.chip.ChipGroup
import com.google.android.material.search.SearchBar
import com.google.android.material.snackbar.Snackbar
import my.id.nurqalam.app.R

fun Context.dp(v: Int) = (v * resources.displayMetrics.density).toInt()

fun Context.title(text: String, size: Float = 26f): TextView = TextView(this).apply {
    this.text = text; textSize = size; setTextColor(ContextCompat.getColor(context, R.color.text))
    typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
    letterSpacing = -0.01f
    layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(4) }
}
fun Context.sub(text: String): TextView = TextView(this).apply {
    this.text = text; textSize = 14f; setTextColor(ContextCompat.getColor(context, R.color.muted))
    setLineSpacing(0f, 1.35f)
    layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(16) }
}

class M3Card(ctx: Context) : MaterialCardView(ctx) {
    val inner = LinearLayout(ctx).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(ctx.dp(18), ctx.dp(16), ctx.dp(18), ctx.dp(16))
    }
    var orientation: Int
        get() = inner.orientation
        set(v) { inner.orientation = v }
    var gravity: Int
        get() = inner.gravity
        set(v) { inner.gravity = v }
    init {
        radius = ctx.dp(20).toFloat()
        cardElevation = 0f
        strokeWidth = ctx.dp(1)
        strokeColor = ContextCompat.getColor(ctx, R.color.hairline)
        setCardBackgroundColor(ContextCompat.getColor(ctx, R.color.surface))
        rippleColor = android.content.res.ColorStateList.valueOf(
            ContextCompat.getColor(ctx, R.color.surface2))
        layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = ctx.dp(12) }
        alpha = 0f; translationY = ctx.dp(14).toFloat()
        super.addView(inner, android.widget.FrameLayout.LayoutParams(-1, -2))
        post { animate().alpha(1f).translationY(0f).setDuration(280)
            .setInterpolator(android.view.animation.DecelerateInterpolator()).start() }
    }
    override fun addView(child: View) { inner.addView(child) }
    override fun addView(child: View, params: ViewGroup.LayoutParams) { inner.addView(child, params) }
}

fun Context.card(): M3Card = M3Card(this)

fun View.pressScale() {
    setOnTouchListener { v, e ->
        when (e.actionMasked) {
            android.view.MotionEvent.ACTION_DOWN ->
                v.animate().scaleX(0.97f).scaleY(0.97f).setDuration(90).start()
            android.view.MotionEvent.ACTION_UP, android.view.MotionEvent.ACTION_CANCEL ->
                v.animate().scaleX(1f).scaleY(1f).setDuration(140).start()
        }
        false
    }
}

fun Context.sectionHeader(text: String, desc: String? = null): LinearLayout =
    LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(18); bottomMargin = dp(10) }
        addView(TextView(context).apply {
            this.text = text; textSize = 19f
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            setTextColor(ContextCompat.getColor(context, R.color.text))
        })
        if (desc != null) addView(TextView(context).apply {
            this.text = desc; textSize = 13f
            setTextColor(ContextCompat.getColor(context, R.color.muted))
        })
    }

data class Feature(val icon: Int, val label: String, val onClick: () -> Unit)

fun Context.featureGrid(features: List<Feature>): LinearLayout =
    LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        features.chunked(4).forEach { chunk ->
            addView(LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(8) }
                chunk.forEach { f ->
                    addView(MaterialCardView(context).apply {
                        radius = dp(18).toFloat(); cardElevation = 0f
                        strokeWidth = dp(1)
                        strokeColor = ContextCompat.getColor(context, R.color.hairline)
                        setCardBackgroundColor(ContextCompat.getColor(context, R.color.surface))
                        isClickable = true; isFocusable = true
                        pressScale(); setOnClickListener { f.onClick() }
                        layoutParams = LinearLayout.LayoutParams(0, dp(104), 1f).apply {
                            setMargins(dp(4), 0, dp(4), 0)
                        }
                        addView(LinearLayout(context).apply {
                            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER
                            setPadding(dp(6), dp(10), dp(6), dp(8))
                            addView(ImageView(context).apply {
                                setImageResource(f.icon)
                                scaleType = ImageView.ScaleType.FIT_CENTER
                                layoutParams = LinearLayout.LayoutParams(dp(48), dp(48))
                            })
                            addView(TextView(context).apply {
                                text = f.label; textSize = 12f; gravity = Gravity.CENTER
                                maxLines = 2; ellipsize = android.text.TextUtils.TruncateAt.END
                                setTextColor(ContextCompat.getColor(context, R.color.text))
                                layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(6) }
                            })
                        }, android.widget.FrameLayout.LayoutParams(-1, -1))
                    })
                }
                repeat(4 - chunk.size) {
                    addView(View(context).apply {
                        layoutParams = LinearLayout.LayoutParams(0, dp(104), 1f).apply {
                            setMargins(dp(4), 0, dp(4), 0)
                        }
                    })
                }
            })
        }
    }

fun Context.chipRow(labels: List<String>, selected: Int = 0, onPick: (Int) -> Unit): ChipGroup =
    ChipGroup(this).apply {
        isSingleSelection = true; isSelectionRequired = true
        chipSpacingHorizontal = dp(8)
        layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(12) }
        labels.forEachIndexed { i, label ->
            addView(Chip(context).apply {
                text = label; isCheckable = true; isChecked = i == selected
                setOnClickListener { onPick(i) }
            })
        }
    }

fun Context.searchBar(hint: String): SearchBar = SearchBar(this, null, R.style.Widget_NurQalam_SearchBar).apply {
    this.hint = hint
    layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(14) }
}

fun Context.materialButton(text: String, onClick: () -> Unit): MaterialButton =
    MaterialButton(this).apply {
        this.text = text; setOnClickListener { onClick() }
        layoutParams = LinearLayout.LayoutParams(-1, dp(52)).apply { bottomMargin = dp(12) }
    }

fun View.snack(text: String) = Snackbar.make(this, text, Snackbar.LENGTH_SHORT).show()

fun Context.bottomSheet(title: String, body: String) {
    val sheet = BottomSheetDialog(this)
    val content = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(24), dp(12), dp(24), dp(32))
        addView(View(context).apply {
            setBackgroundColor(ContextCompat.getColor(context, R.color.hairline))
            layoutParams = LinearLayout.LayoutParams(dp(36), dp(4)).apply {
                gravity = Gravity.CENTER_HORIZONTAL; bottomMargin = dp(18)
            }
        })
        addView(title(title, 21f))
        addView(sub(body))
        addView(materialButton("Tutup") { sheet.dismiss() })
    }
    sheet.setContentView(content)
    sheet.show()
}

fun Context.row(left: String, right: String, bold: Boolean = false): LinearLayout =
    LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
        setPadding(0, dp(10), 0, dp(10))
        addView(TextView(context).apply {
            text = left; textSize = 16f
            setTextColor(ContextCompat.getColor(context, if (bold) R.color.accent else R.color.text))
            if (bold) typeface = Typeface.DEFAULT_BOLD
            layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
        })
        addView(TextView(context).apply {
            text = right; textSize = 16f; gravity = Gravity.END
            setTextColor(ContextCompat.getColor(context, if (bold) R.color.accent else R.color.text))
            if (bold) typeface = Typeface.DEFAULT_BOLD
            fontFeatureSettings = "tnum"
        })
    }
fun Context.hairline(): View = View(this).apply {
    setBackgroundColor(ContextCompat.getColor(context, R.color.hairline))
    layoutParams = LinearLayout.LayoutParams(-1, 1)
}
fun Context.skeleton(heightDp: Int = 72): View = View(this).apply {
    setBackgroundResource(R.drawable.bg_skeleton)
    layoutParams = LinearLayout.LayoutParams(-1, dp(heightDp)).apply { bottomMargin = dp(12) }
    alpha = 0.6f
    animate().alpha(1f).setDuration(700).withEndAction {
        animate().alpha(0.6f).setDuration(700).start()
    }.start()
}
fun ViewGroup.clear() = removeAllViews()
fun rupiah(v: Long): String = "Rp" + "%,d".format(v).replace(',', '.')

fun Context.heroIcon(resId: Int, sizeDp: Int = 72): ImageView =
    ImageView(this).apply {
        setImageResource(resId)
        layoutParams = LinearLayout.LayoutParams(dp(sizeDp), dp(sizeDp)).apply { bottomMargin = dp(10) }
        scaleType = ImageView.ScaleType.FIT_CENTER
    }
