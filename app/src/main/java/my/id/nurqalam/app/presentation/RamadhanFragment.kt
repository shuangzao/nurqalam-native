package my.id.nurqalam.app.presentation

import android.graphics.Typeface
import android.os.Bundle
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import androidx.fragment.app.Fragment
import com.google.android.material.checkbox.MaterialCheckBox
import com.google.android.material.progressindicator.LinearProgressIndicator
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

        root.addView(ctx.pageHeader(
            "Bulan Suci", "Ramadhan",
            "Puasa, tarawih, khatam & sedekah — tersimpan di HP kamu",
            R.drawable.ic3d_moon
        ))

        // ── Hero progress ────────────────────────────────────────────────
        val hero = ctx.heroCard()
        hero.addView(TextView(ctx).apply {
            text = "PERJALANAN RAMADHAN"; textSize = 11f; letterSpacing = 0.18f
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            setTextColor(ctx.color(R.color.accent))
        })
        val summary = TextView(ctx).apply {
            textSize = 30f; fontFeatureSettings = "tnum"
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            setTextColor(ctx.color(R.color.text))
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = ctx.dp(8) }
        }
        hero.addView(summary)
        val progress = LinearProgressIndicator(ctx).apply {
            max = 60
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply {
                topMargin = ctx.dp(14); bottomMargin = ctx.dp(6)
            }
        }
        hero.addView(progress)
        val progressLabel = TextView(ctx).apply {
            textSize = 13f; setTextColor(0xFFBFE3D2.toInt())
        }
        hero.addView(progressLabel)
        root.addView(hero)

        fun counts(): Pair<Int, Int> {
            var puasa = 0; var tarawih = 0
            for (d in 1..30) {
                if (repo.trackerGet("puasa_$d")) puasa++
                if (repo.trackerGet("tarawih_$d")) tarawih++
            }
            return puasa to tarawih
        }
        fun refresh() {
            val (puasa, tarawih) = counts()
            summary.text = "Puasa $puasa/30 • Tarawih $tarawih/30"
            progress.progress = puasa + tarawih
            progressLabel.text = when {
                puasa + tarawih >= 60 -> "Masya Allah, Ramadhan tuntas."
                puasa + tarawih == 0 -> "Ketuk hari di bawah untuk mulai mencatat."
                else -> "${60 - puasa - tarawih} catatan lagi menuju tuntas."
            }
        }

        // ── Grid 30 hari ─────────────────────────────────────────────────
        root.addView(ctx.sectionHeader("Catatan 30 Hari", "Pilih mode, lalu ketuk hari untuk menandai"))
        var mode = "puasa"
        val gridBox = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
        fun renderGrid() {
            gridBox.clear()
            for (chunk in (1..30).chunked(6)) {
                gridBox.addView(LinearLayout(ctx).apply {
                    orientation = LinearLayout.HORIZONTAL
                    layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = ctx.dp(10) }
                    chunk.forEach { d ->
                        val done = repo.trackerGet("${mode}_$d")
                        addView(FrameLayout(ctx).apply {
                            setBackgroundResource(
                                if (done) R.drawable.bg_circle_gold else R.drawable.bg_circle
                            )
                            isClickable = true; isFocusable = true; pressScale()
                            layoutParams = LinearLayout.LayoutParams(0, ctx.dp(52), 1f).apply {
                                setMargins(ctx.dp(4), 0, ctx.dp(4), 0)
                            }
                            addView(TextView(ctx).apply {
                                text = if (done) "✓" else "$d"
                                textSize = 16f; gravity = Gravity.CENTER
                                fontFeatureSettings = "tnum"
                                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                                setTextColor(ctx.color(if (done) R.color.accent else R.color.muted))
                                layoutParams = FrameLayout.LayoutParams(-1, -1, Gravity.CENTER)
                            })
                            setOnClickListener {
                                repo.trackerSet("${mode}_$d", !done)
                                renderGrid(); refresh()
                            }
                        })
                    }
                })
            }
        }
        root.addView(ctx.chipRow(listOf("Puasa", "Tarawih")) { i ->
            mode = if (i == 0) "puasa" else "tarawih"; renderGrid()
        })
        root.addView(gridBox)
        renderGrid()

        // ── Amal hari ini ────────────────────────────────────────────────
        val todayKey = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        root.addView(ctx.sectionHeader("Amal Hari Ini"))
        val amal = ctx.card()
        listOf("Sholat 5 waktu", "Tilawah Qur'an", "Dzikir pagi & petang", "Sedekah", "Sholat dhuha")
            .forEachIndexed { i, item ->
                if (i > 0) amal.addView(ctx.hairline())
                amal.addView(MaterialCheckBox(ctx).apply {
                    text = item; textSize = 16f
                    setTextColor(ctx.color(R.color.text))
                    setPadding(0, ctx.dp(8), 0, ctx.dp(8))
                    isChecked = repo.trackerGet("amal_${todayKey}_$item")
                    setOnCheckedChangeListener { _, v -> repo.trackerSet("amal_${todayKey}_$item", v) }
                })
            }
        root.addView(amal)

        // ── Target khatam ────────────────────────────────────────────────
        root.addView(ctx.sectionHeader("Target Khatam"))
        val khatam = ctx.card()
        val juzLabel = TextView(ctx).apply {
            textSize = 24f; fontFeatureSettings = "tnum"
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            setTextColor(ctx.color(R.color.text))
        }
        val juzProgress = LinearProgressIndicator(ctx).apply {
            max = 30
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply {
                topMargin = ctx.dp(12); bottomMargin = ctx.dp(16)
            }
        }
        fun renderKhatam() {
            val juz = repo.intGet("khatam_juz").coerceIn(0, 30)
            juzLabel.text = "$juz dari 30 juz" +
                if (juz >= 30) " — khatam, alhamdulillah" else " • sisa ${30 - juz} juz"
            juzProgress.progress = juz
        }
        khatam.addView(juzLabel); khatam.addView(juzProgress)
        khatam.addView(LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            addView(ctx.tonalButton("− Juz") {
                repo.intSet("khatam_juz", (repo.intGet("khatam_juz") - 1).coerceAtLeast(0)); renderKhatam()
            }.apply {
                layoutParams = LinearLayout.LayoutParams(0, ctx.dp(52), 1f).apply { rightMargin = ctx.dp(8) }
            })
            addView(ctx.primaryButton("+ Juz selesai") {
                repo.intSet("khatam_juz", (repo.intGet("khatam_juz") + 1).coerceAtMost(30)); renderKhatam()
            }.apply {
                layoutParams = LinearLayout.LayoutParams(0, ctx.dp(52), 1f)
            })
        })
        khatam.addView(TextView(ctx).apply {
            text = "Target: 1 juz per hari selama Ramadhan."
            textSize = 13f; setTextColor(ctx.color(R.color.muted))
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = ctx.dp(10) }
        })
        root.addView(khatam); renderKhatam()

        // ── Sedekah tracker ──────────────────────────────────────────────
        root.addView(ctx.sectionHeader("Sedekah"))
        val sedekah = ctx.card()
        sedekah.addView(ctx.eyebrow("Total sedekah Ramadhan"))
        val sedekahLabel = TextView(ctx).apply {
            textSize = 28f; fontFeatureSettings = "tnum"
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            setTextColor(ctx.color(R.color.accent))
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = ctx.dp(14) }
        }
        fun renderSedekah() {
            sedekahLabel.text = rupiah(repo.intGet("sedekah_total").toLong())
        }
        sedekah.addView(sedekahLabel)
        val nominal = ctx.inputField("Nominal sedekah (Rp)", number = true)
        sedekah.addView(nominal)
        sedekah.addView(ctx.primaryButton("Catat Sedekah") {
            val v = nominal.text.toString().filter { it.isDigit() }.toIntOrNull() ?: 0
            if (v > 0) {
                repo.intSet("sedekah_total", repo.intGet("sedekah_total") + v)
                nominal.setText(""); renderSedekah()
            }
        }.apply { layoutParams = LinearLayout.LayoutParams(-1, ctx.dp(52)) })
        root.addView(sedekah); renderSedekah()

        refresh()
        return view
    }
}
