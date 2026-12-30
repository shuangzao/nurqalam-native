package my.id.nurqalam.app.presentation

import android.graphics.Typeface
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import my.id.nurqalam.app.R
import my.id.nurqalam.app.data.Repository
import my.id.nurqalam.app.domain.JUZ_START
import my.id.nurqalam.app.domain.Surah
import my.id.nurqalam.app.presentation.components.NoorChip
import my.id.nurqalam.app.presentation.components.NoorButton
import my.id.nurqalam.app.presentation.components.NoorButtonStyle
import my.id.nurqalam.app.presentation.components.NoorDownloadStatus
import my.id.nurqalam.app.presentation.components.NoorSearchField
import my.id.nurqalam.app.presentation.components.NoorViewModeToggle
import my.id.nurqalam.app.presentation.components.addGridRows
import my.id.nurqalam.app.presentation.components.animateLayoutSwap
import my.id.nurqalam.app.presentation.components.viewModeGrid

class QuranFragment : Fragment() {
    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        val view = inflater.inflate(R.layout.fragment_quran, container, false)
        val root = view.findViewById<LinearLayout>(R.id.root)
        val ctx = requireContext(); val act = requireActivity() as MainActivity

        root.addView(ctx.sceneHeader(
            R.drawable.scene_mosque, "Al-Qur'anul Karim", "Al-Qur'an",
            "114 surah • Arab, latin & terjemahan", serifTitle = false,
            pillText = "Kemenag", heightDp = 352,
            eyebrowIconRes = R.drawable.ic_ref_masjid,
            pillIconRes = R.drawable.ic_lucide_leaf,
            topBar = ctx.aaHeaderRow {
                ReadingSettings.showSheet(ctx, "Al-Qur'an") {
                    (activity as? MainActivity)?.refreshFragment(
                        this@QuranFragment, QuranFragment())
                }
            }
        ))

