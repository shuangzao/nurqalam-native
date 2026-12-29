package my.id.nurqalam.app.presentation

import android.content.Context
import android.content.res.ColorStateList
import android.os.Bundle
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.animation.OvershootInterpolator
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import androidx.fragment.app.Fragment
import com.google.android.material.button.MaterialButton
import my.id.nurqalam.app.R
import my.id.nurqalam.app.data.Repository
import my.id.nurqalam.app.databinding.RamadhanAmalBinding
import my.id.nurqalam.app.databinding.RamadhanCardBinding
import my.id.nurqalam.app.databinding.RamadhanCheckRowBinding
import my.id.nurqalam.app.databinding.RamadhanChipBinding
import my.id.nurqalam.app.databinding.RamadhanChipScrollBinding
import my.id.nurqalam.app.databinding.RamadhanDayCellBinding
import my.id.nurqalam.app.databinding.RamadhanDayGridBinding
import my.id.nurqalam.app.databinding.RamadhanDayRowBinding
import my.id.nurqalam.app.databinding.RamadhanHairlineBinding
import my.id.nurqalam.app.databinding.RamadhanHeaderBinding
import my.id.nurqalam.app.databinding.RamadhanHubBinding
import my.id.nurqalam.app.databinding.RamadhanInputBinding
import my.id.nurqalam.app.databinding.RamadhanKhatamBinding
import my.id.nurqalam.app.databinding.RamadhanListRowBinding
import my.id.nurqalam.app.databinding.RamadhanLockRowBinding
import my.id.nurqalam.app.databinding.RamadhanProgressBinding
import my.id.nurqalam.app.databinding.RamadhanPuasaBinding
import my.id.nurqalam.app.databinding.RamadhanRowBinding
import my.id.nurqalam.app.databinding.RamadhanScreenBinding
import my.id.nurqalam.app.databinding.RamadhanSectionHeaderBinding
import my.id.nurqalam.app.databinding.RamadhanSedekahBinding
import my.id.nurqalam.app.databinding.RamadhanSegmentBinding
import my.id.nurqalam.app.databinding.RamadhanSegmentedBinding
import my.id.nurqalam.app.databinding.RamadhanStatPillBinding
import my.id.nurqalam.app.databinding.RamadhanStatRowBinding
import my.id.nurqalam.app.databinding.RamadhanStepperBinding
import my.id.nurqalam.app.databinding.RamadhanSubBinding
import my.id.nurqalam.app.databinding.RamadhanSwitchBinding
import my.id.nurqalam.app.databinding.RamadhanTarawihBinding
import my.id.nurqalam.app.domain.RamadhanLock
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

// ── Ramadhan: hub ringkasan + 5 layar terpisah ───────────────────────────
// Puasa, Tarawih, Khatam, Sedekah, Amal — masing-masing layar sendiri,
// full-bleed (wrapper tanpa padding, spacing per section).
// Struktur UI dari layout XML ramadhan_*; Kotlin hanya inflate/binding/state.

private fun Repository.countDays(prefix: String): Int =
    (1..30).count { trackerGet("${prefix}_$it") }

private fun Repository.longestStreak(prefix: String): Int {
    var best = 0; var run = 0
    for (d in 1..30) {
        if (trackerGet("${prefix}_$d")) { run++; best = maxOf(best, run) } else run = 0
    }
    return best
}

private fun dateKey(offsetDays: Int = 0): String {
    val cal = Calendar.getInstance()
    cal.add(Calendar.DAY_OF_YEAR, offsetDays)
    return SimpleDateFormat("yyyy-MM-dd", Locale.US).format(cal.time)
}

private val AMAL_ITEMS = listOf(
    "Sholat 5 waktu" to "Tepat waktu, berjamaah bila mampu",
    "Tilawah Qur'an" to "Minimal 1 halaman / 1 juz target khatam",
    "Dzikir pagi & petang" to "Al-Ma'tsurat atau dzikir pilihan",
    "Sedekah" to "Walau sedikit, yang penting rutin",
    "Sholat dhuha" to "2–8 rakaat di pagi hari",
    "Tarawih & witir" to "Jangan tinggalkan witir sebelum tidur",
    "Qiyamul lail" to "Bangun sahur sekalian tahajud",
    "Menjaga lisan" to "Tidak ghibah, tidak berkata kasar"
)

private fun bindRamadhanHeader(
    binding: RamadhanHeaderBinding, eyebrow: String, title: String,
    sub: String?, icon: Int?
) {
    binding.headerEyebrow.text = eyebrow.uppercase()
    binding.headerTitle.text = title
    if (sub != null) {
        binding.headerSub.visibility = View.VISIBLE
        binding.headerSub.text = sub
    }
    if (icon != null) {
        binding.headerIcon.visibility = View.VISIBLE
        binding.headerIcon.setImageResource(icon)
    }
    binding.root.riseIn()
}

private fun bindRamadhanSection(
    ctx: Context, binding: RamadhanSectionHeaderBinding,
    text: String, desc: String? = null
) {
    binding.sectionTitle.text = text
    if (desc != null) {
        binding.sectionDesc.visibility = View.VISIBLE
        binding.sectionDesc.text = desc
    }
    // RosetteView = custom canvas
    binding.sectionRosette.addView(RosetteView(ctx), FrameLayout.LayoutParams(-1, -1))
    binding.root.riseIn()
}

