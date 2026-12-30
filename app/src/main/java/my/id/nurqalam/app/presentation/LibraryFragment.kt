package my.id.nurqalam.app.presentation

import android.content.Intent
import android.graphics.Typeface
import android.media.MediaPlayer
import android.net.Uri
import android.os.Bundle
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import my.id.nurqalam.app.R
import my.id.nurqalam.app.data.Repository
import my.id.nurqalam.app.domain.Content
import my.id.nurqalam.app.domain.Guide
import my.id.nurqalam.app.presentation.components.NoorButton
import my.id.nurqalam.app.presentation.components.noorBg
import my.id.nurqalam.app.presentation.components.NoorButtonStyle
import my.id.nurqalam.app.presentation.components.NoorCheckRow
import my.id.nurqalam.app.presentation.components.NoorSearchField
import my.id.nurqalam.app.presentation.components.NoorViewModeToggle
import my.id.nurqalam.app.presentation.components.addGridRows
import my.id.nurqalam.app.presentation.components.animateLayoutSwap
import my.id.nurqalam.app.presentation.components.viewModeGrid
import my.id.nurqalam.app.presentation.components.NoorTextField
import my.id.nurqalam.app.presentation.components.NoorProgress
import my.id.nurqalam.app.presentation.components.calcResultBox
import my.id.nurqalam.app.presentation.components.showCalcResult
import my.id.nurqalam.app.presentation.components.statRow
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

fun Fragment.scrollRoot(inflater: LayoutInflater, container: ViewGroup?): Pair<View, LinearLayout> {
    val view = inflater.inflate(R.layout.fragment_more, container, false)
    return view to view.findViewById(R.id.root)
}

private fun LinearLayout.menuRow(icon: Int, judul: String, desc: String, onClick: () -> Unit) {
    val ctx = context
    val card = ctx.card().apply {
        orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
        isClickable = true; isFocusable = true; setOnClickListener { onClick() }
    }
    card.addView(ImageView(ctx).apply {
        setImageResource(icon); scaleType = ImageView.ScaleType.FIT_CENTER
        layoutParams = LinearLayout.LayoutParams(ctx.dp(52), ctx.dp(52)).apply { rightMargin = ctx.dp(14) }
    })
    card.addView(LinearLayout(ctx).apply {
        orientation = LinearLayout.VERTICAL
        layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
        addView(TextView(ctx).apply { text = judul; textSize = 17f; setTextColor(ContextCompat.getColor(ctx, R.color.text)) })
        addView(TextView(ctx).apply { text = desc; textSize = 13f; setTextColor(ContextCompat.getColor(ctx, R.color.muted)) })
    })
    card.addView(ImageView(ctx).apply { setImageResource(R.drawable.ic_lucide_chevron_right); setColorFilter(ContextCompat.getColor(ctx, R.color.muted)); layoutParams = LinearLayout.LayoutParams(ctx.dp(20), ctx.dp(20)) })
    addView(card)
}

/** Satu panduan = satu ikon unik, tidak ada yang sama. */
fun guideIcon(g: Guide): Int = when (g.id) {
    "hadits" -> R.drawable.ic3d3_hadits
    "tajwid" -> R.drawable.ic3d3_tajwid
    "tematik" -> R.drawable.ic3d3_tematik
    "hafalan" -> R.drawable.ic3d3_hafalan
    "sholawat" -> R.drawable.ic3d3_sholawat
    "pagi-petang" -> R.drawable.ic3d3_pagi_petang
    "wudhu" -> R.drawable.ic3d3_wudhu
    "panduan-sholat" -> R.drawable.ic3d3_panduan_sholat
    "sunnah" -> R.drawable.ic3d3_sunnah
    "bada" -> R.drawable.ic3d3_bada
    "jenazah-sholat" -> R.drawable.ic3d3_jenazah_sholat
    "tahlil" -> R.drawable.ic3d3_tahlil
    "id" -> R.drawable.ic3d3_id
    "musafir" -> R.drawable.ic3d3_musafir
    "sakit" -> R.drawable.ic3d3_sakit
    "qunut" -> R.drawable.ic3d3_qunut
    "imam" -> R.drawable.ic3d3_imam
    "sujud" -> R.drawable.ic3d3_sujud
    "puasa" -> R.drawable.ic3d3_panduan_puasa
    "itikaf" -> R.drawable.ic3d3_itikaf
    "ruqyah" -> R.drawable.ic3d3_ruqyah
    "hisnul" -> R.drawable.ic3d3_hisnul
    "waris" -> R.drawable.ic3d3_waris
    "fidyah" -> R.drawable.ic3d3_fidyah
    "kafarat" -> R.drawable.ic3d3_kafarat
    "haji" -> R.drawable.ic3d3_haji
    "jenazah" -> R.drawable.ic3d3_jenazah
    "ziarah" -> R.drawable.ic3d3_ziarah
    "aqiqah" -> R.drawable.ic3d3_aqiqah
    "nikah" -> R.drawable.ic3d3_nikah
    "keluarga" -> R.drawable.ic3d3_keluarga
    "muamalah" -> R.drawable.ic3d3_muamalah
    "wakaf" -> R.drawable.ic3d3_wakaf
    "halal" -> R.drawable.ic3d3_halal
    "khutbah" -> R.drawable.ic3d3_khutbah
    else -> R.drawable.ic3d2_buku
}

class LibraryFragment : Fragment() {
    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        val (view, root) = scrollRoot(inflater, container)
        val ctx = requireContext(); val act = requireActivity() as MainActivity
        root.addView(ctx.pageHeader("Semua Fitur", "Fitur NurQalam",
            "Dikelompokkan rapi per kategori", R.drawable.ic3d2_buku))
        val search = ctx.searchBar("Cari fitur / panduan…")
        root.addView(search)
        var gridMode = ctx.viewModeGrid("panduan", defaultGrid = true)
        var currentFilter = ""
        lateinit var renderRef: (String) -> Unit
        val box = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
        root.addView(NoorViewModeToggle(ctx, "panduan", defaultGrid = true) { g ->
            gridMode = g; renderRef(currentFilter); box.animateLayoutSwap()
        })
        root.addView(box)

        var guidesCache: List<Guide>? = null
        var renderJob: Job? = null
        fun render(filter: String) {
            currentFilter = filter
            val guides = guidesCache ?: run {
                box.clear(); repeat(4) { box.addView(ctx.skeleton(90)) }
                act.loading(true)
                lifecycleScope.launch {
                    guidesCache = withContext(Dispatchers.IO) { Content.guides(ctx) }
                    act.loading(false)
                    if (isAdded) render(filter)
                }
                return
            }
            box.clear()
            fun match(s: String) = filter.isBlank() || s.contains(filter, true)
            data class Item(val icon: Int, val label: String, val keys: String, val open: () -> Unit)
            val groups: List<Pair<String, List<Item>>> = listOf(
                "Ibadah Harian" to listOf(
                    Item(R.drawable.ic3d2_kiblat, "Kiblat", "kiblat kompas") { act.push(QiblaFragment()) },
                    Item(R.drawable.ic3d2_sholat, "Tracker Sholat", "tracker sholat checklist") { act.push(TrackerFragment.newInstance("sholat")) },
                    Item(R.drawable.ic3d2_dzikir, "Dzikir", "dzikir tasbih counter") { act.push(DzikirFragment()) },
                    Item(R.drawable.ic3d3_asma, "Asmaul Husna", "asmaul husna 99 nama allah") { act.push(AsmaFragment()) },
                    Item(R.drawable.ic3d2_kalender, "Kalender Hijriah", "kalender hijriah tanggal") { act.push(KalenderFragment()) },
                    Item(R.drawable.ic3d2_masjid, "Masjid Terdekat", "masjid terdekat rute") {
                        startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q=masjid+terdekat")))
                    }
                ),
                "Al-Qur'an & Belajar" to listOf(
                    Item(R.drawable.ic3d2_quran, "Al-Qur'an", "quran surah juz") { act.push(QuranFragment()) },
                    Item(R.drawable.ic3d3_cari_ayat, "Cari Ayat", "cari ayat kata kunci") { act.push(CariAyatFragment()) },
                    Item(R.drawable.ic3d3_bookmark, "Bookmark Ayat", "bookmark ayat tersimpan") { act.push(BookmarkFragment()) },
                    Item(R.drawable.ic3d2_kuis, "Kuis Islami", "kuis islami sambung ayat") { if (Repository(ctx).ramadhanLockActive()) root.snack("Terkunci selama Lock Ramadhan, fokus ibadah dulu") else act.push(KuisFragment()) },
                    Item(R.drawable.ic3d2_radio, "Radio Murottal", "radio murottal audio") { act.push(RadioFragment()) }
                ),
                "Tracker & Jurnal" to buildList {
                    add(Item(R.drawable.ic3d3_qadha, "Qadha Puasa", "qadha utang puasa") { act.push(TrackerFragment.newInstance("qadha")) })
                    add(Item(R.drawable.ic3d3_mutabaah, "Mutaba'ah", "mutabaah amal checklist") { act.push(TrackerFragment.newInstance("mutabaah")) })
                    add(Item(R.drawable.ic3d3_jurnal, "Jurnal Syukur", "jurnal syukur refleksi") { act.push(TrackerFragment.newInstance("jurnal")) })
                    add(Item(R.drawable.ic3d3_haji, "Checklist Haji/Umrah", "haji umrah manasik checklist") { act.push(HajiChecklistFragment()) })
                    if (Repository(ctx).ramadhanVisible())
                        add(Item(R.drawable.ic3d2_puasa, "Ramadhan", "ramadhan puasa tarawih khatam") { act.push(RamadhanFragment()) })
                },
                "Keluarga & Anak" to listOf(
                    Item(R.drawable.ic3d3_hijaiyah, "Hijaiyah Anak", "anak hijaiyah huruf") { act.push(HijaiyahFragment()) },
                    Item(R.drawable.ic3d2_bayi, "Nama Bayi", "nama bayi islami") { if (Repository(ctx).ramadhanLockActive()) root.snack("Terkunci selama Lock Ramadhan, fokus ibadah dulu") else act.push(NamaBayiFragment()) }
                )
            )
            groups.forEach { (kategori, items) ->
                val shown = items.filter { match(it.label + " " + it.keys) }
                if (shown.isNotEmpty()) {
                    box.addView(ctx.sectionHeader(kategori))
                    if (gridMode) box.addView(ctx.featureGrid(
                        shown.map { Feature(it.icon, it.label, it.open) }))
                    else shown.forEachIndexed { i, item ->
                        if (i > 0) box.addView(ctx.hairline())
                        box.addView(ctx.listRow(item.icon, item.label, null,
                            onClick = item.open))
                    }
                }
            }
            guides
                .filter { Repository(ctx).ramadhanVisible() || it.id != "itikaf" }
                .groupBy { it.kategori }.forEach { (kategori, guides) ->
                val shown = guides.filter { match(it.judul + " " + it.desc) }
                if (shown.isNotEmpty()) {
                    box.addView(ctx.sectionHeader("Panduan · $kategori"))
                    if (gridMode) box.addView(ctx.featureGrid(shown.map { guide ->
                        Feature(iconFor(guide), guide.judul) { if (guide.id == "hadits") act.push(HaditsFragment()) else act.push(GuideFragment.newInstance(guide.id)) }
                    })) else shown.forEachIndexed { i, guide ->
                        if (i > 0) box.addView(ctx.hairline())
                        lateinit var guideRow: View
                        guideRow = ctx.listRow(iconFor(guide), guide.judul, guide.desc) {
                            if (guide.id == "hadits") act.push(HaditsFragment())
                            else act.pushShared(
                                GuideFragment.newInstance(guide.id),
                                guideRow, "guide_detail")
                        }
                        box.addView(guideRow)
                    }
                }
            }
            if (box.childCount == 0) box.addView(ctx.sub("Tidak ada fitur cocok."))
        }
        renderRef = { render(it) }
        render("")
        search.onTextChanged = { teks ->
            renderJob?.cancel()
            renderJob = lifecycleScope.launch {
                delay(200)
                if (isAdded) render(teks)
            }
        }
        return view
    }
    private fun iconFor(g: Guide): Int = guideIcon(g)
}

class GuideFragment : Fragment() {
    companion object { fun newInstance(id: String) = GuideFragment().apply { arguments = Bundle().apply { putString("id", id) } } }
    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        val (view, root) = scrollRoot(inflater, container)
        val scroll = view as android.widget.ScrollView
        val ctx = requireContext()
        val repo = Repository(ctx)
        val guides = Content.guides(ctx)
        val guide = guides.firstOrNull { it.id == arguments?.getString("id") } ?: guides.first()
        root.transitionName = "guide_detail"
        root.addView(ctx.backBar("KEMBALI",
            { parentFragmentManager.popBackStack() }) {
            ReadingSettings.showSheet(ctx, "panduan") {
                (activity as? MainActivity)?.refreshFragment(
                    this@GuideFragment, GuideFragment.newInstance(guide.id))
            }
        })
        root.addView(ctx.pageHeader(guide.kategori, guide.judul, guide.desc, guideIcon(guide)))

