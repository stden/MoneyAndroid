package stden.money.data.network

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import stden.money.data.TokenUsageEntity
import stden.money.data.TransactionEntity
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

data class HaraMcpSyncPayload(
    val summary: HaraMcpFinanceSummary,
    val transactions: List<TransactionEntity>,
    val tokenUsages: List<TokenUsageEntity>
)

class HaraMcpClient(private val okHttpClient: OkHttpClient) {

    companion object {
        const val MCP_PROTOCOL_VERSION = "2024-11-05"
        private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
    }

    private data class McpHttpResponse(
        val statusCode: Int,
        val sessionId: String?,
        val body: String
    )

    suspend fun fetchFinancePayload(
        baseUrl: String,
        nowMillis: Long = System.currentTimeMillis()
    ): HaraMcpSyncPayload? = withContext(Dispatchers.IO) {
        val normalized = if (baseUrl.endsWith("/")) baseUrl else "$baseUrl/"
        val mcpUrl = "${normalized}mcp"

        val initBody = JSONObject()
            .put("jsonrpc", "2.0")
            .put("id", 1)
            .put(
                "params",
                JSONObject()
                    .put("protocolVersion", MCP_PROTOCOL_VERSION)
                    .put("capabilities", JSONObject())
                    .put(
                        "clientInfo",
                        JSONObject()
                            .put("name", "MoneyAndroid")
                            .put("version", "1.0")
                    )
            )
            .put("method", "initialize")

        val initResponse = postMcp(mcpUrl, sessionId = null, payload = initBody)
        if (initResponse.statusCode != 200 || extractRpcResult(initResponse.body, expectedId = 1) == null) {
            return@withContext null
        }
        val sessionId = initResponse.sessionId

        val notifyBody = JSONObject()
            .put("jsonrpc", "2.0")
            .put("method", "notifications/initialized")
        postMcp(mcpUrl, sessionId = sessionId, payload = notifyBody)

        val metaJson = callToolJsonObject(mcpUrl, sessionId, id = 2, toolName = "get_meta")
            ?: return@withContext null
        val paymentsArray = callToolText(
            mcpUrl = mcpUrl,
            sessionId = sessionId,
            id = 3,
            toolName = "list_payments",
            arguments = JSONObject().put("month", "april")
        )?.let { runCatching { JSONArray(it) }.getOrNull() } ?: JSONArray()
        val subscriptionsJson = callToolJsonObject(mcpUrl, sessionId, id = 4, toolName = "get_subscriptions")
        val debtSummaryJson = callToolJsonObject(mcpUrl, sessionId, id = 5, toolName = "debt_burden_summary")

        HaraDataMapper.mapMcpPayload(
            metaJson = metaJson,
            paymentsArray = paymentsArray,
            subscriptionsJson = subscriptionsJson,
            debtSummaryJson = debtSummaryJson,
            nowMillis = nowMillis
        )
    }

    private fun callToolJsonObject(
        mcpUrl: String,
        sessionId: String?,
        id: Int,
        toolName: String,
        arguments: JSONObject = JSONObject()
    ): JSONObject? {
        val text = callToolText(mcpUrl, sessionId, id, toolName, arguments) ?: return null
        return runCatching { JSONObject(text) }.getOrNull()
    }

    private fun callToolText(
        mcpUrl: String,
        sessionId: String?,
        id: Int,
        toolName: String,
        arguments: JSONObject
    ): String? {
        val body = JSONObject()
            .put("jsonrpc", "2.0")
            .put("id", id)
            .put("method", "tools/call")
            .put(
                "params",
                JSONObject()
                    .put("name", toolName)
                    .put("arguments", arguments)
            )
        val response = postMcp(mcpUrl, sessionId, body)
        if (response.statusCode != 200) return null
        val result = extractRpcResult(response.body, expectedId = id) ?: return null
        if (result.optBoolean("isError", false)) return null
        val content = result.optJSONArray("content") ?: return null
        if (content.length() == 0) return null
        return content.optJSONObject(0)?.optString("text")?.takeIf { it.isNotBlank() }
    }

    private fun postMcp(
        mcpUrl: String,
        sessionId: String?,
        payload: JSONObject
    ): McpHttpResponse {
        val requestBuilder = Request.Builder()
            .url(mcpUrl)
            .header("Accept", "application/json, text/event-stream")
            .header("MCP-Protocol-Version", MCP_PROTOCOL_VERSION)
            .post(payload.toString().toRequestBody(JSON_MEDIA_TYPE))

        if (!sessionId.isNullOrBlank()) {
            requestBuilder.header("Mcp-Session-Id", sessionId)
        }

        return try {
            okHttpClient.newCall(requestBuilder.build()).execute().use { response ->
                val returnedSession = response.header("Mcp-Session-Id") ?: sessionId
                val bodyText = response.body.string()
                McpHttpResponse(response.code, returnedSession, bodyText)
            }
        } catch (_: Exception) {
            McpHttpResponse(-1, sessionId, "")
        }
    }

