package my.id.nurqalam.app.presentation

import android.content.Context
import android.content.res.ColorStateList
import android.os.Bundle
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.animation.DecelerateInterpolator
import android.view.animation.OvershootInterpolator
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.google.android.material.button.MaterialButton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import my.id.nurqalam.app.BuildConfig
import my.id.nurqalam.app.R
import my.id.nurqalam.app.data.Repository
import my.id.nurqalam.app.data.Updater
import my.id.nurqalam.app.databinding.MoreBackBarBinding
import my.id.nurqalam.app.databinding.MoreButtonTonalBinding
import my.id.nurqalam.app.databinding.MoreCalcResultBinding
import my.id.nurqalam.app.databinding.MoreCalcRowBinding
import my.id.nurqalam.app.databinding.MoreChipBinding
import my.id.nurqalam.app.databinding.MoreChipScrollBinding
import my.id.nurqalam.app.databinding.MoreDeveloperBinding
import my.id.nurqalam.app.databinding.MoreDoaBinding
import my.id.nurqalam.app.databinding.MoreDoaCardBinding
import my.id.nurqalam.app.databinding.MoreFeatureRowBinding
import my.id.nurqalam.app.databinding.MoreFeatureSpacerBinding
import my.id.nurqalam.app.databinding.MoreFeatureTileBinding
import my.id.nurqalam.app.databinding.MoreGridClipBinding
import my.id.nurqalam.app.databinding.MoreGridColumnBinding
import my.id.nurqalam.app.databinding.MoreGridRowBinding
import my.id.nurqalam.app.databinding.MoreHairlineBinding
import my.id.nurqalam.app.databinding.MoreHeaderBinding
import my.id.nurqalam.app.databinding.MoreHubBinding
import my.id.nurqalam.app.databinding.MoreIbadahBinding
import my.id.nurqalam.app.databinding.MoreInputBinding
import my.id.nurqalam.app.databinding.MoreListRowBinding
import my.id.nurqalam.app.databinding.MorePanduanBinding
import my.id.nurqalam.app.databinding.MorePersonBinding
import my.id.nurqalam.app.databinding.MoreScreenBinding
import my.id.nurqalam.app.databinding.MoreSearchBinding
import my.id.nurqalam.app.databinding.MoreSectionHeaderBinding
import my.id.nurqalam.app.databinding.MoreSegmentBinding
import my.id.nurqalam.app.databinding.MoreSegmentedBinding
import my.id.nurqalam.app.databinding.MoreSkeletonBinding
import my.id.nurqalam.app.databinding.MoreSubBinding
import my.id.nurqalam.app.databinding.MoreTentangBinding
import my.id.nurqalam.app.databinding.MoreViewmodeBinding
import my.id.nurqalam.app.databinding.MoreZakatBinding
import my.id.nurqalam.app.domain.Content
import my.id.nurqalam.app.domain.Zakat
import my.id.nurqalam.app.presentation.components.animateLayoutSwap
import my.id.nurqalam.app.presentation.components.viewModeGrid

// ── Lainnya: hub kategori, tiap kategori layar sendiri ───────────────────
// Struktur UI dari layout XML more_*; Kotlin hanya inflate/binding/state.

private fun bindMoreHeader(
    binding: MoreHeaderBinding, eyebrow: String, title: String,
    sub: String?, icon: Int?
) {
    binding.headerEyebrow.text = eyebrow.uppercase()
    binding.headerTitle.text = title
    if (sub != null) {
        binding.headerSub.visibility = View.VISIBLE
        binding.headerSub.text = sub
    }
    if (icon != null) {
        binding.headerIcon.visibility = View.VISIBLE
        binding.headerIcon.setImageResource(icon)
    }
    binding.root.riseIn()
}

private fun Fragment.bindMoreBackBar(
    binding: MoreBackBarBinding, label: String, onAa: (() -> Unit)? = null
) {
    binding.backLabel.text = label.uppercase()
    binding.backButton.pressScale()
    binding.backButton.setOnClickListener { parentFragmentManager.popBackStack() }
    if (onAa != null) {
        binding.aaButton.visibility = View.VISIBLE
        binding.aaButton.pressScale()
        binding.aaButton.setOnClickListener { onAa() }
    }
}

private fun bindMoreSection(
    ctx: Context, binding: MoreSectionHeaderBinding,
    text: String, desc: String? = null
) {
    binding.sectionTitle.text = text
    if (desc != null) {
        binding.sectionDesc.visibility = View.VISIBLE
        binding.sectionDesc.text = desc
    }
    // RosetteView = custom canvas
    binding.sectionRosette.addView(RosetteView(ctx), FrameLayout.LayoutParams(-1, -1))
    binding.root.riseIn()
}

private fun addMoreSection(
    inflater: LayoutInflater, parent: ViewGroup, text: String, desc: String? = null
) {
    val binding = MoreSectionHeaderBinding.inflate(inflater, parent, false)
    bindMoreSection(parent.context, binding, text, desc)
    parent.addView(binding.root)
}

