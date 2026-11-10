package pl.kaucjuz.app.data.sync

import kotlinx.coroutines.sync.Mutex
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SyncLock @Inject constructor() {
    val mutex = Mutex()
}
