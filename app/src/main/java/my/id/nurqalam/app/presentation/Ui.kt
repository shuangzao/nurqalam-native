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
import android.view.Gravity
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
import com.google.android.material.snackbar.Snackbar
import my.id.nurqalam.app.R
import my.id.nurqalam.app.presentation.components.noorBg
import my.id.nurqalam.app.presentation.components.NoorButton
import my.id.nurqalam.app.presentation.components.NoorButtonStyle
import my.id.nurqalam.app.presentation.components.NoorChipRow
import my.id.nurqalam.app.presentation.components.NoorSearchField
import my.id.nurqalam.app.presentation.components.NoorSheet
import my.id.nurqalam.app.presentation.components.NoorTextField

// ── NurQalam design system v2 "Noor" ─────────────────────────────────────
// Threads-dark canvas, emerald hero, gold accent. No stock Material look:
// every component below is customised (shape, type, spacing, motion).

fun Context.dp(v: Int) = (v * resources.displayMetrics.density).toInt()

/** Tinggi status bar (px) diisi MainActivity; scene full-bleed naik
 *  sejauh ini agar gambar sampai atas di belakang status bar. */
object SceneInsets { var statusPx: Int = 0 }
fun Context.color(id: Int) = ContextCompat.getColor(this, id)

private var stagger = 0
fun View.riseIn() {
    val delay = (stagger++ % 8) * 45L
    alpha = 0f; translationY = context.dp(16).toFloat()
    post {
        animate().alpha(1f).translationY(0f).setStartDelay(delay)
            .setDuration(420).setInterpolator(android.view.animation.OvershootInterpolator(0.55f)).start()
    }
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
    this.text = text; textSize = 14f; setLineSpacing(0f, 1.35f)
    setTextColor(color(R.color.muted))
    layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(16) }
}

