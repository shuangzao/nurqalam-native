package my.id.nurqalam.app.presentation.components

import android.content.Context
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.content.res.ColorStateList
import android.view.Gravity
import android.view.View
import android.view.animation.DecelerateInterpolator
import android.view.animation.OvershootInterpolator
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.widget.AppCompatTextView
import my.id.nurqalam.app.R
import my.id.nurqalam.app.presentation.NoorTheme
import my.id.nurqalam.app.presentation.color
import my.id.nurqalam.app.presentation.dp
import my.id.nurqalam.app.presentation.pressScale

// ── Komponen kontrol custom NurQalam "Noor" ──────────────────────────────
// Terpisah & reusable, gaya Threads: pill putih untuk aktif/utama,
// surface gelap + hairline untuk sisanya. Bukan bawaan Material.

// ── Tombol pill ───────────────────────────────────────────────────────────
enum class NoorButtonStyle { PRIMARY, TONAL, GOLD }

class NoorButton(
    ctx: Context,
    label: String,
    style: NoorButtonStyle = NoorButtonStyle.PRIMARY,
    onClick: () -> Unit = {}
) : FrameLayout(ctx) {

    private val labelView = TextView(ctx)
    private var fgRes: Int = R.color.text

    var text: String
        get() = labelView.text.toString()
        set(v) { labelView.text = v }

    var textSizeSp: Float
        get() = labelView.textSize / resources.displayMetrics.scaledDensity
        set(v) { labelView.textSize = v }

    init {
        val (fill, fg) = when (style) {
            NoorButtonStyle.PRIMARY -> R.color.pill to R.color.on_pill
            NoorButtonStyle.TONAL -> R.color.surface2 to R.color.text
            NoorButtonStyle.GOLD -> R.color.accent to R.color.on_accent
        }
        val shape = ctx.noorBg(
            fill, 999,
            if (style == NoorButtonStyle.TONAL) R.color.hairline else null
        )
        fgRes = fg
        background = RippleDrawable(
            ColorStateList.valueOf(
                if (style == NoorButtonStyle.TONAL) 0x22FFFFFF else 0x22000000
            ),
            shape,
            GradientDrawable().apply {
                cornerRadius = ctx.dp(999).toFloat()
                setColor(0xFFFFFFFF.toInt())
            }
        )
        isClickable = true; isFocusable = true; pressScale()
        minimumHeight = ctx.dp(54)
        setPadding(ctx.dp(14), 0, ctx.dp(14), 0) // teks center vertikal persis
        layoutParams = LinearLayout.LayoutParams(-1, -2).apply {
            bottomMargin = ctx.dp(10)
        }
        labelView.apply {
            text = label; textSize = 14.5f; gravity = Gravity.CENTER
            includeFontPadding = false
            maxLines = 1; isSingleLine = true; ellipsize = android.text.TextUtils.TruncateAt.END
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            setTextColor(ctx.color(fg))
            layoutParams = LayoutParams(-1, -1, Gravity.CENTER)
        }
        addView(labelView)
        setOnClickListener { onClick() }
    }

    override fun setEnabled(enabled: Boolean) {
        super.setEnabled(enabled)
        alpha = if (enabled) 1f else 0.45f
        isClickable = enabled
    }

    /** Ikon Lucide sejajar tengah teks (kiri/kanan), bukan karakter teks. */
    fun setIcon(res: Int, atEnd: Boolean = false) {
        val d = androidx.core.content.ContextCompat.getDrawable(context, res)
            ?.mutate() ?: return
        d.setTint(context.color(fgRes))
        val s = context.dp(18)
        d.setBounds(0, 0, s, s)
        labelView.compoundDrawablePadding = context.dp(6)
        if (atEnd) labelView.setCompoundDrawables(null, null, d, null)
        else labelView.setCompoundDrawables(d, null, null, null)
    }
}

