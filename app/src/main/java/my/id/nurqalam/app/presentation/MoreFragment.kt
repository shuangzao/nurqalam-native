package my.id.nurqalam.app.presentation

import android.graphics.Typeface
import android.os.Bundle
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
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
import my.id.nurqalam.app.BuildConfig
import my.id.nurqalam.app.R
import my.id.nurqalam.app.presentation.components.NoorViewModeToggle
import my.id.nurqalam.app.presentation.components.addGridRows
import my.id.nurqalam.app.presentation.components.animateLayoutSwap
import my.id.nurqalam.app.presentation.components.viewModeGrid
import my.id.nurqalam.app.data.Repository
import my.id.nurqalam.app.data.Updater
import my.id.nurqalam.app.domain.Content
import my.id.nurqalam.app.domain.Zakat
import my.id.nurqalam.app.presentation.components.NoorTextField
import my.id.nurqalam.app.presentation.components.calcResultBox
import my.id.nurqalam.app.presentation.components.showCalcResult

// ── Lainnya: hub kategori, tiap kategori layar sendiri ───────────────────
private fun Fragment.moreScreen(
    inflater: LayoutInflater, container: ViewGroup?,
    eyebrow: String, title: String, sub: String, icon: Int,
    onAa: (() -> Unit)? = null,
    build: (box: LinearLayout, act: MainActivity) -> Unit
): View {
    val view = inflater.inflate(R.layout.fragment_more, container, false)
    val root = view.findViewById<LinearLayout>(R.id.root)
    val ctx = requireContext(); val act = requireActivity() as MainActivity
    root.addView(ctx.backBar("Lainnya", { parentFragmentManager.popBackStack() }, onAa = onAa))
    root.addView(ctx.pageHeader(eyebrow, title, sub, icon))
    val box = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
    root.addView(box)
    build(box, act)
    return view
}

class MoreFragment : Fragment() {
    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        val view = inflater.inflate(R.layout.fragment_more, container, false)
        val root = view.findViewById<LinearLayout>(R.id.root)
        val ctx = requireContext(); val act = requireActivity() as MainActivity

        root.addView(ctx.sceneHeader(
            R.drawable.scene_mosque, "NurQalam", "Lainnya",
            "Pilih kategori, tiap kategori layarnya sendiri", heightDp = 252
        ))

        val ramadhanTampil = Repository(ctx).ramadhanVisible()
        data class Kategori(val icon: Int, val title: String, val desc: String, val open: () -> Unit)
        val kategori = listOf(
            Kategori(R.drawable.ic3d3_ai, "Tanya Nura",
                if (my.id.nurqalam.app.data.AiModule.installed(ctx))
                    "Nura, asisten AI NurQalam, menjawab berdalil"
                else "Fitur terpisah — unduh sekali, chat berdalil") {
                act.push(AiChatFragment())
            },
            Kategori(R.drawable.ic3d3_ibadah_kat, "Ibadah Harian",
                if (ramadhanTampil) "Kiblat, dzikir, sholat & Ramadhan"
                else "Kiblat, dzikir & sholat") { act.push(IbadahFragment()) },
            Kategori(R.drawable.ic3d3_panduan_kat, "Al-Qur'an & Panduan",
                "Semua fitur, panduan, murottal & bookmark") { act.push(PanduanKategoriFragment()) },
            Kategori(R.drawable.ic3d2_zakat, "Kalkulator Zakat",
                "Zakat mal, profesi & fitrah") { act.push(ZakatFragment()) },
            Kategori(R.drawable.ic3d2_doa, "Doa Harian",
                "Doa Arab, latin & arti per kategori") { act.push(DoaFragment()) },
            Kategori(R.drawable.ic3d3_pengaturan, "Pengaturan",
                "Ramadhan otomatis, notifikasi, lokasi, konten offline & data") {
                act.push(PengaturanFragment())
            },
            Kategori(R.drawable.ic3d3_tentang, "Tentang & Pembaruan",
                "Versi ${BuildConfig.VERSION_NAME} • cek update") { act.push(TentangFragment()) }
        )
        kategori.forEachIndexed { i, k ->
            if (i > 0) root.addView(ctx.hairline())
            root.addView(ctx.listRow(k.icon, k.title, k.desc, onClick = k.open))
        }
        root.addView(ctx.ornament())
        root.addView(TextView(ctx).apply {
            text = "\"Sebaik-baik kalian adalah yang belajar Al-Qur'an dan mengajarkannya.\" — HR. Bukhari"
            textSize = 14f; gravity = Gravity.CENTER; setLineSpacing(0f, 1.38f)
            typeface = Typeface.create("sans-serif", Typeface.ITALIC)
            setTextColor(ctx.color(R.color.muted))
            setPadding(ctx.dp(6), ctx.dp(4), ctx.dp(6), 0)
        })
        return view
    }
}

