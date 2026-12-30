package stden.money.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import stden.money.data.AppDatabase
import java.util.Locale

class EarningsGlanceAppWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val database = AppDatabase.getDatabase(context)
        val dao = database.transactionDao()
        val totalSpent = runBlocking { dao.getTotalSpent().first() ?: 0.0 }
        val totalIncome = runBlocking { dao.getTotalIncome().first() ?: 0.0 }
        val balance = totalIncome - totalSpent

        provideContent {
            GlanceTheme {
                EarningsWidgetContent(balance = balance, totalIncome = totalIncome, totalSpent = totalSpent)
            }
        }
    }
}

@Composable
fun EarningsWidgetContent(balance: Double, totalIncome: Double, totalSpent: Double) {
    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(GlanceTheme.colors.widgetBackground)
            .padding(16.dp),
        verticalAlignment = Alignment.Vertical.CenterVertically
    ) {
        Text(
            text = "Android Money • Баланс",
            style = TextStyle(
                color = GlanceTheme.colors.onSurfaceVariant,
                fontSize = 12.sp
            )
        )
        Spacer(modifier = GlanceModifier.height(4.dp))
        Text(
            text = String.format(Locale.US, "%.2f €", balance),
            style = TextStyle(
                color = GlanceTheme.colors.onSurface,
                fontWeight = FontWeight.Bold,
                fontSize = 20.sp
            )
        )
        Spacer(modifier = GlanceModifier.height(12.dp))
        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            horizontalAlignment = Alignment.Horizontal.CenterHorizontally
        ) {
            Column(modifier = GlanceModifier.defaultWeight()) {
                Text(text = "Заработок", style = TextStyle(color = GlanceTheme.colors.onSurfaceVariant, fontSize = 10.sp))
                Text(text = String.format(Locale.US, "+%.2f €", totalIncome), style = TextStyle(color = GlanceTheme.colors.primary, fontWeight = FontWeight.Bold, fontSize = 14.sp))
            }
            Spacer(modifier = GlanceModifier.width(8.dp))
            Column(modifier = GlanceModifier.defaultWeight()) {
                Text(text = "Расходы", style = TextStyle(color = GlanceTheme.colors.onSurfaceVariant, fontSize = 10.sp))
                Text(text = String.format(Locale.US, "-%.2f €", totalSpent), style = TextStyle(color = GlanceTheme.colors.error, fontWeight = FontWeight.Bold, fontSize = 14.sp))
            }
        }
    }
}
