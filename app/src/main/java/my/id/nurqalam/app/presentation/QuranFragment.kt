package my.id.nurqalam.app.presentation

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.util.AttributeSet
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.animation.DecelerateInterpolator
import android.view.animation.OvershootInterpolator
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.google.android.material.bottomsheet.BottomSheetBehavior
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.card.MaterialCardView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import my.id.nurqalam.app.R
import my.id.nurqalam.app.data.Repository
import my.id.nurqalam.app.domain.JUZ_START
import my.id.nurqalam.app.domain.Surah
import my.id.nurqalam.app.presentation.components.animateLayoutSwap
import my.id.nurqalam.app.presentation.components.viewModeGrid

/**
 * Al-Qur'an, Surah, Tafsir, Tentang Surah. Seluruh UI dideklarasikan di
 * res/layout/quran_*.xml; file ini hanya inflate, binding, state, animasi.
 * Fragment ditahan (hide/add) oleh MainActivity, jadi view/state tetap
 * utuh saat kembali (back retain).
 */
class QuranFragment : Fragment() {
    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        val view = inflater.inflate(R.layout.quran_fragment, container, false)
        val ctx = requireContext()
        val act = requireActivity() as MainActivity

        view.findViewById<View>(R.id.quran_aa_button).bindQuranClick {
            ReadingSettings.showSheet(ctx, "Al-Qur'an") {
                parentFragmentManager.beginTransaction()
                    .replace(R.id.container, QuranFragment()).commit()
            }
        }
        view.findViewById<View>(R.id.quran_page_header).riseIn()
        view.findViewById<View>(R.id.quran_basmalah_card).riseIn()
        view.findViewById<TextView>(R.id.quran_basmalah_arab).apply {
            textSize = ReadingSettings.scaledArab(ctx, 30f)
            typeface = ReadingSettings.typeface(ctx)
            setLineSpacing(0f, ReadingSettings.lineHeight(ctx))
        }

        Repository(ctx).strGet("last_read")?.split(":")?.let { parts ->
            val sn = parts.getOrNull(0)?.toIntOrNull()
            val sa = parts.getOrNull(1)?.toIntOrNull()
            if (sn != null && sa != null) {
                val lanjut = view.findViewById<View>(R.id.quran_lanjut_card)
                lanjut.visibility = View.VISIBLE
                lanjut.contentDescription = "Lanjut baca ayat $sa"
                view.findViewById<TextView>(R.id.quran_lanjut_title).text =
                    parts.getOrNull(2) ?: "Surah $sn"
                view.findViewById<TextView>(R.id.quran_lanjut_sub).text =
                    "Terakhir dibaca ayat $sa"
                view.findViewById<TextView>(R.id.quran_lanjut_ayat).text =
                    "Ayat $sa"
                lanjut.bindQuranClick {
                    act.push(SurahFragment.newInstance(sn, sa))
                }
                lanjut.riseIn()
            }
        }

        val searchRow = view.findViewById<QuranSearchFieldLayout>(
            R.id.quran_search_row)
        val search = view.findViewById<EditText>(R.id.quran_search_input)
        val searchClear = view.findViewById<View>(R.id.quran_search_clear)
        search.setOnFocusChangeListener { _, has ->
            searchRow.focused = has
        }
        search.addTextChangedListener(object : TextWatcher {
            override fun afterTextChanged(e: Editable?) {
                searchClear.visibility =
                    if (e.isNullOrEmpty()) View.GONE else View.VISIBLE
            }
            override fun beforeTextChanged(
                s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun onTextChanged(
                s: CharSequence?, a: Int, b: Int, c: Int) {}
        })
        searchClear.bindQuranClick {
            search.setText("")
            search.requestFocus()
        }
        view.findViewById<View>(R.id.quran_cari_ayat_button).bindQuranClick {
            act.push(CariAyatFragment())
        }

        bindQuranSectionHeader(
            view.findViewById(R.id.quran_juz_header),
            "Per Juz", "Ketuk untuk lompat ke awal juz")
        val juzRow = view.findViewById<LinearLayout>(R.id.quran_juz_row)
        JUZ_START.forEachIndexed { i, (surah, ayat) ->
            val chip = inflater.inflate(
                R.layout.quran_juz_chip, juzRow, false) as TextView
            chip.text = "Juz ${i + 1}"
            chip.bindQuranClick {
                act.push(SurahFragment.newInstance(surah, ayat))
            }
            juzRow.addView(chip)
        }

        view.findViewById<TextView>(R.id.quran_offline_sub).text =
            if (!Repository(ctx).hasOfflineQuran())
                "114 surah • ±3,8 MB • belum terunduh"
            else "114 surah • 6.236 ayat • offline"
        bindQuranSectionHeader(
            view.findViewById(R.id.quran_daftar_header), "Daftar Surah")

        val listBox = view.findViewById<LinearLayout>(R.id.quran_list_box)
        listOf(
            R.id.quran_skeleton_0, R.id.quran_skeleton_1,
            R.id.quran_skeleton_2, R.id.quran_skeleton_3,
            R.id.quran_skeleton_4
        ).forEach { view.findViewById<View>(it).pulseQuranSkeleton() }
        var gridMode = ctx.viewModeGrid("surah")
        var currentFilter = ""
        lateinit var renderRef: (String) -> Unit
        bindViewModeToggle(view, gridMode) { g ->
            gridMode = g
            renderRef(currentFilter)
            listBox.animateLayoutSwap()
        }

        act.loading(true)
        lifecycleScope.launch {
            try {
                val surahs = withContext(Dispatchers.IO) {
                    Repository(ctx).surahList()
                }
                val indeks = withContext(Dispatchers.Default) {
                    surahs.map {
                        "${it.latin} ${it.arti} ${it.nama}".lowercase()
                    }
                }
                var generasi = 0
                fun render(filter: String) {
                    currentFilter = filter
                    val gen = ++generasi
                    lifecycleScope.launch {
                        val shown = withContext(Dispatchers.Default) {
                            val q = filter.trim().lowercase()
                            if (q.isBlank()) surahs
                            else surahs.indices
                                .filter { indeks[it].contains(q) }
                                .map { surahs[it] }
                        }
                        if (gen != generasi || !isAdded) return@launch
                        listBox.clear()
                        if (gridMode) {
                            val cards = shown.map { s ->
                                surahGridCard(inflater, listBox, s) {
                                    act.push(
                                        SurahFragment.newInstance(s.nomor, 1))
                                }
                            }
                            cards.chunked(16).forEach { chunk ->
                                if (gen != generasi || !isAdded)
                                    return@launch
                                addGridChunk(inflater, listBox, chunk)
                                delay(16)
                            }
                        } else shown.forEachIndexed { i, s ->
                            if (gen != generasi || !isAdded) return@launch
                            listBox.addView(
                                surahRow(inflater, listBox, s, i > 0) {
                                    act.push(
                                        SurahFragment.newInstance(s.nomor, 1))
                                })
                            if (i % 16 == 15) delay(16)
                        }
                        if (shown.isEmpty()) {
                            val msg = inflater.inflate(
                                R.layout.quran_list_message, listBox, false)
                            msg.findViewById<TextView>(
                                R.id.quran_list_message).text =
                                "Tidak ada surah cocok."
                            listBox.addView(msg)
                        }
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
                    override fun beforeTextChanged(
                        s: CharSequence?, a: Int, b: Int, c: Int) {}
                    override fun onTextChanged(
                        s: CharSequence?, a: Int, b: Int, c: Int) {}
                })
            } catch (e: Exception) {
                listBox.clear()
                val err = inflater.inflate(
                    R.layout.quran_list_error, listBox, false)
                err.findViewById<TextView>(R.id.quran_list_error_text).text =
                    "Gagal memuat: ${e.message}"
                err.findViewById<View>(R.id.quran_list_error_button)
                    .bindQuranClick { act.show(QuranFragment()) }
                listBox.addView(err)
            } finally { act.loading(false) }
        }
        return view
    }

