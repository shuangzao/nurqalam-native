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
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
import my.id.nurqalam.app.R
import my.id.nurqalam.app.data.Repository
import my.id.nurqalam.app.domain.GUIDES
import my.id.nurqalam.app.domain.Guide
import my.id.nurqalam.app.domain.HIJAIYAH
import my.id.nurqalam.app.domain.KUIS
import my.id.nurqalam.app.domain.NAMA_BAYI
import my.id.nurqalam.app.presentation.components.NoorButton
import my.id.nurqalam.app.presentation.components.NoorButtonStyle
import my.id.nurqalam.app.presentation.components.NoorCheckRow
import my.id.nurqalam.app.presentation.components.NoorSearchField
import my.id.nurqalam.app.presentation.components.NoorTextField
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private fun Fragment.scrollRoot(inflater: LayoutInflater, container: ViewGroup?): Pair<View, LinearLayout> {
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
    card.addView(TextView(ctx).apply { text = "›"; textSize = 24f; setTextColor(ContextCompat.getColor(ctx, R.color.muted)) })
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
        val box = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
        root.addView(box)

        fun render(filter: String) {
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
                    box.addView(ctx.featureGrid(shown.map { Feature(it.icon, it.label, it.open) }))
                }
            }
            GUIDES
                .filter { Repository(ctx).ramadhanVisible() || it.id != "itikaf" }
                .groupBy { it.kategori }.forEach { (kategori, guides) ->
                val shown = guides.filter { match(it.judul + " " + it.desc) }
                if (shown.isNotEmpty()) {
                    box.addView(ctx.sectionHeader("Panduan · $kategori"))
                    box.addView(ctx.featureGrid(shown.map { guide ->
                        Feature(iconFor(guide), guide.judul) { act.push(GuideFragment.newInstance(guide.id)) }
                    }))
                }
            }
            if (box.childCount == 0) box.addView(ctx.sub("Tidak ada fitur cocok."))
        }
        render("")
        search.onTextChanged = { render(it) }
        return view
    }
    private fun iconFor(g: Guide): Int = guideIcon(g)
}

