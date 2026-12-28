package my.id.nurqalam.app.presentation

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.text.InputType
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.animation.DecelerateInterpolator
import android.widget.EditText
import android.widget.FrameLayout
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

// ── NurQalam design system v2 "Noor" ─────────────────────────────────────
// Threads-dark canvas, emerald hero, gold accent. No stock Material look:
// every component below is customised (shape, type, spacing, motion).

fun Context.dp(v: Int) = (v * resources.displayMetrics.density).toInt()
fun Context.color(id: Int) = ContextCompat.getColor(this, id)

private var stagger = 0
fun View.riseIn() {
    val delay = (stagger++ % 8) * 45L
    alpha = 0f; translationY = context.dp(16).toFloat()
    post {
        animate().alpha(1f).translationY(0f).setStartDelay(delay)
            .setDuration(380).setInterpolator(DecelerateInterpolator()).start()
    }
}

fun View.pressScale() {
    setOnTouchListener { v, e ->
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN ->
                v.animate().scaleX(0.965f).scaleY(0.965f).setDuration(90).start()
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL ->
                v.animate().scaleX(1f).scaleY(1f).setDuration(160)
                    .setInterpolator(DecelerateInterpolator()).start()
        }
        false
    }
}

// ── Typography ────────────────────────────────────────────────────────────
fun Context.eyebrow(text: String): TextView = TextView(this).apply {
    this.text = text.uppercase(); textSize = 11f; letterSpacing = 0.18f
    typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
    setTextColor(color(R.color.accent))
    layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(6) }
}

fun Context.title(text: String, size: Float = 30f): TextView = TextView(this).apply {
    this.text = text; textSize = size; letterSpacing = -0.02f
    typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
    setTextColor(color(R.color.text)); setLineSpacing(0f, 1.12f)
    layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(4) }
}

fun Context.sub(text: String): TextView = TextView(this).apply {
    this.text = text; textSize = 14f; setLineSpacing(0f, 1.45f)
    setTextColor(color(R.color.muted))
    layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(16) }
}

fun Context.bodyText(text: String, size: Float = 15f): TextView = TextView(this).apply {
    this.text = text; textSize = size; setLineSpacing(0f, 1.5f)
    setTextColor(color(R.color.text))
}

fun Context.arabText(text: String, size: Float = 28f): TextView = TextView(this).apply {
    this.text = text; textSize = size; gravity = Gravity.END
    setLineSpacing(0f, 1.85f); setTextColor(color(R.color.text))
    layoutParams = LinearLayout.LayoutParams(-1, -2).apply {
        topMargin = dp(10); bottomMargin = dp(10)
    }
}

// ── Page header: eyebrow + big title + 3D icon in gold circle ────────────
fun Context.pageHeader(eyebrowText: String, titleText: String, subText: String? = null, icon: Int? = null): LinearLayout =
    LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
        layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(20) }
        addView(LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
            addView(eyebrow(eyebrowText))
            addView(title(titleText, 32f).apply {
                maxLines = 2; ellipsize = android.text.TextUtils.TruncateAt.END
                layoutParams = LinearLayout.LayoutParams(-1, -2)
            })
            if (subText != null) addView(TextView(context).apply {
                text = subText; textSize = 14f; setTextColor(color(R.color.muted))
                setLineSpacing(0f, 1.4f)
                layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(4) }
            })
        })
        if (icon != null) addView(FrameLayout(context).apply {
            setBackgroundResource(R.drawable.bg_circle_gold)
            layoutParams = LinearLayout.LayoutParams(dp(62), dp(62)).apply { leftMargin = dp(14) }
            addView(ImageView(context).apply {
                setImageResource(icon); scaleType = ImageView.ScaleType.FIT_CENTER
                layoutParams = FrameLayout.LayoutParams(dp(46), dp(46), Gravity.CENTER)
            })
        })
        riseIn()
    }

// Circular back button bar for pushed screens.
fun Context.backBar(label: String, onBack: () -> Unit): LinearLayout =
    LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
        layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(18) }
        addView(FrameLayout(context).apply {
            setBackgroundResource(R.drawable.bg_circle)
            isClickable = true; isFocusable = true; pressScale()
            contentDescription = "Kembali"
            setOnClickListener { onBack() }
            layoutParams = LinearLayout.LayoutParams(dp(44), dp(44))
            addView(ImageView(context).apply {
                setImageResource(R.drawable.ic_lucide_chevron_left)
                setColorFilter(color(R.color.text))
                layoutParams = FrameLayout.LayoutParams(dp(22), dp(22), Gravity.CENTER)
            })
        })
        addView(TextView(context).apply {
            text = label.uppercase(); textSize = 12f; letterSpacing = 0.14f
            maxLines = 1; ellipsize = android.text.TextUtils.TruncateAt.END
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            setTextColor(color(R.color.muted))
            layoutParams = LinearLayout.LayoutParams(-2, -2).apply { leftMargin = dp(14) }
        })
    }

