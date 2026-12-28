package my.id.nurqalam.app.presentation

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.CheckBox
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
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
            amal.addView(CheckBox(ctx).apply {
                text = item; textSize = 16f
                setTextColor(ContextCompat.getColor(ctx, R.color.text))
                isChecked = repo.trackerGet("amal_${todayKey}_$item")
                setOnCheckedChangeListener { _, v -> repo.trackerSet("amal_${todayKey}_$item", v) }
            })
        }
        root.addView(amal)
        for (d in 1..30) {
            val card = ctx.card()
            card.addView(ctx.title("Hari ke-$d", 17f))
            card.addView(CheckBox(ctx).apply {
                text = "Puasa"; textSize = 16f
                setTextColor(ContextCompat.getColor(ctx, R.color.text))
                isChecked = repo.trackerGet("puasa_$d")
                setOnCheckedChangeListener { _, v -> repo.trackerSet("puasa_$d", v); refresh() }
            })
            card.addView(CheckBox(ctx).apply {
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