private fun addRamadhanHairline(inflater: LayoutInflater, parent: ViewGroup) {
    parent.addView(RamadhanHairlineBinding.inflate(inflater, parent, false).root)
}

private fun addRamadhanListRow(
    inflater: LayoutInflater, parent: ViewGroup, icon: Int?,
    judul: String, desc: String?, onClick: (() -> Unit)? = null
) {
    val binding = RamadhanListRowBinding.inflate(inflater, parent, false)
    if (icon != null) {
        binding.rowIcon.visibility = View.VISIBLE
        binding.rowIcon.setImageResource(icon)
    }
    binding.rowTitle.text = judul
    if (desc != null) {
        binding.rowDesc.visibility = View.VISIBLE
        binding.rowDesc.text = desc
    }
    if (onClick != null) {
        binding.root.isClickable = true
        binding.root.isFocusable = true
        binding.root.pressScale()
        binding.root.foreground = androidx.core.content.ContextCompat.getDrawable(
            parent.context, R.drawable.bg_nav_ripple)
        binding.root.setOnClickListener { onClick() }
        binding.rowChevron.visibility = View.VISIBLE
    }
    parent.addView(binding.root)
}

private fun bindRamadhanButton(
    button: MaterialButton, label: String, onClick: () -> Unit
) {
    button.text = label
    button.pressScale()
    button.setOnClickListener { onClick() }
}

/** Progress bar XML (pengganti NoorProgress) dengan animasi lebar. */
private class RamadhanProgress(
    private val ctx: Context,
    private val binding: RamadhanProgressBinding,
    private val max: Int
) {
    private var animator: android.animation.ValueAnimator? = null
    var progress: Int = 0
        set(v) {
            field = v.coerceIn(0, max)
            paint(animate = true)
        }

    private fun paint(animate: Boolean) {
        val track = binding.root
        val fill = binding.progressFill
        if (track.width == 0) {
            track.post { paint(animate = false) }
            return
        }
        val target = (track.width * progress / max.toFloat()).toInt()
            .coerceAtLeast(if (progress > 0) ctx.dp(6) else 0)
        val lp = fill.layoutParams
        animator?.cancel()
        if (animate && lp.width != target &&
            kotlin.math.abs(target - lp.width) > ctx.dp(24)
        ) {
            animator = android.animation.ValueAnimator.ofInt(lp.width, target).apply {
                duration = 300
                interpolator = android.view.animation.DecelerateInterpolator()
                addUpdateListener {
                    lp.width = it.animatedValue as Int
                    fill.layoutParams = lp
                }
                start()
            }
        } else {
            lp.width = target
            fill.layoutParams = lp
        }
    }
}

/** Sakelar XML (pengganti NoorSwitch). */
private fun bindRamadhanSwitch(
    ctx: Context, binding: RamadhanSwitchBinding,
    initial: Boolean, onChange: (Boolean) -> Unit
) {
    var checked = initial
    fun paint(animate: Boolean) {
        binding.switchTrack.backgroundTintList = ColorStateList.valueOf(
            ctx.color(if (checked) R.color.accent else R.color.surface2))
        binding.switchThumb.backgroundTintList = ColorStateList.valueOf(
            ctx.color(if (checked) R.color.on_accent else R.color.muted))
        val target = ctx.dp(if (checked) 24 else 4).toFloat()
        if (animate) {
            binding.switchThumb.animate().translationX(target).setDuration(240)
                .setInterpolator(OvershootInterpolator(1.4f)).start()
        } else binding.switchThumb.translationX = target
    }
    paint(animate = false)
    binding.switchRoot.pressScale()
    binding.switchRoot.setOnClickListener {
        checked = !checked
        paint(animate = true)
        onChange(checked)
    }
}

private fun bindRamadhanSegmented(
    ctx: Context, binding: RamadhanSegmentedBinding, labels: List<String>,
    selected: Int = 0, onPick: (Int) -> Unit
) {
    val inflater = LayoutInflater.from(ctx)
    var selectedIndex = selected
    lateinit var segments: List<android.widget.TextView>
    segments = labels.mapIndexed { i, label ->
        val seg = RamadhanSegmentBinding.inflate(inflater, binding.segRow, false)
        seg.root.text = label
        seg.root.pressScale()
        seg.root.setOnClickListener {
            if (selectedIndex != i) {
                selectedIndex = i
                paintRamadhanSegmented(ctx, binding, segments, selectedIndex, true)
                onPick(i)
            }
        }
        binding.segRow.addView(seg.root)
        seg.root
    }
    binding.root.post {
        paintRamadhanSegmented(ctx, binding, segments, selectedIndex, false)
    }
    binding.root.addOnLayoutChangeListener { _, l, _, r, _, ol, _, orr, _ ->
        if (r - l != orr - ol) paintRamadhanSegmented(
            ctx, binding, segments, selectedIndex, false)
    }
}

