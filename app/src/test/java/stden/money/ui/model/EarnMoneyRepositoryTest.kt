package stden.money.ui.model

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Code
import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class EarnMoneyRepositoryTest {

    @Test
    fun repositoryContainsNoHardcodedMockIdeasByDefault() {
        assertTrue(EarnMoneyRepository.ideas.isEmpty())
    }

    @Test
    fun earnMoneyIdeaDataClassMethodsWorkProperly() {
        val idea = EarnMoneyIdea(
            id = "salary_tallinn",
            title = "Основной доход",
            category = "Зарплата",
            estimatedEarnings = "3775.93 €",
            description = "Зарплата с money.hara.center",
            icon = Icons.Rounded.Code,
            color = Color(0xFF2196F3)
        )

        val copySame = idea.copy()
        val copyDiff = idea.copy(id = "salary_tallinn_2")
        assertEquals(idea, copySame)
        assertEquals(idea.hashCode(), copySame.hashCode())
        assertNotEquals(idea, copyDiff)

        assertEquals(idea.id, idea.component1())
        assertEquals(idea.title, idea.component2())
        assertEquals(idea.category, idea.component3())
        assertEquals(idea.estimatedEarnings, idea.component4())
        assertEquals(idea.description, idea.component5())
        assertEquals(idea.icon, idea.component6())
        assertEquals(idea.color, idea.component7())
        assertTrue(idea.toString().contains(idea.id))
    }
}