    private fun bindViewModeToggle(
        view: View, initialGrid: Boolean, onChange: (Boolean) -> Unit
    ) {
        val ctx = requireContext()
        var grid = initialGrid
        val toggle = view.findViewById<View>(R.id.quran_view_mode_toggle)
        val indicator = view.findViewById<View>(R.id.quran_toggle_indicator)
        val listSeg = view.findViewById<View>(R.id.quran_toggle_list)
        val gridSeg = view.findViewById<View>(R.id.quran_toggle_grid)
        val icons = listOf(
            view.findViewById<ImageView>(R.id.quran_toggle_list_icon),
            view.findViewById<ImageView>(R.id.quran_toggle_grid_icon)
        )
        val texts = listOf(
            view.findViewById<TextView>(R.id.quran_toggle_list_text),
            view.findViewById<TextView>(R.id.quran_toggle_grid_text)
        )
        fun paint(animate: Boolean) {
            icons.forEachIndexed { i, icon ->
                val active = (i == 1) == grid
                val color = ctx.color(
                    if (active) R.color.on_pill else R.color.muted)
                icon.setColorFilter(color)
                texts[i].setTextColor(color)
            }
            if (toggle.width == 0) return
            val segW = (toggle.width - ctx.dp(8)) / 2
            indicator.layoutParams = indicator.layoutParams.apply {
                width = segW
            }
            val targetX = if (grid) segW.toFloat() else 0f
            if (animate) {
                indicator.animate().translationX(targetX).setDuration(340)
                    .setInterpolator(OvershootInterpolator(0.9f)).start()
            } else indicator.translationX = targetX
        }
        fun pick(wantGrid: Boolean) {
            if (grid != wantGrid) {
                grid = wantGrid
                ctx.getSharedPreferences("nurqalam", Context.MODE_PRIVATE)
                    .edit().putBoolean("viewmode_surah", grid).apply()
                paint(animate = true)
                onChange(grid)
            }
        }
        listSeg.bindQuranClick { pick(false) }
        gridSeg.bindQuranClick { pick(true) }
        toggle.post { paint(animate = false) }
        toggle.addOnLayoutChangeListener { _, l, _, r, _, ol, _, orr, _ ->
            if (r - l != orr - ol) toggle.post { paint(animate = false) }
        }
    }

    private fun addGridChunk(
        inflater: LayoutInflater, listBox: LinearLayout, chunk: List<View>
    ) {
        val ctx = requireContext()
        val row = inflater.inflate(R.layout.quran_grid_row, listBox, false)
        val cols = listOf(
            row.findViewById<LinearLayout>(R.id.quran_grid_col_left),
            row.findViewById<LinearLayout>(R.id.quran_grid_col_right)
        )
        val heights = IntArray(2)
        val screenW = ctx.resources.displayMetrics.widthPixels
        val colW = (screenW - ctx.dp(32 + 10)) / 2
        chunk.forEach { card ->
            card.measure(
                View.MeasureSpec.makeMeasureSpec(
                    colW, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(
                    0, View.MeasureSpec.UNSPECIFIED))
            val target = heights.indices.minByOrNull { heights[it] } ?: 0
            cols[target].addView(card)
            heights[target] += card.measuredHeight + ctx.dp(10)
        }
        listBox.addView(row)
    }

    private fun surahGridCard(
        inflater: LayoutInflater, parent: ViewGroup,
        s: Surah, onClick: () -> Unit
    ): View {
        val ctx = requireContext()
        val card = inflater.inflate(
            R.layout.quran_surah_grid_card, parent, false)
        card.contentDescription = "Buka surah ${s.latin}"
        card.findViewById<TextView>(R.id.quran_grid_nomor).text = "${s.nomor}"
        card.findViewById<TextView>(R.id.quran_grid_arab).apply {
            text = s.nama
            textSize = ReadingSettings.scaledArab(ctx, 25f)
            typeface = ReadingSettings.typeface(ctx)
            setLineSpacing(0f, ReadingSettings.lineHeight(ctx))
        }
        card.findViewById<TextView>(R.id.quran_grid_latin).text = s.latin
        card.findViewById<TextView>(R.id.quran_grid_meta).text =
            "${s.arti} • ${s.ayat} ayat"
        card.bindQuranClick(onClick)
        card.riseIn()
        return card
    }

    private fun surahRow(
        inflater: LayoutInflater, parent: ViewGroup,
        s: Surah, showHairline: Boolean, onClick: () -> Unit
    ): View {
        val ctx = requireContext()
        val row = inflater.inflate(R.layout.quran_surah_row, parent, false)
        row.findViewById<View>(R.id.quran_row_hairline).visibility =
            if (showHairline) View.VISIBLE else View.GONE
        row.findViewById<TextView>(R.id.quran_row_nomor).text = "${s.nomor}"
        row.findViewById<TextView>(R.id.quran_row_latin).text = s.latin
        row.findViewById<TextView>(R.id.quran_row_meta).text =
            "${s.arti} • ${s.ayat} ayat • ${s.turun}"
        row.findViewById<TextView>(R.id.quran_row_arab).apply {
            text = s.nama
            textSize = ReadingSettings.scaledArab(ctx, 24f)
            typeface = ReadingSettings.typeface(ctx)
            setLineSpacing(0f, ReadingSettings.lineHeight(ctx))
        }
        row.findViewById<View>(R.id.quran_row_content)
            .bindQuranClick(onClick)
        return row
    }
}

class SurahFragment : Fragment() {
    companion object {
        fun newInstance(nomor: Int, ayat: Int) = SurahFragment().apply {
            arguments = Bundle().apply {
                putInt("nomor", nomor); putInt("ayat", ayat)
            }
        }
    }

