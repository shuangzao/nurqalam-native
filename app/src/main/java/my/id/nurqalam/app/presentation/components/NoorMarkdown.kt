package my.id.nurqalam.app.presentation.components

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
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
import android.text.style.QuoteSpan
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
    onHadith: ((String, Int) -> Unit)? = null
): CharSequence {
    citationAyat = onAyat; citationHadith = onHadith
    val out = SpannableStringBuilder()
    val lines = raw.replace("\r\n", "\n").lines()
    var inCode = false
    var blankRun = 0
    var first = true

    fun newline() { if (!first) out.append("\n"); first = false }

    for (rawLine in lines) {
        val line = rawLine.trimEnd()
        val s = line.trim()

        if (s.startsWith("```")) { inCode = !inCode; continue }
        if (inCode) {
            newline()
            val start = out.length
            out.append(line.ifEmpty { " " })
            out.span(TypefaceSpan("monospace"), start)
            out.span(RelativeSizeSpan(0.88f), start)
            out.span(BackgroundColorSpan(color(R.color.surface2)), start)
            continue
        }
        if (s.isEmpty()) {
            blankRun++
            if (blankRun == 1 && !first) out.append("\n")
            continue
        }
        blankRun = 0

        // Garis pemisah ---
        if (s.matches(Regex("^(-{3,}|\\*{3,}|_{3,})$"))) {
            newline()
            val start = out.length
            out.append("─".repeat(28))
            out.span(ForegroundColorSpan(color(R.color.hairline)), start)
            out.span(RelativeSizeSpan(0.7f), start)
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
            continue
        }
        // Heading # ## ###
        val heading = Regex("^(#{1,3})\\s+(.*)$").find(s)
        if (heading != null) {
            if (!first) out.append("\n")
            newline()
            val level = heading.groupValues[1].length
            val start = out.length
            appendInlineTo(out, heading.groupValues[2])
            out.span(StyleSpan(Typeface.BOLD), start)
            out.span(
                RelativeSizeSpan(when (level) { 1 -> 1.32f; 2 -> 1.2f; else -> 1.08f }),
                start
            )
            if (level >= 2) out.span(ForegroundColorSpan(color(R.color.accent)), start)
            continue
        }
        // Kutipan > ... — blok rapi: bar aksen membulat + latar lembut
        if (s.startsWith(">")) {
            newline()
            val start = out.length
            appendInlineTo(out, s.removePrefix(">").trim())
            out.span(
                NoorQuoteSpan(
                    color(R.color.accent), color(R.color.surface),
                    dp(3).toFloat(), dp(12).toFloat(), dp(6).toFloat()
                ), start
            )
            out.span(ForegroundColorSpan(color(R.color.text)), start)
            continue
        }
        // Checkbox - [ ] / - [x]
        val check = Regex("^[-*]\\s+\\[([ xX])\\]\\s+(.*)$").find(s)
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
            out.span(LeadingMarginSpan.Standard(dp(18), dp(18)), start)
            continue
        }
        // Bullet - / * / •
        val bullet = Regex("^[-*•]\\s+(.*)$").find(s)
        if (bullet != null) {
            newline()
            val start = out.length
            out.append("•  ")
            out.span(ForegroundColorSpan(color(R.color.accent)), start)
            out.span(StyleSpan(Typeface.BOLD), start)
            appendInlineTo(out, bullet.groupValues[1])
            out.span(LeadingMarginSpan.Standard(dp(18), dp(18)), start)
            continue
        }
        // Nomor 1. / 1)
        val numbered = Regex("^(\\d{1,2})[.)]\\s+(.*)$").find(s)
        if (numbered != null) {
            newline()
            val start = out.length
            out.append("${numbered.groupValues[1]}.  ")
            out.span(ForegroundColorSpan(color(R.color.accent)), start)
            out.span(StyleSpan(Typeface.BOLD), start)
            appendInlineTo(out, numbered.groupValues[2])
            out.span(LeadingMarginSpan.Standard(dp(22), dp(22)), start)
            continue
        }
        newline()
        appendInlineTo(out, s)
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
        out.span(ArabicSpan(arabTypeface()), start)
        out.span(RelativeSizeSpan(1.35f), start)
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


/** Blockquote premium: latar surface membulat + bar aksen kiri,
 *  teks menjorok rapi mengikuti baris berikutnya (hanging indent). */
private class NoorQuoteSpan(
    private val bar: Int,
    private val bg: Int,
    private val barWidth: Float,
    private val gap: Float,
    private val padV: Float
) : LeadingMarginSpan {
    override fun getLeadingMargin(first: Boolean): Int = (barWidth + gap).toInt()

    override fun drawLeadingMargin(
        c: Canvas, p: Paint, x: Int, dir: Int, top: Int, baseline: Int,
        bottom: Int, text: CharSequence?, start: Int, end: Int,
        first: Boolean, layout: android.text.Layout?
    ) {
        val left = if (dir > 0) x.toFloat() else x - barWidth - gap
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        // Latar lembut selebar area teks
        paint.color = bg; paint.style = Paint.Style.FILL
        val w = (layout?.width ?: 0).toFloat()
        if (w > 0) {
            val r = padV * 1.6f
            c.drawRoundRect(
                RectF(left, top.toFloat(), left + w, bottom.toFloat()),
                r, r, paint
            )
        }
        // Bar aksen membulat
        paint.color = bar
        val r = barWidth / 2f
        c.drawRoundRect(
            RectF(left, top + padV * 0.4f, left + barWidth, bottom - padV * 0.4f),
            r, r, paint
        )
    }
}
