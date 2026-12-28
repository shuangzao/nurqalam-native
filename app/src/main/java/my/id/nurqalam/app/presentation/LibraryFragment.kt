package my.id.nurqalam.app.presentation

import android.content.Intent
import android.media.MediaPlayer
import android.net.Uri
import android.os.Bundle
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import com.google.android.material.button.MaterialButton
import com.google.android.material.checkbox.MaterialCheckBox
import android.widget.EditText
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

class LibraryFragment : Fragment() {
    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        val (view, root) = scrollRoot(inflater, container)
        val ctx = requireContext(); val act = requireActivity() as MainActivity
        root.addView(ctx.title("Fitur NurQalam"))
        root.addView(ctx.sub("Semua fitur dikelompokkan rapi per kategori"))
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
                    Item(R.drawable.ic3d_qibla, "Arah Kiblat", "kiblat kompas") { act.push(QiblaFragment()) },
                    Item(R.drawable.ic3d_masjid, "Sholat Tracker", "tracker sholat checklist") { act.push(TrackerFragment.newInstance("sholat")) },
                    Item(R.drawable.ic3d_tasbih, "Dzikir", "dzikir tasbih counter") { act.push(DzikirFragment()) },
                    Item(R.drawable.ic3d_moon, "Asmaul Husna", "asmaul husna 99 nama allah") { act.push(AsmaFragment()) },
                    Item(R.drawable.ic3d_calendar, "Kalender Hijriah", "kalender hijriah tanggal") { act.push(KalenderFragment()) },
                    Item(R.drawable.ic3d_masjid, "Masjid Terdekat", "masjid terdekat rute") {
                        startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q=masjid+terdekat")))
                    }
                ),
                "Al-Qur'an & Belajar" to listOf(
                    Item(R.drawable.ic3d_quran, "Al-Qur'an", "quran surah juz") { act.push(QuranFragment()) },
                    Item(R.drawable.ic3d_quran, "Cari Ayat", "cari ayat kata kunci") { act.push(CariAyatFragment()) },
                    Item(R.drawable.ic3d_quran, "Bookmark Ayat", "bookmark ayat tersimpan") { act.push(BookmarkFragment()) },
                    Item(R.drawable.ic3d_quran, "Kuis Islami", "kuis islami sambung ayat") { act.push(KuisFragment()) },
                    Item(R.drawable.ic3d_alarm, "Radio Murottal", "radio murottal audio") { act.push(RadioFragment()) }
                ),
                "Tracker & Jurnal" to listOf(
                    Item(R.drawable.ic3d_moon, "Qadha Puasa", "qadha utang puasa") { act.push(TrackerFragment.newInstance("qadha")) },
                    Item(R.drawable.ic3d_calendar, "Mutaba'ah", "mutabaah amal checklist") { act.push(TrackerFragment.newInstance("mutabaah")) },
                    Item(R.drawable.ic3d_sedekah, "Jurnal Syukur", "jurnal syukur refleksi") { act.push(TrackerFragment.newInstance("jurnal")) },
                    Item(R.drawable.ic3d_moon, "Ramadhan", "ramadhan puasa tarawih khatam") { act.push(RamadhanFragment()) }
                ),
                "Keluarga & Anak" to listOf(
                    Item(R.drawable.ic3d_quran, "Hijaiyah Anak", "anak hijaiyah huruf") { act.push(HijaiyahFragment()) },
                    Item(R.drawable.ic3d_moon, "Nama Bayi", "nama bayi islami") { act.push(NamaBayiFragment()) }
                )
            )
            groups.forEach { (kategori, items) ->
                val shown = items.filter { match(it.label + " " + it.keys) }
                if (shown.isNotEmpty()) {
                    box.addView(ctx.sectionHeader(kategori))
                    box.addView(ctx.featureGrid(shown.map { Feature(it.icon, it.label, it.open) }))
                }
            }
            GUIDES.groupBy { it.kategori }.forEach { (kategori, guides) ->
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
        search.setOnClickListener {
            val input = EditText(ctx).apply { hint = "Kata kunci fitur…" }
            com.google.android.material.dialog.MaterialAlertDialogBuilder(ctx)
                .setTitle("Cari fitur").setView(input)
                .setPositiveButton("Cari") { _, _ -> render(input.text.toString()) }
                .setNegativeButton("Batal", null).show()
        }
        return view
    }
    private fun iconFor(g: Guide): Int = when {
        g.id in listOf("hadits","tajwid","tematik","hafalan") -> R.drawable.ic3d_quran
        g.id in listOf("puasa","itikaf","id") -> R.drawable.ic3d_moon
        g.id in listOf("sholawat","pagi-petang","bada","tahlil","ruqyah","hisnul") -> R.drawable.ic3d_tasbih
        g.id in listOf("waris","fidyah","kafarat","aqiqah") -> R.drawable.ic3d_sedekah
        g.id == "haji" -> R.drawable.ic3d_qibla
        else -> R.drawable.ic3d_masjid
    }
}