fun Context.bodyText(text: String, size: Float = 15f): TextView = TextView(this).apply {
    this.text = text; textSize = size; setLineSpacing(0f, 1.38f)
    setTextColor(color(R.color.text))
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
    return TextView(this).apply {
        text = styled; textSize = size
        setLineSpacing(0f, ReadingSettings.lineHeight(this@contentText))
        includeFontPadding = true
        setTextColor(color(R.color.text))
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
    return TextView(ctx).apply {
    this.text = if (ReadingSettings.tajwid(ctx))
        ReadingSettings.tajwidColorize(ctx, text) else text
    textSize = ReadingSettings.scaledArab(ctx, size); gravity = Gravity.END
    typeface = ReadingSettings.typeface(ctx)
    includeFontPadding = true
    setLineSpacing(0f, ReadingSettings.lineHeight(ctx))
    setTextColor(color(R.color.text))
    layoutParams = LinearLayout.LayoutParams(-1, -2).apply {
        topMargin = dp(6); bottomMargin = dp(6)
    }
    }
}

// ── Page header: scene full-bleed di semua halaman detail/fitur ────────
fun Context.pageHeader(eyebrowText: String, titleText: String, subText: String? = null, icon: Int? = null): FrameLayout =
    sceneHeader(
        R.drawable.scene_mosque, eyebrowText, titleText, subText,
        heightDp = 248, coverBackBar = true
    )

// ── Scene header: foto realistis di belakang judul, gradient blend ─────
// menyatu ke bg (fade mask bawah + gelap kiri), eyebrow emas + garis,
// judul besar, sub — pola referensi Kompas/Qur'an/Ramadhan.
fun Context.sceneHeader(
    sceneRes: Int, eyebrowText: String, titleText: String, subText: String?,
    serifTitle: Boolean = true, pillText: String? = null,
    bleedDp: Int = 12, topBleedDp: Int = 14, heightDp: Int = 296,
    topBar: View? = null, pillEyebrow: Boolean = false,
    overlayRes: Int? = null, coverBackBar: Boolean = false,
    eyebrowIconRes: Int? = null, pillIconRes: Int? = null
): FrameLayout = FrameLayout(this).apply {
    layoutParams = LinearLayout.LayoutParams(-1, dp(heightDp)).apply {
        // Full-bleed: lewati padding wrapper sampai tepi kiri-kanan dan
        // naik ke belakang status bar; gradient blend hanya di bawah.
        leftMargin = -dp(bleedDp); rightMargin = -dp(bleedDp)
        topMargin = -(SceneInsets.statusPx + dp(topBleedDp) +
            if (coverBackBar) dp(80) else 0)
        bottomMargin = dp(6)
    }
    post {
        // Hanya root + ScrollView yang boleh bleed; container/activity
        // tetap clip agar konten tidak tembus menimpa bottom nav.
        var par = parent as? ViewGroup
        var depth = 0
        while (par != null && depth < 2) {
            par.clipChildren = false; par.clipToPadding = false
            par = par.parent as? ViewGroup
            depth++
        }
        if (coverBackBar) {
            val p = parent as? ViewGroup
            val idx = p?.indexOfChild(this) ?: -1
            if (p != null && idx > 0) p.getChildAt(idx - 1).bringToFront()
        }
    }
    addView(ImageView(context).apply {
        setImageResource(sceneRes); scaleType = ImageView.ScaleType.CENTER_CROP
        layoutParams = FrameLayout.LayoutParams(-1, -1)
    })
    // Gradient blend vertikal: scene memudar menyatu ke bg di bawah.
    addView(View(context).apply {
        background = android.graphics.drawable.GradientDrawable(
            android.graphics.drawable.GradientDrawable.Orientation.TOP_BOTTOM,
            intArrayOf(0x5904120D, 0x0004120D, 0x8004120D.toInt(), 0xFF04120D.toInt())
        ).apply { setGradientCenter(0.5f, 0.72f) }
        layoutParams = FrameLayout.LayoutParams(-1, -1)
    })
    // Gelap kiri agar judul terbaca, kanan scene tetap bercahaya.
    addView(View(context).apply {
        background = android.graphics.drawable.GradientDrawable(
            android.graphics.drawable.GradientDrawable.Orientation.LEFT_RIGHT,
            intArrayOf(0xB304120D.toInt(), 0x3304120D, 0x0004120D)
        )
        layoutParams = FrameLayout.LayoutParams(-1, -1)
    })
    // Ornamen lengkung mihrab emas tipis pojok kiri atas (referensi).
    addView(ImageView(context).apply {
        setImageResource(R.drawable.ornament_mihrab)
        scaleType = ImageView.ScaleType.FIT_START
        alpha = 0.55f
        layoutParams = FrameLayout.LayoutParams(dp(150), dp(110),
            Gravity.TOP or Gravity.START)
    })
    if (overlayRes != null) addView(ImageView(context).apply {
        setImageResource(overlayRes)
        scaleType = ImageView.ScaleType.FIT_END
        layoutParams = FrameLayout.LayoutParams(dp(150), dp(120),
            Gravity.BOTTOM or Gravity.END)
    })
    addView(LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(18), dp(16), dp(18), dp(10))
        layoutParams = FrameLayout.LayoutParams(-1, -1)
        if (SceneInsets.statusPx > 0) addView(View(context).apply {
            layoutParams = LinearLayout.LayoutParams(-1, SceneInsets.statusPx)
        })
        if (topBar != null) addView(topBar)
        addView(View(context).apply {
            layoutParams = LinearLayout.LayoutParams(-1, 0, 1f)
        })
        addView(LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            if (pillEyebrow) {
                background = android.graphics.drawable.GradientDrawable(
                    android.graphics.drawable.GradientDrawable.Orientation.TOP_BOTTOM,
                    intArrayOf(0xCC0A2018.toInt(), 0x9904120D.toInt())
                ).apply {
                    cornerRadius = dp(999).toFloat()
                    setStroke(maxOf(1, dp(1)), 0xB3E8C476.toInt())
                }
                setPadding(dp(12), dp(6), dp(14), dp(6))
                layoutParams = LinearLayout.LayoutParams(-2, -2)
            }
            if (eyebrowIconRes != null) addView(ImageView(context).apply {
                setImageResource(eyebrowIconRes)
                scaleType = ImageView.ScaleType.FIT_CENTER
                layoutParams = LinearLayout.LayoutParams(dp(26), dp(26)).apply {
                    rightMargin = dp(8)
                }
            }) else addView(RosetteView(context).apply {
                layoutParams = LinearLayout.LayoutParams(dp(18), dp(18)).apply {
                    rightMargin = dp(8)
                }
            })
            addView(TextView(context).apply {
                text = eyebrowText.uppercase(); textSize = 11.5f
                letterSpacing = 0.20f
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                setTextColor(color(R.color.accent))
                setShadowLayer(6f, 0f, 1f, 0xCC000000.toInt())
            })
            addView(View(context).apply {
                background = android.graphics.drawable.GradientDrawable(
                    android.graphics.drawable.GradientDrawable.Orientation.LEFT_RIGHT,
                    intArrayOf(0xCCE8C476.toInt(), 0x00000000))
                layoutParams = LinearLayout.LayoutParams(dp(64), maxOf(1, dp(1))).apply {
                    leftMargin = dp(12)
                }
            })
        })
        addView(TextView(context).apply {
            text = titleText
            textSize = when {
                titleText.length > 24 -> 27f
                titleText.length > 17 -> 32f
                else -> 40f
            }
            letterSpacing = -0.01f
            maxLines = 1; ellipsize = android.text.TextUtils.TruncateAt.END
            typeface = if (serifTitle) Typeface.create("serif", Typeface.BOLD)
                else Typeface.create("sans-serif-medium", Typeface.BOLD)
            setTextColor(color(R.color.text))
            setShadowLayer(10f, 0f, 2f, 0xCC000000.toInt())
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(4) }
        })
        if (subText != null) addView(TextView(context).apply {
            text = subText; textSize = 14f; setLineSpacing(0f, 1.35f)
            setTextColor(0xFFE8EFE9.toInt())
            setShadowLayer(8f, 0f, 1f, 0xCC000000.toInt())
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply {
                topMargin = dp(5); rightMargin = dp(96)
            }
        })
        if (pillText != null) addView(LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            setBackgroundResource(R.drawable.bg_chip_pill)
            setPadding(dp(12), dp(6), dp(14), dp(6))
            layoutParams = LinearLayout.LayoutParams(-2, -2).apply { topMargin = dp(10) }
            if (pillIconRes != null) addView(ImageView(context).apply {
                setImageResource(pillIconRes)
                setColorFilter(color(R.color.accent))
                layoutParams = LinearLayout.LayoutParams(dp(15), dp(15)).apply {
                    rightMargin = dp(6)
                }
            })
            addView(TextView(context).apply {
                text = pillText; textSize = 12.5f
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                setTextColor(color(R.color.text))
            })
        })
    })
    riseIn()
}

