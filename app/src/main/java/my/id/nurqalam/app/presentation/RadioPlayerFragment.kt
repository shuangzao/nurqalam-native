package my.id.nurqalam.app.presentation

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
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
        act.setBottomNavVisible(false)

        val root = FrameLayout(ctx).apply {
            transitionName = "radio_player"
            setBackgroundColor(Color.rgb(5, 18, 13))
        }
        root.addView(MosqueNightView(ctx), FrameLayout.LayoutParams(-1, -1))

        val content = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(ctx.dp(20), ctx.dp(18), ctx.dp(20), ctx.dp(24))
            layoutParams = FrameLayout.LayoutParams(-1, -1)
        }
        root.addView(content)

        fun circleBtn(icon: Int, desc: String, size: Int = 46,
                      gold: Boolean = false, onTap: () -> Unit): FrameLayout =
            FrameLayout(ctx).apply {
                background = if (gold) ctx.noorBg(R.color.accent, 999)
                    else ctx.noorBg(R.color.surface, 999, R.color.hairline)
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
                setTextColor(ctx.color(R.color.accent))
            })
            addView(TextView(ctx).apply {
                text = "NurQalam"; textSize = 13f; gravity = Gravity.CENTER
                setTextColor(ctx.color(R.color.muted))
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
            background = ctx.noorBg(R.color.emerald_deep, 999, R.color.accent)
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
            setTextColor(ctx.color(R.color.text))
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply {
                topMargin = ctx.dp(8)
            }
        }
        content.addView(arab)

        val latin = TextView(ctx).apply {
            textSize = 34f; gravity = Gravity.CENTER
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            setTextColor(ctx.color(R.color.text))
        }
        content.addView(latin)

        val arti = TextView(ctx).apply {
            textSize = 15f; gravity = Gravity.CENTER
            setTextColor(Color.rgb(191, 227, 210))
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply {
                topMargin = ctx.dp(3)
            }
        }
        content.addView(arti)

        val meta = TextView(ctx).apply {
            textSize = 13f; gravity = Gravity.CENTER
            setTextColor(ctx.color(R.color.muted))
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply {
                topMargin = ctx.dp(10)
            }
        }
        content.addView(meta)

        // Qari + equalizer kecil
        val qariRow = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply {
                topMargin = ctx.dp(14)
            }
        }
        val eqBars = (0 until 5).map {
            View(ctx).apply {
                background = ctx.noorBg(R.color.accent, 999)
                layoutParams = LinearLayout.LayoutParams(ctx.dp(3), ctx.dp(16)).apply {
                    rightMargin = ctx.dp(3)
                }
                scaleY = 0.3f; pivotY = ctx.dp(16).toFloat()
            }.also { qariRow.addView(it) }
        }
        qariRow.addView(TextView(ctx).apply {
            text = "Mishary Rashid Al-Afasi"; textSize = 14f
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            setTextColor(ctx.color(R.color.text))
            layoutParams = LinearLayout.LayoutParams(-2, -2).apply {
                leftMargin = ctx.dp(8)
            }
        })
        content.addView(qariRow)

        val ayatStatus = TextView(ctx).apply {
            textSize = 13f; gravity = Gravity.CENTER
            setTextColor(ctx.color(R.color.accent))
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply {
                topMargin = ctx.dp(18)
            }
        }
        content.addView(ayatStatus)

        var scrubbing = false
        val seek = SeekBar(ctx).apply {
            max = 1000
            progressDrawable?.setTint(ctx.color(R.color.accent))
            thumb?.setTint(ctx.color(R.color.accent))
            contentDescription = "Geser posisi audio ayat"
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
            setTextColor(ctx.color(R.color.muted))
            layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
        }
        val remaining = TextView(ctx).apply {
            text = "-0:00"; textSize = 12f; fontFeatureSettings = "tnum"
            gravity = Gravity.END
            setTextColor(ctx.color(R.color.muted))
            layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
        }
        timeRow.addView(elapsed); timeRow.addView(remaining)
        content.addView(timeRow)

        // Kontrol: repeat / prev / play-pause / next / stop
        val controls = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply {
                topMargin = ctx.dp(16)
            }
        }
        lateinit var repeatIcon: ImageView
        lateinit var repeatLabelView: TextView
        val repeatWrap = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
            val btn = circleBtn(R.drawable.ic_lucide_repeat, "Mode ulang", 48) {
                RadioService.send(ctx, RadioService.ACTION_REPEAT)
            }
            repeatIcon = btn.getChildAt(0) as ImageView
            addView(btn)
            repeatLabelView = TextView(ctx).apply {
                textSize = 10.5f; gravity = Gravity.CENTER
                setTextColor(ctx.color(R.color.muted))
                layoutParams = LinearLayout.LayoutParams(-2, -2).apply {
                    topMargin = ctx.dp(4)
                }
            }
            addView(repeatLabelView)
        }
        controls.addView(repeatWrap)
        controls.addView(LinearLayout(ctx).apply {
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
            addView(circleBtn(R.drawable.ic_lucide_skip_back,
                "Ayat sebelumnya", 56) {
                RadioService.send(ctx, RadioService.ACTION_PREV)
            })
        })
        lateinit var playBtn: FrameLayout
        playBtn = circleBtn(R.drawable.ic_lucide_play, "Putar atau jeda", 78, gold = true) {
            if (RadioState.active) RadioService.send(ctx, RadioService.ACTION_TOGGLE)
            else RadioService.playSurah(ctx, shownNomor)
        }
        val playIcon = playBtn.getChildAt(0) as ImageView
        controls.addView(LinearLayout(ctx).apply {
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
            addView(playBtn)
        })
        controls.addView(LinearLayout(ctx).apply {
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
            addView(circleBtn(R.drawable.ic_lucide_skip_forward,
                "Ayat berikutnya", 56) {
                RadioService.send(ctx, RadioService.ACTION_NEXT)
            })
        })
        controls.addView(LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
            addView(circleBtn(R.drawable.ic_lucide_square, "Berhenti", 48) {
                RadioService.send(ctx, RadioService.ACTION_STOP)
            })
            addView(TextView(ctx).apply {
                text = "Berhenti"; textSize = 10.5f; gravity = Gravity.CENTER
                setTextColor(ctx.color(R.color.muted))
                layoutParams = LinearLayout.LayoutParams(-2, -2).apply {
                    topMargin = ctx.dp(4)
                }
            })
        })
        content.addView(controls)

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
                    st.loading -> "Memuat audio ayat ${st.ayat.coerceAtLeast(1)}"
                    st.active -> "Ayat ${st.ayat} dari $shownTotal"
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
                repeatLabelView.text = repeatLabel(st.repeatMode)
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
        (activity as? MainActivity)?.setBottomNavVisible(true)
        super.onDestroyView()
    }

    private fun repeatLabel(mode: Int): String = when (mode) {
        1 -> "Ulang ayat"
        2 -> "Ulang surah"
        else -> "Ulang mati"
    }

    private fun formatTime(ms: Int): String {
        val total = (ms / 1000).coerceAtLeast(0)
        return "%d:%02d".format(total / 60, total % 60)
    }
}

