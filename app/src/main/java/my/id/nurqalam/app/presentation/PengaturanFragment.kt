package my.id.nurqalam.app.presentation

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Typeface
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import my.id.nurqalam.app.BuildConfig
import my.id.nurqalam.app.R
import my.id.nurqalam.app.data.AdhanScheduler
import my.id.nurqalam.app.data.Repository
import my.id.nurqalam.app.data.workManagerOrInit
import my.id.nurqalam.app.data.workManagerOrNull
import my.id.nurqalam.app.data.SahurAlarm
import my.id.nurqalam.app.data.Updater
import my.id.nurqalam.app.domain.RamadhanLock
import my.id.nurqalam.app.presentation.components.NoorDownloadStatus
import my.id.nurqalam.app.presentation.components.noorBg
import my.id.nurqalam.app.presentation.components.NoorSheet
import my.id.nurqalam.app.presentation.components.NoorProgress
import my.id.nurqalam.app.presentation.components.NoorSwitch
import my.id.nurqalam.app.presentation.components.formatBytes

// ── Pengaturan lengkap (Lainnya > Pengaturan) ────────────────────────────
// Ramadhan otomatis kalender, notifikasi, lokasi, konten offline, data,
// aplikasi. Semua sakelar tersambung ke perilaku nyata, bukan pajangan.

