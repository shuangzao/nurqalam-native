package my.id.nurqalam.app.presentation

import android.content.Context
import android.graphics.Typeface
import android.text.SpannableString
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import my.id.nurqalam.app.R
import my.id.nurqalam.app.presentation.components.NoorSegmented
import my.id.nurqalam.app.presentation.components.NoorSheet
import my.id.nurqalam.app.presentation.components.NoorSlider
import my.id.nurqalam.app.presentation.components.NoorSwitch
import my.id.nurqalam.app.presentation.components.noorBg

/**
 * Pengaturan visual teks Arab GLOBAL: satu pengaturan berlaku sama di
 * Qur'an, doa, hadits, dzikir, panduan, Asmaul Husna, hijaiyah,
 * tafsir, bookmark, dan fitur Arab lain.
 */
object ReadingSettings {
    private fun prefs(ctx: Context) =
        ctx.getSharedPreferences("nurqalam_reading", Context.MODE_PRIVATE)

    fun arabSize(ctx: Context) = prefs(ctx).getFloat("arab", 29f)
    fun latinSize(ctx: Context) = prefs(ctx).getFloat("latin", 14.5f)
    fun artiSize(ctx: Context) = prefs(ctx).getFloat("arti", 14.5f)
    fun showLatin(ctx: Context) = prefs(ctx).getBoolean("latin_on", true)
    fun showArti(ctx: Context) = prefs(ctx).getBoolean("arti_on", true)
    fun tajwid(ctx: Context) = prefs(ctx).getBoolean("tajwid_on", false)
    fun lineHeight(ctx: Context) =
        prefs(ctx).getFloat("line_height", 1.38f).coerceIn(1.15f, 1.85f)
    /** amiri | system | serif */
    fun arabFont(ctx: Context) = prefs(ctx).getString("arab_font", "amiri") ?: "amiri"
    /** ringkas | nyaman | fokus */
    fun comfortMode(ctx: Context) =
        prefs(ctx).getString("comfort_mode", "nyaman") ?: "nyaman"

    data class Visual(
        val arab: Float, val latin: Float, val arti: Float,
        val showLatin: Boolean, val showArti: Boolean, val tajwid: Boolean,
        val lineHeight: Float, val arabFont: String, val comfortMode: String
    )

    fun visual(ctx: Context) = Visual(
        arabSize(ctx), latinSize(ctx), artiSize(ctx),
        showLatin(ctx), showArti(ctx), tajwid(ctx),
        lineHeight(ctx), arabFont(ctx), comfortMode(ctx))

    fun saveVisual(ctx: Context, v: Visual) {
        prefs(ctx).edit()
            .putFloat("arab", v.arab).putFloat("latin", v.latin)
            .putFloat("arti", v.arti).putBoolean("latin_on", v.showLatin)
            .putBoolean("arti_on", v.showArti)
            .putBoolean("tajwid_on", v.tajwid)
            .putFloat("line_height", v.lineHeight.coerceIn(1.15f, 1.85f))
            .putString("arab_font", v.arabFont)
            .putString("comfort_mode", v.comfortMode).apply()
    }

    fun save(ctx: Context, arab: Float, latin: Float, arti: Float,
             latinOn: Boolean, artiOn: Boolean, tajwidOn: Boolean) {
        saveVisual(ctx, visual(ctx).copy(
            arab = arab, latin = latin, arti = arti,
            showLatin = latinOn, showArti = artiOn, tajwid = tajwidOn))
    }

    /** Skala ukuran desain terhadap pengaturan global (basis Arab 29sp). */
    fun scaledArab(ctx: Context, base: Float) = base * arabSize(ctx) / 29f
    fun scaledLatin(ctx: Context, base: Float) = base * latinSize(ctx) / 14.5f
    fun scaledArti(ctx: Context, base: Float) = base * artiSize(ctx) / 14.5f

    fun typeface(ctx: Context): Typeface = when (arabFont(ctx)) {
        "system" -> Typeface.DEFAULT
        "serif" -> Typeface.create("serif", Typeface.NORMAL)
        else -> ctx.arabTypeface()
    }

    fun typefaceFor(ctx: Context, font: String): Typeface = when (font) {
        "system" -> Typeface.DEFAULT
        "serif" -> Typeface.create("serif", Typeface.NORMAL)
        else -> ctx.arabTypeface()
    }