        // Meta + progres baca interaktif
        val totalKata = guide.isi.sumOf { it.split(" ").size }
        val menit = maxOf(1, totalKata / 130)
        val meta = ctx.card()
        meta.orientation = LinearLayout.HORIZONTAL
        meta.gravity = Gravity.CENTER_VERTICAL
        fun stat(nilai: String, label: String) = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
            addView(TextView(ctx).apply {
                text = nilai; textSize = 18f; gravity = Gravity.CENTER
                fontFeatureSettings = "tnum"
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                setTextColor(ctx.color(R.color.text))
            })
            addView(TextView(ctx).apply {
                text = label; textSize = 12f; gravity = Gravity.CENTER
                setTextColor(ctx.color(R.color.muted))
            })
        }
        meta.addView(stat("${guide.isi.size}", "bagian"))
        meta.addView(stat("$menit mnt", "estimasi baca"))
        val persenView = stat("0%", "sudah dibaca")
        meta.addView(persenView)
        root.addView(meta)
        val progress = my.id.nurqalam.app.presentation.components.NoorProgress(
            ctx, max = guide.isi.size
        ).apply {
            layoutParams = LinearLayout.LayoutParams(-1, ctx.dp(6))
                .apply { topMargin = ctx.dp(4); bottomMargin = ctx.dp(10) }
        }
        root.addView(progress)

        // Kontrol baca: ukuran huruf + bagikan
        var fontSp = ReadingSettings.scaledArti(ctx, 16f)
        val bodyViews = mutableListOf<TextView>()
        val kontrol = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        fun fontBtn(label: String, delta: Float) = NoorButton(
            ctx, label, NoorButtonStyle.TONAL
        ).apply {
            layoutParams = LinearLayout.LayoutParams(0, ctx.dp(46), 1f)
                .apply { rightMargin = ctx.dp(6); bottomMargin = 0 }
            setOnClickListener {
                fontSp = (fontSp + delta).coerceIn(14f, 21f)
                bodyViews.forEach { it.textSize = fontSp }
                snack("Ukuran huruf ${fontSp.toInt()}sp")
            }
        }
        kontrol.addView(fontBtn("A−", -1f))
        kontrol.addView(fontBtn("A+", 1f))
        kontrol.addView(NoorButton(ctx, "Bagikan", NoorButtonStyle.TONAL).apply {
            layoutParams = LinearLayout.LayoutParams(0, ctx.dp(46), 1f)
                .apply { bottomMargin = 0 }
            setOnClickListener {
                val teks = "${guide.judul}\n${guide.desc}\n\n" +
                    guide.isi.joinToString("\n\n") + "\n\n— NurQalam"
                startActivity(Intent.createChooser(
                    Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_SUBJECT, guide.judul)
                        putExtra(Intent.EXTRA_TEXT, teks)
                    }, "Bagikan panduan"))
            }
        })
        root.addView(kontrol)

        // Judul bagian: dari teks sebelum titik dua bila ringkas
        fun judulBagian(i: Int, teks: String): String {
            val sebelum = teks.substringBefore(":").trim()
            return if (sebelum.length in 3..42 && sebelum != teks) sebelum
                else "Bagian ${i + 1}"
        }
        fun isiBagian(teks: String): String {
            val sebelum = teks.substringBefore(":").trim()
            return if (sebelum.length in 3..42 && teks.contains(":"))
                teks.substringAfter(":").trim() else teks
        }

        val sectionViews = mutableListOf<View>()
        val sectionBodies = mutableListOf<View>()
        val sectionChevrons = mutableListOf<ImageView>()
        val bodyBuilders = mutableListOf<() -> Unit>()
        lateinit var focusSection: (Int) -> Unit
        // Daftar isi chips, ketuk lompat ke bagian
        root.addView(ctx.sectionHeader("Daftar Isi"))
        val tocScroll = android.widget.HorizontalScrollView(ctx).apply {
            isHorizontalScrollBarEnabled = false
            layoutParams = LinearLayout.LayoutParams(-1, -2)
                .apply { bottomMargin = ctx.dp(8) }
        }
        val tocRow = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL }
        guide.isi.forEachIndexed { i, teks ->
            tocRow.addView(
                my.id.nurqalam.app.presentation.components.NoorChip(
                    ctx, "${i + 1}. ${judulBagian(i, teks)}"
                ) { focusSection(i) }
            )
        }
        tocScroll.addView(tocRow)
        root.addView(tocScroll)

        fun updateProgress() {
            val done = guide.isi.indices.count {
                repo.trackerGet("guide_${guide.id}_$it")
            }
            progress.progress = done
            (persenView.getChildAt(0) as TextView).text =
                "${if (guide.isi.isEmpty()) 0 else done * 100 / guide.isi.size}%"
        }

        guide.isi.forEachIndexed { i, paragraf ->
            val card = ctx.card()
            // Header bagian: nomor rosette + judul + chevron lipat
            val body = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
            val chevron = ImageView(ctx).apply {
                setImageResource(R.drawable.ic_lucide_chevron_right)
                setColorFilter(ctx.color(R.color.muted))
                rotation = 90f
                layoutParams = LinearLayout.LayoutParams(ctx.dp(22), ctx.dp(22))
            }
            val header = LinearLayout(ctx).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                isClickable = true; pressScale()
                contentDescription = "Buka tutup ${judulBagian(i, paragraf)}"
                addView(android.widget.FrameLayout(ctx).apply {
                    layoutParams = LinearLayout.LayoutParams(ctx.dp(42), ctx.dp(42))
                        .apply { rightMargin = ctx.dp(12) }
                    addView(RosetteView(ctx).apply {
                        layoutParams = android.widget.FrameLayout.LayoutParams(
                            ctx.dp(40), ctx.dp(40), Gravity.CENTER)
                    })
                    addView(TextView(ctx).apply {
                        text = "${i + 1}"; textSize = 14f
                        gravity = Gravity.CENTER; fontFeatureSettings = "tnum"
                        typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                        setTextColor(ctx.color(R.color.accent))
                        layoutParams = android.widget.FrameLayout.LayoutParams(
                            -1, -1, Gravity.CENTER)
                    })
                })
                addView(TextView(ctx).apply {
                    text = judulBagian(i, paragraf); textSize = 17f
                    typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                    setTextColor(ctx.color(R.color.text))
                    layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
                })
                addView(chevron)
                setOnClickListener {
                    if (body.visibility == View.VISIBLE) {
                        body.visibility = View.GONE
                        chevron.animate().rotation(0f).setDuration(260).start()
                    } else focusSection(i)
                }
            }
            card.addView(header)
            var bodyBuilt = false
            val buildBody = {
                if (!bodyBuilt) {
                    bodyBuilt = true
                    // Paragraf ringkas bersih, tanpa strip/bullet kuning.
                    contentParagraphs(isiBagian(paragraf)).forEachIndexed { pi, p ->
                body.addView(ctx.contentText(p, fontSp).apply {
                    layoutParams = LinearLayout.LayoutParams(-1, -2)
                        .apply { topMargin = ctx.dp(if (pi == 0) 12 else 8) }
                }.also { bodyViews += it })
            }
            body.addView(ctx.hairline().apply {
                // Divider jangan mepet konten atas/bawah
                layoutParams = LinearLayout.LayoutParams(-1, ctx.dp(1))
                    .apply { topMargin = ctx.dp(18); bottomMargin = ctx.dp(6) }
            })
            body.addView(NoorCheckRow(
                ctx, "Sudah dibaca",
                checked = repo.trackerGet("guide_${guide.id}_$i")
            ) { v ->
                repo.trackerSet("guide_${guide.id}_$i", v)
                updateProgress()
                if (v && guide.isi.indices.all {
                        repo.trackerGet("guide_${guide.id}_$it")
                    }) card.snack("Panduan tuntas dibaca")
                    })
                }
            }
            bodyBuilders += buildBody
            if (i == 0) buildBody()
            card.addView(body)
            card.riseIn()
            sectionViews += card
            sectionBodies += body
            sectionChevrons += chevron
            if (i > 0) {
                body.visibility = View.GONE
                chevron.rotation = 0f
            }
            card.transitionName = "guide_section_$i"
            body.isClickable = true
            body.setOnClickListener {
                (requireActivity() as MainActivity).pushShared(
                    GuideDetailFragment.newInstance(guide.id, i),
                    card, "guide_section_$i"
                )
            }
            root.addView(card)
        }
        focusSection = { i ->
            bodyBuilders.getOrNull(i)?.invoke()
            // Akordeon fokus: yang dituju langsung terbuka,
            // yang lain menutup, scroll ke nomor + highlight sementara.
            sectionBodies.forEachIndexed { j, b ->
                val open = j == i
                if (open && b.visibility != View.VISIBLE) {
                    b.visibility = View.VISIBLE
                    b.alpha = 0f; b.translationY = -ctx.dp(8).toFloat()
                    b.animate().alpha(1f).translationY(0f)
                        .setDuration(300)
                        .setInterpolator(
                            android.view.animation.DecelerateInterpolator())
                        .start()
                } else if (!open) b.visibility = View.GONE
                sectionChevrons.getOrNull(j)?.animate()
                    ?.rotation(if (open) 90f else 0f)?.setDuration(300)?.start()
            }
            val target = sectionViews.getOrNull(i)
            target?.post {
                var y = 0; var v: View? = target
                while (v != null && v != root) {
                    y += v.top; v = v.parent as? View
                }
                scroll.smoothScrollTo(0, (y - ctx.dp(16)).coerceAtLeast(0))
                val card = target as? M3Card
                card?.strokeColor = ctx.color(R.color.accent)
                card?.strokeWidth = ctx.dp(2)
                target.scaleX = 0.98f; target.scaleY = 0.98f
                target.animate().scaleX(1f).scaleY(1f).setDuration(340)
                    .setInterpolator(
                        android.view.animation.OvershootInterpolator(1.6f))
                    .start()
                target.postDelayed({
                    card?.strokeColor = ctx.color(R.color.hairline)
                    card?.strokeWidth = ctx.dp(1)
                }, 1800)
            }
        }
        updateProgress()
        if (guide.id == "waris") root.addView(warisCalc())
        if (guide.id == "fidyah") root.addView(fidyahCalc())
        if (guide.id == "aqiqah") root.addView(aqiwahCalc())
        return view
    }
    private fun numInput(hint: String) =
        NoorTextField(requireContext(), hint, number = true)
    private fun num(e: NoorTextField) = e.digits()
    private fun resultView() = requireContext().calcResultBox()
    private fun warisCalc(): View {
        val ctx = requireContext(); val card = ctx.card()
        card.addView(ctx.title("Kalkulator Waris Dasar", 19f))
        val harta = numInput("Total harta warisan (Rp)")
        val anakL = numInput("Jumlah anak laki-laki"); val anakP = numInput("Jumlah anak perempuan")
        val hasil = resultView()
        var pasangan = "tidak ada"
        val pilih = NoorButton(ctx, "Pasangan: tidak ada (ketuk ganti)", NoorButtonStyle.TONAL).apply { setOnClickListener {
            pasangan = when (pasangan) { "tidak ada" -> "istri"; "istri" -> "suami"; else -> "tidak ada" }
            text = "Pasangan: $pasangan (ketuk ganti)"
        } }
        var ayah = false; var ibu = false
        val cekAyah = NoorCheckRow(ctx, "Ayah masih hidup") { v -> ayah = v }
        val cekIbu = NoorCheckRow(ctx, "Ibu masih hidup") { v -> ibu = v }
        card.addView(harta); card.addView(pilih); card.addView(anakL); card.addView(anakP); card.addView(cekAyah); card.addView(cekIbu)
        card.addView(NoorButton(ctx, "Hitung Waris").apply { setOnClickListener {
            val total = num(harta); val l = num(anakL).toInt(); val p = num(anakP).toInt()
            if (total <= 0) { hasil.showCalcResult("Hasil", listOf("Belum bisa dihitung" to "—"), "Isi total harta dulu."); return@setOnClickListener }
            val adaAnak = l + p > 0
            var sisa = 1.0; val baris = mutableListOf<Pair<String, String>>()
            fun beri(nama: String, fraksi: Double) { if (fraksi > 0) { baris += nama to rupiah((total * fraksi).toLong()); sisa -= fraksi } }
            when (pasangan) { "suami" -> beri("Suami", if (adaAnak) 0.25 else 0.5); "istri" -> beri("Istri", if (adaAnak) 0.125 else 0.25) }
            if (ibu) beri("Ibu", if (adaAnak) 1.0/6 else 1.0/3)
            if (ayah && l > 0) beri("Ayah", 1.0/6)
            if (l == 0 && p > 0) beri("Anak perempuan (${p} orang bersama)", if (p == 1) 0.5 else 2.0/3)
            if (sisa < 0) sisa = 0.0
            if (l > 0) {
                val unit = sisa / (2 * l + p)
                baris += "Tiap anak laki-laki" to rupiah((total * 2 * unit).toLong())
                if (p > 0) baris += "Tiap anak perempuan" to rupiah((total * unit).toLong())
            } else if (ayah && sisa > 0) baris += "Ayah (sisa)" to rupiah((total * sisa).toLong())
            else if (sisa > 0.001) baris += "Sisa (radd/baitul mal)" to rupiah((total * sisa).toLong())
            hasil.showCalcResult("Pembagian Waris", baris, "Dasar saja — kasus kompleks konsultasikan ke ahli faraidh/KUA.")
        } })
        card.addView(hasil); return card
    }
    private fun fidyahCalc(): View {
        val ctx = requireContext(); val card = ctx.card()
        card.addView(ctx.title("Kalkulator Fidyah", 19f))
        val hari = numInput("Jumlah hari puasa ditinggalkan")
        val harga = numInput("Harga makanan pokok per kg (Rp)")
        val hasil = resultView()
        card.addView(hari); card.addView(harga)
        card.addView(NoorButton(ctx, "Hitung Fidyah").apply { setOnClickListener {
            val h = num(hari); val p = num(harga)
            if (h <= 0 || p <= 0) hasil.showCalcResult("Hasil",
                listOf("Belum bisa dihitung" to "—"), "Isi hari dan harga dulu.")
            else hasil.showCalcResult("Hasil Fidyah", listOf(
                "1 mud (±0,75 kg) / hari × $h hari" to rupiah(h * 75 * p / 100),
                "1 sha' (±2,5 kg) / hari × $h hari" to rupiah(h * 25 * p / 10)
            ), "Diberikan sebagai makanan kepada orang miskin.")
        } })
        card.addView(hasil); return card
    }
    private fun aqiwahCalc(): View {
        val ctx = requireContext(); val card = ctx.card()
        card.addView(ctx.title("Kalkulator Hewan", 19f))
        val orang = numInput("Jumlah orang kurban (sapi = 7 orang/ekor)")
        val hasil = resultView()
        card.addView(orang)
        card.addView(NoorButton(ctx, "Hitung").apply { setOnClickListener {
            val o = num(orang).toInt()
            if (o <= 0) hasil.showCalcResult("Hasil",
                listOf("Belum bisa dihitung" to "—"), "Isi jumlah orang.")
            else hasil.showCalcResult("Hasil Hewan Kurban", listOf(
                "Kambing" to "$o ekor",
                "Atau sapi (7 orang/ekor)" to "${(o + 6) / 7} ekor"
            ), "Aqiqah: laki-laki 2 kambing, perempuan 1 kambing.")
        } })
        card.addView(hasil); return card
    }
}