// Circular back button bar for pushed screens.
fun Context.aaButton(onAa: () -> Unit): FrameLayout =
    FrameLayout(this).apply {
        setBackgroundResource(R.drawable.bg_glass_circle)
        isClickable = true; isFocusable = true; pressScale()
        contentDescription = "Pengaturan visual Arab"
        setOnClickListener { onAa() }
        layoutParams = LinearLayout.LayoutParams(dp(44), dp(44))
        addView(TextView(context).apply {
            text = "Aa"; textSize = 16f; gravity = Gravity.CENTER
            includeFontPadding = false
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            setTextColor(color(R.color.accent))
            layoutParams = FrameLayout.LayoutParams(-1, -1, Gravity.CENTER)
        })
    }

/** Baris Aa pojok kanan atas untuk halaman tab tanpa tombol kembali. */
fun Context.aaHeaderRow(onAa: () -> Unit): LinearLayout =
    LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL or Gravity.END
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
): LinearLayout =
    LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
        layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(18) }
        addView(FrameLayout(context).apply {
            setBackgroundResource(R.drawable.bg_glass_circle)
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
            setTextColor(color(R.color.accent))
            setShadowLayer(6f, 0f, 1f, 0xCC000000.toInt())
            layoutParams = LinearLayout.LayoutParams(-2, -2)
                .apply { leftMargin = dp(14) }
        })
        addView(View(context).apply {
            background = android.graphics.drawable.GradientDrawable(
                android.graphics.drawable.GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf(0xCCE8C476.toInt(), 0x00000000))
            layoutParams = LinearLayout.LayoutParams(0, maxOf(1, dp(1)), 1f)
                .apply { leftMargin = dp(14); rightMargin = dp(10) }
        })
        extraActions.forEach { action ->
            addView(action.apply {
                (layoutParams as? LinearLayout.LayoutParams)?.rightMargin = dp(8)
            })
        }
        if (onAa != null) addView(aaButton(onAa))
    }

