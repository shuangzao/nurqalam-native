package my.id.nurqalam.app.presentation

import android.graphics.Typeface
import android.os.Bundle
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.fragment.app.Fragment
import my.id.nurqalam.app.BuildConfig
import my.id.nurqalam.app.R
import my.id.nurqalam.app.data.Repository
import my.id.nurqalam.app.data.Updater
import my.id.nurqalam.app.domain.DOA_HARIAN
import my.id.nurqalam.app.domain.Zakat
import my.id.nurqalam.app.presentation.components.NoorTextField
import my.id.nurqalam.app.presentation.components.calcResultBox
import my.id.nurqalam.app.presentation.components.showCalcResult

// ── Lainnya: hub kategori, tiap kategori layar sendiri ───────────────────
private fun Fragment.moreScreen(
    inflater: LayoutInflater, container: ViewGroup?,
    eyebrow: String, title: String, sub: String, icon: Int,
    build: (box: LinearLayout, act: MainActivity) -> Unit
): View {
    val view = inflater.inflate(R.layout.fragment_more, container, false)
    val root = view.findViewById<LinearLayout>(R.id.root)
    val ctx = requireContext(); val act = requireActivity() as MainActivity
    root.addView(ctx.backBar("Lainnya") { parentFragmentManager.popBackStack() })
    root.addView(ctx.pageHeader(eyebrow, title, sub, icon))
    val box = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
    root.addView(box)
    build(box, act)
    return view
}

class MoreFragment : Fragment() {
    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        val view = inflater.inflate(R.layout.fragment_more, container, false)
        val root = view.findViewById<LinearLayout>(R.id.root)
        val ctx = requireContext(); val act = requireActivity() as MainActivity

        root.addView(ctx.pageHeader(
            "NurQalam", "Lainnya",
            "Pilih kategori, tiap kategori layarnya sendiri", R.drawable.ic3d2_masjid
        ))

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
                "${DOA_HARIAN.size} doa pilihan Arab, latin & arti") { act.push(DoaFragment()) },
            Kategori(R.drawable.ic3d3_pengaturan, "Pengaturan",
                "Ramadhan otomatis, notifikasi, lokasi, konten offline & data") {
                act.push(PengaturanFragment())
            },
            Kategori(R.drawable.ic3d3_tentang, "Tentang & Pembaruan",
                "Versi ${BuildConfig.VERSION_NAME} • cek update") { act.push(TentangFragment()) }
        )
        kategori.forEachIndexed { i, k ->
            if (i > 0) root.addView(ctx.hairline())
            root.addView(ctx.listRow(k.icon, k.title, k.desc, onClick = k.open))
        }
        root.addView(ctx.ornament())
        root.addView(TextView(ctx).apply {
            text = "\"Sebaik-baik kalian adalah yang belajar Al-Qur'an dan mengajarkannya.\" — HR. Bukhari"
            textSize = 14f; gravity = Gravity.CENTER; setLineSpacing(0f, 1.38f)
            typeface = Typeface.create("serif", Typeface.ITALIC)
            setTextColor(ctx.color(R.color.muted))
            setPadding(ctx.dp(6), ctx.dp(4), ctx.dp(6), 0)
        })
        return view
    }
}

class IbadahFragment : Fragment() {
    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View =
        moreScreen(inflater, container, "Kategori", "Ibadah Harian",
            if (Repository(requireContext()).ramadhanVisible())
                "Kiblat, dzikir, sholat & Ramadhan" else "Kiblat, dzikir & sholat",
            R.drawable.ic3d3_ibadah_kat) { box, act ->
            val ctx = requireContext()
            box.addView(ctx.featureGrid(buildList {
                add(Feature(R.drawable.ic3d2_kiblat, "Kiblat") { act.push(QiblaFragment()) })
                add(Feature(R.drawable.ic3d2_dzikir, "Dzikir") { act.push(DzikirFragment()) })
                if (Repository(ctx).ramadhanVisible())
                    add(Feature(R.drawable.ic3d2_puasa, "Ramadhan") { act.push(RamadhanFragment()) })
                add(Feature(R.drawable.ic3d2_sholat, "Tracker Sholat") { act.push(TrackerFragment.newInstance("sholat")) })
                add(Feature(R.drawable.ic3d2_sedekah, "Sedekah") { act.push(SedekahFragment()) })
                add(Feature(R.drawable.ic3d2_kalender, "Kalender Hijriah") { act.push(KalenderFragment()) })
                add(Feature(R.drawable.ic3d2_radio, "Radio Murottal") { act.push(RadioFragment()) })
                add(Feature(R.drawable.ic3d3_asma, "Asmaul Husna") { act.push(AsmaFragment()) })
            }))
        }
}