        // Basmalah: lengkung mihrab + medali masjid di tepi atas kartu,
        // ornamen hanya pinggiran halus, siluet blend di kaki kartu.
        val basmalahWrap = FrameLayout(ctx).apply {
            // Margin bawah nyata agar tidak mepet ke Lanjut Baca/search.
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply {
                bottomMargin = ctx.dp(26)
            }
        }
        val basmalah = ctx.card().ornamentEdges(0.45f).silhouetteFoot(64, 0.9f)
        basmalah.layoutParams = FrameLayout.LayoutParams(-1, -2).apply {
            topMargin = ctx.dp(2)
        }
        basmalah.inner.setPadding(ctx.dp(18), ctx.dp(22), ctx.dp(18), ctx.dp(18))
        basmalahWrap.addView(basmalah)
        basmalah.addView(TextView(ctx).apply {
            text = "بِسْمِ اللَّهِ الرَّحْمَٰنِ الرَّحِيمِ"
            textSize = ReadingSettings.scaledArab(ctx, 30f); gravity = Gravity.CENTER; typeface = ReadingSettings.typeface(ctx); setLineSpacing(0f, ReadingSettings.lineHeight(ctx))
            setTextColor(ctx.color(R.color.text))
        })
        basmalah.addView(ctx.goldDivider(diamond = true))
        basmalah.addView(TextView(ctx).apply {
            text = "Dengan nama Allah Yang Maha Pengasih,\nMaha Penyayang"
            textSize = 13f; gravity = Gravity.CENTER
            setTextColor(ctx.color(R.color.muted))
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = ctx.dp(6) }
        })
        root.addView(basmalahWrap)

        // Lanjut baca terakhir
        Repository(ctx).strGet("last_read")?.split(":")?.let { parts ->
            val sn = parts.getOrNull(0)?.toIntOrNull(); val sa = parts.getOrNull(1)?.toIntOrNull()
            if (sn != null && sa != null) {
                // Compact premium: satu baris ketuk, tanpa tombol emas besar
                val lanjut = ctx.card().ornamentEdges(0.35f)
                lanjut.orientation = LinearLayout.HORIZONTAL
                lanjut.gravity = Gravity.CENTER_VERTICAL
                lanjut.isClickable = true; lanjut.pressScale()
                lanjut.contentDescription = "Lanjut baca ayat $sa"
                lanjut.setOnClickListener { act.push(SurahFragment.newInstance(sn, sa)) }
                lanjut.addView(FrameLayout(ctx).apply {
                    setBackgroundResource(R.drawable.bg_circle_gold_ring)
                    layoutParams = LinearLayout.LayoutParams(ctx.dp(68), ctx.dp(68))
                        .apply { rightMargin = ctx.dp(12) }
                    addView(ImageView(ctx).apply {
                        setImageResource(R.drawable.ic_ref_tilawah)
                        scaleType = ImageView.ScaleType.FIT_CENTER
                        layoutParams = FrameLayout.LayoutParams(
                            ctx.dp(54), ctx.dp(54), Gravity.CENTER)
                    })
                })
                lanjut.addView(LinearLayout(ctx).apply {
                    orientation = LinearLayout.VERTICAL
                    layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
                    addView(ctx.eyebrow("Lanjut Baca"))
                    addView(TextView(ctx).apply {
                        text = parts.getOrNull(2) ?: "Surah $sn"
                        textSize = 17f; maxLines = 1
                        ellipsize = android.text.TextUtils.TruncateAt.END
                        typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                        setTextColor(ctx.color(R.color.text))
                        layoutParams = LinearLayout.LayoutParams(-1, -2)
                            .apply { topMargin = ctx.dp(2) }
                    })
                    addView(TextView(ctx).apply {
                        text = "Terakhir dibaca ayat $sa"
                        textSize = 13f; setTextColor(ctx.color(R.color.muted))
                    })
                })
                lanjut.addView(TextView(ctx).apply {
                    text = "Ayat $sa  ›"; textSize = 12.5f
                    fontFeatureSettings = "tnum"
                    typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                    setTextColor(ctx.color(R.color.on_accent))
                    background = android.graphics.drawable.GradientDrawable(
                        android.graphics.drawable.GradientDrawable.Orientation.TOP_BOTTOM,
                        intArrayOf(NoorTheme.current.accentLight, NoorTheme.current.accent, NoorTheme.current.accentDark)
                    ).apply { cornerRadius = ctx.dp(999).toFloat() }
                    setPadding(ctx.dp(14), ctx.dp(8), ctx.dp(14), ctx.dp(8))
                })
                lanjut.riseIn()
                root.addView(lanjut)
            }
        }

        // Search pill + cari ayat
        val search = NoorSearchField(ctx, "Cari surah…") {
            ReadingSettings.showSheet(ctx, "Al-Qur'an") {
                (activity as? MainActivity)?.refreshFragment(
                    this@QuranFragment, QuranFragment())
            }
        }
        search.layoutParams = LinearLayout.LayoutParams(-1, -2)
            .apply { bottomMargin = ctx.dp(20) }
        root.addView(search)
        root.addView(LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER
            isClickable = true; isFocusable = true; pressScale()
            contentDescription = "Cari Ayat dari Kata Kunci"
            background = android.graphics.drawable.GradientDrawable(
                android.graphics.drawable.GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(NoorTheme.current.accentLight, NoorTheme.current.accentLight, NoorTheme.current.accentDark)
            ).apply {
                cornerRadius = ctx.dp(999).toFloat()
                setStroke(maxOf(1, ctx.dp(1)), NoorTheme.current.accentLight)
            }
            elevation = ctx.dp(7).toFloat()
            setPadding(ctx.dp(20), ctx.dp(15), ctx.dp(20), ctx.dp(15))
            layoutParams = LinearLayout.LayoutParams(-1, -2)
                .apply { bottomMargin = ctx.dp(20) }
            addView(ImageView(ctx).apply {
                setImageResource(R.drawable.ic_lucide_book_open)
                setColorFilter(NoorTheme.current.onAccent)
                layoutParams = LinearLayout.LayoutParams(ctx.dp(23), ctx.dp(23))
                    .apply { rightMargin = ctx.dp(10) }
            })
            addView(TextView(ctx).apply {
                text = "Cari Ayat dari Kata Kunci"; textSize = 16f
                typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
                setTextColor(NoorTheme.current.onAccent)
            })
            setOnClickListener { act.push(CariAyatFragment()) }
        })

        // Juz: horizontal scroll chips
        root.addView(ctx.sectionHeader("Per Juz", "Ketuk untuk lompat ke awal juz",
            trailingIconRes = R.drawable.ic_lucide_settings) {
            ReadingSettings.showSheet(ctx, "Al-Qur'an") {
                (activity as? MainActivity)?.refreshFragment(
                    this@QuranFragment, QuranFragment())
            }
        })
        val juzScroll = HorizontalScrollView(ctx).apply {
            isHorizontalScrollBarEnabled = false
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = ctx.dp(6) }
        }
        val juzRow = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL }
        JUZ_START.forEachIndexed { i, (surah, ayat) ->
            juzRow.addView(NoorChip(ctx, "Juz ${i + 1}") {
                act.push(SurahFragment.newInstance(surah, ayat))
            })
        }
        juzScroll.addView(juzRow)
        root.addView(juzScroll)

        if (!Repository(ctx).hasOfflineQuran()) {
            root.addView(ctx.sub("114 surah • ±3,8 MB • belum terunduh"))
        } else {
            root.addView(ctx.sub("114 surah • 6.236 ayat • offline"))
        }
        root.addView(ctx.sectionHeader("Daftar Surah"))
        val listBox = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
        var gridMode = ctx.viewModeGrid("surah")
        var currentFilter = ""
        lateinit var renderRef: (String) -> Unit
        root.addView(NoorViewModeToggle(ctx, "surah") { g ->
            gridMode = g; renderRef(currentFilter); listBox.animateLayoutSwap()
        })
        root.addView(listBox)
        repeat(5) { listBox.addView(ctx.skeleton(64)) }
        act.loading(true)
        lifecycleScope.launch {
            try {
                val surahs = withContext(Dispatchers.IO) { Repository(ctx).surahList() }
                val indeks = withContext(Dispatchers.Default) {
                    surahs.map { "${it.latin} ${it.arti} ${it.nama}".lowercase() }
                }
                var generasi = 0
                fun render(filter: String) {
                    currentFilter = filter
                    val gen = ++generasi
                    lifecycleScope.launch {
                        val shown = withContext(Dispatchers.Default) {
                            val q = filter.trim().lowercase()
                            if (q.isBlank()) surahs
                            else surahs.indices.filter { indeks[it].contains(q) }
                                .map { surahs[it] }
                        }
                        if (gen != generasi || !isAdded) return@launch
                        listBox.clear()
                        if (gridMode) {
                            // Grid bertahap per 16 kartu agar tidak lag.
                            val cards = shown.map { s ->
                                surahGridCard(s) {
                                    act.push(SurahFragment.newInstance(s.nomor, 1))
                                }
                            }
                            cards.chunked(16).forEach { chunk ->
                                if (gen != generasi || !isAdded) return@launch
                                listBox.addGridRows(chunk, columns = 2)
                                delay(16)
                            }
                        } else shown.forEachIndexed { i, s ->
                            if (gen != generasi || !isAdded) return@launch
                            if (i > 0) listBox.addView(ctx.hairline())
                            listBox.addView(surahRow(s) {
                                act.push(SurahFragment.newInstance(s.nomor, 1))
                            })
                            if (i % 16 == 15) delay(16)
                        }
                        if (shown.isEmpty()) listBox.addView(ctx.sub("Tidak ada surah cocok."))
                    }
                }
                renderRef = { render(it) }
                render("")
                var debounce: Job? = null
                search.addTextChangedListener(object : TextWatcher {
                    override fun afterTextChanged(e: Editable?) {
                        debounce?.cancel()
                        debounce = lifecycleScope.launch {
                            delay(200)
                            if (isAdded) render(e?.toString() ?: "")
                        }
                    }
                    override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
                    override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
                })
            } catch (e: Exception) {
                listBox.clear()
                listBox.addView(ctx.sub("Gagal memuat: ${e.message}"))
                listBox.addView(ctx.primaryButton("Coba lagi") { act.show(QuranFragment()) })
            } finally { act.loading(false) }
        }
        return view
    }

    private fun surahGridCard(s: Surah, onClick: () -> Unit): View {
        val ctx = requireContext()
        return ctx.card().apply {
            isClickable = true; isFocusable = true; pressScale()
            contentDescription = "Buka surah ${s.latin}"
            setOnClickListener { onClick() }
            addView(TextView(ctx).apply {
                text = "${s.nomor}"; textSize = 12f
                fontFeatureSettings = "tnum"
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                setTextColor(ctx.color(R.color.accent))
                setBackgroundResource(R.drawable.bg_chip_pill)
                setPadding(ctx.dp(10), ctx.dp(4), ctx.dp(10), ctx.dp(4))
                layoutParams = LinearLayout.LayoutParams(-2, -2)
            })
            addView(TextView(ctx).apply {
                text = s.nama; textSize = ReadingSettings.scaledArab(ctx, 25f)
                gravity = Gravity.END
                typeface = ReadingSettings.typeface(ctx)
                setLineSpacing(0f, ReadingSettings.lineHeight(ctx))
                maxLines = 1
                ellipsize = android.text.TextUtils.TruncateAt.END
                setTextColor(ctx.color(R.color.text))
                layoutParams = LinearLayout.LayoutParams(-1, -2)
                    .apply { topMargin = ctx.dp(8) }
            })
            addView(TextView(ctx).apply {
                text = s.latin; textSize = 16f; maxLines = 1
                ellipsize = android.text.TextUtils.TruncateAt.END
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                setTextColor(ctx.color(R.color.text))
            })
            addView(TextView(ctx).apply {
                text = "${s.arti} • ${s.ayat} ayat"; textSize = 12f
                maxLines = 2
                ellipsize = android.text.TextUtils.TruncateAt.END
                setTextColor(ctx.color(R.color.muted))
                layoutParams = LinearLayout.LayoutParams(-1, -2)
                    .apply { topMargin = ctx.dp(2) }
            })
        }
    }

    private fun surahRow(s: Surah, onClick: () -> Unit): View {
        val ctx = requireContext()
        return LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            setPadding(0, ctx.dp(14), 0, ctx.dp(14))
            isClickable = true; isFocusable = true; pressScale()
            setOnClickListener { onClick() }
            // Rosette bintang delapan emas
            addView(FrameLayout(ctx).apply {
                layoutParams = LinearLayout.LayoutParams(ctx.dp(54), ctx.dp(54)).apply {
                    rightMargin = ctx.dp(12)
                }
                addView(RosetteView(ctx).apply {
                    layoutParams = FrameLayout.LayoutParams(ctx.dp(44), ctx.dp(44), Gravity.CENTER)
                })
                addView(TextView(ctx).apply {
                    text = "${s.nomor}"; textSize = 14f; gravity = Gravity.CENTER
                    fontFeatureSettings = "tnum"
                    typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                    setTextColor(ctx.color(R.color.accent))
                    layoutParams = FrameLayout.LayoutParams(-1, -1, Gravity.CENTER)
                })
            })
            addView(LinearLayout(ctx).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
                addView(TextView(ctx).apply {
                    text = s.latin; textSize = 17f
                    typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                    setTextColor(ctx.color(R.color.text))
                })
                addView(TextView(ctx).apply {
                    text = "${s.arti} • ${s.ayat} ayat • ${s.turun}"
                    textSize = 13f; setTextColor(ctx.color(R.color.muted))
                    layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = ctx.dp(2) }
                })
            })
            addView(TextView(ctx).apply {
                text = s.nama; textSize = ReadingSettings.scaledArab(ctx, 24f)
                typeface = ReadingSettings.typeface(ctx)
                setLineSpacing(0f, ReadingSettings.lineHeight(ctx))
                setTextColor(ctx.color(R.color.text))
            })
        }
    }
}

