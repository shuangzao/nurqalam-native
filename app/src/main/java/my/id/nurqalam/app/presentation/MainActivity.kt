package my.id.nurqalam.app.presentation

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.view.View
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.fragment.app.Fragment
import my.id.nurqalam.app.R
import my.id.nurqalam.app.data.Updater
import my.id.nurqalam.app.databinding.ActivityMainBinding

class MainActivity : AppCompatActivity() {
    lateinit var binding: ActivityMainBinding
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED)
            ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
        if (savedInstanceState == null) show(HomeFragment())
        binding.bottomNav.setOnItemSelectedListener { item ->
            show(when (item.itemId) {
                R.id.nav_quran -> QuranFragment()
                R.id.nav_ramadhan -> RamadhanFragment()
                R.id.nav_dzikir -> DzikirFragment()
                R.id.nav_more -> MoreFragment()
                else -> HomeFragment()
            }); true
        }
        binding.bottomNav.itemActiveIndicatorColor =
            android.content.res.ColorStateList.valueOf(
                androidx.core.content.ContextCompat.getColor(this, R.color.surface2))
        binding.fabFitur.setOnClickListener { push(LibraryFragment()) }
        Updater.check(this, manual = false)
    }
    fun show(f: Fragment) {
        supportFragmentManager.beginTransaction()
            .setCustomAnimations(android.R.anim.slide_in_left, android.R.anim.fade_out)
            .replace(R.id.container, f).commit()
    }
    fun push(f: Fragment) {
        supportFragmentManager.beginTransaction()
            .setCustomAnimations(android.R.anim.slide_in_left, android.R.anim.fade_out,
                android.R.anim.fade_in, android.R.anim.slide_out_right)
            .replace(R.id.container, f).addToBackStack(null).commit()
    }
    fun loading(on: Boolean) {
        binding.topProgress.visibility = if (on) View.VISIBLE else View.GONE
    }
}
