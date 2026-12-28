package my.id.nurqalam.app.presentation

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import com.google.android.material.checkbox.MaterialCheckBox
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import com.google.android.material.button.MaterialButton
import android.widget.EditText
import android.text.InputType
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import my.id.nurqalam.app.R
import my.id.nurqalam.app.data.Repository
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class RamadhanFragment : Fragment() {
    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        val view = inflater.inflate(R.layout.fragment_ramadhan, container, false)
        val root = view.findViewById<LinearLayout>(R.id.root)
        val ctx = requireContext(); val repo = Repository(ctx)
        root.addView(ctx.heroIcon(R.drawable.ic3d_moon))
        root.addView(ctx.title("Tracker Ramadhan"))
        root.addView(ctx.sub("Puasa & tarawih 30 hari — tersimpan di HP kamu"))
        val summary = TextView(ctx).apply {
            textSize = 16f; setTextColor(ContextCompat.getColor(ctx, R.color.accent))
        }
        val progress = ProgressBar(ctx, null, android.R.attr.progressBarStyleHorizontal).apply {
            max = 60; layoutParams = LinearLayout.LayoutParams(-1, ctx.dp(10)).apply {
                topMargin = ctx.dp(8); bottomMargin = ctx.dp(16)
            }
        }
        fun refresh() {
            var puasa = 0; var tarawih = 0
            for (d in 1..30) {
                if (repo.trackerGet("puasa_$d")) puasa++
                if (repo.trackerGet("tarawih_$d")) tarawih++
            }
            summary.text = "Puasa $puasa/30 • Tarawih $tarawih/30"
            progress.progress = puasa + tarawih
        }
        root.addView(summary); root.addView(progress)
        val todayKey = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        val amal = ctx.card()
        amal.addView(ctx.title("Amal hari ini", 19f))
        listOf("Sholat 5 waktu", "Tilawah Qur'an", "Dzikir pagi & petang", "Sedekah", "Sholat dhuha").forEach { item ->
            amal.addView(MaterialCheckBox(ctx).apply {
                text = item; textSize = 16f
                setTextColor(ContextCompat.getColor(ctx, R.color.text))
                isChecked = repo.trackerGet("amal_${todayKey}_$item")
                setOnCheckedChangeListener { _, v -> repo.trackerSet("amal_${todayKey}_$item", v) }
            })
        }
        root.addView(amal)
        // Target khatam
        val khatam = ctx.card()
        khatam.addView(ctx.title("Target Khatam", 19f))
        val juzLabel = TextView(ctx).apply { textSize = 17f; setTextColor(ContextCompat.getColor(ctx, R.color.accent)) }
        fun renderKhatam() {
            val juz = repo.intGet("khatam_juz").coerceIn(0, 30)
            juzLabel.text = "Sudah $juz dari 30 juz" + if (juz >= 30) " — khatam, alhamdulillah" else " • sisa ${30 - juz} juz"
        }
        khatam.addView(juzLabel)
        val khatamRow = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL }
        khatamRow.addView(MaterialButton(ctx).apply { text = "− Juz"; layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
            setOnClickListener { repo.intSet("khatam_juz", (repo.intGet("khatam_juz") - 1).coerceAtLeast(0)); renderKhatam() } })
        khatamRow.addView(MaterialButton(ctx).apply { text = "+ Juz selesai"; layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
            setOnClickListener { repo.intSet("khatam_juz", (repo.intGet("khatam_juz") + 1).coerceAtMost(30)); renderKhatam() } })
        khatam.addView(khatamRow)
        khatam.addView(ctx.sub("Target: 1 juz per hari selama Ramadhan."))
        root.addView(khatam); renderKhatam()
        // Sedekah tracker
        val sedekah = ctx.card()
        sedekah.addView(ctx.title("Sedekah Tracker", 19f))
        val sedekahLabel = TextView(ctx).apply { textSize = 17f; setTextColor(ContextCompat.getColor(ctx, R.color.accent)) }
        fun renderSedekah() { sedekahLabel.text = "Total sedekah Ramadhan: " + rupiah(repo.intGet("sedekah_total").toLong()) }
        sedekah.addView(sedekahLabel)
        val nominal = EditText(ctx).apply { hint = "Nominal sedekah (Rp)"; inputType = InputType.TYPE_CLASS_NUMBER; setSingleLine() }
        sedekah.addView(nominal)
        sedekah.addView(MaterialButton(ctx).apply { text = "Catat Sedekah"
            setOnClickListener {
                val v = nominal.text.toString().filter { it.isDigit() }.toIntOrNull() ?: 0
                if (v > 0) { repo.intSet("sedekah_total", repo.intGet("sedekah_total") + v); nominal.setText(""); renderSedekah() }
            } })
        root.addView(sedekah); renderSedekah()
        for (d in 1..30) {
            val card = ctx.card()
            card.addView(ctx.title("Hari ke-$d", 17f))
            card.addView(MaterialCheckBox(ctx).apply {
                text = "Puasa"; textSize = 16f
                setTextColor(ContextCompat.getColor(ctx, R.color.text))
                isChecked = repo.trackerGet("puasa_$d")
                setOnCheckedChangeListener { _, v -> repo.trackerSet("puasa_$d", v); refresh() }
            })
            card.addView(MaterialCheckBox(ctx).apply {
                text = "Tarawih"; textSize = 16f
                setTextColor(ContextCompat.getColor(ctx, R.color.text))
                isChecked = repo.trackerGet("tarawih_$d")
                setOnCheckedChangeListener { _, v -> repo.trackerSet("tarawih_$d", v); refresh() }
            })
            root.addView(card)
        }
        refresh()
        return view
    }
}
