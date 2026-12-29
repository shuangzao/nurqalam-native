package my.id.nurqalam.app

import android.view.ViewGroup
import androidx.test.core.app.ActivityScenario
import my.id.nurqalam.app.presentation.MainActivity
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper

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
}
