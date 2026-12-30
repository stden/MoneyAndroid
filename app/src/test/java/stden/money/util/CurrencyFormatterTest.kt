package stden.money.util

import org.junit.Assert.assertEquals
import org.junit.Test

class CurrencyFormatterTest {

    @Test
    fun formatEuroUsesDefaultExchangeRate() {
        assertEquals("100.00 €", CurrencyFormatter.formatEuro(10_000.0))
        assertEquals("0.00 €", CurrencyFormatter.formatEuro(0.0))
        assertEquals("-25.50 €", CurrencyFormatter.formatEuro(-2_550.0))
    }

    @Test
    fun formatEuroSupportsCustomExchangeRate() {
        assertEquals("50.00 €", CurrencyFormatter.formatEuro(4_750.0, rubPerEur = 95.0))
    }

    @Test(expected = IllegalArgumentException::class)
    fun formatEuroThrowsOnZeroRate() {
        CurrencyFormatter.formatEuro(100.0, rubPerEur = 0.0)
    }

    @Test(expected = IllegalArgumentException::class)
    fun formatEuroThrowsOnNegativeRate() {
        CurrencyFormatter.formatEuro(100.0, rubPerEur = -80.0)
    }

    @Test
    fun formatRubleFormatsTwoDecimals() {
        assertEquals("2500.00 ₽", CurrencyFormatter.formatRuble(2_500.0))
        assertEquals("0.00 ₽", CurrencyFormatter.formatRuble(0.0))
        assertEquals("-450.75 ₽", CurrencyFormatter.formatRuble(-450.75))
    }

    @Test
    fun formatDualCombinesEuroAndRuble() {
        assertEquals("850.00 € / 85000.00 ₽", CurrencyFormatter.formatDual(85_000.0))
        assertEquals("10.00 € / 900.00 ₽", CurrencyFormatter.formatDual(900.0, rubPerEur = 90.0))
    }
}
