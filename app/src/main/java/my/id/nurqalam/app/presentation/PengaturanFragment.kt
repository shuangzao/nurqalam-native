package my.id.nurqalam.app.presentation

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.ColorStateList
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.animation.DecelerateInterpolator
import android.view.animation.OvershootInterpolator
import android.widget.FrameLayout
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.google.android.material.button.MaterialButton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import my.id.nurqalam.app.BuildConfig
import my.id.nurqalam.app.R
import my.id.nurqalam.app.data.AdhanScheduler
import my.id.nurqalam.app.data.Repository
import my.id.nurqalam.app.data.SahurAlarm
import my.id.nurqalam.app.data.Updater
import my.id.nurqalam.app.databinding.PengaturanAdzanSheetBinding
import my.id.nurqalam.app.databinding.PengaturanConfirmSheetBinding
import my.id.nurqalam.app.databinding.PengaturanDownloadStatusBinding
import my.id.nurqalam.app.databinding.PengaturanFragmentBinding
import my.id.nurqalam.app.databinding.PengaturanKontenRowBinding
import my.id.nurqalam.app.databinding.PengaturanListRowBinding
import my.id.nurqalam.app.databinding.PengaturanProgressBinding
import my.id.nurqalam.app.databinding.PengaturanRowBinding
import my.id.nurqalam.app.databinding.PengaturanSectionHeaderBinding
import my.id.nurqalam.app.databinding.PengaturanSwitchBinding
import my.id.nurqalam.app.databinding.PengaturanSwitchRowBinding
import my.id.nurqalam.app.domain.RamadhanLock
import my.id.nurqalam.app.presentation.components.NoorSheet
import my.id.nurqalam.app.presentation.components.formatBytes

// ── Pengaturan lengkap (Lainnya > Pengaturan) ────────────────────────────
// Ramadhan otomatis kalender, notifikasi, lokasi, konten offline, data,
// aplikasi. Semua sakelar tersambung ke perilaku nyata, bukan pajangan.
// Struktur UI dari layout XML pengaturan_*; Kotlin hanya inflate/binding/state.

private fun bindPengaturanSection(
    ctx: Context, binding: PengaturanSectionHeaderBinding, text: String
) {
    binding.sectionTitle.text = text
    // RosetteView = custom canvas
    binding.sectionRosette.addView(RosetteView(ctx), FrameLayout.LayoutParams(-1, -1))
    binding.root.riseIn()
}

private fun bindPengaturanRow(
    binding: PengaturanRowBinding, label: String, value: String
) {
    binding.rowLabel.text = label
    binding.rowValue.text = value
}

private fun bindPengaturanButton(
    button: MaterialButton, label: String, onClick: () -> Unit
) {
    button.text = label
    button.pressScale()
    button.setOnClickListener { onClick() }
}

/** Sakelar XML (pengganti NoorSwitch). */
private fun bindPengaturanSwitch(
    ctx: Context, binding: PengaturanSwitchBinding,
    initial: Boolean, onChange: (Boolean) -> Unit
) {
    var checked = initial
    fun paint(animate: Boolean) {
        binding.switchTrack.backgroundTintList = ColorStateList.valueOf(
            ctx.color(if (checked) R.color.accent else R.color.surface2))
        binding.switchThumb.backgroundTintList = ColorStateList.valueOf(
            ctx.color(if (checked) R.color.on_accent else R.color.muted))
        val target = ctx.dp(if (checked) 24 else 4).toFloat()
        if (animate) {
            binding.switchThumb.animate().translationX(target).setDuration(240)
                .setInterpolator(OvershootInterpolator(1.4f)).start()
        } else binding.switchThumb.translationX = target
    }
    paint(animate = false)
    binding.switchRoot.pressScale()
    binding.switchRoot.setOnClickListener {
        checked = !checked
        paint(animate = true)
        onChange(checked)
    }
}