    private var player: android.media.MediaPlayer? = null
    private var playingIndex = -1
    private var paused = false
    private var playGen = 0

    override fun onDestroyView() {
        playGen++; player?.release(); player = null; playingIndex = -1
        super.onDestroyView()
    }

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        val view = inflater.inflate(
            R.layout.quran_surah_fragment, container, false)
        val scroll = view.findViewById<ScrollView>(R.id.quran_surah_scroll)
        val root = view.findViewById<LinearLayout>(R.id.quran_surah_root)
        val ctx = requireContext()
        val act = requireActivity() as MainActivity
        val nomor = arguments?.getInt("nomor") ?: 1
        val startAyat = arguments?.getInt("ayat") ?: 1

        var headerPlayAction: () -> Unit = {}
        var headerDownloadAction: () -> Unit = {}
        var headerInfoAction: (View) -> Unit = {}
        val headerPlay = view.findViewById<View>(R.id.quran_header_play)
        val headerDownload = view.findViewById<View>(
            R.id.quran_header_download)
        val downloadRing = view.findViewById<QuranDownloadRingView>(
            R.id.quran_download_ring)
        val headerDownloadIcon = view.findViewById<ImageView>(
            R.id.quran_header_download_icon)
        val headerInfo = view.findViewById<View>(R.id.quran_header_info)
        headerPlay.bindQuranClick { headerPlayAction() }
        headerDownload.bindQuranClick { headerDownloadAction() }
        headerInfo.bindQuranClick { headerInfoAction(headerInfo) }
        view.findViewById<View>(R.id.quran_surah_back_button)
            .bindQuranClick { parentFragmentManager.popBackStack() }
        view.findViewById<View>(R.id.quran_surah_aa).bindQuranClick {
            ReadingSettings.showSheet(ctx, "Al-Qur'an") {
                parentFragmentManager.beginTransaction()
                    .replace(R.id.container,
                        SurahFragment.newInstance(nomor, startAyat))
                    .commit()
            }
        }

        val headBox = view.findViewById<LinearLayout>(R.id.quran_head_box)
        val ayatBox = view.findViewById<LinearLayout>(R.id.quran_ayat_box)
        view.findViewById<View>(R.id.quran_skeleton_head)
            .pulseQuranSkeleton()
        val playerBar = view.findViewById<View>(R.id.quran_player_bar)
        act.loading(true)

