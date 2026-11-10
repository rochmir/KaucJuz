package pl.kaucjuz.app.data.sync

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import pl.kaucjuz.app.data.remote.ApiResult
import pl.kaucjuz.app.data.repository.NetworkRepository
import pl.kaucjuz.app.data.repository.VoucherRepository
import pl.kaucjuz.app.data.session.SessionStore

@HiltWorker
class SyncWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted workerParams: WorkerParameters,
    private val networkRepository: NetworkRepository,
    private val voucherRepository: VoucherRepository,
    private val sessionStore: SessionStore
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        if (sessionStore.currentSession == null) {
            return Result.success()
        }

        val networkResult = networkRepository.refresh()
        val voucherResult = voucherRepository.sync()

        return if (networkResult is ApiResult.NetworkError || voucherResult is ApiResult.NetworkError) {
            Result.retry()
        } else {
            Result.success()
        }
    }
}
