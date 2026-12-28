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
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import my.id.nurqalam.app.R
import my.id.nurqalam.app.data.Repository
import my.id.nurqalam.app.presentation.components.NoorChip
import my.id.nurqalam.app.presentation.components.NoorProgress
import my.id.nurqalam.app.presentation.components.NoorSearchField
import java.io.File
import java.io.FileOutputStream

/**
 * Halaman Hadits lengkap: data diunduh sekali (seperti konten Qur'an)
 * lalu 100% offline. Kategori per kitab & tema, cari, acak, favorit,
 * bagikan sebagai gambar quote bagus untuk WA/sosmed.
 */
class HaditsFragment : Fragment() {
    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View {
        val view = inflater.inflate(R.layout.fragment_more, container, false)
        val scroll = view as ScrollView
        val root = view.findViewById<LinearLayout>(R.id.root)
        val ctx = requireContext()
        val act = requireActivity() as MainActivity
        val repo = Repository(ctx)
        root.addView(ctx.backBar("KEMBALI") { parentFragmentManager.popBackStack() })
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
            card.addView(ctx.sub(
                "Sekali unduh (±beberapa MB) dari server hadits, sesudah itu " +
                    "tersimpan di HP dan 100% offline seperti konten Qur'an."))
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
                        label.text = "Gagal: ${e.message}. Ketuk unduh lagi."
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
                contentBox.addView(ctx.sub("Gagal memuat hadits: ${e.message}"))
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
        var tampil = 30

        // Hadits acak hari ini
        val hero = ctx.heroCard()
        val heroArab = TextView(ctx).apply {
            textSize = 22f; gravity = Gravity.CENTER
            setLineSpacing(0f, 1.7f)
            setTextColor(ctx.color(R.color.text))
            maxLines = 4
            ellipsize = android.text.TextUtils.TruncateAt.END
        }
        val heroArti = TextView(ctx).apply {
            textSize = 16f; gravity = Gravity.CENTER
            setLineSpacing(0f, 1.55f)
            typeface = Typeface.create("serif", Typeface.ITALIC)
            setTextColor(0xFFE8F2EC.toInt())
            maxLines = 5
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
            heroArab.text = h.arab
            heroArti.text = "“${h.arti}”"
            heroSumber.text = "HR. ${h.kitab} No. ${h.nomor}"
            if (animate) {
                listOf(heroArab, heroArti, heroSumber).forEachIndexed { i, v ->
                    v.alpha = 0f; v.translationY = ctx.dp(14).toFloat()
                    v.animate().alpha(1f).translationY(0f)
                        .setDuration(380).setStartDelay(70L * i).start()
                }
            }
        }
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
        contentBox.addView(listBox)

        fun filtered(): List<Repository.HadithItem> {
            var list = when {
                kategori == "Semua" -> all
                kategori == "Favorit" -> all.filter {
                    repo.trackerGet("hadits_fav_${it.kitab}_${it.nomor}")
                }
                tema.containsKey(kategori) -> all.filter { h ->
                    tema[kategori]!!.any { h.arti.contains(it, true) }
                }
                else -> all.filter { it.kitab == kategori }
            }
            if (query.isNotBlank()) list = list.filter {
                it.arti.contains(query, true) || it.kitab.contains(query, true) ||
                    it.nomor.toString() == query.trim()
            }
            return list
        }

        fun renderList() {
            listBox.clear()
            val list = filtered()
            if (list.isEmpty()) {
                listBox.addView(ctx.sub(
                    if (kategori == "Favorit")
                        "Belum ada favorit. Ketuk bookmark pada hadits."
                    else "Tidak ada hadits cocok."))
                return
            }
            list.take(tampil).forEach { h -> listBox.addView(hadithCard(h)) }
            if (list.size > tampil) {
                listBox.addView(ctx.tonalButton(
                    "Tampilkan Lagi (${list.size - tampil} tersisa)"
                ) { tampil += 30; renderList() })
            }
        }

        kategoriList.forEach { kat ->
            chipRow.addView(NoorChip(ctx, kat) {
                kategori = kat; tampil = 30; renderList()
                scroll.smoothScrollTo(0, chipScroll.top)
            })
        }
        search.onTextChanged = { query = it; tampil = 30; renderList() }
        renderList()
    }

