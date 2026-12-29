package my.id.nurqalam.app.presentation.components

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.TextPaint
import android.text.style.BackgroundColorSpan
import android.text.style.ClickableSpan
import android.view.View
import android.text.style.ForegroundColorSpan
import android.text.style.LeadingMarginSpan
import android.text.style.MetricAffectingSpan
import android.text.style.ReplacementSpan
import android.text.style.RelativeSizeSpan
import android.text.style.StrikethroughSpan
import android.text.style.StyleSpan
import android.text.style.TypefaceSpan
import android.text.style.UnderlineSpan
import my.id.nurqalam.app.R
import my.id.nurqalam.app.presentation.arabTypeface
import my.id.nurqalam.app.presentation.color
import my.id.nurqalam.app.presentation.dp

/**
 * Renderer markdown NurQalam — komponen terpisah & reusable.
 * Bukan teks polos: heading berjenjang, tebal/miring, daftar bullet &
 * nomor dengan hanging indent, kutipan bergaris emas, kode inline &
 * blok, tabel jadi baris rapi, checkbox, tautan, sitasi [QS 2:255]
 * jadi chip emas, dan teks Arab otomatis font Amiri lebih besar.
 */
fun Context.noorMarkdown(
    raw: String,
    onAyat: ((Int, Int) -> Unit)? = null,
    onHadith: ((String, Int) -> Unit)? = null,
    inlineActions: List<Pair<String, () -> Unit>> = emptyList()
): CharSequence {
    citationAyat = onAyat; citationHadith = onHadith
    val out = SpannableStringBuilder()
    val lines = raw.replace("\r\n", "\n").lines()
    var inCode = false
    var first = true
    var pendingBlank = false
    var prevKind = ""
    var lastNumber = 0
    var lastNumberLevel = -1
    // Kutipan berurutan (> ... > ...) digabung satu blok agar bar-nya utuh.
    var quoteStart = -1
    var quoteSpan: NoorQuoteSpan? = null
    var prevWasQuote = false
    // Posisi sisip tombol menu inline: tepat setelah kalimat yang
    // menyebut menu/buka dan diakhiri titik dua (mis. "Silakan buka
    // menu jadwal salat di NurQalam:") — tombolnya sebaris teks di
    // situ, bukan blok terpisah di bawah jawaban.
    var menuInsertPos = -1

    /** Pindah blok. Baris kosong di sumber TIDAK jadi baris kosong penuh,
     *  hanya spacer kecil (0,22× ukuran teks) agar paragraf compact.
     *  Tanpa baris kosong antar-blok (mis. antar-item list) cukup 1 newline. */
    fun breakBefore(gap: Float = 0.22f, forceGap: Boolean = false) {
        if (first) { first = false; pendingBlank = false; return }
        out.append("\n")
        if (pendingBlank || forceGap) {
            val st = out.length
            out.append(" ")
            out.span(RelativeSizeSpan(gap), st)
            out.append("\n")
        }
        pendingBlank = false
    }
    fun newline() = breakBefore()

    for (rawLine in lines) {
        val line = rawLine.trimEnd()
        // Normalisasi: spasi ganda diringkas, indentasi dihitung untuk list bersarang.
        val s = line.trim().replace(Regex("[ \\t]{2,}"), " ")
        val indent = line.takeWhile { it == ' ' }.length +
            line.takeWhile { it == '\t' }.length * 2
        val level = (indent / 2).coerceIn(0, 3)
        val wasQuote = prevWasQuote
        prevWasQuote = false

        if (s.startsWith("```")) { inCode = !inCode; continue }
        if (inCode) {
            newline()
            val start = out.length
            out.append(line.ifEmpty { " " })
            out.span(TypefaceSpan("monospace"), start)
            out.span(RelativeSizeSpan(0.88f), start)
            out.span(BackgroundColorSpan(color(R.color.surface2)), start)
            prevKind = "code"
            continue
        }
        if (s.isEmpty()) {
            // Berapa pun baris kosong berurutan = satu pemisah paragraf kecil.
            if (!first) pendingBlank = true
            continue
        }

        // Sitasi yang ditulis AI di baris sendiri tepat setelah kutipan/
        // paragraf (mis. > "..." lalu > [QS 2:153], atau "..." lalu
        // [QS 2:153]) BUKAN blok baru: gabung inline sebaris di akhir
        // kutipan dengan satu spasi, tanpa newline sama sekali.
        val citationOnly = s.replace(Regex("^>+\\s*"), "")
        if (!first && out.isNotEmpty() &&
            citationOnly.matches(
                Regex("^\\[(?:QS|HR\\.?|HR)[^\\]]*\\][.!]?$")
            ) &&
            prevKind in setOf("para", "quote", "list", "numbered")
        ) {
            pendingBlank = false
            out.append(" ")
            appendInlineTo(out, citationOnly)
            if (prevKind == "quote" && quoteStart >= 0) {
                // Perpanjang blok kutipan agar sitasi tetap di dalam
                // latar/bar blockquote yang sama, sebaris dengan teksnya.
                quoteSpan?.let { out.removeSpan(it) }
                val span = NoorQuoteSpan(
                    color(R.color.accent), color(R.color.surface),
                    dp(3).toFloat(), dp(12).toFloat(), dp(6).toFloat(),
                    quoteStart, out.length
                )
                quoteSpan = span
                out.span(span, quoteStart)
                prevWasQuote = true
            }
            continue
        }

        // Garis pemisah ---
        if (s.matches(Regex("^(-{3,}|\\*{3,}|_{3,})$"))) {
            newline()
            val start = out.length
            out.append("─".repeat(28))
            out.span(ForegroundColorSpan(color(R.color.hairline)), start)
            out.span(RelativeSizeSpan(0.7f), start)
            prevKind = "other"
            continue
        }
        // Baris tabel | a | b | — separator dibuang, header ditebalkan
        if (s.startsWith("|") && s.endsWith("|")) {
            val cells = s.trim('|').split("|").map { it.trim() }
            if (cells.all { it.matches(Regex("^:?-{2,}:?$")) }) continue
            newline()
            val start = out.length
            out.append("•  ")
            out.span(ForegroundColorSpan(color(R.color.accent)), start)
            appendInlineTo(out, cells.joinToString("  —  "))
            out.span(LeadingMarginSpan.Standard(dp(6), dp(19)), start)
            prevKind = "table"
            continue
        }
        // Heading # ## ### (spasi setelah # opsional, # penutup dibuang)
        val heading = Regex("^(#{1,3})(?:\\s+|(?=[A-Z]))(.+?)\\s*#*$").find(s)
        if (heading != null) {
            breakBefore(0.35f, forceGap = prevKind != "heading")
            val hLevel = heading.groupValues[1].length
            val start = out.length
            appendInlineTo(out, heading.groupValues[2])
            out.span(StyleSpan(Typeface.BOLD), start)
            out.span(
                RelativeSizeSpan(when (hLevel) { 1 -> 1.28f; 2 -> 1.16f; else -> 1.06f }),
                start
            )
            if (hLevel >= 2) out.span(ForegroundColorSpan(color(R.color.accent)), start)
            prevKind = "heading"
            continue
        }
        // Kutipan > ... — blok rapi: bar aksen utuh + latar lembut.
        // Baris kutipan berurutan digabung dalam satu span/blok yang sama.
        if (s.startsWith(">")) {
            prevWasQuote = true
            newline()
            val start = out.length
            if (!wasQuote || quoteStart < 0) quoteStart = start
            appendInlineTo(out, s.replace(Regex("^>+\\s*"), ""))
            // Ganti span lama dengan span yang mencakup seluruh blok kutipan,
            // supaya bar tahu baris pertama & terakhir blok (bukan per baris).
            quoteSpan?.let { out.removeSpan(it) }
            val span = NoorQuoteSpan(
                color(R.color.accent), color(R.color.surface),
                dp(3).toFloat(), dp(12).toFloat(), dp(6).toFloat(),
                quoteStart, out.length
            )
            quoteSpan = span
            out.span(span, quoteStart)
            out.span(ForegroundColorSpan(color(R.color.text)), start)
            prevKind = "quote"
            continue
        }
        // List rapi: marker di kolom kiri, teks & baris wrap sejajar
        // (hanging indent), level bersarang mengikuti indentasi sumber.
        val nest = level * 16
        // Checkbox - [ ] / - [x]
        val check = Regex("^[-*•]\\s+\\[([ xX])\\]\\s+(.*)$").find(s)
        if (check != null) {
            newline()
            val start = out.length
            val done = check.groupValues[1].lowercase() == "x"
            out.append(if (done) "☑  " else "☐  ")
            out.span(ForegroundColorSpan(color(R.color.accent)), start)
            val textStart = out.length
            appendInlineTo(out, check.groupValues[2])
            if (done) {
                out.span(StrikethroughSpan(), textStart)
                out.span(ForegroundColorSpan(color(R.color.muted)), textStart)
            }
            out.span(
                LeadingMarginSpan.Standard(dp(2 + nest), dp(25 + nest)), start
            )
            prevKind = "list"
            continue
        }
        // Bullet - / * / • / – / +
        val bullet = Regex("^[-*•–+]\\s+(.*)$").find(s)
        if (bullet != null) {
            newline()
            val start = out.length
            out.append("•  ")
            out.span(ForegroundColorSpan(color(R.color.accent)), start)
            out.span(StyleSpan(Typeface.BOLD), start)
            appendInlineTo(out, bullet.groupValues[1])
            out.span(
                LeadingMarginSpan.Standard(dp(6 + nest), dp(19 + nest)), start
            )
            prevKind = "list"
            continue
        }
        // Nomor 1. / 1) — urutan dinormalisasi (1. 1. 1. jadi 1. 2. 3.)
        val numbered = Regex("^(\\d{1,3})[.)]\\s+(.*)$").find(s)
        if (numbered != null) {
            newline()
            val written = numbered.groupValues[1].toInt()
            val display =
                if (prevKind == "numbered" && lastNumberLevel == level) lastNumber + 1
                else written
            lastNumber = display; lastNumberLevel = level
            val start = out.length
            out.append("$display.  ")
            out.span(ForegroundColorSpan(color(R.color.accent)), start)
            out.span(StyleSpan(Typeface.BOLD), start)
            appendInlineTo(out, numbered.groupValues[2])
            val rest = 14 + display.toString().length * 8 + nest
            out.span(
                LeadingMarginSpan.Standard(dp(2 + nest), dp(rest)), start
            )
            prevKind = "numbered"
            continue
        }
        // Paragraf: baris lanjutan tanpa baris kosong digabung (soft-wrap),
        // termasuk kelanjutan item list yang menjorok di sumber.
        val continuation = !pendingBlank && !first &&
            (prevKind == "para" ||
                ((prevKind == "list" || prevKind == "numbered") && indent >= 2))
        if (continuation) {
            out.append(" ")
            appendInlineTo(out, s)
        } else {
            breakBefore(forceGap = prevKind == "code" || prevKind == "quote")
            appendInlineTo(out, s)
            prevKind = "para"
        }
        if (menuInsertPos < 0 && s.endsWith(":") &&
            Regex("(?i)\\b(menu|buka|silakan|klik|ketuk)\\b").containsMatchIn(s)
        ) menuInsertPos = out.length
    }
    // Tombol menu inline sebaris teks (pill emas clickable), disisipkan
    // setelah kalimat menu bila ada, selain itu di akhir teks jawaban.
    if (inlineActions.isNotEmpty()) {
        val seg = SpannableStringBuilder()
        for ((label, click) in inlineActions) {
            seg.append(" ")
            val start = seg.length
            val text = "› $label"
            seg.append(text)
            seg.span(
                CitationPillSpan(
                    text, color(R.color.accent), color(R.color.on_accent),
                    color(R.color.accent), dp(9).toFloat(), dp(3).toFloat()
                ), start
            )
            seg.span(object : ClickableSpan() {
                override fun onClick(widget: View) = click()
                override fun updateDrawState(ds: TextPaint) {
                    ds.isUnderlineText = false
                }
            }, start)
        }
        if (menuInsertPos in 0..out.length) out.insert(menuInsertPos, seg)
        else out.append(seg)
    }
    return out
}

