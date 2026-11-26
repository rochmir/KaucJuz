package pl.kaucjuz.app.domain.model

import org.junit.Assert.assertEquals
import org.junit.Test

class CodeTextTest {

    @Test
    fun `stripSymbologyPrefix removes Code 128 prefix C1`() {
        assertEquals("1234567890", stripSymbologyPrefix("]C11234567890"))
    }

    @Test
    fun `stripSymbologyPrefix removes EAN prefix E0`() {
        assertEquals("5901234567890", stripSymbologyPrefix("]E05901234567890"))
    }

    @Test
    fun `stripSymbologyPrefix removes QR prefix Q3`() {
        assertEquals("https://kaucjuz.pl", stripSymbologyPrefix("]Q3https://kaucjuz.pl"))
    }

    @Test
    fun `stripSymbologyPrefix removes DataMatrix prefix d2`() {
        assertEquals("DATAMATRIX_PAYLOAD", stripSymbologyPrefix("]d2DATAMATRIX_PAYLOAD"))
    }

    @Test
    fun `stripSymbologyPrefix removes leading and trailing GS characters and whitespace`() {
        assertEquals("CLEAN_CODE", stripSymbologyPrefix("\u001D]C1CLEAN_CODE\u001D"))
        assertEquals("CLEAN_CODE", stripSymbologyPrefix("  \u001D]C1CLEAN_CODE\u001D  "))
        assertEquals("CLEAN_CODE", stripSymbologyPrefix("\u001D\u001DCLEAN_CODE\u001D"))
    }

    @Test
    fun `stripSymbologyPrefix leaves clean codes unchanged`() {
        assertEquals("1234567890", stripSymbologyPrefix("1234567890"))
        assertEquals("ABC-XYZ-123", stripSymbologyPrefix("  ABC-XYZ-123  "))
    }

    @Test
    fun `stripSymbologyPrefix handles empty and short strings`() {
        assertEquals("", stripSymbologyPrefix(""))
        assertEquals("", stripSymbologyPrefix("   "))
        assertEquals("]C", stripSymbologyPrefix("]C"))
        assertEquals("]12", stripSymbologyPrefix("]12"))
    }
}
