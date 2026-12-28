package my.id.nurqalam.app.presentation

import android.content.Context
import android.os.Bundle
import android.os.VibrationEffect
import android.os.Vibrator
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import my.id.nurqalam.app.R
import my.id.nurqalam.app.data.Repository

class DzikirFragment : Fragment() {
    private val bacaan = listOf(
        "Subhanallah" to "سُبْحَانَ اللَّهِ",
        "Alhamdulillah" to "الْحَمْدُ لِلَّهِ",
        "Allahu Akbar" to "اللَّهُ أَكْبَرُ",
        "Laa ilaaha illallah" to "لَا إِلَهَ إِلَّا اللَّهُ",
        "Astaghfirullah" to "أَسْتَغْفِرُ اللَّهَ",
        "Allahumma shalli 'ala Muhammad" to "اللَّهُمَّ صَلِّ عَلَى مُحَمَّدٍ"
    )
    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        val view = inflater.inflate(R.layout.fragment_dzikir, container, false)
        val root = view.findViewById<LinearLayout>(R.id.root)
        val ctx = requireContext(); val repo = Repository(ctx)
        root.addView(ctx.heroIcon(R.drawable.ic3d_tasbih))
        root.addView(ctx.title("Dzikir Counter"))
        root.addView(ctx.sub("Ketuk lingkaran untuk menghitung — target 33 / 100"))
        var index = repo.intGet("dzikir_index")
        var count = repo.intGet("dzikir_count")
        var target = if (repo.intGet("dzikir_target", 33) == 100) 100 else 33

        val arab = TextView(ctx).apply {
            textSize = 34f; gravity = Gravity.CENTER
            setTextColor(ContextCompat.getColor(ctx, R.color.text))
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = ctx.dp(16) }
        }
        val latin = TextView(ctx).apply {
            textSize = 18f; gravity = Gravity.CENTER
            setTextColor(ContextCompat.getColor(ctx, R.color.accent))
        }
        val counter = TextView(ctx).apply {
            textSize = 72f; gravity = Gravity.CENTER
            setTextColor(ContextCompat.getColor(ctx, R.color.text))
            fontFeatureSettings = "tnum"
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = ctx.dp(24); bottomMargin = ctx.dp(8) }
        }
        val targetLabel = ctx.sub(""); targetLabel.gravity = Gravity.CENTER
        fun render() {
            arab.text = bacaan[index].second; latin.text = bacaan[index].first
            counter.text = count.toString()
            counter.animate().scaleX(1.12f).scaleY(1.12f).setDuration(90).withEndAction {
                counter.animate().scaleX(1f).scaleY(1f).setDuration(120).start()
            }.start(); targetLabel.text = "target $target"
            repo.intSet("dzikir_index", index); repo.intSet("dzikir_count", count); repo.intSet("dzikir_target", target)
        }
        root.addView(arab); root.addView(latin); root.addView(counter); root.addView(targetLabel)
        root.addView(Button(ctx).apply {
            text = "＋  Hitung"; textSize = 20f
            layoutParams = LinearLayout.LayoutParams(-1, ctx.dp(72)).apply { bottomMargin = ctx.dp(12) }
            setOnClickListener {
                count++
                if (count >= target) {
                    val vib = ctx.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
                    vib.vibrate(VibrationEffect.createOneShot(200, VibrationEffect.DEFAULT_AMPLITUDE))
                    count = 0; index = (index + 1) % bacaan.size
                }
                render()
            }
        })
        val rowBtn = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL }
        rowBtn.addView(Button(ctx).apply {
            text = "Target 33"; layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
            setOnClickListener { target = 33; render() }
        })
        rowBtn.addView(Button(ctx).apply {
            text = "Target 100"; layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
            setOnClickListener { target = 100; render() }
        })
        rowBtn.addView(Button(ctx).apply {
            text = "Ulangi"; layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
            setOnClickListener { count = 0; render() }
        })
        root.addView(rowBtn)
        val list = ctx.card()
        list.addView(ctx.title("Pilih bacaan", 19f))
        bacaan.forEachIndexed { i, (latinText, _) ->
            if (i > 0) list.addView(ctx.hairline())
            list.addView(ctx.row(latinText, if (i == index) "●" else "").apply {
                isClickable = true; setOnClickListener { index = i; count = 0; render() }
            })
        }
        root.addView(list)
        render()
        return view
    }
}