class IbadahFragment : Fragment() {
    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View =
        moreScreen(inflater, container, "Kategori", "Ibadah Harian",
            if (Repository(requireContext()).ramadhanVisible())
                "Kiblat, dzikir, sholat & Ramadhan" else "Kiblat, dzikir & sholat",
            R.drawable.ic3d3_ibadah_kat) { box, act ->
            val ctx = requireContext()
            box.addView(ctx.featureGrid(buildList {
                add(Feature(R.drawable.ic3d2_kiblat, "Kiblat") { act.push(QiblaFragment()) })
                add(Feature(R.drawable.ic3d2_dzikir, "Dzikir") { act.push(DzikirFragment()) })
                if (Repository(ctx).ramadhanVisible())
                    add(Feature(R.drawable.ic3d2_puasa, "Ramadhan") { act.push(RamadhanFragment()) })
                add(Feature(R.drawable.ic3d2_sholat, "Tracker Sholat") { act.push(TrackerFragment.newInstance("sholat")) })
                add(Feature(R.drawable.ic3d2_sedekah, "Sedekah") { act.push(SedekahFragment()) })
                add(Feature(R.drawable.ic3d2_kalender, "Kalender Hijriah") { act.push(KalenderFragment()) })
                add(Feature(R.drawable.ic3d2_radio, "Radio Murottal") { act.push(RadioFragment()) })
                add(Feature(R.drawable.ic3d3_asma, "Asmaul Husna") { act.push(AsmaFragment()) })
            }))
        }
}

class PanduanKategoriFragment : Fragment() {
    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View =
        moreScreen(inflater, container, "Kategori", "Al-Qur'an & Panduan",
            "Perpustakaan, panduan & murottal", R.drawable.ic3d3_panduan_kat) { box, act ->
            val ctx = requireContext()
            box.addView(ctx.featureGrid(listOf(
                Feature(R.drawable.ic3d2_quran, "Al-Qur'an") { act.push(QuranFragment()) },
                Feature(R.drawable.ic3d2_buku, "Semua Fitur") { act.push(LibraryFragment()) },
                Feature(R.drawable.ic3d2_radio, "Radio Murottal") { act.push(RadioFragment()) },
                Feature(R.drawable.ic3d3_bookmark, "Bookmark Ayat") { act.push(BookmarkFragment()) }
            )))
            box.addView(ctx.sectionHeader("Panduan Cepat"))
            listOf(
                "hadits" to "Hadits", "tajwid" to "Tajwid",
                "wudhu" to "Panduan Wudhu", "panduan-sholat" to "Panduan Sholat"
            ).forEachIndexed { i, (key, judul) ->
                if (i > 0) box.addView(ctx.hairline())
                box.addView(ctx.listRow(null, judul, "Baca panduan lengkap") {
                    if (key == "hadits") act.push(HaditsFragment()) else act.push(GuideFragment.newInstance(key))
                })
            }
        }
}

class ZakatFragment : Fragment() {
    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        val view = inflater.inflate(R.layout.fragment_more, container, false)
        val root = view.findViewById<LinearLayout>(R.id.root)
        val ctx = requireContext()
        root.addView(ctx.sceneHeader(
            R.drawable.scene_mosque, "Kalkulator", "Kalkulator Zakat",
            "Mal, profesi & fitrah — hasil langsung", heightDp = 272,
            pillEyebrow = true, overlayRes = R.drawable.zakat_bag,
            topBar = ctx.backBar("LAINNYA", { parentFragmentManager.popBackStack() })
        ))
        fun num(e: my.id.nurqalam.app.presentation.components.NoorTextField) = e.digits()
        var mode = 0
        val harta = ctx.inputField("Rp 0", number = true, pill = true)
        val gaji = ctx.inputField("Rp 0", number = true, pill = true)
        val emas = ctx.inputField("Rp 0", number = true, pill = true)
        val jiwa = ctx.inputField("0 jiwa", number = true, pill = true)
        val beras = ctx.inputField("Rp 0", number = true, pill = true)
        val fields = listOf(harta, gaji, emas, jiwa, beras)
        fields.forEach { it.layoutParams = LinearLayout.LayoutParams(ctx.dp(132), -2) }