private fun addMoreHairline(inflater: LayoutInflater, parent: ViewGroup) {
    parent.addView(MoreHairlineBinding.inflate(inflater, parent, false).root)
}

private fun addMoreListRow(
    inflater: LayoutInflater, parent: ViewGroup, icon: Int?,
    judul: String, desc: String?, onClick: (() -> Unit)? = null
) {
    val binding = MoreListRowBinding.inflate(inflater, parent, false)
    if (icon != null) {
        binding.rowIcon.visibility = View.VISIBLE
        binding.rowIcon.setImageResource(icon)
    }
    binding.rowTitle.text = judul
    if (desc != null) {
        binding.rowDesc.visibility = View.VISIBLE
        binding.rowDesc.text = desc
    }
    if (onClick != null) {
        binding.root.isClickable = true
        binding.root.isFocusable = true
        binding.root.pressScale()
        binding.root.foreground = androidx.core.content.ContextCompat.getDrawable(
            parent.context, R.drawable.bg_nav_ripple)
        binding.root.setOnClickListener { onClick() }
        binding.rowChevron.visibility = View.VISIBLE
    }
    parent.addView(binding.root)
}

private fun bindMoreButton(button: MaterialButton, label: String, onClick: () -> Unit) {
    button.text = label
    button.pressScale()
    button.setOnClickListener { onClick() }
}

private fun addMoreFeatureGrid(
    inflater: LayoutInflater, parent: LinearLayout, features: List<Feature>
) {
    features.chunked(4).forEach { chunk ->
        val row = MoreFeatureRowBinding.inflate(inflater, parent, false)
        chunk.forEach { f ->
            val tile = MoreFeatureTileBinding.inflate(inflater, row.root, false)
            tile.root.contentDescription = f.label
            tile.featureIcon.setImageResource(f.icon)
            tile.featureLabel.text = f.label
            tile.root.pressScale()
            tile.root.setOnClickListener { f.onClick() }
            row.root.addView(tile.root)
        }
        repeat(4 - chunk.size) {
            row.root.addView(
                MoreFeatureSpacerBinding.inflate(inflater, row.root, false).root)
        }
        parent.addView(row.root)
    }
    parent.riseIn()
}

private fun bindMoreSegmented(
    ctx: Context, binding: MoreSegmentedBinding, labels: List<String>,
    selected: Int = 0, onPick: (Int) -> Unit
) {
    val inflater = LayoutInflater.from(ctx)
    var selectedIndex = selected
    lateinit var segments: List<android.widget.TextView>
    segments = labels.mapIndexed { i, label ->
        val seg = MoreSegmentBinding.inflate(inflater, binding.segRow, false)
        seg.root.text = label
        seg.root.pressScale()
        seg.root.setOnClickListener {
            if (selectedIndex != i) {
                selectedIndex = i
                paintMoreSegmented(ctx, binding, segments, selectedIndex, animate = true)
                onPick(i)
            }
        }
        binding.segRow.addView(seg.root)
        seg.root
    }
    binding.root.post {
        paintMoreSegmented(ctx, binding, segments, selectedIndex, animate = false)
    }
    binding.root.addOnLayoutChangeListener { _, l, _, r, _, ol, _, orr, _ ->
        if (r - l != orr - ol) paintMoreSegmented(
            ctx, binding, segments, selectedIndex, animate = false)
    }
}

private fun paintMoreSegmented(
    ctx: Context, binding: MoreSegmentedBinding,
    segments: List<TextView>, selectedIndex: Int, animate: Boolean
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

/** Field angka XML (pengganti NoorTextField untuk kalkulator zakat). */
private class MoreNumberField(
    private val ctx: Context, private val binding: MoreInputBinding, hint: String
) {
    var onTextChanged: ((String) -> Unit)? = null
    val root: View get() = binding.root
    fun digits(): Long =
        binding.inputEdit.text.toString().filter { it.isDigit() }.toLongOrNull() ?: 0L

    init {
        binding.inputEdit.hint = hint
        binding.inputEdit.inputType = InputType.TYPE_CLASS_NUMBER
        binding.inputEdit.setOnFocusChangeListener { _, has ->
            binding.inputCard.strokeColor = ctx.color(
                if (has) R.color.accent else R.color.hairline)
        }
        binding.inputClear.pressScale()
        binding.inputClear.setOnClickListener {
            binding.inputEdit.setText("")
            binding.inputEdit.requestFocus()
        }
        binding.inputEdit.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun afterTextChanged(e: Editable?) {
                val raw = e?.toString() ?: ""
                binding.inputClear.visibility =
                    if (raw.isEmpty()) View.GONE else View.VISIBLE
                onTextChanged?.invoke(raw)
            }
        })
    }
}

