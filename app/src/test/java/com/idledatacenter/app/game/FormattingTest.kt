package com.idledatacenter.app.game

import org.junit.Assert.assertEquals
import org.junit.Test

class FormattingTest {

    @Test
    fun `small numbers keep useful decimals`() {
        assertEquals("0", Fmt.number(0.0))
        assertEquals("4", Fmt.number(4.0))
        assertEquals("4.32", Fmt.number(4.32))
        assertEquals("12.5", Fmt.number(12.5))
        assertEquals("70", Fmt.number(70.0))
        assertEquals("123", Fmt.number(123.4))
        assertEquals("999", Fmt.number(999.0))
    }

    @Test
    fun `large numbers use three significant digits and a suffix`() {
        assertEquals("1.00K", Fmt.number(1_000.0))
        assertEquals("1.23K", Fmt.number(1_234.0))
        assertEquals("12.3K", Fmt.number(12_345.0))
        assertEquals("123K", Fmt.number(123_456.0))
        assertEquals("1.23M", Fmt.number(1_234_567.0))
        assertEquals("7.00B", Fmt.number(7e9))
        assertEquals("1.00T", Fmt.number(1e12))
        assertEquals("1.00Qa", Fmt.number(1e15))
        assertEquals("2.50Dc", Fmt.number(2.5e33))
    }

    @Test
    fun `rounding never produces a four digit mantissa`() {
        assertEquals("1.00K", Fmt.number(999.7))
        assertEquals("1.00M", Fmt.number(999_999.0))
        assertEquals("1.00B", Fmt.number(999_999_999.0))
    }

    @Test
    fun `scientific notation is used on request and past the last suffix`() {
        assertEquals("1.23e6", Fmt.number(1_234_567.0, scientific = true))
        assertEquals("1.00e100", Fmt.number(1e100))
        assertEquals("1.00e4", Fmt.number(9_999.9, scientific = true))
        assertEquals("999", Fmt.number(999.0, scientific = true))
    }

    @Test
    fun `odd values do not crash`() {
        assertEquals("0", Fmt.number(Double.NaN))
        assertEquals("∞", Fmt.number(Double.POSITIVE_INFINITY))
        assertEquals("-1.50K", Fmt.number(-1_500.0))
    }

    @Test
    fun `durations read naturally`() {
        assertEquals("0.4s", Fmt.duration(0.4))
        assertEquals("0.0s", Fmt.duration(-3.0))
        assertEquals("12s", Fmt.duration(12.9))
        assertEquals("1m 15s", Fmt.duration(75.0))
        assertEquals("2h 01m", Fmt.duration(7_260.0))
        assertEquals("1d 1h", Fmt.duration(90_000.0))
    }

    @Test
    fun `percent bonuses`() {
        assertEquals("+0%", Fmt.percent(0.0))
        assertEquals("+26%", Fmt.percent(0.26))
        assertEquals("+300%", Fmt.percent(3.0))
    }
}
