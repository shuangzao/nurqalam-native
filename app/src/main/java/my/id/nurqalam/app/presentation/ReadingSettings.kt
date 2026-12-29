package my.id.nurqalam.app.presentation

import android.content.Context
import android.graphics.Typeface
import android.text.SpannableString
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.content.res.ColorStateList
import android.view.LayoutInflater
import android.view.View
import android.view.animation.OvershootInterpolator
import my.id.nurqalam.app.R
import my.id.nurqalam.app.databinding.ReadingSegmentBinding
import my.id.nurqalam.app.databinding.ReadingSegmentedBinding
import my.id.nurqalam.app.databinding.ReadingSheetBinding
import my.id.nurqalam.app.databinding.ReadingSliderBinding
import my.id.nurqalam.app.databinding.ReadingSwitchBinding
import my.id.nurqalam.app.databinding.ReadingSwitchRowBinding
import my.id.nurqalam.app.presentation.components.NoorSheet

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
        val binding = ReadingSheetBinding.inflate(LayoutInflater.from(ctx))
        fun refresh() {
            binding.previewArab.text = if (v.tajwid) tajwidColorize(ctx, previewArab)
                else previewArab
            binding.previewArab.textSize = v.arab
            binding.previewArab.typeface = typefaceFor(ctx, v.arabFont)
            binding.previewArab.setLineSpacing(0f, v.lineHeight)
            binding.previewLatin.text = previewLatin
            binding.previewLatin.textSize = v.latin
            binding.previewLatin.setLineSpacing(0f, v.lineHeight)
            binding.previewLatin.visibility = if (v.showLatin) View.VISIBLE else View.GONE
            binding.previewArti.text = previewArti
            binding.previewArti.textSize = v.arti
            binding.previewArti.setLineSpacing(0f, v.lineHeight)
            binding.previewArti.visibility = if (v.showArti) View.VISIBLE else View.GONE
        }
        refresh()
        bindReadingSlider(ctx, binding.sliderArab, "Ukuran huruf Arab",
            v.arab.toInt(), 20, 42) {
            v = v.copy(arab = it.toFloat()); refresh()
        }
        bindReadingSlider(ctx, binding.sliderLatin, "Ukuran latin",
            v.latin.toInt(), 11, 22) {
            v = v.copy(latin = it.toFloat()); refresh()
        }
        bindReadingSlider(ctx, binding.sliderArti, "Ukuran terjemahan",
            v.arti.toInt(), 11, 22) {
            v = v.copy(arti = it.toFloat()); refresh()
        }
        bindReadingSlider(ctx, binding.sliderLine, "Jarak baris (%)",
            (v.lineHeight * 100).toInt(), 115, 185) {
            v = v.copy(lineHeight = it / 100f); refresh()
        }
        val fonts = listOf("amiri", "system", "serif")
        val modes = listOf("ringkas", "nyaman", "fokus")
        bindReadingSegmented(ctx, binding.segFont, listOf("Amiri", "Sistem", "Serif"),
            fonts.indexOf(v.arabFont).coerceAtLeast(0)) { i ->
            v = v.copy(arabFont = fonts[i]); refresh()
        }
        bindReadingSegmented(ctx, binding.segMode, listOf("Ringkas", "Nyaman", "Fokus"),
            modes.indexOf(v.comfortMode).coerceAtLeast(0)) { i ->
            v = when (modes[i]) {
                "ringkas" -> v.copy(comfortMode = "ringkas", lineHeight = 1.28f)
                "fokus" -> v.copy(comfortMode = "fokus", lineHeight = 1.62f)
                else -> v.copy(comfortMode = "nyaman", lineHeight = 1.42f)
            }
            refresh()
        }
        bindReadingSwitchRow(ctx, binding.switchLatin, "Tampilkan latin", v.showLatin) {
            v = v.copy(showLatin = it); refresh()
        }
        bindReadingSwitchRow(ctx, binding.switchArti, "Tampilkan terjemahan", v.showArti) {
            v = v.copy(showArti = it); refresh()
        }
        bindReadingSwitchRow(ctx, binding.switchTajwid, "Warna tajwid", v.tajwid) {
            v = v.copy(tajwid = it); refresh()
        }
        // NoorSheet hanya cangkang dialog (swipe-close, scroll, animasi);
        // seluruh isi sheet dari layout XML reading_sheet.
        val sheet = NoorSheet(ctx, "Pengaturan Visual Arab",
            "Berlaku global di $scopeLabel dan semua fitur teks Arab.")
        binding.btnApply.button.text = "Terapkan Global"
        binding.btnApply.button.pressScale()
        binding.btnApply.button.setOnClickListener {
            sheet.dismiss()
            saveVisual(ctx, v)
            onApplied()
        }
        binding.btnCancel.button.text = "Batal"
        binding.btnCancel.button.pressScale()
        binding.btnCancel.button.setOnClickListener { sheet.dismiss() }
        sheet.add(binding.root).show()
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