class SurahFragment : Fragment() {
    companion object {
        fun newInstance(nomor: Int, ayat: Int) = SurahFragment().apply {
            arguments = Bundle().apply { putInt("nomor", nomor); putInt("ayat", ayat) }
        }
    }

    private var player: android.media.MediaPlayer? = null
    private var playingIndex = -1
    private var paused = false
    // Anti loncat ayat: tiap playAt menaikkan generasi; callback player
    // lama (prepared/completion/error) yang datang terlambat diabaikan.
    private var playGen = 0
    override fun onDestroyView() {
        playGen++; player?.release(); player = null; playingIndex = -1
        super.onDestroyView()
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        val view = inflater.inflate(R.layout.fragment_surah, container, false)
        val frame = view as FrameLayout
        val scroll = view.findViewById<android.widget.ScrollView>(R.id.scroll)
        // Reserve space player: scroll berhenti di atas player, tidak tertimpa.
        val column = LinearLayout(requireContext()).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = FrameLayout.LayoutParams(-1, -1)
        }
        frame.removeView(scroll)
        column.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        frame.addView(column)
        val root = view.findViewById<LinearLayout>(R.id.root)
        val ctx = requireContext(); val act = requireActivity() as MainActivity
        val nomor = arguments?.getInt("nomor") ?: 1
        val startAyat = arguments?.getInt("ayat") ?: 1

        // Aksi compact kanan atas sejajar Aa: putar semua, unduh
        // (ring progress -> ceklis), info Tentang Surah.
        var headerPlayAction: () -> Unit = {}
        var headerDownloadAction: () -> Unit = {}
        var headerInfoAction: (View) -> Unit = {}
        fun headerBtn(icon: Int, desc: String, gold: Boolean = false,
                      onTap: (View) -> Unit): FrameLayout =
            FrameLayout(ctx).apply {
                setBackgroundResource(
                    if (gold) R.drawable.bg_circle_accent else R.drawable.bg_circle)
                isClickable = true; isFocusable = true; pressScale()
                contentDescription = desc
                layoutParams = LinearLayout.LayoutParams(ctx.dp(44), ctx.dp(44))
                addView(ImageView(ctx).apply {
                    setImageResource(icon)
                    setColorFilter(ctx.color(
                        if (gold) R.color.on_accent else R.color.text))
                    layoutParams = FrameLayout.LayoutParams(
                        ctx.dp(20), ctx.dp(20), Gravity.CENTER)
                })
                setOnClickListener { onTap(this) }
            }
        val headerPlay = headerBtn(R.drawable.ic_lucide_play,
            "Putar semua ayat", gold = true) { headerPlayAction() }
        val downloadRing = DownloadRingView(ctx)
        val headerDownload = FrameLayout(ctx).apply {
            setBackgroundResource(R.drawable.bg_circle)
            isClickable = true; isFocusable = true; pressScale()
            contentDescription = "Unduh audio surah ini"
            layoutParams = LinearLayout.LayoutParams(ctx.dp(44), ctx.dp(44))
            addView(downloadRing, FrameLayout.LayoutParams(-1, -1))
            addView(ImageView(ctx).apply {
                setImageResource(R.drawable.ic_lucide_download)
                setColorFilter(ctx.color(R.color.text))
                layoutParams = FrameLayout.LayoutParams(
                    ctx.dp(19), ctx.dp(19), Gravity.CENTER)
            })
            setOnClickListener { headerDownloadAction() }
        }
        val headerDownloadIcon = headerDownload.getChildAt(1) as ImageView
        val headerInfo = headerBtn(R.drawable.ic_lucide_info,
            "Tentang surah ini") { headerInfoAction(it) }
        root.addView(ctx.backBar("AL-QUR'AN",
            { parentFragmentManager.popBackStack() },
            onAa = {
                ReadingSettings.showSheet(ctx, "Al-Qur'an") {
                    (activity as? MainActivity)?.refreshFragment(
                        this@SurahFragment,
                        SurahFragment.newInstance(nomor, startAyat))
                }
            },
            extraActions = listOf(headerPlay, headerDownload, headerInfo)))
        val headBox = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
        headBox.addView(ctx.skeleton(120))
        root.addView(headBox)
        val ayatBox = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
        root.addView(ayatBox)
        act.loading(true)

