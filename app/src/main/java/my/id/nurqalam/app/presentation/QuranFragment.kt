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
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import my.id.nurqalam.app.R
import my.id.nurqalam.app.data.Repository
import my.id.nurqalam.app.domain.JUZ_START
import my.id.nurqalam.app.domain.Surah
import my.id.nurqalam.app.presentation.components.NoorChip
import my.id.nurqalam.app.presentation.components.NoorSearchField

class QuranFragment : Fragment() {
    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        val view = inflater.inflate(R.layout.fragment_quran, container, false)
        val root = view.findViewById<LinearLayout>(R.id.root)
        val ctx = requireContext(); val act = requireActivity() as MainActivity

        root.addView(ctx.pageHeader(
            "Al-Qur'anul Karim", "Al-Qur'an",
            "114 surah • Arab, latin & terjemahan Kemenag", R.drawable.ic3d2_quran
        ))

        // Basmalah ornament card
        val basmalah = ctx.heroCard()
        basmalah.addView(TextView(ctx).apply {
            text = "بِسْمِ اللَّهِ الرَّحْمَٰنِ الرَّحِيمِ"
            textSize = 30f; gravity = Gravity.CENTER; setLineSpacing(0f, 1.7f)
            setTextColor(ctx.color(R.color.text))
        })
        basmalah.addView(TextView(ctx).apply {
            text = "Dengan nama Allah Yang Maha Pengasih, Maha Penyayang"
            textSize = 13f; gravity = Gravity.CENTER
            setTextColor(0xFFBFE3D2.toInt())
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = ctx.dp(6) }
        })
        root.addView(basmalah)

        // Lanjut baca terakhir
        Repository(ctx).strGet("last_read")?.split(":")?.let { parts ->
            val sn = parts.getOrNull(0)?.toIntOrNull(); val sa = parts.getOrNull(1)?.toIntOrNull()
            if (sn != null && sa != null) {
                val lanjut = ctx.card()
                lanjut.addView(ctx.eyebrow("Lanjut Baca"))
                lanjut.addView(ctx.title("${parts.getOrNull(2) ?: "Surah $sn"} • Ayat $sa", 19f))
                lanjut.addView(ctx.goldButton("Lanjut dari Ayat $sa") {
                    act.push(SurahFragment.newInstance(sn, sa))
                })
                root.addView(lanjut)
            }
        }

        // Search pill + cari ayat
        val search = NoorSearchField(ctx, "Cari surah…")
        root.addView(search)
        root.addView(ctx.tonalButton("Cari Ayat dari Kata Kunci") { act.push(CariAyatFragment()) })

        // Juz: horizontal scroll chips
        root.addView(ctx.sectionHeader("Per Juz", "Ketuk untuk lompat ke awal juz"))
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
            root.addView(ctx.sub(
                "Mengunduh data Al-Qur'an sekali (±3,8 MB) dari repo aset, " +
                    "sesudah itu 100% offline tanpa hit server."
            ))
        } else {
            root.addView(ctx.sub("Data Al-Qur'an tersimpan di HP • 100% offline"))
        }
        root.addView(ctx.sectionHeader("Daftar Surah"))
        val listBox = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
        root.addView(listBox)
        repeat(5) { listBox.addView(ctx.skeleton(64)) }
        act.loading(true)
        lifecycleScope.launch {
            try {
                val surahs = withContext(Dispatchers.IO) { Repository(ctx).surahList() }
                fun render(filter: String) {
                    listBox.clear()
                    val shown = surahs.filter {
                        it.latin.contains(filter, true) || it.arti.contains(filter, true)
                    }
                    shown.forEachIndexed { i, s ->
                        if (i > 0) listBox.addView(ctx.hairline())
                        listBox.addView(surahRow(s) { act.push(SurahFragment.newInstance(s.nomor, 1)) })
                    }
                    if (shown.isEmpty()) listBox.addView(ctx.sub("Tidak ada surah cocok."))
                }
                render("")
                search.addTextChangedListener(object : TextWatcher {
                    override fun afterTextChanged(e: Editable?) = render(e?.toString() ?: "")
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

    private fun surahRow(s: Surah, onClick: () -> Unit): View {
        val ctx = requireContext()
        return LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            setPadding(0, ctx.dp(14), 0, ctx.dp(14))
            isClickable = true; isFocusable = true; pressScale()
            setOnClickListener { onClick() }
            // Rosette bintang delapan emas
            addView(FrameLayout(ctx).apply {
                layoutParams = LinearLayout.LayoutParams(ctx.dp(46), ctx.dp(46)).apply {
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
                text = s.nama; textSize = 24f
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
    override fun onDestroyView() {
        player?.release(); player = null; playingIndex = -1
        super.onDestroyView()
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        val view = inflater.inflate(R.layout.fragment_surah, container, false)
        val scroll = view as android.widget.ScrollView
        val root = view.findViewById<LinearLayout>(R.id.root)
        val ctx = requireContext(); val act = requireActivity() as MainActivity
        val nomor = arguments?.getInt("nomor") ?: 1
        val startAyat = arguments?.getInt("ayat") ?: 1

        root.addView(ctx.backBar("AL-QUR'AN") { parentFragmentManager.popBackStack() })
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
                val cards = mutableListOf<M3Card>()
                lateinit var playBtn: my.id.nurqalam.app.presentation.components.NoorButton
                lateinit var status: TextView

                fun highlight(index: Int, scrollTo: Boolean) {
                    cards.forEachIndexed { i, card ->
                        val active = i == index
                        card.strokeColor = ctx.color(if (active) R.color.accent else R.color.hairline)
                        card.strokeWidth = ctx.dp(if (active) 2 else 1)
                        card.setCardBackgroundColor(
                            ctx.color(if (active) R.color.accent_soft else R.color.surface)
                        )
                    }
                    if (scrollTo && index in cards.indices) {
                        val card = cards[index]
                        card.post {
                            var y = 0; var v: View? = card
                            while (v != null && v != root) { y += v.top; v = v.parent as? View }
                            scroll.smoothScrollTo(0, (y - ctx.dp(84)).coerceAtLeast(0))
                        }
                    }
                }

                lateinit var playAtRef: (Int) -> Unit
                fun playLocal(file: java.io.File, index: Int) {
                    val a = ayat[index]
                    status.text = "Memutar ayat ${a.nomor} dari ${surah.ayat} • Al-Afasi (offline)"
                    player?.release()
                    player = android.media.MediaPlayer().apply {
                        setDataSource(file.absolutePath)
                        setOnPreparedListener { it.start() }
                        setOnCompletionListener { playAtRef(index + 1) }
                        setOnErrorListener { _, _, _ ->
                            status.text = "Audio ayat ${a.nomor} gagal, lanjut ayat berikutnya…"
                            playAtRef(index + 1); true
                        }
                        prepareAsync()
                    }
                }


                fun playAt(index: Int) {
                    playAtRef = ::playAt
                    if (index !in ayat.indices) {
                        playingIndex = -1; paused = false
                        highlight(-1, false)
                        playBtn.text = "Putar Murottal per Ayat"
                        status.text = "Murottal selesai. Barakallahu fiik."
                        return
                    }
                    val a = ayat[index]
                    if (a.audio.isBlank()) { playAt(index + 1); return }
                    playingIndex = index; paused = false
                    highlight(index, true)
                    playBtn.text = "Jeda Murottal"
                    status.text = "Memutar ayat ${a.nomor} dari ${surah.ayat} • Al-Afasi"
                    Repository(ctx).strSet(
                        "last_read", "${surah.nomor}:${a.nomor}:${surah.latin}"
                    )
                    player?.release()
                    val repoAudio = Repository(ctx)
                    val cached = repoAudio.cachedAyahAudio(surah.nomor, a.nomor)
                    if (cached == null) {
                        // Putar dari URL dulu (versi kecil), cache otomatis di background
                        status.text = "Memutar ayat ${a.nomor} dari URL • Al-Afasi"
                        lifecycleScope.launch(Dispatchers.IO) {
                            runCatching {
                                repoAudio.downloadAyahAudio(surah.nomor, a.nomor, a.audio)
                            }
                        }
                        player?.release()
                        player = android.media.MediaPlayer().apply {
                            setDataSource(a.audio)
                            setOnPreparedListener { it.start() }
                            setOnCompletionListener { playAtRef(index + 1) }
                            setOnErrorListener { _, _, _ -> playAtRef(index + 1); true }
                            prepareAsync()
                        }
                        return
                    }
                    playLocal(cached, index)
                }

                headBox.clear()
                val hero = ctx.heroCard()
                hero.addView(TextView(ctx).apply {
                    text = surah.nama; textSize = 38f; gravity = Gravity.CENTER
                    setLineSpacing(0f, 1.5f); setTextColor(ctx.color(R.color.text))
                })
                hero.addView(TextView(ctx).apply {
                    text = surah.latin; textSize = 21f; gravity = Gravity.CENTER
                    typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                    setTextColor(ctx.color(R.color.text))
                })
                hero.addView(TextView(ctx).apply {
                    text = "${surah.arti} • ${surah.ayat} ayat • ${surah.turun}" +
                        if (startAyat > 1) " • mulai ayat $startAyat" else ""
                    textSize = 13f; gravity = Gravity.CENTER
                    setTextColor(0xFFBFE3D2.toInt())
                    layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = ctx.dp(4) }
                })
                status = TextView(ctx).apply {
                    text = "Murottal per ayat, otomatis pindah & menyorot ayat aktif"
                    textSize = 12.5f; gravity = Gravity.CENTER
                    setTextColor(0xFFBFE3D2.toInt())
                    layoutParams = LinearLayout.LayoutParams(-1, -2).apply {
                        topMargin = ctx.dp(12); bottomMargin = ctx.dp(8)
                    }
                }
                hero.addView(status)
                playBtn = ctx.primaryButton("Putar Murottal per Ayat") {
                    when {
                        player?.isPlaying == true -> {
                            player?.pause(); paused = true
                            playBtn.text = "Lanjut Murottal"
                            status.text = "Jeda di ayat ${ayat.getOrNull(playingIndex)?.nomor ?: "-"}"
                        }
                        paused && player != null -> {
                            player?.start(); paused = false
                            playBtn.text = "Jeda Murottal"
                            status.text = "Memutar ayat ${ayat.getOrNull(playingIndex)?.nomor ?: "-"} dari ${surah.ayat} • Al-Afasi"
                        }
                        else -> playAt(if (playingIndex >= 0) playingIndex else 0)
                    }
                }
                playBtn.layoutParams = LinearLayout.LayoutParams(-1, ctx.dp(52))
                hero.addView(playBtn)
                hero.addView(LinearLayout(ctx).apply {
                    orientation = LinearLayout.HORIZONTAL
                    layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = ctx.dp(8) }
                    addView(ctx.tonalButton("‹ Ayat Sebelumnya") {
                        playAt((playingIndex - 1).coerceAtLeast(0))
                    }.apply {
                        layoutParams = LinearLayout.LayoutParams(0, ctx.dp(48), 1f).apply {
                            rightMargin = ctx.dp(4); bottomMargin = 0
                        }
                    })
                    addView(ctx.tonalButton("Ayat Berikutnya ›") {
                        playAt(playingIndex + 1)
                    }.apply {
                        layoutParams = LinearLayout.LayoutParams(0, ctx.dp(48), 1f).apply {
                            leftMargin = ctx.dp(4); bottomMargin = 0
                        }
                    })
                })
                headBox.addView(hero)

                if (surah.deskripsi.isNotBlank()) {
                    val about = ctx.card()
                    about.addView(ctx.eyebrow("Tentang Surah"))
                    val desc = TextView(ctx).apply {
                        text = surah.deskripsi; textSize = 14f
                        setLineSpacing(0f, 1.55f)
                        setTextColor(ctx.color(R.color.muted))
                        maxLines = 4
                        ellipsize = android.text.TextUtils.TruncateAt.END
                    }
                    about.addView(desc)
                    about.addView(TextView(ctx).apply {
                        text = "Baca selengkapnya"; textSize = 13f
                        typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                        setTextColor(ctx.color(R.color.accent))
                        setPadding(0, ctx.dp(8), 0, 0)
                        isClickable = true; pressScale()
                        setOnClickListener {
                            val expand = desc.maxLines == 4
                            desc.maxLines = if (expand) Int.MAX_VALUE else 4
                            text = if (expand) "Tutup" else "Baca selengkapnya"
                        }
                    })
                    headBox.addView(about)
                }

                ayat.forEachIndexed { index, a ->
                    val card = ctx.card()
                    cards += card
                    card.addView(LinearLayout(ctx).apply {
                        orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                        addView(TextView(ctx).apply {
                            text = "${surah.nomor} : ${a.nomor}"; textSize = 12f
                            letterSpacing = 0.08f
                            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                            setTextColor(ctx.color(R.color.accent))
                            setBackgroundResource(R.drawable.bg_chip_pill)
                            setPadding(ctx.dp(12), ctx.dp(5), ctx.dp(12), ctx.dp(5))
                            layoutParams = LinearLayout.LayoutParams(-2, -2)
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
                        val saved = repo.bookmarkKeys().contains(key)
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
                    card.addView(TextView(ctx).apply {
                        text = a.latin; textSize = 14.5f; setLineSpacing(0f, 1.5f)
                        typeface = Typeface.create("sans-serif", Typeface.ITALIC)
                        setTextColor(ctx.color(R.color.accent))
                    })
                    card.addView(TextView(ctx).apply {
                        text = a.arti; textSize = 14.5f; setLineSpacing(0f, 1.55f)
                        setTextColor(ctx.color(R.color.muted))
                        layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = ctx.dp(6) }
                    })
                    ayatBox.addView(card)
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