private fun SpannableStringBuilder.span(span: Any, start: Int, end: Int = length) {
    if (end > start) setSpan(span, start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
}

/** Inline: **tebal** __tebal__ *miring* _miring_ `kode` ~~coret~~
 *  [label](url), sitasi [QS 2:255]/[HR. ...], dan run teks Arab. */
private var citationAyat: ((Int, Int) -> Unit)? = null
private var citationHadith: ((String, Int) -> Unit)? = null

private fun Context.appendInlineTo(out: SpannableStringBuilder, s: String) {
    val token = Regex(
        "(\\*\\*.+?\\*\\*)|(__.+?__)|(\\*[^*]+?\\*)|(_[^_]+?_)|(`[^`]+?`)" +
            "|(~~.+?~~)|(\\[[^\\]]+\\]\\([^)]+\\))" +
            "|(\\[(?:QS|HR\\.?|HR)[^\\]]*\\])"
    )
    var pos = 0
    for (m in token.findAll(s)) {
        if (m.range.first > pos) appendPlain(out, s.substring(pos, m.range.first))
        val t = m.value
        val start = out.length
        when {
            t.startsWith("**") || t.startsWith("__") -> {
                appendInlineTo(out, t.drop(2).dropLast(2))
                out.span(StyleSpan(Typeface.BOLD), start)
            }
            t.startsWith("~~") -> {
                appendInlineTo(out, t.drop(2).dropLast(2))
                out.span(StrikethroughSpan(), start)
                out.span(ForegroundColorSpan(color(R.color.muted)), start)
            }
            t.startsWith("`") -> {
                out.append(t.drop(1).dropLast(1))
                out.span(TypefaceSpan("monospace"), start)
                out.span(RelativeSizeSpan(0.9f), start)
                out.span(BackgroundColorSpan(color(R.color.surface2)), start)
                out.span(ForegroundColorSpan(color(R.color.accent)), start)
            }
            t.startsWith("[") && t.contains("](") -> {
                out.append(t.substring(1, t.indexOf("](")))
                out.span(ForegroundColorSpan(color(R.color.accent)), start)
                out.span(UnderlineSpan(), start)
            }
            t.startsWith("[") -> { // sitasi dalil: pill dark netral membulat, bisa diklik
                val label = "۞ " + t.trim('[', ']').trim()
                out.append(label)
                out.span(
                    CitationPillSpan(
                        label,
                        color(R.color.surface2),
                        color(R.color.text),
                        color(R.color.hairline),
                        dp(7).toFloat(), dp(2).toFloat()
                    ), start
                )
                val qs = Regex("QS\\.?\\s*(\\d{1,3})\\s*[:.]\\s*(\\d{1,3})")
                    .find(t)
                val hr = Regex("HR\\.?\\s+(.+?)\\s+no\\.?\\s*(\\d+)")
                    .find(t)
                val click: (() -> Unit)? = when {
                    qs != null && citationAyat != null -> {
                        val sn = qs.groupValues[1].toInt()
                        val an = qs.groupValues[2].toInt()
                        ({ citationAyat?.invoke(sn, an) })
                    }
                    hr != null && citationHadith != null -> {
                        val kitab = hr.groupValues[1].trim()
                        val nomor = hr.groupValues[2].toInt()
                        ({ citationHadith?.invoke(kitab, nomor) })
                    }
                    else -> null
                }
                if (click != null) out.span(object : ClickableSpan() {
                    override fun onClick(widget: View) = click()
                    override fun updateDrawState(ds: TextPaint) {
                        ds.isUnderlineText = false
                    }
                }, start)
            }
            else -> { // *miring* / _miring_
                appendInlineTo(out, t.drop(1).dropLast(1))
                out.span(StyleSpan(Typeface.ITALIC), start)
            }
        }
        pos = m.range.last + 1
    }
    if (pos < s.length) appendPlain(out, s.substring(pos))
}

/** Teks biasa; run Arab otomatis Amiri + lebih besar agar enak dibaca. */
private fun Context.appendPlain(out: SpannableStringBuilder, s: String) {
    val arab = Regex("[\\u0600-\\u06FF\\u0750-\\u077F\\u08A0-\\u08FF" +
        "\\uFB50-\\uFDFF\\uFE70-\\uFEFF][\\u0600-\\u06FF\\u0750-\\u077F" +
        "\\u08A0-\\u08FF\\uFB50-\\uFDFF\\uFE70-\\uFEFF\\s\\u0640]*")
    var pos = 0
    for (m in arab.findAll(s)) {
        if (m.value.isBlank()) continue
        if (m.range.first > pos) out.append(s.substring(pos, m.range.first))
        val start = out.length
        out.append(m.value.trim())
        out.span(ArabicSpan(my.id.nurqalam.app.presentation.ReadingSettings.typeface(this)), start)
        out.span(RelativeSizeSpan(
            1.35f * my.id.nurqalam.app.presentation.ReadingSettings.arabSize(this) / 29f), start)
        out.span(ForegroundColorSpan(color(R.color.accent)), start)
        pos = m.range.last + 1
    }
    if (pos < s.length) out.append(s.substring(pos))
}

/** Pill dark netral membulat untuk sitasi [QS]/[HR]: bg surface2,
 *  stroke hairline tipis, teks terang tebal — matching bg chat. */
private class CitationPillSpan(
    private val label: String,
    private val bg: Int,
    private val fg: Int,
    private val stroke: Int,
    private val padH: Float,
    private val padV: Float
) : ReplacementSpan() {
    private fun styled(paint: Paint): Paint = Paint(paint).apply {
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        textSize = paint.textSize * 0.82f
        isAntiAlias = true
    }

    override fun getSize(
        paint: Paint, text: CharSequence?, start: Int, end: Int,
        fm: Paint.FontMetricsInt?
    ): Int {
        val p = styled(paint)
        if (fm != null) {
            val f = p.fontMetricsInt
            fm.ascent = f.ascent - padV.toInt()
            fm.descent = f.descent + padV.toInt()
            fm.top = fm.ascent
            fm.bottom = fm.descent
        }
        return (p.measureText(label) + padH * 2).toInt() + 1
    }

    override fun draw(
        canvas: Canvas, text: CharSequence?, start: Int, end: Int,
        x: Float, top: Int, y: Int, bottom: Int, paint: Paint
    ) {
        val p = styled(paint)
        val w = p.measureText(label) + padH * 2
        val f = p.fontMetrics
        val rect = RectF(x, y + f.ascent - padV, x + w, y + f.descent + padV)
        val r = rect.height() / 2f
        canvas.drawRoundRect(rect, r, r, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = bg; style = Paint.Style.FILL
        })
        canvas.drawRoundRect(rect, r, r, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = stroke; style = Paint.Style.STROKE; strokeWidth = padV * 0.45f
        })
        p.color = fg
        canvas.drawText(label, x + padH, y.toFloat(), p)
    }
}