        lifecycleScope.launch {
            try {
                val (surah, allAyat) = withContext(Dispatchers.IO) { Repository(ctx).ayatList(nomor) }
                val ayat = allAyat.filter { it.nomor >= startAyat }
                val cards = MutableList<M3Card?>(ayat.size) { null }
                lateinit var status: TextView
                // ── Sticky audio player di bawah (kayak app Qur'an lain) ──
                lateinit var playerTitle: TextView
                lateinit var playerSub: TextView
                lateinit var playIcon: ImageView
                lateinit var prevBtn: FrameLayout
                lateinit var nextBtn: FrameLayout
                lateinit var progressFill: View
                var progressAnimator: android.animation.ValueAnimator? = null

                fun setProgress(fraction: Float, animate: Boolean = true) {
                    val track = progressFill.parent as? View ?: return
                    val target = (track.width * fraction.coerceIn(0f, 1f)).toInt()
                    progressAnimator?.cancel()
                    if (animate && track.width > 0) {
                        val start = progressFill.layoutParams.width.coerceAtLeast(0)
                        progressAnimator = android.animation.ValueAnimator
                            .ofInt(start, target).apply {
                                duration = 350
                                interpolator = android.view.animation.DecelerateInterpolator()
                                addUpdateListener {
                                    progressFill.layoutParams =
                                        progressFill.layoutParams.apply {
                                            width = it.animatedValue as Int
                                        }
                                }
                                start()
                            }
                    } else {
                        progressFill.layoutParams =
                            progressFill.layoutParams.apply { width = target }
                    }
                }

                fun updatePlayer() {
                    val playing = runCatching { player?.isPlaying }.getOrNull() == true
                    val idx = playingIndex
                    playerTitle.text = if (idx in ayat.indices)
                        "${surah.latin} • Ayat ${ayat[idx].nomor} dari ${surah.ayat}"
                    else "${surah.latin} • ${surah.ayat} ayat"
                    playerSub.text = when {
                        playing -> "Murottal Al-Afasi • otomatis pindah ayat"
                        paused && idx >= 0 -> "Jeda • ketuk play untuk lanjut"
                        idx >= 0 -> "Memuat audio ayat ${ayat[idx].nomor}…"
                        else -> "Murottal per ayat • Al-Afasi"
                    }
                    val iconRes = if (playing) R.drawable.ic_lucide_pause
                        else R.drawable.ic_lucide_play
                    if (playIcon.tag != iconRes) {
                        playIcon.tag = iconRes
                        playIcon.setImageResource(iconRes)
                        playIcon.scaleX = 0.6f; playIcon.scaleY = 0.6f; playIcon.alpha = 0.4f
                        playIcon.animate().scaleX(1f).scaleY(1f).alpha(1f)
                            .setDuration(240)
                            .setInterpolator(
                                android.view.animation.OvershootInterpolator(2.2f)
                            ).start()
                    }
                    prevBtn.alpha = if (idx > 0) 1f else 0.35f
                    nextBtn.alpha = if (idx < ayat.lastIndex) 1f else 0.35f
                    if (idx < 0) setProgress(0f)
                }

                var highlighted = -1
                fun paintCard(i: Int, active: Boolean) {
                    val card = cards.getOrNull(i) ?: return
                    card.strokeColor = ctx.color(if (active) R.color.accent else R.color.hairline)
                    card.strokeWidth = ctx.dp(if (active) 2 else 1)
                    card.setCardBackgroundColor(
                        ctx.color(if (active) R.color.accent_soft else R.color.surface))
                }
                fun highlight(index: Int, scrollTo: Boolean) {
                    if (highlighted != index) {
                        paintCard(highlighted, false)
                        paintCard(index, true)
                        highlighted = index
                    }
                    if (scrollTo && index in cards.indices) {
                        val card = cards[index] ?: return
                        card.post {
                            var y = 0; var v: View? = card
                            while (v != null && v != root) { y += v.top; v = v.parent as? View }
                            scroll.smoothScrollTo(0, (y - ctx.dp(84)).coerceAtLeast(0))
                        }
                    }
                }

                lateinit var playAtRef: (Int) -> Unit
                var playerBarRef: View? = null
                fun playAt(index: Int, retry: Boolean = false) {
                    playAtRef = { playAt(it) }
                    val gen = ++playGen
                    if (index !in ayat.indices) {
                        player?.release(); player = null
                        playingIndex = -1; paused = false
                        highlight(-1, false)
                        status.text = "Murottal selesai. Barakallahu fiik."
                        updatePlayer(); setProgress(1f)
                        playerBarRef?.let { bar ->
                            bar.animate().alpha(0f)
                                .translationY(ctx.dp(90).toFloat())
                                .setDuration(320)
                                .withEndAction { bar.visibility = View.GONE }
                                .start()
                        }
                        return
                    }
                    val a = ayat[index]
                    if (a.audio.isBlank()) { playAt(index + 1); return }
                    // Player hanya muncul saat play diklik
                    playerBarRef?.let { bar ->
                        if (bar.visibility != View.VISIBLE) {
                            bar.visibility = View.VISIBLE
                            bar.alpha = 0f
                            bar.translationY = ctx.dp(90).toFloat()
                            bar.animate().alpha(1f).translationY(0f)
                                .setDuration(360)
                                .setInterpolator(
                                    android.view.animation.DecelerateInterpolator())
                                .start()
                        }
                    }
                    playingIndex = index; paused = false
                    highlight(index, true)
                    status.text = "Memutar ayat ${a.nomor} dari ${surah.ayat} • Al-Afasi"
                    updatePlayer()
                    Repository(ctx).strSet(
                        "last_read", "${surah.nomor}:${a.nomor}:${surah.latin}"
                    )
                    val repoAudio = Repository(ctx)
                    val cached = repoAudio.cachedAyahAudio(surah.nomor, a.nomor)
                    // Lepas player lama SETELAH generasi naik: callback
                    // lamanya otomatis tidak valid.
                    player?.release()
                    var advanced = false
                    fun advanceOnce() {
                        if (advanced || gen != playGen) return
                        advanced = true
                        playAt(index + 1)
                    }
                    val mp = android.media.MediaPlayer()
                    player = mp
                    try {
                        mp.setDataSource(cached?.absolutePath ?: a.audio)
                    } catch (e: Exception) {
                        if (!retry) playAt(index, retry = true) else advanceOnce()
                        return
                    }
                    mp.setOnPreparedListener {
                        if (gen != playGen || player !== mp) return@setOnPreparedListener
                        runCatching { it.start() }; updatePlayer()
                    }
                    mp.setOnCompletionListener {
                        // Hanya maju sekali, dan hanya dari player aktif.
                        if (player !== mp) return@setOnCompletionListener
                        advanceOnce()
                    }
                    mp.setOnErrorListener { _, _, _ ->
                        if (gen != playGen || player !== mp) return@setOnErrorListener true
                        // Error TIDAK langsung loncat: coba ayat yang sama
                        // sekali lagi, baru lanjut bila tetap gagal.
                        // (Dulu error+completion sama-sama maju = loncat 2 ayat.)
                        if (!retry) {
                            status.text = "Audio ayat ${a.nomor} tersendat, mencoba lagi…"
                            android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({
                                if (gen == playGen) playAt(index, retry = true)
                            }, 600)
                        } else {
                            status.text = "Audio ayat ${a.nomor} gagal, lanjut berikutnya…"
                            advanceOnce()
                        }
                        true
                    }
                    mp.prepareAsync()
                }

                headBox.clear()
                val hero = ctx.heroCard()
                hero.addView(TextView(ctx).apply {
                    text = surah.nama; textSize = ReadingSettings.scaledArab(ctx, 32f); gravity = Gravity.CENTER
                    typeface = ReadingSettings.typeface(ctx)
                    setLineSpacing(0f, ReadingSettings.lineHeight(ctx)); setTextColor(ctx.color(R.color.text))
                })
                hero.addView(TextView(ctx).apply {
                    text = surah.latin; textSize = 19f; gravity = Gravity.CENTER
                    typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                    setTextColor(ctx.color(R.color.text))
                })
                hero.addView(TextView(ctx).apply {
                    text = "${surah.arti} • ${surah.ayat} ayat • ${surah.turun}" +
                        if (startAyat > 1) " • mulai ayat $startAyat" else ""
                    textSize = 13f; gravity = Gravity.CENTER
                    setTextColor(ctx.color(R.color.muted))
                    layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = ctx.dp(4) }
                })
                status = TextView(ctx).apply {
                    text = "Murottal per ayat, otomatis pindah & menyorot ayat aktif"
                    textSize = 12.5f; gravity = Gravity.CENTER
                    setTextColor(ctx.color(R.color.muted))
                    layoutParams = LinearLayout.LayoutParams(-1, -2).apply {
                        topMargin = ctx.dp(7); bottomMargin = ctx.dp(2)
                    }
                }
                hero.addView(status)
                headBox.addView(hero)
                headerPlayAction = { playAt(0) }
                headerInfoAction = { infoBtn ->
                    act.pushShared(TentangSurahFragment.newInstance(surah),
                        infoBtn, "tentang_surah")
                }
                var dlStop = false
                var dlRunning = false
                lateinit var dlBtn: NoorButton
                lateinit var dlStopBtn: NoorButton
                fun dlCount(): Int {
                    val r = Repository(ctx)
                    return ayat.count { r.cachedAyahAudio(surah.nomor, it.nomor) != null }
                }
                var dlCached = -1
                fun refreshDl() {
                    if (dlCached < 0) {
                        lifecycleScope.launch {
                            dlCached = withContext(Dispatchers.IO) { dlCount() }
                            if (isAdded) refreshDl()
                        }
                        return
                    }
                    val n = dlCached
                    val fraction = n.toFloat() / ayat.size.coerceAtLeast(1)
                    downloadRing.progress = fraction
                    val complete = n >= ayat.size
                    headerDownloadIcon.setImageResource(
                        if (complete) R.drawable.ic_lucide_check
                        else R.drawable.ic_lucide_download)
                    headerDownloadIcon.setColorFilter(ctx.color(
                        if (complete) R.color.green else R.color.accent))
                    headerDownload.contentDescription = when {
                        dlRunning -> "Mengunduh audio, $n dari ${ayat.size} ayat. Ketuk untuk stop"
                        complete -> "Audio lengkap offline"
                        n > 0 -> "Lanjut unduh audio, $n dari ${ayat.size} ayat"
                        else -> "Unduh audio surah ini"
                    }
                }
                fun startDownload() {
                    if (dlRunning) return
                    if (dlCount() >= ayat.size) {
                        root.snack("Audio ${surah.latin} lengkap, bisa offline")
                        return
                    }
                    dlRunning = true; dlStop = false
                    refreshDl()
                    lifecycleScope.launch {
                        var gagal = 0
                        try {
                            val r = Repository(ctx)
                            for (a in ayat) {
                                if (dlStop) break
                                if (r.cachedAyahAudio(surah.nomor, a.nomor) != null)
                                    continue
                                val ok = withContext(Dispatchers.IO) {
                                    runCatching {
                                        r.downloadAyahAudio(surah.nomor, a.nomor, a.audio)
                                    }.isSuccess
                                }
                                if (!ok) gagal++
                                refreshDl()
                            }
                            val n = dlCount()
                            root.snack(when {
                                dlStop -> "Unduhan dihentikan, $n dari ${ayat.size} ayat"
                                n >= ayat.size -> "Audio ${surah.latin} lengkap, bisa offline"
                                else -> "$n dari ${ayat.size} ayat terunduh, ketuk ikon untuk lanjut"
                            })
                        } finally {
                            dlRunning = false
                            refreshDl()
                        }
                    }
                }
                fun showDownloadSheet() {
                    val n = dlCount()
                    val sheet = my.id.nurqalam.app.presentation.components.NoorSheet(
                        ctx, "Audio ${surah.latin}",
                        "$n dari ${ayat.size} ayat terunduh" +
                            if (dlRunning) " • sedang mengunduh" else "")
                    if (dlRunning) {
                        sheet.primary("Stop Unduh") {
                            dlStop = true
                            root.snack("Menghentikan unduhan")
                        }
                    } else if (n < ayat.size) {
                        sheet.primary(
                            if (n > 0) "Lanjut Unduh" else "Unduh Audio"
                        ) { startDownload() }
                    }
                    sheet.tonal("Tutup") {}.show()
                }
                headerDownloadAction = {
                    if (dlRunning || dlCount() in 1 until ayat.size) {
                        showDownloadSheet()
                    } else startDownload()
                }
                refreshDl()

                // ── Sticky player: nempel bawah, selalu terjangkau jempol ──
                fun roundBtn(iconRes: Int, size: Int, gold: Boolean, desc: String,
                             onTap: () -> Unit): FrameLayout = FrameLayout(ctx).apply {
                    setBackgroundResource(
                        if (gold) R.drawable.bg_circle_accent else R.drawable.bg_circle
                    )
                    isClickable = true; pressScale(); contentDescription = desc
                    layoutParams = LinearLayout.LayoutParams(ctx.dp(size), ctx.dp(size))
                    val icon = ImageView(ctx).apply {
                        setImageResource(iconRes)
                        setColorFilter(ctx.color(if (gold) R.color.on_accent else R.color.text))
                        layoutParams = FrameLayout.LayoutParams(
                            ctx.dp(size / 2), ctx.dp(size / 2), Gravity.CENTER
                        )
                    }
                    if (gold) playIcon = icon
                    addView(icon)
                    setOnClickListener { onTap() }
                }
                val playerBar = LinearLayout(ctx).apply {
                    orientation = LinearLayout.VERTICAL
                    setBackgroundResource(R.drawable.bg_card)
                    elevation = ctx.dp(10).toFloat()
                    setPadding(ctx.dp(14), ctx.dp(10), ctx.dp(10), ctx.dp(10))
                    layoutParams = LinearLayout.LayoutParams(-1, -2).apply {
                        leftMargin = ctx.dp(12); rightMargin = ctx.dp(12)
                        topMargin = ctx.dp(8)
                        bottomMargin = ctx.dp(76) // reserve di atas bottom nav
                    }
                }
                // Progres posisi ayat (berjalan mengikuti audio)
                val track = FrameLayout(ctx).apply {
                    setBackgroundColor(ctx.color(R.color.hairline))
                    layoutParams = LinearLayout.LayoutParams(-1, ctx.dp(3))
                        .apply { bottomMargin = ctx.dp(10); rightMargin = ctx.dp(4) }
                }
                progressFill = View(ctx).apply {
                    setBackgroundColor(ctx.color(R.color.accent))
                    layoutParams = FrameLayout.LayoutParams(0, -1)
                }
                track.addView(progressFill)
                playerBar.addView(track)
                playerBar.addView(LinearLayout(ctx).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    addView(LinearLayout(ctx).apply {
                        orientation = LinearLayout.VERTICAL
                        layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
                            .apply { rightMargin = ctx.dp(8) }
                        playerTitle = TextView(ctx).apply {
                            textSize = 15f; maxLines = 1
                            ellipsize = android.text.TextUtils.TruncateAt.END
                            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                            setTextColor(ctx.color(R.color.text))
                        }
                        addView(playerTitle)
                        playerSub = TextView(ctx).apply {
                            textSize = 12f; maxLines = 1
                            ellipsize = android.text.TextUtils.TruncateAt.END
                            setTextColor(ctx.color(R.color.muted))
                            layoutParams = LinearLayout.LayoutParams(-1, -2)
                                .apply { topMargin = ctx.dp(2) }
                        }
                        addView(playerSub)
                    })
                    prevBtn = roundBtn(R.drawable.ic_lucide_chevron_left, 44, false,
                        "Ayat sebelumnya") {
                        if (playingIndex > 0) playAt(playingIndex - 1)
                    }
                    addView(prevBtn)
                    addView(roundBtn(R.drawable.ic_lucide_play, 54, true,
                        "Putar atau jeda murottal") {
                        when {
                            runCatching { player?.isPlaying }.getOrNull() == true -> {
                                runCatching { player?.pause() }; paused = true
                                status.text = "Jeda di ayat ${ayat.getOrNull(playingIndex)?.nomor ?: "-"}"
                                updatePlayer()
                            }
                            paused && player != null -> {
                                runCatching { player?.start() }; paused = false
                                status.text = "Memutar ayat ${ayat.getOrNull(playingIndex)?.nomor ?: "-"} dari ${surah.ayat} • Al-Afasi"
                                updatePlayer()
                            }
                            else -> playAt(if (playingIndex >= 0) playingIndex else 0)
                        }
                    }.apply {
                        (layoutParams as LinearLayout.LayoutParams).apply {
                            leftMargin = ctx.dp(6); rightMargin = ctx.dp(6)
                        }
                    })
                    nextBtn = roundBtn(R.drawable.ic_lucide_chevron_right, 44, false,
                        "Ayat berikutnya") {
                        playAt(if (playingIndex < 0) 0 else playingIndex + 1)
                    }
                    addView(nextBtn)
                })
                // Sembunyi total sebelum diputar: baru muncul saat
                // play per ayat / Putar Semua diklik (lihat playAt).
                playerBar.visibility = View.GONE
                playerBarRef = playerBar
                column.addView(playerBar)
                updatePlayer()
                // Progres halus mengikuti posisi audio di dalam ayat
                lifecycleScope.launch {
                    while (isAdded) {
                        val p = player
                        if (p != null && playingIndex in ayat.indices) {
                            runCatching {
                                val dur = p.duration
                                if (dur > 0) {
                                    val frac = (playingIndex +
                                        p.currentPosition.toFloat() / dur) / ayat.size
                                    setProgress(frac, animate = false)
                                }
                            }
                        }
                        delay(250)
                    }
                }