        // Kartu hasil
        val hasilJudul = TextView(ctx).apply {
            text = "Zakat 2,5%"; textSize = 16f
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            setTextColor(ctx.color(R.color.text))
        }
        val hasilNominal = TextView(ctx).apply {
            text = "Rp 0"; textSize = 34f; fontFeatureSettings = "tnum"
            includeFontPadding = false
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            setTextColor(ctx.color(R.color.accent))
        }
        val hasilInfo = TextView(ctx).apply {
            text = "Silakan isi data di atas untuk melihat hasil perhitungan zakat."
            textSize = 13f; setLineSpacing(0f, 1.32f)
            setTextColor(ctx.color(R.color.text))
            layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
        }
        fun hitung() {
            val hargaEmas = num(emas); val nisab = 85 * hargaEmas
            when (mode) {
                0 -> {
                    hasilJudul.text = "Zakat 2,5%"
                    hasilNominal.text = rupiah(Zakat.mal(num(harta), hargaEmas))
                    hasilInfo.text = when {
                        hargaEmas <= 0L -> "Isi harga emas per gram untuk melihat nisab (85 gram emas)."
                        num(harta) >= nisab -> "Wajib zakat: harta mencapai nisab ${rupiah(nisab)} dan tersimpan satu tahun (haul)."
                        else -> "Belum wajib: harta belum mencapai nisab ${rupiah(nisab)}."
                    }
                }
                1 -> {
                    hasilJudul.text = "Zakat 2,5% / bulan"
                    hasilNominal.text = rupiah(Zakat.profesi(num(gaji), hargaEmas))
                    hasilInfo.text = when {
                        hargaEmas <= 0L -> "Isi harga emas per gram untuk melihat nisab bulanan."
                        num(gaji) >= nisab / 12 -> "Wajib zakat profesi. Setahun ${rupiah(Zakat.profesi(num(gaji), hargaEmas) * 12)}."
                        else -> "Belum wajib: penghasilan belum mencapai nisab bulanan ${rupiah(nisab / 12)}."
                    }
                }
                else -> {
                    hasilJudul.text = "Zakat Fitrah"
                    hasilNominal.text = rupiah(Zakat.fitrah(num(jiwa).toInt(), num(beras)))
                    hasilInfo.text = "${num(jiwa)} jiwa • takaran 2,5 kg beras/jiwa • dibayar sebelum sholat Idulfitri."
                }
            }
        }
        // Segmented tab 3D berikon
        root.addView(my.id.nurqalam.app.presentation.components.NoorSegmented(
            ctx, listOf("Mal", "Profesi", "Fitrah"),
            icons = listOf(R.drawable.ic_gold_bag, R.drawable.ic_gold_briefcase,
                R.drawable.ic_gold_wheat)
        ) { i -> mode = i; tampilZakat() })
        // Kartu input
        val form = ctx.card().ornamentEdges(0.55f)
        fun baris(icon: Int, label: String,
                  field: my.id.nurqalam.app.presentation.components.NoorTextField) =
            LinearLayout(ctx).apply {
                orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                layoutParams = LinearLayout.LayoutParams(-1, -2).apply {
                    bottomMargin = ctx.dp(14)
                }
                addView(android.widget.FrameLayout(ctx).apply {
                    setBackgroundResource(R.drawable.bg_glass_circle)
                    layoutParams = LinearLayout.LayoutParams(ctx.dp(52), ctx.dp(52))
                        .apply { rightMargin = ctx.dp(13) }
                    addView(ImageView(ctx).apply {
                        setImageResource(icon)
                        setColorFilter(ctx.color(R.color.accent))
                        layoutParams = android.widget.FrameLayout.LayoutParams(
                            ctx.dp(27), ctx.dp(27), Gravity.CENTER)
                    })
                })
                addView(TextView(ctx).apply {
                    text = label; textSize = 14.5f; setLineSpacing(0f, 1.3f)
                    setTextColor(ctx.color(R.color.text))
                    layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
                        .apply { rightMargin = ctx.dp(10) }
                })
                addView(field)
            }
        val rows = listOf(
            baris(R.drawable.ic_gold_coins, "Total harta tersimpan\n(1 tahun)", harta),
            baris(R.drawable.ic_gold_briefcase, "Penghasilan\nper bulan", gaji),
            baris(R.drawable.ic_gold_scale, "Harga emas\nper gram hari ini", emas),
            baris(R.drawable.ic_gold_wheat, "Jumlah jiwa\nyang ditanggung", jiwa),
            baris(R.drawable.ic_gold_coins, "Harga beras\nper kg", beras)
        )
        rows.forEach { form.addView(it) }
        form.addView(LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER
            isClickable = true; isFocusable = true; pressScale()
            contentDescription = "Hitung Zakat"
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
            addView(ImageView(ctx).apply {
                setImageResource(R.drawable.ic_gold_calculator)
                setColorFilter(NoorTheme.current.onAccent)
                layoutParams = LinearLayout.LayoutParams(ctx.dp(23), ctx.dp(23))
                    .apply { rightMargin = ctx.dp(10) }
            })
            addView(TextView(ctx).apply {
                text = "Hitung Zakat"; textSize = 16f
                typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
                setTextColor(NoorTheme.current.onAccent)
            })
            setOnClickListener { hitung() }
        })
        root.addView(form)
        // Kartu hasil perhitungan
        val hasil = ctx.card().ornamentEdges(0.55f).silhouetteFoot(58, 0.5f)
        hasil.addView(LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            addView(RosetteView(ctx).apply {
                layoutParams = LinearLayout.LayoutParams(ctx.dp(26), ctx.dp(26))
                    .apply { rightMargin = ctx.dp(11) }
            })
            addView(TextView(ctx).apply {
                text = "Hasil Perhitungan"; textSize = 18f
                typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
                setTextColor(ctx.color(R.color.accent))
            })
            addView(View(ctx).apply {
                background = android.graphics.drawable.GradientDrawable(
                    android.graphics.drawable.GradientDrawable.Orientation.LEFT_RIGHT,
                    intArrayOf(NoorTheme.withAlpha(NoorTheme.current.accent, 0x99), 0x00000000))
                layoutParams = LinearLayout.LayoutParams(0, maxOf(1, ctx.dp(1)), 1f)
                    .apply { leftMargin = ctx.dp(14) }
            })
        })
        hasil.addView(LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            background = android.graphics.drawable.GradientDrawable(
                android.graphics.drawable.GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(NoorTheme.withAlpha(NoorTheme.current.surface2, 0xCC), NoorTheme.withAlpha(NoorTheme.current.surface, 0x99))
            ).apply {
                cornerRadius = ctx.dp(20).toFloat()
                setStroke(maxOf(1, ctx.dp(1)), NoorTheme.withAlpha(NoorTheme.current.accent, 0x66))
            }
            setPadding(ctx.dp(18), ctx.dp(16), ctx.dp(18), ctx.dp(16))
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply {
                topMargin = ctx.dp(14); bottomMargin = ctx.dp(12)
            }
            addView(ImageView(ctx).apply {
                setImageResource(R.drawable.ic_gold_hand)
                setColorFilter(ctx.color(R.color.accent))
                layoutParams = LinearLayout.LayoutParams(ctx.dp(58), ctx.dp(58))
                    .apply { rightMargin = ctx.dp(16) }
            })
            addView(View(ctx).apply {
                setBackgroundColor(NoorTheme.withAlpha(NoorTheme.current.accent, 0x66))
                layoutParams = LinearLayout.LayoutParams(maxOf(1, ctx.dp(1)), ctx.dp(56))
                    .apply { rightMargin = ctx.dp(16) }
            })
            addView(LinearLayout(ctx).apply {
                orientation = LinearLayout.VERTICAL
                addView(hasilJudul); addView(hasilNominal)
            })
        })
        hasil.addView(LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            background = android.graphics.drawable.GradientDrawable(
                android.graphics.drawable.GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(NoorTheme.withAlpha(NoorTheme.current.surface2, 0xCC), NoorTheme.withAlpha(NoorTheme.current.surface, 0x99))
            ).apply {
                cornerRadius = ctx.dp(999).toFloat()
                setStroke(maxOf(1, ctx.dp(1)), NoorTheme.withAlpha(NoorTheme.current.accent, 0x4D))
            }
            setPadding(ctx.dp(16), ctx.dp(12), ctx.dp(16), ctx.dp(12))
            layoutParams = LinearLayout.LayoutParams(-1, -2)
                .apply { bottomMargin = ctx.dp(34) }
            addView(ImageView(ctx).apply {
                setImageResource(R.drawable.ic_gold_check_circle)
                setColorFilter(ctx.color(R.color.accent))
                layoutParams = LinearLayout.LayoutParams(ctx.dp(26), ctx.dp(26))
                    .apply { rightMargin = ctx.dp(12) }
            })
            addView(hasilInfo)
        })
        root.addView(hasil)
        fields.forEach { f -> f.onTextChanged = { hitung() } }
        tampilZakat = {
            val vis = when (mode) {
                0 -> listOf(0, 2); 1 -> listOf(1, 2); else -> listOf(3, 4)
            }
            rows.forEachIndexed { i, r ->
                r.visibility = if (i in vis) View.VISIBLE else View.GONE
            }
            hitung()
        }
        tampilZakat()
        return view
    }
    private var tampilZakat: () -> Unit = {}
}

