package stden.money.widget

import android.annotation.SuppressLint
import android.content.Context
import androidx.compose.runtime.BroadcastFrameClock
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Composition
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Recomposer
import androidx.glance.Applier
import androidx.glance.GlanceId
import androidx.glance.LocalContext
import androidx.glance.appwidget.AppWidgetId
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.RemoteViewsRoot
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import stden.money.data.AppDatabase
import stden.money.data.AppDatabaseAndDaoTest
import stden.money.data.TransactionEntity

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class EarningsGlanceAppWidgetTest {

    private lateinit var context: Context

    @Before
    fun setUp() {
        AppDatabaseAndDaoTest.resetAppDatabaseSingleton()
        context = RuntimeEnvironment.getApplication()
        val testDb = androidx.room.Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val instanceField = AppDatabase::class.java.getDeclaredField("INSTANCE")
        instanceField.isAccessible = true
        instanceField.set(null, testDb)
    }

    @After
    fun tearDown() {
        AppDatabaseAndDaoTest.resetAppDatabaseSingleton()
    }

    @SuppressLint("RestrictedApi")
    private fun composeGlanceToTreeString(content: @Composable () -> Unit): String {
        val root = RemoteViewsRoot(maxDepth = 10)
        val applier = Applier(root)
        val clock = BroadcastFrameClock()
        val scope = CoroutineScope(Dispatchers.Unconfined + Job() + clock)
        val recomposer = Recomposer(scope.coroutineContext)
        val composition = Composition(applier, recomposer)
        scope.launch { recomposer.runRecomposeAndApplyChanges() }
        composition.setContent {
            CompositionLocalProvider(LocalContext provides context) {
                content()
            }
        }
        clock.sendFrame(0L)
        val dump = root.toString()
        composition.dispose()
        recomposer.cancel()
        scope.cancel()
        return dump
    }

    @Test
    fun receiverExposesEarningsGlanceAppWidget() {
        val receiver = EarningsGlanceAppWidgetReceiver()
        assertTrue(receiver.glanceAppWidget is EarningsGlanceAppWidget)
    }

    @Test
    @SuppressLint("RestrictedApi")
    @Suppress("UNCHECKED_CAST")
    fun provideGlanceAndEarningsWidgetContentRenderDatabaseTotals() = runBlocking {
        val db = AppDatabase.getDatabase(context)
        val dao = db.transactionDao()

        val widget = EarningsGlanceAppWidget()
        val runGlanceMethod = Class.forName("androidx.glance.appwidget.AppWidgetUtilsKt")
            .getDeclaredMethod("runGlance", GlanceAppWidget::class.java, Context::class.java, GlanceId::class.java)
        runGlanceMethod.isAccessible = true

        // Case 1: Empty DB (null sums fallback to 0.0)
        val emptyFlow = runGlanceMethod.invoke(null, widget, context, AppWidgetId(1)) as Flow<(@Composable () -> Unit)?>
        val emptyContent = emptyFlow.first { it != null }
        assertNotNull(emptyContent)
        val emptyTree = composeGlanceToTreeString(emptyContent!!)
        assertTrue(emptyTree.contains("Android Money • Баланс"))

        // Case 2: Populated DB with income and expense in EUR
        dao.insertTransaction(
            TransactionEntity(id = 1L, title = "Зарплата", amount = 3775.93, category = "Зарплата", type = "INCOME", date = 1000L)
        )
        dao.insertTransaction(
            TransactionEntity(id = 2L, title = "Аренда", amount = 907.83, category = "Счета и ЖКХ", type = "EXPENSE", date = 2000L)
        )

        val populatedFlow = runGlanceMethod.invoke(null, widget, context, AppWidgetId(2)) as Flow<(@Composable () -> Unit)?>
        val populatedContent = populatedFlow.first { it != null }
        assertNotNull(populatedContent)
        val populatedTree = composeGlanceToTreeString(populatedContent!!)
        assertTrue(populatedTree.contains("Заработок"))
        assertTrue(populatedTree.contains("+3775.93 €"))
        assertTrue(populatedTree.contains("Расходы"))
        assertTrue(populatedTree.contains("-907.83 €"))
    }
}
