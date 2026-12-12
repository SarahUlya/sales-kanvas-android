package com.mhyddnn.mubarokappmobile.core.common

import org.junit.Assert.assertEquals
import org.junit.Test

class FormattersTest {

    @Test
    fun parseDecimalToLong_validDecimalString_returnsCorrectLong() {
        assertEquals(150000L, Formatters.parseDecimalToLong("150000.00"))
        assertEquals(150000L, Formatters.parseDecimalToLong("150000"))
        assertEquals(75000L, Formatters.parseDecimalToLong("75000.50"))
    }

    @Test
    fun parseDecimalToLong_nullOrEmptyOrInvalid_returnsZeroWithoutException() {
        assertEquals(0L, Formatters.parseDecimalToLong(null))
        assertEquals(0L, Formatters.parseDecimalToLong(""))
        assertEquals(0L, Formatters.parseDecimalToLong("   "))
        assertEquals(0L, Formatters.parseDecimalToLong("invalid_number"))
    }

    @Test
    fun rupiahDecimal_validDecimalString_formatsToRupiah() {
        val result = Formatters.rupiahDecimal("150000.00")
        assertTrue(result.contains("150.000"))
    }

    @Test
    fun rupiahDecimal_nullOrInvalid_returnsRupiahZero() {
        val resultNull = Formatters.rupiahDecimal(null)
        val resultInvalid = Formatters.rupiahDecimal("abc")
        assertTrue(resultNull.contains("0"))
        assertTrue(resultInvalid.contains("0"))
    }

    @Test
    fun displayIsoDate_validIsoDate_formatsCorrectly() {
        assertEquals("08 Nov 2026", Formatters.displayIsoDate("2026-11-08T00:00:00.000Z"))
        assertEquals("08 Nov 2026", Formatters.displayIsoDate("2026-11-08"))
    }

    @Test
    fun displayIsoDate_nullOrEmpty_returnsEmptyStringWithoutCrash() {
        assertEquals("", Formatters.displayIsoDate(null))
        assertEquals("", Formatters.displayIsoDate(""))
    }

    private fun assertTrue(condition: Boolean) {
        org.junit.Assert.assertTrue(condition)
    }
}
