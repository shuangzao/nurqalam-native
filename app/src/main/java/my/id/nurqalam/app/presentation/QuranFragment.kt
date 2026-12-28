package my.id.nurqalam.app.presentation

import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import com.google.android.material.button.MaterialButton
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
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
        root.addView(ctx.heroIcon(R.drawable.ic3d_quran))
        root.addView(ctx.title("Al-Qur'an"))
        root.addView(ctx.sub("114 surah • Arab, latin & terjemahan Kemenag (equran.id)"))
        val search = EditText(ctx).apply {
            hint = "Cari surah…"; setSingleLine()
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = ctx.dp(12) }
        }
        root.addView(search)
        root.addView(MaterialButton(ctx).apply btn@{
            text = "Cari Ayat dari Kata Kunci"
            layoutParams = LinearLayout.LayoutParams(-1, ctx.dp(52)).apply { bottomMargin = ctx.dp(12) }
            setOnClickListener { act.push(CariAyatFragment()) }
        })
        val juzCard = ctx.card()
        juzCard.addView(ctx.title("Per Juz", 19f))
        var row = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL }
        JUZ_START.forEachIndexed { i, (surah, ayat) ->
            if (i % 5 == 0 && i > 0) { juzCard.addView(row); row = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL } }
            row.addView(MaterialButton(ctx).apply {
                text = "${i + 1}"; textSize = 13f
                layoutParams = LinearLayout.LayoutParams(0, -2, 1f).apply { setMargins(2, 2, 2, 2) }
                setOnClickListener { act.push(SurahFragment.newInstance(surah, ayat)) }
            })
        }
        juzCard.addView(row); root.addView(juzCard)
        val listBox = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
        root.addView(listBox)
        repeat(4) { listBox.addView(ctx.skeleton(56)) }
        act.loading(true)
        lifecycleScope.launch {
            try {
                val surahs = withContext(Dispatchers.IO) { Repository(ctx).surahList() }
                fun render(filter: String) {
                    listBox.clear()
                    surahs.filter { it.latin.contains(filter, true) || it.arti.contains(filter, true) }
                        .forEach { s -> listBox.addView(surahRow(s) { act.push(SurahFragment.newInstance(s.nomor, 1)) }) }
                    if (listBox.childCount == 0) listBox.addView(ctx.sub("Tidak ada surah cocok."))
                }
                render("")
                search.addTextChangedListener(object : TextWatcher {
                    override fun afterTextChanged(e: Editable?) = render(e?.toString() ?: "")
                    override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
                    override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
                })
            } catch (e: Exception) {
                listBox.clear(); listBox.addView(ctx.sub("Gagal memuat: ${e.message}"))
                listBox.addView(MaterialButton(ctx).apply { text = "Coba lagi"; setOnClickListener { act.show(QuranFragment()) } })
            } finally { act.loading(false) }
        }
        return view
    }

    private fun surahRow(s: Surah, onClick: () -> Unit): View {
        val ctx = requireContext()
        return ctx.card().apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            isClickable = true; isFocusable = true; setOnClickListener { onClick() }
            addView(TextView(ctx).apply {
                text = "${s.nomor}"; textSize = 15f; gravity = Gravity.CENTER
                setTextColor(ContextCompat.getColor(ctx, R.color.accent))
                layoutParams = LinearLayout.LayoutParams(ctx.dp(40), -2)
            })
            addView(LinearLayout(ctx).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
                addView(TextView(ctx).apply {
                    text = s.latin; textSize = 17f
                    setTextColor(ContextCompat.getColor(ctx, R.color.text))
                })
                addView(TextView(ctx).apply {
                    text = "${s.arti} • ${s.ayat} ayat • ${s.turun}"; textSize = 13f
                    setTextColor(ContextCompat.getColor(ctx, R.color.muted))
                })
            })
            addView(TextView(ctx).apply {
                text = s.nama; textSize = 22f
                setTextColor(ContextCompat.getColor(ctx, R.color.text))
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
    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        val view = inflater.inflate(R.layout.fragment_surah, container, false)
        val root = view.findViewById<LinearLayout>(R.id.root)
        val ctx = requireContext(); val act = requireActivity() as MainActivity
        val nomor = arguments?.getInt("nomor") ?: 1
        val startAyat = arguments?.getInt("ayat") ?: 1
        root.addView(MaterialButton(ctx).apply btn@{ text = "‹ Kembali"; setOnClickListener { parentFragmentManager.popBackStack() } })
        val head = ctx.title("Memuat…"); root.addView(head)
        val info = ctx.sub(""); root.addView(info)
        repeat(3) { root.addView(ctx.skeleton(110)) }
        act.loading(true)
        lifecycleScope.launch {
            try {
                val (surah, ayat) = withContext(Dispatchers.IO) { Repository(ctx).ayatList(nomor) }
                head.text = "${surah.latin}  ${surah.nama}"
                root.addView(MaterialButton(ctx).apply btn@{
                    text = "▶ Putar Audio Surah (Alafasy)"
                    layoutParams = LinearLayout.LayoutParams(-1, ctx.dp(54)).apply { bottomMargin = ctx.dp(12) }
                    var player: android.media.MediaPlayer? = null
                    setOnClickListener {
                        if (player?.isPlaying == true) { player?.pause(); text = "▶ Lanjut Audio Surah" }
                        else if (player != null) { player?.start(); text = "⏸ Jeda Audio" }
                        else {
                            text = "Memuat audio…"
                            player = android.media.MediaPlayer().apply {
                                setDataSource("https://cdn.islamic.network/quran/audio-surah/128/ar.alafasy/${surah.nomor}.mp3")
                                setOnPreparedListener { it.start(); this@btn.text = "⏸ Jeda Audio" }
                                setOnErrorListener { _, _, _ -> this@btn.text = "Gagal memutar, ketuk coba lagi"; player = null; true }
                                prepareAsync()
                            }
                        }
                    }
                })
                info.text = "${surah.arti} • ${surah.ayat} ayat • ${surah.turun}" +
                    if (startAyat > 1) " • mulai ayat $startAyat" else ""
                while (root.childCount > 3) root.removeViewAt(3)
                ayat.filter { it.nomor >= startAyat }.forEach { a ->
                    val card = ctx.card()
                    card.addView(TextView(ctx).apply {
                        text = "${surah.nomor}:${a.nomor}"; textSize = 13f
                        setTextColor(ContextCompat.getColor(ctx, R.color.accent))
                    })
                    card.addView(TextView(ctx).apply {
                        text = a.arab; textSize = 28f; gravity = Gravity.END; setLineSpacing(0f, 1.7f)
                        setTextColor(ContextCompat.getColor(ctx, R.color.text))
                        layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = ctx.dp(8); bottomMargin = ctx.dp(8) }
                    })
                    card.addView(TextView(ctx).apply {
                        text = a.latin; textSize = 15f
                        setTextColor(ContextCompat.getColor(ctx, R.color.accent))
                    })
                    card.addView(TextView(ctx).apply {
                        text = a.arti; textSize = 15f
                        setTextColor(ContextCompat.getColor(ctx, R.color.muted))
                    })
                    card.addView(MaterialButton(ctx).apply {
                        text = "Simpan Bookmark"
                        setOnClickListener {
                            val repo = Repository(ctx)
                            val lama = repo.strGet("bookmarks") ?: ""
                            val baru = "${surah.nomor}:${a.nomor}:${surah.latin}"
                            if (!lama.split(";").contains(baru))
                                repo.strSet("bookmarks", if (lama.isBlank()) baru else "$lama;$baru")
                            text = "Tersimpan ✓"
                        }
                    })
                    root.addView(card)
                }
            } catch (e: Exception) {
                head.text = "Gagal memuat surah"; info.text = e.message ?: ""
                while (root.childCount > 3) root.removeViewAt(3)
                root.addView(MaterialButton(ctx).apply btn@{ text = "Coba lagi"; setOnClickListener { act.push(newInstance(nomor, startAyat)) } })
            } finally { act.loading(false) }
        }
        return view
    }
}