    internal fun extractRpcResult(rawBody: String, expectedId: Int): JSONObject? {
        val trimmed = rawBody.trim()
        if (trimmed.isEmpty()) return null

        if (trimmed.startsWith("{")) {
            val json = runCatching { JSONObject(trimmed) }.getOrNull() ?: return null
            if (json.optInt("id", -1) == expectedId && !json.has("error")) {
                return json.optJSONObject("result")
            }
            return null
        }

        val normalized = trimmed.replace("\r\n", "\n")
        for (event in normalized.split("\n\n")) {
            val dataPayload = event.lineSequence()
                .map { it.trim() }
                .filter { it.startsWith("data:") }
                .map { it.removePrefix("data:").trim() }
                .joinToString("\n")
            if (dataPayload.isEmpty()) continue
            val json = runCatching { JSONObject(dataPayload) }.getOrNull() ?: continue
            if (json.optInt("id", -1) == expectedId && !json.has("error")) {
                return json.optJSONObject("result")
            }
        }
        return null
    }
}

object HaraDataMapper {

    fun parseIsoDateMillis(dateStr: String?, fallbackMillis: Long): Long {
        if (dateStr.isNullOrBlank()) return fallbackMillis
        return try {
            val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
                timeZone = TimeZone.getTimeZone("UTC")
            }
            sdf.parse(dateStr)?.time ?: fallbackMillis
        } catch (_: Exception) {
            fallbackMillis
        }
    }

    fun utilityDisplayTitle(utilityType: String): String = when (utilityType) {
        "electricity" -> "Электричество"
        "cold_water" -> "Холодная вода"
        "hot_water" -> "Горячая вода"
        else -> utilityType
    }

    fun unitDisplay(unit: String): String = when (unit) {
        "kWh" -> "кВт·ч"
        "m3" -> "м³"
        else -> unit
    }

    fun mapPublicEndpointsToTransactions(
        metersResponse: HaraMetersResponse?,
        nowMillis: Long = System.currentTimeMillis()
    ): List<TransactionEntity> {
        val result = mutableListOf<TransactionEntity>()

        metersResponse?.readings?.forEach { reading ->
            val costEur = reading.costEur?.toDoubleOrNull() ?: return@forEach
            if (costEur <= 0.0) return@forEach
            val deltaLabel = reading.delta?.takeIf { it.isNotBlank() }?.let {
                " ($it ${unitDisplay(reading.unit)})"
            }.orEmpty()
            val title = "${utilityDisplayTitle(reading.utilityType)}$deltaLabel • money.hara.center"
            result += TransactionEntity(
                id = 1_000_000L + reading.readingId,
                title = title,
                amount = costEur,
                category = "Счета и ЖКХ",
                type = "EXPENSE",
                date = parseIsoDateMillis(reading.readingDate, nowMillis)
            )
        }

        return result.sortedByDescending { it.date }
    }

    fun mapMcpPayload(
        metaJson: JSONObject,
        paymentsArray: JSONArray,
        subscriptionsJson: JSONObject?,
        debtSummaryJson: JSONObject?,
        nowMillis: Long = System.currentTimeMillis()
    ): HaraMcpSyncPayload {
        val monthTitle = metaJson.optString("month_title").takeIf { it.isNotBlank() }
        val updated = metaJson.optString("updated").takeIf { it.isNotBlank() }
        val salaryEur = metaJson.optDecimal("salary")
        val currentBalanceEur = metaJson.optDecimal("current_balance")
        val rentBudgetEur = metaJson.optDecimal("rent_budget")
        val teliaBudgetEur = metaJson.optDecimal("telia_budget")
        val householdBudgetEur = metaJson.optDecimal("household_budget")
        val totalDebtEur = debtSummaryJson?.optDecimal("total_debt_balance") ?: 0.0
        val monthlyBurdenEur = debtSummaryJson?.optDecimal("total_monthly_burden") ?: 0.0

        val summary = HaraMcpFinanceSummary(
            monthTitle = monthTitle,
            updated = updated,
            salaryEur = salaryEur,
            currentBalanceEur = currentBalanceEur,
            rentBudgetEur = rentBudgetEur,
            teliaBudgetEur = teliaBudgetEur,
            householdBudgetEur = householdBudgetEur,
            totalDebtBalanceEur = totalDebtEur,
            monthlyDebtBurdenEur = monthlyBurdenEur
        )

        val transactions = mutableListOf<TransactionEntity>()
        val tokenUsages = mutableListOf<TokenUsageEntity>()

        if (salaryEur > 0.0) {
            val labelSuffix = monthTitle?.let { " ($it)" }.orEmpty()
            transactions += TransactionEntity(
                id = 2_000_001L,
                title = "Зарплата$labelSuffix",
                amount = salaryEur,
                category = "Зарплата",
                type = "INCOME",
                date = nowMillis
            )
        }

        for (i in 0 until paymentsArray.length()) {
            val item = paymentsArray.optJSONObject(i) ?: continue
            val name = item.optString("name").trim()
            val amountEur = item.optDecimal("amount")
            if (name.isEmpty() || amountEur <= 0.0) continue
            val due = item.optString("due_display").takeIf { it.isNotBlank() }
            val title = if (due != null) "$name ($due)" else name
            val category = classifyCategory(name)
            transactions += TransactionEntity(
                id = 2_100_000L + i + 1L,
                title = title,
                amount = amountEur,
                category = category,
                type = "EXPENSE",
                date = nowMillis - (i + 1L) * 60_000L
            )
        }

        val currentSubs = subscriptionsJson?.optJSONArray("current_actual_buckets") ?: JSONArray()
        for (i in 0 until currentSubs.length()) {
            val sub = currentSubs.optJSONObject(i) ?: continue
            val name = sub.optString("name").trim()
            val amountEur = sub.optDecimal("amount")
            if (name.isEmpty() || amountEur <= 0.0) continue

            transactions += TransactionEntity(
                id = 2_200_000L + i + 1L,
                title = "Подписка: $name",
                amount = amountEur,
                category = classifySubscriptionCategory(name),
                type = "EXPENSE",
                date = nowMillis - (100L + i) * 60_000L
            )

            mapSubscriptionToTokenUsage(
                id = 2_300_000L + i + 1L,
                name = name,
                amountEur = amountEur,
                dateMillis = nowMillis - (100L + i) * 60_000L
            )?.let { tokenUsages += it }
        }

        return HaraMcpSyncPayload(
            summary = summary,
            transactions = transactions,
            tokenUsages = tokenUsages
        )
    }

    private fun classifyCategory(name: String): String {
        val lower = name.lowercase(Locale.ROOT)
        return when {
            lower.contains("telia") || lower.contains("связь") || lower.contains("elisa") ||
                lower.contains("tele2") || lower.contains("интернет") || lower.contains("vpn") ->
                "Связь и интернет"
            lower.contains("аренда") || lower.contains("кварт") || lower.contains("жкх") ||
                lower.contains("вода") || lower.contains("электр") ->
                "Счета и ЖКХ"
            lower.contains("продукт") || lower.contains("rimi") || lower.contains("selver") ||
                lower.contains("prisma") || lower.contains("maxima") || lower.contains("lidl") ->
                "Продукты"
            lower.contains("транспорт") || lower.contains("такси") || lower.contains("bolt") ->
                "Транспорт"
            else -> "Счета и ЖКХ"
        }
    }

    private fun classifySubscriptionCategory(name: String): String {
        val lower = name.lowercase(Locale.ROOT)
        return when {
            lower.contains("hetzner") || lower.contains("cloudflare") ||
                lower.contains("warp") || lower.contains("vpn") ||
                lower.contains("telia") || lower.contains("elisa") ->
                "Связь и интернет"
            else -> "Покупки"
        }
    }

    private fun mapSubscriptionToTokenUsage(
        id: Long,
        name: String,
        amountEur: Double,
        dateMillis: Long
    ): TokenUsageEntity? {
        val lower = name.lowercase(Locale.ROOT)
        val provider = when {
            lower.contains("claude") -> "Anthropic Claude"
            lower.contains("openai") || lower.contains("chatgpt") -> "OpenAI"
            lower.contains("gemini") -> "Google Gemini"
            lower.contains("deepseek") -> "DeepSeek"
            else -> null
        } ?: return null

        return TokenUsageEntity(
            id = id,
            provider = provider,
            promptTokens = 0L,
            completionTokens = 0L,
            tokenCostRub = amountEur,
            connectivityCostRub = 0.0,
            note = "Подписка с money.hara.center: $name",
            date = dateMillis
        )
    }

    private fun JSONObject.optDecimal(key: String): Double {
        if (!has(key) || isNull(key)) return 0.0
        val raw = opt(key)
        return when (raw) {
            is Number -> raw.toDouble()
            is String -> raw.replace(",", "").trim().toDoubleOrNull() ?: 0.0
            else -> optString(key).toDoubleOrNull() ?: 0.0
        }
    }
}
