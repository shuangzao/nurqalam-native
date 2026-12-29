package my.id.nurqalam.app.presentation

import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.SeekBar
import android.widget.TextView
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import my.id.nurqalam.app.R
import my.id.nurqalam.app.data.RadioService
import my.id.nurqalam.app.data.RadioState
import my.id.nurqalam.app.data.Repository
import my.id.nurqalam.app.databinding.RadioPlayerFragmentBinding
import my.id.nurqalam.app.databinding.RadioSheetBinding
import my.id.nurqalam.app.presentation.components.NoorSheet

/**
 * Player besar Radio Murottal. Dibuka dari mini player dengan
 * shared-element transition (transitionName "radio_player") dan
 * kembali ke mini player saat collapse/back.
 * Layout dari radio_player_fragment.xml; update state targeted
 * (hanya view yang nilainya berubah yang disentuh tiap tick).
 */
class RadioPlayerFragment : Fragment() {

    private var shownNomor = 1
    private var shownLatin = "Al-Fatihah"
    private var shownArab = "الفاتحة"
    private var shownArti = "Pembuka"
    private var shownTotal = 7
    private var shownTurun = ""

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View {
        val ctx = requireContext()
        val act = requireActivity() as MainActivity
        act.setBottomNavVisible(false, instant = true)
        postponeEnterTransition()

        val binding = RadioPlayerFragmentBinding.inflate(inflater, container, false)
        val root = binding.root
        // Overlay gradien di atas artwork (drawable state, view dari XML)
        binding.radioOverlay.background = GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            intArrayOf(0xB304120D.toInt(), 0x6604120D, 0xF204120D.toInt())
        )
        binding.surahArab.typeface = ctx.arabTypeface()
        root.viewTreeObserver.addOnPreDrawListener(
            object : android.view.ViewTreeObserver.OnPreDrawListener {
                override fun onPreDraw(): Boolean {
                    root.viewTreeObserver.removeOnPreDrawListener(this)
                    startPostponedEnterTransition()
                    return true
                }
            })

        binding.btnCollapse.pressScale()
        binding.btnCollapse.setOnClickListener {
            parentFragmentManager.popBackStack()
        }
        binding.btnMenu.pressScale()
        binding.btnMenu.setOnClickListener {
            val sheetBinding = RadioSheetBinding.inflate(inflater)
            lateinit var sheet: NoorSheet
            fun menuItem(
                button: com.google.android.material.button.MaterialButton,
                label: String, action: () -> Unit
            ) {
                button.text = label
                button.pressScale()
                button.setOnClickListener {
                    sheet.dismiss()
                    action()
                }
            }
            menuItem(sheetBinding.menuAyat.button, "Buka Ayat di Al-Qur'an") {
                act.push(SurahFragment.newInstance(
                    shownNomor, RadioState.ayat.coerceAtLeast(1)))
            }
            menuItem(sheetBinding.menuRepeat.button,
                "Mode Ulang: ${repeatLabel(RadioState.repeatMode)}") {
                RadioService.send(ctx, RadioService.ACTION_REPEAT)
            }
            menuItem(sheetBinding.menuDownload.button, "Download Murottal Full") {
                act.push(RadioFragment())
            }
            menuItem(sheetBinding.menuStop.button, "Berhenti") {
                RadioService.send(ctx, RadioService.ACTION_STOP)
            }
            menuItem(sheetBinding.menuClose.button, "Tutup Player") {
                parentFragmentManager.popBackStack()
            }
            // NoorSheet hanya cangkang dialog; isi dari radio_sheet.xml.
            sheet = NoorSheet(ctx, shownLatin,
                "Surah ke-$shownNomor • $shownArti • $shownTotal ayat")
                .add(sheetBinding.root)
            sheet.show()
        }

        binding.qari.text = my.id.nurqalam.app.data.Murottal.selected(ctx).qari
        val eqBars = listOf(
            binding.eqBar0, binding.eqBar1, binding.eqBar2,
            binding.eqBar3, binding.eqBar4)
        eqBars.forEach { bar ->
            bar.scaleY = 0.3f
            bar.pivotY = ctx.dp(16).toFloat()
        }

