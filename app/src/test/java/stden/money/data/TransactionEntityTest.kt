package stden.money.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TransactionEntityTest {

    @Test
    fun defaultValuesArePopulated() {
        val before = System.currentTimeMillis()
        val entity = TransactionEntity(
            title = "Кофе",
            amount = 250.0,
            category = "Продукты",
            type = "EXPENSE"
        )
        val after = System.currentTimeMillis()

        assertEquals(0L, entity.id)
        assertEquals("Кофе", entity.title)
        assertEquals(250.0, entity.amount, 0.001)
        assertEquals("Продукты", entity.category)
        assertEquals("EXPENSE", entity.type)
        assertTrue(entity.date in before..after)
    }

    @Test
    fun dataClassCopyEqualsHashCodeAndDestructuring() {
        val original = TransactionEntity(
            id = 42L,
            title = "Зарплата",
            amount = 100_000.0,
            category = "Зарплата",
            type = "INCOME",
            date = 1_710_000_000_000L
        )
        val copySame = original.copy()
        val copyModified = original.copy(amount = 120_000.0)

        assertEquals(original, copySame)
        assertEquals(original.hashCode(), copySame.hashCode())
        assertNotEquals(original, copyModified)
        assertTrue(original.toString().contains("Зарплата"))

        val (id, title, amount, category, type, date) = original
        assertEquals(42L, id)
        assertEquals("Зарплата", title)
        assertEquals(100_000.0, amount, 0.001)
        assertEquals("Зарплата", category)
        assertEquals("INCOME", type)
        assertEquals(1_710_000_000_000L, date)
    }
}
