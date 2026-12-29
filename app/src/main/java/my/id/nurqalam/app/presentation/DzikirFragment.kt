package my.id.nurqalam.app.presentation

import android.content.Context
import android.content.res.ColorStateList
import android.os.Bundle
import android.os.VibrationEffect
import android.os.Vibrator
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.fragment.app.Fragment
import my.id.nurqalam.app.R
import my.id.nurqalam.app.data.Repository
import my.id.nurqalam.app.databinding.DzikirBacaanRowBinding
import my.id.nurqalam.app.databinding.DzikirChipBinding
import my.id.nurqalam.app.databinding.DzikirHairlineBinding
import my.id.nurqalam.app.databinding.DzikirParticleBinding
import my.id.nurqalam.app.databinding.FragmentDzikirBinding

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
        val binding = FragmentDzikirBinding.inflate(inflater, container, false)
        val ctx = requireContext(); val repo = Repository(ctx)

        binding.aaButton.pressScale()
        binding.aaButton.setOnClickListener {
            ReadingSettings.showSheet(ctx, "dzikir") {
                parentFragmentManager.beginTransaction()
                    .replace(R.id.container, DzikirFragment()).commit()
            }
        }
        binding.header.headerEyebrow.text = "TASBIH DIGITAL"
        binding.header.headerTitle.text = "Dzikir"
        binding.header.headerSub.visibility = View.VISIBLE
        binding.header.headerSub.text = "Ketuk lingkaran untuk menghitung"
        binding.header.headerIcon.visibility = View.VISIBLE
        binding.header.headerIcon.setImageResource(R.drawable.ic3d2_dzikir)
        binding.header.root.riseIn()

        var index = repo.intGet("dzikir_index").coerceIn(0, bacaan.lastIndex)
        var count = repo.intGet("dzikir_count")
        var target = if (repo.intGet("dzikir_target", 33) == 100) 100 else 33

        binding.dzikirArab.apply {
            textSize = ReadingSettings.scaledArab(ctx, 36f)
            typeface = ReadingSettings.typeface(ctx)
            setLineSpacing(0f, ReadingSettings.lineHeight(ctx))
        }
        binding.dzikirLatin.apply {
            textSize = ReadingSettings.scaledLatin(ctx, 16f)
            visibility = if (ReadingSettings.showLatin(ctx))
                View.VISIBLE else View.GONE
            setLineSpacing(0f, ReadingSettings.lineHeight(ctx))
        }

        // ── Lingkaran hitung (RingView = custom canvas) ──────────────────
        val ring = RingView(ctx)
        binding.dzikirRing.addView(ring, FrameLayout.LayoutParams(-1, -1))
        val circle = binding.dzikirCircle
        val counter = binding.dzikirCounter
        val celebrate = binding.dzikirCelebrate

        fun render(pop: Boolean = false) {
            binding.dzikirArab.text = if (ReadingSettings.tajwid(ctx))
                ReadingSettings.tajwidColorize(ctx, bacaan[index].second)
            else bacaan[index].second
            binding.dzikirLatin.text = bacaan[index].first
            counter.text = count.toString()
            val pct = if (target > 0) count * 100 / target else 0
            binding.dzikirTarget.text = "DARI $target • $pct%"
            counter.setTextColor(when {
                pct >= 100 -> ctx.color(R.color.green)
                pct >= 75 -> 0xFF4CAF7D.toInt()
                pct >= 50 -> ctx.color(R.color.accent)
                pct >= 25 -> 0xFF8FBF9F.toInt()
                else -> ctx.color(R.color.text)
            })
            ring.progress = if (target > 0) count.toFloat() / target else 0f
            if (pop) counter.animate().scaleX(1.14f).scaleY(1.14f).setDuration(85)
                .withEndAction {
                    counter.animate().scaleX(1f).scaleY(1f).setDuration(130).start()
                }.start()
            repo.intSet("dzikir_index", index)
            repo.intSet("dzikir_count", count)
            repo.intSet("dzikir_target", target)
        }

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
                val dot = DzikirParticleBinding.inflate(inflater, circle, false).root
                dot.backgroundTintList = ColorStateList.valueOf(warna[i % 3])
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

        // Chip target (state terpilih sama seperti NoorChipRow)
        val chipLabels = listOf("Target 33", "Target 100", "Ulangi")
        var chipSelected = if (target == 100) 1 else 0
        val chips = chipLabels.mapIndexed { i, label ->
            val chip = DzikirChipBinding.inflate(inflater, binding.chips.chipRow, false)
            chip.chip.text = label
            chip.chip.pressScale()
            binding.chips.chipRow.addView(chip.root)
            chip.chip
        }
        fun paintChips() {
            chips.forEachIndexed { i, chip ->
                val selected = i == chipSelected
                chip.backgroundTintList = ColorStateList.valueOf(
                    ctx.color(if (selected) R.color.pill else R.color.surface2))
                chip.setTextColor(ctx.color(
                    if (selected) R.color.on_pill else R.color.text))
                chip.strokeColor = ColorStateList.valueOf(ctx.color(R.color.hairline))
                chip.strokeWidth = if (selected) 0 else ctx.dp(1)
            }
        }
        chips.forEachIndexed { i, chip ->
            chip.setOnClickListener {
                chipSelected = i
                paintChips()
                when (i) { 0 -> target = 33; 1 -> target = 100; else -> count = 0 }
                render()
            }
        }
        paintChips()

        binding.sectionBacaan.sectionTitle.text = "Pilih Bacaan"
        binding.sectionBacaan.sectionRosette.addView(
            RosetteView(ctx), FrameLayout.LayoutParams(-1, -1))
        binding.sectionBacaan.root.riseIn()
        val list = binding.bacaanCard.cardInner
        binding.bacaanCard.root.riseIn()
        bacaan.forEachIndexed { i, (latinText, arabText) ->
            if (i > 0) list.addView(
                DzikirHairlineBinding.inflate(inflater, list, false).root)
            val row = DzikirBacaanRowBinding.inflate(inflater, list, false)
            if (ReadingSettings.showLatin(ctx)) {
                row.bacaanLatin.text = latinText
                row.bacaanLatin.textSize = ReadingSettings.scaledLatin(ctx, 16f)
                row.bacaanLatin.setTextColor(ctx.color(
                    if (i == index) R.color.accent else R.color.text))
            } else row.bacaanLatin.visibility = View.GONE
            row.bacaanArab.text = if (ReadingSettings.tajwid(ctx))
                ReadingSettings.tajwidColorize(ctx, arabText) else arabText
            row.bacaanArab.textSize = ReadingSettings.scaledArab(ctx, 20f)
            row.bacaanArab.typeface = ReadingSettings.typeface(ctx)
            row.bacaanArab.setLineSpacing(0f, ReadingSettings.lineHeight(ctx))
            row.bacaanDot.visibility = if (i == index) View.VISIBLE else View.GONE
            row.root.pressScale()
            row.root.setOnClickListener { index = i; count = 0; render() }
            list.addView(row.root)
        }
        render()
        return binding.root.detachFromParent()
    }
}
