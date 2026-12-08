package me.zssu.ime.ime

/**
 * Full-width numbers typed with Shift + 無変換 + a number-row key, and the candidates built from them:
 * the number followed by 時, 分, 月 or 日, in that order, keeping only the units that can really take it.
 */
internal object NumberUnits {
    private val fullWidthDigits = "０１２３４５６７８９"

    /** Linux scan codes of the number row 1..9, 0 (ぬ ふ あ う え お や ゆ よ わ). */
    private val digitByScan = mapOf(2 to 1, 3 to 2, 4 to 3, 5 to 4, 6 to 5, 7 to 6, 8 to 7, 9 to 8, 10 to 9, 11 to 0)

    /** The full-width digit printed above the key with this scan code, or null for any other key. */
    fun digitForScan(scanCode: Int): String? = digitByScan[scanCode]?.let { fullWidthDigits[it].toString() }

    fun isFullWidthNumber(text: String): Boolean = text.isNotEmpty() && text.all { it in fullWidthDigits }

    private fun digitValue(c: Char, allowHalfWidth: Boolean): Int =
        fullWidthDigits.indexOf(c).takeIf { it >= 0 } ?: if (allowHalfWidth && c in '0'..'9') c - '0' else -1

    private class Unit(val label: String, val range: IntRange)

    // 24時 is kept: it is written as the end of the day.
    private val units = listOf(Unit("時", 0..24), Unit("分", 0..59), Unit("月", 1..12), Unit("日", 1..31))

    /**
     * "１２" -> １２時 １２分 １２月 １２日. Empty when [text] is not a number of one or two digits.
     * Half-width digits count only with [allowHalfWidth] (the number plane, which types them), and the
     * candidates then keep the digits as typed.
     */
    fun candidates(text: String, allowHalfWidth: Boolean = false): List<String> {
        if (text.isEmpty() || text.length > 2) return emptyList()
        val digits = text.map { digitValue(it, allowHalfWidth) }
        if (digits.any { it < 0 }) return emptyList()
        val value = digits.fold(0) { sum, d -> sum * 10 + d }
        return units.filter { value in it.range }.map { text + it.label }
    }
}