        lifecycleScope.launch {
            try {
                val (surah, allAyat) = withContext(Dispatchers.IO) {
                    Repository(ctx).ayatList(nomor)
                }
                val ayat = allAyat.filter { it.nomor >= startAyat }
                val cards = MutableList<MaterialCardView?>(ayat.size) { null }
                lateinit var status: TextView
                val playerTitle = view.findViewById<TextView>(
                    R.id.quran_player_title)
                val playerSub = view.findViewById<TextView>(
                    R.id.quran_player_sub)
                val playIcon = view.findViewById<ImageView>(
                    R.id.quran_player_play_icon)
                val prevBtn = view.findViewById<View>(R.id.quran_player_prev)
                val nextBtn = view.findViewById<View>(R.id.quran_player_next)
                val progressFill = view.findViewById<View>(
                    R.id.quran_player_progress_fill)
                var progressAnimator: android.animation.ValueAnimator? = null

                fun setProgress(fraction: Float, animate: Boolean = true) {
                    val track = progressFill.parent as? View ?: return
                    val target =
                        (track.width * fraction.coerceIn(0f, 1f)).toInt()
                    progressAnimator?.cancel()
                    if (animate && track.width > 0) {
                        val start = progressFill.layoutParams.width
                            .coerceAtLeast(0)
                        progressAnimator = android.animation.ValueAnimator
                            .ofInt(start, target).apply {
                                duration = 350
                                interpolator = DecelerateInterpolator()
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
                    val playing = player?.isPlaying == true
                    val idx = playingIndex
                    playerTitle.text = if (idx in ayat.indices)
                        "${surah.latin} • Ayat ${ayat[idx].nomor} " +
                            "dari ${surah.ayat}"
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
                        playIcon.scaleX = 0.6f; playIcon.scaleY = 0.6f
                        playIcon.alpha = 0.4f
                        playIcon.animate().scaleX(1f).scaleY(1f).alpha(1f)
                            .setDuration(240)
                            .setInterpolator(OvershootInterpolator(2.2f))
                            .start()
                    }
                    prevBtn.alpha = if (idx > 0) 1f else 0.35f
                    nextBtn.alpha = if (idx < ayat.lastIndex) 1f else 0.35f
                    if (idx < 0) setProgress(0f)
                }

                var highlighted = -1
                fun paintCard(i: Int, active: Boolean) {
                    val card = cards.getOrNull(i) ?: return
                    card.strokeColor = ctx.color(
                        if (active) R.color.accent else R.color.hairline)
                    card.strokeWidth = ctx.dp(if (active) 2 else 1)
                    card.setCardBackgroundColor(ctx.color(
                        if (active) R.color.accent_soft else R.color.surface))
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
                            while (v != null && v != root) {
                                y += v.top; v = v.parent as? View
                            }
                            scroll.smoothScrollTo(
                                0, (y - ctx.dp(84)).coerceAtLeast(0))
                        }
                    }
                }

                fun playAt(index: Int, retry: Boolean = false) {
                    val gen = ++playGen
                    if (index !in ayat.indices) {
                        player?.release(); player = null
                        playingIndex = -1; paused = false
                        highlight(-1, false)
                        status.text = "Murottal selesai. Barakallahu fiik."
                        updatePlayer(); setProgress(1f)
                        playerBar.animate().alpha(0f)
                            .translationY(ctx.dp(90).toFloat())
                            .setDuration(320)
                            .withEndAction {
                                playerBar.visibility = View.GONE
                            }
                            .start()
                        return
                    }
                    val a = ayat[index]
                    if (a.audio.isBlank()) { playAt(index + 1); return }
                    if (playerBar.visibility != View.VISIBLE) {
                        playerBar.visibility = View.VISIBLE
                        playerBar.alpha = 0f
                        playerBar.translationY = ctx.dp(90).toFloat()
                        playerBar.animate().alpha(1f).translationY(0f)
                            .setDuration(360)
                            .setInterpolator(DecelerateInterpolator())
                            .start()
                    }
                    playingIndex = index; paused = false
                    highlight(index, true)
                    status.text =
                        "Memutar ayat ${a.nomor} dari ${surah.ayat} • Al-Afasi"
                    updatePlayer()
                    Repository(ctx).strSet(
                        "last_read", "${surah.nomor}:${a.nomor}:${surah.latin}")
                    val repoAudio = Repository(ctx)
                    val cached = repoAudio.cachedAyahAudio(surah.nomor, a.nomor)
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
                        if (!retry) playAt(index, retry = true)
                        else advanceOnce()
                        return
                    }
                    mp.setOnPreparedListener {
                        if (gen != playGen || player !== mp)
                            return@setOnPreparedListener
                        it.start(); updatePlayer()
                    }
                    mp.setOnCompletionListener {
                        if (player !== mp) return@setOnCompletionListener
                        advanceOnce()
                    }
                    mp.setOnErrorListener { _, _, _ ->
                        if (gen != playGen || player !== mp)
                            return@setOnErrorListener true
                        if (!retry) {
                            status.text =
                                "Audio ayat ${a.nomor} tersendat, " +
                                    "mencoba lagi…"
                            android.os.Handler(
                                android.os.Looper.getMainLooper()
                            ).postDelayed({
                                if (gen == playGen)
                                    playAt(index, retry = true)
                            }, 600)
                        } else {
                            status.text =
                                "Audio ayat ${a.nomor} gagal, " +
                                    "lanjut berikutnya…"
                            advanceOnce()
                        }
                        true
                    }
                    mp.prepareAsync()
                }

                headBox.clear()
                val hero = inflater.inflate(
                    R.layout.quran_surah_hero, headBox, false)
                hero.findViewById<TextView>(R.id.quran_surah_hero_arab)
                    .apply {
                        text = surah.nama
                        textSize = ReadingSettings.scaledArab(ctx, 32f)
                        typeface = ReadingSettings.typeface(ctx)
                        setLineSpacing(0f, ReadingSettings.lineHeight(ctx))
                    }
                hero.findViewById<TextView>(
                    R.id.quran_surah_hero_latin).text = surah.latin
                hero.findViewById<TextView>(
                    R.id.quran_surah_hero_meta).text =
                    "${surah.arti} • ${surah.ayat} ayat • ${surah.turun}" +
                        if (startAyat > 1) " • mulai ayat $startAyat" else ""
                status = hero.findViewById(R.id.quran_surah_status)
                hero.riseIn()
                headBox.addView(hero)
                headerPlayAction = { playAt(0) }
                headerInfoAction = { infoBtn ->
                    act.pushShared(
                        TentangSurahFragment.newInstance(surah),
                        infoBtn, "tentang_surah")
                }

