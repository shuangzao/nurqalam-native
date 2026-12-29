package my.id.nurqalam.app.presentation

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.text.SpannableString
import android.text.Spanned
import android.text.TextPaint
import android.text.style.MetricAffectingSpan
import android.text.style.RelativeSizeSpan
import android.text.style.StyleSpan
import android.util.AttributeSet
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.animation.DecelerateInterpolator
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.ContextCompat
import com.google.android.material.card.MaterialCardView
import my.id.nurqalam.app.R
import my.id.nurqalam.app.presentation.components.noorBg
import my.id.nurqalam.app.presentation.components.NoorButton
import my.id.nurqalam.app.presentation.components.NoorButtonStyle
import my.id.nurqalam.app.presentation.components.NoorChipRow
import my.id.nurqalam.app.presentation.components.NoorSearchField
import my.id.nurqalam.app.presentation.components.NoorSheet
import my.id.nurqalam.app.presentation.components.NoorTextField

// ── NurQalam design system v2 "Noor" ─────────────────────────────────────
// Threads-dark canvas, emerald hero, gold accent. No stock Material look.
// Struktur visual semua helper di res/layout/ui_*.xml; Kotlin di sini
// hanya inflate, binding, state, dan animasi. API publik helper tetap
// persis agar file pemanggil tidak berubah.

fun Context.dp(v: Int) = (v * resources.displayMetrics.density).toInt()
fun Context.color(id: Int) = ContextCompat.getColor(this, id)

/** Inflate layout helper tanpa parent; layoutParams root dipasang ulang
 *  oleh pemanggil karena inflate tanpa parent membuangnya. */
private fun Context.inflateUi(res: Int): View =
    LayoutInflater.from(this).inflate(res, null, false)

/**
 * Lepaskan view dari parent bila masih menempel.
 * Akar crash Sentry "child already has a parent" (s/d v2.6.1):
 * id "root" pada LinearLayout di dalam ScrollView membuat
 * binding.root menunjuk anak itu, bukan ScrollView-nya. Semua id
 * itu sudah diganti content_root — JANGAN beri id "root" pada view
 * di dalam layout fragment, binding.root harus layout root utuh.
 */
fun View.detachFromParent(): View {
    (parent as? ViewGroup)?.removeView(this)
    return this
}

private var stagger = 0
fun View.riseIn() {
    val delay = (stagger++ % 8) * 45L
    alpha = 0f; translationY = context.dp(16).toFloat()
    postOnAnimation {
        animate().alpha(1f).translationY(0f).setStartDelay(delay)
            .setDuration(420).setInterpolator(android.view.animation.OvershootInterpolator(0.55f)).start()
    }
    // Failsafe: animasi batal/detach tidak boleh meninggalkan view alpha 0 (blank).
    postDelayed({ if (alpha < 1f) { alpha = 1f; translationY = 0f } }, delay + 900)
}

// Ikon fitur diam rapi (tanpa animasi bob, tidak kepotong).

fun View.pressScale() {
    setOnTouchListener { v, e ->
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                v.animate().cancel()
                v.animate().scaleX(0.965f).scaleY(0.965f)
                    .setDuration(90).withLayer().start()
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL ->
                v.animate().scaleX(1f).scaleY(1f).setDuration(220)
                    .setInterpolator(android.view.animation.OvershootInterpolator(1.6f)).withLayer().start()
        }
        false
    }
}

// ── Typography ────────────────────────────────────────────────────────────
fun Context.eyebrow(text: String): TextView =
    (inflateUi(R.layout.ui_eyebrow) as TextView).apply {
        this.text = text.uppercase()
        layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(6) }
    }

fun Context.title(text: String, size: Float = 30f): TextView =
    (inflateUi(R.layout.ui_title) as TextView).apply {
        this.text = text; textSize = size
        layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(4) }
    }

fun Context.sub(text: String): TextView =
    (inflateUi(R.layout.ui_sub) as TextView).apply {
        this.text = text
        layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(16) }
    }

fun Context.bodyText(text: String, size: Float = 15f): TextView =
    (inflateUi(R.layout.ui_body_text) as TextView).apply {
        this.text = text; textSize = size
    }

