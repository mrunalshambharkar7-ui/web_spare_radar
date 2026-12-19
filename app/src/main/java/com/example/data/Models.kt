package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

val MIDC_ZONES = listOf("All", "Hingna", "Butibori", "MIHAN", "Kalmeshwar")
val LOT_CATEGORIES = listOf("all", "bearing", "sensor", "belt", "valve", "drive", "plc", "other")
val LOT_CONDITIONS = listOf("all", "new", "used", "refurbished")
val SELLER_TYPES = listOf("all", "dealer", "factory", "repair_shop")

@Keep
@IgnoreExtraProperties
data class UserMeta(
    @DocumentId val id: String = "",
    val userId: String = "",
    val seeded: Boolean = false,
    val preferredLang: String = "en",
    val defaultZone: String = "Hingna",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class ClusterMember(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val memberType: String = "dealer",
    val zone: String = "Hingna",
    val distanceKm: Double = 0.0,
    val gstin: String = "",
    val gstVerified: Boolean = true,
    val visitVerified: Boolean = true,
    val reliabilityScore: Double = 4.5,
    val medianResponseMinutes: Long = 10L,
    val completedExchanges: Long = 0L,
    val dealerTier: String = "none",
    val buyCount: Long = 0L,
    val sellCount: Long = 0L,
    val likelihoodCategories: List<String> = emptyList(),
    val phoneMask: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class PartLot(
    @DocumentId val id: String = "",
    val userId: String = "",
    val partName: String = "",
    val category: String = "bearing",
    val brand: String = "",
    val modelNumber: String = "",
    val sizeSpec: String = "",
    val equivalents: List<String> = emptyList(),
    val condition: String = "new",
    val quantity: Long = 1L,
    val priceInr: Long = 0L,
    val dealerBaselineInr: Long = 0L,
    val priceRuleLabel: String = "Dealer rate",
    val sellerId: String = "",
    val sellerName: String = "",
    val sellerType: String = "dealer",
    val sellerRating: Double = 4.5,
    val sellerGstVerified: Boolean = true,
    val zone: String = "Hingna",
    val distanceKm: Double = 2.0,
    val deliveryEtaMinutes: Long = 60L,
    val returnPolicy: String = "24-hour wrong-part return",
    val visibility: String = "public",
    val anonymousLabel: String = "",
    val source: String = "manual",
    val aiConfidence: String = "High",
    val imageKey: String = "bearing",
    val lastCheckedEpochMs: Long = 0L,
    val active: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    fun displaySellerName(): String =
        if (visibility == "anonymous") anonymousLabel.ifBlank { "Verified unit in $zone • ${distanceKm} km" }
        else sellerName

    fun ageDays(nowMs: Long = System.currentTimeMillis()): Long {
        if (lastCheckedEpochMs <= 0L) return 0L
        return ((nowMs - lastCheckedEpochMs) / (1000L * 60L * 60L * 24L)).coerceAtLeast(0L)
    }

    fun freshnessState(nowMs: Long = System.currentTimeMillis()): String {
        val days = ageDays(nowMs)
        return when {
            days >= 30L -> "expired"
            days >= 23L -> "check_due"
            else -> "fresh"
        }
    }
}

@Keep
@IgnoreExtraProperties
data class PartRequest(
    @DocumentId val id: String = "",
    val userId: String = "",
    val originalNote: String = "",
    val inputLang: String = "en",
    val urgency: String = "line_down",
    val zone: String = "Hingna",
    val hourlyDowntimeCostInr: Long = 12000L,
    val normalProcurementHours: Long = 24L,
    val anonymousMode: Boolean = false,
    val partType: String = "",
    val brand: String = "",
    val modelNumber: String = "",
    val sizeSpec: String = "",
    val category: String = "bearing",
    val equivalents: List<String> = emptyList(),
    val searchSummary: String = "",
    val recommendedLotIds: List<String> = emptyList(),
    val broadcastRecipientIds: List<String> = emptyList(),
    val status: String = "open",
    val matchedMinutes: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class BroadcastReply(
    @DocumentId val id: String = "",
    val userId: String = "",
    val requestId: String = "",
    val memberId: String = "",
    val memberName: String = "",
    val memberType: String = "dealer",
    val zone: String = "Hingna",
    val distanceKm: Double = 0.0,
    val reliabilityScore: Double = 4.5,
    val replyStatus: String = "pending",
    val etaHours: Long = 0L,
    val quotedPriceInr: Long = 0L,
    val responseMinutes: Long = 0L,
    val note: String = "",
    val convertedLotId: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class PartOrder(
    @DocumentId val id: String = "",
    val userId: String = "",
    val sourceMode: String = "mode1_ai",
    val requestId: String = "",
    val lotId: String = "",
    val partTitle: String = "",
    val category: String = "bearing",
    val brandModel: String = "",
    val quantity: Long = 1L,
    val sellerId: String = "",
    val sellerDisplayName: String = "",
    val zone: String = "Hingna",
    val distanceKm: Double = 0.0,
    val anonymous: Boolean = false,
    val photoConfirmed: Boolean = false,
    val partPriceInr: Long = 0L,
    val discountInr: Long = 0L,
    val riderFeeInr: Long = 150L,
    val platformFeeInr: Long = 90L,
    val totalInr: Long = 0L,
    val riderName: String = "Suresh Deshmukh",
    val riderVehicle: String = "MH-31-CR-4412 • Two-Wheeler",
    val riderPhone: String = "+91 98230 ••419",
    val pickupOtp: String = "4821",
    val deliveryOtp: String = "7394",
    val upiStatus: String = "pending",
    val returnWindowHours: Long = 24L,
    val status: String = "reserved",
    val buyerRating: Long = 0L,
    val sellerRating: Long = 0L,
    val downtimeHoursAvoided: Double = 0.0,
    val moneySavedInr: Long = 0L,
    val matchMinutes: Long = 14L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class WatchAlert(
    @DocumentId val id: String = "",
    val userId: String = "",
    val query: String = "",
    val category: String = "all",
    val zone: String = "All",
    val maxPriceInr: Long = 0L,
    val active: Boolean = true,
    val matchedLotIds: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class RankingWeights(
    @DocumentId val id: String = "",
    val userId: String = "",
    val speedWeight: Double = 0.30,
    val distanceWeight: Double = 0.20,
    val priceWeight: Double = 0.20,
    val reliabilityWeight: Double = 0.15,
    val fitWeight: Double = 0.15,
    val updateCount: Long = 0L,
    val lastReason: String = "Baseline weights active (Line Down prioritizes speed)",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

data class RankedLot(
    val lot: PartLot,
    val score: Double,
    val exactMatch: Boolean,
    val whyRecommended: String,
)

data class ClusterMetrics(
    val medianMatchMinutes: Int,
    val localMatchRatePct: Int,
    val downtimeHoursAvoided: Double,
    val moneySavedInr: Long,
    val dualRoleSharePct: Int,
    val activeLotsCount: Int,
    val freshLotsCount: Int,
    val dueLotsCount: Int,
    val openRequestsCount: Int,
    val completedOrdersCount: Int,
)

sealed interface AiParseState<out T> {
    data object Idle : AiParseState<Nothing>
    data object Loading : AiParseState<Nothing>
    data class Success<T>(val data: T) : AiParseState<T>
    data class Error(val message: String) : AiParseState<Nothing>
}

data class ParsedPartSpec(
    val partType: String,
    val brand: String,
    val modelNumber: String,
    val sizeSpec: String,
    val category: String,
    val equivalents: List<String>,
    val searchSummary: String,
    val suggestedPriceInr: Int = 0,
    val confidence: String = "High",
)

data class ShelfScanItem(
    val partName: String,
    val category: String,
    val brand: String,
    val modelNumber: String,
    val sizeSpec: String,
    val quantity: Int,
    val estimatedPriceInr: Int,
    val confidence: String,
    val selected: Boolean = true,
)

data class Mode2FilterState(
    val query: String = "",
    val category: String = "all",
    val brand: String = "",
    val size: String = "",
    val maxDistanceKm: Float = 50f,
    val maxPriceInr: Int = 0,
    val condition: String = "all",
    val sellerType: String = "all",
    val zone: String = "All",
    val sortBy: String = "nearest",
)
