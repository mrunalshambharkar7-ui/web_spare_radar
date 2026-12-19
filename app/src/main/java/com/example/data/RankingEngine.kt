package com.example.data

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

object RankingEngine {

    fun rankLotsForRequest(
        lots: List<PartLot>,
        request: PartRequest,
        weights: RankingWeights,
        langCode: String = "en",
        limit: Int = 3,
    ): List<RankedLot> {
        val activeLots = lots.filter { it.active && it.quantity > 0 && it.freshnessState() != "expired" }
        if (activeLots.isEmpty()) return emptyList()

        val tokens = buildSearchTokens(request)
        val candidates = activeLots.filter { lot ->
            val lotBlob = listOf(
                lot.partName, lot.category, lot.brand, lot.modelNumber, lot.sizeSpec,
                lot.equivalents.joinToString(" ")
            ).joinToString(" ").lowercase()
            val categoryMatch = lot.category.equals(request.category, ignoreCase = true)
            val tokenMatch = tokens.any { token -> token.length >= 2 && lotBlob.contains(token) }
            categoryMatch || tokenMatch
        }
        if (candidates.isEmpty()) return emptyList()

        // Line down boosts speed weight strongly
        val rawSpeed = if (request.urgency == "line_down") weights.speedWeight * 1.9 else weights.speedWeight
        val rawDist = if (request.urgency == "line_down") weights.distanceWeight * 1.25 else weights.distanceWeight
        val rawPrice = if (request.urgency == "this_week") weights.priceWeight * 1.4 else weights.priceWeight
        val rawRel = weights.reliabilityWeight
        val rawFit = weights.fitWeight
        val totalW = (rawSpeed + rawDist + rawPrice + rawRel + rawFit).coerceAtLeast(0.01)

        val maxPrice = candidates.maxOf { it.priceInr }.coerceAtLeast(1L).toDouble()
        val minPrice = candidates.minOf { it.priceInr }.toDouble()
        val maxDist = candidates.maxOf { it.distanceKm }.coerceAtLeast(1.0)
        val maxEta = candidates.maxOf { it.deliveryEtaMinutes }.coerceAtLeast(30L).toDouble()
        val cheapestPrice = candidates.minOf { it.priceInr }
        val nearestDist = candidates.minOf { it.distanceKm }
        val fastestEta = candidates.minOf { it.deliveryEtaMinutes }

        return candidates.map { lot ->
            val fitScore = computeFitScore(lot, request)
            val exactMatch = fitScore >= 0.85
            val speedScore = 1.0 - (lot.deliveryEtaMinutes.toDouble() / (maxEta * 1.15)).coerceIn(0.0, 1.0)
            val distScore = 1.0 - (lot.distanceKm / (maxDist * 1.15)).coerceIn(0.0, 1.0)
            val priceScore = if (maxPrice > minPrice) {
                1.0 - ((lot.priceInr - minPrice) / (maxPrice - minPrice)).coerceIn(0.0, 1.0)
            } else 1.0
            val relScore = (lot.sellerRating / 5.0).coerceIn(0.0, 1.0)
            val stockFreshBonus = if (lot.freshnessState() == "fresh") 0.05 else 0.0

            val score = ((speedScore * rawSpeed +
                distScore * rawDist +
                priceScore * rawPrice +
                relScore * rawRel +
                fitScore * rawFit) / totalW) + stockFreshBonus

            val reasons = buildList {
                if (lot.distanceKm == nearestDist) add(when (langCode) { "hi" -> "सबसे नज़दीक"; "mr" -> "सर्वात जवळ"; else -> "Nearest" })
                if (lot.deliveryEtaMinutes == fastestEta) add(when (langCode) { "hi" -> "सबसे तेज़ डिलीवरी"; "mr" -> "सर्वात जलद डिलिव्हरी"; else -> "Fastest delivery" })
                if (lot.priceInr == cheapestPrice) add(when (langCode) { "hi" -> "सबसे किफ़ायती"; "mr" -> "सर्वात स्वस्त"; else -> "Lowest price" })
                if (lot.sellerRating >= 4.7) add("${lot.sellerRating}★")
                if (exactMatch) add(when (langCode) { "hi" -> "सटीक मैच"; "mr" -> "अचूक मॅच"; else -> "Exact match" })
                else if (fitScore >= 0.55) add(when (langCode) { "hi" -> "ब्रांड विकल्प"; "mr" -> "पर्यायी ब्रँड"; else -> "Compatible equivalent" })
                if (lot.freshnessState() == "fresh") add(when (langCode) { "hi" -> "ताज़ा स्टॉक"; "mr" -> "उपलब्ध स्टॉक"; else -> "In stock" })
            }
            RankedLot(
                lot = lot,
                score = score,
                exactMatch = exactMatch,
                whyRecommended = reasons.take(4).joinToString(", ").ifBlank { "Verified cluster match" }
            )
        }
            .sortedByDescending { it.score }
            .take(limit)
    }