/** Span font Arab untuk potongan Arab/salawat di tengah teks Latin. */
private class ContentArabicSpan(private val face: Typeface) : MetricAffectingSpan() {
    override fun updateDrawState(p: TextPaint) { p.typeface = face }
    override fun updateMeasureState(p: TextPaint) { p.typeface = face }
}

/** Rapikan teks konten: kapital awal, spasi tanda baca, tanpa marker "-". */
fun normalizeContentText(raw: String): String {
    var s = raw.replace(Regex("[ \\t]+"), " ")
        .replace(Regex("\\s+([,.!?;:])"), "$1")
        .trim().removePrefix("- ").removePrefix("• ").trim()
    val first = s.indexOfFirst { it.isLetter() }
    if (first >= 0 && s[first].isLowerCase()) {
        s = s.substring(0, first) + s[first].uppercaseChar() + s.substring(first + 1)
    }
    return s
}

/**
 * Pecah isi jadi paragraf ringkas (maks ±280 karakter), bukan per kalimat.
 * Semicolon tidak lagi memotong kalimat jadi fragmen kecil.
 */
fun contentParagraphs(raw: String): List<String> {
    val clean = normalizeContentText(raw)
    val sentences = clean.split(Regex("(?<=[.!?])\\s+(?=[A-Z0-9\"“])"))
        .map { it.trim() }.filter { it.isNotBlank() }
    if (sentences.size <= 1) return listOf(clean)
    val out = mutableListOf<String>()
    var current = ""
    for (sentence in sentences) {
        current = when {
            current.isBlank() -> sentence
            current.length + sentence.length + 1 <= 280 -> "$current $sentence"
            else -> { out += current; sentence }
        }
    }
    if (current.isNotBlank()) out += current
    return out
}

