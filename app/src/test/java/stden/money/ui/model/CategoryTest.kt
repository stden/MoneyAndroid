package stden.money.ui.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CategoryTest {

    @Test
    fun testGetCategoryExistingForAllKnownCategories() {
        assertEquals(7, Categories.list.size)
        Categories.list.forEach { expected ->
            val actual = Categories.getCategory(expected.name)
            assertEquals(expected, actual)
            assertEquals(expected.color, actual.color)
            assertEquals(expected.icon, actual.icon)
            assertNotNull(actual.toString())
        }
    }

    @Test
    fun testGetCategoryFallback() {
        val category = Categories.getCategory("UnknownCategoryName")
        assertEquals("Прочее", category.name)
        assertEquals(Categories.list.last(), category)
    }

    @Test
    fun testCategoryInfoDataClassOperations() {
        val first = Categories.list.first()
        val copySame = first.copy()
        val copyOther = first.copy(name = "Custom")

        assertEquals(first, copySame)
        assertEquals(first.hashCode(), copySame.hashCode())
        assertNotEquals(first, copyOther)

        val (name, color, icon) = first
        assertEquals(first.name, name)
        assertEquals(first.color, color)
        assertEquals(first.icon, icon)
        assertTrue(first.toString().contains(first.name))
    }
}
