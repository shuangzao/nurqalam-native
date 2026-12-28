package my.id.nurqalam.app.presentation

import android.graphics.Typeface
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.google.android.material.chip.Chip
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import my.id.nurqalam.app.R
import my.id.nurqalam.app.data.Repository
import my.id.nurqalam.app.domain.JUZ_START
import my.id.nurqalam.app.domain.Surah

class QuranFragment : Fragment() {
    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        val view = inflater.inflate(R.layout.fragment_quran, container, false)
        val root = view.findViewById<LinearLayout>(R.id.root)
        val ctx = requireContext(); val act = requireActivity() as MainActivity

        root.addView(ctx.pageHeader(
            "Al-Qur'anul Karim", "Al-Qur'an",
            "114 surah • Arab, latin & terjemahan Kemenag", R.drawable.ic3d_quran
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

        // Search pill + cari ayat
        val search = EditText(ctx).apply {
            hint = "Cari surah…"; setSingleLine(); textSize = 15f
            setPadding(ctx.dp(20), ctx.dp(17), ctx.dp(20), ctx.dp(17))
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = ctx.dp(12) }
        }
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
            juzRow.addView(Chip(ctx).apply {
                text = "Juz ${i + 1}"; textSize = 14f
                layoutParams = LinearLayout.LayoutParams(-2, ctx.dp(44)).apply { rightMargin = ctx.dp(8) }
                setOnClickListener { act.push(SurahFragment.newInstance(surah, ayat)) }
            })
        }
        juzScroll.addView(juzRow)
        root.addView(juzScroll)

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
            // Diamond number ornament
            addView(FrameLayout(ctx).apply {
                layoutParams = LinearLayout.LayoutParams(ctx.dp(46), ctx.dp(46)).apply {
                    rightMargin = ctx.dp(14)
                }
                addView(View(ctx).apply {
                    setBackgroundResource(R.drawable.bg_diamond)
                    layoutParams = FrameLayout.LayoutParams(ctx.dp(34), ctx.dp(34), Gravity.CENTER)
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
    override fun onDestroyView() { player?.release(); player = null; super.onDestroyView() }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        val view = inflater.inflate(R.layout.fragment_surah, container, false)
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
                val (surah, ayat) = withContext(Dispatchers.IO) { Repository(ctx).ayatList(nomor) }
                headBox.clear()
                val hero = ctx.heroCard()
                hero.addView(TextView(ctx).apply {
                    text = surah.nama; textSize = 40f; gravity = Gravity.CENTER
                    setLineSpacing(0f, 1.5f); setTextColor(ctx.color(R.color.text))
                })
                hero.addView(TextView(ctx).apply {
                    text = surah.latin; textSize = 22f; gravity = Gravity.CENTER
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
                val audioBtn = ctx.primaryButton("Putar Audio Surah • Alafasy") {}
                audioBtn.layoutParams = LinearLayout.LayoutParams(-1, ctx.dp(52)).apply {
                    topMargin = ctx.dp(16)
                }
                audioBtn.setOnClickListener {
                    when {
                        player?.isPlaying == true -> { player?.pause(); audioBtn.text = "Lanjut Audio Surah" }
                        player != null -> { player?.start(); audioBtn.text = "Jeda Audio" }
                        else -> {
                            audioBtn.text = "Memuat audio…"
                            player = android.media.MediaPlayer().apply {
                                setDataSource("https://cdn.islamic.network/quran/audio-surah/128/ar.alafasy/${surah.nomor}.mp3")
                                setOnPreparedListener { it.start(); audioBtn.text = "Jeda Audio" }
                                setOnErrorListener { _, _, _ ->
                                    audioBtn.text = "Gagal memutar, ketuk coba lagi"; player = null; true
                                }
                                prepareAsync()
                            }
                        }
                    }
                }
                hero.addView(audioBtn)
                headBox.addView(hero)

                ayat.filter { it.nomor >= startAyat }.forEach { a ->
                    val card = ctx.card()
                    // Header ayat: ref chip + bookmark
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
                        val repo = Repository(ctx)
                        val key = "${surah.nomor}:${a.nomor}:${surah.latin}"
                        val saved = (repo.strGet("bookmarks") ?: "").split(";").contains(key)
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
                                val lama = repo.strGet("bookmarks") ?: ""
                                if (!lama.split(";").contains(key)) {
                                    repo.strSet("bookmarks", if (lama.isBlank()) key else "$lama;$key")
                                    icon.setColorFilter(ctx.color(R.color.accent))
                                    snack("Bookmark tersimpan")
                                } else snack("Sudah ada di bookmark")
                            }
                        })
                    })
                    card.addView(ctx.arabText(a.arab, 30f))
                    card.addView(ctx.ornament())
                    card.addView(TextView(ctx).apply {
                        text = a.latin; textSize = 15f; setLineSpacing(0f, 1.5f)
                        typeface = Typeface.create("sans-serif", Typeface.ITALIC)
                        setTextColor(ctx.color(R.color.accent))
                    })
                    card.addView(TextView(ctx).apply {
                        text = a.arti; textSize = 15f; setLineSpacing(0f, 1.55f)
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
