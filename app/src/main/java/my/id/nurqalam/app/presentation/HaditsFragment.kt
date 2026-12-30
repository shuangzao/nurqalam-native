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
import android.os.Bundle
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.core.content.FileProvider
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import my.id.nurqalam.app.R
import my.id.nurqalam.app.data.Repository
import my.id.nurqalam.app.presentation.components.NoorChip
import my.id.nurqalam.app.presentation.components.NoorProgress
import my.id.nurqalam.app.presentation.components.NoorSearchField
import my.id.nurqalam.app.presentation.components.NoorViewModeToggle
import my.id.nurqalam.app.presentation.components.addGridRows
import my.id.nurqalam.app.presentation.components.animateLayoutSwap
import my.id.nurqalam.app.presentation.components.viewModeGrid
import java.io.File
import java.io.FileOutputStream

/**
 * Halaman Hadits lengkap: data diunduh sekali (seperti konten Qur'an)
 * lalu 100% offline. Kategori per kitab & tema, cari, acak, favorit,
 * bagikan sebagai gambar quote bagus untuk WA/sosmed.
 */
class HaditsFragment : Fragment() {
    private var rerenderVisual: () -> Unit = {}
    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View {
        val view = inflater.inflate(R.layout.fragment_more, container, false)
        val scroll = view as ScrollView
        val root = view.findViewById<LinearLayout>(R.id.root)
        val ctx = requireContext()
        val act = requireActivity() as MainActivity
        val repo = Repository(ctx)
        root.addView(ctx.backBar("KEMBALI",
            { parentFragmentManager.popBackStack() }) {
            ReadingSettings.showSheet(ctx, "hadits") { rerenderVisual() }
        })
        root.addView(ctx.pageHeader(
            "Al-Qur'an & Hadits", "Hadits",
            "9 kitab • Arab & terjemahan • offline sesudah diunduh",
            R.drawable.ic3d3_hadits
        ))

        val statusBox = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
        root.addView(statusBox)
        val contentBox = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
        root.addView(contentBox)

        // Kartu unduh dengan progres jelas
        fun showDownload() {
            statusBox.clear()
            val card = ctx.card()
            card.addView(ctx.title("Unduh Data Hadits", 19f))
            card.addView(ctx.sub("9 kitab • ±2.700 hadits • offline"))
            val progress = NoorProgress(ctx, max = 100).apply {
                layoutParams = LinearLayout.LayoutParams(-1, ctx.dp(8))
                    .apply { topMargin = ctx.dp(12); bottomMargin = ctx.dp(8) }
            }
            val label = ctx.sub("Belum terunduh")
            card.addView(progress); card.addView(label)
            card.addView(ctx.primaryButton("Unduh Hadits Sekarang") {
                label.text = "Menghubungi server…"
                lifecycleScope.launch {
                    try {
                        withContext(Dispatchers.IO) {
                            repo.downloadHadith { pct, lbl ->
                                act.runOnUiThread {
                                    progress.progress = pct; label.text = lbl
                                }
                            }
                        }
                        statusBox.clear()
                        loadContent(contentBox, scroll)
                    } catch (e: Exception) {
                        label.text = "Unduhan gagal. Periksa koneksi, lalu ketuk unduh lagi."
                    }
                }
            })
            statusBox.addView(card)
        }

        if (repo.hasOfflineHadith()) loadContent(contentBox, scroll)
        else showDownload()
        return view
    }

    private fun loadContent(contentBox: LinearLayout, scroll: ScrollView) {
        val ctx = requireContext()
        val act = requireActivity() as MainActivity
        val repo = Repository(ctx)
        contentBox.clear()
        repeat(4) { contentBox.addView(ctx.skeleton(90)) }
        act.loading(true)
        lifecycleScope.launch {
            try {
                val all = withContext(Dispatchers.IO) { repo.hadithList() }
                contentBox.clear()
                renderContent(contentBox, scroll, all)
            } catch (e: Exception) {
                contentBox.clear()
                contentBox.addView(ctx.sub("Hadits belum bisa dimuat. Periksa koneksi, lalu coba lagi."))
            } finally { act.loading(false) }
        }
    }

