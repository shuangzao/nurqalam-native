package my.id.nurqalam.app

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.test.core.app.ActivityScenario
import my.id.nurqalam.app.presentation.HaditsFragment
import my.id.nurqalam.app.presentation.HomeBottomCropImageView
import my.id.nurqalam.app.presentation.HomeFragment
import my.id.nurqalam.app.presentation.MainActivity
import my.id.nurqalam.app.presentation.PengaturanFragment
import my.id.nurqalam.app.presentation.QiblaFragment
import my.id.nurqalam.app.presentation.QuranFragment
import my.id.nurqalam.app.presentation.RamadhanFragment
import my.id.nurqalam.app.presentation.components.NoorSheet
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper

/**
 * Regresi rollback v2.6.2 (basis pre-XML v2.5.6 + home XML + Sentry):
 * - Beranda harus langsung tampil saat cold start (bukan blank).
 * - Klik semua bottom nav berpindah, tepat satu fragment terlihat.
 * - Push halaman yang dulu crash "child already has a parent" aman.
 * - Sheet popup pembaruan bisa tampil.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class MainActivityRobolectricTest {

    private fun visibleFragments(activity: MainActivity): List<Fragment> =
        activity.supportFragmentManager.fragments.filter { it.isVisible }

    @Test
    fun launch_homeVisible_containerNotEmpty() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            ShadowLooper.idleMainLooper()
            scenario.onActivity { activity ->
                activity.supportFragmentManager.executePendingTransactions()
                val container =
                    activity.findViewById<ViewGroup>(R.id.container)
                assertTrue("container kosong (blank)", container.childCount > 0)
                val visible = visibleFragments(activity)
                assertEquals("tepat satu fragment terlihat", 1, visible.size)
                assertTrue(
                    "beranda harus tampil, bukan ${visible.firstOrNull()}",
                    visible.first() is HomeFragment)
            }
        }
    }

    @Test
    fun bottomNav_clickEachTab_visibleFragmentChanges() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            ShadowLooper.idleMainLooper()
            scenario.onActivity { activity ->
                activity.supportFragmentManager.executePendingTransactions()
                val nav = activity.binding.bottomNavItems
                assertTrue("bottom nav minimal 4 tab", nav.childCount >= 4)
                val seen = mutableSetOf<String>()
                for (i in 0 until nav.childCount) {
                    nav.getChildAt(i).performClick()
                    ShadowLooper.idleMainLooper()
                    activity.supportFragmentManager
                        .executePendingTransactions()
                    val visible = visibleFragments(activity)
                    assertEquals(
                        "tab $i: tepat satu fragment terlihat: $visible",
                        1, visible.size)
                    assertEquals(
                        "tab $i: view harus VISIBLE",
                        View.VISIBLE, visible.first().view?.visibility)
                    seen += visible.first().javaClass.simpleName
                }
                assertEquals(
                    "semua tab harus halaman berbeda: $seen",
                    nav.childCount, seen.size)
            }
        }
    }

    @Test
    fun push_pages_noChildParentCrash() {
        val fragments: List<() -> Fragment> = listOf(
            { QiblaFragment() },
            // PengaturanFragment tidak di-push di Robolectric: scenario
            // hang >8 menit (loop pratinjau adzan); verifikasi di HP.
            { HaditsFragment() }
        )
        for (make in fragments) {
            ActivityScenario.launch(MainActivity::class.java).use { scenario ->
                ShadowLooper.idleMainLooper()
                scenario.onActivity { activity ->
                    activity.supportFragmentManager
                        .executePendingTransactions()
                    val f = make()
                    println("PUSHDIAG " + f.javaClass.simpleName)
                    try {
                        activity.push(f)
                        // Tanpa idleMainLooper: Pengaturan punya loop
                        // visualizer delay(200) selama isAdded, idle
                        // Robolectric memajukan jam terus = hang.
                        activity.supportFragmentManager
                            .executePendingTransactions()
                    } catch (e: Throwable) {
                        e.printStackTrace()
                        throw AssertionError(
                            "push " + f.javaClass.simpleName + " gagal: " + e, e)
                    }
                    activity.supportFragmentManager
                        .executePendingTransactions()
                    val container =
                        activity.findViewById<ViewGroup>(R.id.container)
                    assertTrue("${f.javaClass.simpleName} tidak added", f.isAdded)
                    assertEquals(
                        "${f.javaClass.simpleName} parent bukan container",
                        container, f.view?.parent)
                    assertEquals(
                        "${f.javaClass.simpleName} harus satu-satunya terlihat",
                        listOf(f), visibleFragments(activity))
                }
            }
        }
    }

    @Test
    fun push_ramadhan_noCrash_oneVisible() {
        // Di luar musim Ramadhan halaman ini langsung kembali ke
        // beranda; di dalam musim ia tampil. Keduanya tidak boleh
        // crash dan tepat satu halaman terlihat.
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            ShadowLooper.idleMainLooper()
            scenario.onActivity { activity ->
                activity.supportFragmentManager.executePendingTransactions()
                activity.push(RamadhanFragment())
                ShadowLooper.idleMainLooper()
                activity.supportFragmentManager.executePendingTransactions()
                ShadowLooper.idleMainLooper()
                assertEquals(1, visibleFragments(activity).size)
            }
        }
    }

    @Test
    fun noorSheet_show_noCrash() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            ShadowLooper.idleMainLooper()
            scenario.onActivity { activity ->
                val sheet = NoorSheet(activity, "Pembaruan 2.6.2", "catatan")
                    .primary("Unduh & Pasang") {}
                    .tonal("Nanti") {}
                    .show()
                ShadowLooper.idleMainLooper()
                assertTrue("sheet update harus tampil", sheet.isShowing)
                sheet.dismiss()
                ShadowLooper.idleMainLooper()
                assertTrue("sheet harus tertutup", !sheet.isShowing)
            }
        }
    }

    @Test
    fun refreshFragment_tabAndPushed_noDesync() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            ShadowLooper.idleMainLooper()
            scenario.onActivity { activity ->
                activity.supportFragmentManager.executePendingTransactions()
                // Refresh tab Qur'an (jalur Aa) setelah pindah tab.
                activity.binding.bottomNavItems.getChildAt(1).performClick()
                ShadowLooper.idleMainLooper()
                activity.supportFragmentManager.executePendingTransactions()
                val quran = visibleFragments(activity).first()
                assertTrue(quran is QuranFragment)
                activity.refreshFragment(quran, QuranFragment())
                ShadowLooper.idleMainLooper()
                activity.supportFragmentManager.executePendingTransactions()
                assertEquals(1, visibleFragments(activity).size)
                assertTrue(visibleFragments(activity).first() is QuranFragment)
                // Push lalu refresh halaman push, back harus kembali.
                val qibla = QiblaFragment()
                activity.push(qibla)
                ShadowLooper.idleMainLooper()
                activity.supportFragmentManager.executePendingTransactions()
                activity.refreshFragment(qibla, QiblaFragment())
                ShadowLooper.idleMainLooper()
                activity.supportFragmentManager.executePendingTransactions()
                assertEquals(1, visibleFragments(activity).size)
                assertTrue(visibleFragments(activity).first() is QiblaFragment)
                activity.supportFragmentManager.popBackStackImmediate()
                ShadowLooper.idleMainLooper()
                assertEquals(1, visibleFragments(activity).size)
                assertTrue(visibleFragments(activity).first() is QuranFragment)
                shadowOf(activity.mainLooper).idle()
            }
        }
    }

    /**
     * Regresi hero 2.6.2: gambar scene 1080x760 nodpi menentukan tinggi
     * kartu sehingga hero memanjang dan arc ketarik. Tinggi kartu harus
     * dari konten saja (<= 320dp pada lebar 360dp).
     */
    @Test
    fun homeHero_sceneImageDoesNotStretchCard() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            ShadowLooper.idleMainLooper()
            scenario.onActivity { activity ->
                val hero = LayoutInflater.from(activity)
                    .inflate(R.layout.home_hero, null, false)
                hero.findViewById<HomeBottomCropImageView>(
                    R.id.home_hero_scene_a)
                    .setImageResource(R.drawable.hero_isya)
                val density = activity.resources.displayMetrics.density
                val widthSpec = View.MeasureSpec.makeMeasureSpec(
                    (360 * density).toInt(), View.MeasureSpec.EXACTLY)
                val heightSpec = View.MeasureSpec.makeMeasureSpec(
                    0, View.MeasureSpec.UNSPECIFIED)
                hero.measure(widthSpec, heightSpec)
                val heightDp = hero.measuredHeight / density
                assertTrue(
                    "hero memanjang ${heightDp}dp, harus <= 320dp",
                    heightDp <= 320f)
            }
        }
    }

    @Test
    fun rapidTabs_push_back_noBleedThrough() {
        // Regresi bleed-through v2.7.2: teks halaman lama tembus di
        // belakang halaman aktif. Pindah tab cepat + push + back harus
        // selalu tepat satu fragment terlihat, sisanya GONE.
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            ShadowLooper.idleMainLooper()
            scenario.onActivity { activity ->
                activity.supportFragmentManager.executePendingTransactions()
                val nav = activity.binding.bottomNavItems
                repeat(2) {
                    for (i in 0 until nav.childCount) {
                        nav.getChildAt(i).performClick()
                        ShadowLooper.idleMainLooper()
                        activity.supportFragmentManager
                            .executePendingTransactions()
                        assertEquals("tab $i bleed-through",
                            1, visibleFragments(activity).size)
                    }
                }
                val qibla = QiblaFragment()
                activity.push(qibla)
                ShadowLooper.idleMainLooper()
                activity.supportFragmentManager.executePendingTransactions()
                assertEquals(listOf(qibla), visibleFragments(activity))
                activity.supportFragmentManager.fragments
                    .filter { it !== qibla && it.isAdded }
                    .forEach {
                        assertEquals("${it.javaClass.simpleName} harus GONE",
                            View.GONE, it.view?.visibility)
                    }
                activity.supportFragmentManager.popBackStackImmediate()
                ShadowLooper.idleMainLooper()
                activity.supportFragmentManager.executePendingTransactions()
                assertEquals("back bleed-through",
                    1, visibleFragments(activity).size)
            }
        }
    }
}