/** Teks konten bersih: Arab + ﷺ memakai Amiri dan sedikit lebih besar. */
fun Context.contentText(raw: String, size: Float = 15.5f): TextView {
    val clean = normalizeContentText(raw)
    val styled = SpannableString(
        if (ReadingSettings.tajwid(this))
            ReadingSettings.tajwidColorize(this, clean) else clean)
    val arab = Regex(
        "[\\u0600-\\u06FF\\u0750-\\u077F\\u08A0-\\u08FF" +
            "\\uFB50-\\uFDFF\\uFE70-\\uFEFF]+(?:[\\s،؛؟]+[\\u0600-\\u06FF" +
            "\\u0750-\\u077F\\u08A0-\\u08FF\\uFB50-\\uFDFF\\uFE70-\\uFEFF]+)*"
    )
    for (m in arab.findAll(clean)) {
        val salawat = m.value.contains('ﷺ')
        styled.setSpan(ContentArabicSpan(ReadingSettings.typeface(this)), m.range.first,
            m.range.last + 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        styled.setSpan(RelativeSizeSpan(
            (if (salawat) 1.45f else 1.22f) *
                ReadingSettings.arabSize(this) / 29f),
            m.range.first, m.range.last + 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
    }
    Regex("\\b(Artinya|Dalil|Catatan|Perhatian):").findAll(clean).forEach { m ->
        styled.setSpan(StyleSpan(Typeface.BOLD), m.range.first,
            m.range.last + 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
    }
    return (inflateUi(R.layout.ui_content_text) as TextView).apply {
        text = styled; textSize = size
        setLineSpacing(0f, ReadingSettings.lineHeight(this@contentText))
    }
}

/** Font Arab Amiri Quran terbundel: glyph Qur'ani lengkap, tidak ada
 *  kotak tofu seperti font bawaan HP untuk tanda waqaf/mad. */
private var arabTypeface: Typeface? = null
fun Context.arabTypeface(): Typeface = arabTypeface
    ?: Typeface.createFromAsset(assets, "fonts/amiri_quran.ttf")
        .also { arabTypeface = it }

/** Buang tanda Qur'ani langka yang jadi kotak di font Latin bawaan. */
fun cleanGlyphs(s: String): String = s
    .replace(Regex("[\\u06D6-\\u06ED\\u08D3-\\u08FF\\uE000-\\uF8FF]"), "")
    .replace("ﷺ", "shallallahu 'alaihi wasallam")
    .replace(Regex("[ \\t]{2,}"), " ")

fun Context.arabText(text: String, size: Float = 28f): TextView {
    val ctx = this
    return (inflateUi(R.layout.ui_arab_text) as TextView).apply {
        this.text = if (ReadingSettings.tajwid(ctx))
            ReadingSettings.tajwidColorize(ctx, text) else text
        textSize = ReadingSettings.scaledArab(ctx, size)
        typeface = ReadingSettings.typeface(ctx)
        setLineSpacing(0f, ReadingSettings.lineHeight(ctx))
        layoutParams = LinearLayout.LayoutParams(-1, -2).apply {
            topMargin = dp(6); bottomMargin = dp(6)
        }
    }
}

// ── Page header: eyebrow + big title + 3D icon in gold circle ────────────
fun Context.pageHeader(eyebrowText: String, titleText: String, subText: String? = null, icon: Int? = null): LinearLayout {
    val root = inflateUi(R.layout.ui_page_header) as LinearLayout
    root.layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(16) }
    root.findViewById<TextView>(R.id.ui_page_header_eyebrow).text =
        eyebrowText.uppercase()
    root.findViewById<TextView>(R.id.ui_page_header_title).text = titleText
    if (subText != null) {
        root.findViewById<TextView>(R.id.ui_page_header_sub).apply {
            text = subText; visibility = View.VISIBLE
        }
    }
    if (icon != null) {
        root.findViewById<ImageView>(R.id.ui_page_header_icon).apply {
            setImageResource(icon); visibility = View.VISIBLE
        }
    }
    root.riseIn()
    return root
}

// Circular back button bar for pushed screens.
fun Context.aaButton(onAa: () -> Unit): FrameLayout =
    (inflateUi(R.layout.ui_aa_button) as FrameLayout).apply {
        pressScale()
        setOnClickListener { onAa() }
        layoutParams = LinearLayout.LayoutParams(dp(44), dp(44))
    }

/** Baris Aa pojok kanan atas untuk halaman tab tanpa tombol kembali. */
fun Context.aaHeaderRow(onAa: () -> Unit): LinearLayout =
    (inflateUi(R.layout.ui_aa_header_row) as LinearLayout).apply {
        layoutParams = LinearLayout.LayoutParams(-1, -2).apply {
            bottomMargin = dp(10)
        }
        addView(aaButton(onAa))
    }

fun Context.backBar(
    label: String,
    onBack: () -> Unit,
    extraActions: List<View> = emptyList(),
    onAa: (() -> Unit)? = null
): LinearLayout {
    val root = inflateUi(R.layout.ui_back_bar) as LinearLayout
    root.layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(18) }
    root.findViewById<View>(R.id.ui_back_bar_button).apply {
        pressScale()
        setOnClickListener { onBack() }
    }
    root.findViewById<TextView>(R.id.ui_back_bar_label).text = label.uppercase()
    extraActions.forEach { action ->
        root.addView(action.apply {
            (layoutParams as? LinearLayout.LayoutParams)?.rightMargin = dp(8)
        })
    }
    if (onAa != null) root.addView(aaButton(onAa))
    return root
}

// ── Cards ─────────────────────────────────────────────────────────────────
class M3Card @JvmOverloads constructor(
    ctx: Context, attrs: AttributeSet? = null
) : MaterialCardView(ctx, attrs) {
    val inner: LinearLayout = LayoutInflater.from(ctx)
        .inflate(R.layout.ui_m3_card_inner, this, false) as LinearLayout
    var orientation: Int
        get() = inner.orientation
        set(v) { inner.orientation = v }
    var gravity: Int
        get() = inner.gravity
        set(v) { inner.gravity = v }

    init {
        if (attrs == null) {
            // Jalur konstruktor langsung: visual sama dengan ui_m3_card.xml.
            radius = ctx.dp(24).toFloat()
            cardElevation = 0f
            strokeWidth = ctx.dp(1)
            strokeColor = ctx.color(R.color.hairline)
            setCardBackgroundColor(ctx.color(R.color.surface))
            rippleColor = android.content.res.ColorStateList.valueOf(ctx.color(R.color.surface2))
        }
        layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = ctx.dp(14) }
        super.addView(inner, FrameLayout.LayoutParams(-1, -2))
        riseIn()
    }

    /** Tambah layer di belakang isi kartu (ornamen hero). */
    fun addLayer(child: View, index: Int) {
        super.addView(child, index, FrameLayout.LayoutParams(-1, -1))
    }
    override fun addView(child: View) {
        (child.parent as? ViewGroup)?.removeView(child)
        inner.addView(child)
    }
    override fun addView(child: View, params: ViewGroup.LayoutParams) {
        (child.parent as? ViewGroup)?.removeView(child)
        inner.addView(child, params)
    }
}