/** Search pill XML (pengganti NoorSearchField). */
private class MoreSearchField(
    private val ctx: Context, private val binding: MoreSearchBinding, hint: String
) {
    var onTextChanged: ((String) -> Unit)? = null

    init {
        binding.searchInput.hint = hint
        binding.searchInput.setOnFocusChangeListener { _, has ->
            binding.root.strokeColor = binding.root.context.color(
                if (has) R.color.accent else R.color.hairline)
        }
        binding.searchClear.pressScale()
        binding.searchClear.setOnClickListener {
            binding.searchInput.setText("")
            binding.searchInput.requestFocus()
        }
        binding.searchInput.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun afterTextChanged(e: Editable?) {
                val raw = e?.toString() ?: ""
                binding.searchClear.visibility =
                    if (raw.isEmpty()) View.GONE else View.VISIBLE
                onTextChanged?.invoke(raw)
            }
        })
    }
}

private fun addMoreChipRow(
    inflater: LayoutInflater, parent: ViewGroup, labels: List<String>,
    selected: Int = 0, onPick: (Int) -> Unit
) {
    val ctx = parent.context
    val scroll = MoreChipScrollBinding.inflate(inflater, parent, false)
    var selectedIndex = selected
    val chips = labels.mapIndexed { i, label ->
        val chip = MoreChipBinding.inflate(inflater, scroll.chipRow, false)
        chip.chip.text = label
        chip.chip.pressScale()
        scroll.chipRow.addView(chip.root)
        chip.chip
    }
    fun paint() {
        chips.forEachIndexed { i, chip ->
            val isSelected = i == selectedIndex
            chip.backgroundTintList = ColorStateList.valueOf(
                ctx.color(if (isSelected) R.color.pill else R.color.surface2))
            chip.setTextColor(ctx.color(
                if (isSelected) R.color.on_pill else R.color.text))
            chip.strokeColor = ColorStateList.valueOf(ctx.color(R.color.hairline))
            chip.strokeWidth = if (isSelected) 0 else ctx.dp(1)
        }
    }
    chips.forEachIndexed { i, chip ->
        chip.setOnClickListener {
            selectedIndex = i
            paint()
            onPick(i)
        }
    }
    paint()
    parent.addView(scroll.root)
}

/** Toggle Daftar/Grid XML (pengganti NoorViewModeToggle). */
private fun bindMoreViewMode(
    ctx: Context, binding: MoreViewmodeBinding, key: String,
    onChange: (grid: Boolean) -> Unit
) {
    var grid = ctx.viewModeGrid(key)
    fun paint(animate: Boolean) {
        val listColor = ctx.color(if (!grid) R.color.on_pill else R.color.muted)
        val gridColor = ctx.color(if (grid) R.color.on_pill else R.color.muted)
        binding.vmListIcon.setColorFilter(listColor)
        binding.vmListLabel.setTextColor(listColor)
        binding.vmGridIcon.setColorFilter(gridColor)
        binding.vmGridLabel.setTextColor(gridColor)
        val width = binding.root.width
        if (width == 0) return
        val segW = (width - ctx.dp(8)) / 2
        val lp = binding.vmIndicator.layoutParams
        lp.width = segW
        binding.vmIndicator.layoutParams = lp
        val targetX = if (grid) segW.toFloat() else 0f
        if (animate) {
            binding.vmIndicator.animate().translationX(targetX).setDuration(340)
                .setInterpolator(OvershootInterpolator(0.9f)).start()
        } else binding.vmIndicator.translationX = targetX
    }
    fun pick(wantGrid: Boolean) {
        if (grid != wantGrid) {
            grid = wantGrid
            ctx.getSharedPreferences("nurqalam", Context.MODE_PRIVATE)
                .edit().putBoolean("viewmode_$key", grid).apply()
            paint(animate = true)
            onChange(grid)
        }
    }
    binding.vmList.pressScale()
    binding.vmGrid.pressScale()
    binding.vmList.setOnClickListener { pick(false) }
    binding.vmGrid.setOnClickListener { pick(true) }
    binding.root.post { paint(animate = false) }
    binding.root.addOnLayoutChangeListener { _, l, _, r, _, ol, _, orr, _ ->
        if (r - l != orr - ol) paint(animate = false)
    }
}

