package stden.money.ui.model

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AttachMoney
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import stden.money.ui.theme.CategoryBills
import stden.money.ui.theme.CategoryEntertainment
import stden.money.ui.theme.CategoryFood
import stden.money.ui.theme.CategoryOther
import stden.money.ui.theme.CategorySalary
import stden.money.ui.theme.CategoryShopping
import stden.money.ui.theme.CategoryTransport

data class CategoryInfo(
    val name: String,
    val color: Color,
    val icon: ImageVector
)

object Categories {
    val list = listOf(
        CategoryInfo("Продукты", CategoryFood, Icons.Rounded.Restaurant),
        CategoryInfo("Транспорт", CategoryTransport, Icons.Rounded.DirectionsCar),
        CategoryInfo("Покупки", CategoryShopping, Icons.Rounded.ShoppingBag),
        CategoryInfo("Счета и ЖКХ", CategoryBills, Icons.Rounded.Bolt),
        CategoryInfo("Развлечения", CategoryEntertainment, Icons.Rounded.Movie),
        CategoryInfo("Зарплата", CategorySalary, Icons.Rounded.AttachMoney),
        CategoryInfo("Прочее", CategoryOther, Icons.Rounded.Category)
    )

    fun getCategory(name: String): CategoryInfo {
        return list.find { it.name == name } ?: list.last()
    }
}
