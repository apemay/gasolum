// SPDX-License-Identifier: GPL-3.0-only
package io.github.apemay.gasolum.ui.components

import io.github.apemay.gasolum.core.domain.AppliedDiscount
import io.github.apemay.gasolum.core.domain.DiscountKind
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols

/** Example: -0,05 €/L. Fixed discounts are stored in thousandths of a euro. */
fun formatDiscountValue(kind: DiscountKind, value: Int): String = when (kind) {
    DiscountKind.FIXED_PER_LITRE -> {
        val number = DecimalFormat("0.###", DecimalFormatSymbols.getInstance())
            .format(value / 1000.0)
        "-$number €/L"
    }
    DiscountKind.PERCENT -> {
        val number = DecimalFormat("0.##", DecimalFormatSymbols.getInstance())
            .format(value / 100.0)
        "-$number %"
    }
}

fun formatAppliedDiscount(discount: AppliedDiscount): String =
    formatDiscountValue(discount.kind, discount.value)

fun formatFixedInput(value: Int): String =
    DecimalFormat("0.###", DecimalFormatSymbols.getInstance())
        .format(value / 1000.0)

fun formatPercentInput(value: Int): String =
    DecimalFormat("0.##", DecimalFormatSymbols.getInstance())
        .format(value / 100.0)
