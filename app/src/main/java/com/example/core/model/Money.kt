package com.example.core.model

import java.math.BigDecimal
import java.math.RoundingMode
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale

/**
 * Immutable monetary value backed strictly by [BigDecimal].
 * Floating-point types (Float/Double) are prohibited for all monetary amounts.
 */
data class Money(
    val amount: BigDecimal,
    val currencyCode: String = DEFAULT_CURRENCY_EGP,
) : Comparable<Money> {

    init {
        require(currencyCode.length == 3 && currencyCode.all { it.isLetter() && it.isUpperCase() }) {
            "Currency code must be a 3-letter uppercase ISO 4217 code, got: $currencyCode"
        }
    }

    operator fun plus(other: Money): Money {
        requireSameCurrency(other)
        return Money(amount.add(other.amount), currencyCode)
    }

    operator fun minus(other: Money): Money {
        requireSameCurrency(other)
        return Money(amount.subtract(other.amount), currencyCode)
    }

    operator fun times(multiplier: BigDecimal): Money =
        Money(amount.multiply(multiplier).setScale(DEFAULT_SCALE, DEFAULT_ROUNDING), currencyCode)

    operator fun unaryMinus(): Money = Money(amount.negate(), currencyCode)

    fun abs(): Money = Money(amount.abs(), currencyCode)

    fun rounded(scale: Int = DEFAULT_SCALE): Money =
        Money(amount.setScale(scale, DEFAULT_ROUNDING), currencyCode)

    fun isZero(): Boolean = amount.compareTo(BigDecimal.ZERO) == 0

    fun isPositive(): Boolean = amount > BigDecimal.ZERO

    fun isNegative(): Boolean = amount < BigDecimal.ZERO

    fun format(scale: Int = DEFAULT_SCALE): String {
        val scaled = amount.setScale(scale, DEFAULT_ROUNDING)
        val symbols = DecimalFormatSymbols(Locale.US)
        val pattern = if (scale > 0) "#,##0.${"0".repeat(scale)}" else "#,##0"
        val formatter = DecimalFormat(pattern, symbols)
        return "$currencyCode ${formatter.format(scaled)}"
    }

    override fun compareTo(other: Money): Int {
        requireSameCurrency(other)
        return amount.compareTo(other.amount)
    }

    private fun requireSameCurrency(other: Money) {
        require(currencyCode == other.currencyCode) {
            "Currency mismatch: cannot combine $currencyCode with ${other.currencyCode}"
        }
    }

    companion object {
        const val DEFAULT_CURRENCY_EGP = "EGP"
        const val DEFAULT_SCALE = 2
        val DEFAULT_ROUNDING: RoundingMode = RoundingMode.HALF_UP

        fun zero(currencyCode: String = DEFAULT_CURRENCY_EGP): Money =
            Money(BigDecimal.ZERO.setScale(DEFAULT_SCALE, DEFAULT_ROUNDING), currencyCode)

        fun of(rawAmount: String, currencyCode: String = DEFAULT_CURRENCY_EGP): Money {
            val parsed = BigDecimal(rawAmount.trim()).setScale(DEFAULT_SCALE, DEFAULT_ROUNDING)
            return Money(parsed, currencyCode)
        }

        fun ofExact(amount: BigDecimal, currencyCode: String = DEFAULT_CURRENCY_EGP): Money =
            Money(amount, currencyCode)
    }
}