// ── Cards ─────────────────────────────────────────────────────────────────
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
        radius = ctx.dp(24).toFloat()
        cardElevation = ctx.dp(5).toFloat()
        strokeWidth = ctx.dp(1)
        strokeColor = 0x80E8C476.toInt()
        setCardBackgroundColor(android.graphics.Color.TRANSPARENT)
        inner.background = android.graphics.drawable.GradientDrawable(
            android.graphics.drawable.GradientDrawable.Orientation.TOP_BOTTOM,
            intArrayOf(0xD9143A2B.toInt(), 0xB30A2018.toInt(), 0xCC06170F.toInt())
        ).apply { cornerRadius = ctx.dp(24).toFloat() }
        rippleColor = android.content.res.ColorStateList.valueOf(ctx.color(R.color.surface2))
        layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = ctx.dp(14) }
        super.addView(inner, FrameLayout.LayoutParams(-1, -2))
        riseIn()
    }

    /** Tambah layer di belakang isi kartu (ornamen hero). */
    fun addLayer(child: View, index: Int) {
        super.addView(child, index, FrameLayout.LayoutParams(-1, -1))
    }
    override fun addView(child: View) {
        (child.parent as? ViewGroup)?.removeView(child); inner.addView(child)
    }
    override fun addView(child: View, params: ViewGroup.LayoutParams) {
        (child.parent as? ViewGroup)?.removeView(child)
        inner.addView(child, params)
    }
}

fun Context.card(): M3Card = M3Card(this)

/** Ornamen arabesque emas menempel pinggiran kiri-kanan kartu,
 *  memudar masuk ke kartu (referensi Ramadhan/Kalender/Zakat). */
fun M3Card.ornamentEdges(alpha: Float = 0.55f): M3Card = apply {
    val ctx = context
    // Hanya pinggiran/sudut, tinggi dibatasi: tengah kartu bersih dan
    // layer match_parent tidak menggelembungkan tinggi kartu.
    val soft = alpha * 0.55f
    listOf(Gravity.TOP or Gravity.START to 1f, Gravity.TOP or Gravity.END to -1f,
        Gravity.BOTTOM or Gravity.START to 1f, Gravity.BOTTOM or Gravity.END to -1f
    ).forEach { (g, flip) ->
        addLayer(ImageView(ctx).apply {
            setImageResource(R.drawable.ornament_edge)
            scaleType = ImageView.ScaleType.FIT_START
            scaleX = flip
            if (g and Gravity.BOTTOM != 0) scaleY = -1f
            this.alpha = soft
            layoutParams = FrameLayout.LayoutParams(ctx.dp(44), ctx.dp(104), g)
        }, 0)
    }
    listOf(Gravity.BOTTOM or Gravity.START to 1f,
        Gravity.BOTTOM or Gravity.END to -1f).forEach { (g, flip) ->
        addLayer(ImageView(ctx).apply {
            setImageResource(R.drawable.ornament_corner)
            scaleType = ImageView.ScaleType.FIT_END
            scaleX = flip; this.alpha = soft * 0.9f
            layoutParams = FrameLayout.LayoutParams(ctx.dp(76), ctx.dp(58), g)
        }, 0)
    }
}