class DoaFragment : Fragment() {
    private var rerenderDoa: () -> Unit = {}
    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        return moreScreen(inflater, container, "Doa", "Doa Harian",
            "Arab, latin & arti per kategori", R.drawable.ic3d2_doa,
            onAa = {
                ReadingSettings.showSheet(requireContext(), "doa") {
                    rerenderDoa()
                }
            }) { box, act ->
            val ctx = requireContext()
            val search = my.id.nurqalam.app.presentation.components.NoorSearchField(ctx, "Cari doa…")
            box.addView(search)
            val chipBox = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
            box.addView(chipBox)
            var gridMode = ctx.viewModeGrid("doa")
            val list = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
            box.addView(NoorViewModeToggle(ctx, "doa") { g ->
                gridMode = g; rerenderDoa(); list.animateLayoutSwap()
            })
            box.addView(list)
            repeat(4) { list.addView(ctx.skeleton(110)) }
            act.loading(true)
            var kat = "Semua"; var cari = ""; var tampil = 20
            var debounce: Job? = null
            lifecycleScope.launch {
                try {
                    val semua = withContext(Dispatchers.IO) { Content.doa(ctx) }
                    val indeks = Content.doaIndex
                    val kategori = listOf("Semua") + semua.map { it.kategori }.distinct()
                    var generasi = 0
                    var renderedKey = ""; var renderedCount = 0
                    var renderedLastKat = ""; var moreBtn: View? = null
                    fun render() {
                        val gen = ++generasi
                        lifecycleScope.launch {
                            val hasil = withContext(Dispatchers.Default) {
                                val q = cari.trim().lowercase()
                                semua.indices.filter { i ->
                                    (kat == "Semua" || semua[i].kategori == kat) &&
                                        (q.isBlank() || indeks.getOrElse(i) { "" }.contains(q))
                                }.map { semua[it] }
                            }
                            if (gen != generasi || !isAdded) return@launch
                            val rKey = "$kat|${cari.trim().lowercase()}|$gridMode"
                            val appendOnly = rKey == renderedKey &&
                                tampil > renderedCount && renderedCount > 0
                            if (!appendOnly) { list.clear(); renderedCount = 0; renderedLastKat = "" }
                            else moreBtn?.let { list.removeView(it) }
                            if (hasil.isEmpty()) {
                                list.addView(ctx.sub("Tidak ada doa yang cocok."))
                                return@launch
                            }
                            var lastKat = if (appendOnly) renderedLastKat else ""
                            var pendingCards = mutableListOf<View>()
                            fun flushCards() {
                                if (pendingCards.isEmpty()) return
                                if (gridMode) list.addGridRows(pendingCards, 2)
                                else pendingCards.forEach { list.addView(it) }
                                pendingCards = mutableListOf()
                            }
                            for ((idx, doa) in hasil.subList(renderedCount, minOf(tampil, hasil.size)).withIndex()) {
                                if (gen != generasi || !isAdded) return@launch
                                if (doa.kategori != lastKat) {
                                    flushCards()
                                    lastKat = doa.kategori
                                    list.addView(ctx.sectionHeader(
                                        lastKat,
                                        "${hasil.count { it.kategori == lastKat }} doa"))
                                }
                                val card = ctx.card().apply {
                                    isClickable = true; pressScale()
                                    setOnClickListener {
                                        act.pushShared(
                                            ContentDetailFragment.newInstance(
                                                doa.judul, doa.arab,
                                                listOf(doa.latin, doa.arti)
                                                    .filter { it.isNotBlank() }
                                                    .joinToString("\n\n"),
                                                doa.kategori),
                                            this, "content_detail")
                                    }
                                }
                                card.addView(ctx.title(doa.judul, 17f))
                                card.addView(ctx.arabText(doa.arab, 26f))
                                card.addView(ctx.ornament())
                                if (ReadingSettings.showLatin(ctx))
                                    card.addView(TextView(ctx).apply {
                                        text = normalizeContentText(doa.latin)
                                        textSize = ReadingSettings.scaledLatin(ctx, 14f)
                                        setLineSpacing(0f, ReadingSettings.lineHeight(ctx))
                                        typeface = Typeface.create("sans-serif", Typeface.ITALIC)
                                        setTextColor(ctx.color(R.color.accent))
                                    })
                                if (ReadingSettings.showArti(ctx))
                                    card.addView(TextView(ctx).apply {
                                        text = normalizeContentText(doa.arti)
                                        textSize = ReadingSettings.scaledArti(ctx, 14f)
                                        setLineSpacing(0f, ReadingSettings.lineHeight(ctx))
                                        setTextColor(ctx.color(R.color.muted))
                                        layoutParams = LinearLayout.LayoutParams(-1, -2)
                                            .apply { topMargin = ctx.dp(6) }
                                    })
                                pendingCards += card
                                if (idx % 5 == 4) delay(16)
                            }
                            flushCards()
                            renderedKey = rKey
                            renderedCount = minOf(tampil, hasil.size)
                            renderedLastKat = lastKat
                            if (hasil.size > tampil) {
                                moreBtn = ctx.tonalButton(
                                    "Tampilkan Lagi (${hasil.size - tampil} tersisa)"
                                ) { tampil += 20; render() }
                                list.addView(moreBtn)
                            } else moreBtn = null
                        }
                    }
                    rerenderDoa = { render() }
                    chipBox.addView(ctx.chipRow(kategori) { i ->
                        kat = kategori[i]; tampil = 20; render()
                    })
                    search.onTextChanged = { teks ->
                        cari = teks; tampil = 20
                        debounce?.cancel()
                        debounce = lifecycleScope.launch {
                            delay(220)
                            if (isAdded) render()
                        }
                    }
                    render()
                } catch (e: Exception) {
                    list.clear()
                    list.addView(ctx.sub("Doa belum bisa dimuat. Coba lagi."))
                } finally { act.loading(false) }
            }
        }
    }
}