class TrackerFragment : Fragment() {
    companion object { fun newInstance(jenis: String) = TrackerFragment().apply { arguments = Bundle().apply { putString("jenis", jenis) } } }
    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        val (view, root) = scrollRoot(inflater, container)
        val ctx = requireContext(); val repo = Repository(ctx)
        val jenis = arguments?.getString("jenis") ?: "sholat"
        val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        root.addView(ctx.backBar("KEMBALI", { parentFragmentManager.popBackStack() }))
        when (jenis) {
            "sholat" -> {
                root.addView(ctx.pageHeader("NurQalam", "Tracker Sholat", null, R.drawable.ic3d2_sholat))
                val waktuList = listOf("Subuh", "Dzuhur", "Ashar", "Maghrib", "Isya")
                fun selesai() = waktuList.count {
                    repo.trackerGet("sholat_${today}_$it")
                }
                // Hero progres interaktif
                val hero = ctx.card().ornamentEdges(0.55f).silhouetteFoot(62, 0.5f)
                hero.addView(ctx.eyebrow("Sholat Hari Ini").apply {
                    gravity = Gravity.CENTER
                })
                val bigCount = TextView(ctx).apply {
                    textSize = 54f; gravity = Gravity.CENTER
                    fontFeatureSettings = "tnum"; includeFontPadding = false
                    typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                    setTextColor(ctx.color(R.color.text))
                }
                hero.addView(bigCount)
                val heroSub = TextView(ctx).apply {
                    textSize = 13.5f; gravity = Gravity.CENTER
                    setTextColor(ctx.color(R.color.muted))
                    layoutParams = LinearLayout.LayoutParams(-1, -2)
                        .apply { bottomMargin = ctx.dp(14) }
                }
                hero.addView(heroSub)
                val progress = NoorProgress(ctx, max = 5).apply {
                    layoutParams = LinearLayout.LayoutParams(-1, ctx.dp(10))
                }
                hero.addView(progress)
                // 7 hari terakhir: titik per hari (penuh = 5/5)
                val weekRow = LinearLayout(ctx).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER
                    layoutParams = LinearLayout.LayoutParams(-1, -2)
                        .apply { topMargin = ctx.dp(16) }
                }
                hero.addView(weekRow)
                root.addView(hero)
                hero.riseIn()
                fun refreshHero(animasi: Boolean = true) {
                    val n = selesai()
                    bigCount.text = "$n/5"
                    if (animasi) {
                        bigCount.animate().scaleX(1.14f).scaleY(1.14f)
                            .setDuration(150).withEndAction {
                                bigCount.animate().scaleX(1f).scaleY(1f)
                                    .setDuration(240)
                                    .setInterpolator(
                                        android.view.animation
                                            .OvershootInterpolator(2f))
                                    .start()
                            }.start()
                    }
                    heroSub.text = when (n) {
                        5 -> "Alhamdulillah, lengkap 5 waktu"
                        0 -> "Belum ada yang ditandai hari ini"
                        else -> "Tinggal ${5 - n} waktu lagi, semangat"
                    }
                    progress.progress = n
                    weekRow.clear()
                    val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
                    val hariFmt = SimpleDateFormat("EEE", Locale("id", "ID"))
                    for (mundur in 6 downTo 0) {
                        val tgl = Date(System.currentTimeMillis() -
                            mundur * 86_400_000L)
                        val kunci = fmt.format(tgl)
                        val c = waktuList.count {
                            repo.trackerGet("sholat_${kunci}_$it")
                        }
                        weekRow.addView(LinearLayout(ctx).apply {
                            orientation = LinearLayout.VERTICAL
                            gravity = Gravity.CENTER_HORIZONTAL
                            layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
                            addView(View(ctx).apply {
                                background = ctx.noorBg(
                                    when {
                                        c == 5 -> R.color.accent
                                        c > 0 -> NoorTheme.current.accentDark
                                        else -> NoorTheme.current.surface2
                                    }, 999,
                                    if (mundur == 0) R.color.accent else null)
                                layoutParams = LinearLayout.LayoutParams(
                                    ctx.dp(14), ctx.dp(14))
                            })
                            addView(TextView(ctx).apply {
                                text = hariFmt.format(tgl).take(3)
                                textSize = 10.5f; gravity = Gravity.CENTER
                                setTextColor(ctx.color(
                                    if (mundur == 0) R.color.accent
                                    else R.color.muted))
                                layoutParams = LinearLayout.LayoutParams(-1, -2)
                                    .apply { topMargin = ctx.dp(5) }
                            })
                        })
                    }
                }
                refreshHero(animasi = false)
                val card = ctx.card()
                waktuList.forEachIndexed { i, waktu ->
                    val key = "sholat_${today}_$waktu"
                    if (i > 0) card.addView(ctx.hairline())
                    card.addView(NoorCheckRow(
                        ctx, waktu, checked = repo.trackerGet(key)
                    ) { v ->
                        repo.trackerSet(key, v)
                        refreshHero()
                        if (v && selesai() == 5)
                            root.snack("Alhamdulillah, 5 waktu lengkap")
                    })
                }
                root.addView(card)
                root.addView(View(ctx).apply {
                    layoutParams = LinearLayout.LayoutParams(-1, ctx.dp(110))
                })
            }
            "qadha" -> {
                root.addView(ctx.pageHeader("NurQalam", "Tracker Qadha Puasa", null, R.drawable.ic3d3_qadha))
                // Hero premium: sisa besar animasi hitung, progres, statistik
                val hero = ctx.card().ornamentEdges(0.55f).silhouetteFoot(62, 0.5f)
                hero.addView(ctx.eyebrow("Sisa Utang Puasa"))
                val sisaView = TextView(ctx).apply {
                    textSize = 56f; gravity = Gravity.CENTER
                    fontFeatureSettings = "tnum"; includeFontPadding = false
                    typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                    setTextColor(ctx.color(R.color.text))
                    layoutParams = LinearLayout.LayoutParams(-1, -2)
                }
                hero.addView(sisaView)
                hero.addView(TextView(ctx).apply {
                    text = "hari lagi"; textSize = 14f; gravity = Gravity.CENTER
                    setTextColor(ctx.color(R.color.muted))
                    layoutParams = LinearLayout.LayoutParams(-1, -2)
                        .apply { bottomMargin = ctx.dp(14) }
                })
                val progress = NoorProgress(ctx, max = 1).apply {
                    layoutParams = LinearLayout.LayoutParams(-1, ctx.dp(12))
                }
                hero.addView(progress)
                val persenView = TextView(ctx).apply {
                    textSize = 13f; gravity = Gravity.CENTER
                    fontFeatureSettings = "tnum"
                    setTextColor(ctx.color(R.color.muted))
                    layoutParams = LinearLayout.LayoutParams(-1, -2)
                        .apply { topMargin = ctx.dp(8) }
                }
                hero.addView(persenView)
                root.addView(hero)
                val statsBox = LinearLayout(ctx).apply {
                    orientation = LinearLayout.VERTICAL
                }
                root.addView(statsBox)
                var tampilSisa = -1
                fun refresh(animasi: Boolean = true) {
                    val utang = repo.intGet("qadha_utang")
                    val lunas = repo.intGet("qadha_lunas")
                    val sisa = maxOf(0, utang - lunas)
                    if (animasi && tampilSisa >= 0 && tampilSisa != sisa) {
                        val dari = tampilSisa
                        android.animation.ValueAnimator.ofInt(dari, sisa).apply {
                            duration = 450
                            interpolator = android.view.animation.DecelerateInterpolator()
                            addUpdateListener { sisaView.text = "${it.animatedValue}" }
                            start()
                        }
                        sisaView.animate().scaleX(1.12f).scaleY(1.12f)
                            .setDuration(160).withEndAction {
                                sisaView.animate().scaleX(1f).scaleY(1f)
                                    .setDuration(220)
                                    .setInterpolator(
                                        android.view.animation.OvershootInterpolator(2f))
                                    .start()
                            }.start()
                    } else sisaView.text = "$sisa"
                    tampilSisa = sisa
                    progress.max = maxOf(1, utang)
                    progress.progress = minOf(lunas, maxOf(1, utang))
                    persenView.text = when {
                        utang == 0 -> "Belum ada catatan utang"
                        sisa == 0 -> "Alhamdulillah, lunas semua"
                        else -> "${lunas * 100 / utang}% terlunasi"
                    }
                    statsBox.removeAllViews()
                    statsBox.addView(ctx.statRow(listOf(
                        "$utang" to "Total utang",
                        "$lunas" to "Sudah qadha",
                        "$sisa" to "Sisa"
                    )))
                }
                refresh(animasi = false)
                hero.riseIn()
                // Aksi utama interaktif
                root.addView(NoorButton(ctx, "Sudah Qadha 1 Hari") {
                    if (repo.intGet("qadha_lunas") < repo.intGet("qadha_utang")) {
                        repo.intSet("qadha_lunas", repo.intGet("qadha_lunas") + 1)
                        refresh()
                        if (repo.intGet("qadha_lunas") >= repo.intGet("qadha_utang") &&
                            repo.intGet("qadha_utang") > 0)
                            root.snack("Alhamdulillah, utang puasa lunas")
                    } else root.snack("Tidak ada sisa utang")
                }.apply {
                    layoutParams = LinearLayout.LayoutParams(-1, ctx.dp(56))
                        .apply { topMargin = ctx.dp(6); bottomMargin = ctx.dp(10) }
                })
                val rowBtn = LinearLayout(ctx).apply {
                    orientation = LinearLayout.HORIZONTAL
                }
                fun halfBtn(label: String, aksi: () -> Unit) =
                    NoorButton(ctx, label, NoorButtonStyle.TONAL) {
                        aksi(); refresh()
                    }.apply {
                        layoutParams = LinearLayout.LayoutParams(0, ctx.dp(54), 1f)
                .apply { bottomMargin = 0 }
                    }
                rowBtn.addView(halfBtn("+1 Hari Utang") {
                    repo.intSet("qadha_utang", repo.intGet("qadha_utang") + 1)
                }.apply {
                    (layoutParams as LinearLayout.LayoutParams).rightMargin = ctx.dp(5)
                })
                rowBtn.addView(halfBtn("Kurangi Utang") {
                    val u = repo.intGet("qadha_utang")
                    if (u > 0) {
                        repo.intSet("qadha_utang", u - 1)
                        if (repo.intGet("qadha_lunas") > u - 1)
                            repo.intSet("qadha_lunas", maxOf(0, u - 1))
                    }
                }.apply {
                    (layoutParams as LinearLayout.LayoutParams).leftMargin = ctx.dp(5)
                })
                root.addView(rowBtn)
                root.addView(NoorButton(ctx, "Reset Catatan", NoorButtonStyle.TONAL) {
                    my.id.nurqalam.app.presentation.components.NoorSheet(
                        ctx, "Reset catatan qadha?",
                        "Total utang dan yang sudah dilunasi akan dihapus."
                    ).primary("Ya, Reset") {
                        repo.intSet("qadha_utang", 0)
                        repo.intSet("qadha_lunas", 0)
                        refresh()
                    }.tonal("Batal").show()
                }.apply {
                    layoutParams = LinearLayout.LayoutParams(-1, ctx.dp(52))
                        .apply { topMargin = ctx.dp(10) }
                })
            }
            "mutabaah" -> {
                root.addView(ctx.pageHeader("NurQalam", "Mutaba'ah Yaumiyah", null, R.drawable.ic3d3_mutabaah))
                root.addView(ctx.sub("8 amal • $today"))
                val card = ctx.card()
                listOf("Sholat berjamaah","Tilawah Qur'an","Dzikir pagi","Dzikir petang","Sedekah","Sholat sunnah rawatib","Qiyamul lail","Membaca hadits/ilmu").forEachIndexed { i, amal ->
                    val key = "mutabaah_${today}_$amal"
                    if (i > 0) card.addView(ctx.hairline())
                    card.addView(NoorCheckRow(ctx, amal, checked = repo.trackerGet(key)) { v ->
                        repo.trackerSet(key, v)
                    })
                }
                root.addView(card)
            }
            else -> {
                root.addView(ctx.pageHeader("NurQalam", "Jurnal Syukur", null, R.drawable.ic3d3_jurnal))
                root.addView(ctx.sub("3 catatan • hari ini"))
                val inputs = (1..3).map { i ->
                    NoorTextField(ctx, "Syukur $i…", label = "Syukur $i").apply {
                        text = repo.strGet("jurnal_${today}_$i") ?: ""
                    }.also { root.addView(it) }
                }
                val status = ctx.sub("")
                root.addView(NoorButton(ctx, "Simpan Jurnal").apply { setOnClickListener {
                    inputs.forEachIndexed { i, e -> repo.strSet("jurnal_${today}_${i + 1}", e.text) }
                    status.text = "Tersimpan. Alhamdulillah."
                } })
                root.addView(status)
            }
        }
        return view
    }
}

class KuisFragment : Fragment() {
    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        val (scrollView, root) = scrollRoot(inflater, container)
        val ctx = requireContext()
        val frame = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(ctx.color(R.color.bg))
            addView(scrollView, LinearLayout.LayoutParams(-1, 0, 1f))
        }
        root.setPadding(ctx.dp(16), ctx.dp(14), ctx.dp(16), ctx.dp(24))

        // Soal & pilihan diacak tiap sesi, kayak Duolingo
        val soalList = Content.kuis(ctx).shuffled().map { k ->
            val urutan = k.pilihan.indices.shuffled()
            Triple(k.soal, urutan.map { k.pilihan[it] }, urutan.indexOf(k.benar))
        }
        var index = 0
        var skor = 0
        var xp = 0
        var nyawa = 3
        var terpilih = -1
        var sudahPeriksa = false

        // Bar atas: tutup + progres + nyawa
        val topBar = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        topBar.addView(android.widget.FrameLayout(ctx).apply {
            setBackgroundResource(R.drawable.bg_circle)
            isClickable = true; pressScale()
            contentDescription = "Keluar kuis"
            layoutParams = LinearLayout.LayoutParams(ctx.dp(42), ctx.dp(42))
                .apply { rightMargin = ctx.dp(12) }
            addView(ImageView(ctx).apply {
                setImageResource(R.drawable.ic_lucide_x)
                setColorFilter(ctx.color(R.color.muted))
                layoutParams = android.widget.FrameLayout.LayoutParams(
                    ctx.dp(20), ctx.dp(20), Gravity.CENTER)
            })
            setOnClickListener { parentFragmentManager.popBackStack() }
        })
        val progress = my.id.nurqalam.app.presentation.components.NoorProgress(
            ctx, max = soalList.size
        ).apply {
            layoutParams = LinearLayout.LayoutParams(0, ctx.dp(14), 1f)
        }
        topBar.addView(progress)
        val nyawaView = TextView(ctx).apply {
            textSize = 16f; fontFeatureSettings = "tnum"
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            setTextColor(ctx.color(R.color.danger))
            layoutParams = LinearLayout.LayoutParams(-2, -2)
                .apply { leftMargin = ctx.dp(12) }
        }
        topBar.addView(nyawaView)
        root.addView(topBar)

        val xpView = ctx.eyebrow("Kuis Islami • 0 XP")
        xpView.layoutParams = LinearLayout.LayoutParams(-1, -2)
            .apply { topMargin = ctx.dp(18) }
        root.addView(xpView)

        val soalBox = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
        root.addView(soalBox)

        // Banner umpan balik + tombol aksi sticky bawah
        val bottom = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(ctx.color(R.color.surface))
            setPadding(ctx.dp(16), ctx.dp(14), ctx.dp(16), ctx.dp(16))
            layoutParams = LinearLayout.LayoutParams(-1, -2)
                .apply { bottomMargin = ctx.dp(64) } // reserve: tidak menimpa konten
        }
        val feedback = TextView(ctx).apply {
            textSize = 17f
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            setTextColor(ctx.color(R.color.text))
            visibility = View.GONE
            layoutParams = LinearLayout.LayoutParams(-1, -2)
                .apply { bottomMargin = ctx.dp(12) }
        }
        bottom.addView(feedback)
        lateinit var aksiBtn: NoorButton
        aksiBtn = NoorButton(ctx, "Periksa") { }
        aksiBtn.layoutParams = LinearLayout.LayoutParams(-1, ctx.dp(56))
            .apply { bottomMargin = 0 }
        bottom.addView(aksiBtn)
        frame.addView(bottom)

        fun tampilHasil() {
            soalBox.clear()
            progress.progress = soalList.size
            val card = ctx.heroCard()
            card.addView(TextView(ctx).apply {
                text = if (nyawa > 0) "★ ★ ★" else "☆ ☆ ☆"
                textSize = 34f; gravity = Gravity.CENTER
                setTextColor(ctx.color(R.color.accent))
                scaleX = 0.5f; scaleY = 0.5f; alpha = 0f
                animate().scaleX(1f).scaleY(1f).alpha(1f).setDuration(500)
                    .setInterpolator(
                        android.view.animation.OvershootInterpolator(1.8f))
                    .start()
            })
            card.addView(TextView(ctx).apply {
                text = when {
                    nyawa <= 0 -> "Nyawa habis, tetap semangat!"
                    skor == soalList.size -> "Sempurna, masya Allah!"
                    skor >= soalList.size / 2 -> "Bagus, lanjutkan!"
                    else -> "Terus belajar ya!"
                }
                textSize = 24f; gravity = Gravity.CENTER
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                setTextColor(ctx.color(R.color.text))
                layoutParams = LinearLayout.LayoutParams(-1, -2)
                    .apply { topMargin = ctx.dp(10) }
            })
            card.addView(TextView(ctx).apply {
                text = "Skor $skor dari ${soalList.size} soal • +$xp XP"
                textSize = 16f; gravity = Gravity.CENTER
                fontFeatureSettings = "tnum"
                setTextColor(ctx.color(R.color.muted))
                layoutParams = LinearLayout.LayoutParams(-1, -2)
                    .apply { topMargin = ctx.dp(6) }
            })
            soalBox.addView(card)
            feedback.visibility = View.GONE
            bottom.setBackgroundColor(ctx.color(R.color.surface))
            aksiBtn.text = "Main Lagi"
            aksiBtn.isEnabled = true
            aksiBtn.setOnClickListener {
                (activity as? MainActivity)?.refreshFragment(
                    this@KuisFragment, KuisFragment())
            }
        }

        fun tampilSoal() {
            if (index >= soalList.size || nyawa <= 0) { tampilHasil(); return }
            terpilih = -1; sudahPeriksa = false
            progress.progress = index
            nyawaView.text = "♥ $nyawa"
            xpView.text = "KUIS ISLAMI • SOAL ${index + 1}/${soalList.size} • $xp XP"
            feedback.visibility = View.GONE
            bottom.setBackgroundColor(ctx.color(R.color.surface))
            aksiBtn.text = "Periksa"
            aksiBtn.isEnabled = false
            soalBox.clear()
            val (soal, pilihan, benar) = soalList[index]
            val soalView = TextView(ctx).apply {
                text = soal; textSize = 22f
                setLineSpacing(0f, 1.32f)
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                setTextColor(ctx.color(R.color.text))
                layoutParams = LinearLayout.LayoutParams(-1, -2)
                    .apply { topMargin = ctx.dp(14); bottomMargin = ctx.dp(20) }
            }
            soalBox.addView(soalView)
            val optionViews = mutableListOf<LinearLayout>()
            pilihan.forEachIndexed { i, teks ->
                val opt = LinearLayout(ctx).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER
                    minimumHeight = ctx.dp(64)
                    setBackgroundResource(R.drawable.bg_card)
                    setPadding(ctx.dp(12), ctx.dp(12), ctx.dp(12), ctx.dp(12))
                    isClickable = true
                    contentDescription = "Pilihan ${"ABCD"[i]}: $teks"
                    layoutParams = LinearLayout.LayoutParams(-1, -2)
                        .apply { bottomMargin = ctx.dp(12) }
                    addView(TextView(ctx).apply {
                        text = "${"ABCD"[i]}"; textSize = 14f
                        gravity = Gravity.CENTER
                        includeFontPadding = false
                        typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                        setTextColor(ctx.color(R.color.muted))
                        setBackgroundResource(R.drawable.bg_circle)
                        layoutParams = LinearLayout.LayoutParams(ctx.dp(36), ctx.dp(36))
                            .apply { rightMargin = ctx.dp(14) }
                        setPadding(0, 0, 0, 0)
                    })
                    addView(TextView(ctx).apply {
                        text = teks; textSize = 17f
                        gravity = Gravity.CENTER_VERTICAL
                        includeFontPadding = false
                        setTextColor(ctx.color(R.color.text))
                        layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
                    })
                }
                opt.setOnClickListener {
                    if (sudahPeriksa) return@setOnClickListener
                    terpilih = i
                    optionViews.forEachIndexed { j, v ->
                        v.setBackgroundResource(
                            if (j == i) R.drawable.bg_tile_selected
                            else R.drawable.bg_card
                        )
                        if (j == i) {
                            v.scaleX = 0.98f; v.scaleY = 0.98f
                            v.animate().scaleX(1f).scaleY(1f).setDuration(220)
                                .setInterpolator(
                                    android.view.animation.OvershootInterpolator(2f))
                                .start()
                        }
                    }
                    aksiBtn.isEnabled = true
                }
                opt.alpha = 0f; opt.translationX = ctx.dp(36).toFloat()
                opt.animate().alpha(1f).translationX(0f)
                    .setDuration(340).setStartDelay(70L * i).start()
                optionViews += opt
                soalBox.addView(opt)
            }
            aksiBtn.setOnClickListener {
                if (!sudahPeriksa) {
                    if (terpilih < 0) return@setOnClickListener
                    sudahPeriksa = true
                    val betul = terpilih == benar
                    optionViews.forEachIndexed { j, v ->
                        v.setBackgroundResource(when {
                            j == benar -> R.drawable.bg_tile_selected
                            j == terpilih -> R.drawable.bg_card
                            else -> R.drawable.bg_card
                        })
                        v.alpha = if (j == benar || j == terpilih) 1f else 0.45f
                    }
                    if (betul) {
                        skor++; xp += 10
                        val v = optionViews[benar]
                        v.animate().scaleX(1.03f).scaleY(1.03f).setDuration(160)
                            .withEndAction {
                                v.animate().scaleX(1f).scaleY(1f)
                                    .setDuration(200).start()
                            }.start()
                        feedback.text = "Benar! +10 XP"
                        feedback.setTextColor(ctx.color(R.color.green))
                        bottom.setBackgroundColor(NoorTheme.current.accentSoft)
                    } else {
                        nyawa--
                        nyawaView.text = "♥ $nyawa"
                        val v = optionViews[terpilih]
                        v.animate().translationX(ctx.dp(10).toFloat()).setDuration(60)
                            .withEndAction {
                                v.animate().translationX(-ctx.dp(10).toFloat())
                                    .setDuration(60).withEndAction {
                                        v.animate().translationX(0f)
                                            .setDuration(80).start()
                                    }.start()
                            }.start()
                        feedback.text = "Kurang tepat. Jawaban benar: ${pilihan[benar]}"
                        feedback.setTextColor(ctx.color(R.color.danger))
                        bottom.setBackgroundColor(NoorTheme.current.surface2)
                    }
                    xpView.text =
                        "KUIS ISLAMI • SOAL ${index + 1}/${soalList.size} • $xp XP"
                    feedback.visibility = View.VISIBLE
                    feedback.alpha = 0f
                    feedback.translationY = ctx.dp(14).toFloat()
                    feedback.animate().alpha(1f).translationY(0f)
                        .setDuration(280).start()
                    progress.progress = index + 1
                    aksiBtn.text = if (index + 1 >= soalList.size || nyawa <= 0)
                        "Lihat Hasil" else "Lanjut"
                } else {
                    index++
                    soalBox.animate().alpha(0f)
                        .translationX(-ctx.dp(36).toFloat()).setDuration(180)
                        .withEndAction {
                            soalBox.alpha = 1f; soalBox.translationX = 0f
                            tampilSoal()
                        }.start()
                }
            }
        }
        tampilSoal()
        return frame
    }
}