// ── Baris checklist custom (pengganti MaterialCheckBox) ──────────────────
class NoorCheckRow(
    ctx: Context,
    label: String,
    desc: String? = null,
    checked: Boolean = false,
    private val onChange: (Boolean) -> Unit = {}
) : LinearLayout(ctx) {

    private val box: FrameLayout
    private val checkIcon: ImageView
    private val labelView: TextView

    var isChecked: Boolean = checked
        set(v) { field = v; paint(animate = false) }

    init {
        orientation = HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
        isClickable = true; isFocusable = true
        minimumHeight = ctx.dp(56)
        setPadding(0, ctx.dp(10), 0, ctx.dp(10))
        contentDescription = label

        box = FrameLayout(ctx).apply {
            layoutParams = LayoutParams(ctx.dp(28), ctx.dp(28)).apply {
                rightMargin = ctx.dp(14)
            }
        }
        checkIcon = ImageView(ctx).apply {
            setImageResource(R.drawable.ic_lucide_check)
            setColorFilter(ctx.color(R.color.on_accent))
            layoutParams = FrameLayout.LayoutParams(ctx.dp(18), ctx.dp(18), Gravity.CENTER)
        }
        box.addView(checkIcon)
        addView(box)

        addView(LinearLayout(ctx).apply {
            orientation = VERTICAL
            layoutParams = LayoutParams(0, -2, 1f)
            labelView = TextView(ctx).apply {
                text = label; textSize = 16f
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                setTextColor(ctx.color(R.color.text))
            }
            addView(labelView)
            if (desc != null) addView(TextView(ctx).apply {
                text = desc; textSize = 13f
                setTextColor(ctx.color(R.color.muted))
                layoutParams = LayoutParams(-1, -2).apply { topMargin = ctx.dp(2) }
            })
        })

        paint(animate = false)
        setOnClickListener {
            isChecked = !isChecked
            paint(animate = true)
            onChange(isChecked)
        }
    }

    private fun paint(animate: Boolean) {
        val ctx = context
        box.background = if (isChecked)
            ctx.noorBg(R.color.accent, 9)
        else
            ctx.noorBg(R.color.surface2, 9, R.color.hairline)
        if (animate) {
            // Halus di tempat: kotak memantul kecil, centang muncul membesar,
            // label meredup — tanpa rebuild/flicker.
            box.animate().cancel()
            box.scaleX = 0.88f; box.scaleY = 0.88f
            box.animate().scaleX(1f).scaleY(1f).setDuration(240)
                .setInterpolator(OvershootInterpolator(2.4f)).start()
            checkIcon.animate().cancel()
            if (isChecked) {
                checkIcon.visibility = View.VISIBLE
                checkIcon.alpha = 0f; checkIcon.scaleX = 0.4f; checkIcon.scaleY = 0.4f
                checkIcon.animate().alpha(1f).scaleX(1f).scaleY(1f)
                    .setDuration(220).setInterpolator(OvershootInterpolator(2.4f)).start()
            } else {
                checkIcon.animate().alpha(0f).scaleX(0.4f).scaleY(0.4f)
                    .setDuration(140)
                    .withEndAction { checkIcon.visibility = View.INVISIBLE }.start()
            }
            labelView.animate().alpha(if (isChecked) 0.65f else 1f)
                .setDuration(200).start()
        } else {
            checkIcon.visibility = if (isChecked) View.VISIBLE else View.INVISIBLE
            checkIcon.alpha = 1f; checkIcon.scaleX = 1f; checkIcon.scaleY = 1f
            labelView.alpha = if (isChecked) 0.65f else 1f
        }
    }
}

// ── Switch custom (pengganti MaterialSwitch) ─────────────────────────────
class NoorSwitch(
    ctx: Context,
    checked: Boolean = false,
    private val onChange: (Boolean) -> Unit = {}
) : FrameLayout(ctx) {

    private val track: View
    private val thumb: View

    var isChecked: Boolean = checked
        set(v) { field = v; paint(animate = true) }

    init {
        isClickable = true; isFocusable = true; pressScale()
        layoutParams = LinearLayout.LayoutParams(ctx.dp(54), ctx.dp(34))
        contentDescription = "Sakelar"
        track = View(ctx).apply {
            layoutParams = LayoutParams(-1, -1)
        }
        thumb = View(ctx).apply {
            layoutParams = LayoutParams(ctx.dp(26), ctx.dp(26), Gravity.CENTER_VERTICAL)
        }
        addView(track); addView(thumb)
        paint(animate = false)
        setOnClickListener {
            isChecked = !isChecked
            onChange(isChecked)
        }
    }

    private fun paint(animate: Boolean) {
        val ctx = context
        track.background = ctx.noorBg(
            if (isChecked) R.color.accent else R.color.surface2, 999,
            if (isChecked) null else R.color.hairline
        )
        thumb.background = ctx.noorBg(
            if (isChecked) R.color.on_accent else R.color.muted, 999
        )
        val target = ctx.dp(if (isChecked) 24 else 4).toFloat()
        if (animate) {
            thumb.animate().translationX(target).setDuration(240)
                .setInterpolator(OvershootInterpolator(1.4f)).start()
        } else thumb.translationX = target
    }
}

