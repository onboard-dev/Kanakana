package me.zssu.ime.ime

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NumberUnitsTest {
    @Test fun numberRowKeysGiveFullWidthDigits() {
        assertEquals("１", NumberUnits.digitForScan(2))
        assertEquals("９", NumberUnits.digitForScan(10))
        assertEquals("０", NumberUnits.digitForScan(11))
        assertNull(NumberUnits.digitForScan(12))
        assertNull(NumberUnits.digitForScan(16))
    }

    @Test fun twelveTakesEveryUnit() {
        assertEquals(listOf("１２時", "１２分", "１２月", "１２日"), NumberUnits.candidates("１２"))
    }

    @Test fun impossibleUnitsAreLeftOut() {
        assertEquals(listOf("２３時", "２３分", "２３日"), NumberUnits.candidates("２３"))
        assertEquals(listOf("２５分", "２５日"), NumberUnits.candidates("２５"))
        assertEquals(listOf("３１日"), NumberUnits.candidates("３１").filter { it.endsWith("日") })
        assertEquals(listOf("４５分"), NumberUnits.candidates("４５"))
        assertTrue(NumberUnits.candidates("６０").isEmpty())
    }

    @Test fun singleDigitsAndZero() {
        assertEquals(listOf("５時", "５分", "５月", "５日"), NumberUnits.candidates("５"))
        assertEquals(listOf("０時", "０分"), NumberUnits.candidates("０"))
        assertEquals(listOf("０５時", "０５分", "０５月", "０５日"), NumberUnits.candidates("０５"))
    }

    @Test fun halfWidthDigitsCountOnlyWhenAllowed() {
        assertTrue(NumberUnits.candidates("12").isEmpty())
        assertEquals(listOf("12時", "12分", "12月", "12日"), NumberUnits.candidates("12", allowHalfWidth = true))
        assertEquals(listOf("23時", "23分", "23日"), NumberUnits.candidates("23", allowHalfWidth = true))
        assertTrue(NumberUnits.candidates("123", allowHalfWidth = true).isEmpty())
        assertTrue(NumberUnits.candidates("1a", allowHalfWidth = true).isEmpty())
    }

    @Test fun otherTextGivesNothing() {
        assertTrue(NumberUnits.candidates("").isEmpty())
        assertTrue(NumberUnits.candidates("12").isEmpty())
        assertTrue(NumberUnits.candidates("あ").isEmpty())
        assertTrue(NumberUnits.candidates("１２３").isEmpty())
    }
}