class HijaiyahFragment : Fragment() {
    private var rerenderHijaiyah: () -> Unit = {}
    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        val (view, root) = scrollRoot(inflater, container)
        val ctx = requireContext()
        root.addView(ctx.backBar("KEMBALI",
            { parentFragmentManager.popBackStack() }) {
            ReadingSettings.showSheet(ctx, "hijaiyah") { rerenderHijaiyah() }
        })
        root.addView(ctx.pageHeader("NurQalam", "Mode Anak — Hijaiyah", null, R.drawable.ic3d3_hijaiyah))
        root.addView(ctx.sub("28 huruf"))
        // Layar huruf besar di kartu emerald
        val besarCard = ctx.heroCard()
        val besar = TextView(ctx).apply {
            text = "ا — Alif"
            textSize = ReadingSettings.scaledArab(ctx, 42f)
            gravity = Gravity.CENTER
            typeface = ReadingSettings.typeface(ctx)
            setLineSpacing(0f, ReadingSettings.lineHeight(ctx))
            setTextColor(ctx.color(R.color.text))
            setPadding(0, ctx.dp(10), 0, ctx.dp(10))
        }
        besarCard.addView(besar)
        root.addView(besarCard)
        var selected: LinearLayout? = null
        var row = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL }
        Content.hijaiyah(ctx).forEachIndexed { i, (huruf, nama) ->
            if (i % 4 == 0 && i > 0) {
                root.addView(row)
                row = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL }
            }
            // Tile kecil rapi: huruf + nama, jarak antar tile cukup
            val tile = LinearLayout(ctx).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER_HORIZONTAL
                setBackgroundResource(R.drawable.bg_card)
                setPadding(0, ctx.dp(10), 0, ctx.dp(8))
                isClickable = true; pressScale()
                contentDescription = "$huruf $nama"
                layoutParams = LinearLayout.LayoutParams(0, ctx.dp(76), 1f).apply {
                    setMargins(ctx.dp(4), ctx.dp(4), ctx.dp(4), ctx.dp(4))
                }
                addView(TextView(ctx).apply {
                    text = huruf
                    textSize = ReadingSettings.scaledArab(ctx, 26f)
                    gravity = Gravity.CENTER
                    typeface = ReadingSettings.typeface(ctx)
                    setLineSpacing(0f, ReadingSettings.lineHeight(ctx))
                    setTextColor(ctx.color(R.color.text))
                })
                addView(TextView(ctx).apply {
                    text = nama; textSize = 11f; gravity = Gravity.CENTER
                    maxLines = 1
                    ellipsize = android.text.TextUtils.TruncateAt.END
                    setTextColor(ctx.color(R.color.muted))
                    layoutParams = LinearLayout.LayoutParams(-1, -2)
                        .apply { topMargin = ctx.dp(3) }
                })
            }
            tile.setOnClickListener {
                selected?.setBackgroundResource(R.drawable.bg_card)
                selected = tile
                tile.setBackgroundResource(R.drawable.bg_tile_selected)
                besar.text = "$huruf — $nama"
                besar.scaleX = 0.85f; besar.scaleY = 0.85f; besar.alpha = 0.4f
                besar.animate().scaleX(1f).scaleY(1f).alpha(1f).setDuration(260)
                    .setInterpolator(android.view.animation.OvershootInterpolator(1.8f))
                    .start()
            }
            tile.riseIn()
            row.addView(tile)
        }
                root.addView(row)
        rerenderHijaiyah = {
            (activity as? MainActivity)?.refreshFragment(
                this@HijaiyahFragment, HijaiyahFragment())
        }
        return view
    }
}

class NamaBayiFragment : Fragment() {
    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        val (view, root) = scrollRoot(inflater, container)
        val ctx = requireContext(); val act = requireActivity() as MainActivity
        root.addView(ctx.backBar("KEMBALI", { parentFragmentManager.popBackStack() }))
        root.addView(ctx.pageHeader("NurQalam", "Nama Bayi Islami", null, R.drawable.ic3d2_bayi))
        val search = NoorSearchField(ctx, "Cari nama…")
        root.addView(search)
        var gridMode = ctx.viewModeGrid("nama_bayi")
        var currentQuery = ""
        lateinit var renderRef: (String) -> Unit
        val box = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
        root.addView(NoorViewModeToggle(ctx, "nama_bayi") { g ->
            gridMode = g; renderRef(currentQuery); box.animateLayoutSwap()
        })
        root.addView(box)
        repeat(5) { box.addView(ctx.skeleton(56)) }
        act.loading(true)
        var tampil = 40; var debounce: Job? = null
        lifecycleScope.launch {
            try {
                val semua = withContext(Dispatchers.IO) { Content.namaBayi(ctx) }
                val indeks = Content.namaIndex
                var generasi = 0
                var renderedKey = ""; var renderedCount = 0; var moreBtn: View? = null
                fun render(f: String) {
                    currentQuery = f
                    val gen = ++generasi
                    lifecycleScope.launch {
                        val hasil = withContext(Dispatchers.Default) {
                            val q = f.trim().lowercase()
                            if (q.isBlank()) semua
                            else semua.indices.filter {
                                indeks.getOrElse(it) { "" }.contains(q)
                            }.map { semua[it] }
                        }
                        if (gen != generasi || !isAdded) return@launch
                        val rKey = "${f.trim().lowercase()}|$gridMode"
                        val appendOnly = rKey == renderedKey && tampil > renderedCount && renderedCount > 0
                        if (!appendOnly) { box.clear(); renderedCount = 0 }
                        else moreBtn?.let { box.removeView(it) }
                        val cards = hasil.subList(renderedCount, minOf(tampil, hasil.size)).map { nama ->
                            ctx.card().apply {
                                isClickable = true; pressScale()
                                setOnClickListener {
                                    act.pushShared(
                                        ContentDetailFragment.newInstance(
                                            nama, "",
                                            "Nama islami pilihan untuk buah hati. " +
                                                "Pilih nama dengan arti baik dan " +
                                                "mudah diucapkan.",
                                            "Nama Bayi Islami"),
                                        this, "content_detail")
                                }
                                addView(TextView(ctx).apply {
                                    text = nama; textSize = 16f
                                    gravity = if (gridMode) Gravity.CENTER
                                        else Gravity.START
                                    setTextColor(ContextCompat.getColor(ctx, R.color.text))
                                })
                            }
                        }
                        if (gridMode) box.addGridRows(cards, columns = 2)
                        else cards.forEach { box.addView(it) }
                        if (appendOnly) cards.forEach { c -> c.alpha = 0f
                            c.translationY = ctx.dp(10).toFloat()
                            c.animate().alpha(1f).translationY(0f).setDuration(260).start() }
                        renderedKey = rKey; renderedCount = minOf(tampil, hasil.size)
                        if (hasil.isEmpty()) box.addView(ctx.sub("Tidak ada nama cocok."))
                        if (hasil.size > tampil) { moreBtn = ctx.tonalButton(
                            "Tampilkan Lagi (${hasil.size - tampil} tersisa)"
                        ) { tampil += 40; render(f) }; box.addView(moreBtn) } else moreBtn = null
                    }
                }
                renderRef = { render(it) }
                render("")
                search.onTextChanged = { teks ->
                    tampil = 40
                    debounce?.cancel()
                    debounce = lifecycleScope.launch {
                        delay(200)
                        if (isAdded) render(teks)
                    }
                }
            } catch (e: Exception) {
                box.clear(); box.addView(ctx.sub("Nama belum bisa dimuat. Coba lagi."))
            } finally { act.loading(false) }
        }
        return view
    }
}

class RadioFragment : Fragment() {
    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        val (scrollView, root) = scrollRoot(inflater, container)
        val ctx = requireContext()
        root.setPadding(ctx.dp(12), ctx.dp(14), ctx.dp(12), ctx.dp(24))
        root.addView(ctx.sceneHeader(
            R.drawable.scene_mosque, "NurQalam", "Radio Murottal",
            "Surah utuh • streaming • lanjut otomatis", heightDp = 272,
            pillEyebrow = true, overlayRes = R.drawable.radio_mic,
            topBar = ctx.backBar("KEMBALI", { parentFragmentManager.popBackStack() })
        ))

