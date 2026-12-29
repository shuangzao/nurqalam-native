package my.id.nurqalam.app.presentation

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.util.AttributeSet
import android.view.View
import android.view.animation.DecelerateInterpolator
import android.widget.ImageView
import android.widget.LinearLayout
import my.id.nurqalam.app.R
import my.id.nurqalam.app.domain.PrayerDay
import java.util.Calendar
import kotlin.math.cos
import kotlin.math.sin

// ── Custom view hero/kartu: dideklarasikan di XML, digambar di sini ──────

/** Gambar gurun dipotong dari bawah: dunes selalu terlihat. */
@android.annotation.SuppressLint("AppCompatCustomView")
class HomeBottomCropImageView : ImageView {
    constructor(ctx: Context) : super(ctx)
    constructor(ctx: Context, attrs: AttributeSet?) : super(ctx, attrs)

    init { scaleType = ScaleType.MATRIX }

    // Scene hanya latar: ukuran intrinsik gambar (1080x760 nodpi) tidak
    // boleh menentukan tinggi kartu. Tanpa ini kartu memanjang mengikuti
    // gambar, arc ketarik vertikal, dan ada ruang kosong besar di bawah
    // timeline. Tinggi kartu murni dari konten teks.
    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        setMeasuredDimension(
            resolveSize(0, widthMeasureSpec),
            resolveSize(0, heightMeasureSpec)
        )
    }

    override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) {
        super.onLayout(changed, l, t, r, b)
        val d = drawable ?: return
        if (width == 0 || d.intrinsicWidth <= 0) return
        val scale = maxOf(
            width.toFloat() / d.intrinsicWidth,
            height.toFloat() / d.intrinsicHeight
        )
        val dx = (width - d.intrinsicWidth * scale) / 2f
        val dy = height - d.intrinsicHeight * scale * 0.96f
        imageMatrix = android.graphics.Matrix().apply {
            setScale(scale, scale)
            postTranslate(dx, dy.coerceAtMost(0f))
        }
    }

    override fun setImageResource(resId: Int) {
        super.setImageResource(resId)
        post { requestLayout() }
    }
}

/** Scrim hero: gradien gelap di atas scene/arc, di bawah teks. */
class HomeHeroVeilView : View {
    constructor(ctx: Context) : super(ctx)
    constructor(ctx: Context, attrs: AttributeSet?) : super(ctx, attrs)

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)

    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) {
        super.onSizeChanged(w, h, ow, oh)
        paint.shader = LinearGradient(
            0f, 0f, 0f, h.toFloat(),
            intArrayOf(
                0x6605080F, 0x1A05080F, 0xF205080F.toInt()),
            null, Shader.TileMode.CLAMP
        )
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), paint)
    }
}

private val homeGlassFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    style = Paint.Style.FILL
}
private val homeGlassStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    style = Paint.Style.STROKE
    color = 0x66F7F3EA
}

private fun Canvas.drawHomeGlass(
    view: View, radiusDp: Int, fillColor: Int
) {
    val ctx = view.context
    val stroke = maxOf(1, ctx.dp(1) / 2).toFloat()
    homeGlassFill.color = fillColor
    homeGlassStroke.strokeWidth = stroke
    val rect = RectF(
        stroke / 2, stroke / 2,
        view.width - stroke / 2, view.height - stroke / 2)
    val radius = ctx.dp(radiusDp).toFloat()
    drawRoundRect(rect, radius, radius, homeGlassFill)
    drawRoundRect(rect, radius, radius, homeGlassStroke)
}

/** Glass pill lokasi/Hijriah di atas scrim, di bawah teksnya sendiri. */
class HomeGlassPillLayout : LinearLayout {
    constructor(ctx: Context) : super(ctx)
    constructor(ctx: Context, attrs: AttributeSet?) : super(ctx, attrs)

    init { setWillNotDraw(false) }

    override fun onDraw(canvas: Canvas) {
        canvas.drawHomeGlass(this, 999, 0xA6000000.toInt())
        super.onDraw(canvas)
    }
}