private fun paintRamadhanSegmented(
    ctx: Context, binding: RamadhanSegmentedBinding,
    segments: List<TextView>, selectedIndex: Int, animate: Boolean
) {
    segments.forEachIndexed { i, seg ->
        seg.setTextColor(ctx.color(
            if (i == selectedIndex) R.color.on_pill else R.color.muted))
    }
    val width = binding.root.width
    if (width == 0) return
    val segW = (width - ctx.dp(8)) / segments.size.coerceAtLeast(1)
    val lp = binding.segIndicator.layoutParams
    lp.width = segW
    binding.segIndicator.layoutParams = lp
    val targetX = (selectedIndex * segW).toFloat()
    if (animate) {
        binding.segIndicator.animate().translationX(targetX).setDuration(340)
            .setInterpolator(OvershootInterpolator(0.9f)).start()
    } else binding.segIndicator.translationX = targetX
}

/** Baris pill statistik XML (pengganti statRow/NoorStatPill). */
private fun bindRamadhanStats(
    inflater: LayoutInflater, binding: RamadhanStatRowBinding,
    stats: List<Pair<String, String>>
): List<TextView> = stats.map { (value, label) ->
    val pill = RamadhanStatPillBinding.inflate(inflater, binding.root, false)
    pill.statValue.text = value
    pill.statLabel.text = label
    binding.root.addView(pill.root)
    pill.statValue
}

/** Grid 30 hari XML (pengganti NoorDayGrid). */
private class RamadhanDayGrid(
    private val inflater: LayoutInflater,
    private val binding: RamadhanDayGridBinding,
    private val isDone: (Int) -> Boolean,
    private val today: Int = 0,
    private val onToggle: (Int) -> Unit
) {
    init { render() }

    fun render() {
        val ctx = binding.root.context
        binding.dayRows.removeAllViews()
        val doneCount = (1..30).count { isDone(it) }
        binding.dayCount.text = "$doneCount / 30"
        for ((row, chunk) in (1..30).chunked(6).withIndex()) {
            val rowBinding = RamadhanDayRowBinding.inflate(
                inflater, binding.dayRows, false)
            (rowBinding.root.layoutParams as LinearLayout.LayoutParams)
                .bottomMargin = ctx.dp(if (row == 4) 6 else 7)
            chunk.forEach { day ->
                val done = isDone(day)
                val cell = RamadhanDayCellBinding.inflate(
                    inflater, rowBinding.root, false)
                when {
                    done -> {
                        cell.dayCell.setCardBackgroundColor(ctx.color(R.color.accent))
                        cell.dayCell.strokeWidth = 0
                    }
                    day == today -> {
                        cell.dayCell.setCardBackgroundColor(
                            ctx.color(R.color.accent_soft))
                        cell.dayCell.strokeColor = ctx.color(R.color.accent)
                        cell.dayCell.strokeWidth = ctx.dp(2)
                    }
                    else -> {
                        cell.dayCell.setCardBackgroundColor(ctx.color(R.color.surface2))
                        cell.dayCell.strokeColor = ctx.color(R.color.hairline)
                        cell.dayCell.strokeWidth = ctx.dp(1)
                    }
                }
                cell.root.contentDescription = "Hari ke-$day" +
                    if (done) ", selesai" else ", belum"
                if (done) {
                    cell.dayCheck.visibility = View.VISIBLE
                    cell.dayNumber.visibility = View.GONE
                } else {
                    cell.dayNumber.text = "$day"
                }
                cell.root.pressScale()
                cell.root.setOnClickListener {
                    onToggle(day)
                    render()
                }
                rowBinding.root.addView(cell.root)
            }
            binding.dayRows.addView(rowBinding.root)
        }
    }
}

/** Stepper XML (pengganti NoorStepper). */
private class RamadhanStepper(
    private val binding: RamadhanStepperBinding,
    initialValue: Int,
    private val min: Int = 0,
    private val max: Int = Int.MAX_VALUE,
    private val format: (Int) -> String = { it.toString() },
    private val onChange: (Int) -> Unit = {}
) {
    var value: Int = initialValue.coerceIn(min, max)
        set(v) {
            field = v.coerceIn(min, max)
            paint()
        }

    init {
        binding.stepperMinus.pressScale()
        binding.stepperPlus.pressScale()
        binding.stepperMinus.setOnClickListener {
            if (value > min) { value--; onChange(value) }
        }
        binding.stepperPlus.setOnClickListener {
            if (value < max) { value++; onChange(value) }
        }
        paint()
    }

    private fun paint() {
        binding.stepperValue.text = format(value)
        binding.stepperMinus.alpha = if (value <= min) 0.35f else 1f
        binding.stepperPlus.alpha = if (value >= max) 0.35f else 1f
    }
}