// ── Chip pill custom (pengganti Material Chip) ───────────────────────────
class NoorChip(
    ctx: Context,
    label: String,
    selected: Boolean = false,
    onClick: () -> Unit = {}
) : AppCompatTextView(ctx) {

    var isChipSelected: Boolean = selected
        set(v) { field = v; paint() }

    init {
        text = label; textSize = 14f; gravity = Gravity.CENTER
        maxLines = 1; ellipsize = android.text.TextUtils.TruncateAt.END
        typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        isClickable = true; isFocusable = true; pressScale()
        minimumHeight = ctx.dp(42)
        setPadding(ctx.dp(18), ctx.dp(10), ctx.dp(18), ctx.dp(10))
        layoutParams = LinearLayout.LayoutParams(-2, -2).apply {
            rightMargin = ctx.dp(8)
        }
        paint()
        setOnClickListener { onClick() }
    }

    private fun paint() {
        val ctx = context
        background = if (isChipSelected)
            ctx.noorBg(R.color.pill, 999)
        else
            ctx.noorBg(R.color.surface2, 999, R.color.hairline)
        setTextColor(ctx.color(if (isChipSelected) R.color.on_pill else R.color.text))
    }
}

/** Baris chip pilihan tunggal, bisa digeser horizontal bila penuh. */
class NoorChipRow(
    ctx: Context,
    labels: List<String>,
    selected: Int = 0,
    private val onPick: (Int) -> Unit
) : HorizontalScrollView(ctx) {

    private val chips = mutableListOf<NoorChip>()
    var selectedIndex: Int = selected
        set(v) {
            field = v
            chips.forEachIndexed { i, c -> c.isChipSelected = i == v }
        }

    init {
        isHorizontalScrollBarEnabled = false
        overScrollMode = OVER_SCROLL_NEVER
        layoutParams = LinearLayout.LayoutParams(-1, -2).apply {
            bottomMargin = ctx.dp(14)
        }
        val row = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL }
        labels.forEachIndexed { i, label ->
            val chip = NoorChip(ctx, label, selected = i == selected) {
                selectedIndex = i
                onPick(i)
            }
            chips += chip
            row.addView(chip)
        }
        addView(row)
    }
}

