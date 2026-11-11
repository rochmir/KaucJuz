package pl.kaucjuz.app.ui.screens.scan

import android.graphics.Bitmap
import android.graphics.Matrix
import androidx.lifecycle.ViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import pl.kaucjuz.app.data.training.TrainingPhotoPreferences
import pl.kaucjuz.app.data.training.TrainingPhotoQueue
import javax.inject.Inject

@HiltViewModel
class ScanViewModel @Inject constructor(
    private val trainingPreferences: TrainingPhotoPreferences,
    private val trainingQueue: TrainingPhotoQueue,
) : ViewModel() {

    // Własny zasięg: zapis zdjęcia ma dokończyć się także po opuszczeniu ekranu skanera.
    private val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    /** Po udanym skanie: jeśli zgoda włączona, obraca klatkę i dodaje do kolejki. Błędy są ciche. */
    fun onScanSuccess(bitmap: Bitmap, rotationDegrees: Int) {
        ioScope.launch {
            try {
                if (!trainingPreferences.isEnabled()) return@launch
                val (w, h) = TrainingPhotoQueue.scaledSize(bitmap.width, bitmap.height)
                val small = if (w != bitmap.width || h != bitmap.height) {
                    Bitmap.createScaledBitmap(bitmap, w, h, true)
                } else {
                    bitmap
                }
                val upright = if (rotationDegrees % 360 != 0) {
                    val matrix = Matrix().apply { postRotate(rotationDegrees.toFloat()) }
                    Bitmap.createBitmap(small, 0, 0, small.width, small.height, matrix, true)
                } else {
                    small
                }
                if (small !== bitmap && small !== upright) small.recycle()
                try {
                    trainingQueue.enqueue(upright)
                } finally {
                    if (upright !== bitmap) upright.recycle()
                }
            } catch (_: Throwable) {
            }
        }
    }
}