/** Field nominal XML (pengganti NoorAmountField): prefix Rp + pemisah ribuan. */
private class RamadhanAmountField(
    private val ctx: Context, private val binding: RamadhanInputBinding,
    hint: String, label: String
) {
    private var formatting = false
    var text: String
        get() = binding.inputEdit.text.toString()
        set(v) { binding.inputEdit.setText(v) }
    fun digits(): Long = text.filter { it.isDigit() }.toLongOrNull() ?: 0L

    init {
        binding.inputLabel.visibility = View.VISIBLE
        binding.inputLabel.text = label
        binding.inputPrefix.visibility = View.VISIBLE
        binding.inputPrefix.text = "Rp"
        (binding.inputEdit.parent as LinearLayout).setPadding(
            ctx.dp(16), 0, ctx.dp(8), 0)
        binding.inputEdit.hint = hint
        binding.inputEdit.inputType = InputType.TYPE_CLASS_NUMBER
        binding.inputEdit.setOnFocusChangeListener { _, has ->
            binding.inputCard.strokeColor = ctx.color(
                if (has) R.color.accent else R.color.hairline)
        }
        binding.inputClear.pressScale()
        binding.inputClear.setOnClickListener {
            binding.inputEdit.setText("")
            binding.inputEdit.requestFocus()
        }
        binding.inputEdit.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun afterTextChanged(e: Editable?) {
                val raw = e?.toString() ?: ""
                binding.inputClear.visibility =
                    if (raw.isEmpty()) View.GONE else View.VISIBLE
                if (!formatting) {
                    val digits = raw.filter { it.isDigit() }.trimStart('0')
                    val formatted = if (digits.isEmpty()) "" else
                        digits.reversed().chunked(3).joinToString(".").reversed()
                    if (formatted != raw) {
                        formatting = true
                        binding.inputEdit.setText(formatted)
                        binding.inputEdit.setSelection(formatted.length)
                        formatting = false
                    }
                }
            }
        })
    }
}

private fun addRamadhanChipRow(
    inflater: LayoutInflater, binding: RamadhanChipScrollBinding,
    labels: List<String>, selected: Int, onPick: (Int) -> Unit
) {
    val ctx = binding.root.context
    var selectedIndex = selected
    val chips = labels.mapIndexed { i, label ->
        val chip = RamadhanChipBinding.inflate(inflater, binding.chipRow, false)
        chip.chip.text = label
        chip.chip.pressScale()
        binding.chipRow.addView(chip.root)
        chip.chip
    }
    fun paint() {
        chips.forEachIndexed { i, chip ->
            val isSelected = i == selectedIndex
            chip.backgroundTintList = ColorStateList.valueOf(
                ctx.color(if (isSelected) R.color.pill else R.color.surface2))
            chip.setTextColor(ctx.color(
                if (isSelected) R.color.on_pill else R.color.text))
            chip.strokeColor = ColorStateList.valueOf(ctx.color(R.color.hairline))
            chip.strokeWidth = if (isSelected) 0 else ctx.dp(1)
        }
    }
    chips.forEachIndexed { i, chip ->
        chip.setOnClickListener {
            selectedIndex = i
            paint()
            onPick(i)
        }
    }
    paint()
}

/** Baris checklist XML (pengganti NoorCheckRow), animasi di tempat. */
private fun addRamadhanCheckRow(
    inflater: LayoutInflater, parent: ViewGroup, label: String, desc: String?,
    checked: Boolean, onChange: (Boolean) -> Unit
) {
    val ctx = parent.context
    val binding = RamadhanCheckRowBinding.inflate(inflater, parent, false)
    var isChecked = checked
    binding.root.contentDescription = label
    binding.checkLabel.text = label
    if (desc != null) {
        binding.checkDesc.visibility = View.VISIBLE
        binding.checkDesc.text = desc
    }
    fun paint(animate: Boolean) {
        binding.checkBox.setCardBackgroundColor(
            ctx.color(if (isChecked) R.color.accent else R.color.surface2))
        binding.checkBox.strokeWidth = if (isChecked) 0 else ctx.dp(1)
        if (animate) {
            binding.checkBox.animate().cancel()
            binding.checkBox.scaleX = 0.88f; binding.checkBox.scaleY = 0.88f
            binding.checkBox.animate().scaleX(1f).scaleY(1f).setDuration(240)
                .setInterpolator(OvershootInterpolator(2.4f)).start()
            binding.checkIcon.animate().cancel()
            if (isChecked) {
                binding.checkIcon.visibility = View.VISIBLE
                binding.checkIcon.alpha = 0f
                binding.checkIcon.scaleX = 0.4f; binding.checkIcon.scaleY = 0.4f
                binding.checkIcon.animate().alpha(1f).scaleX(1f).scaleY(1f)
                    .setDuration(220).setInterpolator(OvershootInterpolator(2.4f))
                    .start()
            } else {
                binding.checkIcon.animate().alpha(0f).scaleX(0.4f).scaleY(0.4f)
                    .setDuration(140)
                    .withEndAction { binding.checkIcon.visibility = View.INVISIBLE }
                    .start()
            }
            binding.checkLabel.animate().alpha(if (isChecked) 0.65f else 1f)
                .setDuration(200).start()
        } else {
            binding.checkIcon.visibility =
                if (isChecked) View.VISIBLE else View.INVISIBLE
            binding.checkIcon.alpha = 1f
            binding.checkIcon.scaleX = 1f; binding.checkIcon.scaleY = 1f
            binding.checkLabel.alpha = if (isChecked) 0.65f else 1f
        }
    }
    paint(animate = false)
    binding.root.setOnClickListener {
        isChecked = !isChecked
        paint(animate = true)
        onChange(isChecked)
    }
    parent.addView(binding.root)
}

private fun addRamadhanTips(
    inflater: LayoutInflater, card: RamadhanCardBinding,
    tips: List<Pair<String, String>>
) {
    card.root.riseIn()
    tips.forEachIndexed { i, (judul, desc) ->
        if (i > 0) addRamadhanHairline(inflater, card.cardInner)
        addRamadhanListRow(inflater, card.cardInner, null, judul, desc)
    }
}