/** Glass pill countdown: lebih gelap agar teks putih kontras tinggi. */
class HomeGlassCountdownLayout : LinearLayout {
    constructor(ctx: Context) : super(ctx)
    constructor(ctx: Context, attrs: AttributeSet?) : super(ctx, attrs)

    init { setWillNotDraw(false) }

    override fun onDraw(canvas: Canvas) {
        canvas.drawHomeGlass(this, 999, 0xB3000000.toInt())
        super.onDraw(canvas)
    }
}

/** Glass timeline 5 waktu: gelap pekat, teks di atasnya. */
class HomeGlassTimelineLayout : LinearLayout {
    constructor(ctx: Context) : super(ctx)
    constructor(ctx: Context, attrs: AttributeSet?) : super(ctx, attrs)

    init { setWillNotDraw(false) }

    override fun onDraw(canvas: Canvas) {
        canvas.drawHomeGlass(this, 18, 0xD90A0F0D.toInt())
        super.onDraw(canvas)
    }
}

/** Pattern geometri Islami halus: kisi belah ketupat + bintang delapan. */
class HomePatternView : View {
    constructor(ctx: Context) : super(ctx)
    constructor(ctx: Context, attrs: AttributeSet?) : super(ctx, attrs)

    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = context.dp(1).toFloat() * 0.8f
        color = context.color(R.color.accent)
        alpha = 26
    }
    private val dot = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = context.color(R.color.accent)
        alpha = 34
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val step = context.dp(54).toFloat()
        val r = step * 0.30f
        var row = 0
        var y = -step / 2
        while (y < height + step) {
            var x = if (row % 2 == 0) -step / 2 else 0f
            while (x < width + step) {
                val path = Path()
                for (i in 0 until 16) {
                    val rr = if (i % 2 == 0) r else r * 0.72f
                    val a = Math.PI * i / 8 - Math.PI / 2
                    val px = x + (rr * cos(a)).toFloat()
                    val py = y + (rr * sin(a)).toFloat()
                    if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
                }
                path.close()
                canvas.drawPath(path, stroke)
                canvas.drawCircle(x, y, context.dp(1).toFloat() * 1.1f, dot)
                x += step
            }
            y += step * 0.86f
            row++
        }
    }
}

/** Rosette bintang delapan untuk header section. */
class HomeRosetteView : View {
    constructor(ctx: Context) : super(ctx)
    constructor(ctx: Context, attrs: AttributeSet?) : super(ctx, attrs)

    private val gold = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = context.dp(1).toFloat() * 1.4f
        color = context.color(R.color.accent)
    }
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = context.color(R.color.accent_soft)
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val cx = width / 2f; val cy = height / 2f
        val rOut = minOf(cx, cy) - gold.strokeWidth
        val rIn = rOut * 0.72f
        val path = Path()
        for (i in 0 until 16) {
            val r = if (i % 2 == 0) rOut else rIn
            val a = Math.PI * i / 8 - Math.PI / 2
            val x = cx + (r * cos(a)).toFloat()
            val y = cy + (r * sin(a)).toFloat()
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        path.close()
        canvas.drawPath(path, fill)
        canvas.drawPath(path, gold)
        canvas.drawCircle(cx, cy, rOut * 0.58f, gold)
    }
}

/** Ring progres countdown Ramadhan. */
class HomeRingView : View {
    constructor(ctx: Context) : super(ctx)
    constructor(ctx: Context, attrs: AttributeSet?) : super(ctx, attrs)

    var progress: Float = 0f
        set(v) {
            val target = v.coerceIn(0f, 1f)
            android.animation.ValueAnimator.ofFloat(field, target).apply {
                duration = 320
                interpolator = DecelerateInterpolator()
                addUpdateListener {
                    field = it.animatedValue as Float; invalidate()
                }
                start()
            }
        }

    private val track = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND
        color = context.color(R.color.surface2)
    }
    private val arc = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND
    }
    private val glow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }

    private fun progressColor(p: Float): Int {
        val stops = intArrayOf(
            0xFF2E7D6B.toInt(), 0xFFD6B25E.toInt(), 0xFF4CAF7D.toInt())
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
        super.onDraw(canvas)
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
            val cx = width / 2f + (r * cos(a)).toFloat()
            val cy = height / 2f + (r * sin(a)).toFloat()
            glow.alpha = 45
            canvas.drawCircle(cx, cy, stroke * 1.15f, glow)
            glow.alpha = 255
            canvas.drawCircle(cx, cy, stroke * 0.62f, glow)
        }
    }
}

