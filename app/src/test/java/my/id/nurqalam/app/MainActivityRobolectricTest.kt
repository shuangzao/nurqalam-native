package my.id.nurqalam.app

import android.view.ViewGroup
import android.widget.ScrollView
import androidx.fragment.app.Fragment
import androidx.test.core.app.ActivityScenario
import my.id.nurqalam.app.presentation.ContentDetailFragment
import my.id.nurqalam.app.presentation.HaditsDetailFragment
import my.id.nurqalam.app.presentation.HaditsFragment
import my.id.nurqalam.app.presentation.IbadahFragment
import my.id.nurqalam.app.presentation.MainActivity
import my.id.nurqalam.app.presentation.PengaturanFragment
import my.id.nurqalam.app.presentation.QiblaFragment
import my.id.nurqalam.app.presentation.RamadhanFragment
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper
import org.robolectric.shadows.ShadowSystemClock
import java.time.Duration

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class MainActivityRobolectricTest {
    @Test
    fun launch_homeAdded_containerNotEmpty() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            ShadowLooper.idleMainLooper()
            scenario.onActivity { activity ->
                val container = activity.findViewById<ViewGroup>(R.id.container)
                assertTrue("container kosong saat launch", container.childCount > 0)
                assertTrue(activity.supportFragmentManager.fragments.isNotEmpty())
            }
        }
    }

    @Test
    fun bottomNav_clickEachTab_visibleFragmentChanges() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            ShadowLooper.idleMainLooper()
            scenario.onActivity { activity ->
                val nav = activity.findViewById<ViewGroup>(R.id.bottom_nav_items)
                assertTrue("bottom nav kosong", nav.childCount >= 4)
                val seen = mutableListOf<String>()
                for (i in 0 until nav.childCount) {
                    ShadowSystemClock.advanceBy(Duration.ofMillis(500))
                    nav.getChildAt(i).performClick()
                    ShadowLooper.idleMainLooper()
                    activity.supportFragmentManager.executePendingTransactions()
                    val visible = activity.supportFragmentManager.fragments
                        .filter { it.isVisible }
                    val diag = activity.supportFragmentManager.fragments.joinToString {
                        "${it.javaClass.simpleName}(added=${it.isAdded}," +
                            "hidden=${it.isHidden},visible=${it.isVisible}," +
                            "viewVis=${it.view?.visibility},alpha=${it.view?.alpha})"
                    }
                    System.out.println("TABDIAG tab=$i $diag")
                    assertEquals(
                        "tab $i: harus tepat 1 fragment terlihat, dapat $diag",
                        1, visible.size)
                    seen += visible[0].javaClass.simpleName
                }
                ShadowSystemClock.advanceBy(Duration.ofMillis(500))
                nav.getChildAt(0).performClick()
                ShadowLooper.idleMainLooper()
                val visible = activity.supportFragmentManager.fragments
                    .filter { it.isVisible }
                assertEquals(1, visible.size)
                assertEquals(seen[0], visible[0].javaClass.simpleName)
                assertTrue(
                    "semua tab harus halaman berbeda: $seen",
                    seen.distinct().size == seen.size)
            }
        }
    }

    /**
     * Regresi Sentry v2.6.1: layout dengan id "root" pada LinearLayout
     * di dalam ScrollView membuat binding.root menunjuk anak itu,
     * sehingga FragmentManager crash "child already has a parent"
     * saat addView. Semua fragment terdampak harus bisa di-push,
     * view-nya ScrollView utuh dan menempel di container.
     */
    @Test
    fun push_previouslyCrashingFragments_noChildParentCrash() {
        val fragments: List<() -> Fragment> = listOf(
            { QiblaFragment() },
            { PengaturanFragment() },
            { HaditsFragment() },
            { HaditsDetailFragment.newInstance(
                my.id.nurqalam.app.data.Repository.HadithItem(
                    "Bukhari", 1, "arab", "arti")) },
            { ContentDetailFragment.newInstance("Judul", "arab", "isi") },
            { IbadahFragment() },
            { RamadhanFragment() }
        )
        for (make in fragments) {
            ActivityScenario.launch(MainActivity::class.java).use { scenario ->
                ShadowLooper.idleMainLooper()
                scenario.onActivity { activity ->
                    val f = make()
                    activity.push(f)
                    ShadowLooper.idleMainLooper()
                    activity.supportFragmentManager
                        .executePendingTransactions()
                    val container = activity.findViewById<ViewGroup>(
                        R.id.container)
                    assertTrue(
                        "${f.javaClass.simpleName} tidak added",
                        f.isAdded)
                    assertTrue(
                        "${f.javaClass.simpleName} view bukan ScrollView: " +
                            "${f.view?.javaClass?.simpleName}",
                        f.view is ScrollView)
                    assertEquals(
                        "${f.javaClass.simpleName} parent bukan container",
                        container, f.view?.parent)
                }
            }
        }
    }
}