                // Render bertahap: 12 ayat pertama langsung, sisanya
                // per frame — buka Al-Baqarah (286 ayat) tidak nge-lag.
                val bookmarkSet = withContext(Dispatchers.IO) {
                    Repository(ctx).bookmarkKeys().toHashSet()
                }
                val arabSize = ReadingSettings.arabSize(ctx)
                val latinSize = ReadingSettings.latinSize(ctx)
                val artiSize = ReadingSettings.artiSize(ctx)
                val showLatin = ReadingSettings.showLatin(ctx)
                val showArti = ReadingSettings.showArti(ctx)
                val tajwid = ReadingSettings.tajwid(ctx)
                for ((index, a) in ayat.withIndex()) {
                    if (!isAdded) break
                    if (index > 0 && index % 8 == 0) delay(16)
                    val card = ctx.card()
                    cards[index] = card
                    card.addView(LinearLayout(ctx).apply {
                        orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                        // Badge ayat: rosette ornamen islami + nomor
                        addView(FrameLayout(ctx).apply {
                            layoutParams = LinearLayout.LayoutParams(
                                ctx.dp(52), ctx.dp(52))
                            addView(RosetteView(ctx), FrameLayout.LayoutParams(-1, -1))
                            addView(TextView(ctx).apply {
                                text = "${a.nomor}"; textSize = 14f
                                gravity = Gravity.CENTER
                                fontFeatureSettings = "tnum"
                                typeface = Typeface.create(
                                    "sans-serif-medium", Typeface.NORMAL)
                                setTextColor(ctx.color(R.color.accent))
                                layoutParams = FrameLayout.LayoutParams(
                                    -1, -1, Gravity.CENTER)
                            })
                        })
                        addView(TextView(ctx).apply {
                            text = "۞ ${surah.latin} : ${a.nomor} ۞"
                            textSize = 12f; letterSpacing = 0.08f
                            typeface = Typeface.create(
                                "sans-serif-medium", Typeface.NORMAL)
                            setTextColor(ctx.color(R.color.accent))
                            setBackgroundResource(R.drawable.bg_chip_pill)
                            setPadding(ctx.dp(12), ctx.dp(5), ctx.dp(12), ctx.dp(5))
                            layoutParams = LinearLayout.LayoutParams(-2, -2)
                                .apply { leftMargin = ctx.dp(8) }
                        })
                        addView(View(ctx).apply { layoutParams = LinearLayout.LayoutParams(0, 1, 1f) })
                        // Putar dari ayat ini
                        addView(FrameLayout(ctx).apply {
                            setBackgroundResource(R.drawable.bg_circle)
                            isClickable = true; pressScale()
                            contentDescription = "Putar murottal ayat ${a.nomor}"
                            layoutParams = LinearLayout.LayoutParams(ctx.dp(40), ctx.dp(40)).apply {
                                rightMargin = ctx.dp(8)
                            }
                            addView(ImageView(ctx).apply {
                                setImageResource(R.drawable.ic_lucide_play)
                                setColorFilter(ctx.color(R.color.accent))
                                layoutParams = FrameLayout.LayoutParams(ctx.dp(18), ctx.dp(18), Gravity.CENTER)
                            })
                            setOnClickListener { playAt(index) }
                        })
                        val repo = Repository(ctx)
                        val key = "${surah.nomor}:${a.nomor}:${surah.latin}"
                        val saved = bookmarkSet.contains(key)
                        addView(FrameLayout(ctx).apply {
                            setBackgroundResource(R.drawable.bg_circle)
                            isClickable = true; pressScale()
                            layoutParams = LinearLayout.LayoutParams(ctx.dp(40), ctx.dp(40))
                            val icon = ImageView(ctx).apply {
                                setImageResource(R.drawable.ic_lucide_bookmark)
                                setColorFilter(ctx.color(if (saved) R.color.accent else R.color.muted))
                                layoutParams = FrameLayout.LayoutParams(ctx.dp(19), ctx.dp(19), Gravity.CENTER)
                            }
                            addView(icon)
                            setOnClickListener {
                                if (repo.addBookmark(key)) {
                                    icon.setColorFilter(ctx.color(R.color.accent))
                                    snack("Bookmark tersimpan")
                                } else snack("Sudah ada di bookmark")
                            }
                        })
                    })
                    card.addView(ctx.arabText(a.arab, 29f))
                    card.addView(ctx.ornament())
                    if (showLatin) card.addView(TextView(ctx).apply {
                        text = a.latin; textSize = latinSize
                        setLineSpacing(0f, ReadingSettings.lineHeight(ctx))
                        typeface = Typeface.create("sans-serif", Typeface.ITALIC)
                        setTextColor(ctx.color(R.color.accent))
                    })
                    if (showArti) card.addView(TextView(ctx).apply {
                        text = a.arti; textSize = artiSize
                        setLineSpacing(0f, ReadingSettings.lineHeight(ctx))
                        setTextColor(ctx.color(R.color.muted))
                        layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = ctx.dp(6) }
                    })
                    // Tafsir: halaman baru shared element, bukan inline
                    card.addView(TextView(ctx).apply {
                        text = "Tafsir ayat ini"; textSize = 13.5f; gravity = Gravity.CENTER_VERTICAL
                        setCompoundDrawablesWithIntrinsicBounds(0, 0, R.drawable.ic_lucide_chevron_right, 0)
                        compoundDrawablePadding = ctx.dp(4)
                        compoundDrawableTintList = android.content.res.ColorStateList.valueOf(ctx.color(R.color.accent))
                        typeface = Typeface.create(
                            "sans-serif-medium", Typeface.NORMAL)
                        setTextColor(ctx.color(R.color.accent))
                        setPadding(0, ctx.dp(14), 0, ctx.dp(4))
                        isClickable = true; pressScale()
                        setOnClickListener {
                            act.pushShared(
                                TafsirFragment.newInstance(
                                    surah.nomor, a.nomor, surah.ayat,
                                    surah.latin, a.arab, a.latin, a.arti),
                                card, "tafsir_ayat")
                        }
                    })
                    ayatBox.addView(card)
                }
                // Dibuka dari kartu/sitasi ayat: langsung sorot ayat tujuan
                if (startAyat > 1 && cards.isNotEmpty()) {
                    status.text = "Ayat $startAyat disorot untukmu"
                    highlight(0, true)
                    cards[0]?.let { c ->
                        c.scaleX = 0.985f; c.scaleY = 0.985f
                        c.animate().scaleX(1f).scaleY(1f).setDuration(450)
                            .setInterpolator(
                                android.view.animation.OvershootInterpolator(1.6f))
                            .start()
                    }
                }
            } catch (e: Exception) {
                headBox.clear()
                val err = ctx.card()
                err.addView(ctx.title("Gagal memuat surah", 20f))
                err.addView(ctx.sub(e.message ?: "Periksa koneksi lalu coba lagi."))
                err.addView(ctx.primaryButton("Coba lagi") { act.push(newInstance(nomor, startAyat)) })
                headBox.addView(err)
            } finally { act.loading(false) }
        }
        return view
    }
}