class TentangFragment : Fragment() {
    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View =
        moreScreen(inflater, container, "Nezha Valkyrie Soft", "Tentang & Pembaruan",
            "Versi ${BuildConfig.VERSION_NAME}", R.drawable.ic3d3_tentang) { box, act ->
            val ctx = requireContext()
            val about = ctx.card()
            about.addView(ctx.row("Organisasi", "Nezha Valkyrie Soft"))
            about.addView(ctx.hairline())
            about.addView(ctx.row("Versi", BuildConfig.VERSION_NAME))
            about.addView(ctx.hairline())
            about.addView(ctx.row("Jadwal sholat", "Aladhan • Kemenag"))
            about.addView(ctx.hairline())
            about.addView(ctx.row("Data Qur'an", "equran.id"))
            about.addView(ctx.hairline())
            about.addView(ctx.row("Murottal per ayat", "Al-Afasi"))
            about.addView(ctx.hairline())
            about.addView(ctx.row("Data hadits", "9 kitab"))
            about.addView(ctx.tonalButton("Halaman Developer") {
                act.push(DeveloperFragment())
            }.apply {
                layoutParams = LinearLayout.LayoutParams(-1, ctx.dp(52))
                    .apply { topMargin = ctx.dp(14) }
            })
            about.addView(ctx.primaryButton("Cek Pembaruan") {
                Updater.check(act, manual = true)
            }.apply {
                layoutParams = LinearLayout.LayoutParams(-1, ctx.dp(52))
                    .apply { topMargin = ctx.dp(8); bottomMargin = 0 }
            })
            box.addView(about)
        }
}