private fun bindPengaturanSwitchRow(
    ctx: Context, binding: PengaturanSwitchRowBinding,
    judul: String, desc: String, checked: Boolean,
    onChange: (Boolean) -> Unit
) {
    binding.switchTitle.text = judul
    binding.switchDesc.text = desc
    bindPengaturanSwitch(ctx, binding.switchControl, checked, onChange)
}

/** Progress bar XML (pengganti NoorProgress) dengan animasi lebar. */
private class PengaturanProgress(
    private val ctx: Context,
    private val binding: PengaturanProgressBinding,
    private val max: Int
) {
    private var animator: android.animation.ValueAnimator? = null
    var progress: Int = 0
        set(v) {
            field = v.coerceIn(0, max)
            paint(animate = true)
        }

    private fun paint(animate: Boolean) {
        val track = binding.root
        val fill = binding.progressFill
        if (track.width == 0) {
            track.post { paint(animate = false) }
            return
        }
        val target = (track.width * progress / max.toFloat()).toInt()
            .coerceAtLeast(if (progress > 0) ctx.dp(6) else 0)
        val lp = fill.layoutParams
        animator?.cancel()
        if (animate && lp.width != target &&
            kotlin.math.abs(target - lp.width) > ctx.dp(24)
        ) {
            animator = android.animation.ValueAnimator.ofInt(lp.width, target).apply {
                duration = 300
                interpolator = DecelerateInterpolator()
                addUpdateListener {
                    lp.width = it.animatedValue as Int
                    fill.layoutParams = lp
                }
                start()
            }
        } else {
            lp.width = target
            fill.layoutParams = lp
        }
    }
}