    /**
     * Sheet pengaturan visual reusable: slider + switch + pilihan font/
     * mode, preview langsung, swipe-close & scrollable (NoorSheet).
     * Terapkan = simpan global lalu [onApplied] rerender halaman asal.
     */
    fun showSheet(
        ctx: Context,
        scopeLabel: String,
        previewArab: String = "بِسْمِ ٱللَّهِ ٱلرَّحْمَـٰنِ ٱلرَّحِيمِ",
        previewLatin: String = "Bismillahirrahmanirrahim",
        previewArti: String = "Dengan nama Allah Yang Maha Pengasih, Maha Penyayang.",
        onApplied: () -> Unit
    ) {
        var v = visual(ctx)
        val previewCard = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            background = ctx.noorBg(R.color.surface2, 20, R.color.hairline)
            setPadding(ctx.dp(16), ctx.dp(14), ctx.dp(16), ctx.dp(14))
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply {
                bottomMargin = ctx.dp(8)
            }
        }
        val pArab = TextView(ctx).apply {
            gravity = Gravity.END; includeFontPadding = true
            setTextColor(ctx.color(R.color.text))
        }
        val pLatin = TextView(ctx).apply {
            typeface = Typeface.create("sans-serif", Typeface.ITALIC)
            setTextColor(ctx.color(R.color.accent))
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply {
                topMargin = ctx.dp(8)
            }
        }
        val pArti = TextView(ctx).apply {
            setTextColor(ctx.color(R.color.muted))
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply {
                topMargin = ctx.dp(6)
            }
        }
        previewCard.addView(pArab); previewCard.addView(pLatin)
        previewCard.addView(pArti)
        fun refresh() {
            pArab.text = if (v.tajwid) tajwidColorize(ctx, previewArab)
                else previewArab
            pArab.textSize = v.arab
            pArab.typeface = typefaceFor(ctx, v.arabFont)
            pArab.setLineSpacing(0f, v.lineHeight)
            pLatin.text = previewLatin; pLatin.textSize = v.latin
            pLatin.setLineSpacing(0f, v.lineHeight)
            pLatin.visibility = if (v.showLatin) View.VISIBLE else View.GONE
            pArti.text = previewArti; pArti.textSize = v.arti
            pArti.setLineSpacing(0f, v.lineHeight)
            pArti.visibility = if (v.showArti) View.VISIBLE else View.GONE
        }
        refresh()
        fun label(t: String) = TextView(ctx).apply {
            text = t; textSize = 14.5f
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            setTextColor(ctx.color(R.color.text))
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply {
                topMargin = ctx.dp(10); bottomMargin = ctx.dp(2)
            }
        }
        fun switchRow(t: String, init: Boolean, on: (Boolean) -> Unit) =
            LinearLayout(ctx).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(0, ctx.dp(8), 0, ctx.dp(8))
                addView(TextView(ctx).apply {
                    text = t; textSize = 14.5f
                    setTextColor(ctx.color(R.color.text))
                    layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
                })
                addView(NoorSwitch(ctx, init) { on(it); refresh() })
            }
        val fonts = listOf("amiri", "system", "serif")
        val modes = listOf("ringkas", "nyaman", "fokus")
        NoorSheet(ctx, "Pengaturan Visual Arab",
            "Berlaku global di $scopeLabel dan semua fitur teks Arab.")
            .add(previewCard)
            .add(NoorSlider(ctx, "Ukuran huruf Arab",
                v.arab.toInt(), 20, 42) {
                v = v.copy(arab = it.toFloat()); refresh()
            })
            .add(NoorSlider(ctx, "Ukuran latin",
                v.latin.toInt(), 11, 22) {
                v = v.copy(latin = it.toFloat()); refresh()
            })
            .add(NoorSlider(ctx, "Ukuran terjemahan",
                v.arti.toInt(), 11, 22) {
                v = v.copy(arti = it.toFloat()); refresh()
            })
            .add(NoorSlider(ctx, "Jarak baris (%)",
                (v.lineHeight * 100).toInt(), 115, 185) {
                v = v.copy(lineHeight = it / 100f); refresh()
            })
            .add(label("Font Arab"))
            .add(NoorSegmented(ctx, listOf("Amiri", "Sistem", "Serif"),
                fonts.indexOf(v.arabFont).coerceAtLeast(0)) { i ->
                v = v.copy(arabFont = fonts[i]); refresh()
            })
            .add(label("Mode baca"))
            .add(NoorSegmented(ctx, listOf("Ringkas", "Nyaman", "Fokus"),
                modes.indexOf(v.comfortMode).coerceAtLeast(0)) { i ->
                v = when (modes[i]) {
                    "ringkas" -> v.copy(comfortMode = "ringkas", lineHeight = 1.28f)
                    "fokus" -> v.copy(comfortMode = "fokus", lineHeight = 1.62f)
                    else -> v.copy(comfortMode = "nyaman", lineHeight = 1.42f)
                }
                refresh()
            })
            .add(switchRow("Tampilkan latin", v.showLatin) {
                v = v.copy(showLatin = it)
            })
            .add(switchRow("Tampilkan terjemahan", v.showArti) {
                v = v.copy(showArti = it)
            })
            .add(switchRow("Warna tajwid", v.tajwid) {
                v = v.copy(tajwid = it)
            })
            .add(TextView(ctx).apply {
                text = "Hijau ghunnah • merah qalqalah • emas mad • biru waqaf"
                textSize = 12.5f; setTextColor(ctx.color(R.color.muted))
                setPadding(0, ctx.dp(6), 0, ctx.dp(14))
            })
            .primary("Terapkan Global") {
                saveVisual(ctx, v)
                onApplied()
            }
            .tonal("Batal")
            .show()
    }

    /**
     * Warna tajwid dasar dari teks Utsmani:
     * hijau = ghunnah (ن/م bertasydid), merah = qalqalah
     * (ق ط ب ج د bersukun), emas = mad (آ/ٰ), biru = tanda waqaf.
     */
    fun tajwidColorize(ctx: Context, arab: String): CharSequence {
        val sp = SpannableString(arab)
        val ghunnah = ctx.color(R.color.green)
        val qalqalah = 0xFFE57373.toInt()
        val mad = ctx.color(R.color.accent)
        val waqaf = 0xFF64B5F6.toInt()
        fun paint(i: Int, end: Int, c: Int) {
            if (i in 0 until arab.length)
                sp.setSpan(ForegroundColorSpan(c), i,
                    end.coerceAtMost(arab.length),
                    Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
        for (i in arab.indices) {
            val ch = arab[i]
            val next = arab.getOrNull(i + 1)
            when {
                (ch == 'ن' || ch == 'م') && next == 'ّ' ->
                    paint(i, i + 2, ghunnah)
                ch in "قطبجد" && next == 'ْ' -> paint(i, i + 2, qalqalah)
                ch == 'آ' || ch == 'ٰ' -> paint(i, i + 1, mad)
                ch in "ۣۖۗۘۙۚۛۜ۟۠ۡۢۤۥۦۧۨ۩۪ۭ۫۬" ->
                    paint(i, i + 1, waqaf)
            }
        }
        return sp
    }
}