        // ── Hero player: equalizer animated ──────────────────────────────
        val hero = ctx.card().ornamentEdges(0.55f).silhouetteFoot(62, 0.5f)
        val eqRow = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(-1, ctx.dp(44))
                .apply { topMargin = ctx.dp(6) }
        }
        val eqBars = (0 until 7).map { i ->
            View(ctx).apply {
                setBackgroundResource(R.drawable.bg_nav_indicator)
                layoutParams = LinearLayout.LayoutParams(ctx.dp(5), ctx.dp(34))
                    .apply { leftMargin = ctx.dp(3); rightMargin = ctx.dp(3) }
                scaleY = 0.25f
                pivotY = ctx.dp(34).toFloat()
            }.also { eqRow.addView(it) }
        }
        hero.addView(ImageView(ctx).apply {
            setImageResource(R.drawable.ic3d2_radio)
            scaleType = ImageView.ScaleType.FIT_CENTER
            layoutParams = LinearLayout.LayoutParams(ctx.dp(64), ctx.dp(64))
                .apply { gravity = Gravity.CENTER_HORIZONTAL }
        })
        hero.addView(eqRow)
        val heroTitle = TextView(ctx).apply {
            text = "Pilih surah untuk memutar"; textSize = 20f
            gravity = Gravity.CENTER
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            setTextColor(ctx.color(R.color.text))
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = ctx.dp(10) }
        }
        hero.addView(heroTitle)
        val heroSub = TextView(ctx).apply {
            text = "Tetap memutar di latar • kontrol dari notifikasi kayak Spotify"
            textSize = 13f; gravity = Gravity.CENTER
            setTextColor(ctx.color(R.color.muted))
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = ctx.dp(4) }
        }
        hero.addView(ctx.goldDivider())
        hero.addView(heroSub)
        root.addView(hero)

        // ── Versi/qari ringkas: satu baris, detail di sheet interaktif ──
        val murottal = my.id.nurqalam.app.data.Murottal
        root.addView(ctx.sectionHeader("Versi Murottal", "Streaming tanpa cache otomatis"))
        val compactRow = LayoutInflater.from(ctx).inflate(
            R.layout.lib_murottal_compact_row, root, false) as LinearLayout
        val compactTitle = compactRow.findViewById<TextView>(
            R.id.murottal_compact_title)
        val compactSub = compactRow.findViewById<TextView>(
            R.id.murottal_compact_sub)
        val dlCard = ctx.card().ornamentEdges(0.4f)
        dlCard.isClickable = true; dlCard.isFocusable = true
        dlCard.pressScale()
        dlCard.addView(compactRow)
        root.addView(dlCard)

        // View sheet dibuat saat dibuka; refreshDl mengisi yang sedang tampil.
        var sheetRows: LinearLayout? = null
        var sheetStatus: TextView? = null
        var sheetBar: NoorProgress? = null
        var sheetBtnRow: LinearLayout? = null
        var sheetSingleRow: LinearLayout? = null

        lateinit var refreshDl: () -> Unit
        fun dlButton(label: String, primary: Boolean, onTap: () -> Unit) =
            NoorButton(ctx, label,
                if (primary) NoorButtonStyle.PRIMARY else NoorButtonStyle.TONAL) {
                onTap(); refreshDl()
            }.apply {
                layoutParams = LinearLayout.LayoutParams(0, ctx.dp(50), 1f)
                    .apply { rightMargin = ctx.dp(6); bottomMargin = 0 }
            }
        refreshDl = {
            val v = murottal.selected(ctx)
            val done = murottal.downloadedCount(ctx, v)
            val state = murottal.state(ctx, v.slug)
            val bytes = murottal.downloadedBytes(ctx, v)
            val status = when {
                done >= v.total -> "${v.qari} • ${v.total}/${v.total} file • " +
                    "%.0f MB • siap offline".format(bytes / 1048576.0)
                state == "running" -> "Mengunduh ${v.qari} • $done/${v.total} file • " +
                    "%.0f MB".format(bytes / 1048576.0)
                state == "paused" -> "Dijeda • $done/${v.total} file tersimpan, lanjut kapan saja"
                state == "failed" -> "Unduhan gagal • $done/${v.total} file, ketuk Lanjut"
                done > 0 -> "$done/${v.total} file terunduh • ketuk Lanjut untuk meneruskan"
                else -> "${v.qari} • ${v.total} file • belum diunduh, streaming saja"
            }
            compactTitle.text = "${v.label} • ${v.qari}"
            compactSub.text = when {
                done >= v.total -> "Siap offline • ketuk untuk ganti versi"
                state == "running" -> "Mengunduh $done/${v.total} file…"
                state == "paused" -> "Dijeda $done/${v.total} file • ketuk untuk lanjut"
                else -> "Streaming • ketuk untuk ganti versi / download"
            }
            sheetStatus?.text = status
            sheetBar?.progress = done * 100 / v.total
            sheetBtnRow?.let { row ->
                row.removeAllViews()
                when {
                    done >= v.total -> row.addView(dlButton("Hapus Unduhan", false) {
                        murottal.cancel(ctx, v); murottal.delete(ctx, v)
                    })
                    state == "running" -> {
                        row.addView(dlButton("Pause", false) { murottal.pause(ctx, v) })
                        row.addView(dlButton("Batal", false) { murottal.cancel(ctx, v) })
                    }
                    else -> {
                        row.addView(dlButton(
                            if (done > 0) "Lanjut Download" else "Download Full", true) {
                            murottal.enqueue(ctx, v)
                        })
                        if (done > 0) row.addView(dlButton("Hapus", false) {
                            murottal.cancel(ctx, v); murottal.delete(ctx, v)
                        })
                    }
                }
            }
            sheetSingleRow?.let { row ->
                row.removeAllViews()
                val cur = my.id.nurqalam.app.data.RadioState.surahNomor
                val curFile = if (cur > 0) murottal.localFile(ctx, v, cur) else null
                val curDone = curFile?.let { it.exists() && it.length() > 10_000 } == true
                val pct = if (cur > 0) murottal.surahPct(ctx, v, cur) else -1
                row.addView(dlButton(when {
                    cur <= 0 -> "Download Surah Ini"
                    curDone -> "Surah Ini Tersimpan Offline"
                    pct in 0..99 -> "Mengunduh Surah Ini $pct%"
                    else -> "Download Surah Ini"
                }, false) {
                    if (cur > 0 && !curDone) murottal.enqueueSurah(ctx, v, cur)
                })
            }
            sheetRows?.let { box ->
                box.removeAllViews()
                murottal.versions.forEach { ver ->
                    val active = ver.slug == v.slug
                    val verDone = murottal.downloadedCount(ctx, ver)
                    val rowView = LayoutInflater.from(ctx).inflate(
                        R.layout.sheet_murottal_version_row, box, false)
                        as LinearLayout
                    rowView.background = ctx.noorBg(
                        if (active) R.color.accent_soft else R.color.surface2,
                        16, if (active) R.color.accent else null)
                    rowView.layoutParams = LinearLayout.LayoutParams(-1, -2)
                        .apply { bottomMargin = ctx.dp(8) }
                    rowView.findViewById<TextView>(R.id.version_label).text =
                        ver.label
                    rowView.findViewById<TextView>(R.id.version_sub).text =
                        "${ver.qari} • ${ver.total} file" +
                            if (verDone > 0) " • $verDone offline" else ""
                    rowView.findViewById<ImageView>(R.id.version_check)
                        .visibility = if (active) View.VISIBLE else View.INVISIBLE
                    rowView.isClickable = true; rowView.pressScale()
                    rowView.setOnClickListener {
                        if (!active) {
                            murottal.select(ctx, ver.slug); refreshDl()
                        }
                    }
                    box.addView(rowView)
                }
            }
        }
        dlCard.setOnClickListener {
            val content = LinearLayout(ctx).apply {
                orientation = LinearLayout.VERTICAL
            }
            sheetRows = LinearLayout(ctx).apply {
                orientation = LinearLayout.VERTICAL
            }
            sheetStatus = TextView(ctx).apply {
                textSize = 13f; setTextColor(ctx.color(R.color.muted))
                layoutParams = LinearLayout.LayoutParams(-1, -2)
                    .apply { topMargin = ctx.dp(4) }
            }
            sheetBar = NoorProgress(ctx).apply {
                layoutParams = LinearLayout.LayoutParams(-1, ctx.dp(6))
                    .apply { topMargin = ctx.dp(8) }
            }
            sheetBtnRow = LinearLayout(ctx).apply {
                orientation = LinearLayout.HORIZONTAL
                layoutParams = LinearLayout.LayoutParams(-1, -2)
                    .apply { topMargin = ctx.dp(12) }
            }
            sheetSingleRow = LinearLayout(ctx).apply {
                orientation = LinearLayout.HORIZONTAL
                layoutParams = LinearLayout.LayoutParams(-1, -2)
                    .apply { topMargin = ctx.dp(8) }
            }
            content.addView(sheetRows)
            content.addView(sheetStatus)
            content.addView(sheetBar)
            content.addView(sheetBtnRow)
            content.addView(sheetSingleRow)
            refreshDl()
            my.id.nurqalam.app.presentation.components.NoorSheet(
                ctx, "Versi Murottal",
                "Pilih qari. Download hanya bila mau offline.")
                .add(content)
                .onDismiss {
                    sheetRows = null; sheetStatus = null; sheetBar = null
                    sheetBtnRow = null; sheetSingleRow = null
                }
                .show()
        }
        refreshDl()
        lifecycleScope.launch {
            while (isAdded) { delay(1200); refreshDl() }
        }

        val search = NoorSearchField(ctx, "Cari surah…")
        root.addView(search)
        root.addView(ctx.sectionHeader("Semua Surah", "Ketuk untuk memutar surah utuh"))
        val listBox = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
        root.addView(listBox)
        repeat(5) { listBox.addView(ctx.skeleton(64)) }

        // ── Sticky player bawah ──────────────────────────────────────────
        val frame = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(ctx.color(R.color.bg))
            addView(scrollView, LinearLayout.LayoutParams(-1, 0, 1f))
        }
        lateinit var barTitle: TextView
        lateinit var barSub: TextView
        lateinit var playIcon: ImageView
        fun roundBtn(iconRes: Int, size: Int, gold: Boolean, desc: String,
                     onTap: () -> Unit): android.widget.FrameLayout =
            android.widget.FrameLayout(ctx).apply {
                setBackgroundResource(
                    if (gold) R.drawable.bg_circle_accent else R.drawable.bg_circle
                )
                isClickable = true; pressScale(); contentDescription = desc
                layoutParams = LinearLayout.LayoutParams(ctx.dp(size), ctx.dp(size))
                val icon = ImageView(ctx).apply {
                    setImageResource(iconRes)
                    setColorFilter(ctx.color(if (gold) R.color.on_accent else R.color.text))
                    layoutParams = android.widget.FrameLayout.LayoutParams(
                        ctx.dp(size / 2), ctx.dp(size / 2), Gravity.CENTER
                    )
                }
                if (gold) playIcon = icon
                addView(icon)
                setOnClickListener { onTap() }
            }
        val playerBar = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            transitionName = "radio_player"
            isClickable = true; isFocusable = true
            contentDescription = "Buka player Radio Murottal"
            background = android.graphics.drawable.GradientDrawable(
                android.graphics.drawable.GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(NoorTheme.withAlpha(NoorTheme.current.surface2, 0xE6), NoorTheme.withAlpha(NoorTheme.current.surface, 0xD9))
            ).apply {
                cornerRadius = ctx.dp(24).toFloat()
                setStroke(maxOf(1, ctx.dp(1)), NoorTheme.withAlpha(NoorTheme.current.accent, 0x8C))
            }
            elevation = ctx.dp(10).toFloat()
            setPadding(ctx.dp(14), ctx.dp(10), ctx.dp(10), ctx.dp(10))
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply {
                leftMargin = ctx.dp(12); rightMargin = ctx.dp(12)
                topMargin = ctx.dp(8)
                bottomMargin = ctx.dp(76) // reserve di atas bottom nav, tidak menimpa kartu
            }
        }
        playerBar.addView(ImageView(ctx).apply {
            setImageResource(R.drawable.ic_ref_tilawah)
            scaleType = ImageView.ScaleType.FIT_CENTER
            layoutParams = LinearLayout.LayoutParams(ctx.dp(52), ctx.dp(52))
                .apply { rightMargin = ctx.dp(12) }
        })
        playerBar.addView(LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
                .apply { rightMargin = ctx.dp(8) }
            barTitle = TextView(ctx).apply {
                text = "Radio Murottal"; textSize = 15f; maxLines = 1
                ellipsize = android.text.TextUtils.TruncateAt.END
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                setTextColor(ctx.color(R.color.text))
            }
            addView(barTitle)
            barSub = TextView(ctx).apply {
                text = "Pilih surah di daftar"; textSize = 12f; maxLines = 1
                ellipsize = android.text.TextUtils.TruncateAt.END
                setTextColor(ctx.color(R.color.muted))
                layoutParams = LinearLayout.LayoutParams(-1, -2)
                    .apply { topMargin = ctx.dp(2) }
            }
            addView(barSub)
        })
        playerBar.addView(roundBtn(R.drawable.ic_lucide_chevron_left, 44, false,
            "Surah sebelumnya") {
            my.id.nurqalam.app.data.RadioService.send(
                ctx, my.id.nurqalam.app.data.RadioService.ACTION_PREV)
        })
        playerBar.addView(roundBtn(R.drawable.ic_lucide_play, 54, true,
            "Putar atau jeda") {
            if (my.id.nurqalam.app.data.RadioState.active)
                my.id.nurqalam.app.data.RadioService.send(
                    ctx, my.id.nurqalam.app.data.RadioService.ACTION_TOGGLE)
            else my.id.nurqalam.app.data.RadioService.playSurah(ctx, 1)
        }.apply {
            (layoutParams as LinearLayout.LayoutParams).apply {
                leftMargin = ctx.dp(6); rightMargin = ctx.dp(6)
            }
        })
        playerBar.addView(roundBtn(R.drawable.ic_lucide_chevron_right, 44, false,
            "Surah berikutnya") {
            my.id.nurqalam.app.data.RadioService.send(
                ctx, my.id.nurqalam.app.data.RadioService.ACTION_NEXT)
        })
        playerBar.setOnClickListener {
            val act = requireActivity() as MainActivity
            // Sembunyikan nav dulu + relayout, baru transisi: tinggi
            // container tidak berubah di tengah shared element.
            playerBar.animate().cancel()
            playerBar.scaleX = 1f; playerBar.scaleY = 1f
            act.setBottomNavVisible(false, instant = true)
            playerBar.post {
                act.pushShared(RadioPlayerFragment(), playerBar, "radio_player")
            }
        }
        frame.addView(playerBar)
        playerBar.alpha = 0f
        playerBar.translationY = ctx.dp(90).toFloat()
        playerBar.animate().alpha(1f).translationY(0f).setDuration(480)
            .setStartDelay(120)
            .setInterpolator(android.view.animation.OvershootInterpolator(1.1f))
            .start()

        // Daftar 114 surah
        val rowViews = mutableMapOf<Int, LinearLayout>()
        lifecycleScope.launch {
            val surahs = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                runCatching { Repository(ctx).surahList() }.getOrDefault(emptyList())
            }
            val indeks = surahs.map { "${it.latin} ${it.arti}".lowercase() }
            var generasi = 0
            fun render(filter: String) {
                val gen = ++generasi
                lifecycleScope.launch {
                    val shown = withContext(Dispatchers.Default) {
                        val q = filter.trim().lowercase()
                        if (q.isBlank()) surahs
                        else surahs.indices.filter { indeks[it].contains(q) }
                            .map { surahs[it] }
                    }
                    if (gen != generasi || !isAdded) return@launch
                    listBox.clear(); rowViews.clear()
                    shown.forEachIndexed { i, s ->
                    if (i > 0) listBox.addView(ctx.hairline())
                    val row = LinearLayout(ctx).apply {
                        orientation = LinearLayout.HORIZONTAL
                        gravity = Gravity.CENTER_VERTICAL
                        setPadding(ctx.dp(6), ctx.dp(12), ctx.dp(6), ctx.dp(12))
                        isClickable = true; pressScale()
                        contentDescription = "Putar ${s.latin}"
                        setOnClickListener {
                            my.id.nurqalam.app.data.RadioService.playSurah(ctx, s.nomor)
                        }
                        addView(android.widget.FrameLayout(ctx).apply {
                            layoutParams = LinearLayout.LayoutParams(ctx.dp(46), ctx.dp(46))
                                .apply { rightMargin = ctx.dp(12) }
                            addView(RosetteView(ctx).apply {
                                layoutParams = android.widget.FrameLayout.LayoutParams(
                                    ctx.dp(44), ctx.dp(44), Gravity.CENTER)
                            })
                            addView(TextView(ctx).apply {
                                text = "${s.nomor}"; textSize = 14f
                                gravity = Gravity.CENTER; fontFeatureSettings = "tnum"
                                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                                setTextColor(ctx.color(R.color.accent))
                                layoutParams = android.widget.FrameLayout.LayoutParams(
                                    -1, -1, Gravity.CENTER)
                            })
                        })
                        addView(LinearLayout(ctx).apply {
                            orientation = LinearLayout.VERTICAL
                            layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
                            addView(TextView(ctx).apply {
                                text = s.latin; textSize = 17f
                                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                                setTextColor(ctx.color(R.color.text))
                            })
                            addView(TextView(ctx).apply {
                                text = "${s.arti} • ${s.ayat} ayat"
                                textSize = 13f; setTextColor(ctx.color(R.color.muted))
                                layoutParams = LinearLayout.LayoutParams(-1, -2)
                                    .apply { topMargin = ctx.dp(2) }
                            })
                        })
                        addView(TextView(ctx).apply {
                            text = s.nama
                            textSize = ReadingSettings.scaledArab(ctx, 22f)
                            typeface = ReadingSettings.typeface(ctx)
                            setLineSpacing(0f, ReadingSettings.lineHeight(ctx))
                            setTextColor(ctx.color(R.color.text))
                            layoutParams = LinearLayout.LayoutParams(-2, -2)
                                .apply { rightMargin = ctx.dp(10) }
                        })
                        addView(ImageView(ctx).apply {
                            setImageResource(R.drawable.ic_lucide_play)
                            setColorFilter(ctx.color(R.color.accent))
                            layoutParams = LinearLayout.LayoutParams(ctx.dp(22), ctx.dp(22))
                        })
                    }
                    rowViews[s.nomor] = row
                    listBox.addView(row)
                    if (i % 16 == 15) delay(16)
                    }
                    if (shown.isEmpty()) listBox.addView(ctx.sub(
                        if (surahs.isEmpty()) "Data Qur'an belum terunduh, buka menu Qur'an dulu."
                        else "Tidak ada surah cocok."))
                }
            }
            render("")
            var debounce: Job? = null
            search.onTextChanged = { teks ->
                debounce?.cancel()
                debounce = lifecycleScope.launch {
                    delay(200)
                    if (isAdded) render(teks)
                }
            }
        }

        // Sinkron UI dengan keadaan service + animasi equalizer
        lifecycleScope.launch {
            var tick = 0
            while (isAdded) {
                val st = my.id.nurqalam.app.data.RadioState
                if (st.active) {
                    heroTitle.text = st.surahLatin
                    barTitle.text = heroTitle.text
                    val sub = when {
                        st.error != null -> st.error!!
                        st.loading -> "Memuat audio…"
                        st.playing -> "${st.qari} • memutar di latar"
                        else -> "${st.qari} • jeda"
                    }
                    heroSub.text = sub; barSub.text = sub
                }
                val iconRes = if (st.playing) R.drawable.ic_lucide_pause
                    else R.drawable.ic_lucide_play
                if (playIcon.tag != iconRes) {
                    playIcon.tag = iconRes
                    playIcon.setImageResource(iconRes)
                    playIcon.scaleX = 0.6f; playIcon.scaleY = 0.6f
                    playIcon.animate().scaleX(1f).scaleY(1f).setDuration(240)
                        .setInterpolator(
                            android.view.animation.OvershootInterpolator(2.2f))
                        .start()
                }
                eqBars.forEachIndexed { i, bar ->
                    val target = if (st.playing)
                        0.3f + 0.7f * kotlin.math.abs(
                            kotlin.math.sin((tick + i * 2) * 0.55).toFloat())
                    else 0.25f
                    bar.animate().scaleY(target).setDuration(220).start()
                }
                rowViews.forEach { (nomor, row) ->
                    row.setBackgroundColor(
                        if (nomor == st.surahNomor && st.active)
                            ctx.color(R.color.accent_soft)
                        else android.graphics.Color.TRANSPARENT
                    )
                }
                tick++
                kotlinx.coroutines.delay(240)
            }
        }
        // Ruang bawah daftar: surah terakhir tidak tertutup mini player + bottom nav
        root.addView(View(ctx).apply {
            layoutParams = LinearLayout.LayoutParams(-1, ctx.dp(170))
        })
        return frame
    }
}

