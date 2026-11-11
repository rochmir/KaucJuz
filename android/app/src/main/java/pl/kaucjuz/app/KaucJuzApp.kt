package pl.kaucjuz.app

import android.app.Application
import androidx.hilt.work.HiltWorkerFactory
import androidx.work.Configuration
import dagger.Lazy
import dagger.hilt.android.HiltAndroidApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import pl.kaucjuz.app.data.repository.AuthRepository
import pl.kaucjuz.app.data.session.SessionStore
import pl.kaucjuz.app.data.training.TrainingPhotoQueue
import pl.kaucjuz.app.data.sync.SyncScheduler
import javax.inject.Inject

/** Klasa aplikacji: start Hilt oraz fabryka workerów WorkManagera. */
@HiltAndroidApp
class KaucJuzApp : Application(), Configuration.Provider {

    @Inject
    lateinit var workerFactory: HiltWorkerFactory

    @Inject
    lateinit var sessionStore: Lazy<SessionStore>

    @Inject
    lateinit var syncScheduler: Lazy<SyncScheduler>

    @Inject
    lateinit var authRepository: Lazy<AuthRepository>

    @Inject
    lateinit var trainingPhotoQueue: Lazy<TrainingPhotoQueue>

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder()
            .setWorkerFactory(workerFactory)
            .build()

    override fun onCreate() {
        super.onCreate()
        appScope.launch {
            authRepository.get().startSessionWatcher(this)
            if (sessionStore.get().hasSession()) {
                syncScheduler.get().schedulePeriodic()
                trainingPhotoQueue.get().schedule()
            }
        }
    }
}
