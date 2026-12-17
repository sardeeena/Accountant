package com.example

import com.example.core.model.Money
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.math.BigDecimal

class MoneyPrecisionTest {

    @Test
    fun `addition avoids binary floating point drift`() {
        val a = Money.of("0.10", "EGP")
        val b = Money.of("0.20", "EGP")
        val sum = a + b
        assertEquals(BigDecimal("0.30"), sum.amount)
        assertEquals("EGP 0.30", sum.format())
    }

    @Test
    fun `multiplication applies HALF_UP decimal scale`() {
        val net = Money.of("100.05", "EGP")
        val tax = net * BigDecimal("0.14")
        assertEquals(BigDecimal("14.01"), tax.amount)
    }

    @Test
    fun `currency mismatch throws IllegalArgumentException`() {
        val egp = Money.of("100.00", "EGP")
        val usd = Money.of("10.00", "USD")
        assertThrows(IllegalArgumentException::class.java) {
            egp + usd
        }
    }

    @Test
    fun `zero and sign checks work reliably`() {
        val zero = Money.zero("EGP")
        val positive = Money.of("250.50", "EGP")
        val negative = -positive
        assertTrue(zero.isZero())
        assertTrue(positive.isPositive())
        assertFalse(positive.isNegative())
        assertTrue(negative.isNegative())
        assertEquals(positive, negative.abs())
    }
}