// ── Cards ─────────────────────────────────────────────────────────────────
class M3Card(ctx: Context) : MaterialCardView(ctx) {
    val inner = LinearLayout(ctx).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(ctx.dp(20), ctx.dp(18), ctx.dp(20), ctx.dp(18))
    }
    var orientation: Int
        get() = inner.orientation
        set(v) { inner.orientation = v }
    var gravity: Int
        get() = inner.gravity
        set(v) { inner.gravity = v }

    init {
        radius = ctx.dp(24).toFloat()
        cardElevation = 0f
        strokeWidth = ctx.dp(1)
        strokeColor = ctx.color(R.color.hairline)
        setCardBackgroundColor(ctx.color(R.color.surface))
        rippleColor = android.content.res.ColorStateList.valueOf(ctx.color(R.color.surface2))
        layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = ctx.dp(14) }
        super.addView(inner, FrameLayout.LayoutParams(-1, -2))
        riseIn()
    }

    override fun addView(child: View) { inner.addView(child) }
    override fun addView(child: View, params: ViewGroup.LayoutParams) { inner.addView(child, params) }
}

fun Context.card(): M3Card = M3Card(this)

// Emerald gradient hero card (prayer / ramadhan).
fun Context.heroCard(): M3Card = M3Card(this).apply {
    setCardBackgroundColor(android.graphics.Color.TRANSPARENT)
    strokeColor = color(R.color.emerald)
    inner.background = ContextCompat.getDrawable(context, R.drawable.bg_hero)
    inner.setPadding(dp(22), dp(22), dp(22), dp(20))
}

// ── Section header with gold rule ─────────────────────────────────────────
fun Context.sectionHeader(text: String, desc: String? = null): LinearLayout =
    LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        layoutParams = LinearLayout.LayoutParams(-1, -2).apply {
            topMargin = dp(26); bottomMargin = dp(14)
        }
        addView(LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            addView(View(context).apply {
                setBackgroundColor(color(R.color.accent))
                layoutParams = LinearLayout.LayoutParams(dp(18), dp(2)).apply { rightMargin = dp(10) }
            })
            addView(TextView(context).apply {
                this.text = text; textSize = 20f; letterSpacing = -0.01f
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                setTextColor(color(R.color.text))
            })
        })
        if (desc != null) addView(TextView(context).apply {
            this.text = desc; textSize = 13f; setTextColor(color(R.color.muted))
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(4) }
        })
        riseIn()
    }

// ── Feature grid: borderless, 3D icon in soft circle ─────────────────────
data class Feature(val icon: Int, val label: String, val onClick: () -> Unit)

fun Context.featureGrid(features: List<Feature>): LinearLayout =
    LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        features.chunked(4).forEach { chunk ->
            addView(LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(18) }
                chunk.forEach { f ->
                    addView(LinearLayout(context).apply {
                        orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL
                        isClickable = true; isFocusable = true; pressScale()
                        setOnClickListener { f.onClick() }
                        layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
                        minimumHeight = dp(104)
                        contentDescription = f.label
                        addView(FrameLayout(context).apply {
                            setBackgroundResource(R.drawable.bg_circle)
                            layoutParams = LinearLayout.LayoutParams(dp(62), dp(62))
                            addView(ImageView(context).apply {
                                setImageResource(f.icon)
                                scaleType = ImageView.ScaleType.FIT_CENTER
                                layoutParams = FrameLayout.LayoutParams(dp(46), dp(46), Gravity.CENTER)
                            })
                        })
                        addView(TextView(context).apply {
                            text = f.label; textSize = 12f; gravity = Gravity.CENTER
                            minLines = 2; maxLines = 2; ellipsize = android.text.TextUtils.TruncateAt.END
                            setLineSpacing(0f, 1.15f)
                            setTextColor(color(R.color.text))
                            layoutParams = LinearLayout.LayoutParams(-1, -2).apply {
                                topMargin = dp(8); leftMargin = dp(2); rightMargin = dp(2)
                            }
                        })
                    })
                }
                repeat(4 - chunk.size) {
                    addView(View(context).apply {
                        layoutParams = LinearLayout.LayoutParams(0, maxOf(1, dp(1) / 2), 1f)
                    })
                }
            })
        }
        riseIn()
    }