// ── Halaman Tafsir per ayat: shared element dari kartu ayat ──────────────
// Spacing lega: hero ayat, lalu paragraf tafsir berjarak, bukan mepet.
class TafsirFragment : Fragment() {
    companion object {
        fun newInstance(surah: Int, ayat: Int, total: Int, latin: String,
                        arab: String, latinTeks: String, arti: String) =
            TafsirFragment().apply {
                arguments = Bundle().apply {
                    putInt("surah", surah); putInt("ayat", ayat)
                    putInt("total", total); putString("latin", latin)
                    putString("arab", arab); putString("latinTeks", latinTeks)
                    putString("arti", arti)
                }
            }
    }

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        val view = inflater.inflate(R.layout.fragment_quran, container, false)
        val root = view.findViewById<LinearLayout>(R.id.root)
        val ctx = requireContext()
        val act = requireActivity() as MainActivity
        val surah = arguments?.getInt("surah") ?: 1
        val ayat = arguments?.getInt("ayat") ?: 1
        val total = arguments?.getInt("total") ?: ayat
        val latin = arguments?.getString("latin") ?: ""
        val arab = arguments?.getString("arab") ?: ""
        val latinTeks = arguments?.getString("latinTeks") ?: ""
        val arti = arguments?.getString("arti") ?: ""