class BookmarkFragment : Fragment() {
    private var rerenderBookmark: () -> Unit = {}
    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        val (view, root) = scrollRoot(inflater, container)
        val ctx = requireContext(); val act = requireActivity() as MainActivity
        val repo = Repository(ctx)
        root.addView(ctx.backBar("KEMBALI",
            { parentFragmentManager.popBackStack() }) {
            ReadingSettings.showSheet(ctx, "bookmark") { rerenderBookmark() }
        })
        root.addView(ctx.pageHeader("NurQalam", "Bookmark Ayat", null, R.drawable.ic3d3_bookmark))
        var gridMode = ctx.viewModeGrid("bookmark")
        val box = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
        root.addView(NoorViewModeToggle(ctx, "bookmark") { g ->
            gridMode = g; rerenderBookmark(); box.animateLayoutSwap()
        })
        root.addView(box)
        fun render() {
            box.clear()
            val items = repo.bookmarkKeys().filter { it.isNotBlank() }
            box.addView(ctx.sectionHeader("Tersimpan", "${items.size} ayat"))
            if (items.isEmpty()) {
                val empty = ctx.card()
                empty.addView(ctx.title("Belum ada bookmark", 17f))
                empty.addView(ctx.sub(
                    "Ketuk ikon bookmark pada ayat di halaman surah, " +
                        "ayatnya muncul di sini lengkap dengan preview."))
                box.addView(empty)
                return
            }
            // Preview ayat dimuat background dari cache Qur'an offline.
            lifecycleScope.launch {
                val previews = withContext(Dispatchers.IO) {
                    items.map { item ->
                        val p = item.split(":")
                        val ayat = if (p.size >= 3)
                            repo.ayatSatu(p[0].toIntOrNull() ?: 0,
                                p[1].toIntOrNull() ?: 0) else null
                        item to ayat
                    }
                }
                if (!isAdded) return@launch
                val cards = mutableListOf<View>()
                previews.forEachIndexed { idx, (item, ayat) ->
                    val p = item.split(":")
                    if (p.size < 3) return@forEachIndexed
                    val surahNo = p[0].toIntOrNull() ?: return@forEachIndexed
                    val ayatNo = p[1].toIntOrNull() ?: return@forEachIndexed
                    val card = ctx.card().apply {
                        isClickable = true; pressScale()
                        setOnClickListener {
                            act.pushShared(SurahFragment.newInstance(surahNo, ayatNo), this, "content_detail")
                        }
                    }
                    card.addView(LinearLayout(ctx).apply {
                        orientation = LinearLayout.HORIZONTAL
                        gravity = Gravity.CENTER_VERTICAL
                        addView(TextView(ctx).apply {
                            text = "${p[2]} • $surahNo : $ayatNo"; textSize = 12f
                            letterSpacing = 0.06f
                            typeface = Typeface.create(
                                "sans-serif-medium", Typeface.NORMAL)
                            setTextColor(ctx.color(R.color.accent))
                            setBackgroundResource(R.drawable.bg_chip_pill)
                            setPadding(ctx.dp(12), ctx.dp(5), ctx.dp(12), ctx.dp(5))
                        })
                        addView(View(ctx).apply {
                            layoutParams = LinearLayout.LayoutParams(0, 1, 1f)
                        })
                        addView(FrameLayout(ctx).apply {
                            setBackgroundResource(R.drawable.bg_circle)
                            isClickable = true; pressScale()
                            contentDescription = "Hapus bookmark"
                            layoutParams = LinearLayout.LayoutParams(
                                ctx.dp(38), ctx.dp(38))
                            addView(ImageView(ctx).apply {
                                setImageResource(R.drawable.ic_lucide_x)
                                setColorFilter(ctx.color(R.color.muted))
                                layoutParams = FrameLayout.LayoutParams(
                                    ctx.dp(17), ctx.dp(17), Gravity.CENTER)
                            })
                            setOnClickListener {
                                lifecycleScope.launch(Dispatchers.IO) {
                                    repo.removeBookmark(item)
                                }
                                if (gridMode) {
                                    card.animate().alpha(0f).scaleX(0.92f)
                                        .scaleY(0.92f).setDuration(220)
                                        .withEndAction { render() }.start()
                                } else box.flipRemove(card) {
                                    if (box.childCount <= 1) render()
                                }
                            }
                        })
                    })
                    if (ayat != null) {
                        card.addView(TextView(ctx).apply {
                            text = if (ReadingSettings.tajwid(ctx))
                                ReadingSettings.tajwidColorize(ctx, ayat.arab)
                            else ayat.arab
                            textSize = ReadingSettings.scaledArab(ctx, 24f)
                            gravity = Gravity.END
                            typeface = ReadingSettings.typeface(ctx)
                            setLineSpacing(0f, ReadingSettings.lineHeight(ctx))
                            maxLines = 2
                            ellipsize = android.text.TextUtils.TruncateAt.END
                            setTextColor(ctx.color(R.color.text))
                            layoutParams = LinearLayout.LayoutParams(-1, -2)
                                .apply { topMargin = ctx.dp(12) }
                        })
                        card.addView(ctx.ornament())
                        if (ReadingSettings.showArti(ctx)) card.addView(TextView(ctx).apply {
                            text = ayat.arti
                            textSize = ReadingSettings.scaledArti(ctx, 14.5f)
                            setLineSpacing(0f, ReadingSettings.lineHeight(ctx))
                            maxLines = 3
                            ellipsize = android.text.TextUtils.TruncateAt.END
                            setTextColor(ctx.color(R.color.muted))
                        })
                    }
                    card.alpha = 0f; card.translationY = ctx.dp(16).toFloat()
                    card.animate().alpha(1f).translationY(0f)
                        .setStartDelay(60L * idx).setDuration(360)
                        .setInterpolator(
                            android.view.animation.DecelerateInterpolator())
                        .start()
                    cards += card
                }
                if (gridMode) box.addGridRows(cards, columns = 2)
                else cards.forEach { box.addView(it) }
            }
        }
        rerenderBookmark = { render() }
        render()
        root.addView(View(ctx).apply {
            layoutParams = LinearLayout.LayoutParams(-1, ctx.dp(110))
        })
        return view
    }
}

class CariAyatFragment : Fragment() {
    private val vm: CariAyatViewModel by viewModels()
    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        val (view, root) = scrollRoot(inflater, container)
        val ctx = requireContext(); val act = requireActivity() as MainActivity
        root.addView(ctx.backBar("KEMBALI", { parentFragmentManager.popBackStack() }))
        root.addView(ctx.pageHeader("NurQalam", "Cari Ayat", null, R.drawable.ic3d3_cari_ayat))
        
        val input = NoorSearchField(ctx, "Kata kunci, mis. sabar")
        root.addView(input)
        root.addView(NoorButton(ctx, "Cari") { vm.cari(input.text.trim()) })
        val box = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }; root.addView(box)
        lifecycleScope.launch {
            vm.state.collect { state ->
                box.clear()
                when (state) {
                    is UiState.Loading -> { act.loading(true); repeat(3) { box.addView(ctx.skeleton(80)) } }
                    is UiState.Error -> { act.loading(false); box.addView(ctx.sub("Gagal: ${state.message}")) }
                    is UiState.Success -> {
                        act.loading(false)
                        if (state.data.isEmpty()) box.addView(ctx.sub("Ketik kata kunci lalu ketuk Cari."))
                        state.data.forEach { hit ->
                            val card = ctx.card().apply { isClickable = true
                                setOnClickListener { act.push(SurahFragment.newInstance(hit.surah, hit.ayat)) } }
                            card.addView(ctx.title("${hit.nama} ${hit.surah}:${hit.ayat}", 16f))
                            card.addView(TextView(ctx).apply { text = hit.teks; textSize = 15f
                                setTextColor(ContextCompat.getColor(ctx, R.color.muted)); setLineSpacing(0f, 1.32f) })
                            box.addView(card)
                        }
                    }
                }
            }
        }
        return view
    }
}

class AsmaFragment : Fragment() {
    private var rerenderAsma: () -> Unit = {}
    private val vm: AsmaViewModel by viewModels()
    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        val (view, root) = scrollRoot(inflater, container)
        val ctx = requireContext(); val act = requireActivity() as MainActivity
        val repo = Repository(ctx)
        root.addView(ctx.backBar("KEMBALI",
            { parentFragmentManager.popBackStack() }) {
            ReadingSettings.showSheet(ctx, "Asmaul Husna") { rerenderAsma() }
        })
        root.addView(ctx.pageHeader("NurQalam", "Asmaul Husna", null, R.drawable.ic3d3_asma))
        // Hero nama terpilih, ketuk grid untuk ganti
        val hero = ctx.card().ornamentEdges(0.55f).silhouetteFoot(62, 0.5f)
        val heroArab = TextView(ctx).apply {
            textSize = ReadingSettings.scaledArab(ctx, 52f)
            gravity = Gravity.CENTER
            typeface = ReadingSettings.typeface(ctx)
            setLineSpacing(0f, ReadingSettings.lineHeight(ctx))
            setTextColor(ctx.color(R.color.text))
        }
        val heroLatin = TextView(ctx).apply {
            textSize = ReadingSettings.scaledLatin(ctx, 19f)
            gravity = Gravity.CENTER
            visibility = if (ReadingSettings.showLatin(ctx))
                View.VISIBLE else View.GONE
            setLineSpacing(0f, ReadingSettings.lineHeight(ctx))
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            setTextColor(ctx.color(R.color.text))
        }
        val heroArti = TextView(ctx).apply {
            textSize = ReadingSettings.scaledArti(ctx, 14f)
            gravity = Gravity.CENTER
            visibility = if (ReadingSettings.showArti(ctx))
                View.VISIBLE else View.GONE
            setLineSpacing(0f, ReadingSettings.lineHeight(ctx))
            setTextColor(ctx.color(R.color.muted))
            layoutParams = LinearLayout.LayoutParams(-1, -2)
                .apply { topMargin = ctx.dp(4) }
        }
        val heroCount = TextView(ctx).apply {
            textSize = 12.5f; gravity = Gravity.CENTER
            fontFeatureSettings = "tnum"
            setTextColor(ctx.color(R.color.accent))
            layoutParams = LinearLayout.LayoutParams(-1, -2)
                .apply { topMargin = ctx.dp(10) }
        }
        hero.addView(ctx.eyebrow("99 Nama Allah • Offline").apply {
            gravity = Gravity.CENTER
        })
        hero.addView(heroArab); hero.addView(heroLatin)
        hero.addView(heroArti); hero.addView(heroCount)
        root.addView(hero); hero.riseIn()
        val search = NoorSearchField(ctx, "Cari nama, mis. Rahman…")
        root.addView(search)
        var gridMode = ctx.viewModeGrid("asma", defaultGrid = true)
        val box = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
        root.addView(NoorViewModeToggle(ctx, "asma", defaultGrid = true) { g ->
            gridMode = g; rerenderAsma(); box.animateLayoutSwap()
        })
        root.addView(box)
        root.addView(View(ctx).apply {
            layoutParams = LinearLayout.LayoutParams(-1, ctx.dp(110))
        })
        var semua: List<Asma> = emptyList()
        var terpilih: Asma? = null
        fun hafalCount() = semua.count { repo.trackerGet("asma_${it.nomor}") }
        fun setTerpilih(a: Asma, animate: Boolean = true) {
            terpilih = a
            heroArab.text = if (ReadingSettings.tajwid(ctx))
                ReadingSettings.tajwidColorize(ctx, a.arab) else a.arab
            heroArab.textSize = ReadingSettings.scaledArab(ctx, 52f)
            heroArab.typeface = ReadingSettings.typeface(ctx)
            heroArab.setLineSpacing(0f, ReadingSettings.lineHeight(ctx))
            heroLatin.text = "${a.nomor}. ${a.latin}"
            heroLatin.textSize = ReadingSettings.scaledLatin(ctx, 19f)
            heroLatin.visibility = if (ReadingSettings.showLatin(ctx))
                View.VISIBLE else View.GONE
            heroArti.text = a.arti
            heroArti.textSize = ReadingSettings.scaledArti(ctx, 14f)
            heroArti.visibility = if (ReadingSettings.showArti(ctx))
                View.VISIBLE else View.GONE
            heroCount.text = "${hafalCount()} dari 99 ditandai hafal • " +
                "ketuk lama nama untuk tandai"
            if (animate) listOf(heroArab, heroLatin, heroArti)
                .forEachIndexed { i, v ->
                    v.alpha = 0f; v.translationY = ctx.dp(12).toFloat()
                    v.animate().alpha(1f).translationY(0f)
                        .setDuration(340).setStartDelay(60L * i).start()
                }
        }
        var renderJob: kotlinx.coroutines.Job? = null
        fun renderGrid(query: String) {
            renderJob?.cancel()
            renderJob = lifecycleScope.launch {
                box.clear()
                val q = query.trim().lowercase()
                val list = if (q.isBlank()) semua else semua.filter {
                    it.latin.lowercase().contains(q) ||
                        it.arti.lowercase().contains(q) ||
                        it.nomor.toString() == q
                }
                if (list.isEmpty()) {
                    box.addView(ctx.sub("Tidak ada nama cocok."))
                    return@launch
                }
                val columns = if (gridMode) 3 else 1
                var row: LinearLayout? = null
                list.forEachIndexed { i, asma ->
                    if (i % columns == 0) {
                        row = LinearLayout(ctx).apply {
                            orientation = LinearLayout.HORIZONTAL
                        }
                        box.addView(row)
                        if (i > 0) kotlinx.coroutines.delay(16)
                    }
                    val hafal = repo.trackerGet("asma_${asma.nomor}")
                    val cell = ctx.card().apply {
                        layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
                            .apply { setMargins(ctx.dp(4), ctx.dp(4),
                                ctx.dp(4), ctx.dp(4)); bottomMargin = ctx.dp(4) }
                        gravity = Gravity.CENTER_HORIZONTAL
                        isClickable = true; pressScale()
                        if (asma == terpilih) {
                            strokeColor = ctx.color(R.color.accent)
                            strokeWidth = ctx.dp(2)
                        }
                        setOnClickListener {
                            // Partial update: hanya hero + sel ini yang berubah.
                            setTerpilih(asma)
                            act.pushShared(
                                ContentDetailFragment.newInstance(
                                    "${asma.nomor}. ${asma.latin}",
                                    asma.arab, asma.arti, "Asmaul Husna"),
                                this, "content_detail")
                        }
                        setOnLongClickListener {
                            repo.trackerSet("asma_${asma.nomor}", !hafal)
                            root.snack(
                                if (!hafal) "${asma.latin} ditandai hafal"
                                else "Tanda hafal ${asma.latin} dilepas")
                            setTerpilih(asma, animate = false)
                            // Hanya sel ini yang beranimasi, grid tidak reload.
                            animate().scaleX(1.06f).scaleY(1.06f)
                                .setDuration(140).withEndAction {
                                    animate().scaleX(1f).scaleY(1f)
                                        .setDuration(180).start()
                                }.start()
                            true
                        }
                    }
                    cell.addView(TextView(ctx).apply {
                        text = if (hafal) "${asma.nomor} ✓" else "${asma.nomor}"
                        textSize = 11.5f; gravity = Gravity.CENTER
                        fontFeatureSettings = "tnum"
                        setTextColor(ctx.color(
                            if (hafal) R.color.green else R.color.accent))
                    })
                    cell.addView(TextView(ctx).apply {
                        text = if (ReadingSettings.tajwid(ctx))
                            ReadingSettings.tajwidColorize(ctx, asma.arab)
                        else asma.arab
                        textSize = ReadingSettings.scaledArab(ctx, 25f)
                        gravity = Gravity.CENTER
                        typeface = ReadingSettings.typeface(ctx)
                        setLineSpacing(0f, ReadingSettings.lineHeight(ctx))
                        maxLines = 1
                        ellipsize = android.text.TextUtils.TruncateAt.END
                        setTextColor(ctx.color(R.color.text))
                    })
                    if (ReadingSettings.showLatin(ctx)) cell.addView(TextView(ctx).apply {
                        text = asma.latin
                        textSize = ReadingSettings.scaledLatin(ctx, 12.5f)
                        gravity = Gravity.CENTER; maxLines = 1
                        ellipsize = android.text.TextUtils.TruncateAt.END
                        typeface = Typeface.create(
                            "sans-serif-medium", Typeface.NORMAL)
                        setTextColor(ctx.color(R.color.text))
                    })
                    if (ReadingSettings.showArti(ctx)) cell.addView(TextView(ctx).apply {
                        text = asma.arti
                        textSize = ReadingSettings.scaledArti(ctx, 10.5f)
                        gravity = Gravity.CENTER; maxLines = 2
                        ellipsize = android.text.TextUtils.TruncateAt.END
                        setLineSpacing(0f, 1.35f)
                        setTextColor(ctx.color(R.color.muted))
                        layoutParams = LinearLayout.LayoutParams(-1, -2)
                            .apply { topMargin = ctx.dp(3) }
                    })
                    row?.addView(cell)
                }
                // Baris terakhir dilengkapi spacer agar lebar sama
                val sisa = list.size % columns
                if (sisa != 0) repeat(columns - sisa) {
                    row?.addView(View(ctx).apply {
                        layoutParams = LinearLayout.LayoutParams(0, 1, 1f)
                            .apply { setMargins(ctx.dp(4), 0, ctx.dp(4), 0) }
                    })
                }
            }
        }
        var debounce: kotlinx.coroutines.Job? = null
        search.onTextChanged = { teks ->
            debounce?.cancel()
            debounce = lifecycleScope.launch {
                kotlinx.coroutines.delay(250)
                if (isAdded) renderGrid(teks)
            }
        }
        rerenderAsma = {
            terpilih?.let { setTerpilih(it, animate = false) }
            renderGrid(search.text)
        }
        vm.load()
        lifecycleScope.launch { vm.state.collect { state ->
            when (state) {
                is UiState.Loading -> {
                    act.loading(true); box.clear()
                    repeat(4) { box.addView(ctx.skeleton(90)) }
                }
                is UiState.Error -> {
                    act.loading(false); box.clear()
                    box.addView(ctx.sub(state.message))
                }
                is UiState.Success -> {
                    act.loading(false)
                    semua = state.data
                    if (terpilih == null && semua.isNotEmpty())
                        setTerpilih(semua.first(), animate = false)
                    renderGrid(search.text)
                }
            }
        } }
        return view
    }
}