/** Segmented control gaya Threads: track gelap, pilihan aktif pill putih. */
class NoorSegmented(
    ctx: Context,
    labels: List<String>,
    selected: Int = 0,
    private val icons: List<Int>? = null,
    private val onPick: (Int) -> Unit
) : FrameLayout(ctx) {

    private val segments = mutableListOf<TextView>()
    private val segmentIcons = mutableListOf<ImageView?>()
    private val indicator = View(ctx)
    private val count = labels.size.coerceAtLeast(1)
    var selectedIndex: Int = selected
        set(v) { field = v; paint(animate = true) }

    init {
        // Tab 3D: pill glass tebal, highlight atas, shadow bawah.
        background = android.graphics.drawable.GradientDrawable(
            android.graphics.drawable.GradientDrawable.Orientation.TOP_BOTTOM,
            intArrayOf(NoorTheme.withAlpha(NoorTheme.current.surface2, 0xE6), NoorTheme.withAlpha(NoorTheme.current.surface, 0xD9), 0xE605140E.toInt())
        ).apply {
            cornerRadius = ctx.dp(999).toFloat()
            setStroke(maxOf(1, ctx.dp(1)), NoorTheme.withAlpha(NoorTheme.current.accent, 0x8C))
        }
        elevation = ctx.dp(7).toFloat()
        layoutParams = LinearLayout.LayoutParams(-1, ctx.dp(62)).apply {
            topMargin = ctx.dp(2); bottomMargin = ctx.dp(10)
        }
        // Indikator putih geser di belakang label (spring overshoot)
        // Tab aktif emas gradien menonjol (raised) + kilau tepi atas.
        indicator.background = android.graphics.drawable.GradientDrawable(
            android.graphics.drawable.GradientDrawable.Orientation.TOP_BOTTOM,
            intArrayOf(NoorTheme.current.accentLight, NoorTheme.current.accentLight, NoorTheme.current.accentDark)
        ).apply {
            cornerRadius = ctx.dp(999).toFloat()
            setStroke(maxOf(1, ctx.dp(1)), NoorTheme.current.accentLight)
        }
        indicator.elevation = 0f // di bawah label: teks gelap terbaca di atas emas
        // Tanpa elevation: elevation membuat pill putih digambar DI ATAS
        // label (teks aktif putih di atas putih, tidak kelihatan).
        addView(indicator, LayoutParams(0, -1).apply {
            setMargins(ctx.dp(4), ctx.dp(4), ctx.dp(4), ctx.dp(4))
        })
        val row = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            elevation = ctx.dp(2).toFloat() // label selalu di atas pill
        }
        addView(row, LayoutParams(-1, -1))
        labels.forEachIndexed { i, label ->
            val cell = LinearLayout(ctx).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER
                isClickable = true; isFocusable = true; pressScale()
                layoutParams = LinearLayout.LayoutParams(0, -1, 1f)
                setOnClickListener {
                    if (selectedIndex != i) {
                        selectedIndex = i
                        onPick(i)
                    }
                }
            }
            val iconRes = icons?.getOrNull(i)
            val iconView = if (iconRes != null) ImageView(ctx).apply {
                setImageResource(iconRes)
                layoutParams = LinearLayout.LayoutParams(ctx.dp(21), ctx.dp(21))
                    .apply { rightMargin = ctx.dp(7) }
            }.also { cell.addView(it) } else null
            segmentIcons += iconView
            val seg = TextView(ctx).apply {
                text = label; textSize = 14f; gravity = Gravity.CENTER
                maxLines = 1; ellipsize = android.text.TextUtils.TruncateAt.END
                includeFontPadding = false
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                setPadding(ctx.dp(2), 0, ctx.dp(2), 0)
                layoutParams = LinearLayout.LayoutParams(-2, -2)
            }
            segments += seg
            cell.addView(seg)
            row.addView(cell)
            if (i < labels.lastIndex) row.addView(View(ctx).apply {
                setBackgroundColor(NoorTheme.withAlpha(NoorTheme.current.accent, 0x40))
                layoutParams = LinearLayout.LayoutParams(
                    maxOf(1, ctx.dp(1) / 2), ctx.dp(28)).apply {
                    gravity = Gravity.CENTER_VERTICAL
                }
            })
        }
        post { paint(animate = false) }
    }

    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) {
        super.onSizeChanged(w, h, ow, oh)
        post { paint(animate = false) }
    }

    private fun paint(animate: Boolean) {
        val ctx = context
        segments.forEachIndexed { i, seg ->
            val active = i == selectedIndex
            seg.setTextColor(if (active) NoorTheme.current.onAccent
                else ctx.color(R.color.text))
            seg.setShadowLayer(if (active) 0f else 5f, 0f, 1f,
                0x99000000.toInt())
            segmentIcons.getOrNull(i)?.setColorFilter(
                if (active) NoorTheme.current.onAccent else ctx.color(R.color.accent))
        }
        if (width == 0) return
        val segW = (width - ctx.dp(8)) / count
        val lp = indicator.layoutParams as LayoutParams
        lp.width = segW
        indicator.layoutParams = lp
        val targetX = (selectedIndex * segW).toFloat()
        if (animate) {
            indicator.animate().translationX(targetX).setDuration(340)
                .setInterpolator(
                    android.view.animation.OvershootInterpolator(0.9f))
                .start()
        } else indicator.translationX = targetX
    }
}