    private fun hadithCard(h: Repository.HadithItem): View {
        val ctx = requireContext()
        val repo = Repository(ctx)
        val card = ctx.card()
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
                text = h.arab; textSize = 21f
                setLineSpacing(0f, 1.75f)
                setTextColor(ctx.color(R.color.text))
                layoutParams = LinearLayout.LayoutParams(-1, -2)
                    .apply { topMargin = ctx.dp(12) }
            })
            card.addView(ctx.ornament())
        }
        card.addView(TextView(ctx).apply {
            text = h.arti; textSize = 15.5f
            setLineSpacing(0f, 1.6f)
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
                snack("Gagal membuat gambar: ${e.message}")
            }
        }
    }

    private fun buatGambarQuote(h: Repository.HadithItem): File {
        val ctx = requireContext()
        val w = 1080; val hgt = 1350
        val bmp = Bitmap.createBitmap(w, hgt, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        // Latar emerald gradien
        val bgPaint = Paint().apply {
            shader = LinearGradient(
                0f, 0f, 0f, hgt.toFloat(),
                0xFF11402F.toInt(), 0xFF081F17.toInt(), Shader.TileMode.CLAMP)
        }
        canvas.drawRect(0f, 0f, w.toFloat(), hgt.toFloat(), bgPaint)
        // Ornamen: lingkaran emas tipis bertumpuk di sudut
        val orn = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = 0xFFD6B25E.toInt(); alpha = 70; strokeWidth = 3f
        }
        for (r in listOf(180f, 260f, 340f)) {
            canvas.drawCircle(w.toFloat(), 0f, r, orn)
            canvas.drawCircle(0f, hgt.toFloat(), r, orn)
        }
        // Bingkai emas
        val frame = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = 0xFFD6B25E.toInt(); alpha = 160; strokeWidth = 4f
        }
        canvas.drawRect(48f, 48f, w - 48f, hgt - 48f, frame)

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
        var y = 150f
        // Eyebrow
        val eyebrow = textLayout(
            "H A D I T S", 34f, 0xFFD6B25E.toInt(),
            Typeface.create("sans-serif-medium", Typeface.NORMAL))
        canvas.save(); canvas.translate(110f, y); eyebrow.draw(canvas); canvas.restore()
        y += eyebrow.height + 50f
        // Arab (dibatasi)
        if (h.arab.isNotBlank()) {
            val arab = textLayout(
                h.arab.take(420), 52f, 0xFFF7F3EA.toInt(),
                Typeface.create("serif", Typeface.NORMAL), 1.7f)
            canvas.save(); canvas.translate(110f, y); arab.draw(canvas); canvas.restore()
            y += arab.height + 46f
        }
        // Garis ornamen ۞
        val ornText = textLayout(
            "۞", 44f, 0xFFD6B25E.toInt(),
            Typeface.create("serif", Typeface.NORMAL))
        canvas.save(); canvas.translate(110f, y); ornText.draw(canvas); canvas.restore()
        y += ornText.height + 40f
        // Terjemahan quote, ukuran menyesuaikan panjang
        val arti = h.arti.take(520)
        val size = when {
            arti.length < 140 -> 54f
            arti.length < 280 -> 46f
            else -> 40f
        }
        val quote = textLayout(
            "“$arti”", size, 0xFFF7F3EA.toInt(),
            Typeface.create("serif", Typeface.ITALIC), 1.5f)
        canvas.save(); canvas.translate(110f, y); quote.draw(canvas); canvas.restore()
        y += quote.height + 54f
        // Sumber
        val sumber = textLayout(
            "— HR. ${h.kitab} No. ${h.nomor}", 38f, 0xFFD6B25E.toInt(),
            Typeface.create("sans-serif-medium", Typeface.NORMAL))
        canvas.save(); canvas.translate(110f, y); sumber.draw(canvas); canvas.restore()
        // Brand bawah
        val brand = textLayout(
            "NurQalam", 40f, 0xFFBFE3D2.toInt(),
            Typeface.create("sans-serif-medium", Typeface.NORMAL))
        canvas.save()
        canvas.translate(110f, hgt - 150f); brand.draw(canvas); canvas.restore()

        val dir = File(ctx.cacheDir, "share").apply { mkdirs() }
        val file = File(dir, "hadits-${h.kitab}-${h.nomor}.png")
        FileOutputStream(file).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        return file
    }
}
