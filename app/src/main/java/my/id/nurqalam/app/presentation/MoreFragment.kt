package my.id.nurqalam.app.presentation

import android.graphics.Typeface
import android.os.Bundle
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import androidx.fragment.app.Fragment
import my.id.nurqalam.app.BuildConfig
import my.id.nurqalam.app.R
import my.id.nurqalam.app.data.Updater
import my.id.nurqalam.app.domain.DOA_HARIAN
import my.id.nurqalam.app.domain.Zakat

class MoreFragment : Fragment() {
    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        val view = inflater.inflate(R.layout.fragment_more, container, false)
        val root = view.findViewById<LinearLayout>(R.id.root)
        val ctx = requireContext(); val act = requireActivity() as MainActivity

        root.addView(ctx.pageHeader(
            "NurQalam", "Lainnya",
            "Fitur, kalkulator zakat & doa harian", R.drawable.ic3d_sedekah
        ))

        root.addView(ctx.featureGrid(listOf(
            Feature(R.drawable.ic3d_calendar, "Semua Fitur") { act.push(LibraryFragment()) },
            Feature(R.drawable.ic3d_qibla, "Kiblat") { act.push(QiblaFragment()) },
            Feature(R.drawable.ic3d_quran, "Panduan") { act.push(LibraryFragment()) },
            Feature(R.drawable.ic3d_sedekah, "Sedekah") { act.push(RamadhanFragment()) }
        )))

        // ── Kalkulator zakat ─────────────────────────────────────────────
        root.addView(ctx.sectionHeader("Kalkulator Zakat", "Nisab 85 gram emas, kadar 2,5%"))
        fun num(e: EditText) = e.text.toString().filter { it.isDigit() }.toLongOrNull() ?: 0L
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
        root.addView(zakat)

        // ── Doa harian ───────────────────────────────────────────────────
        root.addView(ctx.sectionHeader("Doa Harian"))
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
            root.addView(card)
        }

        // ── Tentang ──────────────────────────────────────────────────────
        root.addView(ctx.sectionHeader("Tentang"))
        val about = ctx.card()
        about.addView(ctx.row("Versi", BuildConfig.VERSION_NAME))
        about.addView(ctx.hairline())
        about.addView(ctx.row("Jadwal sholat", "Aladhan • Kemenag"))
        about.addView(ctx.hairline())
        about.addView(ctx.row("Data Qur'an", "equran.id"))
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
        root.addView(about)
        return view
    }
}
