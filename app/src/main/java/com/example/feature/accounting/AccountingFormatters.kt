package com.example.feature.accounting

import java.math.BigDecimal
import java.math.RoundingMode
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale

object AccountingFormatters {

    fun formatDecimal(value: BigDecimal, precision: Int = 2): String {
        val safePrecision = precision.coerceIn(0, 6)
        val scaled = value.setScale(safePrecision, RoundingMode.HALF_UP)
        val symbols = DecimalFormatSymbols(Locale.US)
        val pattern = if (safePrecision > 0) "#,##0.${"0".repeat(safePrecision)}" else "#,##0"
        return DecimalFormat(pattern, symbols).format(scaled)
    }

    fun formatMoney(value: BigDecimal, currencyCode: String, precision: Int = 2): String =
        "$currencyCode ${formatDecimal(value, precision)}"
}