fun Context.card(): M3Card = inflateUi(R.layout.ui_m3_card) as M3Card

// Hero card netral Threads dark; aksen hanya teks/ikon/progress.
fun Context.heroCard(): M3Card = card().apply {
    setCardBackgroundColor(android.graphics.Color.TRANSPARENT)
    strokeColor = color(R.color.hairline)
    inner.background = ContextCompat.getDrawable(context, R.drawable.bg_hero)
    inner.setPadding(dp(20), dp(18), dp(20), dp(18))
}

// ── Section header with gold rule ─────────────────────────────────────────
fun Context.sectionHeader(text: String, desc: String? = null): LinearLayout {
    val root = inflateUi(R.layout.ui_section_header) as LinearLayout
    root.layoutParams = LinearLayout.LayoutParams(-1, -2).apply {
        topMargin = dp(20); bottomMargin = dp(10)
    }
    root.findViewById<TextView>(R.id.ui_section_header_title).text = text
    root.findViewById<View>(R.id.ui_section_header_line).layoutParams =
        LinearLayout.LayoutParams(0, maxOf(1, dp(1) / 2), 1f).apply {
            leftMargin = dp(12)
        }
    if (desc != null) {
        root.findViewById<TextView>(R.id.ui_section_header_desc).apply {
            this.text = desc; visibility = View.VISIBLE
        }
    }
    root.riseIn()
    return root
}

// ── Feature grid: borderless, 3D icon in soft circle ─────────────────────
data class Feature(val icon: Int, val label: String, val onClick: () -> Unit)

fun Context.featureGrid(features: List<Feature>): LinearLayout {
    val root = inflateUi(R.layout.ui_feature_grid) as LinearLayout
    val inflater = LayoutInflater.from(this)
    features.chunked(4).forEach { chunk ->
        val row = inflater.inflate(R.layout.ui_feature_row, root, false) as LinearLayout
        chunk.forEach { f ->
            val item = inflater.inflate(
                R.layout.ui_feature_item, row, false) as LinearLayout
            item.contentDescription = f.label
            item.pressScale()
            item.setOnClickListener { f.onClick() }
            item.findViewById<ImageView>(R.id.ui_feature_item_icon)
                .setImageResource(f.icon)
            item.findViewById<TextView>(R.id.ui_feature_item_label).text = f.label
            row.addView(item)
        }
        repeat(4 - chunk.size) {
            row.addView(inflater.inflate(
                R.layout.ui_feature_spacer, row, false).apply {
                layoutParams = LinearLayout.LayoutParams(
                    0, maxOf(1, dp(1) / 2), 1f)
            })
        }
        root.addView(row)
    }
    root.riseIn()
    return root
}