/** Grid masonry XML (pengganti addGridRows): kolom terpendek, clip+fade. */
private fun addMoreGridRows(
    inflater: LayoutInflater, parent: LinearLayout, views: List<View>,
    columns: Int = 2, gapDp: Int = 10
) {
    val ctx = parent.context
    val row = MoreGridRowBinding.inflate(inflater, parent, false)
    val cols = (0 until columns).map { i ->
        val col = MoreGridColumnBinding.inflate(inflater, row.root, false)
        if (i < columns - 1) {
            (col.root.layoutParams as LinearLayout.LayoutParams).rightMargin =
                ctx.dp(gapDp)
        }
        row.root.addView(col.root)
        col.root
    }
    val heights = IntArray(columns)
    val screenW = ctx.resources.displayMetrics.widthPixels
    val colW = (screenW - ctx.dp(32 + gapDp * (columns - 1))) / columns
    val maxH = ctx.dp(330)
    views.forEach { view ->
        (view.parent as? android.view.ViewGroup)?.removeView(view)
        view.measure(
            View.MeasureSpec.makeMeasureSpec(colW, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED))
        val measured = view.measuredHeight
        val target = heights.indices.minByOrNull { heights[it] } ?: 0
        val item: View = if (measured > maxH) {
            val clip = MoreGridClipBinding.inflate(inflater, cols[target], false)
            view.layoutParams = FrameLayout.LayoutParams(-1, measured)
            clip.root.addView(view, 0)
            clip.gridFade.background = android.graphics.drawable.GradientDrawable(
                android.graphics.drawable.GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(android.graphics.Color.TRANSPARENT, ctx.color(R.color.bg)))
            clip.root
        } else {
            view.layoutParams = LinearLayout.LayoutParams(-1, -2)
                .apply { bottomMargin = ctx.dp(gapDp) }
            view
        }
        cols[target].addView(item)
        heights[target] += minOf(measured, maxH) + ctx.dp(gapDp)
    }
    parent.addView(row.root)
}

private fun addMoreSkeleton(inflater: LayoutInflater, parent: ViewGroup, heightDp: Int) {
    val binding = MoreSkeletonBinding.inflate(inflater, parent, false)
    val view = binding.root
    (view.layoutParams as LinearLayout.LayoutParams).height =
        parent.context.dp(heightDp)
    fun pulse() {
        if (!view.isAttachedToWindow) return
        view.animate().alpha(0.95f).setDuration(750).withEndAction {
            if (view.isAttachedToWindow) view.animate().alpha(0.45f)
                .setDuration(750).withEndAction { pulse() }.start()
        }.start()
    }
    view.post { pulse() }
    parent.addView(view)
}

private fun addMoreSub(inflater: LayoutInflater, parent: ViewGroup, text: String) {
    val binding = MoreSubBinding.inflate(inflater, parent, false)
    binding.root.text = text
    parent.addView(binding.root)
}

/** Hasil kalkulator XML (pengganti calcResultBox/showCalcResult). */
private fun showMoreCalcResult(
    inflater: LayoutInflater, binding: MoreCalcResultBinding, judul: String,
    rows: List<Pair<String, String>>, note: String? = null
) {
    val ctx = binding.root.context
    binding.calcRows.removeAllViews()
    binding.root.visibility = View.VISIBLE
    binding.calcTitle.text = judul.uppercase()
    rows.forEachIndexed { i, (label, nilai) ->
        val row = MoreCalcRowBinding.inflate(inflater, binding.calcRows, false)
        if (i > 0) row.calcDivider.visibility = View.VISIBLE
        row.calcLabel.text = label
        row.calcValue.text = nilai
        row.root.alpha = 0f
        row.root.translationY = ctx.dp(12).toFloat()
        row.root.animate().alpha(1f).translationY(0f)
            .setStartDelay(60L + i * 70L).setDuration(340)
            .setInterpolator(DecelerateInterpolator()).start()
        binding.calcRows.addView(row.root)
    }
    if (note != null) {
        binding.calcNote.visibility = View.VISIBLE
        binding.calcNote.text = note
        binding.calcNote.alpha = 0f
        binding.calcNote.animate().alpha(1f)
            .setStartDelay(60L + rows.size * 70L).setDuration(340).start()
    } else binding.calcNote.visibility = View.GONE
    binding.root.alpha = 0f; binding.root.scaleX = 0.98f; binding.root.scaleY = 0.98f
    binding.root.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(320)
        .setInterpolator(OvershootInterpolator(1.4f)).start()
}

private fun Fragment.moreScreen(
    inflater: LayoutInflater, container: ViewGroup?,
    eyebrow: String, title: String, sub: String, icon: Int,
    onAa: (() -> Unit)? = null,
    build: (box: LinearLayout, act: MainActivity) -> Unit
): View {
    val binding = MoreScreenBinding.inflate(inflater, container, false)
    val act = requireActivity() as MainActivity
    bindMoreBackBar(binding.backBar, "Lainnya", onAa)
    bindMoreHeader(binding.header, eyebrow, title, sub, icon)
    build(binding.screenBox, act)
    return binding.root
}

class MoreFragment : Fragment() {
    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        val binding = MoreHubBinding.inflate(inflater, container, false)
        val ctx = requireContext(); val act = requireActivity() as MainActivity

        bindMoreHeader(binding.header, "NurQalam", "Lainnya",
            "Pilih kategori, tiap kategori layarnya sendiri", R.drawable.ic3d2_masjid)