class GuideFragment : Fragment() {
    companion object { fun newInstance(id: String) = GuideFragment().apply { arguments = Bundle().apply { putString("id", id) } } }
    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        val (view, root) = scrollRoot(inflater, container)
        val ctx = requireContext()
        val guide = GUIDES.firstOrNull { it.id == arguments?.getString("id") } ?: GUIDES.first()
        root.addView(ctx.backBar("KEMBALI") { parentFragmentManager.popBackStack() })
        root.addView(ctx.pageHeader(guide.kategori, guide.judul, guide.desc, guideIcon(guide)))
        guide.isi.forEach { paragraf ->
            val card = ctx.card()
            card.addView(TextView(ctx).apply {
                text = paragraf; textSize = 16f; setLineSpacing(0f, 1.6f)
                setTextColor(ContextCompat.getColor(ctx, R.color.text))
            })
            root.addView(card)
        }
        if (guide.id == "waris") root.addView(warisCalc())
        if (guide.id == "fidyah") root.addView(fidyahCalc())
        if (guide.id == "aqiqah") root.addView(aqiwahCalc())
        return view
    }
    private fun numInput(hint: String) =
        NoorTextField(requireContext(), hint, number = true)
    private fun num(e: NoorTextField) = e.digits()
    private fun resultView() = TextView(requireContext()).apply {
        textSize = 16f; setTextColor(ContextCompat.getColor(requireContext(), R.color.accent)); setLineSpacing(0f, 1.4f)
    }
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
            if (total <= 0) { hasil.text = "Isi total harta dulu."; return@setOnClickListener }
            val adaAnak = l + p > 0
            var sisa = 1.0; val baris = mutableListOf<String>()
            fun beri(nama: String, fraksi: Double) { if (fraksi > 0) { baris += "$nama: ${rupiah((total * fraksi).toLong())}"; sisa -= fraksi } }
            when (pasangan) { "suami" -> beri("Suami", if (adaAnak) 0.25 else 0.5); "istri" -> beri("Istri", if (adaAnak) 0.125 else 0.25) }
            if (ibu) beri("Ibu", if (adaAnak) 1.0/6 else 1.0/3)
            if (ayah && l > 0) beri("Ayah", 1.0/6)
            if (l == 0 && p > 0) beri("Anak perempuan (${p} orang bersama)", if (p == 1) 0.5 else 2.0/3)
            if (sisa < 0) sisa = 0.0
            if (l > 0) {
                val unit = sisa / (2 * l + p)
                baris += "Tiap anak laki-laki: ${rupiah((total * 2 * unit).toLong())}"
                if (p > 0) baris += "Tiap anak perempuan: ${rupiah((total * unit).toLong())}"
            } else if (ayah && sisa > 0) baris += "Ayah (sisa): ${rupiah((total * sisa).toLong())}"
            else if (sisa > 0.001) baris += "Sisa (radd/baitul mal): ${rupiah((total * sisa).toLong())}"
            hasil.text = baris.joinToString("\n") + "\n\nDasar saja — kasus kompleks konsultasikan ke ahli faraidh/KUA."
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
            hasil.text = if (h <= 0 || p <= 0) "Isi hari dan harga dulu." else
                "1 mud (±0,75 kg)/hari: ${rupiah(h * 75 * p / 100)}\n1 sha' (±2,5 kg)/hari: ${rupiah(h * 25 * p / 10)}\nDiberikan sebagai makanan kepada orang miskin."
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
            hasil.text = if (o <= 0) "Isi jumlah orang." else
                "Kambing: $o ekor, atau sapi: ${(o + 6) / 7} ekor.\nAqiqah: laki-laki 2 kambing, perempuan 1 kambing."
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
        root.addView(ctx.backBar("KEMBALI") { parentFragmentManager.popBackStack() })
        when (jenis) {
            "sholat" -> {
                root.addView(ctx.pageHeader("NurQalam", "Tracker Sholat", null, R.drawable.ic3d2_sholat))
                root.addView(ctx.sub("Checklist lima waktu hari ini"))
                val card = ctx.card()
                listOf("Subuh","Dzuhur","Ashar","Maghrib","Isya").forEachIndexed { i, waktu ->
                    val key = "sholat_${today}_$waktu"
                    if (i > 0) card.addView(ctx.hairline())
                    card.addView(NoorCheckRow(ctx, waktu, checked = repo.trackerGet(key)) { v ->
                        repo.trackerSet(key, v)
                    })
                }
                root.addView(card)
            }
            "qadha" -> {
                root.addView(ctx.pageHeader("NurQalam", "Tracker Qadha Puasa", null, R.drawable.ic3d3_qadha))
                root.addView(ctx.sub("Catat utang puasa dan pembayarannya"))
                val utang = repo.intGet("qadha_utang"); val lunas = repo.intGet("qadha_lunas")
                val info = ctx.title("Sisa utang: ${maxOf(0, utang - lunas)} hari", 22f)
                root.addView(info)
                fun tombol(label: String, aksi: () -> Unit) =
                    NoorButton(ctx, label, NoorButtonStyle.TONAL) {
                        aksi()
                        info.text = "Sisa utang: ${maxOf(0, repo.intGet("qadha_utang") - repo.intGet("qadha_lunas"))} hari"
                    }
                root.addView(tombol("+1 hari utang") { repo.intSet("qadha_utang", repo.intGet("qadha_utang") + 1) })
                root.addView(tombol("Sudah qadha 1 hari") { repo.intSet("qadha_lunas", repo.intGet("qadha_lunas") + 1) })
                root.addView(tombol("Reset catatan") { repo.intSet("qadha_utang", 0); repo.intSet("qadha_lunas", 0) })
            }
            "mutabaah" -> {
                root.addView(ctx.pageHeader("NurQalam", "Mutaba'ah Yaumiyah", null, R.drawable.ic3d3_mutabaah))
                root.addView(ctx.sub("Checklist amal harian — $today"))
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
                root.addView(ctx.sub("Tiga hal yang kamu syukuri hari ini"))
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
        val (view, root) = scrollRoot(inflater, container)
        val ctx = requireContext()
        root.addView(ctx.backBar("KEMBALI") { parentFragmentManager.popBackStack() })
        root.addView(ctx.pageHeader("NurQalam", "Kuis Islami", null, R.drawable.ic3d2_kuis))
        var skor = 0; var dijawab = 0
        val skorView = ctx.sub("Skor: 0/${KUIS.size}"); root.addView(skorView)
        KUIS.forEachIndexed { idx, kuis ->
            val card = ctx.card(); card.addView(ctx.title("${idx + 1}. ${kuis.soal}", 17f))
            val status = TextView(ctx).apply { textSize = 15f }
            kuis.pilihan.forEachIndexed { i, pilihan ->
                card.addView(NoorButton(ctx, pilihan, NoorButtonStyle.TONAL).apply {
                    layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = ctx.dp(6) }
                    setOnClickListener {
                        if (status.text.isNotEmpty()) return@setOnClickListener
                        dijawab++
                        if (i == kuis.benar) { skor++; status.text = "Benar!"; status.setTextColor(ContextCompat.getColor(ctx, R.color.green)) }
                        else { status.text = "Kurang tepat. Jawaban: ${kuis.pilihan[kuis.benar]}"; status.setTextColor(ContextCompat.getColor(ctx, R.color.accent)) }
                        skorView.text = "Skor: $skor/${KUIS.size}" + if (dijawab == KUIS.size) " — selesai!" else ""
                    }
                })
            }
            card.addView(status); root.addView(card)
        }
        return view
    }
}