        root.addView(ctx.backBar("KEMBALI",
            { parentFragmentManager.popBackStack() }) {
            ReadingSettings.showSheet(ctx, "tafsir", arab, latinTeks, arti) {
                (activity as? MainActivity)?.refreshFragment(
                    this@TafsirFragment, newInstance(
                        surah, ayat, total, latin, arab, latinTeks, arti))
            }
        })
        val hero = ctx.heroCard()
        hero.transitionName = "tafsir_ayat"
        hero.addView(ctx.eyebrow("Tafsir Kemenag • $latin $surah:$ayat"))
        hero.addView(ctx.arabText(arab, 29f).apply {
            layoutParams = LinearLayout.LayoutParams(-1, -2)
                .apply { topMargin = ctx.dp(14) }
        })
        if (latinTeks.isNotBlank() && ReadingSettings.showLatin(ctx))
            hero.addView(TextView(ctx).apply {
            text = latinTeks; textSize = ReadingSettings.latinSize(ctx)
            setLineSpacing(0f, ReadingSettings.lineHeight(ctx))
            typeface = Typeface.create("sans-serif", Typeface.ITALIC)
            setTextColor(ctx.color(R.color.accent))
            layoutParams = LinearLayout.LayoutParams(-1, -2)
                .apply { topMargin = ctx.dp(16) }
        })
        if (arti.isNotBlank() && ReadingSettings.showArti(ctx))
            hero.addView(TextView(ctx).apply {
            text = arti; textSize = ReadingSettings.scaledArti(ctx, 15.5f)
            setLineSpacing(0f, ReadingSettings.lineHeight(ctx))
            setTextColor(ctx.color(R.color.text))
            layoutParams = LinearLayout.LayoutParams(-1, -2)
                .apply { topMargin = ctx.dp(10) }
        })
        root.addView(hero)

        val card = ctx.card()
        card.inner.setPadding(ctx.dp(22), ctx.dp(22), ctx.dp(22), ctx.dp(22))
        val isiBox = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
        }
        isiBox.addView(ctx.sub("Memuat tafsir…"))
        card.addView(isiBox)
        root.addView(card)

        lifecycleScope.launch {
            val teks = withContext(Dispatchers.IO) {
                runCatching { Repository(ctx).tafsirAyat(surah, ayat) }
                    .getOrDefault("")
            }
            isiBox.clear()
            if (teks.isBlank()) {
                isiBox.addView(ctx.sub(
                    "Tafsir belum bisa dimuat. Periksa koneksi, " +
                        "kembali lalu ketuk lagi."))
            } else {
                // Paragraf utuh (bukan per kalimat), line height enak
                // dibaca, rata kiri-kanan, glyph kotak dibersihkan.
                cleanGlyphs(teks).split(Regex("\\n{2,}"))
                    .map { it.trim() }.filter { it.isNotBlank() }
                    .forEachIndexed { pi, p ->
                        isiBox.addView(TextView(ctx).apply {
                            text = p
                            textSize = ReadingSettings.scaledArti(ctx, 16.5f)
                            setLineSpacing(0f, ReadingSettings.lineHeight(ctx))
                            if (android.os.Build.VERSION.SDK_INT >= 29)
                                justificationMode = android.graphics.text
                                    .LineBreaker.JUSTIFICATION_MODE_INTER_WORD
                            setTextColor(ctx.color(R.color.text))
                            layoutParams = LinearLayout.LayoutParams(-1, -2)
                                .apply {
                                    if (pi > 0) topMargin = ctx.dp(18)
                                }
                            alpha = 0f
                            translationY = ctx.dp(14).toFloat()
                            animate().alpha(1f).translationY(0f)
                                .setStartDelay(60L + pi * 60L)
                                .setDuration(360)
                                .setInterpolator(
                                    android.view.animation
                                        .DecelerateInterpolator())
                                .start()
                        })
                    }
            }
        }

        val nav = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(-1, -2)
                .apply { topMargin = ctx.dp(6) }
        }
        fun navBtn(label: String, target: Int, enabled: Boolean, icon: Int, atEnd: Boolean) =
            NoorButton(ctx, label, NoorButtonStyle.TONAL) {
                // Ayat tetangga: ambil teksnya dari data offline/online
                lifecycleScope.launch {
                    val a = withContext(Dispatchers.IO) {
                        runCatching {
                            Repository(ctx).ayatList(surah).second
                                .firstOrNull { it.nomor == target }
                        }.getOrNull()
                    }
                    if (a != null) {
                        act.push(newInstance(
                            surah, target, total, latin,
                            a.arab, a.latin, a.arti))
                    }
                }
            }.apply {
                isEnabled = enabled
                setIcon(icon, atEnd)
                alpha = if (enabled) 1f else 0.35f
                layoutParams = LinearLayout.LayoutParams(0, ctx.dp(54), 1f)
            }
        nav.addView(navBtn("Ayat Sebelumnya", ayat - 1, ayat > 1, R.drawable.ic_lucide_chevron_left, false).apply {
            (layoutParams as LinearLayout.LayoutParams).rightMargin = ctx.dp(5)
        })
        nav.addView(navBtn("Ayat Berikutnya", ayat + 1, ayat < total, R.drawable.ic_lucide_chevron_right, true).apply {
            (layoutParams as LinearLayout.LayoutParams).leftMargin = ctx.dp(5)
        })
        root.addView(nav)
        return view
    }
}


/** Tentang Surah: metadata diteruskan langsung, render instan tanpa
 * parse ayat/JSON di main thread; shared-element ringan. */