/** Kerangka layar Ramadhan: back bar + header + isi, full-bleed. */
private fun Fragment.ramadhanScreen(
    inflater: LayoutInflater, container: ViewGroup?,
    eyebrow: String, title: String, sub: String, icon: Int,
    ramadhanOnly: Boolean = true,
    build: (box: LinearLayout, ctx: Context, repo: Repository) -> Unit
): View {
    val binding = RamadhanScreenBinding.inflate(inflater, container, false)
    val ctx = requireContext(); val repo = Repository(ctx)
    // Di luar Ramadhan (uji coba mati) layar ini tidak ada: langsung kembali.
    if (ramadhanOnly && !repo.ramadhanVisible()) {
        binding.root.post {
            if (!parentFragmentManager.popBackStackImmediate())
                (activity as? MainActivity)?.show(HomeFragment())
        }
        return binding.root
    }
    binding.backBar.backLabel.text = "RAMADHAN"
    binding.backBar.backButton.pressScale()
    binding.backBar.backButton.setOnClickListener {
        parentFragmentManager.popBackStack()
    }
    bindRamadhanHeader(binding.header, eyebrow, title, sub, icon)
    build(binding.screenBox, ctx, repo)
    return binding.root
}

// ── Hub ───────────────────────────────────────────────────────────────────
class RamadhanFragment : Fragment() {
    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View {
        val binding = RamadhanHubBinding.inflate(inflater, container, false)
        val ctx = requireContext(); val repo = Repository(ctx)
        val act = requireActivity() as MainActivity
        // Di luar Ramadhan hub ini tidak ada di menu; bila terlanjur
        // terbuka (back stack lama) langsung kembali ke beranda.
        if (!repo.ramadhanVisible()) {
            binding.root.post { act.show(HomeFragment()) }
            return binding.root
        }

        bindRamadhanHeader(binding.header, "Bulan Suci", "Ramadhan",
            "Puasa, tarawih, khatam, sedekah & amal — tersimpan di HP kamu",
            R.drawable.ic3d2_puasa)

        val puasa = repo.countDays("puasa")
        val tarawih = repo.countDays("tarawih")
        val juz = repo.intGet("khatam_juz").coerceIn(0, 30)
        val sedekah = repo.intGet("sedekah_total").toLong()
        val amalHariIni = AMAL_ITEMS.count {
            repo.trackerGet("amal_${dateKey()}_${it.first}")
        }

        // Hero ringkasan full-bleed
        binding.heroBand.riseIn()
        binding.heroPuasa.text = "$puasa/30"
        binding.heroTarawih.text = "$tarawih/30"
        binding.heroJuz.text = "$juz/30"
        RamadhanProgress(ctx, binding.heroProgress, max = 60).apply {
            progress = puasa + tarawih
        }
        binding.heroSub.text = when {
            puasa + tarawih >= 60 -> "Masya Allah, puasa & tarawih tuntas."
            puasa + tarawih == 0 -> "Mulai dari menu di bawah, ketuk hari untuk mencatat."
            else -> "${60 - puasa - tarawih} catatan lagi menuju tuntas • " +
                "Sedekah ${rupiah(sedekah)}"
        }

        // Ramadhan otomatis kalender; toggle ini hanya uji coba tes
        val lockActive = repo.ramadhanLockActive()
        val hijri = RamadhanLock.hijri()
        val lockRow = RamadhanLockRowBinding.inflate(
            inflater, binding.lockCard.cardInner, false)
        binding.lockCard.cardInner.addView(lockRow.root)
        binding.lockCard.root.riseIn()
        lockRow.lockEyebrow.root.text =
            if (lockActive) "LOCK RAMADHAN AKTIF" else "LOCK RAMADHAN"
        lockRow.lockDesc.text = when {
            RamadhanLock.isRamadhan() ->
                "Bulan puasa • hari ke-${RamadhanLock.ramadhanDay()} Ramadhan ${hijri.first} H"
            repo.ramadhanTrial() ->
                "Mode uji coba (tes) • hari ini ${hijri.third}/${hijri.second}/${hijri.first} H, belum Ramadhan"
            else -> "Tampil otomatis saat 1 Ramadhan, tanpa server"
        }
        bindRamadhanSwitch(ctx, lockRow.lockSwitch, repo.ramadhanTrial()) { v ->
            repo.setRamadhanTrial(v)
            // Matikan uji coba di luar Ramadhan: semua menu Ramadhan
            // hilang, kembali ke sistem otomatis kalender.
            if (!v && !RamadhanLock.isRamadhan()) act.recreate()
            else binding.root.snack("Mode uji coba Ramadhan aktif (tes)")
        }

        // Menu 5 layar
        bindRamadhanSection(ctx, binding.sectionMenu,
            "Menu Ramadhan", "Tiap fitur layarnya sendiri")
        data class MenuItem(
            val icon: Int, val title: String, val desc: String,
            val open: () -> Unit
        )
        val menu = listOf(
            MenuItem(
                R.drawable.ic3d2_puasa, "Puasa",
                "$puasa dari 30 hari • streak terpanjang ${repo.longestStreak("puasa")} hari"
            ) { act.push(PuasaFragment()) },
            MenuItem(
                R.drawable.ic3d3_tarawih, "Tarawih", "$tarawih dari 30 malam"
            ) { act.push(TarawihFragment()) },
            MenuItem(
                R.drawable.ic3d3_khatam, "Khatam Qur'an",
                "$juz dari 30 juz" + if (juz >= 30) " — khatam" else " • sisa ${30 - juz} juz"
            ) { act.push(KhatamFragment()) },
            MenuItem(
                R.drawable.ic3d2_sedekah, "Sedekah", "Total ${rupiah(sedekah)}"
            ) { act.push(SedekahFragment()) },
            MenuItem(
                R.drawable.ic3d3_amal, "Amal Harian",
                "Hari ini $amalHariIni dari ${AMAL_ITEMS.size} amal"
            ) { act.push(AmalFragment()) }
        )
        menu.forEachIndexed { i, item ->
            if (i > 0) addRamadhanHairline(inflater, binding.menuContainer)
            addRamadhanListRow(inflater, binding.menuContainer,
                item.icon, item.title, item.desc, item.open)
        }

        binding.quote.root.text = "\"Barang siapa berpuasa Ramadhan karena iman dan mengharap " +
            "pahala, diampuni dosa-dosanya yang telah lalu.\" — HR. Bukhari & Muslim"
        return binding.root
    }
}