        val ramadhanTampil = Repository(ctx).ramadhanVisible()
        data class Kategori(val icon: Int, val title: String, val desc: String, val open: () -> Unit)
        val kategori = listOf(
            Kategori(R.drawable.ic3d3_ai, "Tanya Nura",
                if (my.id.nurqalam.app.data.AiModule.installed(ctx))
                    "Nura, asisten AI NurQalam, menjawab berdalil"
                else "Fitur terpisah — unduh sekali, chat berdalil") {
                act.push(AiChatFragment())
            },
            Kategori(R.drawable.ic3d3_ibadah_kat, "Ibadah Harian",
                if (ramadhanTampil) "Kiblat, dzikir, sholat & Ramadhan"
                else "Kiblat, dzikir & sholat") { act.push(IbadahFragment()) },
            Kategori(R.drawable.ic3d3_panduan_kat, "Al-Qur'an & Panduan",
                "Semua fitur, panduan, murottal & bookmark") { act.push(PanduanKategoriFragment()) },
            Kategori(R.drawable.ic3d2_zakat, "Kalkulator Zakat",
                "Zakat mal, profesi & fitrah") { act.push(ZakatFragment()) },
            Kategori(R.drawable.ic3d2_doa, "Doa Harian",
                "Doa Arab, latin & arti per kategori") { act.push(DoaFragment()) },
            Kategori(R.drawable.ic3d3_pengaturan, "Pengaturan",
                "Ramadhan otomatis, notifikasi, lokasi, konten offline & data") {
                act.push(PengaturanFragment())
            },
            Kategori(R.drawable.ic3d3_tentang, "Tentang & Pembaruan",
                "Versi ${BuildConfig.VERSION_NAME} • cek update") { act.push(TentangFragment()) }
        )
        kategori.forEachIndexed { i, k ->
            if (i > 0) addMoreHairline(inflater, binding.kategoriContainer)
            addMoreListRow(inflater, binding.kategoriContainer,
                k.icon, k.title, k.desc, k.open)
        }
        return binding.root
    }
}

class IbadahFragment : Fragment() {
    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View =
        moreScreen(inflater, container, "Kategori", "Ibadah Harian",
            if (Repository(requireContext()).ramadhanVisible())
                "Kiblat, dzikir, sholat & Ramadhan" else "Kiblat, dzikir & sholat",
            R.drawable.ic3d3_ibadah_kat) { box, act ->
            val ctx = requireContext()
            val content = MoreIbadahBinding.inflate(inflater, box, false)
            box.addView(content.root)
            addMoreFeatureGrid(inflater, content.featureGrid, buildList {
                add(Feature(R.drawable.ic3d2_kiblat, "Kiblat") { act.push(QiblaFragment()) })
                add(Feature(R.drawable.ic3d2_dzikir, "Dzikir") { act.push(DzikirFragment()) })
                if (Repository(ctx).ramadhanVisible())
                    add(Feature(R.drawable.ic3d2_puasa, "Ramadhan") { act.push(RamadhanFragment()) })
                add(Feature(R.drawable.ic3d2_sholat, "Tracker Sholat") { act.push(TrackerFragment.newInstance("sholat")) })
                add(Feature(R.drawable.ic3d2_sedekah, "Sedekah") { act.push(SedekahFragment()) })
                add(Feature(R.drawable.ic3d2_kalender, "Kalender Hijriah") { act.push(KalenderFragment()) })
                add(Feature(R.drawable.ic3d2_radio, "Radio Murottal") { act.push(RadioFragment()) })
                add(Feature(R.drawable.ic3d3_asma, "Asmaul Husna") { act.push(AsmaFragment()) })
            })
        }
}

class PanduanKategoriFragment : Fragment() {
    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View =
        moreScreen(inflater, container, "Kategori", "Al-Qur'an & Panduan",
            "Perpustakaan, panduan & murottal", R.drawable.ic3d3_panduan_kat) { box, act ->
            val content = MorePanduanBinding.inflate(inflater, box, false)
            box.addView(content.root)
            addMoreFeatureGrid(inflater, content.featureGrid, listOf(
                Feature(R.drawable.ic3d2_quran, "Al-Qur'an") { act.push(QuranFragment()) },
                Feature(R.drawable.ic3d2_buku, "Semua Fitur") { act.push(LibraryFragment()) },
                Feature(R.drawable.ic3d2_radio, "Radio Murottal") { act.push(RadioFragment()) },
                Feature(R.drawable.ic3d3_bookmark, "Bookmark Ayat") { act.push(BookmarkFragment()) }
            ))
            bindMoreSection(requireContext(), content.sectionPanduan, "Panduan Cepat")
            listOf(
                "hadits" to "Hadits", "tajwid" to "Tajwid",
                "wudhu" to "Panduan Wudhu", "panduan-sholat" to "Panduan Sholat"
            ).forEachIndexed { i, (key, judul) ->
                if (i > 0) addMoreHairline(inflater, content.panduanContainer)
                addMoreListRow(inflater, content.panduanContainer,
                    null, judul, "Baca panduan lengkap") {
                    if (key == "hadits") act.push(HaditsFragment()) else act.push(GuideFragment.newInstance(key))
                }
            }
        }
}