        var scrubbing = false
        binding.seek.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(bar: SeekBar?, progress: Int, fromUser: Boolean) {}
            override fun onStartTrackingTouch(bar: SeekBar?) { scrubbing = true }
            override fun onStopTrackingTouch(bar: SeekBar?) {
                scrubbing = false
                val duration = RadioState.durationMs
                if (duration > 0 && bar != null) {
                    RadioService.seek(ctx, duration * bar.progress / 1000)
                }
            }
        })

        binding.btnRepeat.pressScale()
        binding.btnRepeat.setOnClickListener {
            RadioService.send(ctx, RadioService.ACTION_REPEAT)
        }
        binding.btnPrev.pressScale()
        binding.btnPrev.setOnClickListener {
            RadioService.send(ctx, RadioService.ACTION_PREV)
        }
        binding.btnPlay.pressScale()
        binding.btnPlay.setOnClickListener {
            if (RadioState.active) RadioService.send(ctx, RadioService.ACTION_TOGGLE)
            else RadioService.playSurah(ctx, shownNomor)
        }
        binding.btnNext.pressScale()
        binding.btnNext.setOnClickListener {
            RadioService.send(ctx, RadioService.ACTION_NEXT)
        }
        binding.btnStop.pressScale()
        binding.btnStop.setOnClickListener {
            RadioService.send(ctx, RadioService.ACTION_STOP)
        }

        // Audit kontrol 5 kolom: tiap kolom sama lebar (weight 1), tombol
        // lingkaran sejati (lebar = tinggi) dan ukurannya responsive
        // mengikuti lebar layar supaya tidak terpotong kolom di HP kecil
        // (72dp di kolom <72dp sebelumnya kepotong). Ikon = setengah tombol,
        // pusat tombol tetap sejajar di frame 76dp, label di bawahnya.
        fun sizeControl(button: View, icon: View, sizePx: Int) {
            if (button.layoutParams.width == sizePx &&
                button.layoutParams.height == sizePx) return
            button.layoutParams = button.layoutParams.apply {
                width = sizePx; height = sizePx
            }
            val iconPx = sizePx / 2
            icon.layoutParams = icon.layoutParams.apply {
                width = iconPx; height = iconPx
            }
        }
        fun fitControls() {
            val rowWidth = binding.controlsRow.width
            if (rowWidth == 0) return
            val colW = rowWidth / 5
            val play = minOf(ctx.dp(72), colW - ctx.dp(4)).coerceAtLeast(ctx.dp(36))
            val skip = minOf(ctx.dp(56), colW - ctx.dp(8)).coerceAtLeast(ctx.dp(36))
            val side = minOf(ctx.dp(48), colW - ctx.dp(12)).coerceAtLeast(ctx.dp(32))
            sizeControl(binding.btnPlay, binding.btnPlayIcon, play)
            sizeControl(binding.btnPrev, binding.btnPrevIcon, skip)
            sizeControl(binding.btnNext, binding.btnNextIcon, skip)
            sizeControl(binding.btnRepeat, binding.btnRepeatIcon, side)
            sizeControl(binding.btnStop, binding.btnStopIcon, side)
        }
        binding.controlsRow.post { fitControls() }
        binding.controlsRow.addOnLayoutChangeListener { _, l, _, r, _, ol, _, orr, _ ->
            if (r - l != orr - ol) fitControls()
        }

        val downloadBtn = binding.downloadBtn
        val downloadCard = binding.downloadCard
        downloadCard.pressScale()
        downloadCard.setOnClickListener {
            val v = my.id.nurqalam.app.data.Murottal.selected(ctx)
            val f = my.id.nurqalam.app.data.Murottal.localFile(ctx, v, shownNomor)
            if (!f.exists() || f.length() <= 10_000) {
                my.id.nurqalam.app.data.Murottal.enqueueSurah(ctx, v, shownNomor)
                downloadCard.animate().scaleX(0.96f).scaleY(0.96f).setDuration(90)
                    .withEndAction {
                        downloadCard.animate().scaleX(1f).scaleY(1f).duration = 180
                    }
                    .start()
            }
        }

        // Metadata awal bila belum ada yang diputar.
        if (!RadioState.active) {
            lifecycleScope.launch {
                val surah = withContext(Dispatchers.IO) {
                    runCatching { Repository(ctx).surahList().firstOrNull() }.getOrNull()
                }
                if (surah != null && !RadioState.active) {
                    shownNomor = surah.nomor; shownLatin = surah.latin
                    shownArab = surah.nama; shownArti = surah.arti
                    shownTotal = surah.ayat; shownTurun = surah.turun
                }
            }
        }

        // Targeted state: teks/properti hanya di-set bila berubah,
        // supaya tick 300 ms tidak memicu layout ulang terus-menerus.
        fun setText(view: TextView, value: String) {
            if (view.text?.toString() != value) view.text = value
        }
        var lastSeekProgress = -1
        var lastSeekEnabled: Boolean? = null
        var lastRepeatMode = -1
        var lastDownloadPct = -1
        var lastPlaying: Boolean? = null

        lifecycleScope.launch {
            var tick = 0
            while (isAdded) {
                val st = RadioState
                if (st.active) {
                    shownNomor = st.surahNomor; shownLatin = st.surahLatin
                    shownArab = st.surahArab; shownArti = st.surahArti
                    shownTotal = st.totalAyat; shownTurun = st.surahTurun
                }
                setText(binding.numberPill, "SURAH KE-$shownNomor")
                setText(binding.surahArab, shownArab)
                setText(binding.surahLatin, shownLatin)
                setText(binding.surahArti, shownArti)
                setText(binding.surahMeta, listOf("$shownTotal ayat", shownTurun)
                    .filter { it.isNotBlank() }.joinToString("  •  "))
                setText(binding.ayatStatus, when {
                    st.error != null -> st.error!!
                    st.loading -> "Memuat surah utuh…"
                    st.active -> "Surah utuh • $shownTotal ayat"
                    else -> "Ketuk putar untuk mulai"
                })
                val duration = st.durationMs.coerceAtLeast(0)
                val position = st.positionMs.coerceIn(0, maxOf(duration, 0))
                if (!scrubbing) {
                    val progress = if (duration > 0) position * 1000 / duration else 0
                    if (progress != lastSeekProgress) {
                        lastSeekProgress = progress
                        binding.seek.progress = progress
                    }
                }
                val seekEnabled = duration > 0
                if (seekEnabled != lastSeekEnabled) {
                    lastSeekEnabled = seekEnabled
                    binding.seek.isEnabled = seekEnabled
                    binding.seek.alpha = if (seekEnabled) 1f else 0.45f
                }
                setText(binding.elapsed, formatTime(position))
                setText(binding.remaining,
                    "-" + formatTime((duration - position).coerceAtLeast(0)))
                if (st.playing != lastPlaying) {
                    lastPlaying = st.playing
                    binding.btnPlayIcon.setImageResource(
                        if (st.playing) R.drawable.ic_lucide_pause
                        else R.drawable.ic_lucide_play)
                    binding.btnPlay.scaleX = 0.92f; binding.btnPlay.scaleY = 0.92f
                    binding.btnPlay.animate().scaleX(1f).scaleY(1f).setDuration(220)
                        .setInterpolator(
                            android.view.animation.OvershootInterpolator(2f)).start()
                    setText(binding.btnPlayLabel, if (st.playing) "Jeda" else "Putar")
                }
                setText(binding.qari, st.qari.ifBlank {
                    my.id.nurqalam.app.data.Murottal.selected(ctx).qari })
                val mv = my.id.nurqalam.app.data.Murottal.selected(ctx)
                val mf = my.id.nurqalam.app.data.Murottal.localFile(ctx, mv, shownNomor)
                val mpct = my.id.nurqalam.app.data.Murottal.surahPct(ctx, mv, shownNomor)
                setText(downloadBtn, when {
                    mf.exists() && mf.length() > 10_000 -> "Surah Ini Tersimpan Offline"
                    mpct in 0..99 -> "Mengunduh Surah Ini  $mpct%"
                    else -> "Download Surah Ini"
                })
                // Progress ramping di chip download: hanya saat mengunduh
                // atau sudah tersimpan, update targeted per persen berubah.
                val downloadPct = when {
                    mf.exists() && mf.length() > 10_000 -> 100
                    mpct in 0..99 -> mpct
                    else -> -1
                }
                if (downloadPct != lastDownloadPct) {
                    lastDownloadPct = downloadPct
                    val track = binding.downloadProgress.root
                    if (downloadPct < 0) {
                        track.visibility = View.GONE
                    } else {
                        track.visibility = View.VISIBLE
                        track.post {
                            val fill = binding.downloadProgress.progressFill
                            val target = track.width * downloadPct / 100
                            if (fill.layoutParams.width != target) {
                                fill.layoutParams = fill.layoutParams.apply {
                                    width = target
                                }
                            }
                        }
                    }
                }
                if (st.repeatMode != lastRepeatMode) {
                    lastRepeatMode = st.repeatMode
                    setText(binding.btnRepeatLabel, repeatLabel(st.repeatMode))
                    binding.btnRepeatIcon.setColorFilter(ctx.color(
                        if (st.repeatMode == 0) R.color.muted else R.color.accent))
                }
                eqBars.forEachIndexed { i, bar ->
                    val target = if (st.playing)
                        0.3f + 0.7f * kotlin.math.abs(
                            kotlin.math.sin((tick + i * 2) * 0.6).toFloat())
                    else 0.3f
                    bar.animate().scaleY(target).setDuration(200).start()
                }
                tick++
                delay(300)
            }
        }
        return root
    }

    override fun onDestroyView() {
        // Nav muncul setelah return transition selesai agar container
        // tidak menyusut di tengah animasi balik ke mini player.
        val act = activity as? MainActivity
        act?.window?.decorView?.postDelayed({ act.setBottomNavVisible(true) }, 380)
        super.onDestroyView()
    }

    private fun repeatLabel(mode: Int): String =
        if (mode == 1) "Ulang surah" else "Ulang mati"

    private fun formatTime(ms: Int): String {
        val total = (ms / 1000).coerceAtLeast(0)
        return "%d:%02d".format(total / 60, total % 60)
    }
}