    private fun renderContent(
        contentBox: LinearLayout, scroll: ScrollView,
        all: List<Repository.HadithItem>
    ) {
        val ctx = requireContext()
        val repo = Repository(ctx)
        var kategori = "Semua"
        var query = ""
        var tampil = 15

        // Hadits acak hari ini — tampilan buku lipatan Islami:
        // dua halaman + garis lipatan tengah + ornamen emas.
        val hero = ctx.heroCard()
        hero.addLayer(android.widget.FrameLayout(ctx).apply {
            // Halaman kiri & kanan beda terang tipis (efek lipatan)
            addView(LinearLayout(ctx).apply {
                orientation = LinearLayout.HORIZONTAL
                layoutParams = android.widget.FrameLayout.LayoutParams(-1, -1)
                addView(View(ctx).apply {
                    background = android.graphics.drawable.GradientDrawable(
                        android.graphics.drawable.GradientDrawable
                            .Orientation.LEFT_RIGHT,
                        intArrayOf(NoorTheme.current.surface, NoorTheme.current.surface2))
                    layoutParams = LinearLayout.LayoutParams(0, -1, 1f)
                })
                addView(View(ctx).apply {
                    background = android.graphics.drawable.GradientDrawable(
                        android.graphics.drawable.GradientDrawable
                            .Orientation.LEFT_RIGHT,
                        intArrayOf(NoorTheme.current.surface2, NoorTheme.current.surface))
                    layoutParams = LinearLayout.LayoutParams(0, -1, 1f)
                })
            })
            // Garis lipatan tengah: gelap di tengah, memudar ke samping
            addView(View(ctx).apply {
                background = android.graphics.drawable.GradientDrawable(
                    android.graphics.drawable.GradientDrawable
                        .Orientation.LEFT_RIGHT,
                    intArrayOf(0x00000000, 0x66000000, 0x00000000))
                layoutParams = android.widget.FrameLayout.LayoutParams(
                    ctx.dp(36), -1, Gravity.CENTER_HORIZONTAL)
            })
            // Kilau emas tipis di lipatan
            addView(View(ctx).apply {
                setBackgroundColor(NoorTheme.withAlpha(NoorTheme.current.accentDark, 0x33))
                layoutParams = android.widget.FrameLayout.LayoutParams(
                    ctx.dp(1), -1, Gravity.CENTER_HORIZONTAL)
            })
        }, 0)
        val heroArab = TextView(ctx).apply {
            textSize = ReadingSettings.scaledArab(ctx, 20f)
            gravity = Gravity.CENTER
            typeface = ReadingSettings.typeface(ctx)
            setLineSpacing(0f, ReadingSettings.lineHeight(ctx))
            setTextColor(ctx.color(R.color.text))
            maxLines = 2
            ellipsize = android.text.TextUtils.TruncateAt.END
        }
        val heroArti = TextView(ctx).apply {
            textSize = ReadingSettings.scaledArti(ctx, 15f)
            gravity = Gravity.CENTER
            visibility = if (ReadingSettings.showArti(ctx))
                View.VISIBLE else View.GONE
            setLineSpacing(0f, ReadingSettings.lineHeight(ctx))
            typeface = Typeface.create("sans-serif", Typeface.ITALIC)
            setTextColor(NoorTheme.current.text)
            maxLines = 3
            ellipsize = android.text.TextUtils.TruncateAt.END
            layoutParams = LinearLayout.LayoutParams(-1, -2)
                .apply { topMargin = ctx.dp(10) }
        }
        val heroSumber = TextView(ctx).apply {
            textSize = 13f; gravity = Gravity.CENTER
            setTextColor(ctx.color(R.color.accent))
            layoutParams = LinearLayout.LayoutParams(-1, -2)
                .apply { topMargin = ctx.dp(10) }
        }
        var acak = all.random()
        fun setAcak(h: Repository.HadithItem, animate: Boolean) {
            acak = h
            heroArab.text = if (ReadingSettings.tajwid(ctx))
                ReadingSettings.tajwidColorize(ctx, h.arab) else h.arab
            heroArab.textSize = ReadingSettings.scaledArab(ctx, 20f)
            heroArab.typeface = ReadingSettings.typeface(ctx)
            heroArab.setLineSpacing(0f, ReadingSettings.lineHeight(ctx))
            heroArti.text = "“${h.arti}”"
            heroArti.textSize = ReadingSettings.scaledArti(ctx, 15f)
            heroArti.setLineSpacing(0f, ReadingSettings.lineHeight(ctx))
            heroArti.visibility = if (ReadingSettings.showArti(ctx))
                View.VISIBLE else View.GONE
            heroSumber.text = "HR. ${h.kitab} No. ${h.nomor}"
            if (animate) {
                listOf(heroArab, heroArti, heroSumber).forEachIndexed { i, v ->
                    v.alpha = 0f; v.translationY = ctx.dp(14).toFloat()
                    v.animate().alpha(1f).translationY(0f)
                        .setDuration(380).setStartDelay(70L * i).start()
                }
            }
        }
        hero.addView(ctx.ornament())
        hero.addView(ctx.eyebrow("Hadits Pilihan").apply { gravity = Gravity.CENTER })
        hero.addView(heroArab); hero.addView(heroArti); hero.addView(heroSumber)
        hero.addView(LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(-1, -2)
                .apply { topMargin = ctx.dp(14) }
            addView(ctx.tonalButton("Acak Lagi") { setAcak(all.random(), true) }
                .apply {
                    layoutParams = LinearLayout.LayoutParams(0, ctx.dp(50), 1f)
                        .apply { rightMargin = ctx.dp(6); bottomMargin = 0 }
                })
            addView(ctx.tonalButton("Bagikan Gambar") { shareImage(acak) }
                .apply {
                    layoutParams = LinearLayout.LayoutParams(0, ctx.dp(50), 1f)
                        .apply { bottomMargin = 0 }
                })
        })
        hero.addView(TextView(ctx).apply {
            text = "Ketuk untuk baca lengkap"; textSize = 12.5f
            setCompoundDrawablesWithIntrinsicBounds(0, 0, R.drawable.ic_lucide_chevron_right, 0)
            compoundDrawablePadding = ctx.dp(4)
            compoundDrawableTintList = android.content.res.ColorStateList.valueOf(ctx.color(R.color.muted))
            gravity = Gravity.CENTER
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            setTextColor(ctx.color(R.color.muted))
            layoutParams = LinearLayout.LayoutParams(-1, -2)
                .apply { topMargin = ctx.dp(10) }
        })
        hero.isClickable = true; hero.pressScale()
        hero.setOnClickListener {
            (requireActivity() as MainActivity).pushShared(
                HaditsDetailFragment.newInstance(acak), hero, "hadits_pilihan")
        }
        setAcak(acak, false)
        contentBox.addView(hero)

