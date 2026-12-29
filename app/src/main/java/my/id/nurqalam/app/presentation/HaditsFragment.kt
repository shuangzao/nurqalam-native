package my.id.nurqalam.app.presentation

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.text.Editable
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextWatcher
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.animation.OvershootInterpolator
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import androidx.core.content.FileProvider
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.google.android.material.button.MaterialButton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import my.id.nurqalam.app.R
import my.id.nurqalam.app.data.Repository
import my.id.nurqalam.app.databinding.HaditsBackBarBinding
import my.id.nurqalam.app.databinding.HaditsButtonTonalBinding
import my.id.nurqalam.app.databinding.HaditsCardBinding
import my.id.nurqalam.app.databinding.HaditsChipBinding
import my.id.nurqalam.app.databinding.HaditsContentBinding
import my.id.nurqalam.app.databinding.HaditsDetailBinding
import my.id.nurqalam.app.databinding.HaditsDownloadBinding
import my.id.nurqalam.app.databinding.HaditsFragmentBinding
import my.id.nurqalam.app.databinding.HaditsGridClipBinding
import my.id.nurqalam.app.databinding.HaditsGridColumnBinding
import my.id.nurqalam.app.databinding.HaditsGridRowBinding
import my.id.nurqalam.app.databinding.HaditsHeaderBinding
import my.id.nurqalam.app.databinding.HaditsProgressBinding
import my.id.nurqalam.app.databinding.HaditsSearchBinding
import my.id.nurqalam.app.databinding.HaditsSectionHeaderBinding
import my.id.nurqalam.app.databinding.HaditsSkeletonBinding
import my.id.nurqalam.app.databinding.HaditsSubBinding
import my.id.nurqalam.app.databinding.HaditsViewmodeBinding
import my.id.nurqalam.app.presentation.components.animateLayoutSwap
import my.id.nurqalam.app.presentation.components.viewModeGrid
import java.io.File
import java.io.FileOutputStream

/**
 * Halaman Hadits lengkap: data diunduh sekali (seperti konten Qur'an)
 * lalu 100% offline. Kategori per kitab & tema, cari, acak, favorit,
 * bagikan sebagai gambar quote bagus untuk WA/sosmed.
 * Struktur UI dari layout XML hadits_*; Kotlin hanya inflate/binding/state.
 */

