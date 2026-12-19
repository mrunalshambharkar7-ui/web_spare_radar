package com.example.ui

import android.graphics.Bitmap
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.PlatformBridges
import com.example.data.AiParseState
import com.example.data.AiPartRepository
import com.example.data.BroadcastReply
import com.example.data.ClusterMember
import com.example.data.ClusterMetrics
import com.example.data.ClusterRepository
import com.example.data.Mode2FilterState
import com.example.data.ParsedPartSpec
import com.example.data.PartLot
import com.example.data.PartOrder
import com.example.data.PartRequest
import com.example.data.RankingEngine
import com.example.data.RankingWeights
import com.example.data.ShelfScanItem
import com.example.data.WatchAlert
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.math.roundToLong

private const val TAG = "SpareRadarVM"

sealed interface DataUiState<out T> {
    data object Loading : DataUiState<Nothing>
    data class Success<T>(val data: T) : DataUiState<T>
    data class Error(val message: String) : DataUiState<Nothing>
}

data class ClusterSnapshot(
    val members: List<ClusterMember> = emptyList(),
    val lots: List<PartLot> = emptyList(),
    val requests: List<PartRequest> = emptyList(),
    val replies: List<BroadcastReply> = emptyList(),
    val orders: List<PartOrder> = emptyList(),
    val alerts: List<WatchAlert> = emptyList(),
    val weights: RankingWeights = RankingWeights(),
) {
    val metrics: ClusterMetrics
        get() = RankingEngine.computeMetrics(members, lots, requests, orders)
}