/** Latar malam masjid/minaret gambar sendiri (canvas), tanpa aset luar. */
private class MosqueNightView(context: android.content.Context) : View(context) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat(); val h = height.toFloat()
        paint.shader = LinearGradient(0f, 0f, 0f, h,
            intArrayOf(Color.rgb(4, 22, 16), Color.rgb(8, 42, 29),
                Color.rgb(5, 18, 13)),
            floatArrayOf(0f, 0.55f, 1f), Shader.TileMode.CLAMP)
        paint.style = Paint.Style.FILL
        canvas.drawRect(0f, 0f, w, h, paint)
        paint.shader = null

        // Bintang deterministik
        paint.color = Color.argb(150, 247, 243, 234)
        for (i in 0 until 70) {
            val x = ((i * 137) % 1000) / 1000f * w
            val y = ((i * 89) % 520) / 1000f * h
            val r = if (i % 7 == 0) 2.2f else 1.2f
            canvas.drawCircle(x, y, r, paint)
        }
        // Bulan sabit
        paint.color = Color.rgb(214, 178, 94)
        canvas.drawCircle(w * 0.82f, h * 0.13f, w * 0.045f, paint)
        paint.color = Color.rgb(6, 30, 20)
        canvas.drawCircle(w * 0.845f, h * 0.118f, w * 0.04f, paint)

        // Lengkung mihrab tipis
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 1.4f
        paint.color = Color.argb(70, 214, 178, 94)
        val arch = Path().apply {
            moveTo(w * 0.07f, h * 0.96f)
            lineTo(w * 0.07f, h * 0.34f)
            cubicTo(w * 0.07f, h * 0.16f, w * 0.30f, h * 0.10f, w * 0.5f, h * 0.045f)
            cubicTo(w * 0.70f, h * 0.10f, w * 0.93f, h * 0.16f, w * 0.93f, h * 0.34f)
            lineTo(w * 0.93f, h * 0.96f)
        }
        canvas.drawPath(arch, paint)

        // Siluet masjid + dua minaret
        paint.style = Paint.Style.FILL
        paint.color = Color.argb(235, 3, 14, 10)
        val base = h * 0.98f
        val bodyTop = h * 0.78f
        canvas.drawRect(w * 0.20f, bodyTop, w * 0.80f, base, paint)
        // Kubah tengah
        val dome = Path().apply {
            moveTo(w * 0.31f, bodyTop)
            cubicTo(w * 0.34f, h * 0.63f, w * 0.42f, h * 0.58f, w * 0.5f, h * 0.545f)
            cubicTo(w * 0.58f, h * 0.58f, w * 0.66f, h * 0.63f, w * 0.69f, bodyTop)
            close()
        }
        canvas.drawPath(dome, paint)
        canvas.drawRect(w * 0.494f, h * 0.50f, w * 0.506f, h * 0.55f, paint)
        canvas.drawCircle(w * 0.5f, h * 0.492f, w * 0.012f, paint)
        // Kubah kecil
        listOf(0.26f, 0.74f).forEach { cx ->
            val small = Path().apply {
                moveTo(w * (cx - 0.055f), bodyTop)
                cubicTo(w * (cx - 0.04f), h * 0.70f, w * (cx - 0.015f),
                    h * 0.68f, w * cx, h * 0.655f)
                cubicTo(w * (cx + 0.015f), h * 0.68f, w * (cx + 0.04f),
                    h * 0.70f, w * (cx + 0.055f), bodyTop)
                close()
            }
            canvas.drawPath(small, paint)
        }
        // Minaret
        listOf(0.12f, 0.88f).forEach { cx ->
            canvas.drawRect(w * (cx - 0.018f), h * 0.52f, w * (cx + 0.018f), base, paint)
            canvas.drawRect(w * (cx - 0.034f), h * 0.60f, w * (cx + 0.034f), h * 0.625f, paint)
            val spire = Path().apply {
                moveTo(w * (cx - 0.032f), h * 0.52f)
                lineTo(w * cx, h * 0.40f)
                lineTo(w * (cx + 0.032f), h * 0.52f)
                close()
            }
            canvas.drawPath(spire, paint)
            canvas.drawCircle(w * cx, h * 0.392f, w * 0.009f, paint)
        }
        // Jendela lengkung menyala
        paint.color = Color.argb(190, 214, 178, 94)
        for (i in 0 until 5) {
            val cx = w * (0.32f + i * 0.09f)
            val win = RectF(cx - w * 0.016f, h * 0.84f, cx + w * 0.016f, h * 0.93f)
            canvas.drawRoundRect(win, w * 0.016f, w * 0.016f, paint)
        }
        // Gradasi bawah agar kontrol terbaca
        paint.shader = LinearGradient(0f, h * 0.55f, 0f, h,
            intArrayOf(Color.TRANSPARENT, Color.argb(215, 4, 16, 11)),
            null, Shader.TileMode.CLAMP)
        canvas.drawRect(0f, h * 0.55f, w, h, paint)
        paint.shader = null
    }
}