    private fun buildSearchTokens(req: PartRequest): List<String> {
        return (listOf(req.partType, req.brand, req.modelNumber, req.sizeSpec, req.originalNote) + req.equivalents)
            .flatMap { it.lowercase().split(Regex("[^a-z0-9]+")) }
            .filter { it.length >= 2 }
            .distinct()
    }

    private fun computeFitScore(lot: PartLot, req: PartRequest): Double {
        val lotModel = lot.modelNumber.lowercase().trim()
        val reqModel = req.modelNumber.lowercase().trim()
        val lotBrand = lot.brand.lowercase().trim()
        val reqBrand = req.brand.lowercase().trim()
        val modelMatch = reqModel.isNotBlank() && (lotModel.contains(reqModel) || reqModel.contains(lotModel) ||
            lot.partName.lowercase().contains(reqModel))
        val equivMatch = req.equivalents.any { eq ->
            val e = eq.lowercase().trim()
            e.length >= 2 && (lotBrand.contains(e) || lotModel.contains(e) || lot.partName.lowercase().contains(e))
        } || lot.equivalents.any { eq ->
            reqModel.isNotBlank() && eq.lowercase().contains(reqModel)
        }

        return when {
            modelMatch && reqBrand.isNotBlank() && lotBrand.contains(reqBrand) -> 1.0
            modelMatch -> 0.88
            equivMatch -> 0.72
            lot.category.equals(req.category, ignoreCase = true) -> 0.55
            else -> 0.30
        }
    }

    fun rankRecipientsForBroadcast(
        members: List<ClusterMember>,
        category: String,
        preferredZone: String,
    ): List<ClusterMember> {
        return members.sortedByDescending { m ->
            val likelihoodBoost = if (m.likelihoodCategories.any { it.equals(category, ignoreCase = true) }) 2.5 else 0.0
            val dealerBoost = if (m.memberType == "dealer") 1.0 else 0.4
            val zoneBoost = if (m.zone.equals(preferredZone, ignoreCase = true)) 1.0 else 0.0
            val distanceScore = (15.0 - min(15.0, m.distanceKm)) / 10.0
            val reliabilityScore = m.reliabilityScore / 5.0
            likelihoodBoost + dealerBoost + zoneBoost + distanceScore + reliabilityScore
        }
    }

    fun adaptWeightsFromChoice(
        current: RankingWeights,
        chosenLot: PartLot,
        referenceTopLot: PartLot?,
        sourceLabel: String,
    ): RankingWeights {
        var speed = current.speedWeight
        var dist = current.distanceWeight
        var price = current.priceWeight
        var rel = current.reliabilityWeight
        var fit = current.fitWeight
        val reasonParts = mutableListOf<String>()

        if (referenceTopLot != null && referenceTopLot.id != chosenLot.id) {
            if (chosenLot.priceInr < referenceTopLot.priceInr) {
                price += 0.06
                reasonParts.add("lower price")
            }
            if (chosenLot.distanceKm < referenceTopLot.distanceKm) {
                dist += 0.05
                reasonParts.add("closer seller")
            }
            if (chosenLot.deliveryEtaMinutes < referenceTopLot.deliveryEtaMinutes) {
                speed += 0.05
                reasonParts.add("faster ETA")
            }
            if (chosenLot.sellerRating > referenceTopLot.sellerRating) {
                rel += 0.04
                reasonParts.add("higher rating")
            }
        } else {
            if (chosenLot.priceInr <= chosenLot.dealerBaselineInr * 0.9) {
                price += 0.03
                reasonParts.add("value deal")
            } else {
                fit += 0.02
                reasonParts.add("spec match")
            }
        }

        val sum = (speed + dist + price + rel + fit).coerceAtLeast(0.01)
        val normSpeed = (speed / sum * 100).roundToInt() / 100.0
        val normDist = (dist / sum * 100).roundToInt() / 100.0
        val normPrice = (price / sum * 100).roundToInt() / 100.0
        val normRel = (rel / sum * 100).roundToInt() / 100.0
        val normFit = max(0.05, 1.0 - (normSpeed + normDist + normPrice + normRel))
        val reason = if (reasonParts.isEmpty()) {
            "$sourceLabel reinforced current ranking balance"
        } else {
            "$sourceLabel preferred ${reasonParts.joinToString(" & ")}"
        }

        return current.copy(
            speedWeight = normSpeed,
            distanceWeight = normDist,
            priceWeight = normPrice,
            reliabilityWeight = normRel,
            fitWeight = (normFit * 100).roundToInt() / 100.0,
            updateCount = current.updateCount + 1L,
            lastReason = reason.take(220),
        )
    }