        val search = NoorSearchField(ctx, "Cari hadits, mis. sabar…")
        contentBox.addView(search)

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
        val chipScroll = HorizontalScrollView(ctx).apply {
            isHorizontalScrollBarEnabled = false
            layoutParams = LinearLayout.LayoutParams(-1, -2)
                .apply { bottomMargin = ctx.dp(6) }
        }
        val chipRow = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL }
        chipScroll.addView(chipRow)
        contentBox.addView(ctx.sectionHeader(
            "Kategori", "${all.size} hadits tersimpan offline"))
        contentBox.addView(chipScroll)

        val listBox = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
        var gridMode = ctx.viewModeGrid("hadits")
        contentBox.addView(NoorViewModeToggle(ctx, "hadits") { g ->
            gridMode = g; rerenderVisual(); listBox.animateLayoutSwap()
        })
        contentBox.addView(listBox)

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
                    listBox.addView(ctx.sub(
                        if (kategori == "Favorit")
                            "Belum ada favorit. Ketuk bookmark pada hadits."
                        else "Tidak ada hadits cocok."))
                    return@launch
                }
                // Render bertahap per frame supaya scroll/ketik tetap mulus.
                val slice = list.subList(renderedCount, minOf(tampil, list.size))
                if (gridMode) {
                    // Satu masonry utuh: distribusi kolom terpendek global,
                    // tidak ada ruang kosong di akhir blok-blok kecil.
                    if (gen != generasi) return@launch
                    listBox.addGridRows(slice.map { hadithCard(it) }, 2)
                } else for ((idx, h) in slice.withIndex()) {
                    if (gen != generasi) return@launch
                    val card = hadithCard(h); listBox.addView(card)
                    if (appendOnly) { card.alpha = 0f; card.translationY = ctx.dp(12).toFloat()
                        card.animate().alpha(1f).translationY(0f).setDuration(280).start() }
                    if (idx % 5 == 4) delay(16)
                }
                renderedKey = rKey; renderedCount = minOf(tampil, list.size)
                if (list.size > tampil) {
                    moreBtn = ctx.tonalButton(
                        "Tampilkan Lagi (${list.size - tampil} tersisa)"
                    ) { tampil += 15; renderList() }
                    listBox.addView(moreBtn)
                } else moreBtn = null
            }
        }

        kategoriList.forEach { kat ->
            chipRow.addView(NoorChip(ctx, kat) {
                kategori = kat; tampil = 15; renderList()
                scroll.smoothScrollTo(0, chipScroll.top)
            })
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

    private fun hadithCard(h: Repository.HadithItem): View {
        val ctx = requireContext()
        val repo = Repository(ctx)
        val card = ctx.card().apply {
            isClickable = true; pressScale()
            setOnClickListener {
                (requireActivity() as MainActivity).pushShared(
                    ContentDetailFragment.newInstance(
                        "HR. ${h.kitab} No. ${h.nomor}", h.arab, h.arti,
                        "Hadits Pilihan"),
                    this, "content_detail")
            }
        }
        val favKey = "hadits_fav_${h.kitab}_${h.nomor}"
        card.addView(LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            addView(TextView(ctx).apply {
                text = "HR. ${h.kitab} • No. ${h.nomor}"
                textSize = 12f; letterSpacing = 0.06f
                fontFeatureSettings = "tnum"
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                setTextColor(ctx.color(R.color.accent))
                setBackgroundResource(R.drawable.bg_chip_pill)
                setPadding(ctx.dp(12), ctx.dp(5), ctx.dp(12), ctx.dp(5))
                layoutParams = LinearLayout.LayoutParams(-2, -2)
            })
            addView(View(ctx).apply {
                layoutParams = LinearLayout.LayoutParams(0, 1, 1f)
            })
            addView(iconBtn(R.drawable.ic_lucide_bookmark,
                repo.trackerGet(favKey), "Favorit") { icon ->
                val now = !repo.trackerGet(favKey)
                repo.trackerSet(favKey, now)
                icon.setColorFilter(ctx.color(
                    if (now) R.color.accent else R.color.muted))
                icon.scaleX = 0.6f; icon.scaleY = 0.6f
                icon.animate().scaleX(1f).scaleY(1f).setDuration(260)
                    .setInterpolator(
                        android.view.animation.OvershootInterpolator(2.4f))
                    .start()
                snack(if (now) "Ditambah ke favorit" else "Dihapus dari favorit")
            })
        })
        if (h.arab.isNotBlank()) {
            card.addView(TextView(ctx).apply {
                text = if (ReadingSettings.tajwid(ctx))
                    ReadingSettings.tajwidColorize(ctx, h.arab) else h.arab
                textSize = ReadingSettings.scaledArab(ctx, 21f)
                typeface = ReadingSettings.typeface(ctx)
                setLineSpacing(0f, ReadingSettings.lineHeight(ctx))
                setTextColor(ctx.color(R.color.text))
                layoutParams = LinearLayout.LayoutParams(-1, -2)
                    .apply { topMargin = ctx.dp(12) }
            })
            card.addView(ctx.ornament())
        }
        if (ReadingSettings.showArti(ctx)) card.addView(TextView(ctx).apply {
            text = h.arti; textSize = ReadingSettings.scaledArti(ctx, 15.5f)
            setLineSpacing(0f, ReadingSettings.lineHeight(ctx))
            setTextColor(ctx.color(R.color.muted))
        })
        card.addView(LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(-1, -2)
                .apply { topMargin = ctx.dp(14) }
            addView(ctx.tonalButton("Gambar") { shareImage(h) }.apply {
                layoutParams = LinearLayout.LayoutParams(0, ctx.dp(46), 1f)
                    .apply { rightMargin = ctx.dp(6); bottomMargin = 0 }
            })
            addView(ctx.tonalButton("Teks") { shareText(h) }.apply {
                layoutParams = LinearLayout.LayoutParams(0, ctx.dp(46), 1f)
                    .apply { rightMargin = ctx.dp(6); bottomMargin = 0 }
            })
            addView(ctx.tonalButton("Salin") {
                val cm = ctx.getSystemService(ClipboardManager::class.java)
                cm.setPrimaryClip(ClipData.newPlainText(
                    "hadits", "${h.arti}\n— HR. ${h.kitab} No. ${h.nomor}"))
                snack("Hadits tersalin")
            }.apply {
                layoutParams = LinearLayout.LayoutParams(0, ctx.dp(46), 1f)
                    .apply { bottomMargin = 0 }
            })
        })
        card.riseIn()
        return card
    }

    private fun iconBtn(
        res: Int, active: Boolean, desc: String, onTap: (ImageView) -> Unit
    ): View {
        val ctx = requireContext()
        return FrameLayout(ctx).apply {
            setBackgroundResource(R.drawable.bg_circle)
            isClickable = true; pressScale(); contentDescription = desc
            layoutParams = LinearLayout.LayoutParams(ctx.dp(40), ctx.dp(40))
            val icon = ImageView(ctx).apply {
                setImageResource(res)
                setColorFilter(ctx.color(if (active) R.color.accent else R.color.muted))
                layoutParams = FrameLayout.LayoutParams(
                    ctx.dp(19), ctx.dp(19), Gravity.CENTER)
            }
            addView(icon)
            setOnClickListener { onTap(icon) }
        }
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
        val serif = Typeface.create("sans-serif", Typeface.NORMAL)
        val serifItalic = Typeface.create("sans-serif", Typeface.ITALIC)
        val medium = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        val gold = NoorTheme.current.accentDark; val cream = NoorTheme.current.text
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
            val brand = textLayout("NurQalam", 40f, NoorTheme.current.text, medium)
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
                NoorTheme.current.surface2, 0xFF081F17.toInt(), Shader.TileMode.CLAMP)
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
        val view = inflater.inflate(R.layout.fragment_more, container, false)
        val root = view.findViewById<LinearLayout>(R.id.root)
        val ctx = requireContext()
        val kitab = arguments?.getString("kitab") ?: ""
        val nomor = arguments?.getInt("nomor") ?: 0
        val arab = arguments?.getString("arab") ?: ""
        val arti = arguments?.getString("arti") ?: ""
        root.addView(ctx.backBar("KEMBALI",
            { parentFragmentManager.popBackStack() }) {
            ReadingSettings.showSheet(ctx, "hadits", arab, "", arti) {
                (activity as? MainActivity)?.refreshFragment(
                    this@HaditsDetailFragment, newInstance(
                        Repository.HadithItem(kitab, nomor, arab, arti)))
            }
        })
        val hero = ctx.heroCard()
        hero.transitionName = "hadits_pilihan"
        hero.addView(ctx.eyebrow("HR. $kitab No. $nomor").apply { gravity = Gravity.CENTER })
        if (arab.isNotBlank()) hero.addView(TextView(ctx).apply {
            text = if (ReadingSettings.tajwid(ctx))
                ReadingSettings.tajwidColorize(ctx, arab) else arab
            textSize = ReadingSettings.scaledArab(ctx, 26f)
            gravity = Gravity.CENTER
            typeface = ReadingSettings.typeface(ctx)
            setLineSpacing(0f, ReadingSettings.lineHeight(ctx))
            setTextColor(ctx.color(R.color.text))
            layoutParams = LinearLayout.LayoutParams(-1, -2)
                .apply { topMargin = ctx.dp(10) }
        })
        hero.addView(ctx.ornament())
        if (ReadingSettings.showArti(ctx)) hero.addView(TextView(ctx).apply {
            text = "“$arti”"
            textSize = ReadingSettings.scaledArti(ctx, 18f)
            gravity = Gravity.CENTER
            setLineSpacing(0f, ReadingSettings.lineHeight(ctx))
            typeface = Typeface.create("sans-serif", Typeface.ITALIC)
            setTextColor(NoorTheme.current.text)
        })
        hero.addView(TextView(ctx).apply {
            text = "— HR. $kitab No. $nomor"; textSize = 14f
            gravity = Gravity.CENTER
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            setTextColor(ctx.color(R.color.accent))
            layoutParams = LinearLayout.LayoutParams(-1, -2)
                .apply { topMargin = ctx.dp(14) }
        })
        root.addView(hero)
        // Dibuka dari sitasi/card AI: hero ter-highlight dengan pulse
        hero.scaleX = 0.985f; hero.scaleY = 0.985f; hero.alpha = 0.6f
        hero.animate().scaleX(1f).scaleY(1f).alpha(1f).setDuration(500)
            .setInterpolator(android.view.animation.OvershootInterpolator(1.6f))
            .start()
        val teks = "“$arti”\n\n— HR. $kitab No. $nomor\n\nNurQalam"
        root.addView(ctx.primaryButton("Bagikan") {
            startActivity(Intent.createChooser(
                Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"; putExtra(Intent.EXTRA_TEXT, teks)
                }, "Bagikan hadits"))
        })
        root.addView(ctx.tonalButton("Salin Teks") {
            val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE)
                as ClipboardManager
            cm.setPrimaryClip(ClipData.newPlainText("hadits", teks))
            root.snack("Hadits disalin")
        })
        root.addView(View(ctx).apply {
            layoutParams = LinearLayout.LayoutParams(-1, ctx.dp(110))
        })
        return view
    }
}
