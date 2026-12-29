package my.id.nurqalam.app.presentation

import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.os.Bundle
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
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
import my.id.nurqalam.app.presentation.components.NoorSheet
import my.id.nurqalam.app.presentation.components.noorBg

/**
 * Player besar Radio Murottal. Dibuka dari mini player dengan
 * shared-element transition (transitionName "radio_player") dan
 * kembali ke mini player saat collapse/back.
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

        val root = FrameLayout(ctx).apply {
            transitionName = "radio_player"
            setBackgroundColor(Color.rgb(5, 18, 13))
        }
        root.addView(ImageView(ctx).apply {
            setImageResource(R.drawable.bg_radio_player)
            scaleType = ImageView.ScaleType.CENTER_CROP
        }, FrameLayout.LayoutParams(-1, -1))
        root.addView(View(ctx).apply {
            background = android.graphics.drawable.GradientDrawable(
                android.graphics.drawable.GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(0xB304120D.toInt(), 0x6604120D, 0xF204120D.toInt())
            )
        }, FrameLayout.LayoutParams(-1, -1))

        val content = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(ctx.dp(20), ctx.dp(18), ctx.dp(20), ctx.dp(24))
            layoutParams = FrameLayout.LayoutParams(-1, -1)
        }
        root.addView(content)
        root.viewTreeObserver.addOnPreDrawListener(
            object : android.view.ViewTreeObserver.OnPreDrawListener {
                override fun onPreDraw(): Boolean {
                    root.viewTreeObserver.removeOnPreDrawListener(this)
                    startPostponedEnterTransition()
                    return true
                }
            })

        fun circleBtn(icon: Int, desc: String, size: Int = 46,
                      gold: Boolean = false, onTap: () -> Unit): FrameLayout =
            FrameLayout(ctx).apply {
                background = android.graphics.drawable.GradientDrawable().apply {
                    shape = android.graphics.drawable.GradientDrawable.OVAL
                    setColor(ctx.color(if (gold) R.color.accent else R.color.surface))
                    if (!gold) setStroke(maxOf(1, ctx.dp(1) / 2), ctx.color(R.color.hairline))
                }
                alpha = if (gold) 1f else 0.92f
                isClickable = true; isFocusable = true; pressScale()
                contentDescription = desc
                layoutParams = LinearLayout.LayoutParams(ctx.dp(size), ctx.dp(size))
                addView(ImageView(ctx).apply {
                    setImageResource(icon)
                    setColorFilter(ctx.color(if (gold) R.color.on_accent else R.color.text))
                    layoutParams = FrameLayout.LayoutParams(
                        ctx.dp(size / 2), ctx.dp(size / 2), Gravity.CENTER)
                })
                setOnClickListener { onTap() }
            }

        // Bar atas: collapse + judul kecil + menu
        val top = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        top.addView(circleBtn(R.drawable.ic_lucide_chevron_down,
            "Tutup player", 44) {
            parentFragmentManager.popBackStack()
        })
        top.addView(LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
            addView(TextView(ctx).apply {
                text = "RADIO MUROTTAL"; textSize = 11f; letterSpacing = 0.22f
                gravity = Gravity.CENTER
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                setTextColor(0xFFFFD98A.toInt()); setShadowLayer(6f,0f,2f,0xCC000000.toInt())
            })
            addView(TextView(ctx).apply {
                text = "NurQalam"; textSize = 13f; gravity = Gravity.CENTER
                setTextColor(0xE6FFFFFF.toInt()); setShadowLayer(6f,0f,2f,0xCC000000.toInt())
            })
        })
        lateinit var menuBtn: FrameLayout
        menuBtn = circleBtn(R.drawable.ic_lucide_ellipsis, "Menu player", 44) {
            NoorSheet(ctx, shownLatin,
                "Surah ke-$shownNomor • $shownArti • $shownTotal ayat")
                .tonal("Buka Ayat di Al-Qur'an") {
                    act.push(SurahFragment.newInstance(
                        shownNomor, RadioState.ayat.coerceAtLeast(1)))
                }
                .tonal("Mode Ulang: ${repeatLabel(RadioState.repeatMode)}") {
                    RadioService.send(ctx, RadioService.ACTION_REPEAT)
                }
                .tonal("Download Murottal Full") {
                    act.push(RadioFragment())
                }
                .tonal("Berhenti") {
                    RadioService.send(ctx, RadioService.ACTION_STOP)
                }
                .tonal("Tutup Player") { parentFragmentManager.popBackStack() }
                .show()
        }
        top.addView(menuBtn)
        content.addView(top)

        content.addView(View(ctx), LinearLayout.LayoutParams(-1, 0, 1f))

        val numberPill = TextView(ctx).apply {
            textSize = 12f; gravity = Gravity.CENTER
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            setTextColor(ctx.color(R.color.accent))
            background = ctx.noorBg(R.color.surface, 999, R.color.accent)
            setPadding(ctx.dp(14), ctx.dp(6), ctx.dp(14), ctx.dp(6))
            layoutParams = LinearLayout.LayoutParams(-2, -2).apply {
                gravity = Gravity.CENTER_HORIZONTAL
            }
        }
        content.addView(numberPill)

        val arab = TextView(ctx).apply {
            textSize = 58f; gravity = Gravity.CENTER
            typeface = ctx.arabTypeface()
            setLineSpacing(0f, 1.15f)
            setTextColor(0xFFFFFFFF.toInt()); setShadowLayer(12f,0f,3f,0xE6000000.toInt())
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply {
                topMargin = ctx.dp(8)
            }
        }
        content.addView(arab)

        val latin = TextView(ctx).apply {
            textSize = 34f; gravity = Gravity.CENTER
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            setTextColor(0xFFFFFFFF.toInt()); setShadowLayer(10f,0f,3f,0xE6000000.toInt())
        }
        content.addView(latin)

        val arti = TextView(ctx).apply {
            textSize = 15f; gravity = Gravity.CENTER
            setTextColor(0xFFF2E7CF.toInt()); setShadowLayer(7f,0f,2f,0xCC000000.toInt())
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply {
                topMargin = ctx.dp(3)
            }
        }
        content.addView(arti)

        val meta = TextView(ctx).apply {
            textSize = 13f; gravity = Gravity.CENTER
            setTextColor(0xE6FFFFFF.toInt()); setShadowLayer(6f,0f,2f,0xCC000000.toInt())
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply {
                topMargin = ctx.dp(10)
            }
        }
        content.addView(meta)

        // Qari, lalu equalizer di area sendiri (tidak overlap apa pun)
        val qariView = TextView(ctx).apply {
            text = my.id.nurqalam.app.data.Murottal.selected(ctx).qari; textSize = 14f; gravity = Gravity.CENTER
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            setTextColor(ctx.color(R.color.text))
            setShadowLayer(7f,0f,2f,0xCC000000.toInt())
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = ctx.dp(14) }
        }
        content.addView(qariView)
        val eqRow = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(-1, ctx.dp(20)).apply {
                topMargin = ctx.dp(8)
            }
        }
        val eqBars = (0 until 5).map {
            View(ctx).apply {
                background = ctx.noorBg(R.color.accent, 999)
                layoutParams = LinearLayout.LayoutParams(ctx.dp(3), ctx.dp(16)).apply {
                    leftMargin = ctx.dp(2); rightMargin = ctx.dp(2)
                    gravity = Gravity.BOTTOM
                }
                scaleY = 0.3f; pivotY = ctx.dp(16).toFloat()
            }.also { eqRow.addView(it) }
        }
        content.addView(eqRow)

        val ayatStatus = TextView(ctx).apply {
            textSize = 13f; gravity = Gravity.CENTER
            setTextColor(ctx.color(R.color.accent))
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply {
                topMargin = ctx.dp(12)
            }
        }
        content.addView(ayatStatus)

        var scrubbing = false
        val seek = SeekBar(ctx).apply {
            max = 1000
            progressDrawable?.setTint(ctx.color(R.color.accent))
            thumb?.setTint(ctx.color(R.color.accent))
            contentDescription = "Geser posisi audio surah"
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply {
                topMargin = ctx.dp(6)
            }
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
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
        }
        content.addView(seek)

        val timeRow = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
        }
        val elapsed = TextView(ctx).apply {
            text = "0:00"; textSize = 12f; fontFeatureSettings = "tnum"
            setTextColor(0xE6FFFFFF.toInt()); setShadowLayer(5f,0f,2f,0xCC000000.toInt())
            layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
        }
        val remaining = TextView(ctx).apply {
            text = "-0:00"; textSize = 12f; fontFeatureSettings = "tnum"
            gravity = Gravity.END
            setTextColor(0xE6FFFFFF.toInt()); setShadowLayer(5f,0f,2f,0xCC000000.toInt())
            layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
        }
        timeRow.addView(elapsed); timeRow.addView(remaining)
        content.addView(timeRow)

        // Kontrol simetris: 5 kolom sama lebar, area tombol sama tinggi
        // (pusat tombol sejajar), label di bawah ikon, tengah persis.
        val controls = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply {
                topMargin = ctx.dp(14)
            }
        }
        fun controlColumn(btn: FrameLayout, label: String): Pair<LinearLayout, TextView> {
            val labelView = TextView(ctx).apply {
                text = label; textSize = 10.5f; gravity = Gravity.CENTER
                maxLines = 1; includeFontPadding = false
                setTextColor(0xE6FFFFFF.toInt()); setShadowLayer(5f,0f,2f,0xCC000000.toInt())
                layoutParams = LinearLayout.LayoutParams(-1, ctx.dp(14)).apply {
                    topMargin = ctx.dp(6)
                }
            }
            val col = LinearLayout(ctx).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER_HORIZONTAL
                layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
                addView(FrameLayout(ctx).apply {
                    layoutParams = LinearLayout.LayoutParams(-1, ctx.dp(76))
                    addView(btn.apply {
                        layoutParams = FrameLayout.LayoutParams(
                            (layoutParams as LinearLayout.LayoutParams).width,
                            (layoutParams as LinearLayout.LayoutParams).height,
                            Gravity.CENTER
                        )
                    })
                })
                addView(labelView)
            }
            return col to labelView
        }
        lateinit var repeatIcon: ImageView
        val repeatBtn = circleBtn(R.drawable.ic_lucide_repeat, "Mode ulang", 48) {
            RadioService.send(ctx, RadioService.ACTION_REPEAT)
        }
        repeatIcon = repeatBtn.getChildAt(0) as ImageView
        val (repeatCol, repeatLabelView) = controlColumn(repeatBtn, "Ulang mati")
        controls.addView(repeatCol)
        controls.addView(controlColumn(
            circleBtn(R.drawable.ic_lucide_skip_back, "Surah sebelumnya", 56) {
                RadioService.send(ctx, RadioService.ACTION_PREV)
            }, "Sebelumnya").first)
        lateinit var playBtn: FrameLayout
        playBtn = circleBtn(R.drawable.ic_lucide_play, "Putar atau jeda", 72, gold = true) {
            if (RadioState.active) RadioService.send(ctx, RadioService.ACTION_TOGGLE)
            else RadioService.playSurah(ctx, shownNomor)
        }
        val playIcon = playBtn.getChildAt(0) as ImageView
        val (playCol, playLabelView) = controlColumn(playBtn, "Putar")
        controls.addView(playCol)
        controls.addView(controlColumn(
            circleBtn(R.drawable.ic_lucide_skip_forward, "Surah berikutnya", 56) {
                RadioService.send(ctx, RadioService.ACTION_NEXT)
            }, "Berikutnya").first)
        controls.addView(controlColumn(
            circleBtn(R.drawable.ic_lucide_square, "Berhenti", 48) {
                RadioService.send(ctx, RadioService.ACTION_STOP)
            }, "Berhenti").first)
        content.addView(controls)

        val downloadBtn = TextView(ctx).apply {
            gravity = Gravity.CENTER; textSize = 13.5f; maxLines = 1
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            setTextColor(0xFFFFFFFF.toInt())
            setShadowLayer(5f,0f,2f,0x99000000.toInt())
            background = android.graphics.drawable.GradientDrawable().apply {
                shape = android.graphics.drawable.GradientDrawable.RECTANGLE
                cornerRadius = ctx.dp(999).toFloat()
                setColor(0xB3121212.toInt())
                setStroke(maxOf(1, ctx.dp(1) / 2), 0x66F7F3EA)
            }
            setPadding(ctx.dp(18), ctx.dp(11), ctx.dp(18), ctx.dp(11))
            isClickable = true; pressScale()
            contentDescription = "Download surah ini untuk offline"
            layoutParams = LinearLayout.LayoutParams(-2, -2).apply {
                gravity = Gravity.CENTER_HORIZONTAL
                topMargin = ctx.dp(10)
            }
            setOnClickListener {
                val v = my.id.nurqalam.app.data.Murottal.selected(ctx)
                val f = my.id.nurqalam.app.data.Murottal.localFile(ctx, v, shownNomor)
                if (!f.exists() || f.length() <= 10_000) {
                    my.id.nurqalam.app.data.Murottal.enqueueSurah(ctx, v, shownNomor)
                    animate().scaleX(0.96f).scaleY(0.96f).setDuration(90)
                        .withEndAction { animate().scaleX(1f).scaleY(1f).duration = 180 }
                        .start()
                }
            }
        }
        content.addView(downloadBtn)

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

        lifecycleScope.launch {
            var tick = 0
            while (isAdded) {
                val st = RadioState
                if (st.active) {
                    shownNomor = st.surahNomor; shownLatin = st.surahLatin
                    shownArab = st.surahArab; shownArti = st.surahArti
                    shownTotal = st.totalAyat; shownTurun = st.surahTurun
                }
                numberPill.text = "SURAH KE-$shownNomor"
                arab.text = shownArab
                latin.text = shownLatin
                arti.text = shownArti
                meta.text = listOf("$shownTotal ayat", shownTurun)
                    .filter { it.isNotBlank() }.joinToString("  •  ")
                ayatStatus.text = when {
                    st.error != null -> st.error!!
                    st.loading -> "Memuat surah utuh…"
                    st.active -> "Surah utuh • $shownTotal ayat"
                    else -> "Ketuk putar untuk mulai"
                }
                val duration = st.durationMs.coerceAtLeast(0)
                val position = st.positionMs.coerceIn(0, maxOf(duration, 0))
                if (!scrubbing) {
                    seek.progress = if (duration > 0) position * 1000 / duration else 0
                }
                seek.isEnabled = duration > 0
                seek.alpha = if (duration > 0) 1f else 0.45f
                elapsed.text = formatTime(position)
                remaining.text = "-" + formatTime((duration - position).coerceAtLeast(0))
                val iconRes = if (st.playing) R.drawable.ic_lucide_pause
                    else R.drawable.ic_lucide_play
                if (playIcon.tag != iconRes) {
                    playIcon.tag = iconRes
                    playIcon.setImageResource(iconRes)
                    playBtn.scaleX = 0.92f; playBtn.scaleY = 0.92f
                    playBtn.animate().scaleX(1f).scaleY(1f).setDuration(220)
                        .setInterpolator(
                            android.view.animation.OvershootInterpolator(2f)).start()
                }
                qariView.text = st.qari.ifBlank {
                    my.id.nurqalam.app.data.Murottal.selected(ctx).qari }
                val mv = my.id.nurqalam.app.data.Murottal.selected(ctx)
                val mf = my.id.nurqalam.app.data.Murottal.localFile(ctx, mv, shownNomor)
                val mpct = my.id.nurqalam.app.data.Murottal.surahPct(ctx, mv, shownNomor)
                downloadBtn.text = when {
                    mf.exists() && mf.length() > 10_000 -> "Surah Ini Tersimpan Offline"
                    mpct in 0..99 -> "Mengunduh Surah Ini  $mpct%"
                    else -> "Download Surah Ini"
                }
                repeatLabelView.text = repeatLabel(st.repeatMode)
                playLabelView.text = if (st.playing) "Jeda" else "Putar"
                repeatIcon.setColorFilter(ctx.color(
                    if (st.repeatMode == 0) R.color.muted else R.color.accent))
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
