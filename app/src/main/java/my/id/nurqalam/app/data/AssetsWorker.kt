package my.id.nurqalam.app.data

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * WorkManager: unduh semua aset offline di background, resumable,
 * tetap jalan walau app ditutup. Progres persen+detail dilaporkan ke UI;
 * gagal setelah 3x percobaan = failure jelas (bukan retry selamanya).
 */
class AssetsWorker(ctx: Context, params: WorkerParameters) :
    CoroutineWorker(ctx, params) {
    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        try {
            setProgressAsync(
                workDataOf(
                    "percent" to 0f, "detail" to "Memulai…",
                    "label" to "Menghubungi server aset…"
                )
            )
            Repository(applicationContext).downloadAllAssets(shouldStop = { isStopped }) { percent, detail, label ->
                setProgressAsync(
                    workDataOf(
                        "percent" to percent, "detail" to detail, "label" to label
                    )
                )
            }
            SettingsStore.setAssetsComplete(applicationContext, true)
            Result.success(
                workDataOf(
                    "percent" to 100f,
                    "detail" to "Konten + 6.236 audio ayat terinstal",
                    "label" to "Selesai. NurQalam 100% offline."
                )
            )
        } catch (e: java.util.concurrent.CancellationException) {
            Result.failure(workDataOf(
                "error" to "dihentikan",
                "label" to "Unduhan dihentikan. Lanjutkan kapan saja."
            ))
        } catch (e: Exception) {
            if (isStopped) Result.failure(workDataOf(
                "error" to "dihentikan",
                "label" to "Unduhan dihentikan. Lanjutkan kapan saja."
            ))
            else if (runAttemptCount < 2) Result.retry()
            else Result.failure(
                workDataOf(
                    "error" to (e.message ?: "Unduhan gagal"),
                    "label" to "Gagal. Yang sudah terunduh tersimpan, " +
                        "tekan Unduh lagi untuk melanjutkan."
                )
            )
        }
    }
}
