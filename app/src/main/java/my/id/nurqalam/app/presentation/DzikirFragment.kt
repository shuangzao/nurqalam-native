package my.id.nurqalam.app.presentation

import android.content.Context
import android.graphics.Typeface
import android.os.Bundle
import android.os.VibrationEffect
import android.os.Vibrator
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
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

        root.addView(ctx.pageHeader(
            "Tasbih Digital", "Dzikir",
            "Ketuk lingkaran untuk menghitung", R.drawable.ic3d2_dzikir
        ))

        var index = repo.intGet("dzikir_index").coerceIn(0, bacaan.lastIndex)
        var count = repo.intGet("dzikir_count")
        var target = if (repo.intGet("dzikir_target", 33) == 100) 100 else 33

        val arab = TextView(ctx).apply {
            textSize = 36f; gravity = Gravity.CENTER; setLineSpacing(0f, 1.6f)
            setTextColor(ctx.color(R.color.text))
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = ctx.dp(6) }
        }
        val latin = TextView(ctx).apply {
            textSize = 16f; gravity = Gravity.CENTER
            typeface = Typeface.create("sans-serif", Typeface.ITALIC)
            setTextColor(ctx.color(R.color.accent))
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = ctx.dp(22) }
        }
        root.addView(arab); root.addView(latin)

        // ── Lingkaran hitung ─────────────────────────────────────────────
        val ring = RingView(ctx)
        val counter = TextView(ctx).apply {
            textSize = 76f; gravity = Gravity.CENTER; fontFeatureSettings = "tnum"
            typeface = Typeface.create("sans-serif-light", Typeface.NORMAL)
            setTextColor(ctx.color(R.color.text))
        }
        val targetLabel = TextView(ctx).apply {
            textSize = 13f; gravity = Gravity.CENTER
            letterSpacing = 0.12f
            setTextColor(ctx.color(R.color.muted))
        }
        val circle = FrameLayout(ctx).apply {
            isClickable = true; isFocusable = true
            layoutParams = LinearLayout.LayoutParams(ctx.dp(272), ctx.dp(272)).apply {
                gravity = Gravity.CENTER_HORIZONTAL; bottomMargin = ctx.dp(24)
            }
            addView(ring, FrameLayout.LayoutParams(-1, -1))
            addView(LinearLayout(ctx).apply {
                orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER
                layoutParams = FrameLayout.LayoutParams(-1, -1, Gravity.CENTER)
                addView(counter); addView(targetLabel)
            })
        }
        root.addView(circle)

        fun render(pop: Boolean = false) {
            arab.text = bacaan[index].second
            latin.text = bacaan[index].first
            counter.text = count.toString()
            targetLabel.text = "DARI $target"
            ring.progress = if (target > 0) count.toFloat() / target else 0f
            if (pop) counter.animate().scaleX(1.14f).scaleY(1.14f).setDuration(85)
                .withEndAction {
                    counter.animate().scaleX(1f).scaleY(1f).setDuration(130).start()
                }.start()
            repo.intSet("dzikir_index", index)
            repo.intSet("dzikir_count", count)
            repo.intSet("dzikir_target", target)
        }

        circle.setOnClickListener {
            count++
            if (count >= target) {
                val vib = ctx.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
                vib.vibrate(VibrationEffect.createOneShot(200, VibrationEffect.DEFAULT_AMPLITUDE))
                count = 0; index = (index + 1) % bacaan.size
                circle.snack("Target tercapai, lanjut ${bacaan[index].first}")
            }
            render(pop = true)
        }

        root.addView(ctx.chipRow(
            listOf("Target 33", "Target 100", "Ulangi"),
            selected = if (target == 100) 1 else 0
        ) { i ->
            when (i) { 0 -> target = 33; 1 -> target = 100; else -> count = 0 }
            render()
        })

        root.addView(ctx.sectionHeader("Pilih Bacaan"))
        val list = ctx.card()
        bacaan.forEachIndexed { i, (latinText, arabText) ->
            if (i > 0) list.addView(ctx.hairline())
            list.addView(LinearLayout(ctx).apply {
                orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                setPadding(0, ctx.dp(13), 0, ctx.dp(13))
                isClickable = true; pressScale()
                setOnClickListener { index = i; count = 0; render() }
                addView(LinearLayout(ctx).apply {
                    orientation = LinearLayout.VERTICAL
                    layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
                    addView(TextView(ctx).apply {
                        text = latinText; textSize = 16f
                        typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                        setTextColor(ctx.color(if (i == index) R.color.accent else R.color.text))
                    })
                })
                addView(TextView(ctx).apply {
                    text = arabText; textSize = 20f
                    setTextColor(ctx.color(R.color.muted))
                })
                if (i == index) addView(TextView(ctx).apply {
                    text = "●"; textSize = 12f
                    setTextColor(ctx.color(R.color.accent))
                    layoutParams = LinearLayout.LayoutParams(-2, -2).apply { leftMargin = ctx.dp(12) }
                })
            })
        }
        root.addView(list)
        render()
        return view
    }
}