/** Fase bulan dari tanggal Hijriah. */
class HomeMoonPhaseView : View {
    constructor(ctx: Context) : super(ctx)
    constructor(ctx: Context, attrs: AttributeSet?) : super(ctx, attrs)

    var hijriDay: Int = 15
        set(v) { field = v; invalidate() }

    private val light = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL; color = 0xFFF2DFA7.toInt()
    }
    private val dark = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL; color = 0x59000000
    }
    private val ring = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = context.dp(1).toFloat() * 0.8f
        color = 0x66F7F3EA
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val cx = width / 2f; val cy = height / 2f
        val r = minOf(cx, cy) - ring.strokeWidth
        canvas.drawCircle(cx, cy, r, dark)
        val frac = (1 - cos(
            2 * Math.PI * (hijriDay.coerceIn(1, 30) - 1) / 29.5)) / 2
        canvas.save()
        val clip = Path().apply { addCircle(cx, cy, r, Path.Direction.CW) }
        canvas.clipPath(clip)
        val terminator = (1 - 2 * frac).toFloat() * r
        val rect = RectF(cx - r, cy - r, cx + r, cy + r)
        if (hijriDay <= 15) {
            canvas.drawArc(rect, -90f, 180f, true, light)
            val oval = RectF(
                cx - kotlin.math.abs(terminator), cy - r,
                cx + kotlin.math.abs(terminator), cy + r)
            canvas.drawOval(oval, if (frac < 0.5) dark else light)
        } else {
            canvas.drawArc(rect, 90f, 180f, true, light)
            val oval = RectF(
                cx - kotlin.math.abs(terminator), cy - r,
                cx + kotlin.math.abs(terminator), cy + r)
            canvas.drawOval(oval, if (frac < 0.5) dark else light)
        }
        canvas.restore()
        canvas.drawCircle(cx, cy, r, ring)
    }
}

data class HeroPhase(
    val fromRes: Int, val toRes: Int, val fraction: Float,
    val tint: Int, val sunProgress: Float, val nightAlpha: Float
)

internal fun heroPhase(day: PrayerDay): HeroPhase {
    fun min(name: String, fallback: Int): Int =
        day.times.firstOrNull { it.first == name }?.second
            ?.split(":")?.let { it[0].toInt() * 60 + it[1].toInt() }
            ?: fallback
    val subuh = min("Subuh", 270)
    val syuruq = min("Syuruq", 360)
    val dzuhur = min("Dzuhur", 720)
    val ashar = min("Ashar", 930)
    val maghrib = min("Maghrib", 1080)
    val isya = min("Isya", 1170)
    val anchors = listOf(
        subuh to R.drawable.hero_subuh,
        (syuruq + 45) to R.drawable.hero_pagi,
        dzuhur to R.drawable.hero_siang,
        ashar to R.drawable.hero_ashar,
        maghrib to R.drawable.hero_maghrib,
        (isya + 30) to R.drawable.hero_isya
    )
    val tints = listOf(
        0x2E3B2A5E, 0x140E4A3A, 0x0A0E4A3A,
        0x1F7A4A12, 0x336B2410, 0x2E06121F
    )
    val now = Calendar.getInstance()
    val nowMin = now.get(Calendar.HOUR_OF_DAY) * 60f +
        now.get(Calendar.MINUTE) + now.get(Calendar.SECOND) / 60f
    var from = anchors.last(); var to = anchors.first()
    var fromTint = tints.last(); var toTint = tints.first()
    var start = from.first - 24 * 60; var end = to.first
    for (i in anchors.indices) {
        val a = anchors[i]
        val b = anchors[(i + 1) % anchors.size]
        val aMin = a.first
        val bMin = if (b.first > a.first) b.first else b.first + 24 * 60
        val cur = if (nowMin >= aMin) nowMin else nowMin + 24 * 60
        if (cur >= aMin && cur < bMin) {
            from = a; to = b; start = aMin; end = bMin
            fromTint = tints[i]; toTint = tints[(i + 1) % tints.size]
            break
        }
    }
    val cur = if (nowMin >= start) nowMin else nowMin + 24 * 60
    val raw = ((cur - start) / maxOf(1, end - start)).coerceIn(0f, 1f)
    val fraction = raw * raw * (3f - 2f * raw)
    fun lerpColor(a: Int, b: Int, f: Float): Int {
        fun ch(shift: Int): Int {
            val av = (a shr shift) and 0xFF; val bv = (b shr shift) and 0xFF
            return (av + (bv - av) * f).toInt().coerceIn(0, 255)
        }
        return (ch(24) shl 24) or (ch(16) shl 16) or
            (ch(8) shl 8) or ch(0)
    }
    val sunProgress =
        ((nowMin - syuruq) / maxOf(1, maghrib - syuruq)).coerceIn(0f, 1f)
    val nightAlpha = when {
        nowMin >= isya || nowMin < subuh -> 1f
        nowMin >= maghrib -> (nowMin - maghrib) / maxOf(1, isya - maghrib)
        nowMin < syuruq -> 1f - (nowMin - subuh) / maxOf(1, syuruq - subuh)
        else -> 0f
    }.coerceIn(0f, 1f)
    return HeroPhase(
        from.second, to.second, fraction,
        lerpColor(fromTint, toTint, fraction), sunProgress, nightAlpha
    )
}

