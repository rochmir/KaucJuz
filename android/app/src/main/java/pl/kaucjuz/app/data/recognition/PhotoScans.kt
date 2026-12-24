package pl.kaucjuz.app.data.recognition

import android.graphics.Bitmap
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import pl.kaucjuz.app.data.training.TrainingMetadata
import pl.kaucjuz.app.data.training.TrainingPhotoQueue
import java.util.UUID
import java.util.concurrent.atomic.AtomicBoolean
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Jedno zdjęcie bonu: odczyt, a po nim przygotowanie zdjęcia do nauki ([stage], tylko gdy odczytano kod).
 * Zdjęcie można raz oddać ([commit]) albo odrzucić ([discard]); liczy się pierwsze wywołanie.
 */
internal class PhotoScan<P : Any>(
    private val scope: CoroutineScope,
    read: suspend () -> RecognizedVoucher?,
    stage: suspend (RecognizedVoucher?) -> P?,
    private val drop: (P) -> Unit,
) {
    private val codeRead = CompletableDeferred<Boolean>()
    private val closed = AtomicBoolean()
    private val result = scope.async { quietly { read() } }
    private val photo = scope.async {
        val recognized = result.await()
        if (codeRead.await()) quietly { stage(recognized) } else null
    }

    suspend fun result(): RecognizedVoucher? = result.await()

    fun codeRead(success: Boolean) {
        codeRead.complete(success)
    }

    fun commit(send: suspend (P) -> Unit) {
        if (closed.compareAndSet(false, true)) scope.launch { photo.await()?.let { send(it) } }
    }

    fun discard() {
        if (!closed.compareAndSet(false, true)) return
        codeRead.complete(false)
        scope.launch { photo.await()?.let(drop) }
    }

    /** Odczyt to tylko pomoc: przy każdym błędzie (także braku biblioteki dla procesora) zostaje sam kod. */
    private suspend fun <T> quietly(block: suspend () -> T?): T? = try {
        block()
    } catch (e: CancellationException) {
        throw e
    } catch (_: Throwable) {
        null
    }
}

/** Odczyt w tle, niezależny od ekranu: formularz otwiera się od razu, a pola dochodzą po chwili. */
@Singleton
class PhotoScans @Inject constructor(
    private val recognizer: VoucherRecognizer,
    private val trainingQueue: TrainingPhotoQueue,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    @Volatile
    private var current: Pair<String, PhotoScan<TrainingPhotoQueue.StagedPhoto>>? = null

    private fun find(id: String?) = current?.takeIf { it.first == id }?.second

    fun warmUp() {
        scope.launch {
            try {
                recognizer.warmUp()
            } catch (_: Throwable) {
                // np. brak biblioteki dla procesora telefonu: zostaje sam skan kodu
            }
        }
    }

    /** Zaczyna odczyt i zwraca identyfikator skanu dla formularza. Poprzedni niezapisany skan przepada. */
    fun start(bitmap: Bitmap, rotationDegrees: Int): String {
        current?.second?.discard()
        val id = UUID.randomUUID().toString()
        current = id to PhotoScan(
            scope,
            read = { recognizer.recognize(bitmap, rotationDegrees) },
            // Na serwer idzie całe zdjęcie w kolorze, obrócone tak jak przy odczycie, żeby ramki pasowały.
            stage = { trainingQueue.stage(bitmap, it?.layout?.rotation ?: rotationDegrees, it?.layout) },
            drop = trainingQueue::discard,
        )
        return id
    }

    /** Czy na zdjęciu był kod bonu; bez niego zdjęcie nie trafia do nauki. */
    fun codeRead(id: String?, success: Boolean) {
        find(id)?.codeRead(success)
    }

    /** Odczytane pola; null, gdy się nie udało albo skan należy do innego uruchomienia aplikacji. */
    suspend fun result(id: String): RecognizedVoucher? = withTimeoutOrNull(30_000) { find(id)?.result() }

    /** Po zapisaniu bonu z tego skanu; czeka w tle na koniec odczytu. */
    fun commit(id: String, metadata: TrainingMetadata) {
        find(id)?.commit { trainingQueue.commit(it, metadata) }
    }

    fun discard(id: String?) {
        find(id)?.discard()
    }
}
