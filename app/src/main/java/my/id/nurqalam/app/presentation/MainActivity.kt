package my.id.nurqalam.app.presentation

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Typeface
import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.animation.DecelerateInterpolator
import android.view.animation.OvershootInterpolator
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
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
import my.id.nurqalam.app.data.workManagerOrInit
import my.id.nurqalam.app.data.workManagerOrNull
import my.id.nurqalam.app.presentation.components.NoorButton
import my.id.nurqalam.app.presentation.components.NoorButtonStyle
import my.id.nurqalam.app.presentation.components.NoorDownloadStatus
import my.id.nurqalam.app.presentation.components.formatBytes
import my.id.nurqalam.app.presentation.components.NoorSheet
import my.id.nurqalam.app.databinding.ActivityMainBinding

@dagger.hilt.android.AndroidEntryPoint
class MainActivity : AppCompatActivity() {
    @javax.inject.Inject lateinit var repo: Repository
    lateinit var binding: ActivityMainBinding

    private data class Tab(val icon: Int, val label: String, val make: () -> Fragment)
    // Tab Ramadhan hanya ada saat bulan puasa (otomatis Hijriah);
    // di luar itu hilang total dari menu bawah.
    private val tabs: List<Tab> by lazy {
        buildList {
            add(Tab(R.drawable.ic_lucide_house, "Beranda") { HomeFragment() })
            add(Tab(R.drawable.ic_lucide_book_open, "Qur'an") { QuranFragment() })
            if (repo.ramadhanVisible())
                add(Tab(R.drawable.ic_lucide_moon_star, "Ramadhan") { RamadhanFragment() })
            add(Tab(R.drawable.ic_lucide_clock, "Dzikir") { DzikirFragment() })
            add(Tab(R.drawable.ic_lucide_layout_grid, "Lainnya") { MoreFragment() })
        }
    }
    private val itemViews = mutableListOf<LinearLayout>()
    private var selected = -1
    private var currentFragment: Fragment? = null
    private val tabCache = mutableMapOf<Int, Fragment>()