// ── Layar Puasa ───────────────────────────────────────────────────────────
class PuasaFragment : Fragment() {
    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View = ramadhanScreen(
        inflater, container, "Ramadhan", "Puasa",
        "Ketuk hari untuk menandai puasa selesai", R.drawable.ic3d2_puasa
    ) { box, ctx, repo ->
        val content = RamadhanPuasaBinding.inflate(inflater, box, false)
        box.addView(content.root)
        val stats = bindRamadhanStats(inflater, content.stats,
            listOf("0" to "Selesai", "30" to "Sisa hari", "0" to "Streak"))
        val progress = RamadhanProgress(ctx, content.progress, max = 30)

        fun refresh() {
            val done = repo.countDays("puasa")
            stats[0].text = "$done"
            stats[1].text = "${30 - done}"
            stats[2].text = "${repo.longestStreak("puasa")}"
            progress.progress = done
            content.label.root.text = when {
                done >= 30 -> "Masya Allah, puasa Ramadhan tuntas 30 hari."
                done == 0 -> "Belum ada catatan. Ketuk hari pertama untuk mulai."
                else -> "Sudah $done hari, sisa ${30 - done} hari lagi. Istiqamah!"
            }
        }

        bindRamadhanSection(ctx, content.sectionGrid, "Catatan 30 Hari")
        val grid = RamadhanDayGrid(
            inflater, content.dayGrid,
            isDone = { repo.trackerGet("puasa_$it") },
            today = RamadhanLock.ramadhanDay().takeIf { it > 0 }
                ?: Calendar.getInstance().get(Calendar.DAY_OF_MONTH)
        ) { day ->
            repo.trackerSet("puasa_$day", !repo.trackerGet("puasa_$day"))
            refresh()
        }
        refresh()

        bindRamadhanSection(ctx, content.sectionTips, "Pengingat")
        addRamadhanTips(inflater, content.tipsCard, listOf(
            "Niat puasa" to "Niat di malam hari sebelum fajar untuk puasa Ramadhan.",
            "Sahur" to "Sahur itu berkah, walau hanya seteguk air. Alarm sahur ada di Beranda.",
            "Berbuka" to "Segerakan berbuka saat maghrib, mulai dengan kurma atau air."
        ))
        bindRamadhanButton(content.btnReset.button, "Reset Catatan Puasa") {
            for (d in 1..30) repo.trackerSet("puasa_$d", false)
            grid.render(); refresh()
            box.snack("Catatan puasa direset")
        }
    }
}

// ── Layar Tarawih ─────────────────────────────────────────────────────────
class TarawihFragment : Fragment() {
    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View = ramadhanScreen(
        inflater, container, "Ramadhan", "Tarawih",
        "Ketuk malam untuk menandai tarawih selesai", R.drawable.ic3d3_tarawih
    ) { box, ctx, repo ->
        val content = RamadhanTarawihBinding.inflate(inflater, box, false)
        box.addView(content.root)
        val stats = bindRamadhanStats(inflater, content.stats,
            listOf("0" to "Malam", "30" to "Sisa", "0" to "Streak"))
        val progress = RamadhanProgress(ctx, content.progress, max = 30)

        fun refresh() {
            val done = repo.countDays("tarawih")
            stats[0].text = "$done"
            stats[1].text = "${30 - done}"
            stats[2].text = "${repo.longestStreak("tarawih")}"
            progress.progress = done
            content.label.root.text = when {
                done >= 30 -> "Masya Allah, tarawih tuntas 30 malam."
                done == 0 -> "Belum ada catatan. Malam pertama jangan terlewat."
                else -> "Sudah $done malam, sisa ${30 - done} malam lagi."
            }
        }

        bindRamadhanSection(ctx, content.sectionRakaat,
            "Rakaat Tarawih", "Pilihan yang biasa kamu kerjakan")
        bindRamadhanSegmented(ctx, content.segRakaat,
            listOf("8 rakaat + witir", "20 rakaat + witir"),
            selected = repo.intGet("tarawih_rakaat").coerceIn(0, 1)
        ) { i -> repo.intSet("tarawih_rakaat", i) }

        bindRamadhanSection(ctx, content.sectionGrid, "Catatan 30 Malam")
        val grid = RamadhanDayGrid(
            inflater, content.dayGrid,
            isDone = { repo.trackerGet("tarawih_$it") },
            today = RamadhanLock.ramadhanDay().takeIf { it > 0 }
                ?: Calendar.getInstance().get(Calendar.DAY_OF_MONTH)
        ) { day ->
            repo.trackerSet("tarawih_$day", !repo.trackerGet("tarawih_$day"))
            refresh()
        }
        refresh()

        bindRamadhanSection(ctx, content.sectionTips, "Pengingat")
        addRamadhanTips(inflater, content.tipsCard, listOf(
            "Witir" to "Tutup malam dengan witir, jangan ditinggalkan.",
            "Berjamaah" to "Tarawih berjamaah di masjid pahalanya besar, " +
                "di rumah juga sah dan tetap berpahala.",
            "Lailatul Qadar" to "Hidupkan 10 malam terakhir, terutama malam ganjil."
        ))
        bindRamadhanButton(content.btnReset.button, "Reset Catatan Tarawih") {
            for (d in 1..30) repo.trackerSet("tarawih_$d", false)
            grid.render(); refresh()
            box.snack("Catatan tarawih direset")
        }
    }
}