class SpareRadarViewModel(
    private val repo: ClusterRepository,
    private val aiRepo: AiPartRepository = AiPartRepository(),
) : ViewModel() {

    private val _langCode = MutableStateFlow("en")
    val langCode: StateFlow<String> = _langCode.asStateFlow()

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    fun emitNotice(message: String) {
        _messages.tryEmit(message)
    }

    private val _filterState = MutableStateFlow(Mode2FilterState())
    val filterState: StateFlow<Mode2FilterState> = _filterState.asStateFlow()

    private val _requestAiState = MutableStateFlow<AiParseState<ParsedPartSpec>>(AiParseState.Idle)
    val requestAiState: StateFlow<AiParseState<ParsedPartSpec>> = _requestAiState.asStateFlow()

    private val _lotAiState = MutableStateFlow<AiParseState<ParsedPartSpec>>(AiParseState.Idle)
    val lotAiState: StateFlow<AiParseState<ParsedPartSpec>> = _lotAiState.asStateFlow()

    private val _shelfScanState = MutableStateFlow<AiParseState<List<ShelfScanItem>>>(AiParseState.Idle)
    val shelfScanState: StateFlow<AiParseState<List<ShelfScanItem>>> = _shelfScanState.asStateFlow()

    private val _photoSearchLoading = MutableStateFlow(false)
    val photoSearchLoading: StateFlow<Boolean> = _photoSearchLoading.asStateFlow()

    private val _busy = MutableStateFlow(false)
    val busy: StateFlow<Boolean> = _busy.asStateFlow()

    private val membersFlow = repo.observeMembers()
        .catch { e -> handleStreamError(e, "members") }
    private val lotsFlow = repo.observeLots()
        .catch { e -> handleStreamError(e, "lots") }
    private val requestsFlow = repo.observeRequests()
        .catch { e -> handleStreamError(e, "requests") }
    private val repliesFlow = repo.observeReplies()
        .catch { e -> handleStreamError(e, "replies") }
    private val ordersFlow = repo.observeOrders()
        .catch { e -> handleStreamError(e, "orders") }
    private val alertsFlow = repo.observeWatchAlerts()
        .catch { e -> handleStreamError(e, "watchAlerts") }
    private val weightsFlow = repo.observeRankingWeights()
        .catch { e -> handleStreamError(e, "rankingWeights") }

    val clusterState: StateFlow<DataUiState<ClusterSnapshot>> = combine(
        combine(membersFlow, lotsFlow, requestsFlow, repliesFlow) { m, l, r, rep ->
            listOf(m, l, r, rep)
        },
        combine(ordersFlow, alertsFlow, weightsFlow) { o, a, w ->
            Triple(o, a, w)
        },
    ) { first, second ->
        @Suppress("UNCHECKED_CAST")
        val snap = ClusterSnapshot(
            members = first[0] as List<ClusterMember>,
            lots = (first[1] as List<PartLot>).sortedByDescending { it.lastCheckedEpochMs },
            requests = (first[2] as List<PartRequest>).sortedByDescending { it.createdAt?.toDate()?.time ?: 0L },
            replies = first[3] as List<BroadcastReply>,
            orders = second.first.sortedByDescending { it.createdAt?.toDate()?.time ?: 0L },
            alerts = second.second,
            weights = second.third,
        )
        DataUiState.Success(snap) as DataUiState<ClusterSnapshot>
    }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val root = firestoreError ?: error
            Log.e(TAG, "Cluster stream error", root)
            emit(DataUiState.Error(root.message ?: "Unable to sync cluster data."))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = DataUiState.Loading,
        )

    private fun handleStreamError(error: Throwable, name: String): Nothing {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        Log.e(TAG, "Stream error on $name", firestoreError ?: error)
        throw error
    }

    init {
        viewModelScope.launch {
            repo.ensurePilotClusterSeeded()
                .onFailure { e ->
                    Log.e(TAG, "Seed failed", e)
                    _messages.tryEmit("Cluster seed warning: ${e.localizedMessage ?: "check connection"}")
                }
        }
        viewModelScope.launch {
            repo.observeMeta()
                .catch { e ->
                    val fe = generateSequence(e) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fe == null && e is CancellationException) throw e
                }
                .collect { meta ->
                    if (meta != null && meta.preferredLang in listOf("en", "hi", "mr")) {
                        _langCode.value = meta.preferredLang
                    }
                }
        }
    }

    private fun currentSnapshot(): ClusterSnapshot =
        (clusterState.value as? DataUiState.Success)?.data ?: ClusterSnapshot()

    fun setLanguage(code: String) {
        if (code !in listOf("en", "hi", "mr")) return
        _langCode.value = code
        viewModelScope.launch {
            repo.savePreferredLanguage(code)
        }
    }

    fun updateFilter(transform: (Mode2FilterState) -> Mode2FilterState) {
        _filterState.update(transform)
    }

    fun resetFilters() {
        _filterState.value = Mode2FilterState()
    }

    fun applyRequestFilterToMode2(req: PartRequest) {
        _filterState.value = Mode2FilterState(
            query = req.modelNumber.ifBlank { req.partType },
            category = req.category.ifBlank { "all" },
            zone = "All",
            sortBy = if (req.urgency == "line_down") "fastest" else "nearest",
        )
    }

    fun clearRequestAiState() {
        _requestAiState.value = AiParseState.Idle
    }

    fun clearLotAiState() {
        _lotAiState.value = AiParseState.Idle
    }

    fun clearShelfScanState() {
        _shelfScanState.value = AiParseState.Idle
    }

    fun analyzePartRequest(noteText: String, imageBitmap: Bitmap?) {
        if (noteText.isBlank() && imageBitmap == null) {
            _requestAiState.value = AiParseState.Error("Add a photo, voice note, or part number first.")
            return
        }
        viewModelScope.launch {
            _requestAiState.value = AiParseState.Loading
            try {
                val parsed = aiRepo.parsePartRequest(noteText, imageBitmap, _langCode.value)
                _requestAiState.value = AiParseState.Success(parsed)
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Part request AI timed out", e)
                _requestAiState.value = AiParseState.Error("AI analysis timed out. Please retry or edit fields manually.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Part request AI failed", e)
                _requestAiState.value = AiParseState.Error(e.localizedMessage ?: "AI analysis failed.")
            }
        }
    }

    fun analyzePhotoForMode2Search(imageBitmap: Bitmap) {
        viewModelScope.launch {
            _photoSearchLoading.value = true
            try {
                val parsed = aiRepo.parsePartRequest("Identify part for marketplace search", imageBitmap, _langCode.value)
                _filterState.update {
                    it.copy(
                        query = parsed.modelNumber.ifBlank { parsed.partType },
                        category = parsed.category.ifBlank { "all" },
                    )
                }
                _messages.tryEmit("Matched photo: ${parsed.partType} ${parsed.modelNumber}".trim())
            } catch (e: TimeoutCancellationException) {
                _messages.tryEmit("Photo search timed out. Try again.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Photo search failed", e)
                _messages.tryEmit(e.localizedMessage ?: "Photo search failed.")
            } finally {
                _photoSearchLoading.value = false
            }
        }
    }

    fun analyzeLotForUpload(noteText: String, imageBitmap: Bitmap?, condition: String) {
        if (noteText.isBlank() && imageBitmap == null) {
            _lotAiState.value = AiParseState.Error("Add a part photo or short description first.")
            return
        }
        viewModelScope.launch {
            _lotAiState.value = AiParseState.Loading
            try {
                val parsed = aiRepo.suggestLotPriceAndSpec(noteText, imageBitmap, condition)
                _lotAiState.value = AiParseState.Success(parsed)
            } catch (e: TimeoutCancellationException) {
                _lotAiState.value = AiParseState.Error("AI extraction timed out. Please retry.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Lot AI failed", e)
                _lotAiState.value = AiParseState.Error(e.localizedMessage ?: "AI extraction failed.")
            }
        }
    }

    fun scanShelfImage(imageBitmap: Bitmap) {
        viewModelScope.launch {
            _shelfScanState.value = AiParseState.Loading
            try {
                val items = aiRepo.scanShelfOrRegister(imageBitmap)
                if (items.isEmpty()) {
                    _shelfScanState.value = AiParseState.Error("No clear spare parts detected. Try a closer, well-lit photo.")
                } else {
                    _shelfScanState.value = AiParseState.Success(items)
                }
            } catch (e: TimeoutCancellationException) {
                _shelfScanState.value = AiParseState.Error("Shelf scan timed out. Please retry.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Shelf scan failed", e)
                _shelfScanState.value = AiParseState.Error(e.localizedMessage ?: "Shelf scan failed.")
            }
        }
    }

    fun broadcastNewRequest(
        noteText: String,
        urgency: String,
        zone: String,
        hourlyDowntimeCostInr: Long,
        normalProcurementHours: Long,
        anonymousMode: Boolean,
        spec: ParsedPartSpec,
        onCreated: (String) -> Unit,
    ) {
        viewModelScope.launch {
            _busy.value = true
            val snap = currentSnapshot()
            val draftReq = PartRequest(
                originalNote = noteText.ifBlank { "${spec.partType} ${spec.modelNumber}".trim() },
                inputLang = _langCode.value,
                urgency = urgency,
                zone = zone,
                hourlyDowntimeCostInr = hourlyDowntimeCostInr.coerceAtLeast(1000L),
                normalProcurementHours = normalProcurementHours.coerceIn(1L, 720L),
                anonymousMode = anonymousMode,
                partType = spec.partType,
                brand = spec.brand,
                modelNumber = spec.modelNumber,
                sizeSpec = spec.sizeSpec,
                category = spec.category,
                equivalents = spec.equivalents,
                searchSummary = spec.searchSummary,
                status = "open",
            )
            val rankedLots = RankingEngine.rankLotsForRequest(
                lots = snap.lots,
                request = draftReq,
                weights = snap.weights,
                langCode = _langCode.value,
                limit = 3,
            )
            val recipients = RankingEngine.rankRecipientsForBroadcast(snap.members, spec.category, zone)
            val finalReq = draftReq.copy(recommendedLotIds = rankedLots.map { it.lot.id })
            repo.createRequestWithBroadcast(finalReq, recipients)
                .onSuccess { reqId ->
                    _requestAiState.value = AiParseState.Idle
                    _messages.tryEmit("Broadcast sent to ${recipients.take(5).size} nearby members • ${rankedLots.size} lot matches ready")
                    onCreated(reqId)
                }
                .onFailure { e ->
                    _messages.tryEmit("Could not broadcast: ${e.localizedMessage ?: "error"}")
                }
            _busy.value = false
        }
    }

    fun submitReply(
        reply: BroadcastReply,
        status: String,
        etaHours: Long,
        quotedPriceInr: Long,
        note: String,
        category: String,
    ) {
        viewModelScope.launch {
            _busy.value = true
            repo.submitBroadcastReply(
                replyId = reply.id,
                status = status,
                etaHours = etaHours,
                quotedPriceInr = quotedPriceInr,
                note = note,
                requestId = reply.requestId,
                memberId = reply.memberId,
                category = category,
            ).onSuccess {
                val label = when (status) {
                    "have_it" -> "Marked 'Have it' • likelihood map updated"
                    "can_get" -> "Replied ETA: ${etaHours}h"
                    else -> "Reply recorded"
                }
                _messages.tryEmit(label)
            }.onFailure { e ->
                _messages.tryEmit("Reply failed: ${e.localizedMessage ?: "error"}")
            }
            _busy.value = false
        }
    }

    fun convertReplyToLot(reply: BroadcastReply, request: PartRequest, anonymous: Boolean) {
        viewModelScope.launch {
            _busy.value = true
            val alerts = currentSnapshot().alerts
            repo.convertReplyToLot(
                reply = reply,
                request = request,
                visibility = if (anonymous) "anonymous" else "public",
                alerts = alerts,
            ).onSuccess {
                _messages.tryEmit("Reply listed as a Mode 2 lot! Watch alerts checked.")
            }.onFailure { e ->
                _messages.tryEmit("Conversion failed: ${e.localizedMessage ?: "error"}")
            }
            _busy.value = false
        }
    }

    fun uploadSingleLot(
        partName: String,
        category: String,
        brand: String,
        modelNumber: String,
        sizeSpec: String,
        equivalents: List<String>,
        condition: String,
        quantity: Long,
        priceInr: Long,
        dealerBaselineInr: Long,
        zone: String,
        anonymous: Boolean,
        source: String,
        confidence: String = "High",
        onSaved: () -> Unit = {},
    ) {
        viewModelScope.launch {
            _busy.value = true
            val snap = currentSnapshot()
            val seller = snap.members.firstOrNull { it.zone.equals(zone, true) }
                ?: snap.members.firstOrNull()
            val sellerName = seller?.name ?: "My MIDC Store"
            val dist = seller?.distanceKm ?: 2.8
            val lot = PartLot(
                partName = partName.trim(),
                category = category.lowercase().ifBlank { "other" },
                brand = brand.trim().ifBlank { "Generic" },
                modelNumber = modelNumber.trim(),
                sizeSpec = sizeSpec.trim(),
                equivalents = equivalents,
                condition = condition,
                quantity = quantity.coerceAtLeast(1L),
                priceInr = priceInr.coerceAtLeast(50L),
                dealerBaselineInr = dealerBaselineInr.coerceAtLeast(priceInr),
                priceRuleLabel = when (condition) {
                    "used" -> "Surplus factory discount rule"
                    "refurbished" -> "Tested refurbished rate"
                    else -> "Cluster fixed dealer rate"
                },
                sellerId = seller?.id ?: "self_unit",
                sellerName = sellerName,
                sellerType = seller?.memberType ?: "factory",
                sellerRating = seller?.reliabilityScore ?: 4.7,
                sellerGstVerified = seller?.gstVerified ?: true,
                zone = zone,
                distanceKm = dist,
                deliveryEtaMinutes = (30L + (dist * 8).roundToLong()).coerceIn(30L, 180L),
                returnPolicy = "24-hour wrong-part return",
                visibility = if (anonymous) "anonymous" else "public",
                anonymousLabel = "A verified factory in $zone • $dist km",
                source = source,
                aiConfidence = confidence,
                imageKey = when (category.lowercase()) {
                    "drive", "plc" -> "drive"
                    "valve", "sensor" -> "valve"
                    else -> "bearing"
                },
                active = true,
            )
            repo.addLot(lot, snap.alerts)
                .onSuccess {
                    _messages.tryEmit("Lot listed on Mode 2 marketplace! Fresh for 30 days.")
                    onSaved()
                }
                .onFailure { e ->
                    _messages.tryEmit("Failed to list lot: ${e.localizedMessage ?: "error"}")
                }
            _busy.value = false
        }
    }

    fun saveShelfItems(items: List<ShelfScanItem>, zone: String, anonymous: Boolean) {
        val selected = items.filter { it.selected }
        if (selected.isEmpty()) {
            _messages.tryEmit("Select at least one scanned item.")
            return
        }
        viewModelScope.launch {
            _busy.value = true
            var count = 0
            val snap = currentSnapshot()
            for (item in selected) {
                val lot = PartLot(
                    partName = item.partName,
                    category = item.category,
                    brand = item.brand,
                    modelNumber = item.modelNumber,
                    sizeSpec = item.sizeSpec,
                    condition = "new",
                    quantity = item.quantity.toLong(),
                    priceInr = item.estimatedPriceInr.toLong(),
                    dealerBaselineInr = (item.estimatedPriceInr * 1.1).roundToLong(),
                    priceRuleLabel = "Rough AI shelf catalog",
                    sellerId = "mem_kaveri_plastics",
                    sellerName = "Kaveri Polymer Extrusions",
                    sellerType = "factory",
                    sellerRating = 4.9,
                    sellerGstVerified = true,
                    zone = zone,
                    distanceKm = 3.2,
                    deliveryEtaMinutes = 55,
                    returnPolicy = "Confirm stock before dispatch",
                    visibility = if (anonymous) "anonymous" else "public",
                    anonymousLabel = "A verified factory in $zone • 3.2 km",
                    source = "shelf_scan",
                    aiConfidence = item.confidence,
                    imageKey = when (item.category) {
                        "drive", "plc" -> "drive"
                        "valve", "sensor" -> "valve"
                        else -> "bearing"
                    },
                )
                if (repo.addLot(lot, snap.alerts).isSuccess) count++
            }
            _shelfScanState.value = AiParseState.Idle
            _messages.tryEmit("Saved $count scanned items to catalog!")
            _busy.value = false
        }
    }

    fun importCsvRows(rows: List<PlatformBridges.CsvLotRow>) {
        if (rows.isEmpty()) {
            _messages.tryEmit("No valid CSV rows found. Expected: partName,category,brand,model,size,condition,qty,price,zone")
            return
        }
        viewModelScope.launch {
            _busy.value = true
            val snap = currentSnapshot()
            var imported = 0
            rows.take(25).forEach { row ->
                val lot = PartLot(
                    partName = row.partName,
                    category = row.category,
                    brand = row.brand,
                    modelNumber = row.modelNumber,
                    sizeSpec = row.sizeSpec,
                    condition = row.condition,
                    quantity = row.quantity.toLong(),
                    priceInr = row.priceInr.toLong(),
                    dealerBaselineInr = (row.priceInr * 1.08).roundToLong(),
                    priceRuleLabel = "Tally/Excel CSV import",
                    sellerId = "mem_orange_auto_drives",
                    sellerName = "Imported Store Catalog",
                    sellerType = "dealer",
                    sellerRating = 4.7,
                    sellerGstVerified = true,
                    zone = row.zone,
                    distanceKm = 4.5,
                    deliveryEtaMinutes = 70,
                    returnPolicy = "24-hour wrong-part return",
                    visibility = "public",
                    source = "csv_import",
                    imageKey = when (row.category) {
                        "drive", "plc" -> "drive"
                        "valve", "sensor" -> "valve"
                        else -> "bearing"
                    },
                )
                if (repo.addLot(lot, snap.alerts).isSuccess) imported++
            }
            _messages.tryEmit("Imported $imported lots from CSV!")
            _busy.value = false
        }
    }

    fun confirmLotStillInStock(lotId: String) {
        viewModelScope.launch {
            repo.refreshLotStockCheck(lotId)
                .onSuccess { _messages.tryEmit("Stock confirmed! Lot stays fresh for 30 days.") }
                .onFailure { _messages.tryEmit("Update failed: ${it.localizedMessage ?: "error"}") }
        }
    }

    fun toggleLotActive(lotId: String, active: Boolean) {
        viewModelScope.launch {
            repo.toggleLotActive(lotId, active)
                .onSuccess { _messages.tryEmit(if (active) "Lot reactivated." else "Lot marked sold/paused.") }
        }
    }

    fun bookOrReserveLot(
        lot: PartLot,
        quantity: Long,
        sourceMode: String,
        requestId: String = "",
        hourlyDowntimeCostInr: Long = 12000L,
        normalProcurementHours: Long = 24L,
        referenceTopLot: PartLot? = null,
        onCreated: (String) -> Unit,
    ) {
        viewModelScope.launch {
            _busy.value = true
            val snap = currentSnapshot()
            repo.createOrderFromLot(
                lot = lot,
                quantity = quantity,
                sourceMode = sourceMode,
                requestId = requestId,
                hourlyDowntimeCostInr = hourlyDowntimeCostInr,
                normalProcurementHours = normalProcurementHours,
                currentWeights = snap.weights,
                referenceTopLot = referenceTopLot,
            ).onSuccess { orderId ->
                val msg = if (referenceTopLot != null && referenceTopLot.id != lot.id) {
                    "Order created! AI ranking weights updated from your choice."
                } else {
                    "Order created! Confirm actual part photo to dispatch rider."
                }
                _messages.tryEmit(msg)
                onCreated(orderId)
            }.onFailure { e ->
                _messages.tryEmit("Booking failed: ${e.localizedMessage ?: "error"}")
            }
            _busy.value = false
        }
    }

    fun confirmOrderPhoto(order: PartOrder) {
        viewModelScope.launch {
            repo.advanceOrder(
                order.id,
                mapOf("photoConfirmed" to true, "status" to "photo_confirmed")
            ).onSuccess { _messages.tryEmit("Actual part photo confirmed! Ready for rider pickup.") }
        }
    }

    fun verifyPickupOtp(order: PartOrder, enteredOtp: String): Boolean {
        if (enteredOtp.trim() != order.pickupOtp) {
            _messages.tryEmit("Incorrect Pickup OTP. Expected ${order.pickupOtp} for demo.")
            return false
        }
        viewModelScope.launch {
            repo.advanceOrder(
                order.id,
                mapOf("status" to "dispatched", "upiStatus" to "held")
            ).onSuccess { _messages.tryEmit("Pickup OTP verified! Rider dispatched; UPI held in escrow.") }
        }
        return true
    }

    fun verifyDeliveryOtp(order: PartOrder, enteredOtp: String): Boolean {
        if (enteredOtp.trim() != order.deliveryOtp) {
            _messages.tryEmit("Incorrect Delivery OTP. Expected ${order.deliveryOtp} for demo.")
            return false
        }
        viewModelScope.launch {
            repo.advanceOrder(
                order.id,
                mapOf("status" to "delivered", "upiStatus" to "released")
            ).onSuccess { _messages.tryEmit("Delivery verified! Payment released; rate the exchange.") }
        }
        return true
    }

    fun submitOrderRating(order: PartOrder, rating: Long) {
        viewModelScope.launch {
            repo.advanceOrder(
                orderId = order.id,
                updates = mapOf(
                    "buyerRating" to rating.coerceIn(1L, 5L),
                    "sellerRating" to 5L,
                    "status" to "closed",
                    "upiStatus" to "released",
                ),
                sellerIdForRating = order.sellerId,
                ratingGiven = rating,
            ).onSuccess { _messages.tryEmit("Thanks! Rated $rating★ — trust score updated.") }
        }
    }

    fun createWatchAlert(query: String, category: String, zone: String, maxPriceInr: Long) {
        viewModelScope.launch {
            repo.addWatchAlert(query, category, zone, maxPriceInr, currentSnapshot().lots)
                .onSuccess { matches ->
                    _messages.tryEmit("Watch alert saved! $matches existing matching lot(s) found.")
                }
                .onFailure { e ->
                    _messages.tryEmit(e.localizedMessage ?: "Could not save alert.")
                }
        }
    }

    fun removeWatchAlert(alertId: String) {
        viewModelScope.launch {
            repo.deleteWatchAlert(alertId)
                .onSuccess { _messages.tryEmit("Watch alert removed.") }
        }
    }
}