    override fun onCreate(savedInstanceState: Bundle?) {
        // Color scheme pilihan pengguna berlaku ke seluruh app.
        setTheme(NoorTheme.load(this).styleRes)
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)
        // Edge-to-edge: scene header full sampai atas belakang status bar.
        androidx.core.view.WindowCompat.setDecorFitsSystemWindows(window, false)
        window.statusBarColor = android.graphics.Color.TRANSPARENT
        window.navigationBarColor = android.graphics.Color.TRANSPARENT
        androidx.core.view.ViewCompat.setOnApplyWindowInsetsListener(binding.root) { v, insets ->
            val bars = insets.getInsets(
                androidx.core.view.WindowInsetsCompat.Type.systemBars())
            SceneInsets.statusPx = bars.top
            binding.container.setPadding(0, bars.top, 0, 0)
            v.setPadding(0, 0, 0, bars.bottom)
            insets
        }
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED)
            ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
        // Safety net "child already has a parent": view fragment yang
        // masih menempel di parent lain dilepas sebelum FragmentManager
        // menambahkannya ke container.
        supportFragmentManager.registerFragmentLifecycleCallbacks(
            object : androidx.fragment.app.FragmentManager
                .FragmentLifecycleCallbacks() {
                override fun onFragmentViewCreated(
                    fm: androidx.fragment.app.FragmentManager,
                    f: Fragment, v: View, state: Bundle?
                ) {
                    val parent = v.parent as? android.view.ViewGroup
                    if (parent != null && parent.id != R.id.container)
                        parent.removeView(v)
                }
            }, true)
        buildBottomNav()
        if (savedInstanceState == null) {
            selectTab(0)
            binding.root.post { handleWidgetIntent(intent) }
        } else {
            // Fragment dipulihkan FragmentManager; sambungkan lagi state
            // navigasi supaya push/back tidak menumpuk halaman.
            selected = savedInstanceState.getInt("tab", 0)
                .coerceIn(0, tabs.lastIndex)
            currentFragment = supportFragmentManager.fragments
                .lastOrNull { it.isVisible }
            if (supportFragmentManager.backStackEntryCount == 0)
                currentFragment?.let { tabCache[selected] = it }
            paintNav()
        }
        supportFragmentManager.addOnBackStackChangedListener {
            currentFragment = supportFragmentManager.fragments
                .lastOrNull { it.isVisible } ?: currentFragment
            // Nav mengikuti halaman teratas: AiChat/RadioPlayer sembunyi,
            // halaman tujuan dari keduanya tetap dapat bottom nav.
            val top = currentFragment
            setBottomNavVisible(top !is AiChatFragment && top !is RadioPlayerFragment)
        }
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
        binding.root.postDelayed(
            { runCatching { Updater.check(this, manual = false) } }, 2500)
        binding.root.postDelayed({ runCatching { maybeShowAssetsPopup() } }, 3500)
        binding.root.postDelayed(
            { runCatching { my.id.nurqalam.app.NurQalamApp.checkCrash(this) } },
            1200)
        // Ping diagnostik sekali per versi (release saja, bukan test/CI):
        // membuktikan jalur Sentry hidup dari HP pengguna.
        binding.root.postDelayed({
            runCatching {
                if (!my.id.nurqalam.app.BuildConfig.DEBUG) {
                    val prefs = getSharedPreferences("nurqalam", MODE_PRIVATE)
                    val info = packageManager.getPackageInfo(packageName, 0)
                    val vc = info.versionCode.toLong()
                    if (prefs.getLong("sentry_ping_vc", 0L) != vc) {
                        prefs.edit().putLong("sentry_ping_vc", vc).apply()
                        io.sentry.Sentry.captureMessage(
                            "NurQalam startup OK v" + info.versionName,
                            io.sentry.SentryLevel.INFO)
                    }
                }
            }
        }, 2000)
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
            val item = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER_HORIZONTAL
                isClickable = true; isFocusable = true
                contentDescription = tab.label
                setBackgroundResource(R.drawable.bg_nav_ripple)
                setPadding(0, dp(10), 0, dp(4))
                layoutParams = LinearLayout.LayoutParams(0, -1, 1f)
                addView(ImageView(context).apply {
                    setImageResource(tab.icon)
                    layoutParams = LinearLayout.LayoutParams(dp(23), dp(23))
                })
                addView(TextView(context).apply {
                    text = tab.label; textSize = 10.5f; gravity = Gravity.CENTER
                    maxLines = 1
                    layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(3) }
                })
                setOnClickListener { selectTab(index) }
            }
            itemViews += item
            binding.bottomNavItems.addView(item)
        }
        if (selected >= 0) paintNav()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putInt("tab", selected.coerceAtLeast(0))
    }

    private fun selectTab(index: Int) {
        if (index == selected && currentFragment != null &&
            supportFragmentManager.backStackEntryCount == 0) {
            // Ketuk tab aktif: ikon memantul halus, layar tidak dibuat ulang.
            bounce(itemViews[index].getChildAt(0))
            return
        }
        val forward = index > selected
        if (supportFragmentManager.backStackEntryCount > 0) {
            supportFragmentManager.popBackStackImmediate(
                null, androidx.fragment.app.FragmentManager.POP_BACK_STACK_INCLUSIVE)
            currentFragment = tabCache[selected]
        }
        selected = index
        paintNav()
        moveIndicator(index, animate = true)
        bounce(itemViews[index].getChildAt(0))
        val target = tabCache.getOrPut(index) { tabs[index].make() }
        val tx = supportFragmentManager.beginTransaction()
            .setCustomAnimations(
                if (forward) R.anim.slide_in_right else R.anim.slide_in_left,
                android.R.anim.fade_out)
        hideAllExcept(tx, target)
        if (target.isAdded) tx.show(target) else tx.add(R.id.container, target)
        // Sinkron: klik tab beruntun tidak boleh mengantre transaksi
        // yang saling menimpa state currentFragment.
        runCatching { tx.commitNow() }
            .onFailure { runCatching { tx.commitAllowingStateLoss() } }
        currentFragment = target
    }

    private fun paintNav() {
        itemViews.forEachIndexed { index, item ->
            val active = index == selected
            item.isSelected = active
            (item.getChildAt(0) as ImageView).setColorFilter(
                color(if (active) R.color.accent else R.color.muted))
            (item.getChildAt(1) as TextView).apply {
                setTextColor(color(if (active) R.color.accent else R.color.muted))
                typeface = Typeface.create(
                    if (active) "sans-serif-medium" else "sans-serif",
                    if (active) Typeface.BOLD else Typeface.NORMAL)
                animate().alpha(if (active) 1f else 0.8f)
                    .scaleX(if (active) 1.04f else 1f)
                    .scaleY(if (active) 1.04f else 1f)
                    .setDuration(260).start()
            }
            item.getChildAt(0).animate()
                .translationY(if (active) -dp(1).toFloat() else 0f)
                .scaleX(if (active) 1.12f else 1f)
                .scaleY(if (active) 1.12f else 1f)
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
                indicator, "scaleX", 1f, 1.22f, 1f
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

    /**
     * Ganti halaman aktif dengan instance baru (mis. setelah ubah
     * pengaturan Aa) TANPA replace(container): replace menghapus semua
     * fragment lain di container (tab tersembunyi + back stack) dan
     * membuat navigasi desync/crash.
     */
    fun refreshFragment(old: Fragment, new: Fragment) {
        if (supportFragmentManager.isStateSaved) return
        if (old === currentFragment &&
            supportFragmentManager.backStackEntryCount > 0) {
            supportFragmentManager.popBackStackImmediate()
            currentFragment = supportFragmentManager.fragments
                .lastOrNull { it.isVisible }
            push(new)
            return
        }
        if (!old.isAdded) { push(new); return }
        val tx = supportFragmentManager.beginTransaction()
        supportFragmentManager.fragments.forEach {
            if (it !== old && it.isAdded && !it.isHidden) tx.hide(it)
        }
        tx.remove(old).add(R.id.container, new)
        runCatching { tx.commitNow() }
            .onFailure { runCatching { tx.commitAllowingStateLoss() } }
        tabCache.entries.firstOrNull { it.value === old }
            ?.let { tabCache[it.key] = new }
        currentFragment = new
    }

    /** Kembali ke beranda dari halaman yang tidak lagi valid. */
    fun goHome() {
        if (supportFragmentManager.backStackEntryCount > 0) {
            supportFragmentManager.popBackStackImmediate(
                null,
                androidx.fragment.app.FragmentManager.POP_BACK_STACK_INCLUSIVE)
            currentFragment = tabCache[selected]
        }
        if (selected != 0) selectTab(0)
        else tabCache[0]?.let { home ->
            val tx = supportFragmentManager.beginTransaction()
            supportFragmentManager.fragments.forEach {
                if (it !== home && it.isAdded && !it.isHidden) tx.hide(it)
            }
            if (home.isAdded) tx.show(home) else tx.add(R.id.container, home)
            runCatching { tx.commitNow() }
                .onFailure { runCatching { tx.commitAllowingStateLoss() } }
            currentFragment = home
        }
    }

    /** Sembunyikan SEMUA fragment lain: halaman aktif opaque menutup
     *  penuh, tidak ada teks halaman lama tembus di belakang. */
    private fun hideAllExcept(
        tx: androidx.fragment.app.FragmentTransaction, except: Fragment?
    ) {
        supportFragmentManager.fragments.forEach {
            if (it !== except && it.isAdded && !it.isHidden) tx.hide(it)
        }
    }

    fun show(f: Fragment) {
        val tx = supportFragmentManager.beginTransaction()
            .setCustomAnimations(R.anim.slide_in_right, android.R.anim.fade_out)
        hideAllExcept(tx, f)
        tx.add(R.id.container, f).commit()
        currentFragment = f
    }
    fun push(f: Fragment) {
        val top = currentFragment
        if (top != null && top::class == f::class &&
            top.arguments?.toString() == f.arguments?.toString()) return
        val tx = supportFragmentManager.beginTransaction()
            .setCustomAnimations(R.anim.slide_in_right, android.R.anim.fade_out,
                android.R.anim.fade_in, R.anim.slide_out_right)
        hideAllExcept(tx, f)
        tx.add(R.id.container, f).addToBackStack(null).commit()
        currentFragment = f
    }
    /** Pindah halaman dengan shared element animation dari view asal. */
    fun pushShared(f: Fragment, shared: android.view.View, name: String) {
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
        hideAllExcept(tx, f)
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
        val status = NoorDownloadStatus(this)
        status.reset("Konten: belum terunduh • Audio: ${repo.audioCount()}/6.236 ayat")
        lateinit var sheet: NoorSheet
        lateinit var btnKonten: NoorButton
        lateinit var btnSemua: NoorButton
        lateinit var btnNanti: NoorButton
        lateinit var btnTutup: NoorButton
        lateinit var btnStop: NoorButton
        var running = false
        var observingWork = false

        fun setRunning(v: Boolean) {
            running = v
            btnKonten.isEnabled = !v
            btnSemua.isEnabled = !v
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
            val wm = workManagerOrInit()
            if (wm == null) { gagal("layanan unduhan latar tidak tersedia"); return }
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

        btnKonten = NoorButton(this, "Unduh Konten Sekarang") { unduhKonten() }
        btnSemua = NoorButton(this, "Unduh Konten + Audio Semua",
            NoorButtonStyle.TONAL) { unduhSemua() }
        btnNanti = NoorButton(this, "Nanti Saja", NoorButtonStyle.TONAL) {
            sheet.dismiss()
        }
        btnTutup = NoorButton(this, "Tutup") { sheet.dismiss() }
        btnTutup.visibility = View.GONE
        btnStop = NoorButton(this, "Stop Unduh", NoorButtonStyle.TONAL) {
            workManagerOrNull()?.cancelUniqueWork("unduh-aset-offline")
        }
        btnStop.visibility = View.GONE
        sheet = NoorSheet(
            this, "Unduh Aset Offline",
            "114 surah • 6.236 ayat • ±3,8 MB"
        ).add(status).add(btnKonten).add(btnSemua).add(btnStop)
            .add(btnNanti).add(btnTutup)
        sheet.show()
    }
}