class HijaiyahFragment : Fragment() {
    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        val (view, root) = scrollRoot(inflater, container)
        val ctx = requireContext()
        root.addView(ctx.backBar("KEMBALI") { parentFragmentManager.popBackStack() })
        root.addView(ctx.pageHeader("NurQalam", "Mode Anak — Hijaiyah", null, R.drawable.ic3d3_hijaiyah))
        root.addView(ctx.sub("Ketuk huruf untuk melihat namanya besar"))
        // Layar huruf besar di kartu emerald
        val besarCard = ctx.heroCard()
        val besar = TextView(ctx).apply {
            text = "ا — Alif"; textSize = 42f; gravity = Gravity.CENTER
            setTextColor(ctx.color(R.color.text))
            setPadding(0, ctx.dp(10), 0, ctx.dp(10))
        }
        besarCard.addView(besar)
        root.addView(besarCard)
        var selected: LinearLayout? = null
        var row = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL }
        HIJAIYAH.forEachIndexed { i, (huruf, nama) ->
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
                    text = huruf; textSize = 26f; gravity = Gravity.CENTER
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
        return view
    }
}

class NamaBayiFragment : Fragment() {
    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        val (view, root) = scrollRoot(inflater, container)
        val ctx = requireContext()
        root.addView(ctx.backBar("KEMBALI") { parentFragmentManager.popBackStack() })
        root.addView(ctx.pageHeader("NurQalam", "Nama Bayi Islami", null, R.drawable.ic3d2_bayi))
        val search = NoorSearchField(ctx, "Cari nama…")
        root.addView(search)
        val box = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }; root.addView(box)
        fun render(f: String) {
            box.clear()
            NAMA_BAYI.filter { it.contains(f, true) }.forEach { nama ->
                val card = ctx.card()
                card.addView(TextView(ctx).apply { text = nama; textSize = 16f; setTextColor(ContextCompat.getColor(ctx, R.color.text)) })
                box.addView(card)
            }
            if (box.childCount == 0) box.addView(ctx.sub("Tidak ada nama cocok."))
        }
        render("")
        search.onTextChanged = { render(it) }
        return view
    }
}

class RadioFragment : Fragment() {
    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        val (scrollView, root) = scrollRoot(inflater, container)
        val ctx = requireContext()
        root.setPadding(ctx.dp(12), ctx.dp(14), ctx.dp(12), ctx.dp(132))
        root.addView(ctx.backBar("KEMBALI") { parentFragmentManager.popBackStack() })
        root.addView(ctx.pageHeader("NurQalam", "Radio Murottal",
            "114 surah • per ayat Al-Afasi • lanjut otomatis", R.drawable.ic3d2_radio))