class PanduanKategoriFragment : Fragment() {
    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View =
        moreScreen(inflater, container, "Kategori", "Al-Qur'an & Panduan",
            "Perpustakaan, panduan & murottal", R.drawable.ic3d3_panduan_kat) { box, act ->
            val ctx = requireContext()
            box.addView(ctx.featureGrid(listOf(
                Feature(R.drawable.ic3d2_quran, "Al-Qur'an") { act.push(QuranFragment()) },
                Feature(R.drawable.ic3d2_buku, "Semua Fitur") { act.push(LibraryFragment()) },
                Feature(R.drawable.ic3d2_radio, "Radio Murottal") { act.push(RadioFragment()) },
                Feature(R.drawable.ic3d3_bookmark, "Bookmark Ayat") { act.push(BookmarkFragment()) }
            )))
            box.addView(ctx.sectionHeader("Panduan Cepat"))
            listOf(
                "hadits" to "Hadits", "tajwid" to "Tajwid",
                "wudhu" to "Panduan Wudhu", "panduan-sholat" to "Panduan Sholat"
            ).forEachIndexed { i, (key, judul) ->
                if (i > 0) box.addView(ctx.hairline())
                box.addView(ctx.listRow(null, judul, "Baca panduan lengkap") {
                    if (key == "hadits") act.push(HaditsFragment()) else act.push(GuideFragment.newInstance(key))
                })
            }
        }
}

class ZakatFragment : Fragment() {
    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View =
        moreScreen(inflater, container, "Kalkulator", "Kalkulator Zakat",
            "Nisab 85 gram emas, kadar 2,5%", R.drawable.ic3d2_zakat) { box, _ ->
            val ctx = requireContext()
            fun num(e: NoorTextField) = e.digits()
            val zakat = ctx.card()
            val harta = ctx.inputField("Total harta (Rp) — zakat mal", number = true)
            val gaji = ctx.inputField("Gaji per bulan (Rp) — zakat profesi", number = true)
            val emas = ctx.inputField("Harga emas per gram (Rp)", number = true)
            val jiwa = ctx.inputField("Jumlah jiwa — zakat fitrah", number = true)
            val beras = ctx.inputField("Harga beras per kg (Rp)", number = true)
            listOf(harta, gaji, emas, jiwa, beras).forEach { zakat.addView(it) }
            val hasil = ctx.calcResultBox()
            zakat.addView(ctx.primaryButton("Hitung Zakat") {
                val hargaEmas = num(emas)
                if (hargaEmas <= 0 && num(beras) <= 0) {
                    hasil.showCalcResult("Hasil", listOf(
                        "Belum bisa dihitung" to "—"
                    ), "Isi harga emas dan/atau harga beras dulu.")
                } else {
                    val rows = mutableListOf<Pair<String, String>>()
                    if (hargaEmas > 0) {
                        rows += "Nisab emas (85 gram)" to rupiah(85 * hargaEmas)
                        rows += "Zakat mal 2,5%" to rupiah(Zakat.mal(num(harta), hargaEmas))
                        rows += "Zakat profesi / bulan" to rupiah(Zakat.profesi(num(gaji), hargaEmas))
                    }
                    if (num(beras) > 0)
                        rows += "Zakat fitrah (2,5 kg/jiwa)" to
                            rupiah(Zakat.fitrah(num(jiwa).toInt(), num(beras)))
                    hasil.showCalcResult("Hasil Hitungan Zakat", rows,
                        "Zakat mal wajib bila harta mencapai nisab dan haul 1 tahun.")
                }
            }.apply { layoutParams = LinearLayout.LayoutParams(-1, ctx.dp(52)) })
            zakat.addView(hasil)
            box.addView(zakat)
        }
}

class DoaFragment : Fragment() {
    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View =
        moreScreen(inflater, container, "Doa", "Doa Harian",
            "${DOA_HARIAN.size} doa pilihan Arab, latin & arti", R.drawable.ic3d2_doa) { box, _ ->
            val ctx = requireContext()
            DOA_HARIAN.forEach { doa ->
                val card = ctx.card()
                card.addView(ctx.eyebrow(doa.judul))
                card.addView(ctx.arabText(doa.arab, 26f))
                card.addView(ctx.ornament())
                card.addView(TextView(ctx).apply {
                    text = doa.latin; textSize = 14f; setLineSpacing(0f, 1.38f)
                    typeface = Typeface.create("sans-serif", Typeface.ITALIC)
                    setTextColor(ctx.color(R.color.accent))
                })
                card.addView(TextView(ctx).apply {
                    text = doa.arti; textSize = 14f; setLineSpacing(0f, 1.38f)
                    setTextColor(ctx.color(R.color.muted))
                    layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = ctx.dp(6) }
                })
                box.addView(card)
            }
        }
}