private class ArabicSpan(private val typeface: Typeface) : MetricAffectingSpan() {
    override fun updateDrawState(paint: TextPaint) { paint.typeface = typeface }
    override fun updateMeasureState(paint: TextPaint) { paint.typeface = typeface }
}


/** Blockquote premium: latar surface + bar aksen kiri yang UTUH.
 *
 *  drawLeadingMargin dipanggil PER BARIS tampilan (hasil wrap), jadi
 *  padding vertikal & sudut membulat TIDAK boleh diterapkan di setiap
 *  baris — itu yang membuat bar terlihat putus-putus per baris.
 *  Baris tengah digambar full-height bersudut siku sehingga menyambung
 *  tanpa celah; membulat + inset hanya di baris pertama & terakhir blok.
 *  [spanStart]/[spanEnd] adalah rentang blok kutipan di teks keseluruhan,
 *  dipakai membedakan baris pertama/terakhir dari baris tengah. */
private class NoorQuoteSpan(
    private val bar: Int,
    private val bg: Int,
    private val barWidth: Float,
    private val gap: Float,
    private val padV: Float,
    private val spanStart: Int,
    private val spanEnd: Int
) : LeadingMarginSpan {
    override fun getLeadingMargin(first: Boolean): Int = (barWidth + gap).toInt()

    override fun drawLeadingMargin(
        c: Canvas, p: Paint, x: Int, dir: Int, top: Int, baseline: Int,
        bottom: Int, text: CharSequence?, start: Int, end: Int,
        first: Boolean, layout: android.text.Layout?
    ) {
        val left = if (dir > 0) x.toFloat() else x - barWidth - gap
        // start/end = rentang baris tampilan ini di dalam teks.
        val isFirstLine = first || start <= spanStart
        val isLastLine = end >= spanEnd
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }

        // Latar lembut selebar area teks: membulat hanya di ujung blok.
        val w = (layout?.width ?: 0).toFloat()
        if (w > 0) {
            paint.color = bg
            drawBlockRect(
                c, RectF(left, top.toFloat(), left + w, bottom.toFloat()),
                padV * 1.6f, isFirstLine, isLastLine, paint
            )
        }
        // Bar aksen: full-height di baris tengah (menyambung tanpa celah),
        // inset + membulat hanya di ujung atas blok pertama & bawah terakhir.
        paint.color = bar
        val barTop = if (isFirstLine) top + padV * 0.4f else top.toFloat()
        val barBottom = if (isLastLine) bottom - padV * 0.4f else bottom.toFloat()
        if (barBottom > barTop) {
            drawBlockRect(
                c, RectF(left, barTop, left + barWidth, barBottom),
                barWidth / 2f, isFirstLine, isLastLine, paint
            )
        }
    }

    /** Rect dengan sudut membulat hanya di sisi atas (baris pertama blok)
     *  dan/atau sisi bawah (baris terakhir); sisi sambungan tetap siku
     *  supaya antar-baris menyatu jadi satu blok utuh. */
    private fun drawBlockRect(
        c: Canvas, rect: RectF, radius: Float,
        roundTop: Boolean, roundBottom: Boolean, paint: Paint
    ) {
        val rt = if (roundTop) radius else 0f
        val rb = if (roundBottom) radius else 0f
        if (rt == 0f && rb == 0f) {
            c.drawRect(rect, paint)
            return
        }
        // Urutan radii Path.addRoundRect: TL, TR, BR, BL (masing-masing x,y).
        val radii = floatArrayOf(rt, rt, rt, rt, rb, rb, rb, rb)
        val path = Path().apply { addRoundRect(rect, radii, Path.Direction.CW) }
        c.drawPath(path, paint)
    }
}