// ── Layar Khatam ──────────────────────────────────────────────────────────
class KhatamFragment : Fragment() {
    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View = ramadhanScreen(
        inflater, container, "Ramadhan", "Khatam Qur'an",
        "Target 1 juz per hari selama Ramadhan", R.drawable.ic3d3_khatam
    ) { box, ctx, repo ->
        val content = RamadhanKhatamBinding.inflate(inflater, box, false)
        box.addView(content.root)
        // RingView = custom canvas
        val ring = RingView(ctx)
        content.ringBox.addView(ring, FrameLayout.LayoutParams(-1, -1))
        val stats = bindRamadhanStats(inflater, content.stats,
            listOf("0" to "Juz selesai", "30" to "Sisa juz", "1" to "Juz / hari"))

        var stepper: RamadhanStepper? = null
        var grid: RamadhanDayGrid? = null

        fun refresh() {
            val juz = repo.intGet("khatam_juz").coerceIn(0, 30)
            ring.progress = juz / 30f
            content.ringLabel.text = "$juz\njuz"
            stats[0].text = "$juz"
            stats[1].text = "${30 - juz}"
            val sisaHari = (30 - repo.countDays("puasa")).coerceAtLeast(1)
            val perHari = if (juz >= 30) 0.0 else (30 - juz).toDouble() / sisaHari
            stats[2].text = if (juz >= 30) "✓" else
                String.format(Locale.US, "%.1f", perHari).replace('.', ',')
            content.label.root.text = when {
                juz >= 30 -> "Khatam, alhamdulillah. Semoga diterima dan bisa diulang."
                juz == 0 -> "Mulai dari Juz 1 hari ini, satu juz sekitar 20 halaman."
                else -> "Sisa ${30 - juz} juz. Agar khatam tepat waktu, " +
                    "baca sekitar ${String.format(Locale.US, "%.1f", perHari).replace('.', ',')} juz per hari."
            }
            stepper?.let { if (it.value != juz) it.value = juz }
            grid?.render()
        }

        bindRamadhanSection(ctx, content.sectionStepper, "Juz Selesai")
        stepper = RamadhanStepper(
            content.stepper, repo.intGet("khatam_juz").coerceIn(0, 30),
            min = 0, max = 30, format = { "$it juz" }
        ) { v ->
            repo.intSet("khatam_juz", v)
            refresh()
        }

        bindRamadhanSection(ctx, content.sectionGrid,
            "Peta 30 Juz", "Ketuk juz terakhir yang selesai")
        grid = RamadhanDayGrid(
            inflater, content.dayGrid,
            isDone = { it <= repo.intGet("khatam_juz").coerceIn(0, 30) }
        ) { juz ->
            val now = repo.intGet("khatam_juz").coerceIn(0, 30)
            repo.intSet("khatam_juz", if (juz == now) juz - 1 else juz)
            refresh()
        }
        refresh()

        bindRamadhanButton(content.btnQuran.button, "Buka Al-Qur'an") {
            (requireActivity() as MainActivity).push(QuranFragment())
        }
        bindRamadhanButton(content.btnReset.button, "Reset Target Khatam") {
            repo.intSet("khatam_juz", 0)
            refresh()
            box.snack("Target khatam direset")
        }
    }
}