                var dlStop = false
                var dlRunning = false
                fun dlCount(): Int {
                    val r = Repository(ctx)
                    return ayat.count {
                        r.cachedAyahAudio(surah.nomor, it.nomor) != null
                    }
                }
                var dlCached = -1
                fun refreshDl() {
                    if (dlCached < 0) {
                        lifecycleScope.launch {
                            dlCached = withContext(Dispatchers.IO) {
                                dlCount()
                            }
                            if (isAdded) refreshDl()
                        }
                        return
                    }
                    val n = dlCached
                    downloadRing.progress =
                        n.toFloat() / ayat.size.coerceAtLeast(1)
                    val complete = n >= ayat.size
                    headerDownloadIcon.setImageResource(
                        if (complete) R.drawable.ic_lucide_check
                        else R.drawable.ic_lucide_download)
                    headerDownloadIcon.setColorFilter(ctx.color(
                        if (complete) R.color.green else R.color.accent))
                    headerDownload.contentDescription = when {
                        dlRunning ->
                            "Mengunduh audio, $n dari ${ayat.size} ayat. " +
                                "Ketuk untuk stop"
                        complete -> "Audio lengkap offline"
                        n > 0 ->
                            "Lanjut unduh audio, $n dari ${ayat.size} ayat"
                        else -> "Unduh audio surah ini"
                    }
                }
                fun startDownload() {
                    if (dlRunning) return
                    if (dlCount() >= ayat.size) {
                        showQuranToast(
                            inflater, root,
                            "Audio ${surah.latin} lengkap, bisa offline")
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
                                if (r.cachedAyahAudio(
                                        surah.nomor, a.nomor) != null)
                                    continue
                                val ok = withContext(Dispatchers.IO) {
                                    runCatching {
                                        r.downloadAyahAudio(
                                            surah.nomor, a.nomor, a.audio)
                                    }.isSuccess
                                }
                                if (!ok) gagal++
                                refreshDl()
                            }
                            val n = dlCount()
                            showQuranToast(inflater, root, when {
                                dlStop ->
                                    "Unduhan dihentikan, $n dari " +
                                        "${ayat.size} ayat"
                                n >= ayat.size ->
                                    "Audio ${surah.latin} lengkap, " +
                                        "bisa offline"
                                else ->
                                    "$n dari ${ayat.size} ayat terunduh, " +
                                        "ketuk ikon untuk lanjut"
                            })
                        } finally {
                            dlRunning = false
                            refreshDl()
                        }
                    }
                }
                fun showDownloadSheet() {
                    val n = dlCount()
                    showQuranDownloadSheet(
                        inflater, ctx,
                        title = "Audio ${surah.latin}",
                        body = "$n dari ${ayat.size} ayat terunduh" +
                            if (dlRunning) " • sedang mengunduh" else "",
                        primaryLabel = when {
                            dlRunning -> "Stop Unduh"
                            n < ayat.size ->
                                if (n > 0) "Lanjut Unduh" else "Unduh Audio"
                            else -> null
                        },
                        onPrimary = {
                            if (dlRunning) {
                                dlStop = true
                                showQuranToast(
                                    inflater, root, "Menghentikan unduhan")
                            } else startDownload()
                        }
                    )
                }
                headerDownloadAction = {
                    if (dlRunning || dlCount() in 1 until ayat.size) {
                        showDownloadSheet()
                    } else startDownload()
                }
                refreshDl()

                prevBtn.bindQuranClick {
                    if (playingIndex > 0) playAt(playingIndex - 1)
                }
                view.findViewById<View>(R.id.quran_player_play)
                    .bindQuranClick {
                        when {
                            player?.isPlaying == true -> {
                                player?.pause(); paused = true
                                status.text = "Jeda di ayat " +
                                    "${ayat.getOrNull(playingIndex)?.nomor
                                        ?: "-"}"
                                updatePlayer()
                            }
                            paused && player != null -> {
                                player?.start(); paused = false
                                status.text = "Memutar ayat " +
                                    "${ayat.getOrNull(playingIndex)?.nomor
                                        ?: "-"} dari ${surah.ayat} • Al-Afasi"
                                updatePlayer()
                            }
                            else -> playAt(
                                if (playingIndex >= 0) playingIndex else 0)
                        }
                    }
                nextBtn.bindQuranClick {
                    playAt(if (playingIndex < 0) 0 else playingIndex + 1)
                }
                updatePlayer()
                lifecycleScope.launch {
                    while (isAdded) {
                        val p = player
                        if (p != null && playingIndex in ayat.indices) {
                            runCatching {
                                val dur = p.duration
                                if (dur > 0) {
                                    val frac = (playingIndex +
                                        p.currentPosition.toFloat() / dur) /
                                        ayat.size
                                    setProgress(frac, animate = false)
                                }
                            }
                        }
                        delay(250)
                    }
                }

                val bookmarkSet = withContext(Dispatchers.IO) {
                    Repository(ctx).bookmarkKeys().toHashSet()
                }
                val latinSize = ReadingSettings.latinSize(ctx)
                val artiSize = ReadingSettings.artiSize(ctx)
                val showLatin = ReadingSettings.showLatin(ctx)
                val showArti = ReadingSettings.showArti(ctx)
                for ((index, a) in ayat.withIndex()) {
                    if (!isAdded) break
                    if (index > 0 && index % 8 == 0) delay(16)
                    val card = inflater.inflate(
                        R.layout.quran_ayat_card, ayatBox, false)
                        as MaterialCardView
                    cards[index] = card
                    card.findViewById<TextView>(
                        R.id.quran_ayat_nomor).text = "${a.nomor}"
                    card.findViewById<TextView>(
                        R.id.quran_ayat_ref).text =
                        "۞ ${surah.latin} : ${a.nomor} ۞"
                    val playBtn = card.findViewById<View>(
                        R.id.quran_ayat_play)
                    playBtn.contentDescription =
                        "Putar murottal ayat ${a.nomor}"
                    playBtn.bindQuranClick { playAt(index) }
                    val repo = Repository(ctx)
                    val key = "${surah.nomor}:${a.nomor}:${surah.latin}"
                    val saved = bookmarkSet.contains(key)
                    val bookmarkIcon = card.findViewById<ImageView>(
                        R.id.quran_ayat_bookmark_icon)
                    bookmarkIcon.setColorFilter(ctx.color(
                        if (saved) R.color.accent else R.color.muted))
                    card.findViewById<View>(R.id.quran_ayat_bookmark)
                        .bindQuranClick {
                            if (repo.addBookmark(key)) {
                                bookmarkIcon.setColorFilter(
                                    ctx.color(R.color.accent))
                                showQuranToast(
                                    inflater, root, "Bookmark tersimpan")
                            } else showQuranToast(
                                inflater, root, "Sudah ada di bookmark")
                        }
                    card.findViewById<TextView>(R.id.quran_ayat_arab)
                        .bindQuranArab(ctx, a.arab, 29f)
                    card.findViewById<TextView>(R.id.quran_ayat_latin)
                        .apply {
                            text = a.latin
                            textSize = latinSize
                            setLineSpacing(
                                0f, ReadingSettings.lineHeight(ctx))
                            visibility =
                                if (showLatin) View.VISIBLE else View.GONE
                        }
                    card.findViewById<TextView>(R.id.quran_ayat_arti)
                        .apply {
                            text = a.arti
                            textSize = artiSize
                            setLineSpacing(
                                0f, ReadingSettings.lineHeight(ctx))
                            visibility =
                                if (showArti) View.VISIBLE else View.GONE
                        }
                    card.findViewById<View>(R.id.quran_ayat_tafsir)
                        .bindQuranClick {
                            act.pushShared(
                                TafsirFragment.newInstance(
                                    surah.nomor, a.nomor, surah.ayat,
                                    surah.latin, a.arab, a.latin, a.arti),
                                card, "tafsir_ayat")
                        }
                    card.riseIn()
                    ayatBox.addView(card)
                }
                if (startAyat > 1 && cards.isNotEmpty()) {
                    status.text = "Ayat $startAyat disorot untukmu"
                    highlight(0, true)
                    cards[0]?.let { c ->
                        c.scaleX = 0.985f; c.scaleY = 0.985f
                        c.animate().scaleX(1f).scaleY(1f).setDuration(450)
                            .setInterpolator(OvershootInterpolator(1.6f))
                            .start()
                    }
                }
            } catch (e: Exception) {
                headBox.clear()
                val err = inflater.inflate(
                    R.layout.quran_error_card, headBox, false)
                err.findViewById<TextView>(R.id.quran_error_title).text =
                    "Gagal memuat surah"
                err.findViewById<TextView>(R.id.quran_error_sub).text =
                    e.message ?: "Periksa koneksi lalu coba lagi."
                err.findViewById<View>(R.id.quran_error_button)
                    .bindQuranClick {
                        act.push(newInstance(nomor, startAyat))
                    }
                err.riseIn()
                headBox.addView(err)
            } finally { act.loading(false) }
        }
        return view
    }
}