    fun lotMatchesAlert(lot: PartLot, alert: WatchAlert): Boolean {
        if (!lot.active || !alert.active || lot.quantity <= 0L) return false
        if (alert.category != "all" && !lot.category.equals(alert.category, ignoreCase = true)) return false
        if (alert.zone != "All" && !lot.zone.equals(alert.zone, ignoreCase = true)) return false
        if (alert.maxPriceInr > 0L && lot.priceInr > alert.maxPriceInr) return false
        val q = alert.query.lowercase().trim()
        if (q.isBlank()) return true
        val blob = listOf(lot.partName, lot.brand, lot.modelNumber, lot.sizeSpec, lot.category, lot.equivalents.joinToString(" "))
            .joinToString(" ").lowercase()
        return q.split(Regex("\\s+")).all { term -> blob.contains(term) }
    }

    fun filterAndSortLots(lots: List<PartLot>, filter: Mode2FilterState): List<PartLot> {
        val q = filter.query.lowercase().trim()
        val filtered = lots.filter { lot ->
            if (!lot.active) return@filter false
            if (filter.category != "all" && !lot.category.equals(filter.category, ignoreCase = true)) return@filter false
            if (filter.condition != "all" && !lot.condition.equals(filter.condition, ignoreCase = true)) return@filter false
            if (filter.sellerType != "all" && !lot.sellerType.equals(filter.sellerType, ignoreCase = true)) return@filter false
            if (filter.zone != "All" && !lot.zone.equals(filter.zone, ignoreCase = true)) return@filter false
            if (lot.distanceKm > filter.maxDistanceKm) return@filter false
            if (filter.maxPriceInr > 0 && lot.priceInr > filter.maxPriceInr) return@filter false
            if (filter.brand.isNotBlank() && !lot.brand.lowercase().contains(filter.brand.lowercase())) return@filter false
            if (filter.size.isNotBlank() && !lot.sizeSpec.lowercase().contains(filter.size.lowercase())) return@filter false
            if (q.isNotBlank()) {
                val blob = listOf(
                    lot.partName, lot.brand, lot.modelNumber, lot.sizeSpec,
                    lot.category, lot.equivalents.joinToString(" "), lot.zone
                ).joinToString(" ").lowercase()
                q.split(Regex("\\s+")).all { token -> blob.contains(token) }
            } else true
        }
        return when (filter.sortBy) {
            "cheapest" -> filtered.sortedBy { it.priceInr }
            "fastest" -> filtered.sortedBy { it.deliveryEtaMinutes }
            "rated" -> filtered.sortedByDescending { it.sellerRating }
            else -> filtered.sortedBy { it.distanceKm }
        }
    }

    fun computeMetrics(
        members: List<ClusterMember>,
        lots: List<PartLot>,
        requests: List<PartRequest>,
        orders: List<PartOrder>,
    ): ClusterMetrics {
        val matchTimes = requests.map { it.matchedMinutes }.filter { it > 0L }.sorted()
        val medianMatch = if (matchTimes.isEmpty()) 0 else {
            val mid = matchTimes.size / 2
            if (matchTimes.size % 2 == 0) ((matchTimes[mid - 1] + matchTimes[mid]) / 2L).toInt()
            else matchTimes[mid].toInt()
        }
        val matchedCount = requests.count { it.status == "matched" || it.status == "closed" }
        val matchRate = if (requests.isEmpty()) 0 else ((matchedCount.toDouble() / requests.size) * 100).roundToInt()
        val downtimeSaved = orders.sumOf { it.downtimeHoursAvoided }
        val moneySaved = orders.sumOf { it.moneySavedInr }
        val dualRole = if (members.isEmpty()) 0 else {
            val both = members.count { it.buyCount > 0L && it.sellCount > 0L }
            ((both.toDouble() / members.size) * 100).roundToInt()
        }
        val activeLots = lots.filter { it.active }
        val freshLots = activeLots.count { it.freshnessState() == "fresh" }
        val dueLots = activeLots.count { it.freshnessState() != "fresh" }

        return ClusterMetrics(
            medianMatchMinutes = medianMatch,
            localMatchRatePct = matchRate,
            downtimeHoursAvoided = (downtimeSaved * 10).roundToInt() / 10.0,
            moneySavedInr = moneySaved,
            dualRoleSharePct = dualRole,
            activeLotsCount = activeLots.size,
            freshLotsCount = freshLots,
            dueLotsCount = dueLots,
            openRequestsCount = requests.count { it.status == "open" },
            completedOrdersCount = orders.count { it.status == "closed" || it.status == "delivered" },
        )
    }

    fun suggestPriceFromBaseline(dealerBaselineInr: Int, condition: String): Int {
        val factor = when (condition.lowercase()) {
            "new" -> 0.94
            "refurbished" -> 0.72
            "used" -> 0.52
            else -> 0.85
        }
        return (dealerBaselineInr * factor).roundToInt().coerceAtLeast(50)
    }
}