// ── Layar Sedekah ─────────────────────────────────────────────────────────
class SedekahFragment : Fragment() {
    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View = ramadhanScreen(
        inflater, container, "Ibadah Harian", "Sedekah",
        "Catat sedekahmu, sekecil apa pun", R.drawable.ic3d2_sedekah,
        ramadhanOnly = false
    ) { box, ctx, repo ->
        val content = RamadhanSedekahBinding.inflate(inflater, box, false)
        box.addView(content.root)
        content.eyebrowTotal.root.text = "TOTAL SEDEKAH RAMADHAN"
        val stats = bindRamadhanStats(inflater, content.stats,
            listOf("0" to "Kali sedekah", "Rp0" to "Rata-rata"))
        val historyBox = content.historyBox

        fun entries(): List<Pair<String, Long>> =
            (repo.strGet("sedekah_riwayat") ?: "")
                .split(';').filter { it.isNotBlank() }.mapNotNull {
                    val parts = it.split('|')
                    val nominal = parts.getOrNull(1)?.toLongOrNull()
                    if (parts.size == 2 && nominal != null) parts[0] to nominal else null
                }

        fun refresh() {
            val total = repo.intGet("sedekah_total").toLong()
            content.totalLabel.text = rupiah(total)
            val list = entries()
            stats[0].text = "${list.size}"
            stats[1].text = if (list.isEmpty()) "Rp0" else rupiah(total / list.size)
            historyBox.clear()
            if (list.isEmpty()) {
                val sub = RamadhanSubBinding.inflate(inflater, historyBox, false)
                sub.root.text = "Belum ada catatan sedekah."
                historyBox.addView(sub.root)
            } else {
                list.reversed().take(20).forEachIndexed { i, (tanggal, nominal) ->
                    if (i > 0) addRamadhanHairline(inflater, historyBox)
                    val row = RamadhanRowBinding.inflate(inflater, historyBox, false)
                    row.rowLabel.text = tanggal
                    row.rowValue.text = rupiah(nominal)
                    historyBox.addView(row.root)
                }
            }
        }

        bindRamadhanSection(ctx, content.sectionCatat, "Catat Sedekah")
        val nominal = RamadhanAmountField(ctx, content.nominal,
            "Nominal sedekah", label = "Nominal")
        addRamadhanChipRow(inflater, content.chips,
            listOf("10 rb", "20 rb", "50 rb", "100 rb"), selected = -1) { i ->
            nominal.text = listOf("10.000", "20.000", "50.000", "100.000")[i]
        }
        bindRamadhanButton(content.btnCatat.button, "Catat Sedekah") {
            val v = nominal.digits()
            if (v > 0) {
                repo.intSet("sedekah_total", (repo.intGet("sedekah_total") + v).toInt())
                val list = entries() + (dateKey() to v)
                repo.strSet(
                    "sedekah_riwayat",
                    list.takeLast(50).joinToString(";") { "${it.first}|${it.second}" }
                )
                nominal.text = ""
                refresh()
                box.snack("Sedekah ${rupiah(v)} tercatat, barakallah")
            } else {
                box.snack("Isi nominal dulu")
            }
        }

        bindRamadhanSection(ctx, content.sectionRiwayat,
            "Riwayat", "20 catatan terakhir")
        refresh()

        bindRamadhanButton(content.btnBatal.button, "Batalkan Catatan Terakhir") {
            val list = entries()
            if (list.isEmpty()) {
                box.snack("Belum ada catatan")
            } else {
                val last = list.last()
                repo.intSet(
                    "sedekah_total",
                    (repo.intGet("sedekah_total") - last.second).coerceAtLeast(0).toInt()
                )
                repo.strSet(
                    "sedekah_riwayat",
                    list.dropLast(1).joinToString(";") { "${it.first}|${it.second}" }
                )
                refresh()
                box.snack("Catatan terakhir dibatalkan")
            }
        }
    }
}

// ── Layar Amal Harian ─────────────────────────────────────────────────────
class AmalFragment : Fragment() {
    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View = ramadhanScreen(
        inflater, container, "Ramadhan", "Amal Harian",
        "Checklist amal, centang yang sudah dikerjakan", R.drawable.ic3d3_amal
    ) { box, ctx, repo ->
        val content = RamadhanAmalBinding.inflate(inflater, box, false)
        box.addView(content.root)
        var offset = 0
        val progress = RamadhanProgress(ctx, content.progress, max = AMAL_ITEMS.size)
        val listBox = content.listBox

        // Progres saja — tanpa rebuild daftar, jadi centang tidak flicker
        fun updateProgress() {
            val key = dateKey(offset)
            val done = AMAL_ITEMS.count { repo.trackerGet("amal_${key}_${it.first}") }
            progress.progress = done
            content.label.root.text = when {
                done >= AMAL_ITEMS.size ->
                    "Semua amal ${if (offset == 0) "hari ini" else "kemarin"} tuntas, masya Allah."
                done == 0 -> "Belum ada yang dicentang."
                else -> "$done dari ${AMAL_ITEMS.size} amal selesai."
            }
        }

        fun refresh() {
            val key = dateKey(offset)
            updateProgress()
            listBox.clear()
            val card = RamadhanCardBinding.inflate(inflater, listBox, false)
            card.root.riseIn()
            AMAL_ITEMS.forEachIndexed { i, (item, desc) ->
                if (i > 0) addRamadhanHairline(inflater, card.cardInner)
                addRamadhanCheckRow(inflater, card.cardInner, item, desc,
                    checked = repo.trackerGet("amal_${key}_$item")) { v ->
                    repo.trackerSet("amal_${key}_$item", v)
                    updateProgress()
                }
            }
            listBox.addView(card.root)
        }

        bindRamadhanSegmented(ctx, content.segHari,
            listOf("Hari Ini", "Kemarin")) { i ->
            offset = if (i == 0) 0 else -1
            refresh()
        }
        refresh()

        content.quote.root.text = "\"Amal yang paling dicintai Allah adalah yang paling " +
            "rutin walaupun sedikit.\" — HR. Bukhari & Muslim"
    }
}