class ZakatFragment : Fragment() {
    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View =
        moreScreen(inflater, container, "Kalkulator", "Kalkulator Zakat",
            "Mal, profesi & fitrah — hasil langsung", R.drawable.ic3d2_zakat) { box, _ ->
            val ctx = requireContext()
            val content = MoreZakatBinding.inflate(inflater, box, false)
            box.addView(content.root)
            var mode = 0
            val harta = MoreNumberField(ctx, content.fieldHarta,
                "Total harta tersimpan 1 tahun (Rp)")
            val gaji = MoreNumberField(ctx, content.fieldGaji,
                "Penghasilan per bulan (Rp)")
            val emas = MoreNumberField(ctx, content.fieldEmas,
                "Harga emas per gram hari ini (Rp)")
            val jiwa = MoreNumberField(ctx, content.fieldJiwa,
                "Jumlah jiwa yang ditanggung")
            val beras = MoreNumberField(ctx, content.fieldBeras,
                "Harga beras per kg (Rp)")
            val fields = listOf(harta, gaji, emas, jiwa, beras)
            fun hitung() {
                val hargaEmas = emas.digits(); val nisab = 85 * hargaEmas
                when (mode) {
                    0 -> showMoreCalcResult(inflater, content.hasil, "Zakat Mal", listOf(
                        "Nisab (85 gram emas)" to if (hargaEmas > 0) rupiah(nisab) else "isi harga emas",
                        "Harta kamu" to rupiah(harta.digits()),
                        "Status" to when {
                            hargaEmas <= 0L -> "—"
                            harta.digits() >= nisab -> "Wajib zakat"
                            else -> "Belum wajib"
                        },
                        "Zakat 2,5%" to rupiah(Zakat.mal(harta.digits(), hargaEmas))
                    ), "Wajib bila harta mencapai nisab dan tersimpan satu tahun (haul).")
                    1 -> showMoreCalcResult(inflater, content.hasil, "Zakat Profesi", listOf(
                        "Nisab per bulan" to if (hargaEmas > 0) rupiah(nisab / 12) else "isi harga emas",
                        "Penghasilan / bulan" to rupiah(gaji.digits()),
                        "Status" to when {
                            hargaEmas <= 0L -> "—"
                            gaji.digits() >= nisab / 12 -> "Wajib zakat"
                            else -> "Belum wajib"
                        },
                        "Zakat 2,5% / bulan" to rupiah(Zakat.profesi(gaji.digits(), hargaEmas)),
                        "Setahun" to rupiah(Zakat.profesi(gaji.digits(), hargaEmas) * 12)
                    ), "Dikeluarkan tiap menerima penghasilan bila mencapai nisab bulanan.")
                    else -> showMoreCalcResult(inflater, content.hasil, "Zakat Fitrah", listOf(
                        "Jumlah jiwa" to "${jiwa.digits()} jiwa",
                        "Takaran" to "2,5 kg beras / jiwa",
                        "Total beras" to "${jiwa.digits() * 25 / 10},${jiwa.digits() * 25 % 10} kg",
                        "Nilai uang" to rupiah(Zakat.fitrah(jiwa.digits().toInt(), beras.digits()))
                    ), "Dibayar sebelum sholat Idulfitri, untuk setiap jiwa yang ditanggung.")
                }
            }
            fun tampil() {
                val vis = when (mode) {
                    0 -> listOf(harta, emas); 1 -> listOf(gaji, emas); else -> listOf(jiwa, beras)
                }
                fields.forEach {
                    it.root.visibility = if (it in vis) View.VISIBLE else View.GONE
                }
                hitung()
            }
            bindMoreSegmented(ctx, content.segMode,
                listOf("Mal", "Profesi", "Fitrah")) { i -> mode = i; tampil() }
            fields.forEach { f -> f.onTextChanged = { hitung() } }
            content.catatan.root.text =
                "Nisab zakat mal & profesi setara 85 gram emas. Harga emas dan beras isi sesuai harga hari ini di daerahmu."
            tampil()
        }
}

