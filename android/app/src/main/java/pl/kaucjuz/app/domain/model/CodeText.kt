package pl.kaucjuz.app.domain.model

private val AIM_SYMBOLOGY_REGEX = Regex("""^\][A-Za-z][0-9A-Za-z]""")

/**
 * Usuwa identyfikator symbologii AIM z początku (regex ^\][A-Za-z][0-9A-Za-z], np. "]C1", "]E0", "]Q3", "]d2"),
 * znaki GS (\u001D) z początku i końca, oraz białe znaki (trim).
 */
fun stripSymbologyPrefix(raw: String): String {
    var text = raw.trim { it <= ' ' || it == '\u001D' }
    text = text.replace(AIM_SYMBOLOGY_REGEX, "")
    return text.trim { it <= ' ' || it == '\u001D' }
}
