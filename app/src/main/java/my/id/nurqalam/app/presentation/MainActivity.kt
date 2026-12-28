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
import my.id.nurqalam.app.data.Repository
import my.id.nurqalam.app.data.Updater
import my.id.nurqalam.app.presentation.components.NoorButton
import my.id.nurqalam.app.presentation.components.NoorButtonStyle
import my.id.nurqalam.app.presentation.components.NoorProgress
import my.id.nurqalam.app.presentation.components.NoorSheet
import my.id.nurqalam.app.databinding.ActivityMainBinding

@dagger.hilt.android.AndroidEntryPoint
class MainActivity : AppCompatActivity() {
    @javax.inject.Inject lateinit var repo: Repository
    lateinit var binding: ActivityMainBinding

    private data class Tab(val icon: Int, val label: String, val make: () -> Fragment)
    private val tabs = listOf(
        Tab(R.drawable.ic_lucide_house, "Beranda") { HomeFragment() },
        Tab(R.drawable.ic_lucide_book_open, "Qur'an") { QuranFragment() },
        Tab(R.drawable.ic_lucide_moon_star, "Ramadhan") { RamadhanFragment() },
        Tab(R.drawable.ic_lucide_circle_dot, "Dzikir") { DzikirFragment() },
        Tab(R.drawable.ic_lucide_layout_grid, "Lainnya") { MoreFragment() },
    )
    private val itemViews = mutableListOf<LinearLayout>()
    private var selected = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED)
            ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
        buildBottomNav()
        if (savedInstanceState == null) show(HomeFragment())
        binding.bottomBar.post { moveIndicator(selected, animate = false) }
        Updater.check(this, manual = false)
        binding.root.postDelayed({ maybeShowAssetsPopup() }, 900)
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
                    layoutParams = LinearLayout.LayoutParams(dp(24), dp(24))
                })
                addView(TextView(context).apply {
                    text = tab.label; textSize = 11f; gravity = Gravity.CENTER
                    maxLines = 1
                    layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(5) }
                })
                setOnClickListener { selectTab(index) }
            }
            itemViews += item
            binding.bottomNavItems.addView(item)
        }
        paintNav()
    }

    private fun selectTab(index: Int) {
        if (index == selected) {
            // Ketuk tab aktif: ikon memantul halus, layar tidak dibuat ulang.
            bounce(itemViews[index].getChildAt(0))
            return
        }
        val forward = index > selected
        selected = index
        paintNav()
        moveIndicator(index, animate = true)
        bounce(itemViews[index].getChildAt(0))
        supportFragmentManager.beginTransaction()
            .setCustomAnimations(
                if (forward) R.anim.slide_in_right else R.anim.slide_in_left,
                android.R.anim.fade_out)
            .replace(R.id.container, tabs[index].make()).commit()
    }

    private fun paintNav() {
        itemViews.forEachIndexed { index, item ->
            val active = index == selected
            item.isSelected = active
            (item.getChildAt(0) as ImageView).setColorFilter(
                color(if (active) R.color.accent else R.color.muted))
            (item.getChildAt(1) as TextView).apply {
                setTextColor(color(if (active) R.color.text else R.color.muted))
                typeface = Typeface.create(
                    if (active) "sans-serif-medium" else "sans-serif", Typeface.NORMAL)
                alpha = if (active) 1f else 0.85f
            }
            item.getChildAt(0).animate()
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
        supportFragmentManager.beginTransaction()
            .setCustomAnimations(R.anim.slide_in_right, android.R.anim.fade_out)
            .replace(R.id.container, f).commit()
    }
    fun push(f: Fragment) {
        supportFragmentManager.beginTransaction()
            .setCustomAnimations(R.anim.slide_in_right, android.R.anim.fade_out,
                android.R.anim.fade_in, R.anim.slide_out_right)
            .replace(R.id.container, f).addToBackStack(null).commit()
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

    // Popup unduh aset offline saat buka app bila belum terinstal lengkap.
    private fun maybeShowAssetsPopup() {
        if (repo.hasOfflineQuran()) return
        val audioAda = repo.audioCount()
        val progress = NoorProgress(this, max = 6236).apply {
            this.progress = audioAda
            layoutParams = LinearLayout.LayoutParams(-1, dp(8)).apply {
                bottomMargin = dp(10)
            }
        }
        val status = TextView(this).apply {
            text = "Konten belum terunduh. Audio murottal nanti diputar dari URL lalu otomatis tercache per ayat."
            textSize = 13f; setTextColor(color(R.color.muted))
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply {
                bottomMargin = dp(16)
            }
        }
        lateinit var sheet: NoorSheet
        fun mulaiUnduh(semua: Boolean) {
            status.text = "Mengunduh aset ke penyimpanan khusus aplikasi…"
            lifecycleScope.launch {
                try {
                    if (semua) {
                        // WorkManager: jalan di background, resumable
                        val request = androidx.work.OneTimeWorkRequestBuilder<
                            my.id.nurqalam.app.data.AssetsWorker>()
                            .setConstraints(
                                androidx.work.Constraints.Builder()
                                    .setRequiredNetworkType(
                                        androidx.work.NetworkType.CONNECTED)
                                    .build()
                            ).build()
                        val wm = androidx.work.WorkManager.getInstance(this@MainActivity)
                        wm.enqueueUniqueWork(
                            "unduh-aset-offline",
                            androidx.work.ExistingWorkPolicy.KEEP, request
                        )
                        wm.getWorkInfoByIdLiveData(request.id)
                            .observe(this@MainActivity) { info ->
                                if (info == null) return@observe
                                val done = info.progress.getInt("done", 0)
                                val label = info.progress.getString("label") ?: ""
                                if (done > 0) {
                                    progress.progress = done
                                    status.text = "$done dari 6236 ayat • $label"
                                }
                                if (info.state == androidx.work.WorkInfo.State.SUCCEEDED) {
                                    status.text = "Semua aset terinstal. NurQalam 100% offline."
                                    sheet.dismiss()
                                }
                            }
                        return@launch
                    }
                    withContext(Dispatchers.IO) {
                        if (false) Unit else {
                            repo.surahList()
                            runOnUiThread {
                                status.text = "Teks Al-Qur'an tersimpan. Audio diunduh per ayat saat diputar."
                            }
                        }
                    }
                    if (semua) {
                        status.text = "Semua aset terinstal. NurQalam 100% offline."
                        sheet.dismiss()
                    }
                } catch (e: Exception) {
                    status.text = "Unduhan terputus (${e.message}). Buka lagi app untuk melanjutkan, yang sudah terunduh tidak diulang."
                }
            }
        }
        sheet = NoorSheet(
            this, "Unduh Aset Offline",
            "Konten diunduh pertama kali ke folder khusus aplikasi " +
                "(tidak terbaca file manager): teks Al-Qur'an 114 surah " +
                "(±3,8 MB), sesudah itu offline. Audio murottal tidak " +
                "diunduh sekarang — nanti pas buka ayat diputar dari URL " +
                "versi kecil 64 kbps lalu otomatis tercache. " +
                "Doa & panduan sudah ada di dalam aplikasi."
        )
            .add(progress).add(status)
            .add(NoorButton(this, "Unduh Konten Sekarang") { mulaiUnduh(semua = false) })
            .add(NoorButton(this, "Unduh Konten + Audio Semua", NoorButtonStyle.TONAL) {
                mulaiUnduh(semua = true)
            })
            .tonal("Nanti Saja")
        sheet.show()
    }
}
