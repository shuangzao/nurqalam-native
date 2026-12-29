package my.id.nurqalam.app.presentation

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Typeface
import android.os.Build
import android.os.Bundle
import android.view.View
import android.view.animation.DecelerateInterpolator
import android.view.animation.OvershootInterpolator
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.fragment.app.Fragment
import my.id.nurqalam.app.R
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import my.id.nurqalam.app.data.NurQalamWidget
import my.id.nurqalam.app.data.Repository
import my.id.nurqalam.app.data.Updater
import my.id.nurqalam.app.presentation.components.formatBytes
import my.id.nurqalam.app.presentation.components.NoorSheet
import my.id.nurqalam.app.databinding.ActivityMainBinding
import my.id.nurqalam.app.databinding.MainAssetsSheetBinding
import my.id.nurqalam.app.databinding.MainNavItemBinding

@dagger.hilt.android.AndroidEntryPoint
class MainActivity : AppCompatActivity() {
    @javax.inject.Inject lateinit var repo: Repository
    lateinit var binding: ActivityMainBinding

    private data class Tab(val icon: Int, val label: String, val make: () -> Fragment)
    // Tab Ramadhan hanya ada saat bulan puasa / uji coba tes;
    // di luar itu hilang total dari menu bawah.
    private val tabs: List<Tab> by lazy {
        buildList {
            add(Tab(R.drawable.ic_lucide_house, "Beranda") { HomeFragment() })
            add(Tab(R.drawable.ic_lucide_book_open, "Qur'an") { QuranFragment() })
            if (repo.ramadhanVisible())
                add(Tab(R.drawable.ic_lucide_moon_star, "Ramadhan") { RamadhanFragment() })
            add(Tab(R.drawable.ic_lucide_circle_dot, "Dzikir") { DzikirFragment() })
            add(Tab(R.drawable.ic_lucide_layout_grid, "Lainnya") { MoreFragment() })
        }
    }
    private val itemViews = mutableListOf<MainNavItemBinding>()
    private var selected = 0
    private var currentFragment: Fragment? = null
    private val tabCache = mutableMapOf<Int, Fragment>()
    private val visitedTabs = mutableSetOf<Int>()
    private var lastTabClickMs = 0L

    override fun onCreate(savedInstanceState: Bundle?) {
        setTheme(R.style.Theme_NurQalam)
        super.onCreate(savedInstanceState)
        try {
            createMain(savedInstanceState)
        } catch (e: Throwable) {
            // Startup tidak boleh force-close tanpa jejak: catat ke
            // Sentry dan tampilkan layar aman, bukan proses mati.
            runCatching { io.sentry.Sentry.captureException(e) }
            runCatching { io.sentry.Sentry.flush(3000) }
            showStartupFallback(e)
        }
    }

    private fun showStartupFallback(e: Throwable) {
        val tv = android.widget.TextView(this).apply {
            text = "NurQalam gagal dibuka.\n\n" +
                "Laporan error sudah dikirim. Tutup lalu buka lagi aplikasi.\n\n" +
                (e.message ?: e.javaClass.simpleName)
            setTextColor(0xFFF7F3EA.toInt())
            setBackgroundColor(0xFF121212.toInt())
            textSize = 16f
            val pad = (24 * resources.displayMetrics.density).toInt()
            setPadding(pad, pad, pad, pad)
        }
        setContentView(tv)
    }

