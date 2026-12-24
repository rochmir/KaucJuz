package pl.kaucjuz.app.data.recognition

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Rect
import com.google.android.gms.tasks.Tasks
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.Text
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.pytorch.executorch.EValue
import org.pytorch.executorch.Module
import org.pytorch.executorch.Tensor
import pl.kaucjuz.app.data.repository.NetworkRepository
import pl.kaucjuz.app.data.training.TrainingPhotoQueue
import java.io.File
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Odczyt bonu ze zdjęcia, w całości na telefonie: ML Kit czyta tekst i miejsce kodu, własna sieć
 * (ml/trenuj.py, ExecuTorch) patrzy naraz na obraz, tekst i układ, a wartości wyciąga [VoucherText].
 */
@Singleton
class VoucherRecognizer @Inject constructor(
    @ApplicationContext private val context: Context,
    private val networkRepository: NetworkRepository,
) {
    private val mutex = Mutex()
    private val textRecognizer by lazy { TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS) }
    private val barcodeScanner by lazy { BarcodeScanning.getClient() }
    private val module by lazy { Module.load(modelFile().path) }

    /** Próbny odczyt przed zdjęciem wczytuje OCR, czytnik kodów i model; bez tego pierwszy skan trwa dużo dłużej. */
    suspend fun warmUp() = withContext(Dispatchers.Default) {
        val sample = Bitmap.createBitmap(400, 200, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(sample)
        canvas.drawColor(Color.WHITE)
        canvas.drawText("SUMA 6,00 PLN", 20f, 120f, Paint().apply { textSize = 48f })
        mutex.withLock { recognize(sample, 0, emptyMap(), LocalDate.now()) }
    }

    suspend fun recognize(bitmap: Bitmap, rotationDegrees: Int): RecognizedVoucher? = withContext(Dispatchers.Default) {
        val networks = networkRepository.observeActive().first().associate { it.id to it.name }
        mutex.withLock { recognize(bitmap, rotationDegrees, networks, LocalDate.now()) }
    }

    internal fun recognize(bitmap: Bitmap, rotationDegrees: Int, networks: Map<String, String>, today: LocalDate): RecognizedVoucher? {
        // Ta sama skala co zdjęcia, na których uczyła się sieć.
        val (w, h) = TrainingPhotoQueue.scaledSize(bitmap.width, bitmap.height)
        var image = rotate(Bitmap.createScaledBitmap(bitmap, w, h, true), rotationDegrees)
        // Kod i tekst czytane równocześnie.
        var barcodes = barcodeScanner.process(InputImage.fromBitmap(image, 0))
        var lines = readLines(image)
        // Zdjęcie bokiem lub do góry nogami (np. z galerii): obracamy według kierunku tekstu.
        val turn = lines.map { it.angle }.sorted().getOrNull(lines.size / 2)?.let { (-it / 90).roundToInt() * 90 } ?: 0
        if (abs(turn) >= 90) {
            image = rotate(image, turn)
            barcodes = barcodeScanner.process(InputImage.fromBitmap(image, 0))
            lines = readLines(image)
        }
        val ocr = lines.mapNotNull { l -> l.boundingBox?.let { OcrLine(l.text, it.toBox()) } }
        if (ocr.isEmpty()) return null

        val code = Tasks.await(barcodes)
            .mapNotNull { it.boundingBox }.maxByOrNull { it.width() * it.height() }?.toBox()
        val input = VoucherFeatures.build(gray(image), ocr, code, today)
        val out = with(VoucherFeatures) {
            module.forward(
                EValue.from(Tensor.fromBlob(input.crops, longArrayOf(1, LINES.toLong(), 1, CROP_H.toLong(), CROP_W.toLong()))),
                EValue.from(Tensor.fromBlob(input.chars, longArrayOf(1, LINES.toLong(), CHARS.toLong()))),
                EValue.from(Tensor.fromBlob(input.numbers, longArrayOf(1, LINES.toLong(), NUMBERS.toLong()))),
                EValue.from(Tensor.fromBlob(input.mask, longArrayOf(1, LINES.toLong()))),
                EValue.from(Tensor.fromBlob(input.header, longArrayOf(1, 1, HEADER.toLong(), HEADER.toLong()))),
            )
        }
        val probabilities = out[0].toTensor().dataAsFloatArray
        return VoucherFeatures.assemble(
            lines = input.lines,
            all = ocr,
            probabilities = probabilities,
            networkProbabilities = out[1].toTensor().dataAsFloatArray,
            networks = networks,
            today = today,
        ).copy(
            layout = VoucherLayout(
                input.lines, probabilities, code, networks, image.width, image.height,
                rotation = rotationDegrees + if (abs(turn) >= 90) turn else 0,
            ),
        )
    }

    private fun readLines(image: Bitmap): List<Text.Line> =
        Tasks.await(textRecognizer.process(InputImage.fromBitmap(image, 0))).textBlocks.flatMap { it.lines }

    private fun rotate(bitmap: Bitmap, degrees: Int): Bitmap {
        if (degrees % 360 == 0) return bitmap
        val matrix = Matrix().apply { postRotate(degrees.toFloat()) }
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
    }

    private fun gray(bitmap: Bitmap): GrayImage {
        val rgb = IntArray(bitmap.width * bitmap.height)
        bitmap.getPixels(rgb, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
        val pixels = FloatArray(rgb.size) {
            val p = rgb[it]
            ((p shr 16 and 255) * .299f + (p shr 8 and 255) * .587f + (p and 255) * .114f) / 255f
        }
        return GrayImage(pixels, bitmap.width, bitmap.height)
    }

    private fun Rect.toBox() = Box(left.toDouble(), top.toDouble(), right.toDouble(), bottom.toDouble())

    /** ExecuTorch czyta model z pliku; kopia odświeża się po każdej instalacji aplikacji. */
    private fun modelFile(): File {
        val installed = context.packageManager.getPackageInfo(context.packageName, 0).lastUpdateTime
        val file = File(context.noBackupFilesDir, "bony-$installed.pte")
        if (!file.exists()) {
            context.noBackupFilesDir.listFiles { f -> f.name.startsWith("bony-") }?.forEach { it.delete() }
            val tmp = File(context.noBackupFilesDir, "bony-$installed.tmp")
            context.assets.open("bony/bony.pte").use { input -> tmp.outputStream().use { input.copyTo(it) } }
            check(tmp.renameTo(file)) { "Nie można zapisać modelu" }
        }
        return file
    }
}
