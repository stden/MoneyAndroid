package stden.money.data.network

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class HaraMetersResponse(
    val today: String = "",
    val locations: List<HaraLocation> = emptyList(),
    val meters: List<HaraMeterInfo> = emptyList(),
    val readings: List<HaraMeterReading> = emptyList()
)

@JsonClass(generateAdapter = true)
data class HaraLocation(
    val code: String = "",
    val label: String = "",
    @Json(name = "move_in_date") val moveInDate: String? = null
)

@JsonClass(generateAdapter = true)
data class HaraMeterInfo(
    val id: Long = 0,
    @Json(name = "location_code") val locationCode: String = "",
    val model: String = "",
    @Json(name = "tariff_register") val tariffRegister: String = "",
    val unit: String = "",
    @Json(name = "unit_price_eur") val unitPriceEur: String? = null,
    @Json(name = "utility_type") val utilityType: String = ""
)

@JsonClass(generateAdapter = true)
data class HaraMeterReading(
    @Json(name = "reading_id") val readingId: Long = 0,
    @Json(name = "reading_date") val readingDate: String = "",
    @Json(name = "utility_type") val utilityType: String = "",
    val value: String = "",
    val delta: String? = null,
    val unit: String = "",
    @Json(name = "unit_price_eur") val unitPriceEur: String? = null,
    @Json(name = "cost_eur") val costEur: String? = null,
    @Json(name = "daily_cost_eur") val dailyCostEur: String? = null,
    @Json(name = "days_elapsed") val daysElapsed: Int? = null,
    val kind: String = "",
    val notes: String? = null
)

@JsonClass(generateAdapter = true)
data class HaraWhereToBuyResponse(
    val today: String = "",
    val chains: List<HaraChain> = emptyList(),
    @Json(name = "delivery_comparisons") val deliveryComparisons: List<HaraChannelComparison> = emptyList(),
    @Json(name = "store_comparisons") val storeComparisons: List<HaraChannelComparison> = emptyList()
)

@JsonClass(generateAdapter = true)
data class HaraChain(
    val id: Long = 0,
    val name: String = "",
    val slug: String = "",
    @Json(name = "website_url") val websiteUrl: String? = null
)

@JsonClass(generateAdapter = true)
data class HaraBasketLine(
    @Json(name = "matched_product_name") val matchedProductName: String = "",
    @Json(name = "matched_pack_label") val matchedPackLabel: String = "",
    @Json(name = "packs_needed") val packsNeeded: Int = 1,
    @Json(name = "pack_price_cents") val packPriceCents: Long = 0,
    @Json(name = "line_goods_cents") val lineGoodsCents: Long = 0
)

@JsonClass(generateAdapter = true)
data class HaraChannelComparison(
    @Json(name = "channel_id") val channelId: Long = 0,
    val name: String = "",
    @Json(name = "chain_name") val chainName: String = "",
    @Json(name = "channel_kind") val channelKind: String = "",
    val address: String? = null,
    val district: String? = null,
    @Json(name = "goods_cents") val goodsCents: Long = 0,
    @Json(name = "deposit_cents") val depositCents: Long = 0,
    @Json(name = "total_cents") val totalCents: Long? = null,
    @Json(name = "matched_count") val matchedCount: Int = 0,
    @Json(name = "total_count") val totalCount: Int = 0,
    @Json(name = "is_complete") val isComplete: Boolean = false,
    @Json(name = "tariff_note") val tariffNote: String? = null,
    @Json(name = "walk_distance_m") val walkDistanceMeters: Int? = null,
    @Json(name = "walk_duration_min") val walkDurationMinutes: Int? = null,
    val lines: List<HaraBasketLine> = emptyList()
)

@JsonClass(generateAdapter = true)
data class HaraPlacesResponse(
    val places: List<HaraPlace> = emptyList()
)

@JsonClass(generateAdapter = true)
data class HaraPlace(
    val id: Long = 0,
    val title: String = "",
    val address: String? = null,
    val category: String = "",
    val notes: String? = null,
    val lat: Double = 0.0,
    val lon: Double = 0.0
)

data class HaraMcpFinanceSummary(
    val monthTitle: String? = null,
    val updated: String? = null,
    val salaryEur: Double = 0.0,
    val currentBalanceEur: Double = 0.0,
    val rentBudgetEur: Double = 0.0,
    val teliaBudgetEur: Double = 0.0,
    val householdBudgetEur: Double = 0.0,
    val totalDebtBalanceEur: Double = 0.0,
    val monthlyDebtBurdenEur: Double = 0.0
)

data class HaraLiveSnapshot(
    val serverUrl: String = "",
    val syncedAtMillis: Long = 0L,
    val sourceLabel: String = "",
    val isAuthenticatedMcp: Boolean = false,
    val locationLabel: String = "",
    val meters: List<HaraMeterInfo> = emptyList(),
    val readings: List<HaraMeterReading> = emptyList(),
    val basketComparisons: List<HaraChannelComparison> = emptyList(),
    val places: List<HaraPlace> = emptyList(),
    val mcpSummary: HaraMcpFinanceSummary? = null
)

data class HaraSyncState(
    val isSyncing: Boolean = false,
    val lastSyncSuccess: Boolean? = null,
    val statusMessage: String = "Подключение к money.hara.center…",
    val lastSyncedAtMillis: Long = 0L
)