    private fun createMain(savedInstanceState: Bundle?) {
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)
        selected = savedInstanceState?.getInt("tab", 0)?.coerceIn(0, tabs.lastIndex) ?: 0
        supportFragmentManager.addOnBackStackChangedListener {
            currentFragment = supportFragmentManager.fragments
                .lastOrNull { it.isVisible } ?: currentFragment
        }
        // Pengaman Sentry "child already has a parent" (masih crash di
        // v2.6.1, 18:24 WIB): akar masalahnya id "root" pada LinearLayout
        // di dalam ScrollView membuat binding.root menunjuk anak itu,
        // bukan ScrollView-nya, lalu FragmentManager gagal addView.
        // Id sudah diganti content_root; callback ini jaring pengaman
        // terakhir: view fragment yang terlanjur punya parent lain
        // dilepas dulu sebelum FragmentManager menambahkannya ke
        // container, supaya tidak pernah force-close lagi.
        supportFragmentManager.registerFragmentLifecycleCallbacks(
            object : androidx.fragment.app.FragmentManager.FragmentLifecycleCallbacks() {
                override fun onFragmentViewCreated(
                    fm: androidx.fragment.app.FragmentManager,
                    f: Fragment, v: View, savedInstanceState: Bundle?
                ) {
                    val parent = v.parent as? android.view.ViewGroup
                    if (parent != null && parent.id != R.id.container)
                        parent.removeView(v)
                }
            }, true)
        buildBottomNav()
        if (savedInstanceState != null) {
            // Rotasi/process death: fragment pulih otomatis bisa tumpang
            // dengan tabCache kosong. Bersihkan, lalu bangun tab terpilih.
            val restored = supportFragmentManager.fragments.toList()
            if (restored.isNotEmpty()) {
                val tx = supportFragmentManager.beginTransaction()
                restored.forEach { tx.remove(it) }
                tx.commitNow()
            }
            tabCache.clear(); visitedTabs.clear(); currentFragment = null
        }
        selectTab(selected, force = true)
        binding.root.post { handleWidgetIntent(intent) }
        onBackPressedDispatcher.addCallback(this,
            object : androidx.activity.OnBackPressedCallback(true) {
                override fun handleOnBackPressed() {
                    when {
                        supportFragmentManager.backStackEntryCount > 0 ->
                            supportFragmentManager.popBackStack()
                        selected != 0 -> selectTab(0)
                        else -> { isEnabled = false; onBackPressedDispatcher.onBackPressed() }
                    }
                }
            })
        binding.bottomBar.post { moveIndicator(selected, animate = false) }
        // Semua kerja non-kritis ditunda setelah frame pertama tampil,
        // supaya cold start tidak blank / main thread tidak terblokir.
        binding.root.postDelayed({
            if (Build.VERSION.SDK_INT >= 33 &&
                checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED)
                ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
        }, 1500)
        binding.root.postDelayed({ runCatching { Updater.check(this, manual = false) } }, 2500)
        binding.root.postDelayed({ runCatching { maybeShowAssetsPopup() } }, 3000)
        binding.root.postDelayed({ runCatching { my.id.nurqalam.app.NurQalamApp.checkCrash(this) } }, 1200)
        // Ping diagnostik sekali per versi: membuktikan jalur Sentry
        // hidup dari HP pengguna (event info, bukan crash).
        binding.root.postDelayed({
            runCatching {
                val prefs = getSharedPreferences("nurqalam", MODE_PRIVATE)
                val vc = packageManager.getPackageInfo(packageName, 0).versionCode.toLong()
                if (prefs.getLong("sentry_ping_vc", 0L) != vc) {
                    prefs.edit().putLong("sentry_ping_vc", vc).apply()
                    io.sentry.Sentry.captureMessage(
                        "NurQalam startup OK v" +
                            packageManager.getPackageInfo(packageName, 0).versionName,
                        io.sentry.SentryLevel.INFO)
                }
            }
        }, 2000)
        // Clarity: masking strict di sisi app — seluruh root view dimask,
        // input/chat pribadi tidak terekam. Init ditunda + runCatching
        // supaya SDK analitik tidak pernah memblokir/menjatuhkan startup.
        binding.root.postDelayed({
            runCatching {
                val am = getSystemService(android.app.ActivityManager::class.java)
                if (am?.isLowRamDevice == true) return@runCatching
                com.microsoft.clarity.Clarity.initialize(
                    this,
                    com.microsoft.clarity.ClarityConfig("100juwj7ek4")
                )
                com.microsoft.clarity.Clarity.maskView(binding.root)
            }
        }, 15000)
        // Fragment tab TIDAK di-prewarm dengan add+hide: di HP Dadan
        // (v2.6.0) klik bottom nav tidak pindah halaman. Fragment tab
        // dibuat saat pertama diklik, lalu di-cache hide/show.
        // Prewarm parse/index konten + Qur'an/hadits offline saat idle,
        // supaya buka fitur data besar tidak lag di main thread.
        binding.root.postDelayed({
            lifecycleScope.launch(Dispatchers.IO) {
                my.id.nurqalam.app.domain.Content.prewarm(this@MainActivity)
                repo.prewarmData()
            }
        }, 4000)
    }

    override fun onResume() {
        super.onResume()
        // Cek pembaruan juga saat app kembali ke depan: versi baru yang
        // rilis saat app di background harus memunculkan popup, bukan
        // hanya saat cold start. Updater men-throttle + anti-duplikat.
        if (::binding.isInitialized)
            binding.root.postDelayed(
                { runCatching { Updater.check(this, manual = false) } }, 800)
    }

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleWidgetIntent(intent)
    }

    private fun handleWidgetIntent(intent: android.content.Intent?) {
        when (intent?.getStringExtra(NurQalamWidget.EXTRA_OPEN)) {
            "quran" -> selectTab(1)
            "kiblat" -> push(QiblaFragment())
            "nura" -> push(AiChatFragment())
            "ayat" -> push(SurahFragment.newInstance(
                intent?.getIntExtra(NurQalamWidget.EXTRA_SURAH, 1) ?: 1,
                intent?.getIntExtra(NurQalamWidget.EXTRA_AYAT, 1) ?: 1))
            "ramadhan" -> if (repo.ramadhanVisible()) push(RamadhanFragment())
                else push(KalenderFragment())
            "dzikir_pagi_petang" -> push(GuideFragment.newInstance("pagi-petang"))
            "tasbih" -> push(DzikirFragment())
            "jadwal" -> selectTab(0)
        }
        intent?.removeExtra(NurQalamWidget.EXTRA_OPEN)
    }

    private fun buildBottomNav() {
        tabs.forEachIndexed { index, tab ->
            val item = MainNavItemBinding.inflate(
                layoutInflater, binding.bottomNavItems, false)
            item.root.contentDescription = tab.label
            item.navIcon.setImageResource(tab.icon)
            item.navLabel.text = tab.label
            item.root.setOnClickListener { selectTab(index) }
            itemViews += item
            binding.bottomNavItems.addView(item.root)
        }
        paintNav()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putInt("tab", selected)
    }

    private var pendingTab: Int? = null

    private fun selectTab(index: Int, force: Boolean = false) {
        // Klik bottom nav beruntun saat transisi/inflate fragment berat
        // membuat main thread menumpuk kerja -> lag lalu crash/ANR di HP
        // low-end. Klik cepat TIDAK dibuang: klik terakhir diantre dan
        // dijalankan setelah jeda, supaya tap pengguna tidak pernah hilang.
        val nowMs = android.os.SystemClock.uptimeMillis()
        if (!force && nowMs - lastTabClickMs < 350) {
            pendingTab = index
            binding.root.postDelayed({
                val p = pendingTab; pendingTab = null
                if (p != null) selectTab(p, force = true)
            }, 360)
            return
        }
        pendingTab = null
        lastTabClickMs = nowMs
        try {
            selectTabInner(index, force)
        } catch (e: Throwable) {
            android.util.Log.e("NurQalamNav", "selectTab($index) gagal", e)
            System.out.println("NAVERR tab=$index ${e.javaClass.name}: ${e.message}")
            e.stackTrace.filter {
                it.className.startsWith("my.id.nurqalam") ||
                    it.className.contains("Fragment")
            }.take(15).forEach {
                System.out.println("NAVERR at $it")
            }
            runCatching { io.sentry.Sentry.captureException(e) }
            runCatching { io.sentry.Sentry.flush(3000) }
            // Transaksi gagal: buang cache tab tujuan dan coba sekali
            // dengan instance fragment baru, jangan diam di halaman lama.
            runCatching {
                tabCache.remove(index); visitedTabs.remove(index)
                selectTabInner(index, force = true)
            }.onFailure {
                runCatching { io.sentry.Sentry.captureException(it) }
                paintNav(); moveIndicator(selected, animate = true)
            }
        }
    }

    private fun selectTabInner(index: Int, force: Boolean = false) {
        if (supportFragmentManager.isStateSaved) return
        // Selesaikan transaksi tertunda dulu: klik tab cepat tidak boleh
        // hide/show fragment yang belum added (force close).
        supportFragmentManager.executePendingTransactions()
        if (currentFragment != null && currentFragment !in supportFragmentManager.fragments) currentFragment = null
        val cachedNow = tabCache[index]
        if (!force && index == selected && cachedNow != null &&
            currentFragment === cachedNow && cachedNow.isVisible &&
            supportFragmentManager.backStackEntryCount == 0) {
            // Ketuk tab aktif yang benar-benar tampil: ikon memantul,
            // layar tidak dibuat ulang. Bila tracking desync (selected
            // sama tapi halaman lain yang tampil), lanjut perbaiki di
            // bawah — jangan early-return.
            bounce(itemViews[index].navIcon)
            return
        }
        val forward = index > selected
        if (supportFragmentManager.backStackEntryCount > 0) {
            supportFragmentManager.popBackStackImmediate(
                null, androidx.fragment.app.FragmentManager.POP_BACK_STACK_INCLUSIVE)
        }
        val cached = tabCache[index]
        val target = if (cached == null ||
            (index in visitedTabs && cached !in supportFragmentManager.fragments))
            tabs[index].make().also { tabCache[index] = it } else cached
        // Tanpa custom animation pada hide/show tab: SpecialEffects
        // AndroidX bisa menahan view tab tujuan invisible/alpha saat
        // animasi tidak berjalan sempurna di HP low-end (klik nav
        // tidak pindah halaman). Switch tab instan ala Threads;
        // indikator + ikon tetap beranimasi.
        val tx = supportFragmentManager.beginTransaction()
            .setReorderingAllowed(true)
        // Sembunyikan SEMUA fragment lain yang added, bukan hanya
        // currentFragment: tracking bisa desync dan halaman lama yang
        // masih terlihat menutupi tab tujuan (klik nav tidak berubah).
        supportFragmentManager.fragments.forEach {
            if (it !== target && it.isAdded && !it.isHidden) tx.hide(it)
        }
        if (target.isAdded) tx.show(target)
        else { detachFragmentView(target); tx.add(R.id.container, target) }
        tx.commitNow()
        // Verifikasi hasil: target harus benar-benar terlihat di depan.
        target.view?.apply {
            clearAnimation()
            animate().cancel()
            visibility = View.VISIBLE
            alpha = 1f
            translationX = 0f; translationY = 0f
            bringToFront()
        }
        // selected hanya pindah setelah transaksi berhasil, supaya
        // klik ulang tidak diabaikan bila transaksi sempat gagal.
        selected = index
        visitedTabs += index
        currentFragment = target
        paintNav()
        moveIndicator(index, animate = true)
        bounce(itemViews[index].navIcon)
    }


    /**
     * IllegalStateException "child already has a parent" (Sentry):
     * instance fragment yang pernah di-remove (popBackStack/animasi
     * keluar belum selesai) view-nya masih menempel di container lama.
     * Lepaskan dulu sebelum fragment di-add lagi.
     */
    private fun detachFragmentView(f: Fragment) {
        runCatching {
            (f.view?.parent as? android.view.ViewGroup)?.removeView(f.view)
        }
    }

    private fun paintNav() {
        itemViews.forEachIndexed { index, item ->
            val active = index == selected
            item.root.isSelected = active
            item.navIcon.setColorFilter(
                color(if (active) R.color.accent else R.color.muted))
            item.navLabel.apply {
                setTextColor(color(if (active) R.color.text else R.color.muted))
                typeface = Typeface.create(
                    if (active) "sans-serif-medium" else "sans-serif", Typeface.NORMAL)
                alpha = if (active) 1f else 0.85f
            }
            item.navIcon.animate()
                .translationY(if (active) -dp(1).toFloat() else 0f)
                .scaleX(if (active) 1.1f else 1f)
                .scaleY(if (active) 1.1f else 1f)
                .alpha(if (active) 1f else 0.75f)
                .setDuration(260).setInterpolator(DecelerateInterpolator()).start()
        }
    }

    private fun moveIndicator(index: Int, animate: Boolean) {
        val bar = binding.bottomBar
        val indicator = binding.navIndicator
        if (bar.width == 0) { bar.post { moveIndicator(index, animate) }; return }
        val itemWidth = (bar.width - dp(12)) / tabs.size.toFloat()
        val target = dp(6) + itemWidth * index + (itemWidth - indicator.width) / 2f
        if (animate) {
            // Meluncur halus, garis sedikit memanjang di tengah jalan lalu
            // kembali ramping — terasa premium, tanpa pantulan kasar.
            indicator.animate().translationX(target)
                .setDuration(380).setInterpolator(DecelerateInterpolator(1.6f))
                .start()
            android.animation.ObjectAnimator.ofFloat(
                indicator, "scaleX", 1f, 1.9f, 1f
            ).apply {
                duration = 400
                interpolator = DecelerateInterpolator()
                start()
            }
        } else {
            indicator.translationX = target
        }
    }

    private fun bounce(icon: View) {
        icon.animate().scaleX(1.18f).scaleY(1.18f).setDuration(110)
            .withEndAction {
                icon.animate().scaleX(1f).scaleY(1f).setDuration(180)
                    .setInterpolator(OvershootInterpolator(2f)).start()
            }.start()
    }

    fun show(f: Fragment) {
        if (supportFragmentManager.isStateSaved) return
        supportFragmentManager.executePendingTransactions()
        if (currentFragment != null && currentFragment !in supportFragmentManager.fragments) currentFragment = null
        detachFragmentView(f)
        val tx = supportFragmentManager.beginTransaction()
            .setReorderingAllowed(true)
            .setCustomAnimations(R.anim.slide_in_right, android.R.anim.fade_out)
        currentFragment?.let { if (it.isAdded) tx.hide(it) }
        tx.add(R.id.container, f).commit()
        currentFragment = f
    }
    fun push(f: Fragment) {
        if (supportFragmentManager.isStateSaved) return
        supportFragmentManager.executePendingTransactions()
        if (currentFragment != null && currentFragment !in supportFragmentManager.fragments) currentFragment = null
        val top = currentFragment
        if (top != null && top::class == f::class &&
            top.arguments?.toString() == f.arguments?.toString()) return
        detachFragmentView(f)
        val tx = supportFragmentManager.beginTransaction()
            .setReorderingAllowed(true)
            .setCustomAnimations(R.anim.slide_in_right, android.R.anim.fade_out,
                android.R.anim.fade_in, R.anim.slide_out_right)
        top?.let { if (it.isAdded) tx.hide(it) }
        tx.add(R.id.container, f).addToBackStack(null).commit()
        currentFragment = f
    }
    /**
     * Gambar ulang halaman yang sedang tampil (mis. sesudah ubah
     * pengaturan visual Arab) TANPA replace(R.id.container, ...):
     * replace menghapus SEMUA fragment di container termasuk tab
     * tersembunyi dan fragment back stack, lalu back/pop dan klik
     * bottom nav menabrak fragment yang sudah terhapus (desync,
     * crash child-parent). Di sini hanya fragment ini yang diganti:
     * halaman push di-pop lalu di-push lagi (back tetap benar),
     * halaman tab di-remove+add dan cache tab diperbarui.
     */
    fun refreshFragment(old: Fragment, new: Fragment) {
        if (supportFragmentManager.isStateSaved) return
        supportFragmentManager.executePendingTransactions()
        if (!old.isAdded) { push(new); return }
        if (supportFragmentManager.backStackEntryCount > 0 &&
            currentFragment === old) {
            supportFragmentManager.popBackStackImmediate()
            // pop menampilkan halaman sebelumnya; push halaman baru
            // di atasnya supaya back kembali ke halaman itu.
            currentFragment = supportFragmentManager.fragments
                .lastOrNull { it.isVisible } ?: currentFragment
            push(new)
            return
        }
        val tx = supportFragmentManager.beginTransaction()
            .setReorderingAllowed(true)
        tx.remove(old)
        detachFragmentView(new)
        tx.add(R.id.container, new)
        // Sembunyikan fragment lain yang masih tampil.
        supportFragmentManager.fragments.forEach {
            if (it !== old && it !== new && it.isAdded && !it.isHidden)
                tx.hide(it)
        }
        tx.commitNow()
        tabCache.keys.filter { tabCache[it] === old }
            .forEach { tabCache[it] = new }
        currentFragment = new
    }
    /** Pindah halaman dengan shared element animation dari view asal. */
    fun pushShared(f: Fragment, shared: android.view.View, name: String) {
        if (supportFragmentManager.isStateSaved) return
        supportFragmentManager.executePendingTransactions()
        if (currentFragment != null && currentFragment !in supportFragmentManager.fragments) currentFragment = null
        shared.transitionName = name
        val ease = androidx.interpolator.view.animation.FastOutSlowInInterpolator()
        f.sharedElementEnterTransition =
            androidx.transition.TransitionSet().apply {
                addTransition(androidx.transition.ChangeBounds())
                addTransition(androidx.transition.ChangeTransform())
                addTransition(androidx.transition.ChangeClipBounds())
                duration = 420
                interpolator = ease
            }
        f.enterTransition = androidx.transition.Fade().apply {
            duration = 300; startDelay = 60
        }
        f.returnTransition = androidx.transition.Fade().apply { duration = 220 }
        f.sharedElementReturnTransition =
            androidx.transition.TransitionSet().apply {
                addTransition(androidx.transition.ChangeBounds())
                addTransition(androidx.transition.ChangeTransform())
                addTransition(androidx.transition.ChangeClipBounds())
                duration = 360
                interpolator = ease
            }
        currentFragment?.apply {
            exitTransition = androidx.transition.Fade().apply { duration = 180 }
            reenterTransition = androidx.transition.Fade().apply {
                duration = 260; startDelay = 60
            }
        }
        val tx = supportFragmentManager.beginTransaction()
            .setReorderingAllowed(true)
            .addSharedElement(shared, name)
        detachFragmentView(f)
        currentFragment?.let { if (it.isAdded) tx.hide(it) }
        tx.add(R.id.container, f).addToBackStack(null).commit()
        currentFragment = f
    }
    /** Halaman khusus (mis. Tanya Nura): bottom nav disembunyikan total. */
    fun setBottomNavVisible(visible: Boolean, instant: Boolean = false) {
        val bar = binding.bottomBar
        if (instant) {
            bar.animate().cancel()
            bar.alpha = if (visible) 1f else 0f
            bar.translationY = 0f
            bar.visibility = if (visible) View.VISIBLE else View.GONE
            return
        }
        if (visible) {
            bar.visibility = View.VISIBLE
            bar.animate().translationY(0f).alpha(1f).setDuration(240).start()
        } else {
            bar.animate().translationY(bar.height.toFloat()).alpha(0f)
                .setDuration(240)
                .withEndAction { bar.visibility = View.GONE }.start()
        }
    }

    fun loading(on: Boolean) {
        val bar = binding.topProgress
        if (on) {
            bar.alpha = 0f; bar.visibility = View.VISIBLE
            bar.animate().alpha(1f).setDuration(180).start()
        } else {
            bar.animate().alpha(0f).setDuration(180)
                .withEndAction { bar.visibility = View.GONE }.start()
        }
    }

    // Popup unduh aset offline saat buka app bila belum terinstal.
    // Progres persen + MB/ayat bergerak real, status selesai/gagal jelas,
    // sheet TIDAK hilang sendiri selama/sesudah unduhan.
    private fun maybeShowAssetsPopup() {
        if (repo.hasOfflineQuran()) return
        val sheetBinding = MainAssetsSheetBinding.inflate(layoutInflater)
        val status = MainDownloadStatus(this, sheetBinding.status)
        status.reset("Konten: belum terunduh • Audio: ${repo.audioCount()}/6.236 ayat")
        lateinit var sheet: NoorSheet
        val btnKonten = sheetBinding.btnKonten.button
        val btnSemua = sheetBinding.btnSemua.button
        val btnNanti = sheetBinding.btnNanti.button
        val btnTutup = sheetBinding.btnTutup.button
        val btnStop = sheetBinding.btnStop.button
        var running = false
        var observingWork = false

        fun setRunning(v: Boolean) {
            running = v
            btnKonten.isEnabled = !v
            btnKonten.alpha = if (v) 0.45f else 1f
            btnSemua.isEnabled = !v
            btnSemua.alpha = if (v) 0.45f else 1f
            btnNanti.visibility = if (v) View.GONE else View.VISIBLE
            sheet.cancelable(!v)
        }
        fun selesai(detail: String, label: String) {
            setRunning(false)
            status.success(detail, label)
            btnKonten.visibility = View.GONE
            btnSemua.visibility = View.GONE
            btnNanti.visibility = View.GONE
            btnTutup.visibility = View.VISIBLE
        }
        fun gagal(pesan: String) {
            setRunning(false)
            status.failure("Gagal: $pesan • ${repo.audioCount()}/6.236 ayat")
            btnTutup.visibility = View.VISIBLE
        }

        fun unduhKonten() {
            if (running) return
            setRunning(true)
            btnTutup.visibility = View.GONE
            status.reset("Menghubungi server aset…")
            var lastPct = -1; var lastAt = 0L
            lifecycleScope.launch {
                try {
                    withContext(Dispatchers.IO) {
                        repo.downloadContent { done, total ->
                            val pct = if (total > 0) (done * 100 / total).toInt() else -1
                            val now = System.currentTimeMillis()
                            if (pct != lastPct || now - lastAt > 250 || done == total) {
                                lastPct = pct; lastAt = now
                                runOnUiThread {
                                    status.showBytes(done, total,
                                        "Mengunduh teks Al-Qur'an 114 surah…")
                                }
                            }
                        }
                    }
                    val size = java.io.File(filesDir, "assets_private/quran.json").length()
                    selesai("${formatBytes(size)} terunduh",
                        "114 surah • 6.236 ayat • offline")
                } catch (e: Exception) {
                    gagal(e.message ?: "koneksi terputus")
                }
            }
        }

        fun unduhSemua() {
            if (running) return
            setRunning(true)
            btnStop.visibility = View.VISIBLE
            btnTutup.visibility = View.GONE
            status.reset("Menyiapkan unduhan konten + audio…")
            val request = androidx.work.OneTimeWorkRequestBuilder<
                my.id.nurqalam.app.data.AssetsWorker>()
                .setConstraints(
                    androidx.work.Constraints.Builder()
                        .setRequiredNetworkType(androidx.work.NetworkType.CONNECTED)
                        .build()
                ).build()
            val wm = androidx.work.WorkManager.getInstance(this)
            wm.enqueueUniqueWork(
                "unduh-aset-offline",
                androidx.work.ExistingWorkPolicy.KEEP, request
            )
            if (observingWork) return
            observingWork = true
            // Amati unique work (bukan request.id): bila pekerjaan lama
            // masih jalan, KEEP tidak mengantre request baru — observer
            // lama tetap menerima progres, tidak hilang/stuck 0%.
            wm.getWorkInfosForUniqueWorkLiveData("unduh-aset-offline")
                .observe(this) { infos ->
                    if (!running || infos.isNullOrEmpty()) return@observe
                    val info = infos.firstOrNull {
                        it.state == androidx.work.WorkInfo.State.RUNNING ||
                            it.state == androidx.work.WorkInfo.State.ENQUEUED ||
                            it.state == androidx.work.WorkInfo.State.BLOCKED
                    } ?: infos.last()
                    when (info.state) {
                        androidx.work.WorkInfo.State.SUCCEEDED -> selesai(
                            info.outputData.getString("detail")
                                ?: "Konten + audio terinstal",
                            info.outputData.getString("label")
                                ?: "Selesai. NurQalam 100% offline."
                        )
                        androidx.work.WorkInfo.State.FAILED ->
                            gagal(info.outputData.getString("error")
                                ?: "unduhan audio tidak lengkap")
                        androidx.work.WorkInfo.State.CANCELLED -> {
                            setRunning(false)
                            btnStop.visibility = View.GONE
                            btnSemua.text = "Lanjut Unduh Audio"
                            btnTutup.visibility = View.VISIBLE
                            status.failure(
                                "Dihentikan • ${repo.audioCount()} dari 6.236 ayat. " +
                                    "Ketuk Lanjut untuk meneruskan.")
                        }
                        else -> {
                            val pct = info.progress.getFloat("percent", 0f)
                            val detail = info.progress.getString("detail")
                                ?: "Memulai…"
                            val label = info.progress.getString("label")
                                ?: "Mengunduh aset offline…"
                            status.showPercent(pct, detail, label)
                        }
                    }
                }
        }

        btnKonten.text = "Unduh Konten Sekarang"
        btnKonten.pressScale()
        btnKonten.setOnClickListener { unduhKonten() }
        btnSemua.text = "Unduh Konten + Audio Semua"
        btnSemua.pressScale()
        btnSemua.setOnClickListener { unduhSemua() }
        btnNanti.text = "Nanti Saja"
        btnNanti.pressScale()
        btnNanti.setOnClickListener { sheet.dismiss() }
        btnTutup.text = "Tutup"
        btnTutup.pressScale()
        btnTutup.setOnClickListener { sheet.dismiss() }
        btnTutup.visibility = View.GONE
        btnStop.text = "Stop Unduh"
        btnStop.pressScale()
        btnStop.setOnClickListener {
            androidx.work.WorkManager.getInstance(this)
                .cancelUniqueWork("unduh-aset-offline")
        }
        btnStop.visibility = View.GONE
        // NoorSheet hanya cangkang dialog; isi dari main_assets_sheet.xml.
        sheet = NoorSheet(
            this, "Unduh Aset Offline",
            "114 surah • 6.236 ayat • ±3,8 MB"
        ).add(sheetBinding.root)
        sheet.show()
    }
}

