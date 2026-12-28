package my.id.nurqalam.app.presentation

import android.os.Bundle
import android.text.InputType
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import com.google.android.material.button.MaterialButton
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.ContextCompat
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
        root.addView(ctx.heroIcon(R.drawable.ic3d_sedekah))
        root.addView(ctx.title("Lainnya"))
        root.addView(ctx.sub("Kalkulator zakat, doa harian & pembaruan"))
        root.addView(ctx.sectionHeader("Kategori Fitur"))
        root.addView(ctx.featureGrid(listOf(
            Feature(R.drawable.ic3d_calendar, "Semua Fitur") { act.push(LibraryFragment()) },
            Feature(R.drawable.ic3d_qibla, "Kiblat") { act.push(QiblaFragment()) },
            Feature(R.drawable.ic3d_quran, "Panduan") { act.push(LibraryFragment()) },
            Feature(R.drawable.ic3d_sedekah, "Sedekah") { act.push(RamadhanFragment()) }
        )))
        root.addView(ctx.sectionHeader("Kalkulator"))

        fun input(hint: String): EditText = EditText(ctx).apply {
            this.hint = hint; inputType = InputType.TYPE_CLASS_NUMBER; setSingleLine()
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = ctx.dp(8) }
        }
        fun num(e: EditText) = e.text.toString().filter { it.isDigit() }.toLongOrNull() ?: 0L

        val zakat = ctx.card()
        zakat.addView(ctx.title("Kalkulator Zakat", 19f))
        val harta = input("Total harta (Rp) — zakat mal")
        val gaji = input("Gaji per bulan (Rp) — zakat profesi")
        val emas = input("Harga emas per gram (Rp)")
        val jiwa = input("Jumlah jiwa — zakat fitrah")
        val beras = input("Harga beras per kg (Rp)")
        val hasil = TextView(ctx).apply {
            textSize = 16f; setTextColor(ContextCompat.getColor(ctx, R.color.accent))
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = ctx.dp(8) }
        }
        zakat.addView(harta); zakat.addView(gaji); zakat.addView(emas); zakat.addView(jiwa); zakat.addView(beras)
        zakat.addView(MaterialButton(ctx).apply {
            text = "Hitung Zakat"
            setOnClickListener {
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
            }
        })
        zakat.addView(hasil)
        zakat.addView(ctx.sub("Nisab 85 gram emas, kadar 2,5%. Fitrah 2,5 kg beras per jiwa."))
        root.addView(zakat)

        root.addView(ctx.sectionHeader("Doa Harian"))
        DOA_HARIAN.forEach { doa ->
            val card = ctx.card()
            card.addView(ctx.title(doa.judul, 17f))
            card.addView(TextView(ctx).apply {
                text = doa.arab; textSize = 24f; gravity = Gravity.END; setLineSpacing(0f, 1.6f)
                setTextColor(ContextCompat.getColor(ctx, R.color.text))
                layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = ctx.dp(6); bottomMargin = ctx.dp(6) }
            })
            card.addView(TextView(ctx).apply {
                text = doa.latin; textSize = 14f
                setTextColor(ContextCompat.getColor(ctx, R.color.accent))
            })
            card.addView(TextView(ctx).apply {
                text = doa.arti; textSize = 14f
                setTextColor(ContextCompat.getColor(ctx, R.color.muted))
            })
            root.addView(card)
        }

        val about = ctx.card()
        about.addView(ctx.title("Tentang", 19f))
        about.addView(ctx.row("Versi", BuildConfig.VERSION_NAME))
        about.addView(MaterialButton(ctx).apply {
            text = "Cek Pembaruan"
            setOnClickListener { Updater.check(act, manual = true) }
        })
        about.addView(ctx.sub("NurQalam edisi Ramadhan. Jadwal: Aladhan (Kemenag). Qur'an: equran.id."))
        root.addView(about)
        return view
    }
}