class KalenderFragment : Fragment() {
    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View {
        val (view, root) = scrollRoot(inflater, container)
        val ctx = requireContext()
        root.addView(ctx.sceneHeader(
            R.drawable.scene_mosque, "NurQalam", "Kalender Hijriah",
            "Lihat tanggal Hijriah dengan mudah", heightDp = 272,
            pillEyebrow = true,
            topBar = ctx.backBar("KEMBALI", { parentFragmentManager.popBackStack() })
        ))
        // Umalqura akurat (HijrahDate), offline, interaktif:
        // geser bulan prev/next animasi, ketuk tanggal lihat detail.
        val bulanNama = listOf(
            "Muharram", "Safar", "Rabiul Awal", "Rabiul Akhir",
            "Jumadil Awal", "Jumadil Akhir", "Rajab", "Syaban",
            "Ramadhan", "Syawal", "Dzulqaidah", "Dzulhijjah"
        )
        val hariNama = listOf("Sen", "Sel", "Rab", "Kam", "Jum", "Sab", "Min")
        val peristiwa: Map<Pair<Int, Int>, String> = mapOf(
            (1 to 1) to "Tahun Baru Hijriah",
            (1 to 10) to "Hari Asyura",
            (3 to 12) to "Maulid Nabi Muhammad ﷺ",
            (7 to 27) to "Isra Mi'raj",
            (8 to 15) to "Nisfu Syaban",
            (9 to 1) to "Awal Ramadhan",
            (9 to 17) to "Nuzulul Qur'an",
            (10 to 1) to "Idul Fitri",
            (12 to 9) to "Hari Arafah",
            (12 to 10) to "Idul Adha"
        )
        val hariIni = java.time.chrono.HijrahDate.now()
        var tampil = hariIni.with(java.time.temporal.ChronoField.DAY_OF_MONTH, 1) as java.time.chrono.HijrahDate
        var terpilih: java.time.chrono.HijrahDate = hariIni

        val hero = ctx.card().ornamentEdges(0.6f)
        val heroTanggal = TextView(ctx).apply {
            textSize = 36f; gravity = Gravity.CENTER
            fontFeatureSettings = "tnum"; includeFontPadding = false
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            setTextColor(ctx.color(R.color.text))
        }
        hero.addView(LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(-1, -2)
                .apply { bottomMargin = ctx.dp(8) }
            addView(ImageView(ctx).apply {
                setImageResource(R.drawable.ic_gold_calendar)
                setColorFilter(ctx.color(R.color.accent))
                layoutParams = LinearLayout.LayoutParams(ctx.dp(20), ctx.dp(20))
                    .apply { rightMargin = ctx.dp(9) }
            })
            addView(TextView(ctx).apply {
                text = "HARI INI"; textSize = 13f; letterSpacing = 0.16f
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                setTextColor(ctx.color(R.color.accent))
            })
        })
        hero.addView(heroTanggal)
        val heroSub = TextView(ctx).apply {
            textSize = 14f; gravity = Gravity.CENTER
            setTextColor(ctx.color(R.color.muted))
            layoutParams = LinearLayout.LayoutParams(-1, -2)
                .apply { topMargin = ctx.dp(4) }
        }
        hero.addView(ctx.goldDivider())
        hero.addView(heroSub)
        root.addView(hero)
        hero.riseIn()
        fun fmtGreg(d: java.time.chrono.HijrahDate): String {
            val g = java.time.LocalDate.from(d)
            val namaBulan = listOf(
                "Januari", "Februari", "Maret", "April", "Mei", "Juni",
                "Juli", "Agustus", "September", "Oktober", "November",
                "Desember"
            )
            val namaHari = listOf(
                "Senin", "Selasa", "Rabu", "Kamis", "Jumat", "Sabtu", "Minggu"
            )
            return "${namaHari[g.dayOfWeek.value - 1]}, ${g.dayOfMonth} " +
                "${namaBulan[g.monthValue - 1]} ${g.year}"
        }
        fun hijriLabel(d: java.time.chrono.HijrahDate) =
            "${d.get(java.time.temporal.ChronoField.DAY_OF_MONTH)} " +
                "${bulanNama[d.get(java.time.temporal.ChronoField.MONTH_OF_YEAR) - 1]} " +
                "${d.get(java.time.temporal.ChronoField.YEAR)} H"
        heroTanggal.text = hijriLabel(hariIni)
        heroSub.text = fmtGreg(hariIni)

        // Navigasi bulan
        val nav = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(-1, -2)
                .apply { topMargin = ctx.dp(6); bottomMargin = ctx.dp(10) }
        }
        fun navBtn(icon: Int, desc: String, aksi: () -> Unit) =
            android.widget.FrameLayout(ctx).apply {
                setBackgroundResource(R.drawable.bg_glass_circle)
                isClickable = true; pressScale(); contentDescription = desc
                elevation = ctx.dp(5).toFloat()
                layoutParams = LinearLayout.LayoutParams(ctx.dp(52), ctx.dp(52))
                addView(ImageView(ctx).apply {
                    setImageResource(icon)
                    setColorFilter(ctx.color(R.color.text))
                    layoutParams = android.widget.FrameLayout.LayoutParams(
                        ctx.dp(20), ctx.dp(20), Gravity.CENTER)
                })
                setOnClickListener { aksi() }
            }
        val judulBulan = TextView(ctx).apply {
            textSize = 17f; gravity = Gravity.CENTER
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            setTextColor(ctx.color(R.color.text))
            background = android.graphics.drawable.GradientDrawable(
                android.graphics.drawable.GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(NoorTheme.withAlpha(NoorTheme.current.surface2, 0xE6), NoorTheme.withAlpha(NoorTheme.current.surface, 0xD9))
            ).apply {
                cornerRadius = ctx.dp(999).toFloat()
                setStroke(maxOf(1, ctx.dp(1)), NoorTheme.withAlpha(NoorTheme.current.accent, 0x8C))
            }
            elevation = ctx.dp(5).toFloat()
            setPadding(ctx.dp(16), ctx.dp(13), ctx.dp(16), ctx.dp(13))
            layoutParams = LinearLayout.LayoutParams(0, -2, 1f).apply {
                leftMargin = ctx.dp(14); rightMargin = ctx.dp(14)
            }
        }
        val gridBox = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
        }
        val detail = ctx.card()
        // Sel tanggal: lingkaran 44dp di tengah sel (bukan oval selebar sel)
        data class Sel(
            val circle: View, val label: TextView, val dot: View?,
            val adaPeristiwa: Boolean
        )
        val selMap = mutableMapOf<java.time.chrono.HijrahDate, Sel>()
        fun paintSel(tanggal: java.time.chrono.HijrahDate, pop: Boolean = false) {
            val sel = selMap[tanggal] ?: return
            val isSel = tanggal == terpilih
            val isToday = tanggal == hariIni
            val lewat = tanggal.isBefore(hariIni)
            sel.circle.background = when {
                isToday -> android.graphics.drawable.GradientDrawable(
                    android.graphics.drawable.GradientDrawable.Orientation.TOP_BOTTOM,
                    intArrayOf(NoorTheme.current.accentLight, NoorTheme.current.accentDark)
                ).apply {
                    cornerRadius = ctx.dp(14).toFloat()
                    setStroke(maxOf(1, ctx.dp(1)), NoorTheme.current.accentLight)
                }
                isSel -> ctx.noorBg(NoorTheme.withAlpha(NoorTheme.current.surface, 0x33), 14, NoorTheme.current.accent, 2)
                else -> ctx.noorBg(NoorTheme.withAlpha(NoorTheme.current.surface, 0xB3), 14, NoorTheme.withAlpha(NoorTheme.current.accent, 0x33))
            }
            sel.circle.elevation = if (isToday) ctx.dp(6).toFloat() else 0f
            sel.label.setTextColor(
                if (isToday) NoorTheme.current.onAccent else ctx.color(R.color.text))
            sel.dot?.background = ctx.noorBg(
                when {
                    sel.adaPeristiwa && !isToday -> R.color.accent
                    lewat && !isToday -> NoorTheme.current.muted
                    else -> android.graphics.Color.TRANSPARENT
                }, 999)
            if (pop) {
                sel.circle.scaleX = 0.8f; sel.circle.scaleY = 0.8f
                sel.circle.animate().scaleX(1f).scaleY(1f).setDuration(340)
                    .setInterpolator(
                        android.view.animation.OvershootInterpolator(2.4f))
                    .start()
            }
        }
        fun buildDetail() {
            detail.inner.clear()
            detail.addView(ctx.eyebrow(
                if (terpilih == hariIni) "Hari Ini" else "Tanggal Terpilih"))
            detail.addView(ctx.title(hijriLabel(terpilih), 22f))
            detail.addView(ctx.sub(fmtGreg(terpilih)))
            val pm = terpilih.get(java.time.temporal.ChronoField.MONTH_OF_YEAR)
            val pd = terpilih.get(java.time.temporal.ChronoField.DAY_OF_MONTH)
            peristiwa[Pair(pm, pd)]?.let { nama ->
                detail.addView(TextView(ctx).apply {
                    text = nama; textSize = 15f
                    typeface = Typeface.create(
                        "sans-serif-medium", Typeface.NORMAL)
                    setTextColor(ctx.color(R.color.accent))
                })
            }
        }
        fun selectDate(tanggal: java.time.chrono.HijrahDate) {
            if (tanggal == terpilih) return
            val lama = terpilih
            terpilih = tanggal
            paintSel(lama)
            paintSel(tanggal, pop = true)
            // Transisi card detail halus: fade + geser, tanpa rebuild grid
            detail.animate().alpha(0f).translationY(ctx.dp(10).toFloat())
                .setDuration(130)
                .setInterpolator(android.view.animation.AccelerateInterpolator())
                .withEndAction {
                    buildDetail()
                    detail.translationY = -ctx.dp(10).toFloat()
                    detail.animate().alpha(1f).translationY(0f)
                        .setDuration(260)
                        .setInterpolator(
                            android.view.animation.DecelerateInterpolator())
                        .start()
                }.start()
        }
        fun render(arah: Int = 0) {
            val y = tampil.get(java.time.temporal.ChronoField.YEAR)
            val m = tampil.get(java.time.temporal.ChronoField.MONTH_OF_YEAR)
            judulBulan.text = "${bulanNama[m - 1]} $y H"
            gridBox.clear(); selMap.clear()
            val hariIniIdx = java.time.LocalDate.now().dayOfWeek.value - 1
            val tampilBulanIni = y == hariIni.get(java.time.temporal.ChronoField.YEAR) &&
                m == hariIni.get(java.time.temporal.ChronoField.MONTH_OF_YEAR)
            gridBox.addView(LinearLayout(ctx).apply {
                orientation = LinearLayout.HORIZONTAL
                hariNama.forEachIndexed { hi, h ->
                    val aktif = tampilBulanIni && hi == hariIniIdx
                    addView(TextView(ctx).apply {
                        text = h; textSize = 12.5f; gravity = Gravity.CENTER
                        typeface = Typeface.create(
                            "sans-serif-medium", Typeface.NORMAL)
                        setTextColor(if (aktif) NoorTheme.current.onAccent
                            else ctx.color(R.color.text))
                        background = if (aktif)
                            android.graphics.drawable.GradientDrawable(
                                android.graphics.drawable.GradientDrawable.Orientation.TOP_BOTTOM,
                                intArrayOf(NoorTheme.current.accentLight, NoorTheme.current.accentDark)
                            ).apply { cornerRadius = ctx.dp(999).toFloat() }
                        else ctx.noorBg(NoorTheme.withAlpha(NoorTheme.current.surface, 0xB3), 999, NoorTheme.withAlpha(NoorTheme.current.accent, 0x40))
                        setPadding(0, ctx.dp(7), 0, ctx.dp(7))
                        layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
                            .apply {
                                bottomMargin = ctx.dp(10)
                                leftMargin = ctx.dp(3); rightMargin = ctx.dp(3)
                            }
                    })
                }
            })
            val jumlahHari = tampil.lengthOfMonth()
            val offset = java.time.LocalDate.from(tampil).dayOfWeek.value - 1
            var hari = 1
            var minggu = 0
            while (hari <= jumlahHari) {
                val row = LinearLayout(ctx).apply {
                    orientation = LinearLayout.HORIZONTAL
                }
                for (kolom in 0..6) {
                    val cell = android.widget.FrameLayout(ctx).apply {
                        layoutParams = LinearLayout.LayoutParams(0, ctx.dp(54), 1f)
                    }
                    val nomorHari = if (minggu == 0 && kolom < offset) 0 else hari
                    if (nomorHari in 1..jumlahHari) {
                        val tanggal = tampil.with(
                            java.time.temporal.ChronoField.DAY_OF_MONTH,
                            nomorHari.toLong()) as java.time.chrono.HijrahDate
                        val adaPeristiwa =
                            peristiwa.containsKey(Pair(m, nomorHari))
                        val circle = View(ctx).apply {
                            layoutParams = android.widget.FrameLayout.LayoutParams(
                                -1, ctx.dp(46), Gravity.CENTER).apply {
                                leftMargin = ctx.dp(3); rightMargin = ctx.dp(3)
                            }
                        }
                        cell.addView(circle)
                        val label = TextView(ctx).apply {
                            text = "$nomorHari"; textSize = 16f
                            gravity = Gravity.CENTER
                            fontFeatureSettings = "tnum"
                            includeFontPadding = false
                            typeface = Typeface.create(
                                "sans-serif-medium", Typeface.NORMAL)
                            layoutParams = android.widget.FrameLayout.LayoutParams(
                                -1, ctx.dp(46), Gravity.CENTER)
                        }
                        cell.addView(label)
                        val dot = View(ctx).apply {
                            layoutParams = android.widget.FrameLayout.LayoutParams(
                                ctx.dp(5), ctx.dp(5),
                                Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
                            ).apply { bottomMargin = ctx.dp(7) }
                        }.also { cell.addView(it) }
                        selMap[tanggal] = Sel(circle, label, dot, adaPeristiwa)
                        paintSel(tanggal)
                        cell.isClickable = true
                        cell.contentDescription = hijriLabel(tanggal)
                        cell.setOnClickListener {
                            cell.animate().scaleX(0.92f).scaleY(0.92f)
                                .setDuration(90)
                                .withEndAction {
                                    cell.animate().scaleX(1f).scaleY(1f)
                                        .setDuration(220)
                                        .setInterpolator(
                                            android.view.animation
                                                .OvershootInterpolator(2.2f))
                                        .start()
                                }.start()
                            selectDate(tanggal)
                        }
                        hari++
                    } else {
                        cell.addView(View(ctx).apply {
                            background = ctx.noorBg(NoorTheme.withAlpha(NoorTheme.current.surface, 0x66), 14, NoorTheme.withAlpha(NoorTheme.current.accent, 0x1F))
                            layoutParams = android.widget.FrameLayout.LayoutParams(
                                -1, ctx.dp(46), Gravity.CENTER).apply {
                                leftMargin = ctx.dp(3); rightMargin = ctx.dp(3)
                            }
                        })
                    }
                    row.addView(cell)
                }
                if (arah != 0) {
                    row.alpha = 0f
                    row.translationX = ctx.dp(28 * arah).toFloat()
                    row.animate().alpha(1f).translationX(0f)
                        .setStartDelay(45L * minggu).setDuration(320)
                        .setInterpolator(
                            android.view.animation.DecelerateInterpolator())
                        .start()
                }
                gridBox.addView(row)
                minggu++
            }
            buildDetail()
        }
        nav.addView(navBtn(R.drawable.ic_lucide_chevron_left, "Bulan sebelumnya") {
            tampil = tampil.minus(1, java.time.temporal.ChronoUnit.MONTHS) as java.time.chrono.HijrahDate; render(-1)
        })
        nav.addView(judulBulan)
        nav.addView(navBtn(R.drawable.ic_lucide_chevron_right, "Bulan berikutnya") {
            tampil = tampil.plus(1, java.time.temporal.ChronoUnit.MONTHS) as java.time.chrono.HijrahDate; render(1)
        })
        root.addView(nav)
        val gridCard = ctx.card().ornamentEdges(0.5f)
        gridCard.addView(gridBox)
        root.addView(gridCard)
        // Legenda pill glass
        root.addView(LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER
            background = android.graphics.drawable.GradientDrawable(
                android.graphics.drawable.GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(NoorTheme.withAlpha(NoorTheme.current.surface2, 0xE6), NoorTheme.withAlpha(NoorTheme.current.surface, 0xD9))
            ).apply {
                cornerRadius = ctx.dp(999).toFloat()
                setStroke(maxOf(1, ctx.dp(1)), NoorTheme.withAlpha(NoorTheme.current.accent, 0x66))
            }
            setPadding(ctx.dp(16), ctx.dp(10), ctx.dp(16), ctx.dp(10))
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply {
                leftMargin = ctx.dp(18); rightMargin = ctx.dp(18)
                bottomMargin = ctx.dp(14)
            }
            fun legenda(warna: Int, teks: String, ring: Boolean = false) {
                addView(View(ctx).apply {
                    background = if (ring) ctx.noorBg(
                        android.graphics.Color.TRANSPARENT, 999, warna, 2)
                    else ctx.noorBg(warna, 999)
                    layoutParams = LinearLayout.LayoutParams(ctx.dp(13), ctx.dp(13))
                        .apply { rightMargin = ctx.dp(7) }
                })
                addView(TextView(ctx).apply {
                    text = teks; textSize = 12.5f
                    setTextColor(ctx.color(R.color.text))
                    layoutParams = LinearLayout.LayoutParams(-2, -2)
                        .apply { rightMargin = ctx.dp(16) }
                })
            }
            legenda(R.color.accent, "Hari Ini")
            legenda(NoorTheme.current.muted, "Sudah Lewat")
            legenda(R.color.accent, "Tanggal Dipilih", ring = true)
        })
        root.addView(detail)
        root.addView(NoorButton(ctx, "Kembali ke Bulan Ini", NoorButtonStyle.TONAL) {
            tampil = hariIni.with(java.time.temporal.ChronoField.DAY_OF_MONTH, 1) as java.time.chrono.HijrahDate; terpilih = hariIni; render()
        }.apply {
            layoutParams = LinearLayout.LayoutParams(-1, ctx.dp(50))
        })
        render()
        return view
    }
}

