package my.id.nurqalam.app

import android.app.Application
import android.content.Context
import my.id.nurqalam.app.presentation.MainActivity
import my.id.nurqalam.app.presentation.components.NoorSheet
import java.io.PrintWriter
import java.io.StringWriter

@dagger.hilt.android.HiltAndroidApp
class NurQalamApp : Application() {

    /**
     * Sentry diinisialisasi MANUAL di titik paling awal yang bisa
     * dijangkau kode app: attachBaseContext, sebelum Application.onCreate
     * (Hilt) dan sebelum Activity. Auto-init provider dimatikan di
     * manifest (io.sentry.auto-init=false) supaya urutan handler pasti:
     * handler lokal dipasang DULU, lalu Sentry membungkusnya — crash
     * tercatat Sentry, lalu handler lokal menyimpan salinan untuk
     * dialog, lalu handler sistem menutup proses. Sebelumnya handler
     * lokal menimpa handler Sentry di onCreate dan crash startup di HP
     * pengguna tidak pernah sampai ke Sentry.
     */
    override fun attachBaseContext(base: Context) {
        installLocalCrashHandler(base)
        runCatching {
            io.sentry.android.core.SentryAndroid.init(base) { options ->
                options.dsn =
                    "https://28406fda8fae927839177d99c8c4fa5c@o4512683881529344.ingest.us.sentry.io/4512683886313472"
                options.tracesSampleRate = 0.0
                options.isSendDefaultPii = false
                options.isAttachScreenshot = false
                options.isAttachViewHierarchy = false
                options.flushTimeoutMillis = 5000
                options.isAnrEnabled = true
                options.anrTimeoutIntervalMillis = 4000
                options.environment = "production"
                options.release = "my.id.nurqalam.app@" +
                    runCatching {
                        base.packageManager.getPackageInfo(base.packageName, 0).versionName
                    }.getOrNull().orEmpty()
            }
        }
        super.attachBaseContext(base)
    }

    private fun installLocalCrashHandler(ctx: Context) {
        runCatching {
            val prefs = ctx.getSharedPreferences("nurqalam", MODE_PRIVATE)
            val prev = Thread.getDefaultUncaughtExceptionHandler()
            Thread.setDefaultUncaughtExceptionHandler { t, e ->
                runCatching {
                    val sw = StringWriter(); e.printStackTrace(PrintWriter(sw))
                    prefs.edit().putString("last_crash", sw.toString().take(4000)).commit()
                }
                prev?.uncaughtException(t, e)
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        // WorkManager: jangan bergantung auto-init provider saja.
        // getInstance() melempar IllegalStateException bila belum
        // terinisialisasi (terbukti di Robolectric; di HP provider
        // bisa tertunda) dan menjatuhkan Pengaturan/popup aset.
        runCatching { androidx.work.WorkManager.getInstance(this) }
            .onFailure {
                runCatching {
                    androidx.work.WorkManager.initialize(
                        this,
                        androidx.work.Configuration.Builder().build())
                }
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
