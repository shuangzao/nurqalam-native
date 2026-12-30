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
import my.id.nurqalam.app.presentation.components.noorBg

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

        root.addView(ctx.sceneHeader(
            R.drawable.scene_mosque, "Tasbih Digital", "Dzikir",
            "Ketuk lingkaran untuk menghitung", heightDp = 340, pillEyebrow = true,
            topBar = ctx.aaHeaderRow {
                ReadingSettings.showSheet(ctx, "dzikir") {
                    (activity as? MainActivity)?.refreshFragment(
                        this@DzikirFragment, DzikirFragment())
                }
            }
        ))

        var index = repo.intGet("dzikir_index").coerceIn(0, bacaan.lastIndex)
        var count = repo.intGet("dzikir_count")
        var target = if (repo.intGet("dzikir_target", 33) == 100) 100 else 33

        val arab = TextView(ctx).apply {
            textSize = ReadingSettings.scaledArab(ctx, 36f)
            gravity = Gravity.CENTER; typeface = ReadingSettings.typeface(ctx)
            setLineSpacing(0f, ReadingSettings.lineHeight(ctx))
            setTextColor(ctx.color(R.color.text))
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = ctx.dp(6) }
        }
        val latin = TextView(ctx).apply {
            textSize = ReadingSettings.scaledLatin(ctx, 16f)
            gravity = Gravity.CENTER
            visibility = if (ReadingSettings.showLatin(ctx))
                View.VISIBLE else View.GONE
            setLineSpacing(0f, ReadingSettings.lineHeight(ctx))
            typeface = Typeface.create("sans-serif", Typeface.ITALIC)
            setTextColor(ctx.color(R.color.accent))
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = ctx.dp(22) }
        }
        val bacaanWrap = FrameLayout(ctx).apply {
            layoutParams = LinearLayout.LayoutParams(-1, -2)
        }
        val bacaanCard = ctx.card().ornamentEdges(0.4f)
        bacaanCard.layoutParams = FrameLayout.LayoutParams(-1, -2).apply {
            topMargin = ctx.dp(24)
        }
        bacaanCard.inner.setPadding(ctx.dp(18), ctx.dp(28), ctx.dp(18), ctx.dp(14))
        bacaanCard.addView(arab); bacaanCard.addView(latin)
        bacaanWrap.addView(bacaanCard)
        bacaanWrap.addView(android.widget.ImageView(ctx).apply {
            setImageResource(R.drawable.ornament_mihrab)
            scaleType = android.widget.ImageView.ScaleType.FIT_CENTER
            alpha = 0.9f
            layoutParams = FrameLayout.LayoutParams(ctx.dp(150), ctx.dp(58),
                Gravity.TOP or Gravity.CENTER_HORIZONTAL)
        })
        bacaanWrap.addView(FrameLayout(ctx).apply {
            setBackgroundResource(R.drawable.bg_glass_circle)
            layoutParams = FrameLayout.LayoutParams(ctx.dp(42), ctx.dp(42),
                Gravity.TOP or Gravity.CENTER_HORIZONTAL).apply {
                topMargin = ctx.dp(7)
            }
            addView(android.widget.ImageView(ctx).apply {
                setImageResource(R.drawable.ic_ref_masjid)
                scaleType = android.widget.ImageView.ScaleType.FIT_CENTER
                layoutParams = FrameLayout.LayoutParams(ctx.dp(27), ctx.dp(27),
                    Gravity.CENTER)
            })
        })
        root.addView(bacaanWrap)

        // ── Lingkaran hitung ─────────────────────────────────────────────
        val ring = RingView(ctx)
        val counter = TextView(ctx).apply {
            textSize = 76f; gravity = Gravity.CENTER; fontFeatureSettings = "tnum"
            typeface = Typeface.create("sans-serif-light", Typeface.NORMAL)
            setTextColor(ctx.color(R.color.text))
        }
        val targetLabel = TextView(ctx).apply {
            textSize = 12.5f; gravity = Gravity.CENTER
            letterSpacing = 0.12f
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            setTextColor(ctx.color(R.color.accent))
            setBackgroundResource(R.drawable.bg_chip_pill)
            setPadding(ctx.dp(14), ctx.dp(6), ctx.dp(14), ctx.dp(6))
            layoutParams = LinearLayout.LayoutParams(-2, -2)
                .apply { gravity = Gravity.CENTER_HORIZONTAL; topMargin = ctx.dp(8) }
        }
        val circle = FrameLayout(ctx).apply {
            isClickable = true; isFocusable = true
            layoutParams = LinearLayout.LayoutParams(ctx.dp(272), ctx.dp(272)).apply {
                gravity = Gravity.CENTER_HORIZONTAL; bottomMargin = ctx.dp(24)
            }
            background = android.graphics.drawable.GradientDrawable(
                android.graphics.drawable.GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(0xE61C4633.toInt(), 0xCC0A2018.toInt(), 0xE605140E.toInt())
            ).apply {
                shape = android.graphics.drawable.GradientDrawable.OVAL
                setStroke(ctx.dp(3), 0xCCE8C476.toInt())
            }
            elevation = ctx.dp(10).toFloat()
            addView(ring, FrameLayout.LayoutParams(-1, -1))
            addView(LinearLayout(ctx).apply {
                orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER
                layoutParams = FrameLayout.LayoutParams(-1, -1, Gravity.CENTER)
                addView(counter); addView(targetLabel)
            })
        }
        root.addView(circle)

        fun render(pop: Boolean = false) {
            arab.text = if (ReadingSettings.tajwid(ctx))
                ReadingSettings.tajwidColorize(ctx, bacaan[index].second)
            else bacaan[index].second
            latin.text = bacaan[index].first
            counter.text = count.toString()
            val pct = if (target > 0) count * 100 / target else 0
            targetLabel.text = "DARI $target • $pct%"
            counter.setTextColor(ctx.color(R.color.text))
            ring.progress = if (target > 0) count.toFloat() / target else 0f
            if (pop) counter.animate().scaleX(1.14f).scaleY(1.14f).setDuration(85)
                .withEndAction {
                    counter.animate().scaleX(1f).scaleY(1f).setDuration(130).start()
                }.start()
            repo.intSet("dzikir_index", index)
            repo.intSet("dzikir_count", count)
            repo.intSet("dzikir_target", target)
        }

        // Overlay selebrasi target tercapai
        val celebrate = TextView(ctx).apply {
            text = "۞\nTarget Tercapai"
            textSize = 26f; gravity = Gravity.CENTER
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            setTextColor(ctx.color(R.color.accent))
            visibility = View.GONE
            layoutParams = FrameLayout.LayoutParams(-1, -2, Gravity.CENTER)
        }
        circle.addView(celebrate)
        fun selebrasi() {
            celebrate.visibility = View.VISIBLE
            celebrate.alpha = 0f; celebrate.scaleX = 0.6f; celebrate.scaleY = 0.6f
            celebrate.animate().alpha(1f).scaleX(1.12f).scaleY(1.12f)
                .setDuration(380)
                .setInterpolator(android.view.animation.OvershootInterpolator(2.4f))
                .withEndAction {
                    celebrate.animate().alpha(0f).scaleX(1.3f).scaleY(1.3f)
                        .setStartDelay(650).setDuration(420)
                        .withEndAction { celebrate.visibility = View.GONE }
                        .start()
                }.start()
            // Partikel emas menyebar dari lingkaran
            val warna = intArrayOf(0xFFD6B25E.toInt(), 0xFF4CAF7D.toInt(),
                0xFFFFFFFF.toInt())
            repeat(18) { i ->
                val dot = View(ctx).apply {
                    background = ctx.noorBg(warna[i % 3], 999)
                    layoutParams = FrameLayout.LayoutParams(ctx.dp(8), ctx.dp(8),
                        Gravity.CENTER)
                }
                circle.addView(dot)
                val ang = Math.PI * 2 * i / 18
                dot.animate()
                    .translationX((kotlin.math.cos(ang) * ctx.dp(128)).toFloat())
                    .translationY((kotlin.math.sin(ang) * ctx.dp(128)).toFloat())
                    .alpha(0f).setDuration(780)
                    .setInterpolator(android.view.animation.DecelerateInterpolator())
                    .withEndAction { circle.removeView(dot) }.start()
            }
            ring.animate().scaleX(1.06f).scaleY(1.06f).setDuration(220)
                .withEndAction {
                    ring.animate().scaleX(1f).scaleY(1f).setDuration(320).start()
                }.start()
        }
        circle.setOnClickListener {
            count++
            val vib = ctx.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
            if (count >= target) {
                vib.vibrate(VibrationEffect.createWaveform(
                    longArrayOf(0, 90, 60, 140), -1))
                selebrasi()
                count = 0; index = (index + 1) % bacaan.size
                circle.snack("Target tercapai, lanjut ${bacaan[index].first}")
            } else if (count == target / 4 || count == target / 2 ||
                count == target * 3 / 4) {
                vib.vibrate(VibrationEffect.createOneShot(
                    45, VibrationEffect.DEFAULT_AMPLITUDE))
            }
            render(pop = true)
        }

        root.addView(my.id.nurqalam.app.presentation.components.NoorSegmented(
            ctx, listOf("Target 33", "Target 100", "Ulangi"),
            selected = if (target == 100) 1 else 0
        ) { i ->
            when (i) { 0 -> target = 33; 1 -> target = 100; else -> count = 0 }
            render()
        })

        root.addView(ctx.sectionHeader("Pilih Bacaan"))
        val list = ctx.card().ornamentEdges(0.35f)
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
                    if (ReadingSettings.showLatin(ctx)) addView(TextView(ctx).apply {
                        text = latinText
                        textSize = ReadingSettings.scaledLatin(ctx, 16f)
                        typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                        setTextColor(ctx.color(if (i == index) R.color.accent else R.color.text))
                    })
                })
                addView(TextView(ctx).apply {
                    text = if (ReadingSettings.tajwid(ctx))
                        ReadingSettings.tajwidColorize(ctx, arabText) else arabText
                    textSize = ReadingSettings.scaledArab(ctx, 20f)
                    typeface = ReadingSettings.typeface(ctx)
                    setLineSpacing(0f, ReadingSettings.lineHeight(ctx))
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