/**
 * Arc perjalanan matahari/bulan: garis glow berlapis, titik lima waktu
 * sholat berhalo, penanda matahari (siang) / sabit (malam) yang bergerak
 * mengikuti waktu. View ini di home_hero.xml berada di bawah scrim dan
 * di bawah konten teks, jadi tidak pernah menimpa teks.
 */
class HomePrayerArcView : View {
    constructor(ctx: Context) : super(ctx)
    constructor(ctx: Context, attrs: AttributeSet?) : super(ctx, attrs)

    private val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeWidth = context.dp(4).toFloat()
        color = 0xFFE3B95C.toInt()
        alpha = 45
    }
    private val midPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeWidth = context.dp(2).toFloat()
        color = 0xFFE3B95C.toInt()
        alpha = 160
    }
    private val corePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeWidth = context.dp(1).toFloat() * 1.35f
        color = 0xFFF2DFA7.toInt()
        alpha = 255
    }
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }
    private val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 1.5f
        color = 0x66000000
    }
    private val strokePaintSparkle = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeWidth = 1.3f
    }
    private var day: PrayerDay? = null
    private var phase: HeroPhase? = null

    fun update(day: PrayerDay, phase: HeroPhase) {
        this.day = day; this.phase = phase; invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val day = day ?: return
        val phase = phase ?: return
        val w = width.toFloat(); val h = height.toFloat()
        fun min(name: String, fallback: Int): Int =
            day.times.firstOrNull { it.first == name }?.second
                ?.split(":")?.let { it[0].toInt() * 60 + it[1].toInt() }
                ?: fallback
        val subuh = min("Subuh", 270)
        val isya = min("Isya", 1170)
        val now = Calendar.getInstance()
        val nowMin = now.get(Calendar.HOUR_OF_DAY) * 60f +
            now.get(Calendar.MINUTE) + now.get(Calendar.SECOND) / 60f

        if (phase.nightAlpha > 0.05f) {
            fill.color = 0xFFF7F3EA.toInt()
            for (i in 0 until 70) {
                val x = ((i * 173) % 1000) / 1000f * w
                val y = ((i * 97) % 380) / 1000f * h
                fill.alpha = (150 * phase.nightAlpha).toInt()
                canvas.drawCircle(x, y, if (i % 6 == 0) 2f else 1.1f, fill)
            }
            // Bintang sparkle empat arah seperti referensi.
            strokePaintSparkle.color = 0xFFF7F3EA.toInt()
            for ((sxF, syF) in listOf(
                0.10f to 0.30f, 0.86f to 0.22f, 0.72f to 0.42f,
                0.24f to 0.48f, 0.93f to 0.52f
            )) {
                val sx = w * sxF; val sy = h * syF
                val r = context.dp(5).toFloat()
                strokePaintSparkle.alpha =
                    (170 * phase.nightAlpha).toInt()
                canvas.drawLine(sx - r, sy, sx + r, sy, strokePaintSparkle)
                canvas.drawLine(sx, sy - r, sx, sy + r, strokePaintSparkle)
            }
        }

        // Arc emas dangkal persis referensi: dome lebar, puncak di
        // lingkaran masjid tengah (y 64dp), ujung turun ke titik
        // Subuh/Isya (y 150dp) di kolom timeline. Quadratic bezier,
        // bukan ellipse curam.
        val cx = w / 2f
        val pad = context.dp(14).toFloat()
        val colW = (w - pad * 2) / 5f
        val colFirstX = pad + colW / 2f
        val colLastX = w - colFirstX
        // Arc diteruskan melewati titik Subuh/Isya turun ke tepi layar
        // seperti referensi, bukan berhenti di kolom pertama/terakhir.
        val firstX = w * 0.035f
        val lastX = w * 0.965f
        val peakY = context.dp(64).toFloat()
        val endY = context.dp(178).toFloat()
        val ctrlY = 2f * peakY - endY
        val arcPath = android.graphics.Path().apply {
            moveTo(firstX, endY)
            quadTo(cx, ctrlY, lastX, endY)
        }
        canvas.drawPath(arcPath, glowPaint)
        canvas.drawPath(arcPath, midPaint)
        canvas.drawPath(arcPath, corePaint)

        fun pointAt(frac: Float): Pair<Float, Float> {
            val t = frac.coerceIn(0f, 1f)
            val u = 1f - t
            val x = u * u * firstX + 2f * u * t * cx + t * t * lastX
            val y = u * u * endY + 2f * u * t * ctrlY + t * t * endY
            return x to y
        }
        fun fracOf(minute: Int): Float =
            (minute - subuh).toFloat() / maxOf(1, isya - subuh)

        // Penanda bergerak: siang Subuh->Isya, malam Isya->Subuh berikutnya.
        val markerFrac = if (nowMin in subuh.toFloat()..isya.toFloat()) {
            fracOf(nowMin.toInt())
        } else {
            val nightSpan = (24 * 60 - (isya - subuh)).coerceAtLeast(1)
            val elapsed = if (nowMin > isya) nowMin - isya
                else nowMin + 24 * 60 - isya
            (elapsed / nightSpan).coerceIn(0f, 1f)
        }
        val (mx, my) = pointAt(0.10f + markerFrac * 0.80f)
        // Titik emas kecil di arc mengapit tanggal, seperti referensi.
        fill.color = 0xFFF2DFA7.toInt(); fill.alpha = 255
        for (t in listOf(0.255f, 0.745f)) {
            val (dx, dy) = pointAt(t)
            fill.alpha = 90
            canvas.drawCircle(dx, dy, context.dp(5).toFloat(), fill)
            fill.alpha = 255
            canvas.drawCircle(dx, dy, context.dp(3).toFloat() * 0.87f, fill)
        }
        if (phase.nightAlpha > 0.55f) {
            fill.color = 0xFFF2DFA7.toInt(); fill.alpha = 110
            canvas.drawCircle(mx, my, context.dp(7).toFloat(), fill)
            fill.alpha = 255
            canvas.drawCircle(mx, my, context.dp(5).toFloat(), fill)
            fill.color = 0xCC0A1426.toInt()
            canvas.drawCircle(
                mx + context.dp(3).toFloat(), my - context.dp(2).toFloat(),
                context.dp(5).toFloat(), fill)
        } else {
            fill.color = 0xFFFFC456.toInt(); fill.alpha = 110
            canvas.drawCircle(mx, my, context.dp(9).toFloat(), fill)
            fill.alpha = 170
            canvas.drawCircle(mx, my, context.dp(7).toFloat(), fill)
            fill.color = 0xFFFFD98A.toInt(); fill.alpha = 255
            canvas.drawCircle(mx, my, context.dp(5).toFloat(), fill)
            fill.color = 0xFFFFF3D6.toInt()
            canvas.drawCircle(mx, my, context.dp(3).toFloat(), fill)
        }
    }
}



