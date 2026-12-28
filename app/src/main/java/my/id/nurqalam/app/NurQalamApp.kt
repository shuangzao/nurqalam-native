package my.id.nurqalam.app

import android.app.Application
import android.content.Intent
import my.id.nurqalam.app.presentation.MainActivity
import my.id.nurqalam.app.presentation.components.NoorSheet
import java.io.PrintWriter
import java.io.StringWriter

@dagger.hilt.android.HiltAndroidApp
class NurQalamApp : Application() {
    override fun onCreate() {
        super.onCreate()
        val prefs = getSharedPreferences("nurqalam", MODE_PRIVATE)
        val prev = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { t, e ->
            val sw = StringWriter(); e.printStackTrace(PrintWriter(sw))
            prefs.edit().putString("last_crash", sw.toString().take(4000)).commit()
            prev?.uncaughtException(t, e)
        }
        // Crash dialog ditampilkan MainActivity lewat checkCrash()
    }
    companion object {
        fun checkCrash(activity: MainActivity) {
            val prefs = activity.getSharedPreferences("nurqalam", MODE_PRIVATE)
            val crash = prefs.getString("last_crash", null) ?: return
            prefs.edit().remove("last_crash").apply()
            NoorSheet(activity, "NurQalam sempat tertutup", crash.take(1500))
                .primary("Salin & Tutup") {
                    val cm = activity.getSystemService(android.content.ClipboardManager::class.java)
                    cm.setPrimaryClip(android.content.ClipData.newPlainText("crash", crash))
                }.show()
        }
    }
}
