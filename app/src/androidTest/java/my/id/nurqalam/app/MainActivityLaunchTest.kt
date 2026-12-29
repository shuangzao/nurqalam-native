package my.id.nurqalam.app

import android.view.ViewGroup
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import my.id.nurqalam.app.presentation.MainActivity
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MainActivityLaunchTest {
    @Test
    fun launch_containerNotEmpty_homeAdded() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val container = activity.findViewById<ViewGroup>(R.id.container)
                assertTrue("container kosong saat launch (blank)", container.childCount > 0)
                assertTrue(activity.supportFragmentManager.fragments.isNotEmpty())
            }
        }
    }
}
