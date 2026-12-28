package my.id.nurqalam.app.data

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * WorkManager: unduh semua aset offline di background, resumable,
 * tetap jalan walau app ditutup. Progress dilaporkan ke UI popup.
 */
class AssetsWorker(ctx: Context, params: WorkerParameters) :
    CoroutineWorker(ctx, params) {
    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        try {
            Repository(applicationContext).downloadAllAssets { done, total, label ->
                setProgressAsync(
                    workDataOf("done" to done, "total" to total, "label" to label)
                )
            }
            SettingsStore.setAssetsComplete(applicationContext, true)
            Result.success()
        } catch (e: Exception) {
            Result.retry()
        }
    }
}