// ── List row (Threads hairline style) ─────────────────────────────────────
fun Context.listRow(icon: Int?, judul: String, desc: String?, onClick: (() -> Unit)? = null): LinearLayout =
    LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
        setPadding(dp(2), dp(13), dp(2), dp(13))
        minimumHeight = dp(64)
        if (onClick != null) {
            isClickable = true; isFocusable = true; pressScale()
            foreground = ContextCompat.getDrawable(context, R.drawable.bg_nav_ripple)
            setOnClickListener { onClick() }
        }
        if (icon != null) addView(FrameLayout(context).apply {
            setBackgroundResource(R.drawable.bg_circle)
            layoutParams = LinearLayout.LayoutParams(dp(50), dp(50)).apply { rightMargin = dp(14) }
            addView(ImageView(context).apply {
                setImageResource(icon); scaleType = ImageView.ScaleType.FIT_CENTER
                layoutParams = FrameLayout.LayoutParams(dp(38), dp(38), Gravity.CENTER)
            })
        })
        addView(LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
            addView(TextView(context).apply {
                text = judul; textSize = 16f; maxLines = 2
                ellipsize = android.text.TextUtils.TruncateAt.END
                setLineSpacing(0f, 1.2f)
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                setTextColor(color(R.color.text))
            })
            if (desc != null) addView(TextView(context).apply {
                text = desc; textSize = 13f; setTextColor(color(R.color.muted))
                maxLines = 2; ellipsize = android.text.TextUtils.TruncateAt.END
                setLineSpacing(0f, 1.3f)
                layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(2) }
            })
        })
        if (onClick != null) addView(ImageView(context).apply {
            setImageResource(R.drawable.ic_lucide_chevron_right)
            setColorFilter(color(R.color.muted))
            layoutParams = LinearLayout.LayoutParams(dp(20), dp(20))
        })
    }

// ── Buttons / inputs / chips ──────────────────────────────────────────────
fun Context.primaryButton(text: String, onClick: () -> Unit): MaterialButton =
    MaterialButton(this).apply {
        this.text = text; textSize = 15f; letterSpacing = 0f; maxLines = 1
        ellipsize = android.text.TextUtils.TruncateAt.END
        typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        layoutParams = LinearLayout.LayoutParams(-1, dp(54)).apply { bottomMargin = dp(10) }
        pressScale(); setOnClickListener { onClick() }
    }

fun Context.tonalButton(text: String, onClick: () -> Unit): MaterialButton =
    MaterialButton(this).apply {
        this.text = text; textSize = 15f; letterSpacing = 0f; maxLines = 1
        ellipsize = android.text.TextUtils.TruncateAt.END
        typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        backgroundTintList = android.content.res.ColorStateList.valueOf(color(R.color.surface2))
        setTextColor(color(R.color.text))
        layoutParams = LinearLayout.LayoutParams(-1, dp(54)).apply { bottomMargin = dp(10) }
        pressScale(); setOnClickListener { onClick() }
    }

fun Context.materialButton(text: String, onClick: () -> Unit): MaterialButton = primaryButton(text, onClick)

fun Context.inputField(hint: String, number: Boolean = false): EditText = EditText(this).apply {
    this.hint = hint; setSingleLine(); textSize = 15f
    setHintTextColor(color(R.color.muted)); setTextColor(color(R.color.text))
    imeOptions = android.view.inputmethod.EditorInfo.IME_ACTION_DONE
    if (number) inputType = InputType.TYPE_CLASS_NUMBER
    setPadding(dp(18), dp(16), dp(18), dp(16))
    layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(10) }
}

fun Context.chipRow(labels: List<String>, selected: Int = 0, onPick: (Int) -> Unit): ChipGroup =
    ChipGroup(this).apply {
        isSingleSelection = true; isSelectionRequired = true
        chipSpacingHorizontal = dp(8)
        layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(14) }
        labels.forEachIndexed { i, label ->
            addView(Chip(context).apply {
                text = label; isCheckable = true; isChecked = i == selected
                textSize = 14f; minHeight = dp(40); chipMinHeight = dp(40).toFloat()
                setOnClickListener { onPick(i) }
            })
        }
    }

fun Context.searchBar(hint: String): SearchBar =
    SearchBar(this, null, R.style.Widget_NurQalam_SearchBar).apply {
        this.hint = hint
        layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(16) }
    }

// ── Rows, dividers, ornament ──────────────────────────────────────────────
fun Context.row(left: String, right: String, bold: Boolean = false): LinearLayout =
    LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
        setPadding(0, dp(11), 0, dp(11))
        addView(TextView(context).apply {
            text = left; textSize = 15f
            setTextColor(color(if (bold) R.color.accent else R.color.text))
            if (bold) typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
        })
        addView(TextView(context).apply {
            text = right; textSize = 15f; gravity = Gravity.END
            fontFeatureSettings = "tnum"
            setTextColor(color(if (bold) R.color.accent else R.color.muted))
            if (bold) typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        })
    }

