package pl.kaucjuz.app.ui.theme

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp

/** Kształty z demo: karty 20 dp, przyciski 16 dp, pola 18 dp, pigułki 999. */
object KaucShapes {
    val Card = RoundedCornerShape(20.dp)
    val Button = RoundedCornerShape(16.dp)
    val Field = RoundedCornerShape(18.dp)
    val Pill = RoundedCornerShape(999.dp)
    val Circle = CircleShape
    val BottomBar = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp)
}

val KaucMaterialShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(26.dp),
)