class TentangSurahFragment : Fragment() {
    companion object {
        fun newInstance(surah: my.id.nurqalam.app.domain.Surah) =
            TentangSurahFragment().apply {
                arguments = Bundle().apply {
                    putInt("nomor", surah.nomor); putString("nama", surah.nama)
                    putString("latin", surah.latin); putString("arti", surah.arti)
                    putInt("ayat", surah.ayat); putString("turun", surah.turun)
                    putString("deskripsi", surah.deskripsi)
                }
            }
    }

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View {
        val view = inflater.inflate(R.layout.fragment_surah, container, false)
        val root = view.findViewById<LinearLayout>(R.id.root)
        val ctx = requireContext()
        val nomor = arguments?.getInt("nomor") ?: 1
        val nama = arguments?.getString("nama") ?: ""
        val latin = arguments?.getString("latin") ?: ""
        val arti = arguments?.getString("arti") ?: ""
        val ayat = arguments?.getInt("ayat") ?: 0
        val turun = arguments?.getString("turun") ?: ""
        val deskripsi = arguments?.getString("deskripsi") ?: ""
        root.addView(ctx.sceneHeader(
            R.drawable.scene_mosque, "Tentang Surah", "Surah $latin", null,
            heightDp = 248,
            topBar = ctx.backBar("TENTANG SURAH",
                { parentFragmentManager.popBackStack() }) {
                ReadingSettings.showSheet(ctx, "Tentang Surah") {}
            }
        ))
        val hero = ctx.card().ornamentEdges(0.55f)
            .apply { transitionName = "tentang_surah" }
        hero.orientation = LinearLayout.HORIZONTAL
        hero.gravity = Gravity.CENTER_VERTICAL
        // Panel kiri lengkung mihrab: nama Arab emas + latin + rehal
        hero.addView(LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL
            background = android.graphics.drawable.GradientDrawable(
                android.graphics.drawable.GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(NoorTheme.withAlpha(NoorTheme.current.surface2, 0xE6), NoorTheme.withAlpha(NoorTheme.current.surface, 0xCC))
            ).apply {
                cornerRadii = floatArrayOf(
                    ctx.dp(60).toFloat(), ctx.dp(60).toFloat(),
                    ctx.dp(60).toFloat(), ctx.dp(60).toFloat(),
                    ctx.dp(18).toFloat(), ctx.dp(18).toFloat(),
                    ctx.dp(18).toFloat(), ctx.dp(18).toFloat())
                setStroke(maxOf(1, ctx.dp(1)), NoorTheme.withAlpha(NoorTheme.current.accent, 0xB3))
            }
            elevation = ctx.dp(5).toFloat()
            setPadding(ctx.dp(14), ctx.dp(18), ctx.dp(14), ctx.dp(14))
            layoutParams = LinearLayout.LayoutParams(ctx.dp(128), -2)
                .apply { rightMargin = ctx.dp(16) }
            addView(TextView(ctx).apply {
                text = nama; textSize = ReadingSettings.scaledArab(ctx, 34f)
                gravity = Gravity.CENTER; typeface = ReadingSettings.typeface(ctx)
                setLineSpacing(0f, ReadingSettings.lineHeight(ctx))
                setTextColor(ctx.color(R.color.accent))
            })
            addView(TextView(ctx).apply {
                text = latin; textSize = 16f; gravity = Gravity.CENTER
                typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
                setTextColor(ctx.color(R.color.text))
                layoutParams = LinearLayout.LayoutParams(-1, -2)
                    .apply { topMargin = ctx.dp(4) }
            })
            addView(ImageView(ctx).apply {
                setImageResource(R.drawable.ic_ref_tilawah)
                scaleType = ImageView.ScaleType.FIT_CENTER
                layoutParams = LinearLayout.LayoutParams(ctx.dp(58), ctx.dp(58))
                    .apply { gravity = Gravity.CENTER_HORIZONTAL; topMargin = ctx.dp(8) }
            })
        })
        hero.addView(LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
            addView(TextView(ctx).apply {
                text = "Surah $latin"; textSize = 27f
                typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
                setTextColor(ctx.color(R.color.text))
            })
            addView(TextView(ctx).apply {
                text = "$arti • $ayat ayat • $turun"; textSize = 14f
                setTextColor(ctx.color(R.color.accent))
                layoutParams = LinearLayout.LayoutParams(-1, -2)
                    .apply { topMargin = ctx.dp(6) }
            })
            addView(ctx.goldDivider())
            addView(TextView(ctx).apply {
                text = "Surah ke-$nomor"; textSize = 13f
                setTextColor(ctx.color(R.color.muted))
            })
        })
        root.addView(hero)
        // Isi panjang dibangun frame berikutnya agar transisi mulai dulu.
        val box = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
        root.addView(box)
        box.post {
            if (!isAdded) return@post
            val card = ctx.card().ornamentEdges(0.5f)
                .silhouetteFoot(64, 0.5f, endOnly = true)
            card.addView(LinearLayout(ctx).apply {
                orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                addView(ImageView(ctx).apply {
                    setImageResource(R.drawable.ic_lucide_book_open)
                    setColorFilter(ctx.color(R.color.accent))
                    layoutParams = LinearLayout.LayoutParams(ctx.dp(21), ctx.dp(21))
                        .apply { rightMargin = ctx.dp(9) }
                })
                addView(TextView(ctx).apply {
                    text = "TENTANG SURAH ${latin.uppercase()}"; textSize = 12.5f
                    letterSpacing = 0.12f
                    typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                    setTextColor(ctx.color(R.color.accent))
                })
                addView(View(ctx).apply {
                    background = android.graphics.drawable.GradientDrawable(
                        android.graphics.drawable.GradientDrawable.Orientation.LEFT_RIGHT,
                        intArrayOf(NoorTheme.withAlpha(NoorTheme.current.accent, 0x99), 0x00000000))
                    layoutParams = LinearLayout.LayoutParams(0, maxOf(1, ctx.dp(1)), 1f)
                        .apply { leftMargin = ctx.dp(12) }
                })
            })
            card.addView(TextView(ctx).apply {
                val isi = deskripsi.ifBlank {
                    "Surah ke-$nomor dalam Al-Qur'an, terdiri dari $ayat ayat " +
                        "dan termasuk golongan $turun."
                }
                val styled = android.text.SpannableString(isi)
                listOf(latin, "$ayat ayat", turun, "Makkiyyah", "Madaniyyah",
                    "Mekah", "Madinah").distinct().forEach { kata ->
                    var idx = isi.indexOf(kata, ignoreCase = true)
                    while (idx >= 0) {
                        styled.setSpan(android.text.style.ForegroundColorSpan(
                            ctx.color(R.color.accent)), idx, idx + kata.length,
                            android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                        styled.setSpan(android.text.style.StyleSpan(
                            android.graphics.Typeface.BOLD), idx, idx + kata.length,
                            android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                        idx = isi.indexOf(kata, idx + kata.length, ignoreCase = true)
                    }
                }
                text = styled
                textSize = 15f; setLineSpacing(0f, 1.45f)
                setTextColor(ctx.color(R.color.text))
                layoutParams = LinearLayout.LayoutParams(-1, -2)
                    .apply { topMargin = ctx.dp(8) }
            })
            card.addView(ctx.goldDivider())
            box.addView(card)
            val meta = ctx.card().ornamentEdges(0.35f)
            meta.addView(ctx.row("Nomor surah", "$nomor")); meta.addView(ctx.hairline())
            meta.addView(ctx.row("Nama latin", latin)); meta.addView(ctx.hairline())
            meta.addView(ctx.row("Arti", arti)); meta.addView(ctx.hairline())
            meta.addView(ctx.row("Jumlah ayat", "$ayat ayat")); meta.addView(ctx.hairline())
            meta.addView(ctx.row("Turun di", turun))
            box.addView(meta)
            box.addView(View(ctx).apply {
                layoutParams = LinearLayout.LayoutParams(-1, ctx.dp(110))
            })
            box.alpha = 0f; box.translationY = ctx.dp(14).toFloat()
            box.animate().alpha(1f).translationY(0f).setDuration(320).start()
        }
        return view
    }
}

/** Ring progress unduhan mengelilingi ikon unduh di header surah. */
private class DownloadRingView(context: android.content.Context) : View(context) {
    var progress: Float = 0f
        set(v) { field = v.coerceIn(0f, 1f); invalidate() }

    private val track = android.graphics.Paint(
        android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
        style = android.graphics.Paint.Style.STROKE
        strokeCap = android.graphics.Paint.Cap.ROUND
    }
    private val arc = android.graphics.Paint(
        android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
        style = android.graphics.Paint.Style.STROKE
        strokeCap = android.graphics.Paint.Cap.ROUND
    }

    override fun onDraw(canvas: android.graphics.Canvas) {
        super.onDraw(canvas)
        val density = resources.displayMetrics.density
        val inset = 2.2f * density
        val rect = android.graphics.RectF(inset, inset, width - inset, height - inset)
        track.strokeWidth = 2.4f * density
        track.color = NoorTheme.withAlpha(NoorTheme.current.accent, 70)
        canvas.drawArc(rect, 0f, 360f, false, track)
        if (progress > 0f) {
            arc.strokeWidth = 2.8f * density
            arc.color = if (progress >= 1f)
                NoorTheme.current.accent
            else NoorTheme.current.accentDark
            canvas.drawArc(rect, -90f, 360f * progress, false, arc)
        }
    }
}