/** Status unduhan XML (pengganti NoorDownloadStatus) untuk popup aset. */
private class MainDownloadStatus(
    private val ctx: android.content.Context,
    private val binding: my.id.nurqalam.app.databinding.MainDownloadStatusBinding
) {
    private var animator: android.animation.ValueAnimator? = null

    private fun paint(percent: Float, detail: String, status: String) {
        val pct = percent.coerceIn(0f, 100f)
        // Desimal 1 angka: 55/6.236 = 0,9% (bukan 0% bug integer).
        binding.statusPercent.text = if (pct >= 100f) "100%"
            else "%.1f%%".format(pct).replace('.', ',')
        setProgress((pct * 10).toInt().coerceAtLeast(if (pct > 0f) 4 else 0), 1000)
        binding.statusDetail.text = detail
        binding.statusLabel.text = status
    }

    private fun setProgress(progress: Int, max: Int) {
        val fill = binding.statusProgress.progressFill
        val track = binding.statusProgress.root
        if (track.width == 0) {
            track.post { setProgress(progress, max) }
            return
        }
        val target = (track.width * progress.coerceIn(0, max) / max.toFloat()).toInt()
            .coerceAtLeast(if (progress > 0) ctx.dp(6) else 0)
        val lp = fill.layoutParams
        animator?.cancel()
        if (kotlin.math.abs(target - lp.width) > ctx.dp(24)) {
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

    fun showBytes(done: Long, total: Long, label: String) {
        if (total > 0) paint(
            done * 100f / total,
            "${formatBytes(done)} dari ${formatBytes(total)}", label
        ) else paint(0f, "${formatBytes(done)} terunduh", label)
    }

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
