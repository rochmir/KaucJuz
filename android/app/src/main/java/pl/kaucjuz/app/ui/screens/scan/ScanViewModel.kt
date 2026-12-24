package pl.kaucjuz.app.ui.screens.scan

import androidx.lifecycle.ViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import pl.kaucjuz.app.data.recognition.PhotoScans
import javax.inject.Inject

@HiltViewModel
class ScanViewModel @Inject constructor(val photoScans: PhotoScans) : ViewModel() {
    init {
        photoScans.warmUp()
    }
}
