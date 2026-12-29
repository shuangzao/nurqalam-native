package my.id.nurqalam.app.data

import android.content.Context

/**
 * WorkManager.getInstance() melempar IllegalStateException bila
 * auto-init provider belum jalan (terbukti menjatuhkan Pengaturan
 * di Robolectric). Ambil dengan aman; inisialisasi manual hanya
 * saat benar-benar dibutuhkan pengguna, bukan saat startup.
 */
fun Context.workManagerOrNull(): androidx.work.WorkManager? =
    runCatching { androidx.work.WorkManager.getInstance(this) }.getOrNull()

fun Context.workManagerOrInit(): androidx.work.WorkManager? =
    workManagerOrNull() ?: runCatching {
        androidx.work.WorkManager.initialize(
            applicationContext,
            androidx.work.Configuration.Builder().build())
        androidx.work.WorkManager.getInstance(applicationContext)
    }.getOrNull()