        // ── Hero player: equalizer animated ──────────────────────────────
        val hero = ctx.heroCard()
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
            setTextColor(0xFFBFE3D2.toInt())
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = ctx.dp(4) }
        }
        hero.addView(heroSub)
        root.addView(hero)

        val search = NoorSearchField(ctx, "Cari surah…")
        root.addView(search)
        root.addView(ctx.sectionHeader("Semua Surah", "Ketuk untuk memutar dari ayat 1"))
        val listBox = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
        root.addView(listBox)
        repeat(5) { listBox.addView(ctx.skeleton(64)) }

        // ── Sticky player bawah ──────────────────────────────────────────
        val frame = android.widget.FrameLayout(ctx).apply {
            setBackgroundColor(ctx.color(R.color.bg))
            addView(scrollView)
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
            setBackgroundResource(R.drawable.bg_card)
            elevation = ctx.dp(10).toFloat()
            setPadding(ctx.dp(14), ctx.dp(10), ctx.dp(10), ctx.dp(10))
            layoutParams = android.widget.FrameLayout.LayoutParams(
                -1, -2, Gravity.BOTTOM
            ).apply {
                leftMargin = ctx.dp(12); rightMargin = ctx.dp(12)
                bottomMargin = ctx.dp(12)
            }
        }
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
            "Ayat sebelumnya") {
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
            "Ayat berikutnya") {
            my.id.nurqalam.app.data.RadioService.send(
                ctx, my.id.nurqalam.app.data.RadioService.ACTION_NEXT)
        })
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
            fun render(filter: String) {
                listBox.clear(); rowViews.clear()
                val shown = surahs.filter {
                    it.latin.contains(filter, true) || it.arti.contains(filter, true)
                }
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
                            text = s.nama; textSize = 22f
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
                }
                if (shown.isEmpty()) listBox.addView(ctx.sub(
                    if (surahs.isEmpty()) "Data Qur'an belum terunduh, buka menu Qur'an dulu."
                    else "Tidak ada surah cocok."))
            }
            render("")
            search.onTextChanged = { render(it) }
        }

        // Sinkron UI dengan keadaan service + animasi equalizer
        lifecycleScope.launch {
            var tick = 0
            while (isAdded) {
                val st = my.id.nurqalam.app.data.RadioState
                if (st.active) {
                    heroTitle.text = "${st.surahLatin} • Ayat ${st.ayat} dari ${st.totalAyat}"
                    barTitle.text = heroTitle.text
                    val sub = when {
                        st.error != null -> st.error!!
                        st.loading -> "Memuat audio…"
                        st.playing -> "Mishary Al-Afasi • memutar di latar"
                        else -> "Mishary Al-Afasi • jeda"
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
        return frame
    }
}

class BookmarkFragment : Fragment() {
    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        val (view, root) = scrollRoot(inflater, container)
        val ctx = requireContext(); val act = requireActivity() as MainActivity
        val repo = Repository(ctx)
        root.addView(ctx.backBar("KEMBALI") { parentFragmentManager.popBackStack() })
        root.addView(ctx.pageHeader("NurQalam", "Bookmark Ayat", null, R.drawable.ic3d3_bookmark))
        val raw = repo.bookmarkKeys().joinToString(";")
        val items = raw.split(";").filter { it.isNotBlank() }
        if (items.isEmpty()) root.addView(ctx.sub("Belum ada bookmark. Buka surah lalu ketuk Simpan pada ayat."))
        items.forEach { item ->
            val p = item.split(":")
            if (p.size >= 3) {
                val card = ctx.card().apply { isClickable = true; setOnClickListener { act.push(SurahFragment.newInstance(p[0].toInt(), p[1].toInt())) } }
                card.addView(ctx.title("${p[2]} ${p[0]}:${p[1]}", 17f))
                root.addView(card)
            }
        }
        return view
    }
}

class CariAyatFragment : Fragment() {
    private val vm: CariAyatViewModel by viewModels()
    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        val (view, root) = scrollRoot(inflater, container)
        val ctx = requireContext(); val act = requireActivity() as MainActivity
        root.addView(ctx.backBar("KEMBALI") { parentFragmentManager.popBackStack() })
        root.addView(ctx.pageHeader("NurQalam", "Cari Ayat", null, R.drawable.ic3d3_cari_ayat))
        root.addView(ctx.sub("Temukan ayat dari kata kunci terjemahan"))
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
                                setTextColor(ContextCompat.getColor(ctx, R.color.muted)); setLineSpacing(0f, 1.4f) })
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
    private val vm: AsmaViewModel by viewModels()
    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        val (view, root) = scrollRoot(inflater, container)
        val ctx = requireContext(); val act = requireActivity() as MainActivity
        root.addView(ctx.backBar("KEMBALI") { parentFragmentManager.popBackStack() })
        root.addView(ctx.pageHeader("NurQalam", "Asmaul Husna", null, R.drawable.ic3d3_asma))
        root.addView(ctx.sub("99 nama Allah — data Aladhan"))
        val box = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }; root.addView(box)
        vm.load()
        lifecycleScope.launch { vm.state.collect { state ->
            box.clear()
            when (state) {
                is UiState.Loading -> { act.loading(true); repeat(4) { box.addView(ctx.skeleton(64)) } }
                is UiState.Error -> { act.loading(false); box.addView(ctx.sub("Gagal: ${state.message}")) }
                is UiState.Success -> { act.loading(false)
                    var row = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL }
                    state.data.forEachIndexed { i, asma ->
                        if (i % 3 == 0 && i > 0) { box.addView(row); row = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL } }
                        val cell = ctx.card().apply { layoutParams = LinearLayout.LayoutParams(0, -2, 1f).apply { setMargins(3, 3, 3, 3) }
                            gravity = Gravity.CENTER_HORIZONTAL }
                        cell.addView(TextView(ctx).apply { text = "${asma.nomor}"; textSize = 12f; gravity = Gravity.CENTER; setTextColor(ContextCompat.getColor(ctx, R.color.accent)) })
                        cell.addView(TextView(ctx).apply { text = asma.arab; textSize = 24f; gravity = Gravity.CENTER; setTextColor(ContextCompat.getColor(ctx, R.color.text)) })
                        cell.addView(TextView(ctx).apply { text = asma.latin; textSize = 13f; gravity = Gravity.CENTER; setTextColor(ContextCompat.getColor(ctx, R.color.text)) })
                        cell.addView(TextView(ctx).apply { text = asma.arti; textSize = 11f; gravity = Gravity.CENTER; setTextColor(ContextCompat.getColor(ctx, R.color.muted)) })
                        row.addView(cell)
                    }
                    box.addView(row)
                }
            }
        } }
        return view
    }
}

