package pl.kaucjuz.app.ui.theme

import androidx.compose.ui.graphics.Color

/**
 * Bezpieczne parsowanie koloru z formatu hex (np. "#E30613" lub "E30613").
 */
fun parseNetworkColor(hex: String?, fallback: Color = Color(0xFF587066)): Color {
    if (hex.isNullOrBlank()) return fallback
    return try {
        val clean = hex.trim().removePrefix("#")
        val colorInt = when (clean.length) {
            6 -> (0xFF000000 or clean.toLong(16)).toInt()
            8 -> clean.toLong(16).toInt()
            else -> return fallback
        }
        Color(colorInt)
    } catch (_: Exception) {
        fallback
    }
}
