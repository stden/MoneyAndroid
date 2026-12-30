package stden.money.util

import java.util.Locale

object CurrencyFormatter {
    const val DEFAULT_RUB_PER_EUR = 100.0

    fun eurToRub(amountInEur: Double, rubPerEur: Double = DEFAULT_RUB_PER_EUR): Double {
        require(rubPerEur > 0.0) { "Exchange rate must be positive" }
        return amountInEur * rubPerEur
    }

    fun formatDirectEuro(amountInEur: Double): String {
        return String.format(Locale.US, "%.2f €", amountInEur)
    }

    fun formatEuro(amountInRub: Double, rubPerEur: Double = DEFAULT_RUB_PER_EUR): String {
        require(rubPerEur > 0.0) { "Exchange rate must be positive" }
        val euros = amountInRub / rubPerEur
        return formatDirectEuro(euros)
    }

    fun formatRuble(amountInRub: Double): String {
        return String.format(Locale.US, "%.2f ₽", amountInRub)
    }

    fun formatDual(amountInRub: Double, rubPerEur: Double = DEFAULT_RUB_PER_EUR): String {
        return "${formatEuro(amountInRub, rubPerEur)} / ${formatRuble(amountInRub)}"
    }
}