// ── Checklist Haji & Umrah: halaman khusus kompleks full animasi ────────
// Segmented Umrah/Haji/Persiapan, hero progres animasi, checklist
// tersimpan, stagger masuk, reset dengan konfirmasi.
class HajiChecklistFragment : Fragment() {
    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View {
        val (view, root) = scrollRoot(inflater, container)
        val ctx = requireContext(); val repo = Repository(ctx)
        root.addView(ctx.backBar("KEMBALI", { parentFragmentManager.popBackStack() }))
        root.addView(ctx.pageHeader(
            "Manasik", "Checklist Haji & Umrah", null, R.drawable.ic3d3_haji
        ))
        val data: Map<String, List<Pair<String, List<String>>>> = mapOf(
            "Umrah" to listOf(
                "Ihram dari Miqat" to listOf(
                    "Mandi sunnah ihram", "Pakai pakaian ihram",
                    "Sholat sunnah ihram 2 rakaat", "Niat umrah",
                    "Membaca talbiyah"
                ),
                "Thawaf" to listOf(
                    "Masuk Masjidil Haram kaki kanan",
                    "Thawaf 7 putaran mulai Hajar Aswad",
                    "Sholat 2 rakaat di belakang Maqam Ibrahim",
                    "Minum air zamzam"
                ),
                "Sa'i & Tahallul" to listOf(
                    "Sa'i Shafa–Marwah 7 kali",
                    "Berlari kecil di antara dua lampu hijau (laki-laki)",
                    "Cukur / potong rambut (tahallul)",
                    "Lepas ihram, umrah selesai"
                )
            ),
            "Haji" to listOf(
                "8 Dzulhijjah — Tarwiyah" to listOf(
                    "Ihram haji dari penginapan Makkah",
                    "Berangkat ke Mina", "Sholat Dzuhur–Subuh di Mina (qashar)"
                ),
                "9 Dzulhijjah — Arafah & Muzdalifah" to listOf(
                    "Wukuf di Arafah setelah Dzuhur",
                    "Perbanyak doa & dzikir sampai Maghrib",
                    "Mabit di Muzdalifah", "Ambil batu kerikil untuk jumrah"
                ),
                "10 Dzulhijjah — Nahr" to listOf(
                    "Melontar Jumrah Aqabah 7 batu",
                    "Menyembelih hewan kurban (dam)",
                    "Cukur rambut (tahallul awal)",
                    "Thawaf ifadah + sa'i haji"
                ),
                "Hari Tasyrik — Mina" to listOf(
                    "Mabit di Mina 11–13 Dzulhijjah",
                    "Melontar 3 jumrah tiap hari setelah Dzuhur",
                    "Thawaf wada' sebelum pulang"
                )
            ),
            "Persiapan" to listOf(
                "Dokumen" to listOf(
                    "Paspor berlaku min. 6 bulan", "Visa haji/umrah",
                    "Tiket & akomodasi", "Vaksin meningitis",
                    "Fotokopi dokumen cadangan"
                ),
                "Perlengkapan" to listOf(
                    "Pakaian ihram 2 set", "Sabuk / tas pinggang ihram",
                    "Sandal nyaman untuk jalan jauh",
                    "Obat pribadi & vitamin", "Botol minum & payung",
                    "Kantong batu kerikil", "Buku doa manasik"
                ),
                "Sebelum Berangkat" to listOf(
                    "Lunasi utang & minta maaf",
                    "Titipkan amanah ke keluarga",
                    "Pelajari manasik & doa-doa",
                    "Siapkan uang riyal secukupnya"
                )
            )
        )
        var mode = "Umrah"
        // Hero progres
        val hero = ctx.card().ornamentEdges(0.55f).silhouetteFoot(62, 0.5f)
        hero.addView(ctx.eyebrow("Progres Checklist"))
        val persenView = TextView(ctx).apply {
            textSize = 48f; gravity = Gravity.CENTER
            fontFeatureSettings = "tnum"; includeFontPadding = false
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            setTextColor(ctx.color(R.color.text))
            layoutParams = LinearLayout.LayoutParams(-1, -2)
        }
        hero.addView(persenView)
        val progress = NoorProgress(ctx, max = 100).apply {
            layoutParams = LinearLayout.LayoutParams(-1, ctx.dp(12))
                .apply { topMargin = ctx.dp(10) }
        }
        hero.addView(progress)
        val ringkasView = TextView(ctx).apply {
            textSize = 13f; gravity = Gravity.CENTER
            fontFeatureSettings = "tnum"
            setTextColor(ctx.color(R.color.muted))
            layoutParams = LinearLayout.LayoutParams(-1, -2)
                .apply { topMargin = ctx.dp(8) }
        }
        hero.addView(ringkasView)
        root.addView(hero)
        hero.riseIn()
        val listBox = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
        }
        fun keyOf(m: String, tahap: String, item: String) =
            "haji_${m}_${tahap}_$item"
        fun refreshProgress() {
            val semua = data[mode]!!.flatMap { (tahap, items) ->
                items.map { keyOf(mode, tahap, it) }
            }
            val done = semua.count { repo.trackerGet(it) }
            val persen = if (semua.isEmpty()) 0 else done * 100 / semua.size
            persenView.text = "$persen%"
            progress.progress = persen
            ringkasView.text = "$done dari ${semua.size} selesai • $mode"
        }
        fun render() {
            listBox.clear()
            data[mode]!!.forEachIndexed { si, (tahap, items) ->
                listBox.addView(ctx.sectionHeader(tahap))
                val card = ctx.card()
                items.forEachIndexed { i, item ->
                    if (i > 0) card.addView(ctx.hairline())
                    val key = keyOf(mode, tahap, item)
                    card.addView(NoorCheckRow(
                        ctx, item, checked = repo.trackerGet(key)
                    ) { v ->
                        repo.trackerSet(key, v)
                        refreshProgress()
                        val semua = data[mode]!!.flatMap { (t, its) ->
                            its.map { keyOf(mode, t, it) }
                        }
                        if (v && semua.all { repo.trackerGet(it) })
                            root.snack("Alhamdulillah, checklist $mode tuntas")
                    })
                }
                card.alpha = 0f; card.translationY = ctx.dp(18).toFloat()
                card.animate().alpha(1f).translationY(0f)
                    .setStartDelay(70L * si).setDuration(380)
                    .setInterpolator(
                        android.view.animation.DecelerateInterpolator())
                    .start()
                listBox.addView(card)
            }
            refreshProgress()
        }
        val seg = my.id.nurqalam.app.presentation.components.NoorSegmented(
            ctx, listOf("Umrah", "Haji", "Persiapan")
        ) { i ->
            mode = listOf("Umrah", "Haji", "Persiapan")[i]
            listBox.animate().alpha(0f).setDuration(140).withEndAction {
                render()
                listBox.alpha = 0f
                listBox.animate().alpha(1f).setDuration(260).start()
            }.start()
        }
        seg.layoutParams = LinearLayout.LayoutParams(-1, -2)
            .apply { topMargin = ctx.dp(6); bottomMargin = ctx.dp(6) }
        root.addView(seg)
        root.addView(listBox)
        root.addView(NoorButton(ctx, "Reset Checklist Ini", NoorButtonStyle.TONAL) {
            my.id.nurqalam.app.presentation.components.NoorSheet(
                ctx, "Reset checklist $mode?",
                "Semua tanda selesai di checklist $mode akan dihapus."
            ).primary("Ya, Reset") {
                data[mode]!!.forEach { (tahap, items) ->
                    items.forEach { repo.trackerSet(keyOf(mode, tahap, it), false) }
                }
                render()
            }.tonal("Batal").show()
        }.apply {
            layoutParams = LinearLayout.LayoutParams(-1, ctx.dp(52))
                .apply { topMargin = ctx.dp(12) }
        })
        render()
        return view
    }
}

// ── Detail bagian panduan: halaman baru shared element ──────────────────
// Klik konten panduan membuka halaman ini; hero menerima shared element
// dari kartu bagian, isi lengkap + sudah dibaca + prev/next bagian.
class GuideDetailFragment : Fragment() {
    companion object {
        fun newInstance(id: String, section: Int) = GuideDetailFragment().apply {
            arguments = Bundle().apply {
                putString("id", id); putInt("section", section)
            }
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View {
        val (view, root) = scrollRoot(inflater, container)
        val ctx = requireContext(); val repo = Repository(ctx)
        val act = requireActivity() as MainActivity
        val guides = Content.guides(ctx)
        val guide = guides.firstOrNull {
            it.id == arguments?.getString("id")
        } ?: guides.first()
        val i = (arguments?.getInt("section") ?: 0)
            .coerceIn(0, guide.isi.lastIndex)
        val teks = guide.isi[i]
        val sebelum = teks.substringBefore(":").trim()
        val judul = if (sebelum.length in 3..42 && sebelum != teks)
            sebelum else "Bagian ${i + 1}"
        val isi = if (sebelum.length in 3..42 && teks.contains(":"))
            teks.substringAfter(":").trim() else teks

        root.addView(ctx.backBar("KEMBALI",
            { parentFragmentManager.popBackStack() }) {
            ReadingSettings.showSheet(ctx, "panduan") {
                (activity as? MainActivity)?.refreshFragment(
                    this@GuideDetailFragment,
                    GuideDetailFragment.newInstance(guide.id, i))
            }
        })
        val hero = ctx.card().ornamentEdges(0.55f).silhouetteFoot(62, 0.5f)
        hero.transitionName = "guide_section_$i"
        hero.addView(ctx.eyebrow("${guide.judul} • Bagian ${i + 1} dari ${guide.isi.size}"))
        hero.addView(TextView(ctx).apply {
            text = judul; textSize = 28f; setLineSpacing(0f, 1.20f)
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            setTextColor(ctx.color(R.color.text))
        })
        hero.addView(TextView(ctx).apply {
            text = guide.desc; textSize = 14f; setLineSpacing(0f, 1.38f)
            setTextColor(ctx.color(R.color.muted))
            layoutParams = LinearLayout.LayoutParams(-1, -2)
                .apply { topMargin = ctx.dp(6) }
        })
        root.addView(hero)

        val card = ctx.card()
        contentParagraphs(isi).forEachIndexed { pi, p ->
            card.addView(ctx.contentText(
                p, ReadingSettings.scaledArti(ctx, 16f)).apply {
                layoutParams = LinearLayout.LayoutParams(-1, -2)
                    .apply { topMargin = ctx.dp(if (pi == 0) 2 else 10) }
                alpha = 0f; translationY = ctx.dp(10).toFloat()
                animate().alpha(1f).translationY(0f)
                    .setStartDelay(60L + pi * 55L).setDuration(320)
                    .setInterpolator(
                        android.view.animation.DecelerateInterpolator())
                    .start()
            })
        }
        root.addView(card)
        val checkCard = ctx.card()
        checkCard.addView(NoorCheckRow(
            ctx, "Sudah dibaca",
            checked = repo.trackerGet("guide_${guide.id}_$i")
        ) { v -> repo.trackerSet("guide_${guide.id}_$i", v) })
        root.addView(checkCard)

        val nav = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
        }
        fun navBtn(label: String, target: Int, enabled: Boolean, icon: Int, atEnd: Boolean) =
            NoorButton(ctx, label, NoorButtonStyle.TONAL) {
                act.push(GuideDetailFragment.newInstance(guide.id, target))
            }.apply {
                isEnabled = enabled
                setIcon(icon, atEnd)
                layoutParams = LinearLayout.LayoutParams(0, ctx.dp(54), 1f)
                .apply { bottomMargin = 0 }
            }
        nav.addView(navBtn("Sebelumnya", i - 1, i > 0, R.drawable.ic_lucide_chevron_left, false).apply {
            (layoutParams as LinearLayout.LayoutParams).rightMargin = ctx.dp(5)
        })
        nav.addView(navBtn("Berikutnya", i + 1, i < guide.isi.lastIndex, R.drawable.ic_lucide_chevron_right, true)
            .apply {
                (layoutParams as LinearLayout.LayoutParams).leftMargin = ctx.dp(5)
            })
        root.addView(nav)
        root.addView(NoorButton(ctx, "Bagikan Bagian Ini") {
            startActivity(Intent.createChooser(
                Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_SUBJECT, "${guide.judul} — $judul")
                    putExtra(
                        Intent.EXTRA_TEXT,
                        "${guide.judul} — $judul\n\n$isi\n\n— NurQalam"
                    )
                }, "Bagikan panduan"))
        }.apply {
            layoutParams = LinearLayout.LayoutParams(-1, ctx.dp(54))
                .apply { topMargin = ctx.dp(10); bottomMargin = 0 }
        })
        // Ruang bawah: tombol tidak terpotong bottom nav
        root.addView(View(ctx).apply {
            layoutParams = LinearLayout.LayoutParams(-1, ctx.dp(110))
        })
        return view
    }
}