class TentangFragment : Fragment() {
    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View =
        moreScreen(inflater, container, "Nezha Valkyrie Soft", "Tentang & Pembaruan",
            "Versi ${BuildConfig.VERSION_NAME}", R.drawable.ic3d3_tentang) { box, act ->
            val ctx = requireContext()
            val about = ctx.card()
            about.addView(ctx.row("Organisasi", "Nezha Valkyrie Soft"))
            about.addView(ctx.hairline())
            about.addView(ctx.row("Versi", BuildConfig.VERSION_NAME))
            about.addView(ctx.hairline())
            about.addView(ctx.row("Jadwal sholat", "Aladhan • Kemenag"))
            about.addView(ctx.hairline())
            about.addView(ctx.row("Data Qur'an", "equran.id"))
            about.addView(ctx.hairline())
            about.addView(ctx.row("Murottal per ayat", "Al-Afasi"))
            about.addView(ctx.hairline())
            about.addView(ctx.row("Data hadits", "9 kitab"))
            about.addView(ctx.tonalButton("Halaman Developer") {
                act.push(DeveloperFragment())
            }.apply {
                layoutParams = LinearLayout.LayoutParams(-1, ctx.dp(52))
                    .apply { topMargin = ctx.dp(14) }
            })
            about.addView(ctx.primaryButton("Cek Pembaruan") {
                Updater.check(act, manual = true)
            }.apply {
                layoutParams = LinearLayout.LayoutParams(-1, ctx.dp(52))
                    .apply { topMargin = ctx.dp(8); bottomMargin = 0 }
            })
            box.addView(about)
        }
}

class DeveloperFragment : Fragment() {
    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View =
        moreScreen(inflater, container, "Nezha Valkyrie Soft", "Developer",
            "Tim NurQalam", R.drawable.ic3d3_tentang) { box, act ->
            val ctx = requireContext()
            fun orang(foto: Int, nama: String, peran: String, fokusY: Float = 0.5f): View {
                val card = ctx.card()
                card.orientation = LinearLayout.HORIZONTAL
                card.gravity = Gravity.CENTER_VERTICAL
                card.addView(ImageView(ctx).apply {
                    setImageResource(foto)
                    // Object-fit cover dengan titik fokus wajah:
                    // geser crop vertikal agar wajah pas di tengah frame.
                    scaleType = ImageView.ScaleType.MATRIX
                    post {
                        val d = drawable ?: return@post
                        val scale = maxOf(
                            width.toFloat() / d.intrinsicWidth,
                            height.toFloat() / d.intrinsicHeight
                        )
                        val dx = (width - d.intrinsicWidth * scale) / 2f
                        val dy = height / 2f -
                            d.intrinsicHeight * scale * fokusY
                        imageMatrix = android.graphics.Matrix().apply {
                            setScale(scale, scale); postTranslate(dx, dy)
                        }
                    }
                    contentDescription = nama
                    layoutParams = LinearLayout.LayoutParams(ctx.dp(72), ctx.dp(72))
                        .apply { rightMargin = ctx.dp(14) }
                    clipToOutline = true
                    outlineProvider = object : android.view.ViewOutlineProvider() {
                        override fun getOutline(
                            view: View, outline: android.graphics.Outline
                        ) {
                            outline.setRoundRect(
                                0, 0, view.width, view.height, ctx.dp(20).toFloat())
                        }
                    }
                })
                card.addView(LinearLayout(ctx).apply {
                    orientation = LinearLayout.VERTICAL
                    layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
                    addView(TextView(ctx).apply {
                        text = nama; textSize = 18f
                        typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                        setTextColor(ctx.color(R.color.text))
                    })
                    addView(TextView(ctx).apply {
                        text = peran; textSize = 14f
                        setTextColor(ctx.color(R.color.accent))
                        layoutParams = LinearLayout.LayoutParams(-1, -2)
                            .apply { topMargin = ctx.dp(3) }
                    })
                })
                card.riseIn()
                return card
            }
            box.addView(orang(
                R.drawable.foto_dadan, "Dadan Hidayat", "Developer & Maintainer"))
            box.addView(orang(
                R.drawable.foto_nabila, "Nabila Putri Auliya", "UI/UX Designer"))
            box.addView(orang(
                R.drawable.foto_hendry, "Hendry Ramadhan", "Visual Designer", fokusY = 0.16f))

            box.addView(ctx.sectionHeader("Donasi"))
            val donasi = ctx.card()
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
                if (i > 0) donasi.addView(ctx.hairline())
                donasi.addView(ctx.listRow(null, label, nomor) {
                    if (nomor != "-") salin(label, nomor)
                })
            }
            box.addView(donasi)
            box.addView(TextView(ctx).apply {
                text = "Nezha Valkyrie Soft"
                textSize = 13f; gravity = Gravity.CENTER
                setTextColor(ctx.color(R.color.muted))
                layoutParams = LinearLayout.LayoutParams(-1, -2)
                    .apply { topMargin = ctx.dp(16) }
            })
        }
}
