package stden.money.ui.viewmodel

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CategorySummaryTest {

    @Test
    fun testCategorySummaryDataClass() {
        val summary = CategorySummary(
            category = "Продукты",
            amount = 1500.0,
            percentage = 0.45f
        )

        assertEquals("Продукты", summary.category)
        assertEquals(1500.0, summary.amount, 0.001)
        assertEquals(0.45f, summary.percentage, 0.001f)

        val copySame = summary.copy()
        val copyDiff = summary.copy(percentage = 0.75f)
        assertEquals(summary, copySame)
        assertEquals(summary.hashCode(), copySame.hashCode())
        assertNotEquals(summary, copyDiff)
        assertTrue(summary.toString().contains("Продукты"))

        val (cat, amt, pct) = summary
        assertEquals("Продукты", cat)
        assertEquals(1500.0, amt, 0.001)
        assertEquals(0.45f, pct, 0.001f)
    }
}