private fun bindHaditsHeader(
    binding: HaditsHeaderBinding, eyebrow: String, title: String,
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

private fun Fragment.bindHaditsBackBar(
    binding: HaditsBackBarBinding, label: String, onAa: (() -> Unit)? = null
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

private fun bindHaditsSection(
    ctx: Context, binding: HaditsSectionHeaderBinding,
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

private fun bindHaditsButton(
    button: MaterialButton, label: String, onClick: () -> Unit
) {
    button.text = label
    button.pressScale()
    button.setOnClickListener { onClick() }
}

/** Progress bar XML (pengganti NoorProgress) dengan animasi lebar. */
private class HaditsProgress(
    private val ctx: Context,
    private val binding: HaditsProgressBinding,
    private val max: Int
) {
    private var animator: android.animation.ValueAnimator? = null
    var progress: Int = 0
        set(v) {
            field = v.coerceIn(0, max)
            paint(animate = true)
        }

    private fun paint(animate: Boolean) {
        val track = binding.root
        val fill = binding.progressFill
        if (track.width == 0) {
            track.post { paint(animate = false) }
            return
        }
        val target = (track.width * progress / max.toFloat()).toInt()
            .coerceAtLeast(if (progress > 0) ctx.dp(6) else 0)
        val lp = fill.layoutParams
        animator?.cancel()
        if (animate && lp.width != target &&
            kotlin.math.abs(target - lp.width) > ctx.dp(24)
        ) {
            animator = android.animation.ValueAnimator.ofInt(lp.width, target).apply {
                duration = 300
                interpolator = android.view.animation.DecelerateInterpolator()
                addUpdateListener {
                    lp.width = it.animatedValue as Int
                    fill.layoutParams = lp
                }
                start()
            }
        } else {
            lp.width = target
            fill.layoutParams = lp
        }
    }
}

/** Search pill XML (pengganti NoorSearchField). */
private class HaditsSearchField(
    private val binding: HaditsSearchBinding, hint: String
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

/** Toggle Daftar/Grid XML (pengganti NoorViewModeToggle). */
private fun bindHaditsViewMode(
    ctx: Context, binding: HaditsViewmodeBinding, key: String,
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
private fun addHaditsGridRows(
    inflater: LayoutInflater, parent: LinearLayout, views: List<View>,
    columns: Int = 2, gapDp: Int = 10
) {
    val ctx = parent.context
    val row = HaditsGridRowBinding.inflate(inflater, parent, false)
    val cols = (0 until columns).map { i ->
        val col = HaditsGridColumnBinding.inflate(inflater, row.root, false)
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
            val clip = HaditsGridClipBinding.inflate(inflater, cols[target], false)
            view.layoutParams = FrameLayout.LayoutParams(-1, measured)
            clip.root.addView(view, 0)
            clip.gridFade.background = GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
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

private fun addHaditsSkeleton(
    inflater: LayoutInflater, parent: ViewGroup, heightDp: Int
) {
    val binding = HaditsSkeletonBinding.inflate(inflater, parent, false)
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

private fun addHaditsSub(inflater: LayoutInflater, parent: ViewGroup, text: String) {
    val binding = HaditsSubBinding.inflate(inflater, parent, false)
    binding.root.text = text
    parent.addView(binding.root)
}

class HaditsFragment : Fragment() {
    private var rerenderVisual: () -> Unit = {}
    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View {
        val binding = HaditsFragmentBinding.inflate(inflater, container, false)
        val scroll = binding.scroll
        val ctx = requireContext()
        val act = requireActivity() as MainActivity
        val repo = Repository(ctx)
        bindHaditsBackBar(binding.backBar, "KEMBALI") {
            ReadingSettings.showSheet(ctx, "hadits") { rerenderVisual() }
        }
        bindHaditsHeader(binding.header,
            "Al-Qur'an & Hadits", "Hadits",
            "9 kitab • Arab & terjemahan • offline sesudah diunduh",
            R.drawable.ic3d3_hadits)

        val statusBox = binding.statusBox
        val contentBox = binding.contentBox

        // Kartu unduh dengan progres jelas
        fun showDownload() {
            statusBox.clear()
            val card = HaditsDownloadBinding.inflate(inflater, statusBox, false)
            card.root.riseIn()
            card.downloadSub.root.text = "9 kitab • ±2.700 hadits • offline"
            val progress = HaditsProgress(ctx, card.downloadProgress, max = 100)
            card.downloadLabel.root.text = "Belum terunduh"
            bindHaditsButton(card.btnDownload.button, "Unduh Hadits Sekarang") {
                card.downloadLabel.root.text = "Menghubungi server…"
                lifecycleScope.launch {
                    try {
                        withContext(Dispatchers.IO) {
                            repo.downloadHadith { pct, lbl ->
                                act.runOnUiThread {
                                    progress.progress = pct
                                    card.downloadLabel.root.text = lbl
                                }
                            }
                        }
                        statusBox.clear()
                        loadContent(contentBox, scroll)
                    } catch (e: Exception) {
                        card.downloadLabel.root.text =
                            "Unduhan gagal. Periksa koneksi, lalu ketuk unduh lagi."
                    }
                }
            }
            statusBox.addView(card.root)
        }

        if (repo.hasOfflineHadith()) loadContent(contentBox, scroll)
        else showDownload()
        return binding.root
    }

    private fun loadContent(contentBox: LinearLayout, scroll: ScrollView) {
        val ctx = requireContext()
        val act = requireActivity() as MainActivity
        val repo = Repository(ctx)
        val inflater = LayoutInflater.from(ctx)
        contentBox.clear()
        repeat(4) { addHaditsSkeleton(inflater, contentBox, 90) }
        act.loading(true)
        lifecycleScope.launch {
            try {
                val all = withContext(Dispatchers.IO) { repo.hadithList() }
                contentBox.clear()
                renderContent(contentBox, scroll, all)
            } catch (e: Exception) {
                contentBox.clear()
                addHaditsSub(inflater, contentBox,
                    "Hadits belum bisa dimuat. Periksa koneksi, lalu coba lagi.")
            } finally { act.loading(false) }
        }
    }

    private fun renderContent(
        contentBox: LinearLayout, scroll: ScrollView,
        all: List<Repository.HadithItem>
    ) {
        val ctx = requireContext()
        val inflater = LayoutInflater.from(ctx)
        val repo = Repository(ctx)
        var kategori = "Semua"
        var query = ""
        var tampil = 15

        val content = HaditsContentBinding.inflate(inflater, contentBox, false)
        contentBox.addView(content.root)

        // Hadits acak hari ini — tampilan buku lipatan Islami:
        // dua halaman + garis lipatan tengah + ornamen emas.
        val hero = content.heroCard
        hero.riseIn()
        content.foldLeft.background = GradientDrawable(
            GradientDrawable.Orientation.LEFT_RIGHT,
            intArrayOf(0xFF0D3527.toInt(), 0xFF11402F.toInt()))
        content.foldRight.background = GradientDrawable(
            GradientDrawable.Orientation.LEFT_RIGHT,
            intArrayOf(0xFF11402F.toInt(), 0xFF0A2B20.toInt()))
        content.foldShadow.background = GradientDrawable(
            GradientDrawable.Orientation.LEFT_RIGHT,
            intArrayOf(0x00000000, 0x66000000, 0x00000000))
        content.heroEyebrow.root.text = "HADITS PILIHAN"
        content.heroEyebrow.root.gravity = Gravity.CENTER
        var acak = all.random()
        fun setAcak(h: Repository.HadithItem, animate: Boolean) {
            acak = h
            content.heroArab.text = if (ReadingSettings.tajwid(ctx))
                ReadingSettings.tajwidColorize(ctx, h.arab) else h.arab
            content.heroArab.textSize = ReadingSettings.scaledArab(ctx, 20f)
            content.heroArab.typeface = ReadingSettings.typeface(ctx)
            content.heroArab.setLineSpacing(0f, ReadingSettings.lineHeight(ctx))
            content.heroArti.text = "“${h.arti}”"
            content.heroArti.textSize = ReadingSettings.scaledArti(ctx, 15f)
            content.heroArti.setLineSpacing(0f, ReadingSettings.lineHeight(ctx))
            content.heroArti.visibility = if (ReadingSettings.showArti(ctx))
                View.VISIBLE else View.GONE
            content.heroSumber.text = "HR. ${h.kitab} No. ${h.nomor}"
            if (animate) {
                listOf(content.heroArab, content.heroArti, content.heroSumber)
                    .forEachIndexed { i, v ->
                        v.alpha = 0f; v.translationY = ctx.dp(14).toFloat()
                        v.animate().alpha(1f).translationY(0f)
                            .setDuration(380).setStartDelay(70L * i).start()
                    }
            }
        }
        bindHaditsButton(content.btnAcak.button, "Acak Lagi") {
            setAcak(all.random(), true)
        }
        bindHaditsButton(content.btnBagikan.button, "Bagikan Gambar") {
            shareImage(acak)
        }
        hero.pressScale()
        hero.setOnClickListener {
            (requireActivity() as MainActivity).pushShared(
                HaditsDetailFragment.newInstance(acak), hero, "hadits_pilihan")
        }
        setAcak(acak, false)

        val search = HaditsSearchField(content.search, "Cari hadits, mis. sabar…")

        // Kategori: kitab + tema + favorit
        val kitabList = all.map { it.kitab }.distinct()
        val tema = linkedMapOf(
            "Iman" to listOf("iman", "islam", "tauhid"),
            "Sholat" to listOf("shalat", "sholat", "masjid", "adzan"),
            "Puasa" to listOf("puasa", "ramadhan"),
            "Akhlak" to listOf("akhlak", "jujur", "amanah", "sabar"),
            "Ilmu" to listOf("ilmu", "belajar", "mengajar"),
            "Keluarga" to listOf("istri", "suami", "anak", "orang tua"),
            "Rezeki" to listOf("rezeki", "harta", "sedekah", "zakat"),
            "Doa & Dzikir" to listOf("doa", "dzikir", "istighfar")
        )
        val kategoriList = listOf("Semua", "Favorit") + kitabList + tema.keys
        bindHaditsSection(ctx, content.sectionKategori,
            "Kategori", "${all.size} hadits tersimpan offline")

        val listBox = content.listBox
        var gridMode = ctx.viewModeGrid("hadits")
        bindHaditsViewMode(ctx, content.viewmode, "hadits") { g ->
            gridMode = g; rerenderVisual(); listBox.animateLayoutSwap()
        }

        // Indeks cari lowercase sekali saja: filter tidak lagi
        // lowercase ribuan teks tiap ketikan.
        val indeks = repo.hadithIndex()
        var cacheKey = ""
        var cacheList: List<Repository.HadithItem> = all
        var searchJob: Job? = null
        var generasi = 0
        var renderedKey = ""; var renderedCount = 0
        var moreBtn: View? = null

        suspend fun filtered(): List<Repository.HadithItem> {
            val key = "$kategori|${query.trim().lowercase()}"
            if (key == cacheKey) return cacheList
            val q = query.trim().lowercase()
            val hasil = withContext(Dispatchers.Default) {
                // Limit awal: kumpulkan maks 300 hasil pertama, cukup
                // untuk paging; pencarian berhenti lebih awal.
                val out = ArrayList<Repository.HadithItem>(64)
                val kataTema = tema[kategori]
                for (i in all.indices) {
                    val h = all[i]
                    val lolosKategori = when {
                        kategori == "Semua" -> true
                        kategori == "Favorit" ->
                            repo.trackerGet("hadits_fav_${h.kitab}_${h.nomor}")
                        kataTema != null -> kataTema.any { indeks[i].contains(it) }
                        else -> h.kitab == kategori
                    }
                    if (!lolosKategori) continue
                    if (q.length >= 2 && !indeks[i].contains(q)) continue
                    out.add(h)
                    if (out.size >= 300) break
                }
                out
            }
            cacheKey = key; cacheList = hasil
            return hasil
        }

        fun renderList() {
            val gen = ++generasi
            searchJob?.cancel()
            searchJob = lifecycleScope.launch {
                val list = filtered()
                if (gen != generasi || !isAdded) return@launch
                val rKey = "$kategori|${query.trim().lowercase()}|$gridMode"
                val appendOnly = rKey == renderedKey && tampil > renderedCount &&
                    renderedCount > 0
                if (!appendOnly) { listBox.clear(); renderedCount = 0 }
                else moreBtn?.let { listBox.removeView(it) }
                if (list.isEmpty()) {
                    addHaditsSub(inflater, listBox,
                        if (kategori == "Favorit")
                            "Belum ada favorit. Ketuk bookmark pada hadits."
                        else "Tidak ada hadits cocok.")
                    return@launch
                }
                // Render bertahap per frame supaya scroll/ketik tetap mulus.
                val slice = list.subList(renderedCount, minOf(tampil, list.size))
                if (gridMode) {
                    slice.chunked(6).forEach { chunk ->
                        if (gen != generasi) return@launch
                        addHaditsGridRows(inflater, listBox,
                            chunk.map { hadithCard(it, listBox) }, 2)
                        delay(16)
                    }
                } else for ((idx, h) in slice.withIndex()) {
                    if (gen != generasi) return@launch
                    val card = hadithCard(h, listBox); listBox.addView(card)
                    if (appendOnly) { card.alpha = 0f; card.translationY = ctx.dp(12).toFloat()
                        card.animate().alpha(1f).translationY(0f).setDuration(280).start() }
                    if (idx % 5 == 4) delay(16)
                }
                renderedKey = rKey; renderedCount = minOf(tampil, list.size)
                if (list.size > tampil) {
                    val btn = HaditsButtonTonalBinding.inflate(
                        inflater, listBox, false)
                    bindHaditsButton(btn.button,
                        "Tampilkan Lagi (${list.size - tampil} tersisa)"
                    ) { tampil += 15; renderList() }
                    moreBtn = btn.root
                    listBox.addView(btn.root)
                } else moreBtn = null
            }
        }

        kategoriList.forEach { kat ->
            val chip = HaditsChipBinding.inflate(
                inflater, content.chips.chipRow, false)
            chip.chip.text = kat
            chip.chip.pressScale()
            chip.chip.setOnClickListener {
                kategori = kat; tampil = 15; renderList()
                scroll.smoothScrollTo(0, content.chips.root.top)
            }
            content.chips.chipRow.addView(chip.root)
        }
        // Debounce 280 ms: filter jalan sekali setelah berhenti mengetik,
        // di background, hasil lama dibatalkan (anti lag parah).
        var debounceJob: Job? = null
        search.onTextChanged = { teks ->
            query = teks; tampil = 15
            debounceJob?.cancel()
            debounceJob = lifecycleScope.launch {
                delay(280)
                if (isAdded) renderList()
            }
        }
        rerenderVisual = {
            setAcak(acak, false)
            renderList()
        }
        renderList()
    }

    private fun hadithCard(h: Repository.HadithItem, parent: ViewGroup): View {
        val ctx = requireContext()
        val inflater = LayoutInflater.from(ctx)
        val repo = Repository(ctx)
        val card = HaditsCardBinding.inflate(inflater, parent, false)
        card.root.pressScale()
        card.root.setOnClickListener {
            (requireActivity() as MainActivity).pushShared(
                ContentDetailFragment.newInstance(
                    "HR. ${h.kitab} No. ${h.nomor}", h.arab, h.arti,
                    "Hadits Pilihan"),
                card.root, "content_detail")
        }
        val favKey = "hadits_fav_${h.kitab}_${h.nomor}"
        card.cardSumber.text = "HR. ${h.kitab} • No. ${h.nomor}"
        card.favoritIcon.setColorFilter(ctx.color(
            if (repo.trackerGet(favKey)) R.color.accent else R.color.muted))
        card.btnFavorit.pressScale()
        card.btnFavorit.setOnClickListener {
            val now = !repo.trackerGet(favKey)
            repo.trackerSet(favKey, now)
            card.favoritIcon.setColorFilter(ctx.color(
                if (now) R.color.accent else R.color.muted))
            card.favoritIcon.scaleX = 0.6f; card.favoritIcon.scaleY = 0.6f
            card.favoritIcon.animate().scaleX(1f).scaleY(1f).setDuration(260)
                .setInterpolator(OvershootInterpolator(2.4f))
                .start()
            card.root.snack(if (now) "Ditambah ke favorit" else "Dihapus dari favorit")
        }
        if (h.arab.isNotBlank()) {
            card.cardArab.text = if (ReadingSettings.tajwid(ctx))
                ReadingSettings.tajwidColorize(ctx, h.arab) else h.arab
            card.cardArab.textSize = ReadingSettings.scaledArab(ctx, 21f)
            card.cardArab.typeface = ReadingSettings.typeface(ctx)
            card.cardArab.setLineSpacing(0f, ReadingSettings.lineHeight(ctx))
        } else {
            card.cardArab.visibility = View.GONE
            card.cardOrnament.root.visibility = View.GONE
        }
        if (ReadingSettings.showArti(ctx)) {
            card.cardArti.text = h.arti
            card.cardArti.textSize = ReadingSettings.scaledArti(ctx, 15.5f)
            card.cardArti.setLineSpacing(0f, ReadingSettings.lineHeight(ctx))
        } else card.cardArti.visibility = View.GONE
        bindHaditsButton(card.btnGambar.button, "Gambar") { shareImage(h) }
        bindHaditsButton(card.btnTeks.button, "Teks") { shareText(h) }
        bindHaditsButton(card.btnSalin.button, "Salin") {
            val cm = ctx.getSystemService(ClipboardManager::class.java)
            cm.setPrimaryClip(ClipData.newPlainText(
                "hadits", "${h.arti}\n— HR. ${h.kitab} No. ${h.nomor}"))
            card.root.snack("Hadits tersalin")
        }
        card.root.riseIn()
        return card.root
    }

    private fun shareText(h: Repository.HadithItem) {
        val teks = "“${h.arti}”\n\n— HR. ${h.kitab} No. ${h.nomor}\n\nNurQalam"
        startActivity(Intent.createChooser(
            Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, teks)
            }, "Bagikan hadits"))
    }

    /** Gambar quote 1080×1350 emerald-orname untuk WA/sosmed. */
    private fun shareImage(h: Repository.HadithItem) {
        val ctx = requireContext()
        lifecycleScope.launch {
            try {
                val file = withContext(Dispatchers.IO) { buatGambarQuote(h) }
                val uri = FileProvider.getUriForFile(
                    ctx, "my.id.nurqalam.app.fileprovider", file)
                startActivity(Intent.createChooser(
                    Intent(Intent.ACTION_SEND).apply {
                        type = "image/png"
                        putExtra(Intent.EXTRA_STREAM, uri)
                        putExtra(Intent.EXTRA_TEXT,
                            "HR. ${h.kitab} No. ${h.nomor} — NurQalam")
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }, "Bagikan gambar hadits"))
            } catch (e: Exception) {
                requireView().snack("Gagal membuat gambar, coba lagi ya")
            }
        }
    }

    private fun buatGambarQuote(h: Repository.HadithItem): File {
        val ctx = requireContext()
        val w = 1080
        // Auto-fit canggih: ukuran font Arab+terjemahan dicari (binary
        // search skala) supaya SELURUH teks muat di area konten 1080x1350
        // tanpa overflow/truncate. Teks sangat panjang: font turun sampai
        // batas terbaca, lalu kanvas memanjang (maks 2160) — tidak pernah
        // teks keluar bingkai atau menabrak brand.
        fun textLayout(
            teks: String, size: Float, color: Int, typeface: Typeface,
            spacing: Float = 1.45f
        ): StaticLayout {
            val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                textSize = size; this.color = color; this.typeface = typeface
            }
            return StaticLayout.Builder
                .obtain(teks, 0, teks.length, paint, w - 220)
                .setAlignment(Layout.Alignment.ALIGN_CENTER)
                .setLineSpacing(0f, spacing)
                .build()
        }
        val serif = Typeface.create("serif", Typeface.NORMAL)
        val serifItalic = Typeface.create("serif", Typeface.ITALIC)
        val medium = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        val gold = 0xFFD6B25E.toInt(); val cream = 0xFFF7F3EA.toInt()
        // Ukuran dasar menurut panjang, lalu diskala auto-fit.
        val baseArti = when {
            h.arti.length < 140 -> 56f
            h.arti.length < 300 -> 48f
            h.arti.length < 600 -> 42f
            else -> 38f
        }
        val baseArab = when {
            h.arab.length < 200 -> 54f
            h.arab.length < 450 -> 46f
            else -> 40f
        }
        class Susunan(val skala: Float) {
            val eyebrow = textLayout("H A D I T S", 34f, gold, medium)
            val arab = if (h.arab.isNotBlank())
                textLayout(h.arab, baseArab * skala, cream, serif, 1.65f)
                else null
            val orn = textLayout("۞", 42f, gold, serif)
            val quote = textLayout(
                "“${h.arti}”", baseArti * skala, cream, serifItalic, 1.45f)
            val sumber = textLayout(
                "— HR. ${h.kitab} No. ${h.nomor}", 37f, gold, medium)
            val brand = textLayout("NurQalam", 40f, 0xFFBFE3D2.toInt(), medium)
            // Jarak antarblok ikut skala, ada batas minimum.
            val gap = (44f * skala).coerceAtLeast(24f)
            val tinggiKonten = eyebrow.height + gap +
                (arab?.let { it.height + gap } ?: 0f) +
                orn.height + gap + quote.height + gap + sumber.height
        }
        val atas = 130f; val bawahBrand = 170f
        var skala = 1f
        var sus = Susunan(skala)
        val ruang1350 = 1350f - atas - bawahBrand
        if (sus.tinggiKonten > ruang1350) {
            // Binary search skala terbesar yang masih muat (min 0.62).
            var lo = 0.62f; var hi = 1f
            repeat(14) {
                val mid = (lo + hi) / 2f
                if (Susunan(mid).tinggiKonten <= ruang1350) lo = mid else hi = mid
            }
            skala = lo; sus = Susunan(skala)
        }
        // Masih tidak muat di font minimum -> kanvas memanjang seperlunya.
        val hgt = maxOf(1350,
            (atas + sus.tinggiKonten + bawahBrand).toInt()).coerceAtMost(2160)
        val bmp = Bitmap.createBitmap(w, hgt, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val bgPaint = Paint().apply {
            shader = LinearGradient(
                0f, 0f, 0f, hgt.toFloat(),
                0xFF11402F.toInt(), 0xFF081F17.toInt(), Shader.TileMode.CLAMP)
        }
        canvas.drawRect(0f, 0f, w.toFloat(), hgt.toFloat(), bgPaint)
        val ornPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = gold; alpha = 70; strokeWidth = 3f
        }
        for (r in listOf(180f, 260f, 340f)) {
            canvas.drawCircle(w.toFloat(), 0f, r, ornPaint)
            canvas.drawCircle(0f, hgt.toFloat(), r, ornPaint)
        }
        val frame = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = gold; alpha = 160; strokeWidth = 4f
        }
        canvas.drawRect(48f, 48f, w - 48f, hgt - 48f, frame)
        // Konten diratakan tengah vertikal di ruang yang tersedia.
        val ruang = hgt - atas - bawahBrand
        var y = atas + maxOf(0f, (ruang - sus.tinggiKonten) / 2f)
        fun gambar(layout: StaticLayout) {
            canvas.save(); canvas.translate(110f, y)
            layout.draw(canvas); canvas.restore()
            y += layout.height + sus.gap
        }
        gambar(sus.eyebrow)
        sus.arab?.let { gambar(it) }
        gambar(sus.orn)
        gambar(sus.quote)
        canvas.save(); canvas.translate(110f, y)
        sus.sumber.draw(canvas); canvas.restore()
        canvas.save()
        canvas.translate(110f, hgt - 150f); sus.brand.draw(canvas)
        canvas.restore()
        val dir = File(ctx.cacheDir, "share").apply { mkdirs() }
        val file = File(dir, "hadits-${h.kitab}-${h.nomor}.png")
        FileOutputStream(file).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        bmp.recycle()
        return file
    }

}

/** Detail hadits pilihan: halaman baru, shared element dari kartu hero. */
class HaditsDetailFragment : Fragment() {
    companion object {
        fun newInstance(h: Repository.HadithItem) = HaditsDetailFragment().apply {
            arguments = Bundle().apply {
                putString("kitab", h.kitab); putInt("nomor", h.nomor)
                putString("arab", h.arab); putString("arti", h.arti)
            }
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View {
        val binding = HaditsDetailBinding.inflate(inflater, container, false)
        val ctx = requireContext()
        val kitab = arguments?.getString("kitab") ?: ""
        val nomor = arguments?.getInt("nomor") ?: 0
        val arab = arguments?.getString("arab") ?: ""
        val arti = arguments?.getString("arti") ?: ""
        bindHaditsBackBar(binding.backBar, "KEMBALI") {
            ReadingSettings.showSheet(ctx, "hadits", arab, "", arti) {
                (activity as? MainActivity)?.refreshFragment(
                    this@HaditsDetailFragment,
                    newInstance(Repository.HadithItem(kitab, nomor, arab, arti)))
            }
        }
        val hero = binding.heroCard
        binding.detailEyebrow.root.text = "HR. $kitab No. $nomor".uppercase()
        binding.detailEyebrow.root.gravity = Gravity.CENTER
        if (arab.isNotBlank()) {
            binding.detailArab.text = if (ReadingSettings.tajwid(ctx))
                ReadingSettings.tajwidColorize(ctx, arab) else arab
            binding.detailArab.textSize = ReadingSettings.scaledArab(ctx, 26f)
            binding.detailArab.typeface = ReadingSettings.typeface(ctx)
            binding.detailArab.setLineSpacing(0f, ReadingSettings.lineHeight(ctx))
        } else binding.detailArab.visibility = View.GONE
        if (ReadingSettings.showArti(ctx)) {
            binding.detailArti.text = "“$arti”"
            binding.detailArti.textSize = ReadingSettings.scaledArti(ctx, 18f)
            binding.detailArti.setLineSpacing(0f, ReadingSettings.lineHeight(ctx))
        } else binding.detailArti.visibility = View.GONE
        binding.detailSumber.text = "— HR. $kitab No. $nomor"
        // Dibuka dari sitasi/card AI: hero ter-highlight dengan pulse
        hero.scaleX = 0.985f; hero.scaleY = 0.985f; hero.alpha = 0.6f
        hero.animate().scaleX(1f).scaleY(1f).alpha(1f).setDuration(500)
            .setInterpolator(OvershootInterpolator(1.6f))
            .start()
        val teks = "“$arti”\n\n— HR. $kitab No. $nomor\n\nNurQalam"
        bindHaditsButton(binding.btnBagikan.button, "Bagikan") {
            startActivity(Intent.createChooser(
                Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"; putExtra(Intent.EXTRA_TEXT, teks)
                }, "Bagikan hadits"))
        }
        bindHaditsButton(binding.btnSalin.button, "Salin Teks") {
            val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE)
                as ClipboardManager
            cm.setPrimaryClip(ClipData.newPlainText("hadits", teks))
            binding.root.snack("Hadits disalin")
        }
        return binding.root
    }
}