// ── Binding kontrol XML (pengganti NoorSlider/NoorSegmented/NoorSwitch) ──
private fun bindReadingSlider(
    ctx: Context, binding: ReadingSliderBinding, label: String,
    initialValue: Int, min: Int, max: Int, onChange: (Int) -> Unit
) {
    binding.sliderLabel.text = label
    binding.sliderValue.text = "$initialValue"
    binding.slider.apply {
        valueFrom = min.toFloat(); valueTo = max.toFloat()
        stepSize = 1f
        value = initialValue.coerceIn(min, max).toFloat()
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
        addOnChangeListener { _, value, fromUser ->
            binding.sliderValue.text = "${value.toInt()}"
            if (fromUser) onChange(value.toInt())
        }
    }
}

private fun bindReadingSegmented(
    ctx: Context, binding: ReadingSegmentedBinding, labels: List<String>,
    selected: Int, onPick: (Int) -> Unit
) {
    val inflater = LayoutInflater.from(ctx)
    var selectedIndex = selected
    lateinit var segments: List<android.widget.TextView>
    segments = labels.mapIndexed { i, label ->
        val seg = ReadingSegmentBinding.inflate(inflater, binding.segRow, false)
        seg.root.text = label
        seg.root.pressScale()
        seg.root.setOnClickListener {
            if (selectedIndex != i) {
                selectedIndex = i
                paintReadingSegmented(ctx, binding, segments, selectedIndex, animate = true)
                onPick(i)
            }
        }
        binding.segRow.addView(seg.root)
        seg.root
    }
    binding.root.post {
        paintReadingSegmented(ctx, binding, segments, selectedIndex, animate = false)
    }
    binding.root.addOnLayoutChangeListener { _, l, _, r, _, ol, _, orr, _ ->
        if (r - l != orr - ol) paintReadingSegmented(
            ctx, binding, segments, selectedIndex, animate = false)
    }
}

private fun paintReadingSegmented(
    ctx: Context, binding: ReadingSegmentedBinding,
    segments: List<android.widget.TextView>, selectedIndex: Int, animate: Boolean
) {
    segments.forEachIndexed { i, seg ->
        seg.setTextColor(ctx.color(
            if (i == selectedIndex) R.color.on_pill else R.color.muted))
    }
    val width = binding.root.width
    if (width == 0) return
    val segW = (width - ctx.dp(8)) / segments.size.coerceAtLeast(1)
    val lp = binding.segIndicator.layoutParams
    lp.width = segW
    binding.segIndicator.layoutParams = lp
    val targetX = (selectedIndex * segW).toFloat()
    if (animate) {
        binding.segIndicator.animate().translationX(targetX).setDuration(340)
            .setInterpolator(OvershootInterpolator(0.9f)).start()
    } else binding.segIndicator.translationX = targetX
}

private fun bindReadingSwitchRow(
    ctx: Context, binding: ReadingSwitchRowBinding, label: String,
    initial: Boolean, onChange: (Boolean) -> Unit
) {
    binding.switchLabel.text = label
    bindReadingSwitch(ctx, binding.switchControl, initial, onChange)
}

private fun bindReadingSwitch(
    ctx: Context, binding: ReadingSwitchBinding,
    initial: Boolean, onChange: (Boolean) -> Unit
) {
    var checked = initial
    fun paint(animate: Boolean) {
        binding.switchTrack.backgroundTintList = ColorStateList.valueOf(
            ctx.color(if (checked) R.color.accent else R.color.surface2))
        binding.switchThumb.backgroundTintList = ColorStateList.valueOf(
            ctx.color(if (checked) R.color.on_accent else R.color.muted))
        val target = ctx.dp(if (checked) 24 else 4).toFloat()
        if (animate) {
            binding.switchThumb.animate().translationX(target).setDuration(240)
                .setInterpolator(OvershootInterpolator(1.4f)).start()
        } else binding.switchThumb.translationX = target
    }
    paint(animate = false)
    binding.switchRoot.pressScale()
    binding.switchRoot.setOnClickListener {
        checked = !checked
        paint(animate = true)
        onChange(checked)
    }
}