// ── List row (Threads hairline style) ─────────────────────────────────────
fun Context.listRow(icon: Int?, judul: String, desc: String?, selected: Boolean = false, onClick: (() -> Unit)? = null): LinearLayout {
    val root = inflateUi(R.layout.ui_list_row) as LinearLayout
    if (onClick != null) {
        root.isClickable = true; root.isFocusable = true; root.pressScale()
        root.foreground = ContextCompat.getDrawable(this, R.drawable.bg_nav_ripple)
        root.setOnClickListener { onClick() }
    }
    if (icon != null) {
        root.findViewById<ImageView>(R.id.ui_list_row_icon).apply {
            setImageResource(icon); visibility = View.VISIBLE
        }
    }
    root.findViewById<TextView>(R.id.ui_list_row_title).text = judul
    if (desc != null) {
        root.findViewById<TextView>(R.id.ui_list_row_desc).apply {
            text = desc; visibility = View.VISIBLE
        }
    }
    if (selected) {
        // Checklist terpilih: icon Lucide check dalam lingkaran emas,
        // bukan teks centang.
        root.findViewById<ImageView>(R.id.ui_list_row_check).apply {
            background = noorBg(R.color.accent, 999)
            visibility = View.VISIBLE
        }
    } else if (onClick != null) {
        root.findViewById<ImageView>(R.id.ui_list_row_chevron).visibility =
            View.VISIBLE
    }
    return root
}

// ── Buttons / inputs / chips ──────────────────────────────────────────────
// Semua delegasi ke komponen custom terpisah di presentation/components.
// Tidak ada input/tombol bawaan Material yang dipakai langsung lagi.
fun Context.primaryButton(text: String, onClick: () -> Unit): NoorButton =
    NoorButton(this, text, NoorButtonStyle.PRIMARY, onClick)

fun Context.tonalButton(text: String, onClick: () -> Unit): NoorButton =
    NoorButton(this, text, NoorButtonStyle.TONAL, onClick)

fun Context.goldButton(text: String, onClick: () -> Unit): NoorButton =
    NoorButton(this, text, NoorButtonStyle.GOLD, onClick)

fun Context.materialButton(text: String, onClick: () -> Unit): NoorButton =
    primaryButton(text, onClick)

fun Context.inputField(
    hint: String, number: Boolean = false, label: String? = null
): NoorTextField = NoorTextField(this, hint, label = label, number = number)

fun Context.chipRow(labels: List<String>, selected: Int = 0, onPick: (Int) -> Unit): NoorChipRow =
    NoorChipRow(this, labels, selected, onPick)

fun Context.searchBar(hint: String): NoorSearchField = NoorSearchField(this, hint)

// ── Rows, dividers, ornament ──────────────────────────────────────────────
fun Context.row(left: String, right: String, bold: Boolean = false): LinearLayout {
    val root = inflateUi(R.layout.ui_row) as LinearLayout
    root.findViewById<TextView>(R.id.ui_row_left).apply {
        text = left
        if (bold) {
            setTextColor(color(R.color.accent))
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        }
    }
    root.findViewById<TextView>(R.id.ui_row_right).apply {
        text = right
        if (bold) {
            setTextColor(color(R.color.accent))
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        }
    }
    return root
}

fun Context.hairline(): View = inflateUi(R.layout.ui_hairline).apply {
    layoutParams = LinearLayout.LayoutParams(-1, maxOf(1, dp(1) / 2))
}

// Gold ornament divider: line — ۞ — line
fun Context.ornament(): LinearLayout {
    val root = inflateUi(R.layout.ui_ornament) as LinearLayout
    root.layoutParams = LinearLayout.LayoutParams(-1, -2).apply {
        topMargin = dp(6); bottomMargin = dp(6)
    }
    // Garis gradien emas memudar menyatu background kartu
    fun garis(view: View, kiri: Boolean) {
        view.background = android.graphics.drawable.GradientDrawable(
            if (kiri) android.graphics.drawable.GradientDrawable
                .Orientation.LEFT_RIGHT
            else android.graphics.drawable.GradientDrawable
                .Orientation.RIGHT_LEFT,
            intArrayOf(0x00000000, 0x66D6B25E)
        )
        view.layoutParams = LinearLayout.LayoutParams(0, maxOf(1, dp(1)), 1f)
    }
    garis(root.findViewById(R.id.ui_ornament_line_left), kiri = true)
    garis(root.findViewById(R.id.ui_ornament_line_right), kiri = false)
    return root
}

fun Context.skeleton(heightDp: Int = 76): View =
    inflateUi(R.layout.ui_skeleton).apply {
        layoutParams = LinearLayout.LayoutParams(-1, dp(heightDp)).apply {
            bottomMargin = dp(12)
        }
        fun pulse() {
            if (!isAttachedToWindow) return
            animate().alpha(0.95f).setDuration(750).withEndAction {
                if (isAttachedToWindow) animate().alpha(0.45f).setDuration(750)
                    .withEndAction { pulse() }.start()
            }.start()
        }
        post { pulse() }
    }

