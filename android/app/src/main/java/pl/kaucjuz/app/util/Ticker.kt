package pl.kaucjuz.app.util

import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

/** Strumień „teraz” (epoch ms) emitowany od razu i potem co [periodMs] - odświeża widoki zależne od czasu. */
fun minuteTicker(
    periodMs: Long = 60_000L,
    clock: () -> Long = System::currentTimeMillis,
): Flow<Long> = flow {
    while (true) {
        emit(clock())
        delay(periodMs)
    }
}