/** Siluet masjid hitam opacity + gradient blend di kaki kartu. */
fun M3Card.silhouetteFoot(heightDp: Int = 72, alpha: Float = 0.6f,
    endOnly: Boolean = false): M3Card = apply {
    val ctx = context
    addLayer(ImageView(ctx).apply {
        setImageResource(R.drawable.silhouette_masjid)
        scaleType = ImageView.ScaleType.CENTER_CROP
        this.alpha = alpha
        layoutParams = if (endOnly)
            FrameLayout.LayoutParams(ctx.dp(190), ctx.dp(heightDp),
                Gravity.BOTTOM or Gravity.END)
        else FrameLayout.LayoutParams(-1, ctx.dp(heightDp), Gravity.BOTTOM)
    }, 0)
}

/** Divider garis emas gradien + rosette di tengah. */
fun Context.goldDivider(diamond: Boolean = false): LinearLayout = LinearLayout(this).apply {
    orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
    layoutParams = LinearLayout.LayoutParams(-1, -2).apply {
        topMargin = dp(10); bottomMargin = dp(10)
    }
    fun garis(kiri: Boolean) = View(context).apply {
        background = android.graphics.drawable.GradientDrawable(
            if (kiri) android.graphics.drawable.GradientDrawable.Orientation.LEFT_RIGHT
            else android.graphics.drawable.GradientDrawable.Orientation.RIGHT_LEFT,
            intArrayOf(0x00000000, 0xB3E8C476.toInt()))
        layoutParams = LinearLayout.LayoutParams(0, maxOf(1, dp(1)), 1f)
    }
    addView(garis(true))
    if (diamond) addView(View(context).apply {
        background = android.graphics.drawable.GradientDrawable().apply {
            shape = android.graphics.drawable.GradientDrawable.RECTANGLE
            setColor(0xFFE8C476.toInt())
        }
        rotation = 45f
        layoutParams = LinearLayout.LayoutParams(dp(8), dp(8)).apply {
            leftMargin = dp(12); rightMargin = dp(12)
        }
    }) else addView(RosetteView(context).apply {
        layoutParams = LinearLayout.LayoutParams(dp(20), dp(20)).apply {
            leftMargin = dp(12); rightMargin = dp(12)
        }
    })
    addView(garis(false))
}

// Hero card netral Threads dark; aksen hanya teks/ikon/progress.
fun Context.heroCard(): M3Card = M3Card(this).apply {
    setCardBackgroundColor(android.graphics.Color.TRANSPARENT)
    strokeColor = color(R.color.hairline)
    inner.background = ContextCompat.getDrawable(context, R.drawable.bg_hero)
    inner.setPadding(dp(20), dp(18), dp(20), dp(18))
}