// Toast gaya Threads: pill gelap melayang di atas bottom nav,
// rosette emas + teks, animasi naik + fade, hilang halus.
fun View.snack(text: String) {
    val ctx = context
    val decor = (ctx as? android.app.Activity)?.window?.decorView as? ViewGroup
        ?: return
    decor.findViewWithTag<View>("noor_toast")?.let { decor.removeView(it) }
    val pill = LayoutInflater.from(ctx)
        .inflate(R.layout.ui_snack, decor, false) as LinearLayout
    pill.tag = "noor_toast"
    pill.findViewById<TextView>(R.id.ui_snack_text).text = text
    pill.alpha = 0f; pill.translationY = ctx.dp(24).toFloat()
    pill.scaleX = 0.94f; pill.scaleY = 0.94f
    decor.addView(pill)
    pill.animate().alpha(1f).translationY(0f).scaleX(1f).scaleY(1f)
        .setDuration(320)
        .setInterpolator(android.view.animation.OvershootInterpolator(1.2f))
        .withEndAction {
            pill.postDelayed({
                pill.animate().alpha(0f).translationY(ctx.dp(16).toFloat())
                    .setDuration(260)
                    .setInterpolator(DecelerateInterpolator())
                    .withEndAction { decor.removeView(pill) }.start()
            }, 2200)
        }.start()
    pill.setOnClickListener { decor.removeView(pill) }
}

fun Context.bottomSheet(sheetTitle: String, body: String) {
    NoorSheet(this, sheetTitle, body).primary("Tutup") {}.show()
}

// Section wrapper: spacing diatur di dalam section, bukan wrapper global.
fun Context.sectionBox(topDp: Int = 0, bottomDp: Int = 0): LinearLayout =
    (inflateUi(R.layout.ui_section_box) as LinearLayout).apply {
        setPadding(dp(12), dp(topDp), dp(12), dp(bottomDp))
        layoutParams = LinearLayout.LayoutParams(-1, -2)
    }

fun ViewGroup.clear() = removeAllViews()

/**
 * Hapus card dengan animasi FLIP (First-Last-Invert-Play), reusable
 * semua halaman: posisi awal saudara card dicatat (First), card
 * memudar-menyusut keluar lalu dihapus (Last), saudara yang bergeser
 * di-offset balik ke posisi lamanya (Invert) lalu meluncur halus ke
 * posisi baru (Play) — tidak ada lompatan layout.
 */
fun ViewGroup.flipRemove(child: View, onDone: () -> Unit = {}) {
    if (child.parent !== this) { onDone(); return }
    val first = (0 until childCount).map { getChildAt(it) }
        .associateWith { it.top }
    child.animate().alpha(0f).scaleX(0.94f).scaleY(0.94f)
        .translationX(context.dp(36).toFloat())
        .setDuration(220)
        .setInterpolator(DecelerateInterpolator())
        .withEndAction {
            removeView(child)
            post {
                var moved = false
                for (i in 0 until childCount) {
                    val v = getChildAt(i)
                    val oldTop = first[v] ?: continue
                    val dy = oldTop - v.top
                    if (dy != 0) {
                        moved = true
                        v.translationY = dy.toFloat()
                        v.animate().translationY(0f).setDuration(340)
                            .setInterpolator(DecelerateInterpolator()).start()
                    }
                }
                if (moved) postDelayed({ onDone() }, 350) else onDone()
            }
        }.start()
}
fun rupiah(v: Long): String = "Rp" + "%,d".format(v).replace(',', '.')

fun Context.heroIcon(resId: Int, sizeDp: Int = 62): View =
    (inflateUi(R.layout.ui_hero_icon) as ImageView).apply {
        setImageResource(resId)
        layoutParams = LinearLayout.LayoutParams(dp(sizeDp), dp(sizeDp)).apply {
            bottomMargin = dp(12)
        }
        riseIn()
    }

