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
import my.id.nurqalam.app.data.Updater
import my.id.nurqalam.app.databinding.ActivityMainBinding

class MainActivity : AppCompatActivity() {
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
}
