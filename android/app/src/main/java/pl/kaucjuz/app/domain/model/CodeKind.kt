package pl.kaucjuz.app.domain.model

/** Uproszczony typ kodu: kreskowy albo QR. */
enum class CodeKind(val apiValue: String) {
    BARCODE("CODE_128"),
    QR("QR_CODE");

    companion object {
        /** Stare wartości QR_CODE/DATA_MATRIX/PDF_417 -> QR, wszystko inne (także null) -> kreskowy. */
        fun fromApi(value: String?): CodeKind = when (value?.trim()?.uppercase()) {
            "QR_CODE", "DATA_MATRIX", "PDF_417" -> QR
            else -> BARCODE
        }
    }
}