class GuideFragment : Fragment() {
    companion object { fun newInstance(id: String) = GuideFragment().apply { arguments = Bundle().apply { putString("id", id) } } }
    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        val (view, root) = scrollRoot(inflater, container)
        val ctx = requireContext()
        val guide = GUIDES.firstOrNull { it.id == arguments?.getString("id") } ?: GUIDES.first()
        root.addView(MaterialButton(ctx).apply { text = "‹ Kembali"; setOnClickListener { parentFragmentManager.popBackStack() } })
        root.addView(ctx.heroIcon(R.drawable.ic3d_quran, 72))
        root.addView(ctx.title(guide.judul))
        root.addView(ctx.sub(guide.desc))
        guide.isi.forEach { paragraf ->
            val card = ctx.card()
            card.addView(TextView(ctx).apply {
                text = paragraf; textSize = 16f; setLineSpacing(0f, 1.45f)
                setTextColor(ContextCompat.getColor(ctx, R.color.text))
            })
            root.addView(card)
        }
        if (guide.id == "waris") root.addView(warisCalc())
        if (guide.id == "fidyah") root.addView(fidyahCalc())
        if (guide.id == "aqiqah") root.addView(aqiwahCalc())
        return view
    }
    private fun numInput(hint: String) = EditText(requireContext()).apply {
        this.hint = hint; inputType = InputType.TYPE_CLASS_NUMBER; setSingleLine()
        layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = requireContext().dp(8) }
    }
    private fun num(e: EditText) = e.text.toString().filter { it.isDigit() }.toLongOrNull() ?: 0L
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
        val pilih = MaterialButton(ctx).apply { text = "Pasangan: tidak ada (ketuk ganti)"; setOnClickListener {
            pasangan = when (pasangan) { "tidak ada" -> "istri"; "istri" -> "suami"; else -> "tidak ada" }
            text = "Pasangan: $pasangan (ketuk ganti)"
        } }
        var ayah = false; var ibu = false
        val cekAyah = MaterialCheckBox(ctx).apply { text = "Ayah masih hidup"; setTextColor(ContextCompat.getColor(ctx, R.color.text)); setOnCheckedChangeListener { _, v -> ayah = v } }
        val cekIbu = MaterialCheckBox(ctx).apply { text = "Ibu masih hidup"; setTextColor(ContextCompat.getColor(ctx, R.color.text)); setOnCheckedChangeListener { _, v -> ibu = v } }
        card.addView(harta); card.addView(pilih); card.addView(anakL); card.addView(anakP); card.addView(cekAyah); card.addView(cekIbu)
        card.addView(MaterialButton(ctx).apply { text = "Hitung Waris"; setOnClickListener {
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
        card.addView(MaterialButton(ctx).apply { text = "Hitung Fidyah"; setOnClickListener {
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
        card.addView(MaterialButton(ctx).apply { text = "Hitung"; setOnClickListener {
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
        root.addView(MaterialButton(ctx).apply { text = "‹ Kembali"; setOnClickListener { parentFragmentManager.popBackStack() } })
        when (jenis) {
            "sholat" -> {
                root.addView(ctx.heroIcon(R.drawable.ic3d_masjid, 72)); root.addView(ctx.title("Sholat Tracker"))
                root.addView(ctx.sub("Checklist lima waktu hari ini"))
                val card = ctx.card()
                listOf("Subuh","Dzuhur","Ashar","Maghrib","Isya").forEach { waktu ->
                    val key = "sholat_${today}_$waktu"
                    card.addView(MaterialCheckBox(ctx).apply {
                        text = waktu; textSize = 17f; setTextColor(ContextCompat.getColor(ctx, R.color.text))
                        isChecked = repo.trackerGet(key)
                        setOnCheckedChangeListener { _, v -> repo.trackerSet(key, v) }
                    })
                }
                root.addView(card)
            }
            "qadha" -> {
                root.addView(ctx.heroIcon(R.drawable.ic3d_moon, 72)); root.addView(ctx.title("Tracker Qadha Puasa"))
                root.addView(ctx.sub("Catat utang puasa dan pembayarannya"))
                val utang = repo.intGet("qadha_utang"); val lunas = repo.intGet("qadha_lunas")
                val info = ctx.title("Sisa utang: ${maxOf(0, utang - lunas)} hari", 22f)
                root.addView(info)
                fun tombol(label: String, aksi: () -> Unit) = MaterialButton(ctx).apply {
                    text = label; layoutParams = LinearLayout.LayoutParams(-1, ctx.dp(52)).apply { bottomMargin = ctx.dp(8) }
                    setOnClickListener { aksi(); info.text = "Sisa utang: ${maxOf(0, repo.intGet("qadha_utang") - repo.intGet("qadha_lunas"))} hari" }
                }
                root.addView(tombol("+1 hari utang") { repo.intSet("qadha_utang", repo.intGet("qadha_utang") + 1) })
                root.addView(tombol("Sudah qadha 1 hari") { repo.intSet("qadha_lunas", repo.intGet("qadha_lunas") + 1) })
                root.addView(tombol("Reset catatan") { repo.intSet("qadha_utang", 0); repo.intSet("qadha_lunas", 0) })
            }
            "mutabaah" -> {
                root.addView(ctx.heroIcon(R.drawable.ic3d_calendar, 72)); root.addView(ctx.title("Mutaba'ah Yaumiyah"))
                root.addView(ctx.sub("Checklist amal harian — $today"))
                val card = ctx.card()
                listOf("Sholat berjamaah","Tilawah Qur'an","Dzikir pagi","Dzikir petang","Sedekah","Sholat sunnah rawatib","Qiyamul lail","Membaca hadits/ilmu").forEach { amal ->
                    val key = "mutabaah_${today}_$amal"
                    card.addView(MaterialCheckBox(ctx).apply {
                        text = amal; textSize = 16f; setTextColor(ContextCompat.getColor(ctx, R.color.text))
                        isChecked = repo.trackerGet(key)
                        setOnCheckedChangeListener { _, v -> repo.trackerSet(key, v) }
                    })
                }
                root.addView(card)
            }
            else -> {
                root.addView(ctx.heroIcon(R.drawable.ic3d_sedekah, 72)); root.addView(ctx.title("Jurnal Syukur"))
                root.addView(ctx.sub("Tiga hal yang kamu syukuri hari ini"))
                val inputs = (1..3).map { i ->
                    EditText(ctx).apply {
                        hint = "Syukur $i…"; setText(repo.strGet("jurnal_${today}_$i") ?: "")
                        layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = ctx.dp(8) }
                    }.also { root.addView(it) }
                }
                val status = ctx.sub("")
                root.addView(MaterialButton(ctx).apply { text = "Simpan Jurnal"; setOnClickListener {
                    inputs.forEachIndexed { i, e -> repo.strSet("jurnal_${today}_${i + 1}", e.text.toString()) }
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
        root.addView(MaterialButton(ctx).apply { text = "‹ Kembali"; setOnClickListener { parentFragmentManager.popBackStack() } })
        root.addView(ctx.heroIcon(R.drawable.ic3d_quran, 72)); root.addView(ctx.title("Kuis Islami"))
        var skor = 0; var dijawab = 0
        val skorView = ctx.sub("Skor: 0/${KUIS.size}"); root.addView(skorView)
        KUIS.forEachIndexed { idx, kuis ->
            val card = ctx.card(); card.addView(ctx.title("${idx + 1}. ${kuis.soal}", 17f))
            val status = TextView(ctx).apply { textSize = 15f }
            kuis.pilihan.forEachIndexed { i, pilihan ->
                card.addView(MaterialButton(ctx).apply {
                    text = pilihan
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
        root.addView(MaterialButton(ctx).apply { text = "‹ Kembali"; setOnClickListener { parentFragmentManager.popBackStack() } })
        root.addView(ctx.heroIcon(R.drawable.ic3d_quran, 72)); root.addView(ctx.title("Mode Anak — Hijaiyah"))
        root.addView(ctx.sub("Ketuk huruf untuk melihat namanya besar"))
        val besar = ctx.title("ا — Alif", 44f); root.addView(besar)
        var row = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL }
        HIJAIYAH.forEachIndexed { i, (huruf, nama) ->
            if (i % 4 == 0 && i > 0) { root.addView(row); row = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL } }
            row.addView(MaterialButton(ctx).apply {
                text = huruf; textSize = 26f
                layoutParams = LinearLayout.LayoutParams(0, ctx.dp(72), 1f).apply { setMargins(3, 3, 3, 3) }
                setOnClickListener { besar.text = "$huruf — $nama"; besar.animate().scaleX(1.15f).scaleY(1.15f).setDuration(150).withEndAction { besar.animate().scaleX(1f).scaleY(1f).setDuration(150).start() }.start() }
            })
        }
        root.addView(row)
        return view
    }
}

class NamaBayiFragment : Fragment() {
    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        val (view, root) = scrollRoot(inflater, container)
        val ctx = requireContext()
        root.addView(MaterialButton(ctx).apply { text = "‹ Kembali"; setOnClickListener { parentFragmentManager.popBackStack() } })
        root.addView(ctx.heroIcon(R.drawable.ic3d_moon, 72)); root.addView(ctx.title("Nama Bayi Islami"))
        val search = EditText(ctx).apply { hint = "Cari nama…"; setSingleLine(); layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = ctx.dp(12) } }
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
        search.addTextChangedListener(object : TextWatcher {
            override fun afterTextChanged(e: Editable?) = render(e?.toString() ?: "")
            override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
        })
        return view
    }
}

class RadioFragment : Fragment() {
    private var player: MediaPlayer? = null
    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        val (view, root) = scrollRoot(inflater, container)
        val ctx = requireContext()
        root.addView(MaterialButton(ctx).apply { text = "‹ Kembali"; setOnClickListener { parentFragmentManager.popBackStack() } })
        root.addView(ctx.heroIcon(R.drawable.ic3d_alarm, 72)); root.addView(ctx.title("Radio Murottal"))
        root.addView(ctx.sub("Murottal Mishary Alafasy — ketuk surah untuk memutar"))
        val status = ctx.sub(""); root.addView(status)
        listOf(1 to "Al-Fatihah", 18 to "Al-Kahf", 36 to "Ya-Sin", 55 to "Ar-Rahman", 56 to "Al-Waqi'ah", 67 to "Al-Mulk", 78 to "An-Naba", 112 to "Al-Ikhlas").forEach { (nomor, nama) ->
            root.addView(MaterialButton(ctx).apply {
                text = "▶ $nama"
                layoutParams = LinearLayout.LayoutParams(-1, ctx.dp(54)).apply { bottomMargin = ctx.dp(8) }
                setOnClickListener {
                    player?.release()
                    status.text = "Memuat $nama…"
                    player = MediaPlayer().apply {
                        setDataSource("https://cdn.islamic.network/quran/audio-surah/128/ar.alafasy/$nomor.mp3")
                        setOnPreparedListener { it.start(); status.text = "Memutar $nama" }
                        setOnErrorListener { _, _, _ -> status.text = "Gagal memutar, cek koneksi."; true }
                        prepareAsync()
                    }
                }
            })
        }
        root.addView(MaterialButton(ctx).apply { text = "■ Berhenti"; setOnClickListener { player?.release(); player = null; status.text = "Berhenti." } })
        return view
    }
    override fun onDestroyView() { player?.release(); player = null; super.onDestroyView() }
}

class BookmarkFragment : Fragment() {
    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        val (view, root) = scrollRoot(inflater, container)
        val ctx = requireContext(); val act = requireActivity() as MainActivity
        val repo = Repository(ctx)
        root.addView(MaterialButton(ctx).apply { text = "‹ Kembali"; setOnClickListener { parentFragmentManager.popBackStack() } })
        root.addView(ctx.heroIcon(R.drawable.ic3d_quran, 72)); root.addView(ctx.title("Bookmark Ayat"))
        val raw = repo.strGet("bookmarks") ?: ""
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
        root.addView(MaterialButton(ctx).apply { text = "‹ Kembali"; setOnClickListener { parentFragmentManager.popBackStack() } })
        root.addView(ctx.heroIcon(R.drawable.ic3d_quran, 72)); root.addView(ctx.title("Cari Ayat"))
        root.addView(ctx.sub("Temukan ayat dari kata kunci terjemahan"))
        val input = EditText(ctx).apply { hint = "Kata kunci, mis. sabar"; setSingleLine()
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = ctx.dp(8) } }
        root.addView(input)
        root.addView(MaterialButton(ctx).apply { text = "Cari"; layoutParams = LinearLayout.LayoutParams(-1, ctx.dp(52)).apply { bottomMargin = ctx.dp(12) }
            setOnClickListener { vm.cari(input.text.toString().trim()) } })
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
        root.addView(MaterialButton(ctx).apply { text = "‹ Kembali"; setOnClickListener { parentFragmentManager.popBackStack() } })
        root.addView(ctx.heroIcon(R.drawable.ic3d_moon, 72)); root.addView(ctx.title("Asmaul Husna"))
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
        root.addView(MaterialButton(ctx).apply { text = "‹ Kembali"; setOnClickListener { parentFragmentManager.popBackStack() } })
        root.addView(ctx.heroIcon(R.drawable.ic3d_calendar, 72)); root.addView(ctx.title("Kalender Hijriah"))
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