class DoaFragment : Fragment() {
    private var rerenderDoa: () -> Unit = {}
    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        return moreScreen(inflater, container, "Doa", "Doa Harian",
            "Arab, latin & arti per kategori", R.drawable.ic3d2_doa,
            onAa = {
                ReadingSettings.showSheet(requireContext(), "doa") {
                    rerenderDoa()
                }
            }) { box, act ->
            val ctx = requireContext()
            val content = MoreDoaBinding.inflate(inflater, box, false)
            box.addView(content.root)
            val search = MoreSearchField(ctx, content.search, "Cari doa…")
            var gridMode = ctx.viewModeGrid("doa")
            val list = content.listBox
            bindMoreViewMode(ctx, content.viewmode, "doa") { g ->
                gridMode = g; rerenderDoa(); list.animateLayoutSwap()
            }
            repeat(4) { addMoreSkeleton(inflater, list, 110) }
            act.loading(true)
            var kat = "Semua"; var cari = ""; var tampil = 20
            var debounce: Job? = null
            lifecycleScope.launch {
                try {
                    val semua = withContext(Dispatchers.IO) { Content.doa(ctx) }
                    val indeks = Content.doaIndex
                    val kategori = listOf("Semua") + semua.map { it.kategori }.distinct()
                    var generasi = 0
                    var renderedKey = ""; var renderedCount = 0
                    var renderedLastKat = ""; var moreBtn: View? = null
                    fun render() {
                        val gen = ++generasi
                        lifecycleScope.launch {
                            val hasil = withContext(Dispatchers.Default) {
                                val q = cari.trim().lowercase()
                                semua.indices.filter { i ->
                                    (kat == "Semua" || semua[i].kategori == kat) &&
                                        (q.isBlank() || indeks.getOrElse(i) { "" }.contains(q))
                                }.map { semua[it] }
                            }
                            if (gen != generasi || !isAdded) return@launch
                            val rKey = "$kat|${cari.trim().lowercase()}|$gridMode"
                            val appendOnly = rKey == renderedKey &&
                                tampil > renderedCount && renderedCount > 0
                            if (!appendOnly) { list.clear(); renderedCount = 0; renderedLastKat = "" }
                            else moreBtn?.let { list.removeView(it) }
                            if (hasil.isEmpty()) {
                                addMoreSub(inflater, list, "Tidak ada doa yang cocok.")
                                return@launch
                            }
                            var lastKat = if (appendOnly) renderedLastKat else ""
                            var pendingCards = mutableListOf<View>()
                            fun flushCards() {
                                if (pendingCards.isEmpty()) return
                                if (gridMode) addMoreGridRows(inflater, list, pendingCards, 2)
                                else pendingCards.forEach { list.addView(it) }
                                pendingCards = mutableListOf()
                            }
                            for ((idx, doa) in hasil.subList(renderedCount, minOf(tampil, hasil.size)).withIndex()) {
                                if (gen != generasi || !isAdded) return@launch
                                if (doa.kategori != lastKat) {
                                    flushCards()
                                    lastKat = doa.kategori
                                    addMoreSection(inflater, list, lastKat,
                                        "${hasil.count { it.kategori == lastKat }} doa")
                                }
                                val card = MoreDoaCardBinding.inflate(inflater, list, false)
                                card.root.pressScale()
                                card.root.setOnClickListener {
                                    act.pushShared(
                                        ContentDetailFragment.newInstance(
                                            doa.judul, doa.arab,
                                            listOf(doa.latin, doa.arti)
                                                .filter { it.isNotBlank() }
                                                .joinToString("\n\n"),
                                            doa.kategori),
                                        card.root, "content_detail")
                                }
                                card.doaTitle.root.text = doa.judul
                                card.doaTitle.root.textSize = 17f
                                card.doaArab.text = if (ReadingSettings.tajwid(ctx))
                                    ReadingSettings.tajwidColorize(ctx, doa.arab)
                                else doa.arab
                                card.doaArab.textSize =
                                    ReadingSettings.scaledArab(ctx, 26f)
                                card.doaArab.typeface = ReadingSettings.typeface(ctx)
                                card.doaArab.setLineSpacing(
                                    0f, ReadingSettings.lineHeight(ctx))
                                if (ReadingSettings.showLatin(ctx)) {
                                    card.doaLatin.text = normalizeContentText(doa.latin)
                                    card.doaLatin.textSize =
                                        ReadingSettings.scaledLatin(ctx, 14f)
                                    card.doaLatin.setLineSpacing(
                                        0f, ReadingSettings.lineHeight(ctx))
                                } else card.doaLatin.visibility = View.GONE
                                if (ReadingSettings.showArti(ctx)) {
                                    card.doaArti.text = normalizeContentText(doa.arti)
                                    card.doaArti.textSize =
                                        ReadingSettings.scaledArti(ctx, 14f)
                                    card.doaArti.setLineSpacing(
                                        0f, ReadingSettings.lineHeight(ctx))
                                } else card.doaArti.visibility = View.GONE
                                card.root.riseIn()
                                pendingCards += card.root
                                if (idx % 5 == 4) delay(16)
                            }
                            flushCards()
                            renderedKey = rKey
                            renderedCount = minOf(tampil, hasil.size)
                            renderedLastKat = lastKat
                            if (hasil.size > tampil) {
                                val btn = MoreButtonTonalBinding.inflate(
                                    inflater, list, false)
                                bindMoreButton(btn.button,
                                    "Tampilkan Lagi (${hasil.size - tampil} tersisa)"
                                ) { tampil += 20; render() }
                                moreBtn = btn.root
                                list.addView(btn.root)
                            } else moreBtn = null
                        }
                    }
                    rerenderDoa = { render() }
                    addMoreChipRow(inflater, content.chipBox, kategori) { i ->
                        kat = kategori[i]; tampil = 20; render()
                    }
                    search.onTextChanged = { teks ->
                        cari = teks; tampil = 20
                        debounce?.cancel()
                        debounce = lifecycleScope.launch {
                            delay(220)
                            if (isAdded) render()
                        }
                    }
                    render()
                } catch (e: Exception) {
                    list.clear()
                    addMoreSub(inflater, list, "Doa belum bisa dimuat. Coba lagi.")
                } finally { act.loading(false) }
            }
        }
    }
}

