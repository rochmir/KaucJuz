package pl.kaucjuz.app.ui.screens.voucher

import android.graphics.Bitmap
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.MultiFormatWriter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import pl.kaucjuz.app.domain.model.CodeKind
import pl.kaucjuz.app.domain.model.stripSymbologyPrefix

sealed interface BarcodeResult {
    data object Loading : BarcodeResult
    data object Empty : BarcodeResult
    data class Success(val bitmap: ImageBitmap) : BarcodeResult
    data class Error(val message: String) : BarcodeResult
}

object BarcodeGenerator {

    fun formatFor(kind: CodeKind): BarcodeFormat = when (kind) {
        CodeKind.QR -> BarcodeFormat.QR_CODE
        CodeKind.BARCODE -> BarcodeFormat.CODE_128
    }

    suspend fun generate(
        code: String,
        format: BarcodeFormat,
        width: Int,
        height: Int,
    ): BarcodeResult = withContext(Dispatchers.Default) {
        val clean = stripSymbologyPrefix(code)
        if (clean.isBlank()) return@withContext BarcodeResult.Empty

        val hints = mapOf(
            EncodeHintType.MARGIN to if (format == BarcodeFormat.QR_CODE) 1 else 0,
            EncodeHintType.CHARACTER_SET to "UTF-8",
        )
        val writer = MultiFormatWriter()

        val bitMatrix = try {
            writer.encode(clean, format, width, height, hints)
        } catch (e: Exception) {
            // Spróbuj CODE_128 w przypadku błędu formatu
            if (format != BarcodeFormat.CODE_128) {
                try {
                    writer.encode(clean, BarcodeFormat.CODE_128, width, height, hints)
                } catch (fallbackError: Exception) {
                    return@withContext BarcodeResult.Error(fallbackError.message ?: "Błąd generowania kodu")
                }
            } else {
                return@withContext BarcodeResult.Error(e.message ?: "Błąd generowania kodu")
            }
        }

        try {
            val bmWidth = bitMatrix.width
            val bmHeight = bitMatrix.height
            val pixels = IntArray(bmWidth * bmHeight)
            for (y in 0 until bmHeight) {
                val offset = y * bmWidth
                for (x in 0 until bmWidth) {
                    pixels[offset + x] = if (bitMatrix.get(x, y)) 0xFF000000.toInt() else 0xFFFFFFFF.toInt()
                }
            }
            val bitmap = Bitmap.createBitmap(bmWidth, bmHeight, Bitmap.Config.ARGB_8888)
            bitmap.setPixels(pixels, 0, bmWidth, 0, 0, bmWidth, bmHeight)
            BarcodeResult.Success(bitmap.asImageBitmap())
        } catch (e: Exception) {
            BarcodeResult.Error(e.message ?: "Błąd tworzenia obrazu kodu")
        }
    }
}
