package pl.kaucjuz.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import pl.kaucjuz.app.util.formatGrosze
import pl.kaucjuz.app.util.parseKwotaDoGroszy

class MoneyTest {

    @Test
    fun formatGrosze_formatsStandardValues() {
        assertEquals("6,00 zł", formatGrosze(600))
        assertEquals("6,50 zł", formatGrosze(650))
        assertEquals("0,50 zł", formatGrosze(50))
        assertEquals("0,05 zł", formatGrosze(5))
        assertEquals("0,01 zł", formatGrosze(1))
        assertEquals("500,00 zł", formatGrosze(50000))
        assertEquals("123,45 zł", formatGrosze(12345))
    }

    @Test
    fun parseKwotaDoGroszy_validInputs() {
        assertEquals(650, parseKwotaDoGroszy("6,5"))
        assertEquals(650, parseKwotaDoGroszy("6.50"))
        assertEquals(650, parseKwotaDoGroszy("6,50"))
        assertEquals(600, parseKwotaDoGroszy("6"))
        assertEquals(50, parseKwotaDoGroszy("0,5"))
        assertEquals(50, parseKwotaDoGroszy("0.50"))
        assertEquals(5, parseKwotaDoGroszy("0.05"))
        assertEquals(1, parseKwotaDoGroszy("0.01"))
        assertEquals(50000, parseKwotaDoGroszy("500"))
        assertEquals(50000, parseKwotaDoGroszy("500,00"))
        assertEquals(650, parseKwotaDoGroszy("  6,5 zł  "))
        assertEquals(650, parseKwotaDoGroszy("6.5 PLN"))
    }

    @Test
    fun parseKwotaDoGroszy_invalidInputs() {
        // Poniżej minimum (1 grosz)
        assertNull(parseKwotaDoGroszy("0"))
        assertNull(parseKwotaDoGroszy("0,00"))
        assertNull(parseKwotaDoGroszy("0.00"))
        assertNull(parseKwotaDoGroszy("-5"))

        // Powyżej maksimum (50000 groszy = 500,00 zł)
        assertNull(parseKwotaDoGroszy("500,01"))
        assertNull(parseKwotaDoGroszy("501"))
        assertNull(parseKwotaDoGroszy("1000"))

        // Błędny format / znaki
        assertNull(parseKwotaDoGroszy("abc"))
        assertNull(parseKwotaDoGroszy(""))
        assertNull(parseKwotaDoGroszy("   "))
        assertNull(parseKwotaDoGroszy("6.123"))
        assertNull(parseKwotaDoGroszy("6..5"))
        assertNull(parseKwotaDoGroszy("42949673"))
        assertNull(parseKwotaDoGroszy("-0,5"))
        assertNull(parseKwotaDoGroszy("+6"))
    }
}