// ── Progress ring (dzikir / khatam) ───────────────────────────────────────
// Custom canvas: digambar manual, tidak ada struktur layout XML.
class RingView(ctx: Context) : View(ctx) {
    constructor(ctx: Context, attrs: AttributeSet?) : this(ctx)

    var progress: Float = 0f
        set(v) {
            val target = v.coerceIn(0f, 1f)
            // Animasi halus menuju progres baru
            android.animation.ValueAnimator.ofFloat(field, target).apply {
                duration = 320
                interpolator = android.view.animation.DecelerateInterpolator()
                addUpdateListener {
                    field = it.animatedValue as Float; invalidate()
                }
                start()
            }
        }
    private val track = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND
        color = ctx.color(R.color.surface2)
    }
    private val arc = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND
    }
    private val glow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }
    // Warna berubah mengikuti progres: emerald -> emas -> hijau terang
    private fun progressColor(p: Float): Int {
        val stops = intArrayOf(0xFF2E7D6B.toInt(), 0xFFD6B25E.toInt(),
            0xFF4CAF7D.toInt())
        val seg = (p.coerceIn(0f, 0.999f) * 2).toInt()
        val frac = p * 2 - seg
        return android.graphics.Color.rgb(
            (android.graphics.Color.red(stops[seg]) +
                (android.graphics.Color.red(stops[seg + 1]) -
                    android.graphics.Color.red(stops[seg])) * frac).toInt(),
            (android.graphics.Color.green(stops[seg]) +
                (android.graphics.Color.green(stops[seg + 1]) -
                    android.graphics.Color.green(stops[seg])) * frac).toInt(),
            (android.graphics.Color.blue(stops[seg]) +
                (android.graphics.Color.blue(stops[seg + 1]) -
                    android.graphics.Color.blue(stops[seg])) * frac).toInt()
        )
    }
    override fun onDraw(canvas: Canvas) {
        val stroke = width * 0.045f
        track.strokeWidth = stroke; arc.strokeWidth = stroke
        val inset = stroke / 2 + 2f
        val rect = RectF(inset, inset, width - inset, height - inset)
        canvas.drawArc(rect, 0f, 360f, false, track)
        val c = progressColor(progress)
        arc.color = c; glow.color = c
        canvas.drawArc(rect, -90f, 360f * progress, false, arc)
        if (progress > 0f) {
            val a = Math.toRadians(-90.0 + 360.0 * progress)
            val r = (width - inset * 2) / 2f
            val cx = width / 2f + (r * kotlin.math.cos(a)).toFloat()
            val cy = height / 2f + (r * kotlin.math.sin(a)).toFloat()
            glow.alpha = 70
            canvas.drawCircle(cx, cy, stroke * 1.15f, glow)
            glow.alpha = 255
            canvas.drawCircle(cx, cy, stroke * 0.62f, glow)
        }
    }
}

// ── Rosette bintang delapan (ornamen nomor surah) ────────────────────────
// Custom canvas: digambar manual, dideklarasikan sebagai tag di XML.
class RosetteView(ctx: Context) : View(ctx) {
    constructor(ctx: Context, attrs: AttributeSet?) : this(ctx)

    private val gold = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeWidth = ctx.dp(1).toFloat() * 1.4f
        color = ctx.color(R.color.accent)
    }
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL; color = ctx.color(R.color.accent_soft)
    }
    override fun onDraw(canvas: Canvas) {
        val cx = width / 2f; val cy = height / 2f
        val rOut = minOf(cx, cy) - gold.strokeWidth
        val rIn = rOut * 0.72f
        val path = android.graphics.Path()
        for (i in 0 until 16) {
            val r = if (i % 2 == 0) rOut else rIn
            val a = Math.PI * i / 8 - Math.PI / 2
            val x = cx + (r * kotlin.math.cos(a)).toFloat()
            val y = cy + (r * kotlin.math.sin(a)).toFloat()
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        path.close()
        canvas.drawPath(path, fill)
        canvas.drawPath(path, gold)
        canvas.drawCircle(cx, cy, rOut * 0.58f, gold)
    }
}