fun Context.hairline(): View = View(this).apply {
    setBackgroundColor(color(R.color.hairline))
    layoutParams = LinearLayout.LayoutParams(-1, maxOf(1, dp(1) / 2))
}

// Gold ornament divider: line — ۞ — line
fun Context.ornament(): LinearLayout = LinearLayout(this).apply {
    orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
    layoutParams = LinearLayout.LayoutParams(-1, -2).apply {
        topMargin = dp(6); bottomMargin = dp(6)
    }
    addView(View(context).apply {
        setBackgroundColor(color(R.color.hairline))
        layoutParams = LinearLayout.LayoutParams(0, maxOf(1, dp(1) / 2), 1f)
    })
    addView(TextView(context).apply {
        text = "۞"; textSize = 15f; setTextColor(color(R.color.accent))
        layoutParams = LinearLayout.LayoutParams(-2, -2).apply {
            leftMargin = dp(12); rightMargin = dp(12)
        }
    })
    addView(View(context).apply {
        setBackgroundColor(color(R.color.hairline))
        layoutParams = LinearLayout.LayoutParams(0, maxOf(1, dp(1) / 2), 1f)
    })
}

fun Context.skeleton(heightDp: Int = 76): View = View(this).apply {
    setBackgroundResource(R.drawable.bg_skeleton)
    layoutParams = LinearLayout.LayoutParams(-1, dp(heightDp)).apply { bottomMargin = dp(12) }
    alpha = 0.45f
    fun pulse() {
        if (!isAttachedToWindow) return
        animate().alpha(0.95f).setDuration(750).withEndAction {
            if (isAttachedToWindow) animate().alpha(0.45f).setDuration(750)
                .withEndAction { pulse() }.start()
        }.start()
    }
    post { pulse() }
}

fun View.snack(text: String) {
    val bar = Snackbar.make(this, text, Snackbar.LENGTH_SHORT)
    rootView.findViewById<View>(R.id.bottom_bar)?.let { bar.anchorView = it }
    bar.show()
}

fun Context.bottomSheet(sheetTitle: String, body: String) {
    val sheet = BottomSheetDialog(this)
    val content = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(24), dp(14), dp(24), dp(32))
        addView(View(context).apply {
            setBackgroundResource(R.drawable.bg_skeleton)
            layoutParams = LinearLayout.LayoutParams(dp(44), dp(5)).apply {
                gravity = Gravity.CENTER_HORIZONTAL; bottomMargin = dp(20)
            }
        })
        addView(title(sheetTitle, 22f))
        addView(sub(body))
        addView(primaryButton("Tutup") { sheet.dismiss() })
    }
    sheet.setContentView(content)
    sheet.show()
}

// Section wrapper: spacing diatur di dalam section, bukan wrapper global.
fun Context.sectionBox(topDp: Int = 0, bottomDp: Int = 0): LinearLayout =
    LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(20), dp(topDp), dp(20), dp(bottomDp))
        layoutParams = LinearLayout.LayoutParams(-1, -2)
    }

fun ViewGroup.clear() = removeAllViews()
fun rupiah(v: Long): String = "Rp" + "%,d".format(v).replace(',', '.')

fun Context.heroIcon(resId: Int, sizeDp: Int = 62): View = FrameLayout(this).apply {
    setBackgroundResource(R.drawable.bg_circle_gold)
    layoutParams = LinearLayout.LayoutParams(dp(sizeDp), dp(sizeDp)).apply { bottomMargin = dp(16) }
    addView(ImageView(context).apply {
        setImageResource(resId); scaleType = ImageView.ScaleType.FIT_CENTER
        val inner = (sizeDp * 0.74f).toInt()
        layoutParams = FrameLayout.LayoutParams(dp(inner), dp(inner), Gravity.CENTER)
    })
    riseIn()
}

// ── Progress ring (dzikir / khatam) ───────────────────────────────────────
class RingView(ctx: Context) : View(ctx) {
    var progress: Float = 0f
        set(v) { field = v.coerceIn(0f, 1f); invalidate() }
    private val track = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND
        color = ctx.color(R.color.surface2)
    }
    private val arc = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND
        color = ctx.color(R.color.accent)
    }

    override fun onDraw(canvas: Canvas) {
        val stroke = width * 0.045f
        track.strokeWidth = stroke; arc.strokeWidth = stroke
        val inset = stroke / 2 + 2f
        val rect = RectF(inset, inset, width - inset, height - inset)
        canvas.drawArc(rect, 0f, 360f, false, track)
        canvas.drawArc(rect, -90f, 360f * progress, false, arc)
    }
}
