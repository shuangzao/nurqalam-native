package my.id.nurqalam.app.presentation

import android.graphics.Typeface
import android.os.Bundle
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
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
            root.addView(ctx.listRow(k.icon, k.title, k.desc, k.open))
        }
        root.addView(ctx.ornament())
        root.addView(TextView(ctx).apply {
            text = "\"Sebaik-baik kalian adalah yang belajar Al-Qur'an dan mengajarkannya.\" — HR. Bukhari"
            textSize = 14f; gravity = Gravity.CENTER; setLineSpacing(0f, 1.55f)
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
            val hasil = TextView(ctx).apply {
                textSize = 16f; setLineSpacing(0f, 1.55f); fontFeatureSettings = "tnum"
                setTextColor(ctx.color(R.color.accent))
                layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = ctx.dp(6) }
            }
            zakat.addView(ctx.primaryButton("Hitung Zakat") {
                val hargaEmas = num(emas)
                hasil.text = when {
                    hargaEmas <= 0 && num(beras) <= 0 -> "Isi harga emas dan/atau harga beras dulu."
                    else -> buildString {
                        if (hargaEmas > 0) {
                            appendLine("Nisab emas (85 g): ${rupiah(85 * hargaEmas)}")
                            appendLine("Zakat mal 2,5%: ${rupiah(Zakat.mal(num(harta), hargaEmas))}")
                            appendLine("Zakat profesi/bulan: ${rupiah(Zakat.profesi(num(gaji), hargaEmas))}")
                        }
                        if (num(beras) > 0)
                            append("Zakat fitrah (2,5 kg/jiwa): ${rupiah(Zakat.fitrah(num(jiwa).toInt(), num(beras)))}")
                    }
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
                    text = doa.latin; textSize = 14f; setLineSpacing(0f, 1.5f)
                    typeface = Typeface.create("sans-serif", Typeface.ITALIC)
                    setTextColor(ctx.color(R.color.accent))
                })
                card.addView(TextView(ctx).apply {
                    text = doa.arti; textSize = 14f; setLineSpacing(0f, 1.55f)
                    setTextColor(ctx.color(R.color.muted))
                    layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = ctx.dp(6) }
                })
                box.addView(card)
            }
        }
}

class TentangFragment : Fragment() {
    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View =
        moreScreen(inflater, container, "NurQalam", "Tentang & Pembaruan",
            "Versi, sumber data & cek update", R.drawable.ic3d3_tentang) { box, act ->
            val ctx = requireContext()
            val about = ctx.card()
            about.addView(ctx.row("Versi", BuildConfig.VERSION_NAME))
            about.addView(ctx.hairline())
            about.addView(ctx.row("Jadwal sholat", "Aladhan • Kemenag"))
            about.addView(ctx.hairline())
            about.addView(ctx.row("Data Qur'an", "equran.id"))
            about.addView(ctx.hairline())
            about.addView(ctx.row("Murottal per ayat", "Al-Afasi • equran.id"))
            about.addView(ctx.tonalButton("Cek Pembaruan") {
                Updater.check(act, manual = true)
            }.apply {
                layoutParams = LinearLayout.LayoutParams(-1, ctx.dp(52)).apply { topMargin = ctx.dp(14) }
            })
            about.addView(TextView(ctx).apply {
                text = "NurQalam — cahaya pena, menemani ibadah harian."
                textSize = 13f; gravity = Gravity.CENTER
                setTextColor(ctx.color(R.color.muted))
                layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = ctx.dp(8) }
            })
            box.addView(about)
        }
}