// ── Stepper − nilai + custom ─────────────────────────────────────────────
class NoorStepper(
    ctx: Context,
    initialValue: Int,
    private val min: Int = 0,
    private val max: Int = Int.MAX_VALUE,
    private val format: (Int) -> String = { it.toString() },
    private val onChange: (Int) -> Unit = {}
) : LinearLayout(ctx) {

    private val valueView: TextView
    private val minusBtn: FrameLayout
    private val plusBtn: FrameLayout

    var value: Int = initialValue.coerceIn(min, max)
        set(v) {
            field = v.coerceIn(min, max)
            paint()
        }

    init {
        orientation = HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
        layoutParams = LayoutParams(-1, -2)

        fun circle(icon: Int, gold: Boolean, action: () -> Unit) = FrameLayout(ctx).apply {
            background = if (gold) ctx.noorBg(R.color.accent, 999)
            else ctx.noorBg(R.color.surface2, 999, R.color.hairline)
            isClickable = true; isFocusable = true; pressScale()
            layoutParams = LayoutParams(ctx.dp(52), ctx.dp(52))
            addView(ImageView(ctx).apply {
                setImageResource(icon)
                setColorFilter(
                    ctx.color(if (gold) R.color.on_accent else R.color.text)
                )
                layoutParams = FrameLayout.LayoutParams(
                    ctx.dp(22), ctx.dp(22), Gravity.CENTER
                )
            })
            setOnClickListener { action() }
        }

        minusBtn = circle(R.drawable.ic_lucide_minus, gold = false) {
            if (value > min) { value--; onChange(value) }
        }
        plusBtn = circle(R.drawable.ic_lucide_plus, gold = true) {
            if (value < max) { value++; onChange(value) }
        }
        valueView = TextView(ctx).apply {
            textSize = 30f; gravity = Gravity.CENTER
            fontFeatureSettings = "tnum"
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            setTextColor(ctx.color(R.color.text))
            layoutParams = LayoutParams(0, -2, 1f)
        }
        addView(minusBtn); addView(valueView); addView(plusBtn)
        paint()
    }

    private fun paint() {
        valueView.text = format(value)
        minusBtn.alpha = if (value <= min) 0.35f else 1f
        plusBtn.alpha = if (value >= max) 0.35f else 1f
    }
}

// ── Slider custom Noor: label + nilai di atas, slider emas full width ────
// Label tidak pernah tertutup kontrol (baris vertikal, bukan horizontal).
class NoorSlider(
    ctx: Context,
    label: String,
    initialValue: Int,
    min: Int,
    max: Int,
    private val onChange: (Int) -> Unit = {}
) : LinearLayout(ctx) {

    private val valueView: TextView

    init {
        orientation = VERTICAL
        layoutParams = LayoutParams(-1, -2)
        setPadding(0, ctx.dp(10), 0, ctx.dp(2))
        valueView = TextView(ctx).apply {
            text = "$initialValue"; textSize = 14.5f
            fontFeatureSettings = "tnum"
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            setTextColor(ctx.color(R.color.accent))
        }
        addView(LinearLayout(ctx).apply {
            orientation = HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            layoutParams = LayoutParams(-1, -2)
            addView(TextView(ctx).apply {
                text = label; textSize = 14.5f
                setTextColor(ctx.color(R.color.text))
                layoutParams = LayoutParams(0, -2, 1f)
            })
            addView(valueView)
        })
        addView(com.google.android.material.slider.Slider(ctx).apply {
            valueFrom = min.toFloat(); valueTo = max.toFloat()
            stepSize = 1f
            value = initialValue.coerceIn(min, max).toFloat()
            trackActiveTintList = ColorStateList.valueOf(ctx.color(R.color.accent))
            trackInactiveTintList = ColorStateList.valueOf(ctx.color(R.color.surface2))
            thumbTintList = ColorStateList.valueOf(ctx.color(R.color.accent))
            haloTintList = ColorStateList.valueOf(NoorTheme.withAlpha(NoorTheme.current.accentDark, 0x33))
            trackHeight = ctx.dp(5)
            thumbRadius = ctx.dp(11)
            layoutParams = LayoutParams(-1, ctx.dp(48))
            contentDescription = label
            // Geser slider jangan ditelan scroll sheet
            setOnTouchListener { v, e ->
                v.parent?.requestDisallowInterceptTouchEvent(true)
                if (e.action == android.view.MotionEvent.ACTION_UP ||
                    e.action == android.view.MotionEvent.ACTION_CANCEL) {
                    v.parent?.requestDisallowInterceptTouchEvent(false)
                }
                false
            }
            addOnChangeListener { _, v, fromUser ->
                valueView.text = "${v.toInt()}"
                if (fromUser) onChange(v.toInt())
            }
        })
    }
}