// ── Section header with gold rule ─────────────────────────────────────────
fun Context.sectionHeader(text: String, desc: String? = null,
    trailingIconRes: Int? = null, onTrailing: (() -> Unit)? = null): LinearLayout =
    LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        layoutParams = LinearLayout.LayoutParams(-1, -2).apply {
            topMargin = dp(20); bottomMargin = dp(10)
        }
        addView(LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            addView(RosetteView(context).apply {
                layoutParams = LinearLayout.LayoutParams(dp(20), dp(20)).apply { rightMargin = dp(9) }
            })
            addView(TextView(context).apply {
                this.text = text; textSize = 19f; letterSpacing = -0.01f
                maxLines = 1; ellipsize = android.text.TextUtils.TruncateAt.END
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                setTextColor(color(R.color.text))
            })
            addView(View(context).apply {
                setBackgroundColor(color(R.color.hairline))
                layoutParams = LinearLayout.LayoutParams(0, maxOf(1, dp(1) / 2), 1f).apply {
                    leftMargin = dp(12)
                }
            })
            if (trailingIconRes != null) addView(ImageView(context).apply {
                setImageResource(trailingIconRes)
                setColorFilter(color(R.color.accent))
                isClickable = true; isFocusable = true; pressScale()
                contentDescription = "Pengaturan"
                setPadding(dp(6), dp(6), dp(6), dp(6))
                layoutParams = LinearLayout.LayoutParams(dp(34), dp(34)).apply {
                    leftMargin = dp(6)
                }
                setOnClickListener { onTrailing?.invoke() }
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
                        minimumHeight = dp(96)
                        contentDescription = f.label
                        addView(ImageView(context).apply {
                            setImageResource(f.icon)
                            scaleType = ImageView.ScaleType.FIT_CENTER
                            layoutParams = LinearLayout.LayoutParams(dp(56), dp(56))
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
fun Context.listRow(icon: Int?, judul: String, desc: String?, selected: Boolean = false, onClick: (() -> Unit)? = null): LinearLayout =
    LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
        setPadding(dp(2), dp(13), dp(2), dp(13))
        minimumHeight = dp(64)
        if (onClick != null) {
            isClickable = true; isFocusable = true; pressScale()
            foreground = ContextCompat.getDrawable(context, R.drawable.bg_nav_ripple)
            setOnClickListener { onClick() }
        }
        if (icon != null) addView(ImageView(context).apply {
            setImageResource(icon); scaleType = ImageView.ScaleType.FIT_CENTER
            layoutParams = LinearLayout.LayoutParams(dp(48), dp(48)).apply { rightMargin = dp(12) }
        })
        addView(LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
            addView(TextView(context).apply {
                text = judul; textSize = 16f; maxLines = 2
                ellipsize = android.text.TextUtils.TruncateAt.END
                setLineSpacing(0f, 1.20f)
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                setTextColor(color(R.color.text))
            })
            if (desc != null) addView(TextView(context).apply {
                text = desc; textSize = 13f; setTextColor(color(R.color.muted))
                maxLines = 3; ellipsize = android.text.TextUtils.TruncateAt.END
                setLineSpacing(0f, 1.30f)
                layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(2) }
            })
        })
        if (selected) addView(ImageView(context).apply {
            // Checklist terpilih: icon Lucide check dalam lingkaran emas,
            // bukan teks centang.
            setImageResource(R.drawable.ic_lucide_check)
            setColorFilter(color(R.color.on_accent))
            background = noorBg(R.color.accent, 999)
            setPadding(dp(6), dp(6), dp(6), dp(6))
            contentDescription = "Terpilih"
            layoutParams = LinearLayout.LayoutParams(dp(28), dp(28))
        }) else if (onClick != null) addView(ImageView(context).apply {
            setImageResource(R.drawable.ic_lucide_chevron_right)
            setColorFilter(color(R.color.muted))
            layoutParams = LinearLayout.LayoutParams(dp(20), dp(20))
        })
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
    hint: String, number: Boolean = false, label: String? = null,
    pill: Boolean = false
): NoorTextField = NoorTextField(this, hint, label = label, number = number,
    pill = pill)

fun Context.chipRow(labels: List<String>, selected: Int = 0, onPick: (Int) -> Unit): NoorChipRow =
    NoorChipRow(this, labels, selected, onPick)

fun Context.searchBar(hint: String): NoorSearchField = NoorSearchField(this, hint)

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
    // Garis gradien emas memudar menyatu background kartu
    fun garis(kiri: Boolean) = View(context).apply {
        background = android.graphics.drawable.GradientDrawable(
            if (kiri) android.graphics.drawable.GradientDrawable
                .Orientation.LEFT_RIGHT
            else android.graphics.drawable.GradientDrawable
                .Orientation.RIGHT_LEFT,
            intArrayOf(0x00000000, 0x66D6B25E)
        )
        layoutParams = LinearLayout.LayoutParams(0, maxOf(1, dp(1)), 1f)
    }
    addView(garis(kiri = true))
    addView(TextView(context).apply {
        text = "۞"; textSize = 15f; setTextColor(color(R.color.accent))
        layoutParams = LinearLayout.LayoutParams(-2, -2).apply {
            leftMargin = dp(12); rightMargin = dp(12)
        }
    })
    addView(garis(kiri = false))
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

// Toast gaya Threads: pill gelap melayang di atas bottom nav,
// rosette emas + teks, animasi naik + fade, hilang halus.
fun View.snack(text: String) {
    val ctx = context
    val decor = (ctx as? android.app.Activity)?.window?.decorView as? ViewGroup
        ?: return
    decor.findViewWithTag<View>("noor_toast")?.let { decor.removeView(it) }
    val pill = LinearLayout(ctx).apply {
        tag = "noor_toast"
        orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
        setBackgroundResource(R.drawable.bg_toast_pill)
        setPadding(ctx.dp(14), ctx.dp(11), ctx.dp(18), ctx.dp(11))
        elevation = ctx.dp(8).toFloat()
        addView(RosetteView(ctx).apply {
            layoutParams = LinearLayout.LayoutParams(ctx.dp(20), ctx.dp(20)).apply {
                rightMargin = ctx.dp(10)
            }
        })
        addView(TextView(ctx).apply {
            this.text = text; textSize = 14f; maxLines = 2
            ellipsize = android.text.TextUtils.TruncateAt.END
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            setTextColor(ctx.color(R.color.text))
        })
        layoutParams = FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL)
            .apply {
                bottomMargin = ctx.dp(92); leftMargin = ctx.dp(20); rightMargin = ctx.dp(20)
            }
        alpha = 0f; translationY = ctx.dp(24).toFloat(); scaleX = 0.94f; scaleY = 0.94f
    }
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
    LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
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

fun Context.heroIcon(resId: Int, sizeDp: Int = 62): View = ImageView(this).apply {
    setImageResource(resId); scaleType = ImageView.ScaleType.FIT_CENTER
    layoutParams = LinearLayout.LayoutParams(dp(sizeDp), dp(sizeDp)).apply { bottomMargin = dp(12) }
    riseIn()
}

// ── Progress ring (dzikir / khatam) ───────────────────────────────────────
class RingView(ctx: Context) : View(ctx) {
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
        color = 0xFF8A6A2F.toInt()
    }
    private val arc = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND
    }
    private val glow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }
    // Warna berubah mengikuti progres: emerald -> emas -> hijau terang
    private fun progressColor(p: Float): Int {
        val stops = intArrayOf(0xFFC99B3F.toInt(), 0xFFF0CE7E.toInt(),
            0xFFE8C476.toInt())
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
        // Untaian manik tasbih hijau-emas di sisi kanan bawah ring.
        run {
            val rB = (width - inset * 2) / 2f
            val bead = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.FILL
            }
            for (i in 0..8) {
                val a = Math.toRadians(18.0 + i * 8.5)
                val bx = width / 2f + (rB * kotlin.math.cos(a)).toFloat()
                val by = height / 2f + (rB * kotlin.math.sin(a)).toFloat()
                val rad = stroke * (0.52f + (i % 3) * 0.07f)
                bead.color = if (i % 3 == 2) 0xFFE8C476.toInt()
                    else 0xFF1E6B52.toInt()
                canvas.drawCircle(bx, by, rad, bead)
                bead.color = 0xB3FFFFFF.toInt()
                canvas.drawCircle(bx - rad * 0.35f, by - rad * 0.35f,
                    rad * 0.28f, bead)
            }
        }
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
class RosetteView(ctx: Context) : View(ctx) {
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
