package my.id.nurqalam.app.presentation.components

import android.content.Context
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.content.res.ColorStateList
import android.util.AttributeSet
import android.view.LayoutInflater
import android.view.View
import android.view.animation.OvershootInterpolator
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.widget.AppCompatTextView
import my.id.nurqalam.app.R
import my.id.nurqalam.app.presentation.color
import my.id.nurqalam.app.presentation.dp
import my.id.nurqalam.app.presentation.pressScale

// ── Komponen kontrol custom NurQalam "Noor" ──────────────────────────────
// Terpisah & reusable, gaya Threads: pill putih untuk aktif/utama,
// surface gelap + hairline untuk sisanya. Bukan bawaan Material.
// Struktur visual di res/layout/noor_*.xml; Kotlin hanya inflate,
// binding, state (warna terpilih/aktif), dan animasi.

// ── Tombol pill ───────────────────────────────────────────────────────────
enum class NoorButtonStyle { PRIMARY, TONAL, GOLD }

class NoorButton(
    ctx: Context,
    label: String,
    style: NoorButtonStyle = NoorButtonStyle.PRIMARY,
    onClick: () -> Unit = {}
) : FrameLayout(ctx) {

    private val labelView: TextView
    private var fgRes: Int = R.color.text

    var text: String
        get() = labelView.text.toString()
        set(v) { labelView.text = v }

    var textSizeSp: Float
        get() = labelView.textSize / resources.displayMetrics.scaledDensity
        set(v) { labelView.textSize = v }

    init {
        LayoutInflater.from(ctx).inflate(R.layout.noor_button, this, true)
        labelView = findViewById(R.id.noor_button_label)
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
        labelView.text = label
        labelView.setTextColor(ctx.color(fg))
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

// ── Baris checklist custom (pengganti checkbox bawaan) ───────────────────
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
        orientation = HORIZONTAL; gravity = android.view.Gravity.CENTER_VERTICAL
        isClickable = true; isFocusable = true
        minimumHeight = ctx.dp(56)
        setPadding(0, ctx.dp(10), 0, ctx.dp(10))
        contentDescription = label
        LayoutInflater.from(ctx).inflate(R.layout.noor_check_row, this, true)

        box = findViewById(R.id.noor_check_box)
        checkIcon = findViewById(R.id.noor_check_icon)
        labelView = findViewById<TextView>(R.id.noor_check_label).apply {
            text = label
        }
        if (desc != null) {
            findViewById<TextView>(R.id.noor_check_desc).apply {
                text = desc; visibility = View.VISIBLE
            }
        }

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

// ── Switch custom (pengganti switch bawaan) ──────────────────────────────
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
        LayoutInflater.from(ctx).inflate(R.layout.noor_switch, this, true)
        track = findViewById(R.id.noor_switch_track)
        thumb = findViewById(R.id.noor_switch_thumb)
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

// ── Chip pill custom (pengganti chip bawaan) ─────────────────────────────
class NoorChip(
    ctx: Context,
    label: String,
    selected: Boolean = false,
    onClick: () -> Unit = {}
) : AppCompatTextView(ctx) {

    constructor(ctx: Context, attrs: AttributeSet?) : this(ctx, "", false, {})

    private var clickAction: () -> Unit = onClick

    var isChipSelected: Boolean = selected
        set(v) { field = v; paint() }

    init {
        text = label; textSize = 14f; gravity = android.view.Gravity.CENTER
        maxLines = 1; ellipsize = android.text.TextUtils.TruncateAt.END
        typeface = android.graphics.Typeface.create(
            "sans-serif-medium", android.graphics.Typeface.NORMAL)
        isClickable = true; isFocusable = true; pressScale()
        minimumHeight = ctx.dp(42)
        setPadding(ctx.dp(18), ctx.dp(10), ctx.dp(18), ctx.dp(10))
        layoutParams = LinearLayout.LayoutParams(-2, -2).apply {
            rightMargin = ctx.dp(8)
        }
        paint()
        setOnClickListener { clickAction() }
    }

    /** Binding chip hasil inflate XML (dipakai NoorChipRow). */
    internal fun bindChip(label: String, selected: Boolean, onClick: () -> Unit) {
        text = label
        clickAction = onClick
        isChipSelected = selected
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
        LayoutInflater.from(ctx).inflate(R.layout.noor_chip_row, this, true)
        val row = findViewById<LinearLayout>(R.id.noor_chip_row_inner)
        val inflater = LayoutInflater.from(ctx)
        labels.forEachIndexed { i, label ->
            val chip = inflater.inflate(R.layout.noor_chip, row, false) as NoorChip
            chip.bindChip(label, selected = i == selected) {
                selectedIndex = i
                onPick(i)
            }
            chips += chip
            row.addView(chip)
        }
    }
}

/** Segmented control gaya Threads: track gelap, pilihan aktif pill putih. */
class NoorSegmented(
    ctx: Context,
    labels: List<String>,
    selected: Int = 0,
    private val onPick: (Int) -> Unit
) : FrameLayout(ctx) {

    private val segments = mutableListOf<TextView>()
    private val indicator: View
    private val count = labels.size.coerceAtLeast(1)
    var selectedIndex: Int = selected
        set(v) { field = v; paint(animate = true) }

    init {
        background = ctx.noorBg(R.color.surface, 18, R.color.hairline)
        layoutParams = LinearLayout.LayoutParams(-1, ctx.dp(54)).apply {
            topMargin = ctx.dp(2); bottomMargin = ctx.dp(10)
        }
        LayoutInflater.from(ctx).inflate(R.layout.noor_segmented, this, true)
        // Indikator putih geser di belakang label (spring overshoot).
        // Tanpa elevation: elevation membuat pill putih digambar DI ATAS
        // label (teks aktif putih di atas putih, tidak kelihatan).
        indicator = findViewById<View>(R.id.noor_segmented_indicator).apply {
            background = ctx.noorBg(R.color.pill, 14)
        }
        val row = findViewById<LinearLayout>(R.id.noor_segmented_row)
        val inflater = LayoutInflater.from(ctx)
        labels.forEachIndexed { i, label ->
            val seg = inflater.inflate(
                R.layout.noor_segment, row, false) as TextView
            seg.text = label
            seg.pressScale()
            seg.setOnClickListener {
                if (selectedIndex != i) {
                    selectedIndex = i
                    onPick(i)
                }
            }
            segments += seg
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
        segments.forEachIndexed { i, seg ->
            seg.setTextColor(ctx.color(
                if (i == selectedIndex) R.color.on_pill else R.color.muted))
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
        orientation = HORIZONTAL; gravity = android.view.Gravity.CENTER_VERTICAL
        layoutParams = LayoutParams(-1, -2)
        LayoutInflater.from(ctx).inflate(R.layout.noor_stepper, this, true)

        minusBtn = findViewById<FrameLayout>(R.id.noor_stepper_minus).apply {
            background = ctx.noorBg(R.color.surface2, 999, R.color.hairline)
            pressScale()
            setOnClickListener {
                if (value > min) { value--; onChange(value) }
            }
        }
        plusBtn = findViewById<FrameLayout>(R.id.noor_stepper_plus).apply {
            background = ctx.noorBg(R.color.accent, 999)
            pressScale()
            setOnClickListener {
                if (value < max) { value++; onChange(value) }
            }
        }
        valueView = findViewById(R.id.noor_stepper_value)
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
        LayoutInflater.from(ctx).inflate(R.layout.noor_slider, this, true)
        findViewById<TextView>(R.id.noor_slider_label).text = label
        valueView = findViewById<TextView>(R.id.noor_slider_value).apply {
            text = "$initialValue"
        }
        findViewById<com.google.android.material.slider.Slider>(
            R.id.noor_slider_control).apply {
            valueFrom = min.toFloat(); valueTo = max.toFloat()
            stepSize = 1f
            value = initialValue.coerceIn(min, max).toFloat()
            trackActiveTintList = ColorStateList.valueOf(ctx.color(R.color.accent))
            trackInactiveTintList = ColorStateList.valueOf(ctx.color(R.color.surface2))
            thumbTintList = ColorStateList.valueOf(ctx.color(R.color.accent))
            haloTintList = ColorStateList.valueOf(0x33D6B25E)
            trackHeight = ctx.dp(5)
            thumbRadius = ctx.dp(11)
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
        }
    }
}