class TafsirFragment : Fragment() {
    companion object {
        fun newInstance(
            surah: Int, ayat: Int, total: Int, latin: String,
            arab: String, latinTeks: String, arti: String
        ) = TafsirFragment().apply {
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
        val view = inflater.inflate(
            R.layout.quran_tafsir_fragment, container, false)
        val ctx = requireContext()
        val act = requireActivity() as MainActivity
        val surah = arguments?.getInt("surah") ?: 1
        val ayat = arguments?.getInt("ayat") ?: 1
        val total = arguments?.getInt("total") ?: ayat
        val latin = arguments?.getString("latin") ?: ""
        val arab = arguments?.getString("arab") ?: ""
        val latinTeks = arguments?.getString("latinTeks") ?: ""
        val arti = arguments?.getString("arti") ?: ""

        val backBar = view.findViewById<View>(R.id.quran_tafsir_back_bar)
        backBar.findViewById<TextView>(R.id.quran_back_label).text = "KEMBALI"
        backBar.findViewById<View>(R.id.quran_back_button)
            .bindQuranClick { parentFragmentManager.popBackStack() }
        backBar.findViewById<View>(R.id.quran_back_aa).bindQuranClick {
            ReadingSettings.showSheet(ctx, "tafsir", arab, latinTeks, arti) {
                parentFragmentManager.beginTransaction()
                    .replace(R.id.container, newInstance(
                        surah, ayat, total, latin, arab, latinTeks, arti))
                    .commit()
            }
        }

        view.findViewById<View>(R.id.quran_tafsir_hero).riseIn()
        view.findViewById<TextView>(R.id.quran_tafsir_eyebrow).text =
            "TAFSIR KEMENAG • ${latin.uppercase()} $surah:$ayat"
        view.findViewById<TextView>(R.id.quran_tafsir_arab)
            .bindQuranArab(ctx, arab, 29f)
        view.findViewById<TextView>(R.id.quran_tafsir_latin).apply {
            if (latinTeks.isNotBlank() && ReadingSettings.showLatin(ctx)) {
                visibility = View.VISIBLE
                text = latinTeks
                textSize = ReadingSettings.latinSize(ctx)
                setLineSpacing(0f, ReadingSettings.lineHeight(ctx))
            }
        }
        view.findViewById<TextView>(R.id.quran_tafsir_arti).apply {
            if (arti.isNotBlank() && ReadingSettings.showArti(ctx)) {
                visibility = View.VISIBLE
                text = arti
                textSize = ReadingSettings.scaledArti(ctx, 15.5f)
                setLineSpacing(0f, ReadingSettings.lineHeight(ctx))
            }
        }

        view.findViewById<View>(R.id.quran_tafsir_card).riseIn()
        val isiBox = view.findViewById<LinearLayout>(
            R.id.quran_tafsir_isi_box)
        lifecycleScope.launch {
            val teks = withContext(Dispatchers.IO) {
                runCatching { Repository(ctx).tafsirAyat(surah, ayat) }
                    .getOrDefault("")
            }
            if (!isAdded) return@launch
            isiBox.clear()
            if (teks.isBlank()) {
                val msg = inflater.inflate(
                    R.layout.quran_list_message, isiBox, false)
                msg.findViewById<TextView>(R.id.quran_list_message).text =
                    "Tafsir belum bisa dimuat. Periksa koneksi, " +
                        "kembali lalu ketuk lagi."
                isiBox.addView(msg)
            } else {
                cleanGlyphs(teks).split(Regex("\\n{2,}"))
                    .map { it.trim() }.filter { it.isNotBlank() }
                    .forEachIndexed { pi, p ->
                        val para = inflater.inflate(
                            R.layout.quran_tafsir_paragraph, isiBox, false)
                            as TextView
                        para.text = p
                        para.textSize =
                            ReadingSettings.scaledArti(ctx, 16.5f)
                        para.setLineSpacing(
                            0f, ReadingSettings.lineHeight(ctx))
                        if (android.os.Build.VERSION.SDK_INT >= 29)
                            para.justificationMode =
                                android.graphics.text.LineBreaker
                                    .JUSTIFICATION_MODE_INTER_WORD
                        para.layoutParams = para.layoutParams.apply {
                            if (this is ViewGroup.MarginLayoutParams)
                                topMargin = if (pi > 0) ctx.dp(18) else 0
                        }
                        para.alpha = 0f
                        para.translationY = ctx.dp(14).toFloat()
                        para.animate().alpha(1f).translationY(0f)
                            .setStartDelay(60L + pi * 60L)
                            .setDuration(360)
                            .setInterpolator(DecelerateInterpolator())
                            .start()
                        isiBox.addView(para)
                    }
            }
        }

        fun bindNav(buttonId: Int, target: Int, enabled: Boolean) {
            val button = view.findViewById<View>(buttonId)
            button.isEnabled = enabled
            button.alpha = if (enabled) 1f else 0.35f
            button.bindQuranClick {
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
            }
        }
        bindNav(R.id.quran_tafsir_prev, ayat - 1, ayat > 1)
        bindNav(R.id.quran_tafsir_next, ayat + 1, ayat < total)
        return view
    }
}

/** Tentang Surah: metadata diteruskan langsung, render instan. */
class TentangSurahFragment : Fragment() {
    companion object {
        fun newInstance(surah: Surah) = TentangSurahFragment().apply {
            arguments = Bundle().apply {
                putInt("nomor", surah.nomor); putString("nama", surah.nama)
                putString("latin", surah.latin); putString("arti", surah.arti)
                putInt("ayat", surah.ayat); putString("turun", surah.turun)
                putString("deskripsi", surah.deskripsi)
            }
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        val view = inflater.inflate(
            R.layout.quran_tentang_fragment, container, false)
        val ctx = requireContext()
        val nomor = arguments?.getInt("nomor") ?: 1
        val nama = arguments?.getString("nama") ?: ""
        val latin = arguments?.getString("latin") ?: ""
        val arti = arguments?.getString("arti") ?: ""
        val ayat = arguments?.getInt("ayat") ?: 0
        val turun = arguments?.getString("turun") ?: ""
        val deskripsi = arguments?.getString("deskripsi") ?: ""

        val backBar = view.findViewById<View>(R.id.quran_tentang_back_bar)
        backBar.findViewById<TextView>(R.id.quran_back_label).text =
            "TENTANG SURAH"
        backBar.findViewById<View>(R.id.quran_back_button)
            .bindQuranClick { parentFragmentManager.popBackStack() }
        backBar.findViewById<View>(R.id.quran_back_aa).bindQuranClick {
            ReadingSettings.showSheet(ctx, "Tentang Surah") {}
        }

        view.findViewById<TextView>(R.id.quran_tentang_nama_arab).apply {
            text = nama
            textSize = ReadingSettings.scaledArab(ctx, 40f)
            typeface = ReadingSettings.typeface(ctx)
            setLineSpacing(0f, ReadingSettings.lineHeight(ctx))
        }
        view.findViewById<TextView>(R.id.quran_tentang_latin).text = latin
        view.findViewById<TextView>(R.id.quran_tentang_meta).text =
            "$arti • $ayat ayat • $turun"

        view.findViewById<TextView>(R.id.quran_tentang_eyebrow).text =
            "TENTANG SURAH ${latin.uppercase()}"
        view.findViewById<TextView>(R.id.quran_tentang_desc).text =
            deskripsi.ifBlank {
                "Surah ke-$nomor dalam Al-Qur'an, terdiri dari $ayat ayat " +
                    "dan termasuk golongan $turun."
            }
        val metaRows = view.findViewById<LinearLayout>(
            R.id.quran_tentang_meta_rows)
        listOf(
            "Nomor surah" to "$nomor",
            "Nama latin" to latin,
            "Arti" to arti,
            "Jumlah ayat" to "$ayat ayat",
            "Turun di" to turun
        ).forEachIndexed { i, (label, value) ->
            val row = inflater.inflate(
                R.layout.quran_meta_row, metaRows, false)
            row.findViewById<View>(R.id.quran_meta_hairline).visibility =
                if (i > 0) View.VISIBLE else View.GONE
            row.findViewById<TextView>(R.id.quran_meta_label).text = label
            row.findViewById<TextView>(R.id.quran_meta_value).text = value
            metaRows.addView(row)
        }

        // Isi panjang tampil frame berikutnya agar transisi mulai dulu.
        val box = view.findViewById<View>(R.id.quran_tentang_box)
        box.post {
            if (!isAdded) return@post
            view.findViewById<View>(R.id.quran_tentang_about_card).riseIn()
            view.findViewById<View>(R.id.quran_tentang_meta_card).riseIn()
            box.visibility = View.VISIBLE
            box.alpha = 0f
            box.translationY = ctx.dp(14).toFloat()
            box.animate().alpha(1f).translationY(0f)
                .setDuration(320).start()
        }
        return view
    }
}

// ── Binding helpers (bukan konstruksi UI) ─────────────────────────────────

private fun View.bindQuranClick(onClick: () -> Unit) {
    pressScale()
    setOnClickListener { onClick() }
}

private fun View.pulseQuranSkeleton() {
    fun pulse() {
        if (!isAttachedToWindow) return
        animate().alpha(0.95f).setDuration(750).withEndAction {
            if (isAttachedToWindow) animate().alpha(0.45f)
                .setDuration(750).withEndAction { pulse() }.start()
        }.start()
    }
    post { pulse() }
}

private fun bindQuranSectionHeader(
    root: View, title: String, desc: String? = null
) {
    root.findViewById<TextView>(R.id.quran_section_title).text = title
    root.findViewById<TextView>(R.id.quran_section_desc).apply {
        text = desc
        visibility = if (desc != null) View.VISIBLE else View.GONE
    }
    root.riseIn()
}

private fun TextView.bindQuranArab(
    ctx: Context, value: String, baseSize: Float
) {
    text = if (ReadingSettings.tajwid(ctx))
        ReadingSettings.tajwidColorize(ctx, value) else value
    textSize = ReadingSettings.scaledArab(ctx, baseSize)
    typeface = ReadingSettings.typeface(ctx)
    setLineSpacing(0f, ReadingSettings.lineHeight(ctx))
}

/** Toast pill dari quran_toast.xml, melayang di atas bottom nav. */
private fun showQuranToast(
    inflater: LayoutInflater, anchor: View, text: String
) {
    val ctx = anchor.context
    val decor = (ctx as? android.app.Activity)?.window?.decorView
        as? ViewGroup ?: return
    decor.findViewWithTag<View>("noor_toast")?.let { decor.removeView(it) }
    val pill = inflater.inflate(R.layout.quran_toast, decor, false)
    pill.findViewById<TextView>(R.id.quran_toast_text).text = text
    pill.layoutParams = FrameLayout.LayoutParams(
        ViewGroup.LayoutParams.WRAP_CONTENT,
        ViewGroup.LayoutParams.WRAP_CONTENT,
        Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
    ).apply {
        bottomMargin = ctx.dp(92)
        leftMargin = ctx.dp(20); rightMargin = ctx.dp(20)
    }
    pill.alpha = 0f
    pill.translationY = ctx.dp(24).toFloat()
    pill.scaleX = 0.94f; pill.scaleY = 0.94f
    decor.addView(pill)
    pill.animate().alpha(1f).translationY(0f).scaleX(1f).scaleY(1f)
        .setDuration(320)
        .setInterpolator(OvershootInterpolator(1.2f))
        .withEndAction {
            pill.postDelayed({
                pill.animate().alpha(0f)
                    .translationY(ctx.dp(16).toFloat())
                    .setDuration(260)
                    .setInterpolator(DecelerateInterpolator())
                    .withEndAction { decor.removeView(pill) }
                    .start()
            }, 2200)
        }.start()
    pill.setOnClickListener { decor.removeView(pill) }
}

/** Bottom sheet unduhan dari quran_download_sheet.xml. */
private fun showQuranDownloadSheet(
    inflater: LayoutInflater, ctx: Context,
    title: String, body: String,
    primaryLabel: String?, onPrimary: () -> Unit
) {
    val dialog = BottomSheetDialog(ctx)
    val sheet = inflater.inflate(R.layout.quran_download_sheet, null, false)
    sheet.findViewById<TextView>(R.id.quran_sheet_title).text = title
    sheet.findViewById<TextView>(R.id.quran_sheet_body).text = body
    val primary = sheet.findViewById<TextView>(R.id.quran_sheet_primary)
    if (primaryLabel != null) {
        primary.visibility = View.VISIBLE
        primary.text = primaryLabel
        primary.bindQuranClick {
            dialog.dismiss(); onPrimary()
        }
    }
    sheet.findViewById<View>(R.id.quran_sheet_tonal).bindQuranClick {
        dialog.dismiss()
    }
    dialog.window?.setBackgroundDrawable(
        android.graphics.drawable.ColorDrawable(
            android.graphics.Color.TRANSPARENT))
    dialog.setContentView(sheet)
    dialog.behavior.apply {
        state = BottomSheetBehavior.STATE_EXPANDED
        skipCollapsed = true
        isFitToContents = true
        isDraggable = true
        isHideable = true
        addBottomSheetCallback(object :
            BottomSheetBehavior.BottomSheetCallback() {
            override fun onStateChanged(sheetView: View, newState: Int) {
                if (newState == BottomSheetBehavior.STATE_HIDDEN)
                    dialog.dismiss()
            }
            override fun onSlide(sheetView: View, slideOffset: Float) {
                val dim = dialog.window?.attributes?.dimAmount ?: 0.6f
                val target = 0.6f * ((slideOffset + 1f) / 2f)
                    .coerceIn(0f, 1f)
                if (kotlin.math.abs(dim - target) > 0.01f) {
                    dialog.window?.attributes =
                        dialog.window?.attributes?.apply {
                            dimAmount = target
                        }
                }
            }
        })
    }
    val content = sheet.findViewById<LinearLayout>(R.id.quran_sheet_content)
    content.alpha = 0f
    content.translationY = ctx.dp(48).toFloat()
    dialog.show()
    content.animate().alpha(1f).translationY(0f)
        .setDuration(380)
        .setInterpolator(DecelerateInterpolator())
        .start()
    for (i in 0 until content.childCount) {
        val child = content.getChildAt(i)
        child.alpha = 0f
        child.translationY = ctx.dp(14).toFloat()
        child.animate().alpha(1f).translationY(0f)
            .setStartDelay(60L + i * 45L).setDuration(340)
            .setInterpolator(DecelerateInterpolator())
            .start()
    }
}

// ── Custom view: dideklarasikan di XML, digambar di sini ─────────────────

/** Search pill: ring emas tipis saat fokus. */
class QuranSearchFieldLayout : LinearLayout {
    constructor(ctx: Context) : super(ctx)
    constructor(ctx: Context, attrs: AttributeSet?) : super(ctx, attrs)