class KalenderFragment : Fragment() {
    private val vm: KalenderViewModel by viewModels()
    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        val (view, root) = scrollRoot(inflater, container)
        val ctx = requireContext(); val act = requireActivity() as MainActivity
        root.addView(ctx.backBar("KEMBALI") { parentFragmentManager.popBackStack() })
        root.addView(ctx.pageHeader("NurQalam", "Kalender Hijriah", null, R.drawable.ic3d2_kalender))
        root.addView(ctx.sub("Bulan ini — tanggal Hijriah & jadwal Subuh/Maghrib (Kemenag)"))
        val box = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }; root.addView(box)
        vm.load()
        lifecycleScope.launch { vm.state.collect { state ->
            box.clear()
            when (state) {
                is UiState.Loading -> { act.loading(true); repeat(4) { box.addView(ctx.skeleton(64)) } }
                is UiState.Error -> { act.loading(false); box.addView(ctx.sub("Gagal: ${state.message}")) }
                is UiState.Success -> { act.loading(false)
                    state.data.forEach { hari ->
                        val card = ctx.card()
                        card.addView(ctx.row(hari.hijri, hari.gregorian, bold = true))
                        card.addView(ctx.row("Subuh", hari.subuh)); card.addView(ctx.row("Maghrib", hari.maghrib))
                        box.addView(card)
                    }
                }
            }
        } }
        return view
    }
}