class PengaturanFragment : Fragment() {
    private var safSlot = "biasa"
    private var safDone: (() -> Unit)? = null
    private val safLauncher = registerForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            val ctx = requireContext()
            val nama = try {
                ctx.contentResolver.query(uri, null, null, null, null)?.use { c ->
                    val i = c.getColumnIndex(
                        android.provider.OpenableColumns.DISPLAY_NAME)
                    if (c.moveToFirst() && i >= 0) c.getString(i) else null
                }
            } catch (_: Exception) { null } ?: "File saya"
            lifecycleScope.launch {
                try {
                    withContext(Dispatchers.IO) {
                        Repository(ctx).saveCustomAdhan(safSlot, uri, nama)
                    }
                    view?.snack("Adzan diganti: $nama")
                } catch (e: Exception) {
                    view?.snack("Gagal: ${e.message}")
                }
                safDone?.invoke()
            }
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View {
        val view = inflater.inflate(R.layout.fragment_more, container, false)
        val root = view.findViewById<LinearLayout>(R.id.root)
        val ctx = requireContext(); val act = requireActivity() as MainActivity
        val repo = Repository(ctx)

        root.addView(ctx.backBar("Lainnya",
            { parentFragmentManager.popBackStack() }) {
            ReadingSettings.showSheet(ctx, "semua fitur") {
                root.snack("Pengaturan visual Arab diterapkan global")
            }
        })
        root.addView(ctx.pageHeader(
            "NurQalam", "Pengaturan",
            null,
            R.drawable.ic3d3_pengaturan
        ))

        fun switchRow(
            judul: String, desc: String, checked: Boolean,
            onChange: (Boolean) -> Unit
        ) = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            setPadding(0, ctx.dp(12), 0, ctx.dp(12))
            addView(LinearLayout(ctx).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
                addView(TextView(ctx).apply {
                    text = judul; textSize = 16f
                    typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                    setTextColor(ctx.color(R.color.text))
                })
                addView(TextView(ctx).apply {
                    text = desc; textSize = 13f; setLineSpacing(0f, 1.32f)
                    setTextColor(ctx.color(R.color.muted))
                    layoutParams = LinearLayout.LayoutParams(-1, -2).apply {
                        topMargin = ctx.dp(2); rightMargin = ctx.dp(12)
                    }
                })
            })
            addView(NoorSwitch(ctx, checked = checked) { onChange(it) })
        }

        fun confirm(judul: String, pesan: String, aksi: String, onYes: () -> Unit) {
            NoorSheet(ctx, judul, pesan)
                .primary(aksi) { onYes() }
                .tonal("Batal")
                .show()
        }

        // ── Tema / color scheme ─────────────────────────────────────
        root.addView(ctx.sectionHeader("Tema Aplikasi",
            "Pilih warna, langsung berlaku ke seluruh aplikasi"))
        val temaCard = ctx.card()
        NoorTheme.palettes.chunked(2).forEach { rowPalettes ->
            temaCard.addView(LinearLayout(ctx).apply {
                orientation = LinearLayout.HORIZONTAL
                layoutParams = LinearLayout.LayoutParams(-1, -2).apply {
                    bottomMargin = ctx.dp(10)
                }
                rowPalettes.forEach { pal ->
                    val aktif = pal.id == NoorTheme.current.id
                    addView(LinearLayout(ctx).apply {
                        orientation = LinearLayout.VERTICAL
                        isClickable = true; isFocusable = true; pressScale()
                        contentDescription = "Tema ${pal.name}"
                        background = android.graphics.drawable.GradientDrawable(
                            android.graphics.drawable.GradientDrawable.Orientation.TOP_BOTTOM,
                            intArrayOf(pal.surface2, pal.surface, pal.bg)
                        ).apply {
                            cornerRadius = ctx.dp(18).toFloat()
                            setStroke(ctx.dp(if (aktif) 2 else 1),
                                if (aktif) pal.accent else pal.hairline)
                        }
                        setPadding(ctx.dp(14), ctx.dp(14), ctx.dp(14), ctx.dp(14))
                        layoutParams = LinearLayout.LayoutParams(0, -2, 1f).apply {
                            rightMargin = ctx.dp(6); leftMargin = ctx.dp(6)
                        }
                        addView(LinearLayout(ctx).apply {
                            orientation = LinearLayout.HORIZONTAL
                            listOf(pal.bg, pal.surface2, pal.accent, pal.text)
                                .forEach { c ->
                                    addView(View(ctx).apply {
                                        background =
                                            android.graphics.drawable.GradientDrawable()
                                                .apply {
                                                    shape = android.graphics.drawable
                                                        .GradientDrawable.OVAL
                                                    setColor(c)
                                                    setStroke(maxOf(1, ctx.dp(1)),
                                                        pal.hairline)
                                                }
                                        layoutParams = LinearLayout.LayoutParams(
                                            ctx.dp(22), ctx.dp(22)).apply {
                                            rightMargin = ctx.dp(6)
                                        }
                                    })
                                }
                        })
                        addView(TextView(ctx).apply {
                            text = pal.name + if (aktif) "  ✓" else ""
                            textSize = 15f
                            typeface = Typeface.create(
                                "sans-serif-medium", Typeface.NORMAL)
                            setTextColor(pal.text)
                            layoutParams = LinearLayout.LayoutParams(-1, -2)
                                .apply { topMargin = ctx.dp(10) }
                        })
                        addView(TextView(ctx).apply {
                            text = pal.desc; textSize = 12f
                            setTextColor(pal.muted)
                        })
                        setOnClickListener {
                            if (pal.id != NoorTheme.current.id) {
                                NoorTheme.save(ctx, pal)
                                act.recreate()
                            }
                        }
                    })
                }
                if (rowPalettes.size == 1) addView(View(ctx).apply {
                    layoutParams = LinearLayout.LayoutParams(0, 1, 1f)
                })
            })
        }
        root.addView(temaCard)

        // ── Visual teks Arab global ──────────────────────────────────────
        root.addView(ctx.sectionHeader("Visual Teks Arab"))
        val visualCard = ctx.card()
        visualCard.addView(ctx.sub(
            "Satu pengaturan untuk Qur'an, doa, hadits, dzikir, panduan, " +
                "Asmaul Husna, hijaiyah, tafsir, dan bookmark."))
        root.addView(visualCard)

        // ── Ramadhan otomatis ────────────────────────────────────────────
        val hijri = RamadhanLock.hijri()
        val bulan = listOf(
            "Muharram", "Safar", "Rabiulawal", "Rabiulakhir", "Jumadilawal",
            "Jumadilakhir", "Rajab", "Syakban", "Ramadhan", "Syawal",
            "Zulkaidah", "Zulhijah"
        )[hijri.second - 1]
        root.addView(ctx.sectionHeader("Ramadhan Otomatis"))
        val ramadhanCard = ctx.card()
        ramadhanCard.addView(ctx.row(
            "Hari ini", "${hijri.third} $bulan ${hijri.first} H"
        ))
        ramadhanCard.addView(ctx.hairline())
        ramadhanCard.addView(ctx.row(
            "Status",
            when {
                RamadhanLock.isRamadhan() ->
                    "Ramadhan hari ke-${RamadhanLock.ramadhanDay()} — fitur tampil"
                repo.ramadhanTrial() -> "Uji coba tes — fitur tampil sementara"
                else -> "Belum Ramadhan — fitur Ramadhan disembunyikan"
            }
        ))
        ramadhanCard.addView(ctx.hairline())
        ramadhanCard.addView(switchRow(
            "Uji Coba Ramadhan (tes)",
            "Hanya untuk tes. Default mati: fitur Ramadhan muncul " +
                "otomatis saat 1 Ramadhan sesuai kalender Hijriah, " +
                "hilang lagi sesudahnya.",
            repo.ramadhanTrial()
        ) { v ->
            repo.setRamadhanTrial(v)
            act.recreate() // menu bawah & semua menu Ramadhan menyesuaikan
        })
        root.addView(ramadhanCard)

        // ── Notifikasi & alarm ───────────────────────────────────────────
        root.addView(ctx.sectionHeader("Notifikasi & Alarm"))
        val notifCard = ctx.card()
        notifCard.addView(switchRow(
            "Notifikasi Adzan",
            "Pengingat 5 waktu sholat sesuai jadwal Kemenag.",
            repo.boolGet("notif_adzan", true)
        ) { v ->
            repo.boolSet("notif_adzan", v)
            if (!v) AdhanScheduler.cancel(ctx)
            root.snack(
                if (v) "Notifikasi adzan aktif, dijadwalkan dari beranda"
                else "Notifikasi adzan mati"
            )
        })
        if (repo.ramadhanVisible()) {
            notifCard.addView(ctx.hairline())
            notifCard.addView(switchRow(
                "Alarm Sahur",
                "Berbunyi 30 menit sebelum imsak.",
                repo.trackerGet("alarm_sahur")
            ) { v ->
                repo.trackerSet("alarm_sahur", v)
                if (!v) SahurAlarm.schedule(ctx, "04:30", false)
                root.snack(
                    if (v) "Alarm sahur aktif, diatur dari beranda"
                    else "Alarm sahur mati"
                )
            })
        }
        notifCard.addView(ctx.hairline())
        val izinNotif = Build.VERSION.SDK_INT < 33 ||
            ContextCompat.checkSelfPermission(
                ctx, Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        notifCard.addView(ctx.row(
            "Izin notifikasi", if (izinNotif) "Diizinkan" else "Belum diizinkan"
        ))
        if (!izinNotif) notifCard.addView(ctx.tonalButton("Buka Pengaturan Izin") {
            startActivity(
                Intent(
                    Settings.ACTION_APP_NOTIFICATION_SETTINGS
                ).putExtra(Settings.EXTRA_APP_PACKAGE, ctx.packageName)
            )
        })
        // ── Picker suara adzan: biasa & Subuh terpisah ───────────────────
        notifCard.addView(ctx.hairline())
        val adzanStatus = TextView(ctx).apply {
            textSize = 14f; setLineSpacing(0f, 1.38f)
            setTextColor(ctx.color(R.color.muted))
            setPadding(0, ctx.dp(10), 0, ctx.dp(4))
        }
        fun refreshAdzan() {
            adzanStatus.text =
                "Adzan: ${repo.adhanSelectedName("biasa")}\n" +
                "Adzan Subuh: ${repo.adhanSelectedName("subuh")}"
        }
        refreshAdzan()
        notifCard.addView(adzanStatus)
        var preview: android.media.MediaPlayer? = null
        fun stopPreview() { preview?.release(); preview = null }
        fun showPicker(slot: String) {
            val judul = if (slot == "subuh") "Suara Adzan Subuh" else "Suara Adzan"
            val sheet = NoorSheet(ctx, judul,
                if (slot == "subuh") "Ash-shalatu khairum minan naum"
                else "Dzuhur • Ashar • Maghrib • Isya")
            // Player pratinjau sticky premium ala Spotify: artwork kiri,
            // equalizer di atas artwork saat bunyi, judul + status/waktu,
            // restart + play putih kecil, progres emas bisa diketuk (seek).
            val playerBar = LinearLayout(ctx).apply {
                orientation = LinearLayout.VERTICAL
                background = android.graphics.drawable.GradientDrawable(
                    android.graphics.drawable.GradientDrawable.Orientation.LEFT_RIGHT,
                    intArrayOf(ctx.color(R.color.surface),
                        ctx.color(R.color.surface2))
                ).apply {
                    cornerRadius = ctx.dp(16).toFloat()
                    setStroke(ctx.dp(1), ctx.color(R.color.hairline))
                }
                elevation = ctx.dp(6).toFloat()
                setPadding(ctx.dp(10), ctx.dp(10), ctx.dp(10), ctx.dp(10))
                layoutParams = LinearLayout.LayoutParams(-1, -2)
                    .apply { bottomMargin = ctx.dp(14) }
                alpha = 0f; translationY = ctx.dp(14).toFloat()
                animate().alpha(1f).translationY(0f).setDuration(380)
                    .setInterpolator(android.view.animation.DecelerateInterpolator())
                    .start()
            }
            val eqBars = mutableListOf<View>()
            val playerTitle = TextView(ctx).apply {
                text = repo.adhanSelectedName(slot)
                textSize = 14.5f; maxLines = 1
                ellipsize = android.text.TextUtils.TruncateAt.END
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                setTextColor(ctx.color(R.color.text))
            }
            val playerSub = TextView(ctx).apply {
                text = if (slot == "subuh") "Adzan Subuh • pratinjau"
                    else "Adzan • pratinjau"
                textSize = 11.5f; maxLines = 1
                fontFeatureSettings = "tnum"
                ellipsize = android.text.TextUtils.TruncateAt.END
                setTextColor(ctx.color(R.color.muted))
                layoutParams = LinearLayout.LayoutParams(-1, -2)
                    .apply { topMargin = ctx.dp(2) }
            }
            fun fmtWaktu(ms: Int): String {
                val d = (ms / 1000).coerceAtLeast(0)
                return "%d:%02d".format(d / 60, d % 60)
            }
            val playIcon = ImageView(ctx).apply {
                setImageResource(R.drawable.ic_lucide_play)
                setColorFilter(ctx.color(R.color.on_pill))
                layoutParams = android.widget.FrameLayout.LayoutParams(
                    ctx.dp(20), ctx.dp(20), Gravity.CENTER)
            }
            var eqAnimators = listOf<android.animation.ObjectAnimator>()
            fun setEq(playing: Boolean) {
                eqAnimators.forEach { it.cancel() }; eqAnimators = emptyList()
                eqBars.forEachIndexed { i, bar ->
                    bar.animate().cancel()
                    if (playing) {
                        bar.pivotY = ctx.dp(14).toFloat()
                        eqAnimators += android.animation.ObjectAnimator
                            .ofFloat(bar, "scaleY", 0.25f, 1f, 0.4f, 0.85f, 0.25f)
                            .apply {
                                duration = 560L + i * 120L
                                repeatCount =
                                    android.animation.ValueAnimator.INFINITE
                                start()
                            }
                    } else bar.animate().scaleY(0.25f).setDuration(180).start()
                }
            }
            val playerProgress = NoorProgress(ctx, max = 1000).apply {
                layoutParams = LinearLayout.LayoutParams(-1, ctx.dp(3))
                    .apply { topMargin = ctx.dp(10) }
                isClickable = true
                contentDescription = "Geser posisi pratinjau adzan"
                setOnTouchListener { v, e ->
                    val mp = preview
                    if (mp != null && v.width > 0 &&
                        e.action == android.view.MotionEvent.ACTION_UP) {
                        runCatching {
                            val frac = (e.x / v.width).coerceIn(0f, 1f)
                            if (mp.duration > 0)
                                mp.seekTo((mp.duration * frac).toInt())
                            progress = (frac * 1000).toInt()
                        }
                        v.performClick()
                    }
                    true
                }
            }
            fun setPlayUi(playing: Boolean) {
                playIcon.animate().scaleX(0.7f).scaleY(0.7f)
                    .setDuration(90).withEndAction {
                        playIcon.setImageResource(
                            if (playing) R.drawable.ic_lucide_pause
                            else R.drawable.ic_lucide_play)
                        playIcon.animate().scaleX(1f).scaleY(1f)
                            .setDuration(160).start()
                    }.start()
                setEq(playing)
            }
            fun updatePlayIcon() = setPlayUi(preview?.isPlaying == true)
            fun onPreviewDone() {
                // Selesai: ikon wajib kembali play (bukan pause), eq berhenti.
                playerSub.text = "Selesai • ketuk play untuk dengar lagi"
                playerProgress.progress = 1000
                setPlayUi(false)
            }
            fun startPreview(file: java.io.File, nama: String) {
                stopPreview()
                playerTitle.text = nama
                playerSub.text = "Memuat pratinjau…"
                playerProgress.progress = 0
                preview = android.media.MediaPlayer().apply {
                    setDataSource(file.absolutePath)
                    setOnPreparedListener {
                        it.start()
                        playerSub.text = "Memutar • 0:00 / ${fmtWaktu(it.duration)}"
                        setPlayUi(true)
                    }
                    setOnCompletionListener { onPreviewDone() }
                    setOnErrorListener { _, _, _ ->
                        playerSub.text = "Pratinjau gagal, coba lagi"
                        setPlayUi(false); true
                    }
                    prepareAsync()
                }
            }
            playerBar.addView(LinearLayout(ctx).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                // Artwork + equalizer overlay
                addView(android.widget.FrameLayout(ctx).apply {
                    background = ctx.noorBg(R.color.surface2, 12, R.color.hairline)
                    clipToOutline = true
                    outlineProvider = object : android.view.ViewOutlineProvider() {
                        override fun getOutline(v: View,
                            o: android.graphics.Outline) =
                            o.setRoundRect(0, 0, v.width, v.height,
                                ctx.dp(12).toFloat())
                    }
                    layoutParams = LinearLayout.LayoutParams(ctx.dp(52), ctx.dp(52))
                        .apply { rightMargin = ctx.dp(12) }
                    addView(ImageView(ctx).apply {
                        setImageResource(R.drawable.ic3d2_masjid)
                        scaleType = ImageView.ScaleType.CENTER_CROP
                        layoutParams = android.widget.FrameLayout.LayoutParams(-1, -1)
                    })
                    addView(LinearLayout(ctx).apply {
                        orientation = LinearLayout.HORIZONTAL
                        gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
                        setPadding(0, 0, 0, ctx.dp(6))
                        background = android.graphics.drawable.GradientDrawable(
                            android.graphics.drawable.GradientDrawable.Orientation
                                .TOP_BOTTOM,
                            intArrayOf(0x00000000, 0x99000000.toInt()))
                        layoutParams = android.widget.FrameLayout.LayoutParams(
                            -1, ctx.dp(24), Gravity.BOTTOM)
                        repeat(4) {
                            val bar = View(ctx).apply {
                                background = ctx.noorBg(R.color.accent, 999)
                                scaleY = 0.25f
                                layoutParams = LinearLayout.LayoutParams(
                                    ctx.dp(3), ctx.dp(14)
                                ).apply { rightMargin = ctx.dp(3) }
                            }
                            eqBars += bar; addView(bar)
                        }
                    })
                })
                addView(LinearLayout(ctx).apply {
                    orientation = LinearLayout.VERTICAL
                    layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
                        .apply { rightMargin = ctx.dp(8) }
                    addView(playerTitle); addView(playerSub)
                })
                // Restart
                addView(android.widget.FrameLayout(ctx).apply {
                    isClickable = true; pressScale()
                    contentDescription = "Ulang pratinjau dari awal"
                    layoutParams = LinearLayout.LayoutParams(ctx.dp(38), ctx.dp(38))
                    addView(ImageView(ctx).apply {
                        setImageResource(R.drawable.ic_lucide_rotate_ccw)
                        setColorFilter(ctx.color(R.color.muted))
                        layoutParams = android.widget.FrameLayout.LayoutParams(
                            ctx.dp(19), ctx.dp(19), Gravity.CENTER)
                    })
                    setOnClickListener {
                        val mp = preview
                        if (mp != null) runCatching {
                            mp.seekTo(0); mp.start(); setPlayUi(true)
                        } else repo.adhanFile(slot)?.let {
                            startPreview(it, repo.adhanSelectedName(slot))
                        }
                    }
                })
                // Play/pause putih ala Spotify
                addView(android.widget.FrameLayout(ctx).apply {
                    background = ctx.noorBg(R.color.pill, 999)
                    elevation = ctx.dp(3).toFloat()
                    isClickable = true; pressScale()
                    contentDescription = "Putar atau jeda pratinjau adzan"
                    layoutParams = LinearLayout.LayoutParams(ctx.dp(44), ctx.dp(44))
                    addView(playIcon)
                    setOnClickListener {
                        val mp = preview
                        when {
                            mp == null -> repo.adhanFile(slot)?.let {
                                startPreview(it, repo.adhanSelectedName(slot))
                            } ?: run {
                                playerSub.text = "Pilih adzan di bawah dulu"
                            }
                            mp.isPlaying -> {
                                mp.pause(); setPlayUi(false)
                                runCatching {
                                    playerSub.text = "Dijeda • " +
                                        "${fmtWaktu(mp.currentPosition)} / " +
                                        fmtWaktu(mp.duration)
                                }
                            }
                            else -> { mp.start(); setPlayUi(true) }
                        }
                    }
                })
            })
            playerBar.addView(playerProgress)
            sheet.add(playerBar)
            // Progres player berjalan halus
            lifecycleScope.launch {
                while (isAdded) {
                    val mp = preview
                    if (mp != null) runCatching {
                        val dur = mp.duration
                        if (dur > 0) {
                            playerProgress.progress =
                                (mp.currentPosition * 1000 / dur).coerceIn(0, 1000)
                            if (mp.isPlaying) playerSub.text =
                                "Memutar • ${fmtWaktu(mp.currentPosition)} / " +
                                    fmtWaktu(dur)
                        }
                    }
                    kotlinx.coroutines.delay(200)
                }
            }
            val status = NoorDownloadStatus(ctx)
            status.visibility = View.GONE
            sheet.add(status)
            Repository.ADHAN_CATALOG
                .filter { it.subuh == (slot == "subuh") }
                .forEach { item ->
                    val terpilih = repo.adhanSelectedId(slot) == item.id
                    sheet.add(ctx.listRow(
                        null,
                        item.nama,
                        "Opus • ${item.kb} KB",
                        selected = terpilih
                    ) {
                        // Ketuk = pratinjau streaming, tahan? langsung pilih+unduh
                        stopPreview()
                        status.visibility = View.VISIBLE
                        status.reset("Mengunduh ${item.nama}…")
                        lifecycleScope.launch {
                            try {
                                withContext(Dispatchers.IO) {
                                    repo.downloadAdhan(slot, item) { pct ->
                                        act.runOnUiThread {
                                            status.showPercent(pct,
                                                "${item.kb * pct / 100} dari ${item.kb} KB",
                                                "Mengunduh ${item.nama}…")
                                        }
                                    }
                                }
                                status.success("${item.kb} KB terunduh",
                                    "${item.nama} terpasang")
                                refreshAdzan()
                                // Pratinjau file terpasang di player sticky
                                repo.adhanFile(slot)?.let { f ->
                                    startPreview(f, item.nama)
                                }
                            } catch (e: Exception) {
                                status.failure("Unduhan gagal. Periksa koneksi, lalu coba lagi.")
                            }
                        }
                    })
                }
            sheet.add(ctx.tonalButton("Pilih File Sendiri…") {
                stopPreview()
                safSlot = slot
                safDone = { refreshAdzan() }
                safLauncher.launch(arrayOf("audio/*"))
            })
            sheet.show()
        }
        notifCard.addView(ctx.tonalButton("Pilih Suara Adzan") { showPicker("biasa") })
        notifCard.addView(ctx.tonalButton("Pilih Suara Adzan Subuh") { showPicker("subuh") })
        root.addView(notifCard)

        // ── Lokasi & jadwal ──────────────────────────────────────────────
        root.addView(ctx.sectionHeader("Lokasi & Jadwal"))
        val lokasiCard = ctx.card()
        lokasiCard.addView(switchRow(
            "Pakai Lokasi GPS",
            "Jadwal sholat mengikuti lokasi kamu. Mati = tetap Sumedang.",
            repo.boolGet("pakai_gps", true)
        ) { v ->
            repo.boolSet("pakai_gps", v)
            root.snack(if (v) "GPS dipakai untuk jadwal" else "Lokasi tetap Sumedang")
        })
        lokasiCard.addView(ctx.hairline())
        lokasiCard.addView(ctx.row("Metode jadwal", "Kemenag RI (Aladhan 20)"))
        lokasiCard.addView(ctx.tonalButton("Hapus Cache Jadwal") {
            repo.clearPrayerCache()
            root.snack("Cache jadwal dihapus, dimuat ulang dari server")
        })
        root.addView(lokasiCard)

        // ── Konten offline ───────────────────────────────────────────────
        root.addView(ctx.sectionHeader("Konten Offline"))
        val kontenCard = ctx.card()
        // Baris status terstruktur: progres selalu terlihat sejak halaman
        // dibuka, bukan baru muncul setelah periksa konten.
        class KontenRow(val judul: String) {
            val persen = TextView(ctx).apply {
                textSize = 15f; fontFeatureSettings = "tnum"
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                setTextColor(ctx.color(R.color.accent))
            }
            val detail = TextView(ctx).apply {
                textSize = 12.5f; fontFeatureSettings = "tnum"
                setTextColor(ctx.color(R.color.muted))
            }
            val bar = NoorProgress(ctx, max = 1000).apply {
                layoutParams = LinearLayout.LayoutParams(-1, ctx.dp(6))
                    .apply { topMargin = ctx.dp(8) }
            }
            val view = LinearLayout(ctx).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(0, ctx.dp(10), 0, ctx.dp(10))
                addView(LinearLayout(ctx).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    addView(LinearLayout(ctx).apply {
                        orientation = LinearLayout.VERTICAL
                        layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
                        addView(TextView(ctx).apply {
                            text = judul; textSize = 15f
                            typeface = Typeface.create(
                                "sans-serif-medium", Typeface.NORMAL)
                            setTextColor(ctx.color(R.color.text))
                        })
                        addView(detail)
                    })
                    addView(persen)
                })
                addView(bar)
            }
            fun set(pct: Float, det: String) {
                val p = pct.coerceIn(0f, 100f)
                persen.text = if (p >= 100f) "100%"
                    else "%.1f%%".format(p).replace('.', ',')
                detail.text = det
                bar.progress = (p * 10).toInt().coerceAtLeast(
                    if (p > 0f) 4 else 0)
            }
            fun set(pct: Int, det: String) = set(pct.toFloat(), det)
        }
        val rowQuran = KontenRow("Teks Al-Qur'an")
        val rowHadits = KontenRow("Hadits 9 Kitab")
        val rowAudio = KontenRow("Audio Murottal")
        kontenCard.addView(rowQuran.view)
        kontenCard.addView(ctx.hairline())
        kontenCard.addView(rowHadits.view)
        kontenCard.addView(ctx.hairline())
        kontenCard.addView(rowAudio.view)
        fun refreshKonten() {
            rowQuran.set(
                if (repo.hasOfflineQuran()) 100 else 0,
                if (repo.hasOfflineQuran())
                    "114 surah • ${formatBytes(repo.quranSize())} • offline"
                else "Belum terunduh"
            )
            rowHadits.set(
                if (repo.hasOfflineHadith()) 100 else 0,
                if (repo.hasOfflineHadith()) "2.700 hadits • offline"
                else "Belum terunduh"
            )
            rowAudio.set(
                repo.audioCount() * 100f / 6236,
                "${repo.audioCount()} dari 6.236 ayat • " +
                    formatBytes(repo.audioCacheBytes())
            )
        }
        refreshKonten()
        val unduhStatus = NoorDownloadStatus(ctx)
        unduhStatus.visibility = View.GONE
        kontenCard.addView(unduhStatus)
        var downloading = false
        kontenCard.addView(ctx.primaryButton(
            if (repo.hasOfflineQuran()) "Periksa Konten" else "Unduh Konten Sekarang"
        ) {
            if (downloading) return@primaryButton
            downloading = true
            unduhStatus.visibility = View.VISIBLE
            unduhStatus.reset("Menghubungi server aset…")
            var lastPct = -1; var lastAt = 0L
            lifecycleScope.launch {
                try {
                    withContext(Dispatchers.IO) {
                        repo.downloadContent { done, total ->
                            val pct = if (total > 0) (done * 100 / total).toInt() else -1
                            val now = System.currentTimeMillis()
                            if (pct != lastPct || now - lastAt > 250 || done == total) {
                                lastPct = pct; lastAt = now
                                act.runOnUiThread {
                                    unduhStatus.showBytes(
                                        done, total, "Mengunduh teks Al-Qur'an…"
                                    )
                                }
                            }
                        }
                    }
                    unduhStatus.success(
                        "${formatBytes(repo.quranSize())} terunduh",
                        "114 surah • 6.236 ayat • offline"
                    )
                } catch (e: Exception) {
                    unduhStatus.failure(
                        "Unduhan gagal. Periksa koneksi, lalu coba lagi."
                    )
                } finally {
                    downloading = false
                    refreshKonten()
                }
            }
        })
        // Unduh audio background: eksplisit, ada Stop & Lanjut, progres terlihat
        val audioStatus = NoorDownloadStatus(ctx)
        audioStatus.visibility = View.GONE
        kontenCard.addView(audioStatus)
        lateinit var btnAudio: my.id.nurqalam.app.presentation.components.NoorButton
        lateinit var btnStopAudio: my.id.nurqalam.app.presentation.components.NoorButton
        val wmAudio = ctx.workManagerOrNull()
        fun audioBtnLabel() =
            if (repo.audioCount() >= 6236) "Audio Lengkap 6.236 Ayat"
            else if (repo.audioCount() > 0)
                "Lanjut Unduh Audio (${repo.audioCount()}/6.236)"
            else "Unduh Audio Semua (6.236 Ayat)"
        btnAudio = ctx.tonalButton(audioBtnLabel()) {
            if (repo.audioCount() >= 6236) return@tonalButton
            audioStatus.visibility = View.VISIBLE
            audioStatus.reset("Menyiapkan unduhan audio…")
            val request = androidx.work.OneTimeWorkRequestBuilder<
                my.id.nurqalam.app.data.AssetsWorker>()
                .setConstraints(
                    androidx.work.Constraints.Builder()
                        .setRequiredNetworkType(androidx.work.NetworkType.CONNECTED)
                        .build()
                ).build()
            (wmAudio ?: ctx.workManagerOrInit())?.enqueueUniqueWork(
                "unduh-aset-offline",
                androidx.work.ExistingWorkPolicy.KEEP, request
            )
        }
        kontenCard.addView(btnAudio)
        btnStopAudio = ctx.tonalButton("Stop Unduh Audio") {
            wmAudio?.cancelUniqueWork("unduh-aset-offline")
        }
        btnStopAudio.visibility = View.GONE
        kontenCard.addView(btnStopAudio)
        wmAudio?.getWorkInfosForUniqueWorkLiveData("unduh-aset-offline")
            ?.observe(viewLifecycleOwner) { infos ->
                val info = infos?.firstOrNull {
                    it.state == androidx.work.WorkInfo.State.RUNNING ||
                        it.state == androidx.work.WorkInfo.State.ENQUEUED
                } ?: infos?.lastOrNull() ?: return@observe
                when (info.state) {
                    androidx.work.WorkInfo.State.RUNNING,
                    androidx.work.WorkInfo.State.ENQUEUED -> {
                        audioStatus.visibility = View.VISIBLE
                        btnStopAudio.visibility = View.VISIBLE
                        btnAudio.isEnabled = false
                        audioStatus.showPercent(
                            info.progress.getFloat("percent", 0f),
                            info.progress.getString("detail") ?: "Memulai…",
                            info.progress.getString("label") ?: "Mengunduh audio…"
                        )
                    }
                    androidx.work.WorkInfo.State.SUCCEEDED -> {
                        btnStopAudio.visibility = View.GONE
                        btnAudio.isEnabled = true
                        btnAudio.text = audioBtnLabel()
                        audioStatus.success(
                            "6.236 dari 6.236 ayat", "Audio lengkap • offline")
                        refreshKonten()
                    }
                    androidx.work.WorkInfo.State.CANCELLED,
                    androidx.work.WorkInfo.State.FAILED -> {
                        btnStopAudio.visibility = View.GONE
                        btnAudio.isEnabled = true
                        btnAudio.text = audioBtnLabel()
                        if (repo.audioCount() in 1 until 6236) {
                            audioStatus.visibility = View.VISIBLE
                            audioStatus.failure(
                                "Dihentikan • ${repo.audioCount()} dari 6.236 ayat. " +
                                    "Ketuk Lanjut untuk meneruskan.")
                        }
                        refreshKonten()
                    }
                    else -> Unit
                }
            }
        kontenCard.addView(ctx.tonalButton("Hapus Cache Audio") {
            confirm(
                "Hapus cache audio?",
                "Audio murottal yang tercache dihapus. Nanti diputar lagi " +
                    "dari URL lalu tercache ulang. Teks Al-Qur'an tetap.",
                "Hapus Cache"
            ) {
                val n = repo.clearAudioCache()
                refreshKonten()
                root.snack("$n file audio cache dihapus")
            }
        })
        root.addView(kontenCard)

        // ── Data ─────────────────────────────────────────────────────────
        root.addView(ctx.sectionHeader("Data"))
        val dataCard = ctx.card()
        dataCard.addView(ctx.row("Bookmark ayat", "${repo.bookmarkKeys().size} tersimpan"))
        dataCard.addView(ctx.tonalButton("Reset Catatan Ibadah") {
            confirm(
                "Reset catatan ibadah?",
                "Tracker puasa, tarawih, amal, sholat, dzikir, qadha, " +
                    "sedekah, khatam & jurnal dihapus. Pengaturan dan " +
                    "bookmark ayat tetap.",
                "Reset Catatan"
            ) {
                repo.resetTrackers()
                root.snack("Catatan ibadah direset")
            }
        })
        root.addView(dataCard)

        // ── Aplikasi ─────────────────────────────────────────────────────
        root.addView(ctx.sectionHeader("Aplikasi"))
        val appCard = ctx.card()
        appCard.addView(ctx.row("Versi", BuildConfig.VERSION_NAME))
        appCard.addView(ctx.hairline())
        appCard.addView(ctx.row("Ukuran aplikasi", "Di bawah 7 MB, konten terpisah"))
        appCard.addView(ctx.primaryButton("Cek Pembaruan") {
            Updater.check(act, manual = true)
        })
        appCard.addView(ctx.tonalButton("Tentang NurQalam") {
            act.push(TentangFragment())
        })
        root.addView(appCard)

        root.addView(ctx.ornament())
        root.addView(TextView(ctx).apply {
            text = "NurQalam — cahaya pena, menemani ibadah harian."
            textSize = 13f; gravity = Gravity.CENTER
            setTextColor(ctx.color(R.color.muted))
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply {
                bottomMargin = ctx.dp(56)
            }
        })
        return view
    }
}