    var focused: Boolean = false
        set(v) { field = v; invalidate() }

    private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = context.color(R.color.surface2)
    }
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = context.dp(1).toFloat()
    }

    init { setWillNotDraw(false) }

    override fun onDraw(canvas: Canvas) {
        val inset = stroke.strokeWidth / 2
        val rect = RectF(
            inset, inset, width - inset, height - inset)
        val radius = height / 2f
        canvas.drawRoundRect(rect, radius, radius, fill)
        stroke.color = context.color(
            if (focused) R.color.accent else R.color.hairline)
        canvas.drawRoundRect(rect, radius, radius, stroke)
        super.onDraw(canvas)
    }
}

/** Rosette bintang delapan (ornamen nomor surah / header). */
class QuranRosetteView : View {
    constructor(ctx: Context) : super(ctx)
    constructor(ctx: Context, attrs: AttributeSet?) : super(ctx, attrs)

    private val gold = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = context.dp(1).toFloat() * 1.4f
        color = context.color(R.color.accent)
    }
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = context.color(R.color.accent_soft)
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val cx = width / 2f; val cy = height / 2f
        val rOut = minOf(cx, cy) - gold.strokeWidth
        val rIn = rOut * 0.72f
        val path = Path()
        for (i in 0 until 16) {
            val r = if (i % 2 == 0) rOut else rIn
            val a = Math.PI * i / 8 - Math.PI / 2
            val x = cx + (r * kotlin.math.cos(a)).toFloat()
            val y = cy + (r * kotlin.math.sin(a)).toFloat()
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        path.close()
        canvas.drawPath(path, fill)
        canvas.drawPath(path, gold)
        canvas.drawCircle(cx, cy, rOut * 0.58f, gold)
    }
}

/** Ring progress unduhan mengelilingi ikon unduh di header surah. */
class QuranDownloadRingView : View {
    constructor(ctx: Context) : super(ctx)
    constructor(ctx: Context, attrs: AttributeSet?) : super(ctx, attrs)

    var progress: Float = 0f
        set(v) { field = v.coerceIn(0f, 1f); invalidate() }

    private val track = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val arc = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val density = resources.displayMetrics.density
        val inset = 2.2f * density
        val rect = RectF(inset, inset, width - inset, height - inset)
        track.strokeWidth = 2.4f * density
        track.color = android.graphics.Color.argb(70, 214, 178, 94)
        canvas.drawArc(rect, 0f, 360f, false, track)
        if (progress > 0f) {
            arc.strokeWidth = 2.8f * density
            arc.color = if (progress >= 1f)
                android.graphics.Color.rgb(61, 214, 140)
            else android.graphics.Color.rgb(214, 178, 94)
            canvas.drawArc(rect, -90f, 360f * progress, false, arc)
        }
    }
}