class DeveloperFragment : Fragment() {
    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View =
        moreScreen(inflater, container, "Nezha Valkyrie Soft", "Developer",
            "Tim NurQalam", R.drawable.ic3d3_tentang) { box, act ->
            val ctx = requireContext()
            fun orang(foto: Int, nama: String, peran: String, fokusY: Float = 0.5f): View {
                val card = ctx.card()
                card.orientation = LinearLayout.HORIZONTAL
                card.gravity = Gravity.CENTER_VERTICAL
                card.addView(ImageView(ctx).apply {
                    setImageResource(foto)
                    // Object-fit cover dengan titik fokus wajah:
                    // geser crop vertikal agar wajah pas di tengah frame.
                    scaleType = ImageView.ScaleType.MATRIX
                    post {
                        val d = drawable ?: return@post
                        val scale = maxOf(
                            width.toFloat() / d.intrinsicWidth,
                            height.toFloat() / d.intrinsicHeight
                        )
                        val dx = (width - d.intrinsicWidth * scale) / 2f
                        val dy = height / 2f -
                            d.intrinsicHeight * scale * fokusY
                        imageMatrix = android.graphics.Matrix().apply {
                            setScale(scale, scale); postTranslate(dx, dy)
                        }
                    }
                    contentDescription = nama
                    layoutParams = LinearLayout.LayoutParams(ctx.dp(84), ctx.dp(84))
                        .apply { rightMargin = ctx.dp(14) }
                    clipToOutline = true
                    outlineProvider = object : android.view.ViewOutlineProvider() {
                        override fun getOutline(
                            view: View, outline: android.graphics.Outline
                        ) {
                            outline.setRoundRect(
                                0, 0, view.width, view.height, ctx.dp(20).toFloat())
                        }
                    }
                })
                card.addView(LinearLayout(ctx).apply {
                    orientation = LinearLayout.VERTICAL
                    layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
                    addView(TextView(ctx).apply {
                        text = nama; textSize = 19f
                        typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                        setTextColor(ctx.color(R.color.text))
                    })
                    addView(TextView(ctx).apply {
                        text = peran; textSize = 14f
                        setTextColor(ctx.color(R.color.accent))
                        layoutParams = LinearLayout.LayoutParams(-1, -2)
                            .apply { topMargin = ctx.dp(3) }
                    })
                })
                card.riseIn()
                return card
            }
            val hero = ctx.heroCard()
            hero.addView(ctx.eyebrow("Organisasi"))
            hero.addView(TextView(ctx).apply {
                text = "Nezha Valkyrie Soft"; textSize = 24f
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                setTextColor(ctx.color(R.color.text))
            })
            hero.addView(TextView(ctx).apply {
                text = "Menyediakan aplikasi gratis dan berbayar untuk kebutuhan orang lain. NurQalam dibuat dan dirawat oleh tim kecil di bawah ini."
                textSize = 14f; setLineSpacing(0f, 1.35f)
                setTextColor(ctx.color(R.color.muted))
                layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = ctx.dp(6) }
            })
            hero.riseIn()
            box.addView(hero)
            box.addView(ctx.sectionHeader("Tim NurQalam", "3 orang"))
            box.addView(orang(
                R.drawable.foto_dadan, "Dadan Hidayat", "Developer & Maintainer"))
            box.addView(orang(
                R.drawable.foto_nabila, "Nabila Putri Auliya", "UI/UX Designer"))
            box.addView(orang(
                R.drawable.foto_hendry, "Hendry Ramadhan", "Visual Designer", fokusY = 0.16f))

            box.addView(ctx.sectionHeader("Donasi"))
            val donasi = ctx.card()
            fun salin(label: String, nomor: String) {
                val cm = ctx.getSystemService(
                    android.content.ClipboardManager::class.java)
                cm.setPrimaryClip(android.content.ClipData.newPlainText(label, nomor))
                box.snack("$label tersalin: $nomor")
            }
            listOf(
                "Dana" to "08155292003",
                "GoPay" to "08155292003",
                "BRI" to "-",
                "BCA" to "-",
                "Jago" to "-"
            ).forEachIndexed { i, (label, nomor) ->
                if (i > 0) donasi.addView(ctx.hairline())
                donasi.addView(ctx.listRow(null, label, nomor) {
                    if (nomor != "-") salin(label, nomor)
                })
            }
            box.addView(donasi)
            box.addView(TextView(ctx).apply {
                text = "Nezha Valkyrie Soft"
                textSize = 13f; gravity = Gravity.CENTER
                setTextColor(ctx.color(R.color.muted))
                layoutParams = LinearLayout.LayoutParams(-1, -2)
                    .apply { topMargin = ctx.dp(16) }
            })
        }
}