class TentangFragment : Fragment() {
    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View =
        moreScreen(inflater, container, "Nezha Valkyrie Soft", "Tentang & Pembaruan",
            "Versi ${BuildConfig.VERSION_NAME}", R.drawable.ic3d3_tentang) { box, act ->
            val content = MoreTentangBinding.inflate(inflater, box, false)
            box.addView(content.root)
            val rows = listOf(
                content.row0, content.row1, content.row2,
                content.row3, content.row4, content.row5)
            val data = listOf(
                "Organisasi" to "Nezha Valkyrie Soft",
                "Versi" to BuildConfig.VERSION_NAME,
                "Jadwal sholat" to "Aladhan • Kemenag",
                "Data Qur'an" to "equran.id",
                "Murottal per ayat" to "Al-Afasi",
                "Data hadits" to "9 kitab"
            )
            rows.forEachIndexed { i, row ->
                row.rowLabel.text = data[i].first
                row.rowValue.text = data[i].second
            }
            bindMoreButton(content.btnDeveloper.button, "Halaman Developer") {
                act.push(DeveloperFragment())
            }
            bindMoreButton(content.btnUpdate.button, "Cek Pembaruan") {
                Updater.check(act, manual = true)
            }
        }
}

class DeveloperFragment : Fragment() {
    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View =
        moreScreen(inflater, container, "Nezha Valkyrie Soft", "Developer",
            "Tim NurQalam", R.drawable.ic3d3_tentang) { box, act ->
            val ctx = requireContext()
            val content = MoreDeveloperBinding.inflate(inflater, box, false)
            box.addView(content.root)
            content.heroEyebrow.root.text = "ORGANISASI"
            content.heroCard.riseIn()
            bindMoreSection(ctx, content.sectionTim, "Tim NurQalam", "3 orang")
            fun orang(
                binding: MorePersonBinding, foto: Int, nama: String,
                peran: String, fokusY: Float = 0.5f
            ) {
                binding.personPhoto.setImageResource(foto)
                binding.personPhoto.contentDescription = nama
                // Object-fit cover dengan titik fokus wajah:
                // geser crop vertikal agar wajah pas di tengah frame.
                binding.personPhoto.post {
                    val d = binding.personPhoto.drawable ?: return@post
                    val scale = maxOf(
                        binding.personPhoto.width.toFloat() / d.intrinsicWidth,
                        binding.personPhoto.height.toFloat() / d.intrinsicHeight
                    )
                    val dx = (binding.personPhoto.width -
                        d.intrinsicWidth * scale) / 2f
                    val dy = binding.personPhoto.height / 2f -
                        d.intrinsicHeight * scale * fokusY
                    binding.personPhoto.imageMatrix =
                        android.graphics.Matrix().apply {
                            setScale(scale, scale); postTranslate(dx, dy)
                        }
                }
                binding.personPhoto.clipToOutline = true
                binding.personPhoto.outlineProvider =
                    object : android.view.ViewOutlineProvider() {
                        override fun getOutline(
                            view: View, outline: android.graphics.Outline
                        ) {
                            outline.setRoundRect(
                                0, 0, view.width, view.height, ctx.dp(20).toFloat())
                        }
                    }
                binding.personName.text = nama
                binding.personRole.text = peran
                binding.root.riseIn()
            }
            orang(content.person0, R.drawable.foto_dadan,
                "Dadan Hidayat", "Developer & Maintainer")
            orang(content.person1, R.drawable.foto_nabila,
                "Nabila Putri Auliya", "UI/UX Designer")
            orang(content.person2, R.drawable.foto_hendry,
                "Hendry Ramadhan", "Visual Designer", fokusY = 0.16f)

            bindMoreSection(ctx, content.sectionDonasi, "Donasi")
            val donasi = content.donasiCard.cardInner
            content.donasiCard.root.riseIn()
            fun salin(label: String, nomor: String) {
                val cm = ctx.getSystemService(
                    android.content.ClipboardManager::class.java)
                cm.setPrimaryClip(android.content.ClipData.newPlainText(label, nomor))
                box.snack("$label tersalin: $nomor")
            }
            listOf(
                "Dana" to "08155292003",
                "GoPay" to "08155292003",
                "BRI" to "-",
                "BCA" to "-",
                "Jago" to "-"
            ).forEachIndexed { i, (label, nomor) ->
                if (i > 0) addMoreHairline(inflater, donasi)
                addMoreListRow(inflater, donasi, null, label, nomor) {
                    if (nomor != "-") salin(label, nomor)
                }
            }
        }
}