/** Status unduhan XML (pengganti NoorDownloadStatus). */
private class PengaturanDownloadStatus(
    private val ctx: Context,
    private val binding: PengaturanDownloadStatusBinding
) {
    private val bar = PengaturanProgress(ctx, binding.statusProgress, max = 1000)
    val root: View get() = binding.root

    private fun paint(percent: Float, detail: String, status: String) {
        val pct = percent.coerceIn(0f, 100f)
        // Desimal 1 angka: 55/6.236 = 0,9% (bukan 0% bug integer).
        binding.statusPercent.text = if (pct >= 100f) "100%"
            else "%.1f%%".format(pct).replace('.', ',')
        bar.progress = (pct * 10).toInt().coerceAtLeast(if (pct > 0f) 4 else 0)
        binding.statusDetail.text = detail
        binding.statusLabel.text = status
    }

    fun showBytes(done: Long, total: Long, label: String) {
        if (total > 0) paint(
            done * 100f / total,
            "${formatBytes(done)} dari ${formatBytes(total)}", label
        ) else paint(0f, "${formatBytes(done)} terunduh", label)
    }

    fun showPercent(percent: Int, detail: String, label: String) =
        paint(percent.toFloat(), detail, label)

    fun showPercent(percent: Float, detail: String, label: String) =
        paint(percent, detail, label)

    fun success(detail: String, label: String) {
        paint(100f, detail, label)
        binding.statusPercent.setTextColor(ctx.color(R.color.green))
    }

    fun failure(label: String) {
        binding.statusLabel.text = label
        binding.statusPercent.setTextColor(ctx.color(R.color.danger))
    }

    fun reset(label: String) {
        binding.statusPercent.setTextColor(ctx.color(R.color.accent))
        paint(0f, "Belum mulai", label)
    }
}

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
        val binding = PengaturanFragmentBinding.inflate(inflater, container, false)
        val root = binding.root
        val ctx = requireContext(); val act = requireActivity() as MainActivity
        val repo = Repository(ctx)

        binding.backBar.backLabel.text = "LAINNYA"
        binding.backBar.backButton.pressScale()
        binding.backBar.backButton.setOnClickListener {
            parentFragmentManager.popBackStack()
        }
        binding.backBar.aaButton.visibility = View.VISIBLE
        binding.backBar.aaButton.pressScale()
        binding.backBar.aaButton.setOnClickListener {
            ReadingSettings.showSheet(ctx, "semua fitur") {
                root.snack("Pengaturan visual Arab diterapkan global")
            }
        }
        binding.header.headerEyebrow.text = "NURQALAM"
        binding.header.headerTitle.text = "Pengaturan"
        binding.header.headerIcon.visibility = View.VISIBLE
        binding.header.headerIcon.setImageResource(R.drawable.ic3d3_pengaturan)
        binding.header.root.riseIn()

        fun confirm(judul: String, pesan: String, aksi: String, onYes: () -> Unit) {
            val sheetBinding = PengaturanConfirmSheetBinding.inflate(inflater)
            lateinit var sheet: NoorSheet
            bindPengaturanButton(sheetBinding.btnYes.button, aksi) {
                sheet.dismiss()
                onYes()
            }
            bindPengaturanButton(sheetBinding.btnCancel.button, "Batal") {
                sheet.dismiss()
            }
            // NoorSheet hanya cangkang dialog; isi dari XML.
            sheet = NoorSheet(ctx, judul, pesan).add(sheetBinding.root)
            sheet.show()
        }

        // ── Visual teks Arab global ──────────────────────────────────────
        bindPengaturanSection(ctx, binding.sectionVisual, "Visual Teks Arab")
        binding.visualSub.root.text =
            "Satu pengaturan untuk Qur'an, doa, hadits, dzikir, panduan, " +
                "Asmaul Husna, hijaiyah, tafsir, dan bookmark."

        // ── Ramadhan otomatis ────────────────────────────────────────────
        val hijri = RamadhanLock.hijri()
        val bulan = listOf(
            "Muharram", "Safar", "Rabiulawal", "Rabiulakhir", "Jumadilawal",
            "Jumadilakhir", "Rajab", "Syakban", "Ramadhan", "Syawal",
            "Zulkaidah", "Zulhijah"
        )[hijri.second - 1]
        bindPengaturanSection(ctx, binding.sectionRamadhan, "Ramadhan Otomatis")
        bindPengaturanRow(binding.rowHariIni,
            "Hari ini", "${hijri.third} $bulan ${hijri.first} H")
        bindPengaturanRow(binding.rowStatusRamadhan, "Status",
            when {
                RamadhanLock.isRamadhan() ->
                    "Ramadhan hari ke-${RamadhanLock.ramadhanDay()} — fitur tampil"
                repo.ramadhanTrial() -> "Uji coba tes — fitur tampil sementara"
                else -> "Belum Ramadhan — fitur Ramadhan disembunyikan"
            })
        bindPengaturanSwitchRow(ctx, binding.switchRamadhan,
            "Uji Coba Ramadhan (tes)",
            "Hanya untuk tes. Default mati: fitur Ramadhan muncul " +
                "otomatis saat 1 Ramadhan sesuai kalender Hijriah, " +
                "hilang lagi sesudahnya.",
            repo.ramadhanTrial()
        ) { v ->
            repo.setRamadhanTrial(v)
            act.recreate() // menu bawah & semua menu Ramadhan menyesuaikan
        }

        // ── Notifikasi & alarm ───────────────────────────────────────────
        bindPengaturanSection(ctx, binding.sectionNotif, "Notifikasi & Alarm")
        bindPengaturanSwitchRow(ctx, binding.switchAdzan,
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
        }
        if (repo.ramadhanVisible()) {
            binding.sahurBox.visibility = View.VISIBLE
            bindPengaturanSwitchRow(ctx, binding.switchSahur,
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
            }
        }
        val izinNotif = Build.VERSION.SDK_INT < 33 ||
            ContextCompat.checkSelfPermission(
                ctx, Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        bindPengaturanRow(binding.rowIzin,
            "Izin notifikasi", if (izinNotif) "Diizinkan" else "Belum diizinkan")
        if (!izinNotif) {
            binding.btnIzin.root.visibility = View.VISIBLE
            bindPengaturanButton(binding.btnIzin.button, "Buka Pengaturan Izin") {
                startActivity(
                    Intent(
                        Settings.ACTION_APP_NOTIFICATION_SETTINGS
                    ).putExtra(Settings.EXTRA_APP_PACKAGE, ctx.packageName)
                )
            }
        }
        // ── Picker suara adzan: biasa & Subuh terpisah ───────────────────
        fun refreshAdzan() {
            binding.adzanStatus.text =
                "Adzan: ${repo.adhanSelectedName("biasa")}\n" +
                "Adzan Subuh: ${repo.adhanSelectedName("subuh")}"
        }
        refreshAdzan()
        var preview: android.media.MediaPlayer? = null
        fun stopPreview() { preview?.release(); preview = null }
        fun showPicker(slot: String) {
            val judul = if (slot == "subuh") "Suara Adzan Subuh" else "Suara Adzan"
            val sheetBinding = PengaturanAdzanSheetBinding.inflate(inflater)
            val player = sheetBinding.player
            // Player pratinjau sticky premium ala Spotify: artwork kiri,
            // equalizer di atas artwork saat bunyi, judul + status/waktu,
            // restart + play putih kecil, progres emas bisa diketuk (seek).
            player.playerBar.background = GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf(ctx.color(R.color.surface), ctx.color(R.color.surface2))
            ).apply {
                cornerRadius = ctx.dp(16).toFloat()
                setStroke(ctx.dp(1), ctx.color(R.color.hairline))
            }
            player.playerBar.alpha = 0f
            player.playerBar.translationY = ctx.dp(14).toFloat()
            player.playerBar.animate().alpha(1f).translationY(0f).setDuration(380)
                .setInterpolator(DecelerateInterpolator()).start()
            player.playerArtwork.outlineProvider =
                object : android.view.ViewOutlineProvider() {
                    override fun getOutline(v: View, o: android.graphics.Outline) =
                        o.setRoundRect(0, 0, v.width, v.height, ctx.dp(12).toFloat())
                }
            player.eqOverlay.background = GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(0x00000000, 0x99000000.toInt()))
            val eqBars = listOf(
                player.eqBar0, player.eqBar1, player.eqBar2, player.eqBar3)
            eqBars.forEach { it.scaleY = 0.25f }
            player.playerTitle.text = repo.adhanSelectedName(slot)
            player.playerSub.text = if (slot == "subuh") "Adzan Subuh • pratinjau"
                else "Adzan • pratinjau"
            fun fmtWaktu(ms: Int): String {
                val d = (ms / 1000).coerceAtLeast(0)
                return "%d:%02d".format(d / 60, d % 60)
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
            val playerProgress = PengaturanProgress(
                ctx, player.playerProgress, max = 1000)
            player.playerProgress.root.isClickable = true
            player.playerProgress.root.contentDescription =
                "Geser posisi pratinjau adzan"
            player.playerProgress.root.setOnTouchListener { v, e ->
                val mp = preview
                if (mp != null && v.width > 0 &&
                    e.action == android.view.MotionEvent.ACTION_UP) {
                    runCatching {
                        val frac = (e.x / v.width).coerceIn(0f, 1f)
                        if (mp.duration > 0)
                            mp.seekTo((mp.duration * frac).toInt())
                        playerProgress.progress = (frac * 1000).toInt()
                    }
                    v.performClick()
                }
                true
            }
            fun setPlayUi(playing: Boolean) {
                player.playIcon.animate().scaleX(0.7f).scaleY(0.7f)
                    .setDuration(90).withEndAction {
                        player.playIcon.setImageResource(
                            if (playing) R.drawable.ic_lucide_pause
                            else R.drawable.ic_lucide_play)
                        player.playIcon.animate().scaleX(1f).scaleY(1f)
                            .setDuration(160).start()
                    }.start()
                setEq(playing)
            }
            fun onPreviewDone() {
                // Selesai: ikon wajib kembali play (bukan pause), eq berhenti.
                player.playerSub.text = "Selesai • ketuk play untuk dengar lagi"
                playerProgress.progress = 1000
                setPlayUi(false)
            }
            fun startPreview(file: java.io.File, nama: String) {
                stopPreview()
                player.playerTitle.text = nama
                player.playerSub.text = "Memuat pratinjau…"
                playerProgress.progress = 0
                preview = android.media.MediaPlayer().apply {
                    setDataSource(file.absolutePath)
                    setOnPreparedListener {
                        it.start()
                        player.playerSub.text =
                            "Memutar • 0:00 / ${fmtWaktu(it.duration)}"
                        setPlayUi(true)
                    }
                    setOnCompletionListener { onPreviewDone() }
                    setOnErrorListener { _, _, _ ->
                        player.playerSub.text = "Pratinjau gagal, coba lagi"
                        setPlayUi(false); true
                    }
                    prepareAsync()
                }
            }
            player.btnRestart.pressScale()
            player.btnRestart.setOnClickListener {
                val mp = preview
                if (mp != null) runCatching {
                    mp.seekTo(0); mp.start(); setPlayUi(true)
                } else repo.adhanFile(slot)?.let {
                    startPreview(it, repo.adhanSelectedName(slot))
                }
            }
            player.btnPlay.pressScale()
            player.btnPlay.setOnClickListener {
                val mp = preview
                when {
                    mp == null -> repo.adhanFile(slot)?.let {
                        startPreview(it, repo.adhanSelectedName(slot))
                    } ?: run {
                        player.playerSub.text = "Pilih adzan di bawah dulu"
                    }
                    mp.isPlaying -> {
                        mp.pause(); setPlayUi(false)
                        runCatching {
                            player.playerSub.text = "Dijeda • " +
                                "${fmtWaktu(mp.currentPosition)} / " +
                                fmtWaktu(mp.duration)
                        }
                    }
                    else -> { mp.start(); setPlayUi(true) }
                }
            }
            // Progres player berjalan halus
            lifecycleScope.launch {
                while (isAdded) {
                    val mp = preview
                    if (mp != null) runCatching {
                        val dur = mp.duration
                        if (dur > 0) {
                            playerProgress.progress =
                                (mp.currentPosition * 1000 / dur).coerceIn(0, 1000)
                            if (mp.isPlaying) player.playerSub.text =
                                "Memutar • ${fmtWaktu(mp.currentPosition)} / " +
                                    fmtWaktu(dur)
                        }
                    }
                    kotlinx.coroutines.delay(200)
                }
            }
            val status = PengaturanDownloadStatus(ctx, sheetBinding.status)
            Repository.ADHAN_CATALOG
                .filter { it.subuh == (slot == "subuh") }
                .forEach { item ->
                    val terpilih = repo.adhanSelectedId(slot) == item.id
                    val row = PengaturanListRowBinding.inflate(
                        inflater, sheetBinding.optionsBox, false)
                    row.rowTitle.text = item.nama
                    row.rowDesc.visibility = View.VISIBLE
                    row.rowDesc.text = "Opus • ${item.kb} KB"
                    if (terpilih) row.rowCheck.visibility = View.VISIBLE
                    else row.rowChevron.visibility = View.VISIBLE
                    row.root.isClickable = true
                    row.root.isFocusable = true
                    row.root.pressScale()
                    row.root.foreground = ContextCompat.getDrawable(
                        ctx, R.drawable.bg_nav_ripple)
                    row.root.setOnClickListener {
                        // Ketuk = pratinjau streaming, tahan? langsung pilih+unduh
                        stopPreview()
                        status.root.visibility = View.VISIBLE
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
                    }
                    sheetBinding.optionsBox.addView(row.root)
                }
            bindPengaturanButton(sheetBinding.btnFile.button, "Pilih File Sendiri…") {
                stopPreview()
                safSlot = slot
                safDone = { refreshAdzan() }
                safLauncher.launch(arrayOf("audio/*"))
            }
            // NoorSheet hanya cangkang dialog; isi dari XML.
            NoorSheet(ctx, judul,
                if (slot == "subuh") "Ash-shalatu khairum minan naum"
                else "Dzuhur • Ashar • Maghrib • Isya")
                .add(sheetBinding.root).show()
        }
        bindPengaturanButton(binding.btnPilihAdzan.button, "Pilih Suara Adzan") {
            showPicker("biasa")
        }
        bindPengaturanButton(binding.btnPilihSubuh.button, "Pilih Suara Adzan Subuh") {
            showPicker("subuh")
        }

        // ── Lokasi & jadwal ──────────────────────────────────────────────
        bindPengaturanSection(ctx, binding.sectionLokasi, "Lokasi & Jadwal")
        bindPengaturanSwitchRow(ctx, binding.switchGps,
            "Pakai Lokasi GPS",
            "Jadwal sholat mengikuti lokasi kamu. Mati = tetap Sumedang.",
            repo.boolGet("pakai_gps", true)
        ) { v ->
            repo.boolSet("pakai_gps", v)
            root.snack(if (v) "GPS dipakai untuk jadwal" else "Lokasi tetap Sumedang")
        }
        bindPengaturanRow(binding.rowMetode, "Metode jadwal", "Kemenag RI (Aladhan 20)")
        bindPengaturanButton(binding.btnHapusCacheJadwal.button, "Hapus Cache Jadwal") {
            repo.clearPrayerCache()
            root.snack("Cache jadwal dihapus, dimuat ulang dari server")
        }

        // ── Konten offline ───────────────────────────────────────────────
        bindPengaturanSection(ctx, binding.sectionKonten, "Konten Offline")
        // Baris status terstruktur: progres selalu terlihat sejak halaman
        // dibuka, bukan baru muncul setelah periksa konten.
        class KontenRow(
            private val rowBinding: PengaturanKontenRowBinding, judul: String
        ) {
            private val bar = PengaturanProgress(
                ctx, rowBinding.kontenProgress, max = 1000)
            init { rowBinding.kontenTitle.text = judul }
            fun set(pct: Float, det: String) {
                val p = pct.coerceIn(0f, 100f)
                rowBinding.kontenPercent.text = if (p >= 100f) "100%"
                    else "%.1f%%".format(p).replace('.', ',')
                rowBinding.kontenDetail.text = det
                bar.progress = (p * 10).toInt().coerceAtLeast(
                    if (p > 0f) 4 else 0)
            }
            fun set(pct: Int, det: String) = set(pct.toFloat(), det)
        }
        val rowQuran = KontenRow(binding.rowQuran, "Teks Al-Qur'an")
        val rowHadits = KontenRow(binding.rowHadits, "Hadits 9 Kitab")
        val rowAudio = KontenRow(binding.rowAudio, "Audio Murottal")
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
        val unduhStatus = PengaturanDownloadStatus(ctx, binding.unduhStatus)
        var downloading = false
        bindPengaturanButton(binding.btnKonten.button,
            if (repo.hasOfflineQuran()) "Periksa Konten" else "Unduh Konten Sekarang"
        ) {
            if (downloading) return@bindPengaturanButton
            downloading = true
            unduhStatus.root.visibility = View.VISIBLE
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
        }
        // Unduh audio background: eksplisit, ada Stop & Lanjut, progres terlihat
        val audioStatus = PengaturanDownloadStatus(ctx, binding.audioStatus)
        val btnAudio = binding.btnAudio.button
        val btnStopAudio = binding.btnStopAudio.button
        val wmAudio = androidx.work.WorkManager.getInstance(ctx)
        fun audioBtnLabel() =
            if (repo.audioCount() >= 6236) "Audio Lengkap 6.236 Ayat"
            else if (repo.audioCount() > 0)
                "Lanjut Unduh Audio (${repo.audioCount()}/6.236)"
            else "Unduh Audio Semua (6.236 Ayat)"
        bindPengaturanButton(btnAudio, audioBtnLabel()) {
            if (repo.audioCount() >= 6236) return@bindPengaturanButton
            audioStatus.root.visibility = View.VISIBLE
            audioStatus.reset("Menyiapkan unduhan audio…")
            val request = androidx.work.OneTimeWorkRequestBuilder<
                my.id.nurqalam.app.data.AssetsWorker>()
                .setConstraints(
                    androidx.work.Constraints.Builder()
                        .setRequiredNetworkType(androidx.work.NetworkType.CONNECTED)
                        .build()
                ).build()
            wmAudio.enqueueUniqueWork(
                "unduh-aset-offline",
                androidx.work.ExistingWorkPolicy.KEEP, request
            )
        }
        bindPengaturanButton(btnStopAudio, "Stop Unduh Audio") {
            wmAudio.cancelUniqueWork("unduh-aset-offline")
        }
        wmAudio.getWorkInfosForUniqueWorkLiveData("unduh-aset-offline")
            .observe(viewLifecycleOwner) { infos ->
                val info = infos?.firstOrNull {
                    it.state == androidx.work.WorkInfo.State.RUNNING ||
                        it.state == androidx.work.WorkInfo.State.ENQUEUED
                } ?: infos?.lastOrNull() ?: return@observe
                when (info.state) {
                    androidx.work.WorkInfo.State.RUNNING,
                    androidx.work.WorkInfo.State.ENQUEUED -> {
                        audioStatus.root.visibility = View.VISIBLE
                        btnStopAudio.visibility = View.VISIBLE
                        btnAudio.isEnabled = false
                        btnAudio.alpha = 0.45f
                        audioStatus.showPercent(
                            info.progress.getFloat("percent", 0f),
                            info.progress.getString("detail") ?: "Memulai…",
                            info.progress.getString("label") ?: "Mengunduh audio…"
                        )
                    }
                    androidx.work.WorkInfo.State.SUCCEEDED -> {
                        btnStopAudio.visibility = View.GONE
                        btnAudio.isEnabled = true
                        btnAudio.alpha = 1f
                        btnAudio.text = audioBtnLabel()
                        audioStatus.success(
                            "6.236 dari 6.236 ayat", "Audio lengkap • offline")
                        refreshKonten()
                    }
                    androidx.work.WorkInfo.State.CANCELLED,
                    androidx.work.WorkInfo.State.FAILED -> {
                        btnStopAudio.visibility = View.GONE
                        btnAudio.isEnabled = true
                        btnAudio.alpha = 1f
                        btnAudio.text = audioBtnLabel()
                        if (repo.audioCount() in 1 until 6236) {
                            audioStatus.root.visibility = View.VISIBLE
                            audioStatus.failure(
                                "Dihentikan • ${repo.audioCount()} dari 6.236 ayat. " +
                                    "Ketuk Lanjut untuk meneruskan.")
                        }
                        refreshKonten()
                    }
                    else -> Unit
                }
            }
        bindPengaturanButton(binding.btnHapusCacheAudio.button, "Hapus Cache Audio") {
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
        }

        // ── Data ─────────────────────────────────────────────────────────
        bindPengaturanSection(ctx, binding.sectionData, "Data")
        bindPengaturanRow(binding.rowBookmark,
            "Bookmark ayat", "${repo.bookmarkKeys().size} tersimpan")
        bindPengaturanButton(binding.btnResetCatatan.button, "Reset Catatan Ibadah") {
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
        }

        // ── Aplikasi ─────────────────────────────────────────────────────
        bindPengaturanSection(ctx, binding.sectionAplikasi, "Aplikasi")
        bindPengaturanRow(binding.rowVersi, "Versi", BuildConfig.VERSION_NAME)
        bindPengaturanRow(binding.rowUkuran,
            "Ukuran aplikasi", "Di bawah 7 MB, konten terpisah")
        bindPengaturanButton(binding.btnUpdate.button, "Cek Pembaruan") {
            Updater.check(act, manual = true)
        }
        bindPengaturanButton(binding.btnTentang.button, "Tentang NurQalam") {
            act.push(TentangFragment())
        }

        return binding.root
    }
}