/**
 * Siluet skyline masjid persis referensi Dadan: kubah tengah besar +
 * kubah pendamping, dua menara tinggi berbalcon, bangunan berlapis,
 * jendela kecil menyala emas, glow hangat di horizon, awan gelap di
 * tepi kiri/kanan. Digambar vektor dari koordinat ternormalisasi jadi
 * tajam dan responsif di semua lebar HP. Dipakai di bawah hero dan di
 * dalam kartu countdown (tinggi diatur layout pemanggil).
 */
class HomeSilhouetteView : View {
    constructor(ctx: Context) : super(ctx)
    constructor(ctx: Context, attrs: AttributeSet?) : super(ctx, attrs)

    private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }

    // x, lebar, tinggi bangunan (fraksi lebar/tinggi view), lapis belakang
    private val backBuildings = listOf(
        floatArrayOf(0.00f, 0.10f, 0.34f), floatArrayOf(0.08f, 0.09f, 0.46f),
        floatArrayOf(0.16f, 0.08f, 0.38f), floatArrayOf(0.23f, 0.07f, 0.52f),
        floatArrayOf(0.29f, 0.06f, 0.42f), floatArrayOf(0.64f, 0.06f, 0.44f),
        floatArrayOf(0.70f, 0.07f, 0.54f), floatArrayOf(0.76f, 0.08f, 0.40f),
        floatArrayOf(0.83f, 0.09f, 0.48f), floatArrayOf(0.91f, 0.09f, 0.36f)
    )
    private val frontBuildings = listOf(
        floatArrayOf(0.00f, 0.12f, 0.22f), floatArrayOf(0.10f, 0.10f, 0.30f),
        floatArrayOf(0.19f, 0.09f, 0.24f), floatArrayOf(0.27f, 0.08f, 0.34f),
        floatArrayOf(0.35f, 0.30f, 0.38f), floatArrayOf(0.65f, 0.08f, 0.32f),
        floatArrayOf(0.72f, 0.09f, 0.25f), floatArrayOf(0.80f, 0.10f, 0.31f),
        floatArrayOf(0.89f, 0.11f, 0.23f)
    )

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat(); val h = height.toFloat()
        if (w <= 0f || h <= 0f) return
        val base = h

        // Glow horizon hangat di tengah, di belakang siluet.
        fill.shader = android.graphics.RadialGradient(
            w * 0.5f, base, w * 0.52f,
            intArrayOf(0x59E3B95C, 0x1FE3B95C, 0x00E3B95C),
            floatArrayOf(0f, 0.45f, 1f), Shader.TileMode.CLAMP
        )
        canvas.drawRect(0f, 0f, w, h, fill)
        fill.shader = null

        // Awan gelap tepi kiri/kanan seperti referensi.
        fill.color = 0xFF0A1322.toInt()
        for ((cxF, cyF, rF) in listOf(
            Triple(-0.02f, 0.30f, 0.16f), Triple(0.05f, 0.52f, 0.13f),
            Triple(1.02f, 0.28f, 0.16f), Triple(0.95f, 0.50f, 0.13f)
        )) {
            canvas.drawOval(
                RectF(w * (cxF - rF), h * cyF - w * rF * 0.42f,
                    w * (cxF + rF), h * cyF + w * rF * 0.42f), fill)
        }
        fill.color = 0xFF101B30.toInt()
        for ((cxF, cyF, rF) in listOf(
            Triple(0.01f, 0.24f, 0.11f), Triple(0.99f, 0.22f, 0.11f)
        )) {
            canvas.drawOval(
                RectF(w * (cxF - rF), h * cyF - w * rF * 0.40f,
                    w * (cxF + rF), h * cyF + w * rF * 0.40f), fill)
        }

        fun buildings(list: List<FloatArray>, color: Int) {
            fill.color = color
            for (b in list) {
                canvas.drawRect(
                    w * b[0], base - h * b[2],
                    w * (b[0] + b[1]), base, fill)
            }
        }
        buildings(backBuildings, 0xFF0B1424.toInt())

        fun dome(cxF: Float, baseYF: Float, rF: Float, color: Int) {
            val cx = w * cxF; val by = base - h * baseYF
            val r = w * rF
            val path = Path().apply {
                moveTo(cx - r, by)
                quadTo(cx - r, by - r * 1.05f, cx, by - r * 1.28f)
                quadTo(cx + r, by - r * 1.05f, cx + r, by)
                close()
            }
            fill.color = color
            canvas.drawPath(path, fill)
            // Rim emas tipis di kubah + finial.
            stroke.color = 0xFFE3B95C.toInt(); stroke.alpha = 70
            stroke.strokeWidth = maxOf(1f, w * 0.0022f)
            canvas.drawPath(path, stroke)
            stroke.alpha = 160
            canvas.drawLine(cx, by - r * 1.28f, cx, by - r * 1.52f, stroke)
            fill.color = 0xFFF2DFA7.toInt()
            canvas.drawCircle(cx, by - r * 1.56f, maxOf(1.2f, w * 0.004f), fill)
        }

        fun minaret(cxF: Float, heightF: Float, color: Int) {
            val cx = w * cxF; val top = base - h * heightF
            val half = w * 0.0085f
            fill.color = color
            canvas.drawRect(cx - half, top + h * 0.10f, cx + half, base, fill)
            // Balkon menara.
            canvas.drawRect(
                cx - half * 2.1f, top + h * 0.16f,
                cx + half * 2.1f, top + h * 0.20f, fill)
            canvas.drawRect(
                cx - half * 1.7f, top + h * 0.30f,
                cx + half * 1.7f, top + h * 0.335f, fill)
            // Atap kerucut + finial.
            val spire = Path().apply {
                moveTo(cx - half * 2.3f, top + h * 0.10f)
                lineTo(cx, top)
                lineTo(cx + half * 2.3f, top + h * 0.10f)
                close()
            }
            canvas.drawPath(spire, fill)
            stroke.color = 0xFFE3B95C.toInt(); stroke.alpha = 90
            stroke.strokeWidth = maxOf(1f, w * 0.002f)
            canvas.drawLine(cx, top, cx, top - h * 0.045f, stroke)
            fill.color = 0xFFF2DFA7.toInt()
            canvas.drawCircle(cx, top - h * 0.055f, maxOf(1.1f, w * 0.0036f), fill)
        }

        // Menara belakang + kubah pendamping belakang.
        minaret(0.205f, 0.78f, 0xFF0B1424.toInt())
        minaret(0.795f, 0.78f, 0xFF0B1424.toInt())
        dome(0.30f, 0.40f, 0.045f, 0xFF0B1424.toInt())
        dome(0.70f, 0.40f, 0.045f, 0xFF0B1424.toInt())

        buildings(frontBuildings, 0xFF04070D.toInt())

        // Dua menara utama mengapit kubah tengah.
        minaret(0.345f, 0.98f, 0xFF04070D.toInt())
        minaret(0.655f, 0.98f, 0xFF04070D.toInt())
        dome(0.425f, 0.38f, 0.040f, 0xFF04070D.toInt())
        dome(0.575f, 0.38f, 0.040f, 0xFF04070D.toInt())
        dome(0.50f, 0.38f, 0.068f, 0xFF04070D.toInt())

        // Jendela kecil menyala emas, deterministik.
        fill.color = 0xFFF2C96B.toInt()
        var seed = 1234567
        fun rnd(): Float {
            seed = (seed * 1103515245 + 12345) and 0x7fffffff
            return seed / 0x7fffffff.toFloat()
        }
        repeat(46) {
            val xF = 0.06f + rnd() * 0.88f
            val yF = 0.06f + rnd() * 0.30f
            fill.alpha = 90 + (rnd() * 140).toInt()
            val ww = maxOf(1.4f, w * 0.0045f)
            canvas.drawRect(
                w * xF, base - h * yF,
                w * xF + ww, base - h * yF + ww * 1.7f, fill)
        }
        fill.alpha = 255
    }
}
